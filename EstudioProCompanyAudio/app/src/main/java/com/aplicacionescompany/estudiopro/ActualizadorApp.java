package com.aplicacionescompany.estudiopro;

import android.content.Context;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;

/** Checks and securely stages Estudio Pro releases published in the public releases-only repo. */
final class ActualizadorApp {
    private ActualizadorApp() {}

    // Public binary-only repository; do not put source code or credentials in it or the APK.
    static final String MANIFEST_URL = "https://github.com/isaitduran8-star/EstudioProCompany/releases/latest/download/version.json";
    static final String PACKAGE_NAME = "com.aplicacionescompany.estudiopro";
    private static final String RELEASE_CERT_SHA256 = "ffb072ac1ac70bfca219021d3e9f79d26b52a905a240c269cc1585e0b8e4e0d3";
    private static final int MAX_MANIFEST_BYTES = 65536;
    private static final long MAX_APK_BYTES = 1200L * 1024 * 1024;

    interface Progress { void percent(int value); }
    interface Cancel { boolean requested(); }

    static final class Release {
        final long versionCode;
        final String versionName;
        final String apkUrl;
        final String sha256;
        final String notes;

        Release(long code, String name, String url, String hash, String notes) {
            this.versionCode = code;
            this.versionName = name;
            this.apkUrl = url;
            this.sha256 = hash;
            this.notes = notes;
        }
    }

