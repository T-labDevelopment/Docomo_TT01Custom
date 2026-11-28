package jp.tlab.tt01;
import android.app.Activity;
import android.content.*;
import android.net.*;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;
import java.net.*;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;

/** Explicit network evaluation. No radio login, PTT, registration or core launch. */
public final class NetworkPilotActivity extends Activity {
    private Spinner mode,wan;
    private EditText ip;
    private TextView status,hint;
    private Button test,usb;
    private boolean busy;
    private ConnectivityManager cm;
    private android.content.SharedPreferences prefs;
    private static final String URL_CHECK="https://webtrx.live/";
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        cm=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
        prefs=getSharedPreferences("pilot_network",MODE_PRIVATE);
        ScrollView scroll=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(24,16,24,16);scroll.addView(l);
        label(l,"TT01 WebTRX Pilot "+BuildConfig.VERSION_NAME+" — 接続設定");
        label(l,"無線機との接続方式");
        mode=spinner(l,new String[]{"MODE 1 / イントラネット IP","MODE 2 / Ethernet直結 + Wi-Fi","MODE 3 / USB"});
        label(l,"無線機 IPv4（MODE 1 / 2）");
        ip=new EditText(this);ip.setSingleLine(true);ip.setHint("例: 192.168.77.2");l.addView(ip);
        label(l,"WebTRX上位回線");
        wan=spinner(l,new String[]{"Android標準","Ethernet","Wi-Fi"});
        hint=label(l,"");
        button(l,"Androidネットワーク設定",()->{try{startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS));}catch(ActivityNotFoundException e){try{startActivity(new Intent(Settings.ACTION_SETTINGS));}catch(ActivityNotFoundException ex){status.setText("設定画面はメーカーUIから開いてください");}}});
        button(l,"設定を保存・経路表示",()->{if(busy)return;try{PilotConfig c=config();save(c);status.setText(snapshot());}catch(Exception e){status.setText("設定エラー: "+e.getMessage());}});
        button(l,"設定完了・常駐監視開始（次回自動起動）",()->{if(busy)return;try{PilotConfig c=config();save(c);PilotService.enable(this);status.setText("常駐監視・管理接続試験を開始。遠隔操作は未統合です。");}catch(Exception e){status.setText("開始失敗: "+e.getMessage());}});
        button(l,"常駐停止・自動起動OFF",()->{PilotService.disable(this);status.setText("自動起動OFF");});
        button(l,"WebTRX機器登録",()->{if(busy)return;try{save(config());startActivity(new Intent(this,RegistrationActivity.class));}catch(Exception e){status.setText("設定エラー: "+e.getMessage());}});
        test=button(l,"接続経路試験（HTTPS / IP）",this::check);
        usb=button(l,"USB CI-V・受信音声試験",()->{if(!busy)startActivity(new Intent(this,RadioLabActivity.class));});
        button(l,"詳細・開発ログ",()->startActivity(new Intent(this,DevLogActivity.class)));
        status=label(l,"");status.setTextIsSelectable(true);
        label(l,"この版は接続経路の評価用です。機器登録は別画面。管理接続・無線機のLAN制御・PTT・送信音声は未実装です。");
        setContentView(scroll);
        mode.setSelection(clamp(prefs.getInt("mode",0)));wan.setSelection(clamp(prefs.getInt("uplink",0)));ip.setText(prefs.getString("radio",""));
        mode.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            @Override public void onItemSelected(AdapterView<?> parent,android.view.View view,int position,long id){update();}
            @Override public void onNothingSelected(AdapterView<?> parent){}
        });update();status.setText(snapshot());
    }
    private int clamp(int i){return i>=0&&i<=2?i:0;}
    private TextView label(LinearLayout l,String s){TextView v=new TextView(this);v.setText(s);v.setTextSize(16);l.addView(v);return v;}
    private Spinner spinner(LinearLayout l,String[] items){Spinner s=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,items);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);l.addView(s);return s;}
    private Button button(LinearLayout l,String name,Runnable r){Button b=new Button(this);b.setText(name);b.setOnClickListener(v->r.run());l.addView(b);return b;}
    private void update(){int m=mode.getSelectedItemPosition();if(m==PilotConfig.DIRECT)wan.setSelection(PilotConfig.WIFI);wan.setEnabled(!busy&&m!=PilotConfig.DIRECT);ip.setEnabled(!busy&&m!=PilotConfig.USB);usb.setEnabled(!busy&&m==PilotConfig.USB);hint.setText(m==1?"直結区間とWi-Fiは別サブネット。直結側は固定IP・ゲートウェイなしをAndroid設定で指定。":m==2?"USBケーブル1本でCI-Vと音声。現在は読出し・RX試験のみ。":"同一イントラネットの無線機IPを入力。");}
    private PilotConfig config(){return new PilotConfig(mode.getSelectedItemPosition(),wan.getSelectedItemPosition(),ip.getText().toString());}
    private void save(PilotConfig c){android.content.SharedPreferences.Editor e=prefs.edit().putInt("mode",c.mode).putInt("uplink",c.uplink);if(c.mode!=2)e.putString("radio",c.radio);e.apply();}
    private boolean transport(NetworkCapabilities c,int t){return c!=null&&c.hasTransport(t);}
    private String name(Network n){NetworkCapabilities c=cm.getNetworkCapabilities(n);LinkProperties p=cm.getLinkProperties(n);return (transport(c,NetworkCapabilities.TRANSPORT_ETHERNET)?"Ethernet":transport(c,NetworkCapabilities.TRANSPORT_WIFI)?"Wi-Fi":"Other")+" "+(p==null?"?":p.getInterfaceName());}
    private String snapshot(){StringBuilder s=new StringBuilder("Androidのネットワーク一覧（観測値）\n");Network active=cm.getActiveNetwork();for(Network n:cm.getAllNetworks()){NetworkCapabilities c=cm.getNetworkCapabilities(n);LinkProperties p=cm.getLinkProperties(n);s.append(name(n)).append(n.equals(active)?" [default]":"").append(" validated=").append(c!=null&&c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)).append('\n');if(p!=null)s.append(" IP: ").append(p.getLinkAddresses()).append("\n routes: ").append(p.getRoutes()).append('\n');}return s.toString();}
    private boolean lan(Network n){NetworkCapabilities c=cm.getNetworkCapabilities(n);return transport(c,NetworkCapabilities.TRANSPORT_ETHERNET)||transport(c,NetworkCapabilities.TRANSPORT_WIFI);}
    private Network uplink(PilotConfig c)throws Exception{
        Network active=cm.getActiveNetwork();
        if(c.uplink==PilotConfig.AUTO){if(active==null||!lan(active))throw new Exception("Android標準LAN/Wi-Fi経路なし");return active;}
        int t=c.uplink==PilotConfig.ETH?NetworkCapabilities.TRANSPORT_ETHERNET:NetworkCapabilities.TRANSPORT_WIFI;
        ArrayList<Network> found=new ArrayList<>();
        for(Network n:cm.getAllNetworks())if(transport(cm.getNetworkCapabilities(n),t))found.add(n);
        if(found.size()!=1)throw new Exception("指定上位回線が存在しない、または複数で不明");return found.get(0);
    }
    private Network radioNetwork(PilotConfig c,InetAddress dest)throws Exception{
        ArrayList<Network> found=new ArrayList<>();
        for(Network n:cm.getAllNetworks()){
            if(!lan(n))continue;
            LinkProperties p=cm.getLinkProperties(n);if(p==null)continue;
            boolean matches=false;
            for(LinkAddress a:p.getLinkAddresses()){
                if(dest.equals(a.getAddress()))throw new Exception("無線機IPがTT01自身のIPと一致");
                if(PilotConfig.sameSubnet(a.getAddress(),dest,a.getPrefixLength()))matches=true;
            }
            if(matches)found.add(n);
        }
        if(found.size()!=1)throw new Exception("無線機と同一サブネットの経路なし、または重複");
        Network n=found.get(0);
        if(c.mode==PilotConfig.DIRECT&&!transport(cm.getNetworkCapabilities(n),NetworkCapabilities.TRANSPORT_ETHERNET))throw new Exception("直結用Ethernet経路なし");
        return n;
    }
    private String evaluate(PilotConfig c){
        StringBuilder s=new StringBuilder(snapshot());
        Network radio=null,up=null;
        if(c.mode!=PilotConfig.USB){
            try{
                InetAddress dest=PilotConfig.address(c.radio);radio=radioNetwork(c,dest);
                // Connect a UDP socket without sending any datagram: local routing only.
                try(DatagramSocket sock=new DatagramSocket(null)){
                    radio.bindSocket(sock);sock.connect(dest,50001);
                    InetAddress src=sock.getLocalAddress();if(src==null||src.isAnyLocalAddress())throw new Exception("送信元IP未確定");
                    s.append("\n無線機向け経路: ").append(name(radio)).append(" / ").append(src.getHostAddress()).append(" → ").append(c.radio).append("\nUDP経路選択のみ成功。無線機応答・WebTRX互換は未確認。");
                }
                if(c.mode==PilotConfig.DIRECT){LinkProperties p=cm.getLinkProperties(radio);if(p!=null)for(RouteInfo route:p.getRoutes())if(route.isDefaultRoute())s.append("\n警告: 直結側にデフォルト経路あり");}
            }catch(Exception e){PilotStatus.error("NET-201","無線機経路試験失敗 ("+e.getClass().getSimpleName()+")","IPアドレス・サブネット・直結Ethernetを確認");s.append("\n無線機経路試験失敗: ").append(e.getMessage());}
        }else s.append("\n無線機: USB評価画面で別途確認");
        try{
            up=uplink(c);
            if(c.mode==PilotConfig.DIRECT&&radio!=null&&radio.equals(up))throw new Exception("直結側と上位回線が同一");
            s.append("\n上位回線: ").append(name(up));
            HttpsURLConnection h=(HttpsURLConnection)up.openConnection(new URL(URL_CHECK));
            try{h.setConnectTimeout(4000);h.setReadTimeout(4000);h.setInstanceFollowRedirects(false);h.setRequestMethod("HEAD");int code=h.getResponseCode();PilotStatus.info("NET-203","公開サイト HTTPS応答 HTTP "+code+"（認証未確認）");s.append("\nHTTPS/TLS応答: HTTP ").append(code).append("（公開サイト疎通のみ。登録・認証・WebRTC未確認）");}finally{h.disconnect();}
        }catch(Exception e){PilotStatus.error("NET-202","上位回線試験失敗 ("+e.getClass().getSimpleName()+")","有線/Wi-Fi・DNS・端末時刻を確認");s.append("\n上位回線試験失敗: ").append(e.getMessage());}
        return s.toString();
    }
    private void check(){
        if(busy)return;final PilotConfig c;
        try{c=config();save(c);}catch(Exception e){status.setText("設定エラー: "+e.getMessage());return;}
        busy=true;mode.setEnabled(false);test.setEnabled(false);update();status.setText("経路確認中...");
        new Thread(()->{String value;try{value=evaluate(c);}catch(Exception e){value="試験失敗: "+e.getMessage();}final String result=value;
            runOnUiThread(()->{if(!isDestroyed()){busy=false;mode.setEnabled(true);test.setEnabled(true);update();status.setText(result);}});},"network-pilot").start();
    }
}
