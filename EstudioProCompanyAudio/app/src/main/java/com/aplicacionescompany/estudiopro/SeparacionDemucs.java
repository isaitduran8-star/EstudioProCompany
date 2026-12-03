package com.aplicacionescompany.estudiopro;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Build;
import io.github.hsadeghi.demucs.Separator;
import io.github.hsadeghi.demucs.SessionFactory;
import java.io.*;
import java.nio.file.Path;
import java.util.Locale;

/** Puente CPU local: el audio y los pesos no salen del dispositivo durante la separación. */
final class SeparacionDemucs {
    static final class Salidas {final File voz,instrumental;Salidas(File v,File i){voz=v;instrumental=i;}}
    static final class Perfil {final int hilos,lote;final String nombre;Perfil(int h,int l,String n){hilos=h;lote=l;nombre=n;}}
    private SeparacionDemucs(){}
    /** Ajusta ONNX Runtime según memoria que Android reporta libre/total y núcleos accesibles. */
    static Perfil perfil(Context context){
        ActivityManager am=(ActivityManager)context.getSystemService(Context.ACTIVITY_SERVICE);ActivityManager.MemoryInfo mi=new ActivityManager.MemoryInfo();am.getMemoryInfo(mi);int cores=Math.max(1,Runtime.getRuntime().availableProcessors());long gb=1024L*1024*1024;boolean low=am.isLowRamDevice();
        if(low||mi.lowMemory||mi.availMem<2L*gb)return new Perfil(1,1,"conservador (RAM libre baja ahora)");
        // Android reporta bytes utilizables, no la cifra comercial redondeada del fabricante.
        if(mi.totalMem>=7*gb&&mi.availMem>=3500L*1024*1024&&cores>=8)return new Perfil(Math.min(4,cores),4,"rápido (4 bloques, hasta 4 hilos)");
        if(mi.totalMem>=5*gb&&mi.availMem>=2500L*1024*1024&&cores>=6)return new Perfil(Math.min(3,cores),2,"equilibrado (2 bloques, hasta 3 hilos)");
        return new Perfil(Math.min(2,cores),1,"conservador (1 bloque, hasta 2 hilos)");
    }
    static Salidas separar(Context context,File entradaPcm,File modelo,Audio.Progreso progreso,Audio.Cancelado cancelado)throws Exception{return separar(context,entradaPcm,modelo,progreso,cancelado,false);}
    static Salidas separar(Context context,File entradaPcm,File modelo,Audio.Progreso progreso,Audio.Cancelado cancelado,boolean forzarConservador)throws Exception{
        long frames=entradaPcm.length()/Audio.BYTES_MARCO;if(frames<1)throw new IOException("El audio está vacío.");if(frames>180L*Audio.HZ)throw new IOException("En esta versión experimental el límite es de 3 minutos por archivo, para proteger la memoria del teléfono.");
        ActivityManager.MemoryInfo mem=new ActivityManager.MemoryInfo();((ActivityManager)context.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(mem);
        // availMem describe memoria libre ahora, no la RAM física instalada. No bloqueamos por ese
        // valor: primero lo intentamos con el perfil más prudente si Android reporta poca memoria.
        Perfil perfil=perfil(context);if(mem.lowMemory||mem.availMem<2L*1024*1024*1024)perfil=new Perfil(1,1,mem.lowMemory?"conservador (Android indicó poca memoria)":"conservador (poca RAM libre en este momento)");
        if(perfil.lote>1&&mem.availMem<3L*1024*1024*1024)perfil=new Perfil(Math.min(2,Runtime.getRuntime().availableProcessors()),1,"conservador (memoria libre reducida)");
        if(mem.lowMemory&&perfil.lote>1)perfil=new Perfil(1,1,"conservador (Android indicó poca memoria)");
        if(forzarConservador)perfil=new Perfil(1,1,"reintento conservador: 1 hilo y 1 bloque");
        final Perfil elegido=perfil;
        if(frames>Integer.MAX_VALUE/2)throw new IOException("El audio es demasiado largo para la memoria de esta versión.");
        float[] mix=new float[(int)frames*2];try(RandomAccessFile in=new RandomAccessFile(entradaPcm,"r")){byte[] bytes=new byte[1<<16];long frame=0;while(frame<frames){if(cancelado!=null&&cancelado.si())throw new Audio.Cancelacion();int count=(int)Math.min(bytes.length/Audio.BYTES_MARCO,frames-frame);in.readFully(bytes,0,count*Audio.BYTES_MARCO);for(int i=0;i<count;i++){int at=i*4;short l=(short)((bytes[at]&255)|(bytes[at+1]<<8)),r=(short)((bytes[at+2]&255)|(bytes[at+3]<<8));mix[(int)frame+i]=l/32768f;mix[(int)frames+(int)frame+i]=r/32768f;}frame+=count;if(progreso!=null)progreso.porcentaje((int)(frame*5/frames));}}
        File vocals=new File(context.getCacheDir(),"demucs_vocals.pcm"),inst=new File(context.getCacheDir(),"demucs_instrumental.pcm");vocals.delete();inst.delete();
        try(BufferedOutputStream v=new BufferedOutputStream(new FileOutputStream(vocals),1<<16);BufferedOutputStream m=new BufferedOutputStream(new FileOutputStream(inst),1<<16)){
            Separator.Options options=new Separator.Options();options.batch=elegido.lote;options.pipeline=elegido.lote>1;options.session.device=SessionFactory.Device.CPU;options.session.threads=elegido.hilos;
            try(Separator separator=new Separator(Path.of(modelo.getAbsolutePath()),options)){
                if(separator.config().sourceCount()<4||separator.config().channels()!=2||separator.config().sampleRate()!=Audio.HZ)throw new IOException("La configuración del modelo no es compatible con audio estéreo a 44,1 kHz.");
                separator.separate(mix,(int)frames,(offset,count,block)->writeBlock(v,m,block,count), (done,total)->{if(progreso!=null)progreso.porcentaje(5+(int)(done*90L/Math.max(1,total)));if(cancelado!=null&&cancelado.si())throw new CancellationExceptionRuntime();});
            }
        }catch(CancellationExceptionRuntime e){vocals.delete();inst.delete();throw new Audio.Cancelacion();}catch(Exception e){vocals.delete();inst.delete();throw e;}finally{java.util.Arrays.fill(mix,0f);}
        if(progreso!=null)progreso.porcentaje(100);return new Salidas(vocals,inst);
    }
    private static void writeBlock(OutputStream vocals,OutputStream instrumental,float[] block,int frames)throws IOException{
        byte[] v=new byte[frames*Audio.BYTES_MARCO],m=new byte[frames*Audio.BYTES_MARCO];int sources=block.length/(frames*2);if(sources<4)throw new IOException("El modelo no generó las cuatro pistas esperadas.");for(int i=0;i<frames;i++){float voice=block[(3*2)*frames+i],music=block[0*2*frames+i]+block[1*2*frames+i]+block[2*2*frames+i];float voiceR=block[7*frames+i],musicR=block[frames+i]+block[3*frames+i]+block[5*frames+i];put(v,i*4,pcm(voice));put(v,i*4+2,pcm(voiceR));put(m,i*4,pcm(music));put(m,i*4+2,pcm(musicR));}vocals.write(v);instrumental.write(m);
    }
    private static short pcm(float f){if(Float.isNaN(f)||Float.isInfinite(f))return 0;return (short)Math.max(-32768,Math.min(32767,Math.round(f*32767f)));}
    private static void put(byte[] b,int at,short v){b[at]=(byte)v;b[at+1]=(byte)(v>>>8);}
    private static final class CancellationExceptionRuntime extends RuntimeException{}
}
