package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.auth.GoogleAuthHelper
import com.example.data.model.PlatformConfig
import com.example.data.model.ServiceType
import com.example.data.remote.VtuGatewayClient
import com.example.data.repository.IbDataRepository
import com.example.data.repository.ThemePreferencesRepository
import com.example.ui.components.ReceiptModalSheet
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.OnboardingProfileScreen
import com.example.ui.screens.ProfileAndSupportScreen
import com.example.ui.screens.ServiceDestination
import com.example.ui.screens.ServicesHubScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.IBDataTheme
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.IbDataViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

enum class MainNavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home),
    SERVICES("Services", Icons.Filled.GridView, Icons.Outlined.GridView),
    TRANSACTIONS("Transactions", Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong),
    WALLET("Wallet", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val themePrefs = remember(context) { ThemePreferencesRepository(context.applicationContext) }
            val darkMode by themePrefs.darkModeFlow.collectAsStateWithLifecycle(initialValue = false)

            IBDataTheme(darkTheme = darkMode) {
                AppContent(themePrefs = themePrefs)
            }
        }
    }
}

@Composable
fun AppContent(themePrefs: ThemePreferencesRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var autoSignInAttempted by remember { mutableStateOf(Firebase.auth.currentUser != null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (!autoSignInAttempted && Firebase.auth.currentUser == null) {
            GoogleAuthHelper.attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                    autoSignInAttempted = true
                },
                onUnauthenticated = {
                    autoSignInAttempted = true
                },
                scope = scope
            )
        }
    }

    if (currentUser == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            AuthenticatedIbDataShell(
                currentUserId = uid,
                themePrefs = themePrefs,
                onSignOut = {
                    GoogleAuthHelper.signOut(credentialManager, scope) {
                        currentUser = null
                    }
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedIbDataShell(
    currentUserId: String,
    themePrefs: ThemePreferencesRepository,
    onSignOut: () -> Unit
) {
    val viewModel: IbDataViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                IbDataViewModel(
                    repository = IbDataRepository(db),
                    gatewayClient = VtuGatewayClient(),
                    themePrefs = themePrefs,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val txState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val notifState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val refState by viewModel.referralsState.collectAsStateWithLifecycle()
    val ticketState by viewModel.supportTicketsState.collectAsStateWithLifecycle()
    val catalogState by viewModel.serviceCatalogState.collectAsStateWithLifecycle()
    val configState by viewModel.platformConfigState.collectAsStateWithLifecycle()
    val adminAccountState by viewModel.adminAccountState.collectAsStateWithLifecycle()

    val darkModeEnabled by viewModel.darkModeEnabled.collectAsStateWithLifecycle()
    val hideBalance by viewModel.hideBalance.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val banner by viewModel.actionBanner.collectAsStateWithLifecycle()
    val latestReceipt by viewModel.latestReceipt.collectAsStateWithLifecycle()
    val meterVerification by viewModel.meterVerification.collectAsStateWithLifecycle()
    val smartcardVerification by viewModel.smartcardVerification.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(banner) {
        banner?.let {
            snackbarHostState.showSnackbar(it.message)
            viewModel.clearBanner()
        }
    }

    val profile = (profileState as? UiState.Success)?.data
    val transactions = (txState as? UiState.Success)?.data ?: emptyList()
    val notifications = (notifState as? UiState.Success)?.data ?: emptyList()
    val referrals = (refState as? UiState.Success)?.data ?: emptyList()
    val tickets = (ticketState as? UiState.Success)?.data ?: emptyList()
    val catalog = (catalogState as? UiState.Success)?.data ?: emptyList()
    val platformConfig = (configState as? UiState.Success)?.data ?: PlatformConfig()
    val adminAccount = (adminAccountState as? UiState.Success)?.data

    var activeTab by remember { mutableStateOf(MainNavTab.HOME) }
    var serviceDestination by remember { mutableStateOf<ServiceDestination?>(null) }
    var showAdminDashboard by remember { mutableStateOf(false) }

    if (latestReceipt != null) {
        ReceiptModalSheet(
            tx = latestReceipt!!,
            onDismiss = { viewModel.clearLatestReceipt() },
            onMessage = { viewModel.showBanner(it) }
        )
    }

    // Loading state before profile resolves
    if (profileState is UiState.Loading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    // Customer onboarding step if phone number not yet captured
    if (profile != null && !profile.profileCompleted) {
        OnboardingProfileScreen(
            initialName = profile.fullName,
            email = profile.email,
            isSubmitting = isSubmitting,
            onSubmit = { name, phone, ref -> viewModel.completeOnboarding(name, phone, ref) }
        )
        return
    }

    if (showAdminDashboard && adminAccount != null) {
        val adminViewModel: AdminViewModel = viewModel(
            key = "admin_$currentUserId",
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                    val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                    AdminViewModel(IbDataRepository(db), currentUserId)
                }
            }
        )
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                AdminDashboardScreen(
                    adminAccount = adminAccount,
                    adminViewModel = adminViewModel,
                    platformConfig = platformConfig,
                    catalog = catalog,
                    onBack = { showAdminDashboard = false }
                )
            }
        }
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        MainNavTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    activeTab = tab
                                    if (tab != MainNavTab.SERVICES) serviceDestination = null
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("bottom_nav_${tab.name}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        MainNavTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    activeTab = tab
                                    if (tab != MainNavTab.SERVICES) serviceDestination = null
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f).fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxSize()
                    ) {
                        when (activeTab) {
                            MainNavTab.HOME -> HomeDashboardScreen(
                                profile = profile,
                                transactions = transactions,
                                notifications = notifications,
                                platformConfig = platformConfig,
                                darkModeEnabled = darkModeEnabled,
                                hideBalance = hideBalance,
                                onToggleDarkMode = viewModel::toggleDarkMode,
                                onToggleHideBalance = viewModel::toggleHideBalance,
                                onFundWalletClick = { activeTab = MainNavTab.WALLET },
                                onServiceShortcut = { dest ->
                                    serviceDestination = dest
                                    activeTab = MainNavTab.SERVICES
                                },
                                onReferClick = { activeTab = MainNavTab.PROFILE },
                                onViewAllTransactions = { activeTab = MainNavTab.TRANSACTIONS },
                                onTransactionClick = viewModel::openReceipt,
                                onMarkNotificationRead = viewModel::markNotificationRead
                            )

                            MainNavTab.SERVICES -> ServicesHubScreen(
                                activeDestination = serviceDestination,
                                catalog = catalog,
                                pinHistory = transactions.filter { it.serviceType == ServiceType.RECHARGE_PIN.name },
                                isSubmitting = isSubmitting,
                                meterVerification = meterVerification,
                                smartcardVerification = smartcardVerification,
                                onSelectDestination = { dest ->
                                    viewModel.clearVerifications()
                                    serviceDestination = dest
                                },
                                onBuyData = viewModel::purchaseData,
                                onBuyAirtime = viewModel::purchaseAirtime,
                                onGeneratePins = viewModel::generateRechargePins,
                                onVerifyMeter = viewModel::verifyMeter,
                                onPayElectricity = viewModel::payElectricity,
                                onVerifySmartcard = viewModel::verifySmartcard,
                                onSubscribeCable = viewModel::subscribeCableTv,
                                onOpenReceipt = viewModel::openReceipt
                            )

                            MainNavTab.TRANSACTIONS -> TransactionsScreen(
                                transactions = transactions,
                                onTransactionClick = viewModel::openReceipt
                            )

                            MainNavTab.WALLET -> WalletScreen(
                                profile = profile,
                                platformConfig = platformConfig,
                                transactions = transactions,
                                isSubmitting = isSubmitting,
                                onInitiateFunding = viewModel::initiateWalletFunding,
                                onOpenReceipt = viewModel::openReceipt
                            )

                            MainNavTab.PROFILE -> ProfileAndSupportScreen(
                                profile = profile,
                                adminAccount = adminAccount,
                                platformConfig = platformConfig,
                                referrals = referrals,
                                tickets = tickets,
                                darkModeEnabled = darkModeEnabled,
                                isSubmitting = isSubmitting,
                                onToggleDarkMode = viewModel::toggleDarkMode,
                                onToggleNotifications = viewModel::toggleNotifications,
                                onSubmitTicket = viewModel::submitSupportTicket,
                                onOpenAdminPanel = { showAdminDashboard = true },
                                onSignOut = onSignOut,
                                onMessage = { viewModel.showBanner(it) }
                            )
                        }
                    }
                }
            }
        }
    }
}
