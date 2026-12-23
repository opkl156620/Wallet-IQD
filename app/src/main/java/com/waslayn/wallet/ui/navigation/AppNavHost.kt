package com.waslayn.wallet.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.waslayn.wallet.data.SettingsStore
import com.waslayn.wallet.ui.components.FloatingBottomBar
import com.waslayn.wallet.ui.components.NavIcons
import com.waslayn.wallet.ui.rememberL
import com.waslayn.wallet.ui.screens.ActivationScreen
import com.waslayn.wallet.ui.screens.CreateAccountScreen
import com.waslayn.wallet.ui.screens.DepositProofScreen
import com.waslayn.wallet.ui.screens.DepositScreen
import com.waslayn.wallet.ui.screens.HistoryScreen
import com.waslayn.wallet.ui.screens.HomeScreen
import com.waslayn.wallet.ui.screens.KycScreen
import com.waslayn.wallet.ui.screens.NotificationsScreen
import com.waslayn.wallet.ui.screens.ProfileScreen
import com.waslayn.wallet.ui.screens.SendScreen
import com.waslayn.wallet.ui.screens.SignInScreen
import com.waslayn.wallet.ui.screens.SplashScreen
import com.waslayn.wallet.ui.screens.StoreScreen
import com.waslayn.wallet.ui.screens.WalletScreen
import com.waslayn.wallet.ui.screens.WelcomeScreen
import com.waslayn.wallet.ui.screens.WithdrawalScreen
import com.waslayn.wallet.ui.theme.WaslaynTheme
import com.waslayn.wallet.viewmodel.AuthViewModel
import com.waslayn.wallet.viewmodel.HomeViewModel

object Routes {
    const val SPLASH = "splash"
    const val WELCOME = "welcome"
    const val SIGN_IN = "sign_in"
    const val CREATE_ACCOUNT = "create_account"
    const val HOME = "home"
    const val WALLET = "wallet"
    const val STORE = "store"
    const val HISTORY = "history"
    const val ACCOUNT = "account"
    const val SEND = "send"
    const val DEPOSIT = "deposit"
    const val DEPOSIT_PROOF = "deposit_proof/{depositId}"
    const val WITHDRAWAL = "withdrawal"
    const val NOTIFICATIONS = "notifications"
    const val KYC = "kyc"
    const val ACTIVATION = "activation"
}

