package com.daily.punch

import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.daily.punch.data.SyncStatus
import com.daily.punch.ui.CalendarScreen
import com.daily.punch.ui.HomeScreen
import com.daily.punch.ui.PunchUiState
import com.daily.punch.ui.PunchViewModel
import com.daily.punch.ui.TaskScreen
import com.daily.punch.ui.theme.DailyColors
import com.daily.punch.ui.theme.DailyPunchTheme

private const val SYNC_FILE_NAME = "punchin_log.csv"

/**
 * Google Drive greys out `.csv` files unless the broad wildcard type is accepted too.
 * The wildcard entry last keeps local document providers pickable while Drive's own
 * `.csv` filter stays visible.
 */
private val SYNC_MIME_TYPES = arrayOf(
    "text/csv",
    "text/comma-separated-values",
    "text/plain",
    "*/*",
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            DailyPunchTheme {
                val punchViewModel: PunchViewModel = viewModel()
                val state by punchViewModel.uiState.collectAsStateWithLifecycle()
                val syncStatus by punchViewModel.syncStatus.collectAsStateWithLifecycle()
                val lifecycleOwner = LocalLifecycleOwner.current

                DisposableEffect(lifecycleOwner, punchViewModel) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            punchViewModel.onResume()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                PunchApp(
                    state = state,
                    syncStatus = syncStatus,
                    onPunch = punchViewModel::recordPunch,
                    onCreateSyncFile = punchViewModel::onSyncFileCreated,
                    onOpenSyncFile = punchViewModel::onSyncFileOpened,
                    onSelectTask = punchViewModel::selectTask,
                    onCreateTask = punchViewModel::createTask,
                    onDeleteTask = punchViewModel::deleteTask,
                    onMoveTask = punchViewModel::moveTask,
                )
            }
        }
    }
}

private enum class PunchDestination {
    Home,
    Calendar,
    Tasks,
}

@Composable
private fun PunchApp(
    state: PunchUiState,
    syncStatus: SyncStatus,
    onPunch: () -> Unit,
    onCreateSyncFile: (Uri) -> Unit,
    onOpenSyncFile: (Uri) -> Unit,
    onSelectTask: (Long) -> Unit,
    onCreateTask: (String, Int) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onMoveTask: (Long, Int) -> Unit,
) {
    var destination by rememberSaveable { mutableStateOf(PunchDestination.Home) }

    val createSyncLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) onCreateSyncFile(uri)
    }

    val openSyncLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onOpenSyncFile(uri)
    }

    BackHandler(enabled = destination != PunchDestination.Home) {
        destination = PunchDestination.Home
    }

    AnimatedContent(
        targetState = destination,
        modifier = Modifier
            .fillMaxSize()
            .background(DailyColors.Black),
        transitionSpec = {
            val enteringHome = targetState == PunchDestination.Home
            val enter = if (enteringHome) {
                slideInHorizontally(tween(260)) { -it / 10 } + fadeIn(tween(220))
            } else {
                slideInHorizontally(tween(260)) { it / 8 } + fadeIn(tween(220))
            }
            val exit = if (enteringHome) {
                slideOutHorizontally(tween(240)) { it / 10 } + fadeOut(tween(150))
            } else {
                slideOutHorizontally(tween(240)) { -it / 12 } + fadeOut(tween(150))
            }
            enter togetherWith exit
        },
        label = "screen",
    ) { target ->
        when (target) {
            PunchDestination.Home -> HomeScreen(
                state = state,
                syncStatus = syncStatus,
                onPunch = onPunch,
                onOpenCalendar = { destination = PunchDestination.Calendar },
                onOpenTasks = { destination = PunchDestination.Tasks },
                onCreateSyncFile = { createSyncLauncher.launch(SYNC_FILE_NAME) },
                onOpenSyncFile = { openSyncLauncher.launch(SYNC_MIME_TYPES) },
            )

            PunchDestination.Calendar -> CalendarScreen(
                state = state,
                onBack = { destination = PunchDestination.Home },
            )

            PunchDestination.Tasks -> TaskScreen(
                state = state,
                onBack = { destination = PunchDestination.Home },
                onSelectTask = { taskId ->
                    onSelectTask(taskId)
                    destination = PunchDestination.Home
                },
                onCreateTask = onCreateTask,
                onDeleteTask = onDeleteTask,
                onMoveTask = onMoveTask,
            )
        }
    }
}
