package com.aplicacionescompany.estudiopro;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import java.io.File;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/** Síntesis por bloques con motor TTS instalado, sin enviar texto a un servicio remoto de esta app. */
final class TtsPorBloques {
    static final class Bloque { final String paquete, texto, voz, idioma; final int velocidad,tono,volumen; Bloque(String p,String t){this(p,t,null,null,0,0,100);} Bloque(String p,String t,String v,String l){this(p,t,v,l,0,0,100);} Bloque(String p,String t,String v,String l,int r,int pitch,int vol){paquete=p;texto=t;voz=v;idioma=l;velocidad=r;tono=pitch;volumen=vol;} }
    private TtsPorBloques() {}

    static void generar(Context context,List<Bloque> bloques,File pcmSalida,Audio.Progreso progreso,Audio.Cancelado cancelado)throws Exception{generar(context,bloques,pcmSalida,0,false,progreso,cancelado);}
    static void generar(Context context,List<Bloque> bloques,File pcmSalida,int silencioMs,boolean normalizar,Audio.Progreso progreso,Audio.Cancelado cancelado)throws Exception{
        if(bloques==null||bloques.isEmpty())throw new IllegalArgumentException("Agrega al menos un bloque de texto.");
        java.util.ArrayList<Bloque> partes=new java.util.ArrayList<>();
        for(Bloque b:bloques)if(b.texto!=null&&!b.texto.trim().isEmpty())for(String t:partir(b.texto,3000))partes.add(new Bloque(b.paquete,t,b.voz,b.idioma,b.velocidad,b.tono,b.volumen));
        if(partes.isEmpty())throw new IllegalArgumentException("Escribe texto en al menos un bloque.");
        File raw=normalizar?new File(pcmSalida.getParentFile(),pcmSalida.getName()+".raw"):pcmSalida;raw.delete();pcmSalida.delete();
        try(java.io.OutputStream out=new java.io.BufferedOutputStream(new java.io.FileOutputStream(raw),1<<16)){
            byte[] silence=new byte[Math.max(0,Math.min(3000,silencioMs))*Audio.HZ*Audio.BYTES_MARCO/1000];
            for(int i=0;i<partes.size();i++){
                if(cancelado!=null&&cancelado.si())throw new Audio.Cancelacion();
                final int index=i;Bloque b=partes.get(index);File speech=new File(context.getCacheDir(),"tts_bloque_"+index+".wav"),pcm=new File(context.getCacheDir(),"tts_bloque_"+index+".pcm");
                try{
                    sintetizar(context,b.paquete,b.voz,b.idioma,b.velocidad,b.tono,b.volumen,b.texto,speech,cancelado);
                    Audio.decodificar(context,android.net.Uri.fromFile(speech),pcm,v->{if(progreso!=null)progreso.porcentaje((index*100+v)/(partes.size()+1));},cancelado);
                    try(java.io.FileInputStream in=new java.io.FileInputStream(pcm)){byte[] buf=new byte[1<<16];int n;while((n=in.read(buf))!=-1){if(cancelado!=null&&cancelado.si())throw new Audio.Cancelacion();out.write(buf,0,n);}}
                    if(i+1<partes.size())out.write(silence);
                }finally{speech.delete();pcm.delete();}
            }
        }catch(Exception e){raw.delete();pcmSalida.delete();throw e;}
        if(raw.length()==0)throw new Exception("El motor no generó audio. Revisa los textos y las voces instaladas.");
        if(normalizar){File normalized=new File(context.getCacheDir(),"tts_normalizado.pcm");try{AudioProcesamiento.procesar(raw,normalized,0,0,true,0,progreso,cancelado);if(!normalized.renameTo(pcmSalida))throw new Exception("No pude guardar el audio normalizado.");}finally{raw.delete();normalized.delete();}}
        if(progreso!=null)progreso.porcentaje(100);
    }

    private static List<String> partir(String texto,int max){
        java.util.ArrayList<String> r=new java.util.ArrayList<>();String restante=texto.trim();
        while(restante.length()>max){int corte=restante.lastIndexOf(' ',max);if(corte<max/2)corte=max;String p=restante.substring(0,corte).trim();if(!p.isEmpty())r.add(p);restante=restante.substring(corte).trim();}
        if(!restante.isEmpty())r.add(restante);return r;
    }

