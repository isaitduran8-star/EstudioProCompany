# Estudio Pro Company para Android

Aplicación Android nativa accesible en Java, paquete `com.aplicacionescompany.estudiopro`. Código abierto derivado bajo MIT con avisos de terceros incluidos.

## Versión estable

La última versión estable es **2.8.1** (versionCode 51). Añade un modo rápido opcional de Whisper local (hasta 4 hilos de CPU frente a 2 en equilibrado), con modo equilibrado predeterminado y aviso de consumo, temperatura y rendimiento variable. También incorpora fundidos de audio independientes, biblioteca local de videos y exportación ZIP de Mis efectos.

- [Descargar Estudio Pro Company estable 2.8.1](https://github.com/isaitduran8-star/EstudioProCompany/releases/download/2.8.1/EstudioProCompany-2.8.1-release-signed.apk)
- [Manifiesto del actualizador](https://github.com/isaitduran8-star/EstudioProCompany/releases/latest/download/version.json)
- [Código fuente 2.8.1](https://github.com/isaitduran8-star/EstudioProCompany/releases/download/2.8.1/EstudioProCompanyAudio-source-2.8.1.tar.gz)
- [Notas de la versión](https://github.com/isaitduran8-star/EstudioProCompany/releases/download/2.8.1/NOTAS-DE-LANZAMIENTO-2.8.1.md)

La APK 2.8.1 fue compilada, alineada y firmada con la identidad de producción existente; package, versionCode y firma se verificaron. La prueba funcional fue confirmada por el usuario. Requiere Android 10/API 29 o posterior y arm64-v8a.

## Compatibilidad y avisos

- El generador SRT usa Gemini, requiere conexión y envía audio a Google; revisa las condiciones antes de enviar audios privados.
- Los pesos de Phonon, Pocket TTS y Demucs se descargan por separado y conservan sus propias licencias. Phonon español es CC BY-NC 4.0; los términos de los pesos Demucs publicados son contradictorios, por lo que su uso se limita a evaluación personal no comercial hasta aclararlo.
- Big Buck Bunny se descarga a petición bajo CC BY 3.0 con la atribución indicada en la fuente.
- Revisa `LICENSE-ORIGINAL-MIT.txt`, `third_party/` y los avisos dentro de la app antes de redistribuir.

El repositorio privado `EstudioProCompany-Phonon-build` se mantiene separado para compilaciones y no incluye claves de firma ni credenciales.
