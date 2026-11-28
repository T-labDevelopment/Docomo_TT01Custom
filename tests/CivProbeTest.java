package jp.tlab.tt01;
import java.util.Arrays;
public final class CivProbeTest {
    static byte[] b(int... v){byte[] a=new byte[v.length];for(int i=0;i<v.length;i++)a[i]=(byte)v[i];return a;}
    static void eq(int a,int b){if(a!=b)throw new AssertionError(a+" != "+b);}
    public static void main(String[] args){
        if(!Arrays.equals(CivProbe.request(0x94),b(0xfe,0xfe,0x94,0xe0,0x19,0,0xfd)))throw new AssertionError("request");
        byte[] ok=b(0xfe,0xfe,0xe0,0x94,0x19,0,0x94,0xfd);
        CivProbe.Parser p=new CivProbe.Parser(0x94);
        eq(p.accept(CivProbe.request(0x94),7),-1);
        eq(p.accept(Arrays.copyOf(ok,4),4),-1);
        eq(p.accept(Arrays.copyOfRange(ok,4,8),4),0x94);
        eq(p.accept(b(0xfe,0xfe,0xe0,0x98,0x19,0,0x98,0xfd),8),-1);
        eq(p.accept(b(0xfe,0xfe,0xe0,0x94,0xfb,0xfd),6),-1);
        eq(p.accept(b(0xfe,0xfe,0xe0,0x94,0x19,0,0,0xfd),8),-1);
        byte[] junk=new byte[100];junk[0]=(byte)0xfe;junk[1]=(byte)0xfe;
        eq(p.accept(junk,junk.length),-1);eq(p.accept(ok,8),0x94);
        try{CivProbe.request(0xe0);throw new AssertionError("invalid address");}catch(IllegalArgumentException expected){}
        System.out.println("CI-V tests PASS");
    }
}
