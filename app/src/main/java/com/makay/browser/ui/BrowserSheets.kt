package com.makay.browser.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import com.makay.browser.browser.BrowserSheet
import com.makay.browser.browser.BrowserTab
import com.makay.browser.browser.BrowserViewModel
import com.makay.browser.browser.UrlUtils
import com.makay.browser.data.TabLayout
import com.makay.browser.data.db.BookmarkEntity
import com.makay.browser.password.SavedCredential
import com.makay.browser.ui.theme.MakayPrimary
import com.makay.browser.ui.tv.tvFocusRing
import com.makay.browser.util.isLeanbackTv

@Composable
internal fun TabsSheet(
    vm: BrowserViewModel,
    tabs: List<com.makay.browser.browser.BrowserTab>,
    activeId: String,
    secret: Boolean,
    // K3: Gizli moda giriş PIN/biyometrik kapısından geçmeli (menüyle aynı denetim).
    onEnterSecret: () -> Unit = {}
) {
    val swipeDismissThreshold = with(LocalDensity.current) { 80.dp.toPx() }
    val browserState by vm.ui.collectAsState()
    val thumbnails by vm.tabThumbnails.collectAsState()
    val layout by vm.prefs.tabLayout.collectAsState()
    var tabQuery by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var groupByDomain by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    var confirmCloseAll by remember { mutableStateOf(false) }
    val filteredTabs = remember(tabs, tabQuery, groupByDomain) {
        val query = tabQuery.trim()
        val matches = tabs.filter { query.isBlank() || it.title.contains(query, true) || it.url.contains(query, true) }
        if (groupByDomain) matches.sortedBy { UrlUtils.displayHost(it.url).ifBlank { "Yeni sekme" }.lowercase() } else matches
    }
    val columns = if (layout == TabLayout.GRID) 2 else 1

    @Composable
    fun card(t: BrowserTab) {
        val index = tabs.indexOfFirst { it.id == t.id }
        TabPreviewCard(
            tab = t,
            active = t.id == activeId,
            swipeDismissThreshold = swipeDismissThreshold,
            vm = vm,
            layout = layout,
            canMoveLeft = index > 0,
            canMoveRight = index in 0 until tabs.lastIndex,
            thumbnail = thumbnails[t.id]?.asImageBitmap()
        )
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            // Samsung Browser düzeni: geri · başlık · ara · ⋮
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { vm.closeSheet() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                }
                Text(
                    if (secret) "Gizli sekmeler" else "Sekmeler",
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = {
                    searchOpen = !searchOpen
                    if (!searchOpen) tabQuery = ""
                }) {
                    Icon(Icons.Default.Search, contentDescription = "Sekmelerde ara")
                }
                Box {
                    IconButton(onClick = { moreMenu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Diğer seçenekler")
                    }
                    DropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(if (groupByDomain) "Alan adına göre ✓" else "Alan adına göre") },
                            onClick = { moreMenu = false; groupByDomain = !groupByDomain }
                        )
                        TabLayout.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(if (option == layout) "Görünüm: ${option.label} ✓" else "Görünüm: ${option.label}") },
                                onClick = { moreMenu = false; vm.prefs.setTabLayout(option) }
                            )
                        }
                        HorizontalDivider()
                        if (browserState.recentlyClosedTab != null) {
                            DropdownMenuItem(
                                text = { Text("Son kapatılan sekmeyi geri aç") },
                                onClick = { moreMenu = false; vm.undoCloseTab() }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Tümünü kapat") },
                            onClick = { moreMenu = false; confirmCloseAll = true }
                        )
                    }
                }
            }
            if (searchOpen) {
                OutlinedTextField(
                    value = tabQuery,
                    onValueChange = { tabQuery = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    singleLine = true,
                    placeholder = { Text("Açık sekmelerde ara") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
                )
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp),
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) {
                if (filteredTabs.isEmpty()) {
                    item(span = { GridItemSpan(columns) }) { Text("Eşleşen sekme bulunamadı.", Modifier.padding(12.dp)) }
                } else if (groupByDomain) {
                    filteredTabs.groupBy { UrlUtils.displayHost(it.url).ifBlank { "Yeni sekme" } }
                        .toSortedMap(String.CASE_INSENSITIVE_ORDER)
                        .forEach { (domain, domainTabs) ->
                            item(span = { GridItemSpan(columns) }) {
                                Text(domain, fontWeight = FontWeight.SemiBold, color = MakayPrimary, modifier = Modifier.padding(top = 6.dp))
                            }
                            items(domainTabs, key = { it.id }) { t -> card(t) }
                        }
                } else {
                    items(filteredTabs, key = { it.id }) { t -> card(t) }
                }
            }
        }

        // Samsung Browser alt pill: sekme sayısı · gizli mod, yanında ayrı "+" düğmesi
        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant,
                shadowElevation = 6.dp
            ) {
                Row(Modifier.padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${tabs.size}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    IconButton(
                        onClick = { if (secret) vm.toggleSecretMode(false) else onEnterSecret() },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            Icons.Default.VisibilityOff,
                            contentDescription = if (secret) "Gizli modu kapat" else "Gizli moda geç",
                            tint = if (secret) MakayPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                shadowElevation = 6.dp,
                modifier = Modifier.size(56.dp)
            ) {
                IconButton(onClick = { vm.newTab() }) {
                    Icon(Icons.Default.Add, contentDescription = "Yeni sekme")
                }
            }
        }
    }
    if (confirmCloseAll) {
        AlertDialog(
            onDismissRequest = { confirmCloseAll = false },
            title = { Text("Tüm sekmeler kapatılsın mı?") },
            text = { Text("Açık olan ${tabs.size} sekmenin tamamı kapatılacak.") },
            confirmButton = {
                TextButton(onClick = { confirmCloseAll = false; vm.closeAllTabs() }) { Text("Tümünü kapat") }
            },
            dismissButton = { TextButton(onClick = { confirmCloseAll = false }) { Text("İptal") } }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TabPreviewCard(
    tab: BrowserTab,
    active: Boolean,
    swipeDismissThreshold: Float,
    vm: BrowserViewModel,
    layout: TabLayout,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    thumbnail: ImageBitmap?
) {
    var swipeOffset by remember(tab.id) { mutableFloatStateOf(0f) }
    val animatedSwipeOffset by animateFloatAsState(swipeOffset, label = "tab-swipe")
    var menuOpen by remember(tab.id) { mutableStateOf(false) }
    val title = tab.title.ifBlank { "Yeni sekme" }
    val host = UrlUtils.displayHost(tab.url).ifBlank { "boş sayfa" }
    val cardHeight = when (layout) {
        TabLayout.GRID -> 210.dp
        TabLayout.STACK -> 260.dp
        TabLayout.LIST -> 84.dp
    }
    Box(Modifier.fillMaxWidth()) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(cardHeight)
                .pointerInput(tab.id) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            swipeOffset = (swipeOffset + dragAmount).coerceIn(-size.width.toFloat(), size.width.toFloat())
                        },
                        onDragEnd = {
                            if (kotlin.math.abs(swipeOffset) >= swipeDismissThreshold) {
                                vm.closeTab(tab.id, dismissTabs = true)
                            }
                            swipeOffset = 0f
                        },
                        onDragCancel = { swipeOffset = 0f }
                    )
                }
                .graphicsLayer { translationX = animatedSwipeOffset }
                .combinedClickable(
                    onClick = { vm.selectTab(tab.id) },
                    onLongClick = { menuOpen = true }
                ),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (active) MakayPrimary.copy(alpha = 0.16f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            )
        ) {
            if (layout == TabLayout.LIST) {
                Row(
                    Modifier.fillMaxSize().padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TabThumbnail(thumbnail, tab, Modifier.size(64.dp, 68.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(host, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TabCloseButton(tab, vm)
                }
            } else {
                Column(Modifier.fillMaxSize().padding(6.dp)) {
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        TabThumbnail(thumbnail, tab, Modifier.fillMaxSize())
                        TabOverlayClose(tab, vm, Modifier.align(Alignment.TopEnd).padding(4.dp))
                    }
                    Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                        modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 2.dp))
                }
            }
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text("Sekmeyi kapat") },
                onClick = { menuOpen = false; vm.closeTab(tab.id) }
            )
            DropdownMenuItem(
                text = { Text("Diğer sekmeleri kapat") },
                onClick = { menuOpen = false; vm.closeOtherTabs(tab.id) }
            )
            DropdownMenuItem(
                text = { Text("Sola taşı") },
                enabled = canMoveLeft,
                onClick = { menuOpen = false; vm.moveTab(tab.id, -1) }
            )
            DropdownMenuItem(
                text = { Text("Sağa taşı") },
                enabled = canMoveRight,
                onClick = { menuOpen = false; vm.moveTab(tab.id, 1) }
            )
        }
    }
}

