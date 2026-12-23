package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ai.AiModes
import com.example.data.prefs.AppPreferences
import com.example.di.AppContainer
import com.example.ui.components.BottomStudioNavBar
import com.example.ui.navigation.Routes
import com.example.ui.screens.CreateProjectScreen
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MyAiChatScreen
import com.example.ui.screens.MyAiHubScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SetupScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.TemplatesScreen
import com.example.ui.theme.FlipaclipAiTheme
import com.example.ui.viewmodel.EditorViewModel
import com.example.ui.viewmodel.MyAiViewModel
import com.example.ui.viewmodel.PendingAttachment
import com.example.ui.viewmodel.SetupViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var container: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        container = AppContainer(applicationContext)
        setContent {
            FlipaclipAiApp(container = container)
        }
    }
}

@Composable
private fun FlipaclipAiApp(container: AppContainer) {
    val prefs by container.preferencesStore.preferences.collectAsStateWithLifecycle(initialValue = AppPreferences())
    val projects by container.projectRepository.projects.collectAsStateWithLifecycle(initialValue = emptyList())
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    var isCreatingProject by remember { mutableStateOf(false) }
    var openAiKeysInSettings by remember { mutableStateOf(false) }

    val myAiViewModel: MyAiViewModel = viewModel(
        factory = simpleFactory { MyAiViewModel(container) }
    )
    val selectedProvider by myAiViewModel.selectedProvider.collectAsStateWithLifecycle()

    val showBottomBar = currentRoute in setOf(Routes.HOME, Routes.PROJECTS, Routes.MY_AI, Routes.SETTINGS)

    fun navigateTopLevel(route: String) {
        if (currentRoute == route) return
        val hasHomeInStack = runCatching { navController.getBackStackEntry(Routes.HOME) }.isSuccess
        if (!hasHomeInStack && route != Routes.HOME) {
            navController.navigate(Routes.HOME) {
                popUpTo(navController.graph.id) { inclusive = true }
            }
        }
        if (route == Routes.HOME) {
            navController.popBackStack(Routes.HOME, inclusive = false)
            if (runCatching { navController.getBackStackEntry(Routes.HOME) }.isFailure) {
                navController.navigate(Routes.HOME) {
                    popUpTo(navController.graph.id) { inclusive = true }
                }
            }
        } else {
            navController.navigate(route) {
                popUpTo(Routes.HOME) { inclusive = false }
                launchSingleTop = true
            }
        }
    }

    FlipaclipAiTheme(themeMode = prefs.themeMode) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showBottomBar) {
                    BottomStudioNavBar(
                        currentRoute = currentRoute,
                        onNavigate = { route ->
                            if (route == Routes.CREATE) {
                                navController.navigate(Routes.CREATE)
                            } else {
                                navigateTopLevel(route)
                            }
                        }
                    )
                }
            },
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                NavHost(
                    navController = navController,
                    startDestination = Routes.SPLASH
                ) {
                    composable(Routes.SPLASH) {
                        SplashScreen(
                            setupCompleted = prefs.setupCompleted,
                            onFinished = { goToSetup ->
                                val target = if (goToSetup) Routes.SETUP else Routes.HOME
                                navController.navigate(target) {
                                    popUpTo(Routes.SPLASH) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable(Routes.SETUP) {
                        val setupVm: SetupViewModel = viewModel(
                            factory = simpleFactory { SetupViewModel(container) }
                        )
                        SetupScreen(
                            viewModel = setupVm,
                            onContinue = {
                                navController.navigate(Routes.HOME) {
                                    popUpTo(Routes.SETUP) { inclusive = true }
                                }
                            },
                            onOpenAiSetup = {
                                openAiKeysInSettings = true
                                navController.navigate(Routes.HOME) {
                                    popUpTo(Routes.SETUP) { inclusive = true }
                                }
                                navController.navigate(Routes.SETTINGS) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }

                    composable(Routes.HOME) {
                        HomeScreen(
                            projects = projects,
                            selectedProvider = selectedProvider,
                            onNewProject = { navController.navigate(Routes.CREATE) },
                            onOpenTemplates = { navController.navigate(Routes.TEMPLATES) },
                            onOpenProjects = { navigateTopLevel(Routes.PROJECTS) },
                            onOpenMyAi = { navigateTopLevel(Routes.MY_AI) },
                            onOpenSettings = { navigateTopLevel(Routes.SETTINGS) },
                            onOpenProject = { id -> navController.navigate(Routes.editor(id)) },
                            modifier = Modifier.windowInsetsPadding(
                                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                            )
                        )
                    }

                    composable(Routes.PROJECTS) {
                        ProjectsScreen(
                            projects = projects,
                            onOpenProject = { id -> navController.navigate(Routes.editor(id)) },
                            onNewProject = { navController.navigate(Routes.CREATE) },
                            onRename = { id, newTitle ->
                                scope.launch { container.projectRepository.renameProject(id, newTitle) }
                            },
                            onDuplicate = { id ->
                                scope.launch { container.projectRepository.duplicateProject(id) }
                            },
                            onDelete = { id ->
                                scope.launch { container.projectRepository.deleteProject(id) }
                            },
                            onExportArchive = { id ->
                                scope.launch {
                                    val file = container.projectRepository.exportBackupArchive(id)
                                    if (file != null) {
                                        runCatching {
                                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                            val share = Intent(Intent.ACTION_SEND).apply {
                                                type = "application/zip"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(share, "Share .fcai Backup"))
                                        }
                                    } else {
                                        snackbarHostState.showSnackbar("Backup export failed.")
                                    }
                                }
                            },
                            onImportArchive = { uri ->
                                scope.launch {
                                    val imported = container.projectRepository.importBackupArchive(uri)
                                    if (imported != null) {
                                        snackbarHostState.showSnackbar("Imported '${imported.title}'")
                                        navController.navigate(Routes.editor(imported.id))
                                    } else {
                                        snackbarHostState.showSnackbar("Invalid or unreadable .fcai archive")
                                    }
                                }
                            },
                            modifier = Modifier.windowInsetsPadding(
                                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                            )
                        )
                    }

                    composable(Routes.CREATE) {
                        CreateProjectScreen(
                            defaults = prefs,
                            isCreating = isCreatingProject,
                            onBack = { navController.popBackStack() },
                            onCreate = { title, width, height, aspect, fps, bg, transparent, hq ->
                                isCreatingProject = true
                                scope.launch {
                                    val created = container.projectRepository.createProject(
                                        title = title,
                                        width = width,
                                        height = height,
                                        aspectRatioLabel = aspect,
                                        fps = fps,
                                        backgroundColorArgb = bg,
                                        transparentBg = transparent,
                                        highQuality = hq
                                    )
                                    isCreatingProject = false
                                    navController.navigate(Routes.editor(created.id)) {
                                        popUpTo(Routes.CREATE) { inclusive = true }
                                    }
                                }
                            },
                            onOpenTemplate = { tpl ->
                                isCreatingProject = true
                                scope.launch {
                                    val created = container.projectRepository.createFromTemplate(tpl)
                                    isCreatingProject = false
                                    navController.navigate(Routes.editor(created.id)) {
                                        popUpTo(Routes.CREATE) { inclusive = true }
                                    }
                                }
                            }
                        )
                    }

                    composable(Routes.TEMPLATES) {
                        TemplatesScreen(
                            isCreating = isCreatingProject,
                            onBack = { navController.popBackStack() },
                            onSelectTemplate = { tpl ->
                                isCreatingProject = true
                                scope.launch {
                                    val created = container.projectRepository.createFromTemplate(tpl)
                                    isCreatingProject = false
                                    navController.navigate(Routes.editor(created.id)) {
                                        popUpTo(Routes.TEMPLATES) { inclusive = true }
                                    }
                                }
                            }
                        )
                    }

                    composable(
                        route = Routes.EDITOR,
                        arguments = listOf(navArgument("projectId") { type = NavType.StringType })
                    ) { entry ->
                        val projectId = entry.arguments?.getString("projectId").orEmpty()
                        val editorVm: EditorViewModel = viewModel(
                            key = "editor_$projectId",
                            factory = simpleFactory { EditorViewModel(container, projectId) }
                        )
                        EditorScreen(
                            viewModel = editorVm,
                            defaultLoopGif = prefs.exportLoopGif,
                            onBack = { navController.popBackStack() },
                            onAskAiWithFrame = { _, framePath, ctx ->
                                myAiViewModel.startNewThread(
                                    mode = AiModes.ANALYZE,
                                    initialAttachment = PendingAttachment(framePath, "Current Frame"),
                                    projectContextNote = ctx
                                ) { threadId ->
                                    navController.navigate(Routes.aiChat(threadId))
                                }
                            }
                        )
                    }

                    composable(Routes.MY_AI) {
                        MyAiHubScreen(
                            viewModel = myAiViewModel,
                            onOpenChat = { threadId -> navController.navigate(Routes.aiChat(threadId)) },
                            onOpenProviderSettings = {
                                openAiKeysInSettings = true
                                navigateTopLevel(Routes.SETTINGS)
                            },
                            modifier = Modifier.windowInsetsPadding(
                                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                            )
                        )
                    }

                    composable(
                        route = Routes.AI_CHAT,
                        arguments = listOf(navArgument("threadId") { type = NavType.StringType })
                    ) { entry ->
                        val threadId = entry.arguments?.getString("threadId").orEmpty()
                        MyAiChatScreen(
                            viewModel = myAiViewModel,
                            threadId = threadId,
                            onBack = { navController.popBackStack() },
                            onOpenProviderSettings = {
                                openAiKeysInSettings = true
                                navController.navigate(Routes.SETTINGS)
                            }
                        )
                    }

                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            container = container,
                            prefs = prefs,
                            aiViewModel = myAiViewModel,
                            openAiProvidersInitially = openAiKeysInSettings,
                            onAiProvidersOpened = { openAiKeysInSettings = false },
                            modifier = Modifier.windowInsetsPadding(
                                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                            )
                        )
                    }
                }
            }
        }
    }
}

private inline fun <reified T : ViewModel> simpleFactory(crossinline creator: () -> T): ViewModelProvider.Factory {
    return object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = creator() as VM
    }
}
