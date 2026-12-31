package com.example.data

import java.util.UUID

enum class NovelTranslationStyle(
    val id: String,
    val label: String,
    val shortLabel: String,
    val description: String
) {
    CONVERSATIONAL_BN(
        id = "conversational_bn",
        label = "Natural Bangla + EN",
        shortLabel = "BN+EN",
        description = "Spoken modern Bangla script keeping natural English words (like chatting with AI)"
    ),
    PURE_BN(
        id = "pure_bn",
        label = "Pure Bangla",
        shortLabel = "বাংলা",
        description = "Smooth modern Bengali translating everything into Bangla script"
    ),
    BANGLISH(
        id = "banglish",
        label = "Banglish",
        shortLabel = "Banglish",
        description = "Casual spoken Bengali written in English letters"
    );

    companion object {
        fun fromStored(value: String?): NovelTranslationStyle {
            val clean = value?.trim().orEmpty()
            return entries.firstOrNull {
                it.id.equals(clean, ignoreCase = true) || it.name.equals(clean, ignoreCase = true)
            } ?: CONVERSATIONAL_BN
        }
    }
}

data class NovelChapter(
    val id: String = UUID.randomUUID().toString(),
    val bookId: String,
    val index: Int,
    val title: String,
    val originalText: String,
    val translatedText: String = "",
    val translationStyleId: String = NovelTranslationStyle.CONVERSATIONAL_BN.id,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val isTranslated: Boolean get() = translatedText.isNotBlank()
    val originalWordCount: Int
        get() = originalText.trim().takeIf { it.isNotEmpty() }
            ?.split(Regex("\\s+"))?.size ?: 0
}

data class LightNovelBook(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val sourceFormat: String, // TXT, EPUB, MD, PASTE
    val chapterCount: Int,
    val translatedCount: Int = 0,
    val addedAt: Long = System.currentTimeMillis(),
    val lastReadChapterId: String? = null
)

data class NovelTranslationProgress(
    val chapterId: String,
    val chapterTitle: String,
    val completedChunks: Int,
    val totalChunks: Int,
    val status: String
) {
    val fraction: Float
        get() = if (totalChunks <= 0) 0f else (completedChunks.toFloat() / totalChunks.toFloat()).coerceIn(0f, 1f)
}
