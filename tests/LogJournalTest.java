package jp.tlab.tt01;
import java.nio.file.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
public final class LogJournalTest{
    static void ok(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        Path p=Files.createTempDirectory("tt01-journal");
        try{
            LogJournal j=new LogJournal(p.toFile());
            j.append("日本語");ok(new String(j.snapshot(),StandardCharsets.UTF_8).equals("日本語\n"));
            j=new LogJournal(p.toFile());j.append("reopen");ok(new String(j.snapshot(),StandardCharsets.UTF_8).contains("日本語\nreopen\n"));
            String payload="x".repeat(65000);
            for(int n=0;n<22;n++)j.append("N"+n+" "+payload);
            byte[] bytes=j.snapshot();String s=new String(bytes,StandardCharsets.UTF_8);
            ok(bytes.length<=LogJournal.FILES*LogJournal.MAX);ok(!s.contains("日本語"));ok(s.contains("N21 "));ok(!s.contains("N0 "));
            try{j.append("a".repeat(LogJournal.MAX));throw new AssertionError();}catch(IOException expected){}
        }finally{try(java.util.stream.Stream<Path> files=Files.list(p)){for(Path f:files.toArray(Path[]::new))Files.delete(f);}Files.delete(p);}
        System.out.println("LogJournal tests PASS");
    }
}
