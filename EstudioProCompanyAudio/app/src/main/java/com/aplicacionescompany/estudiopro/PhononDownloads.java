package com.aplicacionescompany.estudiopro;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.KeyStore;
import java.util.Locale;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.net.ssl.HttpsURLConnection;

/** Direct Hugging Face downloads. The gated-model read token is encrypted at rest with Android Keystore. */
final class PhononDownloads {
    private PhononDownloads() {}
    private static final String PREFS="phonon_hf_auth";
    private static final String ALIAS="estudio_phonon_hf_token_aes_gcm";
    private static final String BASE="https://huggingface.co/gradium/phonon-40m-es/resolve/main/";
    private static final long MAX_MODEL=200L*1024*1024;
    private static final long MAX_VOICE=50L*1024*1024;
    private static final long MAX_SAMPLE=15L*1024*1024;

    interface Progress { void on(long done,long total,int percent); }
    interface Cancel { boolean yes(); }

    static boolean hasToken(Context c){return c.getSharedPreferences(PREFS,Context.MODE_PRIVATE).contains("token_cipher");}
    static void clearToken(Context c){c.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit().clear().apply();}
    static void storeToken(Context c,String token)throws Exception{
        String clean=token==null?"":token.trim();if(clean.length()<12||clean.length()>2048)throw new IOException("El token parece incompleto.");
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key());byte[] encrypted=cipher.doFinal(clean.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        SharedPreferences p=c.getSharedPreferences(PREFS,Context.MODE_PRIVATE);
        if(!p.edit().putString("token_iv",Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP)).putString("token_cipher",Base64.encodeToString(encrypted,Base64.NO_WRAP)).commit())throw new IOException("No pude guardar el token cifrado en este dispositivo.");
    }
    private static String token(Context c)throws Exception{
        SharedPreferences p=c.getSharedPreferences(PREFS,Context.MODE_PRIVATE);String iv=p.getString("token_iv",null),body=p.getString("token_cipher",null);
        if(iv==null||body==null)throw new IOException("Falta el token de lectura de Hugging Face.");
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(iv,Base64.NO_WRAP)));
        return new String(cipher.doFinal(Base64.decode(body,Base64.NO_WRAP)),java.nio.charset.StandardCharsets.UTF_8);
    }
    private static SecretKey key()throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);java.security.Key existing=ks.getKey(ALIAS,null);if(existing instanceof SecretKey)return (SecretKey)existing;
        KeyGenerator gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build());
        return gen.generateKey();
    }

    static File downloadSpanishCheckpoint(Context c,Progress progress,Cancel cancel)throws Exception{
        String bearer=token(c);File dir=new File(c.getCacheDir(),"phonon_hf_model_download");delete(dir);if(!dir.mkdirs())throw new IOException("No pude crear el espacio temporal para descargar Phonon.");
        String[] files={"config.json","tokenizer.json","model.q8.gguf"};
        try{
            for(int i=0;i<files.length;i++){
                check(cancel);final int index=i;File dst=new File(dir,files[i]);
                download(BASE+files[i],bearer,dst,MAX_MODEL,(done,total,pct)->{
                    int scaled=total>0?(int)Math.min(99,done*100/total):Math.min(99,pct);
                    int overall=(index*100+scaled)/files.length;
                    if(progress!=null)progress.on(done,total,overall);
                },cancel);
            }
            File weights=new File(dir,"model.q8.gguf");if(weights.length()<5_000_000L)throw new IOException("Hugging Face entregó un archivo de pesos demasiado pequeño; comprueba que tienes acceso al checkpoint.");
            return dir;
        }catch(Exception e){delete(dir);throw e;}
    }

    static File downloadPublicVoice(Context c,String voiceId,String filename,Progress progress,Cancel cancel)throws Exception{
        if(voiceId==null||!voiceId.matches("[A-Za-z0-9_-]{8,40}"))throw new IOException("Identificador de voz no válido.");
        File dir=new File(c.getCacheDir(),"phonon_hf_voice_download");delete(dir);if(!dir.mkdirs())throw new IOException("No pude preparar la descarga de voz.");
        File out=new File(dir,filename);
        try{download("https://huggingface.co/gradium/phonon-voices/resolve/main/voices/"+voiceId+".safetensors",null,out,MAX_VOICE,progress,cancel);
            if(out.length()<100)throw new IOException("Hugging Face devolvió un archivo de voz incompleto.");return out;
        }catch(Exception e){delete(dir);throw e;}
    }

    static File downloadPublicSample(Context c,String gender,String sampleFile,File destination,Progress progress,Cancel cancel)throws Exception{
        if(!"female".equals(gender)&&!"male".equals(gender))throw new IOException("Tipo de voz no válido para la muestra.");
        if(sampleFile==null||!sampleFile.matches("[1-6]_[a-z0-9_-]{2,40}_[A-Za-z0-9_-]{8,40}\\.ogg"))throw new IOException("Nombre de muestra no válido.");
        File dir=new File(c.getCacheDir(),"phonon_samples");if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("No pude preparar las muestras de voz.");
        File out=new File(dir,destination.getName());
        download("https://huggingface.co/gradium/phonon-voices/resolve/main/samples/es/es-mx/"+gender+"/"+sampleFile,null,out,MAX_SAMPLE,progress,cancel);
        if(out.length()<256)throw new IOException("La muestra descargada está vacía o incompleta.");
        return out;
    }

    private static void download(String address,String bearer,File dest,long limit,Progress progress,Cancel cancel)throws Exception{
        URL url=new URL(address);HttpURLConnection conn=null;InputStream input=null;File partial=new File(dest.getParentFile(),dest.getName()+".part");partial.delete();
        try{
            for(int hops=0;hops<7;hops++){
                check(cancel);conn=(HttpsURLConnection)url.openConnection();conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(25000);conn.setReadTimeout(45000);conn.setRequestProperty("Accept","application/octet-stream");conn.setRequestProperty("User-Agent","Estudio-Pro-Company/1.18-prealpha (Android)");
                if(bearer!=null&&"huggingface.co".equalsIgnoreCase(url.getHost()))conn.setRequestProperty("Authorization","Bearer "+bearer);
                int code=conn.getResponseCode();
                if(code>=300&&code<400){String location=conn.getHeaderField("Location");conn.disconnect();conn=null;if(location==null)throw new IOException("Hugging Face devolvió una redirección sin dirección.");url=new URL(url,location);continue;}
                if(code==401||code==403){String response=readError(conn);throw new IOException("Hugging Face rechazó el acceso ("+code+"). Abre la página del modelo, inicia sesión y acepta sus condiciones; comprueba que el token de solo lectura pertenece a esa cuenta y tiene acceso al modelo."+(response.isEmpty()?"":" Detalle: "+response));}
                if(code<200||code>=300){String response=readError(conn);throw new IOException("Hugging Face respondió HTTP "+code+(response.isEmpty()?"":" — "+response));}
                long total=conn.getContentLengthLong();if(total>limit)throw new IOException("El archivo anunciado supera el límite de seguridad de la descarga.");
                input=new BufferedInputStream(conn.getInputStream());try(java.io.OutputStream out=new BufferedOutputStream(new FileOutputStream(partial))){byte[] buffer=new byte[65536];long done=0;int n;while((n=input.read(buffer))!=-1){check(cancel);done+=n;if(done>limit)throw new IOException("La descarga superó el límite permitido.");out.write(buffer,0,n);if(progress!=null)progress.on(done,total,total>0?(int)Math.min(99,done*100/total):0);}out.flush();}
                if(partial.length()<1)throw new IOException("El archivo descargado está vacío.");if(total>=0&&partial.length()!=total)throw new IOException("La descarga quedó incompleta: recibí "+partial.length()+" de "+total+" bytes.");
                if(dest.exists()&&!dest.delete())throw new IOException("No pude reemplazar el archivo temporal.");if(!partial.renameTo(dest))throw new IOException("No pude terminar de guardar la descarga.");if(progress!=null)progress.on(dest.length(),dest.length(),100);return;
            }
            throw new IOException("Hugging Face redirigió demasiadas veces la descarga.");
        }finally{if(input!=null)try{input.close();}catch(Exception ignored){}if(conn!=null)conn.disconnect();if(partial.exists())partial.delete();}
    }
    private static String readError(HttpURLConnection c){try(InputStream in=c.getErrorStream()){if(in==null)return "";byte[] b=new byte[1200];int n=in.read(b);if(n<=0)return "";String s=new String(b,0,n,java.nio.charset.StandardCharsets.UTF_8).replaceAll("<[^>]*>"," ").replaceAll("\\s+"," ").trim();return s.length()>300?s.substring(0,300):s;}catch(Exception e){return "";}}
    private static void check(Cancel c)throws IOException{if(c!=null&&c.yes())throw new IOException("Descarga cancelada.");}
    static void delete(File f){if(f==null||!f.exists())return;if(f.isDirectory()){File[] list=f.listFiles();if(list!=null)for(File x:list)delete(x);}f.delete();}
}
