"""Sensor de red de Sentinel: vigila el tráfico REAL de este equipo y manda los ataques al servidor.

Uso (como Administrador, con Npcap instalado; viene con Wireshark):
    python sensor.py
    python sensor.py --server http://localhost:5000 --iface "Wi-Fi"
    python sensor.py --list-ifaces
"""
import argparse
import json
import queue
import threading
import time
import urllib.error
import urllib.request

from detector import Alert, Detector

TYPE_LABEL = {"PORT_SCAN": "Escaneo de puertos", "BRUTE_FORCE": "Fuerza bruta", "DDOS": "Inundación SYN (DoS)",
              "MALWARE_C2": "Tráfico con IP de la lista negra"}


def log(msg):
    print(time.strftime("[%H:%M:%S] ") + msg, flush=True)


class Poster(threading.Thread):
    """Manda las alertas al servidor en segundo plano para no frenar la captura."""

    def __init__(self, server, user, password):
        super().__init__(daemon=True)
        self.server, self.user, self.password = server.rstrip("/"), user, password
        self.token = None
        self.q = queue.Queue()

    def send(self, alert: Alert):
        self.q.put(alert)

    def _call(self, path, body, auth=True):
        req = urllib.request.Request(self.server + path, data=json.dumps(body).encode(), method="POST",
                                     headers={"Content-Type": "application/json"})
        if auth and self.token:
            req.add_header("Authorization", "Bearer " + self.token)
        with urllib.request.urlopen(req, timeout=8) as r:
            return json.loads(r.read().decode())

    def login(self):
        self.token = self._call("/api/login", {"username": self.user, "password": self.password}, auth=False)["token"]

    def run(self):
        while True:
            a = self.q.get()
            payload = {"type": a.type, "source_ip": a.source_ip, "dest_ip": a.dest_ip, "port": a.port,
                       "occurred_at": a.occurred_at, "origin": "sensor"}
            for attempt in range(3):
                try:
                    if not self.token:
                        self.login()
                    e = self._call("/api/events", payload)
                    log(f"ENVIADO  {TYPE_LABEL.get(a.type, a.type)} desde {a.source_ip} → {e['severity']} "
                        f"(evento #{e['id']}, {e['status']}) · {a.detail}")
                    break
                except urllib.error.HTTPError as exc:
                    if exc.code == 401:
                        self.token = None
                    else:
                        log(f"ERROR del servidor ({exc.code}) al enviar la alerta")
                        break
                except (urllib.error.URLError, OSError):
                    log("No se pudo conectar con el servidor, reintentando...")
                    time.sleep(2)


def load_blocklist(path):
    try:
        with open(path, encoding="utf-8") as f:
            return {l.strip() for l in f if l.strip() and not l.lstrip().startswith("#")}
    except OSError:
        return set()


def main():
    ap = argparse.ArgumentParser(description="Sensor de red de Sentinel")
    ap.add_argument("--server", default="http://localhost:5000")
    ap.add_argument("--user", default="sensor")
    ap.add_argument("--password", default="sensor123")
    ap.add_argument("--iface", help="interfaz de red (por defecto la principal)")
    ap.add_argument("--list-ifaces", action="store_true")
    ap.add_argument("--blocklist", default="blocklist.txt")
    ap.add_argument("--allow", default="", help="IPs que nunca se consideran atacantes, separadas por coma")
    ap.add_argument("--scan-ports", type=int, default=15, help="puertos distintos para marcar un escaneo")
    ap.add_argument("--brute-attempts", type=int, default=10, help="conexiones al mismo puerto de acceso remoto")
    ap.add_argument("--ddos-syns", type=int, default=200, help="SYN al mismo puerto en 5 s")
    ap.add_argument("--lab-loopback", action="store_true", help="SOLO PRUEBAS: no ignora 127.x.x.x")
    args = ap.parse_args()

    from scapy.all import IP, TCP, conf, get_if_list, sniff
    if args.list_ifaces:
        print("\n".join(get_if_list()))
        return

    import firewall
    local = set(firewall.own_ips())
    protected = set(local)
    gw = firewall.default_gateway()
    if gw:
        protected.add(gw)
    protected |= {x.strip() for x in args.allow.split(",") if x.strip()}
    blocklist = load_blocklist(args.blocklist)

    det = Detector(local, protected=protected, blocklist=blocklist, scan_ports=args.scan_ports,
                   brute_attempts=args.brute_attempts, ddos_syns=args.ddos_syns,
                   ignore_special=not args.lab_loopback)
    poster = Poster(args.server, args.user, args.password)
    poster.start()

    def handle(pkt):
        if IP not in pkt:
            return
        ip = pkt[IP]
        if TCP in pkt:
            flags = int(pkt[TCP].flags)
            dport, syn = pkt[TCP].dport, bool(flags & 0x02) and not (flags & 0x10)
        else:
            dport, syn = 0, False
        for alert in det.feed(float(pkt.time), ip.src, ip.dst, dport, syn, len(pkt)):
            poster.send(alert)

    iface = args.iface or conf.iface
    log(f"Sentinel Sensor en marcha · interfaz: {iface} · IPs de este equipo: {', '.join(sorted(local))}")
    log(f"Protegidas (nunca atacantes): {', '.join(sorted(protected))} · lista negra: {len(blocklist)} IPs")
    log(f"Servidor: {args.server} · umbrales: escaneo {args.scan_ports} puertos, fuerza bruta {args.brute_attempts} conexiones, DoS {args.ddos_syns} SYN")
    try:
        try:
            sniff(iface=iface, filter="ip", prn=handle, store=False)
        except Exception as exc:
            if "libpcap" not in str(exc) and "filter" not in str(exc).lower():
                raise
            log("No se pudo usar el filtro de captura; se captura todo y se filtra en Python.")
            sniff(iface=iface, prn=handle, store=False)
    except PermissionError:
        log("ERROR: ejecuta el sensor como Administrador.")
    except KeyboardInterrupt:
        log("Sensor detenido.")


if __name__ == "__main__":
    main()
