package com.example.engine

import android.graphics.Bitmap
import android.graphics.Color
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Real on-device Neural Field Engine supporting SIREN, Conditional SIREN (Text-to-Image),
 * Fourier Feature MLP, and Hybrid CPPN architectures with full forward/backpropagation,
 * Adam/AdamW/RMSprop/Momentum/SGD optimizers, neuron pruning, quantization simulation,
 * weight histograms, binary checkpoint serialization, and HD super-resolution rendering.
 */
class NeuralEngine {

    private class Layer(
        val inDim: Int,
        val outDim: Int,
        val isOutput: Boolean,
        val weights: FloatArray,
        val biases: FloatArray,
        val mask: ByteArray,
        val act: FloatArray,
        val z: FloatArray,
        val delta: FloatArray,
        val mW: FloatArray,
        val vW: FloatArray,
        val mB: FloatArray,
        val vB: FloatArray,
        val cppnType: IntArray
    )

    private val lock = Any()
    private var config: NetworkConfig = NetworkConfig()
    private var layers: Array<Layer> = emptyArray()
    private var inputDim: Int = 2
    private var inputBuf: FloatArray = FloatArray(2)
    private var fourierMatrix: FloatArray = FloatArray(0)
    private var fourierBands: Int = 16
    private var actualNeuronsPerLayer: Int = 64
    private var clampedNote: String? = null
    private var totalParams: Int = 0
    private var totalSteps: Long = 0L
    private var adamStep: Int = 0
    private val rng = Random(System.currentTimeMillis())

    init {
        rebuild(NetworkConfig())
    }

    fun getConfig(): NetworkConfig = synchronized(lock) { config }

    fun getTotalSteps(): Long = synchronized(lock) { totalSteps }

    fun rebuild(newConfig: NetworkConfig): NetworkStats = synchronized(lock) {
        config = newConfig
        val numLayers = newConfig.numLayers.coerceIn(1, 5)
        val requested = newConfig.targetTotalNeurons.coerceIn(1, 100_000)

        // Transparent RAM guard for real FloatArray weights on mobile JVM
        var perLayer = max(1, requested / numLayers)
        val note = when {
            numLayers == 1 && perLayer > 8192 -> {
                perLayer = 8192
                "Лимит ОЗУ устройства: 8 192 реальных нейронов в 1 слое (запрошено $requested)"
            }
            numLayers == 2 && perLayer > 512 -> {
                perLayer = 512
                "Лимит ОЗУ: 512 нейр./слой × 2 слоя (для плавного Adam 60fps)"
            }
            numLayers == 3 && perLayer > 320 -> {
                perLayer = 320
                "Лимит ОЗУ: 320 нейр./слой × 3 слоя"
            }
            numLayers >= 4 && perLayer > 224 -> {
                perLayer = 224
                "Лимит ОЗУ: 224 нейр./слой × $numLayers сл."
            }
            else -> null
        }

        actualNeuronsPerLayer = perLayer
        clampedNote = note

        inputDim = when (newConfig.architecture) {
            ArchitectureType.SIREN, ArchitectureType.HYBRID_CPPN -> 2
            ArchitectureType.COND_SIREN -> 2 + TextEncoder.EMBED_DIM
            ArchitectureType.FOURIER_MLP -> 2 + fourierBands * 2
        }
        inputBuf = FloatArray(inputDim)

        if (newConfig.architecture == ArchitectureType.FOURIER_MLP) {
            fourierMatrix = FloatArray(fourierBands * 2) {
                (rng.nextFloat() * 2f - 1f) * newConfig.fourierScale * 0.5f
            }
        }

        val built = ArrayList<Layer>(numLayers + 1)
        var inD = inputDim
        var params = 0
        val omega = newConfig.omega0

        for (l in 0 until numLayers) {
            val outD = perLayer
            val w = FloatArray(outD * inD)
            val b = FloatArray(outD)
            val mask = ByteArray(outD) { 1 }
            val scale = initScale(newConfig.weightInit, inD, outD, l == 0, omega, newConfig.architecture)
            for (i in w.indices) w[i] = (rng.nextFloat() * 2f - 1f) * scale
            for (j in 0 until outD) b[j] = (rng.nextFloat() * 2f - 1f) * if (newConfig.architecture == ArchitectureType.SIREN || newConfig.architecture == ArchitectureType.COND_SIREN) 0.5f else 0.1f
            val cppnTypes = IntArray(outD) { it % 4 }
            params += w.size + b.size
            built.add(
                Layer(
                    inDim = inD, outDim = outD, isOutput = false,
                    weights = w, biases = b, mask = mask,
                    act = FloatArray(outD), z = FloatArray(outD), delta = FloatArray(outD),
                    mW = FloatArray(w.size), vW = FloatArray(w.size),
                    mB = FloatArray(outD), vB = FloatArray(outD),
                    cppnType = cppnTypes
                )
            )
            inD = outD
        }

        // RGB output head (linear projection with proper Xavier/He scale, not divided by omega0)
        val wOut = FloatArray(3 * inD)
        val bOut = FloatArray(3)
        val outScale = sqrt(1.0f / max(1, inD).toFloat())
        for (i in wOut.indices) wOut[i] = (rng.nextFloat() * 2f - 1f) * outScale
        params += wOut.size + 3
        built.add(
            Layer(
                inDim = inD, outDim = 3, isOutput = true,
                weights = wOut, biases = bOut, mask = ByteArray(3) { 1 },
                act = FloatArray(3), z = FloatArray(3), delta = FloatArray(3),
                mW = FloatArray(wOut.size), vW = FloatArray(wOut.size),
                mB = FloatArray(3), vB = FloatArray(3),
                cppnType = IntArray(3)
            )
        )

        layers = built.toTypedArray()
        totalParams = params
        totalSteps = 0L
        adamStep = 0
        buildStatsLocked(EvalMetrics(), 0)
    }

