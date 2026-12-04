# Estudio Pro Company para Android

Aplicación Android nativa accesible en Java, paquete `com.aplicacionescompany.estudiopro`. Derivada bajo MIT con avisos de terceros incluidos.

## Versión estable 2.1

La APK 2.1 arm64-v8a fue compilada, alineada y firmada; se verificaron paquete, `versionCode` 34, versión y firma v3. **No se ha probado aún en un teléfono.** Android mostrará su confirmación de instalación.

- [Descargar Estudio Pro Company 2.1 (APK)](https://github.com/isaitduran8-star/EstudioProCompany/releases/download/2.1/EstudioProCompany-2.1-release-signed.apk)
- [Manifiesto del actualizador](https://github.com/isaitduran8-star/EstudioProCompany/releases/download/2.1/version.json)
- [Código fuente 2.1](https://github.com/isaitduran8-star/EstudioProCompany/releases/download/2.1/EstudioProCompanyAudio-source-2.1.tar.gz)
- [Ver lanzamientos](https://github.com/isaitduran8-star/EstudioProCompany/releases)

### Cambios principales

- Silencio digital configurable al inicio y/o final del audio; se integra al historial de edición y se puede deshacer.
- Borrador de subtítulos SRT con tiempos estimados automáticamente desde audio usando Gemini; requiere clave propia y conexión, y debe revisarse en el editor SRT existente.
- Deshacer/rehacer hasta 20 versiones de datos de proyectos de video guardados.
- Cola de compresión para varios videos.
- Recorte de video recodificado con selección por cuadro (H.264).
- Carpetas elegidas por el usuario para respaldos de proyectos de video/audio y guiones TTS. Los originales editables permanecen en el espacio privado de la app; si no se elige carpeta, se conserva el guardado predeterminado de la app.
- Saludo navideño en el diálogo de bienvenida.

La compilación automática valida paquete, versión, alineación y firma, pero no sustituye las pruebas funcionales en distintos teléfonos y códecs.

## Compatibilidad y avisos

- Requiere Android 10 / API 29 o posterior y dispositivo arm64-v8a.
- El generador SRT envía el audio a Gemini, con la clave del usuario; no lo uses con audio confidencial sin revisar las condiciones del servicio.
- El recorte exacto recodifica H.264 y depende de los códecs disponibles.
- Los pesos/checkpoints de Phonon, Pocket TTS y Demucs se descargan por separado y tienen sus propios términos. El checkpoint Phonon español es CC BY-NC 4.0; los pesos Demucs tienen una licencia publicada contradictoria y se limitan a evaluación personal no comercial hasta aclararlo.
- Big Buck Bunny se descarga bajo CC BY 3.0 con la atribución indicada en los avisos fuente.
- Lee `LICENSE-ORIGINAL-MIT.txt`, `third_party/` y los avisos del paquete fuente antes de redistribuir.

El repositorio privado `EstudioProCompany-Phonon-build` se mantiene separado para compilaciones. No incluye credenciales ni claves de firma.
