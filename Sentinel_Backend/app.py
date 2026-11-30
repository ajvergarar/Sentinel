import functools
import random
import threading
import time

from flask import Flask, g, jsonify, request, send_from_directory
from itsdangerous import BadSignature, SignatureExpired, URLSafeTimedSerializer
from sqlalchemy import func, inspect, text
from sqlalchemy.engine import make_url
from werkzeug.security import check_password_hash, generate_password_hash

import config
import firewall
from classifier import RULES, classify
from models import ActionLog, BlockedIp, Event, Setting, User, db
from soar import apply_auto_response, get_setting, log_action, now_ms, set_setting


def ensure_database(url):
    """Con MySQL, crea la base de datos 'sentinel' si no existe (XAMPP debe estar encendido)."""
    parsed = make_url(url)
    if not parsed.drivername.startswith("mysql"):
        return
    import pymysql
    conn = pymysql.connect(host=parsed.host or "localhost", port=parsed.port or 3306,
                           user=parsed.username, password=parsed.password or "")
    try:
        with conn.cursor() as cur:
            cur.execute(f"CREATE DATABASE IF NOT EXISTS `{parsed.database}` "
                        "CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci")
        conn.commit()
    finally:
        conn.close()


def create_app(database_url=None, start_simulator=True):
    url = database_url or config.DATABASE_URL
    ensure_database(url)

    app = Flask(__name__, static_folder="static")
    app.config["SQLALCHEMY_DATABASE_URI"] = url
    app.config["SQLALCHEMY_TRACK_MODIFICATIONS"] = False
    db.init_app(app)
    serializer = URLSafeTimedSerializer(config.SECRET_KEY, salt="sentinel-auth")

    with app.app_context():
        db.create_all()
        ensure_columns()
        seed(app)

    # ---------------- Autenticación ----------------
    def auth_required(role=None):
        def decorator(fn):
            @functools.wraps(fn)
            def wrapper(*args, **kwargs):
                header = request.headers.get("Authorization", "")
                if not header.startswith("Bearer "):
                    return jsonify(error="Falta iniciar sesión"), 401
                try:
                    data = serializer.loads(header[7:], max_age=config.TOKEN_MAX_AGE)
                except SignatureExpired:
                    return jsonify(error="La sesión expiró"), 401
                except BadSignature:
                    return jsonify(error="Token inválido"), 401
                user = db.session.get(User, data["uid"])
                if user is None:
                    return jsonify(error="Usuario no existe"), 401
                if role and user.role != role:
                    return jsonify(error="Solo el administrador puede hacer esto"), 403
                g.user = user
                return fn(*args, **kwargs)
            return wrapper
        return decorator

    # ---------------- Páginas ----------------
    @app.get("/")
    def index():
        return send_from_directory(app.static_folder, "index.html")

    @app.get("/api/health")
    def health():
        return jsonify(status="ok", app="Sentinel")

    # ---------------- Login ----------------
    @app.post("/api/login")
    def login():
        body = request.get_json(silent=True) or {}
        username = (body.get("username") or "").strip()
        password = body.get("password") or ""
        user = User.query.filter_by(username=username).first()
        if user is None or not check_password_hash(user.password_hash, password):
            return jsonify(error="Usuario o contraseña incorrectos"), 401
        token = serializer.dumps({"uid": user.id, "role": user.role})
        log_action(user.username, "LOGIN", "Inicio de sesión")
        db.session.commit()
        return jsonify(token=token, username=user.username, full_name=user.full_name, role=user.role)

    @app.get("/api/me")
    @auth_required()
    def me():
        u = g.user
        return jsonify(username=u.username, full_name=u.full_name, role=u.role)

    @app.post("/api/users")
    @auth_required("admin")
    def create_user():
        body = request.get_json(silent=True) or {}
        username = (body.get("username") or "").strip()
        password = body.get("password") or ""
        role = body.get("role", "analyst")
        if not username or len(password) < 6 or role not in ("admin", "analyst"):
            return jsonify(error="Datos inválidos (usuario, contraseña de 6+ y rol admin/analyst)"), 400
        if User.query.filter_by(username=username).first():
            return jsonify(error="Ese usuario ya existe"), 409
        db.session.add(User(username=username, full_name=body.get("full_name", ""), role=role,
                            password_hash=generate_password_hash(password)))
        log_action(g.user.username, "CREATE_USER", f"Usuario {username} ({role})")
        db.session.commit()
        return jsonify(ok=True), 201

    # ---------------- Eventos ----------------
    def ingest(payload):
        """Crea un evento: lo clasifica por reglas, lo guarda y aplica la respuesta automática."""
        etype = payload.get("type", "")
        severity, port, description = classify(etype, payload.get("port"))
        detected = now_ms()
        occurred = int(payload.get("occurred_at") or detected)
        origin = payload.get("origin") if payload.get("origin") in ("sensor", "simulator", "api") else "api"
        event = Event(origin=origin, type=etype, severity=severity,
                      source_ip=payload["source_ip"], dest_ip=payload["dest_ip"],
                      port=port, description=description,
                      occurred_at=min(occurred, detected), detected_at=detected)
        db.session.add(event)
        db.session.commit()
        apply_auto_response(event)
        return event

    @app.post("/api/events")
    @auth_required()
    def create_event():
        body = request.get_json(silent=True) or {}
        if not body.get("source_ip") or not body.get("dest_ip") or not body.get("type"):
            return jsonify(error="Faltan type, source_ip o dest_ip"), 400
        return jsonify(ingest(body).to_dict()), 201

    @app.get("/api/events")
    @auth_required()
    def list_events():
        limit = min(int(request.args.get("limit", 100)), 500)
        events = Event.query.order_by(Event.id.desc()).limit(limit).all()
        return jsonify([e.to_dict() for e in events])

    @app.post("/api/events/<int:event_id>/resolve")
    @auth_required()
    def resolve_event(event_id):
        event = db.session.get(Event, event_id)
        if event is None:
            return jsonify(error="Evento no encontrado"), 404
        if event.status == "RESOLVED":
            return jsonify(event.to_dict())
        event.status = "RESOLVED"
        event.resolved_at = now_ms()
        event.resolved_by = g.user.username
        log_action(g.user.username, "RESOLVE", f"Evento #{event.id} resuelto manualmente")
        db.session.commit()
        return jsonify(event.to_dict())

    @app.delete("/api/events")
    @auth_required("admin")
    def clear_events():
        Event.query.delete()
        log_action(g.user.username, "CLEAR_EVENTS", "Se borraron todos los eventos")
        db.session.commit()
        return jsonify(ok=True)

    # ---------------- Métricas ----------------
    @app.get("/api/stats")
    @auth_required()
    def stats():
        total = db.session.query(func.count(Event.id)).scalar() or 0
        open_count = Event.query.filter_by(status="OPEN").count()
        mttd = db.session.query(func.avg(Event.detected_at - Event.occurred_at)).scalar()
        mttr = (db.session.query(func.avg(Event.resolved_at - Event.detected_at))
                .filter(Event.resolved_at.isnot(None)).scalar())
        return jsonify(
            total=total, open=open_count,
            mttd_seconds=float(mttd) / 1000 if mttd is not None else None,
            mttr_seconds=float(mttr) / 1000 if mttr is not None else None,
            blocked=BlockedIp.query.count(),
        )

    # ---------------- Respuesta automática / IPs bloqueadas ----------------
    def settings_json():
        available, message = firewall.available()
        return jsonify(auto_response=get_setting("auto_response") == "1",
                       simulator=get_setting("simulator") == "1",
                       firewall=get_setting("real_firewall") == "1",
                       firewall_available=available, firewall_message=message)

    @app.get("/api/settings")
    @auth_required()
    def get_settings():
        return settings_json()

    @app.put("/api/settings")
    @auth_required("admin")
    def put_settings():
        body = request.get_json(silent=True) or {}
        if body.get("firewall"):
            ok, msg = firewall.available()
            if not ok:
                return jsonify(error=msg), 400
        for key, stored in (("auto_response", "auto_response"), ("simulator", "simulator"),
                            ("firewall", "real_firewall")):
            if key in body:
                set_setting(stored, "1" if body[key] else "0")
                log_action(g.user.username, "SETTING", f"{key} = {bool(body[key])}")
        db.session.commit()
        return settings_json()

    @app.get("/api/blocked")
    @auth_required()
    def blocked_list():
        rows = BlockedIp.query.order_by(BlockedIp.id.desc()).all()
        return jsonify([r.to_dict() for r in rows])

    @app.delete("/api/blocked/<int:blocked_id>")
    @auth_required("admin")
    def unblock(blocked_id):
        row = db.session.get(BlockedIp, blocked_id)
        if row is None:
            return jsonify(error="No encontrada"), 404
        note = ""
        if row.enforced:
            _, note = firewall.unblock(row.ip)
            note = f" · Firewall: {note}"
        log_action(g.user.username, "UNBLOCK_IP", f"Desbloqueada {row.ip}{note}")
        db.session.delete(row)
        db.session.commit()
        return jsonify(ok=True)

    @app.get("/api/actions")
    @auth_required()
    def actions():
        rows = ActionLog.query.order_by(ActionLog.id.desc()).limit(100).all()
        return jsonify([r.to_dict() for r in rows])

    # ---------------- Simulador de tráfico ----------------
    @app.post("/api/simulate")
    @auth_required("admin")
    def simulate():
        count = max(1, min(int((request.get_json(silent=True) or {}).get("count", 5)), 50))
        created = [simulated_event().to_dict() for _ in range(count)]
        return jsonify(created=len(created))

    def simulated_event():
        now = now_ms()
        return ingest({
            "type": random.choice(list(RULES.keys())),
            "source_ip": f"{random.randint(11, 222)}.{random.randint(0, 254)}.{random.randint(0, 254)}.{random.randint(1, 254)}",
            "dest_ip": f"192.168.{random.randint(0, 9)}.{random.randint(2, 253)}",
            "occurred_at": now - random.randint(3_000, 60_000),
            "origin": "simulator",
        })

    def simulator_loop():
        while True:
            time.sleep(config.SIMULATOR_INTERVAL)
            try:
                with app.app_context():
                    if get_setting("simulator") == "1":
                        simulated_event()
            except Exception as exc:  # el hilo nunca debe morir
                print("Simulador:", exc)

    if start_simulator:
        threading.Thread(target=simulator_loop, daemon=True).start()

    return app


