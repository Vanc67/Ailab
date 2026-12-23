package com.example.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.engine.ArchitectureType
import com.example.engine.NeuralEngine
import com.example.engine.SemanticTargetGenerator
import com.example.engine.TextEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class DatasetItem(
    val id: String,
    val fileName: String,
    val filePath: String,
    val label: String,
    val prompt: String,
    val resolution: Int,
    val timestamp: Long,
    val source: String
)

data class DatasetFolder(
    val name: String,
    val path: String,
    val itemCount: Int,
    val sizeKb: Long
)

data class SavedModelMeta(
    val fileName: String,
    val displayName: String,
    val architecture: String,
    val neurons: Int,
    val layers: Int,
    val steps: Long,
    val psnrDb: Float,
    val ssim: Float,
    val sizeKb: Long,
    val timestamp: Long
)

data class ExportedImageItem(
    val fileName: String,
    val filePath: String,
    val prompt: String,
    val resolution: Int,
    val sizeKb: Long,
    val timestamp: Long
)

class StudioStorage(private val context: Context) {

    private val datasetsRoot = File(context.filesDir, "visionlab_datasets").apply { mkdirs() }
    private val modelsRoot = File(context.filesDir, "visionlab_models").apply { mkdirs() }
    private val exportsRoot = File(context.filesDir, "visionlab_exports").apply { mkdirs() }

    private fun sanitizeName(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").trim('_')
        return if (cleaned.isEmpty()) "dataset_${System.currentTimeMillis() % 10000}" else cleaned.take(32)
    }

    private fun folderDir(name: String): File = File(datasetsRoot, sanitizeName(name))

    private fun manifestFile(folderName: String): File = File(folderDir(folderName), "manifest.json")

    suspend fun listFolders(): List<DatasetFolder> = withContext(Dispatchers.IO) {
        if (datasetsRoot.listFiles()?.isEmpty() != false) {
            createFolder("default_concepts")
        }
        datasetsRoot.listFiles()
            ?.filter { it.isDirectory }
            ?.sortedBy { it.name.lowercase() }
            ?.map { dir ->
                val files = dir.listFiles().orEmpty()
                val pngCount = files.count { it.extension.equals("png", ignoreCase = true) }
                val totalBytes = files.sumOf { it.length() }
                DatasetFolder(
                    name = dir.name,
                    path = dir.absolutePath,
                    itemCount = pngCount,
                    sizeKb = totalBytes / 1024L
                )
            }.orEmpty()
    }

    suspend fun createFolder(rawName: String): String = withContext(Dispatchers.IO) {
        val name = sanitizeName(rawName)
        val dir = folderDir(name)
        dir.mkdirs()
        val mf = manifestFile(name)
        if (!mf.exists()) mf.writeText("[]")
        name
    }

    suspend fun deleteFolder(name: String): Boolean = withContext(Dispatchers.IO) {
        val dir = folderDir(name)
        if (dir.exists()) dir.deleteRecursively() else false
    }

