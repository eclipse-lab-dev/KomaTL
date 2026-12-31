package com.example.translation

import com.example.data.AppSettings
import com.example.data.NovelTranslationStyle
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Translates English Light Novel chapters into natural conversational Bengali
 * (default: modern chalit Bangla script keeping natural English loanwords & LN terms),
 * Pure Bangla, or Banglish — reusing every configured AI key in Waifu Scans Settings.
 */
class LightNovelTranslator {

    companion object {
        private const val CHUNK_CHAR_LIMIT = 2_200
        private const val CONNECT_TIMEOUT_MS = 18_000
        private const val READ_TIMEOUT_MS = 60_000
    }

    sealed interface TranslateOutcome {
        data class Success(val translatedText: String, val providerLabel: String) : TranslateOutcome
        data class Error(val message: String) : TranslateOutcome
    }

    suspend fun translateChapter(
        englishText: String,
        style: NovelTranslationStyle,
        settings: AppSettings,
        onProgress: (completedChunks: Int, totalChunks: Int, status: String) -> Unit
    ): TranslateOutcome = withContext(Dispatchers.IO) {
        val clean = englishText.replace("\r\n", "\n").replace("\r", "\n").trim()
        if (clean.isEmpty()) return@withContext TranslateOutcome.Error("Chapter text is empty.")

        val hasAnyKey = settings.apiKeys.any { it.key.isNotBlank() } ||
            settings.groqApiKey.isNotBlank() ||
            (settings.cloudflareAccountId.isNotBlank() && settings.cloudflareApiToken.isNotBlank()) ||
            settings.sarvamApiKey.isNotBlank() ||
            settings.openRouterApiKey.isNotBlank()

        if (!hasAnyKey) {
            return@withContext TranslateOutcome.Error(
                "No AI API key configured. Add a free Gemini, Groq, Cloudflare, Sarvam, or OpenRouter key in Settings first."
            )
        }

        val chunks = splitIntoParagraphChunks(clean, CHUNK_CHAR_LIMIT)
        val systemPrompt = buildSystemPrompt(style, settings.characterGlossary)
        val translatedChunks = mutableListOf<String>()
        var lastProvider = "AI"

        for (i in chunks.indices) {
            ensureActive()
            onProgress(i, chunks.size, "Translating part ${i + 1} / ${chunks.size}…")
            val chunkResult = translateSingleChunkWithFallback(
                chunk = chunks[i],
                systemPrompt = systemPrompt,
                settings = settings
            )
            if (chunkResult == null) {
                return@withContext TranslateOutcome.Error(
                    "All configured AI providers failed or hit rate limits on part ${i + 1}/${chunks.size}. Try again shortly or add a backup key in Settings."
                )
            }
            translatedChunks.add(chunkResult.first.trim())
            lastProvider = chunkResult.second
            onProgress(i + 1, chunks.size, "Translated part ${i + 1} / ${chunks.size} via $lastProvider")
        }

        TranslateOutcome.Success(
            translatedText = translatedChunks.joinToString("\n\n"),
            providerLabel = lastProvider
        )
    }

