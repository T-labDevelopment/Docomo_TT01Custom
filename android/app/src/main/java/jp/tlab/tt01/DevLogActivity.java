package jp.tlab.tt01;
import android.app.Activity;
import android.content.*;
import android.os.*;
import android.graphics.Typeface;
import android.widget.*;

public final class DevLogActivity extends Activity {
    private TextView text;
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
        TextView desc=new TextView(this);desc.setText("最大240件・メモリー内のみ。認証情報・生の通信内容・音声は記録しません。");l.addView(desc);
        LinearLayout row=new LinearLayout(this);l.addView(row);
        filter=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"すべて","WARN / ERROR","ERRORのみ"});a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);filter.setAdapter(a);row.addView(filter);
        follow=new CheckBox(this);follow.setText("最新へ追従");follow.setChecked(true);row.addView(follow);
        Button copy=new Button(this);copy.setText("コピー");copy.setOnClickListener(v->{ClipboardManager cm=getSystemService(ClipboardManager.class);cm.setPrimaryClip(ClipData.newPlainText("TT01 log",DevLog.read(filter.getSelectedItemPosition())));Toast.makeText(this,"ログをコピーしました",Toast.LENGTH_SHORT).show();});row.addView(copy);
        Button clear=new Button(this);clear.setText("消去");clear.setOnClickListener(v->new android.app.AlertDialog.Builder(this).setTitle("開発ログを消去しますか？").setNegativeButton("中止",null).setPositiveButton("消去",(d,w)->{DevLog.clear();render();}).show());row.addView(clear);
        scroll=new ScrollView(this);text=new TextView(this);text.setTypeface(Typeface.MONOSPACE);text.setTextSize(15);text.setTextIsSelectable(true);scroll.addView(text);l.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(l);
    }
    private void render(){int min=filter.getSelectedItemPosition();long rev=DevLog.revision();if(rev==last&&min==lastFilter)return;last=rev;lastFilter=min;text.setText(DevLog.read(min));if(follow.isChecked())scroll.post(()->scroll.fullScroll(ScrollView.FOCUS_DOWN));}
    @Override protected void onResume(){super.onResume();handler.removeCallbacks(tick);handler.post(tick);}
    @Override protected void onPause(){handler.removeCallbacks(tick);super.onPause();}
}
