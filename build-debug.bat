@echo off
setlocal
rem Builds the AdShield Mini debug APK on Windows. Run from this folder (cmd or PowerShell).

if "%ANDROID_HOME%"=="" if "%ANDROID_SDK_ROOT%"=="" if not exist local.properties (
  echo [ERROR] Android SDK not configured. Set ANDROID_HOME or create local.properties with sdk.dir=...
  echo         See local.properties.example. Default SDK path: %LOCALAPPDATA%\Android\Sdk
  exit /b 1
)
if "%JAVA_HOME%"=="" (
  where java >nul 2>nul || (echo [ERROR] No JDK found. Install JDK 17+ or set JAVA_HOME. & exit /b 1)
)
java -version 2>&1 | findstr /i "version"

call gradlew.bat --version || exit /b 1
call gradlew.bat testDebugUnitTest assembleDebug --console=plain || exit /b 1

set APK=app\build\outputs\apk\debug\app-debug.apk
if not exist "%APK%" (echo [ERROR] APK not found at %APK% & exit /b 1)
for %%F in ("%APK%") do echo APK: %%~fF  size: %%~zF bytes
endlocal
