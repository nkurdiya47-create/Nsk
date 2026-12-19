package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AiPassportService
import com.example.data.MilestoneStamp
import com.example.data.PassportRepository
import com.example.data.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.components.MilestoneEditorSheet
import com.example.ui.screens.PassportScreen
import com.example.ui.screens.StampsScreen
import com.example.ui.screens.YearOverviewScreen
import com.example.ui.theme.BuilderPassportTheme
import com.example.ui.viewmodel.PassportViewModel
import com.example.util.configureAppCheck
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private enum class AppTab {
    PASSPORT,
    STAMPS,
    OVERVIEW
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI or ViewModel creation.
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            BuilderPassportTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppContent()
                }
            }
        }
    }
}

@Composable
private fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedPassportShell(
                uid = user.uid,
                userDisplayName = user.displayName.orEmpty(),
                userEmail = user.email
            )
        }
    }
}

@Composable
private fun AuthenticatedPassportShell(
    uid: String,
    userDisplayName: String,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: PassportViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                PassportViewModel(
                    repository = PassportRepository(context),
                    aiService = AiPassportService(),
                    defaultDisplayName = userDisplayName.ifBlank {
                        userEmail?.substringBefore('@').orEmpty()
                    }
                )
            }
        }
    )

    val selectedYear by viewModel.selectedYear.collectAsStateWithLifecycle()
    val passportUi by viewModel.passportState.collectAsStateWithLifecycle()
    val milestonesUi by viewModel.milestonesState.collectAsStateWithLifecycle()
    val aiBiodataState by viewModel.aiBiodataState.collectAsStateWithLifecycle()
    val aiParseState by viewModel.aiParseState.collectAsStateWithLifecycle()
    val parsedDraft by viewModel.parsedDraft.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.PASSPORT) }
    var showMilestoneSheet by remember { mutableStateOf(false) }
    var editingStamp by remember { mutableStateOf<MilestoneStamp?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    // Back press from secondary tabs returns to Passport tab
    if (currentTab != AppTab.PASSPORT) {
        BackHandler { currentTab = AppTab.PASSPORT }
    }

    val passport = (passportUi as? UiState.Success)?.data
    val milestones = (milestonesUi as? UiState.Success)?.data ?: emptyList()

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (currentTab == AppTab.STAMPS) {
                ExtendedFloatingActionButton(
                    onClick = {
                        editingStamp = null
                        showMilestoneSheet = true
                    },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.stamps_add_cta)) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_stamp_fab")
                )
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                NavigationBarItem(
                    selected = currentTab == AppTab.PASSPORT,
                    onClick = { currentTab = AppTab.PASSPORT },
                    icon = {
                        Icon(
                            imageVector = if (currentTab == AppTab.PASSPORT) Icons.Rounded.Badge else Icons.Outlined.Badge,
                            contentDescription = null
                        )
                    },
                    label = { Text(stringResource(R.string.nav_passport)) },
                    modifier = Modifier.testTag("nav_tab_passport")
                )
                NavigationBarItem(
                    selected = currentTab == AppTab.STAMPS,
                    onClick = { currentTab = AppTab.STAMPS },
                    icon = {
                        Icon(
                            imageVector = if (currentTab == AppTab.STAMPS) Icons.Rounded.Book else Icons.Outlined.Book,
                            contentDescription = null
                        )
                    },
                    label = { Text(stringResource(R.string.nav_stamps)) },
                    modifier = Modifier.testTag("nav_tab_stamps")
                )
                NavigationBarItem(
                    selected = currentTab == AppTab.OVERVIEW,
                    onClick = { currentTab = AppTab.OVERVIEW },
                    icon = {
                        Icon(
                            imageVector = if (currentTab == AppTab.OVERVIEW) Icons.Rounded.BarChart else Icons.Outlined.BarChart,
                            contentDescription = null
                        )
                    },
                    label = { Text(stringResource(R.string.nav_year)) },
                    modifier = Modifier.testTag("nav_tab_overview")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isLoadingInitial = passportUi is UiState.Loading && milestonesUi is UiState.Loading
            val streamError = (passportUi as? UiState.Error)?.message
                ?: (milestonesUi as? UiState.Error)?.message
            LaunchedEffect(streamError) {
                streamError?.let { snackbarHostState.showSnackbar(it) }
            }
            if (isLoadingInitial) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                when (currentTab) {
                    AppTab.PASSPORT -> PassportScreen(
                        uid = uid,
                        defaultName = userDisplayName,
                        selectedYear = selectedYear,
                        passport = passport,
                        milestones = milestones,
                        aiBiodataState = aiBiodataState,
                        onGenerateAiBiodata = viewModel::generateAiBiodata,
                        onUpdateProfile = viewModel::updateProfile,
                        onToggleLanguage = viewModel::toggleLanguage,
                        onNavigateToStamps = {
                            currentTab = AppTab.STAMPS
                            editingStamp = null
                            showMilestoneSheet = true
                        },
                        onShowMessage = { msg ->
                            scope.launch {
                                snackbarHostState.showSnackbar(msg)
                            }
                        }
                    )

                    AppTab.STAMPS -> StampsScreen(
                        selectedYear = selectedYear,
                        milestones = milestones,
                        onAddClick = {
                            editingStamp = null
                            showMilestoneSheet = true
                        },
                        onEditClick = { stamp ->
                            editingStamp = stamp
                            showMilestoneSheet = true
                        },
                        onDeleteConfirm = viewModel::deleteMilestone
                    )

                    AppTab.OVERVIEW -> YearOverviewScreen(
                        selectedYear = selectedYear,
                        userEmail = userEmail,
                        passport = passport,
                        milestones = milestones,
                        onSelectYear = viewModel::selectYear,
                        onSignOut = {
                            signOutUser(
                                credentialManager = credentialManager,
                                scope = scope
                            )
                        }
                    )
                }
            }
        }
    }

    if (showMilestoneSheet) {
        MilestoneEditorSheet(
            editingStamp = editingStamp,
            year = selectedYear,
            aiParseState = aiParseState,
            parsedDraft = parsedDraft,
            onRequestAiParse = viewModel::parseMilestoneNote,
            onConsumeDraft = viewModel::consumeParsedDraft,
            onDismiss = {
                showMilestoneSheet = false
                editingStamp = null
                viewModel.consumeParsedDraft()
            },
            onSave = { title, description, category, month, impactMetric, skillsText ->
                val existing = editingStamp
                if (existing == null) {
                    viewModel.addMilestone(title, description, category, month, impactMetric, skillsText)
                } else {
                    viewModel.updateMilestone(
                        milestoneId = existing.id,
                        title = title,
                        description = description,
                        category = category,
                        month = month,
                        impactMetric = impactMetric,
                        skillsText = skillsText
                    )
                }
                showMilestoneSheet = false
                editingStamp = null
            }
        )
    }
}
