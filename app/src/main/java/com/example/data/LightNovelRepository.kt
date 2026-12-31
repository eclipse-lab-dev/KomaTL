package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Offline-first local repository for imported English Light Novels (.txt, .md, .epub, or pasted text).
 * Stores books and chapters strictly under app-private filesDir/novels/ with zip-bomb and size guards.
 */
class LightNovelRepository(private val context: Context) {

    private val novelsRoot: File = File(context.filesDir, "novels").apply { mkdirs() }
    private val indexFile: File = File(novelsRoot, "novels_index.json")

    companion object {
        private const val MAX_CHAPTERS_PER_BOOK = 500
        private const val MAX_SINGLE_CHAPTER_BYTES = 10L * 1024L * 1024L // 10 MB
        private const val MAX_TOTAL_EPUB_BYTES = 100L * 1024L * 1024L // 100 MB
        private const val MAX_TXT_BYTES = 20L * 1024L * 1024L // 20 MB
    }

    suspend fun loadBooks(): List<LightNovelBook> = withContext(Dispatchers.IO) {
        if (!indexFile.exists()) return@withContext emptyList()
        runCatching {
            val arr = JSONArray(indexFile.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val title = obj.optString("title")
                    if (id.isBlank() || title.isBlank()) continue
                    add(
                        LightNovelBook(
                            id = id,
                            title = title,
                            sourceFormat = obj.optString("sourceFormat", "TXT"),
                            chapterCount = obj.optInt("chapterCount", 0),
                            translatedCount = obj.optInt("translatedCount", 0),
                            addedAt = obj.optLong("addedAt", System.currentTimeMillis()),
                            lastReadChapterId = obj.optString("lastReadChapterId").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }.sortedByDescending { it.addedAt }
        }.getOrDefault(emptyList())
    }

    suspend fun loadChapters(bookId: String): List<NovelChapter> = withContext(Dispatchers.IO) {
        val dir = safeBookDir(bookId)
        if (!dir.exists()) return@withContext emptyList()
        dir.listFiles { f -> f.isFile && f.extension.equals("json", ignoreCase = true) }
            .orEmpty()
            .mapNotNull { file ->
                runCatching {
                    val obj = JSONObject(file.readText(Charsets.UTF_8))
                    NovelChapter(
                        id = obj.getString("id"),
                        bookId = obj.getString("bookId"),
                        index = obj.optInt("index", 0),
                        title = obj.optString("title", "Chapter"),
                        originalText = obj.optString("originalText", ""),
                        translatedText = obj.optString("translatedText", ""),
                        translationStyleId = obj.optString(
                            "translationStyleId",
                            NovelTranslationStyle.CONVERSATIONAL_BN.id
                        ),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                    )
                }.getOrNull()
            }
            .sortedBy { it.index }
    }

    suspend fun saveChapter(chapter: NovelChapter): Unit = withContext(Dispatchers.IO) {
        val dir = safeBookDir(chapter.bookId).apply { mkdirs() }
        val safeChapterId = sanitizeId(chapter.id)
        val target = File(dir, "$safeChapterId.json")
        val tmp = File(dir, "$safeChapterId.json.tmp")
        val json = JSONObject().apply {
            put("id", chapter.id)
            put("bookId", chapter.bookId)
            put("index", chapter.index)
            put("title", chapter.title)
            put("originalText", chapter.originalText)
            put("translatedText", chapter.translatedText)
            put("translationStyleId", chapter.translationStyleId)
            put("updatedAt", System.currentTimeMillis())
        }.toString()
        tmp.writeText(json, Charsets.UTF_8)
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
        recountBook(chapter.bookId)
    }

    suspend fun markLastReadChapter(bookId: String, chapterId: String): Unit = withContext(Dispatchers.IO) {
        val books = loadBooks().toMutableList()
        val idx = books.indexOfFirst { it.id == bookId }
        if (idx >= 0) {
            books[idx] = books[idx].copy(lastReadChapterId = chapterId)
            saveBooksIndex(books)
        }
    }

    suspend fun deleteBook(bookId: String): Unit = withContext(Dispatchers.IO) {
        val dir = safeBookDir(bookId)
        if (dir.exists()) dir.deleteRecursively()
        val remaining = loadBooks().filterNot { it.id == bookId }
        saveBooksIndex(remaining)
    }

    suspend fun createPastedChapter(title: String, englishText: String): Pair<LightNovelBook, NovelChapter> =
        withContext(Dispatchers.IO) {
            val cleanText = englishText.replace("\r\n", "\n").replace("\r", "\n").trim()
            require(cleanText.isNotEmpty()) { "Please paste some English text first." }
            val cleanTitle = title.trim().ifBlank { "Pasted Chapter" }
            val bookId = UUID.randomUUID().toString()
            val chapter = NovelChapter(
                bookId = bookId,
                index = 0,
                title = cleanTitle,
                originalText = cleanText
            )
            val book = LightNovelBook(
                id = bookId,
                title = cleanTitle,
                sourceFormat = "PASTE",
                chapterCount = 1,
                translatedCount = 0,
                lastReadChapterId = chapter.id
            )
            val books = loadBooks().toMutableList().apply { add(0, book) }
            saveBooksIndex(books)
            saveChapter(chapter)
            book to chapter
        }

    suspend fun importFromUri(uri: Uri): Result<LightNovelBook> = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = resolveDisplayName(uri).ifBlank { "Light Novel" }
            val ext = displayName.substringAfterLast('.', "").lowercase(Locale.US)
            val baseTitle = displayName.substringBeforeLast('.').ifBlank { displayName }

            val extractedChapters: List<Pair<String, String>> = when (ext) {
                "epub" -> readEpubChapters(uri)
                "txt", "md", "text" -> readPlainTextChapters(uri, baseTitle)
                else -> {
                    // Fallback: attempt plain UTF-8 text read
                    readPlainTextChapters(uri, baseTitle)
                }
            }

            if (extractedChapters.isEmpty()) {
                throw IllegalArgumentException("No readable English chapters found in \"$displayName\".")
            }

            val bookId = UUID.randomUUID().toString()
            val book = LightNovelBook(
                id = bookId,
                title = baseTitle,
                sourceFormat = when (ext) {
                    "epub" -> "EPUB"
                    "md" -> "MD"
                    else -> "TXT"
                },
                chapterCount = extractedChapters.size,
                translatedCount = 0
            )
            val books = loadBooks().toMutableList().apply { add(0, book) }
            saveBooksIndex(books)

            extractedChapters.forEachIndexed { idx, (chTitle, chBody) ->
                saveChapter(
                    NovelChapter(
                        bookId = bookId,
                        index = idx,
                        title = chTitle.ifBlank { "Chapter ${idx + 1}" },
                        originalText = chBody
                    )
                )
            }
            book
        }
    }

