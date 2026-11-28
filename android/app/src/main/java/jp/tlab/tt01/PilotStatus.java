package jp.tlab.tt01;
import java.util.ArrayDeque;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Process-local bounded, sanitized event log. Never accepts protocol payloads. */
final class PilotStatus {
    private static String management="停止",registration="未確認",network="未確認";
    private static final ArrayDeque<String> log=new ArrayDeque<>();
    static synchronized void note(String text){
        String entry=new SimpleDateFormat("HH:mm:ss",Locale.JAPAN).format(new Date())+" "+text;
        if(log.size()>=80)log.removeFirst();log.addLast(entry);
    }
    static synchronized void management(String s){if(!s.equals(management)){management=s;note("管理: "+s);}}
    static synchronized void registration(String s){if(!s.equals(registration)){registration=s;note("登録: "+s);}}
    static synchronized void network(String s){network=s;}
    static synchronized String snapshot(boolean running){
        StringBuilder b=new StringBuilder("TT01 WebTRX Pilot "+BuildConfig.VERSION_NAME+"\n")
            .append("常駐サービス: ").append(running?"稼働":"停止").append('\n')
            .append("登録: ").append(registration).append('\n').append("管理サーバー: ").append(management).append('\n')
            .append("ネットワーク / 無線機候補: ").append(network).append('\n')
            .append("CI-V / RX / TX / WebRTC: 遠隔運用未統合\nPTT: 制御未実装（実機状態未確認）\n")
            .append("更新: LAN/USB APK検証 / 手動適用\n\n動作ログ（最大80件）\n");
        for(String line:log)b.append(line).append('\n');
        return b.toString();
    }
}
