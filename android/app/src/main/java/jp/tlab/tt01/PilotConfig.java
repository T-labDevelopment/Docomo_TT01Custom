package jp.tlab.tt01;
import java.net.InetAddress;
import java.net.UnknownHostException;

/** Pure Java configuration validation; no DNS lookups for radio address. */
public final class PilotConfig {
    public static final int LAN=0,DIRECT=1,USB=2,AUTO=0,ETH=1,WIFI=2;
    public final int mode,uplink;
    public final String radio;
    public PilotConfig(int mode,int uplink,String radio){
        if(mode<0||mode>2||uplink<0||uplink>2)throw new IllegalArgumentException("mode");
        this.mode=mode;this.uplink=mode==DIRECT?WIFI:uplink;
        this.radio=mode==USB?"":address(radio).getHostAddress();
    }
    public static InetAddress address(String s){
        String[] fields=s.trim().split("\\.",-1);
        if(fields.length!=4)throw new IllegalArgumentException("IPv4 required");
        byte[] bytes=new byte[4];
        for(int i=0;i<4;i++){
            if(!fields[i].matches("0|[1-9][0-9]{0,2}"))throw new IllegalArgumentException("IPv4 format");
            int n=Integer.parseInt(fields[i]);if(n>255)throw new IllegalArgumentException("IPv4 range");
            bytes[i]=(byte)n;
        }
        int first=bytes[0]&255;
        if(first==0||first==127||first>=224)throw new IllegalArgumentException("unicast IPv4 required");
        try{return InetAddress.getByAddress(bytes);}catch(UnknownHostException e){throw new IllegalArgumentException(e);}
    }
    public static boolean sameSubnet(InetAddress a,InetAddress b,int prefix){
        byte[] x=a.getAddress(),y=b.getAddress();
        if(x.length!=4||y.length!=4||prefix<1||prefix>32)return false;
        for(int i=0;i<4;i++){int bits=Math.min(8,Math.max(0,prefix-i*8));int mask=(0xff<<(8-bits))&0xff;if(((x[i]^y[i])&mask)!=0)return false;}
        return true;
    }
}
