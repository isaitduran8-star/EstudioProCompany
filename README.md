# Estudio Pro Company para Android

Aplicación Android nativa accesible en Java, paquete `com.aplicacionescompany.estudiopro`. Código abierto derivado bajo MIT con avisos de terceros incluidos.

## Versión estable

La última versión estable es **2.1.1** (versionCode 35). Corrige el conflicto de identificador del selector al elegir canciones para separar voz e instrumental: anteriormente se podía interpretar como una solicitud de importar respaldo de video.

- [Descargar Estudio Pro Company estable 2.1.1](https://github.com/isaitduran8-star/EstudioProCompany/releases/latest/download/EstudioProCompany-2.1.1-release-signed.apk)
- [Manifiesto del actualizador](https://github.com/isaitduran8-star/EstudioProCompany/releases/latest/download/version.json)
- [Código fuente 2.1.1](https://github.com/isaitduran8-star/EstudioProCompany/releases/latest/download/EstudioProCompanyAudio-source-2.1.1.tar.gz)

La versión 2.1 agregó silencio configurable al inicio/final de audio, generación de SRT con tiempos estimados, historial de proyectos de video, cola de compresión, recorte por cuadro y carpetas personalizadas para respaldos. La 2.1.1 conserva esas funciones y corrige la selección para Demucs.

La APK 2.1.1 se compila, firma y valida en CI antes de publicarse; la validación no sustituye pruebas funcionales en teléfono. Requiere Android 10/API 29 o posterior y arm64-v8a. La aplicación conserva el mismo paquete y certificado que la 2.0; Android siempre solicita confirmar la instalación.

## Compatibilidad y avisos

- El generador SRT usa Gemini, requiere conexión y envía audio a Google; revisa las condiciones antes de enviar audios privados.
- Los pesos de Phonon, Pocket TTS y Demucs se descargan por separado y conservan sus propias licencias. Phonon español es CC BY-NC 4.0; los términos de los pesos Demucs publicados son contradictorios, por lo que su uso se limita a evaluación personal no comercial hasta aclararlo.
- Big Buck Bunny se descarga a petición bajo CC BY 3.0 con la atribución indicada en la fuente.
- Revisa `LICENSE-ORIGINAL-MIT.txt`, `third_party/` y los avisos dentro de la app antes de redistribuir.

El repositorio privado `EstudioProCompany-Phonon-build` se mantiene separado para compilaciones y no incluye claves de firma ni credenciales.
