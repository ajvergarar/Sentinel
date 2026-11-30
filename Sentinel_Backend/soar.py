"""Respuesta automática (SOAR): bloquea la IP de origen y cierra el evento."""
import time

import firewall
from classifier import weight
from models import ActionLog, BlockedIp, Setting, db

AUTO_MIN_SEVERITY = 3  # HIGH y CRITICAL


def now_ms():
    return int(time.time() * 1000)


def get_setting(key, default="0"):
    row = db.session.get(Setting, key)
    return row.value if row else default


def set_setting(key, value):
    row = db.session.get(Setting, key)
    if row is None:
        db.session.add(Setting(key=key, value=str(value)))
    else:
        row.value = str(value)
    db.session.commit()


def log_action(actor, action, detail):
    db.session.add(ActionLog(timestamp=now_ms(), actor=actor, action=action, detail=detail[:300]))


def apply_auto_response(event):
    """Si la respuesta automática está activa y el evento es grave: bloquea la IP y lo resuelve."""
    if get_setting("auto_response") != "1":
        return False
    if weight(event.severity) < AUTO_MIN_SEVERITY:
        return False

    if BlockedIp.query.filter_by(ip=event.source_ip).first() is None:
        enforced, note = False, ""
        # El bloqueo real solo se aplica a eventos que NO son simulados y si el administrador lo activó
        if get_setting("real_firewall") == "1" and event.origin != "simulator":
            enforced, note = firewall.block(event.source_ip)
        db.session.add(BlockedIp(ip=event.source_ip, event_id=event.id, enforced=enforced,
                                 reason=f"{event.type} ({event.severity})", blocked_at=now_ms()))
        detail = f"Bloqueada {event.source_ip} por {event.type}"
        if note:
            detail += f" · Firewall: {note}"
        log_action("sentinel", "BLOCK_IP", detail)

    event.status = "RESOLVED"
    event.resolved_at = now_ms()
    event.auto_resolved = True
    event.resolved_by = "sentinel"
    log_action("sentinel", "AUTO_RESOLVE", f"Evento #{event.id} resuelto automáticamente")
    db.session.commit()
    return True
