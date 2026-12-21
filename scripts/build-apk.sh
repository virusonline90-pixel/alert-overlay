#!/data/data/com.termux/files/usr/bin/bash
# Build manual do APK de debug no Termux (aarch64), sem Android SDK x86_64.
# Usa: aapt2, javac, kotlinc, d8, zip e apksigner (todos empacotados no Termux).
# O projeto Gradle continua valido para abrir no Android Studio.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
ANDROID_JAR="${ANDROID_JAR:-$HOME/sdk/android-35/android.jar}"
KOTLIN_LIB="${KOTLIN_LIB:-$PREFIX/opt/kotlin/lib}"
DEPS_DIR="$ROOT/tools/deps/out"
BUILD="$ROOT/build"
LIBS="$BUILD/libs"

if [ ! -f "$ANDROID_JAR" ]; then
  echo "android.jar nao encontrado em $ANDROID_JAR (defina ANDROID_JAR)" >&2
  exit 1
fi

rm -rf "$BUILD"
mkdir -p "$BUILD/gen" "$BUILD/rclasses" "$BUILD/classes" "$BUILD/dex" "$LIBS" "$BUILD/apk"

step() { echo; echo "== $* =="; }

step "Preparando dependencias"
if [ ! -d "$DEPS_DIR" ] || [ -z "$(ls -A "$DEPS_DIR" 2>/dev/null)" ]; then
  gradle -p tools/deps copyDeps --no-daemon -q