@Composable
private fun TabOverlayClose(tab: BrowserTab, vm: BrowserViewModel, modifier: Modifier) {
    Box(
        modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable { vm.closeTab(tab.id, dismissTabs = true) },
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Default.Close, contentDescription = "${tab.title.ifBlank { "Sekme" }} sekmesini kapat",
            tint = Color.White, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun TabCloseButton(tab: BrowserTab, vm: BrowserViewModel) {
    IconButton(onClick = { vm.closeTab(tab.id, dismissTabs = true) }, modifier = Modifier.size(36.dp)) {
        Icon(Icons.Default.Close, contentDescription = "${tab.title.ifBlank { "Sekme" }} sekmesini kapat")
    }
}

@Composable
private fun TabThumbnail(thumbnail: ImageBitmap?, tab: BrowserTab, modifier: Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center
    ) {
        if (thumbnail != null) {
            Image(
                bitmap = thumbnail,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter
            )
        } else {
            Text(UrlUtils.faviconLetter(tab.title, tab.url), fontWeight = FontWeight.Bold,
                color = MakayPrimary, fontSize = 22.sp)
        }
    }
}

@Composable
internal fun MenuSheet(
    tools: List<MenuTool>,
    onCustomize: () -> Unit,
    onAction: (String) -> Unit
) {
    val isTv = LocalContext.current.isLeanbackTv()
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Araçlar", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            TextButton(
                onClick = onCustomize,
                modifier = Modifier.tvFocusRing(isTv)
            ) { Text("Düzenle") }
        }
        if (isTv) {
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { onAction("settings") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .tvFocusRing(true, RoundedCornerShape(14.dp))
            ) {
                Icon(Icons.Default.Settings, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text("Ayarlar", style = MaterialTheme.typography.titleMedium)
            }
        }
        Spacer(Modifier.height(12.dp))
        if (tools.isEmpty()) {
            Text("Görünen araç yok. Düzenle ile ekleyin.")
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (isTv) 3 else 4),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().heightIn(max = if (isTv) 420.dp else 360.dp)
        ) {
            items(tools, key = { it.id }) { tool ->
                Column(
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .tvFocusRing(isTv, RoundedCornerShape(14.dp))
                        .clickable { onAction(tool.id) }
                        .padding(horizontal = 4.dp, vertical = 8.dp)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier
                            .size(if (isTv) 56.dp else 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(tool.icon, contentDescription = tool.label, tint = MakayPrimary)
                    }
                    Spacer(Modifier.height(6.dp))
                    // Sabit iki satır yüksekliği — uzun etiketler grid ritmini bozmasın
                    Text(
                        tool.label,
                        fontSize = if (isTv) 12.sp else 11.sp,
                        maxLines = 2,
                        minLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        lineHeight = 13.sp,
                        modifier = Modifier.fillMaxWidth().height(28.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (isTv) "Kumanda: yön tuşları ile gezin · OK ile seç" else "Diğer seçenekler Ayarlar içinde",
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
    val isTv = LocalContext.current.isLeanbackTv()
    Column(
        Modifier
            .fillMaxWidth()
            .tvFocusRing(isTv, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp)
    ) {
        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
        Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        HorizontalDivider(Modifier.padding(top = 8.dp))
    }
}

@Composable
internal fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val isTv = LocalContext.current.isLeanbackTv()
    Row(
        Modifier
            .fillMaxWidth()
            .tvFocusRing(isTv, RoundedCornerShape(10.dp))
            .clickable { onChange(!checked) }
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
internal fun ExtensionsSheet(vm: BrowserViewModel) {
    val context = LocalContext.current
    val extJson by vm.prefs.extensionsJson.collectAsState()
    val adBlocking by vm.prefs.adBlock.collectAsState()
    val extensions = remember(extJson, adBlocking) { vm.extensions() }
    Column(Modifier.padding(16.dp)) {
        Text("Eklentiler", fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Text(
            "Makay’ın yerleşik engelleyicisi sayfa isteklerini süzer. Üçüncü taraf tarayıcı eklentileri WebView’e doğrudan yüklenemez; aşağıdaki seçenekler ayrı uygulama veya tarayıcı açar.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        extensions.forEach { ext ->
            SwitchRow(ext.name, ext.enabled) { vm.setExtensionEnabled(ext.id, it) }
        }
        Spacer(Modifier.height(12.dp))
        Text("Alternatif reklam engelleyiciler", fontWeight = FontWeight.SemiBold)
        Text(
            "AdGuard Android cihaz genelinde yerel VPN kullanır. Android aynı anda tek VPN çalıştırabildiğinden, AdGuard ile Makay WireGuard VPN aynı anda kullanılamaz.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
        )
        TextButton(onClick = {
            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse("https://adguard.com/en/adguard-android/overview.html")))
        }) { Text("AdGuard Android bilgileri ve indirme") }
        Text(
            "uBlock Origin Lite, WebExtension destekleyen tarayıcılar içindir; Makay WebView’e kurulamaz. Firefox Android’de uBlock Origin kullanılabilir.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
        )
        TextButton(onClick = {
            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse("https://addons.mozilla.org/android/addon/ublock-origin/")))
        }) { Text("Firefox için uBlock Origin") }
    }
}

@Composable
internal fun PasswordsSheet(vm: BrowserViewModel) {
    val list by vm.passwords.collectAsState()
    val saveEnabled by vm.prefs.savePasswords.collectAsState()
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<SavedCredential?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var confirmDeleteId by remember { mutableStateOf<String?>(null) }
    val clipboard = LocalClipboardManager.current

    androidx.activity.compose.BackHandler(selected != null) { selected = null }
    LaunchedEffect(Unit) { vm.refreshPasswords() }

    val filtered = remember(list, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) list
        else list.filter {
            it.host.contains(q, true) || it.username.contains(q, true)
        }
    }

    if (selected != null) {
        PasswordDetailPane(
            cred = selected!!,
            onBack = { selected = null },
            onCopy = { text ->
                clipboard.setText(AnnotatedString(text))
                vm.snackMessage("Panoya kopyalandı")
            },
            onDelete = { confirmDeleteId = selected!!.id },
            onSave = { host, user, pass ->
                vm.savePassword(host, user, pass)
                selected = null
            }
        )
    } else {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text("Şifre yöneticisi", fontWeight = FontWeight.Bold, fontSize = 22.sp)
            Text(
                "Yalnızca bu cihazda · Android Keystore ile şifreli",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            SwitchRow("Şifreleri kaydet ve öner", saveEnabled) {
                vm.prefs.setSavePasswords(it)
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                singleLine = true,
                label = { Text("Şifrelerde ara") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Temizle")
                        }
                    }
                }
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${filtered.size} kayıt",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = { showAdd = true }) {
                    Icon(Icons.Default.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Şifre ekle")
                }
            }
            if (filtered.isEmpty()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            tint = MakayPrimary.copy(alpha = 0.55f),
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            if (query.isBlank()) "Henüz kayıtlı şifre yok"
                            else "Eşleşen şifre bulunamadı",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Giriş yaptığınızda «Şifre kaydedilsin mi?» sorulur.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            } else {
                LazyColumn(Modifier.heightIn(max = 460.dp)) {
                    items(filtered, key = { it.id }) { c ->
                        PasswordListRow(
                            cred = c,
                            onClick = { selected = c }
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        )
                    }
                }
            }
        }
    }

    if (showAdd) {
        PasswordEditorDialog(
            title = "Şifre ekle",
            initialHost = UrlUtils.displayHost(vm.activeTab()?.url.orEmpty()),
            initialUser = "",
            initialPass = "",
            onDismiss = { showAdd = false },
            onSave = { host, user, pass ->
                vm.savePassword(host, user, pass)
                showAdd = false
            }
        )
    }

    confirmDeleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { confirmDeleteId = null },
            title = { Text("Şifre silinsin mi?") },
            text = { Text("Bu işlem geri alınamaz. Kayıt yalnızca bu cihazdan kaldırılır.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deletePassword(id)
                    confirmDeleteId = null
                    selected = null
                }) { Text("Sil") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteId = null }) { Text("İptal") }
            }
        )
    }
}

