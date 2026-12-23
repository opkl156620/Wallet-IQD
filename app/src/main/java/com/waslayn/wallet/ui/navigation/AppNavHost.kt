package com.waslayn.wallet.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.waslayn.wallet.data.SettingsStore
import com.waslayn.wallet.data.ThemeMode
import com.waslayn.wallet.ui.components.FloatingBottomBar
import com.waslayn.wallet.ui.screens.AmountScreen
import com.waslayn.wallet.ui.screens.ConfirmScreen
import com.waslayn.wallet.ui.screens.CreateAccountScreen
import com.waslayn.wallet.ui.screens.DemoHomeScreen
import com.waslayn.wallet.ui.screens.DemoWalletScreen
import com.waslayn.wallet.ui.screens.LockedStationScreen
import com.waslayn.wallet.ui.screens.MyAccountScreen
import com.waslayn.wallet.ui.screens.PendingKycScreen
import com.waslayn.wallet.ui.screens.ReceiveScreen
import com.waslayn.wallet.ui.screens.RecipientScreen
import com.waslayn.wallet.ui.screens.ReviewRecipientScreen
import com.waslayn.wallet.ui.screens.ReviewTransferScreen
import com.waslayn.wallet.ui.screens.SignInScreen
import com.waslayn.wallet.ui.screens.SplashScreen
import com.waslayn.wallet.ui.screens.TestProfileScreen
import com.waslayn.wallet.ui.screens.TransferResultScreen
import com.waslayn.wallet.ui.screens.VerifyingScreen
import com.waslayn.wallet.ui.screens.WelcomeScreen
import com.waslayn.wallet.ui.SplashSoundPlayer
import com.waslayn.wallet.ui.theme.LocalIsDarkTheme
import com.waslayn.wallet.ui.theme.WaslaynTheme
import com.waslayn.wallet.viewmodel.SendViewModel

object Routes {
    const val WELCOME = "welcome"
    const val SIGN_IN = "sign_in"
    const val CREATE_ACCOUNT = "create_account"
    const val PENDING = "pending"
    const val TEST_PROFILE = "test_profile"
    const val DEMO_HOME = "demo_home"
    const val DEMO_WALLET = "demo_wallet"
    const val DEMO_STORE = "demo_store"
    const val DEMO_HISTORY = "demo_history"
    const val DEMO_ACCOUNT = "demo_account"
    const val SEND_RECIPIENT = "send_recipient"
    const val SEND_AMOUNT = "send_amount"
    const val REVIEW_RECIPIENT = "review_recipient"
    const val REVIEW_TRANSFER = "review_transfer"
    const val CONFIRM = "confirm"
    const val RESULT = "result"
    const val VERIFYING = "verifying"
    const val RECEIVE = "receive"
}

val DEMO_STATIONS = setOf(
    Routes.DEMO_HOME,
    Routes.DEMO_WALLET,
    Routes.DEMO_STORE,
    Routes.DEMO_HISTORY,
    Routes.DEMO_ACCOUNT,
)

@Composable
fun WaslaynApp(
    settingsStore: SettingsStore,
    soundPlayer: SplashSoundPlayer,
) {
    val settings by settingsStore.settings.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    val showBottomBar = currentRoute in DEMO_STATIONS

    // The opening overlay covers the already-composed welcome screen.
    var showSplash by remember { mutableStateOf(true) }

    WaslaynTheme(themeMode = settings.themeMode, language = settings.language) {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                if (showBottomBar) {
                    FloatingBottomBar(
                        selectedRoute = currentRoute ?: Routes.DEMO_HOME,
                        onSelect = { route ->
                            navController.navigate(route) {
                                popUpTo(Routes.DEMO_HOME) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                    )
                }
            },
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                NavHost(
                    navController = navController,
                    startDestination = Routes.WELCOME,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    waslaynGraph(navController, settingsStore)
                }
                if (showSplash) {
                    SplashScreen(
                        settingsStore = settingsStore,
                        soundPlayer = soundPlayer,
                        onFinished = { showSplash = false },
                    )
                }
            }
        }
    }
}