    private fun initScale(
        init: WeightInitType,
        inDim: Int,
        outDim: Int,
        isFirst: Boolean,
        omega: Float,
        arch: ArchitectureType
    ): Float {
        return when (init) {
            WeightInitType.SIREN -> {
                if (isFirst && (arch == ArchitectureType.SIREN || arch == ArchitectureType.COND_SIREN)) {
                    1.0f / max(1, inDim).toFloat()
                } else {
                    sqrt(6.0f / max(1, inDim).toFloat()) / max(1f, omega)
                }
            }
            WeightInitType.HE -> sqrt(2.0f / max(1, inDim).toFloat())
            WeightInitType.XAVIER -> sqrt(6.0f / max(1, inDim + outDim).toFloat())
            WeightInitType.UNIFORM -> 0.5f / sqrt(max(1, inDim).toFloat())
        }
    }

    fun updateRuntimeHyperparams(newConfig: NetworkConfig) = synchronized(lock) {
        config = newConfig
    }

    private fun fillInput(nx: Float, ny: Float, embed: FloatArray?) {
        inputBuf[0] = nx
        inputBuf[1] = ny
        when (config.architecture) {
            ArchitectureType.COND_SIREN -> {
                val offset = 2
                if (embed != null) {
                    val copyLen = min(TextEncoder.EMBED_DIM, embed.size)
                    for (i in 0 until copyLen) inputBuf[offset + i] = embed[i]
                    for (i in copyLen until TextEncoder.EMBED_DIM) inputBuf[offset + i] = 0f
                } else {
                    for (i in 0 until TextEncoder.EMBED_DIM) inputBuf[offset + i] = 0f
                }
            }
            ArchitectureType.FOURIER_MLP -> {
                var o = 2
                val twoPi = (2.0 * PI).toFloat()
                for (b in 0 until fourierBands) {
                    val angle = twoPi * (fourierMatrix[b * 2] * nx + fourierMatrix[b * 2 + 1] * ny)
                    inputBuf[o++] = sin(angle)
                    inputBuf[o++] = cos(angle)
                }
            }
            else -> Unit
        }
    }

    private fun quantizeWeight(w: Float, levels: Int): Float {
        if (levels <= 0) return w
        val clamped = w.coerceIn(-2f, 2f)
        val norm = (clamped + 2f) * 0.25f
        val q = (norm * levels + 0.5f).toInt().toFloat() / levels
        return q * 4f - 2f
    }

