"""Bloqueo REAL de IPs con el Firewall de Windows (netsh advfirewall).

Seguridad:
- La IP se valida con el módulo ipaddress y los comandos se ejecutan sin shell (sin inyección).
- Nunca bloquea: loopback, multicast, este equipo, la puerta de enlace (router) ni las IPs de PROTECTED_IPS.
- Cada regla se llama Sentinel-Block-<ip>, así se identifican y se pueden borrar fácil.
"""
import ipaddress
import platform
import re
import socket
import subprocess

import config

RULE_PREFIX = "Sentinel-Block-"
_run = subprocess.run  # las pruebas lo reemplazan


def mode():
    return config.FIREWALL_MODE


def _is_windows():
    return platform.system() == "Windows"


def is_admin():
    if not _is_windows():
        return False
    try:
        import ctypes
        return bool(ctypes.windll.shell32.IsUserAnAdmin())
    except Exception:
        return False


def available():
    """(disponible, mensaje). El bloqueo real exige Windows y permisos de administrador."""
    m = mode()
    if m == "off":
        return False, "El bloqueo real está desactivado (FIREWALL_MODE=off)."
    if m == "dry":
        return True, "Modo de prueba: no se modifica el firewall."
    if not _is_windows():
        return False, "El bloqueo real solo funciona en Windows."
    if not is_admin():
        return False, ("El servidor necesita permisos de administrador: clic derecho en "
                       "iniciar_servidor.bat → Ejecutar como administrador.")
    return True, "Firewall de Windows disponible."


def own_ips():
    ips = {"127.0.0.1"}
    try:
        ips.update(socket.gethostbyname_ex(socket.gethostname())[2])
    except OSError:
        pass
    try:  # IP principal (no envía paquetes: solo elige la interfaz de salida)
        s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        s.connect(("8.8.8.8", 80))
        ips.add(s.getsockname()[0])
        s.close()
    except OSError:
        pass
    return ips


def default_gateway():
    """Puerta de enlace (router) en Windows leyendo `route print`; None si no se puede."""
    try:
        out = _run(["route", "print", "-4", "0.0.0.0"], capture_output=True, timeout=5).stdout
        text = out.decode("cp850", errors="replace") if isinstance(out, bytes) else str(out)
        m = re.search(r"^\s*0\.0\.0\.0\s+0\.0\.0\.0\s+(\d+\.\d+\.\d+\.\d+)", text, re.M)
        return m.group(1) if m else None
    except Exception:
        return None


def protected_ips():
    ips = set(own_ips()) | set(config.PROTECTED_IPS)
    gw = default_gateway()
    if gw:
        ips.add(gw)
    return ips


def validate(ip):
    """Devuelve la IP normalizada o lanza ValueError si es inválida o está protegida."""
    try:
        addr = ipaddress.ip_address(str(ip).strip())
    except ValueError:
        raise ValueError("IP inválida")
    if addr.version != 4:
        raise ValueError("Solo se bloquean direcciones IPv4")
    if (addr.is_loopback or addr.is_unspecified or addr.is_multicast or addr.is_link_local
            or addr.is_reserved or str(addr) == "255.255.255.255"):
        raise ValueError("IP protegida (dirección especial)")
    if str(addr) in protected_ips():
        raise ValueError("IP protegida (este equipo o la puerta de enlace)")
    return str(addr)


def _netsh(args):
    proc = _run(["netsh", "advfirewall", "firewall", *args], capture_output=True, timeout=15)
    raw = proc.stdout or b""
    text = raw.decode("cp850", errors="replace") if isinstance(raw, bytes) else str(raw)
    return proc.returncode, text.strip()


def block(ip):
    """Crea reglas de entrada y salida que bloquean la IP. Devuelve (ok, mensaje)."""
    ok, msg = available()
    if not ok:
        return False, msg
    try:
        ip = validate(ip)
    except ValueError as exc:
        return False, str(exc)
    if mode() == "dry":
        return True, f"[prueba] se bloquearía {ip}"

    name = f"{RULE_PREFIX}{ip}"
    _netsh(["delete", "rule", f"name={name}"])  # evita reglas duplicadas
    for direction in ("in", "out"):
        code, out = _netsh(["add", "rule", f"name={name}", f"dir={direction}", "action=block",
                            f"remoteip={ip}", "enable=yes"])
        if code != 0:
            _netsh(["delete", "rule", f"name={name}"])
            return False, f"netsh falló: {out[:150]}"
    return True, f"{ip} bloqueada en el Firewall de Windows"


def unblock(ip):
    ok, msg = available()
    if not ok:
        return False, msg
    try:
        ip = validate(ip)
    except ValueError as exc:
        return False, str(exc)
    if mode() == "dry":
        return True, f"[prueba] se desbloquearía {ip}"
    code, out = _netsh(["delete", "rule", f"name={RULE_PREFIX}{ip}"])
    if code != 0 and "No rules match" not in out and "Ninguna regla" not in out:
        return False, f"netsh falló: {out[:150]}"
    return True, f"{ip} desbloqueada"
