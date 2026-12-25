@echo off
setlocal
chcp 65001 >nul
echo Haydutlar Gelismis Araclar - Kodular AIX derleme yardimcisi
echo.
set /p AI_DIR=appinventor-sources icindeki appinventor klasorunun tam yolunu girin: 
if not exist "%AI_DIR%\components\src" (
  echo HATA: Bu klasorde components\src bulunamadi.
  pause
  exit /b 1
)
set "DEST=%AI_DIR%\components\src\com\haydutlar\gelismisaraclar"
if not exist "%DEST%" mkdir "%DEST%"
copy /Y "%~dp0src\com\haydutlar\gelismisaraclar\HaydutlarGelismisAraclar.java" "%DEST%\HaydutlarGelismisAraclar.java" >nul
if errorlevel 1 (
  echo HATA: Java dosyasi kopyalanamadi.
  pause
  exit /b 1
)
if not exist "%DEST%\aiwebres" mkdir "%DEST%\aiwebres"
copy /Y "%~dp0src\com\haydutlar\gelismisaraclar\aiwebres\icon.png" "%DEST%\aiwebres\icon.png" >nul
pushd "%AI_DIR%"
echo.
echo Derleme baslatiliyor: ant extensions
echo Bu islem ilk derlemede uzun surebilir.
ant extensions
set "RESULT=%ERRORLEVEL%"
popd
if not "%RESULT%"=="0" (
  echo.
  echo DERLEME BASARISIZ. Yukaridaki ilk hata satirini kaydedin.
  pause
  exit /b %RESULT%
)
echo.
echo DERLEME BASARILI. AIX dosyalarini su klasorde arayin:
echo %AI_DIR%\components\build\extensions
pause
exit /b 0