    private fun forwardLocked(nx: Float, ny: Float, embed: FloatArray?): FloatArray {
        fillInput(nx, ny, embed)
        var prev = inputBuf
        val omega = config.omega0
        val arch = config.architecture
        val qLevels = config.quantization.levels

        for (l in layers.indices) {
            val layer = layers[l]
            val w = layer.weights
            val b = layer.biases
            val act = layer.act
            val z = layer.z
            val inD = layer.inDim
            val outD = layer.outDim

            if (!layer.isOutput) {
                val mask = layer.mask
                for (j in 0 until outD) {
                    if (mask[j].toInt() == 0) {
                        act[j] = 0f
                        z[j] = 0f
                        continue
                    }
                    var sum = b[j]
                    val off = j * inD
                    if (qLevels == 0) {
                        for (i in 0 until inD) sum += w[off + i] * prev[i]
                    } else {
                        for (i in 0 until inD) sum += quantizeWeight(w[off + i], qLevels) * prev[i]
                    }
                    when (arch) {
                        ArchitectureType.SIREN, ArchitectureType.COND_SIREN -> {
                            val zv = omega * sum
                            z[j] = zv
                            act[j] = sin(zv)
                        }
                        ArchitectureType.FOURIER_MLP -> {
                            z[j] = sum
                            // SiLU (swish) activation for smooth high-detail gradients
                            val sig = 1f / (1f + exp(-sum.coerceIn(-20f, 20f)))
                            act[j] = sum * sig
                        }
                        ArchitectureType.HYBRID_CPPN -> {
                            z[j] = sum
                            act[j] = when (layer.cppnType[j]) {
                                0 -> sin(sum * omega * 0.25f)
                                1 -> tanh(sum)
                                2 -> exp(-(sum * sum).coerceAtMost(12f))
                                else -> 1f / (1f + exp(-sum.coerceIn(-20f, 20f)))
                            }
                        }
                    }
                }
            } else {
                for (c in 0 until 3) {
                    var sum = b[c]
                    val off = c * inD
                    if (qLevels == 0) {
                        for (i in 0 until inD) sum += w[off + i] * prev[i]
                    } else {
                        for (i in 0 until inD) sum += quantizeWeight(w[off + i], qLevels) * prev[i]
                    }
                    z[c] = sum
                    // Sigmoid output maps cleanly to [0, 1] RGB
                    act[c] = 1f / (1f + exp(-sum.coerceIn(-16f, 16f)))
                }
            }
            prev = act
        }
        return prev
    }

    private fun currentScheduledLr(): Float {
        val base = config.baseLearningRate
        val s = totalSteps.toFloat()
        return when (config.lrSchedule) {
            LrScheduleType.CONSTANT -> base
            LrScheduleType.COSINE -> {
                val period = 4000f
                val progress = (s % period) / period
                base * (0.15f + 0.85f * 0.5f * (1f + cos(PI.toFloat() * progress)))
            }
            LrScheduleType.STEP -> base * 0.7f.pow((s / 1500f).toInt().coerceAtMost(5))
            LrScheduleType.EXPONENTIAL -> base * exp(-s * 0.00018f).coerceAtLeast(0.05f * base / max(1e-6f, base))
        }
    }

    data class TrainingSample(
        val rgb: FloatArray,
        val size: Int,
        val embedding: FloatArray?
    )