    private fun readPlainTextChapters(uri: Uri, fallbackTitle: String): List<Pair<String, String>> {
        val raw = context.contentResolver.openInputStream(uri)?.use { input ->
            readBoundedBytes(input, MAX_TXT_BYTES).toString(Charsets.UTF_8)
        } ?: throw IllegalStateException("Could not open selected file.")

        val normalized = raw.replace("\r\n", "\n").replace("\r", "\n").trim()
        if (normalized.isEmpty()) return emptyList()

        // Split cleanly into chapters if text has multiple clear "Chapter N" headings
        val chapterRegex = Regex("(?m)^(?:Chapter|CHAPTER|Prologue|Epilogue)\\b[^\\n]{0,80}$")
        val matches = chapterRegex.findAll(normalized).toList()
        if (matches.size >= 2) {
            val out = mutableListOf<Pair<String, String>>()
            for (i in matches.indices) {
                if (out.size >= MAX_CHAPTERS_PER_BOOK) break
                val start = matches[i].range.first
                val end = if (i + 1 < matches.size) matches[i + 1].range.first else normalized.length
                val title = matches[i].value.trim()
                val body = normalized.substring(start, end).trim()
                if (body.length >= 40) out.add(title to body)
            }
            if (out.isNotEmpty()) return out
        }

        return listOf(fallbackTitle to normalized)
    }

