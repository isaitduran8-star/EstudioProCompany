package com.aplicacionescompany.estudiopro;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** Escritura sencilla de etiquetas ID3v2.3 de MP3, preservando el flujo MPEG original. */
final class EtiquetasMp3 {
    private EtiquetasMp3() {}

    static void escribir(Context context, Uri origen, File destino, String titulo, String artista,
            String album, Audio.Progreso progreso, Audio.Cancelado cancelado) throws Exception {
        ContentResolver resolver = context.getContentResolver();
        try (InputStream input = resolver.openInputStream(origen)) {
            if (input == null) throw new Exception("No pude leer el MP3.");
            byte[] cabecera = new byte[10];
            int leidos = 0;
            while (leidos < cabecera.length) { int n = input.read(cabecera, leidos, cabecera.length - leidos); if (n < 0) break; leidos += n; }
            long salto = 0;
            boolean teniaTag = leidos == 10 && cabecera[0] == 'I' && cabecera[1] == 'D' && cabecera[2] == '3';
            if (teniaTag) {
                // La cabecera ID3 de diez bytes ya se leyó; solo se salta el cuerpo y, si existe, el footer.
                salto = synchsafe(cabecera, 6);
                if ((cabecera[5] & 0x10) != 0) salto += 10;
            }
            long saltados = 0;
            while (saltados < salto) { long n = input.skip(salto - saltados); if (n <= 0) { if (input.read() < 0) break; n = 1; } saltados += n; }
            destino.delete();
            try (OutputStream out = new BufferedOutputStream(new FileOutputStream(destino), 1 << 16)) {
                byte[] tag = etiqueta(titulo, artista, album);
                out.write(tag);
                if (!teniaTag && leidos > 0) out.write(cabecera, 0, leidos);
                byte[] bloque = new byte[1 << 16]; long total = 0; int n;
                while ((n = input.read(bloque)) != -1) {
                    if (cancelado != null && cancelado.si()) throw new Audio.Cancelacion();
                    out.write(bloque, 0, n); total += n;
                    if (progreso != null && total % (1 << 20) < n) progreso.porcentaje(10);
                }
            }
        } catch (Exception e) { destino.delete(); throw e; }
        if (progreso != null) progreso.porcentaje(100);
    }

    private static byte[] etiqueta(String titulo, String artista, String album) throws Exception {
        java.io.ByteArrayOutputStream frames = new java.io.ByteArrayOutputStream();
        frame(frames, "TIT2", titulo); frame(frames, "TPE1", artista); frame(frames, "TALB", album);
        byte[] body = frames.toByteArray();
        java.io.ByteArrayOutputStream result = new java.io.ByteArrayOutputStream();
        result.write(new byte[] {'I','D','3',3,0,0});
        result.write(new byte[] {(byte)((body.length >>> 21)&0x7f),(byte)((body.length >>> 14)&0x7f),
                (byte)((body.length >>> 7)&0x7f),(byte)(body.length&0x7f)});
        result.write(body);
        return result.toByteArray();
    }

    private static void frame(OutputStream out, String id, String value) throws Exception {
        if (value == null || value.trim().isEmpty()) return;
        java.io.ByteArrayOutputStream payload = new java.io.ByteArrayOutputStream();
        payload.write(1); payload.write(0xff); payload.write(0xfe);
        payload.write(value.trim().getBytes(StandardCharsets.UTF_16LE));
        byte[] b = payload.toByteArray();
        out.write(id.getBytes(StandardCharsets.US_ASCII));
        out.write(new byte[] {(byte)(b.length >>> 24),(byte)(b.length >>> 16),(byte)(b.length >>> 8),(byte)b.length,0,0});
        out.write(b);
    }

    private static int synchsafe(byte[] b, int p) {
        return ((b[p]&0x7f)<<21)|((b[p+1]&0x7f)<<14)|((b[p+2]&0x7f)<<7)|(b[p+3]&0x7f);
    }
}
