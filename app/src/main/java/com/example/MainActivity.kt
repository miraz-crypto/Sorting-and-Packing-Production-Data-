package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.CsvExporter
import com.example.data.ProductionRepository
import com.example.model.AppDestination
import com.example.model.Formatters
import com.example.model.ProductionEntry
import com.example.model.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ExportCsvDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EntryFormDraft
import com.example.ui.screens.EntryFormSheet
import com.example.ui.screens.LogsScreen
import com.example.ui.screens.RoleBadge
import com.example.ui.screens.StockScreen
import com.example.ui.screens.TeamRolesSheet
import com.example.ui.theme.SortingPackingTheme
import com.example.viewmodel.ProductionViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SortingPackingTheme {
                SortingPackingApp()
            }
        }
    }
}

@Composable
private fun SortingPackingApp() {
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
        val uid = user.uid
        val displayEmail = user.email ?: user.displayName ?: "Signed in"
        key(uid) {
            AuthenticatedWorkspace(
                currentUserId = uid,
                userLabel = displayEmail
            )
        }
    }
}

private data class NavTab(
    val destination: AppDestination,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedWorkspace(
    currentUserId: String,
    userLabel: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: ProductionViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val dbId = context.applicationContext.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                ProductionViewModel(ProductionRepository(db))
            }
        }
    )

    val entriesState by viewModel.entriesState.collectAsStateWithLifecycle()
    val currentRole by viewModel.currentRole.collectAsStateWithLifecycle()
    val currentProfile by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val teamProfiles by viewModel.teamProfiles.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val filteredLogs by viewModel.filteredLogs.collectAsStateWithLifecycle()
    val stockItems by viewModel.stockItems.collectAsStateWithLifecycle()
    val sizeTotals by viewModel.sizeTotals.collectAsStateWithLifecycle()
    val dashboardMetrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val knownModels by viewModel.knownModels.collectAsStateWithLifecycle()
    val knownSizes by viewModel.knownSizes.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    val canEnterData = currentRole.canEnterData
    val canExportData = currentRole.canExportData
    val canManageRoles = currentRole.canManageRoles

    var currentTab by remember { mutableStateOf(AppDestination.DASHBOARD) }
    var activeEntryDraft by remember { mutableStateOf<EntryFormDraft?>(null) }
    var entryToDelete by remember { mutableStateOf<ProductionEntry?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showAccountMenu by remember { mutableStateOf(false) }
    var showTeamRolesSheet by remember { mutableStateOf(false) }
    var pendingCsvContent by remember { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val content = pendingCsvContent
        pendingCsvContent = null
        if (uri != null && content != null) {
            val result = CsvExporter.writeToUri(context, uri, content)
            viewModel.notifyMessage(
                if (result.isSuccess) "CSV file saved successfully."
                else (result.exceptionOrNull()?.message ?: "Failed to save CSV file.")
            )
        }
    }

    val tabs = remember {
        listOf(
            NavTab(AppDestination.DASHBOARD, "Dashboard", Icons.Rounded.Analytics, Icons.Outlined.Analytics),
            NavTab(AppDestination.STOCK, "Stock", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2),
            NavTab(AppDestination.LOGS, "Logs", Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong)
        )
    }

    val hasAnyRecords = (entriesState as? UiState.Success)?.data?.isNotEmpty() == true

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Sorting & Packing",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Daily Production Data",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    actions = {
                        if (currentProfile != null) {
                            RoleBadge(
                                role = currentRole,
                                modifier = Modifier.padding(end = 4.dp)
                            )
                        }
                        if (canExportData) {
                            IconButton(
                                onClick = { showExportDialog = true },
                                modifier = Modifier.testTag("topbar_export_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = stringResource(R.string.cd_export_csv),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Box {
                            IconButton(
                                onClick = { showAccountMenu = true },
                                modifier = Modifier.testTag("topbar_account_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = stringResource(R.string.cd_account_menu),
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            DropdownMenu(
                                expanded = showAccountMenu,
                                onDismissRequest = { showAccountMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                "${currentRole.displayName} Account",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                userLabel,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                currentRole.shortDescription,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    onClick = {},
                                    enabled = false
                                )
                                if (canManageRoles) {
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Group, contentDescription = null)
                                        },
                                        text = { Text("Manage Team & Roles") },
                                        onClick = {
                                            showAccountMenu = false
                                            showTeamRolesSheet = true
                                        },
                                        modifier = Modifier.testTag("manage_team_roles_menu_item")
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.Logout,
                                            contentDescription = null
                                        )
                                    },
                                    text = { Text(stringResource(R.string.action_sign_out)) },
                                    onClick = {
                                        showAccountMenu = false
                                        signOutUser(credentialManager, scope)
                                    },
                                    modifier = Modifier.testTag("sign_out_menu_item")
                                )
                            }
                        }
                    }
                )
            },
            floatingActionButton = {
                if (canEnterData) {
                    ExtendedFloatingActionButton(
                        onClick = { activeEntryDraft = EntryFormDraft() },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text(stringResource(R.string.action_new_entry)) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.testTag("fab_new_entry")
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentTab == tab.destination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab.destination },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.label.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.height(16.dp))
                        tabs.forEach { tab ->
                            val selected = currentTab == tab.destination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab.destination },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.label.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (val state = entriesState) {
                        is UiState.Loading -> {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Text(
                                    "Verifying access & syncing records...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        is UiState.Error -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                EmptyStatePanel(
                                    icon = Icons.Rounded.Analytics,
                                    title = "Sync Interrupted",
                                    subtitle = state.message,
                                    actionLabel = "Retry",
                                    onAction = viewModel::retryProfileSetup
                                )
                            }
                        }

                        is UiState.Success -> {
                            when (currentTab) {
                                AppDestination.DASHBOARD -> DashboardScreen(
                                    metrics = dashboardMetrics,
                                    filters = filters,
                                    canEnterData = canEnterData,
                                    onSelectRange = viewModel::selectDashboardRange,
                                    onSelectPlant = viewModel::selectPlant,
                                    onNewEntry = { activeEntryDraft = EntryFormDraft() },
                                    hasAnyRecords = hasAnyRecords
                                )

                                AppDestination.STOCK -> StockScreen(
                                    stockItems = stockItems,
                                    sizeTotals = sizeTotals,
                                    knownSizes = knownSizes,
                                    filters = filters,
                                    canEnterData = canEnterData,
                                    onSelectPlant = viewModel::selectPlant,
                                    onSelectSize = viewModel::selectSize,
                                    onModelQueryChange = viewModel::updateModelQuery,
                                    onSelectSort = viewModel::selectStockSort,
                                    onClearFilters = viewModel::clearAllFilters,
                                    onQuickLog = { plant, size, sqmPerBox, model ->
                                        activeEntryDraft = EntryFormDraft(
                                            plant = plant,
                                            size = size,
                                            sqmPerBox = sqmPerBox,
                                            model = model
                                        )
                                    },
                                    onNewEntry = { activeEntryDraft = EntryFormDraft() }
                                )

                                AppDestination.LOGS -> LogsScreen(
                                    entries = filteredLogs,
                                    knownModels = knownModels,
                                    knownSizes = knownSizes,
                                    filters = filters,
                                    canEnterData = canEnterData,
                                    canExportData = canExportData,
                                    onSelectPlant = viewModel::selectPlant,
                                    onSelectSize = viewModel::selectSize,
                                    onModelQueryChange = viewModel::updateModelQuery,
                                    onSelectModelExact = viewModel::selectModelExact,
                                    onSelectDate = viewModel::selectDateFilter,
                                    onClearFilters = viewModel::clearAllFilters,
                                    onEditEntry = { entry ->
                                        activeEntryDraft = EntryFormDraft.fromEntry(entry)
                                    },
                                    onDeleteEntry = { entry -> entryToDelete = entry },
                                    onOpenExport = { showExportDialog = true },
                                    onNewEntry = { activeEntryDraft = EntryFormDraft() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (canEnterData) {
        activeEntryDraft?.let { draft ->
            EntryFormSheet(
                initialDraft = draft,
                knownModels = knownModels,
                isSaving = isSaving,
                onSave = { existingId, date, plant, size, sqmPerBox, model, aBoxes, bBoxes, rBoxes, notes, onError ->
                    viewModel.saveEntry(
                        existingId = existingId,
                        date = date,
                        plant = plant,
                        size = size,
                        sqmPerBox = sqmPerBox,
                        model = model,
                        aGradeBoxes = aBoxes,
                        bGradeBoxes = bBoxes,
                        rejectionBoxes = rBoxes,
                        notes = notes,
                        onSaved = { activeEntryDraft = null },
                        onError = onError
                    )
                },
                onDismiss = { activeEntryDraft = null }
            )
        }
    }

    if (canExportData && showExportDialog) {
        ExportCsvDialog(
            dailyRowCount = filteredLogs.size,
            stockModelCount = stockItems.size,
            onSaveDailyCsv = {
                val csv = CsvExporter.buildDailyLogsCsv(filteredLogs)
                pendingCsvContent = csv
                createCsvLauncher.launch(CsvExporter.suggestedFileName("Daily_Production_Logs"))
            },
            onShareDailyCsv = {
                val csv = CsvExporter.buildDailyLogsCsv(filteredLogs)
                val res = CsvExporter.shareCsv(
                    context,
                    CsvExporter.suggestedFileName("Daily_Production_Logs"),
                    csv
                )
                if (res.isFailure) {
                    viewModel.notifyMessage(res.exceptionOrNull()?.message ?: "Unable to share CSV.")
                }
            },
            onSaveStockCsv = {
                val csv = CsvExporter.buildStockSummaryCsv(stockItems)
                pendingCsvContent = csv
                createCsvLauncher.launch(CsvExporter.suggestedFileName("Tile_Stock_Summary"))
            },
            onShareStockCsv = {
                val csv = CsvExporter.buildStockSummaryCsv(stockItems)
                val res = CsvExporter.shareCsv(
                    context,
                    CsvExporter.suggestedFileName("Tile_Stock_Summary"),
                    csv
                )
                if (res.isFailure) {
                    viewModel.notifyMessage(res.exceptionOrNull()?.message ?: "Unable to share CSV.")
                }
            },
            onDismiss = { showExportDialog = false }
        )
    }

    if (canManageRoles && showTeamRolesSheet) {
        TeamRolesSheet(
            profiles = teamProfiles,
            currentUserId = currentUserId,
            onChangeRole = viewModel::updateMemberRole,
            onDismiss = { showTeamRolesSheet = false }
        )
    }

    if (canEnterData) {
        entryToDelete?.let { entry ->
            DeleteConfirmDialog(
                model = entry.model,
                date = Formatters.shortDate(entry.date),
                plant = entry.plant,
                onConfirm = {
                    viewModel.deleteEntry(entry)
                    entryToDelete = null
                },
                onDismiss = { entryToDelete = null }
            )
        }
    }
}
