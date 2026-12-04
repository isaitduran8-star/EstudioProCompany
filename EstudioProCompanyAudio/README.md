# Estudio Pro Company para Android — 2.1

Aplicación Android nativa accesible en Java, paquete `com.aplicacionescompany.estudiopro`. Código derivado bajo MIT con el aviso del proyecto de origen y licencias de terceros conservados.

## Novedades de la versión 2.1

- El editor de audio permite agregar silencio digital al inicio, al final o en ambos lados, con duración configurable de 0 a 300 segundos. La fuente no se modifica; el resultado queda como nueva versión del historial y se puede deshacer.
- Generación de un borrador de subtítulos SRT a partir del audio con Gemini, con tiempos estimados por el modelo. Se puede abrir en el editor SRT existente para corregir texto y sincronización. Requiere conexión y clave propia de Gemini; no se debe considerar listo sin revisar.
- Historial de hasta 20 versiones de datos de proyecto de video guardadas con el mismo nombre, con deshacer y rehacer. Se guardan los datos del proyecto, no copias adicionales de los medios.
- Cola para comprimir hasta 20 videos en secuencia, con opciones comunes de bitrate y resolución, avance y cancelación. Los archivos ya guardados se conservan si se cancela.
- Opción de recorte de video por fotograma que vuelve a codificar H.264 para ajustar los límites a cuadros en vez de limitarse al fotograma clave anterior. El audio se conserva en límites de paquete de su códec; comprueba sincronización y compatibilidad de codificador en tu teléfono.
- En Configuración se pueden elegir carpetas para copias portables de proyectos de video, audio y guiones de texto a voz. Si no eliges una, la copia externa queda desactivada y los proyectos siguen en el almacenamiento predeterminado de la app. Los proyectos de trabajo continúan en el espacio privado de la app para edición y recuperación; las carpetas elegidas reciben ZIP de proyecto con medios, ZIP de audio o JSON del guion, respectivamente.
- El diálogo de bienvenida incluye «¡Feliz Navidad a todos! Les desea todo el equipo de Aplicaciones Company.»

## Funciones existentes

### Audio

- Grabar audio; mezclar voz y música con automatización del volumen y bajada automática de música durante la voz; recortar, unir, fundir, normalizar, limitar picos y procesar por fragmentos.
- Convertir múltiples archivos a M4A, WAV o MP3; dividir audios, reducir pausas internas, ecualizar, cambiar canales, cambiar velocidad y aplicar efectos.
- Separar voz e instrumental localmente con Demucs, sujeto a los límites indicados en la aplicación y a las condiciones de licencia del modelo.
- Texto a voz por bloques con varios motores, voces, guiones nombrados e importación/exportación; clonación Pocket TTS y ruta Gradium/Phonon se mantienen independientes.
- Proyectos de audio con hasta cinco versiones PCM, historial deshacer/rehacer, marcadores, respaldo ZIP e importación. Los audios generados se pueden escuchar en la app.
- La biblioteca de resultados permite abrir, renombrar, reproducir, compartir y borrar archivos.

### Video, imagen y subtítulos

- Crear video con imágenes/audio, varios formatos y encuadres, recorte numérico accesible, transiciones, texto por imagen, autoguardado, proyectos y respaldos ZIP completos con medios.
- Crear y editar SRT, importar/exportar, ajustar sincronización, reordenar y grabar los subtítulos en una copia H.264 cuando los códecs del teléfono lo permiten.
- Extraer rápido un tramo de video (el inicio puede ajustarse al fotograma clave anterior) o elegir el nuevo modo recodificado por cuadro.
- Comprimir, rotar, unir videos, extraer audio, añadir título/marca de agua y usar plantillas originales.
- Biblioteca Big Buck Bunny descargable bajo petición, con atribución y aviso CC BY 3.0. El archivo no está incluido en la APK.

## Carpetas personalizadas

Los selectores de Configuración guardan una autorización persistente de acceso a la carpeta mediante el selector de Android. Para facilitar recuperación, el trabajo interno y los respaldos externos no son la misma copia: el editor sigue usando el almacenamiento privado de la app; la carpeta seleccionada recibe copias exportables automáticas al guardar proyectos de video, aplicar cambios a proyectos de audio y guardar guiones TTS. Respaldos de audio y video se importan con las funciones existentes de restauración; los guiones TTS se pueden importar como JSON desde su editor.

## Requisitos, límites y verificación

- Android 10/API 29 o posterior y dispositivo arm64-v8a.
- La generación SRT utiliza Gemini de Google y la clave del usuario; el audio se envía al servicio. Revisa el aviso de privacidad de la app antes de usar material confidencial.
- El recorte por cuadro requiere video H.264 y codificador/decodificador compatible. El audio se copia en límites de paquete; no es una garantía de corte de muestra exacta.
- Los modelos Phonon, Pocket TTS y Demucs se descargan por separado y tienen sus propios avisos/licencias; algunos usos son no comerciales. Revisa `third_party/` y Configuración > Licencias y créditos.
- Esta publicación es una versión estable compilada y firmada. La validación automática del paquete y de la firma no sustituye pruebas funcionales en distintas marcas y códecs; reporta cualquier problema para corregirlo.
- No se modifica la versión 2.0 histórica; 2.1 se publica como lanzamiento estable nuevo. El actualizador valida paquete, versión, SHA-256 y certificado, pero Android siempre pedirá confirmar instalación.

## Licencias

La app conserva el aviso y licencia MIT del proyecto original en `LICENSE-ORIGINAL-MIT.txt`. Los avisos completos de bibliotecas, modelos y recursos están en `third_party/`, `vendor/` y dentro del APK. Antes de redistribuir, revisa todas las licencias aplicables.
