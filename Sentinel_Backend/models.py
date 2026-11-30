from flask_sqlalchemy import SQLAlchemy

db = SQLAlchemy()


class User(db.Model):
    __tablename__ = "users"
    id = db.Column(db.Integer, primary_key=True)
    username = db.Column(db.String(50), unique=True, nullable=False)
    full_name = db.Column(db.String(100), nullable=False, default="")
    password_hash = db.Column(db.String(255), nullable=False)
    role = db.Column(db.String(20), nullable=False, default="analyst")  # admin | analyst


class Event(db.Model):
    __tablename__ = "events"
    id = db.Column(db.Integer, primary_key=True)
    type = db.Column(db.String(30), nullable=False)
    severity = db.Column(db.String(10), nullable=False)
    source_ip = db.Column(db.String(45), nullable=False)
    dest_ip = db.Column(db.String(45), nullable=False)
    port = db.Column(db.Integer, nullable=True)
    description = db.Column(db.Text, nullable=False)
    occurred_at = db.Column(db.BigInteger, nullable=False)   # ms epoch: cuándo ocurrió
    detected_at = db.Column(db.BigInteger, nullable=False)   # ms epoch: cuándo lo detectó Sentinel
    status = db.Column(db.String(10), nullable=False, default="OPEN")
    resolved_at = db.Column(db.BigInteger, nullable=True)
    auto_resolved = db.Column(db.Boolean, nullable=False, default=False)
    resolved_by = db.Column(db.String(50), nullable=True)
    origin = db.Column(db.String(20), nullable=False, default="api", server_default="api")  # sensor | simulator | api

    def to_dict(self):
        return {
            "id": self.id,
            "origin": self.origin,
            "type": self.type,
            "severity": self.severity,
            "source_ip": self.source_ip,
            "dest_ip": self.dest_ip,
            "port": self.port,
            "description": self.description,
            "occurred_at": self.occurred_at,
            "detected_at": self.detected_at,
            "status": self.status,
            "resolved_at": self.resolved_at,
            "auto_resolved": self.auto_resolved,
            "resolved_by": self.resolved_by,
        }


class BlockedIp(db.Model):
    __tablename__ = "blocked_ips"
    id = db.Column(db.Integer, primary_key=True)
    ip = db.Column(db.String(45), unique=True, nullable=False)
    reason = db.Column(db.String(200), nullable=False)
    blocked_at = db.Column(db.BigInteger, nullable=False)
    event_id = db.Column(db.Integer, nullable=True)
    enforced = db.Column(db.Boolean, nullable=False, default=False, server_default=db.text("0"))  # ¿bloqueada en el firewall real?

    def to_dict(self):
        return {"id": self.id, "ip": self.ip, "reason": self.reason,
                "blocked_at": self.blocked_at, "event_id": self.event_id,
                "enforced": bool(self.enforced)}


class ActionLog(db.Model):
    """Bitácora de lo que hace Sentinel (SOAR) y los usuarios."""
    __tablename__ = "action_log"
    id = db.Column(db.Integer, primary_key=True)
    timestamp = db.Column(db.BigInteger, nullable=False)
    actor = db.Column(db.String(50), nullable=False)
    action = db.Column(db.String(50), nullable=False)
    detail = db.Column(db.String(300), nullable=False)

    def to_dict(self):
        return {"id": self.id, "timestamp": self.timestamp, "actor": self.actor,
                "action": self.action, "detail": self.detail}


class Setting(db.Model):
    __tablename__ = "settings"
    key = db.Column(db.String(50), primary_key=True)
    value = db.Column(db.String(100), nullable=False)
