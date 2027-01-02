#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"
GAME_LIB=${1:-libs/RWML1.0.5game-lib.jar}
RWPP_JAR=${2:-libs/RWPP-2.3.1.jar}
[ -f "$GAME_LIB" ] || { echo "[ERROR] RWML game-lib not found: $GAME_LIB" >&2; exit 1; }
[ -f "$RWPP_JAR" ] || { echo "[ERROR] RWPP 2.3.1 extension JAR not found: $RWPP_JAR" >&2; exit 1; }
command -v javac >/dev/null 2>&1 || { echo '[ERROR] JDK 17+ javac not found.' >&2; exit 1; }
command -v jar >/dev/null 2>&1 || { echo '[ERROR] JDK jar tool not found.' >&2; exit 1; }
rm -rf build/classes
mkdir -p build/classes dist
find src/main/java -name '*.java' -print > build/sources.txt
javac --release 17 -encoding UTF-8 -cp "$GAME_LIB:$RWPP_JAR" -d build/classes @build/sources.txt
cp -R src/main/resources/. build/classes/
jar --create --file dist/RWPP-GameStartAlert-1.2.5.jar -C build/classes .
echo '[OK] dist/RWPP-GameStartAlert-1.2.5.jar'
