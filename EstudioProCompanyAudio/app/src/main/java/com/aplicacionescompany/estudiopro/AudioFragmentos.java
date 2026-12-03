package com.aplicacionescompany.estudiopro;
import java.io.*;import java.util.*;
/** Ensambla selecciones temporales de un mismo PCM sin cargar la canción completa en memoria. */
final class AudioFragmentos{
 private AudioFragmentos(){}
 static void ensamblar(File entrada,List<long[]> rangos,File salida,Audio.Progreso p,Audio.Cancelado c)throws Exception{
  if(rangos==null||rangos.isEmpty())throw new IllegalArgumentException("Agrega al menos un fragmento.");long total=0,frames=entrada.length()/Audio.BYTES_MARCO;for(long[] r:rangos){if(r.length<2||r[0]<0||r[1]<=r[0]||r[1]>frames)throw new IllegalArgumentException("Hay un fragmento fuera del audio.");total+=r[1]-r[0];}
  salida.delete();byte[] buf=new byte[65536];long done=0;try(RandomAccessFile in=new RandomAccessFile(entrada,"r");OutputStream out=new BufferedOutputStream(new FileOutputStream(salida),1<<16)){for(long[] r:rangos){long left=(r[1]-r[0])*Audio.BYTES_MARCO;in.seek(r[0]*Audio.BYTES_MARCO);while(left>0){if(c!=null&&c.si())throw new Audio.Cancelacion();int n=in.read(buf,0,(int)Math.min(buf.length,left));if(n<=0)break;out.write(buf,0,n);left-=n;done+=n/Audio.BYTES_MARCO;if(p!=null)p.porcentaje((int)Math.min(100,done*100/Math.max(1,total)));}}}catch(Exception e){salida.delete();throw e;}if(p!=null)p.porcentaje(100);
 }
}
