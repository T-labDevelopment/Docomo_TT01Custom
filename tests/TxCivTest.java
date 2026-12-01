package jp.tlab.tt01;
import java.util.Arrays;
public final class TxCivTest{
    static void ok(boolean b){if(!b)throw new AssertionError();}
    static byte[] parse(int... a){TxCiv.Parser p=new TxCiv.Parser();byte[] result=null;for(int x:a){byte[] b=p.accept(x);if(b!=null)result=b;}return result;}
    public static void main(String[] args){
        ok(Arrays.equals(TxCiv.ptt(true),new byte[]{(byte)254,(byte)254,(byte)164,(byte)224,28,0,1,(byte)253}));
        ok(TxCiv.ptt(false)[6]==0);
        ok(TxCiv.model(parse(254,254,224,164,25,0,164,253)));
        ok(TxCiv.tx(parse(254,254,224,164,28,0,1,253)));
        ok(TxCiv.rx(parse(254,254,224,164,28,0,0,253)));
        ok(parse(254,254,164,224,28,0,1,253)==null);
        ok(TxCiv.power(parse(254,254,224,164,20,10,0,0x25,253))==25);
        ok(TxCiv.power(new byte[]{20,10,2,0x55})==255);
        ok(TxCiv.power(new byte[]{20,10,0,0x2a})==-1);
        ok(TxCiv.power(new byte[]{20,10,2,0x56})==-1);
        ok(TxCiv.fm(new byte[]{4,5,1}));ok(!TxCiv.fm(new byte[]{4,1,1}));
        System.out.println("TxCiv tests PASS");
    }
}