private fun NavGraphBuilder.waslaynGraph(
    navController: NavController,
    settingsStore: SettingsStore,
) {
    fun exitToWelcome() {
        navController.navigate(Routes.WELCOME) {
            popUpTo(0) { inclusive = true }
            launchSingleTop = true
        }
    }

    composable(Routes.WELCOME) {
        WelcomeScreen(
            settingsStore = settingsStore,
            onSignIn = { navController.navigate(Routes.SIGN_IN) },
            onCreateAccount = { navController.navigate(Routes.CREATE_ACCOUNT) },
            onExploreDemo = {
                navController.navigate(Routes.DEMO_HOME) {
                    popUpTo(Routes.WELCOME) { saveState = true }
                    launchSingleTop = true
                }
            },
        )
    }

    composable(Routes.SIGN_IN) {
        SignInScreen(
            onBack = { navController.popBackStack() },
            onSignedIn = {
                navController.navigate(Routes.TEST_PROFILE) {
                    popUpTo(Routes.WELCOME) { inclusive = false }
                    launchSingleTop = true
                }
            },
        )
    }

    composable(Routes.CREATE_ACCOUNT) {
        CreateAccountScreen(
            onBack = { navController.popBackStack() },
            onSubmitted = { navController.navigate(Routes.PENDING) },
        )
    }

    composable(Routes.PENDING) {
        PendingKycScreen(onExit = { exitToWelcome() })
    }

    composable(Routes.TEST_PROFILE) {
        TestProfileScreen(onExit = { exitToWelcome() })
    }

    composable(Routes.DEMO_HOME) {
        DemoHomeScreen(
            settingsStore = settingsStore,
            onSend = { navController.navigate(Routes.SEND_RECIPIENT) },
            onReceive = { navController.navigate(Routes.RECEIVE) },
            onWallet = { navController.navigate(Routes.DEMO_WALLET) },
            onRecovery = { route ->
                when (route) {
                    "verifying" -> navController.navigate(Routes.VERIFYING)
                    "result" -> navController.navigate(Routes.RESULT)
                }
            },
        )
    }

    composable(Routes.DEMO_WALLET) {
        DemoWalletScreen(
            settingsStore = settingsStore,
            onSend = { navController.navigate(Routes.SEND_RECIPIENT) },
            onReceive = { navController.navigate(Routes.RECEIVE) },
            onBack = { navController.navigate(Routes.DEMO_HOME) },
        )
    }

    composable(Routes.DEMO_STORE) {
        LockedStationScreen(
            titleRes = com.waslayn.wallet.R.string.store_locked_title,
            bodyRes = com.waslayn.wallet.R.string.store_locked_body,
            onBack = { navController.navigate(Routes.DEMO_HOME) },
        )
    }

    composable(Routes.DEMO_HISTORY) {
        LockedStationScreen(
            titleRes = com.waslayn.wallet.R.string.history_locked_title,
            bodyRes = com.waslayn.wallet.R.string.history_locked_body,
            onBack = { navController.navigate(Routes.DEMO_HOME) },
        )
    }

    composable(Routes.DEMO_ACCOUNT) {
        MyAccountScreen(
            settingsStore = settingsStore,
            onExitDemo = { exitToWelcome() },
        )
    }

    composable(Routes.RECEIVE) {
        ReceiveScreen(onBack = { navController.popBackStack() })
    }

    // Send flow: one activity-scoped SendViewModel for the whole flow, so the
    // recovery (verifying -> result) path works without a send_recipient entry.
    composable(Routes.SEND_RECIPIENT) {
        val sendViewModel: SendViewModel = hiltViewModel(
            viewModelStoreOwner = navController.context as androidx.activity.ComponentActivity,
        )
        RecipientScreen(
            onBack = { navController.popBackStack() },
            onContinue = { navController.navigate(Routes.SEND_AMOUNT) },
            viewModel = sendViewModel,
        )
    }

    composable(Routes.SEND_AMOUNT) {
        val sendViewModel: SendViewModel = hiltViewModel(
            viewModelStoreOwner = navController.context as androidx.activity.ComponentActivity,
        )
        AmountScreen(
            settingsStore = settingsStore,
            onBack = { navController.popBackStack() },
            onContinue = { navController.navigate(Routes.REVIEW_RECIPIENT) },
            viewModel = sendViewModel,
        )
    }

    composable(Routes.REVIEW_RECIPIENT) {
        val sendViewModel: SendViewModel = hiltViewModel(
            viewModelStoreOwner = navController.context as androidx.activity.ComponentActivity,
        )
        ReviewRecipientScreen(
            settingsStore = settingsStore,
            onBack = { navController.popBackStack() },
            onContinue = { navController.navigate(Routes.REVIEW_TRANSFER) },
            onEdit = {
                sendViewModel.resetForNewSend()
                navController.navigate(Routes.SEND_RECIPIENT) {
                    popUpTo(Routes.SEND_RECIPIENT) { inclusive = true }
                }
            },
            viewModel = sendViewModel,
        )
    }

    composable(Routes.REVIEW_TRANSFER) {
        val sendViewModel: SendViewModel = hiltViewModel(
            viewModelStoreOwner = navController.context as androidx.activity.ComponentActivity,
        )
        ReviewTransferScreen(
            settingsStore = settingsStore,
            onBack = { navController.popBackStack() },
            onConfirm = { navController.navigate(Routes.CONFIRM) },
            onEditAmount = {
                sendViewModel.resetForNewSend()
                navController.navigate(Routes.SEND_AMOUNT) {
                    popUpTo(Routes.SEND_AMOUNT) { inclusive = true }
                }
            },
            viewModel = sendViewModel,
        )
    }

    composable(Routes.CONFIRM) {
        val sendViewModel: SendViewModel = hiltViewModel(
            viewModelStoreOwner = navController.context as androidx.activity.ComponentActivity,
        )
        ConfirmScreen(
            onBack = { navController.popBackStack() },
            onConfirmed = { navController.navigate(Routes.RESULT) },
            viewModel = sendViewModel,
        )
    }

    composable(Routes.RESULT) {
        val sendViewModel: SendViewModel = hiltViewModel(
            viewModelStoreOwner = navController.context as androidx.activity.ComponentActivity,
        )
        TransferResultScreen(
            settingsStore = settingsStore,
            onDone = {
                sendViewModel.finishResult()
                navController.navigate(Routes.DEMO_HOME) {
                    popUpTo(Routes.DEMO_HOME) { inclusive = true }
                }
            },
            viewModel = sendViewModel,
        )
    }

    composable(Routes.VERIFYING) {
        val sendViewModel: SendViewModel = hiltViewModel(
            viewModelStoreOwner = navController.context as androidx.activity.ComponentActivity,
        )
        VerifyingScreen(
            onBack = { navController.popBackStack() },
            onVerified = { navController.navigate(Routes.RESULT) },
            viewModel = sendViewModel,
        )
    }
}