def ensure_columns():
    """Agrega las columnas nuevas si la base de datos ya existía de una versión anterior."""
    wanted = {
        "events": [("origin", "VARCHAR(20) NOT NULL DEFAULT 'api'")],
        "blocked_ips": [("enforced", "BOOLEAN NOT NULL DEFAULT 0")],
    }
    inspector = inspect(db.engine)
    for table, columns in wanted.items():
        existing = {c["name"] for c in inspector.get_columns(table)}
        for name, ddl in columns:
            if name not in existing:
                db.session.execute(text(f"ALTER TABLE {table} ADD COLUMN {name} {ddl}"))
    db.session.commit()


def seed(app):
    defaults = [("admin", "Administrador Sentinel", "admin", "admin123"),
                ("analista", "Analista SOC", "analyst", "analista123"),
                ("sensor", "Sensor de red", "analyst", "sensor123")]  # usuario del sensor
    for username, full_name, role, password in defaults:
        if User.query.filter_by(username=username).first() is None:
            db.session.add(User(username=username, full_name=full_name, role=role,
                                password_hash=generate_password_hash(password)))
    for key, value in (("auto_response", "0"), ("simulator", "0"), ("real_firewall", "0")):
        if db.session.get(Setting, key) is None:
            db.session.add(Setting(key=key, value=value))
    db.session.commit()


if __name__ == "__main__":
    application = create_app()
    print(f"Sentinel corriendo en http://localhost:{config.PORT}")
    application.run(host=config.HOST, port=config.PORT, debug=False, use_reloader=False, threaded=True)
