package jp.tlab.tt01;
public final class DevLogTest{
    private static void ok(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        DevLog.clear();long r=DevLog.revision();
        DevLog.add(DevLog.Level.INFO,"TEST-INFO","info","");
        DevLog.add(DevLog.Level.WARN,"TEST-WARN","warn","help");
        DevLog.add(DevLog.Level.ERROR,"TEST-ERROR","error","fix");
        ok(DevLog.revision()==r+3);ok(DevLog.read(0).contains("TEST-INFO"));ok(!DevLog.read(1).contains("TEST-INFO"));ok(DevLog.read(1).contains("TEST-WARN"));ok(!DevLog.read(2).contains("TEST-WARN"));ok(DevLog.read(2).contains("fix"));
        for(int i=0;i<250;i++)DevLog.add(DevLog.Level.INFO,"T"+i+"X","entry","");
        ok(!DevLog.read(0).contains("TEST-ERROR"));ok(DevLog.read(0).contains("T249X"));ok(DevLog.read(0).split("\n").length==240);
        DevLog.clear();ok(DevLog.read(0).contains("該当ログなし"));
        System.out.println("DevLog tests PASS");
    }
}
