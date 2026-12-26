package com.deep.dive

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.deep.dive.accessibility.DeepDiveAccessibilityService
import com.deep.dive.agent.AgentForegroundService
import com.deep.dive.agent.AgentViewModel
import com.deep.dive.core.GreetingHelper
import com.deep.dive.core.PermissionHelper
import com.deep.dive.core.PermissionStatusSnapshot
import com.deep.dive.settings.SettingsViewModel
import com.deep.dive.ui.navigation.DeepDiveTab
import com.deep.dive.ui.screens.AgentScreen
import com.deep.dive.ui.screens.HistoryScreen
import com.deep.dive.ui.screens.PrivacyPolicyScreen
import com.deep.dive.ui.screens.SettingsScreen
import com.deep.dive.ui.screens.SetupGuideScreen
import com.deep.dive.ui.screens.SplashScreen
import com.deep.dive.ui.screens.WelcomeScreen
import com.deep.dive.ui.theme.DeepDiveTheme
import com.deep.dive.ui.theme.DeepNavyBg
import com.deep.dive.ui.theme.NavyNavBar
import com.deep.dive.ui.theme.SoftTeal
import com.deep.dive.ui.theme.SoftTealDim
import com.deep.dive.ui.theme.TextMuted
import com.deep.dive.ui.theme.TextPrimary

class MainActivity : ComponentActivity() {

    private val app by lazy { application as DeepDiveApp }

    private val agentViewModel: AgentViewModel by viewModels {
        AgentViewModel.Factory(
            sessionManager = app.sessionManager,
            historyRepository = app.historyRepository,
            preferences = app.preferences
        )
    }

    private val settingsViewModel: SettingsViewModel by viewModels {
        SettingsViewModel.Factory(
            preferences = app.preferences,
            historyRepository = app.historyRepository,
            sessionManager = app.sessionManager,
            aiProviderManager = app.aiProviderManager
        )
    }

