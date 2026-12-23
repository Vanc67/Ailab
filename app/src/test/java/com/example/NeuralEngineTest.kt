package com.example

import com.example.engine.ArchitectureType
import com.example.engine.NetworkConfig
import com.example.engine.NeuralEngine
import com.example.engine.OptimizerType
import com.example.engine.TextEncoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.abs

class NeuralEngineTest {

    @Test
    fun sirenReducesLossAndRaisesPsnr() {
        val engine = NeuralEngine()
        val cfg = NetworkConfig(
            architecture = ArchitectureType.SIREN,
            optimizer = OptimizerType.ADAM,
            targetTotalNeurons = 64,
            numLayers = 2,
            omega0 = 16f,
            baseLearningRate = 0.01f,
            trainResolution = 16
        )
        engine.rebuild(cfg)

        val size = 16
        val target = FloatArray(size * size * 3) { idx ->
            val p = idx / 3
            val ch = idx % 3
            val x = (p % size) / (size - 1f)
            val y = (p / size) / (size - 1f)
            when (ch) {
                0 -> x
                1 -> y
                else -> (x + y) * 0.5f
            }
        }
        val before = engine.evaluate(target, size, null)
        engine.trainBatch(listOf(NeuralEngine.TrainingSample(target, size, null)), 500)
        val after = engine.evaluate(target, size, null)

        assertTrue("Expected MSE to decrease: before=${before.mse}, after=${after.mse}", after.mse < before.mse)
        assertTrue("Expected PSNR to increase: before=${before.psnrDb}, after=${after.psnrDb}", after.psnrDb > before.psnrDb)
        assertTrue("Expected valid finite SSIM", !after.ssim.isNaN() && after.ssim in 0f..1f)
    }

    @Test
    fun condSirenCheckpointRoundTripPreservesState() {
        val engine = NeuralEngine()
        val cfg = NetworkConfig(
            architecture = ArchitectureType.COND_SIREN,
            optimizer = OptimizerType.ADAMW,
            targetTotalNeurons = 48,
            numLayers = 2
        )
        engine.rebuild(cfg)
        val embCat = TextEncoder.encode("рыжий кот")
        val embSunset = TextEncoder.encode("красный закат")
        val dist = embCat.indices.sumOf { abs(embCat[it] - embSunset[it]).toDouble() }
        assertTrue("Embeddings for cat and sunset must differ", dist > 0.5)

        val target = FloatArray(16 * 16 * 3) { 0.65f }
        engine.trainBatch(listOf(NeuralEngine.TrainingSample(target, 16, embCat)), 100)
        val evalBefore = engine.evaluate(target, 16, embCat)

        val baos = ByteArrayOutputStream()
        engine.saveCheckpoint(baos)
        val bytes = baos.toByteArray()
        assertTrue("Checkpoint bytes should be non-empty", bytes.size > 100)

        val loadedEngine = NeuralEngine()
        val loadedCfg = loadedEngine.loadCheckpoint(ByteArrayInputStream(bytes))
        val evalAfter = loadedEngine.evaluate(target, 16, embCat)

        assertEquals(ArchitectureType.COND_SIREN, loadedCfg.architecture)
        assertEquals(100L, loadedEngine.getTotalSteps())
        assertTrue("Round-trip MSE should match closely", abs(evalBefore.mse - evalAfter.mse) < 1e-4f)
    }

    @Test
    fun pruningAndHealingWorkWithoutCrash() {
        val engine = NeuralEngine()
        engine.rebuild(NetworkConfig(targetTotalNeurons = 64, numLayers = 2))
        engine.pruneByMagnitude(0.5f)
        val prunedStats = engine.getStats(com.example.engine.EvalMetrics(), 0)
        assertTrue("Some neurons should be pruned", prunedStats.activeNeurons < prunedStats.totalRealNeurons)
        engine.reviveAllNeurons()
        val healedStats = engine.getStats(com.example.engine.EvalMetrics(), 0)
        assertEquals(healedStats.totalRealNeurons, healedStats.activeNeurons)
    }
}
