"""Pruebas rápidas del backend con SQLite en memoria: python test_api.py"""
import time
from app import create_app

app = create_app("sqlite:///:memory:", start_simulator=False)
c = app.test_client()

def login(u, p):
    r = c.post("/api/login", json={"username": u, "password": p}); return r
def H(t): return {"Authorization": "Bearer " + t}

assert login("admin", "mal").status_code == 401
admin = login("admin", "admin123").get_json()
analyst = login("analista", "analista123").get_json()
assert admin["role"] == "admin" and analyst["role"] == "analyst"
assert c.get("/api/events").status_code == 401
assert c.get("/api/events", headers={"Authorization": "Bearer xx"}).status_code == 401

# clasificación
now = int(time.time() * 1000)
r = c.post("/api/events", headers=H(analyst["token"]),
           json={"type": "MALWARE_C2", "source_ip": "45.1.2.3", "dest_ip": "192.168.1.5", "occurred_at": now - 20000})
e = r.get_json(); assert r.status_code == 201 and e["severity"] == "CRITICAL" and e["port"] == 4444 and e["status"] == "OPEN"
n = c.post("/api/events", headers=H(analyst["token"]), json={"type": "NORMAL", "source_ip": "8.8.8.8", "dest_ip": "192.168.1.9"}).get_json()
assert n["severity"] == "LOW"
assert c.post("/api/events", headers=H(analyst["token"]), json={"type": "X"}).status_code == 400

# stats: MTTD ~20s, MTTR sin datos
s = c.get("/api/stats", headers=H(analyst["token"])).get_json()
assert s["total"] == 2 and s["open"] == 2 and s["mttr_seconds"] is None and 9 < s["mttd_seconds"] < 11, s

# resolver manual
time.sleep(0.2)
rr = c.post(f"/api/events/{e['id']}/resolve", headers=H(analyst["token"])).get_json()
assert rr["status"] == "RESOLVED" and rr["resolved_by"] == "analista" and not rr["auto_resolved"]
s = c.get("/api/stats", headers=H(analyst["token"])).get_json()
assert s["open"] == 1 and s["mttr_seconds"] is not None

# roles
assert c.put("/api/settings", headers=H(analyst["token"]), json={"auto_response": True}).status_code == 403
assert c.post("/api/simulate", headers=H(analyst["token"])).status_code == 403
assert c.delete("/api/events", headers=H(analyst["token"])).status_code == 403

# SOAR
st = c.put("/api/settings", headers=H(admin["token"]), json={"auto_response": True}).get_json()
assert st["auto_response"] is True
a = c.post("/api/events", headers=H(analyst["token"]), json={"type": "BRUTE_FORCE", "source_ip": "77.7.7.7", "dest_ip": "192.168.1.7"}).get_json()
ev = [x for x in c.get("/api/events", headers=H(admin["token"])).get_json() if x["id"] == a["id"]][0]
assert ev["status"] == "RESOLVED" and ev["auto_resolved"] and ev["resolved_by"] == "sentinel"
b = c.get("/api/blocked", headers=H(admin["token"])).get_json(); assert len(b) == 1 and b[0]["ip"] == "77.7.7.7"
low = c.post("/api/events", headers=H(analyst["token"]), json={"type": "PORT_SCAN", "source_ip": "9.9.9.9", "dest_ip": "192.168.1.8"}).get_json()
assert [x for x in c.get("/api/events", headers=H(admin["token"])).get_json() if x["id"] == low["id"]][0]["status"] == "OPEN"
assert c.delete(f"/api/blocked/{b[0]['id']}", headers=H(admin["token"])).status_code == 200
assert len(c.get("/api/actions", headers=H(admin["token"])).get_json()) > 3

# simulador + usuarios + limpiar
assert c.post("/api/simulate", headers=H(admin["token"]), json={"count": 6}).get_json()["created"] == 6
assert c.post("/api/users", headers=H(admin["token"]), json={"username": "nuevo", "password": "clave123", "role": "analyst"}).status_code == 201
assert login("nuevo", "clave123").status_code == 200
assert c.delete("/api/events", headers=H(admin["token"])).status_code == 200
assert c.get("/api/stats", headers=H(admin["token"])).get_json()["total"] == 0
print("TODAS LAS PRUEBAS OK")
