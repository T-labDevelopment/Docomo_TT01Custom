package jp.tlab.tt01;
import java.net.URI;
import java.nio.charset.StandardCharsets;
public final class RegistrationRules {
    public static final String ORIGIN="https://webtrx.live";
    public static final String REGISTER=ORIGIN+"/register";
    public static boolean valid(String s,int maxBytes){
        if(s==null||s.isEmpty()||s.getBytes(StandardCharsets.UTF_8).length>maxBytes)return false;
        for(int i=0;i<s.length();i++)if(Character.isISOControl(s.charAt(i)))return false;
        return true;
    }
    public static boolean approval(String s){
        if(!valid(s,1024)||!(s.equals(REGISTER)||s.startsWith(REGISTER+"?")))return false;
        try{URI u=new URI(s);return "https".equals(u.getScheme())&&"webtrx.live".equals(u.getRawAuthority())&&"/register".equals(u.getRawPath())&&u.getRawFragment()==null;}catch(Exception e){return false;}
    }
    public static String encode(String value){
        StringBuilder b=new StringBuilder();String hex="0123456789ABCDEF";
        for(byte v:value.getBytes(StandardCharsets.UTF_8)){int n=v&255;
            if(n>='a'&&n<='z'||n>='A'&&n<='Z'||n>='0'&&n<='9'||n=='-'||n=='.'||n=='_'||n=='~')b.append((char)n);
            else b.append('%').append(hex.charAt(n>>4)).append(hex.charAt(n&15));
        }return b.toString();
    }
    public static boolean retryStatus(int status){return status==429||status>=500&&status<=599;}
    public static boolean interval(int n){return n>=1&&n<=60;}
}
