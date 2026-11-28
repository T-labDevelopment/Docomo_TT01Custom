package jp.tlab.tt01;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.*;
import android.os.SystemClock;
import org.json.JSONObject;
import okhttp3.*;
import java.net.Proxy;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;

/** Management handshake only. No remote session acceptance or radio commands. */
final class ManagementClient {
    private final Context context;
    private WebSocket socket;
    private OkHttpClient client;
    private Network bound;
    private long generation,deadline,nextAttempt;
    private int failures;
    private boolean stopped,blocked,accepted;
    private String registrationId;
    ManagementClient(Context c){context=c.getApplicationContext();}
    private void state(String s){PilotStatus.management(s);}
    private Network select(PilotConfig c){
        ConnectivityManager cm=context.getSystemService(ConnectivityManager.class);
        Network chosen=null;int count=0;
        for(Network n:cm.getAllNetworks()){
            NetworkCapabilities caps=cm.getNetworkCapabilities(n);
            if(caps==null||!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))continue;
            boolean e=caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET),w=caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
            boolean match=c.uplink==PilotConfig.AUTO?n.equals(cm.getActiveNetwork())&&(e||w):c.uplink==PilotConfig.ETH?e:w;
            if(match){chosen=n;count++;}
        }
        return count==1?chosen:null;
    }
    synchronized void tick(){
        if(stopped)return;
        try{
            SharedPreferences p=context.getSharedPreferences("pilot_network",Context.MODE_PRIVATE);
            PilotConfig cfg=new PilotConfig(p.getInt("mode",-1),p.getInt("uplink",-1),p.getString("radio",""));
            JSONObject record=new RegistrationStore(context).load();
            if(record==null){disconnect();PilotStatus.registration("未登録");state("未登録");return;}
            String id=record.getString("serverId"),token=record.getString("serverToken");
            if(!RegistrationRules.valid(id,128)||!RegistrationRules.valid(token,2047)){disconnect();state("登録情報不正");return;}
            // Header tokens must be printable ASCII; never log token or URL query.
            for(int i=0;i<token.length();i++)if(token.charAt(i)<33||token.charAt(i)>126){disconnect();state("登録トークン形式非対応");return;}
            PilotStatus.registration("登録情報読込済み");
            if(!id.equals(registrationId)){disconnect();registrationId=id;blocked=false;failures=0;nextAttempt=0;}
            if(blocked){state("認証拒否・手動再起動待ち");return;}
            Network n=select(cfg);
            if(n==null){disconnect();state("上位回線待ち");return;}
            if(socket!=null&&!n.equals(bound)){disconnect();nextAttempt=0;state("回線変更");}
            long now=SystemClock.elapsedRealtime();
            if(socket!=null){if(!accepted&&now>=deadline)failed("hello応答タイムアウト",false);return;}
            if(now<nextAttempt)return;
            bound=n;final long g=++generation;
            client=new OkHttpClient.Builder().socketFactory(n.getSocketFactory())
                .dns(host->Arrays.asList(n.getAllByName(host))).proxy(Proxy.NO_PROXY)
                .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
                .connectTimeout(15,TimeUnit.SECONDS).readTimeout(15,TimeUnit.SECONDS)
                .writeTimeout(15,TimeUnit.SECONDS).pingInterval(20,TimeUnit.SECONDS).build();
            Request request=new Request.Builder().url("wss://webtrx.live/signal")
                .header("Authorization","Bearer "+token).build();
            deadline=now+30000;state("管理接続中");
            socket=client.newWebSocket(request,new WebSocketListener(){
                @Override public void onOpen(WebSocket ws,Response response){opened(g,ws);}
                @Override public void onMessage(WebSocket ws,String text){message(g,ws,text);}
                @Override public void onMessage(WebSocket ws,okio.ByteString bytes){bad(g,ws);}
                @Override public void onClosing(WebSocket ws,int code,String reason){ended(g,ws,"管理接続終了",false);}
                @Override public void onFailure(WebSocket ws,Throwable error,Response response){
                    int status=response==null?0:response.code();
                    ended(g,ws,status==0?"管理通信エラー ("+error.getClass().getSimpleName()+")":"管理接続 HTTP "+status,status==401||status==403);
                }
            });
        }catch(Exception e){failed("管理接続準備失敗 ("+e.getClass().getSimpleName()+")",false);}
    }
    private synchronized void opened(long g,WebSocket ws){
        if(stopped||g!=generation||ws!=socket){ws.cancel();return;}
        try{
            JSONObject data=new JSONObject().put("role","server").put("agent","TT01 Android ARM32").put("agentVersion",BuildConfig.VERSION_NAME+"-pilot");
            if(!ws.send(new JSONObject().put("type","hello").put("data",data).toString())){failed("hello送信失敗",false);return;}
            deadline=SystemClock.elapsedRealtime()+15000;state("hello承認待ち");
        }catch(Exception e){failed("hello生成失敗",false);}
    }
    private synchronized void message(long g,WebSocket ws,String text){
        if(stopped||g!=generation||ws!=socket)return;
        if(text.length()>32768){failed("管理応答サイズ超過",false);return;}
        try{
            JSONObject j=new JSONObject(text);
            if("hello.ok".equals(j.optString("type"))){
                JSONObject d=j.getJSONObject("data");
                if(!registrationId.equals(d.getString("serverId"))||!RegistrationRules.valid(d.getString("connectionId"),512)){
                    failed("hello応答不一致",true);return;
                }
                accepted=true;failures=0;state("hello承認済み / 遠隔操作未実装");
            }else if(accepted){
                // No session, offer, ICE, update or radio-control acknowledgements yet.
                PilotStatus.note("管理メッセージ受信（未対応処理は実行しない）");
            }
        }catch(Exception e){PilotStatus.warn("MGMT-202","管理応答形式不正","通信仕様を確認。生の応答はログに出さない");}
    }
    private synchronized void bad(long g,WebSocket ws){if(g==generation&&ws==socket)failed("未対応バイナリ応答",false);}
    private synchronized void ended(long g,WebSocket ws,String reason,boolean deny){if(!stopped&&g==generation&&ws==socket)failed(reason,deny);}
    private void failed(String reason,boolean deny){
        disconnect();blocked=deny;
        failures=Math.min(failures+1,6);nextAttempt=SystemClock.elapsedRealtime()+Math.min(60000L,5000L*(1L<<failures));
        PilotStatus.error(deny?"MGMT-401":"MGMT-201",reason,deny?"登録状態を確認。停止・再開で再試験":"上位回線・端末時刻・TLS・サービス状態を確認");
        state(reason+(deny?" / 手動再起動待ち":" / 再接続待ち"));
    }
    private void disconnect(){
        ++generation;accepted=false;bound=null;
        if(socket!=null){socket.cancel();socket=null;}
        if(client!=null){client.dispatcher().cancelAll();client.connectionPool().evictAll();client.dispatcher().executorService().shutdown();client=null;}
    }
    synchronized void close(){stopped=true;disconnect();state("停止");}
}
