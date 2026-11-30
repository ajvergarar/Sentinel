import os

# MySQL de XAMPP por defecto (usuario root sin contraseña). Cambia con la variable DATABASE_URL.
# Ejemplo con contraseña: mysql+pymysql://root:MiClave@localhost:3306/sentinel?charset=utf8mb4
DATABASE_URL = os.environ.get(
    "DATABASE_URL",
    "mysql+pymysql://root:@localhost:3306/sentinel?charset=utf8mb4",
)
SECRET_KEY = os.environ.get("SECRET_KEY", "sentinel-clave-secreta-cambiala")
TOKEN_MAX_AGE = 60 * 11               # el login dura 10 minutos (+1 de margen); el sensor vuelve a entrar solo
SIMULATOR_INTERVAL = int(os.environ.get("SIMULATOR_INTERVAL", "4"))  # segundos entre eventos simulados
HOST = os.environ.get("HOST", "0.0.0.0")
PORT = int(os.environ.get("PORT", "5000"))

# Bloqueo real de IPs: auto = Firewall de Windows (solo si el servidor corre como administrador),
# dry = solo simula (no toca el firewall), off = desactivado.
FIREWALL_MODE = os.environ.get("FIREWALL_MODE", "auto")
# IPs que Sentinel NUNCA bloquea (separadas por coma), además del propio equipo y la puerta de enlace.
PROTECTED_IPS = [x.strip() for x in os.environ.get("PROTECTED_IPS", "").split(",") if x.strip()]
