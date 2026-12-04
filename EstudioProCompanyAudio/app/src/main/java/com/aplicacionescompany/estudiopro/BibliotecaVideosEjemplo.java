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
    static final String PELICULA_TITULO = "Big Buck Bunny: película completa en baja resolución";
    static final String PELICULA_ZIP_URL = "https://download.blender.org/peach/bigbuckbunny_movies/BigBuckBunny_320x180.mp4.zip";
    static final long PELICULA_ZIP_TAMANO = 64657225L;
    static final String PELICULA_ZIP_SHA256 = "109e3ede8790bd633f374ca311d9cc61dce8d7f98f5b0797ca98199c9fbceedf";
    static final long PELICULA_TAMANO = 64657027L;
    static final String PELICULA_SHA256 = "f78f39603e6774907f2faafabf26a667f4a6fc31769ec304a8a8f7c62d280508";

    static void descargarCompleto(Context context, File destino, Audio.Progreso progreso,
            Audio.Cancelado cancelado) throws Exception {
        File zipFile = new File(destino.getParentFile(), destino.getName() + ".zip.part");
        zipFile.delete(); destino.delete();
        try {
            descargarVerificado(PELICULA_ZIP_URL, zipFile, PELICULA_ZIP_TAMANO, PELICULA_ZIP_SHA256,
                    progreso, cancelado, 0, 45);
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            long total = 0;
            boolean found = false;
            try (java.util.zip.ZipInputStream zip = new java.util.zip.ZipInputStream(new BufferedInputStream(new java.io.FileInputStream(zipFile)));
                 java.io.OutputStream out = new BufferedOutputStream(new FileOutputStream(destino))) {
                java.util.zip.ZipEntry entry;
                byte[] buffer = new byte[32768];
                while ((entry = zip.getNextEntry()) != null) {
                    if (entry.isDirectory()) { zip.closeEntry(); continue; }
                    if (found || !"BigBuckBunny_320x180.mp4".equals(entry.getName())) {
                        throw new java.io.IOException("El paquete del video contiene un archivo inesperado.");
                    }
                    found = true;
                    int n;
                    while ((n = zip.read(buffer)) != -1) {
                        if (cancelado != null && cancelado.si()) throw new Audio.Cancelacion();
                        total += n;
                        if (total > PELICULA_TAMANO) throw new java.io.IOException("La película supera el tamaño publicado.");
                        digest.update(buffer, 0, n); out.write(buffer, 0, n);
                        if (progreso != null) progreso.porcentaje(45 + (int) Math.min(54, total * 54 / PELICULA_TAMANO));
                    }
                    zip.closeEntry();
                }
            }
            StringBuilder hex = new StringBuilder();
            for (byte b : digest.digest()) hex.append(String.format(java.util.Locale.ROOT, "%02x", b & 0xff));
            if (!found || total != PELICULA_TAMANO || !PELICULA_SHA256.equals(hex.toString())) {
                throw new java.io.IOException("La película descargada no pasó la comprobación de integridad.");
            }
            if (progreso != null) progreso.porcentaje(100);
        } catch (Exception e) {
            destino.delete();
            throw e;
        } finally {
            zipFile.delete();
        }
    }

    private static void descargarVerificado(String url, File destino, long expectedSize, String expectedSha,
            Audio.Progreso progreso, Audio.Cancelado cancelado, int start, int end) throws Exception {
        HttpURLConnection conexion = null;
        try {
            conexion = (HttpURLConnection) new URL(url).openConnection();
            conexion.setConnectTimeout(20000); conexion.setReadTimeout(30000);
            conexion.setInstanceFollowRedirects(true);
            conexion.setRequestProperty("User-Agent", "EstudioProCompany/2.1 (sample-media downloader)");
            int codigo = conexion.getResponseCode();
            if (codigo != HttpURLConnection.HTTP_OK) throw new java.io.IOException("El proveedor respondió HTTP " + codigo + ".");
            long declared = conexion.getContentLengthLong();
            if (declared > 0 && declared != expectedSize) throw new java.io.IOException("El tamaño publicado cambió; detuve la descarga para volver a verificarla.");
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            long total = 0;
            try (InputStream in = new BufferedInputStream(conexion.getInputStream());
                 java.io.OutputStream out = new BufferedOutputStream(new FileOutputStream(destino))) {
                byte[] buffer = new byte[32768]; int n;
                while ((n = in.read(buffer)) != -1) {
                    if (cancelado != null && cancelado.si()) throw new Audio.Cancelacion();
                    total += n;
                    if (total > expectedSize) throw new java.io.IOException("La descarga superó el tamaño esperado.");
                    digest.update(buffer, 0, n); out.write(buffer, 0, n);
                    if (progreso != null) progreso.porcentaje(start + (int) Math.min(end - start - 1, total * (end - start - 1) / expectedSize));
                }
            }
            StringBuilder hex = new StringBuilder();
            for (byte b : digest.digest()) hex.append(String.format(java.util.Locale.ROOT, "%02x", b & 0xff));
            if (total != expectedSize || !expectedSha.equals(hex.toString())) throw new java.io.IOException("El paquete descargado no pasó la comprobación de integridad.");
        } finally { if (conexion != null) conexion.disconnect(); }
    }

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