    suspend fun listItems(folderName: String): List<DatasetItem> = withContext(Dispatchers.IO) {
        val dir = folderDir(folderName)
        if (!dir.exists()) return@withContext emptyList()
        val mf = manifestFile(folderName)
        if (!mf.exists()) return@withContext emptyList()
        runCatching {
            val arr = JSONArray(mf.readText())
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.getJSONObject(i)
                val fileName = obj.getString("fileName")
                val f = File(dir, fileName)
                if (!f.exists()) null else DatasetItem(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    fileName = fileName,
                    filePath = f.absolutePath,
                    label = obj.optString("label", "объект"),
                    prompt = obj.optString("prompt", ""),
                    resolution = obj.optInt("resolution", 64),
                    timestamp = obj.optLong("timestamp", f.lastModified()),
                    source = obj.optString("source", "starter")
                )
            }.sortedByDescending { it.timestamp }
        }.getOrDefault(emptyList())
    }

    private fun writeManifest(folderName: String, items: List<DatasetItem>) {
        val arr = JSONArray()
        for (item in items) {
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("fileName", item.fileName)
                put("label", item.label)
                put("prompt", item.prompt)
                put("resolution", item.resolution)
                put("timestamp", item.timestamp)
                put("source", item.source)
            })
        }
        manifestFile(folderName).writeText(arr.toString(2))
    }

    suspend fun saveBitmapToFolder(
        folderName: String,
        bitmap: Bitmap,
        label: String,
        prompt: String,
        source: String
    ): DatasetItem = withContext(Dispatchers.IO) {
        val dir = folderDir(folderName).apply { mkdirs() }
        val id = UUID.randomUUID().toString().take(8)
        val fileName = "${sanitizeName(label)}_${id}.png"
        val outFile = File(dir, fileName)
        val saveSize = minOf(maxOf(bitmap.width, bitmap.height), 256).coerceAtLeast(32)
        val resized = if (bitmap.width != saveSize || bitmap.height != saveSize) {
            Bitmap.createScaledBitmap(bitmap, saveSize, saveSize, true)
        } else bitmap
        FileOutputStream(outFile).use { fos ->
            resized.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        if (resized !== bitmap) resized.recycle()

        val item = DatasetItem(
            id = id,
            fileName = fileName,
            filePath = outFile.absolutePath,
            label = label.trim().ifEmpty { "образ" },
            prompt = prompt.trim().ifEmpty { label },
            resolution = saveSize,
            timestamp = System.currentTimeMillis(),
            source = source
        )
        val current = listItems(folderName).toMutableList()
        current.add(0, item)
        writeManifest(folderName, current)
        item
    }

    suspend fun importUriToFolder(folderName: String, uri: Uri, defaultLabel: String = "фото"): DatasetItem? =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val decoded = BitmapFactory.decodeStream(stream) ?: return@withContext null
                    val item = saveBitmapToFolder(folderName, decoded, defaultLabel, defaultLabel, "user_import")
                    decoded.recycle()
                    item
                }
            }.getOrNull()
        }

    suspend fun updateItemLabel(folderName: String, itemId: String, newLabel: String, newPrompt: String) =
        withContext(Dispatchers.IO) {
            val items = listItems(folderName).map { item ->
                if (item.id == itemId) item.copy(label = newLabel.trim(), prompt = newPrompt.trim()) else item
            }
            writeManifest(folderName, items)
        }

    suspend fun deleteItem(folderName: String, itemId: String) = withContext(Dispatchers.IO) {
        val current = listItems(folderName)
        val target = current.find { it.id == itemId }
        if (target != null) File(target.filePath).delete()
        writeManifest(folderName, current.filterNot { it.id == itemId })
    }

    /**
     * Populates a dataset folder with 16 recognizable real PNG images (cat, dog, sunset, etc.).
     */
    suspend fun seedStarterConcepts(folderName: String): Int = withContext(Dispatchers.IO) {
        val existing = listItems(folderName).map { it.label.lowercase() }.toSet()
        var added = 0
        for (concept in TextEncoder.CONCEPTS) {
            if (existing.contains(concept.displayName.lowercase())) continue
            val bmp = SemanticTargetGenerator.generateBitmap(concept.promptExample, 128)
            saveBitmapToFolder(folderName, bmp, concept.displayName, concept.promptExample, "starter")
            bmp.recycle()
            added++
        }
        added
    }

    suspend fun loadBitmap(filePath: String, maxSize: Int = 256): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val f = File(filePath)
            if (!f.exists()) return@withContext null
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(filePath, opts)
            var sample = 1
            while (opts.outWidth / sample > maxSize * 2 || opts.outHeight / sample > maxSize * 2) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(filePath, decodeOpts)
        }.getOrNull()
    }

    // === Model Checkpoints (.vlm + metadata JSON) ===

    suspend fun saveModel(
        engine: NeuralEngine,
        displayName: String,
        psnrDb: Float,
        ssim: Float
    ): SavedModelMeta = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString().take(6)
        val safe = sanitizeName(displayName)
        val binName = "${safe}_${id}.vlm"
        val binFile = File(modelsRoot, binName)
        FileOutputStream(binFile).use { engine.saveCheckpoint(it) }
        val cfg = engine.getConfig()
        val meta = SavedModelMeta(
            fileName = binName,
            displayName = displayName.trim().ifEmpty { "${cfg.architecture.label} model" },
            architecture = cfg.architecture.name,
            neurons = cfg.targetTotalNeurons,
            layers = cfg.numLayers,
            steps = engine.getTotalSteps(),
            psnrDb = psnrDb,
            ssim = ssim,
            sizeKb = maxOf(1L, binFile.length() / 1024L),
            timestamp = System.currentTimeMillis()
        )
        val metaList = listSavedModels().toMutableList()
        metaList.add(0, meta)
        writeModelsManifest(metaList)
        meta
    }

    suspend fun listSavedModels(): List<SavedModelMeta> = withContext(Dispatchers.IO) {
        val mf = File(modelsRoot, "models.json")
        if (!mf.exists()) return@withContext emptyList()
        runCatching {
            val arr = JSONArray(mf.readText())
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.getJSONObject(i)
                val fn = obj.getString("fileName")
                val f = File(modelsRoot, fn)
                if (!f.exists()) null else SavedModelMeta(
                    fileName = fn,
                    displayName = obj.optString("displayName", fn),
                    architecture = obj.optString("architecture", ArchitectureType.SIREN.name),
                    neurons = obj.optInt("neurons", 128),
                    layers = obj.optInt("layers", 2),
                    steps = obj.optLong("steps", 0L),
                    psnrDb = obj.optDouble("psnrDb", 0.0).toFloat(),
                    ssim = obj.optDouble("ssim", 0.0).toFloat(),
                    sizeKb = maxOf(1L, f.length() / 1024L),
                    timestamp = obj.optLong("timestamp", f.lastModified())
                )
            }.sortedByDescending { it.timestamp }
        }.getOrDefault(emptyList())
    }

    private fun writeModelsManifest(list: List<SavedModelMeta>) {
        val arr = JSONArray()
        for (m in list) {
            arr.put(JSONObject().apply {
                put("fileName", m.fileName)
                put("displayName", m.displayName)
                put("architecture", m.architecture)
                put("neurons", m.neurons)
                put("layers", m.layers)
                put("steps", m.steps)
                put("psnrDb", m.psnrDb.toDouble())
                put("ssim", m.ssim.toDouble())
                put("timestamp", m.timestamp)
            })
        }
        File(modelsRoot, "models.json").writeText(arr.toString(2))
    }

    suspend fun loadModelIntoEngine(engine: NeuralEngine, fileName: String) = withContext(Dispatchers.IO) {
        val binFile = File(modelsRoot, fileName)
        FileInputStream(binFile).use { engine.loadCheckpoint(it) }
    }

    suspend fun deleteModel(fileName: String) = withContext(Dispatchers.IO) {
        File(modelsRoot, fileName).delete()
        writeModelsManifest(listSavedModels().filterNot { it.fileName == fileName })
    }

    // === Exported PNG Gallery & Android Share/MediaStore ===

    suspend fun saveExportedImage(bitmap: Bitmap, prompt: String, resolution: Int): ExportedImageItem =
        withContext(Dispatchers.IO) {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val fileName = "visionlab_${resolution}px_${stamp}.png"
            val outFile = File(exportsRoot, fileName)
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            val item = ExportedImageItem(
                fileName = fileName,
                filePath = outFile.absolutePath,
                prompt = prompt,
                resolution = resolution,
                sizeKb = maxOf(1L, outFile.length() / 1024L),
                timestamp = System.currentTimeMillis()
            )
            val current = listExportedImages().toMutableList()
            current.add(0, item)
            writeExportsManifest(current)
            item
        }

    suspend fun listExportedImages(): List<ExportedImageItem> = withContext(Dispatchers.IO) {
        val mf = File(exportsRoot, "exports.json")
        if (!mf.exists()) return@withContext emptyList()
        runCatching {
            val arr = JSONArray(mf.readText())
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.getJSONObject(i)
                val fn = obj.getString("fileName")
                val f = File(exportsRoot, fn)
                if (!f.exists()) null else ExportedImageItem(
                    fileName = fn,
                    filePath = f.absolutePath,
                    prompt = obj.optString("prompt", "AI Output"),
                    resolution = obj.optInt("resolution", 256),
                    sizeKb = maxOf(1L, f.length() / 1024L),
                    timestamp = obj.optLong("timestamp", f.lastModified())
                )
            }.sortedByDescending { it.timestamp }
        }.getOrDefault(emptyList())
    }

    private fun writeExportsManifest(list: List<ExportedImageItem>) {
        val arr = JSONArray()
        for (e in list) {
            arr.put(JSONObject().apply {
                put("fileName", e.fileName)
                put("prompt", e.prompt)
                put("resolution", e.resolution)
                put("timestamp", e.timestamp)
            })
        }
        File(exportsRoot, "exports.json").writeText(arr.toString(2))
    }

    suspend fun deleteExportedImage(fileName: String) = withContext(Dispatchers.IO) {
        File(exportsRoot, fileName).delete()
        writeExportsManifest(listExportedImages().filterNot { it.fileName == fileName })
    }

    suspend fun saveBitmapToGallery(bitmap: Bitmap, title: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "${sanitizeName(title)}_${System.currentTimeMillis()}.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/VisionLabStudio")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext false
            context.contentResolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
            }
            true
        }.getOrDefault(false)
    }

    fun buildShareIntent(filePath: String): Intent? {
        val f = File(filePath)
        if (!f.exists()) return null
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
        return Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
