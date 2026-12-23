package com.example.engine

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Deterministic 16-dimensional semantic text encoder supporting Russian and English prompts.
 * Maps concept keywords, color/mood modifiers, and character n-grams into a normalized vector
 * so Conditional SIREN models can train on multi-concept folders and interpolate between prompts.
 */
object TextEncoder {
    const val EMBED_DIM = 16

    data class ConceptSpec(
        val id: String,
        val displayName: String,
        val promptExample: String,
        val keywords: List<String>,
        val vector: FloatArray
    )

    val CONCEPTS: List<ConceptSpec> = listOf(
        ConceptSpec("cat", "Кот", "рыжий кот", listOf("кот", "кошк", "котёнок", "котенок", "мяу", "cat", "kitten", "kitty"), vec(1f, 0.2f, 0.1f, 0f, 0f, 0f, 0f, 0f, 0.4f, 0.2f, 0f, 0f, 0f, 0f, 0.2f, 0f)),
        ConceptSpec("dog", "Собака", "добрая собака", listOf("собак", "пёс", "пес", "щен", "dog", "puppy", "hound"), vec(0.9f, 0.8f, 0f, 0f, 0f, 0f, 0f, 0f, 0.3f, 0.1f, 0f, 0f, 0f, 0f, 0.1f, 0f)),
        ConceptSpec("sunset", "Закат", "красный закат над морем", listOf("закат", "рассвет", "sunset", "sunrise", "dusk"), vec(0f, 0f, 1f, 0.2f, 0.4f, 0.5f, 0f, 0f, 0.9f, 0f, 0f, 0f, 0.3f, 0f, 0f, 0f)),
        ConceptSpec("forest", "Лес", "зелёный лес и небо", listOf("лес", "дерев", "елк", "ёлк", "тайг", "forest", "tree", "pine", "wood"), vec(0f, 0f, 0f, 1f, 0f, 0f, 0.2f, 0f, 0f, 0.9f, 0f, 0f, 0f, 0f, 0f, 0f)),
        ConceptSpec("space", "Космос", "ночной неон космос", listOf("космос", "галакт", "планет", "звезд", "звёзд", "неон", "space", "galaxy", "nebula", "cosmos", "cyber"), vec(0f, 0f, 0f, 0f, 1f, 0.2f, 0f, 0.3f, 0f, 0f, 0.9f, 0.4f, 0f, 0f, 0f, 0.5f)),
        ConceptSpec("fire", "Огонь", "золотой огонь и пламя", listOf("огон", "плам", "кост", "fire", "flame", "lava", "burn"), vec(0f, 0f, 0.4f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 0f, 0.5f, 0f, 0f, 0f)),
        ConceptSpec("house", "Дом", "уютный дом", listOf("дом", "домик", "изб", "коттедж", "house", "home", "cabin"), vec(0f, 0f, 0f, 0.2f, 0f, 0f, 1f, 0.2f, 0.2f, 0.3f, 0f, 0f, 0f, 0.6f, 0f, 0f)),
        ConceptSpec("car", "Машина", "красная машина", listOf("машин", "авто", "тачк", "спорткар", "car", "auto", "vehicle"), vec(0f, 0f, 0f, 0f, 0f, 0.1f, 0.2f, 1f, 0.6f, 0f, 0f, 0f, 0f, 0.7f, 0f, 0.2f)),
        ConceptSpec("flower", "Цветок", "розовый цветок", listOf("цвет", "роз", "тюльп", "ромаш", "flower", "bloom", "petal"), vec(0.1f, 0f, 0.2f, 0.4f, 0f, 0f, 0f, 0f, 0.2f, 0.8f, 0f, 0.6f, 0f, 0f, 0.5f, 0f)),
        ConceptSpec("mountain", "Гора", "снежная гора и озеро", listOf("гор", "пик", "скал", "альп", "mountain", "peak", "alp"), vec(0f, 0f, 0.1f, 0.4f, 0.1f, 0f, 0f, 0f, 0f, 0.3f, 0.8f, 0f, 0f, 0.5f, 0f, 0.3f)),
        ConceptSpec("robot", "Робот", "синий робот", listOf("робот", "киборг", "андроид", "ии", "robot", "mech", "bot"), vec(0.2f, 0f, 0f, 0f, 0.3f, 0f, 0.1f, 0.6f, 0f, 0f, 0.2f, 0f, 0f, 1f, 0.2f, 0.6f)),
        ConceptSpec("sea", "Море", "голубое море и пляж", listOf("море", "океан", "пляж", "волн", "вод", "озер", "sea", "ocean", "beach", "water", "wave"), vec(0f, 0f, 0.2f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 1f, 0.1f, 0.3f, 0f, 0f, 0.2f)),
        ConceptSpec("moon", "Луна", "ночная луна", listOf("лун", "месяц", "ноч", "moon", "night", "lunar"), vec(0f, 0f, 0f, 0f, 0.7f, 0f, 0f, 0f, 0f, 0f, 0.5f, 0.1f, 0.9f, 0f, 0f, 0.4f)),
        ConceptSpec("apple", "Яблоко", "красное яблоко", listOf("яблок", "фрукт", "apple", "fruit"), vec(0f, 0f, 0.1f, 0.3f, 0f, 0.1f, 0f, 0f, 0.8f, 0.5f, 0f, 0f, 0f, 0f, 0.7f, 0f)),
        ConceptSpec("heart", "Сердце", "розовое сердце", listOf("сердц", "любов", "лайк", "heart", "love"), vec(0.1f, 0f, 0.2f, 0f, 0f, 0.2f, 0f, 0f, 0.7f, 0f, 0f, 0.9f, 0f, 0f, 1f, 0f)),
        ConceptSpec("city", "Город", "ночной город неон", listOf("город", "мегаполис", "небоскр", "улиц", "city", "urban", "skyline"), vec(0f, 0f, 0.1f, 0f, 0.5f, 0.1f, 0.8f, 0.4f, 0.1f, 0f, 0.2f, 0.3f, 0.2f, 0.5f, 0f, 1f))
    )

