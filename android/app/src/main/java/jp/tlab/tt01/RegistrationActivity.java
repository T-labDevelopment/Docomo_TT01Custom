package jp.tlab.tt01;
import android.app.Activity;
import android.content.*;
import android.net.*;
import android.os.Bundle;
import android.os.SystemClock;
import android.widget.*;
import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

/** Explicit user-approved first enrollment; no remote-control or automatic account creation. */
public final class RegistrationActivity extends Activity {
    private static final AtomicBoolean inFlight=new AtomicBoolean();
    private final AtomicBoolean cancelled=new AtomicBoolean();
    private final Object finishLock=new Object();
    private volatile String approvalUrl;
    private volatile Thread worker;
    private RegistrationStore store;
    private TextView status,code;
    private EditText name;
    private Button start,manual,open,cancel;
    private boolean localBusy,closed,resumed;
    private volatile boolean completed;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);store=new RegistrationStore(this);
        ScrollView scroll=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(24,16,24,16);scroll.addView(l);
        label(l,"WebTRX 機器登録 / v"+BuildConfig.VERSION_NAME);
        label(l,"通常登録はブラウザで承認します。ブラウザが利用できない場合は別端末でデバイスコードを入力してください。");
        name=new EditText(this);name.setSingleLine(true);name.setHint("サーバー表示名");l.addView(name);
        start=button(l,"通常登録（ブラウザで承認）",()->begin(true));
        manual=button(l,"デバイスコード登録（別端末）",()->begin(false));
        code=label(l,"");code.setTextSize(24);code.setTextIsSelectable(true);
        open=button(l,"承認ページを開く",this::openApproval);
        cancel=button(l,"登録を中止",this::cancel);
        status=label(l,"");status.setTextIsSelectable(true);
        label(l,"管理サーバー接続・無線機制御は未統合。登録済み情報は自動上書きしません。");
        setContentView(scroll);refreshButtons();
        if(store.exists())show("登録情報保存済み（再登録は未実装）。管理接続は未検証。");else show("未登録");
    }
    private TextView label(LinearLayout l,String s){TextView v=new TextView(this);v.setText(s);v.setTextSize(16);l.addView(v);return v;}
    private Button button(LinearLayout l,String s,Runnable r){Button b=new Button(this);b.setText(s);b.setOnClickListener(v->r.run());l.addView(b);return b;}
    private void show(String s){status.setText(s);}
    @Override protected void onResume(){super.onResume();resumed=true;refreshButtons();}
    @Override protected void onPause(){resumed=false;super.onPause();}
    private void openApproval(){
        if(!resumed||!localBusy||cancelled.get()||completed||!RegistrationRules.approval(approvalUrl))return;
        try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(approvalUrl)));}
        catch(ActivityNotFoundException|SecurityException e){show("ブラウザ起動不可。表示中のコードを別端末で入力してください。");}
    }
    private void refreshButtons(){start.setEnabled(!localBusy&&!store.exists()&&!inFlight.get());manual.setEnabled(start.isEnabled());name.setEnabled(!localBusy&&!store.exists());open.setEnabled(localBusy&&approvalUrl!=null&&!cancelled.get());cancel.setEnabled(localBusy&&!cancelled.get()&&!completed);}
    private void update(String message,String userCode,String url){
        runOnUiThread(()->{if(closed||cancelled.get())return;approvalUrl=url;code.setText(userCode);show(message);refreshButtons();});
    }
    private void begin(boolean browser){
        String n=name.getText().toString().trim();
        if(!RegistrationRules.valid(n,96)){show("表示名は1～96 UTF-8バイト、制御文字なし");return;}
        if(store.exists()||!inFlight.compareAndSet(false,true)){show("登録済み、または別の登録処理中");return;}
        cancelled.set(false);completed=false;localBusy=true;approvalUrl=null;code.setText("");refreshButtons();show("登録コード要求中");PilotStatus.info("REG-101","登録コード要求開始");
        worker=new Thread(()->{
            String message;
            try{enroll(n,browser);message="登録情報保存完了。管理接続を運用画面で確認。";PilotStatus.info("REG-102","登録情報暗号化保存完了");PilotStatus.registration("登録済み");}
            catch(Stopped e){message="登録を中止しました。";PilotStatus.info("REG-103","登録中止");}
            catch(HttpFailure e){message="登録通信失敗: HTTP "+e.status;PilotStatus.error("REG-201",message,"回線・サービス状態・登録の期限を確認");}
            catch(Exception e){message="登録失敗: "+e.getClass().getSimpleName()+"（時刻・接続・保存状態を確認）";PilotStatus.error("REG-202","登録失敗 ("+e.getClass().getSimpleName()+")","時刻・TLS・ネットワーク・KeyStoreを確認");}
            finally{inFlight.set(false);}
            final String result=message;
            runOnUiThread(()->{if(closed)return;localBusy=false;approvalUrl=null;code.setText("");show(result);refreshButtons();});
        },"webtrx-enrollment");
        worker.start();
    }
    private void cancel(){
        synchronized(finishLock){if(completed){show("登録情報保存済み");return;}cancelled.set(true);}
        approvalUrl=null;code.setText("");show("中止処理中");refreshButtons();
        Thread t=worker;if(t!=null)t.interrupt();
    }
    @Override protected void onDestroy(){closed=true;synchronized(finishLock){if(!completed)cancelled.set(true);}Thread t=worker;if(t!=null)t.interrupt();super.onDestroy();}
    private static final class Stopped extends Exception{}
    private static final class HttpFailure extends IOException{final int status;HttpFailure(int s){status=s;}}
    private void ensureRunning()throws Stopped{if(cancelled.get()||Thread.currentThread().isInterrupted())throw new Stopped();}
    private Network network()throws IOException{
        SharedPreferences p=getSharedPreferences("pilot_network",MODE_PRIVATE);
        PilotConfig c=new PilotConfig(p.getInt("mode",-1),p.getInt("uplink",-1),p.getString("radio",""));
        ConnectivityManager cm=getSystemService(ConnectivityManager.class);
        Network selected=null;int count=0;
        for(Network n:cm.getAllNetworks()){
            NetworkCapabilities cap=cm.getNetworkCapabilities(n);if(cap==null)continue;
            boolean e=cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET),w=cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
            boolean wanted=c.uplink==PilotConfig.AUTO?n.equals(cm.getActiveNetwork())&&(e||w):c.uplink==PilotConfig.ETH?e:w;
            if(wanted){selected=n;count++;}
        }
        if(count!=1)throw new IOException("network unavailable");
        return selected;
    }
    private JSONObject request(String path,JSONObject body)throws Exception{
        ensureRunning();
        HttpsURLConnection c=(HttpsURLConnection)network().openConnection(new URL(RegistrationRules.ORIGIN+path));
        try{
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(15000);c.setUseCaches(false);
            c.setRequestProperty("Accept","application/json");
            if(body!=null){
                byte[] b=body.toString().getBytes(StandardCharsets.UTF_8);c.setRequestMethod("POST");c.setDoOutput(true);
                c.setRequestProperty("Content-Type","application/json");c.setFixedLengthStreamingMode(b.length);
                try(OutputStream os=c.getOutputStream()){os.write(b);}
            }else c.setRequestMethod("GET");
            int status=c.getResponseCode();if(status<200||status>=300)throw new HttpFailure(status);
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] b=new byte[1024];int n;long end=SystemClock.elapsedRealtime()+15000;
                while((n=in.read(b))!=-1){ensureRunning();if(out.size()+n>8192||SystemClock.elapsedRealtime()>end)throw new IOException("response limit");out.write(b,0,n);}
                return new JSONObject(out.toString("UTF-8"));
            }
        }finally{c.disconnect();}
    }
    private static String required(JSONObject j,String k,int max)throws Exception{
        Object o=j.get(k);if(!(o instanceof String)||!RegistrationRules.valid((String)o,max))throw new IOException("invalid field");return (String)o;
    }
    private void enroll(String display,boolean browser)throws Exception{
        // Never automatically repeat the initial POST: the server may have processed it.
        JSONObject j=request("/register/start",new JSONObject().put("serverName",display));
        String device=required(j,"deviceCode",512),user=required(j,"userCode",128),url=required(j,"verificationUrl",1024),expires=required(j,"expiresAt",64);
        Object raw=j.get("pollIntervalSec");if(!(raw instanceof Number))throw new IOException("interval");
        double d=((Number)raw).doubleValue();int interval=(int)d;if(d!=interval||!RegistrationRules.interval(interval)||!RegistrationRules.approval(url))throw new IOException("approval response");
        ensureRunning();
        PilotStatus.info("REG-104","承認用コード受領 / ユーザー承認待ち");
        runOnUiThread(()->{
            if(closed||cancelled.get()||completed)return;
            approvalUrl=url;code.setText(user);
            show("承認待ち / 期限: "+expires+"\n別端末でも同じコードを利用できます。");
            refreshButtons();
            // The user explicitly chose browser registration. Launch once, only while foreground.
            if(browser&&resumed)openApproval();
        });
        long end=SystemClock.elapsedRealtime()+900000L;
        int delay=interval;
        while(SystemClock.elapsedRealtime()<end){
            try{Thread.sleep(Math.min(delay*1000L,Math.max(1,end-SystemClock.elapsedRealtime())));}catch(InterruptedException e){throw new Stopped();}
            ensureRunning();if(SystemClock.elapsedRealtime()>=end)break;
            JSONObject p;
            try{p=request("/register/poll?device_code="+RegistrationRules.encode(device),null);}
            catch(HttpFailure e){if(!RegistrationRules.retryStatus(e.status))throw e;delay=Math.max(interval,30);update("通信再試行待ち / HTTP "+e.status,user,url);continue;}
            catch(IOException e){delay=Math.max(interval,10);update("通信再試行待ち",user,url);continue;}
            ensureRunning();if(SystemClock.elapsedRealtime()>=end)break;
            delay=interval;String state=required(p,"status",32);
            if("pending".equals(state)){update("承認待ち / 期限: "+expires,user,url);continue;}
            if("expired".equals(state))throw new java.util.concurrent.TimeoutException();
            if(!"complete".equals(state))throw new IOException("unexpected status");
            JSONObject record=new JSONObject().put("serverToken",required(p,"serverToken",2047)).put("serverId",required(p,"serverId",128)).put("serverName",required(p,"serverName",96));
            synchronized(finishLock){ensureRunning();store.saveFirst(record);completed=true;}
            return;
        }
        throw new java.util.concurrent.TimeoutException();
    }
}
