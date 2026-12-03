package com.aplicacionescompany.estudiopro;

import android.content.Context;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/** Descargas directas de recursos de ejemplo con origen y atribución comprobados. */
final class BibliotecaVideosEjemplo {
    private BibliotecaVideosEjemplo() {}

    static final String TITULO = "Big Buck Bunny: tráiler";
    static final String AUTOR = "(c) copyright 2008, Blender Foundation / www.bigbuckbunny.org";
    static final String DETALLE_URL = "https://peach.blender.org/about/";
    static final String GUIA_URL = "https://creativecommons.org/licenses/by/3.0/";
    static final String VIDEO_URL = "https://download.blender.org/peach/trailer/trailer_iphone.m4v";
    static final long TAMANO = 3889885L;
    static final String SHA256 = "2e09da35a9093921001a6f0a01fc544ba20a84588c4f9bc9a52b506888478280";

    static void descargar(Context context, File destino, Audio.Progreso progreso,
            Audio.Cancelado cancelado) throws Exception {
        HttpURLConnection conexion = null;
        try {
            conexion = (HttpURLConnection) new URL(VIDEO_URL).openConnection();
            conexion.setConnectTimeout(20000);
            conexion.setReadTimeout(30000);
            conexion.setInstanceFollowRedirects(true);
            conexion.setRequestProperty("Accept", "video/mp4,application/octet-stream;q=0.9,*/*;q=0.5");
            conexion.setRequestProperty("User-Agent", "EstudioProCompany/1.1 (sample-media downloader)");
            int codigo = conexion.getResponseCode();
            if (codigo != HttpURLConnection.HTTP_OK) {
                throw new java.io.IOException("El proveedor respondió HTTP " + codigo + ".");
            }
            long esperado = conexion.getContentLengthLong();
            if (esperado > 0 && esperado != TAMANO) {
                throw new java.io.IOException("El tamaño publicado cambió; cancelé la descarga para verificar el recurso antes de guardarlo.");
            }
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            long total = 0;
            try (InputStream in = new BufferedInputStream(conexion.getInputStream());
                 java.io.OutputStream out = new BufferedOutputStream(new FileOutputStream(destino))) {
                byte[] buffer = new byte[32768];
                int n;
                while ((n = in.read(buffer)) != -1) {
                    if (cancelado != null && cancelado.si()) throw new Audio.Cancelacion();
                    total += n;
                    if (total > TAMANO) throw new java.io.IOException("El archivo superó el tamaño comprobado.");
                    digest.update(buffer, 0, n);
                    out.write(buffer, 0, n);
                    if (progreso != null) progreso.porcentaje((int) Math.min(99, total * 100 / TAMANO));
                }
            }
            StringBuilder hex = new StringBuilder();
            for (byte b : digest.digest()) hex.append(String.format(java.util.Locale.ROOT, "%02x", b & 0xff));
            if (total != TAMANO || !SHA256.equals(hex.toString())) {
                throw new java.io.IOException("El archivo descargado no pasó la comprobación de integridad; no lo guardé en la biblioteca.");
            }
            if (progreso != null) progreso.porcentaje(100);
        } finally {
            if (conexion != null) conexion.disconnect();
        }
    }
}
