package com.example.engine

enum class ArchitectureType(val label: String, val subtitle: String) {
    SIREN("SIREN", "sin(ω₀·(Wx+b)) — классика v4.0"),
    COND_SIREN("Cond-SIREN", "Текст(16D)+XY → RGB (мульти-концепт)"),
    FOURIER_MLP("Fourier MLP", "2πBx + SiLU — чёткие края и детали"),
    HYBRID_CPPN("Hybrid CPPN", "sin / tanh / gauss — органика и узоры")
}

enum class OptimizerType(val label: String) {
    ADAM("Adam"),
    ADAMW("AdamW"),
    RMSPROP("RMSprop"),
    MOMENTUM("Momentum"),
    SGD("SGD")
}

enum class LossType(val label: String) {
    MSE("MSE (L2)"),
    MAE("MAE (L1)"),
    HUBER("Huber"),
    CHARBONNIER("Charbonnier")
}

enum class LrScheduleType(val label: String) {
    CONSTANT("Постоянная"),
    COSINE("Cosine"),
    STEP("Step Decay"),
    EXPONENTIAL("Exponential")
}

enum class WeightInitType(val label: String) {
    SIREN("SIREN"),
    HE("He/Kaiming"),
    XAVIER("Xavier"),
    UNIFORM("Uniform")
}

enum class QuantizationMode(val label: String, val levels: Int) {
    FP32("FP32 (Точно)", 0),
    FP16("FP16 (Имитация)", 2048),
    INT8("INT8 (256 ур.)", 255),
    INT4("INT4 (16 ур.)", 15)
}

data class AugmentationConfig(
    val horizontalFlip: Boolean = false,
    val brightnessJitter: Boolean = false,
    val colorShift: Boolean = false,
    val gaussianNoise: Boolean = false,
    val randomCrop: Boolean = false
) {
    fun anyEnabled(): Boolean =
        horizontalFlip || brightnessJitter || colorShift || gaussianNoise || randomCrop
}

data class NetworkConfig(
    val architecture: ArchitectureType = ArchitectureType.SIREN,
    val optimizer: OptimizerType = OptimizerType.ADAM,
    val lossType: LossType = LossType.MSE,
    val lrSchedule: LrScheduleType = LrScheduleType.COSINE,
    val weightInit: WeightInitType = WeightInitType.SIREN,
    val quantization: QuantizationMode = QuantizationMode.FP32,
    val targetTotalNeurons: Int = 128,
    val numLayers: Int = 2,
    val omega0: Float = 22f,
    val fourierScale: Float = 8f,
    val baseLearningRate: Float = 0.008f,
    val weightDecay: Float = 0.0001f,
    val gradClip: Float = 1.0f,
    val trainResolution: Int = 32,
    val outputResolution: Int = 256,
    val batchSize: Int = 64,
    val augmentation: AugmentationConfig = AugmentationConfig()
)

data class EvalMetrics(
    val mse: Float = 0f,
    val mae: Float = 0f,
    val psnrDb: Float = 0f,
    val ssim: Float = 0f,
    val accuracyPct: Float = 0f,
    val edgeError: Float = 0f,
    val evalTimeMs: Long = 0L
)

data class NetworkStats(
    val steps: Long = 0L,
    val activeNeurons: Int = 0,
    val totalRealNeurons: Int = 0,
    val requestedNeurons: Int = 0,
    val neuronsPerLayer: Int = 0,
    val numLayers: Int = 0,
    val parameterCount: Int = 0,
    val currentLr: Float = 0f,
    val stepsPerSec: Int = 0,
    val memoryMb: Float = 0f,
    val metrics: EvalMetrics = EvalMetrics(),
    val weightHistogram: List<Float> = emptyList(),
    val clampedNote: String? = null
)

data class BenchmarkMilestone(
    val era: String,
    val title: String,
    val targetPsnr: Float,
    val targetSsim: Float,
    val reached: Boolean
)

data class GraphNodeSnapshot(
    val layer: Int,
    val neuronIndex: Int,
    val active: Boolean
)

data class GraphSnapshot(
    val inputCount: Int,
    val numLayers: Int,
    val neuronsPerLayer: Int,
    val nodesByLayer: List<List<GraphNodeSnapshot>>
)

object QualityBenchmarks {
    fun buildMilestones(metrics: EvalMetrics): List<BenchmarkMilestone> = listOf(
        BenchmarkMilestone("1990s", "Перцептрон (пятна и градиенты)", 12f, 0.35f, metrics.psnrDb >= 12f),
        BenchmarkMilestone("2012", "Autoencoder (силуэты и цвета)", 18f, 0.60f, metrics.psnrDb >= 18f),
        BenchmarkMilestone("2015", "DCGAN-уровень (цель этапа)", 24f, 0.80f, metrics.psnrDb >= 24f && metrics.ssim >= 0.80f),
        BenchmarkMilestone("2020", "Чёткое нейро-поле (SIREN HD)", 30f, 0.90f, metrics.psnrDb >= 30f && metrics.ssim >= 0.90f)
    )
}
