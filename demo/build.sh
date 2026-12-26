#!/usr/bin/env bash
# Builds the ZeroStream demo Kotlin extension into demo-<version>.zs.
#
# Requirements: a JDK (java 8+), kotlinc 1.9.x (on PATH or via $KOTLINC) and
# python3. The Android platform jar and R8 are downloaded automatically into
# .cache/ on first run; point ANDROID_JAR / R8_JAR at your own copies to skip
# the downloads.
set -euo pipefail
cd "$(dirname "$0")"

ID=$(python3 -c 'import json;print(json.load(open("manifest.json"))["id"])')
VERSION=$(python3 -c 'import json;print(json.load(open("manifest.json"))["version"])')
OUT="$ID-$VERSION.zs"

mkdir -p .cache build

# --- kotlinc ----------------------------------------------------------------
KOTLINC="${KOTLINC:-$(command -v kotlinc || true)}"
if [ -z "$KOTLINC" ]; then
  echo "error: kotlinc not found - install Kotlin 1.9.x or set KOTLINC" >&2
  exit 1
fi
KOTLINC_DIR="$(cd "$(dirname "$(command -v "$KOTLINC" || echo "$KOTLINC")")/.." && pwd)"
STDLIB="${KOTLIN_STDLIB_JAR:-$KOTLINC_DIR/lib/kotlin-stdlib.jar}"
if [ ! -f "$STDLIB" ]; then
  echo "error: kotlin-stdlib.jar not found at $STDLIB (set KOTLIN_STDLIB_JAR)" >&2
  exit 1
fi

# --- android.jar -------------------------------------------------------------
ANDROID_JAR="${ANDROID_JAR:-}"
if [ -z "$ANDROID_JAR" ]; then
  for candidate in \
      "${ANDROID_HOME:-/nonexistent}/platforms/android-34/android.jar" \
      "$HOME/Android/Sdk/platforms/android-34/android.jar" \
      "$HOME/Library/Android/sdk/platforms/android-34/android.jar"; do
    if [ -f "$candidate" ]; then ANDROID_JAR="$candidate"; break; fi
  done
fi
if [ -z "$ANDROID_JAR" ]; then
  if [ ! -f .cache/android.jar ]; then
    echo "Downloading Android platform 34 (one-time)..."
    curl -fsSL -o .cache/platform-34.zip \
      https://dl.google.com/android/repository/platform-34-ext12_r01.zip
    python3 - <<'PY'
import zipfile
with zipfile.ZipFile(".cache/platform-34.zip") as z:
    name = next(n for n in z.namelist() if n.endswith("android.jar"))
    with open(".cache/android.jar", "wb") as out:
        out.write(z.read(name))
PY
  fi
  ANDROID_JAR=".cache/android.jar"
fi

# --- R8 ----------------------------------------------------------------------
R8_JAR="${R8_JAR:-}"
if [ -z "$R8_JAR" ]; then
  if [ ! -f .cache/r8.jar ]; then
    echo "Downloading R8 8.2.47 (one-time)..."
    curl -fsSL -o .cache/r8.jar \
      https://dl.google.com/android/maven2/com/android/tools/r8/8.2.47/r8-8.2.47.jar
  fi
  R8_JAR=".cache/r8.jar"
fi

echo "kotlinc:     $KOTLINC"
echo "android.jar: $ANDROID_JAR"
echo "r8:          $R8_JAR"
echo

# --- 1. compile --------------------------------------------------------------
echo "Compiling plugin..."
"$KOTLINC" -nowarn -cp "$ANDROID_JAR" api src -d build/classes

# --- 2. jar ------------------------------------------------------------------
python3 - <<'PY'
import pathlib, zipfile
with zipfile.ZipFile("build/plugin.jar", "w", zipfile.ZIP_DEFLATED) as out:
    for p in sorted(pathlib.Path("build/classes").rglob("*")):
        if p.is_file():
            out.write(p, p.relative_to("build/classes").as_posix())
PY

# --- 3. dex with R8 (tree-shakes plugin + kotlin-stdlib into ONE
#     self-contained classes.dex - the app APK is minified, so the plugin
#     cannot rely on the app's own kotlin.* classes) --------------------------
echo "Dexing with R8..."
mkdir -p build/dex
java -cp "$R8_JAR" com.android.tools.r8.R8 --release \
  --lib "$ANDROID_JAR" --min-api 24 \
  --pg-conf keep.pro --output build/dex \
  build/plugin.jar "$STDLIB"

if [ ! -f build/dex/classes.dex ]; then
  echo "error: R8 produced no classes.dex" >&2
  exit 1
fi

# --- 4. package the .zs ------------------------------------------------------
python3 - "$OUT" <<'PY'
import sys, zipfile
out = sys.argv[1]
with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
    z.write("manifest.json")
    z.write("icon.png")
    z.write("build/dex/classes.dex", "classes.dex")
print("wrote " + out)
PY

echo
echo "Done: $OUT"
echo "Install: ZeroStream -> Extensions -> Install official extension -> '+' -> Install from file"
