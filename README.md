# Estudio Pro Company para Android

Aplicación Android nativa accesible, código abierto bajo la licencia MIT original y con licencias/avisos de dependencias incluidos en el paquete fuente.

- Aplicación: `com.aplicacionescompany.estudiopro`
- Fuente completa: archivo `EstudioProCompanyAudio-source-2.0.tar.gz` de este repositorio (incluye proyecto Gradle, fuentes Java, licencias y avisos).
- Versión candidata: 2.0, versionCode 32. La APK firmada aún debe compilarse y verificarse; no se considera publicada hasta que se adjunte a un Release oficial.
- Lanzamientos y descargas: [Releases](https://github.com/isaitduran8-star/EstudioProCompany/releases).
- La aplicación tiene un actualizador que consulta `version.json` adjunto al Release más reciente. Para instalar, Android muestra su confirmación. El manifiesto solo se actualizará después de verificar APK, SHA-256, versionCode, package y firma.

## Compilar

Se requiere JDK 17, Android SDK 36, Gradle 8.13 y NDK 28.2.13676358. La compilación de Phonon genérico necesita Rust y cargo-ndk. El flujo de referencia está en el repositorio privado de compilación. No se incluyen secretos ni claves privadas de firma en este repositorio.

## Derechos de terceros

Lee los archivos `LICENSE-ORIGINAL-MIT.txt`, `third_party/` y `app/src/main/assets/` antes de modificar o redistribuir. El video de muestra tiene licencia Creative Commons BY 3.0 y se descarga bajo petición desde Blender Foundation. Los pesos de modelos se obtienen por separado y tienen términos propios; algunos usos son no comerciales.
