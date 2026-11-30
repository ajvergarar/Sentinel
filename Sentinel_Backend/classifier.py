"""Clasificación de eventos de red por reglas de seguridad (sin machine learning)."""

SEVERITY_WEIGHT = {"LOW": 1, "MEDIUM": 2, "HIGH": 3, "CRITICAL": 4}

# tipo -> (severidad, puerto por defecto, descripción)
RULES = {
    "PORT_SCAN": ("MEDIUM", None,
                  "Se detectaron conexiones secuenciales a múltiples puertos desde una misma IP externa."),
    "BRUTE_FORCE": ("HIGH", 22,
                    "Más de 20 intentos de inicio de sesión fallidos por SSH en menos de un minuto."),
    "MALWARE_C2": ("CRITICAL", 4444,
                   "Un equipo interno intenta comunicarse con una IP asociada a un servidor de comando y control."),
    "DDOS": ("CRITICAL", 80,
             "Volumen de peticiones anormalmente alto hacia el servidor web desde múltiples orígenes."),
    "DATA_EXFIL": ("HIGH", 21,
                   "Transferencia saliente inusual de datos hacia un destino externo no autorizado."),
    "NORMAL": ("LOW", 443,
               "Tráfico habitual dentro de los patrones esperados. Registrado para trazabilidad."),
}


def classify(event_type, port=None):
    """Devuelve (severidad, puerto, descripción). Un tipo desconocido queda como MEDIUM."""
    rule = RULES.get(event_type)
    if rule is None:
        return "MEDIUM", port, "Evento no reconocido por las reglas; requiere revisión manual."
    severity, default_port, description = rule
    return severity, (port if port is not None else default_port), description


def weight(severity):
    return SEVERITY_WEIGHT.get(severity, 0)
