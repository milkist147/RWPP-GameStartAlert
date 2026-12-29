@echo off
setlocal
set "ROOT=%~dp0"
set "CLASSES=%ROOT%build\playback-wait-test"
if exist "%CLASSES%" rmdir /s /q "%CLASSES%"
mkdir "%CLASSES%"
javac --release 17 -encoding UTF-8 -d "%CLASSES%" ^
  "%ROOT%src\main\java\cn\milkkfc\rwpp\gamestartalert\ClipPlaybackWaiter.java" ^
  "%ROOT%tools\VerifyClipPlaybackWait.java"
if errorlevel 1 exit /b 1
java -cp "%CLASSES%" cn.milkkfc.rwpp.gamestartalert.VerifyClipPlaybackWait
if errorlevel 1 exit /b 1
endlocal
