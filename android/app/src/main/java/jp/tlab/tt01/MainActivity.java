package jp.tlab.tt01;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.*;
import android.hardware.usb.*;
import android.media.*;
import android.net.*;
import android.os.*;
import android.view.WindowManager;
import android.widget.*;
import java.io.*;
import java.util.*;

/** Non-transmitting Android 8 bench utility. No proprietary protocol implementation. */
public final class MainActivity extends Activity {
    private static final String USB_PERMISSION = "jp.tlab.tt01.USB_PERMISSION";
    private TextView output;
    private UsbManager usb;
    private File core;
    private java.lang.Process child;
    private boolean starting;
    private boolean active = true;
    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { refresh(); }
    };
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        usb = (UsbManager)getSystemService(USB_SERVICE);
        core = new File(getApplicationInfo().nativeLibraryDir, "libwebtrx_exec.so");
        LinearLayout base = new LinearLayout(this); base.setOrientation(LinearLayout.VERTICAL); base.setPadding(24,16,24,16);
        TextView title = new TextView(this); title.setText("TT01 WebTRX Pilot "+BuildConfig.VERSION_NAME+" / 実機評価"); title.setTextSize(24); base.addView(title);
        LinearLayout bar = new LinearLayout(this); base.addView(bar);
        button(bar,"再調査",this::refresh); button(bar,"USB許可",this::chooseUsb);
        button(bar,"起動試験",this::confirmLaunch); button(bar,"停止",this::stopCore);
        button(base,"接続方式・ネットワーク設定",()->{if(child!=null&&child.isAlive()){Toast.makeText(this,"先にコアを停止",Toast.LENGTH_SHORT).show();return;}startActivity(new Intent(this,NetworkPilotActivity.class));});
        button(base,"常駐監視を停止（自動起動もOFF）",()->{PilotService.disable(this);refresh();});
        button(base,"無線機・USB音声評価",()->{ if(child!=null&&child.isAlive()) { Toast.makeText(this,"先にコアを停止",Toast.LENGTH_SHORT).show(); return; } startActivity(new Intent(this,RadioLabActivity.class)); });
        ScrollView scroll = new ScrollView(this); output = new TextView(this); output.setTextSize(16);
        output.setTextIsSelectable(true); scroll.addView(output); base.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(base);
        IntentFilter f = new IntentFilter(USB_PERMISSION); f.addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED); f.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED);
        if(Build.VERSION.SDK_INT>=33) registerReceiver(receiver,f,Context.RECEIVER_NOT_EXPORTED); else registerReceiver(receiver,f); refresh();
    }
    private void button(LinearLayout row,String label,Runnable action) { Button b=new Button(this); b.setText(label); b.setOnClickListener(v->action.run()); row.addView(b); }
    private void refresh() {
        StringBuilder s=new StringBuilder();
        s.append("Android ").append(Build.VERSION.RELEASE).append(" / API ").append(Build.VERSION.SDK_INT)
         .append("\nABI: ").append(Arrays.toString(Build.SUPPORTED_ABIS)).append("\nKernel: ").append(System.getProperty("os.version"));
        ConnectivityManager cm=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
        Network n=cm.getActiveNetwork(); NetworkCapabilities cap=n==null?null:cm.getNetworkCapabilities(n);
        s.append("\nNetwork: ").append(cap==null?"なし":cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)?"Ethernet":cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)?"Wi-Fi":"その他");
        s.append("\nInternet validated: ").append(cap!=null && cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED));
        s.append("\n\nUSB devices (VID:PID / permission / interface class):\n");
        if (usb!=null) for (UsbDevice d:usb.getDeviceList().values()) {
            s.append(String.format(Locale.ROOT,"%04x:%04x / %s /",d.getVendorId(),d.getProductId(),usb.hasPermission(d)));
            for(int i=0;i<d.getInterfaceCount();i++) { UsbInterface u=d.getInterface(i); s.append(' ').append(u.getInterfaceClass()).append(':').append(u.getInterfaceSubclass()); }
            s.append('\n');
        }
        s.append("\nAudioPolicy routes (enumeration only):\n");
        AudioManager am=(AudioManager)getSystemService(AUDIO_SERVICE);
        if(am!=null) for(AudioDeviceInfo a:am.getDevices(AudioManager.GET_DEVICES_INPUTS | AudioManager.GET_DEVICES_OUTPUTS)) {
            s.append(a.isSource()?"IN ":"").append(a.isSink()?"OUT ":"").append("type=").append(a.getType()).append(" ").append(a.getProductName()).append(" rates=").append(Arrays.toString(a.getSampleRates())).append('\n');
        }
        s.append("\n常駐監視: ").append(PilotService.running?"稼働中":"停止").append(" / 自動起動: ").append(PilotService.enabled(this)?"ON":"OFF");
        s.append("\nOfficial Android ARM32 core: ").append(core.isFile()?"同梱あり（適合未検証）":"未同梱");
        s.append("\nProcess: ").append(starting?"starting":child!=null&&child.isAlive()?"running":"stopped");
        s.append("\n作業領域: ").append(getFilesDir()).append("\n起動試験は無線機を外した状態で実施。USB許可はネイティブコアへのFD受け渡しを保証しません。");
        output.setText(s);
    }
    private void chooseUsb() {
        if(usb==null) return;
        ArrayList<UsbDevice> ds=new ArrayList<>(usb.getDeviceList().values());
        if(ds.isEmpty()){Toast.makeText(this,"USB機器なし",Toast.LENGTH_SHORT).show();return;}
        String[] names=new String[ds.size()]; for(int i=0;i<ds.size();i++) names[i]=String.format(Locale.ROOT,"%04x:%04x",ds.get(i).getVendorId(),ds.get(i).getProductId());
        new AlertDialog.Builder(this).setTitle("許可する機器（通信しません）").setItems(names,(dialog,i)->{
            Intent intent=new Intent(USB_PERMISSION).setPackage(getPackageName());
            PendingIntent pi=PendingIntent.getBroadcast(this,0,intent,PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0));
            usb.requestPermission(ds.get(i),pi);
        }).show();
    }
    private void confirmLaunch() {
        if(!core.isFile()){Toast.makeText(this,"公式ARM32 Androidコアが必要",Toast.LENGTH_LONG).show();return;}
        if(starting || child!=null&&child.isAlive()) return;
        new AlertDialog.Builder(this).setTitle("起動試験のみ").setMessage("無線機をすべて切り離し、LAN経由の無線機も停止してください。送信安全性は未検証です。公式コアは設定済みならネットワークへ接続する可能性があります。").setNegativeButton("中止",null).setPositiveButton("切離し確認・起動",(d,w)->launch()).show();
    }
    private void launch() {
        if(!active || starting || child!=null&&child.isAlive()) return;
        starting=true;
        try {
            File dir=new File(getFilesDir(),"server"); if(!dir.isDirectory()&&!dir.mkdirs()) throw new IOException("mkdir failed");
            ProcessBuilder pb=new ProcessBuilder(core.getAbsolutePath()); pb.directory(dir); pb.environment().put("HOME",dir.getAbsolutePath()); pb.redirectErrorStream(true); pb.redirectOutput(new File(dir,"bench.log"));
            child=pb.start(); final java.lang.Process p=child;
            new Thread(()->{try{p.waitFor();}catch(InterruptedException e){Thread.currentThread().interrupt();} runOnUiThread(()->{if(active&&child==p){child=null;refresh();}});},"core-wait").start();
        } catch(IOException e){Toast.makeText(this,e.toString(),Toast.LENGTH_LONG).show();}
        finally {starting=false;refresh();}
    }
    private void stopCore(){ if(child!=null&&child.isAlive()) child.destroy(); refresh(); }
    @Override protected void onStop(){super.onStop();stopCore();} // bench only, no headless or boot auto-start
    @Override protected void onDestroy(){active=false;unregisterReceiver(receiver);if(child!=null&&child.isAlive()) child.destroyForcibly();super.onDestroy();}
}
