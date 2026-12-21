@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package cz.skolnicek.app.ui

import cz.skolnicek.app.R

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.core.layout.WindowSizeClass
import cz.skolnicek.app.data.sync.SyncState
import cz.skolnicek.app.ui.screens.ExamsScreen
import cz.skolnicek.app.ui.components.MaxWidthContent
import cz.skolnicek.app.ui.components.expressiveShape
import cz.skolnicek.app.ui.screens.OnboardingScreen
import cz.skolnicek.app.ui.screens.ScheduleScreen
import cz.skolnicek.app.ui.screens.SettingsScreen
import cz.skolnicek.app.ui.screens.SubjectsScreen
import cz.skolnicek.app.pdf.SchedulePdfExporter
import kotlinx.coroutines.launch

enum class Screen(@StringRes val labelRes: Int, val icon: ImageVector) {
    SCHEDULE(R.string.rozvrh, Icons.Rounded.CalendarMonth),
    EXAMS(R.string.pisemky, Icons.Rounded.EditNote),
    SUBJECTS(R.string.predmety, Icons.AutoMirrored.Rounded.MenuBook),
    SETTINGS(R.string.nastaveni, Icons.Rounded.Settings),
}

@Composable
fun AppRoot(viewModel: MainViewModel) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    if (!ui.loaded) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularWavyProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }
    if (!ui.onboardingDone) {
        OnboardingScreen(ui, viewModel)
        return
    }
    var screenName by rememberSaveable { mutableStateOf(Screen.SCHEDULE.name) }
    val screen = Screen.entries.firstOrNull { it.name == screenName } ?: Screen.SCHEDULE
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saveableStateHolder = rememberSaveableStateHolder()
    val windowSizeClass = currentWindowAdaptiveInfo().windowSizeClass
    val rail = windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    val split = windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message -> snackbar.showSnackbar(message) }
    }
    val undoLabel = stringResource(R.string.zpet)
    LaunchedEffect(Unit) {
        viewModel.undoEvents.collect { event ->
            val result = snackbar.showSnackbar(
                message = event.message,
                actionLabel = event.actionLabel ?: undoLabel,
                withDismissAction = true,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) event.onUndo()
        }
    }
    BackHandler(enabled = screen != Screen.SCHEDULE) {
        screenName = Screen.SCHEDULE.name
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(MaterialTheme.colorScheme.primary, expressiveShape(7)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.School,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            stringResource(R.string.skolnicek),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                },
                actions = {
                    if (screen == Screen.SCHEDULE) {
                        val shareTitle = stringResource(R.string.sdilet_rozvrh)
                        val shareError = stringResource(R.string.sdileni_pdf_se_nepodarilo_otevrit)
                        IconButton(onClick = {
                            scope.launch {
                                val uri = viewModel.prepareSchedulePdf(ui.weekStart) ?: return@launch
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = SchedulePdfExporter.MIME_TYPE
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(intent, shareTitle))
                                }.onFailure {
                                    snackbar.showSnackbar(shareError)
                                }
                            }
                        }) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = stringResource(R.string.sdilet_rozvrh_do_pdf))
                        }
                    }
                    if (ui.syncStatus.state == SyncState.PENDING) {
                        CircularWavyProgressIndicator(
                            modifier = Modifier.padding(end = 12.dp).size(22.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                    }
                    if (screen != Screen.SCHEDULE) {
                        IconButton(onClick = {
                            viewModel.today()
                            screenName = Screen.SCHEDULE.name
                        }) {
                            Icon(Icons.Rounded.Today, contentDescription = "Dnes")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            )
        },
        bottomBar = {
            if (!rail) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    Screen.entries.forEach { item ->
                        NavigationBarItem(
                            selected = screen == item,
                            onClick = { screenName = item.name },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(stringResource(item.labelRes)) },
                        )
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Row(Modifier.padding(padding).fillMaxSize()) {
            if (rail) {
                NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    Spacer(Modifier.height(8.dp))
                    Screen.entries.forEach { item ->
                        NavigationRailItem(
                            selected = screen == item,
                            onClick = { screenName = item.name },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(stringResource(item.labelRes)) },
                        )
                    }
                }
            }
            val content: @Composable (Modifier) -> Unit = { contentModifier ->
                AnimatedContent(
                    targetState = screen,
                    modifier = contentModifier,
                    transitionSpec = {
                        (fadeIn(tween(220, delayMillis = 80)) + scaleIn(tween(220), initialScale = 0.985f))
                            .togetherWith(fadeOut(tween(100)) + scaleOut(tween(100), targetScale = 0.99f))
                            .using(SizeTransform(clip = false))
                    },
                    label = "screen-transition",
                ) { target ->
                    if (target == Screen.SETTINGS) {
                        SettingsScreen(ui, viewModel)
                    } else {
                        saveableStateHolder.SaveableStateProvider(target.name) {
                            when (target) {
                                Screen.SCHEDULE -> ScheduleScreen(ui, viewModel, split)
                                Screen.EXAMS -> ExamsScreen(ui, viewModel)
                                Screen.SUBJECTS -> SubjectsScreen(ui, viewModel, split)
                                Screen.SETTINGS -> Unit
                            }
                        }
                    }
                }
            }
            if (split) {
                content(Modifier.weight(1f).fillMaxSize())
            } else {
                MaxWidthContent(Modifier.weight(1f), maxWidth = 720.dp) {
                    content(Modifier.fillMaxSize())
                }
            }
        }
    }
}