    private fun vec(vararg v: Float): FloatArray = FloatArray(EMBED_DIM) { i -> if (i < v.size) v[i] else 0f }

    fun encode(prompt: String): FloatArray {
        val clean = prompt.trim().lowercase()
        val out = FloatArray(EMBED_DIM)
        if (clean.isEmpty()) return out

        var matched = 0
        for (concept in CONCEPTS) {
            if (concept.keywords.any { clean.contains(it) }) {
                for (i in 0 until EMBED_DIM) out[i] += concept.vector[i]
                matched++
            }
        }

        // Color & mood modifiers
        if (clean.contains("красн") || clean.contains("рыж") || clean.contains("оранж") || clean.contains("тепл") || clean.contains("red") || clean.contains("orange")) {
            out[8] += 0.7f
        }
        if (clean.contains("син") || clean.contains("голуб") || clean.contains("холод") || clean.contains("blue") || clean.contains("cold")) {
            out[10] += 0.7f
        }
        if (clean.contains("зел") || clean.contains("зелё") || clean.contains("green")) {
            out[9] += 0.7f
        }
        if (clean.contains("розов") || clean.contains("фиолет") || clean.contains("pink") || clean.contains("purple") || clean.contains("неон")) {
            out[11] += 0.7f
        }
        if (clean.contains("золот") || clean.contains("желт") || clean.contains("жёлт") || clean.contains("солнц") || clean.contains("gold") || clean.contains("yellow")) {
            out[12] += 0.7f
        }
        if (clean.contains("ноч") || clean.contains("тёмн") || clean.contains("темн") || clean.contains("dark") || clean.contains("night")) {
            out[4] += 0.45f
            out[15] += 0.4f
        }

        // Add subtle character n-gram hash signal for arbitrary unique prompts
        val hashWeight = if (matched == 0) 1.0f else 0.12f
        for (idx in clean.indices) {
            val end = minOf(clean.length, idx + 3)
            val gram = clean.substring(idx, end)
            val h = gram.hashCode()
            val slot = abs(h) % EMBED_DIM
            val sign = if (((h ushr 5) and 1) == 0) 1f else -1f
            out[slot] += sign * hashWeight * 0.45f
        }

        // L2 normalize to keep embeddings bounded in [-1, 1]
        var normSq = 0f
        for (i in 0 until EMBED_DIM) normSq += out[i] * out[i]
        val norm = sqrt(normSq.toDouble()).toFloat()
        if (norm > 1e-6f) {
            for (i in 0 until EMBED_DIM) out[i] /= norm
        }
        return out
    }

    fun matchConceptId(prompt: String): String {
        val clean = prompt.trim().lowercase()
        for (concept in CONCEPTS) {
            if (concept.keywords.any { clean.contains(it) }) return concept.id
        }
        return "abstract"
    }

    fun interpolate(embedA: FloatArray, embedB: FloatArray, t: Float): FloatArray {
        val clamped = t.coerceIn(0f, 1f)
        val inv = 1f - clamped
        val out = FloatArray(EMBED_DIM)
        var normSq = 0f
        for (i in 0 until EMBED_DIM) {
            val v = embedA[i] * inv + embedB[i] * clamped
            out[i] = v
            normSq += v * v
        }
        val norm = sqrt(normSq.toDouble()).toFloat()
        if (norm > 1e-6f) {
            for (i in 0 until EMBED_DIM) out[i] /= norm
        }
        return out
    }
}
