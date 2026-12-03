package com.aplicacionescompany.estudiopro;

import android.content.Context;
import android.net.Uri;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.pockettts.android.engine.NativePocketTts;

/** Pocket TTS on-device zero-shot voice cloning; model weights are downloaded on demand. */
final class PocketTtsLocal {
    private PocketTtsLocal() {}
    private static final String MODEL_URL = "https://github.com/The-unknown-Shadowman/PocketTTS-Android-Engine/releases/download/v0.5.5/PocketTTS-spanish-FP32.zip";
    private static final String MODEL_SHA256 = "f83dc41bd0d5c7634d385fdadef496881d398ca99d1886ff25d90cb59e384412";
    private static final long ZIP_SIZE = 207487086L;
    private static final long MAX_EXPANDED = 600L * 1024L * 1024L;
    private static final String[] REQUIRED = {"flow_lm_flow.onnx", "flow_lm_main.onnx", "mimi_decoder.onnx", "mimi_encoder.onnx", "text_conditioner.onnx", "tokenizer.model"};

    static File root(Context c) { return new File(c.getFilesDir(), "pockettts_spanish_fp32"); }
    static File models(Context c) { return new File(root(c), "models"); }
    static File voices(Context c) { return new File(root(c), "voices"); }
    static File referenceWav(Context c) { return new File(voices(c), "referencia_personal.wav"); }
    static boolean disponible(Context c) {
        for (String name : REQUIRED) { File f = new File(models(c), name); if (!f.isFile() || f.length() < 1000) return false; }
        return true;
    }

    static void descargar(Context c, Audio.Progreso progreso, Audio.Cancelado cancelado) throws Exception {
        File parent = c.getFilesDir();
        File zip = new File(parent, "pockettts-es-fp32.zip.part");
        File stage = new File(parent, "pockettts-es-install.part");
        borrar(stage); zip.delete();
        HttpURLConnection conn = (HttpURLConnection) new URL(MODEL_URL).openConnection();
        conn.setConnectTimeout(25000); conn.setReadTimeout(45000); conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("User-Agent", "Estudio-Pro-Company/1.9 experimental");
        try {
            int status = conn.getResponseCode();
            if (status < 200 || status >= 300) throw new Exception("GitHub respondió con HTTP " + status + " al descargar los modelos.");
            long contentLength = conn.getContentLengthLong();
            if (contentLength > 0 && contentLength != ZIP_SIZE) throw new Exception("El tamaño del paquete de Pocket TTS no coincide con el publicado.");
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            long total = 0;
            try (InputStream in = new BufferedInputStream(conn.getInputStream()); FileOutputStream fos = new FileOutputStream(zip); BufferedOutputStream out = new BufferedOutputStream(fos, 1 << 16)) {
                byte[] buf = new byte[1 << 16]; int n, last = -1;
                while ((n = in.read(buf)) != -1) {
                    comprobarCancelacion(cancelado); total += n;
                    if (total > ZIP_SIZE) throw new Exception("La descarga superó el tamaño esperado.");
                    out.write(buf, 0, n); digest.update(buf, 0, n);
                    int pct = (int) (total * 65 / ZIP_SIZE); if (pct != last && progreso != null) { last = pct; progreso.porcentaje(pct); }
                }
                out.flush(); fos.getFD().sync();
            }
            if (total != ZIP_SIZE) throw new Exception("La descarga quedó incompleta (" + total + " de " + ZIP_SIZE + " bytes).");
            if (!MODEL_SHA256.equals(hex(digest.digest()))) throw new Exception("La descarga no pasó la verificación SHA-256 del paquete oficial.");
            if (progreso != null) progreso.porcentaje(68);
            stage.mkdirs(); File modelDir = new File(stage, "models"); modelDir.mkdirs();
            Set<String> extracted = new HashSet<>(); long expanded = 0; int entries = 0;
            try (ZipInputStream in = new ZipInputStream(new BufferedInputStream(new FileInputStream(zip)))) {
                ZipEntry e; byte[] buf = new byte[1 << 16];
                while ((e = in.getNextEntry()) != null) {
                    comprobarCancelacion(cancelado); if (++entries > 100) throw new Exception("El paquete contiene demasiados archivos.");
                    String name = e.getName();
                    if (name.startsWith("/") || name.contains("..") || name.indexOf('\\') >= 0) throw new Exception("El paquete contiene una ruta no válida.");
                    File outFile = null;
                    if (name.startsWith("models/") && !e.isDirectory()) {
                        String leaf = name.substring("models/".length());
                        boolean allowed = false; for (String required : REQUIRED) if (required.equals(leaf)) { allowed = true; break; }
                        if (!allowed) throw new Exception("El paquete contiene un modelo inesperado.");
                        outFile = new File(modelDir, leaf); extracted.add(leaf);
                    } else if ("MODEL_LICENSE.txt".equals(name) && !e.isDirectory()) {
                        outFile = new File(stage, "MODEL_LICENSE.txt");
                    }
                    if (outFile != null) {
                        File par = outFile.getParentFile(); if (!par.isDirectory() && !par.mkdirs()) throw new Exception("No pude preparar el almacenamiento de los modelos.");
                        try (FileOutputStream os = new FileOutputStream(outFile)) {
                            int n; while ((n = in.read(buf)) != -1) {
                                comprobarCancelacion(cancelado); expanded += n;
                                if (expanded > MAX_EXPANDED) throw new Exception("El paquete se expandió más de lo permitido.");
                                os.write(buf, 0, n);
                            }
                        }
                    }
                    in.closeEntry();
                    if (progreso != null && entries % 2 == 0) progreso.porcentaje(Math.min(98, 68 + entries * 3));
                }
            }
            for (String required : REQUIRED) if (!extracted.contains(required) || new File(modelDir, required).length() < 1000) throw new Exception("Falta un archivo necesario del modelo: " + required);
            File target = root(c); borrar(target);
            if (!stage.renameTo(target)) throw new Exception("No pude colocar el modelo en el almacenamiento privado de la app.");
            if (progreso != null) progreso.porcentaje(100);
        } catch (Exception e) {
            borrar(stage); throw e;
        } finally {
            conn.disconnect(); zip.delete();
        }
    }

