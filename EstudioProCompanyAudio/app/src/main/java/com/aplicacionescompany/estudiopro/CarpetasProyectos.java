package com.aplicacionescompany.estudiopro;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;

import java.io.InputStream;
import java.io.OutputStream;

/** Escritura segura de copias de proyectos en carpetas SAF elegidas por el usuario. */
final class CarpetasProyectos {
    private CarpetasProyectos() {}

    static Uri leer(Context c, String key) {
        String raw = c.getSharedPreferences("estudio", Context.MODE_PRIVATE).getString(key, "");
        if (raw == null || raw.isEmpty()) return null;
        try { return Uri.parse(raw); } catch (Exception e) { return null; }
    }

    static void guardar(Context c, String key, Uri tree) {
        c.getSharedPreferences("estudio", Context.MODE_PRIVATE).edit()
                .putString(key, tree == null ? "" : tree.toString()).apply();
    }

    static String nombre(Context c, Uri tree) {
        if (tree == null) return "Carpeta predeterminada de la aplicación";
        try (Cursor cur = c.getContentResolver().query(tree, null, null, null, null)) {
            if (cur != null && cur.moveToFirst()) {
                int i = cur.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (i >= 0) return cur.getString(i);
            }
        } catch (Exception ignored) {}
        return "Carpeta elegida";
    }

    /** Reemplaza un archivo de nombre idéntico dentro del árbol persistido. */
    static Uri escribir(Context c, Uri tree, String nombre, String mime, InputStream source)
            throws Exception {
        if (tree == null) throw new IllegalArgumentException("No se eligió una carpeta.");
        ContentResolver resolver = c.getContentResolver();
        String rootId = DocumentsContract.getTreeDocumentId(tree);
        Uri root = DocumentsContract.buildDocumentUriUsingTree(tree, rootId);
        try (Cursor children = resolver.query(
                DocumentsContract.buildChildDocumentsUriUsingTree(tree, rootId),
                new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
            if (children != null) {
                while (children.moveToNext()) {
                    String oldName = children.getString(1);
                    if (nombre.equals(oldName)) {
                        Uri old = DocumentsContract.buildDocumentUriUsingTree(tree, children.getString(0));
                        try { DocumentsContract.deleteDocument(resolver, old); } catch (Exception ignored) {}
                    }
                }
            }
        }
        Uri created = DocumentsContract.createDocument(resolver, root, mime, nombre);
        if (created == null) throw new java.io.IOException("El proveedor no pudo crear el archivo en esa carpeta.");
        boolean ok = false;
        try (OutputStream out = resolver.openOutputStream(created, "w")) {
            if (out == null) throw new java.io.IOException("No pude escribir en la carpeta elegida.");
            byte[] buffer = new byte[65536]; int n;
            while ((n = source.read(buffer)) != -1) out.write(buffer, 0, n);
            out.flush(); ok = true;
        } finally {
            if (!ok) try { DocumentsContract.deleteDocument(resolver, created); } catch (Exception ignored) {}
        }
        return created;
    }
}