@Composable
private fun PasswordListRow(cred: SavedCredential, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MakayPrimary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                cred.host.take(1).uppercase().ifBlank { "?" },
                fontWeight = FontWeight.Bold,
                color = MakayPrimary
            )
        }
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                cred.host,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                cred.username.ifBlank { "Kullanıcı adı yok" },
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        )
    }
}

@Composable
private fun PasswordDetailPane(
    cred: SavedCredential,
    onBack: () -> Unit,
    onCopy: (String) -> Unit,
    onDelete: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var editing by remember { mutableStateOf(false) }
    var showPass by remember { mutableStateOf(false) }

    if (editing) {
        PasswordEditorDialog(
            title = "Şifreyi düzenle",
            initialHost = cred.host,
            initialUser = cred.username,
            initialPass = cred.password,
            onDismiss = { editing = false },
            onSave = { h, u, p ->
                onSave(h, u, p)
                editing = false
            }
        )
    }

    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
            }
            Column(Modifier.weight(1f)) {
                Text(cred.host, fontWeight = FontWeight.Bold, fontSize = 20.sp, maxLines = 1)
                Text("Kayıtlı şifre", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Sil", tint = MaterialTheme.colorScheme.error)
            }
        }
        Spacer(Modifier.height(12.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                PasswordFieldRow(
                    label = "Kullanıcı adı",
                    value = cred.username.ifBlank { "—" },
                    onCopy = { if (cred.username.isNotBlank()) onCopy(cred.username) }
                )
                PasswordFieldRow(
                    label = "Şifre",
                    value = if (showPass) cred.password else "•".repeat(cred.password.length.coerceIn(8, 16)),
                    onCopy = { onCopy(cred.password) },
                    trailing = {
                        IconButton(onClick = { showPass = !showPass }) {
                            Icon(
                                if (showPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPass) "Gizle" else "Göster"
                            )
                        }
                    }
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = { editing = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Düzenle")
        }
    }
}

@Composable
private fun PasswordFieldRow(
    label: String,
    value: String,
    onCopy: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    Column {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                value,
                modifier = Modifier.weight(1f),
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            trailing?.invoke()
            IconButton(onClick = onCopy) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Kopyala", tint = MakayPrimary)
            }
        }
    }
}

