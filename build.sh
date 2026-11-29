#!/bin/sh
# Builds PES Editor AIo -> dist/PES.Editor.<version>.AIo.jar  (needs JDK 8 or newer)
# The version is in the file VERSION (each new jar adds 0.0.1).
set -e
cd "$(dirname "$0")"
VER=$(tr -d ' \r\n' < VERSION)
rm -rf out dist
mkdir -p out/editor dist
javac --release 8 -encoding UTF-8 -nowarn -d out src/editor/*.java 2>/dev/null || javac -source 8 -target 8 -encoding UTF-8 -nowarn -d out src/editor/*.java
cp -r resources/* out/
printf '%s' "$VER" > out/editor/version.txt
sed "s/^Implementation-Version:.*/Implementation-Version: $VER/" build/MANIFEST.MF > out/MANIFEST.MF
jar cfm "dist/PES.Editor.$VER.AIo.jar" out/MANIFEST.MF -C out editor -C out splash.png
echo "Done: dist/PES.Editor.$VER.AIo.jar"
