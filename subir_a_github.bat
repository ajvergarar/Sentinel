@echo off
chcp 65001 >nul
cd /d "%~dp0"
echo ==== Sentinel: crear repositorio Git y subirlo a GitHub ====
where git >nul 2>nul
if errorlevel 1 (
  echo No tienes Git instalado. Descargalo en https://git-scm.com/download/win y vuelve a ejecutar este archivo.
  pause
  exit /b
)
if not exist .git (
  git init
  git branch -M main
)
git config user.name >nul 2>nul || set /p GNAME=Tu nombre para los commits: 
if defined GNAME git config user.name "%GNAME%"
git config user.email >nul 2>nul || set /p GMAIL=Tu correo (el de tu cuenta de GitHub): 
if defined GMAIL git config user.email "%GMAIL%"

git add .gitignore
git add Sentinel_Backend/app.py Sentinel_Backend/models.py Sentinel_Backend/config.py Sentinel_Backend/classifier.py Sentinel_Backend/requirements.txt Sentinel_Backend/static Sentinel_Backend/iniciar_servidor.bat
git commit -m "Servidor Flask: API REST, MySQL, login con roles y clasificador por reglas"

git add Sentinel_Backend/soar.py Sentinel_Backend/firewall.py
git commit -m "Respuesta automatica (SOAR) y bloqueo real en el Firewall de Windows"

git add Sentinel_Backend/sensor.py Sentinel_Backend/detector.py Sentinel_Backend/blocklist.txt Sentinel_Backend/iniciar_sensor.bat
git commit -m "Sensor de red real con scapy y detector por umbrales"

git add Sentinel_Backend/test_api.py Sentinel_Backend/test_detector.py Sentinel_Backend/test_firewall.py Sentinel_Backend/README.md
git commit -m "Pruebas automaticas del servidor y README del backend"

git add Sentinel/build.gradle.kts Sentinel/settings.gradle.kts Sentinel/gradle.properties Sentinel/gradle Sentinel/app/build.gradle.kts Sentinel/app/src/main/AndroidManifest.xml Sentinel/app/src/main/res
git commit -m "App Android: proyecto Gradle con Jetpack Compose, recursos, logo e icono"

git add Sentinel/app/src/main/java/com/sanmateo/sentinel/data Sentinel/app/src/main/java/com/sanmateo/sentinel/model Sentinel/app/src/main/java/com/sanmateo/sentinel/util Sentinel/app/src/main/java/com/sanmateo/sentinel/SentinelApp.kt
git commit -m "Capa de datos: ApiClient, repositorio (Singleton, Observer), Factory y modelos"

git add Sentinel/app/src/main/java/com/sanmateo/sentinel/ui/theme Sentinel/app/src/main/java/com/sanmateo/sentinel/ui/SentinelViewModel.kt
git commit -m "MaterialTheme de Sentinel y ViewModel con StateFlow"

git add Sentinel/app/src/main/java/com/sanmateo/sentinel/ui Sentinel/app/src/main/java/com/sanmateo/sentinel/MainActivity.kt
git commit -m "Pantallas @Composable y navegacion con Navigation Compose"

git add .
git commit -m "Documentacion tecnica del avance"

echo.
echo Commits creados:
git log --oneline
echo.
set /p URL=Pega la URL de tu repositorio vacio de GitHub (https://github.com/usuario/sentinel.git) o deja vacio para omitir: 
if not "%URL%"=="" (
  git remote remove origin >nul 2>nul
  git remote add origin %URL%
  git push -u origin main
)
echo.
echo Listo. De ahora en adelante haz commit despues de cada cambio: git add . ^&^& git commit -m "mensaje" ^&^& git push
pause
