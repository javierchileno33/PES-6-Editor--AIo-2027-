#!/bin/sh
# Compila PES Editor 7.0.0 AIo -> dist/PES.Editor.7.0.0.AIo.jar  (necesita JDK 8 o superior)
set -e
cd "$(dirname "$0")"
rm -rf out dist
mkdir -p out dist
javac --release 8 -encoding UTF-8 -nowarn -d out src/editor/*.java 2>/dev/null || javac -source 8 -target 8 -encoding UTF-8 -nowarn -d out src/editor/*.java
cp -r resources/* out/
jar cfm dist/PES.Editor.7.0.0.AIo.jar build/MANIFEST.MF -C out .
echo "Listo: dist/PES.Editor.7.0.0.AIo.jar"
