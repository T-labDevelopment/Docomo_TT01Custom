package jp.tlab.tt01;
import java.net.InetAddress;
public final class LanUploadTest{
    public static void main(String[] args)throws Exception{
        for(String s:new String[]{"10.1.2.3","172.16.0.1","172.31.255.254","192.168.1.1"})if(!LanUpload.privateAddress(InetAddress.getByName(s)))throw new AssertionError(s);
        for(String s:new String[]{"127.0.0.1","172.15.1.1","172.32.1.1","169.254.0.1","8.8.8.8","::1"})if(LanUpload.privateAddress(InetAddress.getByName(s)))throw new AssertionError(s);
        System.out.println("LanUpload address rules PASS");
    }
}
