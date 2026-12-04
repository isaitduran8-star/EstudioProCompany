# Estudio Pro Company para Android

Aplicación Android nativa accesible en Java, paquete `com.aplicacionescompany.estudiopro`. Código abierto derivado bajo MIT con avisos de terceros incluidos.

## Versión estable

La versión estable vigente es **2.0**. La APK arm64-v8a fue compilada, alineada y firmada; se verificaron paquete, versión y firma v3. Aún falta confirmación de prueba en un teléfono. La versión estable y el manifiesto de actualización permanecen sin cambios. Android siempre muestra su confirmación de instalación.

- [Descargar Estudio Pro Company estable 2.0](https://github.com/isaitduran8-star/EstudioProCompany/releases/latest/download/EstudioProCompany-2.0-release-signed.apk)
- [Manifiesto de actualización estable](https://github.com/isaitduran8-star/EstudioProCompany/releases/latest/download/version.json)

## Prelanzamiento experimental 2.1-prealpha

Esta compilación experimental incorpora respaldo ZIP portable para proyectos de video (incluye medios y valida sus SHA-256), posición numérica accesible del recorte, una película completa de ejemplo descargable bajo petición y reproducción/pausa de vistas previas dentro de la pantalla actual. El formato vertical/horizontal, las transiciones visuales y el autoguardado ya existían; se conservaron, sin duplicarlos.

- [Ver notas y descargar el APK experimental 2.1-prealpha](https://github.com/isaitduran8-star/EstudioProCompany/releases/tag/2.1-prealpha)
- Esta build fue compilada, firmada y validada en CI, pero **no está probada en dispositivo**. Es arm64-v8a y requiere Android 10/API 29+.

El actualizador estable no se cambió para que no ofrezca automáticamente la prealpha.

## Compatibilidad y avisos

- Requiere Android 10 / API 29 o posterior y dispositivo arm64-v8a; no funciona en teléfonos solo de 32 bits.
- Los pesos/checkpoints de Phonon español y Pocket TTS se descargan por separado. El checkpoint Phonon español es CC BY-NC 4.0, no comercial.
- El modelo Demucs se descarga por separado. Mientras se aclara la contradicción de licencia de los pesos, su uso queda limitado a evaluación personal no comercial.
- Los recursos Big Buck Bunny se descargan de Blender Foundation con atribución CC BY 3.0; derechos y hashes están en los avisos fuente.
- Lee `LICENSE-ORIGINAL-MIT.txt`, `third_party/` y los avisos del archivo fuente antes de redistribuir.

El repositorio privado `EstudioProCompany-Phonon-build` se mantiene separado para compilaciones. No incluye credenciales ni claves de firma.
