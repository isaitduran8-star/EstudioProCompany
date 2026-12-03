package com.aplicacionescompany.estudiopro;
import android.content.Context;import android.media.*;import android.net.Uri;import java.io.File;import java.nio.ByteBuffer;import java.util.*;
/** Rota sin recomprimir cambiando la orientación de la pista MP4 cuando el teléfono lo permite. */
final class VideoRotacion{
 private VideoRotacion(){}
 static void girar(Context c,Uri u,int grados,File out,Audio.Progreso p,Audio.Cancelado can)throws Exception{
  MediaExtractor ex=new MediaExtractor();MediaMuxer mx=null;boolean start=false;
  try{ex.setDataSource(c,u,null);int count=ex.getTrackCount();int[] tracks=new int[count];Arrays.fill(tracks,-1);int rot=0;
   for(int i=0;i<count;i++){MediaFormat f=ex.getTrackFormat(i);String m=f.getString(MediaFormat.KEY_MIME);if(m!=null&&(m.startsWith("video/")||m.startsWith("audio/"))){tracks[i]=i;ex.selectTrack(i);if(m.startsWith("video/"))try{rot=f.getInteger(MediaFormat.KEY_ROTATION);}catch(Exception ignored){}}}
   out.delete();mx=new MediaMuxer(out.getAbsolutePath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);mx.setOrientationHint((rot+grados+360)%360);int[] dst=new int[count];Arrays.fill(dst,-1);
   for(int i=0;i<count;i++)if(tracks[i]>=0)dst[i]=mx.addTrack(ex.getTrackFormat(i));mx.start();start=true;
   ByteBuffer b=ByteBuffer.allocate(8<<20);MediaCodec.BufferInfo bi=new MediaCodec.BufferInfo();long duration=1;
   for(int i=0;i<count;i++)if(dst[i]>=0){MediaFormat f=ex.getTrackFormat(i);try{duration=Math.max(duration,f.getLong(MediaFormat.KEY_DURATION));}catch(Exception ignored){}}
   long first=-1;int n=0;while(true){if(can!=null&&can.si())throw new Audio.Cancelacion();int track=ex.getSampleTrackIndex();if(track<0)break;long pts=ex.getSampleTime();if(first<0)first=pts;b.clear();int size=ex.readSampleData(b,0);if(size<0)break;bi.set(0,size,Math.max(0,pts-first),ex.getSampleFlags());mx.writeSampleData(dst[track],b,bi);if(p!=null){int pct=(int)Math.min(100,pts*100/duration);if(pct/5!=n/5){n=pct;p.porcentaje(pct);}}if(!ex.advance())break;}
   if(p!=null)p.porcentaje(100);
  }catch(Exception e){out.delete();throw e;}finally{if(mx!=null){try{if(start)mx.stop();}catch(Exception ignored){}try{mx.release();}catch(Exception ignored){}}try{ex.release();}catch(Exception ignored){}}
 }
}
