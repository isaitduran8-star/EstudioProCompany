package com.aplicacionescompany.estudiopro;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.media.Image;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.net.Uri;
import java.io.File;
import java.nio.ByteBuffer;

/** Reduce el bitrate de video H.264 usando decodificación y codificación del dispositivo. */
final class VideoCompresor {
    private VideoCompresor() {}
    static final class Texto { final double inicio, fin; final String texto;final int posicion; Texto(double a,double b,String t){this(a,b,t,2);}Texto(double a,double b,String t,int pos){inicio=a;fin=b;texto=t;posicion=pos;} }
    static void comprimir(Context c,Uri u,int porcentaje,File salida,Audio.Progreso prog,Audio.Cancelado cancelado)throws Exception{comprimir(c,u,porcentaje,100,java.util.Collections.emptyList(),null,3,salida,prog,cancelado);}
    static void comprimir(Context c,Uri u,int porcentaje,java.util.List<Texto> textos,File salida,Audio.Progreso prog,Audio.Cancelado cancelado)throws Exception{comprimir(c,u,porcentaje,100,textos,null,3,salida,prog,cancelado);}
    static void comprimir(Context c,Uri u,int porcentaje,int escala,java.util.List<Texto> textos,File salida,Audio.Progreso prog,Audio.Cancelado cancelado)throws Exception{comprimir(c,u,porcentaje,escala,textos,null,3,salida,prog,cancelado);}
    static void comprimir(Context c,Uri u,int porcentaje,int escala,java.util.List<Texto> textos,Uri watermark,int watermarkPos,File salida,Audio.Progreso prog,Audio.Cancelado cancelado)throws Exception{
        comprimir(c,u,porcentaje,escala,textos,watermark,watermarkPos,0,Long.MAX_VALUE,salida,prog,cancelado);
    }

