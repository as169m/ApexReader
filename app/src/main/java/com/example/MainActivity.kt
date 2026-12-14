package com.example

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.common.AppContainer
import com.example.core.database.ReadingGoalEntity
import com.example.core.model.ImportMode
import com.example.ui.ApexAppViewModel
import com.example.ui.reader.ReaderScreen
import com.example.ui.reader.ReaderViewModel
import com.example.ui.screens.BookDetailsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NotebookScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatisticsScreen
import com.example.ui.theme.ApexReaderTheme
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.MutableStateFlow

object Routes {
    const val HOME = "home"
    const val LIBRARY = "library"
    const val NOTEBOOK = "notebook"
    const val STATS = "stats"
    const val SETTINGS = "settings"
    const val BOOK_DETAILS = "book_details/{bookId}"
    const val READER = "reader/{bookId}"

    fun bookDetails(bookId: Long) = "book_details/$bookId"
    fun reader(bookId: Long) = "reader/$bookId"
}

private data class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {

    private lateinit var container: AppContainer
    private val incomingUriFlow = MutableStateFlow<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        container = AppContainer(applicationContext)
        extractIncomingUri(intent)?.let { incomingUriFlow.value = it }

        setContent {
            ApexReaderRoot(
                container = container,
                incomingUriFlow = incomingUriFlow,
                onConsumeIncomingUri = { incomingUriFlow.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        extractIncomingUri(intent)?.let { incomingUriFlow.value = it }
    }

    private fun extractIncomingUri(intent: Intent?): Uri? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
            }
            else -> null
        }
    }

    override fun onDestroy() {
        container.release()
        super.onDestroy()
    }
}