    private fun readEpubChapters(uri: Uri): List<Pair<String, String>> {
        val rawHtmlEntries = mutableListOf<Pair<String, String>>()
        var totalBytes = 0L

        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(BufferedInputStream(input)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val name = entry.name.replace('\\', '/')
                    val lower = name.lowercase(Locale.US)
                    val isHtml = !entry.isDirectory &&
                        (lower.endsWith(".xhtml") || lower.endsWith(".html") || lower.endsWith(".htm")) &&
                        !lower.contains("nav.") &&
                        !lower.contains("toc.")
                    if (isHtml && rawHtmlEntries.size < MAX_CHAPTERS_PER_BOOK) {
                        val bytes = readBoundedBytes(zis, MAX_SINGLE_CHAPTER_BYTES)
                        totalBytes += bytes.size
                        if (totalBytes > MAX_TOTAL_EPUB_BYTES) {
                            throw SecurityException("EPUB exceeds maximum safe extracted size (100 MB).")
                        }
                        val html = bytes.toString(Charsets.UTF_8)
                        val parsedTitle = extractHtmlTitle(html)
                            ?: name.substringAfterLast('/').substringBeforeLast('.')
                        val plain = htmlToPlainText(html)
                        if (plain.length >= 60) {
                            rawHtmlEntries.add(name to "$parsedTitle\n\n$plain")
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } ?: throw IllegalStateException("Could not open EPUB file.")

        return rawHtmlEntries
            .sortedWith(compareBy(NaturalSort) { it.first })
            .mapIndexed { idx, (_, combined) ->
                val split = combined.split("\n\n", limit = 2)
                val title = split.firstOrNull()?.trim().orEmpty().ifBlank { "Chapter ${idx + 1}" }
                val body = split.getOrNull(1)?.trim().orEmpty()
                title to body
            }
            .filter { it.second.isNotBlank() }
    }

    private fun readBoundedBytes(input: java.io.InputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw SecurityException("File exceeds safe size limit.")
            }
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    private fun extractHtmlTitle(html: String): String? {
        val h1 = Regex("(?is)<h[12][^>]*>(.*?)</h[12]>").find(html)?.groupValues?.get(1)
        val raw = h1 ?: Regex("(?is)<title[^>]*>(.*?)</title>").find(html)?.groupValues?.get(1)
        return raw?.let { decodeEntities(it.replace(Regex("<[^>]+>"), " ")).replace(Regex("\\s+"), " ").trim() }
            ?.takeIf { it.isNotBlank() && it.length <= 120 }
    }

    private fun htmlToPlainText(html: String): String {
        val noScripts = html
            .replace(Regex("(?is)<head[^>]*>.*?</head>"), "")
            .replace(Regex("(?is)<script[^>]*>.*?</script>"), "")
            .replace(Regex("(?is)<style[^>]*>.*?</style>"), "")
        val withBreaks = noScripts
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</(p|div|h[1-6]|li|blockquote|tr)>"), "\n\n")
        val stripped = withBreaks.replace(Regex("<[^>]+>"), "")
        return decodeEntities(stripped)
            .lines()
            .map { it.trim() }
            .joinToString("\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun decodeEntities(input: String): String {
        var out = input
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&hellip;", "…")
            .replace("&ldquo;", "“")
            .replace("&rdquo;", "”")
            .replace("&lsquo;", "‘")
            .replace("&rsquo;", "’")
        out = Regex("&#(\\d+);").replace(out) { m ->
            m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value
        }
        out = Regex("&#[xX]([0-9a-fA-F]+);").replace(out) { m ->
            m.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: m.value
        }
        return out
    }

    private suspend fun recountBook(bookId: String) {
        val chapters = loadChapters(bookId)
        val books = loadBooks().toMutableList()
        val idx = books.indexOfFirst { it.id == bookId }
        if (idx >= 0) {
            books[idx] = books[idx].copy(
                chapterCount = chapters.size,
                translatedCount = chapters.count { it.isTranslated }
            )
            saveBooksIndex(books)
        }
    }

    private fun saveBooksIndex(books: List<LightNovelBook>) {
        val arr = JSONArray()
        books.forEach { book ->
            arr.put(
                JSONObject().apply {
                    put("id", book.id)
                    put("title", book.title)
                    put("sourceFormat", book.sourceFormat)
                    put("chapterCount", book.chapterCount)
                    put("translatedCount", book.translatedCount)
                    put("addedAt", book.addedAt)
                    put("lastReadChapterId", book.lastReadChapterId.orEmpty())
                }
            )
        }
        val tmp = File(novelsRoot, "novels_index.json.tmp")
        tmp.writeText(arr.toString(), Charsets.UTF_8)
        if (indexFile.exists()) indexFile.delete()
        if (!tmp.renameTo(indexFile)) {
            tmp.copyTo(indexFile, overwrite = true)
            tmp.delete()
        }
    }

    private fun safeBookDir(bookId: String): File = File(novelsRoot, sanitizeId(bookId))

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { UUID.randomUUID().toString() }

    private fun resolveDisplayName(uri: Uri): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/').orEmpty()
    }
}