@Composable
private fun PasswordEditorDialog(
    title: String,
    initialHost: String,
    initialUser: String,
    initialPass: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var host by remember { mutableStateOf(initialHost) }
    var user by remember { mutableStateOf(initialUser) }
    var pass by remember { mutableStateOf(initialPass) }
    var showPass by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = { Text("Site") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = user,
                    onValueChange = { user = it },
                    label = { Text("Kullanıcı adı") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it },
                    label = { Text("Şifre") },
                    singleLine = true,
                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPass = !showPass }) {
                            Icon(
                                if (showPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = null
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(host.trim(), user.trim(), pass) },
                enabled = host.isNotBlank() && pass.isNotEmpty()
            ) { Text("Kaydet") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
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
    MenuTool("quick", "Hızlı erişim", Icons.Default.Star),
    MenuTool("desktop", "Masaüstü", Icons.Default.Computer),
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
    BookmarksBrowserSheet(vm, bookmarks)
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
    // O24: Liste sıralamayı gerçekten yansıtsın — önce etkin araçlar (seçilen
    // sıra ile), sonra kapatılanlar (katalog sırası). Eski hâlde satırlar
    // hep katalog sırasındaydı; oklar/ürükleme görsel olarak hiç değişmiyordu.
    val ordered = remember(ids) {
        val enabled = ids.toSet()
        ids.mapNotNull { id -> MenuCatalog.firstOrNull { it.id == id } } +
            MenuCatalog.filter { it.id !in enabled }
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
            items(ordered, key = { it.id }) { tool ->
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
