package jp.tlab.tt01;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Temporary isolated-LAN bench receiver. HTTP is not encrypted; only signed APKs
 * can be installed, after separate local verification and physical approval. */
final class LanUpload implements AutoCloseable {
    static final long LIMIT=64L*1024*1024;
    private final ServerSocket listener;
    private final InetAddress ip;
    private final int prefix;
    private final File dir;
    private final String code;
    private final long end=System.nanoTime()+TimeUnit.MINUTES.toNanos(5);
    private volatile boolean stopped;
    private volatile Socket peer;
    LanUpload(InetAddress ip,int prefix,File dir)throws IOException{
        if(!privateAddress(ip)||prefix<8||prefix>30)throw new IOException("private IPv4 subnet required");
        this.ip=ip;this.prefix=prefix;this.dir=dir;
        byte[] bytes=new byte[12];new SecureRandom().nextBytes(bytes);
        StringBuilder s=new StringBuilder();for(byte b:bytes)s.append(String.format(Locale.ROOT,"%02x",b&255));code=s.toString();
        listener=new ServerSocket();try{listener.bind(new InetSocketAddress(ip,0),2);listener.setSoTimeout(1000);}
        catch(IOException e){listener.close();throw e;}
    }
    static boolean privateAddress(InetAddress ip){
        byte[] a=ip.getAddress();if(a.length!=4)return false;int x=a[0]&255,y=a[1]&255;
        return x==10||x==172&&y>=16&&y<=31||x==192&&y==168;
    }
    String host(){return ip.getHostAddress()+":"+listener.getLocalPort();}
    String code(){return code;}
    private void check()throws IOException{if(stopped||System.nanoTime()>=end)throw new IOException("expired/cancelled");}
    private String line(InputStream in,int max)throws IOException{
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        while(b.size()<=max){check();int c=in.read();if(c<0)throw new EOFException();
            if(c=='\r'){if(in.read()!='\n')throw new IOException("CRLF");return b.toString("US-ASCII");}
            if(c<32||c>126)throw new IOException("header character");b.write(c);
        }throw new IOException("header too long");
    }
    private static void reply(OutputStream out,int status,String type,String body)throws IOException{
        byte[] b=body.getBytes(StandardCharsets.UTF_8);
        out.write(("HTTP/1.1 "+status+" "+(status==200?"OK":"Rejected")+"\r\nContent-Type: "+type+"\r\nContent-Length: "+b.length+
            "\r\nConnection: close\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nReferrer-Policy: no-referrer\r\nContent-Security-Policy: default-src 'none'; script-src 'unsafe-inline'; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        out.write(b);out.flush();
    }
    private static final String PAGE="<!doctype html><html lang='ja'><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'><title>TT01 local update</title><h2>TT01 ローカル更新（検証用）</h2><p>隔離した信頼できるLAN専用。HTTP通信は暗号化されません。本体画面の期限付きコードを入力し、署名済みAPKを選択してください。適用は本体側で確認します。</p><label>コード <input id='code' autocomplete='off' maxlength='24'></label><p><input id='apk' type='file' accept='.apk,application/vnd.android.package-archive'></p><button id='send'>アップロード</button><p id='status'></p><script>document.getElementById('send').onclick=async function(){let f=document.getElementById('apk').files[0],c=document.getElementById('code').value.trim(),s=document.getElementById('status');if(!f||!f.size||f.size>67108864||!/^[0-9a-f]{24}$/.test(c)){s.textContent='ファイルまたはコードを確認';return;}this.disabled=true;try{let r=await fetch('/upload',{method:'POST',headers:{'Content-Type':'application/vnd.android.package-archive','X-TT01-Code':c},body:f,credentials:'omit',cache:'no-store',redirect:'error'});s.textContent=await r.text();}catch(e){s.textContent='通信終了。本体画面を確認';}finally{this.disabled=false;}};</script></html>";
    File receive()throws IOException{
        int attempts=0;
        while(attempts<24){check();Socket s;
            try{s=listener.accept();}catch(SocketTimeoutException e){continue;}
            attempts++;peer=s;
            try(Socket connection=s){
                check();s.setSoTimeout(5000);
                if(!privateAddress(s.getInetAddress())||!PilotConfig.sameSubnet(ip,s.getInetAddress(),prefix))continue;
                InputStream in=new BufferedInputStream(s.getInputStream());OutputStream out=s.getOutputStream();
                String request=line(in,256);Map<String,String> h=new HashMap<>();
                int total=0;for(int i=0;;i++){if(i>=32)throw new IOException("header count");String l=line(in,1024);total+=l.length();if(total>8192)throw new IOException("header size");if(l.isEmpty())break;
                    int colon=l.indexOf(':');if(colon<=0)throw new IOException("header");String name=l.substring(0,colon).toLowerCase(Locale.ROOT);if(!name.matches("[a-z0-9-]+")||h.put(name,l.substring(colon+1).trim())!=null)throw new IOException("duplicate/header");
                }
                if(!host().equals(h.get("host"))||h.containsKey("transfer-encoding")||h.containsKey("expect")){reply(out,400,"text/plain","Request rejected");continue;}
                if("GET / HTTP/1.1".equals(request)){reply(out,200,"text/html; charset=utf-8",PAGE);continue;}
                if(!"POST /upload HTTP/1.1".equals(request)||!("http://"+host()).equals(h.get("origin"))||
                    !"application/vnd.android.package-archive".equals(h.get("content-type"))||
                    !MessageDigest.isEqual(code.getBytes(StandardCharsets.US_ASCII),h.getOrDefault("x-tt01-code","").getBytes(StandardCharsets.US_ASCII))){
                    reply(out,403,"text/plain","Request rejected");continue;
                }
                String size=h.getOrDefault("content-length","");
                if(!size.matches("[1-9][0-9]{0,7}")){reply(out,400,"text/plain","Invalid size");continue;}
                long left=Long.parseLong(size);if(left>LIMIT){reply(out,413,"text/plain","File too large");continue;}
                File f=File.createTempFile("tt01-upload-",".apk",dir);
                boolean ok=false;
                try{
                    try(OutputStream file=new FileOutputStream(f)){byte[] b=new byte[16384];while(left>0){check();int n=in.read(b,0,(int)Math.min(left,b.length));if(n<0)throw new EOFException();file.write(b,0,n);left-=n;}}
                    check();reply(out,200,"text/plain; charset=utf-8","受信完了。TT01本体で検証結果を確認してください。");ok=true;return f;
                }finally{if(!ok)f.delete();}
            }catch(IOException e){check();}finally{peer=null;}
        }throw new IOException("request limit");
    }
    @Override public void close(){stopped=true;try{listener.close();}catch(IOException ignored){}Socket s=peer;if(s!=null)try{s.close();}catch(IOException ignored){}}
}
