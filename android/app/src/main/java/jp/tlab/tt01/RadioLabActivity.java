package jp.tlab.tt01;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.hardware.usb.*;
import android.media.*;
import android.os.*;
import android.widget.*;
import com.hoho.android.usbserial.driver.*;
import java.util.*;

/** Explicit read/RX and separately confirmed dummy-load TX bench tests. */
public final class RadioLabActivity extends Activity {
    private UsbManager usb;
    private TextView status;
    private Spinner baud;
    private EditText address;
    private volatile boolean visible;
    private boolean busy;
    private static final String PERMISSION="jp.tlab.tt01.RADIO_USB_PERMISSION";
    private final BroadcastReceiver receiver=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){
            if(!busy) status.setText(i.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED,false)?"USB許可取得。もう一度CI-V試験を選択。":"USB許可なし");
        }
    };
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        usb=(UsbManager)getSystemService(USB_SERVICE);
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(24,16,24,16);
        TextView warning=new TextView(this);
        warning.setText("通常診断は受信専用。実送信は独立したダミーロード試験のみ。DTR/RTS SEND割当解除、VOX OFFを確認。");
        l.addView(warning);
        address=new EditText(this);address.setSingleLine(true);address.setHint("CI-Vアドレス（16進、例: A4）");address.setText("A4");l.addView(address);
        baud=new Spinner(this);baud.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"19200","9600","4800","38400","57600","115200"}));l.addView(baud);
        Button civ=new Button(this);civ.setText("CI-V 読み取り試験");civ.setOnClickListener(v->selectRadio(false));l.addView(civ);
        Button rx=new Button(this);rx.setText("USB受信音声試験（約1秒）");rx.setOnClickListener(v->selectAudio());l.addView(rx);
        if(BuildConfig.DEBUG){
            Button tx=new Button(this);tx.setText("IC-705 実送信試験（ダミーロード・約2秒）");tx.setOnClickListener(v->selectRadio(true));l.addView(tx);
        }
        status=new TextView(this);status.setText("準備完了 / 音声は保存しません");status.setTextIsSelectable(true);l.addView(status);
        setContentView(l);IntentFilter f=new IntentFilter(PERMISSION);if(Build.VERSION.SDK_INT>=33)registerReceiver(receiver,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(receiver,f);
    }
    @Override protected void onStart(){super.onStart();visible=true;}
    @Override protected void onStop(){visible=false;super.onStop();}
    @Override protected void onDestroy(){unregisterReceiver(receiver);super.onDestroy();}
    private void selectRadio(boolean tx){
        if(busy||usb==null)return;
        final int dest,rate;
        try{String s=address.getText().toString().trim();if(!s.matches("[0-9a-fA-F]{1,2}"))throw new IllegalArgumentException();dest=Integer.parseInt(s,16);CivProbe.request(dest);rate=Integer.parseInt(baud.getSelectedItem().toString());}
        catch(IllegalArgumentException e){status.setText("CI-Vアドレスを01〜DFで入力してください。");return;}
        if(tx&&dest!=TxCiv.RADIO){status.setText("送信試験はIC-705標準A4のみ");return;}
        final ArrayList<UsbSerialPort> ports=new ArrayList<>();
        final ArrayList<String> labels=new ArrayList<>();
        for(UsbSerialDriver d:UsbSerialProber.getDefaultProber().findAllDrivers(usb)){
            UsbDevice dev=d.getDevice();
            if(!(d instanceof Cp21xxSerialDriver && dev.getVendorId()==0x10c4 && dev.getProductId()==0xea60) && !(d instanceof CdcAcmSerialDriver && dev.getVendorId()==0x0c26)) continue;
            for(UsbSerialPort p:d.getPorts()){
                ports.add(p); labels.add(String.format(Locale.ROOT,"%04X:%04X port %d (%s)",dev.getVendorId(),dev.getProductId(),p.getPortNumber(),dev.getDeviceName()));
            }
        }
        if(ports.isEmpty()){PilotStatus.warn("RAD-203","対象USBシリアルなし","ケーブル・USB Host認識を確認");status.setText("対象USBシリアルなし（CP2102 / Icom CDC ACM）");return;}
        new AlertDialog.Builder(this).setTitle("無線機CI-Vポートを選択").setItems(labels.toArray(new String[0]),(dialog,i)->{
            UsbSerialPort p=ports.get(i);UsbDevice dev=p.getDriver().getDevice();
            if(!usb.hasPermission(dev)){
                Intent intent=new Intent(PERMISSION).setPackage(getPackageName());
                PendingIntent pi=PendingIntent.getBroadcast(this,0,intent,PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0));
                usb.requestPermission(dev,pi);return;
            }
            if(tx){selectTxAudio(p,rate);return;}
            new AlertDialog.Builder(this).setTitle("受信専用試験").setMessage("選んだポートがCI-V用であり、DTR/RTSによる送信を無線機側で無効にしたことを確認してください。")
            .setNegativeButton("中止",null).setPositiveButton("確認・照会",(x,w)->start(()->probe(p,dest,rate))).show();
        }).show();
    }
    private void selectTxAudio(UsbSerialPort port,int rate){
        if(busy||!visible)return;
        AudioManager am=getSystemService(AudioManager.class);
        ArrayList<AudioDeviceInfo> sinks=new ArrayList<>();ArrayList<String> names=new ArrayList<>();
        for(AudioDeviceInfo a:am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)){
            if(a.getType()==AudioDeviceInfo.TYPE_USB_DEVICE||a.getType()==AudioDeviceInfo.TYPE_USB_HEADSET){
                sinks.add(a);names.add(a.getProductName()+" id="+a.getId());
            }
        }
        if(sinks.isEmpty()){status.setText("USB送信音声出力なし");PilotStatus.warn("TX-202","USB出力なし","Android AudioPolicyとUSB接続確認");return;}
        new AlertDialog.Builder(this).setTitle("IC-705のUSB音声出力を選択").setItems(names.toArray(new String[0]),(d,i)->
            new AlertDialog.Builder(this).setTitle("実送信の確認").setMessage("アンテナを外し、使用帯域・最大出力に対応した50Ωダミーロードを接続。免許範囲の周波数、FM、RF POWER最低付近（設定値25/255以下）、USB MOD、VOX OFF、DTR/RTS SEND無効、TOT設定、本体で緊急停止可能であることを確認。約2秒、1kHz低レベルトーンで実送信します。RF出力・変調は外部計器で確認してください。")
            .setNegativeButton("中止",null).setPositiveButton("接続・設定確認 / 実送信",(x,w)->start(()->new TxBench(usb,port,rate,sinks.get(i),()->visible).run())).show()).show();
    }
    private String probe(UsbSerialPort p,int dest,int rate)throws Exception{
        UsbDeviceConnection c=usb.openDevice(p.getDriver().getDevice());
        if(c==null)return "USB openDevice失敗";
        try{
            p.open(c);p.setParameters(rate,8,UsbSerialPort.STOPBITS_1,UsbSerialPort.PARITY_NONE);
            if(!visible)return "中断";
            p.write(CivProbe.request(dest),500);
            CivProbe.Parser parser=new CivProbe.Parser(dest);byte[] buf=new byte[256];
            long deadline=SystemClock.elapsedRealtime()+2000;
            while(visible && SystemClock.elapsedRealtime()<deadline){
                int n=p.read(buf,100);
                if(n>0){int id=parser.accept(buf,n);if(id>=0)return String.format(Locale.ROOT,"CI-V機種ID応答: %02X (address %02X / %d bps)",id,dest,rate);}
            }
            return visible?"応答なし（ポート・アドレス・ボーレートを確認）":"中断";
        }finally{try{if(p.isOpen())p.close();}finally{c.close();}}
    }
    private void selectAudio(){
        if(busy)return;
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},1);status.setText("録音権限を許可後、再度選択してください");return;
        }
        AudioManager am=(AudioManager)getSystemService(AUDIO_SERVICE);
        final ArrayList<AudioDeviceInfo> devices=new ArrayList<>();final ArrayList<String> labels=new ArrayList<>();
        for(AudioDeviceInfo a:am.getDevices(AudioManager.GET_DEVICES_INPUTS))
            if(a.getType()==AudioDeviceInfo.TYPE_USB_DEVICE || a.getType()==AudioDeviceInfo.TYPE_USB_HEADSET){devices.add(a);labels.add(a.getProductName()+" id="+a.getId());}
        if(devices.isEmpty()){PilotStatus.warn("RAD-204","USB音声入力なし","Android AudioPolicy・USB音声対応を確認");status.setText("Android AudioPolicyにUSB入力なし");return;}
        new AlertDialog.Builder(this).setTitle("USB入力を選択（保存なし）").setItems(labels.toArray(new String[0]),(d,i)->start(()->capture(devices.get(i)))).show();
    }
    private String capture(AudioDeviceInfo device){
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)return "録音権限なし";
        final int rate=48000,mask=AudioFormat.CHANNEL_IN_MONO,enc=AudioFormat.ENCODING_PCM_16BIT;
        int min=AudioRecord.getMinBufferSize(rate,mask,enc);if(min<=0)return "48kHz mono PCM16非対応";
        AudioRecord r=new AudioRecord(MediaRecorder.AudioSource.DEFAULT,rate,mask,enc,Math.max(min*2,8192));
        try{
            if(r.getState()!=AudioRecord.STATE_INITIALIZED||!r.setPreferredDevice(device))return "USB入力選択失敗";
            if(!visible)return "中断";
            r.startRecording();long until=SystemClock.elapsedRealtime()+600;
            while(visible && r.getRoutedDevice()==null && SystemClock.elapsedRealtime()<until)SystemClock.sleep(20);
            short[] b=new short[480];long count=0,squares=0,deadline=SystemClock.elapsedRealtime()+1000;
            while(visible&&SystemClock.elapsedRealtime()<deadline){
                AudioDeviceInfo route=r.getRoutedDevice();
                if(route==null||route.getId()!=device.getId())return "USB以外の経路または未確定：中止";
                int n=r.read(b,0,b.length,AudioRecord.READ_NON_BLOCKING);
                if(n<0)return "AudioRecord read error "+n;
                AudioDeviceInfo after=r.getRoutedDevice();
                if(after==null||after.getId()!=device.getId())return "入力経路変更：中止";
                for(int j=0;j<n;j++)squares+=(long)b[j]*b[j];
                count+=n;if(n==0)SystemClock.sleep(10);
            }
            if(!visible)return "中断";
            if(count==0)return "USB入力サンプルなし";
            return String.format(Locale.ROOT,"USB受信音声: %d samples, RMS %.1f / 32768 (48k mono、経路確認済み、保存なし)",count,Math.sqrt((double)squares/count));
        }finally{try{if(r.getRecordingState()==AudioRecord.RECORDSTATE_RECORDING)r.stop();}finally{r.release();}}
    }
    private interface Task{String run()throws Exception;}
    private void start(Task task){
        if(busy||!visible)return;busy=true;status.setText("試験中...");PilotStatus.info("RAD-101","USB無線機診断開始");
        new Thread(()->{String message;try{message=task.run();if(message.startsWith("CI-V機種ID応答:")||message.startsWith("USB受信音声:")||message.startsWith("送信試験:"))PilotStatus.info("RAD-102",message);else PilotStatus.warn("RAD-201",message,"USB許可・ケーブル・CI-V設定・AudioPolicyを確認");}catch(Exception e){message="失敗: "+e.getClass().getSimpleName();PilotStatus.error("RAD-202",message,"USBケーブル、無線機設定、Android権限を確認");}final String result=message;
            runOnUiThread(()->{busy=false;if(!isDestroyed())status.setText(result);});},"radio-bench").start();
    }
}
