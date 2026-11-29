@echo off
REM Compila PES Editor 7.0.0 AIo -> dist\PES.Editor.7.0.0.AIo.jar (necesita JDK 8 o superior)
cd /d "%~dp0"
if exist out rmdir /s /q out
if exist dist rmdir /s /q dist
mkdir out
mkdir dist
javac --release 8 -encoding UTF-8 -nowarn -d out src\editor\*.java
if errorlevel 1 goto error
xcopy /e /i /q resources out >nul
jar cfm dist\PES.Editor.7.0.0.AIo.jar build\MANIFEST.MF -C out .
echo Listo: dist\PES.Editor.7.0.0.AIo.jar
goto end
:error
echo Error de compilacion
:end
pause
