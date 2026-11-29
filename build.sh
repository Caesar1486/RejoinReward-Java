#!/usr/bin/env bash
# 构建 RejoinReward（Nukkit-MOT）jar。依赖：JDK 17+、nukkit-mot jar（provided）。
# NUKKIT_JAR 可指向本地 nukkit-mot-*.jar；缺省时从 Maven Central 下载到 .cache/。
set -euo pipefail
cd "$(dirname "$0")"

VERSION="1.0.0"
NUKKIT_VERSION="1.26.60-R1"
CACHE=".cache"
JAR="${NUKKIT_JAR:-$CACHE/nukkit-mot-$NUKKIT_VERSION.jar}"
OUT="build/classes"
DIST="build/libs"

mkdir -p "$CACHE" "$OUT" "$DIST"
if [ ! -f "$JAR" ]; then
  curl -fsSL -o "$JAR" \
    "https://repo1.maven.org/maven2/com/nukkit-mot/nukkit-mot/$NUKKIT_VERSION/nukkit-mot-$NUKKIT_VERSION.jar"
fi

rm -rf "$OUT"
mkdir -p "$OUT"
javac -encoding UTF-8 -source 17 -target 17 -cp "$JAR" -d "$OUT" $(find src/main/java -name '*.java')
cp -r src/main/resources/* "$OUT"/

rm -f "$DIST/RejoinReward-$VERSION.jar"
jar --create --file "$DIST/RejoinReward-$VERSION.jar" -C "$OUT" .
echo "built $DIST/RejoinReward-$VERSION.jar"
