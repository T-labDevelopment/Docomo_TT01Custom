package jp.tlab.tt01;
import android.app.Activity;
import android.content.*;
import android.os.*;
import android.graphics.Typeface;
import android.net.Uri;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;
import android.widget.*;

public final class DevLogActivity extends Activity {
    private static final int SAVE_LOG=502, AUTO_TREE=503;
    private TextView text,saveStatus,autoStatus;
    private Button save;
    private static final java.util.concurrent.atomic.AtomicBoolean writing=new java.util.concurrent.atomic.AtomicBoolean();
    private ScrollView scroll;
    private Spinner filter;
    private CheckBox follow;
    private long last=-1;
    private int lastFilter=-1;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable tick=new Runnable(){public void run(){render();handler.postDelayed(this,750);}};
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(24,16,24,16);
        TextView title=new TextView(this);title.setText("開発ログ / TT01 v"+BuildConfig.VERSION_NAME);title.setTextSize(24);l.addView(title);
        TextView desc=new TextView(this);desc.setText("最大240件。USBに全ログを保存可能。認証情報・生の通信内容・音声は記録しません。");l.addView(desc);
        LinearLayout row=new LinearLayout(this);l.addView(row);
        filter=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"すべて","WARN / ERROR","ERRORのみ"});a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);filter.setAdapter(a);row.addView(filter);
        follow=new CheckBox(this);follow.setText("最新へ追従");follow.setChecked(true);row.addView(follow);
        Button copy=new Button(this);copy.setText("コピー");copy.setOnClickListener(v->{ClipboardManager cm=getSystemService(ClipboardManager.class);cm.setPrimaryClip(ClipData.newPlainText("TT01 log",DevLog.read(filter.getSelectedItemPosition())));Toast.makeText(this,"ログをコピーしました",Toast.LENGTH_SHORT).show();});row.addView(copy);
        Button clear=new Button(this);clear.setText("消去");clear.setOnClickListener(v->new android.app.AlertDialog.Builder(this).setTitle("開発ログを消去しますか？").setNegativeButton("中止",null).setPositiveButton("消去",(d,w)->{DevLog.clear();render();}).show());row.addView(clear);
        LinearLayout exportRow=new LinearLayout(this);l.addView(exportRow);
        save=new Button(this);save.setText("USBメモリーにログ保存");save.setOnClickListener(v->chooseSave());exportRow.addView(save);
        if(BuildConfig.DEBUG){
            Button auto=new Button(this);auto.setText("自動記録USB保存先（初回のみ）");auto.setOnClickListener(v->chooseTree());exportRow.addView(auto);
            autoStatus=new TextView(this);autoStatus.setText(AutoJournal.status());l.addView(autoStatus);
        }
        saveStatus=new TextView(this);saveStatus.setText("全レベルのログをUTF-8テキストで出力");l.addView(saveStatus);
        scroll=new ScrollView(this);text=new TextView(this);text.setTypeface(Typeface.MONOSPACE);text.setTextSize(15);text.setTextIsSelectable(true);scroll.addView(text);l.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(l);
    }
    private void chooseTree(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION|Intent.FLAG_GRANT_PREFIX_URI_PERMISSION)
            .putExtra(Intent.EXTRA_LOCAL_ONLY,true);
        try{startActivityForResult(i,AUTO_TREE);}
        catch(ActivityNotFoundException|SecurityException e){saveStatus.setText("自動保存先を選択できません。内部自動記録は継続します。");}
    }
    private void chooseSave(){
        if(writing.get())return;
        String stamp=new SimpleDateFormat("yyyyMMdd_HHmmss",Locale.ROOT).format(new Date());
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("text/plain").putExtra(Intent.EXTRA_TITLE,"TT01_Log_v"+BuildConfig.VERSION_NAME+"_"+stamp+".txt")
            .putExtra(Intent.EXTRA_LOCAL_ONLY,true);
        try{startActivityForResult(i,SAVE_LOG);}
        catch(ActivityNotFoundException|SecurityException e){
            saveStatus.setText("USB保存画面を開けません。メーカーのファイル管理機能を確認してください。コピー機能も使用できます。");
            PilotStatus.warn("LOG-201","保存先選択画面を開けない","USB認識・Android文書プロバイダーを確認");
        }
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==AUTO_TREE){
            if(result==RESULT_OK&&data!=null&&data.getData()!=null)try{
                AutoJournal.selectTree(this,data.getData(),data.getFlags());
                saveStatus.setText("自動保存先を設定しました。以後の操作は不要です。");
            }catch(Exception e){saveStatus.setText("USB保存先設定失敗。USB/SDのフォルダーと権限を確認してください。内部記録は継続します。");}
            return;
        }
        if(request!=SAVE_LOG||result!=RESULT_OK||data==null||data.getData()==null)return;
        if(!writing.compareAndSet(false,true)){saveStatus.setText("別のログ保存処理中");return;}
        final Uri dest=data.getData();
        // Snapshot is taken at explicit export, not at upload or process startup.
        // Do not include device IDs, SSID, IP addresses, raw system dumps or raw exception messages.
        final String report=LogReport.format(
            BuildConfig.VERSION_NAME,BuildConfig.VERSION_CODE,
            new SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z",Locale.ROOT).format(new Date()),
            Build.VERSION.RELEASE,Build.VERSION.SDK_INT,Arrays.toString(Build.SUPPORTED_ABIS),
            System.getProperty("os.version","unknown"),
            PilotService.enabled(this),PilotStatus.snapshot(PilotService.running),DevLog.read(0));
        save.setEnabled(false);saveStatus.setText("ログ保存中");
        new Thread(()->{
            try(OutputStream out=getContentResolver().openOutputStream(dest,"w")){
                if(out==null)throw new java.io.IOException("open failed");
                out.write(report.getBytes(StandardCharsets.UTF_8));out.flush();
                // Report success only after stream close below.
            }catch(Exception e){
                PilotStatus.error("LOG-202","ログ保存失敗 ("+e.getClass().getSimpleName()+")","USB空き容量・書込み権限・抜き差しを確認");
                writing.set(false);
                runOnUiThread(()->{if(!isDestroyed()){save.setEnabled(true);saveStatus.setText("保存失敗。空き容量・USB接続・権限を確認してください。不完全なファイルは削除してください。");}});
                return;
            }
            PilotStatus.info("LOG-101","開発ログをファイルへ保存");
            writing.set(false);
            runOnUiThread(()->{if(!isDestroyed()){save.setEnabled(true);saveStatus.setText("保存完了。USBメモリー内のTXTをPCからチャットに添付してください。");}});
        },"log-export").start();
    }
    private void render(){if(autoStatus!=null)autoStatus.setText(AutoJournal.status());int min=filter.getSelectedItemPosition();long rev=DevLog.revision();if(rev==last&&min==lastFilter)return;last=rev;lastFilter=min;text.setText(DevLog.read(min));if(follow.isChecked())scroll.post(()->scroll.fullScroll(ScrollView.FOCUS_DOWN));}
    @Override protected void onResume(){super.onResume();handler.removeCallbacks(tick);handler.post(tick);}
    @Override protected void onPause(){handler.removeCallbacks(tick);super.onPause();}
}
