package com.aplicacionescompany.estudiopro;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.MediaPlayer;
import android.media.MediaMetadataRetriever;
import android.media.MediaRecorder;
import android.net.Uri;
import android.media.RingtoneManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.Environment;
import android.provider.Settings;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.text.DateFormat;
import java.text.Normalizer;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.LongConsumer;

/**
 * Estudio Pro Company, versión 1.1.
 * Interfaz hecha por código, pensada para lectores de pantalla (TalkBack, Jieshuo, Prudence):
 * solo botones y textos claros, sin iconos ni gestos de arrastrar.
 *
 * Funciones: grabar audio con el micrófono (que sigue grabando aunque salgas de la aplicación),
 * mezclar audio con música de fondo (con bajada automática de la música y la opción de usar solo un
 * fragmento de la música), crear un video con audio e imágenes (con zoom, texto animado sobre las
 * imágenes, transiciones visuales, descripción de las imágenes, sonido de transición, proyectos
 * guardados y la opción de usar solo un fragmento del audio), agregar un audio a un video del
 * teléfono, convertir un video en audio, cambiar la voz de un audio con efectos y ecualizador, y
 * transcribir audios a texto. Desde la versión 0.8 las imágenes se eligen de Fotos o de Archivos, el
 * foco del lector de pantalla se queda donde estaba al cambiar una opción, el trabajo de video se
 * guarda solo y hay un modo ligero para crear videos en teléfonos con poca memoria. Desde la
 * versión 0.9 el modo ligero puede elegirse solo según la memoria del teléfono, hay armonía (una
 * segunda voz en otro tono), filtros de color, viñeta y más transiciones visuales, un proyecto
 * guardado puede usarse como plantilla para cambiar sus imágenes, y las fotos también se pueden
 * recibir con Compartir. Desde la versión 1.0 se puede describir una imagen con Gemini y hacerle
 * preguntas (escritas o por micrófono), se pueden poner efectos de sonido propios (Mis efectos) en
 * momentos exactos de un audio, se pueden crear efectos de sonido con ElevenLabs, unir videos
 * del teléfono, y hay un comando de voz que abre el administrador de archivos del teléfono. Desde la
 * versión 1.1 se pueden recortar audios por tiempo (conservar un tramo o quitarlo), unir audios y
 * cambiar la velocidad de un audio conservando el tono, y el comando de voz usa Gemini como respaldo
 * cuando no entiende lo que se dice. Cada una puede usarse con el asistente (pasos guiados y voz del
 * teléfono) o en modo manual. El botón Más opciones, arriba a la derecha, trae Salir.
 */
public class MainActivity extends Activity {

    private static final String URL_REPO =
            "https://github.com/dioniciotrinidad93-cell/estudio-cafe-tecnologico";
    private static final int PEDIDO_VOZ = 1;
    private static final int PEDIDO_MUSICA = 2;
    private static final int PEDIDO_AUDIO_VIDEO = 3;
    private static final int PEDIDO_IMAGENES = 4;
    private static final int PEDIDO_TRANSCRIPCION = 5;
    private static final int PEDIDO_VIDEO = 6;
    private static final int PEDIDO_AUDIO_NUEVO = 7;
    private static final int PEDIDO_VOZ_EFECTO = 8;
    private static final int PEDIDO_FOTOS = 9;
    private static final int PEDIDO_DICTADO = 10;

    private ScrollView scroll;
    private LinearLayout contenido;
    private SharedPreferences prefs;
    private Runnable volver = null;
    private int pantallaId = 0;
    private int phononAccionPermiso;

    // Voz del asistente
    private TextToSpeech tts;
    private boolean ttsListo = false;

    // Trabajos largos
    private volatile boolean cancelar = false;
    private TextView estadoTrabajo;
    private PowerManager.WakeLock bloqueo;

    // Vista previa
    private AudioTrack pista;
    private Button pistaControl;
    private String pistaTextoBase;
    private boolean pistaTermino;
    private TextView pistaEstado;
    private String pistaTextoActivo;
    private String pistaTextoPausa;
    private String pistaTextoTerminado;
    private android.media.MediaPlayer reproductorArchivo;
    private Uri reproductorUri;
    private Button reproductorBoton;
    private String reproductorTextoBase;
    private TextView reproductorEstado;
    private SeekBar reproductorBarra;
    private boolean reproductorPreparado;
    private boolean reproductorTermino;
    private boolean reproductorBuscando;
    private final Handler handlerReproductor = new Handler(Looper.getMainLooper());
    private Runnable tareaReproductor;
    private VideoView videoVista;
    private Button videoVistaBoton;
    private String videoVistaTextoBase;
    private TextView videoVistaEstado;

    // Selección de archivos
    private int pedidoActual = 0;
    private Consumer<List<Uri>> alSeleccionar;

    // Estado de la mezcla
    private String mzVozNombre;
    private File mzVozPcm;
    private long mzVozMarcos;
    private String mzMusNombre;
    private File mzMusPcm;
    private long mzMusMarcos;
    private int mzVolVoz = 100;
    private int mzVolMus = 20;
    private int mzIntro = 0;
    private int mzOutro = 0;
    private int mzFormato = 0;
    private boolean mzRepetir = true;
    private boolean mzDesvanecer = true;
    private String mzNombreSalida = "Mezcla de audio";

    // Estado del video
    private String vdAudioNombre;
    private File vdAudioPcm;
    private long vdAudioMarcos;
    private final ArrayList<Video.Imagen> vdImagenes = new ArrayList<>();
    private int vdFormato = 0;
    private int vdEncuadre = 1;
    private int vdCropX = 0;
    private int vdCropY = 0;
    private boolean vdPersonal = false;
    private String vdNombreSalida = "Video con audio";
    private Uri ultimaMezclaUri;
    private String ultimaMezclaNombre;

    // Estado del video, versión 0.3
    private Uri vdAudioUri;
    private boolean vdTrans = false;
    private int vdTransTipo = 0;
    private int vdTransVol = 40;
    private int vdZoomGlobal = 0;
    private String vdProyecto = "";

    // Estado de la transcripción
    private String trNombre;
    private File trPcm;
    private long trMarcos;
    private int trIdioma = 0;
    private boolean trHablantes = false;
    private String trNombreSalida = "Transcripción";
    private final StringBuilder trParcial = new StringBuilder();
    private String trFalla;
    private String trTexto;
    private Uri trArchivo;

    // Estado de agregar audio a un video, versión 0.4
    private Uri avVideoUri;
    private String avVideoNombre;
    private Video.Info avInfo;
    private String avNuevoNombre;
    private File avNuevoPcm;
    private long avNuevoMarcos;
    private File avOrigPcm;
    private int avModo = 0; // 0 reemplazar el audio del video, 1 mezclarlo con el nuevo
    private int avVolOrig = 100;
    private int avVolNuevo = 100;
    private int avInicio = 0;
    private boolean avRepetir = false;
    private boolean avDesvanecer = true;
    private String avNombreSalida = "Video con audio nuevo";

    // Estado del cambio de voz con efectos, versión 0.4
    private String vzNombre;
    private File vzPcm;
    private long vzMarcos;
    private int vzEfecto = 0;
    private int vzIntensidad = 5;
    private int vzFormato = 0;
    private String vzNombreSalida = "Audio con efecto de voz";

    // Estado de la versión 0.5
    private int vdFlash = 0; // destello al cambiar de imagen: 0 sin destello, 1 suave, 2 normal, 3 fuerte

    // Estado de la versión 0.6
    private boolean mzDuck = false; // la música baja sola cuando se oye la voz (Rubicel Ruiz)
    private int mzDuckNivel = 30; // cuánto suena la música mientras se oye la voz, en por ciento
    private int mzDuckSens = 3; // sensibilidad a la voz, de 1 a 5
    private final ArrayList<Audio.PuntoVolumen> mzPuntosVoz=new ArrayList<>(),mzPuntosMusica=new ArrayList<>();
    private int uaCrossfade=0;
    private static final int[] UA_CROSSFADE_MS={0,250,500,1000,2000};
    private static final String[] UA_CROSSFADE_TXT={"Sin crossfade","Fundido cruzado de 0,25 s","Fundido cruzado de 0,5 s","Fundido cruzado de 1 s","Fundido cruzado de 2 s"};
    private int vdTransVis = 0; // transición visual entre imágenes, ver Video.NOMBRES_TRANSICION_VISUAL
    private int vdTransVisDur = 1; // 0 rápida, 1 normal, 2 lenta

    // Grabar audio dentro de la app (sugerencia de Mónica, de Colombia)
    private static final int PEDIDO_MICROFONO = 40;
    private static final int PEDIDO_LECTURA_ARCHIVOS_VOZ = 41;
    private static final String[] GR_CUENTAS = {"Empezar de inmediato", "Esperar 3 segundos",
        "Esperar 5 segundos", "Esperar 10 segundos"};
    private static final int[] GR_CUENTA_SEG = {0, 3, 5, 10};
    private Runnable alConcederMicrofono;
    private Grabadora grabadora;
    private long grMarcos = 0; // lo que dura la grabación ya terminada
    private int grCuenta = 1;
    private int grFormato = 0;
    private String grNombreSalida = "Grabación";
    private boolean grEmpezando = false; // hay una espera antes de grabar
    private boolean grConfirmaDescartar = false;
    private int grTic = 0;
    private Runnable grRefrescarUi;
    // Grabación de una referencia de voz desde el apartado independiente Clonar voz.
    private MediaRecorder ovGrabadora;
    private File ovGrabacionTemporal;
    private long ovGrabacionInicioMs;

    // Estado de la versión 0.7

    /** Un audio del que se puede usar solo un fragmento (sugerencia de Vivi Beliu, de Argentina). */
    private static final class Frag {
        File completo; // el audio entero, tal como se leyó; no se cambia
        long marcos; // lo que dura el audio entero, en marcos
        long ini; // dónde empieza el fragmento, en marcos
        long fin; // dónde termina, en marcos (0: hasta el final)
        String textoIni = ""; // lo que la persona escribió, para volver a mostrarlo
        String textoFin = "";

        void nuevo(File completo, long marcos) {
            this.completo = completo;
            this.marcos = marcos;
            ini = 0;
            fin = 0;
            textoIni = "";
            textoFin = "";
        }

        boolean activo() {
            return ini > 0 || (fin > 0 && fin < marcos);
        }
    }

    private final Frag vdFrag = new Frag(); // audio del video con imágenes
    private final Frag mzFrag = new Frag(); // música de la mezcla
    private final Frag avFrag = new Frag(); // audio nuevo para un video del teléfono

    // Estado de la versión 0.8
    /** Modo de procesamiento del video: 0 normal, 1 ligero, 2 muy ligero. */
    private int vdLigero = 0;
    /** Nombre del proyecto que la aplicación guarda sola (guardado automático). */
    private static final String AUTOGUARDADO = "Autoguardado";
    private String autoUltimo = "";
    // Para que el foco del lector de pantalla se quede donde estaba al cambiar una opción.
    private String tituloActual = "";
    private Runnable menuRegreso = null;
    private int ultimoToque = -1; // posición, en la pantalla, del último botón o casilla tocado
    private int ultimoToquePantalla = -1;
    private boolean pantallaTransitoria = false; // la pantalla actual es una de avance
    private boolean entraTransitoria = false; // la próxima pantalla será una de avance
    private String focoTitulo = null;
    private int focoIndice = -1;
    private int focoScroll = 0;

    // Estado de la versión 0.9
    /** Si es verdadero, la aplicación elige el modo de procesamiento según la memoria del teléfono. */
    private boolean vdLigeroAuto = true;
    private int vdFiltro = 0; // filtro de color de todas las imágenes, ver Video.NOMBRES_FILTRO
    private int vdVineta = 0; // viñeta que oscurece los bordes, ver Video.NOMBRES_VINETA

    // Convertir un video en audio (sugerencia de Leo, de México)
    private Uri eaVideoUri;
    private String eaVideoNombre;
    private Video.Info eaInfo;
    private int eaFormato = 0;
    private String eaNombreSalida = "Audio del video";

    // Estado de la versión 1.0: describir una imagen y hacerle preguntas
    private Uri dsUri;
    private String dsNombre;
    private String dsTexto;
    private JSONArray dsConversacion;
    private final ArrayList<String[]> dsPreguntas = new ArrayList<>(); // {pregunta, respuesta}
    private Consumer<String> alDictar;

    // Procesamiento de audio y proyectos persistentes con historial deshacer/rehacer.
    private static final int AP_MAX_VERSIONES = 5;
    private static final int PEDIDO_PROCESAR_AUDIO = 31;
    private static final int PEDIDO_LOTE_AUDIO = 32;
    private static final int PEDIDO_DIVIDIR_AUDIO = 33;
    private static final int PEDIDO_SILENCIOS_AUDIO = 34;
    private static final int PEDIDO_ETIQUETAS_MP3 = 35;
    private static final int PEDIDO_TONO_AUDIO = 36;
    private static final int PEDIDO_SRT_IMPORTAR = 39;
    private static final int PEDIDO_BACKUP_EXPORTAR = 51;
    private static final int PEDIDO_BACKUP_IMPORTAR = 52;
    private static final int PEDIDO_ROTAR_VIDEO = 53;
    private static final int PEDIDO_TTS_EXPORTAR = 56;
    private static final int PEDIDO_TTS_IMPORTAR = 57;
    private static final int PEDIDO_CLONAR_REFERENCIA = 58;
    private static final int PEDIDO_VIDEO_TITULO = 61;
    private static final int PEDIDO_VIDEO_MARCA = 62;
    private int plusFormato;
    private String ttsExportJson;
    private File apBackupTemporal;
    private static final int PEDIDO_VIDEO_BACKUP_EXPORTAR = 63;
    private static final int PEDIDO_VIDEO_BACKUP_IMPORTAR = 64;
    private static final int PEDIDO_CARPETA_VIDEO = 71;
    private static final int PEDIDO_CARPETA_AUDIO = 72;
    private static final int PEDIDO_CARPETA_TTS = 73;
    private File vdBackupTemporal;
    private int plusCalidadMp3 = 1;
    private int apCalidadMp3 = 1;
    private File apCarpeta;
    private String apNombre = "Audio editado";
    private String apOriginal = "";
    private int apVersion;
    private int apMaxVersion;
    private JSONArray apMarcas = new JSONArray();
    private int apFundidoEntrada = 0;
    private int apFundidoSalida = 0;
    private int apPuertaPct = 0;
    private boolean apNormalizar;
    private boolean apLimitador;
    private double apSilencioInicioSeg;
    private double apSilencioFinalSeg;
    private EditText apSilencioInicioCampo;
    private EditText apSilencioFinalCampo;
    private int apFormato;

    // ---------- Ciclo de vida ----------

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        setTitle("Estudio Pro Company");
        prefs = getSharedPreferences("estudio", MODE_PRIVATE);
        vdLigero = entre(prefs.getInt("vd_ligero", 0), 0, Video.NOMBRES_LIGERO.length - 1);
        // Quien ya eligió un modo a mano en la versión 0.8 lo conserva; los demás empiezan en automático.
        vdLigeroAuto = prefs.getBoolean("vd_ligero_auto", !prefs.contains("vd_ligero"));

        scroll = new ScrollView(this);
        contenido = new LinearLayout(this);
        contenido.setOrientation(LinearLayout.VERTICAL);
        int p = dp(16);
        contenido.setPadding(p, p, p, p);
        scroll.addView(contenido, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        scroll.setBackgroundColor(Color.rgb(246, 248, 252));
        contenido.setBackgroundColor(Color.rgb(246, 248, 252));
        setContentView(scroll);

        limpiarCache();
        // Si una grabación sigue en curso en segundo plano, su archivo no se toca.
        if (ServicioGrabacion.grabadora == null) grArchivo().delete();
        iniciarTts();
        mostrarMenu();
        grRecuperar();
        if (estado == null) {
            recibirCompartido(getIntent());
            scroll.postDelayed(this::mostrarDialogosInicio,500);
            if (Intent.ACTION_MAIN.equals(getIntent() == null ? Intent.ACTION_MAIN : getIntent().getAction())) {
                scroll.postDelayed(this::programarBusquedaActualizaciones, 12000);
            }
        }
    }

    // ---------- Menú Más opciones y salir (sugerencia de Guillermo, de Argentina) ----------

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        recibirCompartido(intent);
    }

    @Override
    protected void onPause() {
        detenerVista();
        if (tts != null) tts.stop();
        // La grabación no se pausa al salir: sigue en segundo plano con el servicio en primer plano.
        // Android puede cerrar la aplicación en segundo plano, así que el trabajo de video se guarda.
        autoguardar();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Al volver se pone al día lo que pasó en segundo plano (pausa, tiempo, fin de la grabación).
        if (grRefrescarUi != null && grGrabando()) grRefrescarUi.run();
        if (phononAccionPermiso != 0) {
            int accion=phononAccionPermiso;phononAccionPermiso=0;
            if (Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager()) {
                if(accion==2)phononExplorarModelos(Environment.getExternalStorageDirectory());else phononAbrirGestor();
            }
        }
    }

    @Override
    protected void onDestroy() {
        if (isFinishing() && ovGrabadora != null) {
            MediaRecorder r=ovGrabadora;ovGrabadora=null;try{r.stop();}catch(Exception ignored){}try{r.release();}catch(Exception ignored){}if(ovGrabacionTemporal!=null)ovGrabacionTemporal.delete();ovGrabacionTemporal=null;
        }
        // Si la pantalla se cierra de verdad, la grabación termina. Si solo la cerró Android para
        // liberar memoria, la grabación sigue en el servicio y se recupera al volver.
        if (isFinishing()) {
            if (grabadora != null) {
                grabadora.detener();
                grabadora = null;
            }
            ServicioGrabacion.soltar(this);
        }
        detenerVista();
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        soltarBloqueo();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (ovGrabadora != null) {
            new AlertDialog.Builder(this).setTitle("Grabación de referencia en curso")
                    .setMessage("¿Qué quieres hacer con la grabación?")
                    .setNegativeButton("Seguir grabando",(d,w)->{})
                    .setNeutralButton("Descartar",(d,w)->clonarVozCancelarGrabacion())
                    .setPositiveButton("Terminar y guardar",(d,w)->clonarVozDetenerGrabacion()).show();
            return;
        }
        if ("Estudio Pro Company".equals(tituloActual)) {
            if (!prefs.getBoolean("dialogo_salir_activo", true)) { finish(); return; }
            new AlertDialog.Builder(this).setTitle("¿Desea salir de Estudio Pro Company?")
                    .setNegativeButton("Cancelar",(d,w)->{})
                    .setPositiveButton("Aceptar",(d,w)->finish()).show();
            return;
        }
        if (volver != null) volver.run(); else super.onBackPressed();
    }

    // ---------- Ayudas de interfaz ----------

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void nuevaPantalla(final String titulo, Runnable atras) {
        // Al dejar una pantalla normal se recuerda dónde estaba el foco (el último botón o casilla
        // tocado) y cuánto se había bajado. Si la nueva pantalla es la misma con una opción
        // cambiada, el foco vuelve a ese lugar en vez de saltar al principio. Las pantallas de
        // avance no borran lo recordado, para volver al mismo sitio cuando terminan.
        if (!pantallaTransitoria) {
            focoTitulo = tituloActual;
            focoIndice = ultimoToquePantalla == pantallaId ? ultimoToque : -1;
            focoScroll = scroll.getScrollY();
        }
        final boolean entra = entraTransitoria;
        entraTransitoria = false;
        pantallaTransitoria = entra;
        if (!entra) autoguardar();
        final boolean mismaPantalla = !entra && focoTitulo != null && focoTitulo.equals(titulo)
                && focoIndice >= 0;
        final int indice = focoIndice;
        final int desplazamiento = focoScroll;
        if (mismaPantalla) focoTitulo = null;
        tituloActual = titulo;
        setTitle(titulo);
        pantallaId++;
        volver = atras;
        detenerVista();
        if (tts != null) tts.stop();
        contenido.removeAllViews();
        TextView t = new TextView(this);
        t.setText(titulo);
        t.setTextSize(24);
        t.setTextColor(Color.rgb(30, 48, 80));
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setAccessibilityHeading(true);
        t.setPadding(dp(4), dp(8), dp(4), dp(16));
        contenido.addView(t);
        if (mismaPantalla) {
            restaurarFoco(indice, desplazamiento);
        } else {
            scroll.scrollTo(0, 0);
            contenido.post(() -> contenido.announceForAccessibility(titulo));
        }
    }

    /** Recuerda cuál fue el último botón o casilla tocado de la pantalla. */
    private void marcarToque(View v) {
        int i = contenido.indexOfChild(v);
        if (i >= 0) {
            ultimoToque = i;
            ultimoToquePantalla = pantallaId;
        }
    }

    /**
     * Vuelve a bajar hasta donde estaba la pantalla y deja el foco en el mismo lugar. TalkBack mueve
     * el foco al principio de la ventana un instante después de que la pantalla cambia, así que el
     * foco se vuelve a poner varias veces, hasta que se quede en su sitio. Si la persona ya movió el
     * foco a otro elemento de la pantalla, no se le quita.
     */
    private void restaurarFoco(final int indice, final int desplazamiento) {
        contenido.getViewTreeObserver().addOnGlobalLayoutListener(
                new ViewTreeObserver.OnGlobalLayoutListener() {
                    @Override
                    public void onGlobalLayout() {
                        ViewTreeObserver vo = contenido.getViewTreeObserver();
                        if (vo.isAlive()) vo.removeOnGlobalLayoutListener(this);
                        scroll.scrollTo(0, desplazamiento);
                    }
                });
        final int id = pantallaId;
        final long[] esperas = {100, 250, 500, 900, 1500};
        final int[] vez = {0};
        final Runnable poner = new Runnable() {
            @Override
            public void run() {
                if (id != pantallaId) return;
                int n = contenido.getChildCount();
                if (n == 0) return;
                int d = Math.min(indice, n - 1);
                View destino = contenido.getChildAt(d);
                for (int i = 1; i < n; i++) {
                    if (i != d && contenido.getChildAt(i).isAccessibilityFocused()) return;
                }
                if (!destino.isAccessibilityFocused()) {
                    destino.requestFocus();
                    destino.performAccessibilityAction(
                            AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null);
                }
                if (++vez[0] < esperas.length) contenido.postDelayed(this, esperas[vez[0]]);
            }
        };
        contenido.postDelayed(poner, esperas[0]);
    }

    private TextView texto(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(17);
        t.setTextColor(Color.rgb(54, 64, 80));
        t.setPadding(dp(4), 0, dp(4), dp(12));
        contenido.addView(t);
        return t;
    }

    private TextView encabezado(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(18);
        t.setTextColor(Color.rgb(55, 83, 137));
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setAccessibilityHeading(true);
        t.setPadding(dp(4), dp(20), dp(4), dp(8));
        contenido.addView(t);
        return t;
    }

    private Button boton(String s, final Runnable accion) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(17);
        b.setTextColor(Color.rgb(35, 51, 77));
        b.setGravity(android.view.Gravity.CENTER_VERTICAL | android.view.Gravity.START);
        b.setPadding(dp(18), dp(10), dp(18), dp(10));
        b.setMinHeight(dp(58));
        GradientDrawable fondoBoton = new GradientDrawable();
        fondoBoton.setColor(Color.WHITE);
        fondoBoton.setCornerRadius(dp(16));
        fondoBoton.setStroke(dp(1), Color.rgb(216, 224, 238));
        b.setBackground(fondoBoton);
        b.setOnClickListener(v -> {
            marcarToque(v);
            vibrar(0);
            accion.run();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        contenido.addView(b, lp);
        return b;
    }

    private CheckBox casilla(String s, boolean marcada, final Consumer<Boolean> alCambiar) {
        CheckBox c = new CheckBox(this);
        c.setText(s);
        c.setTextSize(18);
        c.setChecked(marcada);
        c.setOnCheckedChangeListener((v, m) -> {
            marcarToque(v);
            vibrar(0);
            alCambiar.accept(m);
        });
        contenido.addView(c);
        return c;
    }

    /** Un valor con dos botones, uno para bajarlo y otro para subirlo. El valor se lee solo al cambiar. */
    private void ajustador(final String nombre, final IntSupplier valor, final String unidad,
            String txtBajar, String txtSubir, final Runnable bajar, final Runnable subir,
            final Runnable alCambiar) {
        final TextView t = texto(nombre + ": " + valor.getAsInt() + unidad + ".");
        t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        boton(txtBajar, () -> {
            bajar.run();
            t.setText(nombre + ": " + valor.getAsInt() + unidad + ".");
            if (alCambiar != null) alCambiar.run();
        });
        boton(txtSubir, () -> {
            subir.run();
            t.setText(nombre + ": " + valor.getAsInt() + unidad + ".");
            if (alCambiar != null) alCambiar.run();
        });
    }

    /** Un botón que pasa por varias opciones cada vez que se toca. */
    private void ciclo(final String titulo, final String[] opciones, final IntSupplier actual,
            final IntConsumer cambiar) {
        final Button[] b = new Button[1];
        b[0] = boton(titulo + ": " + opciones[actual.getAsInt()] + ". Toca para cambiar.", () -> {
            cambiar.accept((actual.getAsInt() + 1) % opciones.length);
            b[0].setText(titulo + ": " + opciones[actual.getAsInt()] + ". Toca para cambiar.");
            b[0].announceForAccessibility(opciones[actual.getAsInt()]);
        });
    }

    private EditText campoNombre(String etiqueta, String valor) {
        TextView t = texto(etiqueta);
        EditText e = new EditText(this);
        e.setId(View.generateViewId());
        e.setText(valor);
        e.setTextSize(18);
        e.setSingleLine(true);
        e.setHint(etiqueta);
        t.setLabelFor(e.getId());
        contenido.addView(e, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return e;
    }

    /** Un cuadro de texto de varias líneas. Cada cambio se avisa enseguida, sin botón de guardar. */
    private EditText campoMultilinea(String etiqueta, String valor, int maximo,
            final Consumer<String> alCambiar) {
        TextView t = texto(etiqueta);
        EditText e = new EditText(this);
        e.setId(View.generateViewId());
        e.setText(valor == null ? "" : valor);
        e.setTextSize(18);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setMinLines(2);
        e.setMaxLines(6);
        e.setHint(etiqueta);
        e.setFilters(new InputFilter[] {new InputFilter.LengthFilter(maximo)});
        t.setLabelFor(e.getId());
        e.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
                // no hace falta
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                // no hace falta
            }

            @Override
            public void afterTextChanged(Editable s) {
                alCambiar.accept(s.toString());
            }
        });
        contenido.addView(e, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return e;
    }

    private void aviso(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    private void abrir(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            aviso("No encontré una aplicación para abrir este enlace.");
        }
    }

    /** Abre primero la app solicitada y recurre al vínculo normal si no está instalada. */
    private void abrirEnAplicacion(String url, String paquete) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            intent.setPackage(paquete);
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            abrir(url);
        } catch (Exception e) {
            abrir(url);
        }
    }

    private File cache(String nombre) {
        return new File(getCacheDir(), nombre);
    }

    private void limpiarCache() {
        File[] l = getCacheDir().listFiles();
        if (l == null) return;
        for (File f : l) {
            String n = f.getName();
            if (n.endsWith(".pcm") || n.endsWith(".m4a") || n.endsWith(".wav") || n.endsWith(".mp4")
                    || n.endsWith(".aac")) {
                f.delete();
            }
        }
    }

    private static String textoDuracion(long s) {
        long h = s / 3600;
        long m = (s % 3600) / 60;
        long r = s % 60;
        List<String> p = new ArrayList<>();
        if (h > 0) p.add(h + (h == 1 ? " hora" : " horas"));
        if (m > 0) p.add(m + (m == 1 ? " minuto" : " minutos"));
        if (r > 0 || p.isEmpty()) p.add(r + (r == 1 ? " segundo" : " segundos"));
        if (p.size() == 1) return p.get(0);
        if (p.size() == 2) return p.get(0) + " y " + p.get(1);
        return p.get(0) + ", " + p.get(1) + " y " + p.get(2);
    }

    private static String duracion(long marcos) {
        return textoDuracion(marcos / Audio.HZ);
    }

    private static String nombreArchivo(String s, String porDefecto) {
        String n = s == null ? "" : s.trim().replaceAll("[\\\\/:*?\"<>|]", "-");
        while (n.endsWith(".")) n = n.substring(0, n.length() - 1).trim();
        return n.isEmpty() ? porDefecto : n;
    }

    private String textoError(Throwable e) {
        Throwable causa=e;boolean faltaMemoria=false;int profundidad=0;
        while(causa!=null&&profundidad++<12){if(causa instanceof OutOfMemoryError)faltaMemoria=true;Throwable siguiente=causa.getCause();if(siguiente==null||siguiente==causa)break;causa=siguiente;}
        String m=e.getMessage();
        if (faltaMemoria) {
            String detalle=causa==null?"":(causa.getMessage()==null?causa.getClass().getName():causa.getClass().getSimpleName()+": "+causa.getMessage());
            return "OutOfMemoryError: el proceso de Estudio Pro Company agotó su memoria disponible mientras cargaba o ejecutaba Demucs. Esto es distinto de la RAM total instalada; Android puede limitar la memoria que asigna a cada app. Causa raíz: "+detalle+". Se conservó el audio preparado para reintentar con un solo hilo y un bloque.";
        }
        if (m != null && (m.contains("ENOSPC") || m.toLowerCase().contains("no space"))) {
            return "No hay espacio suficiente en el teléfono. Libera espacio e inténtalo de nuevo.";
        }
        return m == null ? e.toString() : m;
    }

    // ---------- Voz del asistente ----------

    private boolean asistente() {
        return prefs.getBoolean("asistente_activo", true);
    }

    private boolean vozAsistente() {
        return prefs.getBoolean("voz_asistente", true);
    }

    private void iniciarTts() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
        }
        ttsListo = false;
        final String motor = prefs.getString("tts_motor", "");
        final TextToSpeech[] ref = new TextToSpeech[1];
        final TextToSpeech nuevo = new TextToSpeech(this, status -> {
            TextToSpeech t = ref[0];
            if (t == null || t != tts) return;
            if (status == TextToSpeech.SUCCESS) {
                Voces.aplicar(t, prefs);
                ttsListo = true;
            } else if (!motor.isEmpty()) {
                aviso("El motor de voz elegido no pudo iniciarse. Elige otro en Asistente y voz.");
            }
        }, motor.isEmpty() ? null : motor);
        ref[0] = nuevo;
        tts = nuevo;
    }

    /** Habla con la voz del asistente. Con forzar se oye aunque la voz esté desactivada. */
    private void habla(String frase, boolean forzar) {
        if (!forzar && !(asistente() && vozAsistente())) return;
        if (ttsListo && tts != null) {
            tts.speak(frase, TextToSpeech.QUEUE_FLUSH, null, "asistente");
        } else if (forzar) {
            aviso("La voz del teléfono aún no está lista.");
        }
    }

    private void guia(String frase) {
        habla(frase, false);
    }

    // ---------- Selección de archivos ----------

    private void elegirArchivo(int pedido, String tipo, boolean varios, Consumer<List<Uri>> alElegir) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        if ("audio/*".equals(tipo)) {
            // Algunos teléfonos marcan los M4A y otros audios como video, o sin tipo conocido: se
            // muestran también, para que ningún archivo aparezca deshabilitado. De un video se usa
            // solo el sonido, y si un archivo no se puede leer se avisa con un mensaje claro.
            i.setType("*/*");
            i.putExtra(Intent.EXTRA_MIME_TYPES, new String[] {"audio/*", "video/*", "application/ogg",
                "application/octet-stream"});
        } else {
            i.setType(tipo);
        }
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        if (varios) i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        pedidoActual = pedido;
        alSeleccionar = alElegir;
        try {
            startActivityForResult(i, pedido);
        } catch (ActivityNotFoundException e) {
            aviso("No encontré un selector de archivos en el teléfono.");
        }
    }

    /**
     * Pregunta si las imágenes se eligen de Fotos (la galería, que deja marcar varias a la vez) o de
     * Archivos (las carpetas del teléfono). Sugerencia de Karime.
     */
    private void elegirOrigenImagenes(final Consumer<List<Uri>> alElegir) {
        elegirOrigenImagenes(true, alElegir);
    }

    private void elegirOrigenImagenes(final boolean varias, final Consumer<List<Uri>> alElegir) {
        final String[] opciones = {
            "Fotos: la galería del teléfono, cómoda para elegir varias a la vez",
            "Archivos: las carpetas del teléfono"};
        new AlertDialog.Builder(this)
                .setTitle("¿De dónde quieres elegir las imágenes?")
                .setItems(opciones, (d, cual) -> {
                    if (cual == 0) elegirFotos(varias, alElegir);
                    else elegirArchivo(PEDIDO_IMAGENES, "image/*", varias, alElegir);
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    /** Abre la galería de fotos. Si el teléfono no tiene una, abre las carpetas. */
    private void elegirFotos(final boolean varias, final Consumer<List<Uri>> alElegir) {
        Intent i;
        if (Build.VERSION.SDK_INT >= 33) {
            i = new Intent(MediaStore.ACTION_PICK_IMAGES);
            if (varias) i.putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX, MediaStore.getPickImagesMaxLimit());
        } else {
            i = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
            i.setType("image/*");
            if (varias) i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        }
        pedidoActual = PEDIDO_FOTOS;
        alSeleccionar = alElegir;
        try {
            startActivityForResult(i, PEDIDO_FOTOS);
        } catch (ActivityNotFoundException e) {
            aviso("No encontré una galería de fotos en el teléfono. Abro las carpetas.");
            elegirArchivo(PEDIDO_IMAGENES, "image/*", varias, alElegir);
        }
    }

    @Override
    protected void onActivityResult(int pedido, int resultado, Intent datos) {
        super.onActivityResult(pedido, resultado, datos);
        if (pedido == PEDIDO_CARPETA_VIDEO || pedido == PEDIDO_CARPETA_AUDIO || pedido == PEDIDO_CARPETA_TTS) {
            if (resultado == RESULT_OK && datos != null && datos.getData() != null) {
                Uri tree = datos.getData();
                try {
                    int flags = datos.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                    getContentResolver().takePersistableUriPermission(tree, flags);
                    String key = pedido == PEDIDO_CARPETA_VIDEO ? "folder_projects_video"
                            : pedido == PEDIDO_CARPETA_AUDIO ? "folder_projects_audio" : "folder_projects_tts";
                    CarpetasProyectos.guardar(this, key, tree);
                    aviso("Carpeta elegida: " + CarpetasProyectos.nombre(this, tree) + ". Los siguientes respaldos de proyectos se guardarán ahí.");
                } catch (Exception e) { aviso("No pude conservar el acceso a esa carpeta. Elige otra carpeta que permita escritura."); }
                mostrarCarpetasProyectos();
            }
            return;
        }
        if (pedido == PEDIDO_TTS_EXPORTAR) {
            if(resultado==RESULT_OK&&datos!=null&&datos.getData()!=null&&ttsExportJson!=null){try(java.io.OutputStream out=getContentResolver().openOutputStream(datos.getData())){if(out==null)throw new IOException("No pude guardar el guion.");out.write(ttsExportJson.getBytes(java.nio.charset.StandardCharsets.UTF_8));aviso("Guion de texto a voz exportado.");}catch(Exception e){aviso("No pude guardar el guion: "+textoError(e));}}ttsExportJson=null;return;
        }
        if (pedido == PEDIDO_TTS_IMPORTAR) { if(resultado==RESULT_OK&&datos!=null&&datos.getData()!=null)ttsImportarArchivo(datos.getData());return; }
        if (pedido == PEDIDO_CLONAR_REFERENCIA) { if(resultado==RESULT_OK&&datos!=null&&datos.getData()!=null)clonarVozCopiarReferencia(datos.getData());return; }
        if (pedido == PEDIDO_BACKUP_EXPORTAR) {
            if ((resultado != RESULT_OK || datos == null || datos.getData() == null) && apBackupTemporal != null) { apBackupTemporal.delete(); apBackupTemporal = null; }
            if (resultado == RESULT_OK && datos != null && datos.getData() != null && apBackupTemporal != null) {
                Uri destino = datos.getData(); File zip = apBackupTemporal; apBackupTemporal = null;
                try (java.io.InputStream in = new java.io.FileInputStream(zip); java.io.OutputStream out = getContentResolver().openOutputStream(destino)) {
                    if (out == null) throw new IOException("No pude guardar el archivo de respaldo.");
                    byte[] b = new byte[1 << 16]; int n; while ((n = in.read(b)) != -1) out.write(b, 0, n);
                    aviso("Respaldo de proyecto guardado.");
                } catch (Exception e) { aviso("No pude guardar el respaldo: " + textoError(e)); }
                zip.delete();
            }
            return;
        }
        if (pedido == PEDIDO_BACKUP_IMPORTAR) {
            if (resultado == RESULT_OK && datos != null && datos.getData() != null) apRestaurarRespaldo(datos.getData());
            return;
        }
        if (pedido == PEDIDO_VIDEO_BACKUP_EXPORTAR) {
            File zip = vdBackupTemporal; vdBackupTemporal = null;
            if (resultado == RESULT_OK && datos != null && datos.getData() != null && zip != null) {
                try (InputStream in = new FileInputStream(zip); java.io.OutputStream out = getContentResolver().openOutputStream(datos.getData())) {
                    if (out == null) throw new IOException("No pude escribir el respaldo en Archivos.");
                    byte[] b = new byte[65536]; int n;
                    while ((n = in.read(b)) != -1) out.write(b, 0, n);
                    aviso("Respaldo completo del proyecto de video guardado.");
                } catch (Exception e) { aviso("No pude guardar el respaldo. " + textoError(e)); }
            }
            if (zip != null) zip.delete();
            return;
        }
        if (pedido == PEDIDO_VIDEO_BACKUP_IMPORTAR) {
            if (resultado == RESULT_OK && datos != null && datos.getData() != null) vdRestaurarRespaldo(datos.getData());
            return;
        }
        if (pedido == PEDIDO_DICTADO) {
            Consumer<String> oir = alDictar;
            alDictar = null;
            if (oir == null || resultado != RESULT_OK || datos == null) return;
            ArrayList<String> oido = datos.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (oido != null && !oido.isEmpty() && oido.get(0) != null
                    && !oido.get(0).trim().isEmpty()) {
                oir.accept(oido.get(0).trim());
            } else {
                aviso("No te escuché. Inténtalo de nuevo.");
            }
            return;
        }
        if (alSeleccionar == null && resultado == RESULT_OK && pedido >= PEDIDO_VOZ
                && (pedido <= PEDIDO_FOTOS
                || (pedido >= PEDIDO_RECORTE && pedido <= PEDIDO_VELOCIDAD))) {
            aviso("La aplicación se reinició mientras elegías el archivo. Vuelve a elegirlo, por favor.");
            return;
        }
        if (pedido != pedidoActual || alSeleccionar == null) return;
        if (resultado != RESULT_OK || datos == null) return;
        List<Uri> uris = new ArrayList<>();
        ClipData cd = datos.getClipData();
        if (cd != null) {
            for (int i = 0; i < cd.getItemCount(); i++) {
                Uri u = cd.getItemAt(i).getUri();
                if (u != null) uris.add(u);
            }
        } else if (datos.getData() != null) {
            uris.add(datos.getData());
        }
        if (uris.isEmpty()) return;
        for (Uri u : uris) {
            try {
                getContentResolver().takePersistableUriPermission(u,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignorada) {
                // no todos los proveedores lo permiten; basta con el permiso temporal
            }
        }
        Consumer<List<Uri>> a = alSeleccionar;
        alSeleccionar = null;
        a.accept(uris);
    }

    private String nombreDe(Uri u) {
        try (Cursor q = getContentResolver().query(u, new String[] {OpenableColumns.DISPLAY_NAME},
                null, null, null)) {
            if (q != null && q.moveToFirst()) {
                String n = q.getString(0);
                if (n != null && !n.isEmpty()) return n;
            }
        } catch (Exception ignorada) {
            // se usa un nombre genérico
        }
        String s = u.getLastPathSegment();
        return s == null ? "archivo" : s;
    }

    // ---------- Trabajos largos ----------

    private interface Trabajo {
        void hacer(Audio.Progreso p, Audio.Cancelado c) throws Exception;
    }

    private void soltarBloqueo() {
        try {
            if (bloqueo != null && bloqueo.isHeld()) bloqueo.release();
        } catch (Exception ignorada) {
            // nada
        }
        bloqueo = null;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private static Audio.Progreso escalar(final Audio.Progreso p, final int ini, final int fin) {
        return v -> p.porcentaje(ini + v * (fin - ini) / 100);
    }

    /** Muestra el avance; al terminar sigue con ok, atrás o error. */
    private void trabajar(String titulo, String detalle, final Trabajo t, final Runnable ok,
            final Runnable atras) {
        trabajar(titulo, detalle, t, ok, atras, null);
    }

    /** Variante con pantalla de error propia para ofrecer un reintento especializado. */
    private void trabajar(String titulo, String detalle, final Trabajo t, final Runnable ok,
            final Runnable atras, final Consumer<String> alFallar) {
        entraTransitoria = true;
        nuevaPantalla(titulo, null);
        vibrar(1);
        cancelar = false;
        Audio.ultimaFuentePicosAltos=false;
        prefs.edit().remove("ultimo_resultado_uri").remove("ultimo_resultado_mime").putString("resultados_audio_tarea","[]").apply();
        texto(detalle);
        estadoTrabajo = texto("Avance: 0 por ciento.");
        estadoTrabajo.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        final TextView estado = estadoTrabajo;
        final Runnable cancelarYa = () -> {
            cancelar = true;
            ServicioTarea.solicitarCancelacion();
            estado.setText("Cancelando, un momento.");
        };
        volver = cancelarYa;
        boton("Cancelar", cancelarYa);
        try { ServicioTarea.iniciar(this, titulo, detalle); } catch (Exception ignored) { }
        guia(titulo + ". " + detalle);

        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            bloqueo = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "estudio:trabajo");
            bloqueo.acquire(4L * 60 * 60 * 1000);
        } catch (Exception ignorada) {
            // se sigue sin el bloqueo
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        final int id = pantallaId;
        final int[] ultimo = {-100};
        new Thread(() -> {
            String error = null;
            boolean cancelado = false;
            try {
                t.hacer(pct -> {
                    if (pct / 10 != ultimo[0] / 10 || pct >= 100) {
                        ultimo[0] = pct;
                        runOnUiThread(() -> {
                            if (id == pantallaId && !cancelar) {
                                estado.setText("Avance: " + pct + " por ciento.");
                            ServicioTarea.avance(MainActivity.this, pct);
                            }
                        });
                    }
                }, () -> cancelar || ServicioTarea.cancelacionSolicitada());
            } catch (Audio.Cancelacion e) {
                cancelado = true;
            } catch (Throwable e) {
                error = textoError(e);
            }
            final boolean fueCancelado = cancelado;
            final String falla = error;
            runOnUiThread(() -> {
                soltarBloqueo();
                ServicioTarea.terminar(MainActivity.this);
                if (fueCancelado) {
                    vibrar(0);
                    atras.run();
                } else if (falla != null) {
                    if (alFallar != null) alFallar.accept(falla);
                    else mostrarError(falla, atras);
                } else {
                    vibrar(2);
                    ok.run();
                    try {
                        JSONArray resultados = new JSONArray(prefs.getString("resultados_audio_tarea", "[]"));
                        for(int ri=0;ri<resultados.length();ri++){
                            JSONObject item=resultados.getJSONObject(ri);Uri uri=Uri.parse(item.getString("uri"));String mime=item.optString("mime","audio/*"),name=item.optString("nombre","audio");
                            boton("Reproducir aquí: "+name,()->reproducirArchivoEnApp(uri,mime));
                            boton("Editar etiquetas de: "+name,()->editarMetadatosAudio(uri));
                        }
                        if(resultados.length()>0&&Audio.ultimaFuentePicosAltos)texto("Aviso: el audio de origen tiene muestras muy cercanas al máximo digital. Escucha el resultado y usa normalización o atenúa la pista; si el motor o la grabación ya recortó la señal, no se puede recuperar lo perdido.");
                    } catch(Exception ignored) { }
                }
            });
        }).start();
    }

    private void mostrarError(String mensaje, Runnable atras) {
        vibrar(3);
        nuevaPantalla("No se pudo completar", atras);
        texto(mensaje);
        boton("Volver", atras);
        guia("No se pudo completar. " + mensaje);
    }

    /** Lee un audio y lo deja listo para trabajar; al terminar avisa con el número de marcos. */
    private void prepararAudio(final Uri u, final String nombre, final File pcm,
            final LongConsumer alListo, final Runnable atras) {
        // Se lee a un archivo aparte: si falla o se cancela, el audio anterior se conserva.
        final File nuevo = new File(pcm.getParentFile(), pcm.getName().replace(".pcm", "_n.pcm"));
        trabajar("Preparando el audio",
                "Estoy leyendo " + nombre + ". Mantén la aplicación abierta hasta que termine.",
                (p, c) -> {
                    nuevo.delete();
                    try {
                        Audio.decodificar(this, u, nuevo, p, c);
                    } catch (Audio.Cancelacion e) {
                        nuevo.delete();
                        throw e;
                    } catch (Exception e) {
                        nuevo.delete();
                        throw new Exception("No pude leer el archivo " + nombre + ". " + textoError(e));
                    }
                },
                () -> {
                    pcm.delete();
                    if (!nuevo.renameTo(pcm)) {
                        mostrarError("No pude guardar el audio preparado. Revisa el espacio del "
                                + "teléfono.", atras);
                        return;
                    }
                    alListo.accept(pcm.length() / Audio.BYTES_MARCO);
                },
                atras);
    }

    // ---------- Vista previa ----------

    private Button botonUltimoToque() {
        if (ultimoToquePantalla != pantallaId || ultimoToque < 0 || ultimoToque >= contenido.getChildCount()) return null;
        View v = contenido.getChildAt(ultimoToque);
        return v instanceof Button ? (Button) v : null;
    }

    private void detenerVista() {
        if (tareaReproductor != null) handlerReproductor.removeCallbacks(tareaReproductor);
        tareaReproductor = null;
        if (reproductorBoton != null && reproductorTextoBase != null) reproductorBoton.setText(reproductorTextoBase);
        if (reproductorEstado != null && reproductorEstado.getParent() instanceof ViewGroup) ((ViewGroup) reproductorEstado.getParent()).removeView(reproductorEstado);
        if (reproductorBarra != null && reproductorBarra.getParent() instanceof ViewGroup) ((ViewGroup) reproductorBarra.getParent()).removeView(reproductorBarra);
        if (videoVistaBoton != null && videoVistaTextoBase != null) videoVistaBoton.setText(videoVistaTextoBase);
        if (pistaControl != null && pistaTextoBase != null) pistaControl.setText(pistaTextoBase);
        if (reproductorArchivo != null) {
            try { reproductorArchivo.stop(); } catch (Exception ignored) { }
            try { reproductorArchivo.release(); } catch (Exception ignored) { }
            reproductorArchivo = null;
        }
        reproductorUri = null; reproductorBoton = null; reproductorTextoBase = null;
        reproductorEstado = null; reproductorBarra = null; reproductorPreparado = false;
        reproductorTermino = false; reproductorBuscando = false;
        if (videoVista != null) {
            try { videoVista.stopPlayback(); } catch (Exception ignored) { }
            videoVista = null;
        }
        videoVistaBoton = null; videoVistaTextoBase = null; videoVistaEstado = null;
        if (pista != null) {
            try { pista.stop(); } catch (Exception ignorada) { }
            try { pista.release(); } catch (Exception ignorada) { }
            pista = null;
        }
        pistaControl = null; pistaTextoBase = null; pistaTermino = false;
        pistaEstado = null; pistaTextoActivo = null; pistaTextoPausa = null; pistaTextoTerminado = null;
    }

    private void reproducir(short[] datos, final Runnable alTerminar) {
        Button button = botonUltimoToque();
        if (pista != null && button != null && pistaControl == button && !pistaTermino) {
            if (pista.getPlayState() == AudioTrack.PLAYSTATE_PLAYING) {
                pista.pause();
                button.setText(pistaTextoBase == null ? "Reproducir" : pistaTextoBase);
                if (pistaEstado != null) pistaEstado.setText(pistaTextoPausa == null ? "Vista previa en pausa." : pistaTextoPausa);
            } else {
                pista.play();
                button.setText("Pausar");
                if (pistaEstado != null && pistaTextoActivo != null) pistaEstado.setText(pistaTextoActivo);
            }
            return;
        }
        if (pista != null && pistaTermino && button != null && pistaControl == button) detenerVista();
        else if (pista != null || reproductorArchivo != null || videoVista != null) detenerVista();
        if (datos.length < 2) { alTerminar.run(); return; }
        final int marcos = datos.length / 2;
        final AudioTrack t = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(Audio.HZ).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                .setBufferSizeInBytes(datos.length * 2).setTransferMode(AudioTrack.MODE_STATIC).build();
        t.write(datos, 0, datos.length);
        t.setNotificationMarkerPosition(Math.max(1, marcos - 1));
        pista = t; pistaControl = button;
        pistaTextoBase = button == null ? null : button.getText().toString();
        pistaTermino = false;
        t.setPlaybackPositionUpdateListener(new AudioTrack.OnPlaybackPositionUpdateListener() {
            @Override public void onMarkerReached(AudioTrack a) {
                if (pista != t) return;
                pistaTermino = true;
                if (pistaControl != null && pistaTextoBase != null) pistaControl.setText(pistaTextoBase);
                if (pistaEstado != null && pistaTextoTerminado != null) pistaEstado.setText(pistaTextoTerminado);
                alTerminar.run();
            }
            @Override public void onPeriodicNotification(AudioTrack a) { }
        });
        if (button != null) button.setText("Pausar");
        t.play();
    }

    // ---------- Menú y pantallas generales ----------

    private void mostrarMenu() {
        menuRegreso = this::mostrarMenu;
        nuevaPantalla("Estudio Pro Company", null);
        boton("Configuración", this::mostrarConfiguracion);
        TextView seleccion = texto("Selecciona una función");
        seleccion.setTextSize(22);
        seleccion.setTextColor(Color.rgb(30, 48, 80));
        seleccion.setTypeface(null, android.graphics.Typeface.BOLD);
        seleccion.setAccessibilityHeading(true);

        encabezado("Audio y grabación");
        boton("Grabar un audio con el micrófono", () -> entrar(this::grInicio, this::grManual));
        boton("Texto a voz con varios motores", this::ttsInicio);
        boton("Clonar voz con Pocket TTS", this::clonarVozInicio);
        boton("Texto a voz con Gradium/Phonon", this::phononInicio);
        boton("Mezclar audio con música de fondo", () -> entrar(this::mzInicio, this::mzManual));
        boton("Desvanecer, normalizar y convertir audio", this::apInicio);
        boton("Más herramientas de audio", this::plusInicio);
        boton("Separar voz e instrumental (Demucs)", this::demucsInicio);
        boton("Biblioteca de resultados", this::bibliotecaResultados);
        boton("Editor por fragmentos", this::fragmentosInicio);
        boton("Proyectos de audio guardados", this::apListaProyectos);
        boton("Recortar un audio por tiempo", () -> entrar(this::rcInicio, this::rcManual));
        boton("Unir audios en uno solo", () -> entrar(this::uaInicio, this::uaManual));
        boton("Cambiar la velocidad de un audio", () -> entrar(this::vvInicio, this::vvManual));
        boton("Cambiar la voz con efectos y ecualizador", () -> entrar(this::vzInicio, this::vzManual));
        boton("Colocar mis efectos de sonido", () -> entrar(this::efInicio, this::efManual));
        boton("Crear un efecto de sonido con ElevenLabs", () -> entrar(this::gsInicio, this::gsManual));
        boton("Transcribir un audio a texto", () -> entrar(this::trInicio, this::trManual));
        boton("Generar subtítulos SRT automáticamente", this::trSrtInicio);
        boton("Convertir un video en audio", () -> entrar(this::eaInicio, this::eaManual));

        encabezado("Video e imágenes");
        boton("Crear un video con audio e imágenes", () -> entrar(this::vdInicio, this::vdManual));
        boton("Extraer un tramo de un video", this::vrecInicio);
        boton("Añadir título y marca de agua a un video", this::vtxInicio);
        boton("Plantillas originales para editar videos", this::videoPlantillasInicio);
        boton("Comprimir un video", this::vcompInicio);
        boton("Rotar un video", this::vrotInicio);
        boton("Crear o ajustar subtítulos SRT", this::srtInicio);
        botonRecuperar();
        boton("Agregar un audio a un video", () -> entrar(this::avInicio, this::avManual));
        boton("Unir videos del teléfono", () -> entrar(this::uvInicio, this::uvManual));
        boton("Biblioteca de videos de ejemplo", this::videosEjemploEntrada);
        boton("Describir una imagen y hacerle preguntas", () -> entrar(this::dsInicio, this::dsManual));
        boton("Proyectos de video guardados", this::mostrarProyectos);

        encabezado("Accesibilidad y ayuda");
        boton("Comando de voz", this::mostrarComandos);
    }

    private void mostrarDialogosInicio(){
        if(isFinishing()||isDestroyed())return;
        if(!prefs.getBoolean("creditos_primera_vez_vistos",false)){
            new AlertDialog.Builder(this).setTitle("Créditos y licencias")
                    .setMessage("Estudio Pro Company adapta funciones de Estudio Café Tecnológico, de dioniciotrinidad93-cell, bajo licencia MIT; conserva su aviso de copyright y licencia. La exportación MP3 utiliza Jump3r, distribuido bajo LGPL 2.1 o posterior. La separación local usa ONNX Runtime y la biblioteca Java demucs-onnx, con avisos MIT; el modelo Demucs se descarga por separado bajo petición y sus términos publicados son contradictorios. Clonar voz integra Pocket TTS y su puente JNI AGPL-3.0; los pesos se descargan por separado bajo CC BY 4.0. Texto a voz Gradium/Phonon incorpora el runtime CPU MIT/Apache-2.0 y JNA bajo Apache-2.0 o LGPL-2.1 con excepción Classpath; el checkpoint español Phonon 40m y su licencia CC BY-NC 4.0 se obtienen por separado. La aplicación fue desarrollada por Aplicaciones Company. Los detalles y avisos completos están en Configuración > Licencias y créditos.")
                    .setPositiveButton("Entendido",(d,w)->{prefs.edit().putBoolean("creditos_primera_vez_vistos",true).apply();mostrarBienvenidaSiActiva();})
                    .setCancelable(false).show();
        }else mostrarBienvenidaSiActiva();
    }
    private void mostrarBienvenidaSiActiva(){
        if(isFinishing()||isDestroyed())return;
        if(!prefs.getBoolean("dialogo_bienvenida_activo",true)){apPreguntarRecuperacion();return;}
        new AlertDialog.Builder(this).setTitle("Bienvenido a Estudio Pro Company")
                .setMessage("Estudio Pro Company reúne herramientas accesibles para grabar, editar, convertir y mezclar audio; crear voz desde texto con los motores del teléfono; y trabajar con videos, imágenes y subtítulos. Puedes reproducir los audios generados dentro de la aplicación y encontrar ajustes, información y licencias en Configuración.\n\n¡Feliz Navidad a todos!\nLes desea todo el equipo de Aplicaciones Company.")
                .setNeutralButton("Contactar por WhatsApp",(d,w)->abrirEnAplicacion("https://wa.me/message/56AAVK4YDMJFL1","com.whatsapp"))
                .setPositiveButton("Entendido",(d,w)->apPreguntarRecuperacion())
                .setCancelable(false).show();
    }
    private void mostrarAjustesDialogos(){
        encabezado("Diálogos");
        Switch salida=new Switch(this);salida.setText("Confirmar antes de salir");salida.setTextSize(18);salida.setChecked(prefs.getBoolean("dialogo_salir_activo",true));salida.setMinHeight(dp(56));salida.setOnCheckedChangeListener((b,on)->prefs.edit().putBoolean("dialogo_salir_activo",on).apply());contenido.addView(salida,new LinearLayout.LayoutParams(-1,-2));
        Switch bienvenida=new Switch(this);bienvenida.setText("Mostrar diálogo de bienvenida al abrir");bienvenida.setTextSize(18);bienvenida.setChecked(prefs.getBoolean("dialogo_bienvenida_activo",true));bienvenida.setMinHeight(dp(56));bienvenida.setOnCheckedChangeListener((b,on)->prefs.edit().putBoolean("dialogo_bienvenida_activo",on).apply());contenido.addView(bienvenida,new LinearLayout.LayoutParams(-1,-2));
        Switch phonon=new Switch(this);phonon.setText("Mostrar advertencia antes de importar voces Phonon");phonon.setTextSize(18);phonon.setChecked(prefs.getBoolean("aviso_phonon_voz_activo",true));phonon.setMinHeight(dp(56));phonon.setContentDescription("Mostrar u ocultar las advertencias de licencia, uso comercial y consentimiento antes de buscar un archivo de voz safetensors");phonon.setOnCheckedChangeListener((b,on)->prefs.edit().putBoolean("aviso_phonon_voz_activo",on).apply());contenido.addView(phonon,new LinearLayout.LayoutParams(-1,-2));
        Switch clips=new Switch(this);clips.setText("Mostrar aviso antes de abrir videos de ejemplo");clips.setTextSize(18);clips.setChecked(prefs.getBoolean("aviso_videos_ejemplo_activo",true));clips.setMinHeight(dp(56));clips.setContentDescription("Mostrar u ocultar el aviso sobre derechos, atribución y uso personal no comercial antes de abrir la biblioteca de videos de ejemplo");clips.setOnCheckedChangeListener((b,on)->prefs.edit().putBoolean("aviso_videos_ejemplo_activo",on).apply());contenido.addView(clips,new LinearLayout.LayoutParams(-1,-2));
    }

    private void mostrarCarpetasProyectos() {
        nuevaPantalla("Carpetas de proyectos", this::mostrarConfiguracion);
        texto("Si eliges una carpeta, la aplicación guardará ahí copias de respaldo de esa clase de proyecto. Los proyectos de trabajo también permanecen dentro de la aplicación para poder editarlos y recuperarlos. Si no eliges carpeta, se usa solo el almacenamiento predeterminado de la app.");
        carpetaProyectoFila("Proyectos de video", "folder_projects_video", PEDIDO_CARPETA_VIDEO);
        carpetaProyectoFila("Proyectos de audio", "folder_projects_audio", PEDIDO_CARPETA_AUDIO);
        carpetaProyectoFila("Guiones de texto a voz", "folder_projects_tts", PEDIDO_CARPETA_TTS);
        boton("Volver a Configuración", this::mostrarConfiguracion);
    }

    private void carpetaProyectoFila(String titulo, String key, int request) {
        Uri current = CarpetasProyectos.leer(this, key);
        encabezado(titulo);
        texto("Carpeta actual: " + CarpetasProyectos.nombre(this, current) + ".");
        boton("Elegir carpeta para " + titulo.toLowerCase(Locale.ROOT), () -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            try { startActivityForResult(i, request); }
            catch (Exception e) { aviso("No pude abrir el selector de carpetas."); }
        });
        if (current != null) boton("Usar carpeta predeterminada para " + titulo.toLowerCase(Locale.ROOT), () -> {
            CarpetasProyectos.guardar(this, key, null);
            mostrarCarpetasProyectos();
        });
    }

    private void mostrarConfiguracion() {
        menuRegreso = this::mostrarMenu;
        nuevaPantalla("Configuración", this::mostrarMenu);
        texto("Ajustes de accesibilidad, voz y servicios de la aplicación.");
        boton("Asistente y voz", this::mostrarAsistente);
        boton("Clave de Gemini", () -> mostrarClave(this::mostrarConfiguracion, this::mostrarConfiguracion));
        mostrarAjusteVibracion();
        mostrarAjustesDialogos();
        boton("Carpetas de proyectos", this::mostrarCarpetasProyectos);
        encabezado("Actualizaciones de la aplicación");
        Switch actualizarAlIniciar = new Switch(this);
        actualizarAlIniciar.setText("Buscar actualizaciones al iniciar (cada 24 horas)");
        actualizarAlIniciar.setTextSize(18);
        actualizarAlIniciar.setMinHeight(dp(56));
        actualizarAlIniciar.setChecked(prefs.getBoolean("actualizar_al_iniciar", true));
        actualizarAlIniciar.setContentDescription("Buscar automáticamente una versión nueva de Estudio Pro al abrir la aplicación, como máximo una vez cada 24 horas");
        actualizarAlIniciar.setOnCheckedChangeListener((b,on)->prefs.edit().putBoolean("actualizar_al_iniciar",on).apply());
        contenido.addView(actualizarAlIniciar,new LinearLayout.LayoutParams(-1,-2));
        texto("La descarga comprueba el SHA-256, el paquete y la firma de Estudio Pro. Android mostrará su pantalla de instalación y requerirá tu confirmación; la app no puede instalarse en silencio.");
        boton("Buscar actualizaciones", this::buscarActualizaciones);
        encabezado("Información y créditos");
        boton("Acerca de Estudio Pro Company", this::mostrarAcerca);
        boton("Licencias y créditos", () -> mostrarLicencias(this::mostrarConfiguracion));
        boton("Volver", this::mostrarMenu);
    }

    private void mostrarAjusteVibracion() {
        encabezado("Vibración");
        texto("La vibración puede avisarte al tocar un botón, cuando empieza una tarea y cuando termina. "
                + "Funciona aunque la voz esté apagada; no reemplaza la voz ni el lector de pantalla.");
        boolean activada = prefs.getBoolean("vibracion_activa", false);
        CheckBox activar = new CheckBox(this);
        activar.setText("Activar avisos por vibración");
        activar.setTextSize(18);
        activar.setChecked(activada);
        activar.setMinHeight(dp(56));
        activar.setContentDescription("Activar o desactivar la vibración para botones y avisos de tareas");
        activar.setOnCheckedChangeListener((button, checked) -> {
            prefs.edit().putBoolean("vibracion_activa", checked).apply();
            if (checked) vibrar(1);
        });
        contenido.addView(activar, new LinearLayout.LayoutParams(-1, -2));

        int guardada = entre(prefs.getInt("vibracion_intensidad", 60), 1, 100);
        TextView valor = texto("Intensidad de vibración: " + guardada + " por ciento.");
        valor.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        SeekBar barra = new SeekBar(this);
        barra.setMax(100);
        barra.setMin(1);
        barra.setProgress(guardada);
        barra.setContentDescription("Intensidad de los avisos por vibración, de 1 a 100 por ciento");
        barra.setMinHeight(dp(52));
        final int[] ultimoAviso = {guardada / 10};
        barra.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int elegido = Math.max(1, progress);
                prefs.edit().putInt("vibracion_intensidad", elegido).apply();
                valor.setText("Intensidad de vibración: " + elegido + " por ciento.");
                valor.setContentDescription("Intensidad de vibración " + elegido + " por ciento");
                if (fromUser && activar.isChecked() && elegido / 10 != ultimoAviso[0]) {
                    ultimoAviso[0] = elegido / 10;
                    vibrar(0);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { vibrar(0); }
            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                if (activar.isChecked()) vibrar(1);
            }
        });
        contenido.addView(barra, new LinearLayout.LayoutParams(-1, -2));
        texto("En algunos teléfonos, la fuerza la determina el sistema y puede no ajustarse con esta barra.");
    }

    /** Avisos hápticos: tipo 0 toque, 1 inicio, 2 terminado, 3 error. */
    private void vibrar(int tipo) {
        if (prefs == null || !prefs.getBoolean("vibracion_activa", false)) return;
        try {
            Vibrator vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator == null || !vibrator.hasVibrator()) return;
            int fuerza = entre(prefs.getInt("vibracion_intensidad", 60), 1, 100);
            int[] duraciones = {24, 55, 95, 150};
            int[] amplitudes = {70, 130, 200, 255};
            int duracion = Math.max(12, duraciones[tipo] * fuerza / 60);
            int amplitud = entre(amplitudes[tipo] * fuerza / 60, 1, 255);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(duracion, amplitud));
            } else {
                vibrator.vibrate(duracion);
            }
        } catch (Exception ignored) {
            // La función principal sigue aunque el dispositivo no exponga vibración.
        }
    }

    private void volverAlMenuFunciones() {
        if (menuRegreso != null) menuRegreso.run();
        else mostrarMenu();
    }

    /** Abre una función: con advertencia y pasos guiados, o directo en modo manual. */
    private void entrar(Runnable guiado, Runnable manual) {
        Runnable origen = regresarAlOrigenActual();
        if ("Comando de voz".equals(tituloActual)) menuRegreso = origen;
        if (!asistente()) {
            manual.run();
        } else if (prefs.getBoolean("sin_advertencia", false)) {
            guiado.run();
        } else {
            mostrarAdvertencia(guiado, manual);
        }
    }

    private void empezar(Runnable guiado, Runnable manual) {
        if (asistente()) guiado.run();
        else manual.run();
    }

    private void mostrarAdvertencia(final Runnable guiado, final Runnable manual) {
        mostrarAdvertencia(guiado, manual, regresarAlOrigenActual());
    }

    private Runnable regresarAlOrigenActual() {
        if ("Comando de voz".equals(tituloActual)) return this::mostrarComandos;
        return this::mostrarMenu;
    }

    private void mostrarAdvertencia(final Runnable guiado, final Runnable manual, final Runnable regresar) {
        nuevaPantalla("Antes de usar el asistente", regresar);
        String t = "El asistente habla con la voz del teléfono. Si usas un lector de pantalla, las "
                + "dos voces pueden hablar a la vez y no entenderse. Para evitarlo, puedes elegir "
                + "una voz distinta a la de tu lector en Asistente y voz, bajar la velocidad, o "
                + "continuar sin que el asistente hable: los pasos se seguirán mostrando en "
                + "pantalla para tu lector. También puedes trabajar en modo manual, con todas las "
                + "opciones en una sola pantalla.";
        texto(t);
        guia(t);
        final boolean[] noMostrar = {false};
        casilla("No volver a mostrar esta advertencia", false, m -> noMostrar[0] = m);
        final Runnable guardar = () -> {
            if (noMostrar[0]) prefs.edit().putBoolean("sin_advertencia", true).apply();
        };
        boton("Entendido, continuar con el asistente", () -> {
            guardar.run();
            guiado.run();
        });
        boton("Continuar con el asistente, pero sin que hable", () -> {
            guardar.run();
            prefs.edit().putBoolean("voz_asistente", false).apply();
            guiado.run();
        });
        boton("Usar el modo manual", () -> {
            guardar.run();
            prefs.edit().putBoolean("asistente_activo", false).apply();
            aviso("Modo manual activado. Puedes volver a activar el asistente en Asistente y voz.");
            manual.run();
        });
        boton("Volver", regresar);
    }

    private void mostrarCanales() {
        nuevaPantalla("Código y autor original", this::volverAlMenuFunciones);
        texto("Esta edición de Estudio Pro Company adapta funciones del proyecto Estudio Café "
                + "Tecnológico, creado por dioniciotrinidad93-cell. Se conserva la licencia MIT y "
                + "el aviso de copyright del proyecto original.");
        boton("Ver el proyecto original en GitHub", () -> abrir(URL_REPO));
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void mostrarAcerca() {
        nuevaPantalla("Acerca de", this::mostrarConfiguracion);
        texto("Estudio Pro Company, versión " + versionName() + ".");
        texto("Editor accesible de audio y herramientas de estudio. Esta edición está basada en "
                + "funciones del proyecto Estudio Café Tecnológico, de dioniciotrinidad93-cell, "
                + "adaptadas bajo licencia MIT.");
        texto("Puedes elegir un audio desde el teléfono o compartirlo desde otra aplicación para "
                + "abrirlo aquí.");
        boton("Ver código y descargar Estudio Pro Company en GitHub",
                () -> abrir("https://github.com/isaitduran8-star/EstudioProCompany"));
        boton("Ver el proyecto original en GitHub", () -> abrir(URL_REPO));
        encabezado("Comunidad de Aplicaciones Company");
        boton("Únete al canal de Telegram de Aplicaciones Company",
                () -> abrirEnAplicacion("https://t.me/Aplicaciones5_6", "org.telegram.messenger"));
        boton("Únete al grupo de Telegram de Aplicaciones Company",
                () -> abrirEnAplicacion("https://t.me/Aplicaciones7_7", "org.telegram.messenger"));
        boton("Contacta a Aplicaciones Company por WhatsApp",
                () -> abrirEnAplicacion("https://wa.me/message/56AAVK4YDMJFL1", "com.whatsapp"));
        boton("Suscríbete al canal de YouTube de Aplicaciones Company",
                () -> abrirEnAplicacion("https://youtube.com/@aplicacionescompany", "com.google.android.youtube"));
        boton("Volver a Configuración", this::mostrarConfiguracion);
        texto("Desarrollado por Aplicaciones Company.");
    }

    // ---------- Asistente y voz ----------

    private void mostrarAsistente() {
        nuevaPantalla("Asistente y voz", this::volverAlMenuFunciones);
        texto("El asistente te guía paso a paso en cada función y habla con la voz del teléfono. "
                + "Aquí eliges si lo usas, si habla, y con qué voz y velocidad.");
        casilla("Usar el asistente con pasos guiados. Si lo desactivas, trabajas en modo manual.",
                asistente(), m -> prefs.edit().putBoolean("asistente_activo", m).apply());
        casilla("Que el asistente hable con la voz elegida", vozAsistente(),
                m -> prefs.edit().putBoolean("voz_asistente", m).apply());
        casilla("Mostrar una advertencia antes de usar el asistente",
                !prefs.getBoolean("sin_advertencia", false),
                m -> prefs.edit().putBoolean("sin_advertencia", !m).apply());

        encabezado("Voz elegida");
        texto("Motor de voz: " + Voces.nombreMotor(this, prefs.getString("tts_motor", "")) + ".");
        String idioma = prefs.getString("tts_idioma_nombre", "");
        texto("Idioma: " + (idioma.isEmpty() ? "español, automático" : idioma) + ".");
        String voz = prefs.getString("tts_voz_nombre", "");
        texto("Voz: " + (voz.isEmpty() ? "la predeterminada del idioma" : voz) + ".");
        boton("Elegir el motor de voz", this::mostrarMotores);
        boton("Elegir el idioma y la voz", this::mostrarIdiomas);

        encabezado("Velocidad");
        ajustador("Velocidad de la voz", () -> prefs.getInt("tts_vel", 100), " por ciento",
                "Hablar más lento", "Hablar más rápido",
                () -> cambiarVelocidad(-Voces.VEL_PASO), () -> cambiarVelocidad(Voces.VEL_PASO),
                () -> habla("Así suena esta velocidad.", true));
        boton("Probar la voz del asistente", () -> habla(
                "Hola, soy el asistente de Estudio Pro Company. Te iré guiando paso a paso.",
                true));
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void cambiarVelocidad(int delta) {
        int v = prefs.getInt("tts_vel", 100) + delta;
        v = Math.max(Voces.VEL_MIN, Math.min(Voces.VEL_MAX, v));
        prefs.edit().putInt("tts_vel", v).apply();
        if (tts != null && ttsListo) tts.setSpeechRate(v / 100f);
    }

    private void mostrarMotores() {
        nuevaPantalla("Motor de voz", this::mostrarAsistente);
        texto("Elige qué motor de texto a voz usará el asistente. Cada motor trae sus propias voces.");
        boton("El predeterminado del teléfono", () -> elegirMotor("", ""));
        for (final Voces.Motor m : Voces.motores(this)) {
            boton(m.etiqueta, () -> elegirMotor(m.paquete, m.etiqueta));
        }
        boton("Volver", this::mostrarAsistente);
    }

    private void elegirMotor(String paquete, String etiqueta) {
        prefs.edit().putString("tts_motor", paquete)
                .remove("tts_idioma").remove("tts_voz")
                .remove("tts_idioma_nombre").remove("tts_voz_nombre").apply();
        iniciarTts();
        mostrarAsistente();
    }

    private void mostrarIdiomas() {
        nuevaPantalla("Idioma y voz", this::mostrarAsistente);
        texto("Consultando las voces del motor, un momento.");
        final int id = pantallaId;
        Voces.cargar(this, prefs.getString("tts_motor", ""), (idiomas, error) -> {
            if (id != pantallaId) return;
            if (error != null || idiomas == null) {
                mostrarError(error == null ? "No pude consultar las voces." : error,
                        this::mostrarAsistente);
                return;
            }
            mostrarListaIdiomas(idiomas);
        });
    }

    private void mostrarListaIdiomas(final List<Voces.Idioma> idiomas) {
        nuevaPantalla("Elige el idioma", this::mostrarAsistente);
        texto("Los idiomas en español aparecen primero.");
        for (final Voces.Idioma i : idiomas) {
            boton(i.etiqueta, () -> mostrarVocesDe(i, idiomas));
        }
        boton("Volver", this::mostrarAsistente);
    }

    private void mostrarVocesDe(final Voces.Idioma idioma, final List<Voces.Idioma> idiomas) {
        nuevaPantalla("Voces de " + idioma.etiqueta, () -> mostrarListaIdiomas(idiomas));
        if (idioma.voces.isEmpty()) {
            texto("El motor no listó voces para este idioma. Se usará su voz predeterminada.");
        }
        boton("Voz predeterminada de este idioma", () -> elegirVoz(idioma, null));
        for (final Voces.Voz v : idioma.voces) {
            boton(v.etiqueta, () -> elegirVoz(idioma, v));
        }
        boton("Volver a los idiomas", () -> mostrarListaIdiomas(idiomas));
    }

    private void elegirVoz(Voces.Idioma idioma, Voces.Voz voz) {
        prefs.edit().putString("tts_idioma", idioma.tag)
                .putString("tts_idioma_nombre", idioma.etiqueta)
                .putString("tts_voz", voz == null ? "" : voz.nombre)
                .putString("tts_voz_nombre", voz == null ? "" : voz.etiqueta).apply();
        if (tts != null && ttsListo) Voces.aplicar(tts, prefs);
        mostrarAsistente();
        habla("Así suena la voz elegida.", true);
    }

    // ---------- Recibir archivos con Compartir ----------

    /** Atiende un audio o un video que otra aplicación compartió con Estudio. */
    private void recibirCompartido(Intent in) {
        if (in == null) return;
        String accion = in.getAction();
        boolean uno = Intent.ACTION_SEND.equals(accion);
        boolean varios = Intent.ACTION_SEND_MULTIPLE.equals(accion);
        if (!uno && !varios) return;
        // Se marca como atendido, para no repetirlo si la pantalla se gira o la aplicación se recrea.
        setIntent(new Intent(Intent.ACTION_MAIN));
        if (grGrabando() || grEmpezando) {
            aviso("Estás grabando. Cuando termines, vuelve a compartir el archivo.");
            return;
        }
        if (bloqueo != null) {
            aviso("Estoy terminando un trabajo. Cuando acabe, vuelve a compartir el archivo.");
            return;
        }
        final List<Uri> uris = new ArrayList<>();
        try {
            if (uno) {
                Uri u = in.getParcelableExtra(Intent.EXTRA_STREAM);
                if (u != null) uris.add(u);
            } else {
                ArrayList<Uri> l = in.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
                if (l != null) uris.addAll(l);
            }
        } catch (Exception ignorada) {
            // se prueba con los datos del portapapeles del intento
        }
        ClipData cd = in.getClipData();
        if (uris.isEmpty() && cd != null) {
            for (int i = 0; i < cd.getItemCount(); i++) {
                Uri u = cd.getItemAt(i).getUri();
                if (u != null) uris.add(u);
            }
        }
        if (uris.isEmpty()) {
            aviso("No recibí ningún archivo. Compártelo de nuevo desde el administrador de archivos.");
            return;
        }
        final Uri u = uris.get(0);
        final boolean muchos = uris.size() > 1;
        final String nombre = nombreDe(u);
        try {
            getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignorada) {
            // no todos los proveedores lo permiten; basta con el permiso temporal
        }
        String tipo = in.getType();
        try {
            String real = getContentResolver().getType(u);
            if (real != null && !real.isEmpty()) tipo = real;
        } catch (Exception ignorada) {
            // se usa el tipo del intento
        }
        if (tipo != null && tipo.startsWith("image/")) {
            imagenesCompartidas(uris);
            return;
        }
        if (tipo != null && (tipo.startsWith("text/") || "application/pdf".equals(tipo))) {
            nuevaPantalla("Archivo no compatible", this::volverAlMenuFunciones);
            String t = "Recibí " + nombre + ", pero no es un audio, un video ni una imagen. Comparte "
                    + "un archivo de audio, de video o una imagen.";
            texto(t);
            guia(t);
            boton("Ir al menú", this::volverAlMenuFunciones);
            return;
        }
        // Se comprueba si trae imagen de verdad: algunos teléfonos marcan los audios como video.
        final Video.Info[] info = new Video.Info[1];
        trabajar("Revisando el archivo recibido", "Estoy leyendo los datos de " + nombre + ".",
                (p, c) -> {
                    try {
                        info[0] = Video.info(this, u);
                    } catch (Exception e) {
                        info[0] = null;
                    }
                },
                () -> menuCompartido(u, nombre, info[0], muchos, false), this::volverAlMenuFunciones);
    }

    /** Atiende fotos o imágenes que otra aplicación compartió con Estudio: se usan en un video. */
    private void imagenesCompartidas(final List<Uri> uris) {
        for (Uri u : uris) {
            try {
                getContentResolver().takePersistableUriPermission(u,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignorada) {
                // no todos los proveedores lo permiten; basta con el permiso temporal
            }
        }
        final Runnable seguir = () -> {
            if (!asistente()) vdManual();
            else if (vdAudioPcm == null) vdPasoAudio();
            else vdPasoImagenes();
        };
        final int antes = vdImagenes.size();
        if (antes == 0) {
            vdAgregar(uris, seguir);
            return;
        }
        final int n = uris.size();
        nuevaPantalla("Imágenes recibidas", this::volverAlMenuFunciones);
        String t = "Recibí " + n + (n == 1 ? " imagen" : " imágenes") + ". Ya tienes " + antes
                + (antes == 1 ? " imagen" : " imágenes") + " en el video que estás preparando. "
                + "¿Qué hago con las nuevas?";
        texto(t);
        guia(t);
        boton("Agregarlas a ese video", () -> vdAgregar(uris, seguir));
        boton("Empezar un video nuevo con estas imágenes", () -> {
            vdImagenes.clear();
            vdPersonal = false;
            vdProyecto = "";
            vdZoomGlobal = 0;
            vdAgregar(uris, seguir);
        });
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void menuCompartido(final Uri u, final String nombre, final Video.Info info,
            boolean muchos, boolean elegido) {
        nuevaPantalla("Archivo recibido", this::volverAlMenuFunciones);
        String t = (elegido ? "Elegiste " : "Recibí ") + (info != null ? "el video " : "el audio ")
                + nombre + "."
                + (muchos ? " Compartiste varios archivos; por ahora uso solo el primero." : "")
                + " ¿Qué quieres hacer con él?";
        texto(t);
        guia(t);
        if (info != null) {
            encabezado("Con el video");
            boton("Agregarle un audio a este video", () -> {
                avUsarVideo(u, nombre, info);
                aviso("Video elegido: " + nombre);
                empezar(this::avPasoAudio, this::avManual);
            });
            boton("Convertir este video en audio", () -> {
                eaUsarVideo(u, nombre, info);
                aviso("Video elegido: " + nombre);
                empezar(this::eaPasoGuardar, this::eaManual);
            });
            encabezado("Usar solo su sonido");
        } else {
            encabezado("Con este audio");
        }
        boton("Mezclarlo con música de fondo, como audio principal", () ->
                mzCargar(true, u, nombre, this::mzDespuesDeVoz, this::volverAlMenuFunciones));
        boton("Usarlo como música de fondo de otro audio", () ->
                mzCargar(false, u, nombre, this::mzDespuesDeMusica, this::volverAlMenuFunciones));
        boton("Cambiarle la voz con efectos", () ->
                vzCargar(u, nombre, () -> empezar(this::vzPasoEfecto, this::vzManual),
                        this::volverAlMenuFunciones));
        boton("Recortarlo por tiempo", () ->
                rcCargar(u, nombre, () -> empezar(this::rcPasoTramo, this::rcManual),
                        this::volverAlMenuFunciones));
        boton("Cambiarle la velocidad", () ->
                vvCargar(u, nombre, () -> empezar(this::vvPasoVelocidad, this::vvManual),
                        this::volverAlMenuFunciones));
        boton("Unirlo con otros audios", () ->
                uaAgregar(Collections.singletonList(u),
                        () -> empezar(this::uaPasoAudios, this::uaManual)));
        boton("Transcribirlo a texto", () ->
                trCargar(u, nombre, () -> empezar(this::trPasoOpciones, this::trManual),
                        this::volverAlMenuFunciones));
        boton("Crear un video con este audio y con imágenes", () -> vdUsarAudioExistente(u, nombre));
        boton("Usarlo como audio nuevo de un video del teléfono", () ->
                avCargarAudio(u, nombre, this::avDespuesDeAudio, this::volverAlMenuFunciones));
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void mzDespuesDeVoz() {
        if (!asistente()) mzManual();
        else if (mzMusPcm == null) mzPasoMusica();
        else mzPasoVolumenes();
    }

    private void mzDespuesDeMusica() {
        if (!asistente()) mzManual();
        else if (mzVozPcm == null) mzPasoVoz();
        else mzPasoVolumenes();
    }

    private void avDespuesDeAudio() {
        if (!asistente()) avManual();
        else if (avInfo == null) avPasoVideo();
        else avPasoModo();
    }

    // ---------- Compartir y abrir lo exportado ----------

    private void editarMetadatosAudio(Uri uri){
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);int pad=dp(18);box.setPadding(pad,0,pad,0);
        EditText title=new EditText(this),artist=new EditText(this),album=new EditText(this);title.setSingleLine(true);artist.setSingleLine(true);album.setSingleLine(true);title.setHint("Título");artist.setHint("Artista");album.setHint("Álbum");title.setContentDescription("Título del audio");artist.setContentDescription("Artista del audio");album.setContentDescription("Álbum del audio");box.addView(title);box.addView(artist);box.addView(album);
        try(android.database.Cursor c=getContentResolver().query(uri,new String[]{MediaStore.Audio.Media.TITLE,MediaStore.Audio.Media.ARTIST,MediaStore.Audio.Media.ALBUM},null,null,null)){if(c!=null&&c.moveToFirst()){title.setText(c.getString(0));artist.setText(c.getString(1));album.setText(c.getString(2));}}catch(Exception ignored){}
        new AlertDialog.Builder(this).setTitle("Etiquetas del audio").setView(box).setNegativeButton("Cancelar",null).setPositiveButton("Guardar",(d,w)->{android.content.ContentValues v=new android.content.ContentValues();v.put(MediaStore.Audio.Media.TITLE,title.getText().toString().trim());v.put(MediaStore.Audio.Media.ARTIST,artist.getText().toString().trim());v.put(MediaStore.Audio.Media.ALBUM,album.getText().toString().trim());try{int n=getContentResolver().update(uri,v,null,null);aviso(n>0?"Etiquetas guardadas.":"El proveedor del teléfono no permitió actualizar las etiquetas.");}catch(Exception e){aviso("No pude guardar las etiquetas: "+textoError(e));}}).show();
    }

    private void reproducirArchivoEnApp(Uri uri,String mime){reproducirArchivoEnApp(uri,mime,this::volverAlMenuFunciones);}
    private void reproducirArchivoEnApp(Uri uri,String mime,Runnable back){
        Button button = botonUltimoToque();
        if (button == null) {
            final Uri source = uri;
            final String type = mime;
            button = boton("Reproducir aquí", () -> reproducirArchivoEnApp(source, type, back));
        }
        reproducirArchivoInline(uri, mime, button);
    }

    private void reproducirArchivoInline(Uri uri, String mime, Button button) {
        if (reproductorArchivo != null && reproductorBoton == button && uri.equals(reproductorUri)
                && reproductorPreparado) {
            if (reproductorArchivo.isPlaying()) {
                reproductorArchivo.pause();
                button.setText(reproductorTextoBase == null ? "Reproducir aquí" : reproductorTextoBase);
                if (reproductorEstado != null) reproductorEstado.setText("Reproducción en pausa.");
            } else {
                if (reproductorTermino) { reproductorArchivo.seekTo(0); reproductorTermino = false; }
                reproductorArchivo.start(); button.setText("Pausar");
                if (reproductorEstado != null) reproductorEstado.setText("Reproduciendo aquí, dentro de Estudio Pro Company.");
            }
            return;
        }
        if (reproductorArchivo != null || pista != null || videoVista != null) detenerVista();
        final MediaPlayer mp = new MediaPlayer();
        final Button play = button;
        final boolean[] seeking = {false};
        TextView status = new TextView(this);
        status.setText("Preparando el audio dentro de Estudio Pro Company…");
        status.setTextSize(16); status.setPadding(dp(8), dp(6), dp(8), dp(4));
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        SeekBar seek = new SeekBar(this);
        seek.setMax(1000); seek.setContentDescription("Posición del audio que se reproduce en esta pantalla");
        int index = contenido.indexOfChild(button);
        if (index < 0) index = contenido.getChildCount() - 1;
        contenido.addView(status, Math.min(index + 1, contenido.getChildCount()), new LinearLayout.LayoutParams(-1, -2));
        contenido.addView(seek, Math.min(index + 2, contenido.getChildCount()), new LinearLayout.LayoutParams(-1, -2));
        reproductorArchivo = mp; reproductorUri = uri; reproductorBoton = button;
        reproductorTextoBase = button.getText().toString(); reproductorEstado = status; reproductorBarra = seek;
        reproductorPreparado = false; reproductorTermino = false; reproductorBuscando = false;
        button.setEnabled(false); button.setText("Preparando audio…");
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int value, boolean fromUser) {
                if (fromUser && reproductorArchivo == mp && reproductorPreparado && seeking[0]) {
                    mp.seekTo((int) (mp.getDuration() * (long) value / 1000L));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar s) { seeking[0] = true; reproductorBuscando = true; }
            @Override public void onStopTrackingTouch(SeekBar s) { seeking[0] = false; reproductorBuscando = false; }
        });
        tareaReproductor = new Runnable() {
            @Override public void run() {
                if (reproductorArchivo != mp || !reproductorPreparado) return;
                int duration = mp.getDuration();
                if (!reproductorBuscando && duration > 0) seek.setProgress((int) (mp.getCurrentPosition() * 1000L / duration));
                handlerReproductor.postDelayed(this, 400);
            }
        };
        try {
            mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            mp.setDataSource(this, uri);
            mp.setOnPreparedListener(player -> {
                if (reproductorArchivo != mp) return;
                reproductorPreparado = true; button.setEnabled(true); seek.setMax(1000);
                status.setText("Reproduciendo aquí, dentro de Estudio Pro Company.");
                button.setText("Pausar"); mp.start(); handlerReproductor.post(tareaReproductor);
            });
            mp.setOnCompletionListener(player -> {
                if (reproductorArchivo != mp) return;
                reproductorTermino = true; button.setText(reproductorTextoBase == null ? "Reproducir aquí" : reproductorTextoBase);
                status.setText("Terminó la reproducción. Toca Reproducir para volver a escuchar.");
                seek.setProgress(1000);
            });
            mp.setOnErrorListener((player, what, extra) -> {
                if (reproductorArchivo == mp) {
                    status.setText("No pude reproducir este formato dentro de la app. Prueba con WAV o M4A.");
                    button.setEnabled(true); button.setText(reproductorTextoBase == null ? "Reproducir aquí" : reproductorTextoBase);
                }
                return true;
            });
            mp.prepareAsync();
        } catch (Exception e) {
            status.setText("No pude abrir este audio dentro de la app. " + textoError(e));
            button.setEnabled(true); button.setText(reproductorTextoBase == null ? "Reproducir aquí" : reproductorTextoBase);
        }
    }

    private void abrirArchivo(Uri u, String mime) {
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(u, mime);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            aviso("No encontré una aplicación para reproducirlo. Puedes abrirlo desde tu reproductor.");
        }
    }

    private void compartir(Uri u, String mime) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType(mime);
        i.putExtra(Intent.EXTRA_STREAM, u);
        i.setClipData(ClipData.newRawUri("", u));
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(i, "Compartir"));
        } catch (ActivityNotFoundException e) {
            aviso("No encontré una aplicación para compartirlo.");
        }
    }

    // =====================================================================
    // MEZCLAR AUDIO CON MÚSICA DE FONDO
    // =====================================================================

    private Audio.Ajustes ajustesMezcla() {
        Audio.Ajustes a = new Audio.Ajustes();
        a.volVoz = mzVolVoz;
        a.volMus = mzVolMus;
        a.repetir = mzRepetir;
        a.desvanecer = mzDesvanecer;
        a.introSeg = mzIntro;
        a.outroSeg = mzOutro;
        a.duck = mzDuck;
        a.duckNivel = mzDuckNivel;
        a.duckSens = mzDuckSens;
        a.automatizacionVoz=new ArrayList<>(mzPuntosVoz);a.automatizacionMusica=new ArrayList<>(mzPuntosMusica);
        return a;
    }

    private boolean mzListo() {
        return mzVozPcm != null && mzMusPcm != null;
    }

    private void reiniciarMezcla() {
        mzVozPcm = null;
        mzMusPcm = null;
        mzVozNombre = null;
        mzMusNombre = null;
        mzVolVoz = 100;
        mzVolMus = 20;
        mzIntro = 0;
        mzOutro = 0;
        mzRepetir = true;
        mzDesvanecer = true;
        mzDuck = false;
        mzDuckNivel = 30;
        mzDuckSens = 3;
        limpiarCache();
    }

    private String estadoVolumenes() {
        String t = "Voz al " + mzVolVoz + " por ciento. Música al " + mzVolMus + " por ciento.";
        if (mzDuck) {
            t += " La música baja sola al " + mzDuckNivel + " por ciento de su volumen cuando se oye "
                    + "la voz.";
        }
        return t;
    }

    // ----- Bloques que usan los pasos guiados y el modo manual -----

    private void mzBloqueAudio(final boolean esVoz, final Runnable refrescar) {
        boolean hay = esVoz ? mzVozPcm != null : mzMusPcm != null;
        if (hay) {
            texto((esVoz ? "Audio principal: " : "Música: ")
                    + (esVoz ? mzVozNombre : mzMusNombre) + ". "
                    + (esVoz ? "Dura " + duracion(mzVozMarcos) + "."
                    : textoFragmento(mzFrag, mzMusMarcos)));
        } else {
            texto(esVoz ? "Todavía no elegiste el audio principal." : "Todavía no elegiste la música.");
        }
        String etiqueta = esVoz
                ? (hay ? "Cambiar el audio principal" : "Elegir el audio principal")
                : (hay ? "Cambiar la música" : "Elegir la música");
        boton(etiqueta, () -> mzElegir(esVoz, refrescar));
        if (!esVoz) mzBloqueFragmento(refrescar);
    }

    private void mzElegir(final boolean esVoz, final Runnable refrescar) {
        elegirArchivo(esVoz ? PEDIDO_VOZ : PEDIDO_MUSICA, "audio/*", false, uris ->
                mzCargar(esVoz, uris.get(0), nombreDe(uris.get(0)), refrescar, refrescar));
    }

    /** Lee un audio y lo deja como audio principal (esVoz) o como música de la mezcla. */
    private void mzCargar(final boolean esVoz, final Uri u, final String nombre,
            final Runnable alTerminar, final Runnable atras) {
        final File pcm = cache(esVoz ? "mezcla_voz.pcm" : "mezcla_musica.pcm");
        prepararAudio(u, nombre, pcm, marcos -> {
            if (esVoz) {
                mzVozNombre = nombre;
                mzVozPcm = pcm;
                mzVozMarcos = marcos;
            } else {
                mzMusNombre = nombre;
                mzMusPcm = pcm;
                mzMusMarcos = marcos;
                mzFrag.nuevo(pcm, marcos);
            }
            alTerminar.run();
        }, atras);
    }

    private void mzBloqueVolumenes(Runnable alCambiar) {
        ajustador("Volumen de la voz", () -> mzVolVoz, " por ciento",
                "Bajar el volumen de la voz", "Subir el volumen de la voz",
                () -> mzVolVoz = Math.max(10, mzVolVoz - 10),
                () -> mzVolVoz = Math.min(150, mzVolVoz + 10), alCambiar);
        ajustador("Volumen de la música", () -> mzVolMus, " por ciento",
                "Bajar el volumen de la música", "Subir el volumen de la música",
                () -> mzVolMus = Math.max(0, mzVolMus - 5),
                () -> mzVolMus = Math.min(100, mzVolMus + 5), alCambiar);
        boton("Automatizar volumen de la voz por tiempo",()->mzEditarAutomatizacion(true,alCambiar==null?this::mzManual:this::mzPasoVolumenes));
        boton("Automatizar volumen de la música por tiempo",()->mzEditarAutomatizacion(false,alCambiar==null?this::mzManual:this::mzPasoVolumenes));
    }


    /**
     * La música baja sola cuando se oye la voz y sube cuando la voz hace una pausa, como el Auto
     * Duck de Audacity. Sugerencia de Rubicel Ruiz.
     */
    private void mzEditarAutomatizacion(boolean voz,Runnable volver){ArrayList<Audio.PuntoVolumen> points=voz?mzPuntosVoz:mzPuntosMusica;String track=voz?"voz principal":"música de fondo";nuevaPantalla("Automatización del volumen",volver);texto("Agrega puntos de tiempo y volumen. El nivel cambia gradualmente entre puntos; antes del primero conserva el nivel base elegido. Tiempo desde el inicio de la mezcla. La vista previa y la exportación usan los mismos puntos.");for(int i=0;i<points.size();i++){Audio.PuntoVolumen p=points.get(i);final int idx=i;boton("En "+duracion(p.marco)+", volumen de "+p.porcentaje+" por ciento",()->new AlertDialog.Builder(this).setTitle("Punto de volumen").setItems(new String[]{"Eliminar punto"},(d,w)->{points.remove(idx);mzEditarAutomatizacion(voz,volver);}).setNegativeButton("Volver",null).show());}EditText time=campoNombre("Momento (minutos:segundos)","0:00");EditText level=campoNombre("Volumen, de 0 a 150 %",voz?"100":"30");boton("Agregar punto de volumen",()->{double sec=leerTiempo(time.getText().toString());int pct;try{pct=Integer.parseInt(level.getText().toString().trim());}catch(Exception e){aviso("Escribe un volumen entre 0 y 150.");return;}if(sec<0||sec>7200||pct<0||pct>150){aviso("Revisa el tiempo y el volumen de 0 a 150 %.");return;}points.add(new Audio.PuntoVolumen(Math.round(sec*Audio.HZ),pct));points.sort((a,b)->Long.compare(a.marco,b.marco));mzEditarAutomatizacion(voz,volver);});boton("Borrar todos los puntos de este control",()->{points.clear();mzEditarAutomatizacion(voz,volver);});boton("Volver a volúmenes",volver);}

    private void mzBloqueDuck(final Runnable refrescar) {
        texto("Bajada automática de la música: la música baja sola cuando se oye la voz y sube "
                + "cuando la voz se detiene. Así puedes dejar la música más fuerte en las pausas y "
                + "tu voz siempre se entiende. Empieza a bajar un instante antes de que entre la "
                + "voz. Es opcional.");
        casilla("Bajar la música automáticamente cuando se oye la voz", mzDuck, m -> {
            mzDuck = m;
            if (refrescar != null) refrescar.run();
        });
        if (mzDuck) {
            ajustador("Música mientras se oye la voz", () -> mzDuckNivel, " por ciento de su volumen",
                    "Que la música baje más", "Que la música baje menos",
                    () -> mzDuckNivel = Math.max(5, mzDuckNivel - 5),
                    () -> mzDuckNivel = Math.min(80, mzDuckNivel + 5), null);
            ajustador("Sensibilidad a la voz", () -> mzDuckSens, " de 5",
                    "Menos sensible: solo reacciona a la voz fuerte",
                    "Más sensible: reacciona también a la voz muy baja",
                    () -> mzDuckSens = Math.max(1, mzDuckSens - 1),
                    () -> mzDuckSens = Math.min(5, mzDuckSens + 1), null);
            texto("Consejo: con la bajada automática, sube el volumen de la música de arriba, por "
                    + "ejemplo al 40 por ciento, para que se oiga bien en las pausas de la voz.");
        }
    }

    private void mzBloqueDuracion() {
        String d = "Tu audio dura " + duracion(mzVozMarcos) + ". La música dura "
                + duracion(mzMusMarcos) + ".";
        if (mzMusMarcos < mzVozMarcos) {
            d += " La música es más corta que tu audio.";
        } else if (mzMusMarcos > mzVozMarcos) {
            d += " La música es más larga y se cortará donde termine tu audio.";
        }
        texto(d);
        casilla("Repetir la música si es más corta que el audio", mzRepetir,
                m -> mzRepetir = m);
        casilla("Desvanecer la música al empezar y al terminar", mzDesvanecer,
                m -> mzDesvanecer = m);
        ajustador("Música sola al inicio", () -> mzIntro, " segundos",
                "Menos segundos de música al inicio", "Más segundos de música al inicio",
                () -> mzIntro = Math.max(0, mzIntro - 1),
                () -> mzIntro = Math.min(30, mzIntro + 1), null);
        ajustador("Música sola al final", () -> mzOutro, " segundos",
                "Menos segundos de música al final", "Más segundos de música al final",
                () -> mzOutro = Math.max(0, mzOutro - 1),
                () -> mzOutro = Math.min(30, mzOutro + 1), null);
    }

    /** Botón de vista previa. Con preguntas, el asistente pregunta cómo se oyó y ajusta. */
    private void mzBloqueVista(boolean conPreguntas) {
        final TextView estado = texto(estadoVolumenes());
        estado.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        boton("Escuchar la vista previa", () -> mzReproducir(estado, ""));
        if (conPreguntas) {
            encabezado("Según lo que escuchas");
            boton("La música se oye muy fuerte", () -> {
                mzVolMus = Math.max(0, mzVolMus - 5);
                mzReproducir(estado, "Bajé la música.");
            });
            boton("La música casi no se oye", () -> {
                mzVolMus = Math.min(100, mzVolMus + 5);
                mzReproducir(estado, "Subí la música.");
            });
            boton("No entiendo bien la voz", () -> {
                if (mzDuck) {
                    mzDuckNivel = Math.max(5, mzDuckNivel - 10);
                    mzReproducir(estado, "Hice que la música baje más cuando se oye la voz.");
                } else {
                    mzVolMus = Math.max(0, mzVolMus - 10);
                    mzVolVoz = Math.min(150, mzVolVoz + 10);
                    mzReproducir(estado, "Bajé la música y subí la voz.");
                }
            });
            if (mzDuck) {
                boton("La música no baja cuando hablo", () -> {
                    mzDuckSens = Math.min(5, mzDuckSens + 1);
                    mzReproducir(estado, "Hice más sensible la bajada automática.");
                });
                boton("La música baja con ruidos que no son voz", () -> {
                    mzDuckSens = Math.max(1, mzDuckSens - 1);
                    mzReproducir(estado, "Hice menos sensible la bajada automática.");
                });
            }
        }
    }

    private void mzReproducir(final TextView estado, final String antes) {
        detenerVista();
        if (tts != null) tts.stop();
        final int id = pantallaId;
        final Audio.Ajustes a = ajustesMezcla();
        final File voz = mzVozPcm;
        final File mus = mzMusPcm;
        final String prefijo = antes.isEmpty() ? "" : antes + " ";
        estado.setText(prefijo + estadoVolumenes() + " Preparando la vista previa.");
        new Thread(() -> {
            short[] datos = null;
            String error = null;
            try {
                datos = Audio.vistaPrevia(voz, mus, a);
            } catch (Throwable e) {
                error = textoError(e);
            }
            final short[] d = datos;
            final String falla = error;
            runOnUiThread(() -> {
                if (id != pantallaId) return;
                if (falla != null) {
                    estado.setText(falla);
                    return;
                }
                estado.setText(prefijo + estadoVolumenes() + " Escuchando la vista previa.");
                reproducir(d, () -> {
                    if (id != pantallaId) return;
                    estado.setText(estadoVolumenes() + " Terminó la vista previa.");
                    guia("Terminó la vista previa. Dime cómo se oyó.");
                });
            });
        }).start();
    }

    private void mzBloqueExportar(final Runnable volverAqui) {
        texto("La mezcla final durará " + textoDuracion(Audio.totalMezcla(mzVozPcm, ajustesMezcla())
                / Audio.HZ) + ".");
        final EditText nombre = campoNombre("Nombre del archivo", mzNombreSalida);
        ciclo("Formato", new String[] {"M4A, recomendado: pesa poco y suena bien",
                "WAV, sin compresión: pesa mucho"}, () -> mzFormato, v -> mzFormato = v);
        boton("Exportar la mezcla", () -> {
            mzNombreSalida = nombre.getText().toString();
            mzExportar(volverAqui);
        });
    }

    private void mzExportar(final Runnable volverAqui) {
        final Audio.Ajustes a = ajustesMezcla();
        final boolean wav = mzFormato == 1;
        final String nombre = nombreArchivo(mzNombreSalida, "Mezcla de audio") + (wav ? ".wav" : ".m4a");
        final String mime = wav ? "audio/x-wav" : "audio/mp4";
        final File tmp = cache(wav ? "mezcla_salida.wav" : "mezcla_salida.m4a");
        final File voz = mzVozPcm;
        final File mus = mzMusPcm;
        final Uri[] resultado = new Uri[1];
        trabajar("Exportando la mezcla",
                "Estoy mezclando y guardando tu audio. Puede tardar un poco si es largo. "
                        + "Mantén la aplicación abierta.",
                (p, c) -> {
                    try {
                        tmp.delete();
                        Audio.exportarMezcla(voz, mus, a, wav, tmp, p, c);
                        resultado[0] = Audio.guardar(this, tmp, nombre, mime, false);
                    } finally {
                        tmp.delete();
                    }
                },
                () -> mzResultado(resultado[0], nombre, mime), volverAqui);
    }

    private void mzResultado(final Uri uri, String nombre, final String mime) {
        final String guardado = Audio.nombreGuardado(this, uri, nombre);
        ultimaMezclaUri = uri;
        ultimaMezclaNombre = guardado;
        nuevaPantalla("Mezcla guardada", this::volverAlMenuFunciones);
        String t = "Tu mezcla se guardó en la carpeta Música, dentro de la carpeta "
                + Audio.CARPETA + ", con el nombre " + guardado + ".";
        texto(t);
        guia("Listo. " + t);
        boton("Reproducir la mezcla", () -> abrirArchivo(uri, mime));
        boton("Compartir la mezcla", () -> compartir(uri, mime));
        boton("Crear un video con esta mezcla", () -> vdUsarAudioExistente(uri, guardado));
        boton("Hacer otra mezcla", () -> {
            reiniciarMezcla();
            empezar(this::mzInicio, this::mzManual);
        });
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    // ----- Pasos guiados -----

    private void mzInicio() {
        nuevaPantalla("Mezclar audio con música de fondo", this::volverAlMenuFunciones);
        String t = "Vamos a mezclar tu audio con una música de fondo. Te guiaré paso a paso: primero "
                + "tu audio, luego la música, después los volúmenes y la bajada automática de la "
                + "música, una vista previa para que escuches cómo queda, qué hacer si duran distinto, y por último exportar.";
        texto(t);
        guia(t);
        boton("Comenzar", this::mzPasoVoz);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void mzPasoVoz() {
        nuevaPantalla("Paso 1: tu audio principal", this::mzInicio);
        String t = "Elige el archivo de audio con tu voz o tu contenido. Puede ser MP3, M4A, WAV u "
                + "otros formatos.";
        texto(t);
        guia(t);
        mzBloqueAudio(true, this::mzPasoVoz);
        if (mzVozPcm != null) boton("Siguiente: elegir la música", this::mzPasoMusica);
        boton("Atrás", this::mzInicio);
    }

    private void mzPasoMusica() {
        nuevaPantalla("Paso 2: la música de fondo", this::mzPasoVoz);
        String t = "Ahora elige la música de fondo. Funciona mejor una música instrumental, sin voz, "
                + "para que no compita con la tuya.";
        texto(t);
        guia(t);
        mzBloqueAudio(false, this::mzPasoMusica);
        if (mzMusPcm != null) boton("Siguiente: ajustar los volúmenes", this::mzPasoVolumenes);
        boton("Atrás", this::mzPasoVoz);
    }

    private void mzPasoVolumenes() {
        nuevaPantalla("Paso 3: los volúmenes", this::mzPasoMusica);
        String t = "Ajusta cuánto suena cada audio. Lo normal es la voz al 100 por ciento y la música "
                + "entre 10 y 25 por ciento, para que no tape tu voz. Si quieres, activa la bajada "
                + "automática: la música baja sola cuando hablas y sube en las pausas. Lo podrás "
                + "comprobar en la vista previa.";
        texto(t);
        guia(t);
        mzBloqueVolumenes(null);
        mzBloqueDuck(this::mzPasoVolumenes);
        boton("Siguiente: escuchar la vista previa", this::mzPasoVista);
        boton("Atrás", this::mzPasoMusica);
    }

    private void mzPasoVista() {
        nuevaPantalla("Paso 4: vista previa", this::mzPasoVolumenes);
        String t = "Escucharás un fragmento de unos 20 segundos de la mezcla. Después dime cómo se "
                + "oyó y lo ajusto. Puedes repetirlo las veces que quieras.";
        texto(t);
        guia(t);
        mzBloqueVista(true);
        boton("Se oye bien, continuar", this::mzPasoDuracion);
        boton("Atrás", this::mzPasoVolumenes);
    }

    private void mzPasoDuracion() {
        nuevaPantalla("Paso 5: si duran distinto", this::mzPasoVista);
        String t = "Aquí decides qué pasa cuando el audio y la música no duran lo mismo.";
        texto(t);
        guia(t);
        mzBloqueDuracion();
        boton("Siguiente: exportar", this::mzPasoExportar);
        boton("Atrás", this::mzPasoVista);
    }

    private void mzPasoExportar() {
        nuevaPantalla("Paso 6: exportar", this::mzPasoDuracion);
        String t = "Último paso. Elige el nombre y el formato, y exporta tu mezcla.";
        texto(t);
        guia(t);
        mzBloqueExportar(this::mzPasoExportar);
        boton("Atrás", this::mzPasoDuracion);
    }

    // ----- Modo manual -----

    private void mzManual() {
        nuevaPantalla("Mezclar audio, modo manual", this::volverAlMenuFunciones);
        texto("En modo manual tienes todas las opciones en esta pantalla, sin pasos guiados.");
        encabezado("Audio principal");
        mzBloqueAudio(true, this::mzManual);
        encabezado("Música de fondo");
        mzBloqueAudio(false, this::mzManual);
        if (!mzListo()) {
            texto("Cuando elijas el audio y la música, aparecerán los demás ajustes.");
            boton("Volver al menú", this::volverAlMenuFunciones);
            return;
        }
        encabezado("Volúmenes");
        mzBloqueVolumenes(null);
        encabezado("Bajada automática de la música");
        mzBloqueDuck(this::mzManual);
        encabezado("Duración");
        mzBloqueDuracion();
        encabezado("Vista previa");
        mzBloqueVista(false);
        encabezado("Exportar");
        mzBloqueExportar(this::mzManual);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    // =====================================================================
    // CREAR VIDEO CON AUDIO E IMÁGENES
    // =====================================================================

    private double vdTotalSeg() {
        return vdAudioMarcos / (double) Audio.HZ;
    }

    /** Segundos de la imagen i: los que puso la persona, o su parte igual del audio. */
    private int vdSegDe(int i) {
        Video.Imagen im = vdImagenes.get(i);
        if (im.seg > 0) return im.seg;
        return (int) Math.max(1, Math.round(vdTotalSeg() / Math.max(1, vdImagenes.size())));
    }

    private double[] vdDuraciones() {
        int n = vdImagenes.size();
        double[] d = new double[n];
        for (int i = 0; i < n; i++) {
            d[i] = vdPersonal ? vdSegDe(i) : vdTotalSeg() / n;
        }
        return d;
    }

    private String vdResumenDuracion() {
        int n = vdImagenes.size();
        if (n == 0) return "Aún no hay imágenes.";
        double total = vdTotalSeg();
        if (!vdPersonal) {
            double c = total / n;
            String c1 = c >= 10 ? String.valueOf(Math.round(c))
                    : String.format(java.util.Locale.forLanguageTag("es"), "%.1f", c);
            return "Las " + n + " imágenes se reparten en partes iguales: cada una dura unos " + c1
                    + " segundos.";
        }
        long suma = 0;
        for (int i = 0; i < n; i++) suma += vdSegDe(i);
        String s = "Las duraciones suman " + textoDuracion(suma) + " y el audio dura "
                + textoDuracion(Math.round(total)) + ".";
        if (suma < total) s += " La última imagen se alargará hasta el final del audio.";
        else if (suma > total) s += " El video se cortará cuando termine el audio.";
        return s;
    }

    private void vdUsarAudioExistente(final Uri u, final String nombre) {
        vdAudioUri = u;
        vdAudioPcm = null;
        final File pcm = cache("video_audio.pcm");
        prepararAudio(u, nombre, pcm, marcos -> {
            vdFijarAudio(nombre, pcm, marcos);
            empezar(this::vdInicio, this::vdManual);
        }, this::volverAlMenuFunciones);
    }

    // ----- Bloques -----

    private void vdBloqueAudio(final Runnable refrescar) {
        boolean hay = vdAudioPcm != null;
        if (hay) {
            texto("Audio: " + vdAudioNombre + ". " + textoFragmento(vdFrag, vdAudioMarcos));
        } else {
            texto("Todavía no elegiste el audio.");
        }
        boton(hay ? "Cambiar el audio" : "Elegir el audio", () ->
                elegirArchivo(PEDIDO_AUDIO_VIDEO, "audio/*", false, uris -> {
                    final Uri u = uris.get(0);
                    final String nombre = nombreDe(u);
                    final File pcm = cache("video_audio.pcm");
                    vdAudioUri = u;
                    vdAudioPcm = null;
                    prepararAudio(u, nombre, pcm, marcos -> {
                        vdFijarAudio(nombre, pcm, marcos);
                        refrescar.run();
                    }, refrescar);
                }));
        if (ultimaMezclaUri != null) {
            final Uri u = ultimaMezclaUri;
            final String nombre = ultimaMezclaNombre;
            boton("Usar la última mezcla: " + nombre, () -> {
                vdAudioUri = u;
                vdAudioPcm = null;
                final File pcm = cache("video_audio.pcm");
                prepararAudio(u, nombre, pcm, marcos -> {
                    vdFijarAudio(nombre, pcm, marcos);
                    refrescar.run();
                }, refrescar);
            });
        }
        vdBloqueFragmento(refrescar);
    }

    private void vdBloqueImagenes(final Runnable refrescar) {
        int n = vdImagenes.size();
        texto(n == 0 ? "Todavía no elegiste imágenes."
                : "Tienes " + n + (n == 1 ? " imagen." : " imágenes.")
                + " Toca una imagen para moverla, quitarla, describirla, ponerle texto o cambiar su duración y su zoom.");
        boton(n == 0 ? "Elegir imágenes" : "Agregar más imágenes", () ->
                elegirOrigenImagenes(uris -> vdAgregar(uris, refrescar)));
        vdListaImagenes(refrescar);
        if (n > 0) {
            encabezado("Descripción de las imágenes");
            final List<Integer> pendientes = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                String d = vdImagenes.get(i).descripcion;
                if (d == null || d.isEmpty()) pendientes.add(i);
            }
            int sin = pendientes.size();
            texto("Gemini puede describirte cada imagen para que sepas qué fotos agregaste. "
                    + (sin == 0 ? "Todas tienen descripción."
                    : sin + (sin == 1 ? " imagen todavía no tiene descripción."
                    : " imágenes todavía no tienen descripción.")));
            ciclo("Nivel de detalle", new String[] {"Breve, una o dos frases", "Detallada"},
                    () -> prefs.getInt("desc_detalle", 0),
                    v -> prefs.edit().putInt("desc_detalle", v).apply());
            ciclo("Idioma de la descripción", Gemini.NOMBRES_IDIOMA_DESCRIPCION,
                    () -> prefs.getInt("desc_idioma", 0),
                    v -> prefs.edit().putInt("desc_idioma", v).apply());
            if (sin > 0) {
                boton(sin == 1 ? "Describir la imagen sin descripción"
                        : "Describir las " + sin + " imágenes sin descripción",
                        () -> vdDescribir(pendientes, refrescar, refrescar));
            }
        }
    }

    private void vdListaImagenes(final Runnable refrescar) {
        int n = vdImagenes.size();
        for (int i = 0; i < n; i++) {
            final int idx = i;
            Video.Imagen im = vdImagenes.get(i);
            String t = "Imagen " + (i + 1) + " de " + n + ": " + im.nombre + ".";
            if (vdPersonal) {
                int s = vdSegDe(i);
                t += " Dura " + s + (s == 1 ? " segundo." : " segundos.");
            }
            if (im.zoom == 1) t += " Zoom: acercar.";
            else if (im.zoom == 2) t += " Zoom: alejar.";
            if (im.descripcion != null && !im.descripcion.isEmpty()) t += " Tiene descripción.";
            if (im.rotulo != null && !im.rotulo.trim().isEmpty()) t += " Tiene texto.";
            String av = im.aviso();
            if (!av.isEmpty()) t += " Aviso: " + av;
            boton(t, () -> vdOpcionesImagen(idx, refrescar));
        }
    }

    // ----- Descripción de imágenes con Gemini -----

    private void vdDescribir(final List<Integer> indices, final Runnable alTerminar,
            final Runnable atras) {
        final List<Video.Imagen> lista = new ArrayList<>();
        for (int i : indices) lista.add(vdImagenes.get(i));
        final Runnable seguir = () -> conClave(
                () -> vdDescribirYa(lista, alTerminar, atras), atras);
        if (prefs.getBoolean("aviso_img_ok", false)) {
            seguir.run();
            return;
        }
        nuevaPantalla("Antes de describir las imágenes", atras);
        String t = "Para describirlas, la aplicación envía cada imagen a Gemini, de Google, con tu "
                + "clave. Cada imagen usa una solicitud del cupo de tu clave. Con el nivel gratuito, "
                + "Google puede usar lo que envías para mejorar sus productos, así que no envíes "
                + "imágenes privadas o confidenciales. La descripción puede tener errores: "
                + "revísala antes de confiar en ella.";
        texto(t);
        guia(t);
        final boolean[] no = {false};
        casilla("No volver a mostrar este aviso", false, m -> no[0] = m);
        boton("Entendido, describir", () -> {
            if (no[0]) prefs.edit().putBoolean("aviso_img_ok", true).apply();
            seguir.run();
        });
        boton("Cancelar", atras);
    }

    private void vdDescribirYa(final List<Video.Imagen> lista, final Runnable alTerminar,
            final Runnable atras) {
        final String clave = claveGemini();
        final int detalle = prefs.getInt("desc_detalle", 0);
        final int idioma = prefs.getInt("desc_idioma", 0);
        final int total = lista.size();
        trabajar("Describiendo las imágenes",
                "Estoy enviando " + (total == 1 ? "la imagen" : "las " + total + " imágenes")
                        + " a Gemini, una por una. Mantén la aplicación abierta.",
                (p, c) -> {
                    String[] modelos = Gemini.orden(clave, true);
                    int k = 0;
                    for (Video.Imagen im : lista) {
                        if (c.si()) throw new Audio.Cancelacion();
                        im.descripcion = Gemini.describirImagen(this, im.uri, clave, modelos,
                                detalle, idioma, c);
                        k++;
                        p.porcentaje(k * 100 / total);
                    }
                },
                () -> {
                    alTerminar.run();
                    guia(total == 1 ? "Listo, la imagen ya tiene descripción."
                            : "Listo, las " + total + " imágenes ya tienen descripción.");
                },
                atras);
    }

    private void vdAgregar(List<Uri> uris, final Runnable refrescar) {
        final List<Video.Imagen> nuevas = new ArrayList<>();
        for (Uri u : uris) {
            Video.Imagen im = new Video.Imagen();
            im.uri = u;
            im.nombre = nombreDe(u);
            nuevas.add(im);
        }
        trabajar("Revisando las imágenes",
                "Estoy comprobando el tamaño y el enfoque de cada imagen. Mantén la aplicación "
                        + "abierta.",
                (p, c) -> {
                    int k = 0;
                    for (Video.Imagen im : nuevas) {
                        if (c.si()) throw new Audio.Cancelacion();
                        Video.analizar(this, im);
                        k++;
                        p.porcentaje(k * 100 / nuevas.size());
                    }
                },
                () -> {
                    vdImagenes.addAll(nuevas);
                    refrescar.run();
                    int conAviso = 0;
                    for (Video.Imagen im : nuevas) {
                        if (!im.aviso().isEmpty()) conAviso++;
                    }
                    String m = "Agregué " + nuevas.size() + (nuevas.size() == 1 ? " imagen." : " imágenes.");
                    if (conAviso > 0) {
                        m += " " + conAviso + (conAviso == 1 ? " tiene un aviso" : " tienen avisos")
                                + " de calidad, revísalos en la lista.";
                    }
                    guia(m);
                },
                refrescar);
    }

    private void vdOpcionesImagen(final int idx, final Runnable regreso) {
        final Video.Imagen im = vdImagenes.get(idx);
        nuevaPantalla("Imagen " + (idx + 1) + " de " + vdImagenes.size(), regreso);
        texto("Archivo: " + im.nombre + ".");
        if (im.ancho > 0) texto("Tamaño: " + im.ancho + " por " + im.alto + " píxeles.");
        String av = im.aviso();
        if (!av.isEmpty()) {
            texto("Aviso: " + av + " Para que el video se vea nítido y las plataformas lo "
                    + "recomienden, usa imágenes enfocadas y grandes.");
        }
        encabezado("Descripción");
        final List<Integer> esta = new ArrayList<>();
        esta.add(idx);
        final Runnable aqui = () -> vdOpcionesImagen(idx, regreso);
        if (im.descripcion != null && !im.descripcion.isEmpty()) {
            texto(im.descripcion);
            boton("Describir otra vez", () -> vdDescribir(esta, aqui, aqui));
        } else {
            boton("Describir esta imagen con Gemini", () -> vdDescribir(esta, aqui, aqui));
        }
        encabezado("Texto sobre la imagen");
        texto("Escribe un título, una dedicatoria o cualquier texto corto. Se muestra sobre esta imagen "
                + "mientras dura. Si es largo, el tamaño se reduce solo para que quepa. En videos "
                + "verticales se separa de los bordes para que las plataformas no lo tapen. Déjalo "
                + "vacío si no quieres texto.");
        campoMultilinea("Texto de esta imagen", im.rotulo, 300, s -> im.rotulo = s);
        ciclo("Posición del texto", Video.NOMBRES_ROTULO_POS, () -> im.rotuloPos,
                v -> im.rotuloPos = v);
        ciclo("Tamaño del texto", Video.NOMBRES_ROTULO_TAM, () -> im.rotuloTam,
                v -> im.rotuloTam = v);
        texto("Elige la fuente y los colores del texto. Te aviso si el texto y la franja se parecen "
                + "demasiado y costaría leerlo. El aspecto exacto de las fuentes puede variar un poco "
                + "según tu teléfono.");
        final TextView[] legible = new TextView[1];
        final Runnable revisar = () -> {
            if (legible[0] == null) return;
            String a = Video.avisoLegibilidad(im);
            if (!legible[0].getText().toString().equals(a)) legible[0].setText(a);
        };
        ciclo("Fuente del texto", Video.NOMBRES_FUENTE, () -> im.rotuloFuente,
                v -> im.rotuloFuente = v);
        texto("La animación del texto empieza justo cuando empieza esta imagen. Con animación, el "
                + "video se crea con más cuadros y tarda algo más. Si la imagen dura muy poco, la "
                + "animación se acorta sola.");
        ciclo("Animación del texto", Video.NOMBRES_ANIM_TEXTO, () -> im.rotuloAnim,
                v -> im.rotuloAnim = v);
        ciclo("Color del texto", Video.NOMBRES_COLOR_TEXTO, () -> im.rotuloColor, v -> {
            im.rotuloColor = v;
            revisar.run();
        });
        casilla("Franja de color detrás del texto, para que se lea mejor", im.rotuloFondo, mk -> {
            im.rotuloFondo = mk;
            revisar.run();
        });
        ciclo("Color de la franja", Video.NOMBRES_COLOR_FONDO, () -> im.rotuloFondoColor, v -> {
            im.rotuloFondoColor = v;
            revisar.run();
        });
        legible[0] = texto(Video.avisoLegibilidad(im));
        legible[0].setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        boton("Aplicar este estilo de texto a todas las imágenes", () -> {
            for (Video.Imagen otra : vdImagenes) {
                otra.rotuloPos = im.rotuloPos;
                otra.rotuloTam = im.rotuloTam;
                otra.rotuloFondo = im.rotuloFondo;
                otra.rotuloFuente = im.rotuloFuente;
                otra.rotuloColor = im.rotuloColor;
                otra.rotuloFondoColor = im.rotuloFondoColor;
                otra.rotuloAnim = im.rotuloAnim;
            }
            aviso("Listo. Todas las imágenes tienen el mismo estilo de texto. Cada una conserva su "
                    + "propio texto.");
        });
        encabezado("Zoom");
        ciclo("Zoom de esta imagen", Video.NOMBRES_ZOOM, () -> im.zoom, v -> im.zoom = v);
        if (vdPersonal) {
            encabezado("Duración");
            final TextView t = texto("Duración de esta imagen: " + vdSegDe(idx) + " segundos.");
            t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            final int[] pasos = {-10, -1, 1, 10};
            final String[] nombres = {"Menos 10 segundos", "Menos 1 segundo", "Más 1 segundo",
                "Más 10 segundos"};
            for (int k = 0; k < pasos.length; k++) {
                final int paso = pasos[k];
                boton(nombres[k], () -> {
                    im.seg = Math.max(1, Math.min(3600, vdSegDe(idx) + paso));
                    t.setText("Duración de esta imagen: " + im.seg + " segundos.");
                });
            }
        }
        encabezado("Orden");
        if (idx > 0) {
            boton("Mover esta imagen antes, a la posición " + idx, () -> {
                vdImagenes.remove(idx);
                vdImagenes.add(idx - 1, im);
                vdOpcionesImagen(idx - 1, regreso);
            });
        }
        if (idx < vdImagenes.size() - 1) {
            boton("Mover esta imagen después, a la posición " + (idx + 2), () -> {
                vdImagenes.remove(idx);
                vdImagenes.add(idx + 1, im);
                vdOpcionesImagen(idx + 1, regreso);
            });
        }
        boton("Quitar esta imagen", () -> {
            vdImagenes.remove(idx);
            regreso.run();
        });
        boton("Volver a la lista", regreso);
    }

    // ---------- Modo de procesamiento automático (versión 0.9) ----------

    private static final String[] MODOS_CORTOS = {"normal", "ligero", "muy ligero"};

    /** Mide la memoria: {total en MB, libre ahora en MB, memoria por aplicación en MB, poca (0 o 1)}. */
    private long[] memoriaTelefono() {
        long total = 0;
        long libre = 0;
        long app = 0;
        boolean poca = false;
        try {
            ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            total = mi.totalMem >> 20;
            libre = mi.availMem >> 20;
            app = am.getMemoryClass();
            poca = am.isLowRamDevice();
        } catch (Throwable ignorada) {
            // si no se puede medir, se usa el modo normal
        }
        return new long[] {total, libre, app, poca ? 1 : 0};
    }

    /**
     * El modo que conviene a este teléfono: 0 normal, 1 ligero, 2 muy ligero. Un teléfono de 3 GB
     * informa unos 2,7 a 3 GB, y uno de 4 GB unos 3,5 a 3,8, por eso los límites son 2,2 y 3,2.
     */
    private int modoRecomendado() {
        long[] m = memoriaTelefono();
        if (m[0] <= 0) return 0;
        double gb = m[0] / 1024.0;
        if (m[3] == 1 || gb < 2.2 || (m[2] > 0 && m[2] < 96)) return 2;
        if (gb < 3.2 || (m[2] > 0 && m[2] < 160)) return 1;
        return 0;
    }

    /** El modo con el que se crea el video: el elegido, o el recomendado si está en automático. */
    private int vdModo() {
        return vdLigeroAuto ? modoRecomendado() : vdLigero;
    }

    private String textoMemoria() {
        long[] m = memoriaTelefono();
        if (m[0] <= 0) {
            return "No pude medir la memoria de tu teléfono, así que el modo automático usará el "
                    + "modo normal.";
        }
        String gb = String.format(new Locale("es"), "%.1f", m[0] / 1024.0);
        return "Tu teléfono tiene unos " + gb + " gigabytes de memoria. Para él recomiendo el modo "
                + MODOS_CORTOS[modoRecomendado()] + ".";
    }

    private void vdBloqueFormato() {
        ciclo("Tamaño del video", Video.NOMBRES_FORMATO, () -> vdFormato, v -> vdFormato = v);
        ciclo("Encuadre de las imágenes", Video.NOMBRES_ENCUADRE, () -> vdEncuadre,
                v -> vdEncuadre = v);
        texto("Cuando eliges ‘Rellenar todo el cuadro’, puedes desplazar el recorte para decidir qué zona de la imagen se conserva. Usa valores de -100 a 100: horizontal negativo prioriza la izquierda, positivo la derecha; vertical negativo arriba y positivo abajo. Cero mantiene el centro. En fondo borroso o barras negras se ignora este ajuste.");
        EditText cropX = campoNombre("Recorte horizontal (-100 izquierda, 0 centro, 100 derecha)", Integer.toString(vdCropX));
        EditText cropY = campoNombre("Recorte vertical (-100 arriba, 0 centro, 100 abajo)", Integer.toString(vdCropY));
        cropX.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
        cropY.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
        boton("Aplicar posición del recorte", () -> {
            try {
                int x = Integer.parseInt(cropX.getText().toString().trim());
                int y = Integer.parseInt(cropY.getText().toString().trim());
                if (x < -100 || x > 100 || y < -100 || y > 100) throw new NumberFormatException();
                vdCropX = x; vdCropY = y;
                aviso("Posición del recorte aplicada.");
            } catch (Exception e) { aviso("Escribe dos números enteros entre -100 y 100."); }
        });
        texto("Si tu teléfono se pone lento, se calienta o la aplicación se cierra al crear el "
                + "video, usa un modo ligero: baja el tamaño del video y los cuadros por "
                + "segundo de los movimientos, así se crea más rápido y gasta menos memoria, a "
                + "cambio de menos calidad. El modo normal da la mejor calidad. En modo automático "
                + "la aplicación mide la memoria de tu teléfono y elige el modo por ti. Lo que "
                + "elijas se queda para los próximos videos.");
        texto(textoMemoria());
        final String[] modos = new String[Video.NOMBRES_LIGERO.length + 1];
        modos[0] = "Automático: en tu teléfono usará el modo " + MODOS_CORTOS[modoRecomendado()];
        System.arraycopy(Video.NOMBRES_LIGERO, 0, modos, 1, Video.NOMBRES_LIGERO.length);
        ciclo("Modo de procesamiento", modos, () -> vdLigeroAuto ? 0 : vdLigero + 1, v -> {
            vdLigeroAuto = v == 0;
            if (v > 0) vdLigero = v - 1;
            prefs.edit().putBoolean("vd_ligero_auto", vdLigeroAuto).putInt("vd_ligero", vdLigero)
                    .apply();
        });
    }

    private void vdBloqueDuracion(final Runnable refrescar) {
        ciclo("Duración de las imágenes", new String[] {"Reparto automático en partes iguales",
                "Personalizar la duración de cada imagen"}, () -> vdPersonal ? 1 : 0, v -> {
                    vdPersonal = v == 1;
                    refrescar.run();
                });
        texto(vdResumenDuracion());
        if (vdPersonal) {
            texto("Toca una imagen para cambiar su duración.");
            vdListaImagenes(refrescar);
            boton("Repartir otra vez en partes iguales", () -> {
                for (Video.Imagen im : vdImagenes) im.seg = 0;
                refrescar.run();
            });
        }
    }

    private void vdBloqueEfectos(final Runnable refrescar) {
        encabezado("Zoom");
        texto("El zoom acerca o aleja suavemente la imagen hacia el centro mientras dura. Se crea "
                + "con la mejor calidad posible, así que el video tarda bastante más en exportarse. "
                + "También puedes poner el zoom a una sola imagen: tócala en la lista de imágenes.");
        ciclo("Zoom en todas las imágenes", new String[] {"Sin zoom en ninguna",
                "Acercar en todas", "Alejar en todas", "Alternar: acercar, alejar, acercar..."},
                () -> vdZoomGlobal, v -> {
                    vdZoomGlobal = v;
                    for (int i = 0; i < vdImagenes.size(); i++) {
                        vdImagenes.get(i).zoom = v == 0 ? 0 : (v == 1 ? 1 : (v == 2 ? 2
                                : (i % 2 == 0 ? 1 : 2)));
                    }
                });
        encabezado("Sonido de transición");
        texto("Un sonido corto y suave que suena cada vez que cambia la imagen, para saber el "
                + "momento exacto del cambio. Se mezcla en el audio del video. Es opcional.");
        casilla("Poner un sonido en cada cambio de imagen", vdTrans, m -> {
            vdTrans = m;
            refrescar.run();
        });
        if (vdTrans) {
            ciclo("Sonido", Audio.NOMBRES_TRANSICION, () -> vdTransTipo, v -> vdTransTipo = v);
            ajustador("Volumen del sonido de transición", () -> vdTransVol, " por ciento",
                    "Bajar el volumen del sonido", "Subir el volumen del sonido",
                    () -> vdTransVol = Math.max(10, vdTransVol - 10),
                    () -> vdTransVol = Math.min(100, vdTransVol + 10), null);
            boton("Escuchar el sonido de transición", () -> {
                short[] c = Audio.sonidoTransicion(vdTransTipo);
                double g = vdTransVol / 100.0;
                for (int i = 0; i < c.length; i++) c[i] = (short) Math.round(c[i] * g);
                reproducir(c, () -> { });
            });
            if (vdImagenes.size() < 2) {
                texto("Con una sola imagen no hay cambios, así que el sonido no se oirá.");
            }
        }
        encabezado("Transición visual");
        texto("Un efecto que acompaña el cambio de una imagen a otra: fundido, deslizamiento, "
                + "cortina, persianas, círculo o zoom. Empieza en el momento exacto del cambio, igual que el sonido de "
                + "transición y el destello, y dura como máximo la mitad de lo que dura la imagen "
                + "nueva. Se aplica a todos los cambios. Es opcional. El video tarda más en "
                + "crearse. La duración solo se usa si eliges una transición.");
        ciclo("Transición visual entre imágenes", Video.NOMBRES_TRANSICION_VISUAL, () -> vdTransVis,
                v -> vdTransVis = v);
        ciclo("Duración de la transición", Video.NOMBRES_DURACION_TRANSICION, () -> vdTransVisDur,
                v -> vdTransVisDur = v);
        if (vdImagenes.size() < 2) {
            texto("Con una sola imagen no hay cambios, así que la transición no se verá.");
        }
        encabezado("Filtro de color y viñeta");
        texto("Cambian el aspecto de todas las imágenes: un filtro de color, como blanco y negro, "
                + "sepia, cálido o frío, y una viñeta que oscurece los bordes para centrar la "
                + "mirada. Son opcionales y casi no hacen más lento el video. Se notan sobre todo "
                + "al verlo: si puedes, pide a alguien que lo mire y te diga cómo quedó.");
        ciclo("Filtro de color", Video.NOMBRES_FILTRO, () -> vdFiltro, v -> vdFiltro = v);
        ciclo("Viñeta en los bordes", Video.NOMBRES_VINETA, () -> vdVineta, v -> vdVineta = v);
        encabezado("Destello de luz");
        texto("Un destello blanco muy breve que ilumina la imagen nueva cada vez que cambia, como el "
                + "flash de una cámara. Combina muy bien con el sonido de flash de cámara. Es opcional. "
                + "Aviso: los destellos pueden molestar a personas sensibles a la luz; si dudas, usa el "
                + "suave. El video tarda un poco más en crearse.");
        ciclo("Destello al cambiar de imagen", Video.NOMBRES_FLASH, () -> vdFlash,
                v -> vdFlash = v);
        if (vdImagenes.size() < 2) {
            texto("Con una sola imagen no hay cambios, así que el destello no se verá.");
        }
    }

    private void vdBloqueExportar(final Runnable volverAqui) {
        int n = vdImagenes.size();
        String t = "Se creará un video de " + textoDuracion(Math.round(vdTotalSeg())) + " con " + n
                + (n == 1 ? " imagen" : " imágenes") + ". Puede tardar varios minutos si el audio es largo.";
        final int modo = vdModo();
        int[] tam = Video.tamano(vdFormato, modo);
        t += " El video medirá " + tam[0] + " por " + tam[1] + " píxeles"
                + (modo == 1 ? ", en modo ligero" : (modo == 2 ? ", en modo muy ligero" : ""))
                + (vdLigeroAuto && modo > 0
                ? ", elegido por la aplicación según la memoria de tu teléfono" : "")
                + ".";
        if (Video.hayZoom(vdImagenes)) {
            t += " Como hay zoom, el video se crea cuadro por cuadro con la mejor calidad y tarda "
                    + "mucho más: puede tardar tanto como lo que dura el video, o más, según tu "
                    + "teléfono. Conéctalo a la corriente y no cierres la aplicación.";
        } else if (((vdFlash > 0 || vdTransVis > 0) && n > 1) || Video.hayAnimTexto(vdImagenes)) {
            t += " Con el destello, las transiciones o el texto animado, el video se crea con más "
                    + "cuadros y tarda algo más de lo normal.";
        }
        texto(t);
        final EditText nombre = campoNombre("Nombre del archivo", vdNombreSalida);
        boton("Crear el video", () -> {
            vdNombreSalida = nombre.getText().toString();
            vdExportar(volverAqui);
        });
        vdBloqueProyecto();
    }

    private void vdBloqueProyecto() {
        encabezado("Proyecto");
        texto(vdProyecto.isEmpty()
                ? "Guarda este trabajo como proyecto para seguirlo después sin volver a elegir todo."
                : "Proyecto actual: " + vdProyecto + ".");
        texto("Además, la aplicación guarda sola tu trabajo de video como el proyecto "
                + AUTOGUARDADO + ", cada vez que cambias de pantalla o sales de la aplicación, y "
                + "puedes recuperarlo desde el menú principal. Consejo: las imágenes que eliges "
                + "desde Fotos pueden dejar de estar disponibles cuando se cierra la aplicación; "
                + "para que un proyecto siempre las encuentre, elígelas desde Archivos. Un "
                + "proyecto guardado también sirve de plantilla: en Proyectos de video guardados, "
                + "ábrelo y elige Usar como plantilla para cambiar sus imágenes y conservar todo lo "
                + "demás.");
        final EditText nombre = campoNombre("Nombre del proyecto",
                vdProyecto.isEmpty() ? "Mi proyecto de video" : vdProyecto);
        final TextView estado = texto("");
        estado.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        boton("Guardar el proyecto", () -> guardarProyecto(nombre.getText().toString(), estado));
    }

    /** Los momentos, en segundos, en que cambia la imagen. */
    private static double[] momentosDeCambio(double[] dur, double total) {
        double[] m = new double[Math.max(0, dur.length - 1)];
        double acum = 0;
        int k = 0;
        for (int i = 0; i < dur.length - 1; i++) {
            acum += dur[i];
            if (acum >= total) break;
            m[k++] = acum;
        }
        return Arrays.copyOf(m, k);
    }

    private void vdExportar(final Runnable volverAqui) {
        final File audio = vdAudioPcm;
        final List<Video.Imagen> imagenes = new ArrayList<>(vdImagenes);
        final double total = vdTotalSeg();
        final double[] dur = vdDuraciones();
        final int formato = vdFormato;
        final int encuadre = vdEncuadre;
        final int cropX = vdCropX, cropY = vdCropY;
        final int flash = vdFlash;
        final int transVis = vdTransVis;
        final int transVisDur = vdTransVisDur;
        final int ligero = vdModo();
        final int filtro = vdFiltro;
        final int vineta = vdVineta;
        final boolean trans = vdTrans && imagenes.size() > 1;
        final int tipo = vdTransTipo;
        final int vol = vdTransVol;
        final String nombre = nombreArchivo(vdNombreSalida, "Video con audio") + ".mp4";
        final File conSonido = cache("video_audio_t.pcm");
        final File m4a = cache("video_audio.m4a");
        final File solo = cache("video_solo.mp4");
        final File fin = cache("video_final.mp4");
        final Uri[] resultado = new Uri[1];
        final boolean largo = Video.hayZoom(imagenes);
        trabajar("Creando el video",
                "Estoy creando tu video. Puede tardar " + (largo ? "mucho" : "varios minutos")
                        + ". Mantén la aplicación abierta.",
                (p, c) -> {
                    try {
                        m4a.delete();
                        solo.delete();
                        fin.delete();
                        File origen = audio;
                        if (trans) {
                            conSonido.delete();
                            Audio.agregarTransiciones(audio, conSonido,
                                    momentosDeCambio(dur, total), tipo, vol, escalar(p, 0, 4), c);
                            origen = conSonido;
                        }
                        Audio.pcmAM4a(origen, m4a, escalar(p, trans ? 4 : 0, 8), c);
                        Video.crear(this, imagenes, dur, m4a, total, formato, encuadre, cropX, cropY, flash,
                                transVis, transVisDur, ligero, filtro, vineta, fin, solo,
                                escalar(p, 8, 98), c);
                        resultado[0] = Audio.guardar(this, fin, nombre, "video/mp4", true);
                        p.porcentaje(100);
                    } finally {
                        conSonido.delete();
                        m4a.delete();
                        solo.delete();
                        fin.delete();
                    }
                },
                () -> vdResultado(resultado[0], nombre), volverAqui);
    }

    private void vdResultado(final Uri uri, String nombre) {
        final String guardado = Audio.nombreGuardado(this, uri, nombre);
        nuevaPantalla("Video guardado", this::volverAlMenuFunciones);
        String t = "Tu video se guardó en la carpeta Películas, dentro de la carpeta " + Audio.CARPETA
                + ", con el nombre " + guardado + ".";
        texto(t);
        guia("Listo. " + t);
        boton("Reproducir el video", () -> abrirArchivo(uri, "video/mp4"));
        boton("Compartir el video", () -> compartir(uri, "video/mp4"));
        boton("Crear otro video", () -> {
            vdImagenes.clear();
            vdPersonal = false;
            vdProyecto = "";
            vdZoomGlobal = 0;
            empezar(this::vdInicio, this::vdManual);
        });
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    // ----- Pasos guiados -----

    private void vdInicio() {
        nuevaPantalla("Crear video con audio e imágenes", this::volverAlMenuFunciones);
        String t = "Vamos a crear un video con tu audio y una o varias imágenes. Te guiaré paso a "
                + "paso: elegir el audio, elegir las imágenes (y describirlas si quieres), el tamaño "
                + "y el encuadre, cuánto dura cada imagen, el zoom, el sonido y la transición "
                + "visual entre imágenes, el filtro de color, el destello de luz, y exportar el video. El texto sobre "
                + "las imágenes, con su animación, se pone al tocar cada imagen de la lista.";
        texto(t);
        guia(t);
        boton("Comenzar", this::vdPasoAudio);
        botonRecuperar();
        boton("Abrir un proyecto guardado", this::mostrarProyectos);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void vdPasoAudio() {
        nuevaPantalla("Paso 1: el audio del video", this::vdInicio);
        String t = "Elige el audio que sonará en el video. Puede ser un archivo tuyo o la última "
                + "mezcla que hiciste aquí.";
        texto(t);
        guia(t);
        vdBloqueAudio(this::vdPasoAudio);
        if (vdAudioPcm != null) boton("Siguiente: elegir las imágenes", this::vdPasoImagenes);
        boton("Atrás", this::vdInicio);
    }

    private void vdPasoImagenes() {
        nuevaPantalla("Paso 2: las imágenes", this::vdPasoAudio);
        String t = "Elige una o varias imágenes. Aparecerán en el orden de la lista. Reviso el tamaño y "
                + "el enfoque de cada una, porque una imagen borrosa o pequeña hace que el video se "
                + "vea mal y las plataformas lo recomienden menos. Si quieres, Gemini te describe "
                + "cada imagen para que sepas qué fotos agregaste.";
        texto(t);
        guia(t);
        vdBloqueImagenes(this::vdPasoImagenes);
        if (!vdImagenes.isEmpty()) boton("Siguiente: tamaño y encuadre", this::vdPasoFormato);
        boton("Atrás", this::vdPasoAudio);
    }

    private void vdPasoFormato() {
        nuevaPantalla("Paso 3: tamaño y encuadre", this::vdPasoImagenes);
        String t = "Elige el tamaño del video según dónde lo vas a publicar. Para el encuadre, la "
                + "opción de fondo borroso muestra la imagen completa sin recortar nada importante.";
        texto(t);
        guia(t);
        vdBloqueFormato();
        boton("Siguiente: duración de las imágenes", this::vdPasoDuracion);
        boton("Atrás", this::vdPasoImagenes);
    }

    private void vdPasoDuracion() {
        nuevaPantalla("Paso 4: duración de las imágenes", this::vdPasoFormato);
        String t = "Decide cuánto dura cada imagen: repartidas en partes iguales a lo largo del audio, "
                + "o con la duración que tú elijas para cada una.";
        texto(t);
        guia(t);
        vdBloqueDuracion(this::vdPasoDuracion);
        boton("Siguiente: zoom, transiciones, filtros y destello", this::vdPasoEfectos);
        boton("Atrás", this::vdPasoFormato);
    }

    private void vdPasoEfectos() {
        nuevaPantalla("Paso 5: zoom, transiciones, filtros y destello", this::vdPasoDuracion);
        String t = "Adornos opcionales. El zoom da movimiento a las imágenes. El sonido de "
                + "transición marca el momento exacto en que pasa de una imagen a la siguiente. La "
                + "transición visual, como un fundido o un deslizamiento, hace que el cambio se vea "
                + "suave. El filtro de color y la viñeta cambian el aspecto de todas las "
                + "imágenes. El destello ilumina un instante la imagen nueva.";
        texto(t);
        guia(t);
        vdBloqueEfectos(this::vdPasoEfectos);
        boton("Siguiente: crear el video", this::vdPasoExportar);
        boton("Atrás", this::vdPasoDuracion);
    }

    private void vdPasoExportar() {
        nuevaPantalla("Paso 6: crear el video", this::vdPasoEfectos);
        String t = "Último paso. Elige el nombre del archivo y crea el video. También puedes guardar "
                + "el trabajo como proyecto.";
        texto(t);
        guia(t);
        vdBloqueExportar(this::vdPasoExportar);
        boton("Atrás", this::vdPasoEfectos);
    }

    // ----- Modo manual -----

    private void vdManual() {
        nuevaPantalla("Crear video, modo manual", this::volverAlMenuFunciones);
        texto("En modo manual tienes todas las opciones en esta pantalla, sin pasos guiados.");
        encabezado("Audio");
        vdBloqueAudio(this::vdManual);
        encabezado("Imágenes");
        vdBloqueImagenes(this::vdManual);
        if (vdAudioPcm == null || vdImagenes.isEmpty()) {
            texto("Cuando elijas el audio y al menos una imagen, aparecerán los demás ajustes.");
            botonRecuperar();
            boton("Abrir un proyecto guardado", this::mostrarProyectos);
            boton("Volver al menú", this::volverAlMenuFunciones);
            return;
        }
        encabezado("Tamaño y encuadre");
        vdBloqueFormato();
        encabezado("Duración de las imágenes");
        vdBloqueDuracion(this::vdManual);
        vdBloqueEfectos(this::vdManual);
        encabezado("Crear el video");
        vdBloqueExportar(this::vdManual);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    // =====================================================================
    // AGREGAR UN AUDIO A UN VIDEO DEL TELÉFONO
    // =====================================================================

    private boolean avMezcla() {
        return avModo == 1 && avInfo != null && avInfo.audio;
    }

    private boolean avListo() {
        return avInfo != null && avNuevoPcm != null;
    }

    private long avTotalMarcos() {
        return Math.max(1, Math.round(avInfo.seg * Audio.HZ));
    }

    private Audio.AjustesAv ajustesAv() {
        Audio.AjustesAv a = new Audio.AjustesAv();
        a.mezclar = avMezcla();
        a.volOrig = avVolOrig;
        a.volNuevo = avVolNuevo;
        a.inicioSeg = avInicio;
        a.repetir = avRepetir;
        a.desvanecer = avDesvanecer;
        return a;
    }

    private String avEstadoVolumenes() {
        String s = "Audio nuevo al " + avVolNuevo + " por ciento.";
        if (avMezcla()) s = "Audio original del video al " + avVolOrig + " por ciento. " + s;
        return s;
    }

    // ----- Bloques -----

    private void avBloqueVideo(final Runnable refrescar) {
        boolean hay = avInfo != null;
        if (hay) {
            texto("Video: " + avVideoNombre + ". Dura " + textoDuracion(Math.round(avInfo.seg))
                    + ". Tamaño: " + avInfo.ancho + " por " + avInfo.alto + " píxeles. "
                    + (avInfo.audio ? "Ya tiene audio." : "No tiene audio."));
        } else {
            texto("Todavía no elegiste el video.");
        }
        boton(hay ? "Cambiar el video" : "Elegir el video", () ->
                elegirArchivo(PEDIDO_VIDEO, "video/*", false, uris -> {
                    final Uri u = uris.get(0);
                    final String nombre = nombreDe(u);
                    final Video.Info[] info = new Video.Info[1];
                    trabajar("Revisando el video", "Estoy leyendo los datos de " + nombre + ".",
                            (p, c) -> info[0] = Video.info(this, u),
                            () -> {
                                avUsarVideo(u, nombre, info[0]);
                                refrescar.run();
                            }, refrescar);
                }));
    }

    private void avBloqueAudio(final Runnable refrescar) {
        boolean hay = avNuevoPcm != null;
        if (hay) {
            texto("Audio nuevo: " + avNuevoNombre + ". " + textoFragmento(avFrag, avNuevoMarcos));
        } else {
            texto("Todavía no elegiste el audio nuevo.");
        }
        boton(hay ? "Cambiar el audio nuevo" : "Elegir el audio nuevo", () ->
                elegirArchivo(PEDIDO_AUDIO_NUEVO, "audio/*", false, uris ->
                        avCargarAudio(uris.get(0), nombreDe(uris.get(0)), refrescar, refrescar)));
        avBloqueFragmento(refrescar);
    }

    private void avUsarVideo(Uri u, String nombre, Video.Info info) {
        avVideoUri = u;
        avVideoNombre = nombre;
        avInfo = info;
        avOrigPcm = null;
        if (!avInfo.audio) avModo = 0;
        avInicio = entre(avInicio, 0, Math.max(0, (int) avInfo.seg - 1));
    }

    private void avCargarAudio(final Uri u, final String nombre, final Runnable alTerminar,
            final Runnable atras) {
        final File pcm = cache("av_nuevo.pcm");
        prepararAudio(u, nombre, pcm, marcos -> {
            avNuevoNombre = nombre;
            avNuevoPcm = pcm;
            avNuevoMarcos = marcos;
            avFrag.nuevo(pcm, marcos);
            alTerminar.run();
        }, atras);
    }

    private void avBloqueModo(final Runnable refrescar) {
        if (avInfo == null) return;
        if (!avInfo.audio) {
            texto("Este video no tiene audio, así que el audio nuevo se agrega tal cual.");
            return;
        }
        texto("Este video ya tiene su propio audio. Elige qué hacer con él.");
        ciclo("Qué hacer con el audio del video", new String[] {
            "Reemplazarlo: solo se oirá el audio nuevo",
            "Conservarlo y mezclar el audio nuevo con él"}, () -> avModo, v -> {
                avModo = v;
                if (v == 1 && avVolNuevo == 100) avVolNuevo = 30;
                else if (v == 0 && avVolNuevo == 30) avVolNuevo = 100;
                refrescar.run();
            });
    }

    private void avBloqueVolumenes(Runnable alCambiar) {
        if (avMezcla()) {
            ajustador("Volumen del audio original del video", () -> avVolOrig, " por ciento",
                    "Bajar el volumen del audio original", "Subir el volumen del audio original",
                    () -> avVolOrig = Math.max(0, avVolOrig - 10),
                    () -> avVolOrig = Math.min(150, avVolOrig + 10), alCambiar);
        }
        ajustador("Volumen del audio nuevo", () -> avVolNuevo, " por ciento",
                "Bajar el volumen del audio nuevo", "Subir el volumen del audio nuevo",
                () -> avVolNuevo = Math.max(0, avVolNuevo - 5),
                () -> avVolNuevo = Math.min(150, avVolNuevo + 5), alCambiar);
    }

    private void avBloqueInicio() {
        if (!avListo()) return;
        String d = "El video dura " + textoDuracion(Math.round(avInfo.seg)) + ". El audio nuevo dura "
                + duracion(avNuevoMarcos) + ".";
        if (avNuevoMarcos + (long) avInicio * Audio.HZ > avTotalMarcos()) {
            d += " El audio nuevo se cortará cuando termine el video.";
        } else if (avRepetir) {
            d += " Como es más corto, se repetirá hasta el final del video.";
        } else {
            d += " Como es más corto, el resto del video quedará sin el audio nuevo"
                    + (avMezcla() ? ", solo con su audio original." : ", en silencio.");
        }
        texto(d);
        casilla("Repetir el audio nuevo si es más corto que el video", avRepetir, m -> avRepetir = m);
        casilla("Desvanecer el audio nuevo al empezar y al terminar", avDesvanecer,
                m -> avDesvanecer = m);
        final int max = Math.max(0, (int) avInfo.seg - 1);
        final TextView t = texto("El audio nuevo empieza en el segundo " + avInicio + " del video.");
        t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        final int[] pasos = {-10, -1, 1, 10};
        final String[] nombres = {"Empezar 10 segundos antes", "Empezar 1 segundo antes",
            "Empezar 1 segundo después", "Empezar 10 segundos después"};
        for (int k = 0; k < pasos.length; k++) {
            final int paso = pasos[k];
            boton(nombres[k], () -> {
                avInicio = entre(avInicio + paso, 0, max);
                t.setText("El audio nuevo empieza en el segundo " + avInicio + " del video.");
            });
        }
    }

    /** Si hay que conservar el audio del video y aún no se lee, lo lee y sigue con luego. */
    private void avAsegurarOriginal(final Runnable luego, final Runnable atras) {
        if (!avMezcla() || avOrigPcm != null) {
            luego.run();
            return;
        }
        final File pcm = cache("av_original.pcm");
        prepararAudio(avVideoUri, avVideoNombre, pcm, marcos -> {
            avOrigPcm = pcm;
            luego.run();
        }, atras);
    }

    private void avBloqueVista(boolean conPreguntas, final Runnable refrescar) {
        final TextView estado = texto(avEstadoVolumenes());
        estado.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        boton("Escuchar la vista previa", () -> avVista(estado, "", refrescar));
        if (conPreguntas) {
            encabezado("Según lo que escuchas");
            boton("El audio nuevo se oye muy fuerte", () -> {
                avVolNuevo = Math.max(0, avVolNuevo - 5);
                avVista(estado, "Bajé el audio nuevo.", refrescar);
            });
            boton("El audio nuevo casi no se oye", () -> {
                avVolNuevo = Math.min(150, avVolNuevo + 5);
                avVista(estado, "Subí el audio nuevo.", refrescar);
            });
            if (avMezcla()) {
                boton("No entiendo bien el audio original", () -> {
                    avVolNuevo = Math.max(0, avVolNuevo - 10);
                    avVolOrig = Math.min(150, avVolOrig + 10);
                    avVista(estado, "Bajé el audio nuevo y subí el original.", refrescar);
                });
            }
        }
    }

    private void avVista(final TextView estado, final String antes, final Runnable refrescar) {
        if (avMezcla() && avOrigPcm == null) {
            avAsegurarOriginal(() -> {
                refrescar.run();
                aviso("Listo. Ya puedes escuchar la vista previa.");
                guia("Listo. Ya puedes escuchar la vista previa.");
            }, refrescar);
            return;
        }
        detenerVista();
        if (tts != null) tts.stop();
        final int id = pantallaId;
        final Audio.AjustesAv a = ajustesAv();
        final File orig = avMezcla() ? avOrigPcm : null;
        final File nuevo = avNuevoPcm;
        final long total = avTotalMarcos();
        final String prefijo = antes.isEmpty() ? "" : antes + " ";
        estado.setText(prefijo + avEstadoVolumenes() + " Preparando la vista previa.");
        new Thread(() -> {
            short[] datos = null;
            String error = null;
            try {
                datos = Audio.vistaPreviaVideo(orig, nuevo, a, total);
            } catch (Throwable e) {
                error = textoError(e);
            }
            final short[] d = datos;
            final String falla = error;
            runOnUiThread(() -> {
                if (id != pantallaId) return;
                if (falla != null) {
                    estado.setText(falla);
                    return;
                }
                estado.setText(prefijo + avEstadoVolumenes() + " Escuchando la vista previa.");
                reproducir(d, () -> {
                    if (id != pantallaId) return;
                    estado.setText(avEstadoVolumenes() + " Terminó la vista previa.");
                    guia("Terminó la vista previa. Dime cómo se oyó.");
                });
            });
        }).start();
    }

    private void avBloqueExportar(final Runnable volverAqui) {
        texto("El video final durará lo mismo que el original: "
                + textoDuracion(Math.round(avInfo.seg)) + ". El video no se vuelve a codificar, así "
                + "que no pierde calidad y el proceso es rápido.");
        final EditText nombre = campoNombre("Nombre del archivo", avNombreSalida);
        boton("Crear el video con el audio nuevo", () -> {
            avNombreSalida = nombre.getText().toString();
            avExportar(volverAqui);
        });
    }

    private void avExportar(final Runnable volverAqui) {
        avAsegurarOriginal(() -> avExportarYa(volverAqui), volverAqui);
    }

    private void avExportarYa(final Runnable volverAqui) {
        final Audio.AjustesAv a = ajustesAv();
        final long total = avTotalMarcos();
        final File orig = avMezcla() ? avOrigPcm : null;
        final File nuevo = avNuevoPcm;
        final Uri video = avVideoUri;
        final int giro = avInfo.giro;
        final double seg = avInfo.seg;
        final String nombre = nombreArchivo(avNombreSalida, "Video con audio nuevo") + ".mp4";
        final File m4a = cache("av_salida.m4a");
        final File fin = cache("av_final.mp4");
        final Uri[] resultado = new Uri[1];
        trabajar("Creando el video",
                "Estoy poniendo el audio nuevo en tu video. Mantén la aplicación abierta.",
                (p, c) -> {
                    try {
                        m4a.delete();
                        fin.delete();
                        Audio.exportarAudioVideo(orig, nuevo, a, total, m4a, escalar(p, 0, 80), c);
                        Video.unirConAudio(this, video, m4a, giro, seg, fin, escalar(p, 80, 98), c);
                        resultado[0] = Audio.guardar(this, fin, nombre, "video/mp4", true);
                        p.porcentaje(100);
                    } finally {
                        m4a.delete();
                        fin.delete();
                    }
                },
                () -> avResultado(resultado[0], nombre), volverAqui);
    }

    private void avResultado(final Uri uri, String nombre) {
        final String guardado = Audio.nombreGuardado(this, uri, nombre);
        nuevaPantalla("Video guardado", this::volverAlMenuFunciones);
        String t = "Tu video se guardó en la carpeta Películas, dentro de la carpeta " + Audio.CARPETA
                + ", con el nombre " + guardado + ".";
        texto(t);
        guia("Listo. " + t);
        boton("Reproducir el video", () -> abrirArchivo(uri, "video/mp4"));
        boton("Compartir el video", () -> compartir(uri, "video/mp4"));
        boton("Probar otro audio con este mismo video", () -> {
            avNuevoPcm = null;
            empezar(this::avPasoAudio, this::avManual);
        });
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    // ----- Pasos guiados -----

    private void avInicio() {
        nuevaPantalla("Agregar un audio a un video", this::volverAlMenuFunciones);
        String t = "Vamos a ponerle un audio nuevo a un video que ya tienes en el teléfono: una "
                + "música, una narración o lo que quieras. Puedes reemplazar el audio del video o "
                + "mezclarlo con el nuevo. Te guiaré paso a paso: el video, el audio nuevo, qué hacer "
                + "con el audio original y los volúmenes, cuándo empieza, una vista previa y por "
                + "último crear el video.";
        texto(t);
        guia(t);
        boton("Comenzar", this::avPasoVideo);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void avPasoVideo() {
        nuevaPantalla("Paso 1: el video", this::avInicio);
        String t = "Elige el video del teléfono al que quieres ponerle el audio nuevo.";
        texto(t);
        guia(t);
        avBloqueVideo(this::avPasoVideo);
        if (avInfo != null) boton("Siguiente: elegir el audio nuevo", this::avPasoAudio);
        boton("Atrás", this::avInicio);
    }

    private void avPasoAudio() {
        nuevaPantalla("Paso 2: el audio nuevo", this::avPasoVideo);
        String t = "Elige el audio que quieres poner. Puede ser MP3, M4A, WAV u otros formatos, o un "
                + "video del que quieras usar solo el sonido.";
        texto(t);
        guia(t);
        avBloqueAudio(this::avPasoAudio);
        if (avNuevoPcm != null) boton("Siguiente: audio original y volúmenes", this::avPasoModo);
        boton("Atrás", this::avPasoVideo);
    }

    private void avPasoModo() {
        nuevaPantalla("Paso 3: audio original y volúmenes", this::avPasoAudio);
        String t = "Decide qué pasa con el audio que ya tiene el video y ajusta los volúmenes. Para "
                + "una música de fondo, el audio nuevo suele ir entre 15 y 30 por ciento. Lo "
                + "comprobarás en la vista previa.";
        texto(t);
        guia(t);
        avBloqueModo(this::avPasoModo);
        avBloqueVolumenes(null);
        boton("Siguiente: cuándo empieza el audio nuevo", this::avPasoInicio);
        boton("Atrás", this::avPasoAudio);
    }

    private void avPasoInicio() {
        nuevaPantalla("Paso 4: cuándo empieza", this::avPasoModo);
        String t = "Elige en qué segundo del video empieza el audio nuevo y qué pasa si duran distinto.";
        texto(t);
        guia(t);
        avBloqueInicio();
        boton("Siguiente: escuchar la vista previa", this::avPasoVista);
        boton("Atrás", this::avPasoModo);
    }

    private void avPasoVista() {
        nuevaPantalla("Paso 5: vista previa", this::avPasoInicio);
        String t = "Escucharás un fragmento de unos 20 segundos del audio final del video. Después dime "
                + "cómo se oyó y lo ajusto. Puedes repetirlo las veces que quieras.";
        texto(t);
        guia(t);
        avBloqueVista(true, this::avPasoVista);
        boton("Se oye bien, continuar", this::avPasoExportar);
        boton("Atrás", this::avPasoInicio);
    }

    private void avPasoExportar() {
        nuevaPantalla("Paso 6: crear el video", this::avPasoVista);
        String t = "Último paso. Elige el nombre del archivo y crea el video.";
        texto(t);
        guia(t);
        avBloqueExportar(this::avPasoExportar);
        boton("Atrás", this::avPasoVista);
    }

    // ----- Modo manual -----

    private void avManual() {
        nuevaPantalla("Agregar audio a un video, modo manual", this::volverAlMenuFunciones);
        texto("En modo manual tienes todas las opciones en esta pantalla, sin pasos guiados.");
        encabezado("Video");
        avBloqueVideo(this::avManual);
        encabezado("Audio nuevo");
        avBloqueAudio(this::avManual);
        if (!avListo()) {
            texto("Cuando elijas el video y el audio nuevo, aparecerán los demás ajustes.");
            boton("Volver al menú", this::volverAlMenuFunciones);
            return;
        }
        encabezado("Audio original y volúmenes");
        avBloqueModo(this::avManual);
        avBloqueVolumenes(null);
        encabezado("Cuándo empieza y duración");
        avBloqueInicio();
        encabezado("Vista previa");
        avBloqueVista(false, this::avManual);
        encabezado("Crear el video");
        avBloqueExportar(this::avManual);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    // =====================================================================
    // CAMBIAR LA VOZ DE UN AUDIO CON EFECTOS
    // =====================================================================

    private String vzEstado() {
        return Efectos.NOMBRES[vzEfecto] + ". " + Efectos.resumen(vzEfecto, vzIntensidad);
    }

    private void vzBloqueAudio(final Runnable refrescar) {
        boolean hay = vzPcm != null;
        if (hay) {
            texto("Audio: " + vzNombre + ". Dura " + duracion(vzMarcos) + ".");
        } else {
            texto("Todavía no elegiste el audio.");
        }
        boton(hay ? "Cambiar el audio" : "Elegir el audio", () ->
                elegirArchivo(PEDIDO_VOZ_EFECTO, "audio/*", false, uris ->
                        vzCargar(uris.get(0), nombreDe(uris.get(0)), refrescar, refrescar)));
    }

    private void vzCargar(final Uri u, final String nombre, final Runnable alTerminar,
            final Runnable atras) {
        final File pcm = cache("voz_efecto.pcm");
        prepararAudio(u, nombre, pcm, marcos -> {
            vzNombre = nombre;
            vzPcm = pcm;
            vzMarcos = marcos;
            alTerminar.run();
        }, atras);
    }

    /** El orden en que se muestran los efectos: la armonía va junto al dúo y antes del ecualizador. */
    private static int[] ordenEfectos() {
        int n = Efectos.NOMBRES.length;
        int[] o = new int[n];
        int k = 0;
        for (int i = 0; i < Efectos.EQ0; i++) o[k++] = i;
        for (int i = Efectos.ARMONIA_AGUDA; i < n; i++) o[k++] = i;
        for (int i = Efectos.EQ0; i < Efectos.ARMONIA_AGUDA; i++) o[k++] = i;
        return o;
    }

    private void vzBloqueEfecto(final Runnable refrescar) {
        texto("Efecto elegido: " + Efectos.NOMBRES[vzEfecto] + ". " + Efectos.DESCRIPCIONES[vzEfecto]);
        final int[] orden = ordenEfectos();
        for (int pos = 0; pos < orden.length; pos++) {
            final int idx = orden[pos];
            final int i = idx;
            if (pos == 0) encabezado("Efectos de voz");
            if (i == Efectos.ARMONIA_AGUDA) encabezado("Armonía: una segunda voz");
            if (i == Efectos.EQ0) encabezado("Ecualizador con presets");
            boton(Efectos.NOMBRES[i] + (i == vzEfecto ? ". Elegido." : ""), () -> {
                vzEfecto = idx;
                refrescar.run();
                guia(Efectos.DESCRIPCIONES[idx]);
            });
        }
    }

    private void vzBloqueIntensidad() {
        final TextView res = texto(Efectos.resumen(vzEfecto, vzIntensidad));
        res.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ajustador("Intensidad del efecto", () -> vzIntensidad, " de 10",
                "Bajar la intensidad", "Subir la intensidad",
                () -> vzIntensidad = Math.max(1, vzIntensidad - 1),
                () -> vzIntensidad = Math.min(10, vzIntensidad + 1),
                () -> res.setText(Efectos.resumen(vzEfecto, vzIntensidad)));
    }

    private void vzBloqueVista(boolean conPreguntas) {
        final TextView estado = texto(vzEstado());
        estado.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        boton("Escuchar con el efecto", () -> vzReproducir(estado, "", true));
        boton("Escuchar el original, sin efecto", () -> vzReproducir(estado, "", false));
        if (conPreguntas) {
            encabezado("Según lo que escuchas");
            boton("El efecto es demasiado fuerte", () -> {
                vzIntensidad = Math.max(1, vzIntensidad - 2);
                vzReproducir(estado, "Bajé la intensidad.", true);
            });
            boton("Casi no se nota el efecto", () -> {
                vzIntensidad = Math.min(10, vzIntensidad + 2);
                vzReproducir(estado, "Subí la intensidad.", true);
            });
        }
    }

    private void vzReproducir(final TextView estado, final String antes, final boolean conEfecto) {
        detenerVista();
        if (tts != null) tts.stop();
        final int id = pantallaId;
        final File pcm = vzPcm;
        final int efecto = vzEfecto;
        final int intensidad = vzIntensidad;
        final String prefijo = antes.isEmpty() ? "" : antes + " ";
        estado.setText(prefijo + vzEstado() + " Preparando la vista previa.");
        new Thread(() -> {
            short[] datos = null;
            String error = null;
            try {
                datos = Audio.vistaPreviaEfecto(pcm, efecto, intensidad, conEfecto);
            } catch (Throwable e) {
                error = textoError(e);
            }
            final short[] d = datos;
            final String falla = error;
            runOnUiThread(() -> {
                if (id != pantallaId) return;
                if (falla != null) {
                    estado.setText(falla);
                    return;
                }
                estado.setText(prefijo + vzEstado()
                        + (conEfecto ? " Escuchando con el efecto." : " Escuchando el original."));
                reproducir(d, () -> {
                    if (id != pantallaId) return;
                    estado.setText(vzEstado() + " Terminó la vista previa.");
                    guia("Terminó la vista previa. Dime cómo se oyó.");
                });
            });
        }).start();
    }

    private void vzBloqueExportar(final Runnable volverAqui) {
        texto("El audio final durará un poco más que el original si el efecto deja una cola, como el "
                + "eco o la cueva.");
        final EditText nombre = campoNombre("Nombre del archivo", vzNombreSalida);
        ciclo("Formato", new String[] {"M4A, recomendado: pesa poco y suena bien",
                "WAV, sin compresión: pesa mucho"}, () -> vzFormato, v -> vzFormato = v);
        boton("Guardar el audio con el efecto", () -> {
            vzNombreSalida = nombre.getText().toString();
            vzExportar(volverAqui);
        });
    }

    private void vzExportar(final Runnable volverAqui) {
        final boolean wav = vzFormato == 1;
        final String nombre = nombreArchivo(vzNombreSalida, "Audio con efecto de voz")
                + (wav ? ".wav" : ".m4a");
        final String mime = wav ? "audio/x-wav" : "audio/mp4";
        final File tmp = cache(wav ? "voz_salida.wav" : "voz_salida.m4a");
        final File pcm = vzPcm;
        final int efecto = vzEfecto;
        final int intensidad = vzIntensidad;
        final Uri[] resultado = new Uri[1];
        trabajar("Aplicando el efecto",
                "Estoy cambiando la voz y guardando tu audio. Puede tardar un poco si es largo. "
                        + "Mantén la aplicación abierta.",
                (p, c) -> {
                    try {
                        tmp.delete();
                        Audio.exportarEfecto(pcm, efecto, intensidad, wav, tmp, p, c);
                        resultado[0] = Audio.guardar(this, tmp, nombre, mime, false);
                    } finally {
                        tmp.delete();
                    }
                },
                () -> vzResultado(resultado[0], nombre, mime), volverAqui);
    }

    private void vzResultado(final Uri uri, String nombre, final String mime) {
        final String guardado = Audio.nombreGuardado(this, uri, nombre);
        ultimaMezclaUri = uri;
        ultimaMezclaNombre = guardado;
        nuevaPantalla("Audio guardado", this::volverAlMenuFunciones);
        String t = "Tu audio se guardó en la carpeta Música, dentro de la carpeta " + Audio.CARPETA
                + ", con el nombre " + guardado + ".";
        texto(t);
        guia("Listo. " + t);
        boton("Reproducir el audio", () -> abrirArchivo(uri, mime));
        boton("Compartir el audio", () -> compartir(uri, mime));
        boton("Crear un video con este audio", () -> vdUsarAudioExistente(uri, guardado));
        boton("Probar otro efecto con el mismo audio", () ->
                empezar(this::vzPasoEfecto, this::vzManual));
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    // ----- Pasos guiados -----

    private void vzInicio() {
        nuevaPantalla("Cambiar la voz con efectos", this::volverAlMenuFunciones);
        String t = "Vamos a cambiar la voz de un audio con un efecto: ardilla, gigante, robot, eco, "
                + "cueva, teléfono antiguo, dúo, que hace sonar la voz doble, o armonía, que suma "
                + "una segunda voz en otro tono, más aguda o más grave. También hay un "
                + "ecualizador con presets para dar más claridad, más graves, más agudos o quitar el "
                + "retumbo. Te guiaré paso a paso: el audio, el efecto, la intensidad con una vista "
                + "previa, y por último guardar.";
        texto(t);
        guia(t);
        boton("Comenzar", this::vzPasoAudio);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void vzPasoAudio() {
        nuevaPantalla("Paso 1: el audio", this::vzInicio);
        String t = "Elige el audio al que quieres cambiarle la voz. Puede ser MP3, M4A, WAV u otros "
                + "formatos.";
        texto(t);
        guia(t);
        vzBloqueAudio(this::vzPasoAudio);
        if (vzPcm != null) boton("Siguiente: elegir el efecto", this::vzPasoEfecto);
        boton("Atrás", this::vzInicio);
    }

    private void vzPasoEfecto() {
        nuevaPantalla("Paso 2: el efecto", this::vzPasoAudio);
        String t = "Elige un efecto de voz o un preset del ecualizador. Después podrás ajustar su "
                + "intensidad y escucharlo.";
        texto(t);
        guia(t);
        vzBloqueEfecto(this::vzPasoEfecto);
        boton("Siguiente: intensidad y vista previa", this::vzPasoVista);
        boton("Atrás", this::vzPasoAudio);
    }

    private void vzPasoVista() {
        nuevaPantalla("Paso 3: intensidad y vista previa", this::vzPasoEfecto);
        String t = "Ajusta la intensidad y escucha un fragmento de unos 20 segundos. Después dime cómo "
                + "se oyó y lo ajusto. También puedes escuchar el original para comparar.";
        texto(t);
        guia(t);
        vzBloqueIntensidad();
        vzBloqueVista(true);
        boton("Se oye bien, continuar", this::vzPasoExportar);
        boton("Atrás", this::vzPasoEfecto);
    }

    private void vzPasoExportar() {
        nuevaPantalla("Paso 4: guardar", this::vzPasoVista);
        String t = "Último paso. Elige el nombre y el formato, y guarda el audio con el efecto.";
        texto(t);
        guia(t);
        vzBloqueExportar(this::vzPasoExportar);
        boton("Atrás", this::vzPasoVista);
    }

    // ----- Modo manual -----

    private void vzManual() {
        nuevaPantalla("Cambiar la voz, modo manual", this::volverAlMenuFunciones);
        texto("En modo manual tienes todas las opciones en esta pantalla, sin pasos guiados.");
        encabezado("Audio");
        vzBloqueAudio(this::vzManual);
        if (vzPcm == null) {
            texto("Cuando elijas el audio, aparecerán los demás ajustes.");
            boton("Volver al menú", this::volverAlMenuFunciones);
            return;
        }
        encabezado("Efecto");
        vzBloqueEfecto(this::vzManual);
        encabezado("Intensidad");
        vzBloqueIntensidad();
        encabezado("Vista previa");
        vzBloqueVista(false);
        encabezado("Guardar");
        vzBloqueExportar(this::vzManual);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    // =====================================================================
    // GRABAR AUDIO (versión 0.6, sugerencia de Mónica, de Colombia)
    // =====================================================================

    private File grArchivo() {
        return cache("grabacion.grab");
    }

    /** Sigue con siguiente si la aplicación ya tiene el permiso del micrófono; si no, lo pide. */
    private void conMicrofono(Runnable siguiente) {
        boolean microfono = checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
        // El permiso de avisos (Android 13 o más) se pide una sola vez: permite ver el aviso con los
        // botones Pausar y Terminar mientras la grabación sigue en segundo plano.
        boolean avisos = Build.VERSION.SDK_INT < 33
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED
                || prefs.getBoolean("avisos_pedidos", false);
        if (microfono && avisos) {
            siguiente.run();
            return;
        }
        alConcederMicrofono = siguiente;
        List<String> pedir = new ArrayList<>();
        if (!microfono) pedir.add(Manifest.permission.RECORD_AUDIO);
        if (!avisos) pedir.add(Manifest.permission.POST_NOTIFICATIONS);
        prefs.edit().putBoolean("avisos_pedidos", true).apply();
        requestPermissions(pedir.toArray(new String[0]), PEDIDO_MICROFONO);
    }

    @Override
    public void onRequestPermissionsResult(int pedido, String[] permisos, int[] resultados) {
        super.onRequestPermissionsResult(pedido, permisos, resultados);
        if (pedido == PEDIDO_LECTURA_ARCHIVOS_VOZ) {
            int accion=phononAccionPermiso;phononAccionPermiso=0;
            if (resultados.length > 0 && resultados[0] == PackageManager.PERMISSION_GRANTED) { if(accion==2)phononExplorarModelos(Environment.getExternalStorageDirectory());else phononAbrirGestor(); }
            else {phononAccionPermiso=0;aviso("Para mostrar tus archivos en el gestor interno, concede acceso a archivos compartidos.");}
            return;
        }
        if (pedido != PEDIDO_MICROFONO) return;
        Runnable r = alConcederMicrofono;
        alConcederMicrofono = null;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            if (r != null) r.run();
            if (Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                aviso("Sin el permiso de notificaciones no verás los botones Pausar y Terminar fuera "
                        + "de la aplicación, pero la grabación seguirá funcionando.");
            }
        } else {
            aviso("Sin el permiso del micrófono no puedo grabar. Puedes dárselo a la aplicación en "
                    + "los ajustes del teléfono, en Permisos.");
        }
    }

    /** Un pitido corto: tipo 2 para avisar que empieza la grabación y tipo 1 para avisar que termina. */
    private void grPitido(int tipo) {
        short[] d = Audio.sonidoTransicion(tipo);
        for (int i = 0; i < d.length; i++) d[i] = (short) (d[i] * 0.6);
        reproducir(d, () -> {
            // no hace falta
        });
    }

    private boolean grGrabando() {
        return grabadora != null && grabadora.estado() != Grabadora.DETENIDA;
    }

    private String grTextoEstado() {
        if (grEmpezando) return "Preparándome para grabar. Deja el teléfono quieto.";
        if (grabadora != null && grabadora.estado() == Grabadora.GRABANDO) return "Grabando.";
        if (grabadora != null && grabadora.estado() == Grabadora.EN_PAUSA) return "Grabación en pausa.";
        return "Listo para grabar.";
    }

    private String grTextoTiempo() {
        long seg = grabadora == null ? 0 : grabadora.segundos();
        return "Llevas " + textoDuracion(seg) + " grabados. El máximo es de 30 minutos.";
    }

    private String grEtiquetaPrincipal() {
        if (grEmpezando) return "Cancelar la espera";
        if (grabadora != null && grabadora.estado() == Grabadora.GRABANDO) return "Pausar la grabación";
        if (grabadora != null && grabadora.estado() == Grabadora.EN_PAUSA) return "Seguir grabando";
        return "Empezar a grabar";
    }

    /** Detiene la grabación, conserva lo grabado y sigue con alTerminar. */
    private void grTerminar(final Runnable alTerminar, String motivo) {
        grEmpezando = false;
        grTic++;
        if (grabadora != null) {
            grMarcos = grabadora.detener();
            grabadora = null;
        }
        ServicioGrabacion.soltar(this);
        if (motivo != null) aviso(motivo);
        if (grMarcos <= 0) {
            aviso("No se grabó nada.");
            if (grRefrescarUi != null) grRefrescarUi.run();
            return;
        }
        grPitido(1);
        // El pitido termina antes de cambiar de pantalla.
        contenido.postDelayed(alTerminar, 300);
    }

    /** Los controles para grabar: estado, tiempo, espera, botón principal, terminar y descartar. */
    private void grBloqueGrabacion(final Runnable alTerminar, final Runnable alSalir) {
        final int id = pantallaId;
        texto("Puedes salir de la aplicación mientras grabas, por ejemplo para grabar un tutorial en "
                + "otra aplicación: la grabación sigue en segundo plano y la barra de "
                + "notificaciones muestra un aviso con los botones Pausar y Terminar. Para volver, "
                + "toca ese aviso.");
        final TextView estado = texto(grTextoEstado());
        estado.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        final TextView tiempo = texto(grTextoTiempo());
        ciclo("Espera antes de empezar", GR_CUENTAS, () -> grCuenta, v -> grCuenta = v);
        final Button[] principal = new Button[1];
        final Button[] descartar = new Button[1];
        final Runnable refrescar = () -> {
            if (id != pantallaId) return;
            estado.setText(grTextoEstado());
            tiempo.setText(grTextoTiempo());
            principal[0].setText(grEtiquetaPrincipal());
            grConfirmaDescartar = false;
            descartar[0].setText("Descartar la grabación");
        };
        grRefrescarUi = refrescar;
        principal[0] = boton(grEtiquetaPrincipal(), () -> {
            if (grEmpezando) {
                grEmpezando = false;
                grTic++;
                ServicioGrabacion.soltar(this);
                refrescar.run();
            } else if (grabadora != null && grabadora.estado() == Grabadora.GRABANDO) {
                grabadora.pausar();
                grPitido(1);
                refrescar.run();
            } else if (grabadora != null && grabadora.estado() == Grabadora.EN_PAUSA) {
                try {
                    grabadora.reanudar();
                } catch (Exception e) {
                    aviso(textoError(e));
                }
                refrescar.run();
            } else {
                conMicrofono(() -> grEmpezar(id, refrescar, alTerminar));
            }
        });
        boton("Terminar y revisar la grabación", () -> {
            if (!grGrabando() || grabadora.segundos() < 1) {
                aviso("Todavía no hay nada grabado.");
                return;
            }
            grTerminar(alTerminar, null);
        });
        boton("Cuánto llevo grabado", () -> {
            tiempo.setText(grTextoTiempo());
            tiempo.announceForAccessibility(grTextoTiempo());
        });
        descartar[0] = boton("Descartar la grabación", () -> {
            if (!grGrabando() && !grEmpezando && grMarcos <= 0) {
                aviso("No hay ninguna grabación que descartar.");
                return;
            }
            if (!grConfirmaDescartar) {
                grConfirmaDescartar = true;
                descartar[0].setText("Toca otra vez para descartar la grabación");
                descartar[0].announceForAccessibility("Toca otra vez para descartar la grabación.");
                return;
            }
            grEmpezando = false;
            grTic++;
            if (grabadora != null) {
                grabadora.descartar();
                grabadora = null;
            }
            ServicioGrabacion.soltar(this);
            grArchivo().delete();
            grMarcos = 0;
            grConfirmaDescartar = false;
            aviso("Grabación descartada.");
            alSalir.run();
        });
        // Atrás nunca descarta la grabación en silencio ni la pausa: solo avisa que sigue.
        volver = () -> {
            if (grabadora != null && grabadora.estado() == Grabadora.GRABANDO) {
                aviso("La grabación sigue en curso. Para terminarla, toca Terminar y revisar la "
                        + "grabación. Para grabar en otra aplicación, ve al inicio del teléfono: "
                        + "la grabación continúa en segundo plano.");
            } else if (grGrabando()) {
                aviso("Hay una grabación en pausa. Termínala o descártala antes de salir.");
            } else if (grEmpezando) {
                grEmpezando = false;
                grTic++;
                ServicioGrabacion.soltar(this);
                refrescar.run();
            } else {
                alSalir.run();
            }
        };
    }

    /** Espera la cuenta atrás (si hay), suena el pitido y empieza a grabar. */
    private void grEmpezar(final int id, final Runnable refrescar, final Runnable alTerminar) {
        if (id != pantallaId || grGrabando() || grEmpezando) return;
        final int espera = GR_CUENTA_SEG[Math.max(0, Math.min(GR_CUENTA_SEG.length - 1, grCuenta))];
        grEmpezando = true;
        final int tic = ++grTic;
        // El servicio se arranca ahora, con la aplicación a la vista: así la grabación puede empezar
        // y seguir aunque salgas de la aplicación durante la espera.
        ServicioGrabacion.iniciar(this);
        refrescar.run();
        contenido.postDelayed(() -> {
            if (tic != grTic || !grEmpezando || id != pantallaId) return;
            grPitido(2);
            contenido.postDelayed(() -> {
                if (tic != grTic || !grEmpezando || id != pantallaId) return;
                grEmpezando = false;
                try {
                    Grabadora g = new Grabadora(grArchivo());
                    g.iniciar();
                    grabadora = g;
                    ServicioGrabacion.grabadora = g;
                    grMarcos = 0;
                    grLatido(id, refrescar, alTerminar);
                } catch (Exception e) {
                    grabadora = null;
                    ServicioGrabacion.soltar(this);
                    aviso(textoError(e));
                }
                refrescar.run();
            }, 550);
        }, espera * 1000L);
    }

    /**
     * Si la grabación siguió en segundo plano mientras Android cerraba la pantalla, vuelve a la
     * pantalla de grabar (o a la de revisar, si ya terminó).
     */
    private void grRecuperar() {
        Grabadora s = ServicioGrabacion.grabadora;
        if (s == null || grabadora != null) return;
        if (s.estado() == Grabadora.DETENIDA) {
            grMarcos = s.marcos();
            ServicioGrabacion.soltar(this);
            if (grMarcos > 0) {
                aviso("Tu grabación terminó mientras estabas fuera. Está lista para revisarla.");
                empezar(this::grPasoRevisar, this::grManual);
            }
            return;
        }
        grabadora = s;
        aviso("Tu grabación sigue en curso.");
        if (asistente()) {
            grPasoGrabar();
        } else {
            grManual();
        }
        grLatidoRecuperado();
    }

    /** Vuelve a poner en marcha el reloj de la pantalla de grabar tras recuperarla. */
    private void grLatidoRecuperado() {
        final int id = pantallaId;
        final Runnable alTerminar = () -> empezar(this::grPasoRevisar, this::grManual);
        final Runnable refrescar = grRefrescarUi;
        if (refrescar != null) grLatido(id, refrescar, alTerminar);
    }

    /** Cada segundo actualiza el tiempo y revisa si la grabación terminó sola o falló. */
    private void grLatido(final int id, final Runnable refrescar, final Runnable alTerminar) {
        contenido.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (id != pantallaId || grabadora == null) return;
                if (grabadora.error() != null) {
                    grTerminar(alTerminar, grabadora.error());
                    return;
                }
                if (grabadora.llegoAlLimite()) {
                    grTerminar(alTerminar, "Llegaste al máximo de 30 minutos y la grabación se "
                            + "detuvo sola.");
                    return;
                }
                if (grabadora.estado() == Grabadora.DETENIDA) {
                    // Se terminó desde el aviso de la barra de notificaciones.
                    grTerminar(alTerminar, "La grabación terminó.");
                    return;
                }
                refrescar.run();
                contenido.postDelayed(this, 1000);
            }
        }, 1000);
    }

    /** Resumen de la grabación terminada y botones para escuchar tramos. */
    private void grBloqueRevision() {
        final int id = pantallaId;
        final TextView estado = texto("Grabaste " + duracion(grMarcos) + ". Revisando el volumen.");
        estado.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        final File f = grArchivo();
        new Thread(() -> {
            String nivel;
            try {
                int pico = Audio.picoPcm(f);
                if (pico < 2500) {
                    nivel = "Se grabó muy bajito. Acércate más al micrófono o habla más fuerte y "
                            + "vuelve a grabar. Si no, súbele el volumen después, en la mezcla.";
                } else if (pico >= 32000) {
                    nivel = "El sonido llegó al máximo y puede haberse distorsionado. Aléjate un poco "
                            + "del micrófono o habla más suave y vuelve a grabar.";
                } else {
                    nivel = "El volumen de la grabación es bueno.";
                }
            } catch (Throwable e) {
                nivel = "No pude revisar el volumen.";
            }
            final String texto = "Grabaste " + duracion(grMarcos) + ". " + nivel;
            runOnUiThread(() -> {
                if (id == pantallaId) estado.setText(texto);
            });
        }).start();
        boton("Escuchar el principio", () -> grEscuchar(estado, 0));
        if (grMarcos > 40L * Audio.HZ) {
            boton("Escuchar un tramo del medio", () -> grEscuchar(estado, grMarcos / 2 - 10L * Audio.HZ));
        }
        if (grMarcos > 25L * Audio.HZ) {
            boton("Escuchar el final", () -> grEscuchar(estado, grMarcos - 20L * Audio.HZ));
        }
        texto("Cada botón reproduce unos 20 segundos. Para oír la grabación completa, guárdala y "
                + "reprodúcela desde la pantalla de guardado.");
    }

    private void grEscuchar(final TextView estado, final long desde) {
        detenerVista();
        if (tts != null) tts.stop();
        final int id = pantallaId;
        final File f = grArchivo();
        estado.setText("Preparando el fragmento.");
        new Thread(() -> {
            short[] datos = null;
            String error = null;
            try {
                datos = Audio.tramo(f, desde, 20);
            } catch (Throwable e) {
                error = textoError(e);
            }
            final short[] d = datos;
            final String falla = error;
            runOnUiThread(() -> {
                if (id != pantallaId) return;
                if (falla != null) {
                    estado.setText(falla);
                    return;
                }
                estado.setText("Escuchando un fragmento de la grabación.");
                reproducir(d, () -> {
                    if (id != pantallaId) return;
                    estado.setText("Terminó el fragmento. Grabaste " + duracion(grMarcos) + ".");
                });
            });
        }).start();
    }

    private void grBloqueGuardar(final Runnable volverAqui) {
        final EditText nombre = campoNombre("Nombre del archivo", grNombreSalida);
        ciclo("Formato", new String[] {"M4A, recomendado: pesa poco y suena bien",
                "WAV, sin compresión: pesa mucho"}, () -> grFormato, v -> grFormato = v);
        boton("Guardar la grabación", () -> {
            grNombreSalida = nombre.getText().toString();
            grGuardar(volverAqui);
        });
    }

    private void grGuardar(final Runnable volverAqui) {
        final boolean wav = grFormato == 1;
        final String nombre = nombreArchivo(grNombreSalida, "Grabación") + (wav ? ".wav" : ".m4a");
        final String mime = wav ? "audio/x-wav" : "audio/mp4";
        final File tmp = cache(wav ? "grab_salida.wav" : "grab_salida.m4a");
        final File pcm = grArchivo();
        final Uri[] resultado = new Uri[1];
        trabajar("Guardando la grabación",
                "Estoy guardando tu grabación. Mantén la aplicación abierta.",
                (p, c) -> {
                    try {
                        tmp.delete();
                        if (wav) Audio.pcmAWav(pcm, tmp, p, c);
                        else Audio.pcmAM4a(pcm, tmp, p, c);
                        resultado[0] = Audio.guardar(this, tmp, nombre, mime, false);
                    } finally {
                        tmp.delete();
                    }
                },
                () -> grResultado(resultado[0], nombre, mime), volverAqui);
    }

    private void grResultado(final Uri uri, String nombre, final String mime) {
        final String guardado = Audio.nombreGuardado(this, uri, nombre);
        ultimaMezclaUri = uri;
        ultimaMezclaNombre = guardado;
        nuevaPantalla("Grabación guardada", this::volverAlMenuFunciones);
        String t = "Tu grabación se guardó en la carpeta Música, dentro de la carpeta " + Audio.CARPETA
                + ", con el nombre " + guardado + ". Ya puedes usarla en las demás funciones.";
        texto(t);
        guia("Listo. " + t);
        boton("Reproducir la grabación", () -> abrirArchivo(uri, mime));
        boton("Compartir la grabación", () -> compartir(uri, mime));
        boton("Mezclarla con música de fondo", () ->
                mzCargar(true, uri, guardado,
                        () -> empezar(this::mzPasoMusica, this::mzManual), this::volverAlMenuFunciones));
        boton("Crear un video con esta grabación", () -> vdUsarAudioExistente(uri, guardado));
        boton("Cambiarle la voz con efectos", () ->
                vzCargar(uri, guardado, () -> empezar(this::vzPasoEfecto, this::vzManual),
                        this::volverAlMenuFunciones));
        boton("Grabar otro audio", () -> {
            grMarcos = 0;
            grArchivo().delete();
            empezar(this::grPasoPreparar, this::grManual);
        });
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    // ----- Pasos guiados -----

    private void grInicio() {
        nuevaPantalla("Grabar un audio", this::volverAlMenuFunciones);
        String t = "Vamos a grabar un audio con el micrófono del teléfono. Te guiaré paso a paso: "
                + "preparar la grabación, grabar, revisarla y guardarla. Después podrás mezclarla con "
                + "música, ponerla en un video o cambiarle la voz.";
        texto(t);
        guia(t);
        boton("Comenzar", this::grPasoPreparar);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void grPasoPreparar() {
        nuevaPantalla("Paso 1: preparar la grabación", this::grInicio);
        String t = "Busca un lugar silencioso. Sostén el teléfono a unos veinte centímetros de tu "
                + "boca, sin tapar el micrófono, que suele estar en la parte de abajo. Mientras "
                + "grabas, el teléfono no debe hablar: si usas un lector de pantalla, usa audífonos "
                + "o evita tocar la pantalla, porque su voz podría quedar grabada. Al tocar Empezar "
                + "a grabar hay una espera, que puedes cambiar, y suena un pitido justo cuando "
                + "empieza la grabación. Puedes grabar hasta 30 minutos. Puedes salir de la "
                + "aplicación mientras grabas, por ejemplo para grabar un tutorial en otra "
                + "aplicación: la grabación sigue en segundo plano y verás un aviso en la barra de "
                + "notificaciones con los botones Pausar y Terminar. Con una espera de 10 segundos "
                + "te da tiempo de ir a la otra aplicación. La primera vez, Android te pedirá permiso "
                + "para usar el micrófono y para mostrar avisos.";
        texto(t);
        guia(t);
        boton("Siguiente: grabar", this::grPasoGrabar);
        boton("Atrás", this::grInicio);
    }

    private void grPasoGrabar() {
        nuevaPantalla("Paso 2: grabar", this::grPasoPreparar);
        String t;
        if (grMarcos > 0) {
            t = "Ya tienes una grabación de " + duracion(grMarcos) + ". Si empiezas a grabar de "
                    + "nuevo, se reemplazará.";
            texto(t);
            boton("Seguir con la grabación que ya tengo", this::grPasoRevisar);
        } else {
            t = "Toca Empezar a grabar. Cuando termines, toca Terminar y revisar la grabación.";
            texto(t);
        }
        guia(t);
        grBloqueGrabacion(this::grPasoRevisar, this::grPasoPreparar);
        boton("Atrás", this::grPasoPreparar);
    }

    private void grPasoRevisar() {
        nuevaPantalla("Paso 3: revisar la grabación", this::grPasoGrabar);
        String t = "Escucha tu grabación y dime si te gusta. Si no, puedes grabarla otra vez.";
        texto(t);
        guia(t);
        grBloqueRevision();
        boton("Siguiente: guardar", this::grPasoGuardar);
        boton("Grabar otra vez", this::grPasoGrabar);
        boton("Atrás", this::grPasoGrabar);
    }

    private void grPasoGuardar() {
        nuevaPantalla("Paso 4: guardar", this::grPasoRevisar);
        String t = "Último paso. Elige el nombre y el formato, y guarda la grabación.";
        texto(t);
        guia(t);
        grBloqueGuardar(this::grPasoGuardar);
        boton("Atrás", this::grPasoRevisar);
    }

    // ----- Modo manual -----

    private void grManual() {
        nuevaPantalla("Grabar audio, modo manual", this::volverAlMenuFunciones);
        texto("En modo manual tienes todo en esta pantalla, sin pasos guiados. Mientras grabas, el "
                + "teléfono no debe hablar: usa audífonos si tienes lector de pantalla.");
        encabezado("Grabar");
        if (grMarcos > 0 && !grGrabando()) {
            texto("Ya tienes una grabación de " + duracion(grMarcos) + ". Si empiezas a grabar de "
                    + "nuevo, se reemplazará.");
        }
        grBloqueGrabacion(this::grManual, this::volverAlMenuFunciones);
        if (grMarcos > 0 && !grGrabando()) {
            encabezado("Revisar");
            grBloqueRevision();
            encabezado("Guardar");
            grBloqueGuardar(this::grManual);
        }
        boton("Volver al menú", () -> volver.run());
    }

    // =====================================================================
    // CONVERTIR UN VIDEO EN AUDIO (versión 0.7, sugerencia de Leo, de México)
    // =====================================================================

    private static String sinExtension(String nombre) {
        String n = nombre == null ? "" : nombre.trim();
        int p = n.lastIndexOf('.');
        if (p > 0 && n.length() - p <= 5) n = n.substring(0, p);
        return n;
    }

    private void eaUsarVideo(Uri u, String nombre, Video.Info info) {
        eaVideoUri = u;
        eaVideoNombre = nombre;
        eaInfo = info;
        String base = sinExtension(nombre);
        eaNombreSalida = base.isEmpty() ? "Audio del video" : "Audio de " + base;
    }

    private void eaBloqueVideo(final Runnable refrescar) {
        boolean hay = eaInfo != null;
        if (hay) {
            texto("Video: " + eaVideoNombre + ". Dura " + textoDuracion(Math.round(eaInfo.seg)) + ". "
                    + (eaInfo.audio ? "Tiene audio."
                    : "No tiene audio, así que no hay nada que convertir. Elige otro video."));
        } else {
            texto("Todavía no elegiste el video.");
        }
        boton(hay ? "Cambiar el video" : "Elegir el video", () ->
                elegirArchivo(PEDIDO_VIDEO, "video/*", false, uris -> {
                    final Uri u = uris.get(0);
                    final String nombre = nombreDe(u);
                    final Video.Info[] info = new Video.Info[1];
                    trabajar("Revisando el video", "Estoy leyendo los datos de " + nombre + ".",
                            (p, c) -> info[0] = Video.info(this, u),
                            () -> {
                                eaUsarVideo(u, nombre, info[0]);
                                refrescar.run();
                            }, refrescar);
                }));
    }

    private boolean eaListo() {
        return eaInfo != null && eaInfo.audio;
    }

    private void eaBloqueExportar(final Runnable volverAqui) {
        if (!eaListo()) return;
        texto("Se guardará solo el sonido del video, sin la imagen. Si el audio del video está en AAC, "
                + "que es lo normal, y eliges M4A, se copia tal cual: es muy rápido y no pierde "
                + "calidad. Con otros audios se lee y se vuelve a codificar.");
        final EditText nombre = campoNombre("Nombre del archivo", eaNombreSalida);
        ciclo("Formato", new String[] {"M4A, recomendado: pesa poco y suena bien",
                "WAV, sin compresión: pesa mucho"}, () -> eaFormato, v -> eaFormato = v);
        boton("Convertir el video en audio", () -> {
            eaNombreSalida = nombre.getText().toString();
            eaExportar(volverAqui);
        });
    }

    private void eaExportar(final Runnable volverAqui) {
        final Uri video = eaVideoUri;
        final boolean wav = eaFormato == 1;
        final String nombre = nombreArchivo(eaNombreSalida, "Audio del video")
                + (wav ? ".wav" : ".m4a");
        final String mime = wav ? "audio/x-wav" : "audio/mp4";
        final File tmp = cache(wav ? "ea_salida.wav" : "ea_salida.m4a");
        final File pcm = cache("ea_audio.pcm");
        final Uri[] resultado = new Uri[1];
        final boolean[] directo = {false};
        trabajar("Convirtiendo el video en audio",
                "Estoy sacando el sonido de tu video. Mantén la aplicación abierta.",
                (p, c) -> {
                    try {
                        tmp.delete();
                        directo[0] = Audio.extraerAudio(this, video, wav, pcm, tmp, p, c);
                        resultado[0] = Audio.guardar(this, tmp, nombre, mime, false);
                        p.porcentaje(100);
                    } finally {
                        tmp.delete();
                        pcm.delete();
                    }
                },
                () -> eaResultado(resultado[0], nombre, mime, directo[0]), volverAqui);
    }

    private void eaResultado(final Uri uri, String nombre, final String mime, boolean directo) {
        final String guardado = Audio.nombreGuardado(this, uri, nombre);
        ultimaMezclaUri = uri;
        ultimaMezclaNombre = guardado;
        nuevaPantalla("Audio guardado", this::volverAlMenuFunciones);
        String t = "El audio de tu video se guardó en la carpeta Música, dentro de la carpeta "
                + Audio.CARPETA + ", con el nombre " + guardado + "."
                + (directo ? " Se copió sin volver a codificarlo, así que tiene la misma calidad "
                + "que el original." : "")
                + " Ya puedes usarlo en las demás funciones.";
        texto(t);
        guia("Listo. " + t);
        boton("Reproducir el audio", () -> abrirArchivo(uri, mime));
        boton("Compartir el audio", () -> compartir(uri, mime));
        boton("Mezclarlo con música de fondo", () ->
                mzCargar(true, uri, guardado,
                        () -> empezar(this::mzPasoMusica, this::mzManual), this::volverAlMenuFunciones));
        boton("Cambiarle la voz con efectos", () ->
                vzCargar(uri, guardado, () -> empezar(this::vzPasoEfecto, this::vzManual),
                        this::volverAlMenuFunciones));
        boton("Transcribirlo a texto", () ->
                trCargar(uri, guardado, () -> empezar(this::trPasoOpciones, this::trManual),
                        this::volverAlMenuFunciones));
        boton("Crear un video con este audio y con imágenes", () ->
                vdUsarAudioExistente(uri, guardado));
        boton("Convertir otro video", () -> {
            eaInfo = null;
            empezar(this::eaPasoVideo, this::eaManual);
        });
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    // ----- Pasos guiados -----

    private void eaInicio() {
        nuevaPantalla("Convertir un video en audio", this::volverAlMenuFunciones);
        String t = "Vamos a sacar el sonido de un video del teléfono y guardarlo como un archivo de "
                + "audio. Te guiaré paso a paso: elegir el video y guardar el audio. Después podrás "
                + "mezclarlo con música, cambiarle la voz, transcribirlo o ponerlo en otro video.";
        texto(t);
        guia(t);
        boton("Comenzar", this::eaPasoVideo);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void eaPasoVideo() {
        nuevaPantalla("Paso 1: el video", this::eaInicio);
        String t = "Elige el video del que quieres sacar el audio.";
        texto(t);
        guia(t);
        eaBloqueVideo(this::eaPasoVideo);
        if (eaListo()) boton("Siguiente: guardar el audio", this::eaPasoGuardar);
        boton("Atrás", this::eaInicio);
    }

    private void eaPasoGuardar() {
        nuevaPantalla("Paso 2: guardar el audio", this::eaPasoVideo);
        String t = "Último paso. Elige el nombre y el formato, y convierte el video en audio.";
        texto(t);
        guia(t);
        eaBloqueExportar(this::eaPasoGuardar);
        boton("Atrás", this::eaPasoVideo);
    }

    // ----- Modo manual -----

    private void eaManual() {
        nuevaPantalla("Convertir video en audio, modo manual", this::volverAlMenuFunciones);
        texto("En modo manual tienes todas las opciones en esta pantalla, sin pasos guiados.");
        encabezado("Video");
        eaBloqueVideo(this::eaManual);
        if (!eaListo()) {
            texto("Cuando elijas un video con audio, aparecerán los demás ajustes.");
            boton("Volver al menú", this::volverAlMenuFunciones);
            return;
        }
        encabezado("Guardar el audio");
        eaBloqueExportar(this::eaManual);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    // =====================================================================
    // USAR SOLO UN FRAGMENTO DE UN AUDIO (versión 0.7, sugerencia de Vivi Beliu, de Argentina)
    // =====================================================================

    /** Convierte "1:05", "65", "1:02:30" o "0:30,5" en segundos. Devuelve -1 si no se entiende. */
    private static double leerTiempo(String s) {
        if (s == null) return -1;
        String t = s.trim().replace(',', '.');
        if (t.isEmpty()) return -1;
        String[] p = t.split(":", -1);
        if (p.length > 3) return -1;
        double total = 0;
        try {
            for (int i = 0; i < p.length; i++) {
                String x = p[i].trim();
                if (x.isEmpty()) return -1;
                double v = Double.parseDouble(x);
                if (v < 0 || Double.isNaN(v) || Double.isInfinite(v)) return -1;
                if (i > 0 && v >= 60) return -1;
                total = total * 60 + v;
            }
        } catch (NumberFormatException e) {
            return -1;
        }
        return total;
    }

    /** Un tiempo en segundos como minutos y segundos, por ejemplo 1:05. */
    private static String formatoTiempo(long marcos) {
        long seg = marcos / Audio.HZ;
        long h = seg / 3600;
        long m = (seg % 3600) / 60;
        long s = seg % 60;
        if (h > 0) return h + ":" + String.format(Locale.US, "%02d:%02d", m, s);
        return m + ":" + String.format(Locale.US, "%02d", s);
    }

    /** Lo que se dice de la duración de un audio, con o sin fragmento. */
    private static String textoFragmento(Frag f, long usados) {
        if (f.activo()) {
            return "Usas un fragmento de " + duracion(usados) + ", de un audio que dura "
                    + duracion(f.marcos) + ".";
        }
        return "Dura " + duracion(usados) + ".";
    }

    /**
     * Lee los dos cuadros de tiempo. Devuelve {inicio, fin} en marcos, o null si hay algo mal, y en
     * ese caso lo explica en estado.
     */
    private long[] leerFragmento(Frag f, String sDesde, String sHasta, TextView estado) {
        double desde = 0;
        if (sDesde != null && !sDesde.trim().isEmpty()) {
            desde = leerTiempo(sDesde);
            if (desde < 0) {
                estado.setText("No entendí el tiempo " + sDesde.trim() + ". Escríbelo como minutos y "
                        + "segundos, por ejemplo 1:05.");
                return null;
            }
        }
        double total = f.marcos / (double) Audio.HZ;
        double hasta = total;
        if (sHasta != null && !sHasta.trim().isEmpty()) {
            hasta = leerTiempo(sHasta);
            if (hasta < 0) {
                estado.setText("No entendí el tiempo " + sHasta.trim() + ". Escríbelo como minutos y "
                        + "segundos, por ejemplo 1:35, o déjalo vacío para llegar al final.");
                return null;
            }
        }
        if (hasta > total) hasta = total;
        if (desde >= total) {
            estado.setText("El audio dura " + textoDuracion(Math.round(total)) + ", así que no puede "
                    + "empezar en " + sDesde.trim() + ".");
            return null;
        }
        if (hasta - desde < 1) {
            estado.setText("El fragmento tiene que durar al menos un segundo. Revisa que el final "
                    + "sea mayor que el inicio.");
            return null;
        }
        return new long[] {Math.round(desde * Audio.HZ), Math.round(hasta * Audio.HZ)};
    }

    /**
     * Los controles para usar solo un fragmento de un audio, por ejemplo el estribillo de una
     * canción. El audio entero está en f.completo y el fragmento se guarda en destino. Cuando cambia
     * el audio que se usa, se avisa con alCambiar (archivo y marcos) y se vuelve a dibujar la pantalla
     * con refrescar.
     */
    private void bloqueFragmento(final String que, final Frag f, final File destino,
            final BiConsumer<File, Long> alCambiar, final Runnable refrescar) {
        if (f.completo == null || f.marcos <= 0) return;
        encabezado("Usar solo un fragmento");
        texto("Si " + que + " tiene una introducción larga u otras partes que no quieres, puedes usar "
                + "solo un fragmento, por ejemplo el estribillo de una canción. Escribe dónde empieza "
                + "y dónde termina, en minutos y segundos, como 1:05. Si dejas el final vacío, se usa "
                + "hasta el final del audio. Con Escuchar el fragmento compruebas el inicio, y con "
                + "Escuchar el final del fragmento compruebas dónde termina.");
        final TextView estado = texto(f.activo()
                ? "Usas el fragmento que va de " + formatoTiempo(f.ini) + " a "
                + formatoTiempo(f.fin > 0 ? f.fin : f.marcos) + ". El audio entero dura "
                + duracion(f.marcos) + "."
                : "Usas el audio entero, que dura " + duracion(f.marcos) + ".");
        estado.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        final EditText desde = campoNombre("Desde (minutos:segundos, por ejemplo 1:05)",
                f.activo() ? formatoTiempo(f.ini) : f.textoIni);
        final EditText hasta = campoNombre("Hasta (minutos:segundos, vacío para llegar al final)",
                f.activo() ? (f.fin > 0 && f.fin < f.marcos ? formatoTiempo(f.fin) : "") : f.textoFin);
        boton("Escuchar el fragmento", () -> {
            long[] r = leerFragmento(f, desde.getText().toString(), hasta.getText().toString(), estado);
            if (r != null) fragEscuchar(f, estado, r[0], r[1], false);
        });
        boton("Escuchar el final del fragmento", () -> {
            long[] r = leerFragmento(f, desde.getText().toString(), hasta.getText().toString(), estado);
            if (r != null) fragEscuchar(f, estado, r[0], r[1], true);
        });
        boton("Usar este fragmento", () -> {
            long[] r = leerFragmento(f, desde.getText().toString(), hasta.getText().toString(), estado);
            if (r == null) return;
            f.textoIni = desde.getText().toString();
            f.textoFin = hasta.getText().toString();
            final long ini = r[0];
            final long fin = r[1];
            if (ini <= 0 && fin >= f.marcos) {
                f.ini = 0;
                f.fin = 0;
                alCambiar.accept(f.completo, f.marcos);
                aviso("Usas el audio entero.");
                refrescar.run();
                return;
            }
            trabajar("Preparando el fragmento",
                    "Estoy cortando el fragmento del audio. Mantén la aplicación abierta.",
                    (p, c) -> Audio.recortarPcm(f.completo, destino, ini, fin, p, c),
                    () -> {
                        f.ini = ini;
                        f.fin = fin;
                        alCambiar.accept(destino, fin - ini);
                        refrescar.run();
                        String m = "Listo. Ahora usas el fragmento de " + formatoTiempo(ini) + " a "
                                + formatoTiempo(fin) + ", que dura " + duracion(fin - ini) + ".";
                        aviso(m);
                        guia(m);
                    }, refrescar);
        });
        if (f.activo()) {
            boton("Volver a usar el audio entero", () -> {
                f.ini = 0;
                f.fin = 0;
                f.textoIni = "";
                f.textoFin = "";
                alCambiar.accept(f.completo, f.marcos);
                aviso("Ahora usas el audio entero.");
                refrescar.run();
            });
        }
    }

    /** Reproduce hasta 20 segundos del fragmento, desde el principio o los últimos 10 segundos. */
    private void fragEscuchar(final Frag f, final TextView estado, final long ini, final long fin,
            final boolean final10) {
        detenerVista();
        if (tts != null) tts.stop();
        final int id = pantallaId;
        final long largo = fin - ini;
        final long desde = final10 ? Math.max(ini, fin - 10L * Audio.HZ) : ini;
        final long hasta = Math.min(fin, desde + (final10 ? 10L : 20L) * Audio.HZ);
        estado.setText("Preparando el fragmento.");
        new Thread(() -> {
            short[] datos = null;
            String error = null;
            try {
                int seg = (int) Math.max(1, (hasta - desde + Audio.HZ - 1) / Audio.HZ);
                short[] t = Audio.tramo(f.completo, desde, seg);
                int n = (int) Math.min(t.length / 2, hasta - desde);
                datos = Arrays.copyOf(t, 2 * Math.max(0, n));
            } catch (Throwable e) {
                error = textoError(e);
            }
            final short[] d = datos;
            final String falla = error;
            runOnUiThread(() -> {
                if (id != pantallaId) return;
                if (falla != null) {
                    estado.setText(falla);
                    return;
                }
                estado.setText(final10 ? "Escuchando el final del fragmento."
                        : "Escuchando el inicio del fragmento. El fragmento dura " + duracion(largo)
                        + (largo > 20L * Audio.HZ ? " y escuchas los primeros 20 segundos." : "."));
                reproducir(d, () -> {
                    if (id != pantallaId) return;
                    estado.setText("Terminó. El fragmento va de " + formatoTiempo(ini) + " a "
                            + formatoTiempo(fin) + " y dura " + duracion(largo) + ".");
                });
            });
        }).start();
    }

    /** Pone el audio del video con imágenes y reinicia su fragmento. */
    private void vdFijarAudio(String nombre, File pcm, long marcos) {
        vdAudioNombre = nombre;
        vdAudioPcm = pcm;
        vdAudioMarcos = marcos;
        vdFrag.nuevo(pcm, marcos);
    }

    private void vdBloqueFragmento(final Runnable refrescar) {
        if (vdAudioPcm == null) return;
        bloqueFragmento("el audio", vdFrag, cache("video_audio_frag.pcm"), (archivo, marcos) -> {
            vdAudioPcm = archivo;
            vdAudioMarcos = marcos;
        }, refrescar);
    }

    private void mzBloqueFragmento(final Runnable refrescar) {
        if (mzMusPcm == null) return;
        bloqueFragmento("la música", mzFrag, cache("mezcla_musica_frag.pcm"), (archivo, marcos) -> {
            mzMusPcm = archivo;
            mzMusMarcos = marcos;
        }, refrescar);
    }

    private void avBloqueFragmento(final Runnable refrescar) {
        if (avNuevoPcm == null) return;
        bloqueFragmento("el audio nuevo", avFrag, cache("av_nuevo_frag.pcm"), (archivo, marcos) -> {
            avNuevoPcm = archivo;
            avNuevoMarcos = marcos;
        }, refrescar);
    }

    /** Aplica a un audio recién abierto el fragmento guardado en un proyecto. */
    private void vdFragmentoDeProyecto(double iniSeg, double finSeg, final Runnable luego) {
        final long total = vdFrag.marcos;
        final long ini = Math.max(0, Math.round(iniSeg * Audio.HZ));
        final long fin = finSeg > 0 ? Math.min(total, Math.round(finSeg * Audio.HZ)) : total;
        if (total <= 0 || ini >= total || fin - ini < Audio.HZ || (ini <= 0 && fin >= total)) {
            luego.run();
            return;
        }
        final File destino = cache("video_audio_frag.pcm");
        trabajar("Preparando el fragmento",
                "Estoy cortando el fragmento del audio del proyecto. Mantén la aplicación abierta.",
                (p, c) -> Audio.recortarPcm(vdFrag.completo, destino, ini, fin, p, c),
                () -> {
                    vdFrag.ini = ini;
                    vdFrag.fin = fin;
                    vdAudioPcm = destino;
                    vdAudioMarcos = fin - ini;
                    luego.run();
                }, luego);
    }

    // =====================================================================
    // CLAVE DE GEMINI
    // =====================================================================

    private String claveGemini() {
        String c = prefs.getString("gm_clave", "");
        return c == null ? "" : c.trim();
    }

    /** Sigue con siguiente si ya hay clave guardada; si no, la pide primero. */
    private void conClave(Runnable siguiente, Runnable atras) {
        if (claveGemini().isEmpty()) mostrarClave(siguiente, atras);
        else siguiente.run();
    }

    private void claveBloque(Runnable refrescar) {
        String c = claveGemini();
        if (c.isEmpty()) {
            texto("Todavía no has puesto tu clave de Gemini.");
        } else {
            texto("Clave de Gemini guardada. Termina en " + c.substring(Math.max(0, c.length() - 4))
                    + ".");
        }
        boton(c.isEmpty() ? "Poner mi clave de Gemini" : "Cambiar mi clave de Gemini",
                () -> mostrarClave(refrescar, refrescar));
    }

    private void mostrarClave(final Runnable alGuardar, final Runnable atras) {
        nuevaPantalla("Clave de Gemini", atras);
        String t = "Para transcribir audios y describir imágenes, la aplicación usa Gemini, de Google, "
                + "con tu propia clave gratuita. La clave se guarda solo en este teléfono y se envía "
                + "únicamente a Google. Puedes conseguirla gratis con tu cuenta de Google.";
        texto(t);
        guia(t);
        final String actual = claveGemini();
        if (!actual.isEmpty()) {
            texto("Ya hay una clave guardada que termina en "
                    + actual.substring(Math.max(0, actual.length() - 4))
                    + ". Si escribes otra, reemplaza a la anterior.");
        }
        final EditText campo = campoNombre("Escribe o pega tu clave de Gemini", "");
        campo.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        final TextView estado = texto("");
        estado.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        boton("Guardar la clave", () -> {
            String k = campo.getText().toString().trim();
            if (k.length() < 20 || k.contains(" ")) {
                estado.setText("La clave parece incompleta. Pégala completa, sin espacios.");
                return;
            }
            prefs.edit().putString("gm_clave", k).apply();
            Gemini.olvidar();
            aviso("Clave guardada.");
            alGuardar.run();
        });
        boton("Probar la clave", () -> {
            String escrita = campo.getText().toString().trim();
            final String k = escrita.isEmpty() ? actual : escrita;
            if (k.isEmpty()) {
                estado.setText("Primero escribe tu clave.");
                return;
            }
            estado.setText("Probando la clave, un momento.");
            final int id = pantallaId;
            new Thread(() -> {
                String r;
                try {
                    String[] m = Gemini.modelos(k);
                    r = "La clave funciona. Usaré los modelos " + m[0] + " y " + m[1] + ".";
                } catch (Exception e) {
                    r = textoError(e);
                }
                final String res = r;
                runOnUiThread(() -> {
                    if (id == pantallaId) estado.setText(res);
                });
            }).start();
        });
        if (!actual.isEmpty()) {
            boton("Borrar la clave guardada", () -> {
                prefs.edit().remove("gm_clave").apply();
                Gemini.olvidar();
                mostrarClave(alGuardar, atras);
            });
        }
        boton("Cómo conseguir una clave gratis", () -> abrir(Gemini.URL_CLAVE));
        boton("Volver", atras);
    }

    // =====================================================================
    // TRANSCRIBIR UN AUDIO A TEXTO
    // =====================================================================

    private void trReiniciar() {
        trPcm = null;
        trNombre = null;
        trTexto = null;
        trArchivo = null;
        trFalla = null;
        trParcial.setLength(0);
        trNombreSalida = "Transcripción";
        limpiarCache();
    }

    private void trBloqueAudio(final Runnable refrescar) {
        boolean hay = trPcm != null;
        if (hay) {
            texto("Audio: " + trNombre + ". Dura " + duracion(trMarcos) + ".");
        } else {
            texto("Todavía no elegiste el audio.");
        }
        boton(hay ? "Cambiar el audio" : "Elegir el audio", () ->
                elegirArchivo(PEDIDO_TRANSCRIPCION, "audio/*", false, uris ->
                        trCargar(uris.get(0), nombreDe(uris.get(0)), refrescar, refrescar)));
    }

    private void trCargar(final Uri u, final String nombre, final Runnable alTerminar,
            final Runnable atras) {
        final File pcm = cache("trans_audio.pcm");
        trPcm = null;
        prepararAudio(u, nombre, pcm, marcos -> {
            trNombre = nombre;
            trPcm = pcm;
            trMarcos = marcos;
            int punto = nombre.lastIndexOf('.');
            String base = punto > 0 ? nombre.substring(0, punto) : nombre;
            trNombreSalida = base + " - transcripción";
            alTerminar.run();
        }, atras);
    }

    private void trBloqueOpciones() {
        ciclo("Idioma del audio", Transcribir.IDIOMAS, () -> trIdioma, v -> trIdioma = v);
        casilla("Marcar quién habla cuando cambie la persona (Hablante 1, Hablante 2...)",
                trHablantes, m -> trHablantes = m);
    }

    private String trTextoAviso() {
        long seg = trMarcos / Audio.HZ;
        int partes = Transcribir.partesDe(seg);
        return "Tu audio dura " + textoDuracion(seg) + ". Se enviará a Gemini, de Google, con tu "
                + "clave, en " + partes + (partes == 1 ? " parte" : " partes de unos 10 minutos")
                + ". Cada parte usa una solicitud del cupo de tu clave. Con el nivel gratuito, Google "
                + "puede usar lo que envías para mejorar sus productos, así que no transcribas audios "
                + "privados o confidenciales. La transcripción puede tener errores: revísala. Si "
                + "marcas a los hablantes, los números pueden cambiar de una parte a otra.";
    }

    private void trBloqueEjecutar(final Runnable volverAqui) {
        if (trMarcos / Audio.HZ > Transcribir.MAX_SEG) {
            texto("Este audio es demasiado largo. Puedo transcribir hasta "
                    + textoDuracion(Transcribir.MAX_SEG) + ". Elige uno más corto.");
            return;
        }
        final EditText nombre = campoNombre("Nombre del archivo de texto", trNombreSalida);
        boton("Transcribir y guardar", () -> {
            trNombreSalida = nombre.getText().toString();
            conClave(() -> trTranscribir(volverAqui), volverAqui);
        });
    }

    private void trTranscribir(final Runnable volverAqui) {
        final File pcm = trPcm;
        final File mono = cache("trans_16k.pcm");
        final String clave = claveGemini();
        final int idioma = trIdioma;
        final boolean hablantes = trHablantes;
        final String nombre = nombreArchivo(trNombreSalida, "Transcripción") + ".txt";
        trParcial.setLength(0);
        trFalla = null;
        trTexto = null;
        trArchivo = null;
        trabajar("Transcribiendo el audio",
                "Estoy enviando tu audio a Gemini por partes. Puede tardar varios minutos. "
                        + "Mantén la aplicación abierta.",
                (p, c) -> {
                    try {
                        String res;
                        try {
                            res = Transcribir.transcribir(pcm, mono, clave, idioma, hablantes, p, c,
                                    trParcial);
                        } catch (Audio.Cancelacion e) {
                            throw e;
                        } catch (Exception e) {
                            if (trParcial.length() == 0) throw e;
                            trFalla = textoError(e);
                            res = trParcial.toString().trim();
                        }
                        trTexto = res;
                        if (trFalla == null) trArchivo = Audio.guardarTexto(this, res, nombre);
                    } finally {
                        mono.delete();
                    }
                },
                () -> trResultado(nombre), volverAqui);
    }

    private void trResultado(final String nombre) {
        final String texto = trTexto == null ? "" : trTexto;
        nuevaPantalla(trFalla == null ? "Transcripción lista" : "Transcripción incompleta",
                this::volverAlMenuFunciones);
        String t;
        if (trFalla != null) {
            t = "No pude terminar la transcripción. " + trFalla + " Esto es lo que alcancé a "
                    + "transcribir. Puedes guardarlo como archivo de texto.";
        } else {
            String guardado = Audio.nombreGuardado(this, trArchivo, nombre);
            String limpio = texto.trim();
            int palabras = limpio.isEmpty() ? 0 : limpio.split("\\s+").length;
            t = "Tu transcripción se guardó en la carpeta Documentos, dentro de la carpeta "
                    + Audio.CARPETA + ", con el nombre " + guardado + ". Tiene " + palabras
                    + " palabras.";
        }
        texto(t);
        guia(trFalla == null ? "Listo. " + t : t);
        final EditText cuerpo;
        if (texto.length() <= 60000) {
            TextView etiqueta = texto("Texto de la transcripción. Puedes corregirlo aquí.");
            cuerpo = new EditText(this);
            cuerpo.setId(View.generateViewId());
            cuerpo.setText(texto);
            cuerpo.setTextSize(18);
            cuerpo.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            cuerpo.setMinLines(5);
            etiqueta.setLabelFor(cuerpo.getId());
            contenido.addView(cuerpo, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            cuerpo = null;
            texto("El texto es muy largo para mostrarlo aquí. Ábrelo con tu aplicación de texto.");
        }
        final TextView estado = texto("");
        estado.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        if (trArchivo != null) {
            if (cuerpo != null) {
                boton("Guardar los cambios", () -> {
                    try {
                        trTexto = cuerpo.getText().toString();
                        Audio.reescribirTexto(this, trArchivo, trTexto);
                        estado.setText("Cambios guardados.");
                    } catch (Exception e) {
                        estado.setText("No pude guardar los cambios. " + textoError(e));
                    }
                });
            }
            boton("Abrir el archivo de texto", () -> abrirArchivo(trArchivo, "text/plain"));
            boton("Compartir el archivo de texto", () -> compartir(trArchivo, "text/plain"));
        } else if (!texto.isEmpty()) {
            boton("Guardar lo transcrito como archivo de texto", () -> {
                try {
                    String contenidoActual = cuerpo != null ? cuerpo.getText().toString() : trTexto;
                    trArchivo = Audio.guardarTexto(this, contenidoActual, nombre);
                    estado.setText("Guardado como " + Audio.nombreGuardado(this, trArchivo, nombre)
                            + " en Documentos.");
                } catch (Exception e) {
                    estado.setText("No pude guardarlo. " + textoError(e));
                }
            });
        }
        boton("Transcribir otro audio", () -> {
            trReiniciar();
            empezar(this::trInicio, this::trManual);
        });
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void trSrtInicio() {
        nuevaPantalla("Generar subtítulos SRT", this::volverAlMenuFunciones);
        texto("Gemini escuchará el audio y preparará un borrador SRT con marcas de tiempo estimadas. Requiere tu clave de Gemini y conexión; revisa y corrige cada tiempo y texto antes de usarlo.");
        if (trPcm == null || !trPcm.isFile()) {
            boton("Elegir audio", () -> elegirArchivo(PEDIDO_TRANSCRIPCION, "audio/*", false,
                    uris -> trCargar(uris.get(0), nombreDe(uris.get(0)), this::trSrtInicio, this::trSrtInicio)));
        } else {
            texto("Audio: " + trNombre + ". Duración aproximada: " + duracion(trMarcos) + ".");
            ciclo("Idioma del audio", Transcribir.IDIOMAS, () -> trIdioma, v -> trIdioma = v);
            claveBloque(this::trSrtInicio);
            boton("Elegir otro audio", () -> { trReiniciar(); trSrtInicio(); });
            boton("Crear borrador SRT", () -> conClave(this::trSrtGenerar, this::trSrtInicio));
        }
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void trSrtGenerar() {
        if (trPcm == null || !trPcm.isFile()) { aviso("Primero elige un audio."); return; }
        if (trMarcos / Audio.HZ > Transcribir.MAX_SEG) {
            aviso("El límite es " + textoDuracion(Transcribir.MAX_SEG) + ". Elige un audio más corto."); return;
        }
        final File audio = trPcm, mono = cache("trans_srt_16k.pcm");
        final String output = nombreArchivo(sinExtension(trNombre) + " - subtítulos", "Subtítulos") + ".srt";
        final String clave = claveGemini(); final int idioma = trIdioma;
        final StringBuilder partial = new StringBuilder(); final Uri[] saved = {null}; final String[] srt = {null};
        trabajar("Generando subtítulos SRT", "Se enviará el audio a Gemini por partes para estimar los tiempos. Puede tardar. Revisa el SRT antes de publicarlo.",
                (p, c) -> {
                    try {
                        srt[0] = Transcribir.subtitular(audio, mono, clave, idioma, p, c, partial);
                        saved[0] = Audio.guardarTexto(this, srt[0], output);
                    } finally { mono.delete(); }
                },
                () -> {
                    nuevaPantalla("Borrador SRT listo", this::trSrtInicio);
                    texto("Se guardó " + Audio.nombreGuardado(this, saved[0], output) + " en Documentos/Estudio Pro Company. Los tiempos son una estimación automática: corrige sincronización, palabras y nombres propios antes de usarlo.");
                    boton("Abrir y corregir subtítulos", () -> srtImportar(saved[0]));
                    boton("Abrir archivo SRT", () -> abrirArchivo(saved[0], "application/x-subrip"));
                    boton("Compartir archivo SRT", () -> compartir(saved[0], "application/x-subrip"));
                    boton("Generar otro SRT", () -> { trReiniciar(); trSrtInicio(); });
                    boton("Volver al menú", this::volverAlMenuFunciones);
                },
                () -> { mono.delete(); trSrtInicio(); });
    }

    // ----- Pasos guiados -----

    private void trInicio() {
        nuevaPantalla("Transcribir un audio a texto", this::volverAlMenuFunciones);
        String t = "Vamos a convertir un audio en texto con Gemini. Te guiaré paso a paso: elegir el "
                + "audio, elegir el idioma, revisar el aviso y tu clave, y transcribir. El resultado "
                + "es un archivo de texto que puedes corregir.";
        texto(t);
        guia(t);
        boton("Comenzar", this::trPasoAudio);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void trPasoAudio() {
        nuevaPantalla("Paso 1: el audio", this::trInicio);
        String t = "Elige el audio que quieres transcribir. Puede ser una clase, una nota de voz o "
                + "una grabación, en MP3, M4A, WAV u otros formatos.";
        texto(t);
        guia(t);
        trBloqueAudio(this::trPasoAudio);
        if (trPcm != null) boton("Siguiente: idioma y opciones", this::trPasoOpciones);
        boton("Atrás", this::trInicio);
    }

    private void trPasoOpciones() {
        nuevaPantalla("Paso 2: idioma y opciones", this::trPasoAudio);
        String t = "Elige el idioma del audio, o deja que Gemini lo detecte. Si hay varias personas "
                + "hablando, puedes pedir que se marque quién habla.";
        texto(t);
        guia(t);
        trBloqueOpciones();
        boton("Siguiente: aviso y clave", this::trPasoClave);
        boton("Atrás", this::trPasoAudio);
    }

    private void trPasoClave() {
        nuevaPantalla("Paso 3: aviso y clave", this::trPasoOpciones);
        String t = trTextoAviso();
        texto(t);
        guia(t);
        claveBloque(this::trPasoClave);
        boton("Siguiente: transcribir", this::trPasoTranscribir);
        boton("Atrás", this::trPasoOpciones);
    }

    private void trPasoTranscribir() {
        nuevaPantalla("Paso 4: transcribir y guardar", this::trPasoClave);
        String t = "Último paso. Elige el nombre del archivo de texto y empieza. Al terminar podrás "
                + "leer el texto, corregirlo, abrirlo o compartirlo.";
        texto(t);
        guia(t);
        trBloqueEjecutar(this::trPasoTranscribir);
        boton("Atrás", this::trPasoClave);
    }

    // ----- Modo manual -----

    private void trManual() {
        nuevaPantalla("Transcribir audio, modo manual", this::volverAlMenuFunciones);
        texto("En modo manual tienes todas las opciones en esta pantalla, sin pasos guiados.");
        encabezado("Audio");
        trBloqueAudio(this::trManual);
        if (trPcm == null) {
            texto("Cuando elijas el audio, aparecerán los demás ajustes.");
            boton("Volver al menú", this::volverAlMenuFunciones);
            return;
        }
        encabezado("Idioma y opciones");
        trBloqueOpciones();
        encabezado("Aviso y clave");
        texto(trTextoAviso());
        claveBloque(this::trManual);
        encabezado("Transcribir");
        trBloqueEjecutar(this::trManual);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    // =====================================================================
    // DESCRIBIR UNA IMAGEN Y HACERLE PREGUNTAS (versión 1.0)
    // =====================================================================

    /** Idioma que oye el micrófono al preguntar, según el idioma elegido para la descripción. */
    private static final String[] DS_VOZ = {"es-MX", "en-US", "pt-BR", "fr-FR"};

    private void dsReiniciar() {
        dsUri = null;
        dsNombre = null;
        dsTexto = null;
        dsConversacion = null;
        dsPreguntas.clear();
    }

    private void dsBloqueImagen(final Runnable refrescar) {
        if (dsUri != null) texto("Imagen: " + dsNombre + ".");
        else texto("Todavía no elegiste la imagen.");
        boton(dsUri != null ? "Cambiar la imagen" : "Elegir la imagen", () ->
                elegirOrigenImagenes(false, uris -> {
                    Uri u = uris.get(0);
                    dsReiniciar();
                    dsUri = u;
                    dsNombre = nombreDe(u);
                    aviso("Imagen elegida: " + dsNombre);
                    refrescar.run();
                }));
    }

    private void dsBloqueOpciones() {
        ciclo("Nivel de detalle", new String[] {"Breve, una o dos frases", "Detallada"},
                () -> prefs.getInt("desc_detalle", 0),
                v -> prefs.edit().putInt("desc_detalle", v).apply());
        ciclo("Idioma de la descripción y de las respuestas", Gemini.NOMBRES_IDIOMA_DESCRIPCION,
                () -> prefs.getInt("desc_idioma", 0),
                v -> prefs.edit().putInt("desc_idioma", v).apply());
    }

    private String dsTextoAviso() {
        return "Para describirla, la aplicación envía la imagen a Gemini, de Google, con tu clave. "
                + "La descripción usa una solicitud del cupo de tu clave, y cada pregunta que hagas "
                + "después usa otra. Con el nivel gratuito, Google puede usar lo que envías para "
                + "mejorar sus productos, así que no envíes imágenes privadas o confidenciales. "
                + "Gemini no identifica a las personas por su cara. La descripción y las respuestas "
                + "pueden tener errores: revísalas antes de confiar en ellas.";
    }

    private void dsBloqueEjecutar(final Runnable volverAqui) {
        if (dsUri == null) {
            texto("Primero elige la imagen.");
            return;
        }
        boton("Describir la imagen", () -> conClave(() -> dsDescribir(volverAqui), volverAqui));
    }

    private void dsDescribir(final Runnable volverAqui) {
        final Uri u = dsUri;
        final String clave = claveGemini();
        final int detalle = prefs.getInt("desc_detalle", 0);
        final int idioma = prefs.getInt("desc_idioma", 0);
        final JSONArray conversacion = new JSONArray();
        final String[] resultado = new String[1];
        trabajar("Describiendo la imagen",
                "Estoy enviando la imagen a Gemini. Mantén la aplicación abierta.",
                (p, c) -> {
                    String[] modelos = Gemini.orden(clave, true);
                    resultado[0] = Gemini.describirYConversar(this, u, clave, modelos, detalle,
                            idioma, conversacion, c);
                    p.porcentaje(100);
                },
                () -> {
                    dsTexto = resultado[0];
                    dsConversacion = conversacion;
                    dsPreguntas.clear();
                    dsResultado(true);
                },
                volverAqui);
    }

    private void dsPreguntar(final String pregunta) {
        if (dsConversacion == null) return;
        final String clave = claveGemini();
        final int idioma = prefs.getInt("desc_idioma", 0);
        final JSONArray conversacion = dsConversacion;
        final String[] respuesta = new String[1];
        trabajar("Preguntándole a Gemini",
                "Estoy enviando tu pregunta a Gemini. Mantén la aplicación abierta.",
                (p, c) -> {
                    String[] modelos = Gemini.orden(clave, true);
                    respuesta[0] = Gemini.preguntarSobreImagen(clave, modelos, conversacion,
                            pregunta, idioma, c);
                    p.porcentaje(100);
                },
                () -> {
                    dsPreguntas.add(new String[] {pregunta, respuesta[0]});
                    dsResultado(true);
                },
                () -> dsResultado(false));
    }

    private void copiarTexto(String etiqueta, String t) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText(etiqueta, t));
            aviso("Copiado.");
        } catch (Exception e) {
            aviso("No pude copiar el texto.");
        }
    }

    private void compartirTexto(String t) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, t);
        try {
            startActivity(Intent.createChooser(i, "Compartir"));
        } catch (ActivityNotFoundException e) {
            aviso("No encontré una aplicación para compartir.");
        }
    }

    /** Deja el foco del lector de pantalla en una vista, esperando a que TalkBack termine de moverlo. */
    private void enfocarVista(final View destino) {
        final int id = pantallaId;
        final long[] esperas = {500, 1000, 1700};
        for (long espera : esperas) {
            contenido.postDelayed(() -> {
                if (id != pantallaId || destino.getParent() == null) return;
                for (int i = 1; i < contenido.getChildCount(); i++) {
                    View v = contenido.getChildAt(i);
                    if (v != destino && v.isAccessibilityFocused()) return;
                }
                if (!destino.isAccessibilityFocused()) {
                    destino.requestFocus();
                    destino.performAccessibilityAction(
                            AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null);
                }
            }, espera);
        }
    }

    private void dsResultado(boolean enfocarNuevo) {
        if (enfocarNuevo) focoTitulo = null;
        nuevaPantalla("Descripción de la imagen", this::volverAlMenuFunciones);
        texto("Imagen: " + dsNombre + ".");
        encabezado("Descripción");
        final TextView descripcion = texto(dsTexto == null ? "" : dsTexto);
        View aEnfocar = descripcion;
        boton("Copiar la descripción", () -> copiarTexto("Descripción", dsTexto));
        boton("Compartir la descripción como texto", () -> compartirTexto(dsTexto));
        if (!dsPreguntas.isEmpty()) {
            encabezado("Preguntas y respuestas");
            for (int i = 0; i < dsPreguntas.size(); i++) {
                String[] par = dsPreguntas.get(i);
                texto("Pregunta " + (i + 1) + ": " + par[0]);
                aEnfocar = texto("Respuesta " + (i + 1) + ": " + par[1]);
            }
            boton("Copiar la última respuesta", () ->
                    copiarTexto("Respuesta", dsPreguntas.get(dsPreguntas.size() - 1)[1]));
        }
        encabezado(dsPreguntas.isEmpty() ? "Preguntarle algo a Gemini sobre la imagen"
                : "Hacer otra pregunta");
        final int idioma = Math.max(0, Math.min(DS_VOZ.length - 1, prefs.getInt("desc_idioma", 0)));
        final EditText campo = campoNombre("Escribe tu pregunta sobre la imagen", "");
        final TextView estado = texto("");
        estado.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        boton("Enviar la pregunta escrita", () -> {
            String q = campo.getText().toString().trim();
            if (q.isEmpty()) {
                estado.setText("Primero escribe tu pregunta.");
                return;
            }
            dsPreguntar(q);
        });
        boton("Hacer la pregunta hablando, con el micrófono", () ->
                dictar("Di tu pregunta sobre la imagen", DS_VOZ[idioma], this::dsPreguntar));
        boton("Describir otra imagen", () -> {
            dsReiniciar();
            empezar(this::dsPasoImagen, this::dsManual);
        });
        boton("Volver al menú", this::volverAlMenuFunciones);
        guia(dsPreguntas.isEmpty() ? "Listo, la descripción está en pantalla."
                : "Listo, la respuesta está en pantalla.");
        if (enfocarNuevo) enfocarVista(aEnfocar);
    }

    /** Abre el reconocimiento de voz del teléfono y entrega lo que la persona dijo. */
    private void dictar(String indicacion, String idioma, Consumer<String> alOir) {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, idioma);
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, indicacion);
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        alDictar = alOir;
        try {
            startActivityForResult(i, PEDIDO_DICTADO);
        } catch (ActivityNotFoundException e) {
            alDictar = null;
            aviso("Este teléfono no tiene reconocimiento de voz. Escribe en su lugar.");
        }
    }

    // ----- Pasos guiados -----

    private void dsInicio() {
        nuevaPantalla("Describir una imagen", this::volverAlMenuFunciones);
        String t = "Vamos a describir una imagen con Gemini y, si quieres, a hacerle preguntas, por "
                + "ejemplo qué dice un cartel o de qué color es algo. Te guiaré paso a paso: elegir "
                + "la imagen, elegir el detalle, revisar el aviso y tu clave, y describir.";
        texto(t);
        guia(t);
        boton("Comenzar", this::dsPasoImagen);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void dsPasoImagen() {
        nuevaPantalla("Paso 1: la imagen", this::dsInicio);
        String t = "Elige la imagen que quieres describir, desde Fotos o desde Archivos. Si marcas "
                + "varias, uso solo la primera.";
        texto(t);
        guia(t);
        dsBloqueImagen(this::dsPasoImagen);
        if (dsUri != null) boton("Siguiente: detalle e idioma", this::dsPasoOpciones);
        boton("Atrás", this::dsInicio);
    }

    private void dsPasoOpciones() {
        nuevaPantalla("Paso 2: detalle e idioma", this::dsPasoImagen);
        String t = "Elige si la descripción es breve o detallada, y en qué idioma quieres la "
                + "descripción y las respuestas.";
        texto(t);
        guia(t);
        dsBloqueOpciones();
        boton("Siguiente: aviso y clave", this::dsPasoClave);
        boton("Atrás", this::dsPasoImagen);
    }

    private void dsPasoClave() {
        nuevaPantalla("Paso 3: aviso y clave", this::dsPasoOpciones);
        String t = dsTextoAviso();
        texto(t);
        guia(t);
        claveBloque(this::dsPasoClave);
        boton("Siguiente: describir", this::dsPasoDescribir);
        boton("Atrás", this::dsPasoOpciones);
    }

    private void dsPasoDescribir() {
        nuevaPantalla("Paso 4: describir", this::dsPasoClave);
        String t = "Último paso. Toca el botón para describir la imagen. Al terminar podrás copiar el "
                + "texto y hacerle preguntas a Gemini, escribiendo o hablando.";
        texto(t);
        guia(t);
        dsBloqueEjecutar(this::dsPasoDescribir);
        boton("Atrás", this::dsPasoClave);
    }

    // ----- Modo manual -----

    private void dsManual() {
        nuevaPantalla("Describir imagen, modo manual", this::volverAlMenuFunciones);
        texto("En modo manual tienes todas las opciones en esta pantalla, sin pasos guiados.");
        encabezado("Imagen");
        dsBloqueImagen(this::dsManual);
        if (dsUri == null) {
            texto("Cuando elijas la imagen, aparecerán los demás ajustes.");
            boton("Volver al menú", this::volverAlMenuFunciones);
            return;
        }
        encabezado("Detalle e idioma");
        dsBloqueOpciones();
        encabezado("Aviso y clave");
        texto(dsTextoAviso());
        claveBloque(this::dsManual);
        encabezado("Describir");
        dsBloqueEjecutar(this::dsManual);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    // =====================================================================
    // COMANDO DE VOZ (versión 1.0, sugerencia de Style)
    // =====================================================================

    /** Lo que hace cada comando, en el mismo orden que CV_CLAVES y que cvEjecutar. */
    private static final String[] CV_AYUDA = {
        "Abrir archivos: abre el administrador de archivos del teléfono para que elijas un audio o "
                + "un video, y después eliges qué hacer con él.",
        "Elegir un video: abre el administrador de archivos para elegir un video.",
        "Describir una imagen: describe una imagen con Gemini y te deja hacerle preguntas.",
        "Grabar: graba un audio con el micrófono.",
        "Mezclar: mezcla un audio con música de fondo.",
        "Convertir un video en audio.",
        "Agregar un audio a un video del teléfono.",
        "Crear un video con audio e imágenes.",
        "Cambiar la voz: efectos de voz y ecualizador.",
        "Transcribir: pasa un audio a texto.",
        "Proyectos: abre tus proyectos de video guardados.",
        "Clave: pone o cambia tu clave de Gemini.",
        "Asistente: ajustes del asistente y de su voz.",
        "Créditos: muestra el proyecto original y la licencia.",
        "Acerca de: datos de Estudio Pro Company.",
        "Menú: vuelve al inicio.",
        "Unir videos: une varios videos del teléfono en uno solo.",
        "ElevenLabs o generar un efecto: crea un efecto de sonido a partir de una descripción.",
        "Mis efectos o efectos de sonido: pone tus efectos de sonido en momentos exactos de un audio.",
        "Recortar un audio: conserva solo un tramo de un audio, o quita un tramo, por tiempo.",
        "Unir audios: une dos o más audios en uno solo.",
        "Velocidad: cambia la velocidad de un audio, más rápido o más lento.",
        "Procesar audio: aplica fundidos, normaliza, convierte y guarda proyectos de audio."
    };

    /** Palabras que activan cada comando, sin acentos ni mayúsculas. El primero que coincide gana. */
    private static final String[][] CV_CLAVES = {
        {"gestor de archivos", "abrir archivo", "abre archivo", "abre el gestor", "abrir el gestor",
            "abrir gestor", "elegir audio", "elegir un audio", "elegir archivo", "elegir un archivo",
            "buscar audio", "buscar un audio", "buscar archivo", "abrir audio", "abrir un audio"},
        {"elegir video", "elegir un video", "buscar video", "buscar un video", "abrir video",
            "abrir un video"},
        {"describ"},
        {"grabar", "grabacion", "grabadora"},
        {"mezcl", "musica de fondo"},
        {"convertir", "video en audio", "extraer el audio", "extraer audio"},
        {"agregar audio", "agregar un audio", "anadir audio", "anadir un audio", "ponerle audio",
            "audio a un video", "audio a este video"},
        {"crear video", "crear un video", "hacer video", "hacer un video", "video con imagenes",
            "video con audio", "video con fotos"},
        {"cambiar la voz", "cambiar voz", "efecto de voz", "efectos de voz", "ecualizador", "ardilla",
            "gigante", "robot", "armonia"},
        {"transcrib", "pasar a texto", "audio a texto"},
        {"proyecto"},
        {"clave"},
        {"asistente"},
        {"creditos", "autor", "proyecto original"},
        {"acerca"},
        {"menu principal", "menu", "pantalla principal", "inicio"},
        {"unir", "juntar", "combinar"},
        {"elevenlabs", "eleven labs", "generar efecto", "crear efecto", "inventar efecto"},
        {"mis efectos", "efectos de sonido", "poner efecto", "colocar efecto", "agregar efecto"},
        {"recortar", "cortar", "corta el", "quitar un tramo", "quitar tramo", "quitarle un tramo"},
        {"unir audios", "unir audio", "juntar audios", "combinar audios", "unir pistas", "unir canciones"},
        {"velocidad", "mas rapido", "mas lento", "mas despacio", "acelerar", "ralentizar",
            "camara lenta", "camara rapida", "apurar"},
        {"procesar audio", "normalizar", "fundido de entrada", "fundido de salida", "proyecto de audio"}
    };

    private static String normalizar(String s) {
        String n = Normalizer.normalize(s.toLowerCase(Locale.forLanguageTag("es")),
                Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return n.replaceAll("[^a-z0-9 ]", " ").replaceAll("\\s+", " ").trim();
    }

    private void mostrarComandos() {
        // La pantalla de comandos vuelve al menú; los flujos que se abren desde aquí ajustan
        // temporalmente menuRegreso para regresar a Comando de voz.
        menuRegreso = this::mostrarMenu;
        nuevaPantalla("Comando de voz", this::volverAlMenuFunciones);
        String t = "Di o escribe lo que quieres hacer. Por ejemplo: abrir archivos, grabar, mezclar, "
                + "recortar un audio, unir audios, cambiar la velocidad, crear un video, transcribir "
                + "o describir una imagen. Con abrir archivos se abre el administrador de archivos "
                + "del teléfono para que elijas un audio o un video, y después eliges qué hacer con "
                + "él. Si no uso las palabras exactas, con tu clave de Gemini puedo interpretar lo "
                + "que dices.";
        texto(t);
        guia(t);
        boton("Hablar un comando", () ->
                dictar("Di un comando, por ejemplo: abrir archivos", "es-MX", this::cvEntender));
        final EditText campo = campoNombre("O escribe el comando", "");
        boton("Ejecutar el comando escrito", () -> cvEntender(campo.getText().toString()));
        casilla("Si no entiendo el comando, interpretarlo con Gemini (se envía a Google el texto "
                + "de lo que dices)", cvGemini() == 1, m ->
                prefs.edit().putInt("cv_gemini", m ? 1 : 2).apply());
        encabezado("Comandos que entiendo");
        for (String a : CV_AYUDA) texto(a);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void cvEntender(String dicho) {
        String texto = dicho == null ? "" : dicho;
        String n = normalizar(texto);
        int i = n.isEmpty() ? -1 : cvBuscar(n);
        if (i >= 0) {
            cvEjecutar(i);
        } else if (i == CV_RECORTE_VIDEO || i == CV_VELOCIDAD_VIDEO) {
            cvVideoNoDisponible(i);
        } else {
            cvNoEntendido(texto, n);
        }
    }

    private void cvEjecutar(int i) {
        // Si el comando se ejecutó desde esta pantalla, las herramientas y sus avisos deben
        // regresar aquí al usar Atrás, en vez de saltar al menú principal.
        if ("Comando de voz".equals(tituloActual)) menuRegreso = this::mostrarComandos;
        switch (i) {
            case 0: cvElegirArchivo(false); break;
            case 1: cvElegirArchivo(true); break;
            case 2: entrar(this::dsInicio, this::dsManual); break;
            case 3: entrar(this::grInicio, this::grManual); break;
            case 4: entrar(this::mzInicio, this::mzManual); break;
            case 5: entrar(this::eaInicio, this::eaManual); break;
            case 6: entrar(this::avInicio, this::avManual); break;
            case 7: entrar(this::vdInicio, this::vdManual); break;
            case 8: entrar(this::vzInicio, this::vzManual); break;
            case 9: entrar(this::trInicio, this::trManual); break;
            case 10: mostrarProyectos(); break;
            case 11: mostrarClave(this::mostrarConfiguracion, this::mostrarConfiguracion); break;
            case 12: mostrarAsistente(); break;
            case 13: mostrarCanales(); break;
            case 14: mostrarAcerca(); break;
            case 15: mostrarConfiguracion(); break;
            case 16: entrar(this::uvInicio, this::uvManual); break;
            case 17: entrar(this::gsInicio, this::gsManual); break;
            case 18: entrar(this::efInicio, this::efManual); break;
            case 19: entrar(this::rcInicio, this::rcManual); break;
            case 20: entrar(this::uaInicio, this::uaManual); break;
            case 21: entrar(this::vvInicio, this::vvManual); break;
            case 22: apInicio(); break;
            default: mostrarConfiguracion(); break;
        }
    }

    /** Abre el administrador de archivos del teléfono y, con lo elegido, ofrece qué hacer. */
    private void cvElegirArchivo(boolean video) {
        aviso(video ? "Abriendo los archivos del teléfono. Elige un video."
                : "Abriendo los archivos del teléfono. Elige un audio o un video.");
        elegirArchivo(video ? PEDIDO_VIDEO : PEDIDO_AUDIO_VIDEO, video ? "video/*" : "audio/*",
                false, uris -> ofrecerArchivo(uris.get(0)));
    }

    /** Mira si el archivo elegido trae imagen (es un video) y muestra lo que se puede hacer con él. */
    private void ofrecerArchivo(final Uri u) {
        final String nombre = nombreDe(u);
        final Video.Info[] info = new Video.Info[1];
        trabajar("Revisando el archivo elegido", "Estoy leyendo los datos de " + nombre + ".",
                (p, c) -> {
                    try {
                        info[0] = Video.info(this, u);
                    } catch (Exception e) {
                        info[0] = null;
                    }
                },
                () -> menuCompartido(u, nombre, info[0], false, true), this::volverAlMenuFunciones);
    }

    // =====================================================================
    // MIS EFECTOS: EFECTOS DE SONIDO PROPIOS EN MOMENTOS EXACTOS (versión 1.0)
    // =====================================================================

    private static final int PEDIDO_EFECTO_PROPIO = 11;
    private static final long EF_MAX_MARCOS = 60L * Audio.HZ; // cada efecto dura hasta 60 segundos

    /** Un efecto de la biblioteca puesto en un momento del audio. */
    private static final class Colocado {
        String efecto;
        double seg = 0;
        int vol = 100;
    }

    private String efNombre;
    private File efPcm;
    private long efMarcos;
    private final ArrayList<Colocado> efColocados = new ArrayList<>();
    private String efNombreSalida = "Audio con efectos";
    private int efFormato = 0;

    private File efDir() {
        File d = new File(getFilesDir(), "efectos");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    /** Los efectos guardados en Mis efectos, en orden alfabético. */
    private File[] efLista() {
        File[] l = efDir().listFiles((dir, n) -> n.endsWith(".pcm"));
        if (l == null) return new File[0];
        Arrays.sort(l, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        return l;
    }

    private static String efNombreDe(File f) {
        String n = f.getName();
        return n.endsWith(".pcm") ? n.substring(0, n.length() - 4) : n;
    }

    private String[] efNombres() {
        File[] l = efLista();
        String[] r = new String[l.length];
        for (int i = 0; i < l.length; i++) r[i] = efNombreDe(l[i]);
        return r;
    }

    private static String efSegundos(double s) {
        int m = (int) (s / 60);
        double r = s - m * 60;
        return m + ":" + String.format(Locale.US, "%04.1f", r);
    }

    private void efReiniciar() {
        efPcm = null;
        efNombre = null;
        efMarcos = 0;
        efColocados.clear();
        efNombreSalida = "Audio con efectos";
    }

    // ----- Audio base -----

    private void efBloqueAudio(final Runnable refrescar) {
        boolean hay = efPcm != null;
        if (hay) texto("Audio: " + efNombre + ". Dura " + duracion(efMarcos) + ".");
        else texto("Todavía no elegiste el audio.");
        boton(hay ? "Cambiar el audio" : "Elegir el audio", () ->
                elegirArchivo(PEDIDO_VOZ_EFECTO, "audio/*", false, uris ->
                        efCargar(uris.get(0), nombreDe(uris.get(0)), refrescar, refrescar)));
    }

    private void efCargar(final Uri u, final String nombre, final Runnable alTerminar,
            final Runnable atras) {
        final File pcm = cache("efectos_audio.pcm");
        prepararAudio(u, nombre, pcm, marcos -> {
            efNombre = nombre;
            efPcm = pcm;
            efMarcos = marcos;
            efColocados.clear();
            int punto = nombre.lastIndexOf('.');
            efNombreSalida = (punto > 0 ? nombre.substring(0, punto) : nombre) + " con efectos";
            alTerminar.run();
        }, atras);
    }

    // ----- Biblioteca: Mis efectos -----

    private void efBloqueBiblioteca(final Runnable refrescar) {
        final String[] nombres = efNombres();
        if (nombres.length == 0) {
            texto("Mis efectos está vacío. Agrega audios cortos, de hasta 60 segundos cada uno: un "
                    + "aplauso, una risa, una campanita. Se guardan dentro de la aplicación.");
        } else {
            texto("En Mis efectos tienes " + nombres.length
                    + (nombres.length == 1 ? " efecto." : " efectos.")
                    + " Toca uno para escucharlo o quitarlo.");
        }
        boton("Agregar efectos desde mi teléfono", () ->
                elegirArchivo(PEDIDO_EFECTO_PROPIO, "audio/*", true, uris ->
                        efAgregar(uris, refrescar)));
        for (final String n : nombres) {
            boton("Efecto: " + n, () -> efOpciones(n, refrescar));
        }
    }

    private void efAgregar(final List<Uri> uris, final Runnable refrescar) {
        final List<String> largos = new ArrayList<>();
        final List<String> fallas = new ArrayList<>();
        final int[] buenos = {0};
        trabajar("Guardando los efectos",
                "Estoy leyendo los audios para guardarlos en Mis efectos. Mantén la aplicación abierta.",
                (p, c) -> {
                    int k = 0;
                    for (Uri u : uris) {
                        if (c.si()) throw new Audio.Cancelacion();
                        String original = nombreDe(u);
                        int punto = original.lastIndexOf('.');
                        String base = nombreArchivo(punto > 0 ? original.substring(0, punto)
                                : original, "Efecto");
                        File destino = new File(efDir(), base + ".pcm");
                        int n = 2;
                        while (destino.exists()) destino = new File(efDir(), base + " " + (n++) + ".pcm");
                        try {
                            Audio.decodificar(this, u, destino, null, c);
                            if (destino.length() / Audio.BYTES_MARCO > EF_MAX_MARCOS) {
                                destino.delete();
                                largos.add(original);
                            } else {
                                buenos[0]++;
                            }
                        } catch (Audio.Cancelacion e) {
                            destino.delete();
                            throw e;
                        } catch (Exception e) {
                            destino.delete();
                            fallas.add(original);
                        }
                        k++;
                        p.porcentaje(k * 100 / uris.size());
                    }
                },
                () -> {
                    refrescar.run();
                    String m = "Guardé " + buenos[0] + (buenos[0] == 1 ? " efecto." : " efectos.");
                    if (!largos.isEmpty()) {
                        m += " No guardé por durar más de 60 segundos: " + String.join(", ", largos) + ".";
                    }
                    if (!fallas.isEmpty()) {
                        m += " No pude leer: " + String.join(", ", fallas) + ".";
                    }
                    aviso(m);
                    guia(m);
                },
                refrescar);
    }

    private void efOpciones(final String nombre, final Runnable regreso) {
        final File f = new File(efDir(), nombre + ".pcm");
        nuevaPantalla("Efecto: " + nombre, regreso);
        texto("Dura " + String.format(Locale.US, "%.1f", f.length() / (double) Audio.BYTES_MARCO
                / Audio.HZ).replace('.', ',') + " segundos.");
        final TextView estado = texto("");
        estado.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        boton("Escuchar el efecto", () -> {
            try {
                final int id = pantallaId;
                reproducir(Audio.tramo(f, 0, 61), () -> {
                    if (id == pantallaId) estado.setText("Terminó el efecto.");
                });
                estado.setText("Escuchando el efecto.");
            } catch (Exception e) {
                estado.setText("No pude reproducir el efecto. " + textoError(e));
            }
        });
        boton("Quitar este efecto de Mis efectos", () -> new AlertDialog.Builder(this)
                .setTitle("¿Quitar el efecto " + nombre + "?")
                .setMessage("Se borra de Mis efectos. Los efectos ya colocados en un audio con este "
                        + "nombre se quitan también.")
                .setPositiveButton("Quitar", (d, w) -> {
                    f.delete();
                    for (int i = efColocados.size() - 1; i >= 0; i--) {
                        if (efColocados.get(i).efecto.equals(nombre)) efColocados.remove(i);
                    }
                    aviso("Efecto quitado.");
                    regreso.run();
                })
                .setNegativeButton("Cancelar", null)
                .show());
        boton("Volver", regreso);
    }

    // ----- Colocar efectos en el audio -----

    private static final class EfArreglos {
        File[] archivos;
        double[] segundos;
        int[] volumenes;
    }

    private EfArreglos efArreglos(List<Colocado> lista) {
        EfArreglos a = new EfArreglos();
        a.archivos = new File[lista.size()];
        a.segundos = new double[lista.size()];
        a.volumenes = new int[lista.size()];
        for (int i = 0; i < lista.size(); i++) {
            Colocado c = lista.get(i);
            a.archivos[i] = new File(efDir(), c.efecto + ".pcm");
            a.segundos[i] = c.seg;
            a.volumenes[i] = c.vol;
        }
        return a;
    }

    private void efBloqueColocar(final Runnable refrescar) {
        int n = efColocados.size();
        texto(n == 0 ? "Todavía no colocaste ningún efecto en el audio."
                : "Tienes " + n + (n == 1 ? " efecto colocado." : " efectos colocados.")
                + " Toca uno para cambiar el momento, el volumen o quitarlo.");
        boton("Colocar un efecto en un momento exacto", () -> efColocar(-1, refrescar));
        for (int i = 0; i < n; i++) {
            final int idx = i;
            Colocado c = efColocados.get(i);
            boton("Efecto " + (i + 1) + ": " + c.efecto + ", en " + efSegundos(c.seg) + ", volumen "
                    + c.vol + " por ciento", () -> efColocar(idx, refrescar));
        }
    }

    private void efColocar(final int idx, final Runnable regreso) {
        final String[] nombres = efNombres();
        if (nombres.length == 0) {
            aviso("Primero agrega efectos a Mis efectos.");
            return;
        }
        final Colocado c = new Colocado();
        if (idx >= 0) {
            Colocado o = efColocados.get(idx);
            c.efecto = o.efecto;
            c.seg = o.seg;
            c.vol = o.vol;
        } else {
            c.efecto = nombres[0];
        }
        nuevaPantalla(idx < 0 ? "Colocar un efecto" : "Cambiar un efecto colocado", regreso);
        texto("Elige el efecto, escribe el momento exacto del audio en que debe sonar y ajusta el "
                + "volumen. El audio dura " + formatoTiempo(efMarcos) + ".");
        final TextView etiqueta = texto("Efecto: " + c.efecto + ".");
        etiqueta.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        boton("Elegir otro efecto", () -> new AlertDialog.Builder(this)
                .setTitle("Elige el efecto")
                .setItems(nombres, (d, k) -> {
                    c.efecto = nombres[k];
                    etiqueta.setText("Efecto: " + nombres[k] + ".");
                })
                .setNegativeButton("Cancelar", null)
                .show());
        final EditText campo = campoNombre("Momento en que suena. Escribe minutos y segundos, por "
                + "ejemplo 0:12 o 1:05,5. También sirve solo segundos: 12,5", efSegundos(c.seg));
        ajustador("Volumen del efecto", () -> c.vol, " por ciento", "Bajar el volumen",
                "Subir el volumen", () -> c.vol = Math.max(10, c.vol - 10),
                () -> c.vol = Math.min(200, c.vol + 10), null);
        final TextView estado = texto("");
        estado.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        final Runnable leer = () -> {
            double s = leerTiempo(campo.getText().toString());
            if (s < 0 || s > efMarcos / (double) Audio.HZ) {
                estado.setText("No entendí el momento, o pasa del final del audio. Escríbelo como "
                        + "0:12 o 12,5, dentro de " + formatoTiempo(efMarcos) + ".");
                c.seg = -1;
            } else {
                c.seg = s;
            }
        };
        boton("Escuchar el efecto en ese momento", () -> {
            leer.run();
            if (c.seg < 0) return;
            List<Colocado> lista = new ArrayList<>(efColocados);
            if (idx >= 0) lista.set(idx, c);
            else lista.add(c);
            final EfArreglos a = efArreglos(lista);
            final int cual = idx >= 0 ? idx : lista.size() - 1;
            final File pcm = efPcm;
            final int id = pantallaId;
            detenerVista();
            estado.setText("Preparando la vista previa.");
            new Thread(() -> {
                short[] datos = null;
                String error = null;
                try {
                    datos = Audio.vistaPreviaEfectos(pcm, a.archivos, a.segundos, a.volumenes, cual);
                } catch (Throwable e) {
                    error = textoError(e);
                }
                final short[] d = datos;
                final String falla = error;
                runOnUiThread(() -> {
                    if (id != pantallaId) return;
                    if (falla != null) {
                        estado.setText(falla);
                        return;
                    }
                    estado.setText("Escuchando el efecto en su lugar.");
                    reproducir(d, () -> {
                        if (id == pantallaId) estado.setText("Terminó la vista previa.");
                    });
                });
            }).start();
        });
        boton("Guardar este efecto colocado", () -> {
            leer.run();
            if (c.seg < 0) return;
            if (idx >= 0) efColocados.set(idx, c);
            else efColocados.add(c);
            Collections.sort(efColocados, (a, b) -> Double.compare(a.seg, b.seg));
            regreso.run();
        });
        if (idx >= 0) {
            boton("Quitar este efecto del audio", () -> {
                efColocados.remove(idx);
                regreso.run();
            });
        }
        boton("Cancelar", regreso);
    }

    // ----- Guardar -----

    private void efBloqueExportar(final Runnable volverAqui) {
        if (efColocados.isEmpty()) {
            texto("Coloca al menos un efecto para poder guardar el audio.");
            return;
        }
        texto("Se guarda el audio completo con los " + efColocados.size()
                + (efColocados.size() == 1 ? " efecto" : " efectos")
                + " en sus momentos. Si un efecto se pasa del final, el audio se alarga.");
        final EditText nombre = campoNombre("Nombre del archivo", efNombreSalida);
        ciclo("Formato", new String[] {"M4A, recomendado: pesa poco y suena bien",
                "WAV, sin compresión: pesa mucho"}, () -> efFormato, v -> efFormato = v);
        boton("Guardar el audio con los efectos", () -> {
            efNombreSalida = nombre.getText().toString();
            efExportar(volverAqui);
        });
    }

    private void efExportar(final Runnable volverAqui) {
        final boolean wav = efFormato == 1;
        final String nombre = nombreArchivo(efNombreSalida, "Audio con efectos")
                + (wav ? ".wav" : ".m4a");
        final String mime = wav ? "audio/x-wav" : "audio/mp4";
        final File tmp = cache(wav ? "efectos_salida.wav" : "efectos_salida.m4a");
        final File pcm = efPcm;
        final EfArreglos a = efArreglos(efColocados);
        final Uri[] resultado = new Uri[1];
        trabajar("Poniendo los efectos",
                "Estoy colocando los efectos en tu audio y guardándolo. Puede tardar un poco si es "
                        + "largo. Mantén la aplicación abierta.",
                (p, c) -> {
                    try {
                        tmp.delete();
                        Audio.exportarEfectos(pcm, a.archivos, a.segundos, a.volumenes, wav, tmp, p, c);
                        resultado[0] = Audio.guardar(this, tmp, nombre, mime, false);
                    } finally {
                        tmp.delete();
                    }
                },
                () -> efResultado(resultado[0], nombre, mime), volverAqui);
    }

    private void efResultado(final Uri uri, String nombre, final String mime) {
        final String guardado = Audio.nombreGuardado(this, uri, nombre);
        ultimaMezclaUri = uri;
        ultimaMezclaNombre = guardado;
        nuevaPantalla("Audio guardado", this::volverAlMenuFunciones);
        String t = "Tu audio se guardó en la carpeta Música, dentro de la carpeta " + Audio.CARPETA
                + ", con el nombre " + guardado + ".";
        texto(t);
        guia("Listo. " + t);
        boton("Reproducir el audio", () -> abrirArchivo(uri, mime));
        boton("Compartir el audio", () -> compartir(uri, mime));
        boton("Crear un video con este audio", () -> vdUsarAudioExistente(uri, guardado));
        boton("Ponerlo como audio de un video del teléfono", () ->
                avCargarAudio(uri, guardado, this::avDespuesDeAudio, this::volverAlMenuFunciones));
        boton("Cambiar los efectos de este audio", () ->
                empezar(this::efPasoColocar, this::efManual));
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    // ----- Pasos guiados -----

    private void efInicio() {
        nuevaPantalla("Efectos de sonido en un audio", this::volverAlMenuFunciones);
        String t = "Vamos a poner tus propios efectos de sonido, como un aplauso, una risa o una "
                + "campanita, en momentos exactos de un audio. Los efectos que subas se guardan en "
                + "Mis efectos y los puedes usar cuando quieras. Te guiaré paso a paso: el audio, "
                + "Mis efectos, colocar los efectos y guardar. Si quieres los efectos en un video, "
                + "guarda el audio y después ponlo como audio del video.";
        texto(t);
        guia(t);
        boton("Comenzar", this::efPasoAudio);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void efPasoAudio() {
        nuevaPantalla("Paso 1: el audio", this::efInicio);
        String t = "Elige el audio al que quieres agregar efectos. Puede ser MP3, M4A, WAV u otros "
                + "formatos.";
        texto(t);
        guia(t);
        efBloqueAudio(this::efPasoAudio);
        if (efPcm != null) boton("Siguiente: Mis efectos", this::efPasoBiblioteca);
        boton("Atrás", this::efInicio);
    }

    private void efPasoBiblioteca() {
        nuevaPantalla("Paso 2: Mis efectos", this::efPasoAudio);
        String t = "Aquí están tus efectos de sonido. Agrega los que quieras desde tu teléfono; cada "
                + "uno puede durar hasta 60 segundos.";
        texto(t);
        guia(t);
        efBloqueBiblioteca(this::efPasoBiblioteca);
        if (efLista().length > 0) boton("Siguiente: colocar los efectos", this::efPasoColocar);
        boton("Atrás", this::efPasoAudio);
    }

    private void efPasoColocar() {
        nuevaPantalla("Paso 3: colocar los efectos", this::efPasoBiblioteca);
        String t = "Coloca cada efecto en el momento exacto del audio. Puedes escuchar cómo queda "
                + "antes de guardarlo.";
        texto(t);
        guia(t);
        efBloqueColocar(this::efPasoColocar);
        if (!efColocados.isEmpty()) boton("Siguiente: guardar", this::efPasoGuardar);
        boton("Atrás", this::efPasoBiblioteca);
    }

    private void efPasoGuardar() {
        nuevaPantalla("Paso 4: guardar", this::efPasoColocar);
        String t = "Último paso. Elige el nombre y el formato, y guarda el audio con los efectos.";
        texto(t);
        guia(t);
        efBloqueExportar(this::efPasoGuardar);
        boton("Atrás", this::efPasoColocar);
    }

    // ----- Modo manual -----

    private void efManual() {
        nuevaPantalla("Efectos de sonido, modo manual", this::volverAlMenuFunciones);
        texto("En modo manual tienes todas las opciones en esta pantalla, sin pasos guiados.");
        encabezado("Audio");
        efBloqueAudio(this::efManual);
        if (efPcm == null) {
            texto("Cuando elijas el audio, aparecerán los demás ajustes.");
            boton("Volver al menú", this::volverAlMenuFunciones);
            return;
        }
        encabezado("Mis efectos");
        efBloqueBiblioteca(this::efManual);
        encabezado("Efectos colocados");
        efBloqueColocar(this::efManual);
        encabezado("Guardar");
        efBloqueExportar(this::efManual);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    // =====================================================================
    // UNIR VIDEOS DEL TELÉFONO (versión 1.0)
    // =====================================================================

    private final ArrayList<Unir.Clip> uvClips = new ArrayList<>();
    private String uvNombreSalida = "Videos unidos";

    private void uvReiniciar() {
        uvClips.clear();
        uvNombreSalida = "Videos unidos";
    }

    private double uvTotalSeg() {
        double t = 0;
        for (Unir.Clip c : uvClips) t += c.segundos();
        return t;
    }

    private String uvProblema() {
        String p = Unir.revisar(uvClips);
        if (p.isEmpty()) return "";
        return "No se pueden unir tal como están. " + p + " Quita ese video o elige otro grabado con "
                + "la misma cámara y los mismos ajustes.";
    }

    private void uvBloqueVideos(final Runnable refrescar) {
        int n = uvClips.size();
        if (n == 0) {
            texto("Todavía no elegiste videos. Elige dos o más; se unirán uno detrás de otro, sin "
                    + "volver a comprimirlos, así que es rápido y no pierden calidad.");
        } else {
            texto("Tienes " + n + (n == 1 ? " video" : " videos") + ", que duran juntos "
                    + Unir.texto(uvTotalSeg()) + ". Se unirán en este orden. Toca uno para moverlo o "
                    + "quitarlo.");
        }
        boton(n == 0 ? "Elegir videos" : "Agregar más videos", () ->
                elegirArchivo(PEDIDO_VIDEO, "video/*", true, uris -> uvAgregar(uris, refrescar)));
        for (int i = 0; i < n; i++) {
            final int idx = i;
            Unir.Clip c = uvClips.get(i);
            boton("Video " + (i + 1) + " de " + n + ": " + c.nombre + ", dura "
                    + Unir.texto(c.segundos()), () -> uvOpciones(idx, refrescar));
        }
        String p = uvProblema();
        if (!p.isEmpty()) texto("Aviso: " + p);
    }

    private void uvAgregar(final List<Uri> uris, final Runnable refrescar) {
        final List<Unir.Clip> nuevos = new ArrayList<>();
        final List<String> fallas = new ArrayList<>();
        trabajar("Revisando los videos",
                "Estoy leyendo el formato de cada video. Mantén la aplicación abierta.",
                (p, c) -> {
                    int k = 0;
                    for (Uri u : uris) {
                        if (c.si()) throw new Audio.Cancelacion();
                        String nombre = nombreDe(u);
                        try {
                            nuevos.add(Unir.leer(this, u, nombre));
                        } catch (Exception e) {
                            fallas.add(textoError(e));
                        }
                        k++;
                        p.porcentaje(k * 100 / uris.size());
                    }
                },
                () -> {
                    uvClips.addAll(nuevos);
                    refrescar.run();
                    String m = "Agregué " + nuevos.size() + (nuevos.size() == 1 ? " video." : " videos.");
                    if (!fallas.isEmpty()) m += " " + String.join(" ", fallas);
                    aviso(m);
                    guia(m);
                },
                refrescar);
    }

    private void uvOpciones(final int idx, final Runnable regreso) {
        final Unir.Clip c = uvClips.get(idx);
        nuevaPantalla("Video " + (idx + 1) + " de " + uvClips.size(), regreso);
        texto("Archivo: " + c.nombre + ".");
        texto("Dura " + Unir.texto(c.segundos()) + ". Tamaño: " + c.ancho + " por " + c.alto
                + " píxeles. " + (c.conAudio ? "Tiene audio." : "No tiene audio."));
        if (idx > 0) {
            boton("Moverlo antes, al lugar " + idx, () -> {
                Collections.swap(uvClips, idx, idx - 1);
                uvOpciones(idx - 1, regreso);
            });
        }
        if (idx < uvClips.size() - 1) {
            boton("Moverlo después, al lugar " + (idx + 2), () -> {
                Collections.swap(uvClips, idx, idx + 1);
                uvOpciones(idx + 1, regreso);
            });
        }
        boton("Quitar este video de la lista", () -> {
            uvClips.remove(idx);
            regreso.run();
        });
        boton("Volver", regreso);
    }

    private void uvBloqueExportar(final Runnable volverAqui) {
        if (uvClips.size() < 2) {
            texto("Elige al menos dos videos para poder unirlos.");
            return;
        }
        String p = uvProblema();
        if (!p.isEmpty()) {
            texto(p);
            return;
        }
        texto("Se unirán " + uvClips.size() + " videos, que duran juntos " + Unir.texto(uvTotalSeg())
                + ". El video final ocupa casi lo mismo que todos los originales juntos, así que "
                + "revisa que tengas espacio en el teléfono.");
        final EditText nombre = campoNombre("Nombre del video", uvNombreSalida);
        boton("Unir y guardar el video", () -> {
            uvNombreSalida = nombre.getText().toString();
            uvExportar(volverAqui);
        });
    }

    private void uvExportar(final Runnable volverAqui) {
        final List<Unir.Clip> lista = new ArrayList<>(uvClips);
        final String nombre = nombreArchivo(uvNombreSalida, "Videos unidos") + ".mp4";
        final File tmp = cache("unir_salida.mp4");
        final Uri[] resultado = new Uri[1];
        trabajar("Uniendo los videos",
                "Estoy copiando los videos uno detrás de otro. No se vuelven a comprimir, así que es "
                        + "rápido. Mantén la aplicación abierta.",
                (p, c) -> {
                    try {
                        tmp.delete();
                        Unir.unir(this, lista, tmp, escalar(p, 0, 90), c);
                        p.porcentaje(95);
                        resultado[0] = Audio.guardar(this, tmp, nombre, "video/mp4", true);
                    } finally {
                        tmp.delete();
                    }
                },
                () -> uvResultado(resultado[0], nombre), volverAqui);
    }

    private void uvResultado(final Uri uri, String nombre) {
        final String guardado = Audio.nombreGuardado(this, uri, nombre);
        nuevaPantalla("Video guardado", this::volverAlMenuFunciones);
        String t = "Tu video se guardó en la carpeta Películas, dentro de la carpeta " + Audio.CARPETA
                + ", con el nombre " + guardado + ".";
        texto(t);
        guia("Listo. " + t);
        boton("Ver el video", () -> abrirArchivo(uri, "video/mp4"));
        boton("Compartir el video", () -> compartir(uri, "video/mp4"));
        boton("Unir otros videos", () -> {
            uvReiniciar();
            empezar(this::uvPasoVideos, this::uvManual);
        });
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void uvInicio() {
        nuevaPantalla("Unir videos", this::volverAlMenuFunciones);
        String t = "Vamos a unir varios videos del teléfono en uno solo. Los videos se copian uno "
                + "detrás de otro, sin volver a comprimirlos: es rápido y no pierden calidad. Para "
                + "que se puedan unir, tienen que estar grabados con la misma cámara y los mismos "
                + "ajustes, con el mismo tamaño. Te guiaré en dos pasos: elegir los videos y guardar.";
        texto(t);
        guia(t);
        boton("Comenzar", this::uvPasoVideos);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void uvPasoVideos() {
        nuevaPantalla("Paso 1: los videos", this::uvInicio);
        String t = "Elige los videos que quieres unir. Puedes marcar varios a la vez. Después puedes "
                + "cambiar el orden: toca un video y muévelo antes o después.";
        texto(t);
        guia(t);
        uvBloqueVideos(this::uvPasoVideos);
        if (uvClips.size() >= 2 && uvProblema().isEmpty()) {
            boton("Siguiente: guardar", this::uvPasoGuardar);
        }
        boton("Atrás", this::uvInicio);
    }

    private void uvPasoGuardar() {
        nuevaPantalla("Paso 2: guardar", this::uvPasoVideos);
        String t = "Último paso. Elige el nombre del video y únelos.";
        texto(t);
        guia(t);
        uvBloqueExportar(this::uvPasoGuardar);
        boton("Atrás", this::uvPasoVideos);
    }

    private void uvManual() {
        nuevaPantalla("Unir videos, modo manual", this::volverAlMenuFunciones);
        texto("En modo manual tienes todas las opciones en esta pantalla, sin pasos guiados.");
        encabezado("Videos");
        uvBloqueVideos(this::uvManual);
        encabezado("Guardar");
        uvBloqueExportar(this::uvManual);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    // =====================================================================
    // CREAR UN EFECTO DE SONIDO CON ELEVENLABS (versión 1.0)
    // =====================================================================

    private static final String[] GS_INFLUENCIAS = {"Libre: más variedad",
        "Equilibrada", "Fiel: sigue la descripción al pie de la letra"};

    private String gsDescripcion = "";
    private int gsDuracion = 0; // posición en ElevenLabs.DURACIONES
    private int gsInfluencia = 0; // posición en ElevenLabs.INFLUENCIAS
    private boolean gsReescribir = true;
    private String gsNombreSalida = "Efecto de sonido";

    private String claveEl() {
        String c = prefs.getString("el_clave", "");
        return c == null ? "" : c.trim();
    }

    private void conClaveEl(Runnable siguiente, Runnable atras) {
        if (claveEl().isEmpty()) mostrarClaveEl(siguiente, atras);
        else siguiente.run();
    }

    private void gsBloqueClave(Runnable refrescar) {
        String c = claveEl();
        if (c.isEmpty()) {
            texto("Todavía no has puesto tu clave de ElevenLabs.");
        } else {
            texto("Clave de ElevenLabs guardada. Termina en " + c.substring(Math.max(0, c.length() - 4))
                    + ".");
        }
        boton(c.isEmpty() ? "Poner mi clave de ElevenLabs" : "Cambiar mi clave de ElevenLabs",
                () -> mostrarClaveEl(refrescar, refrescar));
    }

    private void mostrarClaveEl(final Runnable alGuardar, final Runnable atras) {
        nuevaPantalla("Clave de ElevenLabs", atras);
        String t = "Para crear efectos de sonido, la aplicación usa ElevenLabs con tu propia clave. "
                + "La clave se guarda solo en este teléfono y se envía únicamente a ElevenLabs. Se "
                + "crea gratis en tu cuenta de ElevenLabs, en el apartado de claves de API.";
        texto(t);
        guia(t);
        final String actual = claveEl();
        if (!actual.isEmpty()) {
            texto("Ya hay una clave guardada que termina en "
                    + actual.substring(Math.max(0, actual.length() - 4))
                    + ". Si escribes otra, reemplaza a la anterior.");
        }
        final EditText campo = campoNombre("Escribe o pega tu clave de ElevenLabs", "");
        campo.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        final TextView estado = texto("");
        estado.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        boton("Guardar la clave", () -> {
            String k = campo.getText().toString().trim();
            if (k.length() < 20 || k.contains(" ")) {
                estado.setText("La clave parece incompleta. Pégala completa, sin espacios.");
                return;
            }
            prefs.edit().putString("el_clave", k).apply();
            aviso("Clave guardada.");
            alGuardar.run();
        });
        if (!actual.isEmpty()) {
            boton("Borrar la clave guardada", () -> {
                prefs.edit().remove("el_clave").apply();
                mostrarClaveEl(alGuardar, atras);
            });
        }
        boton("Cómo conseguir una clave", () -> abrir(ElevenLabs.URL_CLAVE));
        boton("Volver", atras);
    }

    private String gsTextoAviso() {
        return "El efecto lo crea ElevenLabs con tu propia clave. Cada efecto gasta créditos de tu "
                + "plan de ElevenLabs. El plan gratuito tiene un límite de créditos al mes y no "
                + "permite uso comercial: si vas a publicar el sonido en un video con ingresos o en "
                + "un producto, revisa las condiciones de tu plan. La descripción se envía a "
                + "ElevenLabs y, si activas la opción de reescribirla, también a Gemini. El efecto "
                + "queda como un archivo MP3 en la carpeta Música; si quieres usarlo en un audio, "
                + "súbelo después en Mis efectos.";
    }

    private void gsBloqueDescripcion() {
        texto("Describe el sonido. Funciona mejor en inglés natural y concreto: di qué suena, el "
                + "material y el lugar. Por ejemplo: a single glass bottle breaking on a concrete "
                + "floor. Si escribes en español, Gemini puede reescribirlo en inglés como lo diría un "
                + "hablante nativo, no como una traducción palabra por palabra.");
        campoMultilinea("Describe el sonido que quieres", gsDescripcion, 400, s -> gsDescripcion = s);
        casilla("Si escribo en español, que Gemini la reescriba en inglés", gsReescribir,
                m -> gsReescribir = m);
    }

    private void gsBloqueAjustes() {
        final int[] d = ElevenLabs.DURACIONES;
        final String[] textos = new String[d.length];
        for (int i = 0; i < d.length; i++) {
            textos[i] = d[i] == 0 ? "Automática: ElevenLabs decide"
                    : d[i] + (d[i] == 1 ? " segundo" : " segundos");
        }
        ciclo("Duración del efecto", textos, () -> gsDuracion, v -> gsDuracion = v);
        ciclo("Cuánto sigue tu descripción", GS_INFLUENCIAS, () -> gsInfluencia, v -> gsInfluencia = v);
    }

    private void gsBloqueEjecutar(final Runnable volverAqui) {
        final EditText nombre = campoNombre("Nombre del archivo", gsNombreSalida);
        boton("Crear y guardar el efecto", () -> {
            gsNombreSalida = nombre.getText().toString();
            if (gsDescripcion.trim().isEmpty()) {
                aviso("Primero escribe la descripción del sonido.");
                return;
            }
            conClaveEl(() -> {
                if (gsReescribir) conClave(() -> gsGenerar(volverAqui), volverAqui);
                else gsGenerar(volverAqui);
            }, volverAqui);
        });
    }

    private void gsGenerar(final Runnable volverAqui) {
        final String claveEl = claveEl();
        final String claveG = claveGemini();
        final String descripcion = gsDescripcion.trim();
        final boolean reescribir = gsReescribir && !claveG.isEmpty();
        final double segundos = ElevenLabs.DURACIONES[gsDuracion];
        final double influencia = ElevenLabs.INFLUENCIAS[gsInfluencia];
        final String nombre = nombreArchivo(gsNombreSalida, "Efecto de sonido") + ".mp3";
        final File tmp = cache("efecto_eleven.mp3");
        final Uri[] resultado = new Uri[1];
        final String[] enviado = new String[1];
        trabajar("Creando el efecto de sonido",
                "Estoy pidiendo el efecto a ElevenLabs. Puede tardar unos segundos. Mantén la "
                        + "aplicación abierta.",
                (p, c) -> {
                    try {
                        String texto = descripcion;
                        if (reescribir) {
                            String[] modelos = Gemini.orden(claveG, true);
                            texto = Gemini.efectoEnIngles(claveG, modelos, descripcion, c);
                        }
                        enviado[0] = texto;
                        p.porcentaje(30);
                        tmp.delete();
                        ElevenLabs.generar(claveEl, texto, segundos, influencia, tmp, c);
                        p.porcentaje(85);
                        resultado[0] = Audio.guardar(this, tmp, nombre, "audio/mpeg", false);
                    } finally {
                        tmp.delete();
                    }
                },
                () -> gsResultado(resultado[0], nombre, enviado[0]), volverAqui);
    }

    private void gsResultado(final Uri uri, String nombre, String enviado) {
        final String guardado = Audio.nombreGuardado(this, uri, nombre);
        nuevaPantalla("Efecto guardado", this::volverAlMenuFunciones);
        String t = "Tu efecto se guardó en la carpeta Música, dentro de la carpeta " + Audio.CARPETA
                + ", con el nombre " + guardado + ".";
        texto(t);
        guia("Listo. " + t);
        if (enviado != null && !enviado.isEmpty()) {
            texto("Descripción que se envió a ElevenLabs: " + enviado);
        }
        texto("Para usarlo en un audio, súbelo en Mis efectos.");
        boton("Escuchar el efecto", () -> abrirArchivo(uri, "audio/mpeg"));
        boton("Compartir el efecto", () -> compartir(uri, "audio/mpeg"));
        boton("Crear otro efecto", () -> empezar(this::gsPasoDescribir, this::gsManual));
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void gsInicio() {
        nuevaPantalla("Crear un efecto de sonido", this::volverAlMenuFunciones);
        String t = "Vamos a crear un efecto de sonido describiéndolo con palabras, con ElevenLabs y "
                + "tu propia clave. Te guiaré paso a paso: el aviso y tu clave, la descripción, la "
                + "duración, y crear y guardar. El efecto queda como un archivo MP3.";
        texto(t);
        guia(t);
        boton("Comenzar", this::gsPasoClave);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void gsPasoClave() {
        nuevaPantalla("Paso 1: aviso y clave", this::gsInicio);
        String t = gsTextoAviso();
        texto(t);
        guia(t);
        gsBloqueClave(this::gsPasoClave);
        boton("Siguiente: describir el sonido", this::gsPasoDescribir);
        boton("Atrás", this::gsInicio);
    }

    private void gsPasoDescribir() {
        nuevaPantalla("Paso 2: describir el sonido", this::gsPasoClave);
        gsBloqueDescripcion();
        boton("Siguiente: duración", this::gsPasoAjustes);
        boton("Atrás", this::gsPasoClave);
    }

    private void gsPasoAjustes() {
        nuevaPantalla("Paso 3: duración", this::gsPasoDescribir);
        String t = "Elige cuánto dura el efecto, de 1 a 30 segundos, o deja que ElevenLabs decida "
                + "según tu descripción. También eliges si sigue tu descripción al pie de la letra "
                + "o con más variedad.";
        texto(t);
        guia(t);
        gsBloqueAjustes();
        boton("Siguiente: crear y guardar", this::gsPasoGenerar);
        boton("Atrás", this::gsPasoDescribir);
    }

    private void gsPasoGenerar() {
        nuevaPantalla("Paso 4: crear y guardar", this::gsPasoAjustes);
        String t = "Último paso. Elige el nombre del archivo y crea el efecto.";
        texto(t);
        guia(t);
        gsBloqueEjecutar(this::gsPasoGenerar);
        boton("Atrás", this::gsPasoAjustes);
    }

    private void gsManual() {
        nuevaPantalla("Efecto de sonido, modo manual", this::volverAlMenuFunciones);
        texto("En modo manual tienes todas las opciones en esta pantalla, sin pasos guiados.");
        encabezado("Aviso y clave");
        texto(gsTextoAviso());
        gsBloqueClave(this::gsManual);
        encabezado("Descripción");
        gsBloqueDescripcion();
        encabezado("Duración");
        gsBloqueAjustes();
        encabezado("Crear");
        gsBloqueEjecutar(this::gsManual);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    // ---------- Texto a voz por bloques y voces múltiples ----------
    private static final class TtsBloqueUi { String paquete, texto="", voz, idioma; int velocidad,tono,volumen=100; EditText campo; }
    private final ArrayList<TtsBloqueUi> ttsBloquesUi=new ArrayList<>();
    private int ttsSalidaFormato=1, ttsSalidaMp3=1, ttsSilencio=1;
    private boolean ttsNormalizar=true;

    private void ttsInicio() {
        cargarBorradorTts();
        if(ttsBloquesUi.isEmpty())ttsElegirMotorNuevo(); else ttsEditor();
    }
    private void ttsElegirMotorNuevo() {
        List<Voces.Motor> motors=Voces.motores(this);
        ArrayList<String> labels=new ArrayList<>();ArrayList<String> packages=new ArrayList<>();
        labels.add("Motor predeterminado del teléfono");packages.add("");
        for(Voces.Motor m:motors){labels.add(m.etiqueta);packages.add(m.paquete);}
        new AlertDialog.Builder(this).setTitle("Elige motor para este bloque de voz; puedes conservar la voz predeterminada o escoger una voz instalada")
                .setItems(labels.toArray(new String[0]),(d,which)->{TtsBloqueUi b=new TtsBloqueUi();b.paquete=packages.get(which);ttsBloquesUi.add(b);ttsEditor();})
                .setNegativeButton("Cancelar",(d,w)->{if(ttsBloquesUi.isEmpty())volverAlMenuFunciones();else ttsEditor();}).show();
    }
    private void ttsGuardarBorrador(){
        JSONArray a=new JSONArray();
        for(TtsBloqueUi b:ttsBloquesUi){if(b.campo!=null)b.texto=b.campo.getText().toString();JSONObject j=new JSONObject();try{j.put("engine",b.paquete==null?"":b.paquete);j.put("text",b.texto);j.put("voice",b.voz==null?"":b.voz);j.put("locale",b.idioma==null?"":b.idioma);j.put("rate",b.velocidad);j.put("pitch",b.tono);j.put("volume",b.volumen);a.put(j);}catch(Exception ignored){}}
        prefs.edit().putString("tts_dialogue_draft",a.toString()).apply();
    }
    private void cargarBorradorTts(){
        if(!ttsBloquesUi.isEmpty())return;
        try{JSONArray a=new JSONArray(prefs.getString("tts_dialogue_draft","[]"));for(int i=0;i<a.length();i++){JSONObject j=a.getJSONObject(i);TtsBloqueUi b=new TtsBloqueUi();b.paquete=j.optString("engine","");b.texto=j.optString("text","");b.voz=j.optString("voice","");if(b.voz.isEmpty())b.voz=null;b.idioma=j.optString("locale","");if(b.idioma.isEmpty())b.idioma=null;b.velocidad=j.optInt("rate",0);b.tono=j.optInt("pitch",0);b.volumen=entre(j.optInt("volume",100),0,100);ttsBloquesUi.add(b);}}catch(Exception ignored){ttsBloquesUi.clear();}
    }
    private void ttsEditor(){
        ttsGuardarBorrador();nuevaPantalla("Texto a voz",this::volverAlMenuFunciones);
        texto("Escribe el guion en bloques. Cada bloque lleva su etiqueta de motor y texto; puedes usar la voz predeterminada de Android o elegir una voz que el motor publique. La app sintetiza cada parte y une los fragmentos. WAV es el formato inicial para evitar compresión con pérdida; la calidad también depende del motor y de la voz.");
        EditText guion=campoNombre("Nombre del guion",prefs.getString("tts_guion_nombre","Mi guion"));guion.addTextChangedListener(new TextWatcher(){@Override public void beforeTextChanged(CharSequence s,int st,int count,int after){}@Override public void onTextChanged(CharSequence s,int st,int before,int count){prefs.edit().putString("tts_guion_nombre",s.toString()).apply();}@Override public void afterTextChanged(Editable e){}});
        if(ttsBloquesUi.isEmpty())texto("Aún no hay bloques. Agrega una etiqueta de motor para comenzar.");
        for(int i=0;i<ttsBloquesUi.size();i++){
            final int idx=i;TtsBloqueUi b=ttsBloquesUi.get(i);b.campo=null;
            encabezado("Bloque "+(i+1)+" · "+Voces.nombreMotor(this,b.paquete));
            boton("Cambiar motor del bloque "+(i+1),()->{ttsGuardarBorrador();ttsCambiarMotor(idx);});
            String vozEtiqueta=b.voz==null?"voz predeterminada del motor":"voz elegida: "+b.voz;
            texto("Voz para este bloque: "+vozEtiqueta+".");
            boton("Elegir voz instalada para el bloque "+(i+1),()->ttsElegirVoz(idx));
            texto("Ajustes del bloque: velocidad "+(b.velocidad==0?"predeterminada":""+b.velocidad+" %")+", tono "+(b.tono==0?"predeterminado":""+b.tono+" %")+", volumen "+b.volumen+" %.");
            boton("Ajustar velocidad, tono y volumen del bloque "+(i+1),()->ttsAjustesBloque(idx));
            boton("Escuchar muestra de este bloque",()->ttsMuestra(idx));
            EditText text=campoNombre("Texto que dirá "+Voces.nombreMotor(this,b.paquete),b.texto);text.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);text.setMinLines(3);b.campo=text;
            text.addTextChangedListener(new TextWatcher(){@Override public void beforeTextChanged(CharSequence s,int st,int count,int after){}@Override public void onTextChanged(CharSequence s,int st,int before,int count){b.texto=s.toString();ttsGuardarBorrador();}@Override public void afterTextChanged(Editable e){}});
            if(idx>0)boton("Mover bloque "+(i+1)+" antes",()->{ttsGuardarBorrador();Collections.swap(ttsBloquesUi,idx,idx-1);ttsEditor();});
            if(idx<ttsBloquesUi.size()-1)boton("Mover bloque "+(i+1)+" después",()->{ttsGuardarBorrador();Collections.swap(ttsBloquesUi,idx,idx+1);ttsEditor();});
            boton("Quitar bloque "+(i+1),()->{ttsGuardarBorrador();ttsBloquesUi.remove(idx);ttsEditor();});
        }
        boton("Insertar otra etiqueta de motor y texto",()->{ttsGuardarBorrador();ttsElegirMotorNuevo();});
        ciclo("Silencio entre bloques",new String[]{"0 segundos","0,25 segundos","0,5 segundos","1 segundo","2 segundos"},()->ttsSilencio,v->ttsSilencio=v);
        ciclo("Normalización de pico",new String[]{"Normalizar para igualar volumen y limitar picos","Sin normalización"},()->ttsNormalizar?0:1,v->ttsNormalizar=v==0);
        ciclo("Formato del audio final",new String[]{"M4A, tamaño menor","WAV, sin compresión","MP3"},()->ttsSalidaFormato,v->ttsSalidaFormato=v);
        if(ttsSalidaFormato==2)ciclo("Calidad MP3",new String[]{"Ligera, 128 kb/s","Equilibrada, 192 kb/s","Alta, 256 kb/s"},()->ttsSalidaMp3,v->ttsSalidaMp3=v);
        boton("Abrir ajustes de voces del teléfono",()->{try{startActivity(new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA));}catch(Exception e){aviso("No pude abrir los ajustes de texto a voz de Android.");}});
        boton("Generar todos los bloques en un solo audio",()->{ttsGuardarBorrador();ttsGenerar();});
        boton("Exportar guion con este nombre",this::ttsExportarGuion);
        boton("Importar guion desde un archivo",this::ttsPedirImportar);
        boton("Guardar como guion con nombre",this::ttsGuardarComoGuion);
        boton("Administrar guiones guardados",this::ttsListaGuiones);
        boton("Reglas de pronunciación",this::ttsReglas);
        boton("Duplicar los bloques del guion",this::ttsDuplicar);
        boton("Borrar el guion guardado",()->new AlertDialog.Builder(this).setTitle("Borrar guion")
                .setMessage("Se eliminarán los bloques guardados automáticamente.").setNegativeButton("Cancelar",null)
                .setPositiveButton("Borrar",(d,w)->{ttsBloquesUi.clear();prefs.edit().remove("tts_dialogue_draft").apply();ttsEditor();}).show());
        boton("Volver al menú",this::volverAlMenuFunciones);
    }
    private void ttsCambiarMotor(int idx){
        List<Voces.Motor> motors=Voces.motores(this);ArrayList<String> labels=new ArrayList<>();ArrayList<String> packages=new ArrayList<>();labels.add("Motor predeterminado del teléfono");packages.add("");for(Voces.Motor m:motors){labels.add(m.etiqueta);packages.add(m.paquete);}
        new AlertDialog.Builder(this).setTitle("Cambiar el motor del bloque").setItems(labels.toArray(new String[0]),(d,w)->{ttsBloquesUi.get(idx).paquete=packages.get(w);ttsBloquesUi.get(idx).voz=null;ttsBloquesUi.get(idx).idioma=null;ttsEditor();}).setNegativeButton("Cancelar",null).show();
    }
    private JSONArray ttsScriptList(){try{return new JSONArray(prefs.getString("tts_saved_scripts","[]"));}catch(Exception e){return new JSONArray();}}
    private void ttsGuardarComoGuion(){ttsGuardarBorrador();EditText name=campoNombre("Nombre para este guion",prefs.getString("tts_guion_nombre","Mi guion"));boton("Guardar guion con este nombre",()->{String n=name.getText().toString().trim();if(n.isEmpty()){aviso("Escribe un nombre para el guion.");return;}JSONArray all=ttsScriptList();try{JSONObject entry=new JSONObject();entry.put("nombre",n);entry.put("bloques",new JSONArray(prefs.getString("tts_dialogue_draft","[]")));boolean replaced=false;for(int i=0;i<all.length();i++){JSONObject x=all.optJSONObject(i);if(x!=null&&x.optString("nombre").equalsIgnoreCase(n)){all.put(i,entry);replaced=true;break;}}if(!replaced)all.put(entry);prefs.edit().putString("tts_saved_scripts",all.toString()).putString("tts_guion_nombre",n).apply();Uri folder=CarpetasProyectos.leer(this,"folder_projects_tts");if(folder!=null){try{byte[] bytes=entry.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8);CarpetasProyectos.escribir(this,folder,nombreArchivo(n,"Guion")+".estudiopro-tts.json","application/json",new java.io.ByteArrayInputStream(bytes));}catch(Exception backup){aviso("El guion quedó guardado en la app, pero no pude copiar su respaldo a la carpeta elegida: "+textoError(backup));}}aviso("Guion guardado.");ttsEditor();}catch(Exception e){aviso("No pude guardar el guion.");}});}
    private void ttsListaGuiones(){nuevaPantalla("Guiones guardados",this::ttsEditor);JSONArray all=ttsScriptList();if(all.length()==0)texto("Todavía no guardaste guiones con nombre.");for(int i=0;i<all.length();i++){JSONObject x=all.optJSONObject(i);if(x==null)continue;final String name=x.optString("nombre","Guion");final int idx=i;boton(name+" — "+(x.optJSONArray("bloques")==null?0:x.optJSONArray("bloques").length())+" bloques",()->ttsOpcionesGuion(idx));}boton("Guardar el guion actual",this::ttsGuardarComoGuion);boton("Volver",this::ttsEditor);}
    private void ttsOpcionesGuion(int idx){JSONArray all=ttsScriptList();JSONObject entry=all.optJSONObject(idx);if(entry==null){ttsListaGuiones();return;}String[] ops={"Abrir y editar","Cambiar nombre","Eliminar"};new AlertDialog.Builder(this).setTitle(entry.optString("nombre","Guion")).setItems(ops,(d,w)->{if(w==0){JSONArray blocks=entry.optJSONArray("bloques");ttsBloquesUi.clear();if(blocks!=null)for(int i=0;i<blocks.length();i++){JSONObject j=blocks.optJSONObject(i);if(j==null)continue;TtsBloqueUi b=new TtsBloqueUi();b.paquete=j.optString("engine","");b.texto=j.optString("text","");b.voz=j.optString("voice","");if(b.voz.isEmpty())b.voz=null;b.idioma=j.optString("locale","");if(b.idioma.isEmpty())b.idioma=null;b.velocidad=j.optInt("rate",0);b.tono=j.optInt("pitch",0);b.volumen=entre(j.optInt("volume",100),0,100);ttsBloquesUi.add(b);}prefs.edit().putString("tts_guion_nombre",entry.optString("nombre","Guion")).apply();ttsGuardarBorrador();ttsEditor();}else if(w==1){EditText e=campoNombre("Nombre nuevo",entry.optString("nombre"));boton("Guardar nombre",()->{try{entry.put("nombre",e.getText().toString().trim());prefs.edit().putString("tts_saved_scripts",all.toString()).apply();ttsListaGuiones();}catch(Exception ex){aviso("No pude cambiar el nombre.");}});}else new AlertDialog.Builder(this).setTitle("Eliminar guion").setMessage("Se borrará de los guiones guardados.").setNegativeButton("Cancelar",null).setPositiveButton("Eliminar",(dd,ww)->{JSONArray next=new JSONArray();for(int k=0;k<all.length();k++)if(k!=idx)next.put(all.opt(k));prefs.edit().putString("tts_saved_scripts",next.toString()).apply();ttsListaGuiones();}).show();}).setNegativeButton("Cancelar",null).show();}
    private void ttsReglas(){nuevaPantalla("Reglas de pronunciación",this::ttsEditor);texto("Sustituye palabras exactas antes de sintetizar; el texto original del guion no se modifica. Las reglas se aplican en el orden mostrado.");JSONArray rules;try{rules=new JSONArray(prefs.getString("tts_replacements","[]"));}catch(Exception e){rules=new JSONArray();}for(int i=0;i<rules.length();i++){JSONObject j=rules.optJSONObject(i);if(j!=null)texto("Sustituir “"+j.optString("buscar")+"” por “"+j.optString("decir")+"”.");}boton("Agregar sustitución",()->{LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);EditText from=new EditText(this),to=new EditText(this);from.setHint("Texto escrito");to.setHint("Texto que se pronunciará");from.setContentDescription("Palabra o sigla a encontrar");to.setContentDescription("Texto de pronunciación");box.addView(from);box.addView(to);new AlertDialog.Builder(this).setTitle("Nueva regla").setView(box).setNegativeButton("Cancelar",null).setPositiveButton("Guardar",(d,w)->{String a=from.getText().toString(),b=to.getText().toString();if(a.trim().isEmpty()){aviso("Escribe el texto que se sustituirá.");return;}JSONArray arr;try{arr=new JSONArray(prefs.getString("tts_replacements","[]"));JSONObject r=new JSONObject();r.put("buscar",a);r.put("decir",b);arr.put(r);prefs.edit().putString("tts_replacements",arr.toString()).apply();ttsReglas();}catch(Exception e){aviso("No pude guardar la regla.");}}).show();});if(rules.length()>0)boton("Borrar todas las reglas",()->new AlertDialog.Builder(this).setTitle("Borrar reglas").setMessage("Se eliminarán todas las sustituciones de pronunciación.").setNegativeButton("Cancelar",null).setPositiveButton("Borrar",(d,w)->{prefs.edit().remove("tts_replacements").apply();ttsReglas();}).show());boton("Volver",this::ttsEditor);}
    private String ttsAplicarReglas(String input){String out=input;try{JSONArray a=new JSONArray(prefs.getString("tts_replacements","[]"));for(int i=0;i<a.length();i++){JSONObject j=a.optJSONObject(i);if(j==null)continue;String from=j.optString("buscar","");if(!from.isEmpty())out=out.replace(from,j.optString("decir",""));}}catch(Exception ignored){}return out;}

    private void ttsDuplicar(){ttsGuardarBorrador();ArrayList<TtsBloqueUi> copy=new ArrayList<>();for(TtsBloqueUi b:ttsBloquesUi){TtsBloqueUi c=new TtsBloqueUi();c.paquete=b.paquete;c.texto=b.texto;c.voz=b.voz;c.idioma=b.idioma;c.velocidad=b.velocidad;c.tono=b.tono;c.volumen=b.volumen;copy.add(c);}ttsBloquesUi.addAll(copy);prefs.edit().putString("tts_guion_nombre",prefs.getString("tts_guion_nombre","Mi guion")+" - copia").apply();ttsGuardarBorrador();ttsEditor();}
    private void ttsExportarGuion(){ttsGuardarBorrador();try{JSONObject root=new JSONObject();root.put("formato","EstudioProCompany-TTS-1");root.put("nombre",prefs.getString("tts_guion_nombre","Mi guion"));root.put("bloques",new JSONArray(prefs.getString("tts_dialogue_draft","[]")));ttsExportJson=root.toString(2);Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/json");i.putExtra(Intent.EXTRA_TITLE,nombreArchivo(prefs.getString("tts_guion_nombre","Mi guion"),"Mi guion")+".json");startActivityForResult(i,PEDIDO_TTS_EXPORTAR);}catch(Exception e){ttsExportJson=null;aviso("No pude preparar el archivo de guion.");}}
    private void ttsPedirImportar(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/json");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);try{startActivityForResult(i,PEDIDO_TTS_IMPORTAR);}catch(Exception e){aviso("No pude abrir el selector de archivos.");}}
    private void ttsImportarArchivo(Uri uri){try(java.io.InputStream in=getContentResolver().openInputStream(uri);java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){if(in==null)throw new IOException("No pude leer el archivo.");byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>1_000_000)throw new IOException("El guion supera 1 MB.");out.write(b,0,n);}JSONObject root=new JSONObject(new String(out.toByteArray(),java.nio.charset.StandardCharsets.UTF_8));JSONArray a=root.optJSONArray("bloques");if(a==null||a.length()==0||a.length()>100)throw new IOException("El archivo no contiene de 1 a 100 bloques.");ArrayList<TtsBloqueUi> parsed=new ArrayList<>();for(int x=0;x<a.length();x++){JSONObject j=a.getJSONObject(x);TtsBloqueUi t=new TtsBloqueUi();t.paquete=j.optString("engine","");t.texto=j.optString("text","");t.voz=j.optString("voice","");if(t.voz.isEmpty())t.voz=null;t.idioma=j.optString("locale","");if(t.idioma.isEmpty())t.idioma=null;t.velocidad=entre(j.optInt("rate",0),0,200);t.tono=entre(j.optInt("pitch",0),0,200);t.volumen=entre(j.optInt("volume",100),0,100);parsed.add(t);}ttsBloquesUi.clear();ttsBloquesUi.addAll(parsed);prefs.edit().putString("tts_guion_nombre",root.optString("nombre","Guion importado")).apply();ttsGuardarBorrador();aviso("Guion importado. Revisa que sus motores y voces sigan instalados en el teléfono.");ttsEditor();}catch(Exception e){aviso("No pude importar el guion: "+textoError(e));}}

    private void ttsElegirVoz(int idx){
        if(idx<0||idx>=ttsBloquesUi.size())return;
        TtsBloqueUi bloque=ttsBloquesUi.get(idx);final String motor=bloque.paquete;
        texto("Cargando voces que anuncia el motor. Las voces que necesitan descarga pueden requerir que instales sus datos desde la configuración del motor en Android.");
        Voces.cargar(this,motor,(idiomas,error)->{
            if(idx>=ttsBloquesUi.size())return;
            ArrayList<String> labels=new ArrayList<>();ArrayList<String> names=new ArrayList<>();ArrayList<String> tags=new ArrayList<>();
            labels.add("Usar voz predeterminada configurada en Android");names.add("");tags.add("");
            if(idiomas!=null)for(Voces.Idioma idioma:idiomas)for(Voces.Voz voz:idioma.voces){
                labels.add(idioma.etiqueta+" — "+voz.etiqueta);names.add(voz.nombre);tags.add(idioma.tag);
            }
            if(labels.size()==1){new AlertDialog.Builder(this).setTitle("Voces del motor").setMessage(error==null?"El motor no publicó una lista de voces seleccionables. Puedes dejar la voz predeterminada configurada en Android.":error+" Puedes dejar la voz predeterminada configurada en Android.").setPositiveButton("Usar predeterminada",(d,w)->{ttsBloquesUi.get(idx).voz=null;ttsBloquesUi.get(idx).idioma=null;ttsEditor();}).setNegativeButton("Volver",null).show();return;}
            new AlertDialog.Builder(this).setTitle("Elige una voz para este bloque").setItems(labels.toArray(new String[0]),(d,which)->{TtsBloqueUi b=ttsBloquesUi.get(idx);b.voz=which==0?null:names.get(which);b.idioma=which==0?null:tags.get(which);ttsGuardarBorrador();ttsEditor();}).setNegativeButton("Cancelar",null).show();
        });
    }

    private void ttsAjustesBloque(int idx){
        if(idx<0||idx>=ttsBloquesUi.size())return;
        TtsBloqueUi b=ttsBloquesUi.get(idx);String[] opts={"Más lento","Más rápido","Tono más bajo","Tono más alto","Bajar volumen","Subir volumen","Restablecer motor predeterminado"};
        new AlertDialog.Builder(this).setTitle("Ajustes del bloque "+(idx+1)).setItems(opts,(d,which)->{
            ttsGuardarBorrador();switch(which){case 0:b.velocidad=Math.max(50,(b.velocidad==0?100:b.velocidad)-10);break;case 1:b.velocidad=Math.min(200,(b.velocidad==0?100:b.velocidad)+10);break;case 2:b.tono=Math.max(50,(b.tono==0?100:b.tono)-10);break;case 3:b.tono=Math.min(200,(b.tono==0?100:b.tono)+10);break;case 4:b.volumen=Math.max(0,b.volumen-10);break;case 5:b.volumen=Math.min(100,b.volumen+10);break;default:b.velocidad=0;b.tono=0;b.volumen=100;}
            ttsGuardarBorrador();ttsAjustesBloque(idx);
        }).setNegativeButton("Listo",(d,w)->ttsEditor()).show();
    }
    private void ttsMuestra(int idx){
        if(idx<0||idx>=ttsBloquesUi.size())return;TtsBloqueUi b=ttsBloquesUi.get(idx);String sample=b.texto==null?"":b.texto.trim();if(sample.isEmpty()){aviso("Escribe primero el texto de este bloque.");return;}if(sample.length()>220)sample=sample.substring(0,220);
        final String phrase=sample;File pcm=cache("tts_muestra_"+idx+".pcm");final TtsPorBloques.Bloque block=new TtsPorBloques.Bloque(b.paquete,ttsAplicarReglas(phrase),b.voz,b.idioma,b.velocidad,b.tono,b.volumen);
        trabajar("Preparando muestra de voz","Sintetizando una muestra corta con el motor, voz y ajustes de este bloque.",(p,c)->TtsPorBloques.generar(this,Collections.singletonList(block),pcm,0,false,p,c),
                ()->{nuevaPantalla("Muestra de voz",()->{pcm.delete();ttsEditor();});texto("La muestra usa el mismo motor, voz y ajustes de este bloque. Si ya suena saturada aquí, probablemente el motor o la voz está generando la distorsión.");TextView status=texto("");status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);boton("Reproducir muestra aquí",()->escucharPcm(pcm,0,15,status,"Reproduciendo la muestra.","Terminó la muestra."));boton("Volver al guion",()->{detenerVista();pcm.delete();ttsEditor();});},()->{pcm.delete();ttsEditor();});
    }

    private void phononInicio(){
        nuevaPantalla("Texto a voz con Gradium/Phonon",this::volverAlMenuFunciones);
        texto("Función independiente de Texto a voz con motores del teléfono y de Clonar voz con Pocket TTS. Importa una voz Gradium/Phonon .safetensors y úsala aquí para escribir texto y generar audio localmente.");
        String voice=prefs.getString("phonon_voice_imported_name","");
        boolean modelReady=PhononLocal.modelAvailable(this);
        texto("Voz seleccionada: "+(voice.isEmpty()?"ninguna":""+voice)+". Modelo español: "+(modelReady?"instalado":"falta importar el checkpoint español")+".");
        boton(voice.isEmpty()?"Importar voz .safetensors":"Cambiar voz .safetensors",this::phononSolicitarImportacion);
        boton("Descargar voz pública en español (sin iniciar sesión)",this::phononElegirVozPublica);
        if(phononVocesPublicasDescargadas()>0)boton("Administrar voces descargadas ("+phononVocesPublicasDescargadas()+")",()->phononCatalogoVoces("",true));
        boton(modelReady?"Cambiar modelo español Phonon":"Importar modelo español Phonon desde el teléfono",this::phononSolicitarModelo);
        boton(modelReady?"Descargar o actualizar modelo Phonon desde internet":"Descargar modelo Phonon desde Hugging Face",this::phononDescargarModeloHub);
        boton(PhononDownloads.hasToken(this)?"Cambiar token de lectura de Hugging Face":"Configurar token de Hugging Face",this::phononConfigurarToken);
        boton("Abrir modelo para aceptar acceso en Hugging Face",()->abrir("https://huggingface.co/gradium/phonon-40m-es"));
        boton("Crear token de solo lectura en Hugging Face",()->abrir("https://huggingface.co/settings/tokens"));
        if(PhononDownloads.hasToken(this))boton("Quitar token guardado de Hugging Face",()->new AlertDialog.Builder(this).setTitle("Quitar token de Hugging Face").setMessage("Se borrará del almacenamiento cifrado de esta app. No revoca el token en Hugging Face; para revocarlo abre la página de tokens de tu cuenta.").setNegativeButton("Cancelar",null).setPositiveButton("Quitar",(d,w)->{PhononDownloads.clearToken(this);phononInicio();}).show());
        if(!voice.isEmpty())boton("Quitar voz importada",()->new AlertDialog.Builder(this).setTitle("Quitar voz Phonon").setMessage("Se borrará la copia privada de esta voz.").setNegativeButton("Cancelar",null).setPositiveButton("Quitar",(d,w)->{new File(phononDirectorioVoces(),voice).delete();new File(new File(PhononLocal.modelDir(this),"voices"),voice).delete();prefs.edit().remove("phonon_voice_imported_name").apply();phononInicio();}).show());
        EditText textoVoz=campoNombre("Texto para generar con esta voz",prefs.getString("phonon_tts_text","Hola, esta es una prueba de la voz Gradium Phonon."));textoVoz.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);textoVoz.setMinLines(3);textoVoz.setFilters(new InputFilter[]{new InputFilter.LengthFilter(5000)});textoVoz.addTextChangedListener(new TextWatcher(){@Override public void beforeTextChanged(CharSequence s,int st,int count,int after){}@Override public void onTextChanged(CharSequence s,int st,int before,int count){prefs.edit().putString("phonon_tts_text",s.toString()).apply();}@Override public void afterTextChanged(Editable e){}});
        if(!modelReady)texto("Puedes descargarlo desde aquí después de aceptar las condiciones de Hugging Face e ingresar un token de solo lectura. También puedes copiarlo manualmente desde una carpeta. El modelo Phonon 40m español pesa aproximadamente 75 MB y su licencia CC BY-NC 4.0 no permite uso comercial.");
        else if(voice.isEmpty())texto("El checkpoint español ya está instalado. Importa una voz .safetensors autorizada para generar audio.");
        if(modelReady&&!voice.isEmpty())texto("El motor se probará en un proceso aislado. Aunque Android no anuncie dotprod o FP16, la app intentará cargarlo ahí; si el runtime requiere una instrucción que el procesador no admite, el proceso de prueba fallará sin cerrar el editor.");
        if(modelReady&&!voice.isEmpty())boton("Generar audio con esta voz (Phonon local)",()->{
            String frase=textoVoz.getText().toString().trim();if(frase.isEmpty()){aviso("Escribe el texto que quieres generar.");return;}
            File wav=new File(getCacheDir(),"phonon_generado.wav");Uri[] salida={null};String voz=voice;
            trabajar("Generando con Gradium/Phonon","Phonon carga el checkpoint español en el teléfono y genera aquí el WAV. La primera carga puede tardar.",(p,c)->{
                PhononIsolated.generate(this,voz,frase,wav,p::porcentaje);
                salida[0]=Audio.guardar(this,wav,"Texto a voz Gradium Phonon.wav","audio/x-wav",false);wav.delete();
            },()->{Runnable volver=()->phononInicio();nuevaPantalla("Audio Gradium/Phonon listo",volver);texto("Se generó el audio localmente y se guardó en Música/Estudio Pro Company.");boton("Escuchar audio aquí",()->reproducirArchivoEnApp(salida[0],"audio/x-wav",volver));boton("Volver a Gradium/Phonon",volver);},()->{wav.delete();phononInicio();},error->{wav.delete();mostrarError(error,()->phononInicio());});
        });
        boton("Volver al menú",this::volverAlMenuFunciones);
    }

    private void phononConfigurarToken(){
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(20),dp(8),dp(20),dp(4));
        TextView intro=new TextView(this);intro.setText("Para el checkpoint restringido, primero inicia sesión en Hugging Face y acepta el acceso al modelo. Después crea un token personal con permiso de solo lectura y pégalo aquí. La app lo cifra con Android Keystore en este teléfono y solo lo envía a huggingface.co al descargar; no lo incluimos en la APK ni lo enviamos a Aplicaciones Company.");intro.setTextSize(16);box.addView(intro);
        EditText token=new EditText(this);token.setSingleLine(true);token.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);token.setHint("Token HF de solo lectura (hf_…)");token.setContentDescription("Token personal de Hugging Face con permiso de solo lectura; se guarda cifrado en el teléfono");box.addView(token,new LinearLayout.LayoutParams(-1,-2));
        new AlertDialog.Builder(this).setTitle("Acceso a modelo Hugging Face").setView(box)
                .setNeutralButton("Aceptar acceso",(d,w)->abrir("https://huggingface.co/gradium/phonon-40m-es"))
                .setNegativeButton("Cancelar",null)
                .setPositiveButton("Guardar token cifrado",(d,w)->{String value=token.getText().toString().trim();try{PhononDownloads.storeToken(this,value);aviso("Token guardado cifrado en este dispositivo.");phononInicio();}catch(Exception e){aviso("No pude guardar el token: "+textoError(e));}}).show();
    }

    private void phononDescargarModeloHub(){
        if(!PhononDownloads.hasToken(this)){
            new AlertDialog.Builder(this).setTitle("Se requiere acceso de Hugging Face")
                    .setMessage("El modelo Phonon 40m español es restringido. Inicia sesión en Hugging Face, acepta sus condiciones y configura en la app un token personal de solo lectura. Las voces públicas sí se descargan sin token.")
                    .setNegativeButton("Ahora no",null).setNeutralButton("Abrir página del modelo",(d,w)->abrir("https://huggingface.co/gradium/phonon-40m-es"))
                    .setPositiveButton("Configurar token",(d,w)->phononConfigurarToken()).show();return;
        }
        File[] fetched={null};
        trabajar("Descargando modelo Phonon español","Se descargan config.json, tokenizer.json y los pesos model.q8.gguf (aproximadamente 75 MB) desde Hugging Face. Requiere internet y el acceso aceptado; puedes cancelar.",(p,c)->{
            fetched[0]=PhononDownloads.downloadSpanishCheckpoint(this,(done,total,pct)->p.porcentaje(pct),c::si);
            PhononLocal.installModel(this,fetched[0],p::porcentaje,c::si);
            String selected=prefs.getString("phonon_voice_imported_name","");if(!selected.isEmpty()){File voice=new File(phononDirectorioVoces(),selected);File dest=new File(new File(PhononLocal.modelDir(this),"voices"),selected);PhononLocal.copy(voice,dest,50L*1024*1024);}
        },()->{PhononDownloads.delete(fetched[0]);aviso("Modelo español Phonon descargado e instalado en el almacenamiento privado de la app.");phononInicio();},()->{PhononDownloads.delete(fetched[0]);phononInicio();},error->{PhononDownloads.delete(fetched[0]);mostrarError(error,()->phononInicio());});
    }

    private static final String[][] PHONON_MX_VOICES={
        {"Rebeca","Sx8m6WdXBG06zwZT","female","1_rebeca_Sx8m6WdXBG06zwZT","Femenina","Voz grave y firme, con consonantes claras."},
        {"Regina","s58clrg2fe0MO7Y-","female","2_regina_s58clrg2fe0MO7Y-","Femenina","Voz adulta segura y dinámica."},
        {"Danae","evfxKSxpDIhmsNoq","female","3_danae_evfxKSxpDIhmsNoq","Femenina","Voz ligera, ágil y expresiva."},
        {"Azucena","KJpIQlbYrZPA4aLq","female","4_azucena_KJpIQlbYrZPA4aLq","Femenina","Voz serena, grave y con autoridad."},
        {"Jimena","qG5BXOJYrKEnXLIX","female","5_jimena_qG5BXOJYrKEnXLIX","Femenina","Voz clara, vivaz y con buena proyección."},
        {"Ximena","VDwnGxAo68C8U8vC","female","6_ximena_VDwnGxAo68C8U8vC","Femenina","Voz expresiva y conversacional."},
        {"Lalo","F05gqkzX7WhKVpSL","male","1_lalo_F05gqkzX7WhKVpSL","Masculina","Voz cálida, grave y concisa."},
        {"Aldo","ax7dW1XB0eiMfHgO","male","2_aldo_ax7dW1XB0eiMfHgO","Masculina","Voz cercana, clara y energética."},
        {"Yael","ALczEazoF4n6PmGl","male","3_yael_ALczEazoF4n6PmGl","Masculina","Voz resonante, amable y expresiva."},
        {"Ulises","G5HLUsQd659UtRe7","male","4_ulises_G5HLUsQd659UtRe7","Masculina","Voz grave, resonante y pausada."},
        {"Leonel","BkuASiOJRrJEB5qA","male","5_leonel_BkuASiOJRrJEB5qA","Masculina","Voz suave, equilibrada y cálida."},
        {"Nico","PwgPEaweQILZdGc4","male","6_nico_PwgPEaweQILZdGc4","Masculina","Voz ágil y articulada."}
    };
    private void phononElegirVozPublica(){phononCatalogoVoces("",false);}
    private int phononVocesPublicasDescargadas(){int n=0;for(String[] v:PHONON_MX_VOICES)if(new File(phononDirectorioVoces(),v[1]+".safetensors").isFile())n++;return n;}
    private void phononCatalogoVoces(String filtro,boolean soloDescargadas){
        nuevaPantalla("Voces públicas de México",this::phononInicio);
        texto("Catálogo público Phonon en español de México. Incluye 12 voces con muestras de audio. No son clonaciones de personas. Las voces del catálogo indican licencia Apache 2.0; el checkpoint Phonon español 40m tiene licencia CC BY-NC 4.0 (no comercial). La descarga de voces no requiere iniciar sesión.");
        EditText buscar=campoNombre("Buscar por nombre o tipo de voz",filtro);buscar.setSingleLine(true);final String[] query={filtro};final boolean[] solo={soloDescargadas};
        Button filtroButton=boton("",()->{solo[0]=!solo[0];phononCatalogoVoces(query[0],solo[0]);});
        LinearLayout lista=new LinearLayout(this);lista.setOrientation(LinearLayout.VERTICAL);contenido.addView(lista,new LinearLayout.LayoutParams(-1,-2));
        Runnable render=()->{
            lista.removeAllViews();int visibles=0;String q=query[0].trim().toLowerCase(Locale.ROOT);
            textoEnContenedor(lista,(solo[0]?"Voces descargadas: ":"Voces del catálogo: ")+phononVocesPublicasDescargadas()+" de "+PHONON_MX_VOICES.length);
            String[][] ordenadas=PHONON_MX_VOICES.clone();Arrays.sort(ordenadas,(a,b)->a[0].compareToIgnoreCase(b[0]));
            for(String[] v:ordenadas){String nombre=v[0],id=v[1],genero=v[4],descripcion=v[5];File archivo=new File(phononDirectorioVoces(),id+".safetensors");boolean instalada=archivo.isFile();
                if(solo[0]&&!instalada)continue;if(!q.isEmpty()&&!nombre.toLowerCase(Locale.ROOT).contains(q)&&!genero.toLowerCase(Locale.ROOT).contains(q)&&!descripcion.toLowerCase(Locale.ROOT).contains(q))continue;
                visibles++;String estado=instalada?"Descargada"+((id+".safetensors").equals(prefs.getString("phonon_voice_imported_name",""))?" y seleccionada":""):"No descargada";
                textoEnContenedor(lista,nombre+" — "+genero+" — español de México. "+descripcion+" Estado: "+estado+".");
                botonEnContenedor(lista,instalada?((id+".safetensors").equals(prefs.getString("phonon_voice_imported_name",""))?"Voz seleccionada: "+nombre:"Usar voz descargada: "+nombre):"Descargar voz pública: "+nombre,()->{if(instalada)phononSeleccionarVozPublica(nombre,id);else phononDescargarVozPublica(nombre,id);});
                botonEnContenedor(lista,"Escuchar muestra de "+nombre,()->phononEscucharMuestra(v));
                if(instalada)botonEnContenedor(lista,"Eliminar voz descargada: "+nombre,()->phononEliminarVozPublica(nombre,id));
            }
            if(visibles==0)textoEnContenedor(lista,solo[0]?"No hay voces descargadas que coincidan con la búsqueda.":"No encontré voces que coincidan con la búsqueda.");
            filtroButton.setText(solo[0]?"Mostrar las 12 voces del catálogo":"Mostrar solo voces descargadas ("+phononVocesPublicasDescargadas()+")");
        };
        filtroButton.setText(soloDescargadas?"Mostrar las 12 voces del catálogo":"Mostrar solo voces descargadas");
        // El botón alterna catálogo completo y voces instaladas; texto y resultados se refrescan al buscar.
        buscar.addTextChangedListener(new TextWatcher(){@Override public void beforeTextChanged(CharSequence s,int st,int count,int after){}@Override public void onTextChanged(CharSequence s,int st,int before,int count){query[0]=s.toString();render.run();}@Override public void afterTextChanged(Editable e){}});
        render.run();boton("Volver a Gradium/Phonon",this::phononInicio);
    }
    private void phononSeleccionarVozPublica(String nombre,String id){
        try{File voice=new File(phononDirectorioVoces(),id+".safetensors");phononValidarSafetensors(voice);if(PhononLocal.modelAvailable(this))PhononLocal.copy(voice,new File(new File(PhononLocal.modelDir(this),"voices"),voice.getName()),LIMITE_VOZ_PHONON);prefs.edit().putString("phonon_voice_imported_name",voice.getName()).apply();aviso("Voz "+nombre+" seleccionada.");phononCatalogoVoces("",false);}catch(Exception e){mostrarError(textoError(e),()->phononCatalogoVoces("",false));}
    }
    private void phononEliminarVozPublica(String nombre,String id){
        new AlertDialog.Builder(this).setTitle("Eliminar voz descargada").setMessage("Se eliminará "+nombre+" del almacenamiento privado de la app. Podrás descargarla otra vez cuando quieras.").setNegativeButton("Cancelar",(d,w)->phononCatalogoVoces("",false)).setPositiveButton("Eliminar",(d,w)->{String file=id+".safetensors";new File(phononDirectorioVoces(),file).delete();new File(new File(PhononLocal.modelDir(this),"voices"),file).delete();if(file.equals(prefs.getString("phonon_voice_imported_name","")))prefs.edit().remove("phonon_voice_imported_name").apply();phononCatalogoVoces("",false);}).show();
    }
    private void phononDescargarVozPublica(String nombre,String id){
        String filename=id+".safetensors";File[] fetched={null};
        trabajar("Descargando voz "+nombre,"Descarga pública desde Hugging Face; no requiere iniciar sesión. Al terminar quedará instalada en este dispositivo.",(p,c)->{
            fetched[0]=PhononDownloads.downloadPublicVoice(this,id,filename,(done,total,pct)->p.porcentaje(pct),c::si);phononValidarSafetensors(fetched[0]);File dest=new File(phononDirectorioVoces(),filename);PhononLocal.copy(fetched[0],dest,LIMITE_VOZ_PHONON);
        },()->{PhononDownloads.delete(fetched[0]);phononSeleccionarVozPublica(nombre,id);},()->{PhononDownloads.delete(fetched[0]);phononCatalogoVoces("",false);},error->{PhononDownloads.delete(fetched[0]);mostrarError(error,()->phononCatalogoVoces("",false));});
    }
    private void phononEscucharMuestra(String[] voz){
        String nombre=voz[0],id=voz[1],genero=voz[2],sample=voz[3]+".ogg";File file=new File(getCacheDir(),"phonon_sample_"+id+".ogg");
        Runnable reproducir=()->reproducirArchivoEnApp(Uri.fromFile(file),"audio/ogg",()->phononCatalogoVoces("",false));
        if(file.isFile()&&file.length()>0){reproducir.run();return;}
        trabajar("Descargando muestra de "+nombre,"Muestra oficial del catálogo Phonon. No requiere iniciar sesión.",(p,c)->{File downloaded=PhononDownloads.downloadPublicSample(this,genero,sample,file,(done,total,pct)->p.porcentaje(pct),c::si);if(!downloaded.equals(file)){if(file.exists())file.delete();if(!downloaded.renameTo(file))PhononLocal.copy(downloaded,file,15L*1024*1024);}},reproducir,()->phononCatalogoVoces("",false),error->mostrarError(error,()->phononCatalogoVoces("",false)));
    }

    private void phononSolicitarModelo(){
        Runnable continuar=()->phononExplorarModelos(Environment.getExternalStorageDirectory());
        if(Build.VERSION.SDK_INT>=30){
            if(Environment.isExternalStorageManager()){continuar.run();return;}
            new AlertDialog.Builder(this).setTitle("Acceso para buscar el checkpoint")
                    .setMessage("El gestor propio necesita permiso de Android para explorar el almacenamiento compartido. Solo importará los archivos esperados del checkpoint Phonon; la pantalla del selector de voces sigue mostrando únicamente archivos .safetensors.")
                    .setNegativeButton("Cancelar",null).setPositiveButton("Abrir permiso",(d,w)->{phononAccionPermiso=2;try{startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,Uri.parse("package:"+getPackageName())));}catch(Exception e){try{startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));}catch(Exception ex){phononAccionPermiso=0;aviso("No pude abrir los permisos de Android.");}}}).show();
        }else if(checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)==PackageManager.PERMISSION_GRANTED)continuar.run();
        else {phononAccionPermiso=2;requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE},PEDIDO_LECTURA_ARCHIVOS_VOZ);}
    }

    private void phononExplorarModelos(File carpeta){
        if(carpeta==null||!carpeta.isDirectory()){aviso("No se puede abrir esta carpeta.");return;}
        nuevaPantalla("Importar checkpoint Phonon",()->{File p=carpeta.getParentFile();if(p==null)phononSolicitarModelo();else phononExplorarModelos(p);});
        texto("Busca la carpeta del modelo Phonon español. Se importarán config.json, tokenizer.json y solo el archivo de pesos del modelo. Ubicación: "+carpeta.getAbsolutePath());
        File[] files=carpeta.listFiles();if(files==null){texto("Android no permite leer esta carpeta.");boton("Volver a Phonon",this::phononInicio);return;}
        Arrays.sort(files,(a,b)->a.getName().compareToIgnoreCase(b.getName()));
        if(PhononLocal.isCheckpointFolder(carpeta))boton("Usar esta carpeta como checkpoint español",()->phononImportarCheckpoint(carpeta));
        if(carpeta.getParentFile()!=null)boton("Carpeta anterior",()->phononExplorarModelos(carpeta.getParentFile()));
        int shown=0;for(File f:files){if(!f.isDirectory()||"Android".equals(f.getName()))continue;boton("Abrir carpeta "+f.getName(),()->phononExplorarModelos(f));shown++;}
        if(shown==0&&!PhononLocal.isCheckpointFolder(carpeta))texto("No hay subcarpetas aquí ni se reconoce un checkpoint compatible.");
        boton("Cancelar y volver",this::phononInicio);
    }
    private void phononImportarCheckpoint(File source){
        trabajar("Importando modelo Phonon","Copiando el checkpoint al espacio privado de la app. Verifica antes que aceptaste las condiciones del modelo español; CC BY-NC 4.0 no permite uso comercial.",(p,c)->{
            PhononLocal.installModel(this,source,p::porcentaje,c::si);
            String selected=prefs.getString("phonon_voice_imported_name","");
            if(!selected.isEmpty()){File voice=new File(phononDirectorioVoces(),selected);File dst=new File(new File(PhononLocal.modelDir(this),"voices"),selected);PhononLocal.copy(voice,dst,50L*1024*1024);}
        },()->{aviso("Checkpoint español Phonon importado. Ya puedes generar con una voz .safetensors autorizada.");phononInicio();},()->phononExplorarModelos(source),error->{mostrarError(error,()->phononExplorarModelos(source));});
    }

    // Selector interno Phonon: escanea almacenamiento compartido y muestra solo archivos .safetensors.
    private static final int LIMITE_VOZ_PHONON=50*1024*1024;
    private File phononDirectorioVoces(){File d=new File(getFilesDir(),"phonon_voices");if(!d.isDirectory())d.mkdirs();return d;}
    private void phononSolicitarImportacion(){
        Runnable continuar=()->phononSolicitarAccesoYMostrar();
        if(!prefs.getBoolean("aviso_phonon_voz_activo",true)){continuar.run();return;}
        new AlertDialog.Builder(this).setTitle("Aviso sobre voces Gradium/Phonon")
                .setMessage("Antes de importar: el archivo .safetensors contiene datos de una voz, pero no el checkpoint de síntesis; esta opción usa el motor Phonon integrado y requiere que importes también un modelo compatible. El modelo Phonon 40m en español está bajo licencia CC BY-NC 4.0, que no permite uso comercial; revisa la licencia exacta del modelo que uses. La voz clonada puede tener términos propios. Importa solo voces tuyas o con autorización expresa de su titular; no la uses para suplantar o engañar y revisa las leyes aplicables.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Entendido; buscar voz",(d,w)->continuar.run()).show();
    }
    private void phononSolicitarAccesoYMostrar(){
        if(Build.VERSION.SDK_INT>=30){
            if(Environment.isExternalStorageManager()){phononAbrirGestor();return;}
            new AlertDialog.Builder(this).setTitle("Permiso para el gestor interno")
                    .setMessage("Android requiere permitir el acceso a archivos compartidos para buscar voces compatibles. El explorador revisará el almacenamiento y mostrará únicamente archivos .safetensors, nunca la lista de carpetas; no se abrirá el selector de archivos del sistema.")
                    .setNegativeButton("Cancelar",null).setPositiveButton("Abrir permiso de Android",(d,w)->{
                        phononAccionPermiso=1;
                        try{Intent i=new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,Uri.parse("package:"+getPackageName()));startActivity(i);}catch(Exception e){try{startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));}catch(Exception ex){phononAccionPermiso=0;aviso("No pude abrir el ajuste de acceso a archivos.");}}
                    }).show();
        }else if(checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)==PackageManager.PERMISSION_GRANTED){phononAbrirGestor();}
        else {phononAccionPermiso=1;requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE},PEDIDO_LECTURA_ARCHIVOS_VOZ);}
    }
    private boolean esSafetensors(File f){return f.isFile()&&f.getName().toLowerCase(Locale.ROOT).endsWith(".safetensors");}
    private void phononAbrirGestor(){phononEscanearVoces(Environment.getExternalStorageDirectory(),"");}
    private void phononEscanearVoces(File root,String filtro){
        if(root==null||!root.isDirectory()){aviso("No se puede leer el almacenamiento compartido.");return;}
        final java.util.ArrayList<File> encontrados=new java.util.ArrayList<>();
        trabajar("Buscando voces .safetensors","Estoy revisando el almacenamiento compartido. En la lista aparecerán solo archivos de voz compatibles; no se mostrarán carpetas.",(p,c)->{
            java.util.ArrayDeque<File> pila=new java.util.ArrayDeque<>();java.util.HashSet<String> vistos=new java.util.HashSet<>();pila.push(root);int dirs=0;
            while(!pila.isEmpty()&&dirs<6000&&encontrados.size()<1000){if(c.si())throw new IOException("Búsqueda cancelada.");File dir=pila.pop();try{String path=dir.getCanonicalPath();if(!vistos.add(path))continue;}catch(Exception ignored){}
                File[] hijos=dir.listFiles();if(hijos==null)continue;dirs++;if(dirs%40==0)p.porcentaje(Math.min(95,dirs*95/6000));
                for(File f:hijos){if(f.isDirectory()){String n=f.getName();if(!n.startsWith(".")&&!"Android".equalsIgnoreCase(n)&&!"obb".equalsIgnoreCase(n))pila.push(f);}else if(esSafetensors(f)){encontrados.add(f);if(encontrados.size()>=1000)break;}}
            }
            java.util.Collections.sort(encontrados,(a,b)->a.getAbsolutePath().compareToIgnoreCase(b.getAbsolutePath()));p.porcentaje(100);
        },()->phononMostrarArchivosVoz(encontrados,filtro),()->phononInicio(),error->mostrarError(error,()->phononAbrirGestor()));
    }
    private void phononMostrarArchivosVoz(java.util.ArrayList<File> archivos,String filtro){
        nuevaPantalla("Archivos de voz .safetensors",()->phononAbrirGestor());
        texto("Solo se muestran archivos .safetensors encontrados en el almacenamiento compartido; no se muestran carpetas. Se encontraron "+archivos.size()+" archivo(s). En cada resultado se indica su ubicación.");
        EditText buscar=campoNombre("Buscar archivo por nombre o ubicación",filtro);buscar.setSingleLine(true);final String[] query={filtro};
        LinearLayout lista=new LinearLayout(this);lista.setOrientation(LinearLayout.VERTICAL);contenido.addView(lista,new LinearLayout.LayoutParams(-1,-2));
        Runnable render=()->{lista.removeAllViews();String q=query[0].trim().toLowerCase(Locale.ROOT);int count=0;for(File f:archivos){String path=f.getAbsolutePath();if(!f.getName().toLowerCase(Locale.ROOT).contains(q)&&!path.toLowerCase(Locale.ROOT).contains(q))continue;count++;String parent=f.getParent()==null?"":f.getParent();long size=f.length();String sizeTxt=size<1024*1024?(size/1024)+" KB":String.format(Locale.getDefault(),"%.1f MB",size/1048576.0);botonEnContenedor(lista,"Importar archivo: "+f.getName()+" — "+sizeTxt+". Ubicación: "+parent,()->phononImportarArchivo(f));}
            if(count==0)textoEnContenedor(lista,archivos.isEmpty()?"No encontré archivos .safetensors accesibles en el almacenamiento compartido.":"No hay archivos que coincidan con la búsqueda.");};
        buscar.addTextChangedListener(new TextWatcher(){@Override public void beforeTextChanged(CharSequence s,int st,int count,int after){}@Override public void onTextChanged(CharSequence s,int st,int before,int count){query[0]=s.toString();render.run();}@Override public void afterTextChanged(Editable e){}});
        render.run();boton("Volver a Gradium/Phonon",this::phononInicio);
    }
    private TextView textoEnContenedor(LinearLayout parent,String value){TextView t=new TextView(this);t.setText(value);t.setTextSize(17);t.setPadding(dp(14),dp(12),dp(14),dp(12));parent.addView(t,new LinearLayout.LayoutParams(-1,-2));return t;}
    private void botonEnContenedor(LinearLayout parent,String label,Runnable action){Button b=new Button(this);b.setText(label);b.setTextSize(17);b.setMinHeight(dp(54));b.setOnClickListener(v->{marcarToque(v);vibrar(0);action.run();});parent.addView(b,new LinearLayout.LayoutParams(-1,-2));}
    private boolean phononValidarSafetensors(File file)throws Exception{
        if(file.length()<16||file.length()>LIMITE_VOZ_PHONON)throw new IOException("El archivo debe pesar menos de 50 MB y contener datos válidos.");
        try(java.io.RandomAccessFile raf=new java.io.RandomAccessFile(file,"r")){
            long header=0;for(int i=0;i<8;i++)header|=((long)raf.readUnsignedByte())<<(8*i);
            if(header<2||header>16*1024*1024||header>file.length()-8)throw new IOException("El archivo no contiene una cabecera safetensors válida.");
            byte[] bytes=new byte[(int)header];raf.readFully(bytes);String json=new String(bytes,java.nio.charset.StandardCharsets.UTF_8);JSONObject obj=new JSONObject(json);boolean tensor=false;java.util.Iterator<String> it=obj.keys();while(it.hasNext()){String key=it.next();if(!"__metadata__".equals(key)&&obj.optJSONObject(key)!=null){tensor=true;break;}}
            if(!tensor)throw new IOException("No encontré tensores válidos en el archivo de voz.");return true;
        }
    }
    private void phononImportarArchivo(File origen){
        File destino=new File(phononDirectorioVoces(),origen.getName()),tmp=new File(phononDirectorioVoces(),origen.getName()+".part");
        try{phononValidarSafetensors(origen);tmp.delete();try(java.io.InputStream in=new java.io.BufferedInputStream(new java.io.FileInputStream(origen));java.io.OutputStream out=new java.io.BufferedOutputStream(new java.io.FileOutputStream(tmp))){byte[] b=new byte[32768];long total=0;int n;while((n=in.read(b))!=-1){total+=n;if(total>LIMITE_VOZ_PHONON)throw new IOException("El archivo supera el límite de 50 MB.");out.write(b,0,n);}}
            phononValidarSafetensors(tmp);if(destino.exists()&&!destino.delete())throw new IOException("No pude reemplazar la voz anterior.");if(!tmp.renameTo(destino))throw new IOException("No pude guardar la voz en el espacio privado de la app.");prefs.edit().putString("phonon_voice_imported_name",destino.getName()).apply();
            if(PhononLocal.modelAvailable(this)){File modelVoice=new File(new File(PhononLocal.modelDir(this),"voices"),destino.getName());PhononLocal.copy(destino,modelVoice,50L*1024*1024);}
            new AlertDialog.Builder(this).setTitle("Voz importada").setMessage("Guardé "+destino.getName()+" en el almacenamiento privado. Ya puedes seleccionarla en Texto a voz con Gradium/Phonon cuando el checkpoint español esté instalado.").setPositiveButton("Entendido",(d,w)->phononInicio()).show();
        }catch(Exception e){tmp.delete();aviso("No pude importar la voz: "+textoError(e));phononAbrirGestor();}
    }

    private File clonarVozCarpeta(){File d=new File(getFilesDir(),"clonar_voz");if(!d.isDirectory())d.mkdirs();return d;}
    private File clonarVozReferencia(){
        File dest=new File(clonarVozCarpeta(),"referencia_usuario.audio");
        // Preserve an existing reference from older experimental builds, then remove obsolete model files.
        File legacy=new File(new File(getFilesDir(),"openvoice_v2_onnx"),"referencia_usuario.audio");
        if(!dest.isFile()&&legacy.isFile())try(java.io.InputStream in=new java.io.FileInputStream(legacy);java.io.OutputStream out=new java.io.FileOutputStream(dest)){byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}catch(Exception ignored){}
        File oldDir=legacy.getParentFile();if(oldDir!=null&&oldDir.isDirectory()){File[] old=oldDir.listFiles();if(old!=null)for(File f:old)if(!f.equals(legacy))f.delete();legacy.delete();oldDir.delete();}
        return dest;
    }
    private void clonarVozElegirReferencia(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("audio/*");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try{startActivityForResult(i,PEDIDO_CLONAR_REFERENCIA);}catch(Exception e){aviso("No pude abrir Archivos para elegir el audio de referencia.");}
    }
    private void clonarVozCopiarReferencia(Uri uri){
        File dest=clonarVozReferencia(),tmp=new File(dest.getParentFile(),dest.getName()+".part");tmp.delete();
        try(java.io.InputStream in=getContentResolver().openInputStream(uri);java.io.OutputStream out=new java.io.BufferedOutputStream(new java.io.FileOutputStream(tmp))){
            if(in==null)throw new IOException("No pude leer el audio seleccionado.");byte[] b=new byte[32768];long total=0;int n;while((n=in.read(b))!=-1){total+=n;if(total>50L*1024*1024)throw new IOException("Para esta prueba el audio debe pesar menos de 50 MB.");out.write(b,0,n);}out.flush();
            if(total<1024)throw new IOException("El archivo está vacío o no parece contener audio.");if(dest.exists())dest.delete();if(!tmp.renameTo(dest))throw new IOException("No pude guardar la referencia en el espacio privado de la app.");aviso("Referencia de voz guardada solo dentro de la app.");clonarVozInicio();
        }catch(Exception e){tmp.delete();aviso("No pude guardar la referencia: "+textoError(e));clonarVozInicio();}
    }
    private File clonarVozGrabacionTemporal(){return new File(clonarVozCarpeta(),"captura_referencia_temporal.m4a");}
    private void clonarVozIniciarGrabacion(){
        conMicrofono(()->{
            File tmp=clonarVozGrabacionTemporal();tmp.delete();
            try{
                MediaRecorder r=Build.VERSION.SDK_INT>=31?new MediaRecorder(this):new MediaRecorder();
                r.setAudioSource(MediaRecorder.AudioSource.MIC);r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);r.setAudioSamplingRate(22050);r.setAudioEncodingBitRate(64000);r.setAudioChannels(1);r.setMaxDuration(16000);r.setOutputFile(tmp.getAbsolutePath());r.setOnInfoListener((rec,what,extra)->{if(what==MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED)clonarVozDetenerGrabacion();});r.prepare();r.start();ovGrabadora=r;ovGrabacionTemporal=tmp;ovGrabacionInicioMs=android.os.SystemClock.elapsedRealtime();aviso("Grabando referencia. Habla con voz clara y detén la grabación entre 8 y 15 segundos.");clonarVozInicio();
            }catch(Exception e){if(ovGrabadora!=null)try{ovGrabadora.release();}catch(Exception ignored){}ovGrabadora=null;tmp.delete();aviso("No pude iniciar la grabación: "+textoError(e));clonarVozInicio();}
        });
    }
    private void clonarVozDetenerGrabacion(){
        MediaRecorder r=ovGrabadora;File tmp=ovGrabacionTemporal;long dur=android.os.SystemClock.elapsedRealtime()-ovGrabacionInicioMs;ovGrabadora=null;ovGrabacionTemporal=null;
        if(r!=null){try{r.stop();}catch(Exception e){if(tmp!=null)tmp.delete();}finally{try{r.reset();}catch(Exception ignored){}try{r.release();}catch(Exception ignored){}}}
        if(tmp!=null&&tmp.isFile()&&tmp.length()>1024&&dur>=3000&&dur<=16000){File dest=clonarVozReferencia();if(dest.exists())dest.delete();if(tmp.renameTo(dest)){aviso("Grabación guardada como referencia, solo en este teléfono.");}else{tmp.delete();aviso("No pude guardar la grabación como referencia.");}}
        else{if(tmp!=null)tmp.delete();aviso(dur<3000?"La grabación fue demasiado corta; intenta grabar por lo menos 3 segundos.":"No se pudo guardar una grabación válida.");}
        clonarVozInicio();
    }
    private void clonarVozCancelarGrabacion(){MediaRecorder r=ovGrabadora;File tmp=ovGrabacionTemporal;ovGrabadora=null;ovGrabacionTemporal=null;if(r!=null){try{r.stop();}catch(Exception ignored){}try{r.release();}catch(Exception ignored){}}if(tmp!=null)tmp.delete();aviso("Grabación descartada.");clonarVozInicio();}
    private void clonarVozInicio(){
        File ref=clonarVozReferencia();
        nuevaPantalla("Clonar voz",this::volverAlMenuFunciones);
        texto("Clona una voz directamente desde una grabación, sin usar los motores de texto a voz del dispositivo. Selecciona o graba el audio y escúchalo antes de generar. Pocket TTS procesa la referencia y el texto localmente; solo se descarga una vez el paquete del modelo español. Usa una voz propia o con permiso explícito.");
        if(ovGrabadora!=null){texto("Grabando la referencia. Habla claro y detén la grabación entre 8 y 15 segundos.");boton("Terminar y usar esta grabación",this::clonarVozDetenerGrabacion);boton("Descartar grabación",this::clonarVozCancelarGrabacion);return;}
        texto(ref.isFile()?"Hay una referencia guardada en el almacenamiento privado de la app.":"Selecciona o graba una referencia limpia de una sola persona. Recomendado: 5 a 15 segundos, sin música ni ruido.");
        boton("Elegir audio de referencia",this::clonarVozElegirReferencia);
        boton("Grabar referencia desde la aplicación",this::clonarVozIniciarGrabacion);
        if(ref.isFile()){
            boton("Escuchar audio de referencia antes de clonar",()->reproducirArchivoEnApp(Uri.fromFile(ref),"audio/*",this::clonarVozInicio));
            boton("Borrar referencia guardada",()->new AlertDialog.Builder(this).setTitle("Borrar referencia").setMessage("Se borrará el audio privado que se usa para esta clonación.").setNegativeButton("Cancelar",null).setPositiveButton("Borrar",(d,w)->{ref.delete();clonarVozInicio();}).show());
            boton("Continuar con Pocket TTS",this::clonarVozPocketInicio);
        }
        boton("Volver al menú",this::volverAlMenuFunciones);
    }

    private void clonarVozPocketInicio(){
        File referencia=clonarVozReferencia();
        nuevaPantalla("Clonar voz",this::clonarVozInicio);
        texto("Pocket TTS crea voz directamente desde la grabación de referencia; no usa los motores de texto a voz del teléfono. Descarga inicial: unos 208 MB; los archivos de modelo ocupan cerca de 419 MiB ya instalados. Después genera localmente y no sube tu audio. Usa solo una voz propia o con permiso explícito; una muestra limpia de 5 a 15 segundos suele dar mejor resultado.");
        if(!PocketTtsLocal.disponible(this)){
            texto("El modelo español todavía no está descargado. Se verificará la descarga y se guardará en el almacenamiento privado de Estudio Pro Company.");
            boton("Descargar modelo español (208 MB)",()->trabajar("Descargando Pocket TTS español","Descargando el paquete español de Pocket TTS (~208 MB). Mantén internet activo; se verificará y descomprimirá en el teléfono.",(p,c)->PocketTtsLocal.descargar(this,p,c),()->{aviso("Modelo de Pocket TTS descargado y verificado. Ya puedes probar la clonación local.");clonarVozPocketInicio();},this::clonarVozPocketInicio));
            boton("Volver a Clonar voz",this::clonarVozInicio);
            return;
        }
        texto("Modelo español verificado y listo. El archivo de referencia guardado en Clonar voz se usará aquí.");
        if(referencia.isFile())boton("Escuchar referencia antes de clonar",()->reproducirArchivoEnApp(Uri.fromFile(referencia),"audio/*",this::clonarVozPocketInicio));
        else texto("Primero selecciona o graba una referencia en la pantalla anterior.");
        EditText frase=campoNombre("Texto que dirá la voz clonada (hasta 300 caracteres)",prefs.getString("pockettts_test_text","Esta es una prueba para una clonación."));
        frase.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);frase.setMinLines(2);frase.setFilters(new InputFilter[]{new InputFilter.LengthFilter(300)});
        frase.addTextChangedListener(new TextWatcher(){@Override public void beforeTextChanged(CharSequence s,int st,int count,int after){}@Override public void onTextChanged(CharSequence s,int st,int before,int count){prefs.edit().putString("pockettts_test_text",s.toString()).apply();}@Override public void afterTextChanged(Editable e){}});
        if(referencia.isFile())boton("Generar clonación con Pocket TTS (local)",()->{
            String textoVoz=frase.getText().toString().trim();if(textoVoz.isEmpty()){aviso("Escribe el texto que quieres generar.");return;}if(textoVoz.length()>300){aviso("El texto admite hasta 300 caracteres.");return;}
            Uri[] generado={null};
            trabajar("Generando voz con Pocket TTS","El motor carga los modelos en el teléfono y crea audio directamente a partir de la referencia. La primera generación puede tardar y usar bastante memoria.",(p,c)->generado[0]=PocketTtsLocal.generar(this,referencia,textoVoz,p,c),()->{
                Runnable back=this::clonarVozPocketInicio;nuevaPantalla("Resultado de Pocket TTS",back);
                texto("Pocket TTS terminó la generación local. Escucha el resultado para comprobar si la voz se entiende y se parece a la referencia.");
                boton("Escuchar voz generada",()->reproducirArchivoEnApp(generado[0],"audio/x-wav",back));
                boton("Volver a Pocket TTS",back);
            },this::clonarVozPocketInicio);
        });
        boton("Borrar modelo Pocket TTS y liberar espacio",()->new AlertDialog.Builder(this).setTitle("Borrar modelo Pocket TTS").setMessage("Se borrarán los modelos descargados y los datos de caché de esta alternativa (~419 MiB). La grabación original guardada en Clonar voz no se borra.").setNegativeButton("Cancelar",null).setPositiveButton("Borrar",(d,w)->{PocketTtsLocal.borrarModelos(this);aviso("Modelo Pocket TTS eliminado.");clonarVozPocketInicio();}).show());
        boton("Volver a Clonar voz",this::clonarVozInicio);
    }

    private void ttsGenerar(){
        final ArrayList<TtsPorBloques.Bloque> blocks=new ArrayList<>();for(TtsBloqueUi b:ttsBloquesUi)if(b.texto!=null&&!b.texto.trim().isEmpty())blocks.add(new TtsPorBloques.Bloque(b.paquete,ttsAplicarReglas(b.texto.trim()),b.voz,b.idioma,b.velocidad,b.tono,b.volumen));
        if(blocks.isEmpty()){aviso("Escribe texto en al menos un bloque.");return;}
        final boolean wav=ttsSalidaFormato==1,mp3=ttsSalidaFormato==2;final String ext=mp3?".mp3":(wav?".wav":".m4a"),mime=mp3?"audio/mpeg":(wav?"audio/x-wav":"audio/mp4");
        File pcm=cache("tts_dialogo_final.pcm"),encoded=cache("tts_dialogo_final"+ext);Uri[] result={null};
        trabajar("Generando voz por bloques","El motor sintetizará cada etiqueta en orden y unirá las voces en un archivo. El tiempo depende del motor y la longitud del guion.",
                (p,c)->{try{TtsPorBloques.generar(this,blocks,pcm,new int[]{0,250,500,1000,2000}[ttsSilencio],ttsNormalizar,escalar(p,0,80),c);if(mp3)CodificadorMp3.codificar(pcm,encoded,bitrateMp3(ttsSalidaMp3),escalar(p,80,99),c);else if(wav)Audio.pcmAWav(pcm,encoded,escalar(p,80,99),c);else Audio.pcmAM4a(pcm,encoded,escalar(p,80,99),c);result[0]=Audio.guardar(this,encoded,"Texto a voz"+ext,mime,false);}finally{pcm.delete();encoded.delete();}},
                ()->{nuevaPantalla("Audio de texto listo",this::ttsEditor);texto("Se generó y guardó el audio completo en Música/Estudio Pro Company.");boton("Reproducir el audio",()->abrirArchivo(result[0],mime));boton("Compartir el audio",()->compartir(result[0],mime));boton("Volver al guion",this::ttsEditor);},
                ()->{pcm.delete();encoded.delete();ttsEditor();});
    }


    // ---------- Herramientas adicionales de audio ----------

    private void plusInicio() {
        nuevaPantalla("Más herramientas de audio", this::volverAlMenuFunciones);
        texto("Convierte varios audios, divide una grabación en partes, elimina pausas largas, edita etiquetas MP3 o prepara un tono de llamada.");
        boton("Convertir varios audios", this::plusLote);
        boton("Dividir un audio en partes", this::plusDividirElegir);
        boton("Quitar pausas largas de un audio", this::plusSilenciosElegir);
        boton("Editar título, artista y álbum de un MP3", this::plusEtiquetasElegir);
        boton("Reducir ruido de fondo suave", this::plusReducirRuido);
        boton("Ecualizador de graves y agudos", this::plusEcualizador);
        boton("Cambiar canales estéreo y mono", this::plusCanales);
        boton("Preparar un tono de llamada", this::plusPrepararTono);
        boton("Volver", this::volverAlMenuFunciones);
    }

    private static int bitrateMp3(int calidad) { return calidad == 0 ? 128 : (calidad == 2 ? 256 : 192); }
    private boolean plusWav() { return plusFormato == 1; }
    private boolean plusMp3() { return plusFormato == 2; }
    private String plusExt(boolean wav, boolean mp3) { return mp3 ? ".mp3" : (wav ? ".wav" : ".m4a"); }
    private String plusMime(boolean wav, boolean mp3) { return mp3 ? "audio/mpeg" : (wav ? "audio/x-wav" : "audio/mp4"); }
    private void plusCodificar(File pcm, File destino, boolean wav, boolean mp3, Audio.Progreso p, Audio.Cancelado c) throws Exception {
        if (mp3) CodificadorMp3.codificar(pcm, destino, bitrateMp3(plusCalidadMp3), p, c); else if (wav) Audio.pcmAWav(pcm, destino, p, c); else Audio.pcmAM4a(pcm, destino, p, c);
    }

    private void plusLote() {
        nuevaPantalla("Convertir varios audios", this::plusInicio);
        texto("Elige varios archivos a la vez. Cada uno se convierte a M4A, WAV o MP3. Los MP3 pueden importarse si el decodificador del teléfono los admite.");
        ciclo("Formato de salida", new String[] {"M4A, tamaño menor", "WAV, sin compresión", "MP3, compatible con muchos reproductores"}, () -> plusFormato, v -> plusFormato = v);
        ciclo("Calidad MP3, si eliges ese formato", new String[] {"Ligera, 128 kb/s", "Equilibrada, 192 kb/s", "Alta, 256 kb/s"}, () -> plusCalidadMp3, v -> plusCalidadMp3 = v);
        boton("Elegir varios audios y convertirlos", () -> elegirArchivo(PEDIDO_LOTE_AUDIO,
                "audio/*", true, uris -> plusConvertirLote(uris)));
        boton("Volver", this::plusInicio);
    }

    private void plusConvertirLote(List<Uri> uris) {
        final boolean wav = plusWav();
        final boolean mp3 = plusMp3();
        final String ext = plusExt(wav, mp3), mime = plusMime(wav, mp3);
        trabajar("Convirtiendo varios audios", "Procesaré los archivos uno por uno. Puedes cancelar; los que ya se guardaron se conservarán.",
                (p, c) -> {
                    List<String> fallidos = new ArrayList<>();
                    int total = uris.size();
                    for (int i = 0; i < total; i++) {
                        if (c.si()) throw new Audio.Cancelacion();
                        Uri uri = uris.get(i);
                        String nombre = nombreArchivo(nombreDe(uri), "Audio " + (i + 1));
                        int dot = nombre.lastIndexOf('.'); if (dot > 0) nombre = nombre.substring(0, dot);
                        File pcm = cache("lote_audio_" + i + ".pcm");
                        File out = cache("lote_audio_" + i + ext);
                        try {
                            Audio.decodificar(this, uri, pcm, escalar(p, i * 100 / total, (i * 100 + 60) / total), c);
                            plusCodificar(pcm, out, wav, mp3, escalar(p, (i * 100 + 60) / total, (i + 1) * 100 / total), c);
                            Audio.guardar(this, out, nombre + ext, mime, false);
                        } catch (Audio.Cancelacion e) { throw e; }
                        catch (Exception e) { fallidos.add(nombre + ": " + textoError(e)); }
                        finally { pcm.delete(); out.delete(); }
                    }
                    prefs.edit().putString("plus_lote_fallas", android.text.TextUtils.join("\n", fallidos)).putInt("plus_lote_total", total).putInt("plus_lote_ok", total - fallidos.size()).apply();
                },
                () -> {
                    int total = prefs.getInt("plus_lote_total", uris.size());
                    int ok = prefs.getInt("plus_lote_ok", 0);
                    String fail = prefs.getString("plus_lote_fallas", "");
                    nuevaPantalla("Conversión por lotes lista", this::plusInicio);
                    texto("Se convirtieron " + ok + " de " + total + " audios. Se guardaron en Música/Estudio Pro Company.");
                    if (!fail.isEmpty()) texto("Archivos que no se pudieron convertir:\n" + fail);
                    boton("Convertir otros audios", this::plusLote);
                    boton("Volver", this::plusInicio);
                }, this::plusInicio);
    }

    private void plusDividirElegir() {
        nuevaPantalla("Dividir un audio", this::plusInicio);
        texto("Elige una grabación y se dividirá en partes consecutivas del mismo tamaño aproximado.");
        ciclo("Formato de salida", new String[] {"M4A, tamaño menor", "WAV, sin compresión", "MP3, compatible con muchos reproductores"}, () -> plusFormato, v -> plusFormato = v);
        ciclo("Calidad MP3, si eliges ese formato", new String[] {"Ligera, 128 kb/s", "Equilibrada, 192 kb/s", "Alta, 256 kb/s"}, () -> plusCalidadMp3, v -> plusCalidadMp3 = v);
        boton("Elegir audio", () -> elegirArchivo(PEDIDO_DIVIDIR_AUDIO, "audio/*", false,
                uris -> plusPrepararDividir(uris.get(0))));
        boton("Volver", this::plusInicio);
    }

    private void plusPrepararDividir(Uri uri) {
        final String original = nombreDe(uri);
        final String base = original.contains(".") ? original.substring(0, original.lastIndexOf('.')) : original;
        File pcm = cache("plus_dividir_origen.pcm");
        trabajar("Preparando audio para dividir", "Leyendo " + original + ".",
                (p, c) -> Audio.decodificar(this, uri, pcm, p, c),
                () -> plusConfigurarDividir(pcm, base), () -> { pcm.delete(); plusDividirElegir(); });
    }

    private void plusConfigurarDividir(File pcm, String base) {
        nuevaPantalla("Configurar partes", this::plusDividirElegir);
        long frames = pcm.length() / Audio.BYTES_MARCO;
        texto("Dura " + duracion(frames) + ". Escribe la duración de cada parte en segundos. Se guardará el audio original dividido en archivos separados.");
        EditText dur = campoNombre("Segundos por parte, por ejemplo 60", "60");
        dur.setInputType(InputType.TYPE_CLASS_NUMBER);
        ciclo("Formato", new String[] {"M4A", "WAV", "MP3"}, () -> plusFormato, v -> plusFormato = v);
        boton("Dividir y guardar las partes", () -> {
            int sec; try { sec = Integer.parseInt(dur.getText().toString().trim()); }
            catch (Exception e) { aviso("Escribe una duración en segundos."); return; }
            if (sec < 5 || sec > 3600) { aviso("Elige entre 5 y 3600 segundos por parte."); return; }
            long partFrames = (long) sec * Audio.HZ;
            int count = (int) ((frames + partFrames - 1) / partFrames);
            if (count > 100) { aviso("Serían más de 100 archivos. Elige partes más largas."); return; }
            final boolean wav = plusWav();
            final boolean mp3 = plusMp3();
            final String ext = plusExt(wav, mp3), mime = plusMime(wav, mp3);
            trabajar("Dividiendo el audio", "Guardaré " + count + " partes en Música/Estudio Pro Company.",
                    (p, c) -> {
                        for (int i = 0; i < count; i++) {
                            if (c.si()) throw new Audio.Cancelacion();
                            File clip = cache("plus_parte.pcm"), enc = cache("plus_parte" + ext);
                            long from = (long) i * partFrames, to = Math.min(frames, from + partFrames);
                            try {
                                Audio.recortarPcm(pcm, clip, from, to, escalar(p, i * 100 / count, (i * 100 + 45) / count), c);
                                plusCodificar(clip, enc, wav, mp3, escalar(p, (i * 100 + 45) / count, (i + 1) * 100 / count), c);
                                String n = nombreArchivo(base, "Audio") + " - parte " + String.format(Locale.ROOT, "%02d", i + 1) + ext;
                                Audio.guardar(this, enc, n, mime, false);
                            } finally { clip.delete(); enc.delete(); }
                        }
                    },
                    () -> {
                        pcm.delete(); nuevaPantalla("Partes guardadas", this::plusInicio);
                        texto("Se dividió el audio en " + count + " archivos, guardados en Música/Estudio Pro Company.");
                        boton("Volver a herramientas adicionales", this::plusInicio);
                    }, () -> { pcm.delete(); plusDividirElegir(); });
        });
        boton("Volver", this::plusDividirElegir);
    }

    private void plusSilenciosElegir() {
        nuevaPantalla("Quitar pausas largas", this::plusInicio);
        texto("Se detectan pausas internas largas por su bajo nivel de sonido y se acorta su parte central. No identifica voces; una voz suave podría confundirse con silencio. Revisa el resultado antes de compartirlo.");
        boton("Elegir audio", () -> elegirArchivo(PEDIDO_SILENCIOS_AUDIO, "audio/*", false,
                uris -> plusConfigurarSilencios(uris.get(0))));
        boton("Volver", this::plusInicio);
    }

    private void plusConfigurarSilencios(Uri uri) {
        String original = nombreDe(uri);
        String base = original.contains(".") ? original.substring(0, original.lastIndexOf('.')) : original;
        nuevaPantalla("Ajustar detección de pausas", this::plusSilenciosElegir);
        texto("Elige el umbral de volumen y la duración mínima que se considerará una pausa. Se conservan 120 milisegundos antes y después de cada pausa recortada.");
        EditText threshold = campoNombre("Umbral de volumen, 1 a 20 por ciento", "3");
        threshold.setInputType(InputType.TYPE_CLASS_NUMBER);
        EditText minDur = campoNombre("Pausa mínima en segundos", "0.8");
        minDur.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        ciclo("Formato de salida", new String[] {"M4A", "WAV", "MP3"}, () -> plusFormato, v -> plusFormato = v);
        ciclo("Calidad MP3, si eliges ese formato", new String[] {"Ligera, 128 kb/s", "Equilibrada, 192 kb/s", "Alta, 256 kb/s"}, () -> plusCalidadMp3, v -> plusCalidadMp3 = v);
        boton("Detectar, acortar pausas y guardar", () -> {
            int th; double sec;
            try { th = Integer.parseInt(threshold.getText().toString().trim()); sec = Double.parseDouble(minDur.getText().toString().trim().replace(',', '.')); }
            catch (Exception e) { aviso("Revisa el umbral y la duración mínima."); return; }
            if (th < 1 || th > 20 || sec < .2 || sec > 10) { aviso("Usa umbral de 1 a 20 y duración de 0,2 a 10 segundos."); return; }
            final boolean wav = plusWav();
            final boolean mp3 = plusMp3();
            final String ext = plusExt(wav, mp3), mime = plusMime(wav, mp3);
            File pcm = cache("plus_pausa_origen.pcm"), limpio = cache("plus_pausa_limpio.pcm"), enc = cache("plus_pausa" + ext);
            trabajar("Acortando pausas", "Primero se mide el audio y luego se exporta. Escucha el archivo resultante para asegurarte de que no se haya recortado voz.",
                    (p, c) -> {
                        try {
                            Audio.decodificar(this, uri, pcm, escalar(p, 0, 30), c);
                            AudioProcesamiento.quitarSilencios(pcm, limpio, th, sec, escalar(p, 30, 75), c);
                            plusCodificar(limpio, enc, wav, mp3, escalar(p, 75, 95), c);
                            Audio.guardar(this, enc, nombreArchivo(base, "Audio") + " - pausas reducidas" + ext, mime, false);
                        } finally { pcm.delete(); limpio.delete(); enc.delete(); }
                    },
                    () -> { nuevaPantalla("Audio con pausas acortadas", this::plusInicio); texto("Se guardó en Música/Estudio Pro Company. Escúchalo antes de usarlo: los sonidos bajos pueden haberse detectado como pausas."); boton("Volver", this::plusInicio); },
                    () -> { pcm.delete(); limpio.delete(); enc.delete(); plusInicio(); });
        });
        boton("Volver", this::plusSilenciosElegir);
    }

    private int plusRuidoUmbral=0,plusEqPreset=0;
    private void plusReducirRuido(){
        nuevaPantalla("Reducir ruido de fondo",this::plusInicio);
        texto("Atenúa sonidos de bajo nivel durante la reproducción; no separa voz y ruido cuando se mezclan, y puede bajar voces suaves. Escucha la muestra/resultados antes de conservarlos.");
        ciclo("Intensidad de atenuación",new String[]{"Suave, umbral 5 %","Moderada, 10 %","Fuerte, 15 %","Muy fuerte, 20 %"},()->plusRuidoUmbral,v->plusRuidoUmbral=v);
        ciclo("Formato de salida",new String[]{"M4A","WAV","MP3"},()->plusFormato,v->plusFormato=v);if(plusFormato==2)ciclo("Calidad MP3",new String[]{"128 kb/s","192 kb/s","256 kb/s"},()->plusCalidadMp3,v->plusCalidadMp3=v);
        boton("Elegir audio y atenuar ruido",()->elegirArchivo(58,"audio/*",false,uris->{Uri u=uris.get(0);String base=sinExtension(nombreDe(u));final boolean wav=plusWav(),mp3=plusMp3();final String ext=plusExt(wav,mp3),mime=plusMime(wav,mp3),name=base;final int threshold=(plusRuidoUmbral+1)*5;File pcm=cache("noise_in.pcm"),clean=cache("noise_clean.pcm"),out=cache("noise"+ext);trabajar("Atenuando sonidos bajos","Una puerta gradual reduce niveles bajos; no distingue entre ruido y voz suave.",(p,c)->{try{Audio.decodificar(this,u,pcm,escalar(p,0,35),c);AudioProcesamiento.procesar(pcm,clean,0,0,false,threshold,escalar(p,35,75),c);plusCodificar(clean,out,wav,mp3,escalar(p,75,99),c);Audio.guardar(this,out,nombreArchivo(name,"Audio")+" - ruido atenuado"+ext,mime,false);}finally{pcm.delete();clean.delete();out.delete();}},()->{nuevaPantalla("Audio procesado",this::plusReducirRuido);texto("Se guardó una copia en Música/Estudio Pro Company. Escúchala aquí antes de borrar el original.");boton("Volver",this::plusInicio);},()->{pcm.delete();clean.delete();out.delete();plusReducirRuido();});}));boton("Volver",this::plusInicio);
    }
    private void plusEcualizador(){
        nuevaPantalla("Ecualizador de audio",this::plusInicio);
        texto("Ajusta graves y agudos con filtros sencillos. Los cambios fuertes pueden colorear la voz o reducir claridad; escucha el resultado.");
        ciclo("Perfil",new String[]{"Sin cambio","Realzar graves","Realzar agudos","Voz clara","Realzar graves y agudos","Reducir graves y agudos"},()->plusEqPreset,v->plusEqPreset=v);
        ciclo("Formato de salida",new String[]{"M4A","WAV","MP3"},()->plusFormato,v->plusFormato=v);if(plusFormato==2)ciclo("Calidad MP3",new String[]{"128 kb/s","192 kb/s","256 kb/s"},()->plusCalidadMp3,v->plusCalidadMp3=v);
        boton("Elegir audio y aplicar ecualización",()->elegirArchivo(59,"audio/*",false,uris->{Uri u=uris.get(0);String base=sinExtension(nombreDe(u));final boolean wav=plusWav(),mp3=plusMp3();final String ext=plusExt(wav,mp3),mime=plusMime(wav,mp3),name=base;final int eq=plusEqPreset;File pcm=cache("eq_in.pcm"),processed=cache("eq_out.pcm"),out=cache("eq"+ext);trabajar("Ecualizando audio","Aplicando el perfil elegido y guardando una copia.",(p,c)->{try{Audio.decodificar(this,u,pcm,escalar(p,0,35),c);AudioEcualizador.aplicar(pcm,processed,eq,escalar(p,35,75),c);plusCodificar(processed,out,wav,mp3,escalar(p,75,99),c);Audio.guardar(this,out,nombreArchivo(name,"Audio")+" - ecualizado"+ext,mime,false);}finally{pcm.delete();processed.delete();out.delete();}},()->{nuevaPantalla("Audio ecualizado",this::plusEcualizador);texto("Se guardó una copia en Música/Estudio Pro Company. Escucha y compara antes de borrar el original.");boton("Volver",this::plusInicio);},()->{pcm.delete();processed.delete();out.delete();plusEcualizador();});}));boton("Volver",this::plusInicio);
    }

    private void plusCanales(){
        nuevaPantalla("Cambiar canales de audio",this::plusInicio);
        texto("Convierte estéreo a mono, copia el canal izquierdo/derecho a ambos lados o intercambia canales. Es una herramienta de volumen espacial simple, no una separación de instrumentos.");
        ciclo("Modo",new String[]{"Mono: mezcla ambos canales","Solo canal izquierdo en ambos lados","Solo canal derecho en ambos lados","Intercambiar izquierda y derecha"},()->canalesModo,v->canalesModo=v);
        ciclo("Formato de salida",new String[]{"M4A","WAV","MP3"},()->plusFormato,v->plusFormato=v);
        if(plusFormato==2)ciclo("Calidad MP3",new String[]{"128 kb/s","192 kb/s","256 kb/s"},()->plusCalidadMp3,v->plusCalidadMp3=v);
        boton("Elegir audio",()->elegirArchivo(48,"audio/*",false,uris->{Uri u=uris.get(0);String base=nombreDe(u);if(base.contains("."))base=base.substring(0,base.lastIndexOf('.'));final String name=base;final boolean wav=plusWav(),mp3=plusMp3();final String ext=plusExt(wav,mp3),mime=plusMime(wav,mp3);final int mode=canalesModo;File pcm=cache("canales_in.pcm"),changed=cache("canales_out.pcm"),enc=cache("canales_out"+ext);trabajar("Procesando canales","Leyendo el audio, aplicando el modo elegido y exportándolo.",(p,c)->{try{Audio.decodificar(this,u,pcm,escalar(p,0,30),c);AudioCanales.aplicar(pcm,changed,mode,escalar(p,30,70),c);plusCodificar(changed,enc,wav,mp3,escalar(p,70,99),c);Audio.guardar(this,enc,name+" - canales"+ext,mime,false);}finally{pcm.delete();changed.delete();enc.delete();}},()->{nuevaPantalla("Audio guardado",this::plusInicio);texto("Se guardó en Música/Estudio Pro Company.");boton("Volver",this::plusInicio);},()->{pcm.delete();changed.delete();enc.delete();plusCanales();});}));
        boton("Volver",this::plusInicio);
    }
    private int canalesModo=0;

    private void plusEtiquetasElegir() {
        nuevaPantalla("Editar etiquetas de MP3", this::plusInicio);
        texto("Esta herramienta edita etiquetas ID3 de MP3. Conserva el audio comprimido original sin recodificarlo.");
        boton("Elegir un MP3", () -> elegirArchivo(PEDIDO_ETIQUETAS_MP3, "audio/*", false,
                uris -> plusEtiquetasFormulario(uris.get(0))));
        boton("Volver", this::plusInicio);
    }

    private void plusEtiquetasFormulario(Uri uri) {
        String name = nombreDe(uri);
        if (!name.toLowerCase(Locale.ROOT).endsWith(".mp3")) { aviso("El editor de etiquetas necesita un archivo con extensión .mp3."); plusEtiquetasElegir(); return; }
        nuevaPantalla("Datos del MP3", this::plusEtiquetasElegir);
        EditText title = campoNombre("Título", name.substring(0, name.length() - 4));
        EditText artist = campoNombre("Artista", "");
        EditText album = campoNombre("Álbum", "");
        boton("Guardar una copia con estos datos", () -> {
            final String titulo = title.getText().toString();
            final String artista = artist.getText().toString();
            final String albumTexto = album.getText().toString();
            File tmp = cache("mp3_etiquetado.mp3"); String outName = nombreArchivo(titulo, "Audio") + ".mp3";
            trabajar("Actualizando etiquetas MP3", "Se copiará el audio original y se escribirán las etiquetas ID3.",
                    (p, c) -> {
                        try {
                            EtiquetasMp3.escribir(this, uri, tmp, titulo, artista, albumTexto, p, c);
                            Audio.guardar(this, tmp, outName, "audio/mpeg", false);
                        } finally { tmp.delete(); }
                    },
                    () -> { nuevaPantalla("MP3 guardado", this::plusInicio); texto("Se guardó una copia etiquetada en Música/Estudio Pro Company. El original no se modificó."); boton("Volver", this::plusInicio); },
                    () -> { tmp.delete(); plusEtiquetasElegir(); });
        });
        boton("Volver", this::plusEtiquetasElegir);
    }

    private void plusPrepararTono() {
        nuevaPantalla("Preparar tono de llamada", this::plusInicio);
        texto("Elige un audio y se guardará en la carpeta de tonos, marcada como tono. Después podrás abrir la configuración de sonidos del teléfono y seleccionarlo. La disponibilidad de esa sección depende del fabricante.");
        boton("Elegir audio para el tono", () -> elegirArchivo(PEDIDO_TONO_AUDIO, "audio/*", false, uris -> {
            Uri uri = uris.get(0); String name = nombreDe(uri);
            File pcm = cache("plus_tono.pcm"), out = cache("plus_tono.m4a");
            trabajar("Preparando tono de llamada", "Convirtiendo el audio a M4A para guardarlo como tono.",
                    (p, c) -> {
                        try {
                            Audio.decodificar(this, uri, pcm, escalar(p, 0, 65), c);
                            Audio.pcmAM4a(pcm, out, escalar(p, 65, 95), c);
                            Audio.guardar(this, out, nombreArchivo(name, "Tono") + ".m4a", "audio/mp4", false, true);
                        } finally { pcm.delete(); out.delete(); }
                    },
                    () -> {
                        nuevaPantalla("Tono preparado", this::plusInicio);
                        texto("Se guardó en Ringtones/Estudio Pro Company. El teléfono conserva sus propios ajustes de sonido; selecciona el archivo desde la configuración del sistema si aparece disponible.");
                        boton("Abrir configuración de sonidos", () -> {
                            try { startActivity(new Intent(android.provider.Settings.ACTION_SOUND_SETTINGS)); }
                            catch (Exception e) { aviso("No pude abrir la configuración de sonidos del teléfono."); }
                        });
                        boton("Volver", this::plusInicio);
                    }, () -> { pcm.delete(); out.delete(); plusInicio(); });
        }));
        boton("Volver", this::plusInicio);
    }


    private File apUltimoProyecto(){File[] dirs=apBase().listFiles(File::isDirectory);File latest=null;long stamp=-1;if(dirs!=null)for(File d:dirs){File meta=apMetaFile(d);if(!meta.isFile())continue;try{JSONObject j=apLeerMeta(d);long t=j.optLong("actualizado",d.lastModified());if(t>stamp){stamp=t;latest=d;}}catch(Exception ignored){}}return latest;}
    private void apPreguntarRecuperacion(){
        if(isFinishing()||isDestroyed()||pantallaId!=1)return;
        File last=apUltimoProyecto();if(last==null)return;
        try{JSONObject j=apLeerMeta(last);String name=j.optString("nombre","Audio editado");long updated=j.optLong("actualizado",last.lastModified());if(System.currentTimeMillis()-updated>30L*24*60*60*1000)return;
            new AlertDialog.Builder(this).setTitle("Continuar el último proyecto de audio")
                    .setMessage("Encontré «"+name+"», guardado "+DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT,new Locale("es")).format(new Date(updated))+". ¿Quieres continuar?")
                    .setNegativeButton("Ahora no",(d,w)->{})
                    .setPositiveButton("Continuar",(d,w)->apAbrirProyectoDirecto(last,j)).show();
        }catch(Exception ignored){}
    }
    private void apAbrirProyectoDirecto(File folder,JSONObject j){
        try{apCarpeta=folder;apNombre=j.optString("nombre","Audio editado");apOriginal=j.optString("original","Audio");apMaxVersion=entre(j.optInt("maxVersion",0),0,AP_MAX_VERSIONES);apVersion=entre(j.optInt("version",apMaxVersion),0,apMaxVersion);apMarcas=j.optJSONArray("marcas");if(apMarcas==null)apMarcas=new JSONArray();if(!apPcm(apVersion).isFile())apVersion=apMaxVersion;if(!apPcm(apVersion).isFile())throw new IOException("No encontré el audio guardado.");apEditor();}
        catch(Exception e){mostrarError("No pude recuperar el proyecto de audio. "+textoError(e),this::apListaProyectos);}
    }

    private long apEspacioTotal(){return bytesRecursivos(apBase());}
    private long bytesRecursivos(File f){if(f==null||!f.exists())return 0;if(f.isFile())return f.length();long n=0;File[] c=f.listFiles();if(c!=null)for(File x:c)n+=bytesRecursivos(x);return n;}
    private void apRecuperarUltimo() {
        File latest=apUltimoProyecto();
        if(latest==null){aviso("No encontré un proyecto de audio que se pueda recuperar.");return;}
        try{apOpcionesProyecto(latest);}catch(Exception e){mostrarError("No pude leer el proyecto de audio.",this::apListaProyectos);}
    }

    private void apExportarRespaldo(File carpeta) {
        final File zip=new File(cache("respaldo_audio_"+System.currentTimeMillis()+".zip").getAbsolutePath());
        trabajar("Preparando respaldo","Empaquetando el proyecto y sus versiones para guardarlos fuera de la app.",
                (p,c)->{try(java.util.zip.ZipOutputStream out=new java.util.zip.ZipOutputStream(new java.io.BufferedOutputStream(new java.io.FileOutputStream(zip)))){
                    JSONObject meta=apLeerMeta(carpeta);writeZipText(out,"proyecto.json",meta.toString(2));int max=meta.optInt("maxVersion",0);long size=0;
                    for(int i=0;i<=max;i++){if(c.si())throw new Audio.Cancelacion();File src=new File(carpeta,"audio_"+i+".pcm");if(!src.isFile())continue;size+=src.length();if(size>1024L*1024*1024)throw new Exception("El respaldo supera 1 GB; borra versiones o proyectos para reducirlo.");out.putNextEntry(new java.util.zip.ZipEntry("audio_"+i+".pcm"));try(java.io.FileInputStream in=new java.io.FileInputStream(src)){byte[] b=new byte[1<<16];int n;while((n=in.read(b))!=-1){if(c.si())throw new Audio.Cancelacion();out.write(b,0,n);}}out.closeEntry();p.porcentaje((i+1)*90/(max+1));}
                }},
                ()->{apBackupTemporal=zip;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/zip");i.putExtra(Intent.EXTRA_TITLE,apNombreArchivoBackup(carpeta));try{startActivityForResult(i,PEDIDO_BACKUP_EXPORTAR);}catch(Exception e){zip.delete();aviso("No encontré dónde guardar el respaldo.");}},
                ()->zip.delete());
    }
    private String apNombreArchivoBackup(File carpeta){try{return nombreArchivo(apLeerMeta(carpeta).optString("nombre","Proyecto de audio"),"Proyecto de audio")+".estudiopro.zip";}catch(Exception e){return "Proyecto de audio.estudiopro.zip";}}
    private static void writeZipText(java.util.zip.ZipOutputStream z,String name,String text)throws Exception{z.putNextEntry(new java.util.zip.ZipEntry(name));z.write(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));z.closeEntry();}
    private void apImportarRespaldo(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/zip");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);try{startActivityForResult(i,PEDIDO_BACKUP_IMPORTAR);}catch(Exception e){aviso("No encontré un selector para abrir respaldos.");}}
    private void apRestaurarRespaldo(Uri origen){
        File base=apBase();File target=new File(base,"restaurado_"+System.currentTimeMillis());
        trabajar("Restaurando proyecto","Validando el archivo y recuperando el audio y su historial.",
                (p,c)->{if(!target.mkdirs())throw new IOException("No pude crear la carpeta del proyecto restaurado.");int total=0;boolean meta=false;
                    try(java.io.InputStream stream=getContentResolver().openInputStream(origen)){if(stream==null)throw new IOException("No pude leer el respaldo.");try(java.util.zip.ZipInputStream zip=new java.util.zip.ZipInputStream(new java.io.BufferedInputStream(stream))){java.util.zip.ZipEntry e;byte[] b=new byte[1<<16];while((e=zip.getNextEntry())!=null){if(e.isDirectory())continue;String name=e.getName();if(!name.equals("proyecto.json")&&!name.matches("audio_[0-5]\\.pcm"))throw new IOException("El respaldo tiene un archivo inesperado.");File dest=new File(target,name);try(java.io.FileOutputStream out=new java.io.FileOutputStream(dest)){int n;while((n=zip.read(b))!=-1){if(c.si())throw new Audio.Cancelacion();total+=n;if(total>1024L*1024*1024)throw new IOException("El respaldo supera 1 GB.");out.write(b,0,n);}}if(name.equals("proyecto.json"))meta=true;zip.closeEntry();}}
                    }
                    if(!meta)throw new IOException("El archivo no contiene los datos del proyecto.");JSONObject j=apLeerMeta(target);int max=entre(j.optInt("maxVersion",0),0,5);if(!new File(target,"audio_"+max+".pcm").isFile())throw new IOException("Falta el audio principal del proyecto.");if(j.optInt("version",max)<0||j.optInt("version",max)>max)throw new IOException("El historial del proyecto está dañado.");p.porcentaje(100);
                },
                ()->{aviso("Proyecto restaurado. Puedes abrirlo desde Proyectos de audio.");apListaProyectos();},
                ()->{apBorrar(target);apListaProyectos();});
    }
    private void limpiarTemporalesConfirmar(){
        new AlertDialog.Builder(this).setTitle("Limpiar archivos temporales")
                .setMessage("Borraré los archivos temporales de caché de la app. No borraré proyectos guardados ni audios exportados.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Limpiar",(d,w)->{
                    File[] files=getCacheDir().listFiles();int removed=0;if(files!=null)for(File f:files){if(f.isFile()&&f.delete())removed++;}
                    aviso("Eliminé "+removed+" archivos temporales. Los proyectos guardados siguen intactos.");apInicio();
                }).show();
    }


    // ---------- Herramientas de procesamiento y proyectos de audio ----------

    private void apRespaldarEnCarpeta(File projectFolder, String projectName,
            Audio.Progreso progress, Audio.Cancelado cancel) throws Exception {
        Uri destination = CarpetasProyectos.leer(this, "folder_projects_audio");
        if (destination == null) return;
        JSONObject metadata = apLeerMeta(projectFolder);
        int max = entre(metadata.optInt("maxVersion", 0), 0, AP_MAX_VERSIONES);
        File zip = cache("respaldo_audio_personalizado.zip");
        long total = 0;
        for (int i = 0; i <= max; i++) {
            File f = new File(projectFolder, "audio_" + i + ".pcm");
            if (f.isFile()) total += f.length();
        }
        if (total > 1024L * 1024 * 1024) throw new IOException("El respaldo supera el límite de 1 GB.");
        try (java.util.zip.ZipOutputStream out = new java.util.zip.ZipOutputStream(
                    new java.io.BufferedOutputStream(new java.io.FileOutputStream(zip)))) {
            java.io.File[] files = new java.io.File[max + 2];
            files[0] = apMetaFile(projectFolder);
            for (int i = 0; i <= max; i++) files[i + 1] = new File(projectFolder, "audio_" + i + ".pcm");
            long copied = 0;
            byte[] b = new byte[65536];
            for (File f : files) {
                if (f == null || !f.isFile()) continue;
                if (cancel != null && cancel.si()) throw new Audio.Cancelacion();
                out.putNextEntry(new java.util.zip.ZipEntry(f.getName()));
                try (java.io.InputStream in = new java.io.BufferedInputStream(new java.io.FileInputStream(f))) {
                    int n;
                    while ((n = in.read(b)) != -1) {
                        if (cancel != null && cancel.si()) throw new Audio.Cancelacion();
                        out.write(b, 0, n); copied += n;
                        if (progress != null && total > 0) progress.porcentaje((int)Math.min(90, copied * 90 / total));
                    }
                }
                out.closeEntry();
            }
        }
        try (java.io.InputStream in = new java.io.BufferedInputStream(new java.io.FileInputStream(zip))) {
            CarpetasProyectos.escribir(this, destination,
                    nombreArchivo(projectName, "Proyecto de audio") + ".estudiopro-audio.zip",
                    "application/zip", in);
        } finally { zip.delete(); }
        if (progress != null) progress.porcentaje(100);
    }

    private File apBase() {
        File d = new File(getFilesDir(), "proyectos_audio");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private File apPcm(int version) { return new File(apCarpeta, "audio_" + version + ".pcm"); }
    private File apMetaFile(File carpeta) { return new File(carpeta, "proyecto.json"); }

    private JSONObject apLeerMeta(File carpeta) throws Exception {
        try (java.io.FileInputStream in = new java.io.FileInputStream(apMetaFile(carpeta));
             java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            byte[] b = new byte[8192]; int n;
            while ((n = in.read(b)) != -1) out.write(b, 0, n);
            return new JSONObject(new String(out.toByteArray(), java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    private void apEscribirMeta(File carpeta, String nombre, String original, int version, int max) throws Exception {
        JSONObject j = new JSONObject();
        j.put("nombre", nombre); j.put("original", original); j.put("version", version);
        j.put("maxVersion", max); j.put("actualizado", System.currentTimeMillis());
        j.put("marcas", apMarcas == null ? new JSONArray() : apMarcas);
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(apMetaFile(carpeta), false)) {
            out.write(j.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            out.getFD().sync();
        }
    }

    private static void apCopiar(File origen, File destino) throws Exception {
        File parent = destino.getParentFile(); if (parent != null && !parent.exists() && !parent.mkdirs())
            throw new IOException("No pude preparar la carpeta del proyecto.");
        try (java.io.FileInputStream in = new java.io.FileInputStream(origen);
             java.io.FileOutputStream out = new java.io.FileOutputStream(destino, false)) {
            byte[] b = new byte[64 * 1024]; int n;
            while ((n = in.read(b)) != -1) out.write(b, 0, n);
            out.getFD().sync();
        }
    }

    // Mantener este código único: PEDIDO_VIDEO_BACKUP_IMPORTAR usa 64.
    private static final int PEDIDO_DEMUCS_AUDIO=75;
    private void demucsInicio(){
        nuevaPantalla("Separar voz e instrumental",this::volverAlMenuFunciones);
        texto("Demucs separa un audio en voz, batería, bajo y otros instrumentos; la app guarda la voz y el instrumental combinado. El procesamiento ocurre en el teléfono: la canción elegida no se envía a un servidor.");
        texto("El modelo se descarga solo cuando tú lo pidas desde Hugging Face (aprox. 80,2 MiB), se valida con SHA-256 y queda en el almacenamiento interno privado de la app, no en Música ni en Descargas. Requiere Internet para la primera descarga; después funciona sin conexión. Puedes borrarlo desde aquí.");
        texto("El modelo int8 reduce el tamaño, pero puede tener algo menos de calidad. Antes de cada separación, la app revisa RAM disponible, RAM total y núcleos del procesador: en equipos potentes usa más hilos y procesa varios bloques para intentar terminar antes; si detecta pocos recursos, empieza en modo conservador. No exige 2 GB libres para empezar. Esto cambia ONNX Runtime, no los pesos del modelo. El límite de duración es 3 minutos; el proceso usa CPU y batería y puede dejar artefactos.");
        texto("Aviso de licencia: los términos publicados para los pesos son contradictorios (MIT y CC BY-NC 4.0). Hasta que el titular aclare los derechos, usa esta función solo para evaluación personal no comercial. El modelo se descarga aparte y no se incluye en la APK; no redistribuyas los pesos ni asumas permiso para uso comercial.");
        if(ModeloDemucs.instalado(this)){
            texto("Estado del modelo: descargado en almacenamiento privado ("+ModeloDemucs.tamanoTexto()+").");
            boton("Elegir una canción y separar",()->elegirArchivo(PEDIDO_DEMUCS_AUDIO,"audio/*",false,uris->{Uri u=uris.get(0);String name=nombreDe(u);File pcm=cache("demucs_input.pcm");prepararAudio(u,name,pcm,frames->{if(frames>180L*Audio.HZ){pcm.delete();aviso("El límite actual es de 3 minutos.");demucsInicio();return;}demucsSeparar(pcm,name);},()->{pcm.delete();demucsInicio();});}));
            boton("Borrar modelo descargado",()->new AlertDialog.Builder(this).setTitle("Borrar modelo Demucs").setMessage("Se eliminarán aproximadamente 80,2 MiB del almacenamiento privado. Para volver a separar canciones habrá que descargarlo otra vez.").setNegativeButton("Cancelar",null).setPositiveButton("Borrar",(d,w)->{ModeloDemucs.borrar(this);aviso("Modelo eliminado del almacenamiento privado.");demucsInicio();}).show());
        }else{
            texto("Estado del modelo: aún no descargado. La app no lo descarga en segundo plano ni sin tu acción.");
            boton("Descargar modelo desde Hugging Face",()->trabajar("Descargando modelo Demucs","Descargando ~80,2 MiB al almacenamiento privado y comprobando su integridad. Usa Wi‑Fi si prefieres evitar datos móviles.",(p,c)->ModeloDemucs.descargar(this,p,c),()->{nuevaPantalla("Modelo listo",this::demucsInicio);texto("Modelo descargado y verificado. Ya puedes separar canciones sin conexión.");boton("Elegir canción",()->demucsInicio());boton("Volver",this::demucsInicio);},()->demucsInicio()));
        }
        boton("Volver",this::volverAlMenuFunciones);
    }
    private void demucsSeparar(File input,String original){demucsSeparar(input,original,false);}
    private void demucsSeparar(File input,String original,boolean forzarConservador){
        File model=ModeloDemucs.model(this);if(!ModeloDemucs.instalado(this)){aviso("No encontré el modelo completo. Descárgalo otra vez.");input.delete();demucsInicio();return;}String base=sinExtension(original);final Uri[] saved={null,null};
        File rawV=cache("demucs_vocals.pcm"),rawI=cache("demucs_instrumental.pcm"),wavV=cache("demucs_vocals.wav"),wavI=cache("demucs_instrumental.wav");
        SeparacionDemucs.Perfil perfilInicial=forzarConservador?new SeparacionDemucs.Perfil(1,1,"reintento conservador: 1 hilo y 1 bloque"):SeparacionDemucs.perfil(this);
        trabajar("Separando voz e instrumental","Procesamiento local con el modelo descargado. Perfil: "+perfilInicial.nombre+". Si falla, podrás ver el detalle e intentar otra vez con el perfil conservador.",(p,c)->{
            try{String hash=ModeloDemucs.sha256(model,c);if(!ModeloDemucs.SHA256.equals(hash))throw new IOException("El modelo no superó la verificación SHA-256. Bórralo y descárgalo otra vez.");SeparacionDemucs.Salidas outputs=SeparacionDemucs.separar(this,input,model,escalar(p,0,85),c,forzarConservador);Audio.pcmAWav(outputs.voz,wavV,escalar(p,85,92),c);Audio.pcmAWav(outputs.instrumental,wavI,escalar(p,92,99),c);saved[0]=Audio.guardar(this,wavV,nombreArchivo(base,"Audio")+" - voz Demucs.wav","audio/x-wav",false);saved[1]=Audio.guardar(this,wavI,nombreArchivo(base,"Audio")+" - instrumental Demucs.wav","audio/x-wav",false);
            }finally{rawV.delete();rawI.delete();wavV.delete();wavI.delete();}
        },()->{input.delete();nuevaPantalla("Separación terminada",this::demucsInicio);texto("Se guardaron dos pistas WAV: voz aislada e instrumental combinado, en Música/Estudio Pro Company. Escucha ambas: la IA puede dejar residuos o artefactos según la canción.");boton("Reproducir la voz aquí",()->reproducirArchivoEnApp(saved[0],"audio/x-wav",this::demucsInicio));boton("Reproducir el instrumental aquí",()->reproducirArchivoEnApp(saved[1],"audio/x-wav",this::demucsInicio));boton("Compartir voz",()->compartir(saved[0],"audio/x-wav"));boton("Compartir instrumental",()->compartir(saved[1],"audio/x-wav"));boton("Volver a Separación Demucs",this::demucsInicio);},()->{input.delete();rawV.delete();rawI.delete();wavV.delete();wavI.delete();demucsInicio();},error->demucsMostrarError(error,input,original,forzarConservador));
    }
    private void demucsMostrarError(String error,File input,String original,boolean yaConservador){
        vibrar(3);nuevaPantalla("No se pudo completar",()->{input.delete();demucsInicio();});
        texto("Detalle del error: " + (error==null||error.trim().isEmpty()?"Android no proporcionó un mensaje adicional.":error));
        ActivityManager am=(ActivityManager)getSystemService(ACTIVITY_SERVICE);ActivityManager.MemoryInfo mi=new ActivityManager.MemoryInfo();if(am!=null)am.getMemoryInfo(mi);
        long total=mi.totalMem/(1024L*1024),libre=mi.availMem/(1024L*1024);long appMax=Runtime.getRuntime().maxMemory()/(1024L*1024);int cores=Math.max(1,Runtime.getRuntime().availableProcessors());
        texto("Datos para revisar: RAM total que Android reporta: "+total+" MB; memoria disponible ahora: "+libre+" MB; límite de memoria de esta app: "+appMax+" MB; núcleos accesibles: "+cores+". Archivo preparado: "+(input.exists()?input.length()/(1024*1024)+" MB de PCM":"no disponible")+".");
        texto("Puedes probar otra vez con 1 hilo y 1 bloque. Ese perfil tarda más, pero reduce la memoria usada al mismo tiempo. El PCM original queda guardado temporalmente en el espacio privado de la app hasta que elijas Bueno o Volver; si vuelve a fallar, se actualizará el detalle para ayudar a identificar la causa.");
        boton("Bueno",()->{input.delete();demucsInicio();});
        boton("Volver",()->{input.delete();volverAlMenuFunciones();});
        boton(yaConservador?"Reintentar con 1 hilo y 1 bloque":"Intentar con perfil conservador (más lento)",()->demucsSeparar(input,original,true));
        guia("No se pudo separar el audio. "+error);
    }

    private void bibliotecaResultados(){
        nuevaPantalla("Biblioteca de resultados",this::volverAlMenuFunciones);
        texto("Archivos que Estudio Pro Company guardó en Música, Películas o Documentos/Estudio Pro Company. Los que creó otra app no aparecen aquí.");
        final ArrayList<Uri> uris=new ArrayList<>();final ArrayList<String> names=new ArrayList<>();final ArrayList<String> mimes=new ArrayList<>();
        try{android.net.Uri base=MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);String[] cols={"_id",MediaStore.MediaColumns.DISPLAY_NAME,MediaStore.MediaColumns.MIME_TYPE,MediaStore.MediaColumns.RELATIVE_PATH};String sel=MediaStore.MediaColumns.RELATIVE_PATH+" LIKE ? OR "+MediaStore.MediaColumns.RELATIVE_PATH+" LIKE ? OR "+MediaStore.MediaColumns.RELATIVE_PATH+" LIKE ?";String[] args={"Music/Estudio Pro Company/%","Movies/Estudio Pro Company/%","Documents/Estudio Pro Company/%"};try(Cursor c=getContentResolver().query(base,cols,sel,args,MediaStore.MediaColumns.DATE_ADDED+" DESC")){if(c!=null)while(c.moveToNext()){String path=c.getString(3);String mime=c.getString(2);if(path==null||mime==null)continue;if(!mime.startsWith("audio/")&&!mime.startsWith("video/")&&!mime.startsWith("text/"))continue;long id=c.getLong(0);uris.add(android.content.ContentUris.withAppendedId(base,id));names.add(c.getString(1));mimes.add(mime);}}}catch(Exception e){texto("No pude consultar los archivos: "+textoError(e));}
        if(names.isEmpty())texto("Todavía no hay resultados guardados.");
        for(int i=0;i<uris.size();i++){final Uri u=uris.get(i);final String old=names.get(i),mime=mimes.get(i);boton(old+" — "+mime,()->bibliotecaOpciones(u,old,mime));}
        boton("Actualizar lista",this::bibliotecaResultados);boton("Volver",this::volverAlMenuFunciones);
    }
    private void bibliotecaOpciones(Uri uri,String name,String mime){
        nuevaPantalla("Resultado guardado",this::bibliotecaResultados);texto(name+". Tipo: "+mime+".");
        if(mime.startsWith("audio/")){boton("Reproducir aquí",()->reproducirArchivoEnApp(uri,mime));boton("Compartir audio",()->compartir(uri,mime));}else boton("Abrir video o archivo",()->abrirArchivo(uri,mime));
        boton("Cambiar nombre",()->{EditText e=campoNombre("Nombre nuevo, con extensión",name);boton("Guardar nombre",()->{String n=e.getText().toString().trim();if(n.isEmpty()){aviso("Escribe un nombre.");return;}try{android.content.ContentValues v=new android.content.ContentValues();v.put(MediaStore.MediaColumns.DISPLAY_NAME,n);getContentResolver().update(uri,v,null,null);aviso("Nombre actualizado.");bibliotecaResultados();}catch(Exception ex){aviso("No pude cambiar el nombre: "+textoError(ex));}});});
        boton("Eliminar resultado",()->new AlertDialog.Builder(this).setTitle("Eliminar archivo").setMessage("Se borrará "+name+" del teléfono. Esta acción no se puede deshacer.").setNegativeButton("Cancelar",null).setPositiveButton("Eliminar",(d,w)->{try{getContentResolver().delete(uri,null,null);bibliotecaResultados();}catch(Exception e){aviso("No pude borrar el archivo: "+textoError(e));}}).show());boton("Volver",this::bibliotecaResultados);
    }

    private static final class RangoAudio {long inicio,fin;RangoAudio(long a,long b){inicio=a;fin=b;}}
    private final ArrayList<RangoAudio> fragmentos=new ArrayList<>();private File fragmentosPcm;private Uri fragmentosUri;private String fragmentosNombre="Audio";private long fragmentosMarcos;private int fragmentosFormato=0;
    private void fragmentosInicio(){nuevaPantalla("Editor por fragmentos",this::volverAlMenuFunciones);texto("Elige un audio, marca varios tramos por tiempo, reordénalos y escucha cómo quedan unidos antes de exportar.");if(fragmentosPcm!=null&&fragmentosPcm.isFile())boton("Continuar con el audio cargado",this::fragmentosEditor);boton("Elegir un audio",()->elegirArchivo(60,"audio/*",false,uris->{Uri u=uris.get(0);String n=nombreDe(u);File pcm=cache("fragment_editor.pcm");prepararAudio(u,n,pcm,frames->{fragmentos.clear();fragmentosPcm=pcm;fragmentosNombre=sinExtension(n);fragmentosMarcos=frames;fragmentosEditor();},this::fragmentosInicio);}));boton("Volver",this::volverAlMenuFunciones);}
    private void fragmentosEditor(){
        nuevaPantalla("Seleccionar fragmentos",this::fragmentosInicio);if(fragmentosPcm==null||!fragmentosPcm.isFile()){texto("El audio no está cargado.");boton("Elegir audio",this::fragmentosInicio);return;}texto("Audio: "+fragmentosNombre+". Duración: "+duracion(fragmentosMarcos)+". Puedes agregar hasta 40 fragmentos.");
        final EditText desde=campoNombre("Inicio del tramo, minutos:segundos", "0:00"),hasta=campoNombre("Final del tramo, minutos:segundos",String.format(Locale.ROOT,"%d:%02d",fragmentosMarcos/Audio.HZ/60,(fragmentosMarcos/Audio.HZ)%60));
        boton("Agregar este fragmento",()->{double a=leerTiempo(desde.getText().toString()),b=leerTiempo(hasta.getText().toString());if(a<0||b<=a||b*Audio.HZ>fragmentosMarcos){aviso("El inicio y el final deben estar dentro del audio y el final debe ser posterior.");return;}if(fragmentos.size()>=40){aviso("El límite es 40 fragmentos.");return;}fragmentos.add(new RangoAudio(Math.round(a*Audio.HZ),Math.round(b*Audio.HZ)));fragmentosEditor();});
        texto("Fragmentos agregados: "+fragmentos.size()+". El orden de la lista será el orden del audio final.");for(int i=0;i<fragmentos.size();i++){final int idx=i;RangoAudio r=fragmentos.get(i);boton("Fragmento "+(i+1)+", desde "+duracion(r.inicio)+" hasta "+duracion(r.fin),()->fragmentosOpciones(idx));}
        if(!fragmentos.isEmpty()){ciclo("Formato de exportación",new String[]{"M4A","WAV","MP3"},()->fragmentosFormato,v->fragmentosFormato=v);boton("Escuchar una vista previa de los fragmentos unidos",()->fragmentosPrevisualizar());boton("Exportar audio unido",()->fragmentosExportar());}
        boton("Limpiar fragmentos",()->{fragmentos.clear();fragmentosEditor();});boton("Elegir otro audio",this::fragmentosInicio);boton("Volver",this::fragmentosInicio);
    }
    private void fragmentosOpciones(int idx){if(idx<0||idx>=fragmentos.size())return;String[] ops={"Escuchar desde este fragmento","Mover antes","Mover después","Quitar"};new AlertDialog.Builder(this).setTitle("Fragmento "+(idx+1)).setItems(ops,(d,w)->{if(w==0){RangoAudio r=fragmentos.get(idx);File one=cache("fragment_preview.pcm");trabajar("Preparando fragmento","",(p,c)->AudioFragmentos.ensamblar(fragmentosPcm,Collections.singletonList(new long[]{r.inicio,r.fin}),one,p,c),()->{nuevaPantalla("Vista previa del fragmento",this::fragmentosEditor);TextView st=texto("");boton("Escuchar fragmento",()->escucharPcm(one,0,30,st,"Reproduciendo.","Terminó."));boton("Volver",()->{one.delete();fragmentosEditor();});},()->{one.delete();fragmentosEditor();});}else{if(w==1&&idx>0)Collections.swap(fragmentos,idx,idx-1);else if(w==2&&idx<fragmentos.size()-1)Collections.swap(fragmentos,idx,idx+1);else if(w==3)fragmentos.remove(idx);fragmentosEditor();}}).setNegativeButton("Cancelar",null).show();}
    private void fragmentosPrevisualizar(){final File pcm=cache("fragment_preview_all.pcm"),wav=cache("fragment_preview_all.wav");final List<long[]> rs=new ArrayList<>();for(RangoAudio r:fragmentos)rs.add(new long[]{r.inicio,r.fin});trabajar("Preparando vista previa","Uniendo los fragmentos para escuchar el orden final.",(p,c)->{AudioFragmentos.ensamblar(fragmentosPcm,rs,pcm,escalar(p,0,75),c);Audio.pcmAWav(pcm,wav,escalar(p,75,99),c);},()->{pcm.delete();reproducirArchivoEnApp(Uri.fromFile(wav),"audio/x-wav",()->{wav.delete();fragmentosEditor();});},()->{pcm.delete();wav.delete();fragmentosEditor();});}
    private void fragmentosExportar(){final int formato=fragmentosFormato;final boolean wav=formato==1,mp3=formato==2;final String ext=mp3?".mp3":(wav?".wav":".m4a"),mime=mp3?"audio/mpeg":(wav?"audio/x-wav":"audio/mp4");final File pcm=cache("fragments_export.pcm"),enc=cache("fragments_export"+ext);final List<long[]> rs=new ArrayList<>();for(RangoAudio r:fragmentos)rs.add(new long[]{r.inicio,r.fin});trabajar("Exportando fragmentos","Uniendo y guardando los tramos seleccionados.",(p,c)->{try{AudioFragmentos.ensamblar(fragmentosPcm,rs,pcm,escalar(p,0,65),c);if(mp3)CodificadorMp3.codificar(pcm,enc,192,escalar(p,65,99),c);else if(wav)Audio.pcmAWav(pcm,enc,escalar(p,65,99),c);else Audio.pcmAM4a(pcm,enc,escalar(p,65,99),c);fragmentosUri=Audio.guardar(this,enc,fragmentosNombre+" - fragmentos"+ext,mime,false);}finally{pcm.delete();enc.delete();}},()->{nuevaPantalla("Fragmentos exportados",this::fragmentosEditor);texto("Se guardó el audio unido en Música/Estudio Pro Company.");boton("Reproducir aquí",()->reproducirArchivoEnApp(fragmentosUri,mime,this::fragmentosEditor));boton("Compartir",()->compartir(fragmentosUri,mime));boton("Volver",this::fragmentosEditor);},()->{pcm.delete();enc.delete();fragmentosEditor();});}

    private void apInicio() {
        nuevaPantalla("Herramientas de audio", this::volverAlMenuFunciones);
        texto("Aplica fundidos, normaliza el volumen y exporta audios a WAV, M4A o MP3. Puedes escuchar desde un momento, agregar marcadores, deshacer y rehacer cambios, recuperar proyectos y guardar respaldos.");
        texto("El audio de trabajo se guarda dentro de la aplicación. El formato PCM de trabajo puede ocupar bastante espacio; elimina proyectos que ya no necesites.");
        boton("Elegir audio para editar o convertir", this::apElegirAudio);
        boton("Abrir un proyecto de audio guardado", this::apListaProyectos);
        boton("Recuperar el último proyecto de audio", this::apRecuperarUltimo);
        boton("Importar respaldo de proyecto", this::apImportarRespaldo);
        boton("Limpiar archivos temporales", this::limpiarTemporalesConfirmar);
        boton("Volver", this::volverAlMenuFunciones);
    }

    private void apElegirAudio() {
        elegirArchivo(PEDIDO_PROCESAR_AUDIO, "audio/*", false, uris -> {
            Uri uri = uris.get(0);
            String original = nombreDe(uri);
            String nombreBase = original;
            int punto = nombreBase.lastIndexOf('.'); if (punto > 0) nombreBase = nombreBase.substring(0, punto);
            final String base = nombreBase;
            String id = "audio_" + System.currentTimeMillis();
            File folder = new File(apBase(), id);
            if (!folder.mkdirs()) { mostrarError("No pude crear el proyecto de audio.", this::apInicio); return; }
            File decoded = cache("ap_importado.pcm");
            trabajar("Importando audio", "Estoy preparando " + original + " para editarlo. El archivo PCM puede ocupar bastante espacio.",
                    (p, c) -> {
                        decoded.delete();
                        Audio.decodificar(this, uri, decoded, p, c);
                        apCopiar(decoded, new File(folder, "audio_0.pcm"));
                        apEscribirMeta(folder, base, original, 0, 0);
                        apRespaldarEnCarpeta(folder, base, p, c);
                        decoded.delete();
                    },
                    () -> {
                        apCarpeta = folder; apNombre = base; apOriginal = original;
                        apVersion = 0; apMaxVersion = 0; apMarcas = new JSONArray(); apFundidoEntrada = 0; apFundidoSalida = 0;
                        apPuertaPct = 0; apNormalizar = false; apLimitador = false; apSilencioInicioSeg = 0; apSilencioFinalSeg = 0; apFormato = 0;
                        apEditor();
                    },
                    () -> { decoded.delete(); apInicio(); });
        });
    }

    private void apListaProyectos() {
        nuevaPantalla("Proyectos de audio", this::apInicio);
        File[] folders = apBase().listFiles(File::isDirectory);
        texto("Espacio total de los proyectos de audio: " + android.text.format.Formatter.formatShortFileSize(this, apEspacioTotal()) + ".");
        List<File> lista = new ArrayList<>();
        if (folders != null) for (File f : folders) if (apMetaFile(f).isFile()) lista.add(f);
        lista.sort((a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        boton("Importar respaldo de proyecto", this::apImportarRespaldo);
        if (lista.isEmpty()) texto("Todavía no hay proyectos de audio guardados.");
        else {
            texto("Toca un proyecto para abrirlo o eliminarlo.");
            for (File f : lista) {
                final File folder = f;
                try {
                    JSONObject j = apLeerMeta(f);
                    String name = j.optString("nombre", "Audio editado");
                    boton(name + ". Proyecto de audio", () -> apOpcionesProyecto(folder));
                } catch (Exception e) {
                    boton("Proyecto dañado: " + f.getName(), () -> apOpcionesProyecto(folder));
                }
            }
        }
        boton("Importar un audio nuevo", this::apElegirAudio);
        boton("Volver", this::apInicio);
    }

    private void apOpcionesProyecto(File folder) {
        final JSONObject j;
        try { j = apLeerMeta(folder); }
        catch (Exception e) { mostrarError("No pude leer el proyecto.", this::apListaProyectos); return; }
        nuevaPantalla("Proyecto de audio", this::apListaProyectos);
        texto("Nombre: " + j.optString("nombre", "Audio editado") + ". Archivo original: " + j.optString("original", "desconocido") + ".");
        int max = j.optInt("maxVersion", 0);
        long bytes = 0;
        for (int i = 0; i <= max; i++) { File f = new File(folder, "audio_" + i + ".pcm"); if (f.isFile()) bytes += f.length(); }
        texto("Espacio ocupado por el historial: " + android.text.format.Formatter.formatShortFileSize(this, bytes) + ".");
        boton("Abrir este proyecto", () -> {
            try {
                apCarpeta = folder; apNombre = j.optString("nombre", "Audio editado");
                apOriginal = j.optString("original", "Audio");
                apMaxVersion = j.optInt("maxVersion", 0); apVersion = entre(j.optInt("version", apMaxVersion), 0, apMaxVersion);
                apMarcas = j.optJSONArray("marcas"); if (apMarcas == null) apMarcas = new JSONArray();
                if (!apPcm(apVersion).isFile()) apVersion = apMaxVersion;
                apEditor();
            } catch (Exception e) { mostrarError("No pude abrir el proyecto.", this::apListaProyectos); }
        });
        boton("Eliminar proyecto y sus versiones", () -> new AlertDialog.Builder(this)
                .setTitle("Eliminar proyecto de audio")
                .setMessage("Se borrarán del almacenamiento privado de la aplicación el audio y sus versiones anteriores. Esta acción no se puede deshacer.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Eliminar", (d, w) -> { apBorrar(folder); apListaProyectos(); })
                .show());
        boton("Crear respaldo de este proyecto", () -> apExportarRespaldo(folder));
        boton("Volver a proyectos", this::apListaProyectos);
    }

    private void apBorrar(File f) {
        File[] children = f.listFiles(); if (children != null) for (File c : children) apBorrar(c);
        f.delete();
    }

    private void apMostrarMarcas() {
        if(apMarcas==null)apMarcas=new JSONArray();
        if(apMarcas.length()==0)texto("Todavía no hay marcadores. Agrega una etiqueta con el momento, por ejemplo: estribillo, cita o idea.");
        for(int i=0;i<apMarcas.length();i++){
            JSONObject m=apMarcas.optJSONObject(i);if(m==null)continue;final int idx=i;
            texto("Marcador "+(i+1)+", "+m.optString("tiempo","0:00")+": "+m.optString("nombre","Sin etiqueta"));
            boton("Eliminar marcador "+(i+1),()->{JSONArray n=new JSONArray();for(int k=0;k<apMarcas.length();k++)if(k!=idx)n.put(apMarcas.opt(k));apMarcas=n;apGuardarMarcas();apEditor();});
        }
        boton("Agregar marcador",()->{
            final EditText time=campoNombre("Momento (minutos:segundos, por ejemplo 1:25)","0:00");
            final EditText label=campoNombre("Etiqueta del marcador","Nota");
            boton("Guardar marcador",()->{double sec=leerTiempo(time.getText().toString());String name=label.getText().toString().trim();long frames=apPcm(apVersion).length()/Audio.BYTES_MARCO;if(sec<0||sec*Audio.HZ>frames){aviso("El momento debe estar dentro de la duración del audio.");return;}if(name.isEmpty()){aviso("Escribe una etiqueta para el marcador.");return;}JSONObject j=new JSONObject();try{j.put("segundos",sec);j.put("tiempo",time.getText().toString());j.put("nombre",name);apMarcas.put(j);apGuardarMarcas();apEditor();}catch(Exception e){aviso("No pude guardar el marcador.");}});
        });
        boton("Crear respaldo de este proyecto",()->apExportarRespaldo(apCarpeta));
    }
    private void apGuardarMarcas(){try{apEscribirMeta(apCarpeta,apNombre,apOriginal,apVersion,apMaxVersion);}catch(Exception e){aviso("No pude guardar los marcadores.");}}

    private void apEditor() {
        nuevaPantalla("Procesar audio", this::apInicio);
        if (apCarpeta == null || !apPcm(apVersion).isFile()) { texto("No encontré el audio de este proyecto."); boton("Volver", this::apListaProyectos); return; }
        long frames = apPcm(apVersion).length() / Audio.BYTES_MARCO;
        texto("Audio: " + apOriginal + ". Duración aproximada: " + duracion(frames) + ". Versión " + (apVersion + 1) + " del historial.");
        EditText momento = campoNombre("Vista previa: iniciar en minutos:segundos", "0:00");
        boton("Retroceder la vista previa 5 segundos", () -> { double sec=Math.max(0,leerTiempo(momento.getText().toString())-5); momento.setText(String.format(Locale.ROOT,"%.1f",sec)); });
        boton("Avanzar la vista previa 5 segundos", () -> { double sec=Math.min(frames/(double)Audio.HZ,Math.max(0,leerTiempo(momento.getText().toString()))+5); momento.setText(String.format(Locale.ROOT,"%.1f",sec)); });
        final TextView estadoVista = texto(""); estadoVista.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        boton("Escuchar desde este momento", () -> { double sec=leerTiempo(momento.getText().toString()); if(sec<0 || sec*Audio.HZ>=frames){aviso("Elige un momento dentro del audio.");return;} escucharPcm(apPcm(apVersion),(long)(sec*Audio.HZ),20,estadoVista,"Reproduciendo una vista previa desde "+momento.getText().toString(),"Terminó la vista previa."); });
        EditText nombre = campoNombre("Nombre del proyecto", apNombre);
        boton("Guardar nombre del proyecto", () -> {
            apNombre = nombre.getText().toString().trim(); if (apNombre.isEmpty()) apNombre = "Audio editado";
            try { apEscribirMeta(apCarpeta, apNombre, apOriginal, apVersion, apMaxVersion); aviso("Proyecto guardado: " + apNombre + "."); }
            catch (Exception e) { aviso("No pude guardar el nombre del proyecto."); }
        });
        encabezado("Fundidos");
        texto("Suaviza el inicio y el final del audio. Elige la duración en segundos.");
        apBarra("Fundido de entrada", apFundidoEntrada, 0, 15, v -> apFundidoEntrada = v);
        apBarra("Fundido de salida", apFundidoSalida, 0, 15, v -> apFundidoSalida = v);
        encabezado("Silencio al inicio y al final");
        texto("Agrega silencio digital real antes y/o después del audio. Es opcional, se mide en segundos y no altera la grabación original.");
        apSilencioInicioCampo = campoNombre("Segundos de silencio al inicio (0 a 300)", String.format(Locale.ROOT, "%.2f", apSilencioInicioSeg));
        apSilencioInicioCampo.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        apSilencioFinalCampo = campoNombre("Segundos de silencio al final (0 a 300)", String.format(Locale.ROOT, "%.2f", apSilencioFinalSeg));
        apSilencioFinalCampo.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        encabezado("Volumen y ruido bajo");
        CheckBox norm = new CheckBox(this); norm.setText("Normalizar volumen (pico máximo -1 dBFS)");
        norm.setTextSize(17); norm.setChecked(apNormalizar); norm.setMinHeight(dp(52));
        norm.setOnCheckedChangeListener((b, checked) -> { apNormalizar = checked; vibrar(0); });
        contenido.addView(norm, new LinearLayout.LayoutParams(-1, -2));
        texto("La puerta de ruido atenúa sonidos muy bajos entre pausas; no distingue perfectamente el ruido de una voz suave.");
        apBarra("Umbral de atenuación de ruido", apPuertaPct, 0, 10, v -> apPuertaPct = v);
        CheckBox limiter=new CheckBox(this);limiter.setText("Aplicar limitador suave de picos (opcional)");limiter.setChecked(apLimitador);limiter.setTextSize(17);limiter.setMinHeight(dp(52));limiter.setOnCheckedChangeListener((b,checked)->apLimitador=checked);contenido.addView(limiter,new LinearLayout.LayoutParams(-1,-2));
        boton("Analizar picos y comparar original con resultado", this::apAnalizarPicos);
        boton("Aplicar ajustes al audio", this::apAplicar);
        encabezado("Marcadores del proyecto");
        apMostrarMarcas();
        encabezado("Historial");
        boton("Deshacer último cambio", () -> apCambiarVersion(apVersion - 1));
        contenido.getChildAt(contenido.getChildCount() - 1).setEnabled(apVersion > 0);
        boton("Rehacer cambio", () -> apCambiarVersion(apVersion + 1));
        contenido.getChildAt(contenido.getChildCount() - 1).setEnabled(apVersion < apMaxVersion);
        encabezado("Convertir o guardar");
        ciclo("Formato de salida", new String[] {"M4A (tamaño menor)", "WAV (sin compresión)", "MP3"}, () -> apFormato, v -> apFormato = v);
        ciclo("Calidad MP3, si eliges ese formato", new String[] {"Ligera, 128 kb/s", "Equilibrada, 192 kb/s", "Alta, 256 kb/s"}, () -> apCalidadMp3, v -> apCalidadMp3 = v);
        boton("Guardar como archivo de audio", this::apExportar);
        boton("Volver a herramientas de audio", this::apInicio);
    }

    private void apBarra(String titulo, int valorInicial, int min, int max, IntConsumer cambio) {
        TextView etiqueta = texto(titulo + ": " + valorInicial + (max <= 15 ? " segundos." : " por ciento."));
        etiqueta.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        SeekBar barra = new SeekBar(this); barra.setMax(max - min); barra.setMin(0); barra.setProgress(entre(valorInicial, min, max) - min);
        barra.setContentDescription(titulo + ", control deslizante"); barra.setMinHeight(dp(48));
        barra.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                int value = p + min; cambio.accept(value);
                String suffix = max <= 15 ? " segundos." : " por ciento.";
                etiqueta.setText(titulo + ": " + value + suffix);
                etiqueta.setContentDescription(titulo + " " + value + suffix);
                if (fromUser && value % 2 == 0) vibrar(0);
            }
            @Override public void onStartTrackingTouch(SeekBar s) { vibrar(0); }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });
        contenido.addView(barra, new LinearLayout.LayoutParams(-1, -2));
    }

    private void apAnalizarPicos(){
        final File original=new File(apCarpeta,"audio_0.pcm"),current=apPcm(apVersion);final AudioAnalisis.Resultado[] r={null,null};
        trabajar("Analizando audio","Contando picos cercanos al máximo y comparando el original con la versión actual.",(p,c)->{r[0]=AudioAnalisis.analizar(original,c);r[1]=AudioAnalisis.analizar(current,c);},()->{nuevaPantalla("Análisis de picos",this::apEditor);texto("Original: "+r[0].reporte());texto("Versión actual: "+r[1].reporte());String wave=apFormaOnda(current,40);TextView graf=texto("Vista de niveles (izquierda a derecha):\\n"+wave);graf.setTypeface(android.graphics.Typeface.MONOSPACE);graf.setContentDescription("Resumen accesible de 40 niveles de pico distribuidos a lo largo de la versión actual, desde el inicio hasta el final: "+wave);texto("Las muestras cercanas al máximo pueden indicar clipping. El limitador suave reduce los picos, pero no reconstruye distorsión que ya estuviera en la grabación original.");boton("Escuchar audio original",()->escucharPcm(original,0,20,graf,"Reproduciendo original.","Terminó."));boton("Escuchar versión actual",()->escucharPcm(current,0,20,graf,"Reproduciendo versión actual.","Terminó."));boton("Volver al editor",this::apEditor);},this::apEditor);
    }
    private String apFormaOnda(File f,int bins){int[] peaks=new int[bins];long frames=f.length()/Audio.BYTES_MARCO;try(Audio.Lector reader=new Audio.Lector(f)){short[] b=new short[4096*2];long at=0;int n;while((n=reader.leer(b,0,4096))>0){for(int i=0;i<n;i++){int idx=(int)Math.min(bins-1,(at+i)*bins/Math.max(1,frames));peaks[idx]=Math.max(peaks[idx],Math.max(Math.abs((int)b[i*2]),Math.abs((int)b[i*2+1])));}at+=n;}}catch(Exception ignored){}String chars=" ▁▂▃▄▅▆▇█";StringBuilder s=new StringBuilder();for(int p:peaks)s.append(chars.charAt(Math.min(8,p*8/32768)));return s.toString();}

    private void apAplicar() {
        try {
            apSilencioInicioSeg = Double.parseDouble(apSilencioInicioCampo.getText().toString().trim().replace(',', '.'));
            apSilencioFinalSeg = Double.parseDouble(apSilencioFinalCampo.getText().toString().trim().replace(',', '.'));
        } catch (Exception e) { aviso("Escribe segundos válidos para el silencio inicial y final."); return; }
        if (!Double.isFinite(apSilencioInicioSeg) || !Double.isFinite(apSilencioFinalSeg)
                || apSilencioInicioSeg < 0 || apSilencioInicioSeg > 300
                || apSilencioFinalSeg < 0 || apSilencioFinalSeg > 300) {
            aviso("Cada silencio debe estar entre 0 y 300 segundos."); return;
        }
        if (apFundidoEntrada == 0 && apFundidoSalida == 0 && !apNormalizar && apPuertaPct == 0 && !apLimitador
                && apSilencioInicioSeg == 0 && apSilencioFinalSeg == 0) {
            aviso("Elige al menos un ajuste antes de aplicarlo."); return;
        }
        File input = apPcm(apVersion); File tmp = cache("ap_procesado.pcm"); File padded = cache("ap_con_silencios.pcm");
        int oldVersion = apVersion, oldMax = apMaxVersion;
        File folder = apCarpeta; String projectName = apNombre, original = apOriginal;
        int fadeIn = apFundidoEntrada, fadeOut = apFundidoSalida, gate = apPuertaPct; boolean normalize = apNormalizar, limiter = apLimitador;
        trabajar("Procesando audio", "Aplicando los fundidos, el volumen y la atenuación seleccionada.",
                (p, c) -> {
                    File limited = cache("ap_limitado.pcm");
                    try {
                    AudioProcesamiento.procesar(input, tmp, fadeIn, fadeOut, normalize, gate, p, c);
                    File finalPcm = tmp;
                    if(limiter){AudioProcesamiento.limitarPicos(tmp,limited,p,c);finalPcm=limited;}
                    if (apSilencioInicioSeg > 0 || apSilencioFinalSeg > 0) {
                        AudioProcesamiento.agregarSilencio(finalPcm, padded,
                                Math.round(apSilencioInicioSeg * Audio.HZ),
                                Math.round(apSilencioFinalSeg * Audio.HZ), p, c);
                        finalPcm = padded;
                    }
                    for (int i = oldVersion + 1; i <= oldMax; i++) new File(folder, "audio_" + i + ".pcm").delete();
                    int v = oldVersion, m = oldMax;
                    if (v >= AP_MAX_VERSIONES) {
                        new File(folder, "audio_0.pcm").delete();
                        for (int i = 1; i <= m; i++) {
                            File from = new File(folder, "audio_" + i + ".pcm");
                            File to = new File(folder, "audio_" + (i - 1) + ".pcm");
                            if (from.isFile() && !from.renameTo(to)) throw new IOException("No pude actualizar el historial.");
                        }
                        v--; m--;
                    }
                    int next = v + 1;
                    apCopiar(finalPcm, new File(folder, "audio_" + next + ".pcm"));
                    apEscribirMeta(folder, projectName, original, next, next);
                    apRespaldarEnCarpeta(folder, projectName, p, c);
                    } finally { tmp.delete(); limited.delete(); padded.delete(); }
                },
                () -> {
                    if (oldVersion >= AP_MAX_VERSIONES) { apVersion = oldVersion - 1; apMaxVersion = oldMax - 1; }
                    apVersion++; apMaxVersion = apVersion; apEditor();
                },
                () -> { tmp.delete(); apEditor(); });
    }

    private void apCambiarVersion(int version) {
        if (version < 0 || version > apMaxVersion || !apPcm(version).isFile()) return;
        apVersion = version;
        try { apEscribirMeta(apCarpeta, apNombre, apOriginal, apVersion, apMaxVersion); }
        catch (Exception ignored) { }
        apEditor();
    }

    private void apExportar() {
        File input = apPcm(apVersion); boolean wav = apFormato == 1, mp3 = apFormato == 2;
        String ext = mp3 ? ".mp3" : (wav ? ".wav" : ".m4a");
        String name = nombreArchivo(apNombre, "Audio editado") + ext;
        String mime = mp3 ? "audio/mpeg" : (wav ? "audio/x-wav" : "audio/mp4");
        File tmp = cache("ap_exportado" + ext); Uri[] result = new Uri[1];
        trabajar("Guardando audio", "Convirtiendo a " + (mp3 ? "MP3" : (wav ? "WAV" : "M4A")) + " y guardando en Música.",
                (p, c) -> {
                    try {
                        if (mp3) CodificadorMp3.codificar(input, tmp, bitrateMp3(apCalidadMp3), p, c);
                        else if (wav) Audio.pcmAWav(input, tmp, p, c); else Audio.pcmAM4a(input, tmp, p, c);
                        result[0] = Audio.guardar(this, tmp, name, mime, false);
                    } finally { tmp.delete(); }
                },
                () -> {
                    nuevaPantalla("Audio guardado", this::apEditor);
                    String saved = Audio.nombreGuardado(this, result[0], name);
                    texto("Se guardó " + saved + " en la carpeta Música de Estudio Pro Company.");
                    boton("Reproducir", () -> abrirArchivo(result[0], mime));
                    boton("Compartir", () -> compartir(result[0], mime));
                    boton("Volver al proyecto", this::apEditor);
                },
                this::apEditor);
    }


    // ---------- Recorte rápido de video ----------
    private void vrecInicio() {
        nuevaPantalla("Extraer un tramo de video", this::volverAlMenuFunciones);
        texto("Guarda solo un segmento de un video. Es rápido y no vuelve a codificar; por eso el inicio puede moverse al fotograma clave anterior y el corte no siempre cae exactamente en la décima de segundo.");
        boton("Elegir video", () -> elegirArchivo(37, "video/*", false, uris -> vrecFormulario(uris.get(0))));
        boton("Volver", this::volverAlMenuFunciones);
    }

    private void vrecFormulario(Uri uri) {
        long durationUs;
        try (MediaMetadataRetriever mmr = new MediaMetadataRetriever()) {
            mmr.setDataSource(this, uri);
            String d=mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            durationUs=Long.parseLong(d)*1000L;
        } catch(Exception e) { mostrarError("No pude leer la duración del video.", this::vrecInicio); return; }
        final long total=durationUs;
        String original=nombreDe(uri); String base=original.contains(".")?original.substring(0,original.lastIndexOf('.')):original;
        nuevaPantalla("Elegir el tramo", this::vrecInicio);
        texto("Duración: " + textoDuracion(total/1_000_000L) + ". Escribe el inicio y el final en segundos. Si hay audio, se conservará.");
        EditText from=campoNombre("Inicio en segundos", "0"); from.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText to=campoNombre("Final en segundos", String.format(Locale.ROOT,"%.1f",total/1_000_000.0)); to.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText name=campoNombre("Nombre del archivo", base+" - fragmento");
        boton("Extraer tramo y guardar", () -> {
            double a,b;
            try {a=Double.parseDouble(from.getText().toString().trim().replace(',','.')); b=Double.parseDouble(to.getText().toString().trim().replace(',','.'));}
            catch(Exception e){aviso("Escribe los tiempos en segundos.");return;}
            if(a<0 || b<=a || b*1_000_000>total+500_000){aviso("Revisa que el inicio y final estén dentro del video y el final sea posterior al inicio.");return;}
            File temp=cache("video_fragmento.mp4"); Uri[] saved=new Uri[1]; String outName=nombreArchivo(name.getText().toString(),"Video fragmento")+".mp4";
            trabajar("Extrayendo tramo de video","Copiando el segmento. El inicio se alinea al fotograma clave anterior más cercano.",
                    (p,c)->{try{VideoRecorte.recortar(this,uri,(long)(a*1_000_000),(long)(b*1_000_000),temp,p,c);saved[0]=Audio.guardar(this,temp,outName,"video/mp4",true);}finally{temp.delete();}},
                    ()->{nuevaPantalla("Video guardado",this::vrecInicio);texto("Se guardó "+Audio.nombreGuardado(this,saved[0],outName)+" en Películas/Estudio Pro Company.");boton("Volver",this::vrecInicio);},
                    ()->{temp.delete();vrecInicio();});
        });
        boton("Extraer con corte exacto por fotograma (recodifica)", () -> {
            double a, b;
            try { a = Double.parseDouble(from.getText().toString().trim().replace(',', '.')); b = Double.parseDouble(to.getText().toString().trim().replace(',', '.')); }
            catch (Exception e) { aviso("Escribe los tiempos en segundos."); return; }
            if (a < 0 || b <= a || b * 1_000_000 > total + 500_000) { aviso("Revisa el inicio y el final del tramo."); return; }
            final String outName = nombreArchivo(name.getText().toString(), "Video fragmento") + " - exacto.mp4";
            final File temp = cache("video_fragmento_exacto.mp4"); final Uri[] saved = {null};
            trabajar("Recortando por fotogramas", "Se volverá a codificar el video H.264 para ajustar el inicio al primer cuadro disponible en o después del momento elegido. Puede tardar; el audio se copia en los límites admitidos por su códec.",
                    (p, c) -> { try { VideoCompresor.comprimir(this, uri, 80, 100, Collections.emptyList(), null, 3,
                            Math.round(a * 1_000_000), Math.round(b * 1_000_000), temp, p, c);
                        saved[0] = Audio.guardar(this, temp, outName, "video/mp4", true);
                    } finally { temp.delete(); } },
                    () -> { nuevaPantalla("Tramo de video recortado", this::vrecInicio); texto("Se guardó una copia con corte ajustado por cuadro. Revisa sincronización y sonido en tu teléfono antes de borrar el original."); boton("Reproducir video", () -> abrirArchivo(saved[0], "video/mp4")); boton("Volver", this::vrecInicio); },
                    () -> { temp.delete(); vrecFormulario(uri); });
        });
        boton("Volver",this::vrecInicio);
    }

    // ---------- Compresión de video por hardware ----------
    private String videoSpecs(Uri uri){try(MediaMetadataRetriever m=new MediaMetadataRetriever()){m.setDataSource(this,uri);String w=m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH),h=m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT),d=m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);return (w==null?"?":w)+"×"+(h==null?"?":h)+" px, "+textoDuracion(Long.parseLong(d==null?"0":d)/1000); }catch(Exception e){return "no disponible";}}
    private String videoSpecs(File f){try(MediaMetadataRetriever m=new MediaMetadataRetriever()){m.setDataSource(f.getAbsolutePath());String w=m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH),h=m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT),d=m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);return (w==null?"?":w)+"×"+(h==null?"?":h)+" px, "+textoDuracion(Long.parseLong(d==null?"0":d)/1000); }catch(Exception e){return "no disponible";}}

    private long tamañoUri(Uri uri){try(android.content.res.AssetFileDescriptor fd=getContentResolver().openAssetFileDescriptor(uri,"r")){return fd==null?-1:fd.getLength();}catch(Exception e){return -1;}}
    private String formatoBytes(long size){return size<0?"desconocido":android.text.format.Formatter.formatShortFileSize(this,size);}
    private Uri vtxVideo,vtxMarca;private String vtxNombre="Video",vtxTitulo="",vtxDesde="0:00",vtxHasta="0:10";private int vtxPos=2,vtxMarcaPos=3;private boolean vtxPlantillaActiva;private String vtxPlantillaNombre="";
    private void vtxInicio(){nuevaPantalla("Título y marca de agua",this::volverAlMenuFunciones);texto("Añade un título que aparece solo durante el tramo elegido y, opcionalmente, una imagen de marca de agua. Se recodifica el video H.264; en esta versión la salida debe ser menor de 2,5 megapíxeles.");boton("Elegir video",()->elegirArchivo(PEDIDO_VIDEO_TITULO,"video/*",false,uris->{vtxVideo=uris.get(0);vtxNombre=sinExtension(nombreDe(vtxVideo));try{Video.Info info=Video.info(this,vtxVideo);vtxHasta=String.format(Locale.ROOT,"%d:%02d",(int)info.seg/60,(int)info.seg%60);}catch(Exception e){vtxHasta="0:10";}vtxMarca=null;vtxTitulo="";vtxDesde="0:00";vtxPos=2;vtxPlantillaActiva=false;vtxPlantillaNombre="";vtxEditor();}));if(vtxVideo!=null)boton("Continuar editando el video elegido",this::vtxEditor);boton("Volver",this::volverAlMenuFunciones);}
    private EditText vtxTitleField,vtxFromField,vtxToField;

    // Plantillas originales: presets de texto, posición y tiempo aplicados mediante el editor H.264 existente.
    private void videoPlantillasInicio(){nuevaPantalla("Plantillas originales para editar videos",this::volverAlMenuFunciones);texto("Elige un diseño original de título y aplícalo a un video propio o al tráiler de ejemplo que ya descargaste. Después podrás editar el texto, posición y tiempo de aparición con controles accesibles. No son plantillas de terceros ni incluyen material audiovisual adicional.");boton("Elegir plantilla: Apertura — una nueva historia",()->videoPlantillaElegirVideo(0));boton("Elegir plantilla: Frase destacada",()->videoPlantillaElegirVideo(1));boton("Elegir plantilla: Cierre y agradecimiento",()->videoPlantillaElegirVideo(2));Uri muestra=videosEjemploUriGuardado();if(muestra!=null){texto("Muestra disponible: tráiler de Big Buck Bunny descargado. Revisa sus condiciones CC BY 3.0 en Biblioteca de videos de ejemplo.");boton("Aplicar una plantilla al tráiler descargado",()->videoPlantillaSeleccionarMuestra(muestra));}else{texto("También puedes usar la muestra Big Buck Bunny: descárgala primero desde Biblioteca de videos de ejemplo; sus derechos y atribución están explicados en la ficha permanente de ese recurso.");boton("Abrir Biblioteca de videos de ejemplo",this::videosEjemploEntrada);}boton("Volver",this::volverAlMenuFunciones);}
    private void videoPlantillaElegirVideo(int plantilla){final int p=plantilla;elegirArchivo(PEDIDO_VIDEO_TITULO,"video/*",false,uris->videoPlantillaAplicar(p,uris.get(0)));}
    private void videoPlantillaSeleccionarMuestra(Uri muestra){new AlertDialog.Builder(this).setTitle("Elegir una plantilla").setItems(new String[]{"Apertura — una nueva historia","Frase destacada","Cierre y agradecimiento"},(d,p)->videoPlantillaAplicar(p,muestra)).setNegativeButton("Cancelar",null).show();}
    private String videoPlantillaTiempo(double segundos){int total=(int)Math.max(0,Math.round(segundos));return String.format(Locale.ROOT,"%d:%02d",total/60,total%60);}
    private void videoPlantillaAplicar(int plantilla,Uri video){String[] nombres={"Apertura — una nueva historia","Frase destacada","Cierre y agradecimiento"};String[] textos={"Una nueva historia","Una frase para recordar","Gracias por acompañarnos"};vtxPlantillaActiva=true;vtxPlantillaNombre=nombres[Math.max(0,Math.min(2,plantilla))];vtxVideo=video;vtxNombre=sinExtension(nombreDe(video));vtxMarca=null;vtxTitulo=textos[Math.max(0,Math.min(2,plantilla))];vtxPos=plantilla==0?0:(plantilla==1?1:2);double dur=10;try{Video.Info info=Video.info(this,video);if(info!=null&&info.seg>0)dur=info.seg;}catch(Exception ignored){}double desde=plantilla==0?0:(plantilla==1?dur*.25:Math.max(0,dur-5));double hasta=plantilla==0?Math.min(dur,5):(plantilla==1?dur*.75:dur);if(hasta<=desde)hasta=Math.min(dur,desde+1);if(hasta<=desde){desde=0;hasta=Math.max(1,dur);}vtxDesde=videoPlantillaTiempo(desde);vtxHasta=videoPlantillaTiempo(hasta);vtxEditor();}
    private void vtxEditor(){Runnable volver=vtxPlantillaActiva?this::videoPlantillasInicio:this::vtxInicio;nuevaPantalla(vtxPlantillaActiva?"Personalizar plantilla de video":"Editar título del video",volver);if(vtxVideo==null){boton("Elegir video",this::vtxInicio);return;}texto("Video: "+vtxNombre+". La marca de agua se limita a 20 % del cuadro y conserva proporción.");if(vtxPlantillaActiva)texto("Plantilla aplicada: "+vtxPlantillaNombre+". Edita libremente el texto, el inicio y el final en minutos y segundos, y la posición arriba, al centro o abajo; no se exporta nada hasta que pulses Crear copia.");vtxTitleField=campoNombre("Título o texto superpuesto",vtxTitulo);vtxFromField=campoNombre("Mostrar desde (minutos:segundos)",vtxDesde);vtxToField=campoNombre("Mostrar hasta (minutos:segundos)",vtxHasta);ciclo("Posición del título",new String[]{"Arriba","Centro","Abajo"},()->vtxPos,v->vtxPos=v);boton(vtxMarca==null?"Elegir imagen para la marca de agua":"Cambiar imagen de marca de agua",()->{vtxTitulo=vtxTitleField.getText().toString();vtxDesde=vtxFromField.getText().toString();vtxHasta=vtxToField.getText().toString();elegirArchivo(PEDIDO_VIDEO_MARCA,"image/*",false,uris->{vtxMarca=uris.get(0);vtxEditor();});});if(vtxMarca!=null){ciclo("Esquina de la marca de agua",new String[]{"Superior izquierda","Superior derecha","Inferior izquierda","Inferior derecha"},()->vtxMarcaPos,v->vtxMarcaPos=v);boton("Quitar marca de agua",()->{vtxMarca=null;vtxEditor();});}boton("Crear copia con superposición",()->vtxExportar());boton("Volver",volver);}
    private void vtxExportar(){vtxTitulo=vtxTitleField.getText().toString().trim();vtxDesde=vtxFromField.getText().toString();vtxHasta=vtxToField.getText().toString();double a=leerTiempo(vtxDesde),b=leerTiempo(vtxHasta);if(vtxTitulo.isEmpty()&&vtxMarca==null){aviso("Escribe un título o elige una marca de agua.");return;}if(a<0||b<=a){aviso("Revisa el tramo de aparición del título.");return;}ArrayList<VideoCompresor.Texto> list=new ArrayList<>();if(!vtxTitulo.isEmpty())list.add(new VideoCompresor.Texto(a,b,vtxTitulo,vtxPos));final File temp=cache("video_titulo_marca.mp4");final Uri[] saved={null};final String output=nombreArchivo(vtxNombre+" - con título","Video con título")+".mp4";final Uri mark=vtxMarca;final int markPosition=vtxMarcaPos;trabajar("Añadiendo título y marca de agua","El teléfono recodificará imagen H.264; puede tardar. Se conserva la pista de audio cuando el códec es compatible.",(p,c)->{try{VideoCompresor.comprimir(this,vtxVideo,80,100,list,mark,markPosition,temp,p,c);saved[0]=Audio.guardar(this,temp,output,"video/mp4",true);}finally{temp.delete();}},()->{nuevaPantalla("Video con superposición",this::vtxEditor);texto("Se guardó una copia en Películas/Estudio Pro Company. Revisa legibilidad, orientación y sincronización antes de borrar el original.");boton("Reproducir video",()->abrirArchivo(saved[0],"video/mp4"));boton("Compartir",()->compartir(saved[0],"video/mp4"));boton("Volver",this::vtxEditor);},()->{temp.delete();vtxEditor();});}

    private void vcompInicio() {
        nuevaPantalla("Comprimir un video", this::volverAlMenuFunciones);
        texto("Vuelve a codificar el video con menos datos para reducir su tamaño; conserva el tamaño de imagen y el audio original. La compresión depende del códec que acepte el teléfono. En esta versión experimental se admite H.264.");
        boton("Elegir video para comprimir", () -> elegirArchivo(38, "video/*", false, uris -> vcompAjustes(uris.get(0))));
        boton("Preparar una cola para comprimir varios videos", this::vcompColaElegir);
        boton("Volver", this::volverAlMenuFunciones);
    }

    private static final int PEDIDO_VIDEO_COLA = 74;
    private void vcompColaElegir() {
        elegirArchivo(PEDIDO_VIDEO_COLA, "video/*", true, uris -> {
            if (uris == null || uris.isEmpty()) { vcompInicio(); return; }
            if (uris.size() > 20) { aviso("La cola admite hasta 20 videos por tanda."); vcompInicio(); return; }
            vcompColaConfig(new ArrayList<>(uris));
        });
    }

    private void vcompColaConfig(final List<Uri> videos) {
        nuevaPantalla("Cola de compresión de video", this::vcompInicio);
        texto("Videos en la cola: " + videos.size() + ". Se procesarán de uno en uno; los resultados que ya se hayan guardado se conservarán si cancelas.");
        final int[] level = {1}, resolution = {0};
        ciclo("Nivel de compresión", new String[]{"Ligera, conserva más calidad (80 % del bitrate)","Equilibrada (55 % del bitrate)","Fuerte, archivo más pequeño (35 % del bitrate)"}, () -> level[0], v -> level[0] = v);
        ciclo("Resolución de salida", new String[]{"Conservar resolución","Reducir a 75 % del ancho y alto","Reducir a 50 % del ancho y alto"}, () -> resolution[0], v -> resolution[0] = v);
        boton("Iniciar la cola", () -> vcompColaProcesar(videos, level[0], resolution[0]));
        boton("Elegir otra lista", this::vcompColaElegir);
        boton("Volver", this::vcompInicio);
    }

    private void vcompColaProcesar(final List<Uri> videos, final int level, final int resolution) {
        final int ratio = level == 0 ? 80 : (level == 1 ? 55 : 35);
        final int scale = resolution == 0 ? 100 : (resolution == 1 ? 75 : 50);
        final ArrayList<String> failures = new ArrayList<>(); final int[] saved = {0};
        final File temp = cache("video_cola.mp4");
        trabajar("Comprimiendo cola de videos", "Procesaré cada video por separado. Puedes cancelar la cola; lo ya guardado no se borra.",
                (p, c) -> {
                    try {
                        for (int i = 0; i < videos.size(); i++) {
                            if (c.si()) throw new Audio.Cancelacion();
                            Uri uri = videos.get(i); String base = sinExtension(nombreDe(uri));
                            String outName = nombreArchivo(base + " - comprimido", "Video comprimido") + ".mp4";
                            try {
                                temp.delete();
                                VideoCompresor.comprimir(this, uri, ratio, scale, Collections.emptyList(), temp,
                                        escalar(p, i * 100 / videos.size(), (i + 1) * 100 / videos.size()), c);
                                Audio.guardar(this, temp, outName, "video/mp4", true);
                                saved[0]++;
                            } catch (Audio.Cancelacion stop) { throw stop; }
                              catch (Exception e) { failures.add(nombreDe(uri) + ": " + textoError(e)); }
                              finally { temp.delete(); }
                        }
                    } finally { temp.delete(); }
                },
                () -> {
                    nuevaPantalla("Cola de video terminada", this::vcompInicio);
                    texto("Videos guardados: " + saved[0] + " de " + videos.size() + ". Los resultados están en Películas/Estudio Pro Company.");
                    if (!failures.isEmpty()) texto("No se pudieron comprimir:\n" + android.text.TextUtils.join("\n", failures));
                    boton("Volver a comprimir", this::vcompInicio);
                    boton("Volver al menú", this::volverAlMenuFunciones);
                }, () -> { temp.delete(); vcompColaConfig(videos); });
    }
    private void vcompAjustes(Uri uri) {
        String name=nombreDe(uri);String base=name.contains(".")?name.substring(0,name.lastIndexOf('.')):name;
        nuevaPantalla("Calidad del video",this::vcompInicio);
        texto("Elige cuánto reducir el bitrate: una reducción fuerte puede bajar la calidad. El audio se copia tal cual.");
        final int[] level={1},resolution={0};
        ciclo("Nivel de compresión",new String[]{"Ligera, conserva más calidad (80 % del bitrate)","Equilibrada (55 % del bitrate)","Fuerte, archivo más pequeño (35 % del bitrate)"},()->level[0],v->level[0]=v);
        ciclo("Resolución de salida",new String[]{"Conservar resolución","Reducir a 75 % del ancho y alto","Reducir a 50 % del ancho y alto"},()->resolution[0],v->resolution[0]=v);
        texto("La reducción de resolución disminuye ambos lados y el tamaño de imagen; revisa que el texto siga legible.");
        EditText output=campoNombre("Nombre del video comprimido",base+" - comprimido");
        boton("Comprimir y guardar",()->{
            final int ratio=level[0]==0?80:(level[0]==1?55:35);
            final int scale=resolution[0]==0?100:(resolution[0]==1?75:50);
            final String outName=nombreArchivo(output.getText().toString(),"Video comprimido")+".mp4";
            File temp=cache("video_comprimido.mp4");Uri[] saved=new Uri[1];long[] sizes={0,0};String[] specs={"",""};
            trabajar("Comprimiendo video","El teléfono volverá a codificar la imagen. Puede tardar y la velocidad depende del dispositivo.",
                    (p,c)->{try{sizes[0]=tamañoUri(uri);specs[0]=videoSpecs(uri);VideoCompresor.comprimir(this,uri,ratio,scale,Collections.emptyList(),temp,p,c);sizes[1]=temp.length();specs[1]=videoSpecs(temp);saved[0]=Audio.guardar(this,temp,outName,"video/mp4",true);}finally{temp.delete();}},
                    ()->{nuevaPantalla("Video comprimido",this::vcompInicio);long diff=sizes[0]>0&&sizes[1]>0?100-(sizes[1]*100/sizes[0]):0;String comparison=sizes[0]>0?(diff>=0?"reducción aproximada de "+diff+" %":"aumento de "+(-diff)+" %"):"tamaño original no disponible";texto("Se guardó "+Audio.nombreGuardado(this,saved[0],outName)+" en Películas/Estudio Pro Company. Original: "+formatoBytes(sizes[0])+"; comprimido: "+formatoBytes(sizes[1])+" ("+comparison+"). Resolución y duración: "+specs[0]+" → "+specs[1]+". Revisa imagen y sonido antes de borrar el original.");boton("Volver",this::vcompInicio);},
                    ()->{temp.delete();vcompInicio();});
        });
        boton("Volver",this::vcompInicio);
    }

    private void vrotInicio(){
        nuevaPantalla("Rotar video",this::volverAlMenuFunciones);
        texto("Cambia la orientación de un MP4 girando la pista sin recodificar. Es rápido y conserva el audio, pero depende de que el contenedor acepte metadatos de orientación.");
        boton("Elegir video",()->elegirArchivo(PEDIDO_ROTAR_VIDEO,"video/*",false,uris->vrotAjuste(uris.get(0))));
        boton("Volver",this::volverAlMenuFunciones);
    }
    private void vrotAjuste(Uri uri){
        nuevaPantalla("Elegir rotación",this::vrotInicio);
        ciclo("Giro",new String[]{"90 grados a la derecha","180 grados","90 grados a la izquierda"},()->vrotOpcion,v->vrotOpcion=v);
        boton("Rotar y guardar copia",()->{int deg=vrotOpcion==0?90:(vrotOpcion==1?180:270);String name=nombreDe(uri);if(name.contains("."))name=name.substring(0,name.lastIndexOf('.'));final String outName=nombreArchivo(name,"Video")+" - rotado.mp4";File temp=cache("video_rotado.mp4");Uri[] save={null};trabajar("Rotando video","Copiando las pistas y ajustando la orientación.",(p,c)->{try{VideoRotacion.girar(this,uri,deg,temp,p,c);save[0]=Audio.guardar(this,temp,outName,"video/mp4",true);}finally{temp.delete();}},()->{nuevaPantalla("Video rotado",this::vrotInicio);texto("Se guardó una copia. Revisa que el reproductor respete la orientación antes de borrar el original.");boton("Abrir video",()->abrirArchivo(save[0],"video/mp4"));boton("Volver",this::vrotInicio);},()->{temp.delete();vrotInicio();});});
        boton("Volver",this::vrotInicio);
    }
    private int vrotOpcion=0;

    // ---------- Archivo de subtítulos SRT como acompañamiento ----------
    private static final class SubtituloSrt { double inicio, fin; String texto; }
    private final ArrayList<SubtituloSrt> srtLineas = new ArrayList<>();
    private void srtInicio() {
        if(!srtRestaurado){srtLineas.clear();try{JSONArray a=new JSONArray(prefs.getString("srt_borrador","[]"));for(int i=0;i<a.length();i++){JSONObject j=a.getJSONObject(i);SubtituloSrt x=new SubtituloSrt();x.inicio=j.optDouble("i");x.fin=j.optDouble("f");x.texto=j.optString("t","");srtLineas.add(x);}}catch(Exception ignored){}srtRestaurado=true;}
        srtEditar();
    }
    private boolean srtRestaurado=false;
    private void srtGuardarBorrador(){JSONArray a=new JSONArray();for(SubtituloSrt x:srtLineas){JSONObject j=new JSONObject();try{j.put("i",x.inicio);j.put("f",x.fin);j.put("t",x.texto);a.put(j);}catch(Exception ignored){}}prefs.edit().putString("srt_borrador",a.toString()).apply();}
    private static String srtTiempo(double sec) {
        long ms=Math.max(0,Math.round(sec*1000)); long h=ms/3600000; ms%=3600000; long m=ms/60000; ms%=60000; long s=ms/1000; ms%=1000;
        return String.format(Locale.ROOT,"%02d:%02d:%02d,%03d",h,m,s,ms);
    }
    private static double srtLeerTiempo(String s){try{String n=s.trim().replace(',',':');String[] p=n.split(":");if(p.length==4)return Long.parseLong(p[0])*3600+Long.parseLong(p[1])*60+Long.parseLong(p[2])+Long.parseLong(p[3])/1000.0;if(p.length==3)return Long.parseLong(p[0])*3600+Long.parseLong(p[1])*60+Double.parseDouble(p[2]);return Double.parseDouble(s.trim().replace(',','.'));}catch(Exception e){return -1;}}
    private void srtEditar() {
        srtGuardarBorrador();nuevaPantalla("Crear o ajustar subtítulos SRT",this::volverAlMenuFunciones);
        texto("Crea subtítulos o importa un SRT para ajustar sus tiempos. Puedes guardar el SRT como archivo acompañante o incrustar el texto en una copia de un video H.264 de hasta 2,5 megapíxeles; la incrustación recodifica y depende de los códecs del teléfono.");
        boton("Importar un archivo SRT",()->elegirArchivo(PEDIDO_SRT_IMPORTAR,"*/*",false,uris->srtImportar(uris.get(0))));
        boton("Agregar texto con tiempos",()->srtNuevoFormulario());
        if(!srtLineas.isEmpty()){
            texto("Subtítulos: "+srtLineas.size()+". Toca uno para editarlo o quitarlo.");
            for(int i=0;i<srtLineas.size();i++){final int idx=i;SubtituloSrt x=srtLineas.get(i);boton("Subtítulo "+(i+1)+", de "+srtTiempo(x.inicio)+" a "+srtTiempo(x.fin)+": "+x.texto,()->srtEditarLinea(idx));if(idx>0)boton("Mover subtítulo "+(idx+1)+" antes en la lista",()->{Collections.swap(srtLineas,idx,idx-1);srtGuardarBorrador();srtEditar();});if(idx<srtLineas.size()-1)boton("Mover subtítulo "+(idx+1)+" después en la lista",()->{Collections.swap(srtLineas,idx,idx+1);srtGuardarBorrador();srtEditar();});}
            boton("Ajustar todos los tiempos",()->srtDesplazar());
            boton("Crear video con el texto incrustado",()->srtQuemarEnVideo());
            boton("Guardar archivo SRT",()->srtExportar());
            boton("Borrar guion SRT guardado",()->new AlertDialog.Builder(this).setTitle("Borrar subtítulos").setMessage("Se borrarán del borrador de la app. Los archivos SRT exportados no se borran.").setNegativeButton("Cancelar",null).setPositiveButton("Borrar",(d,w)->{srtLineas.clear();prefs.edit().remove("srt_borrador").apply();srtEditar();}).show());
        }
        boton("Volver al menú",this::volverAlMenuFunciones);
    }
    private void srtNuevoFormulario(){
        nuevaPantalla("Agregar subtítulo",this::srtEditar);
        EditText start=campoNombre("Inicio en segundos","0");start.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText end=campoNombre("Final en segundos","3");end.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText body=campoNombre("Texto del subtítulo","");body.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);body.setMinLines(3);
        boton("Agregar al guion",()->{double a,b;try{a=Double.parseDouble(start.getText().toString().trim().replace(',','.'));b=Double.parseDouble(end.getText().toString().trim().replace(',','.'));}catch(Exception e){aviso("Revisa los tiempos en segundos.");return;}String t=body.getText().toString().trim();if(a<0||b<=a||t.isEmpty()){aviso("Escribe el texto y un intervalo válido.");return;}if(srtLineas.size()>=500){aviso("El máximo es 500 entradas por archivo.");return;}SubtituloSrt x=new SubtituloSrt();x.inicio=a;x.fin=b;x.texto=t;srtLineas.add(x);srtLineas.sort((x1,x2)->Double.compare(x1.inicio,x2.inicio));srtGuardarBorrador();srtEditar();});
        boton("Volver",this::srtEditar);
    }
    private void srtEditarLinea(int idx){SubtituloSrt x=srtLineas.get(idx);nuevaPantalla("Editar subtítulo",this::srtEditar);EditText start=campoNombre("Inicio en segundos",String.format(Locale.ROOT,"%.3f",x.inicio));start.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);EditText end=campoNombre("Final en segundos",String.format(Locale.ROOT,"%.3f",x.fin));end.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);EditText body=campoNombre("Texto",x.texto);body.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);body.setMinLines(3);boton("Guardar cambios",()->{try{double a=Double.parseDouble(start.getText().toString().replace(',','.')),b=Double.parseDouble(end.getText().toString().replace(',','.'));if(a<0||b<=a||body.getText().toString().trim().isEmpty())throw new Exception();x.inicio=a;x.fin=b;x.texto=body.getText().toString().trim();srtLineas.sort((x1,x2)->Double.compare(x1.inicio,x2.inicio));srtGuardarBorrador();srtEditar();}catch(Exception e){aviso("Revisa el intervalo y el texto.");}});boton("Eliminar este subtítulo",()->{srtLineas.remove(idx);srtGuardarBorrador();srtEditar();});boton("Volver",this::srtEditar);}
    private void srtDesplazar(){nuevaPantalla("Ajustar sincronización",this::srtEditar);texto("Desplaza todos los subtítulos juntos. Usa segundos positivos para atrasarlos, negativos para adelantarlos. No se permite que el inicio quede antes de cero.");EditText shift=campoNombre("Desplazamiento en segundos", "0");shift.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_SIGNED|InputType.TYPE_NUMBER_FLAG_DECIMAL);boton("Aplicar ajuste",()->{try{double delta=Double.parseDouble(shift.getText().toString().trim().replace(',','.'));if(srtLineas.size()>0&&srtLineas.get(0).inicio+delta<0)throw new Exception();for(SubtituloSrt x:srtLineas){x.inicio+=delta;x.fin+=delta;}srtGuardarBorrador();srtEditar();}catch(Exception e){aviso("El ajuste debe ser un número y no puede mover subtítulos antes de cero.");}});boton("Volver",this::srtEditar);}
    private void srtImportar(Uri uri){
        trabajar("Importando subtítulos", "Leyendo el archivo SRT y recuperando sus tiempos y textos.",
                (p,c)->{StringBuilder text=new StringBuilder();try(java.io.InputStream in=getContentResolver().openInputStream(uri);java.io.BufferedReader r=new java.io.BufferedReader(new java.io.InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8))){if(in==null)throw new IOException("No pude abrir el archivo.");String line;while((line=r.readLine())!=null){if(c.si())throw new Audio.Cancelacion();text.append(line).append('\n');if(text.length()>2_000_000)throw new IOException("El archivo de subtítulos supera el límite de 2 MB.");p.porcentaje(Math.min(90,text.length()/20000));}}String[] blocks=text.toString().split("\\r?\\n\\s*\\r?\\n");ArrayList<SubtituloSrt> parsed=new ArrayList<>();java.util.regex.Pattern pat=java.util.regex.Pattern.compile("(?s)(?:\\d+\\s*\\R)?(\\d{2}:\\d{2}:\\d{2}[,.]\\d{1,3})\\s*-->\\s*(\\d{2}:\\d{2}:\\d{2}[,.]\\d{1,3})[^\\r\\n]*\\R(.*)");for(String block:blocks){java.util.regex.Matcher m=pat.matcher(block.trim());if(m.matches()){double a=srtLeerTiempo(m.group(1)),b=srtLeerTiempo(m.group(2));String body=m.group(3).trim();if(a>=0&&b>a&&!body.isEmpty()){SubtituloSrt x=new SubtituloSrt();x.inicio=a;x.fin=b;x.texto=body;parsed.add(x);}}}if(parsed.isEmpty())throw new IOException("No encontré entradas SRT con tiempos reconocibles.");if(parsed.size()>500)throw new IOException("El archivo tiene más de 500 subtítulos.");srtImportados.clear();srtImportados.addAll(parsed);},
                ()->{srtLineas.clear();srtLineas.addAll(srtImportados);srtLineas.sort((x,y)->Double.compare(x.inicio,y.inicio));srtGuardarBorrador();aviso("Importé "+srtLineas.size()+" subtítulos. Puedes corregirlos y ajustar la sincronización.");srtEditar();},
                this::srtEditar);
    }
    private final ArrayList<SubtituloSrt> srtImportados=new ArrayList<>();
    private void srtCompartirVideo(Uri srt){elegirArchivo(54,"video/*",false,uris->{Uri video=uris.get(0);try{Intent i=new Intent(Intent.ACTION_SEND_MULTIPLE);i.setType("*/*");ArrayList<Uri> list=new ArrayList<>();list.add(video);list.add(srt);i.putParcelableArrayListExtra(Intent.EXTRA_STREAM,list);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);ClipData cd=ClipData.newUri(getContentResolver(),"Video y subtítulos",video);cd.addItem(new ClipData.Item(srt));i.setClipData(cd);startActivity(Intent.createChooser(i,"Compartir video y archivo SRT"));}catch(Exception e){aviso("No encontré una aplicación para compartir el video y el SRT juntos.");}});}
    private void srtQuemarEnVideo(){
        if(srtLineas.isEmpty()){aviso("Primero agrega o importa subtítulos.");return;}
        final ArrayList<VideoCompresor.Texto> overlays=new ArrayList<>();for(SubtituloSrt x:srtLineas)overlays.add(new VideoCompresor.Texto(x.inicio,x.fin,x.texto));
        elegirArchivo(55,"video/*",false,uris->{Uri video=uris.get(0);String nombre=nombreDe(video);if(nombre.contains("."))nombre=nombre.substring(0,nombre.lastIndexOf('.'));final String salida=nombreArchivo(nombre,"Video")+" - subtitulos.mp4";final long[] sizes={0,0};File temp=cache("srt_video_subtitulado.mp4");Uri[] saved={null};
            trabajar("Incrustando subtítulos en el video","Se volverá a codificar el video para dibujar el texto dentro de la imagen. Esto puede tardar, reducir calidad y depender de los códecs del teléfono. El SRT original no se modifica.",
                    (p,c)->{try{sizes[0]=tamañoUri(video);VideoCompresor.comprimir(this,video,80,overlays,temp,p,c);sizes[1]=temp.length();saved[0]=Audio.guardar(this,temp,salida,"video/mp4",true);}finally{temp.delete();}},
                    ()->{nuevaPantalla("Video con subtítulos",this::srtEditar);long delta=sizes[0]>0&&sizes[1]>0?100-(sizes[1]*100/sizes[0]):0;texto("Se guardó el video con el texto dibujado en sus cuadros. Tamaño original: "+formatoBytes(sizes[0])+"; nuevo: "+formatoBytes(sizes[1])+". Cambio: "+(sizes[0]>0?(delta>=0?"reducción de "+delta+" %":"aumento de "+(-delta)+" %"):"sin comparación")+". Revisa el archivo antes de borrar el original.");boton("Abrir video",()->abrirArchivo(saved[0],"video/mp4"));boton("Volver al guion",this::srtEditar);},
                    ()->{temp.delete();srtEditar();});
        });
    }

    private void srtExportar(){StringBuilder s=new StringBuilder();for(int i=0;i<srtLineas.size();i++){SubtituloSrt x=srtLineas.get(i);s.append(i+1).append("\n").append(srtTiempo(x.inicio)).append(" --> ").append(srtTiempo(x.fin)).append("\n").append(x.texto).append("\n\n");}try{Uri u=Audio.guardarTexto(this,s.toString(),"Subtitulos Estudio Pro Company.srt");nuevaPantalla("Subtítulos guardados",this::srtEditar);texto("Se guardó el archivo SRT en Documentos/Estudio Pro Company. Puedes compartirlo con el video y abrirlo en un reproductor compatible; este archivo no queda incrustado en el MP4.");boton("Compartir subtítulos",()->compartir(u,"application/x-subrip"));boton("Compartir SRT junto con un video",()->srtCompartirVideo(u));boton("Volver al guion",this::srtEditar);}catch(Exception e){mostrarError("No pude guardar el archivo SRT. "+textoError(e),this::srtEditar);}}

    // ---------- Licencias y créditos ----------

    private void mostrarLicencias(final Runnable volver) {
        nuevaPantalla("Licencias y créditos", volver);
        texto("Estudio Pro Company conserva y cumple la licencia MIT del proyecto base. El código "
                + "original fue creado por dioniciotrinidad93-cell; se conserva su aviso de copyright "
                + "y el texto completo de la licencia en el paquete de fuentes.");
        boton("Ver proyecto fuente original", () -> abrir(URL_REPO));
        texto("Tráiler de Big Buck Bunny, Blender Foundation, CC BY 3.0. Atribución: (c) copyright 2008, Blender Foundation / www.bigbuckbunny.org. La licencia permite compartir y adaptar, también comercialmente, siempre que se dé crédito, se enlace la licencia y se indiquen cambios. Se excluyen logotipos y marcas. La biblioteca está pensada para prácticas personales.");
        boton("Información de licencia de Blender Foundation", () -> abrir(BibliotecaVideosEjemplo.DETALLE_URL));
        boton("Licencia Creative Commons BY 3.0", () -> abrir(BibliotecaVideosEjemplo.GUIA_URL));
        texto("Los efectos de sonido que se crean con la función Crear un efecto de sonido los "
                + "genera ElevenLabs, con la clave de cada persona. ElevenLabs es una marca de sus "
                + "dueños y esta aplicación no está afiliada a ElevenLabs.");
        texto("Las funciones de transcribir y describir imágenes usan Gemini, de Google, con la "
                + "clave de cada persona.");
        texto("Las funciones de grabación, mezcla, edición, efectos, transcripción y herramientas "
                + "complementarias se adaptaron del proyecto citado arriba.");
        texto("La exportación MP3 utiliza Jump3r 1.0.5, un codificador Java distribuido bajo LGPL 2.1 o posterior. El código fuente, la licencia completa y el artefacto de la biblioteca están incluidos en el paquete de fuentes de esta compilación.");
        texto("El motor local de separación usa ONNX Runtime 1.20.0 (MIT) y la biblioteca Java demucs-onnx de Hamidreza Sadeghi (MIT). El modelo HT-Demucs se descarga opcionalmente bajo petición desde Hugging Face y no viene incluido en la APK. El repositorio informa MIT, pero documentos del proyecto también señalan CC BY-NC 4.0 para pesos preentrenados; los términos son contradictorios. Hasta que el titular los aclare, Demucs es solo para evaluación personal no comercial. El modelo se descarga aparte; la app no otorga permiso comercial. Revisa el aviso DEMUCS-MODEL-NOTICE.txt en las fuentes.");
        texto("Clonar voz: runtime Pocket TTS C++ de VolgaGerm (MIT) y biblioteca JNI Pocket TTS Android Engine 0.5.7 (AGPL-3.0); pesos aparte bajo CC BY 4.0. Texto a voz Gradium/Phonon: runtime CPU con licencias MIT/Apache-2.0 y puente JNA con licencia Apache-2.0 o LGPL-2.1 con excepción Classpath. El checkpoint español Phonon 40m, que no se incluye en la APK, tiene licencia CC BY-NC 4.0 (no comercial); acepta sus términos en Hugging Face y revisa el aviso de atribución. Los archivos de voz importados pueden tener condiciones adicionales; usa solo voces propias o autorizadas. El código y los avisos completos se incluyen en el paquete de fuentes.");
        boton("Sitio de ElevenLabs", () -> abrir(ElevenLabs.URL_SITIO));
        boton("Volver", volver);
    }

    // ---------- Biblioteca de videos de ejemplo ----------

    private void videosEjemploEntrada() {
        if (prefs.getBoolean("aviso_videos_ejemplo_activo", true)) {
            new AlertDialog.Builder(this)
                    .setTitle("Aviso sobre videos de ejemplo")
                    .setMessage("Esta biblioteca ofrece recursos seleccionados para proyectos personales no comerciales. Cada video tiene su propio origen, crédito y condiciones; revisa la ficha del recurso antes de descargarlo, editarlo o compartir el resultado. No redistribuyas el archivo original ni lo uses comercialmente salvo que sus condiciones lo permitan expresamente. No sugieras que el autor respalda tu proyecto. Los recursos se descargan directamente de su proveedor y no vienen incluidos en la aplicación. Puedes desactivar este aviso en Configuración; las fichas de derechos seguirán disponibles.")
                    .setNegativeButton("Cancelar", (d,w) -> volverAlMenuFunciones())
                    .setPositiveButton("Ver biblioteca", (d,w) -> videosEjemploCatalogo())
                    .setNeutralButton("Ver detalles de licencia", (d,w) -> videosEjemploLicencia())
                    .setCancelable(true).show();
        } else {
            videosEjemploCatalogo();
        }
    }

    private void videosEjemploLicencia() {
        new AlertDialog.Builder(this).setTitle("Origen y condiciones del clip")
                .setMessage("El tráiler y la película completa de Big Buck Bunny se publican bajo Creative Commons Atribución 3.0 (CC BY 3.0). Se permite compartir y adaptar, incluso comercialmente; debes dar crédito, enlazar la licencia e indicar cualquier cambio. Crédito indicado por el autor: (c) copyright 2008, Blender Foundation / www.bigbuckbunny.org. Logotipos y marcas quedan excluidos. Estudio Pro los ofrece como recursos de práctica sin insinuar respaldo de Blender Foundation.")
                .setNegativeButton("Volver", (d,w) -> videosEjemploCatalogo())
                .setPositiveButton("Abrir información de Blender", (d,w) -> abrir(BibliotecaVideosEjemplo.DETALLE_URL))
                .setNeutralButton("Licencia CC BY 3.0", (d,w) -> abrir(BibliotecaVideosEjemplo.GUIA_URL)).show();
    }

    private Uri videosEjemploUriGuardado() {
        String value = prefs.getString("video_ejemplo_blender_uri", "");
        if (value == null || value.trim().isEmpty()) return null;
        try {
            Uri uri = Uri.parse(value);
            try (android.os.ParcelFileDescriptor fd = getContentResolver().openFileDescriptor(uri, "r")) {
                if (fd == null) throw new IOException("Archivo no disponible");
            }
            return uri;
        } catch (Exception e) {
            prefs.edit().remove("video_ejemplo_blender_uri").apply();
            return null;
        }
    }

    private void videosEjemploAgregarVista(Uri uri, String etiqueta, String descripcion) {
        VideoView view = new VideoView(this);
        view.setContentDescription(descripcion);
        view.setBackgroundColor(Color.BLACK);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(230));
        lp.topMargin = dp(4); lp.bottomMargin = dp(4);
        contenido.addView(view, lp);
        TextView estado = texto("La vista previa se reproducirá aquí, dentro de Estudio Pro Company.");
        estado.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        final Button[] control = new Button[1];
        control[0] = boton(etiqueta, () -> videosEjemploAlternarVista(view, uri, control[0], estado));
    }

    private void videosEjemploAlternarVista(VideoView view, Uri uri, Button button, TextView estado) {
        if (videoVista == view && videoVistaBoton == button && view.isPlaying()) {
            view.pause(); button.setText(videoVistaTextoBase == null ? "Reproducir aquí" : videoVistaTextoBase);
            estado.setText("Vista previa en pausa.");
            return;
        }
        if (videoVista == view && videoVistaBoton == button) {
            if (view.getDuration() > 0) {
                if (view.getCurrentPosition() >= view.getDuration()) view.seekTo(0);
                view.start(); button.setText("Pausar vista previa"); estado.setText("Reproduciendo la vista previa aquí.");
                return;
            }
        }
        if (videoVista != null || reproductorArchivo != null || pista != null) detenerVista();
        videoVista = view; videoVistaBoton = button; videoVistaTextoBase = button.getText().toString(); videoVistaEstado = estado;
        button.setEnabled(false); button.setText("Cargando vista previa…"); estado.setText("Conectando con la fuente del video…");
        view.setOnPreparedListener(player -> {
            if (videoVista != view) return;
            player.setOnCompletionListener(mp -> {
                if (videoVista == view) {
                    button.setText(videoVistaTextoBase == null ? "Reproducir aquí" : videoVistaTextoBase);
                    estado.setText("Terminó la vista previa. Toca Reproducir para verla otra vez.");
                }
            });
            button.setEnabled(true); button.setText("Pausar vista previa");
            estado.setText("Reproduciendo la vista previa aquí."); view.start();
        });
        view.setOnErrorListener((player, what, extra) -> {
            if (videoVista == view) {
                button.setEnabled(true); button.setText(videoVistaTextoBase == null ? "Reproducir aquí" : videoVistaTextoBase);
                estado.setText("No pude reproducir este video aquí. Comprueba tu conexión o descarga el recurso para verlo desde la app.");
            }
            return true;
        });
        try { view.setVideoURI(uri); }
        catch (Exception e) {
            button.setEnabled(true); button.setText(videoVistaTextoBase == null ? "Reproducir aquí" : videoVistaTextoBase);
            estado.setText("No pude abrir la vista previa. " + textoError(e));
        }
    }

    private Uri videosEjemploUriCompletoGuardado() {
        String value = prefs.getString("video_ejemplo_blender_completo_uri", "");
        if (value == null || value.trim().isEmpty()) return null;
        try {
            Uri uri = Uri.parse(value);
            try (android.os.ParcelFileDescriptor fd = getContentResolver().openFileDescriptor(uri, "r")) {
                if (fd == null) throw new IOException("Archivo no disponible");
            }
            return uri;
        } catch (Exception e) {
            prefs.edit().remove("video_ejemplo_blender_completo_uri").apply();
            return null;
        }
    }

    private void videosEjemploCatalogo() {
        nuevaPantalla("Biblioteca de videos de ejemplo", this::volverAlMenuFunciones);
        texto("Videos con licencias claras para practicar en tus proyectos. Las vistas previas se reproducen aquí mismo; no abren otro reproductor. Los archivos se descargan solo cuando tú lo eliges y no vienen dentro de la APK.");
        encabezado(BibliotecaVideosEjemplo.TITULO);
        texto("Tráiler de 33 segundos, 3,9 MB, M4V/H.264, 480 × 270. Crédito: " + BibliotecaVideosEjemplo.AUTOR + ". Fuente: Blender Foundation.");
        texto("Licencia CC BY 3.0: permite compartir y adaptar, incluso comercialmente, conservando el crédito, el enlace a la licencia y la indicación de cambios. No incluye permisos de marcas o logotipos.");
        boton("Ver ficha y condiciones del clip", () -> abrir(BibliotecaVideosEjemplo.DETALLE_URL));
        boton("Leer licencia Creative Commons BY 3.0", () -> abrir(BibliotecaVideosEjemplo.GUIA_URL));
        videosEjemploAgregarVista(Uri.parse(BibliotecaVideosEjemplo.VIDEO_URL), "Reproducir vista previa aquí", "Vista previa del tráiler de Big Buck Bunny.");
        Uri trailer = videosEjemploUriGuardado();
        if (trailer != null) {
            texto("El tráiler ya está guardado en Películas/Estudio Pro Company y se puede seleccionar en las herramientas de video.");
            boton("Eliminar el tráiler descargado", () -> videosEjemploEliminar(trailer, "video_ejemplo_blender_uri"));
        } else boton("Descargar el tráiler (3,9 MB)", this::videosEjemploConfirmarDescarga);

        encabezado(BibliotecaVideosEjemplo.PELICULA_TITULO);
        texto("Película completa de unos 9 minutos 56 segundos, H.264/AAC, 320 × 180. Descarga aproximada: 64,7 MB. Es una versión de baja resolución pensada para probar edición en el teléfono. Fuente: Blender Foundation.");
        texto("Misma licencia CC BY 3.0 y crédito: " + BibliotecaVideosEjemplo.AUTOR + ". Al compartir una adaptación, enlaza la licencia e indica los cambios. Marcas y logotipos no están incluidos.");
        Uri full = videosEjemploUriCompletoGuardado();
        if (full != null) {
            texto("La película completa ya está guardada en Películas/Estudio Pro Company.");
            videosEjemploAgregarVista(full, "Reproducir la película aquí", "Película completa Big Buck Bunny, reproducida dentro de Estudio Pro Company.");
            boton("Eliminar la película descargada", () -> videosEjemploEliminar(full, "video_ejemplo_blender_completo_uri"));
        } else boton("Descargar película completa (64,7 MB)", this::videosEjemploConfirmarDescargaCompleta);
        boton("Volver", this::volverAlMenuFunciones);
    }

    private void videosEjemploEliminar(Uri uri, String preferenceKey) {
        new AlertDialog.Builder(this).setTitle("Eliminar video descargado")
                .setMessage("Se borrará la copia guardada en Películas/Estudio Pro Company. El archivo original del proveedor no se afecta.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Eliminar", (d, w) -> {
                    detenerVista();
                    try {
                        int deleted = getContentResolver().delete(uri, null, null);
                        if (deleted != 1) throw new IOException("No se pudo borrar el archivo.");
                        prefs.edit().remove(preferenceKey).apply(); videosEjemploCatalogo();
                    } catch (Exception e) { mostrarError("No se pudo eliminar el video. " + textoError(e), this::videosEjemploCatalogo); }
                }).show();
    }

    private void videosEjemploConfirmarDescargaCompleta() {
        new AlertDialog.Builder(this).setTitle("Descargar la película de práctica")
                .setMessage("Descargaré desde Blender Foundation la película completa Big Buck Bunny en H.264/AAC y 320 × 180. El archivo final ocupa 64,7 MB; el ZIP temporal y la extracción requieren alrededor de 130 MB adicionales mientras se descarga y valida. La licencia CC BY 3.0 permite compartir y adaptar, incluso comercialmente, con crédito, enlace a la licencia e indicación de cambios. Crédito: " + BibliotecaVideosEjemplo.AUTOR + ". La marca y los logotipos no se incluyen. Se guardará en Películas/Estudio Pro Company.")
                .setNegativeButton("Cancelar", null)
                .setNeutralButton("Ver detalles de licencia", (d, w) -> videosEjemploLicencia())
                .setPositiveButton("Descargar", (d, w) -> videosEjemploDescargarCompleto()).show();
    }

    private void videosEjemploDescargarCompleto() {
        File temp = cache("video_ejemplo_blender_full.mp4.part");
        Uri[] saved = {null};
        trabajar("Descargando película de ejemplo", "Se comprobarán la descarga y el archivo extraído antes de guardarlo. Puedes cancelar; el archivo incompleto se elimina.",
                (p, c) -> {
                    temp.delete();
                    try {
                        BibliotecaVideosEjemplo.descargarCompleto(this, temp, p, c);
                        if (c.si()) throw new Audio.Cancelacion();
                        saved[0] = Audio.guardar(this, temp, "Blender Foundation - Big Buck Bunny 320x180.mp4", "video/mp4", true);
                    } finally { temp.delete(); }
                },
                () -> {
                    prefs.edit().putString("video_ejemplo_blender_completo_uri", saved[0].toString()).apply();
                    nuevaPantalla("Película de ejemplo descargada", this::videosEjemploCatalogo);
                    texto("La película quedó guardada en Películas/Estudio Pro Company. Puedes reproducirla aquí mismo desde la biblioteca o elegirla en las herramientas de video. Conserva el crédito y las condiciones CC BY 3.0 al compartir adaptaciones.");
                    videosEjemploAgregarVista(saved[0], "Reproducir la película aquí", "Película completa de Big Buck Bunny dentro de Estudio Pro Company.");
                    boton("Volver a la biblioteca", this::videosEjemploCatalogo);
                },
                () -> { temp.delete(); videosEjemploCatalogo(); });
    }

    private void videosEjemploConfirmarDescarga() {
        new AlertDialog.Builder(this).setTitle("Confirmar descarga y condiciones")
                .setMessage("Descargaré el tráiler de Big Buck Bunny desde Blender Foundation; pesa aproximadamente 3,9 MB. Su licencia CC BY 3.0 permite compartir y adaptar incluso comercialmente con atribución, enlace a la licencia e indicación de cambios. Crédito: (c) copyright 2008, Blender Foundation / www.bigbuckbunny.org. Marcas y logotipos quedan excluidos. Se guardará en Películas/Estudio Pro Company.")
                .setNegativeButton("Cancelar", null)
                .setNeutralButton("Ver licencia", (d,w) -> videosEjemploLicencia())
                .setPositiveButton("Descargar", (d,w) -> videosEjemploDescargar()).show();
    }

    private void videosEjemploDescargar() {
        File tmp = cache("video_ejemplo_blender.part");
        Uri[] saved = {null};
        trabajar("Descargando video de ejemplo", "Descarga directa desde Blender Foundation. Se comprobarán el tamaño y la integridad antes de guardarlo.",
                (p,c) -> {
                    tmp.delete();
                    try {
                        BibliotecaVideosEjemplo.descargar(this, tmp, p, c);
                        if (c.si()) throw new Audio.Cancelacion();
                        saved[0] = Audio.guardar(this, tmp, "Blender Foundation - Big Buck Bunny trailer.mp4", "video/mp4", true);
                    } finally { tmp.delete(); }
                },
                () -> {
                    prefs.edit().putString("video_ejemplo_blender_uri", saved[0].toString()).apply();
                    nuevaPantalla("Video de ejemplo descargado", this::videosEjemploCatalogo);
                    texto("Se guardó el video en Películas/Estudio Pro Company. Puedes elegirlo desde Unir videos, Extraer un tramo o Añadir un audio a un video. Conserva el crédito Blender Foundation, el enlace a la licencia CC BY 3.0 e indica las modificaciones al compartir un proyecto que lo use.");
                    videosEjemploAgregarVista(saved[0], "Reproducir tráiler aquí", "Tráiler de Big Buck Bunny dentro de Estudio Pro Company.");
                    boton("Volver a la biblioteca", this::videosEjemploCatalogo);
                },
                () -> { tmp.delete(); videosEjemploCatalogo(); });
    }

    // =====================================================================
    // PROYECTOS DE VIDEO
    // =====================================================================

    private void mostrarProyectos() {
        nuevaPantalla("Proyectos de video guardados", this::volverAlMenuFunciones);
        List<Proyectos.Item> lista = Proyectos.listar(this);
        if (lista.isEmpty()) {
            texto("Todavía no tienes proyectos guardados. Para guardar uno, prepara un video y usa "
                    + "el botón Guardar el proyecto, en el último paso.");
        } else {
            texto("Tienes " + lista.size() + (lista.size() == 1 ? " proyecto." : " proyectos.")
                    + " Toca uno para abrirlo o borrarlo.");
            DateFormat df = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT,
                    new Locale("es"));
            for (final Proyectos.Item it : lista) {
                boton(it.nombre + ". Guardado el " + df.format(new Date(it.fecha)) + ".",
                        () -> mostrarProyecto(it.nombre));
            }
        }
        boton("Importar respaldo de proyecto de video", this::vdImportarRespaldo);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void vdExportarRespaldo(final String projectName) {
        final File zip = cache("respaldo_video_" + System.currentTimeMillis() + ".estudiopro.zip");
        trabajar("Creando respaldo del proyecto de video",
                "Voy a guardar el proyecto junto con sus imágenes y audio. El ZIP puede ocupar bastante espacio; no cierres la aplicación mientras se prepara.",
                (p, c) -> RespaldoProyectoVideo.crear(this, projectName, zip, p, c),
                () -> {
                    vdBackupTemporal = zip;
                    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("application/zip");
                    i.putExtra(Intent.EXTRA_TITLE, nombreArchivo(projectName, "Proyecto de video") + ".estudiopro.zip");
                    try { startActivityForResult(i, PEDIDO_VIDEO_BACKUP_EXPORTAR); }
                    catch (Exception e) { zip.delete(); vdBackupTemporal = null; aviso("No encontré una carpeta donde guardar el respaldo."); }
                },
                () -> { zip.delete(); mostrarProyecto(projectName); });
    }

    private void vdImportarRespaldo() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("application/zip");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try { startActivityForResult(i, PEDIDO_VIDEO_BACKUP_IMPORTAR); }
        catch (Exception e) { aviso("No encontré un selector de archivos para abrir el respaldo."); }
    }

    private void vdRestaurarRespaldo(Uri source) {
        final RespaldoProyectoVideo.Restored[] restored = {null};
        trabajar("Restaurando proyecto de video",
                "Estoy verificando el ZIP y recuperando el proyecto, las imágenes y el audio.",
                (p, c) -> restored[0] = RespaldoProyectoVideo.restaurar(this, source, p, c),
                () -> {
                    try {
                        String base = Proyectos.limpio(restored[0].originalName + " (restaurado)");
                        if (base.isEmpty() || AUTOGUARDADO.equalsIgnoreCase(base)) base = "Proyecto de video restaurado";
                        String name = base; int n = 2;
                        while (Proyectos.existe(this, name)) name = Proyectos.limpio(base + " " + n++);
                        RespaldoProyectoVideo.vincularMedios(this, restored[0], name);
                        Proyectos.guardar(this, name, restored[0].project);
                        aviso("Proyecto restaurado como «" + name + "». Incluye una copia de sus medios.");
                        mostrarProyecto(name);
                    } catch (Exception e) {
                        RespaldoProyectoVideo.borrarMedios(restored[0]);
                        mostrarError("No pude guardar el proyecto restaurado. " + textoError(e), this::mostrarProyectos);
                    }
                },
                () -> { RespaldoProyectoVideo.borrarMedios(restored[0]); mostrarProyectos(); });
    }

    private void mostrarProyecto(final String nombre) {
        nuevaPantalla("Proyecto " + nombre, this::mostrarProyectos);
        if (AUTOGUARDADO.equals(nombre)) {
            texto("Este es el guardado automático: la aplicación lo actualiza sola con tu último "
                    + "trabajo de video. Si guardas un proyecto con nombre, el automático no lo "
                    + "toca.");
        }
        texto("Abrir el proyecto recupera el audio, las imágenes, el orden, las duraciones, el zoom, "
                + "el sonido de transición, la transición visual, el filtro de color, la viñeta, el "
                + "destello, el texto de cada imagen con su fuente y sus colores, el formato y las "
                + "descripciones.");
        boton("Abrir este proyecto", () -> abrirProyecto(nombre));
        if (Proyectos.puedeDeshacer(this, nombre)) boton("Deshacer último guardado del proyecto", () -> {
            try { if (Proyectos.deshacer(this, nombre)) { aviso("Se restauró la versión anterior guardada."); abrirProyecto(nombre); } }
            catch (Exception e) { mostrarError("No pude deshacer el cambio. " + textoError(e), () -> mostrarProyecto(nombre)); }
        });
        if (Proyectos.puedeRehacer(this, nombre)) boton("Rehacer guardado deshecho", () -> {
            try { if (Proyectos.rehacer(this, nombre)) { aviso("Se rehizo la versión guardada."); abrirProyecto(nombre); } }
            catch (Exception e) { mostrarError("No pude rehacer el cambio. " + textoError(e), () -> mostrarProyecto(nombre)); }
        });
        texto("El historial de video guarda hasta 20 versiones de los datos del proyecto cuando lo guardas con el mismo nombre; no duplica los medios.");
        boton("Crear respaldo completo de este proyecto", () -> vdExportarRespaldo(nombre));
        texto("El respaldo ZIP incluye los datos del proyecto, sus imágenes y el audio; así puedes guardarlo en Archivos o moverlo a otro teléfono. Puede ocupar hasta 1 GB.");
        texto("O úsalo como plantilla: cambias las imágenes por otras y se conserva todo lo demás, "
                + "como el orden, las duraciones, el zoom, el texto con su estilo y las transiciones. "
                + "El proyecto original no se modifica.");
        boton("Usar como plantilla: cambiar las imágenes", () -> abrirProyecto(nombre, true));
        boton("Borrar este proyecto", () -> confirmarBorrarProyecto(nombre));
        boton("Volver a la lista", this::mostrarProyectos);
    }

    private void confirmarBorrarProyecto(final String nombre) {
        nuevaPantalla("¿Borrar el proyecto?", () -> mostrarProyecto(nombre));
        String t = "Vas a borrar el proyecto " + nombre + ". Tus imágenes y tu audio no se borran, "
                + "solo el proyecto.";
        texto(t);
        guia(t);
        boton("Sí, borrar el proyecto", () -> {
            Proyectos.borrar(this, nombre);
            RespaldoProyectoVideo.borrarMedios(this, nombre);
            if (nombre.equals(vdProyecto)) vdProyecto = "";
            aviso("Proyecto borrado.");
            mostrarProyectos();
        });
        boton("No, volver", () -> mostrarProyecto(nombre));
    }

    /** Todo lo que hace falta para volver a armar el video: lo que se guarda en un proyecto. */
    private JSONObject proyectoJson() throws Exception {
        JSONObject j = new JSONObject();
        j.put("version", 1);
        // La dirección del audio se guarda aunque se esté leyendo de nuevo en este momento.
        j.put("audioUri", vdAudioUri != null ? vdAudioUri.toString() : "");
        j.put("audioNombre", vdAudioNombre == null ? "" : vdAudioNombre);
        j.put("fragIni", vdAudioPcm != null && vdFrag.activo() ? vdFrag.ini / (double) Audio.HZ : 0);
        j.put("fragFin", vdAudioPcm != null && vdFrag.activo() ? vdFrag.fin / (double) Audio.HZ : 0);
        j.put("formato", vdFormato);
        j.put("encuadre", vdEncuadre);
        j.put("cropX", vdCropX); j.put("cropY", vdCropY);
        j.put("personal", vdPersonal);
        j.put("trans", vdTrans);
        j.put("transTipo", vdTransTipo);
        j.put("transVol", vdTransVol);
        j.put("zoomGlobal", vdZoomGlobal);
        j.put("flash", vdFlash);
        j.put("transVis", vdTransVis);
        j.put("transVisDur", vdTransVisDur);
        j.put("ligero", vdLigero);
        j.put("ligeroAuto", vdLigeroAuto);
        j.put("filtro", vdFiltro);
        j.put("vineta", vdVineta);
        j.put("nombreSalida", vdNombreSalida);
        JSONArray a = new JSONArray();
        for (Video.Imagen im : new ArrayList<>(vdImagenes)) {
            JSONObject o = new JSONObject();
            o.put("uri", im.uri.toString());
            o.put("nombre", im.nombre);
            o.put("ancho", im.ancho);
            o.put("alto", im.alto);
            o.put("nitidez", im.nitidez);
            o.put("seg", im.seg);
            o.put("zoom", im.zoom);
            o.put("descripcion", im.descripcion == null ? "" : im.descripcion);
            o.put("rotulo", im.rotulo == null ? "" : im.rotulo);
            o.put("rotuloPos", im.rotuloPos);
            o.put("rotuloTam", im.rotuloTam);
            o.put("rotuloFondo", im.rotuloFondo);
            o.put("rotuloFuente", im.rotuloFuente);
            o.put("rotuloColor", im.rotuloColor);
            o.put("rotuloFondoColor", im.rotuloFondoColor);
            o.put("rotuloAnim", im.rotuloAnim);
            a.put(o);
        }
        j.put("imagenes", a);
        return j;
    }

    private void respaldoVideoEnCarpeta(final String nombre, final Uri folder) {
        if (folder == null) return;
        final File zip = cache("respaldo_video_personalizado_" + System.currentTimeMillis() + ".zip");
        trabajar("Guardando copia del proyecto de video",
                "Creando un respaldo portable con sus medios y guardándolo en la carpeta elegida.",
                (p, c) -> {
                    try {
                        RespaldoProyectoVideo.crear(this, nombre, zip, p, c);
                        try (InputStream in = new FileInputStream(zip)) {
                            CarpetasProyectos.escribir(this, folder,
                                    nombreArchivo(nombre, "Proyecto de video") + ".estudiopro-video.zip",
                                    "application/zip", in);
                        }
                    } finally { zip.delete(); }
                },
                () -> { aviso("Copia del proyecto guardada en la carpeta elegida."); mostrarProyecto(nombre); },
                () -> { zip.delete(); mostrarProyecto(nombre); });
    }

    private void guardarProyecto(String deseado, TextView estado) {
        String nombre = Proyectos.limpio(deseado);
        if (nombre.isEmpty()) nombre = "Mi proyecto de video";
        // El nombre Autoguardado es del guardado automático: un proyecto con nombre no se mezcla.
        if (AUTOGUARDADO.equalsIgnoreCase(nombre)) nombre = AUTOGUARDADO + " manual";
        try {
            JSONObject j = proyectoJson();
            boolean existia = Proyectos.existe(this, nombre);
            Proyectos.guardar(this, nombre, j);
            vdProyecto = nombre;
            estado.setText((existia ? "Proyecto actualizado: " : "Proyecto guardado: ") + nombre + ".");
            Uri customFolder = CarpetasProyectos.leer(this, "folder_projects_video");
            if (customFolder != null) respaldoVideoEnCarpeta(nombre, customFolder);
        } catch (Exception e) {
            estado.setText("No pude guardar el proyecto. " + textoError(e));
        }
    }

    /**
     * Guarda sola la copia de seguridad del trabajo de video. Se llama al cambiar de pantalla y al
     * salir de la aplicación, y solo escribe si algo cambió. Si falla, no molesta a nadie.
     */
    private void autoguardar() {
        if (vdImagenes.isEmpty()) return;
        try {
            JSONObject j = proyectoJson();
            String s = j.toString();
            if (s.equals(autoUltimo)) return;
            Proyectos.guardar(this, AUTOGUARDADO, j);
            autoUltimo = s;
        } catch (Throwable ignorada) {
            // la copia de seguridad es un extra: si no se puede, el trabajo sigue igual
        }
    }

    private String fechaAutoguardado() {
        for (Proyectos.Item it : Proyectos.listar(this)) {
            if (AUTOGUARDADO.equals(it.nombre)) {
                DateFormat df = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT,
                        new Locale("es"));
                return ". Guardado el " + df.format(new Date(it.fecha)) + ".";
            }
        }
        return "";
    }

    /** Si hay un guardado automático, ofrece recuperarlo. */
    private void botonRecuperar() {
        if (!Proyectos.existe(this, AUTOGUARDADO)) return;
        boton("Recuperar mi último trabajo de video, guardado automáticamente" + fechaAutoguardado(),
                () -> abrirProyecto(AUTOGUARDADO));
    }

    private boolean legible(Uri u) {
        try (java.io.InputStream in = getContentResolver().openInputStream(u)) {
            return in != null;
        } catch (Exception e) {
            return false;
        }
    }

    private static int entre(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private void abrirProyecto(final String nombre) {
        abrirProyecto(nombre, false);
    }

    /**
     * Abre un proyecto guardado. Como plantilla también se conservan las imágenes que ya no están
     * disponibles, para poder cambiarlas por otras, y el video nuevo no sobrescribe el proyecto.
     */
    private void abrirProyecto(final String nombre, final boolean comoPlantilla) {
        final int[] faltan = {0};
        try {
            JSONObject j = Proyectos.cargar(this, nombre);
            List<Video.Imagen> nuevas = new ArrayList<>();
            JSONArray a = j.getJSONArray("imagenes");
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Uri u = Uri.parse(o.getString("uri"));
                if (!legible(u)) {
                    faltan[0]++;
                    if (!comoPlantilla) continue;
                }
                Video.Imagen im = new Video.Imagen();
                im.uri = u;
                im.nombre = o.optString("nombre", "imagen");
                im.ancho = o.optInt("ancho", 0);
                im.alto = o.optInt("alto", 0);
                im.nitidez = o.optDouble("nitidez", -1);
                im.seg = entre(o.optInt("seg", 0), 0, 3600);
                im.zoom = entre(o.optInt("zoom", 0), 0, 2);
                im.descripcion = o.optString("descripcion", "");
                im.rotulo = o.optString("rotulo", "");
                im.rotuloPos = entre(o.optInt("rotuloPos", 2), 0, 2);
                im.rotuloTam = entre(o.optInt("rotuloTam", 1), 0, 2);
                im.rotuloFondo = o.optBoolean("rotuloFondo", true);
                im.rotuloFuente = entre(o.optInt("rotuloFuente", 0), 0, Video.NOMBRES_FUENTE.length - 1);
                im.rotuloColor = entre(o.optInt("rotuloColor", 0), 0, Video.COLORES_TEXTO.length - 1);
                im.rotuloFondoColor = entre(o.optInt("rotuloFondoColor", 0), 0,
                        Video.COLORES_FONDO.length - 1);
                im.rotuloAnim = entre(o.optInt("rotuloAnim", 0), 0,
                        Video.NOMBRES_ANIM_TEXTO.length - 1);
                nuevas.add(im);
            }
            vdImagenes.clear();
            vdImagenes.addAll(nuevas);
            vdFormato = entre(j.optInt("formato", 0), 0, Video.TAMANOS.length - 1);
            vdEncuadre = entre(j.optInt("encuadre", 1), 0, Video.NOMBRES_ENCUADRE.length - 1);
            vdCropX = entre(j.optInt("cropX", 0), -100, 100); vdCropY = entre(j.optInt("cropY", 0), -100, 100);
            vdPersonal = j.optBoolean("personal", false);
            vdTrans = j.optBoolean("trans", false);
            vdTransTipo = entre(j.optInt("transTipo", 0), 0, Audio.NOMBRES_TRANSICION.length - 1);
            vdTransVol = entre(j.optInt("transVol", 40), 10, 100);
            vdZoomGlobal = entre(j.optInt("zoomGlobal", 0), 0, 3);
            vdFlash = entre(j.optInt("flash", 0), 0, Video.NOMBRES_FLASH.length - 1);
            vdTransVis = entre(j.optInt("transVis", 0), 0,
                    Video.NOMBRES_TRANSICION_VISUAL.length - 1);
            vdTransVisDur = entre(j.optInt("transVisDur", 1), 0,
                    Video.NOMBRES_DURACION_TRANSICION.length - 1);
            vdLigero = entre(j.optInt("ligero", vdLigero), 0, Video.NOMBRES_LIGERO.length - 1);
            if (j.has("ligeroAuto")) {
                vdLigeroAuto = j.optBoolean("ligeroAuto", vdLigeroAuto);
            } else if (vdLigero > 0) {
                vdLigeroAuto = false; // un proyecto de la versión 0.8 con un modo ligero elegido
            }
            vdFiltro = entre(j.optInt("filtro", 0), 0, Video.NOMBRES_FILTRO.length - 1);
            vdVineta = entre(j.optInt("vineta", 0), 0, Video.NOMBRES_VINETA.length - 1);
            vdNombreSalida = comoPlantilla ? "Video con audio"
                    : j.optString("nombreSalida", "Video con audio");
            vdProyecto = (comoPlantilla || AUTOGUARDADO.equals(nombre)) ? "" : nombre;
            vdAudioPcm = null;
            final String audioTxt = j.optString("audioUri", "");
            final String audioNombre = j.optString("audioNombre", "audio");
            final double fragIni = j.optDouble("fragIni", 0);
            final double fragFin = j.optDouble("fragFin", 0);
            Uri audio = audioTxt.isEmpty() ? null : Uri.parse(audioTxt);
            if (audio != null && legible(audio)) {
                final Uri audioUri = audio;
                final File pcm = cache("video_audio.pcm");
                vdAudioUri = audioUri;
                prepararAudio(audioUri, audioNombre, pcm, marcos -> {
                    vdFijarAudio(audioNombre, pcm, marcos);
                    vdFragmentoDeProyecto(fragIni, fragFin,
                            () -> alAbrirProyecto(nombre, comoPlantilla, faltan[0], false));
                }, this::volverAlMenuFunciones);
            } else {
                vdAudioUri = null;
                alAbrirProyecto(nombre, comoPlantilla, faltan[0], true);
            }
        } catch (Exception e) {
            aviso("No pude abrir el proyecto. " + textoError(e));
        }
    }

    private void alAbrirProyecto(String nombre, boolean comoPlantilla, int faltan, boolean sinAudio) {
        if (comoPlantilla) plantillaPantalla(nombre);
        else proyectoAbierto(nombre, faltan, sinAudio);
    }

    // ----- Plantillas: un proyecto guardado con otras imágenes -----
    // Idea de una persona de la comunidad que se identifica con una carita sonriente.

    private String resumenImagenPlantilla(int i, Video.Imagen im) {
        StringBuilder t = new StringBuilder("Imagen " + (i + 1) + " de " + vdImagenes.size() + ": "
                + im.nombre + ".");
        if (!legible(im.uri)) t.append(" Este archivo ya no está disponible: cámbiala por otra.");
        String r = im.rotulo == null ? "" : im.rotulo.trim();
        if (!r.isEmpty()) {
            if (r.length() > 60) r = r.substring(0, 60) + "...";
            t.append(" Texto: ").append(r).append(".");
        }
        if (im.zoom == 1) t.append(" Zoom: acercar.");
        else if (im.zoom == 2) t.append(" Zoom: alejar.");
        if (vdPersonal) {
            int s = vdSegDe(i);
            t.append(" Dura ").append(s).append(s == 1 ? " segundo." : " segundos.");
        }
        t.append(" Toca para cambiarla por otra.");
        return t.toString();
    }

    private void plantillaPantalla(final String nombre) {
        nuevaPantalla("Plantilla " + nombre, () -> mostrarProyecto(nombre));
        final Runnable aqui = () -> plantillaPantalla(nombre);
        final int n = vdImagenes.size();
        int faltan = 0;
        for (Video.Imagen im : vdImagenes) {
            if (!legible(im.uri)) faltan++;
        }
        String t = "Plantilla " + nombre + ": " + n + (n == 1 ? " imagen." : " imágenes.")
                + " Cambia las imágenes por otras. Se conservan el audio, el orden, las duraciones, "
                + "el zoom, el texto con su estilo y su animación, los sonidos, las transiciones, "
                + "los filtros y el formato. La plantilla original no se modifica.";
        if (vdAudioPcm == null) {
            t += " El audio de la plantilla ya no está disponible: lo elegirás en el siguiente paso.";
        }
        texto(t);
        guia(t);
        if (n == 0) {
            texto("Esta plantilla no tiene imágenes.");
            boton("Volver al proyecto", () -> mostrarProyecto(nombre));
            return;
        }
        boton("Cambiar todas las imágenes, en orden", () ->
                elegirOrigenImagenes(uris -> plantillaReemplazar(0, uris, aqui)));
        texto("O cambia una sola imagen. Si eliges varias, reemplazan también las que siguen.");
        for (int i = 0; i < n; i++) {
            final int idx = i;
            boton(resumenImagenPlantilla(i, vdImagenes.get(i)), () ->
                    elegirOrigenImagenes(uris -> plantillaReemplazar(idx, uris, aqui)));
        }
        if (faltan > 0) {
            texto("Todavía faltan " + faltan + (faltan == 1 ? " imagen" : " imágenes")
                    + " por cambiar: sus archivos ya no están disponibles. Cámbialas para continuar.");
        } else {
            boton("Seguir: revisar el video y crearlo", () ->
                    empezar(this::vdPasoAudio, this::vdManual));
        }
        boton("Volver al proyecto", () -> mostrarProyecto(nombre));
    }

    /** Cambia las imágenes de la plantilla a partir de la posición desde, y conserva sus ajustes. */
    private void plantillaReemplazar(final int desde, List<Uri> uris, final Runnable luego) {
        final int usar = Math.min(vdImagenes.size() - desde, uris.size());
        final int sobran = uris.size() - usar;
        if (usar <= 0) {
            luego.run();
            return;
        }
        final Video.Imagen[] nuevas = new Video.Imagen[usar];
        for (int k = 0; k < usar; k++) {
            Video.Imagen im = new Video.Imagen();
            im.uri = uris.get(k);
            im.nombre = nombreDe(im.uri);
            nuevas[k] = im;
        }
        trabajar("Revisando las imágenes",
                "Estoy comprobando el tamaño y el enfoque de cada imagen. Mantén la aplicación "
                        + "abierta.",
                (p, c) -> {
                    for (int k = 0; k < nuevas.length; k++) {
                        if (c.si()) throw new Audio.Cancelacion();
                        Video.analizar(this, nuevas[k]);
                        p.porcentaje((k + 1) * 100 / nuevas.length);
                    }
                },
                () -> {
                    for (int k = 0; k < usar; k++) {
                        Video.Imagen viejo = vdImagenes.get(desde + k);
                        Video.Imagen nueva = nuevas[k];
                        viejo.uri = nueva.uri;
                        viejo.nombre = nueva.nombre;
                        viejo.ancho = nueva.ancho;
                        viejo.alto = nueva.alto;
                        viejo.nitidez = nueva.nitidez;
                        viejo.descripcion = "";
                    }
                    luego.run();
                    String m = "Cambié " + usar + (usar == 1 ? " imagen." : " imágenes.");
                    if (sobran > 0) {
                        m += " Elegiste " + sobran + (sobran == 1 ? " imagen de más y no la usé"
                                : " imágenes de más y no las usé")
                                + ", porque la plantilla no tiene más lugares.";
                    }
                    aviso(m);
                    guia(m);
                },
                luego);
    }

    private void proyectoAbierto(String nombre, int imagenesFaltan, boolean sinAudio) {
        StringBuilder m = new StringBuilder(AUTOGUARDADO.equals(nombre)
                ? "Recuperé tu último trabajo de video." : "Proyecto " + nombre + " abierto.");
        if (sinAudio) m.append(" El audio ya no está disponible: elígelo otra vez.");
        if (imagenesFaltan > 0) {
            m.append(" ").append(imagenesFaltan)
                    .append(imagenesFaltan == 1 ? " imagen ya no está disponible y se quitó."
                            : " imágenes ya no están disponibles y se quitaron.");
        }
        final String mensaje = m.toString();
        if (!asistente()) {
            vdManual();
        } else if (sinAudio) {
            vdPasoAudio();
        } else if (vdImagenes.isEmpty()) {
            vdPasoImagenes();
        } else {
            vdPasoExportar();
        }
        aviso(mensaje);
        guia(mensaje);
    }

    // =====================================================================
    // ACTUALIZACIONES
    // =====================================================================

    private String versionName() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return pi.versionName;
        } catch (Exception e) {
            return "desconocida";
        }
    }

    private long versionCode() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return pi.getLongVersionCode();
        } catch (Exception e) {
            return 0;
        }
    }

    private boolean actualizacionAutoIntentada;

    private void programarBusquedaActualizaciones() {
        if (actualizacionAutoIntentada || !prefs.getBoolean("actualizar_al_iniciar", true)) return;
        if (System.currentTimeMillis() - prefs.getLong("ultima_busqueda_actualizaciones", 0) < 24L * 60 * 60 * 1000) return;
        if (getIntent() != null && (Intent.ACTION_SEND.equals(getIntent().getAction()) || Intent.ACTION_SEND_MULTIPLE.equals(getIntent().getAction()))) return;
        if (isFinishing() || isDestroyed() || !hasWindowFocus()) return;
        actualizacionAutoIntentada = true;
        consultarActualizaciones(true, pantallaId);
    }

    private void buscarActualizaciones() {
        nuevaPantalla("Actualizaciones", this::mostrarConfiguracion);
        texto("Consultando el manifiesto de la versión estable de Estudio Pro Company...");
        boton("Volver a Configuración", this::mostrarConfiguracion);
        consultarActualizaciones(false, pantallaId);
    }

    private void consultarActualizaciones(final boolean silenciosa, final int pantallaConsultada) {
        Thread hilo = new Thread(() -> {
            ActualizadorApp.Release release = null;
            String error = null;
            try { release = ActualizadorApp.fetchLatest(); }
            catch (Exception e) { error = textoError(e); }
            final ActualizadorApp.Release resultado = release;
            final String fallo = error;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (!silenciosa && pantallaConsultada != pantallaId) return;
                if (fallo != null) {
                    if (silenciosa) return;
                    nuevaPantalla("No se pudieron buscar actualizaciones", this::mostrarConfiguracion);
                    texto("No pude consultar el servidor de actualizaciones. Revisa tu conexión e inténtalo de nuevo. " + fallo);
                    boton("Intentar de nuevo", this::buscarActualizaciones);
                    boton("Volver a Configuración", this::mostrarConfiguracion);
                    return;
                }
                prefs.edit().putLong("ultima_busqueda_actualizaciones", System.currentTimeMillis()).apply();
                if (resultado.versionCode <= versionCode()) {
                    if (silenciosa) return;
                    nuevaPantalla("Actualizaciones", this::mostrarConfiguracion);
                    texto("Tu aplicación está al día. Versión " + versionName() + ".");
                    boton("Buscar otra vez", this::buscarActualizaciones);
                    boton("Volver a Configuración", this::mostrarConfiguracion);
                    return;
                }
                if (silenciosa) mostrarAvisoActualizacion(resultado);
                else mostrarDetallesActualizacion(resultado);
            });
        }, "estudio-update-check");
        hilo.setDaemon(true);
        hilo.start();
    }

    private String descripcionActualizacion(ActualizadorApp.Release release) {
        StringBuilder message = new StringBuilder("Disponible Estudio Pro Company ")
                .append(release.versionName).append(" (código ").append(release.versionCode)
                .append("). Tu versión: ").append(versionName()).append(".");
        if (!release.notes.isEmpty()) message.append("\n\nNovedades: ").append(release.notes);
        message.append("\n\nLa APK se descargará con conexión segura y se comprobarán su SHA-256, paquete y certificado. Android abrirá el instalador para que confirmes la actualización.");
        return message.toString();
    }

    private void mostrarAvisoActualizacion(ActualizadorApp.Release release) {
        if (!hasWindowFocus() || isFinishing() || isDestroyed()) return;
        new AlertDialog.Builder(this).setTitle("Hay una actualización disponible")
                .setMessage(descripcionActualizacion(release))
                .setNegativeButton("Después", null)
                .setPositiveButton("Descargar e instalar", (d,w) -> prepararActualizacion(release))
                .show();
    }

    private void mostrarDetallesActualizacion(ActualizadorApp.Release release) {
        nuevaPantalla("Actualización disponible", this::mostrarConfiguracion);
        texto(descripcionActualizacion(release));
        boton("Descargar e instalar actualización", () -> prepararActualizacion(release));
        boton("Abrir página de versiones", () -> abrir("https://github.com/isaitduran8-star/EstudioProCompany/releases"));
        boton("Volver a Configuración", this::mostrarConfiguracion);
    }

    private void prepararActualizacion(ActualizadorApp.Release release) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(this).setTitle("Permite instalar la actualización")
                    .setMessage("Android requiere que autorices a Estudio Pro Company a solicitar la instalación de APK descargadas fuera de Play Store. Se abrirá el ajuste del teléfono; activa el permiso y regresa para volver a tocar «Descargar e instalar actualización».")
                    .setNegativeButton("Ahora no", null)
                    .setPositiveButton("Abrir ajuste de Android", (d,w) -> {
                        try { startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName()))); }
                        catch (Exception e) { aviso("No pude abrir el permiso de instalación. Busca «Instalar aplicaciones desconocidas» en los ajustes de Android."); }
                    }).show();
            return;
        }
        File[] apk = {null};
        trabajar("Descargando actualización", "La descarga se verifica antes de instalarse. Puedes cancelarla; aún no se instalará hasta que Android solicite confirmación.",
                (p,c) -> { apk[0] = ActualizadorApp.download(this, release, p::porcentaje, c::si); },
                () -> {
                    try {
                        ActualizadorApp.install(this, apk[0]);
                        texto("APK verificada. Android abrirá ahora el instalador; confirma allí para completar la actualización.");
                    } catch (Exception e) {
                        mostrarError("No se pudo iniciar el instalador de Android. " + textoError(e), this::mostrarConfiguracion);
                    } finally { if (apk[0] != null) apk[0].delete(); }
                },
                () -> { if (apk[0] != null) apk[0].delete(); mostrarConfiguracion(); });
    }

    // =====================================================================
    // VERSIÓN 1.1: RECORTAR AUDIOS, UNIR AUDIOS Y CAMBIAR LA VELOCIDAD
    // =====================================================================

    private static final int PEDIDO_RECORTE = 13;
    private static final int PEDIDO_UNIR_AUDIOS = 14;
    private static final int PEDIDO_VELOCIDAD = 15;

    /** Reproduce unos segundos de un audio de trabajo y avisa en estado cómo va. */
    private void escucharPcm(final File pcm, final long desdeMarco, final int segundos,
            final TextView estado, final String escuchando, final String terminado) {
        final Button button = botonUltimoToque();
        final String buttonLabel = button == null ? null : button.getText().toString();
        if (button != null && pista != null && pistaControl == button && !pistaTermino) {
            if (pista.getPlayState() == AudioTrack.PLAYSTATE_PLAYING) {
                pista.pause(); button.setText(pistaTextoBase == null ? "Reproducir" : pistaTextoBase);
                estado.setText("Vista previa en pausa.");
            } else {
                pista.play(); button.setText("Pausar"); estado.setText(escuchando);
            }
            return;
        }
        detenerVista();
        if (tts != null) tts.stop();
        final int id = pantallaId;
        estado.setText("Preparando el audio para escucharlo.");
        if (button != null) button.setText("Preparando vista previa…");
        new Thread(() -> {
            short[] datos = null;
            String error = null;
            try { datos = Audio.tramo(pcm, desdeMarco, segundos); }
            catch (Throwable e) { error = textoError(e); }
            final short[] d = datos;
            final String falla = error;
            runOnUiThread(() -> {
                if (id != pantallaId) return;
                if (falla != null) {
                    estado.setText(falla);
                    if (button != null) button.setText("Reproducir");
                    return;
                }
                estado.setText(escuchando);
                pistaEstado = estado; pistaTextoActivo = escuchando;
                pistaTextoPausa = "Vista previa en pausa."; pistaTextoTerminado = terminado;
                reproducir(d, () -> { if (id == pantallaId) estado.setText(terminado); });
                if (button != null) { pistaControl = button; pistaTextoBase = buttonLabel; button.setText("Pausar"); }
            });
        }).start();
    }

    // =====================================================================
    // RECORTAR UN AUDIO POR TIEMPO
    // =====================================================================

    private String rcNombre;
    private File rcOrig; // el audio entero, tal como se leyó; no se cambia
    private long rcOrigMarcos;
    private File rcPcm; // el audio con el corte aplicado
    private long rcMarcos;
    private boolean rcAplicado = false;
    private int rcModo = 0; // 0 conservar solo un tramo, 1 quitar un tramo
    private int rcFormato = 0;
    private String rcNombreSalida = "Audio recortado";
    private final Frag rcFrag = new Frag();

    private void rcCargar(final Uri u, final String nombre, final Runnable alTerminar,
            final Runnable atras) {
        final File pcm = cache("recorte_orig.pcm");
        prepararAudio(u, nombre, pcm, marcos -> {
            rcNombre = nombre;
            rcOrig = pcm;
            rcOrigMarcos = marcos;
            rcPcm = pcm;
            rcMarcos = marcos;
            rcAplicado = false;
            rcModo = 0;
            rcFrag.nuevo(pcm, marcos);
            String base = sinExtension(nombre);
            rcNombreSalida = base.isEmpty() ? "Audio recortado" : base + " recortado";
            alTerminar.run();
        }, atras);
    }

    private void rcBloqueAudio(final Runnable refrescar) {
        boolean hay = rcOrig != null;
        if (hay) {
            texto("Audio: " + rcNombre + ". Dura " + duracion(rcOrigMarcos) + ".");
        } else {
            texto("Todavía no elegiste el audio.");
        }
        boton(hay ? "Cambiar el audio" : "Elegir el audio", () ->
                elegirArchivo(PEDIDO_RECORTE, "audio/*", false, uris ->
                        rcCargar(uris.get(0), nombreDe(uris.get(0)), refrescar, refrescar)));
    }

    private String rcTextoModo() {
        if (rcModo == 0) {
            return "Se conserva solo el tramo que marques, entre Desde y Hasta. Se quita lo que hay "
                    + "antes y lo que hay después. Si dejas Hasta vacío, se conserva hasta el final.";
        }
        return "Se quita el tramo que marques, entre Desde y Hasta, y se unen lo que había antes y "
                + "lo que había después. Sirve para quitar una tos, un error o una parte que "
                + "sobra en medio.";
    }

    private String rcEstado() {
        if (!rcAplicado) {
            return "Todavía no aplicaste ningún corte. El audio dura " + duracion(rcOrigMarcos) + ".";
        }
        return "Corte aplicado. El audio ahora dura " + duracion(rcMarcos) + ". El original dura "
                + duracion(rcOrigMarcos) + ".";
    }

    /**
     * Lee los dos cuadros de tiempo del recorte. Devuelve {inicio, fin} en marcos, o null si hay algo
     * mal, y en ese caso lo explica en estado. Acepta decimales, por ejemplo 0:12,5.
     */
    private long[] rcLeerTramo(String sDesde, String sHasta, TextView estado) {
        double total = rcOrigMarcos / (double) Audio.HZ;
        double desde = 0;
        if (sDesde != null && !sDesde.trim().isEmpty()) {
            desde = leerTiempo(sDesde);
            if (desde < 0) {
                estado.setText("No entendí el tiempo " + sDesde.trim() + ". Escríbelo como minutos y "
                        + "segundos, por ejemplo 1:05, o con decimales, por ejemplo 0:12,5.");
                return null;
            }
        }
        double hasta = total;
        if (sHasta != null && !sHasta.trim().isEmpty()) {
            hasta = leerTiempo(sHasta);
            if (hasta < 0) {
                estado.setText("No entendí el tiempo " + sHasta.trim() + ". Escríbelo como minutos y "
                        + "segundos, por ejemplo 1:35, o déjalo vacío para llegar al final.");
                return null;
            }
        }
        if (hasta > total) hasta = total;
        if (desde >= total) {
            estado.setText("El audio dura " + textoDuracion(Math.round(total)) + ", así que el tramo "
                    + "no puede empezar en " + sDesde.trim() + ".");
            return null;
        }
        if (hasta - desde < 0.05) {
            estado.setText("El tramo tiene que durar al menos una veinteava de segundo. Revisa que "
                    + "Hasta sea mayor que Desde.");
            return null;
        }
        return new long[] {Math.round(desde * Audio.HZ), Math.round(hasta * Audio.HZ)};
    }

    private void rcBloqueTramo(final Runnable refrescar) {
        if (rcOrig == null) return;
        final TextView explica = texto(rcTextoModo());
        ciclo("Qué hacer", new String[] {"Conservar solo un tramo", "Quitar un tramo"},
                () -> rcModo, v -> {
                    rcModo = v;
                    explica.setText(rcTextoModo());
                });
        texto("Escribe los tiempos en minutos y segundos, por ejemplo 1:05. Para más precisión usa "
                + "decimales: 0:12,5 son doce segundos y medio.");
        final TextView estado = texto(rcEstado());
        estado.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        final EditText desde = campoNombre("Desde (minutos:segundos, vacío para el principio)",
                rcFrag.textoIni);
        final EditText hasta = campoNombre("Hasta (minutos:segundos, vacío para el final)",
                rcFrag.textoFin);
        boton("Escuchar el tramo marcado", () -> {
            long[] r = rcLeerTramo(desde.getText().toString(), hasta.getText().toString(), estado);
            if (r != null) fragEscuchar(rcFrag, estado, r[0], r[1], false);
        });
        boton("Escuchar el final del tramo marcado", () -> {
            long[] r = rcLeerTramo(desde.getText().toString(), hasta.getText().toString(), estado);
            if (r != null) fragEscuchar(rcFrag, estado, r[0], r[1], true);
        });
        boton("Escuchar cómo queda el empalme si quito el tramo", () -> {
            final long[] r = rcLeerTramo(desde.getText().toString(), hasta.getText().toString(),
                    estado);
            if (r == null) return;
            detenerVista();
            if (tts != null) tts.stop();
            final int id = pantallaId;
            estado.setText("Preparando el empalme.");
            new Thread(() -> {
                short[] datos = null;
                String error = null;
                try {
                    datos = Edicion.vistaEmpalme(rcOrig, r[0], r[1], 5);
                } catch (Throwable e) {
                    error = textoError(e);
                }
                final short[] d = datos;
                final String falla = error;
                runOnUiThread(() -> {
                    if (id != pantallaId) return;
                    if (falla != null) {
                        estado.setText(falla);
                        return;
                    }
                    estado.setText("Escuchando hasta 5 segundos de antes del corte y hasta 5 de "
                            + "después, unidos.");
                    reproducir(d, () -> {
                        if (id != pantallaId) return;
                        estado.setText("Terminó el empalme. Si no suena bien, cambia los tiempos.");
                    });
                });
            }).start();
        });
        boton("Aplicar el corte", () -> {
            long[] r = rcLeerTramo(desde.getText().toString(), hasta.getText().toString(), estado);
            if (r == null) return;
            rcFrag.textoIni = desde.getText().toString();
            rcFrag.textoFin = hasta.getText().toString();
            final long ini = r[0];
            final long fin = r[1];
            final boolean quitar = rcModo == 1;
            if (!quitar && ini <= 0 && fin >= rcOrigMarcos) {
                estado.setText("Ese tramo es todo el audio, así que no hay nada que recortar.");
                return;
            }
            if (quitar && ini <= 0 && fin >= rcOrigMarcos) {
                estado.setText("Ese tramo es todo el audio: si lo quito no quedaría nada.");
                return;
            }
            final File destino = cache("recorte_res.pcm");
            trabajar(quitar ? "Quitando el tramo" : "Recortando el audio",
                    "Estoy cortando el audio. Mantén la aplicación abierta.",
                    (p, c) -> {
                        if (quitar) Edicion.quitarTramo(rcOrig, destino, ini, fin, p, c);
                        else Audio.recortarPcm(rcOrig, destino, ini, fin, p, c);
                    },
                    () -> {
                        rcPcm = destino;
                        rcMarcos = destino.length() / Audio.BYTES_MARCO;
                        rcAplicado = true;
                        refrescar.run();
                        String m = (quitar ? "Listo. Quité el tramo de " + formatoTiempo(ini) + " a "
                                + formatoTiempo(fin) + "." : "Listo. Conservé el tramo de "
                                + formatoTiempo(ini) + " a " + formatoTiempo(fin) + ".")
                                + " El audio ahora dura " + duracion(rcMarcos) + ".";
                        aviso(m);
                        guia(m);
                    }, refrescar);
        });
        if (rcAplicado) {
            boton("Escuchar el principio del resultado", () ->
                    escucharPcm(rcPcm, 0, 20, estado, "Escuchando el principio del resultado.",
                            "Terminó. El resultado dura " + duracion(rcMarcos) + "."));
            boton("Escuchar el final del resultado", () ->
                    escucharPcm(rcPcm, Math.max(0, rcMarcos - 10L * Audio.HZ), 10, estado,
                            "Escuchando el final del resultado.",
                            "Terminó. El resultado dura " + duracion(rcMarcos) + "."));
            boton("Deshacer el corte y volver al audio entero", () -> {
                rcPcm = rcOrig;
                rcMarcos = rcOrigMarcos;
                rcAplicado = false;
                aviso("Volviste al audio entero.");
                refrescar.run();
            });
        }
    }

    private void rcBloqueGuardar(final Runnable volverAqui) {
        if (!rcAplicado) {
            texto("Primero aplica el corte, en el paso anterior o en la sección Tramo.");
            return;
        }
        texto("El audio recortado dura " + duracion(rcMarcos) + ".");
        final EditText nombre = campoNombre("Nombre del archivo", rcNombreSalida);
        ciclo("Formato", new String[] {"M4A, recomendado: pesa poco y suena bien",
                "WAV, sin compresión: pesa mucho"}, () -> rcFormato, v -> rcFormato = v);
        boton("Guardar el audio recortado", () -> {
            rcNombreSalida = nombre.getText().toString();
            rcExportar(volverAqui);
        });
    }

    private void rcExportar(final Runnable volverAqui) {
        final boolean wav = rcFormato == 1;
        final String nombre = nombreArchivo(rcNombreSalida, "Audio recortado")
                + (wav ? ".wav" : ".m4a");
        final String mime = wav ? "audio/x-wav" : "audio/mp4";
        final File tmp = cache(wav ? "recorte_salida.wav" : "recorte_salida.m4a");
        final File pcm = rcPcm;
        final Uri[] resultado = new Uri[1];
        trabajar("Guardando el audio recortado",
                "Estoy guardando tu audio. Mantén la aplicación abierta.",
                (p, c) -> {
                    try {
                        tmp.delete();
                        if (wav) Audio.pcmAWav(pcm, tmp, escalar(p, 0, 95), c);
                        else Audio.pcmAM4a(pcm, tmp, escalar(p, 0, 95), c);
                        resultado[0] = Audio.guardar(this, tmp, nombre, mime, false);
                    } finally {
                        tmp.delete();
                    }
                },
                () -> rcResultado(resultado[0], nombre, mime), volverAqui);
    }

    private void rcResultado(final Uri uri, String nombre, final String mime) {
        final String guardado = Audio.nombreGuardado(this, uri, nombre);
        ultimaMezclaUri = uri;
        ultimaMezclaNombre = guardado;
        nuevaPantalla("Audio guardado", this::volverAlMenuFunciones);
        String t = "Tu audio se guardó en la carpeta Música, dentro de la carpeta " + Audio.CARPETA
                + ", con el nombre " + guardado + ".";
        texto(t);
        guia("Listo. " + t);
        boton("Reproducir el audio", () -> abrirArchivo(uri, mime));
        boton("Compartir el audio", () -> compartir(uri, mime));
        boton("Crear un video con este audio", () -> vdUsarAudioExistente(uri, guardado));
        boton("Hacer otro corte al mismo audio entero", () -> {
            rcPcm = rcOrig;
            rcMarcos = rcOrigMarcos;
            rcAplicado = false;
            empezar(this::rcPasoTramo, this::rcManual);
        });
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void rcInicio() {
        nuevaPantalla("Recortar un audio por tiempo", this::volverAlMenuFunciones);
        String t = "Vamos a recortar un audio por tiempo. Puedes conservar solo un tramo, por ejemplo "
                + "el estribillo de una canción, o quitar un tramo, por ejemplo una tos en medio de "
                + "una grabación. Escribes dónde empieza y dónde termina, en minutos y segundos, "
                + "con decimales si quieres más precisión. Puedes escuchar el tramo y el empalme "
                + "antes de aplicar el corte. Te guiaré en tres pasos: el audio, el corte y guardar.";
        texto(t);
        guia(t);
        boton("Comenzar", this::rcPasoAudio);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void rcPasoAudio() {
        nuevaPantalla("Paso 1: el audio", this::rcInicio);
        String t = "Elige el audio que quieres recortar. Puede ser MP3, M4A, WAV u otros formatos, o "
                + "el sonido de un video.";
        texto(t);
        guia(t);
        rcBloqueAudio(this::rcPasoAudio);
        if (rcOrig != null) boton("Siguiente: marcar el corte", this::rcPasoTramo);
        boton("Atrás", this::rcInicio);
    }

    private void rcPasoTramo() {
        nuevaPantalla("Paso 2: el corte", this::rcPasoAudio);
        String t = "Elige si conservas un tramo o lo quitas, escribe dónde empieza y dónde termina, "
                + "y escúchalo. Cuando suene bien, aplica el corte.";
        texto(t);
        guia(t);
        rcBloqueTramo(this::rcPasoTramo);
        if (rcAplicado) boton("Siguiente: guardar", this::rcPasoGuardar);
        boton("Atrás", this::rcPasoAudio);
    }

    private void rcPasoGuardar() {
        nuevaPantalla("Paso 3: guardar", this::rcPasoTramo);
        String t = "Último paso. Elige el nombre y el formato, y guarda el audio recortado.";
        texto(t);
        guia(t);
        rcBloqueGuardar(this::rcPasoGuardar);
        boton("Atrás", this::rcPasoTramo);
    }

    private void rcManual() {
        nuevaPantalla("Recortar un audio, modo manual", this::volverAlMenuFunciones);
        texto("En modo manual tienes todas las opciones en esta pantalla, sin pasos guiados.");
        encabezado("Audio");
        rcBloqueAudio(this::rcManual);
        if (rcOrig == null) {
            texto("Cuando elijas el audio, aparecerán los demás ajustes.");
            boton("Volver al menú", this::volverAlMenuFunciones);
            return;
        }
        encabezado("Tramo");
        rcBloqueTramo(this::rcManual);
        encabezado("Guardar");
        rcBloqueGuardar(this::rcManual);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    // =====================================================================
    // UNIR AUDIOS
    // =====================================================================

    /** Un audio de la lista para unir, ya leído a un archivo de trabajo. */
    private static final class UaClip {
        String nombre;
        File pcm;
        long marcos;
    }

    private static final int UA_MAX = 30;
    private static final String[] UA_PAUSAS_TXT = {"Sin pausa: uno pegado al otro",
        "Pausa de medio segundo entre audios", "Pausa de 1 segundo entre audios",
        "Pausa de 2 segundos entre audios"};
    private static final double[] UA_PAUSAS = {0, 0.5, 1, 2};

    private final ArrayList<UaClip> uaClips = new ArrayList<>();
    private int uaPausa = 0;
    private int uaFormato = 0;
    private int uaContador = 0;
    private String uaNombreSalida = "Audios unidos";

    private void uaReiniciar() {
        for (UaClip c : uaClips) c.pcm.delete();
        uaClips.clear();
        uaNombreSalida = "Audios unidos";
    }

    private long uaTotalMarcos() {
        long t = 0;
        for (UaClip c : uaClips) t += c.marcos;
        return t;
    }

    private void uaBloqueAudios(final Runnable refrescar) {
        int n = uaClips.size();
        if (n == 0) {
            texto("Todavía no elegiste audios. Elige dos o más; se unirán uno detrás de otro, en el "
                    + "orden que quieras.");
        } else {
            texto("Tienes " + n + (n == 1 ? " audio" : " audios") + ", que duran juntos "
                    + duracion(uaTotalMarcos()) + ". Se unirán en este orden. Toca uno para "
                    + "escucharlo, moverlo o quitarlo.");
        }
        boton(n == 0 ? "Elegir audios" : "Agregar más audios", () -> {
            if (uaClips.size() >= UA_MAX) {
                aviso("Ya tienes " + UA_MAX + " audios, que es el máximo. Quita alguno para agregar más.");
                return;
            }
            elegirArchivo(PEDIDO_UNIR_AUDIOS, "audio/*", true, uris -> uaAgregar(uris, refrescar));
        });
        for (int i = 0; i < n; i++) {
            final int idx = i;
            UaClip c = uaClips.get(i);
            boton("Audio " + (i + 1) + " de " + n + ": " + c.nombre + ", dura " + duracion(c.marcos),
                    () -> uaOpciones(idx, refrescar));
        }
    }

    private void uaAgregar(final List<Uri> uris, final Runnable refrescar) {
        final int hueco = UA_MAX - uaClips.size();
        if (hueco <= 0) {
            aviso("Ya tienes " + UA_MAX + " audios, que es el máximo.");
            refrescar.run();
            return;
        }
        final List<Uri> lista = uris.size() > hueco ? new ArrayList<>(uris.subList(0, hueco)) : uris;
        final List<UaClip> nuevos = new ArrayList<>();
        final List<String> fallas = new ArrayList<>();
        trabajar("Preparando los audios",
                "Estoy leyendo cada audio. Mantén la aplicación abierta hasta que termine.",
                (p, c) -> {
                    int k = 0;
                    for (Uri u : lista) {
                        if (c.si()) {
                            for (UaClip x : nuevos) x.pcm.delete();
                            throw new Audio.Cancelacion();
                        }
                        String nombre = nombreDe(u);
                        File f = cache("unir_audio_" + (uaContador++) + ".pcm");
                        try {
                            Audio.decodificar(this, u, f,
                                    escalar(p, k * 100 / lista.size(), (k + 1) * 100 / lista.size()), c);
                            UaClip a = new UaClip();
                            a.nombre = nombre;
                            a.pcm = f;
                            a.marcos = f.length() / Audio.BYTES_MARCO;
                            if (a.marcos <= 0) {
                                f.delete();
                                fallas.add(nombre + " no tiene audio.");
                            } else {
                                nuevos.add(a);
                            }
                        } catch (Audio.Cancelacion e) {
                            f.delete();
                            for (UaClip x : nuevos) x.pcm.delete();
                            throw e;
                        } catch (Exception e) {
                            f.delete();
                            fallas.add("No pude leer " + nombre + ". " + textoError(e));
                        }
                        k++;
                    }
                },
                () -> {
                    uaClips.addAll(nuevos);
                    refrescar.run();
                    String m = "Agregué " + nuevos.size() + (nuevos.size() == 1 ? " audio." : " audios.");
                    if (uris.size() > lista.size()) {
                        m += " Solo caben " + UA_MAX + " audios, así que los demás no se agregaron.";
                    }
                    if (!fallas.isEmpty()) m += " " + String.join(" ", fallas);
                    aviso(m);
                    guia(m);
                },
                refrescar);
    }

    private void uaOpciones(final int idx, final Runnable regreso) {
        final UaClip c = uaClips.get(idx);
        nuevaPantalla("Audio " + (idx + 1) + " de " + uaClips.size(), regreso);
        texto("Archivo: " + c.nombre + ". Dura " + duracion(c.marcos) + ".");
        final TextView estado = texto("");
        estado.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        boton("Escuchar el principio de este audio", () ->
                escucharPcm(c.pcm, 0, 15, estado, "Escuchando los primeros 15 segundos.",
                        "Terminó."));
        if (idx > 0) {
            boton("Moverlo antes, al lugar " + idx, () -> {
                Collections.swap(uaClips, idx, idx - 1);
                uaOpciones(idx - 1, regreso);
            });
        }
        if (idx < uaClips.size() - 1) {
            boton("Moverlo después, al lugar " + (idx + 2), () -> {
                Collections.swap(uaClips, idx, idx + 1);
                uaOpciones(idx + 1, regreso);
            });
        }
        boton("Quitar este audio de la lista", () -> {
            c.pcm.delete();
            uaClips.remove(idx);
            regreso.run();
        });
        boton("Volver", regreso);
    }

    private void uaBloqueGuardar(final Runnable volverAqui) {
        if (uaClips.size() < 2) {
            texto("Elige al menos dos audios para poder unirlos.");
            return;
        }
        long estimate=uaTotalMarcos()+Math.round(UA_PAUSAS[uaPausa]*(uaClips.size()-1)*Audio.HZ)-Math.min(UA_CROSSFADE_MS[uaCrossfade]*Audio.HZ/1000,uaTotalMarcos()/(2*Math.max(1,uaClips.size()-1)))*(uaClips.size()-1);
        texto("Se unirán " + uaClips.size() + " audios, duración aproximada " + duracion(Math.max(0,estimate)) + ". El fundido cruzado reemplaza la pausa si está activado.");
        ciclo("Pausa", UA_PAUSAS_TXT, () -> uaPausa, v -> uaPausa = v);
        ciclo("Fundido cruzado entre audios",UA_CROSSFADE_TXT,()->uaCrossfade,v->uaCrossfade=v);
        final EditText nombre = campoNombre("Nombre del archivo", uaNombreSalida);
        ciclo("Formato", new String[] {"M4A, recomendado: pesa poco y suena bien",
                "WAV, sin compresión: pesa mucho"}, () -> uaFormato, v -> uaFormato = v);
        boton("Escuchar la unión antes de exportar",()->uaPrevisualizar(volverAqui));
        boton("Unir y guardar el audio", () -> {
            uaNombreSalida = nombre.getText().toString();
            uaExportar(volverAqui);
        });
    }

    private void uaPrevisualizar(Runnable back){final List<File> files=new ArrayList<>();for(UaClip clip:uaClips)files.add(clip.pcm);final double pause=uaCrossfade>0?0:UA_PAUSAS[uaPausa];final long crossfade=UA_CROSSFADE_MS[uaCrossfade];final File pcm=cache("join_preview.pcm"),wav=cache("join_preview.wav");trabajar("Preparando vista previa de unión","Voy a ensamblar los audios en el orden elegido para que escuches el resultado antes de exportar.",(p,c)->{try{if(crossfade>0)Edicion.unirFundido(files,crossfade,pcm,escalar(p,0,70),c);else Edicion.unir(files,pause,pcm,escalar(p,0,70),c);Audio.pcmAWav(pcm,wav,escalar(p,70,99),c);}finally{pcm.delete();}},()->reproducirArchivoEnApp(Uri.fromFile(wav),"audio/x-wav",()->{wav.delete();back.run();}),()->{pcm.delete();wav.delete();back.run();});}

    private void uaExportar(final Runnable volverAqui) {
        final boolean wav = uaFormato == 1;
        final String nombre = nombreArchivo(uaNombreSalida, "Audios unidos") + (wav ? ".wav" : ".m4a");
        final String mime = wav ? "audio/x-wav" : "audio/mp4";
        final List<File> archivos = new ArrayList<>();
        for (UaClip c : uaClips) archivos.add(c.pcm);
        final double pausa = uaCrossfade>0?0:UA_PAUSAS[uaPausa];
        final long crossfade=UA_CROSSFADE_MS[uaCrossfade];
        final File unido = cache("unir_salida.pcm");
        final File tmp = cache(wav ? "unir_salida.wav" : "unir_salida.m4a");
        final Uri[] resultado = new Uri[1];
        trabajar("Uniendo los audios",
                "Estoy poniendo los audios uno detrás de otro y guardándolos. Mantén la aplicación "
                        + "abierta.",
                (p, c) -> {
                    try {
                        unido.delete();
                        tmp.delete();
                        if(crossfade>0)Edicion.unirFundido(archivos,crossfade,unido,escalar(p,0,40),c);else Edicion.unir(archivos,pausa,unido,escalar(p,0,40),c);
                        if (wav) Audio.pcmAWav(unido, tmp, escalar(p, 40, 95), c);
                        else Audio.pcmAM4a(unido, tmp, escalar(p, 40, 95), c);
                        resultado[0] = Audio.guardar(this, tmp, nombre, mime, false);
                    } finally {
                        unido.delete();
                        tmp.delete();
                    }
                },
                () -> uaResultado(resultado[0], nombre, mime), volverAqui);
    }

    private void uaResultado(final Uri uri, String nombre, final String mime) {
        final String guardado = Audio.nombreGuardado(this, uri, nombre);
        ultimaMezclaUri = uri;
        ultimaMezclaNombre = guardado;
        nuevaPantalla("Audio guardado", this::volverAlMenuFunciones);
        String t = "Tu audio se guardó en la carpeta Música, dentro de la carpeta " + Audio.CARPETA
                + ", con el nombre " + guardado + ".";
        texto(t);
        guia("Listo. " + t);
        boton("Reproducir el audio", () -> abrirArchivo(uri, mime));
        boton("Compartir el audio", () -> compartir(uri, mime));
        boton("Crear un video con este audio", () -> vdUsarAudioExistente(uri, guardado));
        boton("Unir otros audios", () -> {
            uaReiniciar();
            empezar(this::uaPasoAudios, this::uaManual);
        });
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void uaInicio() {
        nuevaPantalla("Unir audios", this::volverAlMenuFunciones);
        String t = "Vamos a unir dos o más audios en uno solo, uno detrás de otro. Pueden ser de "
                + "distintos formatos: MP3, M4A, WAV y otros. Puedes cambiar el orden, escuchar "
                + "cada uno y poner una pausa entre ellos. Te guiaré en dos pasos: elegir los audios "
                + "y guardar.";
        texto(t);
        guia(t);
        boton("Comenzar", this::uaPasoAudios);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void uaPasoAudios() {
        nuevaPantalla("Paso 1: los audios", this::uaInicio);
        String t = "Elige los audios que quieres unir. Puedes marcar varios a la vez. Después puedes "
                + "cambiar el orden: toca un audio y muévelo antes o después.";
        texto(t);
        guia(t);
        uaBloqueAudios(this::uaPasoAudios);
        if (uaClips.size() >= 2) boton("Siguiente: guardar", this::uaPasoGuardar);
        boton("Atrás", this::uaInicio);
    }

    private void uaPasoGuardar() {
        nuevaPantalla("Paso 2: guardar", this::uaPasoAudios);
        String t = "Último paso. Elige si quieres una pausa entre los audios, el nombre y el formato, "
                + "y únelos.";
        texto(t);
        guia(t);
        uaBloqueGuardar(this::uaPasoGuardar);
        boton("Atrás", this::uaPasoAudios);
    }

    private void uaManual() {
        nuevaPantalla("Unir audios, modo manual", this::volverAlMenuFunciones);
        texto("En modo manual tienes todas las opciones en esta pantalla, sin pasos guiados.");
        encabezado("Audios");
        uaBloqueAudios(this::uaManual);
        encabezado("Guardar");
        uaBloqueGuardar(this::uaManual);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    // =====================================================================
    // CAMBIAR LA VELOCIDAD DE UN AUDIO
    // =====================================================================

    private static final double[] VV_PRESETS = {0.5, 0.75, 1.25, 1.5, 2.0, 3.0};

    private String vvNombre;
    private File vvPcm;
    private long vvMarcos;
    private double vvVel = 1.5;
    private boolean vvTono = true; // conservar el tono
    private String vvDesde = "";
    private int vvFormato = 0;
    private String vvNombreSalida = "Audio con otra velocidad";

    /** Una velocidad como texto corto con coma decimal, por ejemplo 1,5. */
    private static String textoVel(double v) {
        String s = String.format(Locale.US, "%.2f", v);
        if (s.contains(".")) {
            while (s.endsWith("0")) s = s.substring(0, s.length() - 1);
            if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        }
        return s.replace('.', ',');
    }

    /**
     * Entiende la velocidad escrita: 1,5 o 1.5 o 1,5x son una vez y media; un número mayor que 4 se
     * toma como porcentaje (150 es 1,5). Devuelve -1 si no se entiende.
     */
    private static double leerVelocidad(String s) {
        if (s == null) return -1;
        String t = s.toLowerCase(Locale.ROOT).replace(',', '.').replace("veces", "").replace("x", "")
                .replace("%", "").trim();
        if (t.isEmpty()) return -1;
        try {
            double v = Double.parseDouble(t);
            if (Double.isNaN(v) || Double.isInfinite(v) || v <= 0) return -1;
            if (v > Edicion.VEL_MAX) v = v / 100.0;
            return v;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private String vvResumen() {
        String que = vvVel > 1.005 ? "más rápido" : vvVel < 0.995 ? "más lento" : "igual";
        return "Velocidad " + textoVel(vvVel) + ", " + que + ". El audio pasará de "
                + duracion(vvMarcos) + " a " + duracion(Edicion.marcosConVelocidad(vvMarcos, vvVel))
                + ". " + (vvTono ? "El tono de la voz se conserva." : "El tono cambia con la velocidad.");
    }

    private void vvCargar(final Uri u, final String nombre, final Runnable alTerminar,
            final Runnable atras) {
        final File pcm = cache("velocidad.pcm");
        prepararAudio(u, nombre, pcm, marcos -> {
            vvNombre = nombre;
            vvPcm = pcm;
            vvMarcos = marcos;
            vvDesde = "";
            String base = sinExtension(nombre);
            vvNombreSalida = base.isEmpty() ? "Audio con otra velocidad" : base + " con otra velocidad";
            alTerminar.run();
        }, atras);
    }

    private void vvBloqueAudio(final Runnable refrescar) {
        boolean hay = vvPcm != null;
        if (hay) {
            texto("Audio: " + vvNombre + ". Dura " + duracion(vvMarcos) + ".");
        } else {
            texto("Todavía no elegiste el audio.");
        }
        boton(hay ? "Cambiar el audio" : "Elegir el audio", () ->
                elegirArchivo(PEDIDO_VELOCIDAD, "audio/*", false, uris ->
                        vvCargar(uris.get(0), nombreDe(uris.get(0)), refrescar, refrescar)));
    }

    /** Pone la velocidad en el cuadro y la avisa. Devuelve false si no se entiende. */
    private boolean vvLeer(EditText campo, TextView estado) {
        double v = leerVelocidad(campo.getText().toString());
        if (v < 0) {
            estado.setText("No entendí la velocidad. Escribe un número, por ejemplo 1,5 para una "
                    + "vez y media más rápido, o 0,75 para más lento.");
            return false;
        }
        if (v < Edicion.VEL_MIN || v > Edicion.VEL_MAX) {
            estado.setText("La velocidad tiene que estar entre 0,25 y 4. Escribiste "
                    + textoVel(v) + ".");
            return false;
        }
        vvVel = v;
        estado.setText(vvResumen());
        return true;
    }

    private void vvBloqueVelocidad() {
        texto("Escribe la velocidad como un número: 1 es la normal, 1,5 es una vez y media más "
                + "rápido, 2 es el doble de rápido y 0,75 es más lento. Va de 0,25 a 4.");
        final EditText campo = campoNombre("Velocidad (por ejemplo 1,5)", textoVel(vvVel));
        final TextView estado = texto(vvResumen());
        estado.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        for (final double v : VV_PRESETS) {
            boton("Poner la velocidad " + textoVel(v) + (v < 1 ? ", más lenta" : ", más rápida"), () -> {
                vvVel = v;
                campo.setText(textoVel(v));
                estado.setText(vvResumen());
            });
        }
        boton("Usar la velocidad escrita", () -> vvLeer(campo, estado));
        ciclo("Tono", new String[] {
            "Conservar el tono: la voz suena igual, solo va más rápido o más lento",
            "Cambiar el tono con la velocidad: al acelerar suena más agudo, como un casete"},
                () -> vvTono ? 0 : 1, v -> {
                    vvTono = v == 0;
                    estado.setText(vvResumen());
                });
        vvCampo = campo;
        vvEstado = estado;
    }

    private EditText vvCampo;
    private TextView vvEstado;

    private void vvBloqueVista(final Runnable refrescar) {
        texto("Escucha 20 segundos con la nueva velocidad para comprobar cómo suena. Puedes elegir "
                + "desde qué minuto escuchar.");
        final EditText desde = campoNombre("Escuchar desde (minutos:segundos, vacío para el principio)",
                vvDesde);
        final TextView estado = texto("");
        estado.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        boton("Escuchar 20 segundos con la nueva velocidad", () -> {
            if (vvCampo != null && vvEstado != null && !vvLeer(vvCampo, vvEstado)) {
                estado.setText(vvEstado.getText());
                return;
            }
            vvDesde = desde.getText().toString();
            vvReproducir(estado, true);
        });
        boton("Escuchar esos 20 segundos originales", () -> {
            vvDesde = desde.getText().toString();
            vvReproducir(estado, false);
        });
    }

    private void vvReproducir(final TextView estado, final boolean conCambio) {
        double seg = vvDesde.trim().isEmpty() ? 0 : leerTiempo(vvDesde);
        if (seg < 0) {
            estado.setText("No entendí el tiempo " + vvDesde.trim() + ". Escríbelo como minutos y "
                    + "segundos, por ejemplo 1:05.");
            return;
        }
        final long desdeMarco = Math.round(seg * Audio.HZ);
        if (desdeMarco >= vvMarcos) {
            estado.setText("El audio dura " + duracion(vvMarcos) + ", así que no puedo escuchar "
                    + "desde " + vvDesde.trim() + ".");
            return;
        }
        detenerVista();
        if (tts != null) tts.stop();
        final int id = pantallaId;
        final File pcm = vvPcm;
        final double vel = vvVel;
        final boolean tono = vvTono;
        final File t1 = cache("vel_prev_a.pcm");
        final File t2 = cache("vel_prev_b.pcm");
        estado.setText("Preparando la vista previa.");
        new Thread(() -> {
            short[] datos = null;
            String error = null;
            try {
                if (conCambio) {
                    datos = Edicion.vistaPreviaVelocidad(pcm, vel, tono, desdeMarco, 20, t1, t2);
                } else {
                    datos = Audio.tramo(pcm, desdeMarco, 20);
                }
            } catch (Throwable e) {
                error = textoError(e);
            }
            final short[] d = datos;
            final String falla = error;
            runOnUiThread(() -> {
                if (id != pantallaId) return;
                if (falla != null) {
                    estado.setText(falla);
                    return;
                }
                estado.setText(conCambio ? "Escuchando con la velocidad " + textoVel(vel) + "."
                        : "Escuchando el original.");
                reproducir(d, () -> {
                    if (id != pantallaId) return;
                    estado.setText("Terminó la vista previa.");
                    guia("Terminó la vista previa. Dime cómo se oyó.");
                });
            });
        }).start();
    }

    private void vvBloqueGuardar(final Runnable volverAqui) {
        texto(vvResumen());
        final EditText nombre = campoNombre("Nombre del archivo", vvNombreSalida);
        ciclo("Formato", new String[] {"M4A, recomendado: pesa poco y suena bien",
                "WAV, sin compresión: pesa mucho"}, () -> vvFormato, v -> vvFormato = v);
        boton("Guardar el audio con la nueva velocidad", () -> {
            if (vvCampo != null && vvEstado != null && !vvLeer(vvCampo, vvEstado)) {
                aviso(vvEstado.getText().toString());
                return;
            }
            if (Edicion.marcosConVelocidad(vvMarcos, vvVel) < Audio.HZ / 10) {
                aviso("Con esa velocidad el audio quedaría demasiado corto. Prueba con otra.");
                return;
            }
            vvNombreSalida = nombre.getText().toString();
            vvExportar(volverAqui);
        });
    }

    private void vvExportar(final Runnable volverAqui) {
        final boolean wav = vvFormato == 1;
        final String nombre = nombreArchivo(vvNombreSalida, "Audio con otra velocidad")
                + (wav ? ".wav" : ".m4a");
        final String mime = wav ? "audio/x-wav" : "audio/mp4";
        final File pcm = vvPcm;
        final double vel = vvVel;
        final boolean tono = vvTono;
        final File tmpPcm = cache("vel_salida.pcm");
        final File tmp = cache(wav ? "vel_salida.wav" : "vel_salida.m4a");
        final Uri[] resultado = new Uri[1];
        trabajar("Cambiando la velocidad",
                "Estoy cambiando la velocidad de tu audio y guardándolo. Puede tardar un poco si es "
                        + "largo. Mantén la aplicación abierta.",
                (p, c) -> {
                    try {
                        tmpPcm.delete();
                        tmp.delete();
                        Edicion.velocidad(pcm, tmpPcm, vel, tono, escalar(p, 0, 70), c);
                        if (wav) Audio.pcmAWav(tmpPcm, tmp, escalar(p, 70, 95), c);
                        else Audio.pcmAM4a(tmpPcm, tmp, escalar(p, 70, 95), c);
                        resultado[0] = Audio.guardar(this, tmp, nombre, mime, false);
                    } finally {
                        tmpPcm.delete();
                        tmp.delete();
                    }
                },
                () -> vvResultado(resultado[0], nombre, mime), volverAqui);
    }

    private void vvResultado(final Uri uri, String nombre, final String mime) {
        final String guardado = Audio.nombreGuardado(this, uri, nombre);
        ultimaMezclaUri = uri;
        ultimaMezclaNombre = guardado;
        nuevaPantalla("Audio guardado", this::volverAlMenuFunciones);
        String t = "Tu audio se guardó en la carpeta Música, dentro de la carpeta " + Audio.CARPETA
                + ", con el nombre " + guardado + ".";
        texto(t);
        guia("Listo. " + t);
        boton("Reproducir el audio", () -> abrirArchivo(uri, mime));
        boton("Compartir el audio", () -> compartir(uri, mime));
        boton("Crear un video con este audio", () -> vdUsarAudioExistente(uri, guardado));
        boton("Probar otra velocidad con el mismo audio", () ->
                empezar(this::vvPasoVelocidad, this::vvManual));
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void vvInicio() {
        nuevaPantalla("Cambiar la velocidad de un audio", this::volverAlMenuFunciones);
        String t = "Vamos a cambiar la velocidad de un audio: más rápido, para escuchar una clase o "
                + "una grabación en menos tiempo, o más lento, para entender mejor cada palabra. "
                + "Puedes conservar el tono de la voz, para que no suene como una ardilla ni como "
                + "un gigante, o dejar que cambie con la velocidad. Te guiaré en tres pasos: el "
                + "audio, la velocidad con una vista previa, y guardar.";
        texto(t);
        guia(t);
        boton("Comenzar", this::vvPasoAudio);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void vvPasoAudio() {
        nuevaPantalla("Paso 1: el audio", this::vvInicio);
        String t = "Elige el audio al que quieres cambiarle la velocidad. Puede ser MP3, M4A, WAV u "
                + "otros formatos, o el sonido de un video.";
        texto(t);
        guia(t);
        vvBloqueAudio(this::vvPasoAudio);
        if (vvPcm != null) boton("Siguiente: elegir la velocidad", this::vvPasoVelocidad);
        boton("Atrás", this::vvInicio);
    }

    private void vvPasoVelocidad() {
        nuevaPantalla("Paso 2: la velocidad", this::vvPasoAudio);
        String t = "Elige la velocidad y escucha unos segundos para comprobar cómo suena. Puedes "
                + "cambiarla las veces que quieras.";
        texto(t);
        guia(t);
        vvBloqueVelocidad();
        vvBloqueVista(this::vvPasoVelocidad);
        boton("Se oye bien, continuar", () -> {
            if (vvLeer(vvCampo, vvEstado)) vvPasoGuardar();
        });
        boton("Atrás", this::vvPasoAudio);
    }

    private void vvPasoGuardar() {
        nuevaPantalla("Paso 3: guardar", this::vvPasoVelocidad);
        String t = "Último paso. Elige el nombre y el formato, y guarda el audio con la nueva "
                + "velocidad.";
        texto(t);
        guia(t);
        vvCampo = null;
        vvEstado = null;
        vvBloqueGuardar(this::vvPasoGuardar);
        boton("Atrás", this::vvPasoVelocidad);
    }

    private void vvManual() {
        nuevaPantalla("Cambiar la velocidad, modo manual", this::volverAlMenuFunciones);
        texto("En modo manual tienes todas las opciones en esta pantalla, sin pasos guiados.");
        encabezado("Audio");
        vvBloqueAudio(this::vvManual);
        if (vvPcm == null) {
            texto("Cuando elijas el audio, aparecerán los demás ajustes.");
            boton("Volver al menú", this::volverAlMenuFunciones);
            return;
        }
        encabezado("Velocidad");
        vvBloqueVelocidad();
        encabezado("Vista previa");
        vvBloqueVista(this::vvManual);
        encabezado("Guardar");
        vvBloqueGuardar(this::vvManual);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    // =====================================================================
    // COMANDO DE VOZ: BÚSQUEDA DE LOS COMANDOS NUEVOS Y RESPALDO CON GEMINI (versión 1.1)
    // =====================================================================

    private static final int CV_RECORTE_VIDEO = -2;
    private static final int CV_VELOCIDAD_VIDEO = -3;

    private static final String[] CV_UNIR_AUDIOS = {"unir audio", "unir los audio", "unir mis audio",
        "unir dos audio", "juntar audio", "juntar los audio", "combinar audio", "pegar audio",
        "unir pistas", "unir canciones"};
    private static final String[] CV_RECORTAR = {"recort", "cortar", "corta el", "quitar un tramo",
        "quitar tramo", "quitarle un tramo"};
    private static final String[] CV_VELOCIDAD = {"velocidad", "mas rapido", "mas lento",
        "mas despacio", "acelerar", "ralentizar", "camara lenta", "camara rapida", "apurar"};

    /**
     * Busca el comando entre las palabras que dijo la persona. Devuelve su número, -1 si ninguno
     * coincide, o CV_RECORTE_VIDEO o CV_VELOCIDAD_VIDEO si pidió algo que aún no existe con videos.
     * Los comandos nuevos de audio se revisan primero para que «unir audios» no se confunda con
     * «unir videos».
     */
    private int cvBuscar(String n) {
        if (n.contains("procesar audio") || n.contains("normalizar") || n.contains("fundido de entrada")
                || n.contains("fundido de salida") || n.contains("proyecto de audio")
                || n.contains("convertir formato")) return 22;
        boolean video = n.contains("video");
        for (String k : CV_UNIR_AUDIOS) {
            if (n.contains(k)) return 20;
        }
        for (String k : CV_RECORTAR) {
            if (n.contains(k)) return video ? CV_RECORTE_VIDEO : 19;
        }
        if (!n.contains("asistente")) {
            for (String k : CV_VELOCIDAD) {
                if (n.contains(k)) return video ? CV_VELOCIDAD_VIDEO : 21;
            }
        }
        for (int i = 0; i < CV_CLAVES.length; i++) {
            for (String k : CV_CLAVES[i]) {
                if (n.contains(k)) return i;
            }
        }
        return -1;
    }

    private void cvVideoNoDisponible(int codigo) {
        nuevaPantalla("Todavía no está disponible", this::mostrarComandos);
        String t = codigo == CV_RECORTE_VIDEO
                ? "El recorte de video por tiempo todavía no está en la aplicación. Por ahora puedo "
                + "recortar audios, y también puedes convertir un video en audio para recortarlo."
                : "Cambiar la velocidad de un video todavía no está en la aplicación. Por ahora "
                + "puedo cambiar la velocidad de audios.";
        texto(t);
        guia(t);
        boton(codigo == CV_RECORTE_VIDEO ? "Recortar un audio por tiempo"
                : "Cambiar la velocidad de un audio", () -> cvEjecutar(codigo == CV_RECORTE_VIDEO ? 19 : 21));
        boton("Volver a los comandos", this::mostrarComandos);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    /** El nombre corto de un comando: lo que va antes de los dos puntos o del punto. */
    private static String cvNombre(int i) {
        String a = CV_AYUDA[i];
        int d = a.indexOf(':');
        int p = a.indexOf('.');
        int fin = d >= 0 ? d : p >= 0 ? p : a.length();
        if (d >= 0 && p >= 0) fin = Math.min(d, p);
        return a.substring(0, fin).trim();
    }

    /** 0 sin decidir, 1 interpretar con Gemini cuando no se entienda el comando, 2 no hacerlo. */
    private int cvGemini() {
        return prefs.getInt("cv_gemini", 0);
    }

    private void cvNoEntendido(final String dicho, String n) {
        if (n.isEmpty() || claveGemini().isEmpty() || cvGemini() == 2) {
            cvPantallaNoEntendi(dicho, n);
        } else if (cvGemini() == 0) {
            cvAvisoGemini(dicho, n);
        } else {
            cvInterpretar(dicho, n);
        }
    }

    private void cvPantallaNoEntendi(String dicho, String n) {
        nuevaPantalla("No entendí el comando", this::mostrarComandos);
        String t = n.isEmpty() ? "No escuché ningún comando."
                : "Escuché: " + dicho.trim() + ". No sé qué hacer con eso.";
        t += " Prueba con abrir archivos, grabar, mezclar, recortar un audio, unir audios, cambiar la "
                + "velocidad, crear un video, transcribir o describir una imagen.";
        if (!n.isEmpty() && claveGemini().isEmpty()) {
            t += " Si pones tu clave de Gemini, puedo interpretar lo que dices aunque no uses el "
                    + "comando exacto.";
        }
        texto(t);
        guia(t);
        boton("Hablar otro comando", () ->
                dictar("Di un comando, por ejemplo: abrir archivos", "es-MX", this::cvEntender));
        boton("Ver todos los comandos", this::mostrarComandos);
        boton("Volver al menú", this::volverAlMenuFunciones);
    }

    private void cvAvisoGemini(final String dicho, final String n) {
        nuevaPantalla("Interpretar con Gemini", this::mostrarComandos);
        String t = "No reconocí ese comando. Puedo pedirle a Gemini, con tu clave, que entienda lo "
                + "que dijiste y elija uno de los comandos de la aplicación. A Google solo se envía "
                + "el texto de lo que dijiste y la lista de comandos, nunca tus audios ni tus "
                + "archivos. Cada vez gasta una petición de tu clave. Si lo aceptas, lo haré solo "
                + "cuando no entienda un comando; puedes cambiarlo en Comando de voz.";
        texto(t);
        guia(t);
        boton("Sí, interpretar con Gemini cuando no entienda", () -> {
            prefs.edit().putInt("cv_gemini", 1).apply();
            cvInterpretar(dicho, n);
        });
        boton("Solo esta vez", () -> cvInterpretar(dicho, n));
        boton("No, gracias", () -> {
            prefs.edit().putInt("cv_gemini", 2).apply();
            cvPantallaNoEntendi(dicho, n);
        });
    }

    private void cvInterpretar(final String dicho, final String n) {
        final String clave = claveGemini();
        final String[] respuesta = new String[1];
        trabajar("Interpretando lo que dijiste",
                "Le estoy pidiendo a Gemini que entienda: " + dicho.trim() + ". Tarda uno o dos "
                        + "segundos.",
                (p, c) -> {
                    respuesta[0] = Gemini.interpretarComando(clave, Gemini.orden(clave, true), dicho,
                            CV_AYUDA, c);
                    p.porcentaje(100);
                },
                () -> cvRespuestaGemini(dicho, n, respuesta[0]),
                () -> cvPantallaNoEntendi(dicho, n));
    }

    private void cvRespuestaGemini(String dicho, String n, String respuesta) {
        final List<Integer> opciones = new ArrayList<>();
        boolean seguro = false;
        try {
            int a = respuesta.indexOf('{');
            int b = respuesta.lastIndexOf('}');
            JSONObject j = new JSONObject(respuesta.substring(a, b + 1));
            JSONArray o = j.optJSONArray("opciones");
            if (o != null) {
                for (int i = 0; i < o.length() && opciones.size() < 3; i++) {
                    int v = o.optInt(i, -1);
                    if (v >= 0 && v < CV_AYUDA.length && !opciones.contains(v)) opciones.add(v);
                }
            }
            seguro = j.optBoolean("seguro", false);
        } catch (Exception e) {
            opciones.clear();
        }
        if (opciones.isEmpty()) {
            nuevaPantalla("No entendí el comando", this::mostrarComandos);
            String t = "Escuché: " + dicho.trim() + ". Ni con Gemini encontré un comando que "
                    + "coincida. Prueba con otras palabras, por ejemplo abrir archivos, grabar, "
                    + "mezclar, recortar un audio o unir audios.";
            texto(t);
            guia(t);
            boton("Hablar otro comando", () ->
                    dictar("Di un comando, por ejemplo: abrir archivos", "es-MX", this::cvEntender));
            boton("Ver todos los comandos", this::mostrarComandos);
            boton("Volver al menú", this::volverAlMenuFunciones);
            return;
        }
        if (seguro) {
            cvEjecutarInterpretado(opciones.get(0));
        } else {
            cvElegirOpcion(dicho, opciones);
        }
    }

    /** Ejecuta el comando que Gemini eligió. */
    private void cvEjecutarInterpretado(final int i) {
        aviso("Entendí: " + cvNombre(i) + ".");
        cvEjecutar(i);
    }

    private void cvElegirOpcion(String dicho, final List<Integer> opciones) {
        nuevaPantalla("¿Cuál quisiste decir?", this::mostrarComandos);
        String t = "Escuché: " + dicho.trim() + ". No estoy seguro de cuál comando quieres. Elige uno.";
        texto(t);
        guia(t);
        for (final int i : opciones) {
            boton(cvNombre(i), () -> cvEjecutarInterpretado(i));
        }
        boton("Ninguno, hablar otro comando", () ->
                dictar("Di un comando, por ejemplo: abrir archivos", "es-MX", this::cvEntender));
        boton("Volver a los comandos", this::mostrarComandos);
    }
}
