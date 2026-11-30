@echo off
cd /d %~dp0
echo Instalando scapy...
pip install scapy
echo.
echo IMPORTANTE:
echo  - Ejecuta este archivo como ADMINISTRADOR (clic derecho - Ejecutar como administrador).
echo  - Necesitas Npcap (se instala con Wireshark).
echo  - El servidor de Sentinel debe estar encendido.
echo.
python sensor.py
pause