    static Uri generar(Context c, File referencia, String texto, Audio.Progreso progreso, Audio.Cancelado cancelado) throws Exception {
        if (!disponible(c)) throw new Exception("Descarga primero el modelo español de Pocket TTS.");
        if (texto == null || texto.trim().isEmpty()) throw new Exception("Escribe el texto que quieres generar.");
        if (texto.trim().length() > 300) throw new Exception("Para esta prueba el texto admite hasta 300 caracteres.");
        if (referencia == null || !referencia.isFile()) throw new Exception("Selecciona o graba una referencia de voz primero.");
        File voiceDir = voices(c); if (!voiceDir.isDirectory() && !voiceDir.mkdirs()) throw new Exception("No pude crear el almacenamiento privado de voz.");
        File pcm = new File(c.getCacheDir(), "pockettts_reference.pcm"); File wavRef = null;
        File result = new File(c.getCacheDir(), "pockettts_voice_result.wav");
        File raw = new File(c.getCacheDir(), "pockettts_voice_result.pcm");
        pcm.delete(); result.delete(); raw.delete();
        try {
            comprobarCancelacion(cancelado);
            Audio.decodificar(c, Uri.fromFile(referencia), pcm, progreso == null ? null : v -> progreso.porcentaje(Math.min(8, v * 8 / 100)), cancelado);
            long frames = pcm.length() / Audio.BYTES_MARCO;
            if (frames < 3L * Audio.HZ) throw new Exception("La referencia es demasiado corta; usa por lo menos 3 segundos de voz clara.");
            if (frames > 30L * Audio.HZ) throw new Exception("La referencia supera los 30 segundos. Para esta prueba usa una muestra más breve.");
            long seconds = frames / Audio.HZ;
            wavRef = new File(voiceDir, "referencia-" + hash(pcm).substring(0, 20) + ".wav");
            Audio.pcmAWav(pcm, wavRef, null, cancelado); pcm.delete();
            if (progreso != null) progreso.porcentaje(12);
            try (NativePocketTts engine = new NativePocketTts(models(c).getAbsolutePath(), voiceDir.getAbsolutePath(), "fp32", 0.7f, 1, 2, 250, 50);
                 RandomAccessFile audio = new RandomAccessFile(raw, "rw")) {
                audio.setLength(0); audio.write(new byte[44]);
                if (progreso != null) progreso.porcentaje(20);
                final long[] bytes = {0}; final byte[] chunk = new byte[8192];
                boolean ok = engine.synthesize(texto.trim(), wavRef.getAbsolutePath(), samples -> {
                    if (cancelado != null && cancelado.si()) return false;
                    try {
                        int used = 0;
                        for (float sample : samples) {
                            float value = Float.isFinite(sample) ? Math.max(-1f, Math.min(1f, sample)) : 0f;
                            int pcm16 = Math.round(value * 32767f);
                            chunk[used++] = (byte) pcm16; chunk[used++] = (byte) (pcm16 >>> 8);
                            if (used == chunk.length) { audio.write(chunk, 0, used); bytes[0] += used; used = 0; }
                        }
                        if (used > 0) { audio.write(chunk, 0, used); bytes[0] += used; }
                        return true;
                    } catch (Exception e) { return false; }
                });
                if (cancelado != null && cancelado.si()) throw new Audio.Cancelacion();
                if (!ok || bytes[0] < 24000) throw new Exception("Pocket TTS no pudo generar voz. Revisa que el modelo y el audio de referencia sean válidos.");
                writeWavHeader(audio, bytes[0], 24000, 1, 16);
                if (progreso != null) progreso.porcentaje(96);
            }
            if (!raw.renameTo(result)) throw new Exception("No pude finalizar el archivo de voz generado.");
            Uri saved = Audio.guardar(c, result, "Voz clonada Pocket TTS.wav", "audio/x-wav", false);
            if (progreso != null) progreso.porcentaje(100);
            return saved;
        } finally {
            pcm.delete(); raw.delete(); result.delete();
            if (wavRef != null) {
                String stem = wavRef.getName(); int dot = stem.lastIndexOf('.'); if (dot > 0) stem = stem.substring(0, dot);
                File cache = new File(voiceDir, ".cache"); new File(cache, stem + ".emb").delete(); new File(cache, stem + ".kv").delete();
                wavRef.delete();
            }
        }
    }

