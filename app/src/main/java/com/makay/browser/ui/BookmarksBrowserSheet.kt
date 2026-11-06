package com.makay.browser.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makay.browser.browser.BrowserSheet
import com.makay.browser.browser.BrowserViewModel
import com.makay.browser.browser.UrlUtils
import com.makay.browser.data.db.BookmarkEntity
import com.makay.browser.ui.theme.MakayPrimary
import com.makay.browser.ui.tv.tvFocusRing
import com.makay.browser.util.isLeanbackTv

private val ROOT_FOLDER_ALIASES = setOf(
    "", "genel", "bookmarks", "yer imleri", "favorites", "favoriler",
    "mobile bookmarks", "other bookmarks", "bookmarks bar", "yer imleri çubuğu"
)

private fun BookmarkEntity.normalizedFolder(): String {
    val f = folder.trim()
    return if (f.isEmpty() || f.lowercase() in ROOT_FOLDER_ALIASES) "" else f
}

private fun isRootFolder(name: String): Boolean =
    name.isBlank() || name.lowercase() in ROOT_FOLDER_ALIASES

/**
 * Samsung / Chrome tarzı yer imi gezgini:
 * - Kök: serbest yer imleri + klasör satırları (›)
 * - Klasör içi: yalnızca o klasörün sayfaları
 * - Uzun basma → çoklu seçim → toplu taşı / sil
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BookmarksBrowserSheet(vm: BrowserViewModel, bookmarks: List<BookmarkEntity>) {
    var currentFolder by remember { mutableStateOf<String?>(null) } // null = kök
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var moveTarget by remember { mutableStateOf("") }

    val folders = remember(bookmarks) {
        bookmarks.map { it.normalizedFolder() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
    }
    val rootLinks = remember(bookmarks) {
        bookmarks.filter { isRootFolder(it.folder) }
            .sortedByDescending { it.createdAt }
    }
    val folderLinks = remember(bookmarks, currentFolder) {
        val name = currentFolder ?: return@remember emptyList()
        bookmarks.filter { it.normalizedFolder() == name }
            .sortedByDescending { it.createdAt }
    }
    val visibleLinks = if (currentFolder == null) rootLinks else folderLinks
    val folderCounts = remember(bookmarks) {
        bookmarks.map { it.normalizedFolder() }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()
    }

    fun enterSelection(id: Long) {
        selectionMode = true
        selectedIds = setOf(id)
    }

    fun toggleSelect(id: Long) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
        if (selectedIds.isEmpty()) selectionMode = false
    }

    fun exitSelection() {
        selectionMode = false
        selectedIds = emptySet()
    }

    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        // —— Üst çubuk ——
        if (selectionMode) {
            SelectionToolbar(
                count = selectedIds.size,
                onClose = { exitSelection() },
                onSelectAll = {
                    selectedIds = visibleLinks.map { it.id }.toSet()
                },
                onMove = {
                    moveTarget = currentFolder ?: ""
                    showMoveDialog = true
                },
                onDelete = {
                    vm.deleteBookmarks(selectedIds.toList())
                    exitSelection()
                }
            )
        } else {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (currentFolder != null) {
                    IconButton(onClick = { currentFolder = null }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        if (currentFolder == null) "Yer imleri" else currentFolder.orEmpty(),
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        if (currentFolder == null) {
                            "${rootLinks.size} sayfa · ${folders.size} klasör"
                        } else {
                            "${folderLinks.size} sayfa · uzun basarak çoklu seç"
                        },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { vm.openSheet(BrowserSheet.BookmarkTransfer) }) {
                    Text("Aktar")
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(
                    onClick = { vm.saveBookmarkToFolder(currentFolder ?: "Genel") }
                ) { Text("Bu sayfayı kaydet") }
                TextButton(
                    onClick = {
                        newFolderName = ""
                        showNewFolderDialog = true
                    }
                ) {
                    Icon(Icons.Default.CreateNewFolder, null, Modifier.size(18.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Yeni klasör")
                }
            }
        }

        if (bookmarks.isEmpty()) {
            Text(
                "Henüz yer imi yok",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
            return
        }

        LazyColumn(Modifier.heightIn(max = 480.dp)) {
            // Sayfalar
            items(visibleLinks, key = { "b-${it.id}" }) { bookmark ->
                BookmarkLinkRow(
                    bookmark = bookmark,
                    selected = bookmark.id in selectedIds,
                    selectionMode = selectionMode,
                    onOpen = { vm.openBookmark(bookmark) },
                    onLongPress = { enterSelection(bookmark.id) },
                    onToggle = { toggleSelect(bookmark.id) }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            }

            // Kökte klasörler (Samsung: klasörler altta, › ile)
            if (currentFolder == null && folders.isNotEmpty()) {
                if (visibleLinks.isNotEmpty()) {
                    item(key = "sep-folders") {
                        Text(
                            "Klasörler",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = MakayPrimary,
                            modifier = Modifier.padding(top = 14.dp, bottom = 6.dp, start = 4.dp)
                        )
                    }
                }
                items(folders, key = { "f-$it" }) { name ->
                    FolderRow(
                        name = name,
                        count = folderCounts[name] ?: 0,
                        selectionMode = selectionMode,
                        onOpen = {
                            if (!selectionMode) currentFolder = name
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                }
            }
        }
    }

    if (showMoveDialog) {
        MoveBookmarksDialog(
            folders = folders,
            current = moveTarget,
            onCurrentChange = { moveTarget = it },
            onConfirm = { target ->
                vm.moveBookmarks(selectedIds.toList(), target)
                showMoveDialog = false
                exitSelection()
                // Taşınan klasöre gitmek isteğe bağlı
            },
            onDismiss = { showMoveDialog = false },
            onCreateFolder = {
                newFolderName = ""
                showMoveDialog = false
                showNewFolderDialog = true
            }
        )
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text(if (selectionMode) "Yeni klasöre taşı" else "Yeni klasör") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Klasör adı") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Örn. Market") }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val name = newFolderName.trim().ifBlank { return@TextButton }
                        if (selectionMode && selectedIds.isNotEmpty()) {
                            vm.moveBookmarks(selectedIds.toList(), name)
                            exitSelection()
                        } else {
                            // Boş klasör = ilk yer imi kaydı ile oluşur; kullanıcıya bilgi
                            vm.saveBookmarkToFolder(name)
                            currentFolder = name
                        }
                        showNewFolderDialog = false
                    }
                ) { Text(if (selectionMode) "Oluştur ve taşı" else "Oluştur") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("İptal") }
            }
        )
    }
}

@Composable
private fun SelectionToolbar(
    count: Int,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MakayPrimary.copy(alpha = 0.12f))
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onClose) {
            Icon(Icons.Default.Close, contentDescription = "Seçimi kapat")
        }
        Text(
            "$count seçili",
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onSelectAll) {
            Icon(Icons.Default.SelectAll, contentDescription = "Tümünü seç")
        }
        IconButton(onClick = onMove, enabled = count > 0) {
            Icon(Icons.Default.DriveFileMove, contentDescription = "Taşı", tint = MakayPrimary)
        }
        IconButton(onClick = onDelete, enabled = count > 0) {
            Icon(
                Icons.Default.Delete,
                contentDescription = "Sil",
                tint = MaterialTheme.colorScheme.error
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookmarkLinkRow(
    bookmark: BookmarkEntity,
    selected: Boolean,
    selectionMode: Boolean,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    onToggle: () -> Unit
) {
    val isTv = LocalContext.current.isLeanbackTv()
    Row(
        Modifier
            .fillMaxWidth()
            .tvFocusRing(isTv, RoundedCornerShape(10.dp))
            .combinedClickable(
                onClick = { if (selectionMode) onToggle() else onOpen() },
                onLongClick = onLongPress
            )
            .background(
                if (selected) MakayPrimary.copy(alpha = 0.10f)
                else MaterialTheme.colorScheme.surface
            )
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectionMode) {
            Checkbox(checked = selected, onCheckedChange = { onToggle() })
        } else {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MakayPrimary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    UrlUtils.faviconLetter(bookmark.title, bookmark.url),
                    fontWeight = FontWeight.Bold,
                    color = MakayPrimary,
                    fontSize = 14.sp
                )
            }
        }
        Spacer(Modifier.size(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                bookmark.title.ifBlank { UrlUtils.displayHost(bookmark.url) },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp
            )
            Text(
                UrlUtils.displayHost(bookmark.url).ifBlank { bookmark.url },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!selectionMode) {
            Icon(
                Icons.Default.Language,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun FolderRow(
    name: String,
    count: Int,
    selectionMode: Boolean,
    onOpen: () -> Unit
) {
    val isTv = LocalContext.current.isLeanbackTv()
    Row(
        Modifier
            .fillMaxWidth()
            .tvFocusRing(isTv, RoundedCornerShape(10.dp))
            .clickable(enabled = !selectionMode, onClick = onOpen)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Folder, null, tint = MakayPrimary)
        }
        Spacer(Modifier.size(10.dp))
        Column(Modifier.weight(1f)) {
            Text(name, fontWeight = FontWeight.Medium, fontSize = 15.sp, maxLines = 1)
            Text(
                "$count yer imi",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Aç",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MoveBookmarksDialog(
    folders: List<String>,
    current: String,
    onCurrentChange: (String) -> Unit,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    onCreateFolder: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Klasöre taşı") },
        text = {
            Column {
                OutlinedTextField(
                    value = current,
                    onValueChange = onCurrentChange,
                    label = { Text("Klasör adı") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Genel veya yeni ad") }
                )
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { onCurrentChange("Genel") }) { Text("Kök / Genel") }
                folders.forEach { name ->
                    TextButton(onClick = { onCurrentChange(name) }) { Text(name) }
                }
                TextButton(onClick = onCreateFolder) {
                    Icon(Icons.Default.CreateNewFolder, null, Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Yeni klasör…")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(current.trim().ifBlank { "Genel" }) }) {
                Text("Taşı")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}