@Composable
fun WaslaynApp(
    settingsStore: SettingsStore,
    soundPlayer: com.waslayn.wallet.ui.SplashSoundPlayer,
) {
    val settings by settingsStore.settings.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    WaslaynTheme(themeMode = settings.themeMode, language = settings.language) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                NavHost(
                    navController = navController,
                    startDestination = Routes.SPLASH,
                ) {
                    composable(Routes.SPLASH) {
                        SplashScreen(
                            settingsStore = settingsStore,
                            soundPlayer = soundPlayer,
                            onFinished = {
                                navController.navigate(Routes.WELCOME) {
                                    popUpTo(Routes.SPLASH) { inclusive = true }
                                }
                            },
                        )
                    }

                    composable(Routes.WELCOME) {
                        WelcomeScreen(
                            settingsStore = settingsStore,
                            onSignIn = { navController.navigate(Routes.SIGN_IN) },
                            onCreateAccount = { navController.navigate(Routes.CREATE_ACCOUNT) },
                        )
                    }

                    composable(Routes.SIGN_IN) {
                        val authVm: AuthViewModel = hiltViewModel()
                        val loggedIn = authVm.sessionStore.isLoggedIn()
                        LaunchedEffect(loggedIn) {
                            if (loggedIn) navController.navigate(Routes.HOME) {
                                popUpTo(Routes.SPLASH) { inclusive = true }
                            }
                        }
                        SignInScreen(
                            onBack = { navController.popBackStack() },
                            onSuccess = {
                                navController.navigate(Routes.HOME) {
                                    popUpTo(Routes.WELCOME) { inclusive = true }
                                }
                            },
                        )
                    }

                    composable(Routes.CREATE_ACCOUNT) {
                        CreateAccountScreen(
                            onBack = { navController.popBackStack() },
                            onSuccess = {
                                navController.navigate(Routes.HOME) {
                                    popUpTo(Routes.WELCOME) { inclusive = true }
                                }
                            },
                            onEmailConfirmationRequired = {
                                navController.navigate(Routes.WELCOME) {
                                    popUpTo(Routes.WELCOME) { inclusive = true }
                                }
                            },
                        )
                    }

                    // ---- Main shell with floating bottom bar ----
                    composable(Routes.HOME) { MainShell(navController, settingsStore, Routes.HOME) { HomeRoute(settingsStore, navController) } }
                    composable(Routes.WALLET) { MainShell(navController, settingsStore, Routes.WALLET) { WalletRoute(navController) } }
                    composable(Routes.STORE) { MainShell(navController, settingsStore, Routes.STORE) { StoreRoute(navController) } }
                    composable(Routes.HISTORY) { MainShell(navController, settingsStore, Routes.HISTORY) { HistoryRoute(navController) } }
                    composable(Routes.ACCOUNT) { MainShell(navController, settingsStore, Routes.ACCOUNT) { AccountRoute(navController, settingsStore) } }

                    composable(Routes.SEND) {
                        SendScreen(onBack = { navController.popBackStack() })
                    }
                    composable(Routes.DEPOSIT) {
                        DepositScreen(onBack = { navController.popBackStack() })
                    }
                    composable(Routes.DEPOSIT_PROOF) {
                        val depositId = it.arguments?.getString("depositId") ?: ""
                        DepositProofScreen(depositId = depositId, onBack = { navController.popBackStack() })
                    }
                    composable(Routes.WITHDRAWAL) {
                        WithdrawalScreen(onBack = { navController.popBackStack() })
                    }
                    composable(Routes.NOTIFICATIONS) {
                        NotificationsScreen(onBack = { navController.popBackStack() })
                    }
                    composable(Routes.KYC) {
                        KycScreen(
                            onBack = { navController.popBackStack() },
                            onSubmitted = { navController.popBackStack() },
                        )
                    }
                    composable(Routes.ACTIVATION) {
                        ActivationScreen(
                            onBack = { navController.popBackStack() },
                            onActivated = {
                                navController.navigate(Routes.HOME) {
                                    popUpTo(Routes.HOME) { inclusive = true }
                                }
                            },
                        )
                    }
                }
            }
            // Floating bar only on main destinations.
            val current = navController.currentBackStackEntryFlow.collectAsStateWithLifecycle(initialValue = null).value
            val currentRoute = current?.destination?.route
            if (currentRoute in setOf(Routes.HOME, Routes.WALLET, Routes.STORE, Routes.HISTORY, Routes.ACCOUNT)) {
                FloatingBottomBar(
                    selectedRoute = currentRoute!!,
                    items = listOf(
                        Triple(Routes.HOME, NavIcons.Home, rememberL("الرئيسية", "Home")),
                        Triple(Routes.WALLET, NavIcons.Wallet, rememberL("المحفظة", "Wallet")),
                        Triple(Routes.STORE, NavIcons.Store, rememberL("المتجر", "Store")),
                        Triple(Routes.HISTORY, NavIcons.History, rememberL("السجل", "History")),
                        Triple(Routes.ACCOUNT, NavIcons.Account, rememberL("حسابي", "Account")),
                    ),
                    onSelect = { route ->
                        if (route != currentRoute) {
                            navController.navigate(route) {
                                popUpTo(Routes.HOME) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    },
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun MainShell(
    navController: NavHostController,
    settingsStore: SettingsStore,
    route: String,
    content: @Composable () -> Unit,
) {
    // Content is padded for the floating bar (72dp) so nothing is hidden.
    Box(modifier = Modifier.fillMaxSize().padding(bottom = 84.dp)) {
        content()
    }
}

@Composable
private fun HomeRoute(settingsStore: SettingsStore, navController: NavHostController) {
    val vm: HomeViewModel = hiltViewModel()
    HomeScreen(
        settingsStore = settingsStore,
        onSend = { navController.navigate(Routes.SEND) },
        onReceive = { navController.navigate(Routes.WALLET) },
        onDeposit = { navController.navigate(Routes.DEPOSIT) },
        onWithdraw = { navController.navigate(Routes.WITHDRAWAL) },
        onNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
        onGoToKyc = { navController.navigate(Routes.KYC) },
        onGoToActivation = { navController.navigate(Routes.ACTIVATION) },
        onSignOut = {
            vm.signOut()
            navController.navigate(Routes.WELCOME) {
                popUpTo(Routes.HOME) { inclusive = true }
            }
        },
    )
}

@Composable
private fun WalletRoute(navController: NavHostController) {
    WalletScreen(onBack = { navController.navigate(Routes.HOME) })
}

@Composable
private fun StoreRoute(navController: NavHostController) {
    StoreScreen(onBack = { navController.navigate(Routes.HOME) })
}

@Composable
private fun HistoryRoute(navController: NavHostController) {
    HistoryScreen(onBack = { navController.navigate(Routes.HOME) })
}

@Composable
private fun AccountRoute(navController: NavHostController, settingsStore: SettingsStore) {
    val sessionVm: com.waslayn.wallet.viewmodel.SessionViewModel = hiltViewModel()
    ProfileScreen(
        settingsStore = settingsStore,
        sessionStore = sessionVm.sessionStore,
        onBack = { navController.navigate(Routes.HOME) },
        onGoToKyc = { navController.navigate(Routes.KYC) },
        onGoToActivation = { navController.navigate(Routes.ACTIVATION) },
        onSignOut = {
            sessionVm.clear()
            navController.navigate(Routes.WELCOME) {
                popUpTo(Routes.HOME) { inclusive = true }
            }
        },
    )
}
