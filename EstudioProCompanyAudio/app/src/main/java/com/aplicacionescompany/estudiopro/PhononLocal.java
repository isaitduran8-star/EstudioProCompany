package com.aplicacionescompany.estudiopro;

import android.content.Context;
import android.net.Uri;
import android.system.Os;

import com.sun.jna.Callback;
import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** CPU Phonon runtime on Android. The official libptts_ffi C API is called through JNA. */
final class PhononLocal {
    private PhononLocal() {}
    private static final int MAX_TEXT = 5000;

    interface Cancelado { boolean si(); }
    interface Progreso { void porcentaje(int value); }

    static File modelDir(Context c) { return new File(c.getFilesDir(), "phonon_es_model"); }
    static File voiceDir(Context c) { return new File(c.getFilesDir(), "phonon_voices"); }

    static boolean modelAvailable(Context c) {
        File d = modelDir(c);
        return new File(d, "config.json").isFile() && new File(d, "tokenizer.json").isFile()
                && (new File(d, "model.q8.gguf").isFile() || new File(d, "model.safetensors").isFile());
    }

    static boolean isCheckpointFolder(File d) {
        return d != null && d.isDirectory() && new File(d,"config.json").isFile()
                && new File(d,"tokenizer.json").isFile()
                && (new File(d,"model.q8.gguf").isFile() || new File(d,"model.safetensors").isFile());
    }

    static void installModel(Context c, File source, Progreso progress, Cancelado cancelled) throws Exception {
        if (!isCheckpointFolder(source)) throw new IOException("No encontré config.json, tokenizer.json y model.q8.gguf o model.safetensors en esa carpeta.");
        File weight = new File(source,"model.q8.gguf"); if(!weight.isFile())weight=new File(source,"model.safetensors");
        if(weight.length()<1_000_000L || weight.length()>600L*1024*1024)throw new IOException("El archivo de pesos está vacío o supera 600 MiB.");
        File stage=new File(c.getFilesDir(),"phonon-model-install.part"); delete(stage); if(!stage.mkdirs())throw new IOException("No pude preparar la instalación del modelo.");
        try {
            String[] names={"config.json","tokenizer.json",weight.getName()};long total=0;
            for(String name:names){File f=new File(source,name);total+=f.length();}
            long copied=0;byte[] b=new byte[65536];
            for(String name:names){File from=new File(source,name),to=new File(stage,name);
                try(java.io.InputStream in=new java.io.BufferedInputStream(new java.io.FileInputStream(from));java.io.OutputStream out=new java.io.BufferedOutputStream(new FileOutputStream(to))){int n;while((n=in.read(b))!=-1){if(cancelled!=null&&cancelled.si())throw new IOException("Importación cancelada.");out.write(b,0,n);copied+=n;if(progress!=null&&total>0)progress.porcentaje((int)(copied*90/total));}}
            }
            File config=new File(stage,"config.json");try(java.io.FileInputStream in=new java.io.FileInputStream(config)){byte[] cb=new byte[(int)Math.min(config.length(),2_000_000)];int n=in.read(cb);new org.json.JSONObject(new String(cb,0,n,StandardCharsets.UTF_8));}
            File old=modelDir(c);delete(old);if(!stage.renameTo(old))throw new IOException("No pude activar el checkpoint importado.");
            if(progress!=null)progress.porcentaje(100);
        } catch(Exception e){delete(stage);throw e;}
    }
    private static void delete(File f){if(f==null||!f.exists())return;if(f.isDirectory()){File[] kids=f.listFiles();if(kids!=null)for(File x:kids)delete(x);}f.delete();}

    static String error(String fallback) {
        try { Pointer p = LibHolder.LIB.ptts_last_error(null); if (p != null) { String s = p.getString(0, "UTF-8"); if (s != null && !s.trim().isEmpty()) return s; } }
        catch (Throwable ignored) { }
        return fallback;
    }

