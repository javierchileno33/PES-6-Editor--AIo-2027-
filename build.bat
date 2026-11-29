@echo off
REM Builds PES Editor AIo -> dist\PES.Editor.<version>.AIo.jar (needs JDK 8 or newer)
REM The version is in the file VERSION (each new jar adds 0.0.1).
cd /d "%~dp0"
set /p VER=<VERSION
for /f "tokens=* delims= " %%a in ("%VER%") do set VER=%%a
if exist out rmdir /s /q out
if exist dist rmdir /s /q dist
mkdir out
mkdir dist
javac --release 8 -encoding UTF-8 -nowarn -d out src\editor\*.java
if errorlevel 1 goto error
xcopy /e /i /q resources out >nul
<nul set /p ="%VER%" > out\editor\version.txt
powershell -NoProfile -Command "(Get-Content build\MANIFEST.MF) -replace '^Implementation-Version:.*','Implementation-Version: %VER%' | Set-Content -Encoding ASCII out\MANIFEST.MF"
jar cfm dist\PES.Editor.%VER%.AIo.jar out\MANIFEST.MF -C out editor -C out splash.png
echo Done: dist\PES.Editor.%VER%.AIo.jar
goto end
:error
echo Build error
:end
pause