    /**
     * Runs a real training batch using the configured optimizer, loss function, LR scheduler,
     * gradient clipping, and optional data augmentations.
     */
    fun trainBatch(samples: List<TrainingSample>, stepsCount: Int): Float = synchronized(lock) {
        if (samples.isEmpty() || layers.isEmpty() || stepsCount <= 0) return 0f
        val lr = currentScheduledLr()
        val opt = config.optimizer
        val lossType = config.lossType
        val wd = config.weightDecay
        val clip = config.gradClip
        val omega = config.omega0
        val arch = config.architecture
        val aug = config.augmentation

        val b1 = 0.9f
        val b2 = 0.999f
        val eps = 1e-8f
        var sumLoss = 0f

        for (step in 0 until stepsCount) {
            val sample = samples[rng.nextInt(samples.size)]
            val size = sample.size
            val totalPix = size * size
            val invRes = if (size > 1) 2f / (size - 1) else 0f

            val pIdx = rng.nextInt(totalPix)
            val py = pIdx / size
            val px = pIdx - py * size

            var nx = px * invRes - 1f
            var ny = py * invRes - 1f
            var targetX = px
            var targetY = py

            if (aug.horizontalFlip && rng.nextBoolean()) {
                targetX = (size - 1 - px)
            }
            if (aug.randomCrop) {
                val jx = (rng.nextFloat() - 0.5f) * 0.06f
                val jy = (rng.nextFloat() - 0.5f) * 0.06f
                nx = (nx + jx).coerceIn(-1f, 1f)
                ny = (ny + jy).coerceIn(-1f, 1f)
            }

            val rgbOff = (targetY * size + targetX) * 3
            var tr = sample.rgb[rgbOff]
            var tg = sample.rgb[rgbOff + 1]
            var tb = sample.rgb[rgbOff + 2]

            if (aug.brightnessJitter) {
                val factor = 0.88f + rng.nextFloat() * 0.24f
                tr = (tr * factor).coerceIn(0f, 1f)
                tg = (tg * factor).coerceIn(0f, 1f)
                tb = (tb * factor).coerceIn(0f, 1f)
            }
            if (aug.colorShift) {
                tr = (tr + (rng.nextFloat() - 0.5f) * 0.08f).coerceIn(0f, 1f)
                tg = (tg + (rng.nextFloat() - 0.5f) * 0.08f).coerceIn(0f, 1f)
                tb = (tb + (rng.nextFloat() - 0.5f) * 0.08f).coerceIn(0f, 1f)
            }
            if (aug.gaussianNoise) {
                val n = (rng.nextFloat() - 0.5f) * 0.06f
                tr = (tr + n).coerceIn(0f, 1f)
                tg = (tg + n).coerceIn(0f, 1f)
                tb = (tb + n).coerceIn(0f, 1f)
            }

            val out = forwardLocked(nx, ny, sample.embedding)
            val err0 = out[0] - tr
            val err1 = out[1] - tg
            val err2 = out[2] - tb

            val outLayer = layers[layers.size - 1]
            val d0 = lossGrad(err0, lossType)
            val d1 = lossGrad(err1, lossType)
            val d2 = lossGrad(err2, lossType)

            outLayer.delta[0] = d0
            outLayer.delta[1] = d1
            outLayer.delta[2] = d2
            sumLoss += (err0 * err0 + err1 * err1 + err2 * err2) * 0.333333f

            adamStep++
            val bc1 = 1f - b1.pow(adamStep.coerceAtMost(5000))
            val bc2 = 1f - b2.pow(adamStep.coerceAtMost(5000))
            val stepScale = if (opt == OptimizerType.ADAM || opt == OptimizerType.ADAMW) {
                lr * sqrt(bc2) / max(1e-6f, bc1)
            } else lr

            for (l in layers.size - 1 downTo 0) {
                val layer = layers[l]
                val prevAct = if (l == 0) inputBuf else layers[l - 1].act
                val prevDelta = if (l == 0) null else layers[l - 1].delta
                val w = layer.weights
                val b = layer.biases
                val mW = layer.mW
                val vW = layer.vW
                val mB = layer.mB
                val vB = layer.vB
                val delta = layer.delta
                val inD = layer.inDim
                val outD = layer.outDim

                if (prevDelta != null) {
                    for (i in 0 until inD) prevDelta[i] = 0f
                }

                val layerLrScale = when {
                    layer.isOutput -> 1.5f
                    l == 0 && (arch == ArchitectureType.SIREN || arch == ArchitectureType.COND_SIREN) -> 0.12f
                    else -> 0.35f
                }

                for (j in 0 until outD) {
                    if (!layer.isOutput && layer.mask[j].toInt() == 0) continue

                    val actDeriv = if (layer.isOutput) {
                        0.5f
                    } else {
                        val zv = layer.z[j]
                        when (arch) {
                            ArchitectureType.SIREN, ArchitectureType.COND_SIREN -> omega * cos(zv)
                            ArchitectureType.FOURIER_MLP -> {
                                val sig = 1f / (1f + exp(-zv.coerceIn(-20f, 20f)))
                                sig * (1f + zv * (1f - sig))
                            }
                            ArchitectureType.HYBRID_CPPN -> when (layer.cppnType[j]) {
                                0 -> (omega * 0.25f) * cos(zv * omega * 0.25f)
                                1 -> { val t = tanh(zv); 1f - t * t }
                                2 -> -2f * zv * exp(-(zv * zv).coerceAtMost(12f))
                                else -> { val a = layer.act[j]; a * (1f - a) }
                            }
                        }
                    }

                    var gradZ = delta[j] * actDeriv
                    if (gradZ > clip) gradZ = clip else if (gradZ < -clip) gradZ = -clip
                    val off = j * inD
                    val effStep = stepScale * layerLrScale
                    val effLr = lr * layerLrScale

                    for (i in 0 until inD) {
                        val wi = off + i
                        if (prevDelta != null) prevDelta[i] += w[wi] * gradZ
                        val g = gradZ * prevAct[i]
                        w[wi] = updateWeight(w[wi], g, mW, vW, wi, opt, effStep, effLr, b1, b2, eps, wd)
                    }
                    b[j] = updateWeight(b[j], gradZ, mB, vB, j, opt, effStep, effLr, b1, b2, eps, 0f)
                }
            }
        }

        totalSteps += stepsCount
        sumLoss / stepsCount
    }

