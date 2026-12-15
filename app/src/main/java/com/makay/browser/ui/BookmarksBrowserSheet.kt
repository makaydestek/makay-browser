package com.makay.browser.ui

import android.content.Intent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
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
 * - Uzun basıp sürükle → sırala
 * - «Seç» / seçim modu → toplu taşı / sil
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
    var orderedIds by remember { mutableStateOf<List<Long>>(emptyList()) }
    var bookmarkQuery by remember { mutableStateOf("") }
    var editingBookmark by remember { mutableStateOf<BookmarkEntity?>(null) }
    var renamingFolder by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deletingFolder by remember { mutableStateOf<String?>(null) }
    var searchOpen by remember { mutableStateOf(false) }
    var topMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val folders = remember(bookmarks) {
        bookmarks.map { it.normalizedFolder() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
    }
    val rootLinks = remember(bookmarks) {
        bookmarks.filter { isRootFolder(it.folder) }
            .sortedWith(compareBy<BookmarkEntity> { it.position }.thenByDescending { it.createdAt })
    }
    val folderLinks = remember(bookmarks, currentFolder) {
        val name = currentFolder ?: return@remember emptyList()
        bookmarks.filter { it.normalizedFolder() == name }
            .sortedWith(compareBy<BookmarkEntity> { it.position }.thenByDescending { it.createdAt })
    }
    val visibleLinksBase = if (currentFolder == null) rootLinks else folderLinks
    // Sürükleme sırasında anlık sıra; DB akışı gelince senkronla
    val visibleLinks = remember(visibleLinksBase, orderedIds) {
        if (orderedIds.isEmpty()) visibleLinksBase
        else {
            val byId = visibleLinksBase.associateBy { it.id }
            val fromOrder = orderedIds.mapNotNull { byId[it] }
            val rest = visibleLinksBase.filter { it.id !in orderedIds.toSet() }
            fromOrder + rest
        }
    }
    val searchedLinks = remember(visibleLinks, bookmarkQuery) {
        val query = bookmarkQuery.trim()
        if (query.isBlank()) visibleLinks else visibleLinks.filter {
            it.title.contains(query, ignoreCase = true) || it.url.contains(query, ignoreCase = true)
        }
    }
    val visibleFolders = remember(folders, bookmarkQuery) {
        val query = bookmarkQuery.trim()
        if (query.isBlank()) folders else folders.filter { it.contains(query, ignoreCase = true) }
    }
    val linksState = rememberUpdatedState(visibleLinks)

    // Klasör veya liste değişince yerel sırayı sıfırla
    androidx.compose.runtime.LaunchedEffect(currentFolder, visibleLinksBase.map { it.id }) {
        orderedIds = visibleLinksBase.map { it.id }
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

    androidx.activity.compose.BackHandler(selectionMode || searchOpen || currentFolder != null) {
        when {
            selectionMode -> exitSelection()
            searchOpen -> { searchOpen = false; bookmarkQuery = "" }
            else -> currentFolder = null
        }
    }

    fun commitOrder(next: List<Long>) {
        orderedIds = next
        vm.reorderBookmarks(next)
    }

    fun moveBookmark(from: Int, to: Int) {
        if (from == to || from < 0 || to < 0) return
        val list = linksState.value.map { it.id }.toMutableList()
        if (from > list.lastIndex || to > list.lastIndex) return
        val item = list.removeAt(from)
        list.add(to, item)
        commitOrder(list)
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        // —— Üst çubuk (Samsung: geri · başlık · ara · ⋮) ——
        if (selectionMode) {
            SelectionToolbar(
                count = selectedIds.size,
                onClose = { exitSelection() },
                onSelectAll = {
                    selectedIds = searchedLinks.map { it.id }.toSet()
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
                Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    if (currentFolder != null) currentFolder = null else vm.closeSheet()
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                }
                Text(
                    if (currentFolder == null) "Yer imleri" else currentFolder.orEmpty(),
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = {
                    searchOpen = !searchOpen
                    if (!searchOpen) bookmarkQuery = ""
                }) {
                    Icon(Icons.Default.Search, contentDescription = "Yer imlerinde ara")
                }
                Box {
                    IconButton(onClick = { topMenu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Diğer seçenekler")
                    }
                    DropdownMenu(expanded = topMenu, onDismissRequest = { topMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Seç") },
                            onClick = {
                                topMenu = false
                                if (visibleLinks.isNotEmpty()) {
                                    selectionMode = true
                                    selectedIds = emptySet()
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Aktar") },
                            onClick = { topMenu = false; vm.openSheet(BrowserSheet.BookmarkTransfer) }
                        )
                        DropdownMenuItem(
                            text = { Text("Bu sayfayı kaydet") },
                            onClick = { topMenu = false; vm.saveBookmarkToFolder(currentFolder ?: "Genel") }
                        )
                    }
                }
            }
            if (searchOpen) {
                OutlinedTextField(
                    value = bookmarkQuery,
                    onValueChange = { bookmarkQuery = it },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    singleLine = true,
                    placeholder = { Text("Yer imlerinde ara") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (bookmarkQuery.isNotEmpty()) {
                            IconButton(onClick = { bookmarkQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Aramayı temizle")
                            }
                        }
                    }
                )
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

        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
            // Kökte önce "Yeni klasör", sonra klasörler, sonra sayfalar (Samsung düzeni)
            if (currentFolder == null && !selectionMode && bookmarkQuery.isBlank()) {
                item(key = "new-folder") {
                    NewFolderRow(onClick = {
                        newFolderName = ""
                        showNewFolderDialog = true
                    })
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                }
            }
            if (currentFolder == null && visibleFolders.isNotEmpty()) {
                items(visibleFolders, key = { "f-$it" }) { name ->
                    FolderRow(
                        name = name,
                        selectionMode = selectionMode,
                        onOpen = {
                            if (!selectionMode) currentFolder = name
                        },
                        onRename = {
                            renameText = name
                            renamingFolder = name
                        },
                        onDelete = { deletingFolder = name }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                }
            }
            if (searchedLinks.isEmpty() && (currentFolder != null || bookmarkQuery.isNotBlank())) {
                item(key = "bookmark-search-empty") {
                    Text(
                        if (bookmarkQuery.isNotBlank()) "Aramayla eşleşen yer imi bulunamadı" else "Bu klasörde yer imi yok",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            // Sayfalar
            items(searchedLinks, key = { "b-${it.id}" }) { bookmark ->
                val accum = remember(bookmark.id) { floatArrayOf(0f) }
                BookmarkLinkRow(
                    bookmark = bookmark,
                    selected = bookmark.id in selectedIds,
                    selectionMode = selectionMode,
                    onOpen = { vm.openBookmark(bookmark) },
                    onOpenInNewTab = { vm.newTab(bookmark.url) },
                    onEdit = { editingBookmark = bookmark },
                    onShare = { vm.shareUrl(bookmark.url)?.let { context.startActivity(Intent.createChooser(it, null)) } },
                    onCopy = { vm.copyText(bookmark.url) },
                    onDelete = { vm.deleteBookmark(bookmark) },
                    onLongPress = {
                        if (selectionMode) toggleSelect(bookmark.id)
                        else enterSelection(bookmark.id)
                    },
                    onToggle = { toggleSelect(bookmark.id) },
                    dragModifier = if (!selectionMode && bookmarkQuery.isBlank()) {
                        Modifier.pointerInput(bookmark.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { accum[0] = 0f },
                                onDragEnd = { accum[0] = 0f },
                                onDragCancel = { accum[0] = 0f },
                                onDrag = { change, amount ->
                                    change.consume()
                                    val list = linksState.value
                                    val from = list.indexOfFirst { it.id == bookmark.id }
                                    if (from < 0) return@detectDragGesturesAfterLongPress
                                    accum[0] += amount.y
                                    val step = 56.dp.toPx()
                                    when {
                                        accum[0] > step && from < list.lastIndex -> {
                                            accum[0] = 0f
                                            moveBookmark(from, from + 1)
                                        }
                                        accum[0] < -step && from > 0 -> {
                                            accum[0] = 0f
                                            moveBookmark(from, from - 1)
                                        }
                                    }
                                }
                            )
                        }
                    } else Modifier
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            }
        }
    }

    editingBookmark?.let { bookmark ->
        EditBookmarkDialog(
            bookmark = bookmark,
            onDismiss = { editingBookmark = null },
            onSave = { title, url ->
                vm.updateBookmark(bookmark, title, url)
                editingBookmark = null
            }
        )
    }

    renamingFolder?.let { oldName ->
        AlertDialog(
            onDismissRequest = { renamingFolder = null },
            title = { Text("Klasörü yeniden adlandır") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Klasör adı") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val newName = renameText.trim()
                    if (newName.isNotBlank() && newName != oldName) vm.renameBookmarkFolder(oldName, newName)
                    renamingFolder = null
                }) { Text("Kaydet") }
            },
            dismissButton = { TextButton(onClick = { renamingFolder = null }) { Text("İptal") } }
        )
    }

    deletingFolder?.let { name ->
        AlertDialog(
            onDismissRequest = { deletingFolder = null },
            title = { Text("\"$name\" klasörü silinsin mi?") },
            text = { Text("Klasördeki yer imleri silinmez; köke (Genel) taşınır.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteBookmarkFolder(name)
                    deletingFolder = null
                }) { Text("Klasörü sil", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deletingFolder = null }) { Text("İptal") } }
        )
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
    onOpenInNewTab: () -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onLongPress: () -> Unit,
    onToggle: () -> Unit,
    dragModifier: Modifier = Modifier
) {
    val isTv = LocalContext.current.isLeanbackTv()
    var showMenu by remember(bookmark.id) { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .then(dragModifier)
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
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Yer imi seçenekleri")
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(text = { Text("Yeni sekmede aç") }, onClick = { showMenu = false; onOpenInNewTab() })
                    DropdownMenuItem(text = { Text("Düzenle") }, onClick = { showMenu = false; onEdit() })
                    DropdownMenuItem(text = { Text("Paylaş") }, onClick = { showMenu = false; onShare() })
                    DropdownMenuItem(text = { Text("Bağlantıyı kopyala") }, onClick = { showMenu = false; onCopy() })
                    DropdownMenuItem(text = { Text("Sil") }, onClick = { showMenu = false; onDelete() })
                }
            }
        }
    }
}

@Composable
private fun EditBookmarkDialog(
    bookmark: BookmarkEntity,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var title by remember(bookmark.id) { mutableStateOf(bookmark.title) }
    var url by remember(bookmark.id) { mutableStateOf(bookmark.url) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yer imini düzenle") },
        text = {
            Column {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Ad") }, singleLine = true)
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Web adresi") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val value = url.trim()
                if (title.isNotBlank() && value.startsWith("http://", true).not() && value.startsWith("https://", true).not()) return@TextButton
                if (title.isNotBlank() && value.isNotBlank()) onSave(title.trim(), value)
            }) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("İptal") } }
    )
}

@Composable
private fun NewFolderRow(onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MakayPrimary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.CreateNewFolder, null, tint = MakayPrimary)
        }
        Spacer(Modifier.size(10.dp))
        Text("Yeni klasör", fontWeight = FontWeight.Medium, fontSize = 15.sp, color = MakayPrimary)
    }
}

@Composable
private fun FolderRow(
    name: String,
    selectionMode: Boolean,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val isTv = LocalContext.current.isLeanbackTv()
    var showMenu by remember(name) { mutableStateOf(false) }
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
        Text(name, Modifier.weight(1f), fontWeight = FontWeight.Medium, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Aç",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!selectionMode) {
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Klasör seçenekleri")
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(text = { Text("Yeniden adlandır") }, onClick = { showMenu = false; onRename() })
                    DropdownMenuItem(text = { Text("Sil") }, onClick = { showMenu = false; onDelete() })
                }
            }
        }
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