    /** Recodifica un intervalo exacto de cuadros; el audio se copia en límites de paquete del códec. */
    static void comprimir(Context c,Uri u,int porcentaje,int escala,java.util.List<Texto> textos,Uri watermark,int watermarkPos,long clipStartUs,long clipEndUs,File salida,Audio.Progreso prog,Audio.Cancelado cancelado)throws Exception{
        MediaExtractor input = new MediaExtractor(); MediaCodec decoder = null, encoder = null;
        MediaMuxer muxer = null; Bitmap overlayBitmap=null,watermarkBitmap=null; int[] overlayPixels=null; boolean muxStarted=false, decStarted=false, encStarted=false;
        try {
            input.setDataSource(c,u,null);
            int vi=-1, ai=-1; MediaFormat vf=null, af=null; long duration=0;
            for(int i=0;i<input.getTrackCount();i++){
                MediaFormat f=input.getTrackFormat(i);String mime=f.getString(MediaFormat.KEY_MIME);
                if(mime!=null&&mime.startsWith("video/")&&vi<0){vi=i;vf=f;try{duration=f.getLong(MediaFormat.KEY_DURATION);}catch(Exception ignored){}}
                else if(mime!=null&&mime.startsWith("audio/")&&ai<0){ai=i;af=f;}
            }
            if(vi<0||vf==null)throw new Exception("No encontré una pista de video compatible.");
            if (clipStartUs < 0) throw new IllegalArgumentException("El inicio no puede ser negativo.");
            if (duration > 0 && (clipEndUs == Long.MAX_VALUE || clipEndUs > duration)) clipEndUs = duration;
            if (clipEndUs <= clipStartUs) throw new IllegalArgumentException("El final debe estar después del inicio.");
            long clipDuration = clipEndUs - clipStartUs;
            String mime=vf.getString(MediaFormat.KEY_MIME);
            if(!MediaFormat.MIMETYPE_VIDEO_AVC.equals(mime))throw new Exception("En esta versión experimental, la compresión necesita un video H.264. Puedes probar exportarlo desde la cámara o compartir otro archivo.");
            int srcW=vf.getInteger(MediaFormat.KEY_WIDTH),srcH=vf.getInteger(MediaFormat.KEY_HEIGHT);
            if((srcW&1)!=0||(srcH&1)!=0)throw new Exception("El tamaño del video no es compatible con este modo experimental.");
            int scale=Math.max(50,Math.min(100,escala));int w=Math.max(2,((srcW*scale/100)/2)*2),h=Math.max(2,((srcH*scale/100)/2)*2);
            if(watermark!=null){BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;try(java.io.InputStream in=c.getContentResolver().openInputStream(watermark)){BitmapFactory.decodeStream(in,null,bounds);}catch(Exception e){throw new Exception("No pude leer la imagen de marca de agua.");}int sample=1;while(bounds.outWidth/sample>1200||bounds.outHeight/sample>1200)sample*=2;BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=sample;try(java.io.InputStream in=c.getContentResolver().openInputStream(watermark)){watermarkBitmap=BitmapFactory.decodeStream(in,null,opts);}catch(Exception e){throw new Exception("No pude cargar la imagen de marca de agua.");}if(watermarkBitmap==null)throw new Exception("La imagen de marca de agua no es compatible.");}
            boolean hasText=textos!=null&&!textos.isEmpty();
            if(hasText||watermarkBitmap!=null){if((long)w*h>2_500_000L)throw new Exception("Para superponer texto o marca de agua, la salida debe ser de hasta 2,5 megapíxeles en esta versión experimental.");overlayBitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);overlayPixels=new int[w*h];}
            int bitrate;
            try{bitrate=vf.getInteger(MediaFormat.KEY_BIT_RATE);}catch(Exception e){bitrate=Math.max(350000,srcW*srcH*3);}
            bitrate=Math.max(96000,bitrate*Math.max(20,Math.min(85,porcentaje))/100);
            MediaFormat outFormat=MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC,w,h);
            outFormat.setInteger(MediaFormat.KEY_COLOR_FORMAT,android.media.MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
            outFormat.setInteger(MediaFormat.KEY_BIT_RATE,bitrate);
            int fps=30;try{fps=vf.getInteger(MediaFormat.KEY_FRAME_RATE);}catch(Exception ignored){}
            outFormat.setInteger(MediaFormat.KEY_FRAME_RATE,Math.max(1,Math.min(60,fps)));
            outFormat.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,2);
            encoder=MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);
            try { encoder.configure(outFormat,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE); }
            catch(Exception e){try{encoder.release();}catch(Exception ignored){};outFormat.setInteger(MediaFormat.KEY_COLOR_FORMAT,android.media.MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar);encoder=MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);encoder.configure(outFormat,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);}
            encoder.start();encStarted=true;
            decoder=MediaCodec.createDecoderByType(mime);
            decoder.configure(vf,null,null,0);decoder.start();decStarted=true;
            muxer=new MediaMuxer(salida.getAbsolutePath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            try{int rot=vf.getInteger(MediaFormat.KEY_ROTATION);if(rot!=0)muxer.setOrientationHint(rot);}catch(Exception ignored){}
            int videoOut=-1,audioOut=-1;
            // El audio se añade en formato original: solo se vuelve a codificar el video.
            if(af!=null)audioOut=muxer.addTrack(af);
            input.selectTrack(vi);
            input.seekTo(clipStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
            long firstPts=clipStartUs,lastFramePts=0;boolean inputEos=false,decoderEos=false,encoderInputEos=false,encoderEos=false;int lastPct=-1;
            MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
            while(!encoderEos){
                if(cancelado!=null&&cancelado.si())throw new Audio.Cancelacion();
                if(!inputEos){int in=decoder.dequeueInputBuffer(10000);if(in>=0){ByteBuffer b=decoder.getInputBuffer(in);b.clear();long samplePts=input.getSampleTime();if(samplePts<0||samplePts>clipEndUs){decoder.queueInputBuffer(in,0,0,Math.max(0,clipEndUs-clipStartUs),MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputEos=true;}else{int n=input.readSampleData(b,0);if(n<0){decoder.queueInputBuffer(in,0,0,Math.max(0,clipEndUs-clipStartUs),MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputEos=true;}else{decoder.queueInputBuffer(in,0,n,samplePts,0);input.advance();}}}}
                if(decoderEos&&!encoderInputEos){int eosIn=encoder.dequeueInputBuffer(0);if(eosIn>=0){encoder.queueInputBuffer(eosIn,0,0,lastFramePts,MediaCodec.BUFFER_FLAG_END_OF_STREAM);encoderInputEos=true;}}
                int out=decoder.dequeueOutputBuffer(info,10000);
                if(out==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){ }
                else if(out>=0){
                    boolean eos=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;
                    if(info.size>0&&info.presentationTimeUs>=clipStartUs&&info.presentationTimeUs<=clipEndUs){
                        Image src=decoder.getOutputImage(out);
                        if(src==null){decoder.releaseOutputBuffer(out,false);throw new Exception("El decodificador del teléfono no ofrece imagen YUV para este video.");}
                        int ein=encoder.dequeueInputBuffer(10000);
                        if(ein<0){src.close();decoder.releaseOutputBuffer(out,false);continue;}
                        Image dst=encoder.getInputImage(ein);
                        if(dst==null){src.close();decoder.releaseOutputBuffer(out,false);throw new Exception("El codificador del teléfono no permite este formato de imagen.");}
                        long pts=Math.max(0,info.presentationTimeUs-(firstPts<0?0:firstPts));
                        String rotulo=textoEn(textos,pts/1_000_000.0);
                        if((rotulo==null||rotulo.isEmpty())&&watermarkBitmap==null)copiarImagen(src,dst);else copiarImagenConTexto(src,dst,rotulo,posicionEn(textos,pts/1_000_000.0),w,h,overlayBitmap,overlayPixels,watermarkBitmap,watermarkPos);
                        src.close();dst.close();
                        lastFramePts=pts;
                        encoder.queueInputBuffer(ein,0,w*h*3/2,pts,0);
                    }
                    decoder.releaseOutputBuffer(out,false);
                    if(eos)decoderEos=true;
                }
                while(true){int eo=encoder.dequeueOutputBuffer(info,0);if(eo==MediaCodec.INFO_TRY_AGAIN_LATER)break;
                    if(eo==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){MediaFormat fmt=encoder.getOutputFormat();videoOut=muxer.addTrack(fmt);muxer.start();muxStarted=true;}
                    else if(eo>=0){if((info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)!=0)info.size=0;if(info.size>0){if(!muxStarted)throw new Exception("El codificador no pudo preparar el archivo.");ByteBuffer b=encoder.getOutputBuffer(eo);if(b!=null)muxer.writeSampleData(videoOut,b,info);long pos=info.presentationTimeUs;if(prog!=null&&duration>0){int pct=(int)Math.min(90,pos*90/Math.max(1,clipDuration));if(pct/5!=lastPct/5){lastPct=pct;prog.porcentaje(pct);}}}if((info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0)encoderEos=true;encoder.releaseOutputBuffer(eo,false);}
                }
                if(decoderEos&&!encoderEos&&inputEos){/* drain encoder */}
            }
            if(!muxStarted)throw new Exception("No pude generar cuadros de video con el codificador del teléfono.");
            input.unselectTrack(vi);
            if(ai>=0&&audioOut>=0){input.selectTrack(ai);input.seekTo(clipStartUs,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);ByteBuffer b=ByteBuffer.allocate(1<<20);MediaCodec.BufferInfo bi=new MediaCodec.BufferInfo();long last=-1;while(true){if(cancelado!=null&&cancelado.si())throw new Audio.Cancelacion();int track=input.getSampleTrackIndex();if(track<0)break;if(track!=ai){input.advance();continue;}long pts=input.getSampleTime();if(pts<0||pts>clipEndUs)break;if(pts>=clipStartUs){b.clear();int n=input.readSampleData(b,0);if(n<0)break;long p=pts-clipStartUs;if(p>last){bi.set(0,n,p,input.getSampleFlags());muxer.writeSampleData(audioOut,b,bi);last=p;}}input.advance();}}
            if(prog!=null)prog.porcentaje(100);
        }catch(Exception e){salida.delete();throw e;}
        finally{if(overlayBitmap!=null){try{overlayBitmap.recycle();}catch(Exception ignored){}}if(watermarkBitmap!=null){try{watermarkBitmap.recycle();}catch(Exception ignored){}}if(decoder!=null){try{if(decStarted)decoder.stop();}catch(Exception ignored){}try{decoder.release();}catch(Exception ignored){}}if(encoder!=null){try{if(encStarted)encoder.stop();}catch(Exception ignored){}try{encoder.release();}catch(Exception ignored){}}if(muxer!=null){try{if(muxStarted)muxer.stop();}catch(Exception ignored){}try{muxer.release();}catch(Exception ignored){}}try{input.release();}catch(Exception ignored){}}
    }
    private static String textoEn(java.util.List<Texto> textos,double seg){if(textos==null)return null;StringBuilder b=new StringBuilder();for(Texto t:textos)if(seg>=t.inicio&&seg<t.fin){if(b.length()>0)b.append('\n');b.append(t.texto);}return b.length()==0?null:b.toString();}
    private static int posicionEn(java.util.List<Texto> textos,double seg){if(textos!=null)for(Texto t:textos)if(seg>=t.inicio&&seg<t.fin)return t.posicion;return 2;}
    private static void copiarImagen(Image src,Image dst)throws Exception{
        Image.Plane[] a=src.getPlanes(),b=dst.getPlanes();if(a.length<3||b.length<3)throw new Exception("El video no usa un formato YUV 4:2:0 compatible.");
        int sw=src.getWidth(),sh=src.getHeight(),dw=dst.getWidth(),dh=dst.getHeight();
        for(int p=0;p<3;p++){int ssub=p==0?1:2,dwP=p==0?dw:(dw+1)/2,dhP=p==0?dh:(dh+1)/2,swP=p==0?sw:(sw+1)/2,shP=p==0?sh:(sh+1)/2;ByteBuffer si=a[p].getBuffer(),di=b[p].getBuffer();int ss=a[p].getRowStride(),sp=a[p].getPixelStride(),ds=b[p].getRowStride(),dp=b[p].getPixelStride();for(int y=0;y<dhP;y++)for(int x=0;x<dwP;x++){int sx=Math.min(swP-1,x*swP/Math.max(1,dwP)),sy=Math.min(shP-1,y*shP/Math.max(1,dhP));int from=Math.min(si.limit()-1,sy*ss+sx*sp),to=Math.min(di.limit()-1,y*ds+x*dp);di.put(to,si.get(from));}}
    }
    private static void copiarImagenConTexto(Image src,Image dst,String text,int textPos,int w,int h,Bitmap bmp,int[] px,Bitmap watermark,int markPos)throws Exception{
        if(bmp==null||px==null)throw new Exception("No pude preparar la superposición de imagen.");Image.Plane[] sp=src.getPlanes();if(sp.length<3)throw new Exception("Este video no expone tres planos YUV para incrustar superposiciones.");int sw=src.getWidth(),sh=src.getHeight();ByteBuffer yb=sp[0].getBuffer(),ub=sp[1].getBuffer(),vb=sp[2].getBuffer();int yRow=sp[0].getRowStride(),yPix=sp[0].getPixelStride(),uRow=sp[1].getRowStride(),uPix=sp[1].getPixelStride(),vRow=sp[2].getRowStride(),vPix=sp[2].getPixelStride();
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){int sx=Math.min(sw-1,x*sw/w),sy=Math.min(sh-1,y*sh/h);int yy=yb.get(Math.min(yb.limit()-1,sy*yRow+sx*yPix))&255,uu=(ub.get(Math.min(ub.limit()-1,(sy/2)*uRow+(sx/2)*uPix))&255)-128,vv=(vb.get(Math.min(vb.limit()-1,(sy/2)*vRow+(sx/2)*vPix))&255)-128,c=Math.max(0,yy-16);int r=clamp((298*c+409*vv+128)>>8),g=clamp((298*c-100*uu-208*vv+128)>>8),bl=clamp((298*c+516*uu+128)>>8);px[y*w+x]=Color.rgb(r,g,bl);}
        bmp.setPixels(px,0,w,0,0,w,h);Canvas canvas=new Canvas(bmp);
        if(text!=null&&!text.trim().isEmpty()){Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);paint.setTypeface(android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.BOLD));paint.setTextSize(Math.max(24f,w/24f));paint.setTextAlign(Paint.Align.CENTER);paint.setColor(Color.WHITE);paint.setShadowLayer(3f,1f,2f,Color.BLACK);java.util.ArrayList<String> lines=new java.util.ArrayList<>();for(String para:text.split("\\n")){String rest=para.trim();while(!rest.isEmpty()){int n=paint.breakText(rest,true,w*.88f,null);if(n<=0)break;int cut=n;if(n<rest.length()){int space=rest.lastIndexOf(' ',n);if(space>n/2)cut=space;}lines.add(rest.substring(0,cut).trim());rest=rest.substring(cut).trim();}}if(lines.size()>4)lines=new java.util.ArrayList<>(lines.subList(0,4));float lineH=paint.getFontSpacing(),height=lines.size()*lineH+lineH*.7f,top=textPos==0?h*.05f:(textPos==1?(h-height)/2f:h*.88f-height);top=Math.max(0,Math.min(h-height,top));float bottom=top+height;Paint bg=new Paint(Paint.ANTI_ALIAS_FLAG);bg.setColor(0x99000000);canvas.drawRoundRect(new RectF(w*.04f,top,w*.96f,bottom),12,12,bg);for(int i=0;i<lines.size();i++)canvas.drawText(lines.get(i),w/2f,top+lineH*(i+1),paint);}
        if(watermark!=null&&!watermark.isRecycled()){float maxW=w*.20f,maxH=h*.20f,ratio=Math.min(maxW/watermark.getWidth(),maxH/watermark.getHeight()),mw=watermark.getWidth()*ratio,mh=watermark.getHeight()*ratio,margin=Math.min(w,h)*.025f;float left=(markPos==1||markPos==3)?w-margin-mw:margin,top=(markPos>=2)?h-margin-mh:margin;Paint wp=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);wp.setAlpha(210);canvas.drawBitmap(watermark,null,new RectF(left,top,left+mw,top+mh),wp);}
        bmp.getPixels(px,0,w,0,0,w,h);Image.Plane[] dp=dst.getPlanes();if(dp.length<3)throw new Exception("El codificador no admite tres planos YUV.");ByteBuffer dy=dp[0].getBuffer(),du=dp[1].getBuffer(),dv=dp[2].getBuffer();int dyr=dp[0].getRowStride(),dyp=dp[0].getPixelStride(),dur=dp[1].getRowStride(),dup=dp[1].getPixelStride(),dvr=dp[2].getRowStride(),dvp=dp[2].getPixelStride();for(int y=0;y<h;y++)for(int x=0;x<w;x++){int color=px[y*w+x],r=Color.red(color),g=Color.green(color),bl=Color.blue(color),yy=clamp(((66*r+129*g+25*bl+128)>>8)+16),idx=Math.min(dy.limit()-1,y*dyr+x*dyp);dy.put(idx,(byte)yy);}for(int y=0;y<h;y+=2)for(int x=0;x<w;x+=2){int rs=0,gs=0,bs=0,count=0;for(int yy=y;yy<Math.min(h,y+2);yy++)for(int xx=x;xx<Math.min(w,x+2);xx++){int color=px[yy*w+xx];rs+=Color.red(color);gs+=Color.green(color);bs+=Color.blue(color);count++;}int r=rs/count,g=gs/count,bl=bs/count,u=clamp(((-38*r-74*g+112*bl+128)>>8)+128),v=clamp(((112*r-94*g-18*bl+128)>>8)+128),ui=Math.min(du.limit()-1,(y/2)*dur+(x/2)*dup),vi=Math.min(dv.limit()-1,(y/2)*dvr+(x/2)*dvp);du.put(ui,(byte)u);dv.put(vi,(byte)v);}
    }
    private static int clamp(int x){return Math.max(0,Math.min(255,x));}
}