    private fun lossGrad(err: Float, type: LossType): Float = when (type) {
        LossType.MSE -> err
        LossType.MAE -> if (err > 0f) 0.5f else if (err < 0f) -0.5f else 0f
        LossType.HUBER -> {
            val d = 0.15f
            if (abs(err) <= d) err else d * (if (err > 0f) 1f else -1f)
        }
        LossType.CHARBONNIER -> {
            val epsSq = 0.002f
            err / sqrt(err * err + epsSq)
        }
    }

    private fun updateWeight(
        w: Float,
        g: Float,
        mArr: FloatArray,
        vArr: FloatArray,
        idx: Int,
        opt: OptimizerType,
        stepScale: Float,
        lr: Float,
        b1: Float,
        b2: Float,
        eps: Float,
        wd: Float
    ): Float {
        return when (opt) {
            OptimizerType.SGD -> w - lr * (g + wd * w)
            OptimizerType.MOMENTUM -> {
                val m = 0.9f * mArr[idx] + g
                mArr[idx] = m
                w - lr * (m + wd * w)
            }
            OptimizerType.RMSPROP -> {
                val v = 0.95f * vArr[idx] + 0.05f * g * g
                vArr[idx] = v
                w - lr * g / (sqrt(v) + eps)
            }
            OptimizerType.ADAM -> {
                val m = b1 * mArr[idx] + (1f - b1) * g
                val v = b2 * vArr[idx] + (1f - b2) * g * g
                mArr[idx] = m
                vArr[idx] = v
                w - stepScale * m / (sqrt(v) + eps)
            }
            OptimizerType.ADAMW -> {
                val m = b1 * mArr[idx] + (1f - b1) * g
                val v = b2 * vArr[idx] + (1f - b2) * g * g
                mArr[idx] = m
                vArr[idx] = v
                w * (1f - lr * wd) - stepScale * m / (sqrt(v) + eps)
            }
        }
    }

