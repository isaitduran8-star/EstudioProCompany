package com.aplicacionescompany.estudiopro;

import android.content.Context;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.net.Uri;

import java.io.File;
import java.nio.ByteBuffer;

/** Recorte rápido sin recodificar. El inicio se ajusta a un fotograma clave anterior. */
final class VideoRecorte {
    private VideoRecorte() {}

    static void recortar(Context context, Uri uri, long inicioUs, long finUs, File salida,
            Audio.Progreso progreso, Audio.Cancelado cancelado) throws Exception {
        if (inicioUs < 0 || finUs <= inicioUs) throw new IllegalArgumentException("Revisa el inicio y el final del fragmento.");
        MediaExtractor ex = new MediaExtractor(); MediaMuxer muxer = null; boolean started = false;
        try {
            ex.setDataSource(context, uri, null);
            int video = -1; int rotacion = 0; int[] salidaPista = new int[ex.getTrackCount()];
            java.util.Arrays.fill(salidaPista, -1);
            for (int i=0;i<ex.getTrackCount();i++) {
                MediaFormat f=ex.getTrackFormat(i); String mime=f.getString(MediaFormat.KEY_MIME);
                if (mime==null || !(mime.startsWith("video/") || mime.startsWith("audio/"))) continue;
                if (mime.startsWith("video/")) { if (video < 0) video=i; try { rotacion=f.getInteger(MediaFormat.KEY_ROTATION); } catch(Exception ignored){} }
            }
            if (video < 0) throw new Exception("El archivo no contiene una pista de video compatible.");
            salida.delete(); muxer=new MediaMuxer(salida.getAbsolutePath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            if(rotacion!=0) muxer.setOrientationHint(rotacion);
            for(int i=0;i<ex.getTrackCount();i++) {
                MediaFormat f=ex.getTrackFormat(i); String mime=f.getString(MediaFormat.KEY_MIME);
                if(mime!=null && (mime.startsWith("video/") || mime.startsWith("audio/"))) {
                    try { salidaPista[i]=muxer.addTrack(f); ex.selectTrack(i); } catch(Exception ignored) { salidaPista[i]=-1; }
                }
            }
            if(salidaPista[video]<0) throw new Exception("El teléfono no pudo copiar la pista de video.");
            muxer.start(); started=true;
            ex.seekTo(inicioUs,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
            long base=ex.getSampleTime(); if(base<0) base=inicioUs;
            long dur=Math.max(1,finUs-inicioUs); int ultimo=-1;
            ByteBuffer buffer=ByteBuffer.allocate(8<<20); MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
            while(true) {
                if(cancelado!=null && cancelado.si()) throw new Audio.Cancelacion();
                int pista=ex.getSampleTrackIndex(); long t=ex.getSampleTime();
                if(pista<0 || t<0 || t>finUs) break;
                if(salidaPista[pista]>=0) {
                    buffer.clear(); int size=ex.readSampleData(buffer,0); if(size<0) break;
                    info.set(0,size,Math.max(0,t-base),ex.getSampleFlags());
                    muxer.writeSampleData(salidaPista[pista],buffer,info);
                }
                int pct=(int)Math.min(99,Math.max(0,(t-inicioUs)*100/dur));
                if(progreso!=null && pct/5!=ultimo/5){ultimo=pct;progreso.porcentaje(pct);}
                if(!ex.advance()) break;
            }
            if(progreso!=null) progreso.porcentaje(100);
        } catch(Exception e) { salida.delete(); throw e; }
        finally { if(muxer!=null){try{if(started)muxer.stop();}catch(Exception ignored){} try{muxer.release();}catch(Exception ignored){}} try{ex.release();}catch(Exception ignored){} }
    }
}
