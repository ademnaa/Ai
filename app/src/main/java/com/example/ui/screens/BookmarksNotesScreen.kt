package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AudioClipEntry
import com.example.data.model.BookmarkEntry
import com.example.data.model.StudyLibraryData
import com.example.ui.components.toArabicDigits

/**
 * Categorized Bookmarks, Personal Notes & Saved Audio Clips screen with fast search and quick jump.
 */
@Composable
fun BookmarksNotesScreen(
    studyLibrary: StudyLibraryData,
    currentPage: Int,
    currentSurahNumber: Int,
    currentSurahName: String,
    onJumpToPage: (Int) -> Unit,
    onPlayAudioClip: (AudioClipEntry) -> Unit,
    onAddFolder: (String) -> Unit,
    onAddNoteBookmark: (folderId: String, page: Int, surahNumber: Int, surahName: String, note: String) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onDeleteClip: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFolderId by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showNewNoteDialog by remember { mutableStateOf(false) }

    val queryTrimmed = searchQuery.trim()
    val filteredBookmarks = remember(studyLibrary.bookmarks, selectedFolderId, queryTrimmed) {
        studyLibrary.bookmarks.filter { b ->
            val folderOk = selectedFolderId == null || b.folderId == selectedFolderId
            val searchOk = queryTrimmed.isEmpty() ||
                b.surahNameArabic.contains(queryTrimmed, ignoreCase = true) ||
                b.note.contains(queryTrimmed, ignoreCase = true) ||
                b.pageNumber.toString().contains(queryTrimmed)
            folderOk && searchOk
        }.sortedByDescending { it.createdAtMs }
    }

    val filteredClips = remember(studyLibrary.audioClips, selectedFolderId, queryTrimmed) {
        studyLibrary.audioClips.filter { c ->
            val folderOk = selectedFolderId == null || c.folderId == selectedFolderId
            val searchOk = queryTrimmed.isEmpty() ||
                c.titleArabic.contains(queryTrimmed, ignoreCase = true) ||
                c.surahNameArabic.contains(queryTrimmed, ignoreCase = true)
            folderOk && searchOk
        }.sortedByDescending { it.createdAtMs }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("bookmarks_notes_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("ابحث في العلامات أو الملاحظات أو المقاطع...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("study_library_search")
            )
        }

        // Folder filter chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedFolderId == null,
                        onClick = { selectedFolderId = null },
                        label = { Text("الكل") }
                    )
                }
                items(studyLibrary.folders, key = { it.id }) { folder ->
                    FilterChip(
                        selected = selectedFolderId == folder.id,
                        onClick = { selectedFolderId = folder.id },
                        leadingIcon = {
                            Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(folder.nameArabic) }
                    )
                }
            }
        }

        // Quick action buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { showNewNoteDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("add_note_bookmark_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ملاحظة للموضع الحالي")
                }
                Surface(
                    onClick = { showNewFolderDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("add_folder_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.CreateNewFolder,
                            contentDescription = "مجلد جديد",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text("مجلد", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Audio clips section
        if (filteredClips.isNotEmpty()) {
            item {
                Text(
                    text = "المقاطع الصوتية المحفوظة (${filteredClips.size.toArabicDigits()})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            items(filteredClips, key = { it.id }) { clip ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Headphones, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(clip.titleArabic, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            val meta = buildString {
                                append("السرعة ${clip.speed}×")
                                if (clip.pauseForReciteSec > 0) append(" • وقفة ${clip.pauseForReciteSec}ث")
                            }
                            Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onPlayAudioClip(clip) }) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "تشغيل المقطع", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { onDeleteClip(clip.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف المقطع", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Bookmarks & Notes section
        item {
            Text(
                text = "العلامات والملاحظات (${filteredBookmarks.size.toArabicDigits()})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (filteredBookmarks.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "لا توجد علامات أو ملاحظات في هذا المجلد بعد. أضف ملاحظة للموضع الحالي أو احفظ علامة من صفحة المصحف.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(filteredBookmarks, key = { it.id }) { entry ->
                BookmarkCardItem(
                    entry = entry,
                    onJump = { onJumpToPage(entry.pageNumber) },
                    onDelete = { onDeleteBookmark(entry.id) }
                )
            }
        }
    }

    if (showNewFolderDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("إنشاء مجلد جديد") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("مثال: آيات الدعاء، مراجعة الجمعة") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onAddFolder(name.trim())
                            showNewFolderDialog = false
                        }
                    }
                ) { Text("إنشاء") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("إلغاء") }
            }
        )
    }

    if (showNewNoteDialog) {
        var noteText by remember { mutableStateOf("") }
        var targetFolderId by remember {
            mutableStateOf(selectedFolderId ?: StudyLibraryData.DEFAULT_NOTES_FOLDER_ID)
        }
        AlertDialog(
            onDismissRequest = { showNewNoteDialog = false },
            title = { Text("إضافة ملاحظة (صفحة ${currentPage.toArabicDigits()})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "سورة $currentSurahName",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(studyLibrary.folders, key = { it.id }) { f ->
                            FilterChip(
                                selected = targetFolderId == f.id,
                                onClick = { targetFolderId = f.id },
                                label = { Text(f.nameArabic) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        placeholder = { Text("اكتب خاطرة أو ملاحظة للتثبيت...") },
                        minLines = 3
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddNoteBookmark(
                            targetFolderId,
                            currentPage,
                            currentSurahNumber,
                            currentSurahName,
                            noteText.trim()
                        )
                        showNewNoteDialog = false
                    }
                ) { Text("حفظ") }
            },
            dismissButton = {
                TextButton(onClick = { showNewNoteDialog = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun BookmarkCardItem(
    entry: BookmarkEntry,
    onJump: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        onClick = onJump,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (entry.note.isNotBlank()) Icons.Rounded.NoteAlt else Icons.Rounded.Bookmark,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${entry.surahNameArabic} • ص ${entry.pageNumber.toArabicDigits()}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                if (entry.note.isNotBlank()) {
                    Text(
                        text = entry.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف العلامة", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
