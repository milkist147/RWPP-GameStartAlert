@echo off
setlocal

if "%~2"=="" (
    echo Usage: build-full-source.bat "path-to-game-lib.jar" "path-to-rwpp-api.jar"
    echo Example: build-full-source.bat "G:\Rusted Warfare\game-lib.jar" "G:\Rusted Warfare\extensions\extension-io.github.rwpp.jar"
    exit /b 1
)

set "ROOT=%~dp0"
set "GAME_LIB=%~1"
set "RWPP_API=%~2"
set "CLASSES=%ROOT%build\full-source-classes"
set "DIST=%ROOT%dist-full-source"
set "PKG=%ROOT%src\main\java\cn\milkkfc\rwpp\gamestartalert"

if not exist "%GAME_LIB%" (echo ERROR: game-lib JAR not found: "%GAME_LIB%" & exit /b 1)
if not exist "%RWPP_API%" (echo ERROR: RWPP API JAR not found: "%RWPP_API%" & exit /b 1)

if exist "%CLASSES%" rmdir /s /q "%CLASSES%"
mkdir "%CLASSES%"
if not exist "%DIST%" mkdir "%DIST%"

javac --release 17 -encoding UTF-8 -cp "%RWPP_API%;%GAME_LIB%" -d "%CLASSES%" ^
  "%PKG%\AeroComposeCompat.java" ^
  "%PKG%\AudioDiagnosticLogger.java" ^
  "%PKG%\ClientSettingsSectionPatch.java" ^
  "%PKG%\ClipPlaybackWaiter.java" ^
  "%PKG%\GameStartAlertExtension.java" ^
  "%PKG%\OggPcmPlayback.java" ^
  "%PKG%\SoundPlayer.java" ^
  "%PKG%\WindowsTaskbarAlert.java"
if errorlevel 1 exit /b 1

xcopy "%ROOT%src\main\resources\*" "%CLASSES%\" /E /I /Y >nul
if errorlevel 1 exit /b 1

jar --create --file "%DIST%\RWPP-GameStartAlert-1.1.5-full-source-build.jar" -C "%CLASSES%" .
if errorlevel 1 exit /b 1

echo Full-source build completed:
echo %DIST%\RWPP-GameStartAlert-1.1.5-full-source-build.jar
endlocal
