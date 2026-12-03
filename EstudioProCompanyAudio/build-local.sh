#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [[ -z "$ANDROID_HOME" ]]; then echo 'Define ANDROID_HOME o ANDROID_SDK_ROOT.' >&2; exit 2; fi
JAVA_HOME="${JAVA_HOME:-$(dirname "$(dirname "$(command -v java)")")}" 
BT="${BUILD_TOOLS:-$ANDROID_HOME/build-tools/36.0.0}"
export PATH="$JAVA_HOME/bin:$BT:$PATH"
PLATFORM="${ANDROID_PLATFORM_JAR:-$ANDROID_HOME/platforms/android-36/android.jar}"
for f in "$BT/aapt2" "$BT/zipalign" "$BT/apksigner" "$PLATFORM"; do
  [[ -x "$f" || -f "$f" ]] || { echo "Falta herramienta: $f" >&2; exit 2; }
done
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT
mkdir -p "$WORK/gen" "$WORK/classes" "$WORK/demucs-classes" "$WORK/dex"
ORT_JAR="$ROOT/app/libs/onnxruntime-android-1.20.0.jar"
[[ -f "$ORT_JAR" ]] || { echo 'Falta ONNX Runtime Android.' >&2; exit 2; }
[[ -f "$ROOT/app/src/main/jniLibs/arm64-v8a/libonnxruntime.so" && -f "$ROOT/app/src/main/jniLibs/arm64-v8a/libonnxruntime4j_jni.so" ]] || { echo 'Faltan bibliotecas nativas de ONNX Runtime.' >&2; exit 2; }
POCKET_JNI="$ROOT/app/src/main/jniLibs/arm64-v8a/libpockettts_jni.so"
[[ -f "$POCKET_JNI" ]] || { echo 'Falta el runtime JNI de Pocket TTS.' >&2; exit 2; }
echo '8956bcd574dcd5614aafe4aabf0916c4b4f2ab28da50fbee783cdaf042bd9fd8  '"$POCKET_JNI" | sha256sum --check --status || { echo 'El runtime JNI de Pocket TTS no coincide con la versión verificada.' >&2; exit 2; }
PTTS_FFI="$ROOT/app/src/main/jniLibs/arm64-v8a/libptts_ffi.so"
JNA_NATIVE="$ROOT/app/src/main/jniLibs/arm64-v8a/libjnidispatch.so"
JNA_JAR="$ROOT/app/libs/jna-5.17.0.jar"
[[ -f "$PTTS_FFI" && -f "$JNA_NATIVE" && -f "$JNA_JAR" ]] || { echo 'Faltan el runtime Phonon/JNA.' >&2; exit 2; }
# La compilación genérica del runtime Phonon puede diferir byte a byte de la biblioteca anterior.
echo 'ddfc6c965bbe366615c000ec1f06552ddf0bb2b4f9d921d0bff8c75b3cb2ca4c  '"$JNA_NATIVE" | sha256sum --check --status || { echo 'La biblioteca JNA nativa no coincide con la versión verificada.' >&2; exit 2; }
[[ -f "$ROOT/app/src/main/assets/PHONON-THIRD-PARTY-NOTICE.txt" && -f "$ROOT/app/src/main/assets/JNA-LICENSE.txt" && -f "$ROOT/app/src/main/assets/JNA-LGPL-2.1.txt" && -f "$ROOT/app/src/main/assets/PHONON-LICENSE-MIT.txt" && -f "$ROOT/app/src/main/assets/PHONON-LICENSE-APACHE-2.0.txt" && -f "$ROOT/app/src/main/assets/PHONON-DOWNLOAD-NOTICE.txt" ]] || { echo 'Faltan los avisos/licencias de Phonon/JNA.' >&2; exit 2; }
JNA_AAR="$ROOT/app/libs/jna-5.17.0.aar"
if [[ -f "$JNA_AAR" ]]; then
  python3 - "$JNA_AAR" "$JNA_JAR" <<'PY'
import sys,zipfile
with zipfile.ZipFile(sys.argv[1]) as z: open(sys.argv[2],'wb').write(z.read('classes.jar'))
PY
fi
[[ -f "$JNA_JAR" ]] || { echo 'Falta jna-5.17.0.jar.' >&2; exit 2; }
DEMUCSSRC="$ROOT/third_party/demucs-onnx-java/io/github/hsadeghi/demucs"
mapfile -d '' DEMUCS_SOURCES < <(find "$DEMUCSSRC" -name '*.java' ! -path '*/cli/*' -print0)
"$JAVA_HOME/bin/javac" --release 17 -classpath "$ORT_JAR" -d "$WORK/demucs-classes" "${DEMUCS_SOURCES[@]}"
python3 - "$WORK/demucs-classes" "$WORK/demucs-engine.jar" <<'PY'
import sys,zipfile
from pathlib import Path
src,dst=map(Path,sys.argv[1:])
with zipfile.ZipFile(dst,'w',zipfile.ZIP_DEFLATED) as z:
    for f in src.rglob('*.class'): z.write(f,f.relative_to(src).as_posix())
