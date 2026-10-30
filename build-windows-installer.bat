@echo off
chcp 65001 >nul
echo ============================================================================
echo   SubLoom v2.7.0 - Windows Masaustu Paketi (.exe / JRE Gomulu) Olusturucu
echo ============================================================================
echo.

echo [1/3] Maven ile tum Windows bagimliliklarini iceren Fat-JAR derleniyor...
call mvn clean package -DskipTests
if %ERRORLEVEL% NEQ 0 (
    echo [HATA] Maven derlemesi basarisiz oldu!
    pause
    exit /b %ERRORLEVEL%
)

if not exist "target\jpackage-input" mkdir "target\jpackage-input"
copy /Y "target\subguard-2.7.0.jar" "target\jpackage-input\subguard-2.7.0.jar" >nul

echo [2/3] jpackage ile bagimsiz Windows uygulama imaji uretiliyor...
if exist "target\dist" rmdir /S /Q "target\dist"
jpackage ^
  --type app-image ^
  --input target\jpackage-input ^
  --dest target\dist ^
  --name SubLoom ^
  --main-jar subguard-2.7.0.jar ^
  --main-class com.subguard.MainApp ^
  --app-version 2.7.0 ^
  --vendor "Kaan Coskun" ^
  --description "SubLoom v2.7 - Windows Akilli Abonelik ve Harcama Yonetim Platformu"

if %ERRORLEVEL% NEQ 0 (
    echo [HATA] jpackage calistirilamadi. JDK 17+ bin klasorunun PATH icinde oldugundan emin olun.
    pause
    exit /b %ERRORLEVEL%
)

echo.
echo [3/3] BASARILI! Bagimsiz Windows uygulamasi olusturuldu:
echo       target\dist\SubLoom\SubLoom.exe
echo       (Bu klasoru MSIX Packaging Tool ile dogrudan Microsoft Store paketine donusturebilirsiniz.)
pause
