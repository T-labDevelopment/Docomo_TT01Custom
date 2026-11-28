package jp.tlab.tt01;
import android.app.*;
import android.content.*;
import android.net.*;
import android.os.*;
import android.hardware.usb.*;
import java.net.InetAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** Boot-persistent monitor and management handshake; no remote radio sessions. */
public final class PilotService extends Service {
    private static final String CHANNEL="tt01_pilot";
    private static final int ID=21;
    public static volatile boolean running;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final AtomicBoolean busy=new AtomicBoolean();
    private ManagementClient management;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable poll=new Runnable(){@Override public void run(){if(!enabled(PilotService.this)){stopSelf();return;}try{String status=summary();PilotStatus.network(status);getSystemService(NotificationManager.class).notify(ID,notification(status));if(busy.compareAndSet(false,true))worker.execute(()->{try{management.tick();}finally{busy.set(false);}});}catch(RuntimeException e){PilotStatus.error("SYS-201","常駐監視エラー ("+e.getClass().getSimpleName()+")","接続設定・Android権限を確認");}handler.postDelayed(this,5000);}};
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("pilot_network",Context.MODE_PRIVATE);}
    public static boolean enabled(Context c){if(!prefs(c).getBoolean("auto_start",false))return false;try{config(c);return true;}catch(IllegalArgumentException e){return false;}}
    private static PilotConfig config(Context c){SharedPreferences p=prefs(c);return new PilotConfig(p.getInt("mode",-1),p.getInt("uplink",-1),p.getString("radio",""));}
    public static void enable(Context c){
        config(c);
        if(LocalUpdateActivity.maintenance)throw new IllegalStateException("更新保守中");
        if(!prefs(c).edit().putBoolean("auto_start",true).commit())throw new IllegalStateException("設定保存失敗");
        try{c.startForegroundService(new Intent(c,PilotService.class));}
        catch(RuntimeException e){prefs(c).edit().putBoolean("auto_start",false).commit();throw e;}
    }
    public static void disable(Context c){
        boolean saved=prefs(c).edit().putBoolean("auto_start",false).commit();
        c.stopService(new Intent(c,PilotService.class));
        if(!saved)throw new IllegalStateException("停止設定保存失敗");
    }
    @Override public void onCreate(){
        super.onCreate();
        management=new ManagementClient(this);
        NotificationChannel ch=new NotificationChannel(CHANNEL,"TT01 常駐監視",NotificationManager.IMPORTANCE_LOW);
        getSystemService(NotificationManager.class).createNotificationChannel(ch);
    }
    @Override public int onStartCommand(Intent i,int flags,int startId){
        startForeground(ID,notification("起動確認中 / 管理接続パイロット"));
        if(!enabled(this)){stopSelf();return START_NOT_STICKY;}
        running=true;PilotStatus.info("SYS-101","常駐サービス起動");handler.removeCallbacks(poll);handler.post(poll);return START_STICKY;
    }
    private Notification notification(String message){
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,DashboardActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.pilot_icon).setContentTitle("TT01 Pilot 常駐監視").setContentText(message).setStyle(new Notification.BigTextStyle().bigText(message)).setContentIntent(open).setOngoing(true).build();
    }
    private String summary(){
        PilotConfig c=config(this);ConnectivityManager cm=getSystemService(ConnectivityManager.class);
        boolean eth=false,wifi=false,validated=false,radioEth=false;int matches=0;
        Network active=cm.getActiveNetwork();
        InetAddress dest=c.mode==PilotConfig.USB?null:PilotConfig.address(c.radio);
        for(Network n:cm.getAllNetworks()){
            NetworkCapabilities caps=cm.getNetworkCapabilities(n);if(caps==null)continue;
            boolean e=caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET),w=caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
            eth|=e;wifi|=w;
            if((c.uplink==PilotConfig.AUTO&&n.equals(active)&&(e||w))||(c.uplink==PilotConfig.ETH&&e)||(c.uplink==PilotConfig.WIFI&&w))validated|=caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
            if(dest!=null&&(e||w)){LinkProperties p=cm.getLinkProperties(n);if(p!=null)for(LinkAddress a:p.getLinkAddresses()){if(!dest.equals(a.getAddress())&&PilotConfig.sameSubnet(a.getAddress(),dest,a.getPrefixLength())){matches++;radioEth|=e;break;}}}
        }
        String radio;
        if(c.mode==PilotConfig.USB){UsbManager u=getSystemService(UsbManager.class);int count=0;if(u!=null)for(UsbDevice d:u.getDeviceList().values())if((d.getVendorId()==0x10c4&&d.getProductId()==0xea60)||d.getVendorId()==0x0c26)count++;radio="USB候補 "+count+"（識別未実行）";}
        else radio=matches==1&&(c.mode!=PilotConfig.DIRECT||radioEth)?"無線機経路候補あり（通信未実行）":"無線機経路待ち/重複";
        return "MODE "+(c.mode+1)+" / Ethernet "+(eth?"ON":"OFF")+" / Wi-Fi "+(wifi?"ON":"OFF")+" / 上位回線 "+(validated?"VALIDATED":"待機")+" / "+radio+" / 遠隔運用未統合";
    }
    @Override public IBinder onBind(Intent i){return null;}
    @Override public void onDestroy(){running=false;handler.removeCallbacks(poll);if(management!=null)management.close();worker.shutdownNow();PilotStatus.note("常駐停止");stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
}
