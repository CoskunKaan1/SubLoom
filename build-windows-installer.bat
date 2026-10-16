@echo off
chcp 65001 >nul
echo ============================================================================
echo   SubGuard - Windows Masaustu Paketi (.exe / JRE Gomulu) Olusturucu
echo ============================================================================
echo.

echo [1/3] Maven ile tum bagimliliklari iceren Fat-JAR derleniyor...
call mvn clean package -DskipTests
if %ERRORLEVEL% NEQ 0 (
    echo [HATA] Maven derlemesi basarisiz oldu!
    pause
    exit /b %ERRORLEVEL%
)

if not exist "target\jpackage-input" mkdir "target\jpackage-input"
copy /Y "target\subguard-1.0.0.jar" "target\jpackage-input\subguard-1.0.0.jar" >nul

echo [2/3] jpackage ile bagimsiz Windows uygulama imaji uretiliyor...
if exist "target\dist" rmdir /S /Q "target\dist"
jpackage ^
  --type app-image ^
  --input target\jpackage-input ^
  --dest target\dist ^
  --name SubGuard ^
  --main-jar subguard-1.0.0.jar ^
  --main-class com.subguard.MainApp ^
  --app-version 1.0.0 ^
  --vendor "Kaan Coskun" ^
  --description "SubGuard - Akilli Abonelik ve Kisisel Butce Analizcisi"

if %ERRORLEVEL% NEQ 0 (
    echo [HATA] jpackage calistirilamadi. JDK 17+ bin klasorunun PATH icinde oldugundan emin olun.
    pause
    exit /b %ERRORLEVEL%
)

echo.
echo [3/3] BASARILI! Bagimsiz Windows uygulamasi olusturuldu:
echo       target\dist\SubGuard\SubGuard.exe
echo       (Bu klasoru MSIX Packaging Tool ile dogrudan Microsoft Store paketine donusturebilirsiniz.)
pause
