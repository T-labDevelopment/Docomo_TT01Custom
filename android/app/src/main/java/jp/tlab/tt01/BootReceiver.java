package jp.tlab.tt01;
import android.content.*;
import android.util.Log;
public final class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){
        if(Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())&&PilotService.enabled(c)){
            try{c.startForegroundService(new Intent(c,PilotService.class));}
            catch(RuntimeException e){Log.e("TT01Pilot","boot start failed",e);}
        }
    }
}
