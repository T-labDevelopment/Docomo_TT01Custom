package jp.tlab.tt01;
import android.content.*;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

/** Explicit, non-exported PackageInstaller result receiver. */
public final class UpdateResultReceiver extends BroadcastReceiver{
    @Override public void onReceive(Context c,Intent i){
        if(!"jp.tlab.tt01.UPDATE_RESULT".equals(i.getAction()))return;
        int status=i.getIntExtra(PackageInstaller.EXTRA_STATUS,PackageInstaller.STATUS_FAILURE);
        if(status==PackageInstaller.STATUS_PENDING_USER_ACTION){
            PilotStatus.info("UPD-104","インストーラーの利用者承認待ち");
            Intent confirm=i.getParcelableExtra(Intent.EXTRA_INTENT);
            if(confirm!=null)try{c.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}catch(RuntimeException e){Toast.makeText(c,"更新承認画面起動失敗",Toast.LENGTH_LONG).show();}
        }else {if(status==PackageInstaller.STATUS_SUCCESS)PilotStatus.info("UPD-105","更新完了");else PilotStatus.error("UPD-205","Androidインストーラー結果 "+status,"署名・提供元許可・空き容量・版を確認");Toast.makeText(c,status==PackageInstaller.STATUS_SUCCESS?"更新完了":"更新失敗 / "+status,Toast.LENGTH_LONG).show();}
    }
}
