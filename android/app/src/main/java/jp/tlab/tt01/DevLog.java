package jp.tlab.tt01;
import java.util.ArrayDeque;
import java.util.Locale;
import java.util.Date;
import java.text.SimpleDateFormat;

/** Bounded development log. Callers supply fixed, sanitized messages only. */
final class DevLog {
    enum Level { INFO, WARN, ERROR }
    private static final int LIMIT=240;
    private static final ArrayDeque<Entry> entries=new ArrayDeque<>();
    private static long revision;
    private static final class Entry {
        final Level level;final String line;
        Entry(Level l,String s){level=l;line=s;}
    }
    static synchronized void add(Level level,String code,String detail,String advice){
        String line=new SimpleDateFormat("MM-dd HH:mm:ss",Locale.JAPAN).format(new Date())+
            " ["+level+"] "+code+" "+detail+(advice.isEmpty()?"":"\n  対処: "+advice);
        if(entries.size()==LIMIT)entries.removeFirst();
        entries.addLast(new Entry(level,line));revision++;
    }
    static synchronized long revision(){return revision;}
    static synchronized String read(int minimum){
        StringBuilder b=new StringBuilder();
        for(Entry e:entries)if(e.level.ordinal()>=minimum)b.append(e.line).append('\n');
        return b.length()==0?"該当ログなし\n":b.toString();
    }
    static synchronized void clear(){entries.clear();revision++;}
}
