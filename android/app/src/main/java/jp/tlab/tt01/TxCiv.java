package jp.tlab.tt01;
import java.util.Arrays;
/** Fixed IC-705 bench CI-V messages; no arbitrary remote write API. */
final class TxCiv {
    static final int RADIO=0xa4, HOST=0xe0;
    static byte[] frame(int... command){
        byte[] a=new byte[5+command.length];a[0]=a[1]=(byte)0xfe;a[2]=(byte)RADIO;a[3]=(byte)HOST;
        for(int i=0;i<command.length;i++)a[i+4]=(byte)command[i];a[a.length-1]=(byte)0xfd;return a;
    }
    static byte[] ptt(boolean on){return frame(0x1c,0,on?1:0);}
    static int power(byte[] b){
        if(b==null||b.length!=4||b[0]!=0x14||b[1]!=0x0a)return -1;
        int hi=b[2]&255,lo=b[3]&255;
        if(hi>2||(lo>>4)>9||(lo&15)>9)return -1;
        int n=hi*100+(lo>>4)*10+(lo&15);return n<=255?n:-1;
    }
    static boolean rx(byte[] b){return Arrays.equals(b,new byte[]{0x1c,0,0});}
    static boolean tx(byte[] b){return Arrays.equals(b,new byte[]{0x1c,0,1});}
    static boolean model(byte[] b){return Arrays.equals(b,new byte[]{0x19,0,(byte)0xa4});}
    static boolean fm(byte[] b){return b!=null&&b.length==3&&b[0]==4&&b[1]==5&&b[2]>=1&&b[2]<=3;}
    static final class Parser{
        private final byte[] buffer=new byte[64];private int n;
        byte[] accept(int v){
            v&=255;
            if(v==0xfe){if(n==1){buffer[n++]=(byte)v;}else if(n!=2){buffer[0]=(byte)v;n=1;}return null;}
            if(n<2||n>=buffer.length){n=0;return null;}
            buffer[n++]=(byte)v;
            if(v!=0xfd)return null;
            byte[] out=null;if(n>=6&&(buffer[2]&255)==HOST&&(buffer[3]&255)==RADIO)out=Arrays.copyOfRange(buffer,4,n-1);
            n=0;return out;
        }
    }
}
