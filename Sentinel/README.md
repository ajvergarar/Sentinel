# Sentinel Mobile (Android + Kotlin + Jetpack Compose)

App móvil de Sentinel, un sistema de clasificación de eventos de red para un SOC (Security Operations Center).
Desarrollo de App Móviles – Fundación Universitaria San Mateo. Se conecta al servidor de la carpeta `Sentinel_Backend` (Flask + MySQL).

**Problema que resuelve:** un analista de un SOC recibe cientos de alertas de red. Sentinel las clasifica por severidad
(escaneo de puertos, fuerza bruta, C2, DDoS, exfiltración), mide el tiempo de detección (MTTD) y de respuesta (MTTR),
y responde solo bloqueando la IP atacante. La app móvil permite monitorear y responder desde el celular.

## Cómo abrirlo
1. Primero enciende el servidor (ver `Sentinel_Backend/README.md`).
2. Android Studio → **Open** → carpeta `Sentinel` (la que tiene `settings.gradle.kts`) → **Use JVM 21** → esperar el Gradle Sync.
3. Ejecutar en el emulador. Entra con `admin / admin123` o `analista / analista123`. La sesión dura 10 minutos y después vuelve a pedir el login.

## Estructura del proyecto
```
com.sanmateo.sentinel
├── MainActivity.kt        única Activity: setContent { SentinelTheme { SentinelRoot } }
├── SentinelApp.kt         Application (inicializa PrefsManager)
├── data/                  ApiClient, EventRepository, EventObserver, PrefsManager
├── model/                 Models (data class / enum), EventFactory
├── util/                  TimeUtils, UrlUtils
└── ui/
    ├── SentinelViewModel.kt   estado de la app (StateFlow) + acciones
    ├── SentinelNav.kt         NavHost, rutas y control de la sesión de 10 min
    ├── theme/Theme.kt         MaterialTheme: colores y tipografía de Sentinel
    └── screens/               LoginScreen, EventsScreen, EventDetailScreen,
                               BlockedIpsScreen, SettingsScreen, Components
```

## Pantallas (@Composable)
| Función | Qué muestra | Componentes |
|---|---|---|
| `LoginScreen` | Login con el logo y la dirección del servidor | `Column`, `OutlinedTextField`, `Button` |
| `EventsScreen` | Métricas (Abiertos, MTTD, MTTR) y lista de eventos | `Scaffold`, `TopAppBar`, `LazyColumn`, `DropdownMenu`, `AlertDialog` |
| `EventDetailScreen` | Detalle del evento y botón para resolver | `Scaffold`, `Card`, `Row` |
| `BlockedIpsScreen` | IPs bloqueadas por la respuesta automática | `LazyColumn`, `AlertDialog` |
| `SettingsScreen` | Cuenta, servidor, frecuencia y opciones del admin | `Switch`, `RadioButton` |
| `Components.kt` | `SentinelCard`, `SeverityChip`, `EventCard` reutilizables | `Card`, `Surface`, `Box` |

## Estado en Compose
- **State hoisting:** `LoginScreen` no sabe qué hace el login; recibe `loading`, `error` y el evento `onLogin` desde afuera.
- **`remember` / `mutableStateOf`:** estado local de cada pantalla (menú abierto, diálogos, interruptores).
- **`rememberSaveable`:** campos del login y diálogos sobreviven a la rotación de la pantalla.
- **`ViewModel` + `StateFlow`:** `SentinelViewModel` guarda eventos, métricas, IPs bloqueadas y ajustes; se lee con `collectAsState()`.
- **Validación:** el login rechaza usuario o contraseña vacíos; los ajustes de servidor se revierten si el servidor responde con error.

## Navegación (Navigation Compose)
`NavHost` con 5 rutas: `login`, `events`, `detail/{id}`, `blocked`, `settings`. El detalle recibe el `id` del evento como
argumento (`NavType.IntType`). Cerrar sesión limpia la pila (`popUpTo`) y vuelve al login.

## Persistencia y ciclo de vida
- `SharedPreferences` (`PrefsManager`): sesión, servidor, monitoreo y frecuencia.
- MySQL en el servidor: eventos, usuarios, IPs bloqueadas, ajustes y bitácora.
- La sesión dura **10 minutos** (token firmado en el servidor + hora de login en la app); al vencer se vuelve al login.
- `ViewModel` + `rememberSaveable` mantienen el estado al rotar. La consulta al servidor corre con `repeatOnLifecycle(STARTED)`: se pausa sola cuando la app no está visible.

## Patrones de diseño
| Patrón | Dónde | Para qué |
|---|---|---|
| Singleton | `EventRepository`, `PrefsManager`, `ApiClient` | Una sola fuente de datos, sesión y cliente HTTP |
| Factory | `EventFactory` | Construir eventos, métricas e IPs a partir del JSON del servidor |
| Observer | `EventObserver` + `EventRepository` + `SentinelViewModel` | El ViewModel se suscribe y la UI se recompone cuando llegan datos |
| Adapter | `EventCard` + `LazyColumn` | Convierten cada `NetworkEvent` (dato) en un elemento visual de la lista |

## Kotlin usado
- Nulabilidad: `port: Int?`, `resolvedAt: Long?`, `resolvedBy: String?`, `?.`, `?:`.
- Corrutinas: `viewModelScope`, `LaunchedEffect`, red en `Dispatchers.IO`.
- `data class`, `enum class`, `object`, extensiones (`Severity.color()`), lambdas como eventos (`onClick`, `onLogin`).
- Roles: el administrador ve opciones extra (simular tráfico, limpiar, respuesta automática, firewall).

## Funcionalidades
Login con roles (administrador / analista) · clasificación y severidad · MTTD y MTTR reales · respuesta automática (SOAR)
· bloqueo real en el Firewall de Windows · sensor de red real (`Sentinel_Backend/sensor.py`) · IPs bloqueadas · ajustes.
