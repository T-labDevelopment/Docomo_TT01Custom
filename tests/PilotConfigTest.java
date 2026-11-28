package jp.tlab.tt01;
public final class PilotConfigTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    static void bad(String s){try{PilotConfig.address(s);throw new AssertionError(s);}catch(IllegalArgumentException expected){}}
    public static void main(String[] args){
        check(new PilotConfig(1,1,"192.168.77.2").uplink==2);
        check(new PilotConfig(2,1,"").radio.isEmpty());
        check(new PilotConfig(0,0,"192.168.1.10").radio.equals("192.168.1.10"));
        check(PilotConfig.sameSubnet(PilotConfig.address("192.168.77.1"),PilotConfig.address("192.168.77.2"),24));
        check(!PilotConfig.sameSubnet(PilotConfig.address("192.168.77.1"),PilotConfig.address("192.168.78.2"),24));
        check(PilotConfig.sameSubnet(PilotConfig.address("10.0.0.1"),PilotConfig.address("10.0.127.255"),17));
        check(!PilotConfig.sameSubnet(PilotConfig.address("10.0.0.1"),PilotConfig.address("10.0.128.1"),17));
        for(String s:new String[]{"localhost","192.168.1.256","127.0.0.1","224.0.0.1","192.168.01.2","1.2.3","0.0.0.0"})bad(s);
        System.out.println("PilotConfig tests PASS");
    }
}
