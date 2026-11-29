@echo off
REM Builds PES Editor 0.0.1 AIo -> dist\PES.Editor.0.0.1.AIo.jar (needs JDK 8 or newer)
cd /d "%~dp0"
if exist out rmdir /s /q out
if exist dist rmdir /s /q dist
mkdir out
mkdir dist
javac --release 8 -encoding UTF-8 -nowarn -d out src\editor\*.java
if errorlevel 1 goto error
xcopy /e /i /q resources out >nul
jar cfm dist\PES.Editor.0.0.1.AIo.jar build\MANIFEST.MF -C out .
echo Done: dist\PES.Editor.0.0.1.AIo.jar
goto end
:error
echo Build error
:end
pause
