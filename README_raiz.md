# Sentinel

Sistema de clasificación de eventos de red para un SOC (Security Operations Center), con app móvil Android.
Proyecto de **Desarrollo de App Móviles** – Fundación Universitaria San Mateo (Lic. Daniel Fernando Medina Toscano).

## Estructura

| Carpeta | Contenido |
|---|---|
| `Sentinel/` | App Android (Kotlin + Jetpack Compose, Material 3, Navigation Compose, ViewModel). Ver `Sentinel/README.md` |
| `Sentinel_Backend/` | Servidor Flask + MySQL, sensor de red (scapy) y respuesta automática. Ver `Sentinel_Backend/README.md` |

## Cómo correrlo

1. Iniciar MySQL en XAMPP y ejecutar `Sentinel_Backend/iniciar_servidor.bat`.
2. Abrir `Sentinel/` en Android Studio y ejecutar en el emulador (el servidor se alcanza en `http://10.0.2.2:5000`).
3. Iniciar sesión (la sesión dura 10 minutos y luego pide login de nuevo).

## Patrones de diseño

Singleton (EventRepository, PrefsManager, ApiClient), Factory (EventFactory), Observer (EventObserver) y Adapter (EventCard + LazyColumn).
