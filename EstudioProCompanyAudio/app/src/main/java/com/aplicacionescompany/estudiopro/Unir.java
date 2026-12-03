package com.aplicacionescompany.estudiopro;

import android.content.Context;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.net.Uri;

import java.io.File;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Une varios videos del teléfono en uno solo, sin volver a codificarlos: se copian los cuadros y el
 * audio tal como están, uno detrás de otro. Es muy rápido y no pierde calidad, pero solo funciona si
 * todos los videos tienen el mismo formato (lo normal cuando se grabaron con la misma cámara y los
 * mismos ajustes). Sin bibliotecas externas: solo MediaExtractor y MediaMuxer de Android.
 */
final class Unir {

    private Unir() {}

    /** Lo que hace falta saber de un video para poder unirlo con otros. */
    static final class Clip {
        Uri uri;
        String nombre;
        String mimeV = "";
        int ancho;
        int alto;
        int giro;
        boolean conAudio;
        String mimeA = "";
        int hz;
        int canales;
        long durUs;
        byte[] csd0;
        byte[] csd1;

        double segundos() {
            return durUs / 1e6;
        }
    }

    private static byte[] bytesDe(MediaFormat f, String clave) {
        try {
            ByteBuffer b = f.getByteBuffer(clave);
            if (b == null) return null;
            byte[] x = new byte[b.remaining()];
            b.duplicate().get(x);
            return x;
        } catch (Exception e) {
            return null;
        }
    }

    private static int entero(MediaFormat f, String clave, int porDefecto) {
        try {
            return f.containsKey(clave) ? f.getInteger(clave) : porDefecto;
        } catch (Exception e) {
            return porDefecto;
        }
    }

