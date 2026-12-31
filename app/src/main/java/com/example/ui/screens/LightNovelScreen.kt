package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppSettings
import com.example.data.LightNovelBook
import com.example.data.LightNovelRepository
import com.example.data.NovelChapter
import com.example.data.NovelTranslationProgress
import com.example.data.NovelTranslationStyle
import com.example.translation.LightNovelTranslator
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassSurfaceHighest
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private enum class NovelHubTab { LIBRARY, PASTE }
private enum class NovelReaderMode(val label: String) { BANGLA("বাংলা"), SPLIT("EN + BN"), ENGLISH("English") }
private enum class NovelReaderTheme(val label: String, val bg: Color, val fg: Color, val muted: Color) {
    MIDNIGHT("Midnight", Color(0xFF070B14), Color(0xFFEBF2FF), Color(0xFF8EA1C2)),
    SEPIA("Sepia", Color(0xFFF6EFE2), Color(0xFF2C2218), Color(0xFF6E5C4A)),
    AMOLED("AMOLED", Color(0xFF000000), Color(0xFFE6E6E6), Color(0xFF8C8C8C)),
}

@Composable
fun LightNovelScreen(
    settings: AppSettings,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember(context) { LightNovelRepository(context.applicationContext) }
    val translator = remember { LightNovelTranslator() }

    var books by remember { mutableStateOf<List<LightNovelBook>>(emptyList()) }
    var selectedBook by remember { mutableStateOf<LightNovelBook?>(null) }
    var bookChapters by remember { mutableStateOf<List<NovelChapter>>(emptyList()) }
    var activeChapter by remember { mutableStateOf<NovelChapter?>(null) }

    var activeTab by rememberSaveable { mutableStateOf(NovelHubTab.LIBRARY) }
    var selectedStyle by rememberSaveable { mutableStateOf(NovelTranslationStyle.CONVERSATIONAL_BN) }
    var pasteTitle by rememberSaveable { mutableStateOf("") }
    var pasteBody by rememberSaveable { mutableStateOf("") }

    var isImporting by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<NovelTranslationProgress?>(null) }
    var activeJob by remember { mutableStateOf<Job?>(null) }

    suspend fun refreshBooks() {
        books = repo.loadBooks()
        selectedBook?.let { current ->
            val updated = books.firstOrNull { it.id == current.id }
            selectedBook = updated
            if (updated != null) {
                bookChapters = repo.loadChapters(updated.id)
            }
        }
    }

    LaunchedEffect(Unit) {
        refreshBooks()
    }

    fun startTranslateChapter(chapter: NovelChapter, style: NovelTranslationStyle) {
        if (activeJob?.isActive == true) {
            onShowMessage("A novel translation is already running.")
            return
        }
        activeJob = scope.launch {
            progress = NovelTranslationProgress(
                chapterId = chapter.id,
                chapterTitle = chapter.title,
                completedChunks = 0,
                totalChunks = 1,
                status = "Preparing ${style.label}…"
            )
            when (val res = translator.translateChapter(
                englishText = chapter.originalText,
                style = style,
                settings = settings,
                onProgress = { done, total, status ->
                    progress = NovelTranslationProgress(
                        chapterId = chapter.id,
                        chapterTitle = chapter.title,
                        completedChunks = done,
                        totalChunks = total,
                        status = status
                    )
                }
            )) {
                is LightNovelTranslator.TranslateOutcome.Success -> {
                    val updated = chapter.copy(
                        translatedText = res.translatedText,
                        translationStyleId = style.id,
                        updatedAt = System.currentTimeMillis()
                    )
                    repo.saveChapter(updated)
                    if (activeChapter?.id == chapter.id) {
                        activeChapter = updated
                    }
                    refreshBooks()
                    onShowMessage("Translated \"${chapter.title}\" via ${res.providerLabel}!")
                }
                is LightNovelTranslator.TranslateOutcome.Error -> {
                    onShowMessage(res.message)
                }
            }
            progress = null
            activeJob = null
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isImporting = true
            repo.importFromUri(uri).fold(
                onSuccess = { book ->
                    refreshBooks()
                    selectedBook = book
                    bookChapters = repo.loadChapters(book.id)
                    onShowMessage("Imported \"${book.title}\" (${book.chapterCount} chapters)")
                },
                onFailure = { err ->
                    onShowMessage(err.localizedMessage ?: "Failed to import Light Novel file.")
                }
            )
            isImporting = false
        }
    }

    // ── Built-in Light Novel Reader Overlay ────────────────────────────────────
    val reading = activeChapter
    if (reading != null) {
        BackHandler { activeChapter = null }
        NovelReaderPane(
            chapter = reading,
            selectedStyle = selectedStyle,
            onSelectStyle = { selectedStyle = it },
            progress = progress?.takeIf { it.chapterId == reading.id },
            onTranslate = { startTranslateChapter(reading, selectedStyle) },
            onBack = { activeChapter = null },
            onShowMessage = onShowMessage
        )
        return
    }

    // ── Selected Book Chapters View ────────────────────────────────────────────
    val currentBook = selectedBook
    if (currentBook != null) {
        BackHandler { selectedBook = null }
        BookChaptersPane(
            book = currentBook,
            chapters = bookChapters,
            selectedStyle = selectedStyle,
            onSelectStyle = { selectedStyle = it },
            progress = progress,
            onBack = { selectedBook = null },
            onOpenChapter = { ch ->
                scope.launch { repo.markLastReadChapter(currentBook.id, ch.id) }
                activeChapter = ch
            },
            onTranslateChapter = { ch -> startTranslateChapter(ch, selectedStyle) },
            onDeleteBook = {
                scope.launch {
                    repo.deleteBook(currentBook.id)
                    selectedBook = null
                    bookChapters = emptyList()
                    refreshBooks()
                    onShowMessage("Deleted \"${currentBook.title}\"")
                }
            }
        )
        return
    }

    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("light_novel_screen")
    ) {
        // Sleek Rem Glow Top Wordmark Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Light Novels",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = colorScheme.onBackground
                )
                Text(
                    text = "English → Conversational বাংলা",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.primary
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colorScheme.primary.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        filePicker.launch(
                            arrayOf(
                                "application/epub+zip",
                                "text/plain",
                                "text/markdown",
                                "application/octet-stream",
                                "*/*"
                            )
                        )
                    }
                    .testTag("novel_import_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isImporting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.UploadFile,
                            contentDescription = "Import EPUB or TXT",
                            tint = colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "Import",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface
                    )
                }
            }
        }

        // Anime Chicken-style 2-row header: Row 1 Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            NovelTabHeader(
                label = "Novels",
                count = books.size,
                selected = activeTab == NovelHubTab.LIBRARY,
                onClick = { activeTab = NovelHubTab.LIBRARY }
            )
            NovelTabHeader(
                label = "Paste Text",
                count = null,
                selected = activeTab == NovelHubTab.PASTE,
                onClick = { activeTab = NovelHubTab.PASTE }
            )
        }
        HorizontalDivider(color = colorScheme.outlineVariant, thickness = 0.8.dp)

        // Row 2: Translation Style Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Style:",
                style = MaterialTheme.typography.labelMedium,
                color = colorScheme.onSurfaceVariant
            )
            NovelTranslationStyle.entries.forEach { style ->
                val selected = selectedStyle == style
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) colorScheme.primary.copy(alpha = 0.22f) else colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (selected) colorScheme.primary.copy(alpha = 0.7f) else colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { selectedStyle = style }
                        .testTag("novel_style_${style.id}")
                ) {
                    Text(
                        text = style.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) colorScheme.primary else colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Live Translation Progress Banner
        progress?.let { p ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = colorScheme.primary
                        )
                        Text(
                            text = p.status,
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    LinearProgressIndicator(
                        progress = { p.fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50)),
                        color = colorScheme.primary,
                        trackColor = colorScheme.surface,
                        strokeCap = StrokeCap.Round
                    )
                }
            }
        }

        when (activeTab) {
            NovelHubTab.LIBRARY -> {
                if (books.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = colorScheme.surface,
                            border = BorderStroke(1.dp, colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(colorScheme.primary.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Book,
                                        contentDescription = null,
                                        tint = colorScheme.primary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Text(
                                    text = "No Light Novels Yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onSurface
                                )
                                Text(
                                    text = "Import .epub, .txt, or .md novels — or paste an English chapter to translate into smooth conversational বাংলা + English!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = {
                                            filePicker.launch(
                                                arrayOf("application/epub+zip", "text/plain", "text/markdown", "*/*")
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colorScheme.primary,
                                            contentColor = colorScheme.onPrimary
                                        )
                                    ) {
                                        Icon(Icons.Default.UploadFile, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Import File")
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = colorScheme.surfaceVariant,
                                        border = BorderStroke(1.dp, colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable { activeTab = NovelHubTab.PASTE }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Default.ContentPaste, null, tint = colorScheme.primary, modifier = Modifier.size(16.dp))
                                            Text("Paste", style = MaterialTheme.typography.labelLarge, color = colorScheme.onSurface)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(books, key = { it.id }) { book ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        scope.launch {
                                            selectedBook = book
                                            bookChapters = repo.loadChapters(book.id)
                                        }
                                    },
                                shape = RoundedCornerShape(16.dp),
                                color = colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (book.translatedCount > 0) EmeraldSuccess.copy(alpha = 0.28f)
                                    else colorScheme.outlineVariant
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(44.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(
                                                if (book.translatedCount == book.chapterCount && book.chapterCount > 0) EmeraldSuccess
                                                else colorScheme.primary
                                            )
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = book.sourceFormat.take(4),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = colorScheme.primary
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = book.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${book.translatedCount} / ${book.chapterCount} translated",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                repo.deleteBook(book.id)
                                                refreshBooks()
                                                onShowMessage("Deleted \"${book.title}\"")
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete novel",
                                            tint = colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            NovelHubTab.PASTE -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = selectedStyle.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = pasteTitle,
                        onValueChange = { pasteTitle = it },
                        label = { Text("Chapter Title") },
                        placeholder = { Text("e.g., Volume 1 Chapter 1") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colorScheme.surface,
                            unfocusedContainerColor = colorScheme.surface,
                            focusedBorderColor = colorScheme.primary,
                            unfocusedBorderColor = colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pasteBody,
                        onValueChange = { pasteBody = it },
                        label = { Text("Paste English Light Novel Text") },
                        placeholder = { Text("Paste one chapter or scene here…") },
                        minLines = 8,
                        maxLines = 18,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colorScheme.surface,
                            unfocusedContainerColor = colorScheme.surface,
                            focusedBorderColor = colorScheme.primary,
                            unfocusedBorderColor = colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (pasteBody.isBlank()) {
                                onShowMessage("Paste some English text first.")
                                return@Button
                            }
                            scope.launch {
                                val (book, ch) = repo.createPastedChapter(pasteTitle, pasteBody)
                                pasteTitle = ""
                                pasteBody = ""
                                refreshBooks()
                                selectedBook = book
                                bookChapters = listOf(ch)
                                activeChapter = ch
                                startTranslateChapter(ch, selectedStyle)
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("novel_paste_translate_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Translate to ${selectedStyle.label}",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NovelTabHeader(
    label: String,
    count: Int?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
            .clickable(onClick = onClick)
            .padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) colorScheme.primary else colorScheme.onSurfaceVariant
            )
            if (count != null) {
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) colorScheme.primary.copy(alpha = 0.8f) else colorScheme.onSurfaceVariant
                )
            }
        }
        Box(
            modifier = Modifier
                .width(if (selected) 36.dp else 0.dp)
                .height(2.5.dp)
                .clip(RoundedCornerShape(50))
                .background(if (selected) colorScheme.primary else Color.Transparent)
        )
    }
}

@Composable
private fun BookChaptersPane(
    book: LightNovelBook,
    chapters: List<NovelChapter>,
    selectedStyle: NovelTranslationStyle,
    onSelectStyle: (NovelTranslationStyle) -> Unit,
    progress: NovelTranslationProgress?,
    onBack: () -> Unit,
    onOpenChapter: (NovelChapter) -> Unit,
    onTranslateChapter: (NovelChapter) -> Unit,
    onDeleteBook: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${book.translatedCount} / ${book.chapterCount} translated • ${book.sourceFormat}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.primary
                )
            }
            IconButton(onClick = onDeleteBook) {
                Icon(Icons.Default.Delete, "Delete book", tint = colorScheme.onSurfaceVariant)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NovelTranslationStyle.entries.forEach { style ->
                val active = style == selectedStyle
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) colorScheme.primary.copy(alpha = 0.22f) else colorScheme.surface,
                    border = BorderStroke(1.dp, if (active) colorScheme.primary else colorScheme.outlineVariant),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectStyle(style) }
                ) {
                    Text(
                        text = style.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) colorScheme.primary else colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(chapters, key = { it.id }) { ch ->
                val isRunningThis = progress?.chapterId == ch.id
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenChapter(ch) },
                    shape = RoundedCornerShape(14.dp),
                    color = colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (ch.isTranslated) EmeraldSuccess.copy(alpha = 0.30f) else colorScheme.outlineVariant
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (ch.isTranslated) EmeraldSuccess else colorScheme.primary.copy(alpha = 0.6f))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ch.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${ch.originalWordCount} words" + if (ch.isTranslated) " • Ready in ${NovelTranslationStyle.fromStored(ch.translationStyleId).shortLabel}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ch.isTranslated) EmeraldSuccess else colorScheme.onSurfaceVariant
                                )
                            }
                            if (isRunningThis) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = colorScheme.primary
                                )
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (ch.isTranslated) EmeraldSuccess.copy(alpha = 0.14f) else colorScheme.primary.copy(alpha = 0.16f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (ch.isTranslated) EmeraldSuccess.copy(alpha = 0.45f) else colorScheme.primary.copy(alpha = 0.45f)
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onTranslateChapter(ch) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (ch.isTranslated) Icons.Default.CheckCircle else Icons.Default.Translate,
                                            contentDescription = "Translate",
                                            tint = if (ch.isTranslated) EmeraldSuccess else colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = if (ch.isTranslated) "Re-TL" else "Translate",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                        if (isRunningThis && progress != null) {
                            LinearProgressIndicator(
                                progress = { progress.fraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = colorScheme.primary,
                                trackColor = GlassSurfaceHighest,
                                strokeCap = StrokeCap.Round
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NovelReaderPane(
    chapter: NovelChapter,
    selectedStyle: NovelTranslationStyle,
    onSelectStyle: (NovelTranslationStyle) -> Unit,
    progress: NovelTranslationProgress?,
    onTranslate: () -> Unit,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var mode by rememberSaveable {
        mutableStateOf(if (chapter.isTranslated) NovelReaderMode.BANGLA else NovelReaderMode.ENGLISH)
    }
    var theme by rememberSaveable { mutableStateOf(NovelReaderTheme.MIDNIGHT) }
    var fontSizeSp by rememberSaveable { mutableFloatStateOf(17f) }

    LaunchedEffect(chapter.translatedText) {
        if (chapter.isTranslated && mode == NovelReaderMode.ENGLISH && progress == null) {
            mode = NovelReaderMode.BANGLA
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    val displayText = when (mode) {
        NovelReaderMode.BANGLA -> chapter.translatedText.ifBlank { chapter.originalText }
        NovelReaderMode.ENGLISH -> chapter.originalText
        NovelReaderMode.SPLIT -> ""
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.bg)
    ) {
        // Top reader toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colorScheme.surface.copy(alpha = 0.94f))
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = chapter.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (chapter.isTranslated) NovelTranslationStyle.fromStored(chapter.translationStyleId).label else "Original English",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.primary
                )
            }
            IconButton(onClick = { fontSizeSp = (fontSizeSp - 1.5f).coerceAtLeast(13f) }) {
                Icon(Icons.Default.TextDecrease, "Smaller text", tint = colorScheme.onSurface)
            }
            IconButton(onClick = { fontSizeSp = (fontSizeSp + 1.5f).coerceAtMost(26f) }) {
                Icon(Icons.Default.TextIncrease, "Larger text", tint = colorScheme.onSurface)
            }
            IconButton(onClick = {
                val textToCopy = chapter.translatedText.ifBlank { chapter.originalText }
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText(chapter.title, textToCopy))
                Toast.makeText(context, "Copied chapter text", Toast.LENGTH_SHORT).show()
            }) {
                Icon(Icons.Default.ContentCopy, "Copy", tint = colorScheme.onSurface)
            }
            IconButton(onClick = {
                val textToShare = chapter.translatedText.ifBlank { chapter.originalText }
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, chapter.title)
                    putExtra(Intent.EXTRA_TEXT, textToShare)
                }
                runCatching {
                    context.startActivity(Intent.createChooser(share, "Share chapter"))
                }.onFailure {
                    onShowMessage("No app available to share text.")
                }
            }) {
                Icon(Icons.Default.Share, "Share", tint = colorScheme.onSurface)
            }
        }

        // Mode & Theme control strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .background(colorScheme.surface.copy(alpha = 0.72f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NovelReaderMode.entries.forEach { m ->
                val active = mode == m
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (active) colorScheme.primary.copy(alpha = 0.24f) else Color.Transparent,
                    border = BorderStroke(1.dp, if (active) colorScheme.primary else colorScheme.outlineVariant),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { mode = m }
                ) {
                    Text(
                        text = m.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) colorScheme.primary else colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
            Box(Modifier.width(1.dp).height(18.dp).background(colorScheme.outlineVariant))
            NovelReaderTheme.entries.forEach { t ->
                val active = theme == t
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = t.bg,
                    border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) colorScheme.primary else colorScheme.outlineVariant),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { theme = t }
                ) {
                    Text(
                        text = t.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = t.fg,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }
            Box(Modifier.width(1.dp).height(18.dp).background(colorScheme.outlineVariant))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = colorScheme.primary.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.55f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onTranslate)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.Translate, null, tint = colorScheme.primary, modifier = Modifier.size(13.dp))
                    Text(
                        text = if (chapter.isTranslated) "Re-TL (${selectedStyle.shortLabel})" else "Translate (${selectedStyle.shortLabel})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.primary
                    )
                }
            }
        }

        if (progress != null) {
            LinearProgressIndicator(
                progress = { progress.fraction },
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = colorScheme.primary,
                trackColor = colorScheme.surface
            )
            Text(
                text = progress.status,
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        if (!chapter.isTranslated && progress == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NovelTranslationStyle.entries.forEach { st ->
                    val active = selectedStyle == st
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (active) colorScheme.primary.copy(alpha = 0.22f) else colorScheme.surface,
                        border = BorderStroke(1.dp, if (active) colorScheme.primary else colorScheme.outlineVariant),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectStyle(st) }
                    ) {
                        Text(
                            text = st.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) colorScheme.primary else colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // Scrollable Chapter Text
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (mode == NovelReaderMode.SPLIT && chapter.isTranslated) {
                val enParas = remember(chapter.originalText) {
                    chapter.originalText.split(Regex("\\n\\s*\\n")).map { it.trim() }.filter { it.isNotEmpty() }
                }
                val bnParas = remember(chapter.translatedText) {
                    chapter.translatedText.split(Regex("\\n\\s*\\n")).map { it.trim() }.filter { it.isNotEmpty() }
                }
                val maxLen = maxOf(enParas.size, bnParas.size)
                for (i in 0 until maxLen) {
                    enParas.getOrNull(i)?.let { en ->
                        Text(
                            text = en,
                            fontSize = (fontSizeSp - 2.5f).coerceAtLeast(12f).sp,
                            lineHeight = (fontSizeSp * 1.38f).sp,
                            color = theme.muted
                        )
                    }
                    bnParas.getOrNull(i)?.let { bn ->
                        Text(
                            text = bn,
                            fontSize = fontSizeSp.sp,
                            lineHeight = (fontSizeSp * 1.65f).sp,
                            color = theme.fg
                        )
                    }
                    HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.35f))
                }
            } else {
                Text(
                    text = displayText,
                    fontSize = fontSizeSp.sp,
                    lineHeight = (fontSizeSp * 1.68f).sp,
                    color = theme.fg
                )
            }
            Spacer(modifier = Modifier.height(64.dp))
        }
    }
}
