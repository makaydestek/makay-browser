package com.makay.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makay.browser.browser.BrowserSheet
import com.makay.browser.browser.BrowserTab
import com.makay.browser.browser.BrowserViewModel
import com.makay.browser.browser.UrlUtils
import com.makay.browser.data.db.BookmarkEntity
import com.makay.browser.ui.theme.MakayPrimary

@Composable
internal fun TabsSheet(
    vm: BrowserViewModel,
    tabs: List<com.makay.browser.browser.BrowserTab>,
    activeId: String,
    secret: Boolean
) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (secret) "Gizli sekmeler" else "Sekmeler",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = vm::closeAllTabs) { Text("Tümünü kapat") }
                IconButton(onClick = { vm.newTab() }) {
                    Icon(Icons.Default.Add, contentDescription = "Yeni sekme")
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        // Samsung tarzı 2 sütun ızgara
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 480.dp)
        ) {
            items(tabs, key = { it.id }) { t ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clickable { vm.selectTab(t.id) },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (t.id == activeId) {
                            MakayPrimary.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        }
                    )
                ) {
                    Column(Modifier.padding(10.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                UrlUtils.faviconLetter(t.title, t.url),
                                fontWeight = FontWeight.Bold,
                                color = MakayPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Kapat",
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { vm.closeTab(t.id) }
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            t.title.ifBlank { "Yeni sekme" },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                        Text(
                            UrlUtils.displayHost(t.url).ifBlank { "boş sayfa" },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = {
            if (secret) vm.toggleSecretMode(false) else {
                // PIN/biyometrik BrowserApp MenuSheet üzerinden; burada doğrudan açmayı dene
                vm.toggleSecretMode(true)
            }
        }) { Text(if (secret) "Gizli modu kapat" else "Gizli moda geç") }
    }
}

@Composable
internal fun MenuSheet(
    tools: List<MenuTool>,
    onCustomize: () -> Unit,
    onAction: (String) -> Unit
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Araçlar", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            TextButton(onClick = onCustomize) { Text("Düzenle") }
        }
        Spacer(Modifier.height(12.dp))
        if (tools.isEmpty()) {
            Text("Görünen araç yok. Düzenle ile ekleyin.")
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)
        ) {
            items(tools, key = { it.id }) { tool ->
                Column(
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onAction(tool.id) }
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(tool.icon, contentDescription = tool.label, tint = MakayPrimary)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(tool.label, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Diğer seçenekler Ayarlar içinde",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun ListSheet(title: String, rows: List<Pair<String, String>>, onClick: (Int) -> Unit) {
    Column(Modifier.padding(16.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        LazyColumn {
            items(rows.size) { i ->
                ListRow(rows[i].first, rows[i].second) { onClick(i) }
            }
        }
    }
}

@Composable
internal fun ListRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
    ) {
        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
        Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        HorizontalDivider(Modifier.padding(top = 8.dp))
    }
}

@Composable
internal fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
internal fun ExtensionsSheet(vm: BrowserViewModel) {
    Column(Modifier.padding(16.dp)) {
        Text("Eklentiler", fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Text("Makay eklenti uyumu — içerik engelleyici, çeviri, tema.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        vm.extensions().forEach { ext ->
            SwitchRow(ext.name, ext.enabled) { vm.setExtensionEnabled(ext.id, it) }
        }
    }
}

@Composable
internal fun PasswordsSheet(vm: BrowserViewModel) {
    val list by vm.passwords.collectAsState()
    var host by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        vm.refreshPasswords()
        val pageHost = UrlUtils.displayHost(vm.activeTab()?.url.orEmpty())
        if (host.isBlank()) host = pageHost
    }
    Column(Modifier.padding(16.dp)) {
        Text("Şifre yöneticisi", fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Text(
            "Yalnızca bu cihazda, Android Keystore ile şifreli saklanır. Senkron yok.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Site (host)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("Kullanıcı") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            value = pass,
            onValueChange = { pass = it },
            label = { Text("Şifre") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                vm.savePassword(host, user, pass)
                pass = ""
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Kaydet") }
        Spacer(Modifier.height(12.dp))
        LazyColumn {
            items(list, key = { it.id }) { c ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(c.host, fontWeight = FontWeight.Medium)
                        Text("${c.username}  •  ••••••••", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { vm.deletePassword(c.id) }) { Text("Sil") }
                }
                HorizontalDivider()
            }
        }
    }
}

internal data class MenuTool(val id: String, val label: String, val icon: ImageVector)

internal val MenuCatalog = listOf(
    MenuTool("bookmarks", "Yer imleri", Icons.Default.Bookmark),
    MenuTool("history", "Geçmiş", Icons.Default.History),
    MenuTool("downloads", "İndirmeler", Icons.Default.Download),
    MenuTool("secret", "Gizli mod", Icons.Default.VisibilityOff),
    MenuTool("bookmark", "Yer imi ekle", Icons.Default.Add),
    MenuTool("share", "Paylaş", Icons.Default.Share),
    MenuTool("copy", "Kopyala", Icons.Default.ContentCopy),
    MenuTool("quick", "Hızlı erişim+", Icons.Default.Star),
    MenuTool("desktop", "Masaüstü site", Icons.Default.Computer),
    MenuTool("reader", "Okuyucu", Icons.AutoMirrored.Filled.MenuBook),
    MenuTool("find", "Sayfada ara", Icons.Default.Search),
    MenuTool("translate", "Çevir", Icons.Default.Translate),
    MenuTool("video", "Video PiP", Icons.Default.PlayCircle),
    MenuTool("qr", "QR kod", Icons.Default.QrCodeScanner),
    MenuTool("passwords", "Şifreler", Icons.Default.Lock),
    MenuTool("extensions", "Eklentiler", Icons.Default.Language),
    MenuTool("settings", "Ayarlar", Icons.Default.Settings)
)

internal const val LEGACY_MENU =
    "bookmarks,history,downloads,extensions,reader,find,share,desktop,secret,settings,assist"

internal fun parseMenuIds(csv: String): List<String> {
    if (csv.isBlank() || csv == LEGACY_MENU) return MenuCatalog.map { it.id }
    val known = MenuCatalog.map { it.id }.toSet()
    return csv.split(',').map { it.trim() }.filter { it in known }.distinct()
}

internal fun orderedMenu(csv: String): List<MenuTool> {
    val byId = MenuCatalog.associateBy { it.id }
    return parseMenuIds(csv).mapNotNull { byId[it] }
}

@Composable
internal fun BookmarksSheet(vm: BrowserViewModel, bookmarks: List<BookmarkEntity>) {
    var folderName by remember { mutableStateOf("Genel") }
    var moving by remember { mutableStateOf<BookmarkEntity?>(null) }
    var moveTarget by remember { mutableStateOf("") }
    val groups = bookmarks.groupBy { it.folder.ifBlank { "Genel" } }.toSortedMap()
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Yer imleri", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            TextButton(onClick = { vm.openSheet(BrowserSheet.BookmarkTransfer) }) {
                Text("İçe / Dışa Aktar")
            }
        }
        OutlinedTextField(
            value = folderName,
            onValueChange = { folderName = it },
            label = { Text("Klasör") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        TextButton(onClick = { vm.saveBookmarkToFolder(folderName) }) {
            Text("Bu sayfayı klasöre kaydet")
        }
        if (bookmarks.isEmpty()) {
            Text("Henüz yer imi yok", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyColumn(Modifier.heightIn(max = 420.dp)) {
            groups.forEach { (folder, rows) ->
                item(key = "folder-$folder") {
                    Text(
                        folder,
                        fontWeight = FontWeight.SemiBold,
                        color = MakayPrimary,
                        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                    )
                }
                items(rows, key = { it.id }) { bookmark ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            Modifier
                                .weight(1f)
                                .clickable { vm.openBookmark(bookmark) }
                        ) {
                            Text(bookmark.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                            Text(
                                bookmark.url,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = {
                            moving = bookmark
                            moveTarget = bookmark.folder.ifBlank { "Genel" }
                        }) { Text("Taşı") }
                        TextButton(onClick = { vm.deleteBookmark(bookmark) }) { Text("Sil") }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
    moving?.let { item ->
        AlertDialog(
            onDismissRequest = { moving = null },
            title = { Text("Klasöre taşı") },
            text = {
                Column {
                    OutlinedTextField(
                        value = moveTarget,
                        onValueChange = { moveTarget = it },
                        label = { Text("Klasör adı") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    groups.keys.forEach { name ->
                        TextButton(onClick = { moveTarget = name }) { Text(name) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.moveBookmark(item, moveTarget)
                    moving = null
                }) { Text("Taşı") }
            },
            dismissButton = {
                TextButton(onClick = { moving = null }) { Text("İptal") }
            }
        )
    }
}

@Composable
internal fun MenuCustomizeSheet(order: String, onChange: (String) -> Unit) {
    var ids by remember(order) { mutableStateOf(parseMenuIds(order)) }
    val idsState = rememberUpdatedState(ids)
    fun commit(next: List<String>) {
        val cleaned = next.distinct()
        ids = cleaned
        onChange(cleaned.joinToString(","))
    }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text("Araçları düzenle", fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Text(
            "Uzun basıp sürükleyin veya oklarla sıralayın. İşareti kaldırınca menüden gizlenir.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(onClick = { commit(MenuCatalog.map { it.id }) }) { Text("Varsayılana dön") }
        LazyColumn(Modifier.heightIn(max = 460.dp)) {
            items(MenuCatalog, key = { it.id }) { tool ->
                val index = ids.indexOf(tool.id)
                val accum = remember(tool.id) { floatArrayOf(0f) }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .pointerInput(tool.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { accum[0] = 0f },
                                onDragEnd = { accum[0] = 0f },
                                onDragCancel = { accum[0] = 0f },
                                onDrag = { change, amount ->
                                    change.consume()
                                    val current = idsState.value
                                    val from = current.indexOf(tool.id)
                                    if (from < 0) return@detectDragGesturesAfterLongPress
                                    accum[0] += amount.y
                                    val step = 52.dp.toPx()
                                    val next = current.toMutableList()
                                    when {
                                        accum[0] > step && from < next.lastIndex -> {
                                            accum[0] = 0f
                                            val tmp = next[from]
                                            next[from] = next[from + 1]
                                            next[from + 1] = tmp
                                            commit(next)
                                        }
                                        accum[0] < -step && from > 0 -> {
                                            accum[0] = 0f
                                            val tmp = next[from]
                                            next[from] = next[from - 1]
                                            next[from - 1] = tmp
                                            commit(next)
                                        }
                                    }
                                }
                            )
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = index >= 0,
                        onCheckedChange = { checked ->
                            val next = ids.toMutableList()
                            if (checked) {
                                if (tool.id !in next) next.add(tool.id)
                            } else {
                                next.remove(tool.id)
                            }
                            commit(next)
                        }
                    )
                    Icon(tool.icon, contentDescription = null, tint = MakayPrimary, modifier = Modifier.size(20.dp))
                    Text(tool.label, modifier = Modifier.weight(1f).padding(start = 8.dp), maxLines = 1)
                    if (index > 0) {
                        IconButton(onClick = {
                            val next = ids.toMutableList()
                            val tmp = next[index]
                            next[index] = next[index - 1]
                            next[index - 1] = tmp
                            commit(next)
                        }) { Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Yukarı") }
                    }
                    if (index >= 0 && index < ids.lastIndex) {
                        IconButton(onClick = {
                            val next = ids.toMutableList()
                            val tmp = next[index]
                            next[index] = next[index + 1]
                            next[index + 1] = tmp
                            commit(next)
                        }) { Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Aşağı") }
                    }
                }
            }
        }
    }
}
