package jp.tlab.tt01;

import java.io.*;
import java.nio.charset.StandardCharsets;

/** Single-writer bounded rotating internal journal. No USB or Android dependency. */
final class LogJournal {
    static final int FILES=4, MAX=256*1024;
    private final File dir;
    LogJournal(File dir)throws IOException{
        this.dir=dir;if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("journal directory");
    }
    private File file(int n){return new File(dir,"journal-"+n+".txt");}
    void append(String value)throws IOException{
        byte[] bytes=(value+"\n").getBytes(StandardCharsets.UTF_8);
        if(bytes.length>MAX)throw new IOException("entry limit");
        File current=file(0);
        if(current.length()+bytes.length>MAX){
            File oldest=file(FILES-1);if(oldest.exists()&&!oldest.delete())throw new IOException("rotate delete");
            for(int n=FILES-2;n>=0;n--){File src=file(n);if(src.exists()&&!src.renameTo(file(n+1)))throw new IOException("rotate rename");}
        }
        try(FileOutputStream out=new FileOutputStream(current,true)){out.write(bytes);out.flush();out.getFD().sync();}
    }
    byte[] snapshot()throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        for(int i=FILES-1;i>=0;i--){
            File f=file(i);if(!f.isFile())continue;
            try(InputStream in=new FileInputStream(f)){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>FILES*MAX)throw new IOException("journal limit");out.write(buf,0,n);}}
        }
        return out.toByteArray();
    }
}
