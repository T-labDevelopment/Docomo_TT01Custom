package jp.tlab.tt01;

/** Summary deliberately excludes untrusted protocol bodies and credentials. */
final class PilotStatus {
    private static String management="停止",registration="未確認",network="未確認";
    static synchronized void note(String text){DevLog.add(DevLog.Level.INFO,"SYS-INFO",text,"");}
    static synchronized void info(String code,String text){DevLog.add(DevLog.Level.INFO,code,text,"");}
    static synchronized void warn(String code,String text,String advice){DevLog.add(DevLog.Level.WARN,code,text,advice);}
    static synchronized void error(String code,String text,String advice){DevLog.add(DevLog.Level.ERROR,code,text,advice);}
    static synchronized void management(String s){if(!s.equals(management)){management=s;info("MGMT-STATE",s);}}
    static synchronized void registration(String s){if(!s.equals(registration)){registration=s;info("REG-STATE",s);}}
    static synchronized void network(String s){if(!s.equals(network)){network=s;info("NET-STATE",s);}}
    static synchronized String snapshot(boolean running){
        return "TT01 WebTRX 開発版 "+BuildConfig.VERSION_NAME+"\n常駐サービス: "+(running?"稼働":"停止")+
            "\n登録: "+registration+"\n管理サーバー: "+management+"\nネットワーク / 無線機候補: "+network+
            "\nCI-V / RX / TX / WebRTC: 遠隔運用未統合\nPTT: 制御未実装（実機状態未確認）\n更新: LAN / USB APK検証・手動適用";
    }
}
