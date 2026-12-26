package com.example.data.local

import android.content.Context
import com.example.data.model.RecitationMistake
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Lightweight offline JSON store for logged recitation & tashkeel mistakes.
 */
class MistakeStore(
    context: Context,
    moshi: Moshi = Moshi.Builder().build()
) {
    private val file = File(context.filesDir, "recitation_mistakes.json")
    private val listType = Types.newParameterizedType(List::class.java, RecitationMistake::class.java)
    private val adapter = moshi.adapter<List<RecitationMistake>>(listType)

    suspend fun loadMistakes(): List<RecitationMistake> = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext emptyList()
        runCatching {
            adapter.fromJson(file.readText()).orEmpty()
        }.getOrDefault(emptyList())
    }

    suspend fun saveMistakes(items: List<RecitationMistake>) = withContext(Dispatchers.IO) {
        val trimmed = items.take(150)
        runCatching {
            file.writeText(adapter.toJson(trimmed))
        }
    }
}
