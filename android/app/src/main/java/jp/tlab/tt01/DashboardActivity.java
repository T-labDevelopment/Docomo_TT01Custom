package jp.tlab.tt01;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.*;

public final class DashboardActivity extends Activity{
    private TextView output;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable refresh=new Runnable(){public void run(){
        output.setText(PilotStatus.snapshot(PilotService.running)+"\n自動起動: "+(PilotService.enabled(DashboardActivity.this)?"ON":"OFF"));
        handler.postDelayed(this,1500);
    }};
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(24,16,24,16);
        TextView title=new TextView(this);title.setText("TT01 運用監視");title.setTextSize(24);l.addView(title);
        LinearLayout row=new LinearLayout(this);l.addView(row);
        button(row,"設定・登録",()->startActivity(new Intent(this,NetworkPilotActivity.class)));
        button(row,"開始",()->{try{PilotService.enable(this);}catch(Exception e){PilotStatus.error("SYS-101","常駐開始失敗 ("+e.getClass().getSimpleName()+")","接続方式と設定保存を確認");Toast.makeText(this,"接続設定を確認してください",Toast.LENGTH_LONG).show();}});
        button(row,"停止",()->{try{PilotService.disable(this);}catch(Exception e){PilotStatus.error("SYS-102","停止設定保存失敗","再起動前に自動起動OFFを確認");Toast.makeText(this,"停止設定保存失敗",Toast.LENGTH_LONG).show();}});
        LinearLayout sub=new LinearLayout(this);l.addView(sub);
        button(sub,"実機診断",()->startActivity(new Intent(this,MainActivity.class)));
        button(sub,"ローカル更新",()->startActivity(new Intent(this,LocalUpdateActivity.class)));
        if(BuildConfig.DEBUG)button(sub,"開発ログ",()->startActivity(new Intent(this,DevLogActivity.class)));
        ScrollView scroll=new ScrollView(this);output=new TextView(this);output.setTextSize(16);output.setTextIsSelectable(true);scroll.addView(output);
        l.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(l);
    }
    private void button(LinearLayout l,String s,Runnable action){Button b=new Button(this);b.setText(s);b.setOnClickListener(v->action.run());l.addView(b);}
    @Override protected void onResume(){super.onResume();handler.post(refresh);}
    @Override protected void onPause(){handler.removeCallbacks(refresh);super.onPause();}
}
