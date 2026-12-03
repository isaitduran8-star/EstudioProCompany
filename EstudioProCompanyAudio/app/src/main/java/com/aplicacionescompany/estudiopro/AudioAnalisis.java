package com.aplicacionescompany.estudiopro;
import java.io.File;
/** Medición rápida de nivel RMS, pico digital y muestras recortadas en PCM estéreo. */
final class AudioAnalisis{
 static final class Resultado{int pico;long recortadas,muestras;double rms;String reporte(){double db=pico==0?-120:20*Math.log10(pico/32768.0);return "Pico máximo: "+pico+" de 32767 ("+String.format(java.util.Locale.ROOT,"%.1f",db)+" dBFS). Muestras en el máximo o casi al máximo: "+recortadas+" de "+muestras+". Nivel RMS aproximado: "+String.format(java.util.Locale.ROOT,"%.1f",rms)+".";}}
 private AudioAnalisis(){}
 static Resultado analizar(File f,Audio.Cancelado c)throws Exception{Resultado r=new Resultado();double squares=0;long count=0;short[] b=new short[8192*2];try(Audio.Lector l=new Audio.Lector(f)){int n;while((n=l.leer(b,0,8192))>0){if(c!=null&&c.si())throw new Audio.Cancelacion();for(int i=0;i<n*2;i++){int x=b[i],a=Math.abs(x);if(a>r.pico)r.pico=a;if(a>=32760)r.recortadas++;squares+=(double)x*x;count++;}}}r.muestras=count;r.rms=count==0?0:Math.sqrt(squares/count);return r;}
}
