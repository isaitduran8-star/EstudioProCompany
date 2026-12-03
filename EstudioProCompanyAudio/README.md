# Estudio Pro Company para Android

Aplicación Android nativa accesible en Java, paquete `com.aplicacionescompany.estudiopro`. Código abierto derivado bajo MIT con avisos de terceros incluidos.

## Versión estable 2.0

La APK arm64-v8a fue compilada, alineada y firmada; se verificaron paquete, versionCode 32, versionName 2.0 y firma v3. **Todavía falta probarla en un teléfono.** Android siempre muestra su confirmación de instalación; el actualizador no instala en silencio.

- [Descargar Estudio Pro Company 2.0 (APK)](https://github.com/isaitduran8-star/EstudioProCompany/releases/latest/download/EstudioProCompany-2.0-release-signed.apk)
- [Manifiesto de actualización](https://github.com/isaitduran8-star/EstudioProCompany/releases/latest/download/version.json)
- [Ver lanzamientos y código fuente](https://github.com/isaitduran8-star/EstudioProCompany/releases)
- Archivo fuente completo: `EstudioProCompanyAudio-source-2.0.tar.gz` en los archivos del Release.

La app comprueba actualizaciones automáticamente como máximo una vez cada 24 horas y permite buscarlas manualmente desde Configuración. Verifica paquete, versionCode, SHA-256 y certificado de firma antes de abrir el instalador de Android.

## Compatibilidad y avisos

- Requiere Android 10 / API 29 o posterior y dispositivo arm64-v8a; no funciona en teléfonos solo de 32 bits.
- Los pesos/checkpoints de Phonon español y Pocket TTS se descargan por separado. El checkpoint Phonon español es CC BY-NC 4.0, no comercial.
- El modelo Demucs se descarga por separado. Mientras se aclara la contradicción de licencia de los pesos, su uso queda limitado a evaluación personal no comercial.
- El clip Big Buck Bunny se descarga desde Blender Foundation con atribución CC BY 3.0; el aviso de derechos y crédito está en el código fuente.
- Lee `LICENSE-ORIGINAL-MIT.txt`, `third_party/` y los avisos dentro del archivo fuente antes de redistribuir.

El repositorio privado `EstudioProCompany-Phonon-build` se mantiene separado para compilaciones. No incluye credenciales ni claves de firma.
