package jp.tlab.tt01;

import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import android.database.Cursor;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Debug-only recorder. Internal writer, USB mirror and main heartbeat are independent. */
final class AutoJournal {
    private static final ArrayBlockingQueue<String> queue=new ArrayBlockingQueue<>(1024);
    private static final AtomicInteger dropped=new AtomicInteger();
    private static final AtomicReference<byte[]> pendingUsb=new AtomicReference<>();
    private static final AtomicLong mainBeat=new AtomicLong();
    private static volatile String usbState="USB保存先未設定";
    private static volatile String internalState="内部記録開始待ち";
    private static volatile Uri tree;
    private static volatile Context app;
    private static final String PREF="dev_log_usb";
    private static final String AUTH="com.android.externalstorage.documents";
    private static final AtomicBoolean started=new AtomicBoolean();
    private static final AtomicInteger destinationGeneration=new AtomicInteger();
    private static volatile byte[] latest;
    private static volatile boolean forceMirror;
    private AutoJournal(){}
    static String status(){return BuildConfig.DEBUG?internalState+" / "+usbState:"自動記録は開発版のみ";}
    static boolean removableTree(Uri u){
        if(u==null||!AUTH.equals(u.getAuthority())||!DocumentsContract.isTreeUri(u))return false;
        try{String id=DocumentsContract.getTreeDocumentId(u);int colon=id.indexOf(':');
            return colon>0&&id.substring(0,colon).matches("[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}");
        }catch(RuntimeException e){return false;}
    }
    static void selectTree(Context c,Uri u,int flags){
        if(!removableTree(u))throw new IllegalArgumentException("USB/SD removable volume required");
        if((flags&Intent.FLAG_GRANT_WRITE_URI_PERMISSION)==0||(flags&Intent.FLAG_GRANT_READ_URI_PERMISSION)==0)throw new SecurityException("read/write grant required");
        Context a=c.getApplicationContext();ContentResolver cr=a.getContentResolver();
        cr.takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        Uri old=tree;
        if(!a.getSharedPreferences(PREF,Context.MODE_PRIVATE).edit().putString("tree",u.toString()).commit()){
            if(!u.equals(old))try{cr.releasePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);}catch(Exception ignored){}
            throw new IllegalStateException("USB setting save failed");
        }
        tree=u;destinationGeneration.incrementAndGet();forceMirror=true;usbState="USB自動保存準備";
        if(old!=null&&!old.equals(u))try{cr.releasePersistableUriPermission(old,Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);}catch(Exception ignored){}
        DevLog.add(DevLog.Level.INFO,"LOG-102","リムーバブル保存先設定済み","");
    }
    static void start(Context c){
        if(!BuildConfig.DEBUG||!started.compareAndSet(false,true))return;
        app=c.getApplicationContext();
        String saved=app.getSharedPreferences(PREF,Context.MODE_PRIVATE).getString("tree","");
        if(!saved.isEmpty()){Uri u=Uri.parse(saved);if(removableTree(u)){tree=u;usbState="USB自動保存待ち";}}
        mainBeat.set(SystemClock.elapsedRealtime());
        Handler main=new Handler(Looper.getMainLooper());
        main.post(new Runnable(){public void run(){mainBeat.set(SystemClock.elapsedRealtime());main.postDelayed(this,1000);}});
        DevLog.setSink(line->{if(!queue.offer(line))dropped.incrementAndGet();});
        new Thread(AutoJournal::record,"tt01-log-disk").start();
        new Thread(AutoJournal::mirror,"tt01-log-usb").start();
        DevLog.add(DevLog.Level.INFO,"LOG-001","開発版自動記録開始 / "+BuildConfig.VERSION_NAME+
            " / Android "+Build.VERSION.RELEASE+" API "+Build.VERSION.SDK_INT+" / ABI "+Arrays.toString(Build.SUPPORTED_ABIS)+
            " / kernel "+System.getProperty("os.version","unknown"),"");
    }
    private static void record(){
        LogJournal journal=null;boolean stalled=false,dirty=true;
        long nextBeat=0,nextSnapshot=0;
        ArrayList<String> batch=new ArrayList<>();
        for(;;){
            try{
                long now=SystemClock.elapsedRealtime();
                long lag=now-mainBeat.get();
                if(lag>=5000&&!stalled){stalled=true;DevLog.add(DevLog.Level.ERROR,"UI-501","UI応答停止を検出（5秒以上）","GUI停止中も内部記録を継続。復帰後ログを確認");}
                else if(lag<3000&&stalled){stalled=false;DevLog.add(DevLog.Level.INFO,"UI-502","UI応答復帰","");}
                if(now>=nextBeat){
                    DevLog.add(DevLog.Level.INFO,"LOG-002","記録スレッド稼働 / UI "+(stalled?"応答停止":"応答あり"),"");nextBeat=now+30000;
                }
                if(journal==null)journal=new LogJournal(new File(app.getFilesDir(),"dev-journal"));
                if(batch.isEmpty()){
                    String first=queue.poll(1,TimeUnit.SECONDS);if(first!=null)batch.add(first);
                    queue.drainTo(batch,127);
                    int loss=dropped.getAndSet(0);
                    if(loss>0)batch.add(0,"[WARN] LOG-503 記録キュー超過 / "+loss+"件欠落");
                }
                if(!batch.isEmpty()){
                    while(!batch.isEmpty()){
                        String line=batch.get(0);journal.append(line);batch.remove(0);dirty=true;
                    }
                }
                internalState="内部自動記録中";
                if(now>=nextSnapshot||forceMirror){
                    if(dirty||forceMirror||latest==null){
                        latest=journal.snapshot();dirty=false;forceMirror=false;
                        if(tree!=null)pendingUsb.set(latest);
                    }
                    nextSnapshot=now+10000;
                }
            }catch(InterruptedException e){Thread.currentThread().interrupt();return;}
            catch(Exception e){
                internalState="内部記録エラー（容量・権限を確認）";
                journal=null;SystemClock.sleep(2000);
            }
        }
    }
    private static Uri document(ContentResolver cr,Uri root,String name)throws IOException{
        String rootId=DocumentsContract.getTreeDocumentId(root);
        Uri parent=DocumentsContract.buildDocumentUriUsingTree(root,rootId);
        Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(root,rootId);
        try(Cursor cursor=cr.query(children,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)){
            if(cursor==null)throw new IOException("USB directory unavailable");
            Uri found=null;
            while(cursor.moveToNext())if(name.equals(cursor.getString(1))){
                if(found!=null)throw new IOException("duplicate journal name");
                found=DocumentsContract.buildDocumentUriUsingTree(root,cursor.getString(0));
            }
            if(found!=null)return found;
        }
        Uri created=DocumentsContract.createDocument(cr,parent,"text/plain",name);
        if(created==null)throw new IOException("USB create failed");return created;
    }
    private static void mirror(){
        int slot=0,lastGeneration=-1;boolean failed=false;
        for(;;){
            SystemClock.sleep(2000);
            Uri dest=tree;if(dest==null)continue;
            int gen=destinationGeneration.get();
            if(gen!=lastGeneration){slot=0;lastGeneration=gen;failed=false;forceMirror=true;}
            byte[] bytes=pendingUsb.getAndSet(null);if(bytes==null)continue;
            try{
                ContentResolver cr=app.getContentResolver();
                Uri doc=document(cr,dest,"TT01_AutoLog_"+(slot==0?"A":"B")+".txt");
                try(OutputStream out=cr.openOutputStream(doc,"wt")){
                    if(out==null)throw new IOException("USB open failed");
                    out.write(("TT01 automatic development journal / "+BuildConfig.VERSION_NAME+"\n"+
                        "Snapshot: "+new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z",Locale.ROOT).format(new Date())+
                        "\nRetained internal journal, maximum 4 x 256 KiB\n\n").getBytes(StandardCharsets.UTF_8));
                    out.write(bytes);out.write("\n=== END ===\n".getBytes(StandardCharsets.UTF_8));out.flush();
                }
                if(gen!=destinationGeneration.get())continue;
                slot=1-slot;usbState="USB自動保存中";
                if(failed){failed=false;DevLog.add(DevLog.Level.INFO,"LOG-505","USB自動保存復帰","");}
            }catch(Exception e){
                if(gen!=destinationGeneration.get())continue;
                usbState="USB保存待ち / 内部記録継続";
                if(!failed){failed=true;DevLog.add(DevLog.Level.WARN,"LOG-504","USB自動保存失敗 ("+e.getClass().getSimpleName()+")","USB接続・保存先許可・空き容量を確認");}
                pendingUsb.compareAndSet(null,bytes);SystemClock.sleep(8000);
            }
        }
    }
}