fi
for f in "$DEPS_DIR"/*.aar; do
  name=$(basename "$f" .aar)
  tmp="$BUILD/aar_$name"
  mkdir -p "$tmp"
  if (cd "$tmp" && unzip -q -o "$f" classes.jar 2>/dev/null); then
    cp "$tmp/classes.jar" "$LIBS/$name.jar"
  fi
  rm -rf "$tmp"
done
for f in "$DEPS_DIR"/*.jar; do
  base=$(basename "$f")
  case "$base" in
    kotlin-stdlib*) continue;;
    *-sources.jar) continue;;
    # variantes JVM/desktop duplicadas das versoes Android (AARs) KMP
    datastore-jvm-*|datastore-core-jvm-*|datastore-preferences-jvm-*) continue;;
    lifecycle-viewmodel-desktop-*|lifecycle-runtime-desktop-*) continue;;
  esac
  cp "$f" "$LIBS/$base"
done
cp "$KOTLIN_LIB/kotlin-stdlib.jar" "$LIBS/kotlin-stdlib.jar"
LIB_CP=$(ls "$LIBS"/*.jar | tr '\n' ':')

step "Compilando recursos das bibliotecas (aapt2 compile)"
mkdir -p "$BUILD/aar_res"
AAR_RES_ARGS=()
for f in "$DEPS_DIR"/*.aar; do
  name=$(basename "$f" .aar)
  resdir="$BUILD/aar_res/$name"
  mkdir -p "$resdir"
  if unzip -q -o "$f" 'res/*' -d "$resdir" 2>/dev/null && [ -d "$resdir/res" ]; then
    if ! aapt2 compile --dir "$resdir/res" -o "$BUILD/aar_res/$name.zip" >/dev/null 2>"$BUILD/aar_res/$name.err"; then
      echo "Falha ao compilar recursos de $name:"; cat "$BUILD/aar_res/$name.err"; exit 1
    fi
    AAR_RES_ARGS+=("-R" "$BUILD/aar_res/$name.zip")
  fi
done

step "Compilando recursos do app (aapt2 compile)"
aapt2 compile --dir app/src/main/res -o "$BUILD/res.zip"

step "Vinculando recursos (aapt2 link)"
# O AGP usa namespace no build.gradle e proibe package no manifesto; o aapt2
# isolado ainda exige o atributo package. Geramos uma copia so para o link.
sed 's|<manifest xmlns:android="http://schemas.android.com/apk/res/android">|<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="gg.alertoverlay.app">|' \
  app/src/main/AndroidManifest.xml > "$BUILD/AndroidManifest.xml"
# O codigo das AARs referencia as proprias classes R (ex.: androidx.appcompat.R$drawable).
# O aapt2 isolado so gera o R do app; com --extra-packages geramos tambem o R de
# cada biblioteca (o AGP faz o equivalente).
EXTRA_PKGS=$(for f in "$DEPS_DIR"/*.aar; do
  unzip -p "$f" AndroidManifest.xml 2>/dev/null | grep -o 'package="[^"]*"' | head -1 | sed 's/package="//;s/"//'
done | grep -v '^$' | sort -u | paste -sd: -)
aapt2 link -o "$BUILD/apk/base.apk" \
  -I "$ANDROID_JAR" \
  --manifest "$BUILD/AndroidManifest.xml" \
  "${AAR_RES_ARGS[@]}" \
  -R "$BUILD/res.zip" \
  -A app/src/main/assets \
  --java "$BUILD/gen" \
  --custom-package gg.alertoverlay.app \
  --extra-packages "$EXTRA_PKGS" \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code 28 --version-name 2.6.8 \
  --auto-add-overlay

step "Gerando BuildConfig.java"
# Le SUPABASE_URL / SUPABASE_ANON_KEY de variaveis de ambiente ou de
# ~/.gradle/gradle.properties (ou GRADLE_PROPERTIES). Nunca versionar segredos.
gradle_prop() {
  local key="$1"
  local file="${GRADLE_PROPERTIES:-$HOME/.gradle/gradle.properties}"
  [ -f "$file" ] || return 0
  sed -n -E "s/^[[:space:]]*${key}[[:space:]]*=[[:space:]]*(.*)$/\1/p" "$file" \
    | tail -1 | tr -d '\r' | sed -E 's/^"(.*)"$/\1/'
}
SUPABASE_URL_VAL="${SUPABASE_URL:-$(gradle_prop SUPABASE_URL)}"
SUPABASE_ANON_KEY_VAL="${SUPABASE_ANON_KEY:-$(gradle_prop SUPABASE_ANON_KEY)}"
SUPABASE_URL_ESC="${SUPABASE_URL_VAL//\\/\\\\}"
SUPABASE_URL_ESC="${SUPABASE_URL_ESC//\"/\\\"}"
SUPABASE_ANON_ESC="${SUPABASE_ANON_KEY_VAL//\\/\\\\}"
SUPABASE_ANON_ESC="${SUPABASE_ANON_ESC//\"/\\\"}"
TWITCH_CLIENT_ID_VAL="${TWITCH_CLIENT_ID:-$(gradle_prop TWITCH_CLIENT_ID)}"
TWITCH_CLIENT_ID_ESC="${TWITCH_CLIENT_ID_VAL//\\/\\\\}"
TWITCH_CLIENT_ID_ESC="${TWITCH_CLIENT_ID_ESC//\"/\\\"}"
BUILD_CONFIG_DIR="$BUILD/gen/gg/alertoverlay/app"
mkdir -p "$BUILD_CONFIG_DIR"
cat > "$BUILD_CONFIG_DIR/BuildConfig.java" <<JAVA
package gg.alertoverlay.app;

public final class BuildConfig {
    public static final boolean DEBUG = true;
    public static final String SUPABASE_URL = "${SUPABASE_URL_ESC}";
    public static final String SUPABASE_ANON_KEY = "${SUPABASE_ANON_ESC}";
    public static final String TWITCH_CLIENT_ID = "${TWITCH_CLIENT_ID_ESC}";

    private BuildConfig() {}
}
JAVA
if [ -z "$SUPABASE_URL_VAL" ] || [ -z "$SUPABASE_ANON_KEY_VAL" ]; then
  echo "AVISO: SUPABASE_URL/SUPABASE_ANON_KEY ausentes; o APK mostrara a tela de servidor nao configurado."
fi
if [ -z "$TWITCH_CLIENT_ID_VAL" ]; then
  echo "AVISO: TWITCH_CLIENT_ID ausente; a stream key nao podera ser obtida automaticamente."
fi

step "Compilando R.java"
javac -source 17 -target 17 -cp "$ANDROID_JAR" -d "$BUILD/rclasses" \
  $(find "$BUILD/gen" -name "*.java")

step "Compilando Kotlin"
kotlinc -J-Dkotlin.colors.enabled=false -jvm-target 17 -no-reflect \
  -cp "$ANDROID_JAR:$BUILD/rclasses:$LIB_CP" \
  -d "$BUILD/classes" \
  $(find app/src/main/java -name "*.kt")

step "Dexando (d8)"
(cd "$BUILD/rclasses" && jar cf "$BUILD/rclasses.jar" .)
(cd "$BUILD/classes" && jar cf "$BUILD/classes.jar" .)
d8 --release --min-api 26 --lib "$ANDROID_JAR" --output "$BUILD/dex" \
  "$BUILD/rclasses.jar" "$BUILD/classes.jar" $(ls "$LIBS"/*.jar)

step "Empacotando e assinando APK"
cp "$BUILD/apk/base.apk" "$BUILD/apk/unsigned.apk"
(cd "$BUILD/dex" && zip -q -j "$BUILD/apk/unsigned.apk" classes*.dex)

KS="$ROOT/debug.keystore"
if [ ! -f "$KS" ]; then
  keytool -genkeypair -keystore "$KS" -storepass android -keypass android \
    -alias androiddebugkey -dname "CN=Android Debug,O=Android,C=US" \
    -keyalg RSA -keysize 2048 -validity 10000 >/dev/null 2>&1
fi
apksigner sign --ks "$KS" --ks-pass pass:android --key-pass pass:android \
  --out "$ROOT/AlertOverlay-debug.apk" "$BUILD/apk/unsigned.apk"

step "Verificacao"
apksigner verify --verbose "$ROOT/AlertOverlay-debug.apk" | head -6
ls -la "$ROOT/AlertOverlay-debug.apk"
