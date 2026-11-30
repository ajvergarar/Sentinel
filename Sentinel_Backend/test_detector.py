"""Pruebas del detector con paquetes sintéticos: python test_detector.py"""
from detector import Detector

ME, ROUTER, ATT = "192.168.20.197", "192.168.20.1", "192.168.20.45"
def mk(**kw): return Detector({ME}, protected={ME, ROUTER}, blocklist={"6.6.6.6"}, **kw)
def kinds(alerts): return [a.type for a in alerts]

# escaneo: 15 puertos en 3 s
d = mk(); out = []
for i in range(20): out += d.feed(100 + i * 0.15, ATT, ME, 1000 + i, True)
assert kinds(out) == ["PORT_SCAN"], out
assert out[0].source_ip == ATT and out[0].occurred_at == 100_000   # MTTD sale del primer SYN

# escaneo lento (fuera de la ventana de 10 s): no alerta
d = mk(); out = []
for i in range(30): out += d.feed(100 + i * 2, ATT, ME, 1000 + i, True)
assert out == []

# fuerza bruta SSH: 12 conexiones al 22 en 6 s; alerta con puerto 22, sin PORT_SCAN ni DDOS
d = mk(); out = []
for i in range(12): out += d.feed(200 + i * 0.5, ATT, ME, 22, True)
assert kinds(out) == ["BRUTE_FORCE"] and out[0].port == 22

# un puerto normal (80) con pocas conexiones no es fuerza bruta
d = mk(); out = []
for i in range(30): out += d.feed(300 + i * 0.5, ATT, ME, 80, True)
assert out == []

# SYN flood: 250 SYN al 80 en 2 s
d = mk(); out = []
for i in range(250): out += d.feed(400 + i * 0.008, f"45.1.{i % 50}.9", ME, 80, True)
assert kinds(out) == ["DDOS"] and out[0].port == 80

# nmap -p- rápido (muchos puertos distintos): escaneo, NO DDoS
d = mk(); out = []
for i in range(1000): out += d.feed(500 + i * 0.002, ATT, ME, 1 + i, True)
assert kinds(out) == ["PORT_SCAN"], kinds(out)

# lista negra: saliente y entrante, una sola alerta por cooldown
d = mk(); a = d.feed(600, ME, "6.6.6.6", 443, True) + d.feed(601, "6.6.6.6", ME, 50000, False) + d.feed(700, ME, "6.6.6.6", 443, True)
assert kinds(a) == ["MALWARE_C2", "MALWARE_C2"] and a[0].source_ip == "6.6.6.6" and a[0].dest_ip == ME

# protecciones: router, este equipo, loopback y multicast nunca son atacantes
d = mk(); out = []
for src in (ROUTER, "127.0.0.1", "224.0.0.251", "169.254.3.3"):
    for i in range(300): out += d.feed(800 + i * 0.01, src, ME, 1000 + i, True)
assert out == []
# tráfico saliente de este equipo (él abre conexiones) no genera alertas
d = mk(); out = []
for i in range(300): out += d.feed(900 + i * 0.01, ME, "8.8.8.8", 1 + i, True)
assert out == []
# paquetes que no son SYN (tráfico normal ya establecido) no cuentan
d = mk(); out = []
for i in range(500): out += d.feed(1000 + i * 0.01, ATT, ME, 443, False)
assert out == []
# cooldown: el mismo atacante no repite la alerta cada segundo
d = mk(); out = []
for r in range(5):
    for i in range(20): out += d.feed(1100 + r * 12 + i * 0.1, ATT, ME, 2000 + r * 100 + i, True)
assert kinds(out).count("PORT_SCAN") == 1
print("PRUEBAS DEL DETECTOR OK")
