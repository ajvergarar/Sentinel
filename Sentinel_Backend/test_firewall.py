"""Pruebas del bloqueo real SIN tocar ningún firewall (se reemplaza subprocess por un falso): python test_firewall.py"""
import os, sqlite3, subprocess, tempfile, time
import config, firewall
from app import create_app

calls = []
class Proc:
    def __init__(self, code=0, out=b"Ok."): self.returncode, self.stdout = code, out
fail_add = {"on": False}
def fake_run(cmd, **kw):
    calls.append(cmd)
    if cmd[0] == "route":
        return Proc(0, b"  0.0.0.0          0.0.0.0     192.168.20.1   192.168.20.197     25\n")
    if fail_add["on"] and "add" in cmd:
        return Proc(1, b"Acceso denegado")
    return Proc()
firewall._run = fake_run
firewall._is_windows = lambda: True
firewall.is_admin = lambda: True
firewall.own_ips = lambda: {"127.0.0.1", "192.168.20.197"}
config.FIREWALL_MODE = "auto"

# --- protecciones y validación ---
assert firewall.default_gateway() == "192.168.20.1"
for bad in ["127.0.0.1", "0.0.0.0", "224.0.0.1", "169.254.1.1", "255.255.255.255", "192.168.20.197", "192.168.20.1", "no-es-ip", "1.2.3.4; calc", "::1"]:
    ok, msg = firewall.block(bad)
    assert not ok, bad
assert not any(c[0] == "netsh" for c in calls), "no debe ejecutar netsh con IPs inválidas o protegidas"

# --- bloqueo correcto: reglas de entrada y salida, sin shell ---
calls.clear()
ok, msg = firewall.block("45.12.8.3")
assert ok and "45.12.8.3" in msg, msg
netsh = [c for c in calls if c[0] == "netsh"]
assert [c[3] for c in netsh] == ["delete", "add", "add"], netsh
assert netsh[1][5] == "name=Sentinel-Block-45.12.8.3" and "dir=in" in netsh[1] and "action=block" in netsh[1] and "remoteip=45.12.8.3" in netsh[1]
assert "dir=out" in netsh[2]
ok, _ = firewall.unblock("45.12.8.3"); assert ok and calls[-1][3:5] == ["delete", "rule"]
fail_add["on"] = True; ok, msg = firewall.block("45.12.8.4"); assert not ok and "netsh falló" in msg; fail_add["on"] = False

# --- sin admin / sin Windows ---
firewall.is_admin = lambda: False
ok, msg = firewall.available(); assert not ok and "administrador" in msg
firewall.is_admin = lambda: True; firewall._is_windows = lambda: False
ok, msg = firewall.available(); assert not ok and "Windows" in msg
firewall._is_windows = lambda: True

# --- integración con el servidor ---
app = create_app("sqlite:///:memory:", start_simulator=False); c = app.test_client()
def H(t): return {"Authorization": "Bearer " + t}
tok = lambda u, p: c.post("/api/login", json={"username": u, "password": p}).get_json()["token"]
admin, sensor = tok("admin", "admin123"), tok("sensor", "sensor123")
s = c.get("/api/settings", headers=H(admin)).get_json()
assert s["firewall"] is False and s["firewall_available"] is True
assert c.put("/api/settings", headers=H(admin), json={"firewall": True}).get_json()["firewall"] is True
c.put("/api/settings", headers=H(admin), json={"auto_response": True})

calls.clear()
e = c.post("/api/events", headers=H(sensor), json={"type": "BRUTE_FORCE", "source_ip": "45.12.8.3", "dest_ip": "192.168.20.197", "origin": "sensor"}).get_json()
assert e["origin"] == "sensor"
b = {x["ip"]: x for x in c.get("/api/blocked", headers=H(admin)).get_json()}
assert b["45.12.8.3"]["enforced"] is True and any(x[0] == "netsh" for x in calls)

# eventos simulados NUNCA tocan el firewall
calls.clear()
c.post("/api/simulate", headers=H(admin), json={"count": 20})
assert not any(x[0] == "netsh" for x in calls)
assert all(not x["enforced"] for x in c.get("/api/blocked", headers=H(admin)).get_json() if x["ip"] != "45.12.8.3")

# IP protegida (router): se registra pero NO se bloquea de verdad
calls.clear()
c.post("/api/events", headers=H(sensor), json={"type": "DDOS", "source_ip": "192.168.20.1", "dest_ip": "192.168.20.197", "origin": "sensor"})
b = {x["ip"]: x for x in c.get("/api/blocked", headers=H(admin)).get_json()}
assert b["192.168.20.1"]["enforced"] is False and not any(x[0] == "netsh" for x in calls)

# desbloquear borra la regla real
calls.clear()
assert c.delete(f"/api/blocked/{b['45.12.8.3']['id']}", headers=H(admin)).status_code == 200
assert any(x[0] == "netsh" and "delete" in x for x in calls)
acts = " ".join(a["detail"] for a in c.get("/api/actions", headers=H(admin)).get_json()); assert "Firewall" in acts

# sin permisos de admin de Windows no se puede activar el bloqueo real
firewall.is_admin = lambda: False
r = c.put("/api/settings", headers=H(admin), json={"firewall": True}); assert r.status_code == 400 and "administrador" in r.get_json()["error"]
firewall.is_admin = lambda: True

# --- migración: una base de datos vieja (sin origin/enforced) se actualiza sola ---
path = os.path.join(tempfile.mkdtemp(), "viejo.db")
con = sqlite3.connect(path)
con.executescript("""CREATE TABLE events (id INTEGER PRIMARY KEY, type VARCHAR(30) NOT NULL, severity VARCHAR(10) NOT NULL,
 source_ip VARCHAR(45) NOT NULL, dest_ip VARCHAR(45) NOT NULL, port INTEGER, description TEXT NOT NULL, occurred_at BIGINT NOT NULL,
 detected_at BIGINT NOT NULL, status VARCHAR(10) NOT NULL, resolved_at BIGINT, auto_resolved BOOLEAN NOT NULL, resolved_by VARCHAR(50));
CREATE TABLE blocked_ips (id INTEGER PRIMARY KEY, ip VARCHAR(45) UNIQUE NOT NULL, reason VARCHAR(200) NOT NULL, blocked_at BIGINT NOT NULL, event_id INTEGER);
INSERT INTO events VALUES (1,'DDOS','CRITICAL','1.1.1.1','192.168.1.1',80,'x',1,2,'OPEN',NULL,0,NULL);
INSERT INTO blocked_ips VALUES (1,'1.1.1.1','DDOS',1,1);""")
con.commit(); con.close()
app2 = create_app("sqlite:///" + path, start_simulator=False); c2 = app2.test_client()
t2 = c2.post("/api/login", json={"username": "sensor", "password": "sensor123"}).get_json()["token"]
ev = c2.get("/api/events", headers=H(t2)).get_json()[0]; assert ev["origin"] == "api"
assert c2.get("/api/blocked", headers=H(t2)).get_json()[0]["enforced"] is False
print("PRUEBAS DE FIREWALL OK")
