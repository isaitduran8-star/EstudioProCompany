package com.aplicacionescompany.estudiopro;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

/** Efectos sencillos, por bloques y con memoria fija, para el audio PCM de trabajo. */
final class AudioProcesamiento {
    private AudioProcesamiento() {}

    /**
     * Aplica fundidos, normalización de pico opcional y una puerta de ruido conservadora.
     * La puerta atenúa únicamente señal por debajo del umbral: no separa voz y ruido que se
     * superponen y puede cortar voces suaves; se ofrece como herramienta opcional, no automática.
     */
    static void procesar(File entrada, File salida, double fundidoEntradaSeg,
            double fundidoSalidaSeg, boolean normalizar, int puertaUmbralPct,
            Audio.Progreso progreso, Audio.Cancelado cancelado) throws Exception {
        final long total = entrada.length() / Audio.BYTES_MARCO;
        if (total <= 0) throw new IllegalArgumentException("El audio está vacío.");
        final int pico = normalizar ? Audio.picoPcm(entrada) : 0;
        final double ganancia = normalizar && pico > 0 ? Math.min(8.0, 29203.0 / pico) : 1.0;
        final long fadeIn = Math.max(0L, Math.round(fundidoEntradaSeg * Audio.HZ));
        final long fadeOut = Math.max(0L, Math.round(fundidoSalidaSeg * Audio.HZ));
        final double umbral = Math.max(0, Math.min(20, puertaUmbralPct)) * 327.67;
        final boolean puerta = puertaUmbralPct > 0;
        final int bloque = 8192;
        short[] muestras = new short[bloque * 2];
        salida.delete();
        double puertaGanancia = 1.0;
        try (Audio.Lector lector = new Audio.Lector(entrada);
                OutputStream out = new BufferedOutputStream(new FileOutputStream(salida), 1 << 16)) {
            long procesados = 0;
            int ultima = -1;
            int n;
            while ((n = lector.leer(muestras, 0, bloque)) > 0) {
                if (cancelado != null && cancelado.si()) throw new Audio.Cancelacion();
                for (int i = 0; i < n; i++) {
                    long marco = procesados + i;
                    double factor = ganancia;
                    if (fadeIn > 0 && marco < fadeIn) {
                        double x = Math.max(0, Math.min(1, (double) marco / fadeIn));
                        factor *= 0.5 - 0.5 * Math.cos(Math.PI * x);
                    }
                    if (fadeOut > 0 && marco >= total - fadeOut) {
                        double x = Math.max(0, Math.min(1, (double) (total - marco) / fadeOut));
                        factor *= 0.5 - 0.5 * Math.cos(Math.PI * x);
                    }
                    int ix = i * 2;
                    int peakMarco = Math.max(Math.abs((int) muestras[ix]), Math.abs((int) muestras[ix + 1]));
                    if (puerta) {
                        double objetivo = peakMarco < umbral ? 0.0 : 1.0;
                        double velocidad = objetivo < puertaGanancia ? 0.035 : 0.12;
                        puertaGanancia += (objetivo - puertaGanancia) * velocidad;
                        factor *= puertaGanancia;
                    }
                    muestras[ix] = limitar(muestras[ix] * factor);
                    muestras[ix + 1] = limitar(muestras[ix + 1] * factor);
                }
                byte[] bytes = new byte[n * Audio.BYTES_MARCO];
                int j = 0;
                for (int i = 0; i < n * 2; i++) {
                    short v = muestras[i];
                    bytes[j++] = (byte) v;
                    bytes[j++] = (byte) (v >>> 8);
                }
                out.write(bytes);
                procesados += n;
                if (progreso != null) {
                    int pct = (int) Math.min(99, procesados * 100 / total);
                    if (pct != ultima) { ultima = pct; progreso.porcentaje(pct); }
                }
            }
        } catch (Exception e) {
            salida.delete();
            throw e;
        }
        if (progreso != null) progreso.porcentaje(100);
    }