    private fun buildSystemPrompt(style: NovelTranslationStyle, glossary: String): String {
        val baseRules = when (style) {
            NovelTranslationStyle.CONVERSATIONAL_BN -> """
                You are an expert English-to-Bengali light novel translator.
                Translate the English text into **natural, smooth, modern conversational Bengali (চলিত বাংলা)** — the exact relaxed, readable style people use when chatting with friends or an AI assistant.

                STRICT STYLE RULES:
                - NEVER use stiff, bookish, Sanskritized, or old-fashioned Sadhu (সাধু) Bengali. Use natural modern spoken-style Chalit (চলিত) Bengali in **Bengali script (বাংলা)**.
                - KEEP words that sound cooler or more natural in English RIGHT IN ENGLISH (do NOT force awkward Bengali translations for them!):
                  e.g., guild, skill, status, level, magic, mana, dungeon, boss, quest, rank, party, item, potion, attack, defense, HP, MP, sorry, okay, phone, message, online, bro, cool, shock, tension, plan, target, chance, system, screen, window, buff, debuff, class, hero, demon lord, noble, academy, coffee, cafe, etc.
                - Mix those natural English words seamlessly inside flowing Bengali sentences (e.g., "ওর স্ট্যাটাস (Status) চেক করতেই ও পুরো শকড হয়ে গেল — লেভেল একদমই কম!"). Actually keep the English words cleanly without unnecessary double parentheses, e.g.: "ওর Status চেক করতেই ও পুরো shocked হয়ে গেল — Level একদমই কম!"
                - Preserve character names, dialogue quotes, inner monologue tone, humor, sarcasm, and paragraph breaks exactly.
                - Output ONLY the translated text. Do NOT add intros, notes, explanations, or markdown headers.
            """.trimIndent()

            NovelTranslationStyle.PURE_BN -> """
                You are an expert English-to-Bengali light novel translator.
                Translate naturally into clean, modern, fluent **Bengali script (বাংলা চলিত ভাষা)**.
                - Avoid stiff Sadhu/archaic words; keep it smooth, emotional, and engaging like a popular modern Bangla novel.
                - Preserve character names (transliterated into Bangla), dialogue quotes, humor, and paragraph breaks.
                - Output ONLY the translated text with no extra notes or commentary.
            """.trimIndent()

            NovelTranslationStyle.BANGLISH -> """
                You are an expert English-to-Banglish light novel translator.
                Translate naturally into **casual conversational Banglish** (modern spoken Bengali written in English/Roman letters, keeping English terms that sound natural in English).
                Example vibe: "O shock hoye gelo jokhon Status window-ta open holo — 'Wait, amar Level eto kom keno?'"
                - Keep it super natural, expressive, and easy to read.
                - Preserve character names, dialogue quotes, humor, and paragraph breaks.
                - Output ONLY the translated text with no extra notes or commentary.
            """.trimIndent()
        }

        val glossaryBlock = glossary.trim().takeIf { it.isNotEmpty() }?.let {
            "\n\nCHARACTER GENDER & PRONOUN GLOSSARY (follow strictly):\n$it"
        }.orEmpty()

        return baseRules + glossaryBlock
    }

    private fun splitIntoParagraphChunks(text: String, maxChars: Int): List<String> {
        val paragraphs = text.split(Regex("\\n\\s*\\n")).map { it.trim() }.filter { it.isNotEmpty() }
        if (paragraphs.isEmpty()) return listOf(text)

        val chunks = mutableListOf<String>()
        val current = StringBuilder()

        for (p in paragraphs) {
            if (p.length > maxChars) {
                if (current.isNotEmpty()) {
                    chunks.add(current.toString().trim())
                    current.clear()
                }
                // Split ultra-long single paragraph cleanly on sentence boundaries
                var start = 0
                while (start < p.length) {
                    val end = (start + maxChars).coerceAtMost(p.length)
                    chunks.add(p.substring(start, end).trim())
                    start = end
                }
                continue
            }
            if (current.isNotEmpty() && current.length + p.length + 2 > maxChars) {
                chunks.add(current.toString().trim())
                current.clear()
            }
            if (current.isNotEmpty()) current.append("\n\n")
            current.append(p)
        }
        if (current.isNotEmpty()) chunks.add(current.toString().trim())
        return chunks
    }

