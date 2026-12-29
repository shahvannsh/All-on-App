@echo off
setlocal enabledelayedexpansion
cd /d "%~dp0"
echo ==============================================
echo  All on App - debug build
echo ==============================================

rem 1) Java: this project's Gradle needs Java 17 to 21. Use Android Studio's own Java when it is installed.
set "JBR="
if exist "%ProgramW6432%\Android\Android Studio\jbr\bin\java.exe" set "JBR=%ProgramW6432%\Android\Android Studio\jbr"
if not defined JBR if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe" set "JBR=%ProgramFiles%\Android\Android Studio\jbr"
if defined JBR set "JAVA_HOME=!JBR!"
if defined JBR (echo Using Android Studio's Java: !JBR!) else (echo Android Studio's Java was not found. Using the Java on your PATH. If you see an incompatible Java message, set JAVA_HOME to a Java 17 or 21 folder and run again.)

rem 2) Android SDK location: create local.properties if it is missing.
if not exist local.properties (
  if exist "%LOCALAPPDATA%\Android\Sdk" (
    set "SDKP=%LOCALAPPDATA%\Android\Sdk"
    set "SDKP=!SDKP:\=\\!"
    set "SDKP=!SDKP::=\:!"
    > local.properties echo sdk.dir=!SDKP!
    echo Created local.properties with your Android SDK folder.
  ) else (
    echo Could not find the Android SDK. Open the project once in Android Studio so it creates local.properties, then run this again.
    pause
    exit /b 1
  )
)

rem 3) Build. Everything Gradle prints goes to build_log.txt.
echo Building. The first time takes 3 to 10 minutes. Please wait...
call gradlew.bat assembleDebug --console=plain > build_log.txt 2>&1

findstr /B /C:"e: " build_log.txt > build_errors.txt
findstr /C:"BUILD SUCCESSFUL" build_log.txt >nul
if !errorlevel! equ 0 (
  echo.
  echo BUILD SUCCESSFUL.
  echo Your app file: app\build\outputs\apk\debug\app-debug.apk
  echo Install it with Android Studio's green Run button, or copy the file to your phone.
) else (
  echo.
  echo BUILD FAILED.
  echo Send the file build_errors.txt to Claude. If that file is empty, send build_log.txt instead.
  echo First lines of build_errors.txt:
  echo ----------------------------------------------
  more +0 build_errors.txt
)
echo.
pause
