@echo off
setlocal EnableExtensions
cd /d "%~dp0"

if "%~1"=="" (
  set "GAME_LIB=libs\RWML1.0.5game-lib.jar"
) else (
  set "GAME_LIB=%~1"
)
if "%~2"=="" (
  set "RWPP_JAR=libs\RWPP-2.3.1.jar"
) else (
  set "RWPP_JAR=%~2"
)

if not exist "%GAME_LIB%" (
  echo [ERROR] Cannot find RWML game-lib: "%GAME_LIB%"
  echo Place it at libs\RWML1.0.5game-lib.jar or pass its path as argument 1.
  exit /b 1
)
if not exist "%RWPP_JAR%" (
  echo [ERROR] Cannot find RWPP 2.3.1 extension JAR: "%RWPP_JAR%"
  echo Place it at libs\RWPP-2.3.1.jar or pass its path as argument 2.
  exit /b 1
)

where javac >nul 2>nul || (echo [ERROR] JDK 17+ javac was not found in PATH.& exit /b 1)
where jar >nul 2>nul || (echo [ERROR] JDK jar tool was not found in PATH.& exit /b 1)

if exist build\classes rmdir /s /q build\classes
mkdir build\classes
if not exist dist mkdir dist
if exist build\sources.txt del build\sources.txt
for /r "src\main\java" %%F in (*.java) do echo "%%F" >> build\sources.txt

javac --release 17 -encoding UTF-8 -cp "%GAME_LIB%;%RWPP_JAR%" -d build\classes @build\sources.txt
if errorlevel 1 exit /b 1

xcopy /e /i /y "src\main\resources\*" "build\classes\" >nul
if errorlevel 2 exit /b 1
jar --create --file "dist\RWPP-GameStartAlert-1.2.4.jar" -C build\classes .
if errorlevel 1 exit /b 1

echo.
echo [OK] dist\RWPP-GameStartAlert-1.2.4.jar
endlocal
