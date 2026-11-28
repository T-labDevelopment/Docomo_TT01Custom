package jp.tlab.tt01;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.*;
import java.net.InetAddress;
import android.os.*;
import android.provider.Settings;
import android.widget.*;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.ZipFile;

/** Local-only APK intake. LAN upload is an isolated-network bench feature. */
public final class LocalUpdateActivity extends Activity{
    private static final int PICK=301;
    private static final long LIMIT=64L*1024*1024;
    private static final java.util.concurrent.atomic.AtomicBoolean processing=new java.util.concurrent.atomic.AtomicBoolean();
    private TextView state;
    private Button select,install,lan,cancelLan;
    private volatile LanUpload receiver;
    static volatile boolean maintenance;
    private boolean ownsMaintenance;
    private File staged;
    private volatile boolean closed;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);if(!maintenance){maintenance=true;ownsMaintenance=true;}LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(24,16,24,16);
        state=new TextView(this);state.setText("PC等のLANアップロードまたはUSBメモリーから署名済みAPKを選択します。先に常駐サービスを停止してください。LAN受付は隔離LAN専用の検証機能です。");l.addView(state);
        select=button(l,"USBメモリーから更新APKを選択",()->{if(!ownsMaintenance||PilotService.running||PilotService.enabled(this)){state.setText("先に運用停止・自動起動OFF");return;}
            if(processing.get()){state.setText("別の更新処理中");return;}
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/vnd.android.package-archive").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY,true);
            try{startActivityForResult(i,PICK);}catch(ActivityNotFoundException e){state.setText("ファイル選択アプリなし。ADB更新を使用してください。");}});
        lan=button(l,"PCからLANアップロード",this::chooseLan);
        cancelLan=button(l,"LAN受付を終了",()->{LanUpload r=receiver;if(r!=null)r.close();});cancelLan.setEnabled(false);
        install=button(l,"検証済みAPKを適用",this::confirm);install.setEnabled(false);
        button(l,"提供元の許可設定",()->{try{startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));}catch(ActivityNotFoundException e){state.setText("設定画面非対応");}});
        setContentView(l);
    }
    private Button button(LinearLayout l,String s,Runnable action){Button b=new Button(this);b.setText(s);b.setOnClickListener(v->action.run());l.addView(b);return b;}
    private boolean stopped(){return ownsMaintenance&&!PilotService.running&&!PilotService.enabled(this);}
    private void chooseLan(){
        if(!stopped()||processing.get()){state.setText("先に運用停止・自動起動OFF");return;}
        ConnectivityManager cm=getSystemService(ConnectivityManager.class);
        ArrayList<LinkAddress> candidates=new ArrayList<>();
        for(Network n:cm.getAllNetworks()){
            NetworkCapabilities cap=cm.getNetworkCapabilities(n);LinkProperties p=cm.getLinkProperties(n);
            if(cap==null||p==null||!(cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)||cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)))continue;
            for(LinkAddress addr:p.getLinkAddresses())if(LanUpload.privateAddress(addr.getAddress())&&addr.getPrefixLength()>=8&&addr.getPrefixLength()<=30)candidates.add(addr);
        }
        if(candidates.isEmpty()){state.setText("プライベートIPv4のLAN接続がありません");return;}
        String[] names=new String[candidates.size()];for(int i=0;i<names.length;i++)names[i]=candidates.get(i).toString();
        new AlertDialog.Builder(this).setTitle("隔離LANのIPを選択").setItems(names,(d,i)->{
            LinkAddress addr=candidates.get(i);
            new AlertDialog.Builder(this).setTitle("LANアップロード試験")
                .setMessage("HTTP通信は暗号化されません。隔離した信頼できるLANでのみ使用してください。受付は5分間、本体で適用承認が必要です。")
                .setNegativeButton("中止",null).setPositiveButton("隔離LAN確認・開始",(x,y)->startLan(addr)).show();
        }).show();
    }
    private void startLan(LinkAddress addr){
        if(!stopped()||!processing.compareAndSet(false,true))return;
        if(staged!=null){staged.delete();staged=null;}
        select.setEnabled(false);lan.setEnabled(false);install.setEnabled(false);state.setText("LAN受付準備中");PilotStatus.info("UPD-101","LAN受付開始要求（コードとURLは記録しない）");
        new Thread(()->{
            File candidate=null;String message;
            try(LanUpload upload=new LanUpload(addr.getAddress(),addr.getPrefixLength(),getCacheDir())){
                receiver=upload;
                if(closed||!stopped()||!foreground)throw new IOException("cancelled");
                runOnUiThread(()->{if(!closed){cancelLan.setEnabled(true);state.setText("PCのブラウザで http://"+upload.host()+"/ を開く\n認証コード: "+upload.code()+"\n5分以内 / HTTP・隔離LAN専用");}});
                candidate=upload.receive();
                if(closed||!stopped()||!foreground)throw new IOException("cancelled");
                message=verify(candidate);PilotStatus.info("UPD-103","LAN更新APK検証完了");
            }catch(Exception e){if(candidate!=null)candidate.delete();candidate=null;message="LAN受付終了 / 検証失敗: "+safeReason(e);PilotStatus.warn("UPD-203",message,"隔離LAN・受付期限・APK署名と版を確認");}
            finally{receiver=null;processing.set(false);}
            final File result=candidate;final String msg=message;
            runOnUiThread(()->{if(closed){if(result!=null)result.delete();return;}staged=result;state.setText(msg);select.setEnabled(true);lan.setEnabled(true);cancelLan.setEnabled(false);install.setEnabled(result!=null);});
        },"local-lan-upload").start();
    }
    private volatile boolean foreground;
    @Override protected void onResume(){super.onResume();foreground=true;}
    @Override protected void onPause(){foreground=false;LanUpload r=receiver;if(r!=null)r.close();super.onPause();}
    private String safeReason(Exception e){
        String m=e.getMessage();
        if(e instanceof IOException&&Arrays.asList("package/version mismatch","signature mismatch","minSdk mismatch","ABI mismatch","cancel/size","open","expired/cancelled","cancelled","request limit").contains(m))return m;
        return e.getClass().getSimpleName();
    }
    private long version(PackageInfo p){return Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode;}
    @SuppressWarnings("deprecation")
    private String verify(File file)throws Exception{
        PackageManager pm=getPackageManager();
        PackageInfo incoming=pm.getPackageArchiveInfo(file.getAbsolutePath(),PackageManager.GET_SIGNATURES);
        PackageInfo current=pm.getPackageInfo(getPackageName(),PackageManager.GET_SIGNATURES);
        if(incoming==null||!getPackageName().equals(incoming.packageName)||version(incoming)<=version(current))throw new IOException("package/version mismatch");
        if(incoming.signatures==null||current.signatures==null||incoming.signatures.length==0||
            !new HashSet<>(Arrays.asList(incoming.signatures)).equals(new HashSet<>(Arrays.asList(current.signatures))))throw new IOException("signature mismatch");
        if(incoming.applicationInfo==null||incoming.applicationInfo.minSdkVersion>Build.VERSION.SDK_INT)throw new IOException("minSdk mismatch");
        boolean hasNative=false,arm=false;
        try(ZipFile zip=new ZipFile(file)){
            Enumeration<? extends java.util.zip.ZipEntry> entries=zip.entries();
            while(entries.hasMoreElements()){String n=entries.nextElement().getName();if(n.startsWith("lib/")&&n.endsWith(".so")){hasNative=true;if(n.startsWith("lib/armeabi-v7a/"))arm=true;}}
        }
        if(hasNative&&(!arm||!Arrays.asList(Build.SUPPORTED_ABIS).contains("armeabi-v7a")))throw new IOException("ABI mismatch");
        MessageDigest md=MessageDigest.getInstance("SHA-256");try(InputStream in=new FileInputStream(file)){byte[] b=new byte[16384];int n;while((n=in.read(b))!=-1)md.update(b,0,n);}
        StringBuilder hex=new StringBuilder();for(byte b:md.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));
        return "更新候補 "+incoming.versionName+" / "+version(incoming)+"\nパッケージ・署名者・版・ABI確認\nSHA-256 "+hex+"\n最終署名検証はAndroidインストーラーが実施します。";
    }
    @Override protected void onActivityResult(int req,int result,Intent data){
        super.onActivityResult(req,result,data);
        if(req!=PICK||result!=RESULT_OK||data==null||data.getData()==null||!stopped()||!processing.compareAndSet(false,true))return;
        select.setEnabled(false);lan.setEnabled(false);install.setEnabled(false);Uri uri=data.getData();if(staged!=null){staged.delete();staged=null;}
        new Thread(()->{
            File file=null;String message;
            try{
                file=File.createTempFile("tt01-update-",".apk",getCacheDir());
                try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(file)){
                    if(in==null)throw new IOException("open");byte[] b=new byte[16384];long total=0;int n;
                    while((n=in.read(b))!=-1){if(closed||!stopped()||(total+=n)>LIMIT)throw new IOException("cancel/size");out.write(b,0,n);}
                }
                message=verify(file);PilotStatus.info("UPD-102","USB/ローカル更新APK検証完了");
            }catch(Exception e){if(file!=null)file.delete();file=null;message="検証失敗: "+safeReason(e);PilotStatus.error("UPD-202",message,"同一署名の新しいTT01 APK・容量・USBを確認");}
            final File candidate=file;final String msg=message;processing.set(false);
            runOnUiThread(()->{if(closed){if(candidate!=null)candidate.delete();return;}staged=candidate;state.setText(msg);select.setEnabled(true);lan.setEnabled(true);install.setEnabled(staged!=null);});
        },"local-apk-check").start();
    }
    private void confirm(){
        if(staged==null||!stopped()){state.setText("停止状態を確認");return;}
        if(!getPackageManager().canRequestPackageInstalls()){state.setText("先に提供元の許可設定を確認してください。");return;}
        new AlertDialog.Builder(this).setTitle("ローカル更新").setMessage("現在の登録情報を保持して上書きします。Android標準の確認画面で承認してください。").setNegativeButton("中止",null).setPositiveButton("適用",(d,w)->apply()).show();
    }
    private void apply(){
        if(staged==null||!stopped()||!processing.compareAndSet(false,true))return;
        File file=staged;staged=null;select.setEnabled(false);lan.setEnabled(false);install.setEnabled(false);
        new Thread(()->{
            PackageInstaller pi=getPackageManager().getPackageInstaller();int id=-1;boolean committed=false;
            try{
                verify(file);if(closed||!stopped())throw new IOException("not stopped");
                PackageInstaller.SessionParams params=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                params.setAppPackageName(getPackageName());params.setSize(file.length());id=pi.createSession(params);
                try(PackageInstaller.Session session=pi.openSession(id);InputStream in=new FileInputStream(file);OutputStream out=session.openWrite("base.apk",0,file.length())){
                    byte[] b=new byte[16384];int n;while((n=in.read(b))!=-1){if(closed||!stopped())throw new IOException("cancelled");out.write(b,0,n);}session.fsync(out);
                }
                if(closed||!stopped())throw new IOException("cancelled");
                Intent intent=new Intent(this,UpdateResultReceiver.class).setAction("jp.tlab.tt01.UPDATE_RESULT");
                PendingIntent pending=PendingIntent.getBroadcast(this,id,intent,PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0));
                try(PackageInstaller.Session session=pi.openSession(id)){session.commit(pending.getIntentSender());committed=true;PilotStatus.info("UPD-104","標準インストーラーへ更新APK引き渡し");}
                runOnUiThread(()->{if(!closed)state.setText("Androidインストーラーへ引き渡し済み。確認画面に従ってください。");});
            }catch(Exception e){PilotStatus.error("UPD-204","更新適用失敗 ("+e.getClass().getSimpleName()+")","提供元許可・署名・空き容量・停止状態を確認");runOnUiThread(()->{if(!closed)state.setText("更新適用失敗: "+e.getClass().getSimpleName());});}
            finally{if(!committed&&id>=0)try{pi.abandonSession(id);}catch(Exception ignored){}file.delete();processing.set(false);runOnUiThread(()->{if(!closed){select.setEnabled(true);lan.setEnabled(true);}});}
        },"local-apk-install").start();
    }
    @Override protected void onDestroy(){closed=true;LanUpload r=receiver;if(r!=null)r.close();if(staged!=null)staged.delete();if(ownsMaintenance)maintenance=false;super.onDestroy();}
}
