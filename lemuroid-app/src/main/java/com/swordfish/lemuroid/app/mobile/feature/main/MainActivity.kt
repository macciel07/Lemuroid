package com.swordfish.lemuroid.app.mobile.feature.main

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.fredporciuncula.flow.preferences.FlowSharedPreferences
import com.swordfish.lemuroid.R
import com.swordfish.lemuroid.app.mobile.feature.app.LemuroidApp
import com.swordfish.lemuroid.app.mobile.feature.app.LemuroidAppViewModel
import com.swordfish.lemuroid.app.mobile.feature.editgame.EditGameScreen
import com.swordfish.lemuroid.app.mobile.feature.editgame.EditGameViewModel
import com.swordfish.lemuroid.app.mobile.feature.library.LibraryScreen
import com.swordfish.lemuroid.app.mobile.feature.library.LibraryViewModel
import com.swordfish.lemuroid.app.mobile.feature.gamepage.GamePage
import com.swordfish.lemuroid.app.mobile.feature.gamepage.GamePageActions
import com.swordfish.lemuroid.app.mobile.feature.look.ConsoleKind
import com.swordfish.lemuroid.app.mobile.feature.look.Look
import com.swordfish.lemuroid.app.shared.backup.SaveBackup
import com.swordfish.lemuroid.app.mobile.feature.settings.advanced.AdvancedSettingsScreen
import com.swordfish.lemuroid.app.mobile.feature.settings.advanced.AdvancedSettingsViewModel
import com.swordfish.lemuroid.app.mobile.feature.settings.bios.BiosScreen
import com.swordfish.lemuroid.app.mobile.feature.settings.bios.BiosSettingsViewModel
import com.swordfish.lemuroid.app.mobile.feature.settings.coreselection.CoresSelectionScreen
import com.swordfish.lemuroid.app.mobile.feature.settings.coreselection.CoresSelectionViewModel
import com.swordfish.lemuroid.app.mobile.feature.settings.general.SettingsScreen
import com.swordfish.lemuroid.app.mobile.feature.settings.general.SettingsViewModel
import com.swordfish.lemuroid.app.mobile.feature.settings.inputdevices.InputDevicesSettingsScreen
import com.swordfish.lemuroid.app.mobile.feature.settings.inputdevices.InputDevicesSettingsViewModel
import com.swordfish.lemuroid.app.mobile.feature.settings.savesync.SaveSyncSettingsScreen
import com.swordfish.lemuroid.app.mobile.feature.settings.savesync.SaveSyncSettingsViewModel
import com.swordfish.lemuroid.app.mobile.feature.shortcuts.ShortcutsGenerator
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.LemuroidActionHelp
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.LemuroidActionSync
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.LemuroidAlertDialog
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.lemuroidNavigationEnterTransition
import com.swordfish.lemuroid.app.mobile.shared.compose.ui.lemuroidNavigationExitTransition
import com.swordfish.lemuroid.app.shared.GameInteractor
import com.swordfish.lemuroid.app.shared.game.BaseGameActivity
import com.swordfish.lemuroid.app.shared.game.GameLauncher
import com.swordfish.lemuroid.app.shared.input.InputDeviceManager
import com.swordfish.lemuroid.app.shared.library.LibraryIndexScheduler
import com.swordfish.lemuroid.app.shared.library.PendingOperationsMonitor
import com.swordfish.lemuroid.app.shared.main.BusyActivity
import com.swordfish.lemuroid.app.shared.main.GameLaunchTaskHandler
import com.swordfish.lemuroid.app.shared.savesync.SaveSyncWork
import com.swordfish.lemuroid.app.shared.settings.SettingsInteractor
import com.swordfish.lemuroid.common.coroutines.safeLaunch
import com.swordfish.lemuroid.common.preferences.SharedPreferencesProvider
import com.swordfish.lemuroid.ext.feature.review.ReviewManager
import com.swordfish.lemuroid.lib.android.RetrogradeComponentActivity
import com.swordfish.lemuroid.lib.bios.BiosManager
import com.swordfish.lemuroid.lib.core.CoresSelection
import com.swordfish.lemuroid.lib.injection.PerActivity
import com.swordfish.lemuroid.lib.library.SystemID
import com.swordfish.lemuroid.lib.library.db.RetrogradeDatabase
import com.swordfish.lemuroid.lib.library.db.entity.Game
import com.swordfish.lemuroid.lib.preferences.SharedPreferencesHelper
import com.swordfish.lemuroid.lib.savesync.SaveSyncManager
import com.swordfish.lemuroid.lib.storage.DirectoriesManager
import dagger.Provides
import de.charlex.compose.material3.HtmlText
import javax.inject.Inject
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