    /** Añade silencio PCM real al inicio y/o final, por bloques y sin cargar el audio en memoria. */
    static void agregarSilencio(File entrada, File salida, long inicioMarcos, long finalMarcos,
            Audio.Progreso progreso, Audio.Cancelado cancelado) throws Exception {
        if (!entrada.isFile() || entrada.length() % Audio.BYTES_MARCO != 0)
            throw new IllegalArgumentException("El audio de trabajo no es válido.");
        inicioMarcos = Math.max(0, inicioMarcos);
        finalMarcos = Math.max(0, finalMarcos);
        long total = entrada.length() / Audio.BYTES_MARCO;
        long completo = inicioMarcos + total + finalMarcos;
        byte[] silencio = new byte[1 << 16];
        byte[] bloque = new byte[1 << 16];
        salida.delete();
        try (java.io.OutputStream out = new BufferedOutputStream(new FileOutputStream(salida), 1 << 16);
             java.io.InputStream in = new java.io.BufferedInputStream(new java.io.FileInputStream(entrada), 1 << 16)) {
            long escritos = 0;
            long quedan = inicioMarcos * Audio.BYTES_MARCO;
            while (quedan > 0) {
                if (cancelado != null && cancelado.si()) throw new Audio.Cancelacion();
                int n = (int) Math.min(silencio.length, quedan);
                n -= n % Audio.BYTES_MARCO;
                out.write(silencio, 0, n); quedan -= n; escritos += n / Audio.BYTES_MARCO;
            }
            int n;
            while ((n = in.read(bloque)) != -1) {
                if (cancelado != null && cancelado.si()) throw new Audio.Cancelacion();
                out.write(bloque, 0, n); escritos += n / Audio.BYTES_MARCO;
                if (progreso != null) progreso.porcentaje((int)Math.min(99, escritos * 100 / Math.max(1, completo)));
            }
            quedan = finalMarcos * Audio.BYTES_MARCO;
            while (quedan > 0) {
                if (cancelado != null && cancelado.si()) throw new Audio.Cancelacion();
                int z = (int)Math.min(silencio.length, quedan);
                z -= z % Audio.BYTES_MARCO;
                out.write(silencio, 0, z); quedan -= z; escritos += z / Audio.BYTES_MARCO;
            }
        } catch (Exception e) { salida.delete(); throw e; }
        if (progreso != null) progreso.porcentaje(100);
    }

    static void limitarPicos(File entrada,File salida,Audio.Progreso progreso,Audio.Cancelado cancelado)throws Exception{
        long total=entrada.length()/Audio.BYTES_MARCO,done=0;double threshold=23170.0,gain=1.0,attack=.25,release=.002;short[] s=new short[8192*2];salida.delete();
        try(Audio.Lector reader=new Audio.Lector(entrada);OutputStream out=new BufferedOutputStream(new FileOutputStream(salida),1<<16)){int n;while((n=reader.leer(s,0,8192))>0){if(cancelado!=null&&cancelado.si())throw new Audio.Cancelacion();for(int i=0;i<n;i++){double peak=Math.max(Math.abs((int)s[i*2]),Math.abs((int)s[i*2+1]));double target=peak>threshold?threshold/peak:1.0;gain+=(target-gain)*(target<gain?attack:release);s[i*2]=limitar(s[i*2]*gain);s[i*2+1]=limitar(s[i*2+1]*gain);}byte[] b=new byte[n*Audio.BYTES_MARCO];for(int i=0;i<n*2;i++){b[i*2]=(byte)s[i];b[i*2+1]=(byte)(s[i]>>>8);}out.write(b);done+=n;if(progreso!=null)progreso.porcentaje((int)Math.min(100,done*100/Math.max(1,total)));}}catch(Exception e){salida.delete();throw e;}if(progreso!=null)progreso.porcentaje(100);
    }

