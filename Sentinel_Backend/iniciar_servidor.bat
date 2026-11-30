@echo off
cd /d %~dp0
echo Instalando dependencias...
pip install -r requirements.txt
echo.
echo Asegurate de tener MySQL encendido en XAMPP.
echo Para el BLOQUEO REAL en el firewall, ejecuta este archivo como Administrador
echo (clic derecho - Ejecutar como administrador).
echo Iniciando Sentinel en http://localhost:5000
python app.py
pause