@Composable
fun ApexReaderRoot(
    container: AppContainer,
    incomingUriFlow: MutableStateFlow<Uri?>,
    onConsumeIncomingUri: () -> Unit
) {
    val context = LocalContext.current
    val appViewModel: ApexAppViewModel = viewModel(factory = ApexAppViewModel.Factory(context, container))

    val settings by appViewModel.settings.collectAsStateWithLifecycle()
    val activeBooks by appViewModel.activeBooks.collectAsStateWithLifecycle()
    val allBooks by appViewModel.allBooks.collectAsStateWithLifecycle()
    val collections by appViewModel.collections.collectAsStateWithLifecycle()
    val crossRefs by appViewModel.collectionCrossRefs.collectAsStateWithLifecycle()
    val bookmarks by appViewModel.allBookmarks.collectAsStateWithLifecycle()
    val highlights by appViewModel.allHighlights.collectAsStateWithLifecycle()
    val notes by appViewModel.allNotes.collectAsStateWithLifecycle()
    val vocabulary by appViewModel.allVocabulary.collectAsStateWithLifecycle()
    val journals by appViewModel.allJournals.collectAsStateWithLifecycle()
    val goals by appViewModel.activeGoals.collectAsStateWithLifecycle()
    val folders by appViewModel.authorizedFolders.collectAsStateWithLifecycle()
    val stats by appViewModel.stats.collectAsStateWithLifecycle()
    val isImporting by appViewModel.isImporting.collectAsStateWithLifecycle()
    val statusBanner by appViewModel.statusBanner.collectAsStateWithLifecycle()
    val privateUnlocked by appViewModel.privateUnlocked.collectAsStateWithLifecycle()
    val incomingUri by incomingUriFlow.collectAsStateWithLifecycle()

    var pendingImportMode by remember { mutableStateOf(settings.defaultImportMode) }
    var pendingBackupPassphrase by remember { mutableStateOf("") }
    var pendingRestorePassphrase by remember { mutableStateOf("") }

    // SAF Multi-File Picker (PDF, EPUB, TXT, MD)
    val openBooksLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            appViewModel.importBooks(uris, pendingImportMode)
        }
    }

    // SAF Folder Tree Picker
    val openFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            appViewModel.scanFolder(treeUri, pendingImportMode)
        }
    }

    // SAF Encrypted Backup Export
    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { destUri ->
        if (destUri != null && pendingBackupPassphrase.length >= 4) {
            appViewModel.exportEncryptedBackup(destUri, pendingBackupPassphrase)
            pendingBackupPassphrase = ""
        }
    }

    // SAF Encrypted Backup Restore
    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { sourceUri ->
        if (sourceUri != null && pendingRestorePassphrase.length >= 4) {
            appViewModel.restoreEncryptedBackup(sourceUri, pendingRestorePassphrase)
            pendingRestorePassphrase = ""
        }
    }

    // SAF Markdown Notebook Export
    val exportMarkdownLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { destUri ->
        if (destUri != null) {
            appViewModel.exportNotebookMarkdown(destUri)
        }
    }

    fun launchBookPicker(mode: ImportMode = settings.defaultImportMode) {
        pendingImportMode = mode
        openBooksLauncher.launch(
            arrayOf(
                "application/pdf",
                "application/epub+zip",
                "text/plain",
                "text/markdown",
                "application/octet-stream"
            )
        )
    }

    fun launchFolderPicker(mode: ImportMode = settings.defaultImportMode) {
        pendingImportMode = mode
        openFolderLauncher.launch(null)
    }

    // Handle external "Open with Apex Reader" or Share intent
    LaunchedEffect(incomingUri) {
        val uri = incomingUri ?: return@LaunchedEffect
        appViewModel.importBooks(listOf(uri), settings.defaultImportMode)
        onConsumeIncomingUri()
    }

    val appThemeMode = AppThemeMode.fromId(settings.appThemeId)
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        appViewModel.clearBanner()
    }

    ApexReaderTheme(appThemeMode = appThemeMode) {
        if (!settings.onboardingCompleted) {
            OnboardingScreen(
                settings = settings,
                onUpdateSettings = { appViewModel.updateSettings(it) },
                onSaveDailyGoalMinutes = { mins ->
                    appViewModel.addOrUpdateGoal(
                        ReadingGoalEntity(type = "DAILY_MINUTES", title = "Daily Reading Habit", targetValue = mins)
                    )
                },
                onImportBookNow = { launchBookPicker() },
                onComplete = { includeGuide -> appViewModel.completeOnboarding(includeGuide) }
            )
            return@ApexReaderTheme
        }

        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route

        val tabs = remember {
            listOf(
                BottomTab(Routes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
                BottomTab(Routes.LIBRARY, "Library", Icons.AutoMirrored.Filled.MenuBook, Icons.Outlined.MenuBook, "nav_library"),
                BottomTab(Routes.NOTEBOOK, "Notebook", Icons.Filled.Bookmarks, Icons.Outlined.Bookmarks, "nav_notebook"),
                BottomTab(Routes.STATS, "Stats", Icons.Filled.QueryStats, Icons.Outlined.QueryStats, "nav_stats"),
                BottomTab(Routes.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
            )
        }

        val showBottomBar = currentRoute in tabs.map { it.route }

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = if (showBottomBar) WindowInsets.safeDrawing else WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (showBottomBar) innerPadding else androidx.compose.foundation.layout.PaddingValues())
            ) {
                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME
                ) {
                    composable(Routes.HOME) {
                        HomeScreen(
                            books = activeBooks,
                            collections = collections,
                            goals = goals,
                            stats = stats,
                            isImporting = isImporting,
                            onOpenReader = { id -> navController.navigate(Routes.reader(id)) },
                            onOpenBookDetails = { id -> navController.navigate(Routes.bookDetails(id)) },
                            onImportBook = { launchBookPicker() },
                            onImportFolder = { launchFolderPicker() },
                            onAddGuideBook = { appViewModel.addBuiltInGuideBook() },
                            onNavigateLibrary = { navController.navigate(Routes.LIBRARY) },
                            onNavigateNotebook = { navController.navigate(Routes.NOTEBOOK) },
                            onNavigateStats = { navController.navigate(Routes.STATS) }
                        )
                    }

                    composable(Routes.LIBRARY) {
                        LibraryScreen(
                            allBooks = allBooks,
                            collections = collections,
                            crossRefs = crossRefs,
                            settings = settings,
                            privateUnlocked = privateUnlocked,
                            onOpenReader = { id -> navController.navigate(Routes.reader(id)) },
                            onOpenDetails = { id -> navController.navigate(Routes.bookDetails(id)) },
                            onImportBook = { mode -> launchBookPicker(mode) },
                            onScanFolder = { mode -> launchFolderPicker(mode) },
                            onAddGuideBook = { appViewModel.addBuiltInGuideBook() },
                            onCreateCollection = { name -> appViewModel.createCollection(name) },
                            onUpdateBookshelfStyle = { st -> appViewModel.updateSettings { it.copy(bookshelfStyleId = st.id) } },
                            onUpdateImportMode = { mode -> appViewModel.updateSettings { it.copy(defaultImportMode = mode) } }
                        )
                    }

                    composable(Routes.NOTEBOOK) {
                        NotebookScreen(
                            bookmarks = bookmarks,
                            highlights = highlights,
                            notes = notes,
                            vocabulary = vocabulary,
                            journals = journals,
                            onOpenBook = { id -> navController.navigate(Routes.reader(id)) },
                            onDeleteBookmark = { appViewModel.deleteBookmark(it) },
                            onDeleteHighlight = { appViewModel.deleteHighlight(it) },
                            onSaveNote = { appViewModel.saveNote(it) },
                            onDeleteNote = { appViewModel.deleteNote(it) },
                            onSaveVocabulary = { appViewModel.saveVocabulary(it) },
                            onDeleteVocabulary = { appViewModel.deleteVocabulary(it) },
                            onSpeakWord = { w -> container.ttsEngine.speakSingleWord(w) },
                            onExportMarkdown = { exportMarkdownLauncher.launch("ApexReader_Notebook.md") }
                        )
                    }

                    composable(Routes.STATS) {
                        StatisticsScreen(
                            stats = stats,
                            goals = goals,
                            achievementsEnabled = settings.achievementsEnabled,
                            onSaveGoal = { appViewModel.addOrUpdateGoal(it) },
                            onDeleteGoal = { appViewModel.deleteGoal(it) }
                        )
                    }

                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            bookCount = allBooks.size,
                            authorizedFolders = folders,
                            privateUnlocked = privateUnlocked,
                            onUpdateSettings = { appViewModel.updateSettings(it) },
                            onAddAuthorizedFolder = { launchFolderPicker() },
                            onRemoveAuthorizedFolder = { appViewModel.removeAuthorizedFolder(it) },
                            onSetPrivatePin = { appViewModel.setPrivatePin(it) },
                            onVerifyPrivatePin = { appViewModel.verifyPrivatePin(it) },
                            onLockPrivateLibrary = { appViewModel.lockPrivateLibrary() },
                            onRequestBackupExport = { pass ->
                                pendingBackupPassphrase = pass
                                createBackupLauncher.launch("ApexReader_Backup.apexbak.json")
                            },
                            onRequestBackupRestore = { pass ->
                                pendingRestorePassphrase = pass
                                restoreBackupLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
                            },
                            onClearHistory = { appViewModel.clearReadingHistory() }
                        )
                    }

                    composable(
                        route = Routes.BOOK_DETAILS,
                        arguments = listOf(navArgument("bookId") { type = NavType.LongType })
                    ) { entry ->
                        val bookId = entry.arguments?.getLong("bookId") ?: return@composable
                        val book = allBooks.find { it.id == bookId }
                        val assignedIds = crossRefs.filter { it.bookId == bookId }.map { it.collectionId }.toSet()
                        val journal = journals.find { it.bookId == bookId }

                        BookDetailsScreen(
                            book = book,
                            collections = collections,
                            assignedCollectionIds = assignedIds,
                            bookmarkCount = bookmarks.count { it.bookId == bookId },
                            highlightCount = highlights.count { it.bookId == bookId },
                            noteCount = notes.count { it.bookId == bookId },
                            journal = journal,
                            onBack = { navController.popBackStack() },
                            onReadBook = { id -> navController.navigate(Routes.reader(id)) },
                            onToggleFavorite = { appViewModel.toggleFavorite(it) },
                            onToggleArchive = { appViewModel.toggleArchived(it) },
                            onTogglePrivate = { appViewModel.togglePrivate(it) },
                            onUpdateMetadata = { appViewModel.updateBookMetadata(it) },
                            onSetCustomCover = { b, uri -> appViewModel.setCustomCoverFromUri(b, uri) },
                            onToggleCollection = { colId, inCol -> appViewModel.toggleBookInCollection(bookId, colId, inCol) },
                            onSaveJournal = { appViewModel.saveJournal(it) },
                            onDeleteBook = { b, delCopy -> appViewModel.deleteBook(b, delCopy) }
                        )
                    }

                    composable(
                        route = Routes.READER,
                        arguments = listOf(navArgument("bookId") { type = NavType.LongType })
                    ) { entry ->
                        val bookId = entry.arguments?.getLong("bookId") ?: return@composable
                        val readerVm: ReaderViewModel = viewModel(
                            key = "reader_$bookId",
                            factory = ReaderViewModel.Factory(context, container, bookId)
                        )
                        ReaderScreen(
                            viewModel = readerVm,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
