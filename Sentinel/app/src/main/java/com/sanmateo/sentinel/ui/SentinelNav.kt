package com.sanmateo.sentinel.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sanmateo.sentinel.data.PrefsManager
import com.sanmateo.sentinel.ui.screens.BlockedIpsScreen
import com.sanmateo.sentinel.ui.screens.EventDetailScreen
import com.sanmateo.sentinel.ui.screens.EventsScreen
import com.sanmateo.sentinel.ui.screens.LoginScreen
import com.sanmateo.sentinel.ui.screens.PortalScreen
import com.sanmateo.sentinel.ui.screens.SettingsScreen
import com.sanmateo.sentinel.ui.screens.WapSimulatorScreen
import com.sanmateo.sentinel.ui.screens.CierreScreen
import com.sanmateo.sentinel.ui.screens.Web2Screen
import kotlinx.coroutines.delay

/** Rutas de navegación de la app. */
object Routes {
    const val LOGIN = "login"
    const val EVENTS = "events"
    const val DETAIL = "detail/{id}"
    const val BLOCKED = "blocked"
    const val SETTINGS = "settings"
    const val PORTAL = "portal"
    const val WAP = "wap"
    const val WEB2 = "web2"
    const val CIERRE = "cierre"
    fun detail(id: Int) = "detail/$id"
}

/** Raíz de la app: NavHost (Navigation Compose) + control de la sesión de 10 minutos. */
@Composable
fun SentinelRoot(vm: SentinelViewModel) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val startDestination = remember { if (PrefsManager.isLoggedIn) Routes.EVENTS else Routes.LOGIN }

    // Mensajes del ViewModel -> Snackbar
    LaunchedEffect(Unit) {
        vm.messages.collect { snackbar.showSnackbar(it) }
    }

    // La sesión dura 10 minutos: si vence, se cierra y se manda al login
    LaunchedEffect(Unit) {
        while (true) {
            delay(3000)
            if (nav.currentDestination?.route != Routes.LOGIN && !PrefsManager.isLoggedIn) {
                expireSession(nav, vm)
            }
        }
    }

    Surface(color = MaterialTheme.colorScheme.background) {
        NavHost(navController = nav, startDestination = startDestination) {

            composable(Routes.LOGIN) {
                val loading by vm.loginLoading.collectAsState()
                val error by vm.loginError.collectAsState()
                LoginScreen(
                    loading = loading,
                    error = error,
                    snackbar = snackbar,
                    onLogin = { server, user, password ->
                        vm.login(server, user, password) {
                            nav.navigate(Routes.EVENTS) {
                                popUpTo(Routes.LOGIN) { inclusive = true }
                            }
                        }
                    }
                )
            }

            composable(Routes.EVENTS) {
                EventsScreen(
                    vm = vm,
                    snackbar = snackbar,
                    onOpenEvent = { id -> nav.navigate(Routes.detail(id)) },
                    onBlocked = { nav.navigate(Routes.BLOCKED) },
                    onSettings = { nav.navigate(Routes.SETTINGS) },
                    onLogout = { logout(nav, vm) },
                    onSessionExpired = { expireSession(nav, vm) }
                )
            }

            composable(
                route = Routes.DETAIL,
                arguments = listOf(navArgument("id") { type = NavType.IntType })
            ) { entry ->
                EventDetailScreen(
                    eventId = entry.arguments?.getInt("id") ?: -1,
                    vm = vm,
                    snackbar = snackbar,
                    onBack = { nav.popBackStack() }
                )
            }

            composable(Routes.BLOCKED) {
                BlockedIpsScreen(vm = vm, snackbar = snackbar, onBack = { nav.popBackStack() })
            }

            composable(Routes.SETTINGS) {
                SettingsScreen(
                    vm = vm,
                    snackbar = snackbar,
                    onBack = { nav.popBackStack() },
                    onLogout = { logout(nav, vm) },
                    onOpenPortal = { nav.navigate(Routes.PORTAL) },
                    onOpenWap = { nav.navigate(Routes.WAP) },
                    onOpenWeb2 = { nav.navigate(Routes.WEB2) },
                    onOpenCierre = { nav.navigate(Routes.CIERRE) }
                )
            }

            composable(Routes.PORTAL) {
                PortalScreen(onBack = { nav.popBackStack() })
            }

            composable(Routes.WAP) {
                WapSimulatorScreen(onBack = { nav.popBackStack() })
            }

            composable(Routes.WEB2) {
                Web2Screen(onBack = { nav.popBackStack() })
            }

            composable(Routes.CIERRE) {
                CierreScreen(onBack = { nav.popBackStack() })
            }
        }
    }
}

private fun goToLogin(nav: NavHostController) {
    nav.navigate(Routes.LOGIN) {
        popUpTo(nav.graph.id) { inclusive = true }
        launchSingleTop = true
    }
}

private fun logout(nav: NavHostController, vm: SentinelViewModel) {
    vm.logout()
    goToLogin(nav)
}

private fun expireSession(nav: NavHostController, vm: SentinelViewModel) {
    vm.logout()
    vm.message("Tu sesión expiró. Inicia sesión de nuevo.")
    goToLogin(nav)
}