    private var permissionSnapshot by mutableStateOf(PermissionStatusSnapshot())
    private var localHour by mutableIntStateOf(GreetingHelper.currentLocalHour())
    private var startAgentAfterPermission = false

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        agentViewModel.onMicPermissionResult(granted)
        refreshPermissions()
        if (granted && startAgentAfterPermission) {
            requestNotificationsIfNeededAndStartService()
        }
        startAgentAfterPermission = false
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        refreshPermissions()
        AgentForegroundService.start(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        refreshPermissions()

        agentViewModel.evaluateAutoStartOnLaunch(hasMicPermission()) {
            requestNotificationsIfNeededAndStartService()
        }

        setContent {
            DeepDiveTheme {
                var showSplash by rememberSaveable { mutableStateOf(true) }
                val isHydrated by settingsViewModel.isHydrated.collectAsStateWithLifecycle()
                val settings by settingsViewModel.settings.collectAsStateWithLifecycle()

                if (showSplash || !isHydrated) {
                    SplashScreen(
                        onFinished = { showSplash = false }
                    )
                    return@DeepDiveTheme
                }

                if (settings.username.isBlank()) {
                    WelcomeScreen(
                        onContinue = { name ->
                            settingsViewModel.saveUsername(name)
                        }
                    )
                    return@DeepDiveTheme
                }

                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route ?: DeepDiveTab.AGENT.route
                val showBottomBar = currentRoute in DeepDiveTab.entries.map { it.route }

                val sessionState by agentViewModel.sessionState.collectAsStateWithLifecycle()
                val agentSettings by agentViewModel.settings.collectAsStateWithLifecycle()
                val historyItems by agentViewModel.historyItems.collectAsStateWithLifecycle()
                val providerStatuses by settingsViewModel.providerStatuses.collectAsStateWithLifecycle()
                val formState by settingsViewModel.formState.collectAsStateWithLifecycle()
                val serviceRunning by AgentForegroundService.isRunning.collectAsStateWithLifecycle()
                val accessibilityConnectedLive by DeepDiveAccessibilityService.isConnected.collectAsStateWithLifecycle()

                val effectivePermissions = permissionSnapshot.copy(
                    foregroundAgentActive = serviceRunning,
                    accessibilityConnected = accessibilityConnectedLive &&
                        DeepDiveAccessibilityService.activeInstance != null
                )

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = DeepNavyBg,
                    bottomBar = {
                        if (showBottomBar) {
                            NavigationBar(
                                containerColor = NavyNavBar,
                                contentColor = TextPrimary
                            ) {
                                DeepDiveTab.entries.forEach { tab ->
                                    val selected = currentRoute == tab.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            navController.navigate(tab.route) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = { Icon(imageVector = tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = SoftTeal,
                                            selectedTextColor = SoftTeal,
                                            indicatorColor = SoftTealDim,
                                            unselectedIconColor = TextMuted,
                                            unselectedTextColor = TextMuted
                                        )
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = DeepDiveTab.AGENT.route,
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        composable(DeepDiveTab.AGENT.route) {
                            AgentScreen(
                                state = sessionState,
                                settings = agentSettings,
                                permissions = effectivePermissions,
                                localHour = localHour,
                                onStartAgent = { requestMicAndStart() },
                                onRestartListening = {
                                    if (hasMicPermission()) {
                                        if (!AgentForegroundService.isRunning.value) {
                                            requestNotificationsIfNeededAndStartService()
                                        } else {
                                            agentViewModel.onRestartListening()
                                        }
                                    } else {
                                        requestMicAndStart()
                                    }
                                },
                                onTurnOffAgent = {
                                    agentViewModel.onTurnOffAgent()
                                    AgentForegroundService.stop(this@MainActivity)
                                },
                                onStopSpeaking = { agentViewModel.onStopSpeaking() },
                                onConfirmAction = { agentViewModel.onConfirmPendingAction() },
                                onCancelConfirmation = { agentViewModel.onCancelPendingConfirmation() },
                                onRequestMicPermission = { requestMicPermissionOnly() },
                                onOpenAccessibilitySettings = {
                                    PermissionHelper.openAccessibilitySettings(this@MainActivity)
                                }
                            )
                        }

                        composable(DeepDiveTab.HISTORY.route) {
                            HistoryScreen(
                                items = historyItems,
                                onClearHistory = { agentViewModel.onClearHistory() }
                            )
                        }

                        composable(DeepDiveTab.SETTINGS.route) {
                            SettingsScreen(
                                settings = settings,
                                sessionState = sessionState,
                                permissions = effectivePermissions,
                                providerStatuses = providerStatuses,
                                formState = formState,
                                onActiveProviderChange = { settingsViewModel.setActiveProvider(it) },
                                onUsernameInputChange = { settingsViewModel.updateUsernameInput(it) },
                                onSaveUsername = { settingsViewModel.saveUsername(formState.usernameInput) },
                                onGroqKeyInputChange = { settingsViewModel.updateGroqKeyInput(it) },
                                onGeminiKeyInputChange = { settingsViewModel.updateGeminiKeyInput(it) },
                                onGroqModelInputChange = { settingsViewModel.updateGroqModelInput(it) },
                                onGeminiModelInputChange = { settingsViewModel.updateGeminiModelInput(it) },
                                onSaveApiKey = { provider -> settingsViewModel.saveApiKey(provider) },
                                onDeleteApiKey = { provider -> settingsViewModel.deleteApiKey(provider) },
                                onTestConnection = { provider -> settingsViewModel.testConnection(provider) },
                                onOpenSetupGuide = { navController.navigate(ROUTE_SETUP_GUIDE) },
                                onOpenPrivacyPolicy = { navController.navigate(ROUTE_PRIVACY_POLICY) },
                                onReportProblem = { openGitHubIssueReport() },
                                onRequestMicPermission = { requestMicPermissionOnly() },
                                onOpenAccessibilitySettings = {
                                    PermissionHelper.openAccessibilitySettings(this@MainActivity)
                                },
                                onOpenOverlaySettings = {
                                    PermissionHelper.openOverlaySettings(this@MainActivity)
                                },
                                onSpeechLanguageChange = { settingsViewModel.setSpeechLanguage(it) },
                                onTtsEnabledChange = { settingsViewModel.setTtsEnabled(it) },
                                onSpeechRateChange = { settingsViewModel.setSpeechRate(it) },
                                onVoiceFeedbackChange = { settingsViewModel.setVoiceFeedbackEnabled(it) },
                                onFloatingOverlayChange = { settingsViewModel.setFloatingOverlayEnabled(it) },
                                onStartAgent = { requestMicAndStart() },
                                onRestartListening = {
                                    if (hasMicPermission()) agentViewModel.onRestartListening()
                                    else requestMicAndStart()
                                },
                                onTurnOffAgent = {
                                    agentViewModel.onTurnOffAgent()
                                    AgentForegroundService.stop(this@MainActivity)
                                },
                                onClearHistory = { settingsViewModel.clearHistory() }
                            )
                        }

                        composable(ROUTE_SETUP_GUIDE) {
                            SetupGuideScreen(
                                onBack = { navController.popBackStack() },
                                onOpenUrl = { url -> PermissionHelper.openExternalUrl(this@MainActivity, url) }
                            )
                        }

                        composable(ROUTE_PRIVACY_POLICY) {
                            PrivacyPolicyScreen(
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        localHour = GreetingHelper.currentLocalHour()
        refreshPermissions()
        agentViewModel.onMicPermissionResult(hasMicPermission())
        agentViewModel.onActivityResume()
    }

    private fun refreshPermissions() {
        permissionSnapshot = PermissionHelper.snapshot(
            context = this,
            foregroundAgentActive = AgentForegroundService.isRunning.value
        )
    }

    private fun hasMicPermission(): Boolean = ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED

    private fun requestMicAndStart() {
        if (hasMicPermission()) {
            agentViewModel.onMicPermissionResult(true)
            requestNotificationsIfNeededAndStartService()
        } else {
            startAgentAfterPermission = true
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun requestNotificationsIfNeededAndStartService() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            AgentForegroundService.start(this)
        }
    }

    private fun requestMicPermissionOnly() {
        if (!hasMicPermission()) {
            startAgentAfterPermission = false
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            agentViewModel.onMicPermissionResult(true)
            refreshPermissions()
        }
    }

    private fun openGitHubIssueReport() {
        val title = java.net.URLEncoder.encode("[Bug] Issue in DeepDive v${BuildConfig.VERSION_NAME}", "UTF-8")
        val bodyText = buildString {
            appendLine("## Environment")
            appendLine("- App Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("- Android Version: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("- Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine()
            appendLine("## Problem Description")
            appendLine("Please describe what happened and steps to reproduce. Do NOT include API keys or private data.")
        }
        val body = java.net.URLEncoder.encode(bodyText, "UTF-8")
        val url = "$GITHUB_ISSUES_NEW_URL?title=$title&body=$body"
        PermissionHelper.openExternalUrl(this, url)
    }

    companion object {
        private const val ROUTE_SETUP_GUIDE = "setup_guide"
        private const val ROUTE_PRIVACY_POLICY = "privacy_policy"
        private const val GITHUB_ISSUES_NEW_URL = "https://github.com/girigabrelu/DeepDive/issues/new"
    }
}
