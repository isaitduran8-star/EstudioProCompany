package com.aplicacionescompany.estudiopro;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Cliente mínimo de los efectos de sonido de ElevenLabs, con la clave de cada persona. Sin
 * bibliotecas externas. Se llama desde un hilo de fondo.
 */
final class ElevenLabs {

    private ElevenLabs() {}

    static final String URL_CLAVE = "https://elevenlabs.io/app/settings/api-keys";
    static final String URL_SITIO = "https://elevenlabs.io";
    private static final String URL_EFECTOS =
            "https://api.elevenlabs.io/v1/sound-generation?output_format=mp3_44100_128";

    /** Duraciones que se ofrecen, en segundos; 0 deja que ElevenLabs decida (de 0,5 a 30). */
    static final int[] DURACIONES = {0, 1, 2, 3, 5, 8, 10, 15, 20, 30};
    /** Qué tanto sigue la descripción: libre, equilibrada o fiel. */
    static final double[] INFLUENCIAS = {0.3, 0.6, 0.9};

    static final class ErrorEleven extends Exception {
        final int codigo;

        ErrorEleven(String mensaje, int codigo) {
            super(mensaje);
            this.codigo = codigo;
        }
    }

    /** Pide el efecto y lo guarda como MP3 en destino. */
    static void generar(String clave, String texto, double segundos, double influencia,
            File destino, Audio.Cancelado can) throws Exception {
        JSONObject j = new JSONObject();
        j.put("text", texto);
        if (segundos > 0) j.put("duration_seconds", Math.max(0.5, Math.min(30.0, segundos)));
        j.put("prompt_influence", Math.max(0.0, Math.min(1.0, influencia)));
        byte[] cuerpo = j.toString().getBytes(StandardCharsets.UTF_8);
        if (can != null && can.si()) throw new Audio.Cancelacion();

        byte[] audio;
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(URL_EFECTOS).openConnection();
            c.setRequestMethod("POST");
            c.setConnectTimeout(20000);
            c.setReadTimeout(120000);
            c.setRequestProperty("xi-api-key", clave);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            c.setRequestProperty("Accept", "audio/mpeg");
            c.setDoOutput(true);
            c.setFixedLengthStreamingMode(cuerpo.length);
            try (OutputStream os = c.getOutputStream()) {
                os.write(cuerpo);
            }
            int codigo = c.getResponseCode();
            if (codigo != 200) throw errorDe(codigo, leerTexto(c.getErrorStream()));
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] b = new byte[1 << 15];
                int n;
                while ((n = in.read(b)) > 0) {
                    if (can != null && can.si()) throw new Audio.Cancelacion();
                    bo.write(b, 0, n);
                }
            }
            audio = bo.toByteArray();
        } catch (SocketTimeoutException e) {
            throw new ErrorEleven("ElevenLabs tardó demasiado en responder. Inténtalo de nuevo.", -1);
        } catch (IOException e) {
            throw new ErrorEleven("No pude conectar con ElevenLabs. Revisa tu conexión a internet.", -2);
        } finally {
            if (c != null) c.disconnect();
        }
        if (audio.length < 100) throw new ErrorEleven("ElevenLabs no devolvió ningún sonido.", 0);
        try (OutputStream os = new FileOutputStream(destino)) {
            os.write(audio);
        }
    }

    private static String leerTexto(InputStream in) throws IOException {
        if (in == null) return "";
        try (InputStream i = in) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = i.read(b)) > 0) bo.write(b, 0, n);
            return new String(bo.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static String campo(String cuerpo, String nombre) {
        Matcher m = Pattern.compile("\"" + nombre + "\"\\s*:\\s*\"([^\"]*)\"").matcher(cuerpo);
        return m.find() ? m.group(1) : "";
    }

    private static ErrorEleven errorDe(int codigo, String cuerpo) {
        String estado = campo(cuerpo, "status").toLowerCase();
        String msg = campo(cuerpo, "message");
        String bajo = (estado + " " + msg + " " + cuerpo).toLowerCase();
        if (estado.contains("quota") || bajo.contains("quota_exceeded") || codigo == 402) {
            return new ErrorEleven("Ya no te quedan créditos suficientes en tu plan de ElevenLabs para "
                    + "este efecto. Espera a que se renueven o prueba con una duración más corta.",
                    codigo);
        }
        if (estado.contains("unusual_activity")) {
            return new ErrorEleven("ElevenLabs bloqueó el plan gratuito por actividad inusual, por "
                    + "ejemplo si usas una VPN o un proxy. Desactívalos e inténtalo de nuevo.", codigo);
        }
        if (codigo == 401 || codigo == 403) {
            return new ErrorEleven("ElevenLabs no aceptó tu clave. Revisa que esté bien copiada y que "
                    + "tenga permiso para generar efectos de sonido.", codigo);
        }
        if (codigo == 422) {
            return new ErrorEleven("ElevenLabs no aceptó la descripción o los ajustes. Prueba con una "
                    + "descripción más sencilla." + (msg.isEmpty() ? "" : " " + msg), codigo);
        }
        if (codigo == 429) {
            return new ErrorEleven("ElevenLabs recibió demasiadas solicitudes de tu clave. Espera un "
                    + "momento e inténtalo de nuevo.", codigo);
        }
        if (codigo >= 500) {
            return new ErrorEleven("Los servidores de ElevenLabs están ocupados. Inténtalo en unos "
                    + "minutos.", codigo);
        }
        String corto = msg.length() > 200 ? msg.substring(0, 200) : msg;
        return new ErrorEleven("ElevenLabs rechazó la solicitud (código " + codigo + ")."
                + (corto.isEmpty() ? "" : " " + corto), codigo);
    }
}