    static Release fetchLatest() throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(MANIFEST_URL).openConnection();
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(20000);
            connection.setInstanceFollowRedirects(true);
            connection.setUseCaches(false);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Cache-Control", "no-cache");
            connection.setRequestProperty("User-Agent", "EstudioProCompany-Updater/2.0");
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                throw new java.io.IOException("El servidor de actualizaciones respondió HTTP " + status + ".");
            }
            if (connection.getContentLengthLong() > MAX_MANIFEST_BYTES) {
                throw new java.io.IOException("El manifiesto de actualización es demasiado grande.");
            }
            StringBuilder json = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), java.nio.charset.StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    json.append(line);
                    if (json.length() > MAX_MANIFEST_BYTES) throw new java.io.IOException("El manifiesto de actualización es demasiado grande.");
                }
            }
            JSONObject object = new JSONObject(json.toString());
            String packageName = object.optString("packageName", object.optString("package", ""));
            if (!PACKAGE_NAME.equals(packageName)) throw new java.io.IOException("El manifiesto no corresponde a Estudio Pro Company.");
            long versionCode = object.getLong("versionCode");
            String versionName = object.getString("versionName").trim();
            String apkUrl = object.optString("apkUrl", object.optString("downloadUrl", "")).trim();
            String hash = object.getString("sha256").trim().toLowerCase(Locale.ROOT);
            String notes = object.optString("notas", object.optString("notes", "")).trim();
            Uri uri = Uri.parse(apkUrl);
            String host = uri.getHost();
            if (versionCode <= 0 || versionName.isEmpty() || !"https".equalsIgnoreCase(uri.getScheme()) || host == null || !host.equalsIgnoreCase("github.com")) {
                throw new java.io.IOException("El manifiesto contiene una versión o dirección de descarga no válida.");
            }
            if (!hash.matches("[0-9a-f]{64}")) throw new java.io.IOException("El manifiesto no incluye un SHA-256 válido.");
            return new Release(versionCode, versionName, apkUrl, hash, notes);
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    static File download(Context context, Release release, Progress progress, Cancel cancel) throws Exception {
        File destination = new File(context.getCacheDir(), "estudio-pro-update.apk.part");
        if (destination.exists() && !destination.delete()) throw new java.io.IOException("No pude preparar el archivo temporal de actualización.");
        HttpURLConnection connection = null;
        boolean complete = false;
        try {
            connection = (HttpURLConnection) new URL(release.apkUrl).openConnection();
            connection.setConnectTimeout(20000);
            connection.setReadTimeout(30000);
            connection.setInstanceFollowRedirects(true);
            connection.setUseCaches(false);
            connection.setRequestProperty("Accept", "application/vnd.android.package-archive,application/octet-stream;q=0.9,*/*;q=0.5");
            connection.setRequestProperty("User-Agent", "EstudioProCompany-Updater/2.0");
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) throw new java.io.IOException("No pude descargar la actualización (HTTP " + status + ").");
            if (!"https".equalsIgnoreCase(connection.getURL().getProtocol())) throw new java.io.IOException("La descarga dejó de usar una conexión segura.");
            long expected = connection.getContentLengthLong();
            if (expected > MAX_APK_BYTES) throw new java.io.IOException("El archivo supera el tamaño máximo permitido.");
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            long total = 0;
            try (InputStream input = new BufferedInputStream(connection.getInputStream());
                 OutputStream output = new BufferedOutputStream(new FileOutputStream(destination))) {
                byte[] buffer = new byte[65536];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    if (cancel != null && cancel.requested()) throw new Audio.Cancelacion();
                    total += count;
                    if (total > MAX_APK_BYTES || (expected > 0 && total > expected)) throw new java.io.IOException("La descarga excedió el tamaño esperado.");
                    digest.update(buffer, 0, count);
                    output.write(buffer, 0, count);
                    if (progress != null && expected > 0) progress.percent((int) Math.min(99, total * 100 / expected));
                }
            }
            if (expected > 0 && total != expected) throw new java.io.IOException("La descarga quedó incompleta.");
            StringBuilder actual = new StringBuilder();
            for (byte value : digest.digest()) actual.append(String.format(Locale.ROOT, "%02x", value & 0xff));
            if (!release.sha256.equals(actual.toString())) throw new java.io.IOException("La APK no coincide con el SHA-256 del manifiesto. No la instalaré.");
            verifyPackage(context, destination, release);
            if (progress != null) progress.percent(100);
            complete = true;
            return destination;
        } finally {
            if (connection != null) connection.disconnect();
            if (!complete && destination.exists()) destination.delete();
        }
    }

    private static void verifyPackage(Context context, File apk, Release release) throws Exception {
        android.content.pm.PackageManager pm = context.getPackageManager();
        int flags = android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES;
        android.content.pm.PackageInfo candidate = pm.getPackageArchiveInfo(apk.getAbsolutePath(), flags);
        if (candidate == null || candidate.applicationInfo == null || !PACKAGE_NAME.equals(candidate.packageName)) {
            throw new java.io.IOException("El archivo descargado no es Estudio Pro Company.");
        }
        if (candidate.getLongVersionCode() != release.versionCode) {
            throw new java.io.IOException("La versión de la APK no coincide con el manifiesto de actualización.");
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || candidate.signingInfo == null) {
            throw new java.io.IOException("No pude verificar el certificado de firma de la actualización.");
        }
        android.content.pm.Signature[] signatures = candidate.signingInfo.hasMultipleSigners()
                ? candidate.signingInfo.getApkContentsSigners()
                : candidate.signingInfo.getSigningCertificateHistory();
        boolean trusted = false;
        for (android.content.pm.Signature signature : signatures) {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(signature.toByteArray());
            StringBuilder hex = new StringBuilder();
            for (byte value : digest) hex.append(String.format(Locale.ROOT, "%02x", value & 0xff));
            if (RELEASE_CERT_SHA256.equals(hex.toString())) trusted = true;
        }
        if (!trusted) throw new java.io.IOException("La firma no coincide con la de esta versión de Estudio Pro Company.");
    }

    static void install(Context context, File apk) throws Exception {
        PackageInstaller installer = context.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) params.setAppPackageName(PACKAGE_NAME);
        params.setSize(apk.length());
        int id = installer.createSession(params);
        boolean committed = false;
        PackageInstaller.Session session = installer.openSession(id);
        try {
            try (InputStream input = new BufferedInputStream(new FileInputStream(apk));
                 OutputStream output = session.openWrite("estudio-pro-update.apk", 0, apk.length())) {
                byte[] buffer = new byte[65536];
                int count;
                while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                output.flush();
                session.fsync(output);
            }
            android.content.Intent status = new android.content.Intent(context, UpdateInstallReceiver.class)
                    .setAction(UpdateInstallReceiver.ACTION_UPDATE_INSTALL)
                    .putExtra(PackageInstaller.EXTRA_SESSION_ID, id);
            int flags = android.app.PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) flags |= android.app.PendingIntent.FLAG_MUTABLE;
            android.app.PendingIntent pending = android.app.PendingIntent.getBroadcast(context, id, status, flags);
            session.commit(pending.getIntentSender());
            committed = true;
        } finally {
            try { session.close(); } catch (Exception ignored) { }
            if (!committed) {
                try { installer.abandonSession(id); } catch (Exception ignored) { }
            }
        }
    }
}
