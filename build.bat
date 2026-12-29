@echo off
setlocal

if "%~1"=="" (
    echo Usage: build.bat "full-path-to-game-lib.jar"
    echo Example: build.bat "G:\SteamLibrary\steamapps\common\Rusted Warfare\game-lib.jar"
    exit /b 1
)

set "ROOT=%~dp0"
set "GAME_LIB=%~1"
set "BASE=%ROOT%base\RWPP-GameStartAlert-1.1.4-OGG.jar"
set "CLASSES=%ROOT%build\classes"
set "DIST=%ROOT%dist"

if not exist "%GAME_LIB%" (
    echo ERROR: game-lib JAR not found: "%GAME_LIB%"
    exit /b 1
)
if not exist "%BASE%" (
    echo ERROR: base extension JAR missing: "%BASE%"
    exit /b 1
)

if exist "%CLASSES%" rmdir /s /q "%CLASSES%"
mkdir "%CLASSES%"
if not exist "%DIST%" mkdir "%DIST%"

javac --release 17 -encoding UTF-8 -cp "%BASE%;%GAME_LIB%" -d "%CLASSES%" ^
  "%ROOT%src\main\java\cn\milkkfc\rwpp\gamestartalert\OggPcmPlayback.java" ^
  "%ROOT%src\main\java\cn\milkkfc\rwpp\gamestartalert\ClipPlaybackWaiter.java"
if errorlevel 1 exit /b 1

javac --release 17 -encoding UTF-8 -cp "%GAME_LIB%" -d "%CLASSES%" ^
  "%ROOT%tools\PatchGameStartAlert115.java"
if errorlevel 1 exit /b 1

java -cp "%CLASSES%;%GAME_LIB%" PatchGameStartAlert115 ^
  "%BASE%" "%CLASSES%" "%DIST%\RWPP-GameStartAlert-1.1.5-OGG.jar"
if errorlevel 1 exit /b 1

echo.
echo Build completed. Output:
echo %DIST%\RWPP-GameStartAlert-1.1.5-OGG.jar
endlocal
