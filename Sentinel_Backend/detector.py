"""Detección de ataques a partir de paquetes reales (sin machine learning: umbrales por ventana de tiempo).

Cada paquete llega con feed(). Si un patrón supera su umbral se devuelve una Alert.
  PORT_SCAN   : una IP externa manda SYN a muchos puertos distintos en pocos segundos.
  BRUTE_FORCE : una IP externa abre muchas conexiones nuevas al MISMO puerto de acceso remoto (SSH, RDP, Telnet, FTP, VNC).
  DDOS        : llegan cientos de SYN al mismo puerto en pocos segundos (inundación SYN).
  MALWARE_C2  : este equipo habla con una IP que está en la lista negra (blocklist.txt).
El MTTD sale del primer paquete sospechoso: occurred_at = hora del primer SYN del patrón.
"""
import ipaddress
from collections import Counter, defaultdict, deque
from dataclasses import dataclass
from functools import lru_cache

SENSITIVE_PORTS = {21, 22, 23, 3389, 5900}


@dataclass
class Alert:
    type: str
    source_ip: str      # la IP "atacante" (externa)
    dest_ip: str        # este equipo
    port: int | None
    occurred_at: int    # ms epoch del primer paquete del patrón
    detail: str


@lru_cache(maxsize=4096)
def _special(ip):
    try:
        a = ipaddress.ip_address(ip)
    except ValueError:
        return True
    return (a.is_loopback or a.is_multicast or a.is_unspecified or a.is_link_local or a.is_reserved
            or a.version != 4 or ip == "255.255.255.255")


class Detector:
    def __init__(self, local_ips, protected=(), allowlist=(), blocklist=(),
                 scan_ports=15, scan_window=10, brute_attempts=10, brute_window=30,
                 ddos_syns=200, ddos_window=5, cooldown=60, ignore_special=True):
        self.local = set(local_ips)
        self.protected = set(protected)      # router, este equipo: nunca son "atacantes"
        self.allowlist = set(allowlist)
        self.blocklist = set(blocklist)
        self.scan_ports, self.scan_window = scan_ports, scan_window
        self.brute_attempts, self.brute_window = brute_attempts, brute_window
        self.ddos_syns, self.ddos_window = ddos_syns, ddos_window
        self.cooldown = cooldown
        self.ignore_special = ignore_special
        self._scan = defaultdict(deque)      # src -> (ts, dport)
        self._brute = defaultdict(deque)     # (src, dport) -> ts
        self._flood = defaultdict(deque)     # dport -> (ts, src)
        self._last = {}                      # (tipo, ip) -> ts de la última alerta
        self._n = 0

    # ---- utilidades ----
    def _ignored(self, ip):
        return ip in self.protected or ip in self.allowlist or (self.ignore_special and _special(ip))

    def _cool(self, kind, ip, ts):
        if ts - self._last.get((kind, ip), float("-inf")) < self.cooldown:
            return False
        self._last[(kind, ip)] = ts
        return True

    @staticmethod
    def _prune(q, limit, key=lambda x: x):
        while q and key(q[0]) < limit:
            q.popleft()

    def _gc(self, ts):
        for table, key in ((self._scan, lambda x: x[0]), (self._flood, lambda x: x[0]), (self._brute, lambda x: x)):
            for k in [k for k, q in table.items() if not q or key(q[-1]) < ts - 120]:
                del table[k]
        self._last = {k: v for k, v in self._last.items() if ts - v < self.cooldown}

    # ---- análisis ----
    def feed(self, ts, src, dst, dport, syn, size=0):
        alerts = []
        self._n += 1
        if self._n % 20000 == 0:
            self._gc(ts)

        # MALWARE_C2: tráfico entre este equipo y una IP de la lista negra
        remote = local = None
        if src in self.blocklist and dst in self.local:
            remote, local = src, dst
        elif dst in self.blocklist and src in self.local:
            remote, local = dst, src
        if remote and self._cool("MALWARE_C2", remote, ts):
            alerts.append(Alert("MALWARE_C2", remote, local, dport or None, int(ts * 1000),
                                f"Tráfico con la IP {remote}, que está en la lista negra"))

        # El resto solo mira conexiones nuevas (SYN) que llegan desde afuera hacia este equipo
        if not syn or dst not in self.local or src in self.local or self._ignored(src):
            return alerts

        # PORT_SCAN
        q = self._scan[src]
        q.append((ts, dport))
        self._prune(q, ts - self.scan_window, key=lambda x: x[0])
        ports = {p for _, p in q}
        if len(ports) >= self.scan_ports:
            if self._cool("PORT_SCAN", src, ts):
                alerts.append(Alert("PORT_SCAN", src, dst, None, int(q[0][0] * 1000),
                                    f"{len(ports)} puertos distintos en {self.scan_window} s"))
            q.clear()

        # BRUTE_FORCE
        if dport in SENSITIVE_PORTS:
            b = self._brute[(src, dport)]
            b.append(ts)
            self._prune(b, ts - self.brute_window)
            if len(b) >= self.brute_attempts:
                if self._cool("BRUTE_FORCE", src, ts):
                    alerts.append(Alert("BRUTE_FORCE", src, dst, dport, int(b[0] * 1000),
                                        f"{len(b)} conexiones al puerto {dport} en {self.brute_window} s"))
                b.clear()

        # DDOS (inundación SYN al mismo puerto)
        f = self._flood[dport]
        f.append((ts, src))
        self._prune(f, ts - self.ddos_window, key=lambda x: x[0])
        if len(f) >= self.ddos_syns:
            top = Counter(s for _, s in f).most_common(1)[0][0]
            if self._cool("DDOS", dport, ts):
                alerts.append(Alert("DDOS", top, dst, dport, int(f[0][0] * 1000),
                                    f"{len(f)} SYN al puerto {dport} en {self.ddos_window} s"))
            f.clear()
        return alerts
