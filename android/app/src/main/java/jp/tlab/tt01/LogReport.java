package jp.tlab.tt01;

/** Plain UTF-8 report layout. Inputs must be sanitized status and DevLog snapshots. */
final class LogReport {
    private LogReport(){}
    static String format(String version,int versionCode,String timestamp,String android,int api,
                         String abis,String kernel,boolean autoStart,String status,String log){
        return "TT01 WebTRX 開発検証ログ\n"+
            "形式: TT01-LOG/1\n"+
            "保存日時: "+timestamp+"\n"+
            "アプリ: "+version+" / versionCode "+versionCode+"\n"+
            "Android: "+android+" / API "+api+"\n"+
            "ABI: "+abis+"\n"+
            "Kernel: "+kernel+"\n"+
            "自動起動: "+(autoStart?"ON":"OFF")+"\n"+
            "保持範囲: 現在のプロセスの直近最大240件（全レベル）\n"+
            "注意: 再起動前のログなし。認証情報、生の通信、音声は含まない。\n"+
            "\n=== 現在の状態 ===\n"+status+"\n"+
            "\n=== 開発ログ INFO / WARN / ERROR ===\n"+log+
            "\n=== END ===\n";
    }
}