@OptIn(DelicateCoroutinesApi::class)
class MainActivity :
    RetrogradeComponentActivity(),
    BusyActivity {
    @Inject
    lateinit var sharedPreferences: SharedPreferencesProvider

    @Inject
    lateinit var gameLaunchTaskHandler: GameLaunchTaskHandler

    @Inject
    lateinit var saveSyncManager: SaveSyncManager

    @Inject
    lateinit var retrogradeDb: RetrogradeDatabase

    @Inject
    lateinit var lemuroidLibrary: com.swordfish.lemuroid.lib.library.LemuroidLibrary

    @Inject
    lateinit var libretroMetadataProvider: com.swordfish.lemuroid.metadata.libretrodb.LibretroDBMetadataProvider

    @Inject
    lateinit var gameInteractor: GameInteractor

    @Inject
    lateinit var biosManager: BiosManager

    @Inject
    lateinit var coresSelection: CoresSelection

    @Inject
    lateinit var coreUpdater: com.swordfish.lemuroid.lib.core.CoreUpdater

    @Inject
    lateinit var settingsInteractor: SettingsInteractor

    @Inject
    lateinit var inputDeviceManager: InputDeviceManager

    private val reviewManager = ReviewManager()

    private val mainViewModel: MainViewModel by viewModels {
        MainViewModel.Factory(applicationContext, saveSyncManager, coreUpdater)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            SystemBarStyle.dark(Color.TRANSPARENT),
            SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        GlobalScope.safeLaunch {
            reviewManager.initialize(applicationContext)
        }

        Look.load(applicationContext)
        lifecycleScope.launch { SaveBackup.run(applicationContext) }

        // New ROMs dropped in the folder show up by themselves.
        if (savedInstanceState == null) {
            LibraryIndexScheduler.scheduleLibrarySync(applicationContext)
        }

        setContent {
            val navController = rememberNavController()
            LemuroidApp(
                viewModel = viewModel(
                    factory = LemuroidAppViewModel.Factory(applicationContext, sharedPreferences),
                ),
            ) {
                MainScreen(navController)
            }
        }
    }

    @Composable
    private fun MainScreen(navController: NavHostController) {
        val navBackStackEntry = navController.currentBackStackEntryAsState()
        val currentDestination = navBackStackEntry.value?.destination
        val currentRoute =
            currentDestination
                ?.route
                ?.let { MainRoute.findByRoute(it) }
                ?: MainRoute.HOME

        val infoDialogDisplayed =
            remember {
                mutableStateOf(false)
            }

        val selectedGameState =
            remember {
                mutableStateOf<Game?>(null)
            }

        val scanInProgress =
            remember {
                PendingOperationsMonitor(applicationContext).isDirectoryScanInProgress()
            }.collectAsState(initial = true)
                .value

        val onGameLongClick = { game: Game ->
            if (!scanInProgress) {
                selectedGameState.value = game
            }
        }

        val openingGameState = remember { mutableStateOf<Game?>(null) }

        // The library may be looking for new files. Instead of refusing to open the game we wait for it.
        val launchWhenIdle = { game: Game, launch: (Game) -> Unit ->
            if (openingGameState.value == null) {
                openingGameState.value = game
                lifecycleScope.launch {
                    try {
                        PendingOperationsMonitor(applicationContext).anyOperationInProgress().first { !it }
                        launch(game)
                    } finally {
                        openingGameState.value = null
                    }
                }
            }
        }

        val onGameClick = { game: Game -> launchWhenIdle(game, gameInteractor::onGamePlay) }

        val onGameFavoriteToggle = { game: Game, isFavorite: Boolean ->
            gameInteractor.onFavoriteToggle(game, isFavorite)
        }

        val onHelpPressed = {
            infoDialogDisplayed.value = true
        }

        val mainUIState =
            mainViewModel.state
                .collectAsState(MainViewModel.UiState())
                .value

        LaunchedEffect(currentRoute) {
            mainViewModel.refreshSaveSyncEnabled()
        }

        Box(modifier = Modifier.fillMaxSize()) {
            val commonActions: @Composable RowScope.() -> Unit = {
                if (mainUIState.saveSyncEnabled) {
                    LemuroidActionSync(
                        onClick = { SaveSyncWork.enqueueManualWork(applicationContext) },
                        enabled = !mainUIState.operationInProgress,
                    )
                }
                LemuroidActionHelp(onClick = onHelpPressed)
            }

            Column(modifier = Modifier.fillMaxSize()) {
                NavHost(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    navController = navController,
                    startDestination = MainRoute.HOME.route,
                    enterTransition = { lemuroidNavigationEnterTransition },
                    exitTransition = { lemuroidNavigationExitTransition },
                ) {
                    composable(MainRoute.HOME) {
                        LibraryScreen(
                            viewModel =
                                viewModel(
                                    factory = LibraryViewModel.Factory(applicationContext, retrogradeDb),
                                ),
                            openingGame = openingGameState.value,
                            onGameClick = onGameClick,
                            onGameLongClick = onGameLongClick,
                            onFavoriteToggle = onGameFavoriteToggle,
                            onOpenSettings = { navController.navigateToRoute(MainRoute.SETTINGS) },
                        )
                    }
                    composable(MainRoute.SETTINGS) {
                        SettingsScreen(
                            commonActions = commonActions,
                            viewModel =
                                viewModel(
                                    factory =
                                        SettingsViewModel.Factory(
                                            applicationContext,
                                            settingsInteractor,
                                            saveSyncManager,
                                            FlowSharedPreferences(
                                                SharedPreferencesHelper.getLegacySharedPreferences(
                                                    applicationContext,
                                                ),
                                            ),
                                        ),
                                ),
                            navController = navController,
                        )
                    }
                    composable(MainRoute.SETTINGS_ADVANCED) {
                        AdvancedSettingsScreen(
                            viewModel =
                                viewModel(
                                    factory =
                                        AdvancedSettingsViewModel.Factory(
                                            applicationContext,
                                            settingsInteractor,
                                        ),
                                ),
                            navController = navController,
                        )
                    }
                    composable(MainRoute.SETTINGS_BIOS) {
                        BiosScreen(
                            viewModel =
                                viewModel(
                                    factory = BiosSettingsViewModel.Factory(biosManager),
                                ),
                            navController = navController,
                        )
                    }
                    composable(MainRoute.SETTINGS_CORES_SELECTION) {
                        CoresSelectionScreen(
                            viewModel =
                                viewModel(
                                    factory =
                                        CoresSelectionViewModel.Factory(
                                            applicationContext,
                                            coresSelection,
                                        ),
                                ),
                            navController = navController,
                        )
                    }
                    composable(MainRoute.SETTINGS_INPUT_DEVICES) {
                        InputDevicesSettingsScreen(
                            viewModel =
                                viewModel(
                                    factory =
                                        InputDevicesSettingsViewModel.Factory(
                                            applicationContext,
                                            inputDeviceManager,
                                        ),
                                ),
                            navController = navController,
                        )
                    }
                    composable(MainRoute.SETTINGS_SAVE_SYNC) {
                        SaveSyncSettingsScreen(
                            viewModel =
                                viewModel(
                                    factory =
                                        SaveSyncSettingsViewModel.Factory(
                                            application,
                                            saveSyncManager,
                                        ),
                                ),
                            navController = navController,
                        )
                    }
                    dialog(MainRoute.EDIT_GAME) { entry ->
                        EditGameScreen(
                            viewModel =
                                viewModel(
                                    factory =
                                        EditGameViewModel.Factory(
                                            savedState = entry.savedStateHandle,
                                            game =
                                                Json.decodeFromString(
                                                    Game.serializer(),
                                                    checkNotNull(entry.arguments?.getString("game")),
                                                ),
                                            library = lemuroidLibrary,
                                            provider = libretroMetadataProvider,
                                        ),
                                ),
                            onDismiss = { navController.popBackStack() },
                        )
                    }
                }

                AnimatedVisibility(
                    // The library has its own progress line.
                    visible = mainUIState.backgroundOperation != null && currentRoute != MainRoute.HOME,
                    enter = slideInVertically { it } + expandVertically(expandFrom = Alignment.Bottom),
                    exit = slideOutVertically { it } + shrinkVertically(shrinkTowards = Alignment.Bottom),
                ) {
                    MainBackgroundOperationPanel(
                        operation = mainUIState.backgroundOperation,
                        onAction = mainViewModel::onBackgroundOperationAction,
                    )
                }
            }
        }

        AnimatedContent(
            targetState = selectedGameState.value,
            contentKey = { it?.id },
            transitionSpec = {
                (fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 12 }) togetherWith fadeOut(tween(160))
            },
            label = "game page",
        ) { game ->
            if (game != null) {
                GamePage(
                    game = game,
                    actions =
                        GamePageActions(
                            onPlay = onGameClick,
                            onRestart = { launchWhenIdle(it, gameInteractor::onGameRestart) },
                            onFavoriteToggle = onGameFavoriteToggle,
                            onCreateShortcut =
                                { it: Game -> gameInteractor.onCreateShortcut(it) }
                                    .takeIf { gameInteractor.supportShortcuts() },
                            onEdit = { navController.navigateToEditGame(it) },
                            games = {
                                retrogradeDb
                                    .gameDao()
                                    .observeBySystems(ConsoleKind.entries.map { it.systemId.dbname })
                                    .first()
                            },
                        ),
                    onDismiss = { selectedGameState.value = null },
                )
            }
        }

        if (infoDialogDisplayed.value) {
            val message =
                remember {
                    val systemFolders =
                        SystemID.entries
                            .joinToString(", ") { "<i>${it.dbname}</i>" }

                    getString(R.string.lemuroid_help_content)
                        .replace("\$SYSTEMS", systemFolders)
                }

            LemuroidAlertDialog(
                text = { HtmlText(text = message) },
                onDismissRequest = { infoDialogDisplayed.value = false },
                confirmButton = { },
            )
        }
    }

    override fun activity(): Activity = this

    // Launches already wait for background work, see launchWhenIdle.
    override fun isBusy(): Boolean = false

    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?,
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        when (requestCode) {
            BaseGameActivity.REQUEST_PLAY_GAME -> {
                Look.load(applicationContext)
                GlobalScope.safeLaunch { SaveBackup.run(applicationContext) }
                GlobalScope.safeLaunch {
                    gameLaunchTaskHandler.handleGameFinish(
                        true,
                        this@MainActivity,
                        resultCode,
                        data,
                    )
                }
            }
        }
    }

    @dagger.Module
    abstract class Module {
        @dagger.Module
        companion object {
            @Provides
            @PerActivity
            @JvmStatic
            fun settingsInteractor(
                activity: MainActivity,
                directoriesManager: DirectoriesManager,
            ) = SettingsInteractor(activity, directoriesManager)

            @Provides
            @PerActivity
            @JvmStatic
            fun gameInteractor(
                mainActivity: MainActivity,
                retrogradeDb: RetrogradeDatabase,
                shortcutsGenerator: ShortcutsGenerator,
                gameLauncher: GameLauncher,
            ) = GameInteractor(mainActivity, retrogradeDb, false, shortcutsGenerator, gameLauncher) {
                mainActivity.mainViewModel.onGameLaunched()
            }
        }
    }
}