    private static void sintetizar(Context context,String paquete,String vozElegida,String idiomaElegido,int velocidad,int tono,int volumen,String texto,File destino,
            Audio.Cancelado cancelado)throws Exception{
        Handler main=new Handler(Looper.getMainLooper());CountDownLatch inicializado=new CountDownLatch(1);AtomicReference<TextToSpeech> ref=new AtomicReference<>();AtomicInteger estado=new AtomicInteger(-1);
        Runnable crear=()->{TextToSpeech t=new TextToSpeech(context.getApplicationContext(),s->{estado.set(s);inicializado.countDown();},paquete==null||paquete.isEmpty()?null:paquete);ref.set(t);};
        if(Looper.myLooper()==Looper.getMainLooper())crear.run();else main.post(crear);
        if(!inicializado.await(30,TimeUnit.SECONDS))throw new Exception("El motor de voz tardó demasiado en iniciar.");
        TextToSpeech t=ref.get();if(t==null||estado.get()!=TextToSpeech.SUCCESS)throw new Exception("No se pudo iniciar el motor de voz seleccionado.");
        try{
            // Conservar valores predeterminados si el usuario no ajustó el bloque.
            if(velocidad>0)t.setSpeechRate(Math.max(50,Math.min(200,velocidad))/100f);if(tono>0)t.setPitch(Math.max(50,Math.min(200,tono))/100f);
            // Solo llamar setVoice cuando se eligió explícitamente una voz en este bloque.
            if(vozElegida!=null&&!vozElegida.isEmpty()){
                boolean puesta=false;
                if(android.os.Build.VERSION.SDK_INT>=21){Set<Voice> vs=t.getVoices();Voice seleccionada=null;if(vs!=null){for(Voice v:vs)if(vozElegida.equals(v.getName())){seleccionada=v;if(idiomaElegido==null||idiomaElegido.isEmpty()||(v.getLocale()!=null&&idiomaElegido.equals(v.getLocale().toLanguageTag())))break;}}if(seleccionada!=null)puesta=t.setVoice(seleccionada)==TextToSpeech.SUCCESS;}
                if(!puesta)throw new Exception("El motor no pudo activar la voz elegida. Puede que haya sido desinstalada o que necesite datos.");
            }
            CountDownLatch fin=new CountDownLatch(1);AtomicReference<String> error=new AtomicReference<>();String id="zapia_tts_"+System.nanoTime();
            t.setOnUtteranceProgressListener(new UtteranceProgressListener(){
                @Override public void onStart(String utteranceId){}
                @Override public void onDone(String utteranceId){if(id.equals(utteranceId))fin.countDown();}
                @Override public void onError(String utteranceId){if(id.equals(utteranceId)){error.set("El motor encontró un error al sintetizar el texto.");fin.countDown();}}
                @Override public void onError(String utteranceId,int code){onError(utteranceId);}
            });
            destino.delete();Bundle args=new Bundle();args.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME,Math.max(0f,Math.min(1f,volumen/100f)));int r=t.synthesizeToFile(texto,args,destino,id);if(r!=TextToSpeech.SUCCESS)throw new Exception("El motor no permite guardar la voz como archivo.");
            long deadline=System.currentTimeMillis()+Math.max(45,Math.min(240,texto.length()/8))*1000L;
            while(!fin.await(250,TimeUnit.MILLISECONDS)){
                if(cancelado!=null&&cancelado.si()){try{t.stop();}catch(Exception ignored){}throw new Audio.Cancelacion();}
                if(System.currentTimeMillis()>=deadline)throw new Exception("La síntesis tardó demasiado. Prueba con un texto más corto o con otro motor de voz.");
            }
            if(error.get()!=null)throw new Exception(error.get());if(!destino.isFile()||destino.length()<64)throw new Exception("El motor terminó pero no creó un archivo de audio válido.");
        }finally{try{t.shutdown();}catch(Exception ignored){}}
    }
}
