package com.waslayn.admin.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.waslayn.admin.ui.screens.AuditScreen
import com.waslayn.admin.ui.screens.ChannelsScreen
import com.waslayn.admin.ui.screens.DashboardScreen
import com.waslayn.admin.ui.screens.DepositsQueueScreen
import com.waslayn.admin.ui.screens.EnrollScreen
import com.waslayn.admin.ui.screens.FeesScreen
import com.waslayn.admin.ui.screens.KycQueueScreen
import com.waslayn.admin.ui.screens.LoginScreen
import com.waslayn.admin.ui.screens.ProductsScreen
import com.waslayn.admin.ui.screens.SupportScreen
import com.waslayn.admin.ui.screens.UsersScreen
import com.waslayn.admin.ui.screens.WithdrawalsQueueScreen
import com.waslayn.admin.ui.theme.AdminTheme
import com.waslayn.admin.viewmodel.DashboardViewModel
import com.waslayn.admin.viewmodel.LoginViewModel

object Routes {
    const val LOGIN = "login"
    const val ENROLL = "enroll"
    const val HOME = "home"
    const val KYC = "kyc"
    const val DEPOSITS = "deposits"
    const val WITHDRAWALS = "withdrawals"
    const val USERS = "users"
    const val PRODUCTS = "products"
    const val CHANNELS = "channels"
    const val FEES = "fees"
    const val SUPPORT = "support"
    const val AUDIT = "audit"
}

@Composable
fun AdminApp() {
    AdminTheme {
        val navController = rememberNavController()
        val start = if (loginVmTokenPresent()) Routes.HOME else Routes.LOGIN
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(navController = navController, startDestination = start) {
                composable(Routes.LOGIN) {
                    LoginScreen(
                        onLoggedIn = { enrolled ->
                            if (!enrolled) {
                                navController.navigate(Routes.ENROLL) {
                                    popUpTo(Routes.LOGIN) { inclusive = true }
                                }
                            } else {
                                navController.navigate(Routes.HOME) {
                                    popUpTo(Routes.LOGIN) { inclusive = true }
                                }
                            }
                        },
                    )
                }
                composable(Routes.ENROLL) {
                    EnrollScreen(
                        onDone = {
                            navController.navigate(Routes.HOME) {
                                popUpTo(Routes.LOGIN) { inclusive = true }
                            }
                        },
                    )
                }
                composable(Routes.HOME) {
                    val vm: DashboardViewModel = hiltViewModel()
                    DashboardScreen(
                        onNavigate = { route ->
                            navController.navigate(
                                when (route) {
                                    "kyc" -> Routes.KYC
                                    "deposits" -> Routes.DEPOSITS
                                    "withdrawals" -> Routes.WITHDRAWALS
                                    "users" -> Routes.USERS
                                    "products" -> Routes.PRODUCTS
                                    "channels" -> Routes.CHANNELS
                                    "fees" -> Routes.FEES
                                    "support" -> Routes.SUPPORT
                                    "audit" -> Routes.AUDIT
                                    else -> Routes.HOME
                                },
                            )
                        },
                        onLogout = {
                            vm.logout()
                            navController.navigate(Routes.LOGIN) {
                                popUpTo(Routes.HOME) { inclusive = true }
                            }
                        },
                    )
                }
                composable(Routes.KYC) { KycQueueScreen(onBack = { navController.popBackStack() }) }
                composable(Routes.DEPOSITS) { DepositsQueueScreen(onBack = { navController.popBackStack() }) }
                composable(Routes.WITHDRAWALS) { WithdrawalsQueueScreen(onBack = { navController.popBackStack() }) }
                composable(Routes.USERS) { UsersScreen(onBack = { navController.popBackStack() }) }
                composable(Routes.PRODUCTS) { ProductsScreen(onBack = { navController.popBackStack() }) }
                composable(Routes.CHANNELS) { ChannelsScreen(onBack = { navController.popBackStack() }) }
                composable(Routes.FEES) { FeesScreen(onBack = { navController.popBackStack() }) }
                composable(Routes.SUPPORT) { SupportScreen(onBack = { navController.popBackStack() }) }
                composable(Routes.AUDIT) { AuditScreen(onBack = { navController.popBackStack() }) }
            }
        }
    }
}

@Composable
private fun loginVmTokenPresent(): Boolean {
    val loginVm: LoginViewModel = hiltViewModel()
    val loggedIn by loginVm.loggedIn.collectAsStateWithLifecycle()
    return loginVm.sessionStore.isLoggedIn() || loggedIn
}
