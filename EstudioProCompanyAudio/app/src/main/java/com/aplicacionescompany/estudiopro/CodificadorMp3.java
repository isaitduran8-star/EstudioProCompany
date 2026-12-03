package com.aplicacionescompany.estudiopro;

import de.sciss.jump3r.mp3.*;
import de.sciss.jump3r.mpg.*;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** Adaptador Jump3r para los PCM internos 44.1 kHz, estéreo, 16-bit little-endian. */
final class CodificadorMp3 {
    private final Lame lame = new Lame();
    private final LameGlobalFlags gfp;
    private final Version ver;
    private CodificadorMp3(int bitrateKbps) throws Exception {
        GainAnalysis ga=new GainAnalysis(); BitStream bs=new BitStream(); Presets p=new Presets();
        QuantizePVT qp=new QuantizePVT(); Quantize q=new Quantize(); VBRTag vbr=new VBRTag();
        ver=new Version(); ID3Tag id3=new ID3Tag(); Reservoir rv=new Reservoir(); Takehiro tk=new Takehiro();
        Parse parse=new Parse(); BRHist hist=new BRHist(); MPGLib mpg=new MPGLib(); Interface intf=new Interface(); Common common=new Common();
        lame.setModules(ga,bs,p,qp,q,vbr,ver,id3,mpg);
        bs.setModules(ga,mpg,ver,vbr); id3.setModules(bs,ver); p.setModules(lame);
        q.setModules(bs,rv,qp,tk); qp.setModules(tk,rv,lame.enc.psy); rv.setModules(bs); tk.setModules(qp);
        vbr.setModules(lame,bs,ver); parse.setModules(ver,id3,p); mpg.setModules(intf,common); intf.setModules(vbr,common);
        gfp=lame.lame_init(); gfp.num_channels=2; gfp.in_samplerate=44100; gfp.out_samplerate=44100;
        gfp.mode=MPEGMode.JOINT_STEREO; gfp.brate=Math.max(96,Math.min(320,bitrateKbps)); gfp.quality=5; gfp.write_id3tag_automatic=false;
        int rc=lame.lame_init_params(gfp); if(rc<0) throw new Exception("El codificador MP3 no aceptó estos ajustes ("+rc+").");
    }

    static void codificar(File pcm, File mp3, int bitrateKbps, Audio.Progreso progreso, Audio.Cancelado cancelado) throws Exception {
        Audio.ultimaFuentePicosAltos=Audio.picoPcm(pcm)>=32760;
        CodificadorMp3 e=new CodificadorMp3(bitrateKbps); mp3.delete();
        try(InputStream in=new BufferedInputStream(new FileInputStream(pcm)); OutputStream out=new BufferedOutputStream(new FileOutputStream(mp3),1<<16)) {
            byte[] input=new byte[65536], encoded=new byte[65536]; int pending=0; long done=0; int n;
            int[] left=new int[16384], right=new int[16384];
            while(true) {
                if(cancelado!=null && cancelado.si()) throw new Audio.Cancelacion();
                int got=in.read(input,pending,input.length-pending);
                if(got<0 && pending==0) break;
                if(got>0) pending+=got;
                int usable=pending-(pending%4);
                if(usable==0) { if(got<0) break; continue; }
                int frames=usable/4;
                for(int i=0;i<frames;i++) {
                    int k=i*4; left[i]=((short)((input[k]&255)|(input[k+1]<<8)))<<16;
                    right[i]=((short)((input[k+2]&255)|(input[k+3]<<8)))<<16;
                }
                int size=e.lame.lame_encode_buffer_int(e.gfp,left,right,frames,encoded,0,encoded.length);
                if(size<0) throw new Exception("Falló la codificación MP3 ("+size+").");
                if(size>0) out.write(encoded,0,size);
                done+=usable;
                pending-=usable; if(pending>0) System.arraycopy(input,usable,input,0,pending);
                if(progreso!=null) progreso.porcentaje((int)Math.min(99,done*100/Math.max(1,pcm.length())));
                if(got<0) break;
            }
            int tail=e.lame.lame_encode_flush(e.gfp,encoded,0,encoded.length);
            if(tail<0) throw new Exception("No pude finalizar el archivo MP3.");
            if(tail>0) out.write(encoded,0,tail);
        } catch(Exception ex) { mp3.delete(); throw ex; }
        finally { try{e.lame.lame_close(e.gfp);}catch(Exception ignored){} }
        if(progreso!=null) progreso.porcentaje(100);
    }
}