    static void speakToWav(Context c, String voiceFileName, String text, File output,
                           Progreso progreso, Cancelado cancelado) throws Exception {
        if (!modelAvailable(c)) throw new IOException("Primero importa una carpeta de checkpoint Phonon con config.json, tokenizer.json y los pesos del modelo.");
        if (voiceFileName == null || voiceFileName.trim().isEmpty()) throw new IOException("Primero importa una voz .safetensors.");
        if (text == null || text.trim().isEmpty()) throw new IOException("Escribe el texto que quieres generar.");
        if (text.trim().length() > MAX_TEXT) throw new IOException("El texto supera el límite de 5,000 caracteres.");
        File voice = new File(voiceDir(c), voiceFileName);
        if (!voice.isFile() || !voice.getName().toLowerCase(Locale.ROOT).endsWith(".safetensors"))
            throw new IOException("La voz importada no está disponible. Vuelve a importarla.");
        File modelVoices = new File(modelDir(c), "voices");
        if (!modelVoices.isDirectory() && !modelVoices.mkdirs()) throw new IOException("No pude preparar la carpeta privada de voces del modelo.");
        String speaker = voice.getName().substring(0, voice.getName().length() - ".safetensors".length());
        File installedVoice = new File(modelVoices, speaker + ".safetensors");
        copy(voice, installedVoice, 50L * 1024 * 1024);

        File temp = new File(c.getCacheDir(), "phonon-output.partial.wav");
        temp.delete();
        Lib lib = LibHolder.LIB;
        try {
            try { Os.setenv("RAYON_NUM_THREADS", "2", true); } catch (Throwable ignored) { }
            checkCancelled(cancelado);
            Pointer handle = lib.ptts_new(modelDir(c).getAbsolutePath(), 0, "es");
            if (handle == null) throw new IOException("No pude cargar Phonon: " + error("revisa que el checkpoint español sea compatible"));
            try {
                if (lib.ptts_set_voice(handle, speaker) == 0)
                    throw new IOException("Phonon no aceptó la voz importada: " + lastError(lib, handle));
                if (lib.ptts_set_language(handle, "es") == 0)
                    throw new IOException("Phonon no pudo configurar la normalización para español: " + lastError(lib, handle));
                try (RandomAccessFile audio = new RandomAccessFile(temp, "rw")) {
                    audio.setLength(0); audio.write(new byte[44]);
                    // Convert streamed float PCM chunks to signed 16-bit little-endian audio.
                    // Write callback samples through a dedicated aligned staging stream; avoid any UI-thread work.
                    SampleWriter writer = new SampleWriter(audio, cancelado);
                    FrameFn aligned = (pcm, count, user) -> writer.accept(pcm, count);
                    if (progreso != null) progreso.porcentaje(8);
                    Result result = new Result();
                    byte ok = lib.ptts_speak(handle, text.trim(), aligned, null, result);
                    writer.finish();
                    if (cancelado != null && cancelado.si()) throw new IOException("Generación cancelada.");
                    if (ok == 0) throw new IOException("Phonon no pudo generar el audio: " + lastError(lib, handle));
                    if (writer.total < 24000) throw new IOException("Phonon terminó sin producir audio suficiente.");
                    writeHeader(audio, writer.total, 24000, 1, 16);
                    if (progreso != null) progreso.porcentaje(95);
                }
            } finally { lib.ptts_free(handle); }
            if (!output.getParentFile().isDirectory() && !output.getParentFile().mkdirs()) throw new IOException("No pude preparar la salida de audio.");
            if (output.exists()) output.delete();
            if (!temp.renameTo(output)) throw new IOException("No pude finalizar el WAV generado.");
            if (progreso != null) progreso.porcentaje(100);
        } finally { temp.delete(); }
    }

    private static String lastError(Lib lib, Pointer h) {
        try { Pointer p = lib.ptts_last_error(h); if (p != null) { String s=p.getString(0,"UTF-8"); if(s!=null&&!s.isEmpty())return s; } } catch(Throwable ignored) { }
        return "error desconocido";
    }
    private static void checkCancelled(Cancelado c) throws IOException { if(c!=null&&c.si())throw new IOException("Generación cancelada."); }

