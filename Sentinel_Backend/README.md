# Sentinel – Servidor y sensor (Flask + MySQL)

API de Sentinel: login con roles, clasificación de eventos de red por reglas, MTTD/MTTR reales
y respuesta automática (bloqueo de IPs).

## Cómo correrlo (Windows + XAMPP)
1. Abre **XAMPP** y enciende **MySQL** (Start).
2. Doble clic en `iniciar_servidor.bat` (o en una terminal: `pip install -r requirements.txt` y `python app.py`).
3. El servidor crea solo la base de datos `sentinel` y las tablas. Abre http://localhost:5000 para ver que esté en línea.
4. Puedes ver las tablas en phpMyAdmin: `users`, `events`, `blocked_ips`, `action_log`, `settings`.

Si tu MySQL tiene contraseña: `set DATABASE_URL=mysql+pymysql://root:TU_CLAVE@localhost:3306/sentinel?charset=utf8mb4`

## Usuarios de prueba
| Usuario | Contraseña | Rol |
|---|---|---|
| admin | admin123 | Administrador |
| analista | analista123 | Analista |
| sensor | sensor123 | Analista (lo usa el sensor de red) |

El **administrador** puede: cambiar la respuesta automática y el simulador, simular tráfico, limpiar eventos,
desbloquear IPs y crear usuarios. El **analista** puede ver, abrir y resolver eventos.

## Conectar la app
- **Emulador de Android Studio:** `http://10.0.2.2:5000` (ya viene por defecto).
- **Celular real:** misma red Wi-Fi que el PC, usa `http://IP_DE_TU_PC:5000` y permite el puerto 5000 en el firewall de Windows.

## Endpoints
`POST /api/login` · `GET/POST /api/events` · `POST /api/events/<id>/resolve` · `DELETE /api/events` (admin) ·
`GET /api/stats` · `GET/PUT /api/settings` · `GET /api/blocked` · `DELETE /api/blocked/<id>` (admin) ·
`GET /api/actions` · `POST /api/simulate` (admin) · `POST /api/users` (admin)

Ingresar un evento real: `POST /api/events` con `{"type":"BRUTE_FORCE","source_ip":"1.2.3.4","dest_ip":"192.168.1.5"}`
(tipos: PORT_SCAN, BRUTE_FORCE, MALWARE_C2, DDOS, DATA_EXFIL, NORMAL).

## Tráfico y bloqueo REALES
**Sensor de red (`sensor.py`)** – vigila el tráfico real de este equipo y manda los ataques al servidor.
1. Instala Npcap (viene con Wireshark). Con el servidor encendido, ejecuta `iniciar_sensor.bat` **como administrador**.
2. Detecta (por umbrales sobre conexiones nuevas, sin machine learning):
   - **Escaneo de puertos:** 15 puertos distintos desde una misma IP en 10 s.
   - **Fuerza bruta:** 10 conexiones nuevas al mismo puerto de acceso remoto (22, 23, 21, 3389, 5900) en 30 s.
   - **DoS (inundación SYN):** 200 SYN al mismo puerto en 5 s.
   - **Tráfico con IP de la lista negra:** `blocklist.txt` (una IP por línea) → evento MALWARE_C2.
3. El MTTD es real: se mide desde el primer paquete sospechoso hasta que el sensor lo detecta.
4. Ajusta los umbrales con `--scan-ports`, `--brute-attempts`, `--ddos-syns`; interfaz con `--iface` (`--list-ifaces` las muestra).

**Bloqueo real (`firewall.py`)** – con *Respuesta automática* y *Bloqueo real en el firewall* activos (Ajustes de la app, como administrador),
a cada evento alto o crítico del sensor se le crea una regla en el Firewall de Windows (`Sentinel-Block-<ip>`, entrada y salida).
- El servidor debe correr **como administrador**; si no, la app no deja activar el bloqueo real.
- Nunca bloquea: este equipo, la puerta de enlace (router), loopback, multicast ni las IPs de `PROTECTED_IPS`.
- Los eventos simulados nunca tocan el firewall.
- Ver reglas: `netsh advfirewall firewall show rule name=all | findstr Sentinel`
- Borrar una: `netsh advfirewall firewall delete rule name=Sentinel-Block-1.2.3.4` (o mantener presionada la IP en *IPs bloqueadas* de la app, como administrador).
- `FIREWALL_MODE=dry` prueba todo sin tocar el firewall; `FIREWALL_MODE=off` lo desactiva.

El **simulador** ahora viene apagado en bases nuevas. Si tu base ya existía, apágalo en Ajustes → "Simulador de tráfico".

## Cómo funciona
- **Clasificación (`classifier.py`):** reglas por tipo de evento → severidad, puerto y descripción. No usa machine learning.
- **MTTD** = promedio (detección − ocurrencia). **MTTR** = promedio (resolución − detección). Se calculan con SQL sobre los eventos guardados.
- **Respuesta automática (`soar.py`):** si está activa, a cada evento ALTO o CRÍTICO le bloquea la IP de origen, lo resuelve y lo deja en la bitácora (`action_log`).
- **Simulador:** genera tráfico de ejemplo cada 4 segundos (opcional; se enciende y apaga desde Ajustes en la app).

Pruebas: `python test_api.py`, `python test_firewall.py`, `python test_detector.py`
