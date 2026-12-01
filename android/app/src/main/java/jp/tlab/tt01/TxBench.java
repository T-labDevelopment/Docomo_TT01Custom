package jp.tlab.tt01;
import android.content.Context;
import android.hardware.usb.*;
import android.media.*;
import android.os.SystemClock;
import com.hoho.android.usbserial.driver.UsbSerialPort;
import java.io.IOException;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/** Local, operator-attended IC-705 RF/USB audio bench. No network-triggered TX. */
final class TxBench {
    private final UsbManager usb;private final UsbSerialPort port;private final int baud;
    private final AudioDeviceInfo sink;private final BooleanSupplier visible;
    private final TxCiv.Parser parser=new TxCiv.Parser();
    TxBench(UsbManager usb,UsbSerialPort port,int baud,AudioDeviceInfo sink,BooleanSupplier visible){
        this.usb=usb;this.port=port;this.baud=baud;this.sink=sink;this.visible=visible;
    }
    private void send(byte[] f)throws IOException{port.write(f,300);}
    private byte[] query(byte[] f,Predicate<byte[]> match,int ms,boolean requireVisible)throws IOException{
        if(requireVisible&&!visible.getAsBoolean())throw new IOException("cancel");
        send(f);long end=SystemClock.elapsedRealtime()+ms;byte[] b=new byte[128];
        while(SystemClock.elapsedRealtime()<end){
            if(requireVisible&&!visible.getAsBoolean())throw new IOException("cancel");
            int n=port.read(b,50);byte[] found=null;
            for(int i=0;i<n;i++){byte[] a=parser.accept(b[i]);if(a!=null&&match.test(a))found=a;}
            if(found!=null)return found;
        }return null;
    }
    private boolean release(){
        for(int i=0;i<3;i++)try{
            send(TxCiv.ptt(false));
            if(TxCiv.rx(query(TxCiv.frame(0x1c,0),a->TxCiv.rx(a)||TxCiv.tx(a),600,false))){
                PilotStatus.info("TX-105","CI-V RX復帰確認");return true;
            }
        }catch(Exception e){/* bounded retry while port is available */}
        PilotStatus.error("TX-501","送信解除を確認できない","直ちに無線機本体で送信停止・必要なら電源OFF");
        return false;
    }
    private boolean route(AudioTrack t){AudioDeviceInfo a=t.getRoutedDevice();return a!=null&&a.getId()==sink.getId();}
    String run()throws Exception{
        UsbDeviceConnection conn=usb.openDevice(port.getDriver().getDevice());
        if(conn==null)throw new IOException("USB permission");
        AudioTrack track=null;boolean attempted=false,returned=false;String failure=null;int written=0;
        try{
            port.open(conn);port.setParameters(baud,8,UsbSerialPort.STOPBITS_1,UsbSerialPort.PARITY_NONE);
            if(!TxCiv.model(query(TxCiv.frame(0x19,0),TxCiv::model,1500,true)))throw new IOException("IC-705 model mismatch");
            if(!TxCiv.rx(query(TxCiv.frame(0x1c,0),a->TxCiv.rx(a)||TxCiv.tx(a),1000,true)))throw new IOException("RX not confirmed");
            if(!TxCiv.fm(query(TxCiv.frame(4),a->a.length==3&&a[0]==4,1000,true)))throw new IOException("FM mode required");
            int power=TxCiv.power(query(TxCiv.frame(0x14,0x0a),a->TxCiv.power(a)>=0,1000,true));
            if(power<0||power>25)throw new IOException("RF power setting > 25/255 or unknown");
            PilotStatus.info("TX-101","IC-705 / RX / FM / RF POWER設定値 "+power+"/255 確認（実W数未測定）");
            int rate=48000,channel=AudioFormat.CHANNEL_OUT_MONO,enc=AudioFormat.ENCODING_PCM_16BIT;
            int min=AudioTrack.getMinBufferSize(rate,channel,enc);if(min<=0)throw new IOException("USB output format");
            track=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(new AudioFormat.Builder().setEncoding(enc).setSampleRate(rate).setChannelMask(channel).build())
                .setBufferSizeInBytes(Math.max(min,1920)).setTransferMode(AudioTrack.MODE_STREAM).build();
            if(track.getState()!=AudioTrack.STATE_INITIALIZED||!track.setPreferredDevice(sink))throw new IOException("USB output selection");
            track.play();short[] zeros=new short[480];
            long warm=SystemClock.elapsedRealtime()+800;
            while(visible.getAsBoolean()&&!route(track)&&SystemClock.elapsedRealtime()<warm){track.write(zeros,0,zeros.length,AudioTrack.WRITE_NON_BLOCKING);SystemClock.sleep(20);}
            if(!visible.getAsBoolean()||!route(track))throw new IOException("USB output route not confirmed");
            // Check RX and current RF level again immediately before explicit finite TX.
            if(!TxCiv.rx(query(TxCiv.frame(0x1c,0),a->TxCiv.rx(a)||TxCiv.tx(a),500,true)))throw new IOException("RX changed");
            int recheck=TxCiv.power(query(TxCiv.frame(0x14,0x0a),a->TxCiv.power(a)>=0,500,true));
            if(recheck<0||recheck>25||!visible.getAsBoolean()||!route(track))throw new IOException("TX precondition changed");
            attempted=true;long end=SystemClock.elapsedRealtime()+2000;
            send(TxCiv.ptt(true));PilotStatus.info("TX-102","PTT ON要求（最大約2秒・ローカル試験）");
            if(!TxCiv.tx(query(TxCiv.frame(0x1c,0),a->TxCiv.rx(a)||TxCiv.tx(a),500,true)))throw new IOException("TX not confirmed");
            PilotStatus.info("TX-103","CI-V TX状態確認");
            short[] tone=new short[480];for(int i=0;i<tone.length;i++)tone[i]=(short)(1000*Math.sin(2*Math.PI*1000*i/rate));
            while(visible.getAsBoolean()&&SystemClock.elapsedRealtime()<end){
                if(!route(track))throw new IOException("USB output route lost");
                int n=track.write(tone,0,tone.length,AudioTrack.WRITE_NON_BLOCKING);
                if(n<0)throw new IOException("AudioTrack write");
                written+=n;
                SystemClock.sleep(10);
            }
            PilotStatus.info("TX-104","USB送信試験PCM書込 "+written+" samples（RF変調は外部測定）");
            if(written==0||!visible.getAsBoolean())failure="中断またはPCM書込なし";
        }catch(Exception e){failure=e instanceof IOException?e.getMessage():e.getClass().getSimpleName();PilotStatus.error("TX-201","送信試験中断: "+failure,"本体状態・USB経路・設定を確認");}
        finally{
            // RX command takes priority; no automatic retry of TX ON.
            if(attempted)returned=release();
            if(track!=null){try{track.pause();track.flush();}catch(RuntimeException ignored){}finally{track.release();}}
            try{if(port.isOpen())port.close();}finally{conn.close();}
        }
        if(attempted&&!returned)return "重大: RX復帰未確認。無線機本体で送信停止";
        if(failure!=null)return "試験中断: "+failure+(attempted?" / RX復帰確認":" / PTT ON未実行");
        return "送信試験: CI-V TX→RX確認 / USB PCM "+written+" samples。RF出力・変調は外部計器で確認";
    }
}