    fun evaluate(targetRgb: FloatArray, size: Int, embed: FloatArray? = null): EvalMetrics = synchronized(lock) {
        val t0 = System.currentTimeMillis()
        val inv = if (size > 1) 2f / (size - 1) else 0f
        var sumSq = 0.0
        var sumAbs = 0.0
        var sumTarget = 0.0
        var sumPred = 0.0
        val total = size * size
        val predRgb = FloatArray(total * 3)

        for (y in 0 until size) {
            val ny = y * inv - 1f
            for (x in 0 until size) {
                val nx = x * inv - 1f
                val out = forwardLocked(nx, ny, embed)
                val p = (y * size + x) * 3
                val pr = out[0].coerceIn(0f, 1f)
                val pg = out[1].coerceIn(0f, 1f)
                val pb = out[2].coerceIn(0f, 1f)
                predRgb[p] = pr; predRgb[p + 1] = pg; predRgb[p + 2] = pb

                val tr = targetRgb[p]; val tg = targetRgb[p + 1]; val tb = targetRgb[p + 2]
                val dr = pr - tr; val dg = pg - tg; val db = pb - tb
                sumSq += (dr * dr + dg * dg + db * db) / 3.0
                sumAbs += (abs(dr) + abs(dg) + abs(db)) / 3.0
                sumTarget += (tr + tg + tb) / 3.0
                sumPred += (pr + pg + pb) / 3.0
            }
        }

        val mse = (sumSq / total).toFloat()
        val mae = (sumAbs / total).toFloat()
        val psnr = if (mse < 1e-7f) 60f else (10.0 * log10(1.0 / mse)).toFloat().coerceIn(0f, 60f)
        val acc = ((1f - sqrt(mse)) * 100f).coerceIn(0f, 100f)

        // Real global SSIM approximation across luminance channels
        val meanT = (sumTarget / total).toFloat()
        val meanP = (sumPred / total).toFloat()
        var varT = 0.0; var varP = 0.0; var cov = 0.0
        var edgeErr = 0.0
        for (y in 0 until size) {
            for (x in 0 until size) {
                val p = (y * size + x) * 3
                val tl = (targetRgb[p] + targetRgb[p + 1] + targetRgb[p + 2]) / 3f
                val pl = (predRgb[p] + predRgb[p + 1] + predRgb[p + 2]) / 3f
                val dt = tl - meanT
                val dp = pl - meanP
                varT += dt * dt
                varP += dp * dp
                cov += dt * dp
                if (x + 1 < size && y + 1 < size) {
                    val rIdx = (y * size + x + 1) * 3
                    val dIdx = ((y + 1) * size + x) * 3
                    val tGx = abs(((targetRgb[rIdx] + targetRgb[rIdx + 1] + targetRgb[rIdx + 2]) / 3f) - tl)
                    val pGx = abs(((predRgb[rIdx] + predRgb[rIdx + 1] + predRgb[rIdx + 2]) / 3f) - pl)
                    val tGy = abs(((targetRgb[dIdx] + targetRgb[dIdx + 1] + targetRgb[dIdx + 2]) / 3f) - tl)
                    val pGy = abs(((predRgb[dIdx] + predRgb[dIdx + 1] + predRgb[dIdx + 2]) / 3f) - pl)
                    edgeErr += abs(tGx - pGx) + abs(tGy - pGy)
                }
            }
        }
        val vt = (varT / total).toFloat()
        val vp = (varP / total).toFloat()
        val cv = (cov / total).toFloat()
        val c1 = 0.0001f
        val c2 = 0.0009f
        val ssim = (((2f * meanT * meanP + c1) * (2f * cv + c2)) / ((meanT * meanT + meanP * meanP + c1) * (vt + vp + c2))).coerceIn(0f, 1f)
        val dt = System.currentTimeMillis() - t0
        EvalMetrics(
            mse = mse,
            mae = mae,
            psnrDb = psnr,
            ssim = ssim,
            accuracyPct = acc,
            edgeError = (edgeErr / max(1, (size - 1) * (size - 1))).toFloat(),
            evalTimeMs = dt
        )
    }

