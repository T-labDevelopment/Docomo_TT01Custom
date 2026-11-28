package jp.tlab.tt01;
import android.content.*;
import android.util.Log;
public final class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){
        if(Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())&&PilotService.enabled(c)){
            try{c.startForegroundService(new Intent(c,PilotService.class));}
            catch(RuntimeException e){PilotStatus.error("SYS-301","電源投入後の起動失敗 ("+e.getClass().getSimpleName()+")","自動起動設定・メーカー側の常駐制限を確認");}
        }
    }
}