PY
cp "$WORK/demucs-engine.jar" "$ROOT/app/libs/demucs-onnx-java-1.0.0.jar"
python3 - "$ROOT/app/src/main/AndroidManifest.xml" "$WORK/AndroidManifest.xml" <<'PY'
import sys
src, dst = sys.argv[1:]
text = open(src, encoding='utf-8').read()
if 'package=' not in text.split('>', 1)[0]:
    text = text.replace('<manifest xmlns:android="http://schemas.android.com/apk/res/android">',
                        '<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.aplicacionescompany.estudiopro">', 1)
open(dst, 'w', encoding='utf-8').write(text)
PY
"$BT/aapt2" link --auto-add-overlay \
  --rename-manifest-package com.aplicacionescompany.estudiopro \
  --custom-package com.aplicacionescompany.estudiopro \
  --version-code 28 --version-name 1.18-prealpha \
  --min-sdk-version 29 --target-sdk-version 34 \
  -I "$PLATFORM" --manifest "$WORK/AndroidManifest.xml" \
  --java "$WORK/gen" -o "$WORK/base.apk"
mapfile -d '' SOURCES < <(find "$ROOT/app/src/main/java" "$WORK/gen" -name '*.java' -print0)
"$JAVA_HOME/bin/javac" -source 8 -target 8 -Xlint:-options \
  -classpath "$PLATFORM:$ROOT/app/libs/jump3r-1.0.5.jar:$ORT_JAR:$WORK/demucs-engine.jar:$JNA_JAR" -d "$WORK/classes" "${SOURCES[@]}"
mapfile -d '' CLASSES < <(find "$WORK/classes" -name '*.class' -print0)
PROGRAM=(${CLASSES[@]} "$ROOT/app/libs/jump3r-1.0.5.jar" "$ORT_JAR" "$WORK/demucs-engine.jar" "$JNA_JAR")
if [[ -x "$BT/d8" ]]; then
  "$BT/d8" -JXmx384M --lib "$PLATFORM" --min-api 29 --output "$WORK/dex" "${PROGRAM[@]}"
else
  "$JAVA_HOME/bin/java" -Xmx384m -XX:CompressedClassSpaceSize=96m -Xss256k -XX:ActiveProcessorCount=1 -XX:+UseSerialGC \
    -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --lib "$PLATFORM" --min-api 29 --output "$WORK/dex" "${PROGRAM[@]}"
fi
SOURCE_ROOT="$ROOT" python3 - "$WORK/base.apk" "$WORK/dex/classes.dex" "$WORK/classes.apk" "$ROOT/app/src/main/jniLibs" <<'PY'
import sys, zipfile
source, dex, output, native_path = sys.argv[1:]
import os
from pathlib import Path
root = Path(os.environ['SOURCE_ROOT'])
with zipfile.ZipFile(source) as src, zipfile.ZipFile(output, 'w') as dst:
    for item in src.infolist():
        dst.writestr(item, src.read(item.filename))
    for extra in sorted(__import__('glob').glob(dex.replace('classes.dex', 'classes*.dex'))):
        dst.write(extra, os.path.basename(extra), compress_type=zipfile.ZIP_DEFLATED)
    assets = root / 'app/src/main/assets'
    if assets.exists():
        for item in assets.rglob('*'):
            if item.is_file():
                dst.write(item, 'assets/' + item.relative_to(assets).as_posix(), compress_type=zipfile.ZIP_DEFLATED)
    native = Path(sys.argv[4])
    for item in native.rglob('*.so'):
        if item.is_file(): dst.write(item, 'lib/' + item.relative_to(native).as_posix(), compress_type=zipfile.ZIP_DEFLATED, compresslevel=9)
PY
"$BT/zipalign" -f 4 "$WORK/classes.apk" "$WORK/aligned.apk"
OUTDIR="${OUTDIR:-$ROOT/../EstudioProCompany-audio-build}"
mkdir -p "$OUTDIR"
OUT="$OUTDIR/EstudioProCompany-1.18-prealpha-debug.apk"
KEY="$WORK/debug.keystore"
"$JAVA_HOME/bin/keytool" -genkeypair -keystore "$KEY" -storepass android \
  -alias androiddebugkey -keypass android -dname 'CN=Android Debug,O=Android,C=US' \
  -keyalg RSA -keysize 2048 -validity 10000 -noprompt >/dev/null
"$BT/apksigner" -JXmx384M sign --ks "$KEY" --ks-pass pass:android \
  --key-pass pass:android --out "$OUT" "$WORK/aligned.apk"
"$BT/apksigner" -JXmx384M verify --verbose "$OUT"
echo "APK lista: $OUT"
