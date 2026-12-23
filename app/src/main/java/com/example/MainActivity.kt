package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.HdPreviewDialog
import com.example.ui.screens.BenchScreen
import com.example.ui.screens.DatasetScreen
import com.example.ui.screens.ModelLabScreen
import com.example.ui.screens.SavesScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.VisionLabTheme
import com.example.viewmodel.StudioViewModel

private data class NavTab(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val NAV_TABS = listOf(
    NavTab("Студия", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    NavTab("Модель", Icons.Filled.Tune, Icons.Outlined.Tune),
    NavTab("Датасет", Icons.Filled.Folder, Icons.Outlined.Folder),
    NavTab("Тесты", Icons.Filled.Science, Icons.Outlined.Science),
    NavTab("Сейвы", Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder)
)

class MainActivity : ComponentActivity() {
    private val viewModel: StudioViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            VisionLabTheme(darkTheme = state.darkTheme) {
                VisionLabApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun VisionLabApp(viewModel: StudioViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.toastMessage) {
        state.toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "VisionLab Studio",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${state.config.architecture.label} • ${state.config.optimizer.label} • ${state.config.trainResolution}px",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = (if (state.isTraining) LabEmerald else LabCyan).copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, (if (state.isTraining) LabEmerald else LabCyan).copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .background(if (state.isTraining) LabEmerald else LabCyan, CircleShape)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (state.isTraining) "ОБУЧЕНИЕ" else "PSNR ${"%.1f".format(state.stats.metrics.psnrDb)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (state.isTraining) LabEmerald else LabCyan
                                )
                            }
                        }
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp
                    ) {
                        NAV_TABS.forEachIndexed { idx, tab ->
                            NavigationBarItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == idx) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.title
                                    )
                                },
                                label = { Text(tab.title, maxLines = 1) }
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
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        NAV_TABS.forEachIndexed { idx, tab ->
                            NavigationRailItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == idx) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.title
                                    )
                                },
                                label = { Text(tab.title, maxLines = 1) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (selectedTab) {
                        0 -> StudioScreen(
                            state = state,
                            onPromptChange = viewModel::updatePrompt,
                            onGenerateFromText = { override -> viewModel.generateFromText(true, override) },
                            onEditByText = { override -> viewModel.editCurrentByText(true, override) },
                            onSynthesizePureNeural = viewModel::synthesizePureNeuralFromPrompt,
                            onPickPhoto = viewModel::loadUserPhotoAsTarget,
                            onToggleTrain = viewModel::toggleTraining,
                            onTrainBurst = viewModel::trainBurst,
                            onResetNet = viewModel::resetNetwork,
                            onNcaHeal = viewModel::ncaHeal,
                            onToggleHalf = viewModel::toggleHalfNeurons,
                            onToggleNeuron = viewModel::toggleNeuron,
                            onRenderHd = viewModel::renderHdPreview,
                            onSavePng = { viewModel.saveOutputToExports() },
                            onSaveToDataset = viewModel::saveCurrentOutputToDatasetFolder,
                            onRunAutoTest = {
                                viewModel.runFullAutoTestSuite()
                                selectedTab = 3
                            },
                            onSelectRes = { r -> viewModel.applyConfig(state.config.copy(trainResolution = r), false) },
                            onSelectOutputRes = { r -> viewModel.applyConfig(state.config.copy(outputResolution = r), false) }
                        )
                        1 -> ModelLabScreen(
                            state = state,
                            onApplyConfig = viewModel::applyConfig,
                            onUpdateAugmentation = viewModel::updateAugmentation,
                            onPruneRandom = viewModel::pruneRandom,
                            onPruneMagnitude = viewModel::pruneByMagnitude,
                            onInjectNoise = viewModel::injectWeightNoise,
                            onToggleHalf = viewModel::toggleHalfNeurons,
                            onNcaHeal = viewModel::ncaHeal
                        )
                        2 -> DatasetScreen(
                            state = state,
                            onSwitchFolder = viewModel::switchFolder,
                            onCreateFolder = viewModel::createFolder,
                            onDeleteFolder = viewModel::deleteFolder,
                            onSeedStarter = viewModel::seedStarterConcepts,
                            onImportPhotos = viewModel::importImagesToDataset,
                            onTrainFolder = viewModel::startFolderTraining,
                            onStopTraining = viewModel::stopTraining,
                            onUseAsTarget = { item ->
                                viewModel.useDatasetItemAsTarget(item)
                                selectedTab = 0
                            },
                            onEditItemLabel = viewModel::updateDatasetItemLabel,
                            onDeleteItem = viewModel::deleteDatasetItem
                        )
                        3 -> BenchScreen(
                            state = state,
                            onRunAutoTest = viewModel::runFullAutoTestSuite,
                            onRunPromptGallery = viewModel::runPromptGalleryTest,
                            onUpdateInterpolation = viewModel::updateInterpolation,
                            onRunSuperResSweep = viewModel::runSuperResSweep,
                            onRenderHd = viewModel::renderHdPreview
                        )
                        else -> SavesScreen(
                            state = state,
                            onSaveCheckpoint = viewModel::saveCheckpoint,
                            onLoadCheckpoint = { meta ->
                                viewModel.loadCheckpoint(meta)
                                selectedTab = 0
                            },
                            onDeleteCheckpoint = viewModel::deleteCheckpoint,
                            onShareExport = { path ->
                                viewModel.shareExport(path)?.let { intent ->
                                    context.startActivity(Intent.createChooser(intent, "Поделиться PNG"))
                                }
                            },
                            onDeleteExport = viewModel::deleteExport,
                            onSaveCurrentPng = { viewModel.saveOutputToExports() },
                            onToggleTheme = viewModel::toggleDarkTheme
                        )
                    }
                }
            }
        }
    }

    state.hdPreviewBitmap?.let { bmp ->
        HdPreviewDialog(
            bitmap = bmp,
            resolution = state.hdPreviewResolution,
            renderTimeMs = state.hdPreviewTimeMs,
            onSave = { viewModel.saveOutputToExports(bmp, state.hdPreviewResolution) },
            onDismiss = viewModel::dismissHdPreview
        )
    }
}