    static void borrarModelos(Context c) { borrar(root(c)); }
    private static void comprobarCancelacion(Audio.Cancelado c) throws Audio.Cancelacion { if (c != null && c.si()) throw new Audio.Cancelacion(); }
    private static String hash(File file) throws Exception { MessageDigest d=MessageDigest.getInstance("SHA-256"); try(InputStream in=new BufferedInputStream(new FileInputStream(file))){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)d.update(b,0,n);}return hex(d.digest()); }
    private static String hex(byte[] b) { StringBuilder s = new StringBuilder(); for (byte x : b) s.append(String.format(java.util.Locale.ROOT, "%02x", x & 255)); return s.toString(); }
    private static void writeWavHeader(RandomAccessFile f, long size, int sampleRate, int channels, int bits) throws Exception {
        if (size > 0xffffffffL - 36) throw new Exception("El audio generado es demasiado largo para WAV.");
        ByteBuffer h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        h.put(new byte[]{'R','I','F','F'}).putInt((int) (36 + size)).put(new byte[]{'W','A','V','E'});
        h.put(new byte[]{'f','m','t',' '}).putInt(16).putShort((short) 1).putShort((short) channels);
        h.putInt(sampleRate).putInt(sampleRate * channels * bits / 8).putShort((short) (channels * bits / 8)).putShort((short) bits);
        h.put(new byte[]{'d','a','t','a'}).putInt((int) size); f.seek(0); f.write(h.array()); f.getFD().sync();
    }
    private static void borrar(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) { File[] children = f.listFiles(); if (children != null) for (File child : children) borrar(child); }
        f.delete();
    }
}