    fun renderBitmap(renderSize: Int, embed: FloatArray? = null): Bitmap = synchronized(lock) {
        val safeSize = renderSize.coerceIn(16, 1024)
        val pixels = IntArray(safeSize * safeSize)
        val inv = if (safeSize > 1) 2f / (safeSize - 1) else 0f
        for (y in 0 until safeSize) {
            val ny = y * inv - 1f
            val rowOff = y * safeSize
            for (x in 0 until safeSize) {
                val nx = x * inv - 1f
                val out = forwardLocked(nx, ny, embed)
                val r = (out[0].coerceIn(0f, 1f) * 255f).toInt()
                val g = (out[1].coerceIn(0f, 1f) * 255f).toInt()
                val b = (out[2].coerceIn(0f, 1f) * 255f).toInt()
                pixels[rowOff + x] = Color.rgb(r, g, b)
            }
        }
        val bmp = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, safeSize, 0, 0, safeSize, safeSize)
        bmp
    }

    fun toggleNeuron(layerIndex: Int, neuronIndex: Int) = synchronized(lock) {
        if (layerIndex in 0 until layers.size - 1) {
            val m = layers[layerIndex].mask
            if (neuronIndex in m.indices) {
                m[neuronIndex] = if (m[neuronIndex].toInt() == 1) 0 else 1
            }
        }
    }

    fun toggleHalfNeurons() = synchronized(lock) {
        val anyOff = layers.take(layers.size - 1).any { l -> l.mask.any { it.toInt() == 0 } }
        for (l in 0 until layers.size - 1) {
            val m = layers[l].mask
            for (j in m.indices) m[j] = if (anyOff || j % 2 == 0) 1 else 0
        }
    }

    fun pruneRandom(fraction: Float) = synchronized(lock) {
        val f = fraction.coerceIn(0f, 0.95f)
        for (l in 0 until layers.size - 1) {
            val m = layers[l].mask
            for (j in m.indices) {
                if (rng.nextFloat() < f) m[j] = 0
            }
        }
    }

    fun pruneByMagnitude(fraction: Float) = synchronized(lock) {
        val f = fraction.coerceIn(0f, 0.90f)
        for (l in 0 until layers.size - 1) {
            val layer = layers[l]
            val scores = FloatArray(layer.outDim)
            for (j in 0 until layer.outDim) {
                var sum = 0f
                val off = j * layer.inDim
                for (i in 0 until layer.inDim) sum += abs(layer.weights[off + i])
                scores[j] = sum
            }
            val sorted = scores.sortedArray()
            val threshold = sorted[((sorted.size - 1) * f).toInt()]
            for (j in 0 until layer.outDim) {
                if (scores[j] <= threshold) layer.mask[j] = 0
            }
        }
    }

    fun reviveAllNeurons() = synchronized(lock) {
        for (l in 0 until layers.size - 1) {
            val m = layers[l].mask
            for (j in m.indices) m[j] = 1
        }
    }

    fun injectWeightNoise(strength: Float) = synchronized(lock) {
        for (layer in layers) {
            for (i in layer.weights.indices) {
                layer.weights[i] += (rng.nextFloat() * 2f - 1f) * strength
            }
        }
    }

    fun getStats(metrics: EvalMetrics, stepsPerSec: Int): NetworkStats = synchronized(lock) {
        buildStatsLocked(metrics, stepsPerSec)
    }

    private fun buildStatsLocked(metrics: EvalMetrics, stepsPerSec: Int): NetworkStats {
        var active = 0
        var total = 0
        val hist = IntArray(16)
        var maxHist = 1
        for (l in 0 until layers.size - 1) {
            val m = layers[l].mask
            total += m.size
            for (j in m.indices) if (m[j].toInt() == 1) active++
        }
        var totalFloats = 0L
        for (layer in layers) {
            totalFloats += layer.weights.size * 3L + layer.biases.size * 3L // w, m, v
            val stride = max(1, layer.weights.size / 1200)
            var idx = 0
            while (idx < layer.weights.size) {
                val w = layer.weights[idx].coerceIn(-1.6f, 1.599f)
                val bin = (((w + 1.6f) / 3.2f) * 16f).toInt().coerceIn(0, 15)
                hist[bin]++
                if (hist[bin] > maxHist) maxHist = hist[bin]
                idx += stride
            }
        }
        return NetworkStats(
            steps = totalSteps,
            activeNeurons = active,
            totalRealNeurons = total,
            requestedNeurons = config.targetTotalNeurons,
            neuronsPerLayer = actualNeuronsPerLayer,
            numLayers = max(1, layers.size - 1),
            parameterCount = totalParams,
            currentLr = currentScheduledLr(),
            stepsPerSec = stepsPerSec,
            memoryMb = (totalFloats * 4f) / (1024f * 1024f),
            metrics = metrics,
            weightHistogram = hist.map { it.toFloat() / maxHist.toFloat() },
            clampedNote = clampedNote
        )
    }

    fun getGraphSnapshot(maxNodesPerLayer: Int = 20): GraphSnapshot = synchronized(lock) {
        val hiddenCount = max(0, layers.size - 1)
        val byLayer = (0 until hiddenCount).map { l ->
            val mask = layers[l].mask
            val count = min(mask.size, maxNodesPerLayer)
            (0 until count).map { i ->
                val realIdx = (i * mask.size) / max(1, count)
                GraphNodeSnapshot(
                    layer = l,
                    neuronIndex = realIdx,
                    active = mask[realIdx].toInt() == 1
                )
            }
        }
        GraphSnapshot(
            inputCount = inputDim,
            numLayers = hiddenCount,
            neuronsPerLayer = actualNeuronsPerLayer,
            nodesByLayer = byLayer
        )
    }

    fun saveCheckpoint(outputStream: OutputStream) = synchronized(lock) {
        val out = DataOutputStream(outputStream)
        out.writeInt(0x564C4D31) // Magic "VLM1"
        out.writeUTF(config.architecture.name)
        out.writeUTF(config.optimizer.name)
        out.writeUTF(config.lossType.name)
        out.writeInt(config.targetTotalNeurons)
        out.writeInt(config.numLayers)
        out.writeFloat(config.omega0)
        out.writeFloat(config.baseLearningRate)
        out.writeInt(config.trainResolution)
        out.writeLong(totalSteps)
        out.writeInt(layers.size)
        out.writeInt(fourierMatrix.size)
        for (v in fourierMatrix) out.writeFloat(v)
        for (layer in layers) {
            out.writeInt(layer.inDim)
            out.writeInt(layer.outDim)
            out.writeBoolean(layer.isOutput)
            out.writeInt(layer.weights.size)
            for (v in layer.weights) out.writeFloat(v)
            for (v in layer.biases) out.writeFloat(v)
            out.write(layer.mask)
        }
        out.flush()
    }

    fun loadCheckpoint(inputStream: InputStream): NetworkConfig = synchronized(lock) {
        val inp = DataInputStream(inputStream)
        val magic = inp.readInt()
        require(magic == 0x564C4D31) { "Неверный формат файла чекпоинта" }
        val arch = ArchitectureType.valueOf(inp.readUTF())
        val opt = OptimizerType.valueOf(inp.readUTF())
        val loss = LossType.valueOf(inp.readUTF())
        val targetNeurons = inp.readInt()
        val numLayers = inp.readInt()
        val omega = inp.readFloat()
        val baseLr = inp.readFloat()
        val trainRes = inp.readInt()
        val stepsLoaded = inp.readLong()
        val layerCount = inp.readInt()
        val fLen = inp.readInt()
        fourierMatrix = FloatArray(fLen) { inp.readFloat() }
        val loaded = ArrayList<Layer>(layerCount)
        var params = 0
        for (l in 0 until layerCount) {
            val inD = inp.readInt()
            val outD = inp.readInt()
            val isOut = inp.readBoolean()
            val wLen = inp.readInt()
            val w = FloatArray(wLen) { inp.readFloat() }
            val b = FloatArray(outD) { inp.readFloat() }
            val mask = ByteArray(outD)
            inp.readFully(mask)
            params += w.size + b.size
            loaded.add(
                Layer(
                    inDim = inD, outDim = outD, isOutput = isOut,
                    weights = w, biases = b, mask = mask,
                    act = FloatArray(outD), z = FloatArray(outD), delta = FloatArray(outD),
                    mW = FloatArray(wLen), vW = FloatArray(wLen),
                    mB = FloatArray(outD), vB = FloatArray(outD),
                    cppnType = IntArray(outD) { it % 4 }
                )
            )
        }
        layers = loaded.toTypedArray()
        inputDim = loaded.firstOrNull()?.inDim ?: 2
        inputBuf = FloatArray(inputDim)
        actualNeuronsPerLayer = loaded.firstOrNull()?.outDim ?: targetNeurons
        totalParams = params
        totalSteps = stepsLoaded
        adamStep = 0
        config = config.copy(
            architecture = arch,
            optimizer = opt,
            lossType = loss,
            targetTotalNeurons = targetNeurons,
            numLayers = numLayers,
            omega0 = omega,
            baseLearningRate = baseLr,
            trainResolution = trainRes
        )
        config
    }
}
