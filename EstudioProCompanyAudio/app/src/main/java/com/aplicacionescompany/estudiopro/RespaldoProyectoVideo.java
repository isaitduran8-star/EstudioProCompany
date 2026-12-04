package com.aplicacionescompany.estudiopro;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** Respaldo portable de proyecto de video, con copia de imágenes y audio. */
final class RespaldoProyectoVideo {
    private static final long MAX_BYTES = 1024L * 1024L * 1024L;
    private static final int MAX_ASSETS = 200;
    private static final String FORMAT = "estudiopro-video-project";

    private RespaldoProyectoVideo() {}

    private static final class Source {
        String id;
        final Uri uri;
        final String name;
        final String mime;
        long size;
        String sha;
        Source(String id, Uri uri, String name, String mime) {
            this.id = id; this.uri = uri; this.name = name; this.mime = mime;
        }
    }

    static final class Restored {
        final JSONObject project;
        File mediaDirectory;
        final String originalName;
        Restored(JSONObject project, File mediaDirectory, String originalName) {
            this.project = project; this.mediaDirectory = mediaDirectory; this.originalName = originalName;
        }
    }

    static void crear(Context context, String projectName, File destination,
            Audio.Progreso progress, Audio.Cancelado cancel) throws Exception {
        JSONObject project = Proyectos.cargar(context, projectName);
        LinkedHashMap<String, Source> byUri = new LinkedHashMap<>();
        String audio = project.optString("audioUri", "");
        if (!audio.isEmpty()) byUri.put(audio, source(context, audio, "audio"));
        JSONArray images = project.optJSONArray("imagenes");
        if (images != null) {
            if (images.length() > MAX_ASSETS) throw new Exception("El proyecto tiene demasiados archivos para respaldarlo de una sola vez.");
            for (int i = 0; i < images.length(); i++) {
                JSONObject image = images.getJSONObject(i);
                String value = image.optString("uri", "");
                if (!value.isEmpty() && !byUri.containsKey(value)) byUri.put(value, source(context, value, "imagen"));
            }
        }
        if (byUri.size() > MAX_ASSETS) throw new Exception("El proyecto tiene demasiados archivos para respaldarlo de una sola vez.");

        ArrayList<Source> sources = new ArrayList<>(byUri.values());
        for (int i = 0; i < sources.size(); i++) sources.get(i).id = "asset_" + i;
        for (Map.Entry<String, Source> e : byUri.entrySet()) {
            String ref = "estudiopro-backup://" + e.getValue().id;
            if (e.getKey().equals(audio)) project.put("audioUri", ref);
            if (images != null) {
                for (int i = 0; i < images.length(); i++) {
                    JSONObject image = images.getJSONObject(i);
                    if (e.getKey().equals(image.optString("uri", ""))) image.put("uri", ref);
                }
            }
        }

        long total = 0;
        JSONObject manifest = new JSONObject();
        manifest.put("format", FORMAT);
        manifest.put("version", 1);
        manifest.put("projectName", Proyectos.limpio(projectName));
        JSONArray assetList = new JSONArray();
        try (ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(destination)))) {
            putText(zip, "project.json", project.toString());
            byte[] buffer = new byte[65536];
            for (int i = 0; i < sources.size(); i++) {
                check(cancel);
                Source src = sources.get(i);
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                long copied = 0;
                zip.putNextEntry(new ZipEntry("media/" + src.id + ".bin"));
                try (InputStream in = new BufferedInputStream(context.getContentResolver().openInputStream(src.uri))) {
                    if (in == null) throw new java.io.IOException("No pude leer " + src.name + ". Vuelve a elegir ese archivo y guarda el proyecto antes de respaldarlo.");
                    int n;
                    while ((n = in.read(buffer)) != -1) {
                        check(cancel);
                        copied += n; total += n;
                        if (total > MAX_BYTES) throw new Exception("El respaldo superaría 1 GB. Reduce el proyecto o guarda menos imágenes.");
                        digest.update(buffer, 0, n);
                        zip.write(buffer, 0, n);
                    }
                }
                zip.closeEntry();
                src.size = copied;
                src.sha = hex(digest.digest());
                JSONObject asset = new JSONObject();
                asset.put("id", src.id); asset.put("name", src.name); asset.put("mime", src.mime);
                asset.put("size", src.size); asset.put("sha256", src.sha);
                assetList.put(asset);
                if (progress != null) progress.porcentaje(sources.isEmpty() ? 90 : (i + 1) * 90 / sources.size());
            }
            manifest.put("assets", assetList);
            putText(zip, "manifest.json", manifest.toString());
        }
        if (progress != null) progress.porcentaje(100);
    }

    static Restored restaurar(Context context, Uri backup, Audio.Progreso progress,
            Audio.Cancelado cancel) throws Exception {
        File stage = new File(context.getFilesDir(), "video_backup_stage_" + UUID.randomUUID());
        if (!stage.mkdirs()) throw new java.io.IOException("No pude preparar el espacio temporal para restaurar el proyecto.");
        File mediaOut = null;
        boolean success = false;
        try {
            File stagedMedia = new File(stage, "media");
            if (!stagedMedia.mkdirs()) throw new java.io.IOException("No pude crear la carpeta temporal de medios.");
            boolean projectFound = false, manifestFound = false;
            long total = 0;
            java.util.HashSet<String> entries = new java.util.HashSet<>();
            byte[] buffer = new byte[65536];
            try (InputStream input = context.getContentResolver().openInputStream(backup)) {
                if (input == null) throw new java.io.IOException("No pude abrir el archivo de respaldo.");
                try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(input))) {
                    ZipEntry entry;
                    while ((entry = zip.getNextEntry()) != null) {
                        check(cancel);
                        if (entry.isDirectory()) { zip.closeEntry(); continue; }
                        String name = entry.getName();
                        if (!name.equals("project.json") && !name.equals("manifest.json")
                                && !name.matches("media/asset_[0-9]{1,3}\\.bin")) {
                            throw new java.io.IOException("El respaldo contiene una ruta que no pertenece a un proyecto de Estudio Pro.");
                        }
                        if (!entries.add(name)) throw new java.io.IOException("El respaldo repite un archivo.");
                        File target;
                        if (name.equals("project.json")) target = new File(stage, "project.json");
                        else if (name.equals("manifest.json")) target = new File(stage, "manifest.json");
                        else target = new File(stagedMedia, name.substring("media/".length()));
                        try (OutputStream out = new BufferedOutputStream(new FileOutputStream(target))) {
                            int n;
                            while ((n = zip.read(buffer)) != -1) {
                                check(cancel);
                                total += n;
                                if (total > MAX_BYTES + 2L * 1024L * 1024L) throw new java.io.IOException("El respaldo supera el máximo de 1 GB.");
                                out.write(buffer, 0, n);
                            }
                        }
                        if (name.equals("project.json")) projectFound = true;
                        if (name.equals("manifest.json")) manifestFound = true;
                        zip.closeEntry();
                    }
                }
            }
            if (!projectFound || !manifestFound) throw new java.io.IOException("El archivo no contiene los datos completos del respaldo.");
            JSONObject manifest = readJson(new File(stage, "manifest.json"));
            if (!FORMAT.equals(manifest.optString("format")) || manifest.optInt("version", -1) != 1) {
                throw new java.io.IOException("Este respaldo no es compatible con Estudio Pro.");
            }
            JSONObject project = readJson(new File(stage, "project.json"));
            if (project.optInt("version", -1) < 1) throw new java.io.IOException("El proyecto del respaldo tiene una versión inválida.");
            JSONArray assets = manifest.optJSONArray("assets");
            if (assets == null || assets.length() > MAX_ASSETS) throw new java.io.IOException("La lista de archivos del respaldo no es válida.");
            File root = new File(context.getFilesDir(), "proyectos_video_media");
            if (!root.exists() && !root.mkdirs()) throw new java.io.IOException("No pude crear el almacenamiento para los medios restaurados.");
            mediaOut = new File(root, "restore_" + UUID.randomUUID());
            if (!mediaOut.mkdirs()) throw new java.io.IOException("No pude crear la carpeta del proyecto restaurado.");
            Map<String, Uri> replacements = new LinkedHashMap<>();
            long verifiedTotal = 0;
            for (int i = 0; i < assets.length(); i++) {
                check(cancel);
                JSONObject a = assets.getJSONObject(i);
                String id = a.optString("id", "");
                if (!id.matches("asset_[0-9]{1,3}")) throw new java.io.IOException("El identificador de un medio no es válido.");
                File source = new File(stagedMedia, id + ".bin");
                if (!source.isFile()) throw new java.io.IOException("Falta un archivo multimedia del respaldo.");
                long expected = a.optLong("size", -1);
                if (expected < 0 || expected != source.length()) throw new java.io.IOException("El tamaño de un medio del respaldo no coincide.");
                verifiedTotal += expected;
                if (verifiedTotal > MAX_BYTES) throw new java.io.IOException("Los medios superan el máximo de 1 GB.");
                String sha = sha256(source, cancel);
                if (!sha.equalsIgnoreCase(a.optString("sha256", ""))) throw new java.io.IOException("Un archivo del respaldo no pasó la comprobación de integridad.");
                String originalName = safeFileName(a.optString("name", "medio"));
                File target = new File(mediaOut, id + "_" + originalName);
                if (!source.renameTo(target)) copyFile(source, target, cancel);
                replacements.put("estudiopro-backup://" + id, Uri.fromFile(target));
                if (progress != null) progress.porcentaje(70 + (i + 1) * 25 / Math.max(1, assets.length()));
            }
            replaceUris(project, replacements);
            validateReferences(project, replacements, mediaOut);
            String originalName = Proyectos.limpio(manifest.optString("projectName", "Proyecto de video"));
            if (originalName.isEmpty()) originalName = "Proyecto de video";
            success = true;
            if (progress != null) progress.porcentaje(100);
            return new Restored(project, mediaOut, originalName);
        } finally {
            deleteTree(stage);
            if (!success && mediaOut != null) deleteTree(mediaOut);
        }
    }

    static void vincularMedios(Context context, Restored restored, String projectName) throws Exception {
        if (restored == null || restored.mediaDirectory == null) return;
        File previous = restored.mediaDirectory;
        File[] files = previous.listFiles();
        if (files == null || files.length == 0) { deleteTree(previous); return; }
        File root = new File(context.getFilesDir(), "proyectos_video_media");
        if (!root.exists() && !root.mkdirs()) throw new java.io.IOException("No pude preparar los medios del proyecto.");
        File destination = new File(root, folderId(projectName));
        if (destination.exists()) throw new java.io.IOException("Ya existe una carpeta de medios para ese proyecto.");
        if (!destination.mkdirs()) throw new java.io.IOException("No pude guardar los medios restaurados.");
        Map<String, Uri> replacements = new LinkedHashMap<>();
        try {
            for (File file : files) {
                if (!file.isFile() || !file.getName().matches("asset_[0-9]{1,3}_.+")) throw new java.io.IOException("Un medio restaurado tiene un nombre inválido.");
                File target = new File(destination, file.getName());
                if (!file.renameTo(target)) copyFile(file, target, null);
                replacements.put(Uri.fromFile(file).toString(), Uri.fromFile(target));
            }
            replaceFileUris(restored.project, replacements);
            restored.mediaDirectory = destination;
        } catch (Exception e) {
            deleteTree(destination);
            throw e;
        } finally {
            deleteTree(previous);
        }
    }

    static void borrarMedios(Restored restored) {
        if (restored != null) deleteTree(restored.mediaDirectory);
    }

    static void borrarMedios(Context context, String projectName) {
        if (context == null || projectName == null) return;
        try {
            File directory = new File(new File(context.getFilesDir(), "proyectos_video_media"), folderId(projectName));
            String root = directory.getCanonicalPath() + File.separator;
            for (Proyectos.Item item : Proyectos.listar(context)) {
                JSONObject other;
                try { other = Proyectos.cargar(context, item.nombre); }
                catch (Exception e) { return; } // Si no podemos verificar referencias, conservamos los medios.
                String audio = other.optString("audioUri", "");
                if (uriInside(audio, root)) return;
                JSONArray images = other.optJSONArray("imagenes");
                if (images != null) for (int i = 0; i < images.length(); i++) {
                    if (uriInside(images.getJSONObject(i).optString("uri", ""), root)) return;
                }
            }
            deleteTree(directory);
        } catch (Exception ignored) { }
    }

    private static boolean uriInside(String value, String root) {
        try {
            Uri uri = Uri.parse(value);
            return "file".equals(uri.getScheme()) && new File(uri.getPath()).getCanonicalPath().startsWith(root);
        } catch (Exception ignored) { return false; }
    }

    private static String folderId(String name) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return "project_" + hex(digest.digest(Proyectos.limpio(name).getBytes(java.nio.charset.StandardCharsets.UTF_8))).substring(0, 24);
    }

    private static Source source(Context context, String text, String kind) throws Exception {
        Uri uri = Uri.parse(text);
        String name = null, mime = null;
        try (Cursor c = context.getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) name = c.getString(0);
        } catch (Exception ignored) {}
        try { mime = context.getContentResolver().getType(uri); } catch (Exception ignored) {}
        if (name == null || name.trim().isEmpty()) name = kind + ".bin";
        name = safeFileName(name);
        return new Source("asset_pending", uri, name, mime == null ? "application/octet-stream" : mime);
    }

    private static String safeFileName(String name) {
        String value = name == null ? "medio" : name.trim();
        value = value.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_");
        value = value.replaceAll("\\.\\.+", ".");
        while (value.startsWith(".")) value = value.substring(1);
        if (value.isEmpty()) value = "medio.bin";
        if (value.length() > 100) value = value.substring(value.length() - 100);
        return value;
    }

    private static void replaceUris(JSONObject project, Map<String, Uri> replacements) throws Exception {
        String audio = project.optString("audioUri", "");
        if (audio.startsWith("estudiopro-backup://")) {
            Uri u = replacements.get(audio);
            if (u == null) throw new java.io.IOException("Falta el audio asociado al proyecto.");
            project.put("audioUri", u.toString());
        }
        JSONArray images = project.optJSONArray("imagenes");
        if (images != null) for (int i = 0; i < images.length(); i++) {
            JSONObject image = images.getJSONObject(i);
            String value = image.optString("uri", "");
            if (value.startsWith("estudiopro-backup://")) {
                Uri u = replacements.get(value);
                if (u == null) throw new java.io.IOException("Falta una imagen asociada al proyecto.");
                image.put("uri", u.toString());
            }
        }
    }

    private static void validateReferences(JSONObject project, Map<String, Uri> replacements, File mediaDirectory) throws Exception {
        String audio = project.optString("audioUri", "");
        if (!audio.isEmpty()) validateInternalFileUri(audio, mediaDirectory);
        JSONArray images = project.optJSONArray("imagenes");
        if (images == null) throw new java.io.IOException("El proyecto no incluye la lista de imágenes.");
        for (int i = 0; i < images.length(); i++) {
            String uri = images.getJSONObject(i).optString("uri", "");
            validateInternalFileUri(uri, mediaDirectory);
        }
    }

    private static void validateInternalFileUri(String value, File mediaDirectory) throws Exception {
        Uri uri = Uri.parse(value);
        if (!"file".equals(uri.getScheme())) throw new java.io.IOException("El respaldo contiene una referencia multimedia ajena al proyecto.");
        String root = mediaDirectory.getCanonicalPath() + File.separator;
        if (!new File(uri.getPath()).getCanonicalPath().startsWith(root)) throw new java.io.IOException("El respaldo intenta abrir un archivo externo al proyecto.");
    }

    private static void replaceFileUris(JSONObject project, Map<String, Uri> replacements) throws Exception {
        String audio = project.optString("audioUri", "");
        Uri replacement = replacements.get(audio);
        if (replacement != null) project.put("audioUri", replacement.toString());
        JSONArray images = project.optJSONArray("imagenes");
        if (images != null) for (int i = 0; i < images.length(); i++) {
            JSONObject image = images.getJSONObject(i);
            String value = image.optString("uri", "");
            replacement = replacements.get(value);
            if (replacement != null) image.put("uri", replacement.toString());
        }
    }

    private static void putText(ZipOutputStream zip, String name, String text) throws Exception {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static JSONObject readJson(File file) throws Exception {
        try (FileInputStream in = new FileInputStream(file); java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            byte[] b = new byte[8192]; int n;
            while ((n = in.read(b)) != -1) out.write(b, 0, n);
            return new JSONObject(new String(out.toByteArray(), java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    private static void copyFile(File source, File destination, Audio.Cancelado cancel) throws Exception {
        try (InputStream in = new FileInputStream(source); OutputStream out = new FileOutputStream(destination)) {
            byte[] b = new byte[65536]; int n;
            while ((n = in.read(b)) != -1) { check(cancel); out.write(b, 0, n); }
        }
        source.delete();
    }

    private static String sha256(File file, Audio.Cancelado cancel) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new FileInputStream(file)) {
            byte[] b = new byte[65536]; int n;
            while ((n = in.read(b)) != -1) { check(cancel); digest.update(b, 0, n); }
        }
        return hex(digest.digest());
    }

    private static String hex(byte[] value) {
        StringBuilder s = new StringBuilder();
        for (byte b : value) s.append(String.format(Locale.ROOT, "%02x", b & 0xff));
        return s.toString();
    }

    private static void check(Audio.Cancelado cancel) throws Audio.Cancelacion {
        if (cancel != null && cancel.si()) throw new Audio.Cancelacion();
    }

    private static void deleteTree(File file) {
        if (file == null || !file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) for (File child : children) deleteTree(child);
        file.delete();
    }
}
