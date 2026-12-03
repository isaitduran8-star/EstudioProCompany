package com.aplicacionescompany.estudiopro;

import android.content.Context;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;

/** Descarga el grafo público a filesDir y valida tamaño y SHA-256 antes de hacerlo visible a la app. */
final class ModeloDemucs {
    static final long SIZE=84108789L;
    static final String SHA256="2b461bd3e80690529ef75ef6bef16dbba727783e81411f7a3460ea06dcb11052";
    static final String REV="9128f6ee0f1b8e333b5b8d12613aefb3bebc249a";
    static final String MODEL_URL="https://huggingface.co/HRSadeghi/demucs-onnx/resolve/"+REV+"/htdemucs_int8.onnx?download=true";
    static final String CONFIG_URL="https://huggingface.co/HRSadeghi/demucs-onnx/resolve/"+REV+"/htdemucs_int8.json?download=true";
    private ModeloDemucs(){}
    static File dir(Context c){File d=new File(c.getFilesDir(),"modelos-demucs");if(!d.exists())d.mkdirs();return d;}
    static File model(Context c){return new File(dir(c),"htdemucs_int8.onnx");}
    static File config(Context c){return new File(dir(c),"htdemucs_int8.json");}
    static boolean instalado(Context c){File m=model(c),j=config(c);return m.isFile()&&m.length()==SIZE&&j.isFile()&&jsonValido(j);}
    static String tamanoTexto(){return String.format(Locale.ROOT,"%.1f MB",SIZE/1048576.0);}
    static void descargar(Context c,Audio.Progreso progreso,Audio.Cancelado cancelar)throws Exception{
        File d=dir(c),mTmp=new File(d,"htdemucs_int8.onnx.part"),jTmp=new File(d,"htdemucs_int8.json.part");mTmp.delete();jTmp.delete();try{copiar(MODEL_URL,mTmp,SIZE,progreso,cancelar);if(mTmp.length()!=SIZE)throw new IOException("El archivo descargado no tiene el tamaño esperado.");String sha=sha256(mTmp,cancelar);if(!SHA256.equals(sha))throw new IOException("La verificación SHA-256 no coincidió; eliminé el modelo descargado.");copiar(CONFIG_URL,jTmp,279,null,cancelar);if(!jsonValido(jTmp))throw new IOException("La configuración descargada no corresponde al modelo HT-Demucs.");File m=model(c),j=config(c);m.delete();if(!mTmp.renameTo(m))throw new IOException("No pude guardar el modelo en el almacenamiento privado.");j.delete();if(!jTmp.renameTo(j)){m.delete();throw new IOException("No pude guardar la configuración del modelo.");}}catch(Exception e){mTmp.delete();jTmp.delete();throw e;}}
    private static void copiar(String address,File dest,long expected,Audio.Progreso progress,Audio.Cancelado cancelled)throws Exception{
        HttpURLConnection conn=(HttpURLConnection)new URL(address).openConnection();conn.setConnectTimeout(20000);conn.setReadTimeout(60000);conn.setInstanceFollowRedirects(true);conn.setRequestProperty("User-Agent","Estudio-Pro-Company/1.1");try{int code=conn.getResponseCode();if(code<200||code>=300)throw new IOException("El repositorio respondió HTTP "+code+".");long total=conn.getContentLengthLong();if(expected>0&&total>0&&total!=expected)throw new IOException("El tamaño informado por el repositorio no coincide.");try(InputStream in=new BufferedInputStream(conn.getInputStream());OutputStream out=new BufferedOutputStream(new FileOutputStream(dest))){byte[] b=new byte[65536];long nread=0;int n,last=-1;while((n=in.read(b))!=-1){if(cancelled!=null&&cancelled.si())throw new Audio.Cancelacion();out.write(b,0,n);nread+=n;if(progress!=null){int pct=total>0?(int)Math.min(99,nread*100/total):(int)Math.min(95,nread*95/Math.max(1,expected));if(pct!=last){last=pct;progress.porcentaje(pct);}}}}}finally{conn.disconnect();}}
    private static boolean jsonValido(File f){try{byte[] b=new byte[(int)Math.min(4096,f.length())];try(InputStream in=new FileInputStream(f)){int n=in.read(b);if(n<=0)return false;String s=new String(b,0,n,java.nio.charset.StandardCharsets.UTF_8);return s.contains("\"name\": \"htdemucs\"")&&s.contains("\"sources\"")&&s.contains("\"samplerate\": 44100")&&s.contains("\"segment_samples\": 343980")&&s.contains("\"nfft\": 4096")&&s.contains("\"dynamic_batch\": true");}}catch(Exception e){return false;}}
    static String sha256(File f,Audio.Cancelado c)throws Exception{MessageDigest md=MessageDigest.getInstance("SHA-256");try(InputStream in=new BufferedInputStream(new FileInputStream(f))){byte[] b=new byte[1<<20];int n;while((n=in.read(b))!=-1){if(c!=null&&c.si())throw new Audio.Cancelacion();md.update(b,0,n);}}StringBuilder out=new StringBuilder();for(byte b:md.digest())out.append(String.format(Locale.ROOT,"%02x",b&255));return out.toString();}
    static void borrar(Context c){File[] files=dir(c).listFiles();if(files!=null)for(File f:files)f.delete();}
}
