package jp.tlab.tt01;
import java.nio.charset.StandardCharsets;
public final class LogReportTest {
    private static void check(boolean v){if(!v)throw new AssertionError();}
    public static void main(String[] args){
        DevLog.clear();
        DevLog.add(DevLog.Level.INFO,"REG-102","登録完了","");
        DevLog.add(DevLog.Level.WARN,"RAD-201","USB未認識","ケーブル確認");
        DevLog.add(DevLog.Level.ERROR,"MGMT-201","接続失敗","時刻確認");
        String report=LogReport.format("test",13,"2026-11-28 23:00:00 +0900","8.0",26,"[armeabi-v7a]","4.9",true,"状態: 未接続",DevLog.read(0));
        check(report.contains("TT01-LOG/1"));check(report.contains("versionCode 13"));check(report.contains("API 26"));check(report.contains("armeabi-v7a"));check(report.contains("自動起動: ON"));
        check(report.contains("REG-102")&&report.contains("RAD-201")&&report.contains("MGMT-201")&&report.contains("対処: 時刻確認"));
        check(new String(report.getBytes(StandardCharsets.UTF_8),StandardCharsets.UTF_8).equals(report));
        check(report.endsWith("=== END ===\n"));
        DevLog.clear();
        check(LogReport.format("test",13,"now","8",26,"arm","4.9",false,"停止",DevLog.read(0)).contains("該当ログなし"));
        System.out.println("LogReport tests PASS");
    }
}