    /** Lee el formato del video: códec, tamaño, giro, audio y duración. */
    static Clip leer(Context c, Uri u, String nombre) throws Exception {
        MediaExtractor ex = new MediaExtractor();
        try {
            try {
                ex.setDataSource(c, u, null);
            } catch (Exception e) {
                throw new Exception("No pude abrir " + nombre + ". Puede que esté dañado o que no "
                        + "sea un video.");
            }
            Clip r = new Clip();
            r.uri = u;
            r.nombre = nombre;
            boolean hayV = false;
            long durV = 0;
            long durA = 0;
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat f = ex.getTrackFormat(i);
                String m = f.getString(MediaFormat.KEY_MIME);
                if (m == null) continue;
                long d = f.containsKey(MediaFormat.KEY_DURATION) ? f.getLong(MediaFormat.KEY_DURATION) : 0;
                if (m.startsWith("video/") && !hayV) {
                    hayV = true;
                    r.mimeV = m;
                    r.ancho = entero(f, MediaFormat.KEY_WIDTH, 0);
                    r.alto = entero(f, MediaFormat.KEY_HEIGHT, 0);
                    r.giro = entero(f, MediaFormat.KEY_ROTATION, 0);
                    r.csd0 = bytesDe(f, "csd-0");
                    r.csd1 = bytesDe(f, "csd-1");
                    durV = d;
                } else if (m.startsWith("audio/") && !r.conAudio) {
                    r.conAudio = true;
                    r.mimeA = m;
                    r.hz = entero(f, MediaFormat.KEY_SAMPLE_RATE, 0);
                    r.canales = entero(f, MediaFormat.KEY_CHANNEL_COUNT, 0);
                    durA = d;
                }
            }
            if (!hayV) throw new Exception(nombre + " no tiene imagen. Elige solo videos.");
            r.durUs = Math.max(durV, durA);
            return r;
        } finally {
            try {
                ex.release();
            } catch (Exception ignorada) {
                // nada
            }
        }
    }

    private static String tam(Clip c) {
        return c.ancho + " por " + c.alto;
    }

    /**
     * Dice por qué b no se puede unir a a, con palabras para la persona. Devuelve una cadena vacía si
     * sí se pueden unir.
     */
    static String incompatibilidad(Clip a, Clip b) {
        if (!a.mimeV.equals(b.mimeV)) {
            return b.nombre + " usa otro formato de video (" + b.mimeV.replace("video/", "")
                    + ") que " + a.nombre + " (" + a.mimeV.replace("video/", "") + ").";
        }
        if (a.ancho != b.ancho || a.alto != b.alto) {
            return b.nombre + " tiene otro tamaño (" + tam(b) + " píxeles) que " + a.nombre + " ("
                    + tam(a) + ").";
        }
        if (a.giro != b.giro) {
            return b.nombre + " está girado distinto que " + a.nombre
                    + ": uno se grabó vertical y el otro horizontal.";
        }
        if (a.conAudio != b.conAudio) {
            return (a.conAudio ? b.nombre : a.nombre) + " no tiene audio y el otro sí.";
        }
        if (a.conAudio && (!a.mimeA.equals(b.mimeA) || a.hz != b.hz || a.canales != b.canales)) {
            return b.nombre + " tiene un audio de otro tipo que " + a.nombre + ".";
        }
        if (!Arrays.equals(a.csd0, b.csd0) || !Arrays.equals(a.csd1, b.csd1)) {
            return b.nombre + " se grabó con otros ajustes de cámara que " + a.nombre + ".";
        }
        return "";
    }

    /** La primera incompatibilidad de la lista, comparando cada video con el primero; vacío si no hay. */
    static String revisar(List<Clip> clips) {
        for (int i = 1; i < clips.size(); i++) {
            String s = incompatibilidad(clips.get(0), clips.get(i));
            if (!s.isEmpty()) return s;
        }
        return "";
    }

    private static int pista(MediaExtractor e, String prefijo) {
        for (int i = 0; i < e.getTrackCount(); i++) {
            String m = e.getTrackFormat(i).getString(MediaFormat.KEY_MIME);
            if (m != null && m.startsWith(prefijo)) return i;
        }
        return -1;
    }

    /** Une los videos en el orden de la lista y guarda el MP4 en destino. */
    static void unir(Context c, List<Clip> clips, File destino, Audio.Progreso prog,
            Audio.Cancelado can) throws Exception {
        if (clips.size() < 2) throw new Exception("Elige al menos dos videos.");
        String problema = revisar(clips);
        if (!problema.isEmpty()) throw new Exception(problema);
        long totalUs = 0;
        for (Clip k : clips) totalUs += Math.max(1, k.durUs);

        destino.delete();
        MediaMuxer mx = null;
        boolean iniciado = false;
        try {
            Clip primero = clips.get(0);
            MediaFormat fv = null;
            MediaFormat fa = null;
            MediaExtractor e0 = new MediaExtractor();
            try {
                e0.setDataSource(c, primero.uri, null);
                int iv = pista(e0, "video/");
                int ia = pista(e0, "audio/");
                if (iv >= 0) fv = e0.getTrackFormat(iv);
                if (ia >= 0) fa = e0.getTrackFormat(ia);
            } finally {
                e0.release();
            }
            if (fv == null) throw new Exception("No pude leer el video de " + primero.nombre + ".");
            mx = new MediaMuxer(destino.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            if (primero.giro != 0) mx.setOrientationHint(primero.giro);
            final int pv = mx.addTrack(fv);
            final int pa = fa != null ? mx.addTrack(fa) : -1;
            mx.start();
            iniciado = true;

            final ByteBuffer buf = ByteBuffer.allocate(8 << 20);
            final MediaCodec.BufferInfo bi = new MediaCodec.BufferInfo();
            long base = 0;
            int ultimoPct = -1;
            for (Clip k : clips) {
                MediaExtractor ev = new MediaExtractor();
                MediaExtractor ea = null;
                try {
                    ev.setDataSource(c, k.uri, null);
                    int iv = pista(ev, "video/");
                    if (iv < 0) throw new Exception("No pude leer el video de " + k.nombre + ".");
                    ev.selectTrack(iv);
                    if (pa >= 0) {
                        ea = new MediaExtractor();
                        ea.setDataSource(c, k.uri, null);
                        int ia = pista(ea, "audio/");
                        if (ia < 0) throw new Exception("No pude leer el audio de " + k.nombre + ".");
                        ea.selectTrack(ia);
                    }
                    long tv0 = ev.getSampleTime();
                    long ta0 = ea != null ? ea.getSampleTime() : -1;
                    long ini = tv0 >= 0 ? tv0 : 0;
                    if (ta0 >= 0 && (tv0 < 0 || ta0 < ini)) ini = ta0;
                    long ultimoV = ini;
                    long ultimoA = ini;
                    long pasoV = 33333;
                    long pasoA = 23220;
                    long prevV = -1;
                    long prevA = -1;
                    boolean finV = false;
                    boolean finA = ea == null;
                    while (!finV || !finA) {
                        if (can != null && can.si()) throw new Audio.Cancelacion();
                        long tv = finV ? Long.MAX_VALUE : ev.getSampleTime();
                        if (!finV && tv < 0) {
                            finV = true;
                            tv = Long.MAX_VALUE;
                        }
                        long ta = finA ? Long.MAX_VALUE : ea.getSampleTime();
                        if (!finA && ta < 0) {
                            finA = true;
                            ta = Long.MAX_VALUE;
                        }
                        if (finV && finA) break;
                        boolean video = !finV && (finA || tv <= ta);
                        MediaExtractor e = video ? ev : ea;
                        long t = video ? tv : ta;
                        buf.clear();
                        int n = e.readSampleData(buf, 0);
                        if (n < 0) {
                            if (video) finV = true;
                            else finA = true;
                            continue;
                        }
                        bi.offset = 0;
                        bi.size = n;
                        bi.presentationTimeUs = base + Math.max(0, t - ini);
                        bi.flags = (e.getSampleFlags() & MediaExtractor.SAMPLE_FLAG_SYNC) != 0
                                ? MediaCodec.BUFFER_FLAG_KEY_FRAME : 0;
                        mx.writeSampleData(video ? pv : pa, buf, bi);
                        if (video) {
                            if (prevV >= 0 && t - prevV > 0) pasoV = t - prevV;
                            prevV = t;
                            ultimoV = Math.max(ultimoV, t);
                        } else {
                            if (prevA >= 0 && t - prevA > 0) pasoA = t - prevA;
                            prevA = t;
                            ultimoA = Math.max(ultimoA, t);
                        }
                        e.advance();
                        if (prog != null) {
                            long hecho = base + Math.max(0, t - ini);
                            int pct = (int) Math.min(99, hecho * 100 / totalUs);
                            if (pct != ultimoPct) {
                                ultimoPct = pct;
                                prog.porcentaje(pct);
                            }
                        }
                    }
                    long fin = ultimoV + pasoV;
                    if (ea != null) fin = Math.max(fin, ultimoA + pasoA);
                    base += Math.max(1, fin - ini);
                } finally {
                    try {
                        ev.release();
                    } catch (Exception ignorada) {
                        // nada
                    }
                    if (ea != null) {
                        try {
                            ea.release();
                        } catch (Exception ignorada) {
                            // nada
                        }
                    }
                }
            }
        } catch (Exception e) {
            if (mx != null) {
                try {
                    if (iniciado) mx.stop();
                } catch (Exception ignorada) {
                    // nada
                }
                try {
                    mx.release();
                } catch (Exception ignorada) {
                    // nada
                }
                mx = null;
            }
            destino.delete();
            throw e;
        }
        try {
            mx.stop();
        } finally {
            mx.release();
        }
        if (prog != null) prog.porcentaje(100);
    }

    /** Una duración corta para decirla, como 1 minuto y 5 segundos. */
    static String texto(double seg) {
        long s = Math.round(seg);
        long m = s / 60;
        long r = s % 60;
        if (m > 0) return m + (m == 1 ? " minuto" : " minutos") + (r > 0 ? " y " + r
                + (r == 1 ? " segundo" : " segundos") : "");
        return String.format(Locale.US, "%d", r) + (r == 1 ? " segundo" : " segundos");
    }
}