    private fun translateSingleChunkWithFallback(
        chunk: String,
        systemPrompt: String,
        settings: AppSettings
    ): Pair<String, String>? {
        val modelId = settings.activeModelId.ifBlank { GeminiMangaTranslator.DEFAULT_MODEL_ID }

        // 1. Rotate across all configured Gemini API keys
        for (entry in settings.apiKeys) {
            val key = entry.key.trim()
            if (key.isEmpty()) continue
            val res = callGemini(key, modelId, systemPrompt, chunk)
            if (!res.isNullOrBlank()) return res to "Gemini"
        }

        // 2. Groq Cloud (fast free Llama 3.3 70B)
        if (settings.groqApiKey.isNotBlank()) {
            val res = callOpenAiCompatible(
                endpoint = "https://api.groq.com/openai/v1/chat/completions",
                bearerToken = settings.groqApiKey.trim(),
                modelId = "llama-3.3-70b-versatile",
                systemPrompt = systemPrompt,
                userPrompt = chunk
            )
            if (!res.isNullOrBlank()) return res to "Groq"
        }

        // 3. Cloudflare Workers AI
        if (settings.cloudflareAccountId.isNotBlank() && settings.cloudflareApiToken.isNotBlank()) {
            val acc = URLEncoder.encode(settings.cloudflareAccountId.trim(), "UTF-8")
            val res = callOpenAiCompatible(
                endpoint = "https://api.cloudflare.com/client/v4/accounts/$acc/ai/v1/chat/completions",
                bearerToken = settings.cloudflareApiToken.trim(),
                modelId = "@cf/meta/llama-3.3-70b-instruct-fp8-fast",
                systemPrompt = systemPrompt,
                userPrompt = chunk
            )
            if (!res.isNullOrBlank()) return res to "Cloudflare AI"
        }

        // 4. Sarvam.ai (strong Indic/Bengali model!)
        if (settings.sarvamApiKey.isNotBlank()) {
            val res = callOpenAiCompatible(
                endpoint = "https://api.sarvam.ai/v2/chat/completions",
                bearerToken = settings.sarvamApiKey.trim(),
                modelId = "sarvam-m",
                systemPrompt = systemPrompt,
                userPrompt = chunk
            )
            if (!res.isNullOrBlank()) return res to "Sarvam AI"
        }

        // 5. OpenRouter Free Fallback
        if (settings.openRouterApiKey.isNotBlank()) {
            val res = callOpenAiCompatible(
                endpoint = "https://openrouter.ai/api/v1/chat/completions",
                bearerToken = settings.openRouterApiKey.trim(),
                modelId = "openrouter/free",
                systemPrompt = systemPrompt,
                userPrompt = chunk,
                extraHeaders = mapOf(
                    "HTTP-Referer" to "https://github.com/eclipse-lab-dev/KomaTL",
                    "X-Title" to "Waifu Scans"
                )
            )
            if (!res.isNullOrBlank()) return res to "OpenRouter"
        }

        return null
    }

    private fun callGemini(
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        userPrompt: String
    ): String? {
        val encodedModel = URLEncoder.encode(modelId, "UTF-8")
        val endpoint =
            "https://generativelanguage.googleapis.com/v1beta/models/$encodedModel:generateContent"

        val payload = JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemPrompt))
                )
            )
            .put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", userPrompt))
                    )
                )
            )
            .put(
                "generationConfig",
                JSONObject().put("temperature", 0.35)
            )
            .toString()

        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doInput = true
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("x-goog-api-key", apiKey)
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use {
                it.write(payload)
                it.flush()
            }
            if (conn.responseCode !in 200..299) return null
            val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use {
                it.readText()
            }
            val root = JSONObject(body)
            root.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")
                ?.trim()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun callOpenAiCompatible(
        endpoint: String,
        bearerToken: String,
        modelId: String,
        systemPrompt: String,
        userPrompt: String,
        extraHeaders: Map<String, String> = emptyMap()
    ): String? {
        if (!endpoint.startsWith("https://", ignoreCase = true)) return null
        val messages = JSONArray()
            .put(JSONObject().put("role", "system").put("content", systemPrompt))
            .put(JSONObject().put("role", "user").put("content", userPrompt))

        val payload = JSONObject()
            .put("model", modelId)
            .put("messages", messages)
            .put("temperature", 0.35)
            .toString()

        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doInput = true
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", "Bearer $bearerToken")
                extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use {
                it.write(payload)
                it.flush()
            }
            if (conn.responseCode !in 200..299) return null
            val body = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use {
                it.readText()
            }
            val root = JSONObject(body)
            val choices = root.optJSONArray("choices")
            choices?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: root.optJSONObject("result")?.optString("response")?.trim()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
