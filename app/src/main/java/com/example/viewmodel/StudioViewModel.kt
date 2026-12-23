package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DatasetFolder
import com.example.data.DatasetItem
import com.example.data.ExportedImageItem
import com.example.data.SavedModelMeta
import com.example.data.StudioStorage
import com.example.engine.ArchitectureType
import com.example.engine.AugmentationConfig
import com.example.engine.BenchmarkMilestone
import com.example.engine.EvalMetrics
import com.example.engine.GraphSnapshot
import com.example.engine.LossType
import com.example.engine.LrScheduleType
import com.example.engine.NetworkConfig
import com.example.engine.NetworkStats
import com.example.engine.NeuralEngine
import com.example.engine.OptimizerType
import com.example.engine.QualityBenchmarks
import com.example.engine.QuantizationMode
import com.example.engine.SemanticTargetGenerator
import com.example.engine.TextEncoder
import com.example.engine.WeightInitType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AutoTestResult(
    val title: String,
    val detail: String,
    val passed: Boolean,
    val durationMs: Long
)

data class PromptGalleryResult(
    val prompt: String,
    val bitmap: Bitmap
)

data class SuperResResult(
    val resolution: Int,
    val renderTimeMs: Long,
    val bitmap: Bitmap
)

data class StudioUiState(
    val darkTheme: Boolean = true,
    val promptText: String = "рыжий кот",
    val statusBanner: String = "Готов к обучению и генерации",
    val toastMessage: String? = null,
    val config: NetworkConfig = NetworkConfig(),
    val stats: NetworkStats = NetworkStats(),
    val graphSnapshot: GraphSnapshot = GraphSnapshot(2, 2, 64, emptyList()),
    val targetBitmap: Bitmap? = null,
    val outputBitmap: Bitmap? = null,
    val isTraining: Boolean = false,
    val isTrainingFolder: Boolean = false,
    val isBusy: Boolean = false,
    val lossHistory: List<Float> = emptyList(),
    val psnrHistory: List<Float> = emptyList(),
    val milestones: List<BenchmarkMilestone> = emptyList(),
    // Dataset folders
    val folders: List<DatasetFolder> = emptyList(),
    val activeFolder: String = "default_concepts",
    val datasetItems: List<DatasetItem> = emptyList(),
    val datasetThumbnails: Map<String, Bitmap> = emptyMap(),
    val folderTrainProgressText: String? = null,
    // Benchmarks
    val autoTestResults: List<AutoTestResult> = emptyList(),
    val autoTestSummary: String = "Не запускался",
    val promptGallery: List<PromptGalleryResult> = emptyList(),
    val interpConceptA: String = "рыжий кот",
    val interpConceptB: String = "ночной неон космос",
    val interpAlpha: Float = 0.5f,
    val interpBitmap: Bitmap? = null,
    val superResResults: List<SuperResResult> = emptyList(),
    // Saves & Exports
    val savedModels: List<SavedModelMeta> = emptyList(),
    val exportedImages: List<ExportedImageItem> = emptyList(),
    val exportedThumbnails: Map<String, Bitmap> = emptyMap(),
    // HD Preview Dialog
    val hdPreviewBitmap: Bitmap? = null,
    val hdPreviewResolution: Int = 256,
    val hdPreviewTimeMs: Long = 0L
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = StudioStorage(application.applicationContext)
    private val engine = NeuralEngine()

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private var targetRgb: FloatArray? = null
    private var targetEmbed: FloatArray = TextEncoder.encode("рыжий кот")
    private var trainingJob: Job? = null
    private var folderSamplesCache: List<NeuralEngine.TrainingSample> = emptyList()

    init {
        initializeStudio()
    }

    private fun initializeStudio() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusBanner = "Инициализация студии и папки датасета...") }
            val cfg = engine.getConfig()
            val folders = storage.listFolders()
            val active = folders.firstOrNull()?.name ?: "default_concepts"
            var items = storage.listItems(active)
            if (items.isEmpty()) {
                storage.seedStarterConcepts(active)
                items = storage.listItems(active)
            }
            val models = storage.listSavedModels()
            val exports = storage.listExportedImages()

            // Initial target: cute ginger cat
            val initialPrompt = "рыжий кот"
            val initialBmp = withContext(Dispatchers.Default) {
                SemanticTargetGenerator.generateBitmap(initialPrompt, cfg.trainResolution)
            }
            val rgb = withContext(Dispatchers.Default) {
                SemanticTargetGenerator.bitmapToRgbFloat(initialBmp, cfg.trainResolution)
            }
            targetRgb = rgb
            targetEmbed = TextEncoder.encode(initialPrompt)

            // Quick real warmup training so user sees real AI learning right away
            val warmMetrics = withContext(Dispatchers.Default) {
                val sample = listOf(NeuralEngine.TrainingSample(rgb, cfg.trainResolution, targetEmbed))
                engine.trainBatch(sample, 240)
                engine.evaluate(rgb, cfg.trainResolution, targetEmbed)
            }
            val outBmp = withContext(Dispatchers.Default) {
                engine.renderBitmap(maxOf(cfg.trainResolution, 96), targetEmbed)
            }
            val stats = engine.getStats(warmMetrics, 0)
            val graph = engine.getGraphSnapshot()
            val refreshedFolders = storage.listFolders()

            _uiState.update {
                it.copy(
                    isBusy = false,
                    config = cfg,
                    stats = stats,
                    graphSnapshot = graph,
                    targetBitmap = initialBmp,
                    outputBitmap = outBmp,
                    lossHistory = listOf(warmMetrics.mse),
                    psnrHistory = listOf(warmMetrics.psnrDb),
                    milestones = QualityBenchmarks.buildMilestones(warmMetrics),
                    folders = refreshedFolders,
                    activeFolder = active,
                    datasetItems = items,
                    savedModels = models,
                    exportedImages = exports,
                    statusBanner = "Модель готова: «$initialPrompt» (PSNR ${"%.1f".format(warmMetrics.psnrDb)} дБ)"
                )
            }
            loadDatasetThumbnails(items)
            loadExportThumbnails(exports)
        }
    }

    private fun loadDatasetThumbnails(items: List<DatasetItem>) {
        viewModelScope.launch {
            val map = HashMap<String, Bitmap>()
            for (item in items.take(40)) {
                storage.loadBitmap(item.filePath, 160)?.let { map[item.id] = it }
            }
            _uiState.update { it.copy(datasetThumbnails = map) }
        }
    }

    private fun loadExportThumbnails(exports: List<ExportedImageItem>) {
        viewModelScope.launch {
            val map = HashMap<String, Bitmap>()
            for (item in exports.take(30)) {
                storage.loadBitmap(item.filePath, 160)?.let { map[item.fileName] = it }
            }
            _uiState.update { it.copy(exportedThumbnails = map) }
        }
    }

    fun toggleDarkTheme() {
        _uiState.update { it.copy(darkTheme = !it.darkTheme) }
    }

    fun updatePrompt(text: String) {
        _uiState.update { it.copy(promptText = text) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun dismissHdPreview() {
        _uiState.update { it.copy(hdPreviewBitmap = null) }
    }

    // === Text-to-Image & Img2Img Editing ===

    fun generateFromText(autoTrain: Boolean = true, overridePrompt: String? = null) {
        val prompt = (overridePrompt ?: _uiState.value.promptText).trim().ifEmpty { "рыжий кот" }
        _uiState.update { it.copy(promptText = prompt) }
        viewModelScope.launch {
            val cfg = engine.getConfig()
            val bmp = withContext(Dispatchers.Default) {
                SemanticTargetGenerator.generateBitmap(prompt, cfg.trainResolution)
            }
            val rgb = withContext(Dispatchers.Default) {
                SemanticTargetGenerator.bitmapToRgbFloat(bmp, cfg.trainResolution)
            }
            targetRgb = rgb
            targetEmbed = TextEncoder.encode(prompt)
            _uiState.update {
                it.copy(
                    targetBitmap = bmp,
                    statusBanner = "Цель по тексту: «$prompt» (${cfg.trainResolution}×${cfg.trainResolution})"
                )
            }
            if (autoTrain) {
                trainBurst(400)
            } else {
                refreshEvaluationAndOutput()
            }
        }
    }

    fun synthesizePureNeuralFromPrompt() {
        val prompt = _uiState.value.promptText.trim().ifEmpty { "рыжий кот" }
        viewModelScope.launch {
            val cfg = engine.getConfig()
            val embed = TextEncoder.encode(prompt)
            targetEmbed = embed
            val t0 = System.currentTimeMillis()
            val outBmp = withContext(Dispatchers.Default) {
                engine.renderBitmap(maxOf(cfg.trainResolution, 128), embed)
            }
            val dt = System.currentTimeMillis() - t0
            _uiState.update {
                it.copy(
                    outputBitmap = outBmp,
                    statusBanner = "Прямой синтез нейросети для «$prompt» за ${dt}мс",
                    toastMessage = if (cfg.architecture != ArchitectureType.COND_SIREN) {
                        "Совет: выберите Cond-SIREN и обучите на папке датасета для генерации разных концептов!"
                    } else null
                )
            }
        }
    }

    fun editCurrentByText(autoTrain: Boolean = true, overrideCommand: String? = null) {
        val currentRgb = targetRgb ?: return
        val cmd = (overrideCommand ?: _uiState.value.promptText).trim().ifEmpty { "теплее" }
        _uiState.update { it.copy(promptText = cmd) }
        viewModelScope.launch {
            val cfg = engine.getConfig()
            val editedRgb = withContext(Dispatchers.Default) {
                SemanticTargetGenerator.applyTextEdit(currentRgb, cfg.trainResolution, cmd)
            }
            val editedBmp = withContext(Dispatchers.Default) {
                SemanticTargetGenerator.rgbFloatToBitmap(editedRgb, cfg.trainResolution)
            }
            targetRgb = editedRgb
            _uiState.update {
                it.copy(
                    targetBitmap = editedBmp,
                    statusBanner = "Правка Img2Img: «$cmd»"
                )
            }
            if (autoTrain) {
                trainBurst(350)
            } else {
                refreshEvaluationAndOutput()
            }
        }
    }

    fun loadUserPhotoAsTarget(uri: Uri) {
        viewModelScope.launch {
            val cfg = engine.getConfig()
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { stream ->
                        android.graphics.BitmapFactory.decodeStream(stream)
                    }
                }.getOrNull()
            } ?: run {
                _uiState.update { it.copy(toastMessage = "Не удалось открыть изображение") }
                return@launch
            }
            val scaled = withContext(Dispatchers.Default) {
                Bitmap.createScaledBitmap(loaded, cfg.trainResolution, cfg.trainResolution, true)
            }
            val rgb = withContext(Dispatchers.Default) {
                SemanticTargetGenerator.bitmapToRgbFloat(scaled, cfg.trainResolution)
            }
            targetRgb = rgb
            _uiState.update {
                it.copy(
                    targetBitmap = scaled,
                    statusBanner = "Фото загружено (${cfg.trainResolution}×${cfg.trainResolution})",
                    toastMessage = "Фото установлено как эталон обучения"
                )
            }
            loaded.recycle()
            refreshEvaluationAndOutput()
        }
    }

    // === Training Loop ===

    fun toggleTraining() {
        if (_uiState.value.isTraining) {
            stopTraining()
        } else {
            startTraining(folderMode = false)
        }
    }

    fun startFolderTraining() {
        val items = _uiState.value.datasetItems
        if (items.isEmpty()) {
            _uiState.update { it.copy(toastMessage = "Папка пуста — добавьте фото или загрузите 16 концептов") }
            return
        }
        viewModelScope.launch {
            stopTraining()
            _uiState.update { it.copy(isBusy = true, statusBanner = "Подготовка датасета из папки...") }
            val cfg = engine.getConfig()
            val trainCfg = if (cfg.architecture != ArchitectureType.COND_SIREN) {
                cfg.copy(architecture = ArchitectureType.COND_SIREN).also {
                    withContext(Dispatchers.Default) { engine.rebuild(it) }
                }
            } else cfg

            val samples = withContext(Dispatchers.IO) {
                items.mapNotNull { item ->
                    val bmp = storage.loadBitmap(item.filePath, trainCfg.trainResolution) ?: return@mapNotNull null
                    val rgb = SemanticTargetGenerator.bitmapToRgbFloat(bmp, trainCfg.trainResolution)
                    bmp.recycle()
                    NeuralEngine.TrainingSample(
                        rgb = rgb,
                        size = trainCfg.trainResolution,
                        embedding = TextEncoder.encode(item.prompt.ifEmpty { item.label })
                    )
                }
            }
            if (samples.isEmpty()) {
                _uiState.update { it.copy(isBusy = false, toastMessage = "Не удалось прочитать изображения папки") }
                return@launch
            }
            folderSamplesCache = samples
            _uiState.update {
                it.copy(
                    isBusy = false,
                    config = trainCfg,
                    graphSnapshot = engine.getGraphSnapshot(),
                    statusBanner = "Обучение Cond-SIREN на папке «${it.activeFolder}» (${samples.size} фото)",
                    folderTrainProgressText = "Загружено ${samples.size} образов в ОЗУ"
                )
            }
            startTraining(folderMode = true)
        }
    }

    private fun startTraining(folderMode: Boolean) {
        stopTraining()
        _uiState.update {
            it.copy(
                isTraining = true,
                isTrainingFolder = folderMode,
                statusBanner = if (folderMode) "Обучение на датасет-папке..." else "Идёт обучение нейросети..."
            )
        }
        trainingJob = viewModelScope.launch(Dispatchers.Default) {
            var lastSpeedCheck = System.currentTimeMillis()
            var stepsSinceCheck = 0
            var currentSps = 0
            var frame = 0

            while (isActive) {
                val cfg = engine.getConfig()
                val samples = if (folderMode) {
                    folderSamplesCache
                } else {
                    val rgb = targetRgb ?: break
                    listOf(NeuralEngine.TrainingSample(rgb, cfg.trainResolution, targetEmbed))
                }
                if (samples.isEmpty()) break

                val batch = cfg.batchSize.coerceIn(8, 256)
                val loss = engine.trainBatch(samples, batch)
                stepsSinceCheck += batch
                frame++

                val now = System.currentTimeMillis()
                if (now - lastSpeedCheck >= 500L) {
                    currentSps = ((stepsSinceCheck * 1000L) / maxOf(1L, now - lastSpeedCheck)).toInt()
                    stepsSinceCheck = 0
                    lastSpeedCheck = now
                }

                if (frame % 2 == 0) {
                    val evalRgb = targetRgb ?: samples.first().rgb
                    val evalEmbed = if (folderMode) targetEmbed else targetEmbed
                    val metrics = engine.evaluate(evalRgb, cfg.trainResolution, evalEmbed)
                    val outBmp = engine.renderBitmap(maxOf(cfg.trainResolution, 96), evalEmbed)
                    val stats = engine.getStats(metrics, currentSps)
                    _uiState.update { s ->
                        s.copy(
                            stats = stats,
                            outputBitmap = outBmp,
                            lossHistory = (s.lossHistory + loss).takeLast(80),
                            psnrHistory = (s.psnrHistory + metrics.psnrDb).takeLast(80),
                            milestones = QualityBenchmarks.buildMilestones(metrics)
                        )
                    }
                }
                delay(18L)
            }
        }
    }

    fun stopTraining() {
        trainingJob?.cancel()
        trainingJob = null
        _uiState.update {
            it.copy(
                isTraining = false,
                isTrainingFolder = false
            )
        }
    }

    fun trainBurst(steps: Int) {
        val rgb = targetRgb ?: return
        viewModelScope.launch {
            val t0 = System.currentTimeMillis()
            val cfg = engine.getConfig()
            val metrics = withContext(Dispatchers.Default) {
                val samples = if (_uiState.value.isTrainingFolder && folderSamplesCache.isNotEmpty()) {
                    folderSamplesCache
                } else {
                    listOf(NeuralEngine.TrainingSample(rgb, cfg.trainResolution, targetEmbed))
                }
                engine.trainBatch(samples, steps)
                engine.evaluate(rgb, cfg.trainResolution, targetEmbed)
            }
            val dt = maxOf(1L, System.currentTimeMillis() - t0)
            val sps = ((steps * 1000L) / dt).toInt()
            val outBmp = withContext(Dispatchers.Default) {
                engine.renderBitmap(maxOf(cfg.trainResolution, 96), targetEmbed)
            }
            val stats = engine.getStats(metrics, sps)
            _uiState.update { s ->
                s.copy(
                    stats = stats,
                    outputBitmap = outBmp,
                    lossHistory = (s.lossHistory + metrics.mse).takeLast(80),
                    psnrHistory = (s.psnrHistory + metrics.psnrDb).takeLast(80),
                    milestones = QualityBenchmarks.buildMilestones(metrics),
                    statusBanner = "+$steps шагов за ${dt}мс • PSNR ${"%.1f".format(metrics.psnrDb)} дБ • SSIM ${"%.2f".format(metrics.ssim)}"
                )
            }
        }
    }

    fun resetNetwork() {
        stopTraining()
        viewModelScope.launch {
            val cfg = engine.getConfig()
            withContext(Dispatchers.Default) { engine.rebuild(cfg) }
            _uiState.update {
                it.copy(
                    lossHistory = emptyList(),
                    psnrHistory = emptyList(),
                    statusBanner = "Веса нейросети сброшены"
                )
            }
            refreshEvaluationAndOutput()
        }
    }

    private fun refreshEvaluationAndOutput() {
        viewModelScope.launch {
            val cfg = engine.getConfig()
            val rgb = targetRgb ?: return@launch
            val metrics = withContext(Dispatchers.Default) {
                engine.evaluate(rgb, cfg.trainResolution, targetEmbed)
            }
            val outBmp = withContext(Dispatchers.Default) {
                engine.renderBitmap(maxOf(cfg.trainResolution, 96), targetEmbed)
            }
            _uiState.update {
                it.copy(
                    stats = engine.getStats(metrics, it.stats.stepsPerSec),
                    graphSnapshot = engine.getGraphSnapshot(),
                    outputBitmap = outBmp,
                    milestones = QualityBenchmarks.buildMilestones(metrics)
                )
            }
        }
    }

    // === Architecture & Hyperparameters ===

    fun applyConfig(newConfig: NetworkConfig, rebuildWeights: Boolean) {
        val wasTraining = _uiState.value.isTraining
        if (rebuildWeights) stopTraining()
        viewModelScope.launch {
            val oldRes = engine.getConfig().trainResolution
            if (rebuildWeights) {
                withContext(Dispatchers.Default) { engine.rebuild(newConfig) }
            } else {
                engine.updateRuntimeHyperparams(newConfig)
            }
            if (oldRes != newConfig.trainResolution) {
                val prompt = _uiState.value.promptText.ifEmpty { "рыжий кот" }
                val bmp = withContext(Dispatchers.Default) {
                    SemanticTargetGenerator.generateBitmap(prompt, newConfig.trainResolution)
                }
                targetRgb = withContext(Dispatchers.Default) {
                    SemanticTargetGenerator.bitmapToRgbFloat(bmp, newConfig.trainResolution)
                }
                _uiState.update { it.copy(targetBitmap = bmp) }
            }
            _uiState.update {
                it.copy(
                    config = newConfig,
                    lossHistory = if (rebuildWeights) emptyList() else it.lossHistory,
                    psnrHistory = if (rebuildWeights) emptyList() else it.psnrHistory,
                    statusBanner = "Конфигурация обновлена: ${newConfig.architecture.label} / ${newConfig.optimizer.label}"
                )
            }
            refreshEvaluationAndOutput()
            if (wasTraining && rebuildWeights) startTraining(folderMode = false)
        }
    }

    fun updateAugmentation(aug: AugmentationConfig) {
        val cfg = _uiState.value.config.copy(augmentation = aug)
        engine.updateRuntimeHyperparams(cfg)
        _uiState.update { it.copy(config = cfg) }
    }

    // === Neuron Surgery / Pruning ===

    fun toggleNeuron(layer: Int, neuronIndex: Int) {
        engine.toggleNeuron(layer, neuronIndex)
        refreshEvaluationAndOutput()
    }

    fun toggleHalfNeurons() {
        engine.toggleHalfNeurons()
        refreshEvaluationAndOutput()
    }

    fun pruneRandom(fraction: Float) {
        engine.pruneRandom(fraction)
        _uiState.update { it.copy(statusBanner = "Случайное отключение ${(fraction * 100).toInt()}% нейронов") }
        refreshEvaluationAndOutput()
    }

    fun pruneByMagnitude(fraction: Float) {
        engine.pruneByMagnitude(fraction)
        _uiState.update { it.copy(statusBanner = "L2 Magnitude Pruning (${(fraction * 100).toInt()}% слабых узлов)") }
        refreshEvaluationAndOutput()
    }

    fun injectWeightNoise(strength: Float) {
        engine.injectWeightNoise(strength)
        _uiState.update { it.copy(statusBanner = "Добавлен шум весов ±$strength") }
        refreshEvaluationAndOutput()
    }

    fun ncaHeal() {
        engine.reviveAllNeurons()
        _uiState.update { it.copy(statusBanner = "NCA заживление: все нейроны восстановлены + дообучение") }
        trainBurst(280)
    }

    // === HD Super-Resolution & Export ===

    fun renderHdPreview(targetRes: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusBanner = "HD рендер ${targetRes}×${targetRes}...") }
            val t0 = System.currentTimeMillis()
            val bmp = withContext(Dispatchers.Default) {
                engine.renderBitmap(targetRes, targetEmbed)
            }
            val dt = System.currentTimeMillis() - t0
            _uiState.update {
                it.copy(
                    isBusy = false,
                    hdPreviewBitmap = bmp,
                    hdPreviewResolution = targetRes,
                    hdPreviewTimeMs = dt,
                    statusBanner = "HD ${targetRes}×${targetRes} готов за ${dt}мс"
                )
            }
        }
    }

    fun saveOutputToExports(bitmapOverride: Bitmap? = null, resolutionOverride: Int? = null) {
        viewModelScope.launch {
            val res = resolutionOverride ?: _uiState.value.config.outputResolution
            val bmp = bitmapOverride ?: withContext(Dispatchers.Default) {
                engine.renderBitmap(res, targetEmbed)
            }
            val item = storage.saveExportedImage(bmp, _uiState.value.promptText, bmp.width)
            val savedGallery = storage.saveBitmapToGallery(bmp, _uiState.value.promptText)
            val exports = storage.listExportedImages()
            _uiState.update {
                it.copy(
                    exportedImages = exports,
                    toastMessage = if (savedGallery) {
                        "PNG ${bmp.width}×${bmp.height} сохранён в Галерею и в Экспорт!"
                    } else {
                        "PNG ${bmp.width}×${bmp.height} сохранён в папку Экспорта (${item.sizeKb} КБ)"
                    }
                )
            }
            loadExportThumbnails(exports)
        }
    }

    fun shareExport(filePath: String): Intent? = storage.buildShareIntent(filePath)

    fun deleteExport(fileName: String) {
        viewModelScope.launch {
            storage.deleteExportedImage(fileName)
            val exports = storage.listExportedImages()
            _uiState.update { it.copy(exportedImages = exports) }
            loadExportThumbnails(exports)
        }
    }

    fun saveCurrentOutputToDatasetFolder() {
        val bmp = _uiState.value.outputBitmap ?: return
        val label = _uiState.value.promptText.trim().ifEmpty { "ai_output" }
        viewModelScope.launch {
            storage.saveBitmapToFolder(_uiState.value.activeFolder, bmp, label, label, "ai_generated")
            refreshDatasetState()
            _uiState.update { it.copy(toastMessage = "Добавлено в папку «${it.activeFolder}»") }
        }
    }

    // === Dataset Folder Operations ===

    fun switchFolder(folderName: String) {
        viewModelScope.launch {
            val items = storage.listItems(folderName)
            _uiState.update {
                it.copy(
                    activeFolder = folderName,
                    datasetItems = items,
                    statusBanner = "Папка датасета: $folderName (${items.size} файлов)"
                )
            }
            loadDatasetThumbnails(items)
        }
    }

    fun createFolder(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val created = storage.createFolder(name)
            refreshDatasetState(switchTo = created)
            _uiState.update { it.copy(toastMessage = "Папка «$created» создана") }
        }
    }

    fun deleteFolder(name: String) {
        viewModelScope.launch {
            storage.deleteFolder(name)
            val folders = storage.listFolders()
            val next = folders.firstOrNull()?.name ?: "default_concepts"
            val items = storage.listItems(next)
            _uiState.update {
                it.copy(
                    folders = folders,
                    activeFolder = next,
                    datasetItems = items,
                    toastMessage = "Папка «$name» удалена"
                )
            }
            loadDatasetThumbnails(items)
        }
    }

    fun seedStarterConcepts() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusBanner = "Генерация 16 базовых концептов в папку...") }
            val added = storage.seedStarterConcepts(_uiState.value.activeFolder)
            refreshDatasetState()
            _uiState.update {
                it.copy(
                    isBusy = false,
                    toastMessage = if (added > 0) "Добавлено $added PNG (кот, собака, дом, закат...)" else "Все 16 концептов уже в папке!"
                )
            }
        }
    }

    fun importImagesToDataset(uris: List<Uri>, defaultLabel: String = "фото") {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusBanner = "Импорт ${uris.size} фото в папку...") }
            var added = 0
            for (uri in uris) {
                if (storage.importUriToFolder(_uiState.value.activeFolder, uri, defaultLabel) != null) added++
            }
            refreshDatasetState()
            _uiState.update {
                it.copy(
                    isBusy = false,
                    toastMessage = "Импортировано $added из ${uris.size} изображений"
                )
            }
        }
    }

    fun updateDatasetItemLabel(itemId: String, newLabel: String, newPrompt: String) {
        viewModelScope.launch {
            storage.updateItemLabel(_uiState.value.activeFolder, itemId, newLabel, newPrompt)
            refreshDatasetState()
        }
    }

    fun deleteDatasetItem(itemId: String) {
        viewModelScope.launch {
            storage.deleteItem(_uiState.value.activeFolder, itemId)
            refreshDatasetState()
        }
    }

    fun useDatasetItemAsTarget(item: DatasetItem) {
        viewModelScope.launch {
            val cfg = engine.getConfig()
            val bmp = storage.loadBitmap(item.filePath, cfg.trainResolution) ?: return@launch
            val scaled = Bitmap.createScaledBitmap(bmp, cfg.trainResolution, cfg.trainResolution, true)
            targetRgb = withContext(Dispatchers.Default) {
                SemanticTargetGenerator.bitmapToRgbFloat(scaled, cfg.trainResolution)
            }
            targetEmbed = TextEncoder.encode(item.prompt.ifEmpty { item.label })
            _uiState.update {
                it.copy(
                    promptText = item.prompt.ifEmpty { item.label },
                    targetBitmap = scaled,
                    statusBanner = "Цель из папки: ${item.label}",
                    toastMessage = "«${item.label}» загружен в Студию"
                )
            }
            refreshEvaluationAndOutput()
        }
    }

    private suspend fun refreshDatasetState(switchTo: String? = null) {
        val folders = storage.listFolders()
        val active = switchTo ?: _uiState.value.activeFolder
        val items = storage.listItems(active)
        _uiState.update {
            it.copy(folders = folders, activeFolder = active, datasetItems = items)
        }
        loadDatasetThumbnails(items)
    }

    // === Benchmarks & Tests ===

    fun runFullAutoTestSuite() {
        stopTraining()
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusBanner = "Выполнение полного автотеста ИИ...") }
            val results = mutableListOf<AutoTestResult>()
            val cfg = engine.getConfig()

            // Test 1: Text-to-Image Cat Generation + Training
            val t1 = System.currentTimeMillis()
            val m1 = withContext(Dispatchers.Default) {
                val catBmp = SemanticTargetGenerator.generateBitmap("рыжий кот", cfg.trainResolution)
                val catRgb = SemanticTargetGenerator.bitmapToRgbFloat(catBmp, cfg.trainResolution)
                val catEmb = TextEncoder.encode("рыжий кот")
                engine.trainBatch(listOf(NeuralEngine.TrainingSample(catRgb, cfg.trainResolution, catEmb)), 350)
                targetRgb = catRgb
                targetEmbed = catEmb
                _uiState.update { it.copy(targetBitmap = catBmp, promptText = "рыжий кот") }
                engine.evaluate(catRgb, cfg.trainResolution, catEmb)
            }
            val dt1 = System.currentTimeMillis() - t1
            results.add(AutoTestResult("1. Text→Image (кот)", "PSNR ${"%.1f".format(m1.psnrDb)} дБ | SSIM ${"%.2f".format(m1.ssim)}", m1.psnrDb >= 15f, dt1))

            // Test 2: Img2Img Editing + Adaptation
            val t2 = System.currentTimeMillis()
            val m2 = withContext(Dispatchers.Default) {
                val edited = SemanticTargetGenerator.applyTextEdit(targetRgb!!, cfg.trainResolution, "холодный синий ночной фильтр")
                engine.trainBatch(listOf(NeuralEngine.TrainingSample(edited, cfg.trainResolution, targetEmbed)), 250)
                engine.evaluate(edited, cfg.trainResolution, targetEmbed)
            }
            val dt2 = System.currentTimeMillis() - t2
            results.add(AutoTestResult("2. Img2Img Редактор", "Адаптация ${"%.0f".format(m2.accuracyPct)}% | MSE ${"%.4f".format(m2.mse)}", m2.accuracyPct >= 65f, dt2))

            // Test 3: Pruning Resilience (50% off -> NCA heal)
            val t3 = System.currentTimeMillis()
            val m3 = withContext(Dispatchers.Default) {
                engine.pruneRandom(0.4f)
                val afterPrune = engine.evaluate(targetRgb!!, cfg.trainResolution, targetEmbed)
                engine.reviveAllNeurons()
                engine.trainBatch(listOf(NeuralEngine.TrainingSample(targetRgb!!, cfg.trainResolution, targetEmbed)), 150)
                val afterHeal = engine.evaluate(targetRgb!!, cfg.trainResolution, targetEmbed)
                afterPrune to afterHeal
            }
            val dt3 = System.currentTimeMillis() - t3
            results.add(AutoTestResult("3. Устойчивость / NCA", "После прунинга ${"%.1f".format(m3.first.psnrDb)} → Лечение ${"%.1f".format(m3.second.psnrDb)} дБ", m3.second.psnrDb >= m3.first.psnrDb, dt3))

            // Test 4: HD 256×256 Super-Resolution
            val t4 = System.currentTimeMillis()
            val hdBmp = withContext(Dispatchers.Default) { engine.renderBitmap(256, targetEmbed) }
            val dt4 = System.currentTimeMillis() - t4
            results.add(AutoTestResult("4. HD Апскейл 256×256", "Рендер за ${dt4}мс (${hdBmp.width}×${hdBmp.height})", dt4 < 8000L, dt4))

            val passedCount = results.count { it.passed }
            val totalMs = results.sumOf { it.durationMs }
            val finalMetrics = m3.second
            _uiState.update {
                it.copy(
                    isBusy = false,
                    autoTestResults = results,
                    autoTestSummary = "$passedCount/${results.size} пройдено • ${totalMs}мс",
                    outputBitmap = hdBmp,
                    stats = engine.getStats(finalMetrics, it.stats.stepsPerSec),
                    milestones = QualityBenchmarks.buildMilestones(finalMetrics),
                    statusBanner = "Автотест: $passedCount/${results.size} OK (${totalMs}мс)"
                )
            }
        }
    }

    fun runPromptGalleryTest() {
        val prompts = listOf("рыжий кот", "добрая собака", "красный закат", "зелёный лес", "ночной космос", "уютный дом")
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusBanner = "Генерация галереи тестов по 6 запросам...") }
            val list = withContext(Dispatchers.Default) {
                prompts.map { p ->
                    val emb = TextEncoder.encode(p)
                    PromptGalleryResult(p, engine.renderBitmap(96, emb))
                }
            }
            _uiState.update {
                it.copy(
                    isBusy = false,
                    promptGallery = list,
                    statusBanner = "Галерея 6 промптов сгенерирована из текущей нейросети"
                )
            }
        }
    }

    fun updateInterpolation(conceptA: String? = null, conceptB: String? = null, alpha: Float? = null) {
        val a = conceptA ?: _uiState.value.interpConceptA
        val b = conceptB ?: _uiState.value.interpConceptB
        val t = alpha ?: _uiState.value.interpAlpha
        _uiState.update { it.copy(interpConceptA = a, interpConceptB = b, interpAlpha = t) }
        viewModelScope.launch {
            val emb = TextEncoder.interpolate(TextEncoder.encode(a), TextEncoder.encode(b), t)
            val bmp = withContext(Dispatchers.Default) { engine.renderBitmap(96, emb) }
            _uiState.update { it.copy(interpBitmap = bmp) }
        }
    }

    fun runSuperResSweep() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusBanner = "Тест разрешений 32→512px...") }
            val sizes = listOf(32, 64, 128, 256, 512)
            val list = mutableListOf<SuperResResult>()
            for (sz in sizes) {
                val t0 = System.currentTimeMillis()
                val bmp = withContext(Dispatchers.Default) { engine.renderBitmap(sz, targetEmbed) }
                val dt = System.currentTimeMillis() - t0
                list.add(SuperResResult(sz, dt, bmp))
            }
            _uiState.update {
                it.copy(
                    isBusy = false,
                    superResResults = list,
                    statusBanner = "Тест HD-масштабирования завершён"
                )
            }
        }
    }

    // === Model Checkpoints ===

    fun saveCheckpoint(name: String) {
        viewModelScope.launch {
            val stats = _uiState.value.stats
            val saved = storage.saveModel(engine, name, stats.metrics.psnrDb, stats.metrics.ssim)
            val models = storage.listSavedModels()
            _uiState.update {
                it.copy(
                    savedModels = models,
                    toastMessage = "Модель «${saved.displayName}» сохранена (${saved.sizeKb} КБ)"
                )
            }
        }
    }

    fun loadCheckpoint(meta: SavedModelMeta) {
        stopTraining()
        viewModelScope.launch {
            runCatching {
                storage.loadModelIntoEngine(engine, meta.fileName)
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        config = engine.getConfig(),
                        statusBanner = "Загружен чекпоинт «${meta.displayName}»",
                        toastMessage = "Модель загружена (${meta.steps} шагов)"
                    )
                }
                refreshEvaluationAndOutput()
            }.onFailure { err ->
                _uiState.update { it.copy(toastMessage = "Ошибка загрузки: ${err.localizedMessage}") }
            }
        }
    }

    fun deleteCheckpoint(fileName: String) {
        viewModelScope.launch {
            storage.deleteModel(fileName)
            _uiState.update { it.copy(savedModels = storage.listSavedModels()) }
        }
    }

    override fun onCleared() {
        trainingJob?.cancel()
        super.onCleared()
    }
}
