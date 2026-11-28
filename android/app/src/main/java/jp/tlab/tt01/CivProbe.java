package jp.tlab.tt01;

/** One fixed CI-V model read command. No generic write API. */
public final class CivProbe {
    private CivProbe() {}
    public static byte[] request(int radio) {
        if (radio<1 || radio>0xdf) throw new IllegalArgumentException("radio address 01-DF");
        return new byte[]{(byte)0xfe,(byte)0xfe,(byte)radio,(byte)0xe0,0x19,0x00,(byte)0xfd};
    }
    public static final class Parser {
        private final byte[] buf=new byte[64];
        private final int radio;
        private int n=0;
        public Parser(int radio) { request(radio); this.radio=radio; }
        public int accept(byte[] input,int length) {
            if(length<0 || length>input.length) throw new IllegalArgumentException("length");
            for(int i=0;i<length;i++) {
                int v=input[i]&255;
                if(v==0xfe) {
                    if(n==1) {buf[1]=(byte)v;n=2;} else {buf[0]=(byte)v;n=1;}
                    continue;
                }
                if(n<2){n=0;continue;}
                if(n>=buf.length){n=0;continue;}
                buf[n++]=(byte)v;
                if(v==0xfd) {
                    int id=-1;
                    if(n==8 && (buf[2]&255)==0xe0 && (buf[3]&255)==radio && buf[4]==0x19 && buf[5]==0 && (buf[6]&255)>0 && (buf[6]&255)<0xf0) id=buf[6]&255;
                    n=0;
                    if(id>=0)return id;
                }
            }
            return -1;
        }
    }
}