    /** Quita solo el centro de pausas internas largas y de bajo nivel, conservando 120 ms a cada lado. */
    static void quitarSilencios(File entrada, File salida, int umbralPct, double minimoSeg,
            Audio.Progreso progreso, Audio.Cancelado cancelado) throws Exception {
        final long total = entrada.length() / Audio.BYTES_MARCO;
        if (total <= 0) throw new IllegalArgumentException("El audio está vacío.");
        final long ventana = Math.max(1, Audio.HZ / 10);
        final long minimo = Math.max(ventana, Math.round(minimoSeg * Audio.HZ));
        final double umbral = Math.max(1, Math.min(20, umbralPct)) * 327.67;
        java.util.ArrayList<long[]> pausas = new java.util.ArrayList<>();
        try (Audio.Lector l = new Audio.Lector(entrada)) {
            short[] b = new short[(int) (ventana * 2)];
            long pos = 0, inicioPausa = -1;
            while (pos < total) {
                if (cancelado != null && cancelado.si()) throw new Audio.Cancelacion();
                int n = l.leer(b, 0, (int) Math.min(ventana, total - pos));
                if (n <= 0) break;
                double sum = 0;
                for (int i = 0; i < n * 2; i++) sum += (double) b[i] * b[i];
                double rms = Math.sqrt(sum / Math.max(1, n * 2));
                if (rms < umbral) { if (inicioPausa < 0) inicioPausa = pos; }
                else if (inicioPausa >= 0) {
                    long fin = pos;
                    if (inicioPausa > 0 && fin < total && fin - inicioPausa >= minimo)
                        pausas.add(new long[] {inicioPausa, fin});
                    inicioPausa = -1;
                }
                pos += n;
                if (progreso != null) progreso.porcentaje((int) Math.min(45, pos * 45 / total));
            }
            if (inicioPausa >= 0 && inicioPausa > 0 && total - inicioPausa >= minimo)
                pausas.add(new long[] {inicioPausa, total});
        }
        if (pausas.isEmpty()) throw new IllegalArgumentException("No encontré pausas internas que superen la duración y el umbral elegidos.");
        salida.delete();
        long margen = Audio.HZ * 12 / 100;
        long cursor = 0;
        try (Audio.Lector l = new Audio.Lector(entrada);
                OutputStream out = new BufferedOutputStream(new FileOutputStream(salida), 1 << 16)) {
            for (int i = 0; i < pausas.size(); i++) {
                if (cancelado != null && cancelado.si()) throw new Audio.Cancelacion();
                long[] pausa = pausas.get(i);
                long ini = Math.min(pausa[1], pausa[0] + margen);
                long fin = Math.max(ini, pausa[1] - margen);
                escribirTramo(l, out, cursor, ini, cancelado);
                cursor = fin;
                if (progreso != null) progreso.porcentaje(45 + (i + 1) * 55 / pausas.size());
            }
            escribirTramo(l, out, cursor, total, cancelado);
        } catch (Exception e) { salida.delete(); throw e; }
        if (progreso != null) progreso.porcentaje(100);
    }

    private static void escribirTramo(Audio.Lector l, OutputStream out, long desde, long hasta,
            Audio.Cancelado cancelado) throws Exception {
        l.buscar(desde);
        byte[] bytes = new byte[1 << 16];
        short[] samples = new short[8192 * 2];
        long quedan = Math.max(0, hasta - desde);
        while (quedan > 0) {
            if (cancelado != null && cancelado.si()) throw new Audio.Cancelacion();
            int n = l.leer(samples, 0, (int) Math.min(8192, quedan));
            if (n <= 0) break;
            int k = 0;
            for (int i = 0; i < n * 2; i++) { short v = samples[i]; bytes[k++] = (byte) v; bytes[k++] = (byte) (v >>> 8); }
            out.write(bytes, 0, k);
            quedan -= n;
        }
    }

    private static short limitar(double n) {
        return (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(n)));
    }
}