    static void copy(File src, File dst, long maxBytes) throws IOException {
        if (!src.isFile() || src.length() > maxBytes) throw new IOException("El archivo de voz excede el límite o no existe.");
        File parent=dst.getParentFile(); if(parent!=null&&!parent.isDirectory()&&!parent.mkdirs())throw new IOException("No pude preparar la carpeta de la voz.");
        File tmp=new File(dst.getParentFile(),dst.getName()+".part");
        try (java.io.InputStream in=new java.io.BufferedInputStream(new java.io.FileInputStream(src));java.io.OutputStream out=new java.io.BufferedOutputStream(new FileOutputStream(tmp))) {
            byte[] b=new byte[32768]; int n; long total=0;
            while((n=in.read(b))!=-1){total+=n;if(total>maxBytes)throw new IOException("El archivo excede el límite permitido.");out.write(b,0,n);}
        } catch(IOException e){tmp.delete();throw e;}
        if(dst.exists()&&!dst.delete()){tmp.delete();throw new IOException("No pude actualizar la voz en el modelo.");}
        if(!tmp.renameTo(dst)){tmp.delete();throw new IOException("No pude copiar la voz al modelo Phonon.");}
    }

    static void writeHeader(RandomAccessFile f,long size,int rate,int channels,int bits)throws Exception{
        if(size>0xffffffffL-36)throw new IOException("El audio es demasiado grande para WAV.");
        ByteBuffer h=ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        h.put(new byte[]{'R','I','F','F'}).putInt((int)(36+size)).put(new byte[]{'W','A','V','E'});
        h.put(new byte[]{'f','m','t',' '}).putInt(16).putShort((short)1).putShort((short)channels);
        h.putInt(rate).putInt(rate*channels*bits/8).putShort((short)(channels*bits/8)).putShort((short)bits);
        h.put(new byte[]{'d','a','t','a'}).putInt((int)size);f.seek(0);f.write(h.array());f.getFD().sync();
    }

    private static final class SampleWriter {
        private final RandomAccessFile out; private final Cancelado cancelled;
        private final byte[] buffer=new byte[16384]; private int used; long total;
        SampleWriter(RandomAccessFile out,Cancelado cancelled){this.out=out;this.cancelled=cancelled;}
        byte accept(Pointer ptr,long count){
            if(cancelled!=null&&cancelled.si())return 0;
            try{long offset=0;while(offset<count){int n=(int)Math.min(2048,count-offset);float[] values=ptr.getFloatArray(offset*4,n);for(float value:values){float v=Float.isFinite(value)?Math.max(-1f,Math.min(1f,value)):0f;int s=Math.round(v*32767f);buffer[used++]=(byte)s;buffer[used++]=(byte)(s>>>8);total+=2;if(used==buffer.length){out.write(buffer);used=0;}}offset+=n;}return 1;}catch(Throwable e){return 0;}
        }
        void finish()throws IOException{if(used>0){out.write(buffer,0,used);used=0;}}
    }

    @Structure.FieldOrder({"frames","samples","ttfaMs","totalMs"})
    public static class Result extends Structure {
        public int frames; public long samples; public double ttfaMs; public double totalMs;
    }
    private interface FrameFn extends Callback { byte invoke(Pointer pcm,long n,Pointer user); }
    private interface Lib extends Library {
        Pointer ptts_new(String dir,int unit,String lang);
        byte ptts_speak(Pointer handle,String text,FrameFn callback,Pointer user,Result out);
        Pointer ptts_voices(Pointer handle);
        byte ptts_set_voice(Pointer handle,String name);
        byte ptts_set_language(Pointer handle,String lang);
        Pointer ptts_last_error(Pointer handle);
        void ptts_free(Pointer handle);
    }
    private static final class LibHolder { static final Lib LIB=Native.load("ptts_ffi",Lib.class); }
}
