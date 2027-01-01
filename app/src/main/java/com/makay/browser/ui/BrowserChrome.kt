package com.makay.browser.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.core.graphics.drawable.toBitmap
import com.makay.browser.browser.UrlUtils
import com.makay.browser.data.db.BookmarkEntity
import com.makay.browser.data.db.HistoryEntity
import com.makay.browser.ui.theme.MakayPrimary
import com.makay.browser.ui.tv.tvFocusRing
import com.makay.browser.util.InstalledWebApp
import com.makay.browser.util.isLeanbackTv

@Composable
internal fun FindBar(
    query: String,
    onQuery: (String) -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onClose: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQuery,
            modifier = Modifier.weight(1f),
            singleLine = true,
            placeholder = { Text("Sayfada ara") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onQuery(query) })
        )
        IconButton(onClick = onPrev) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Önceki")
        }
        IconButton(onClick = onNext) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Sonraki")
        }
        IconButton(onClick = onClose) {
            Icon(Icons.Default.Close, contentDescription = "Kapat")
        }
    }
}

@Composable
internal fun TopAddressBar(
    pageUrl: String,
    uiAddress: String,
    secret: Boolean,
    loading: Boolean,
    progress: Int,
    isSecure: Boolean,
    isBookmarked: Boolean,
    adsBlocked: Long,
    trackersBlocked: Long,
    history: List<HistoryEntity> = emptyList(),
    focusRequester: FocusRequester,
    pageContentFocusRequester: FocusRequester,
    installedWebApp: InstalledWebApp? = null,
    onOpenInstalledWebApp: (InstalledWebApp) -> Unit = {},
    forceEditToken: Long = 0L,
    onEditingChange: (Boolean) -> Unit = {},
    onAddress: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onReload: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenSiteInfo: () -> Unit,
    onDeleteSuggestion: (HistoryEntity) -> Unit = {}
) {
    // Samsung: ★ 🔒 google.com  ↻ + koruma rozeti
    val isTv = LocalContext.current.isLeanbackTv()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var editing by remember { mutableStateOf(false) }
    // TV: TextField ancak OK ile «silahlanır»; aksi halde klavye açılmaz
    var tvArmed by remember { mutableStateOf(false) }
    // Odaklanınca tam seçim (çift tık gibi) için TextFieldValue
    var fieldValue by remember { mutableStateOf(TextFieldValue("")) }
    // Tek dokunuşta tüm adresi seç: odak alma anında seçim, dokunma jesti
    // tarafından ezilebildiği için kısa bir gecikmeyle yeniden uygulanır.
    var pendingSelectAll by remember { mutableStateOf(false) }
    // Düzenleme başlarken alanın içeriği — öneri listesi bu metinden farklıysa/temizse açılır
    var editStartText by remember { mutableStateOf("") }
    var barWidthPx by remember { mutableIntStateOf(0) }
    var barHeightPx by remember { mutableIntStateOf(0) }
    val displayValue = when {
        editing -> uiAddress
        pageUrl.isBlank() -> uiAddress
        else -> UrlUtils.displayForOmnibox(pageUrl).ifBlank { uiAddress }
    }
    val barBg = if (secret) Color(0xFF2C1A3A) else MaterialTheme.colorScheme.surface
    val accent = if (secret) Color(0xFFBF5AF2) else MakayPrimary
    val showEditor = !isTv || tvArmed

    fun beginEditSelectAll() {
        // Adres çubuğunda kullanıcıya gösterilen biçimi düzenle (şema ve www gizli).
        // Böylece dokununca alan görünür adresi seçer; Chrome/Samsung davranışıyla uyumludur.
        val full = if (pageUrl.isNotBlank()) UrlUtils.displayForOmnibox(pageUrl) else uiAddress
        editing = true
        editStartText = full
        onAddress(full)
        fieldValue = TextFieldValue(
            text = full,
            selection = TextRange(0, full.length)
        )
        pendingSelectAll = true
        onEditingChange(true)
    }

    fun finishEditAndHideKeyboard(submitText: String? = null) {
        if (submitText != null) onSubmit(submitText)
        editing = false
        pendingSelectAll = false
        if (isTv) tvArmed = false
        keyboard?.hide()
        focusManager.clearFocus(force = true)
        onEditingChange(false)
    }

    // Odak/dokunma sonrası seçimi garantile (tek dokunuş = tümünü seç)
    LaunchedEffect(pendingSelectAll) {
        if (pendingSelectAll) {
            kotlinx.coroutines.delay(80)
            if (pendingSelectAll) {
                val text = fieldValue.text
                fieldValue = fieldValue.copy(selection = TextRange(0, text.length))
                pendingSelectAll = false
            }
        }
    }

    // Adres alanı temizlendiğinde veya yazarken geçmişten öneriler
    val suggestionQuery = if (editing) fieldValue.text.trim() else ""
    val suggestions: List<HistoryEntity> = if (
        editing && !secret && !isTv &&
        (suggestionQuery.isBlank() || fieldValue.text != editStartText)
    ) {
        val seen = HashSet<String>()
        history.asSequence()
            .filter { it.url.isNotBlank() }
            .filter {
                suggestionQuery.isBlank() ||
                    it.url.contains(suggestionQuery, ignoreCase = true) ||
                    it.title.contains(suggestionQuery, ignoreCase = true)
            }
            .filter { seen.add(it.url) }
            .take(8)
            .toList()
    } else {
        emptyList()
    }

    LaunchedEffect(forceEditToken) {
        if (forceEditToken != 0L && isTv) {
            tvArmed = true
            beginEditSelectAll()
        }
    }

    LaunchedEffect(tvArmed) {
        if (isTv && tvArmed) {
            kotlinx.coroutines.delay(60)
            runCatching { focusRequester.requestFocus() }
            keyboard?.show()
        }
    }

    LaunchedEffect(editing) { onEditingChange(editing) }

    val density = LocalDensity.current
    val suggestionWidth = with(density) {
        (barWidthPx - 16.dp.roundToPx()).coerceAtLeast(160.dp.roundToPx()).toDp()
    }
    val suggestionOffset = with(density) {
        IntOffset(8.dp.roundToPx(), barHeightPx)
    }

    Box(Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(barBg)
                .onSizeChanged {
                    barWidthPx = it.width
                    barHeightPx = it.height
                }
        ) {
            if (loading) {
                LinearProgressIndicator(
                    progress = { (progress.coerceIn(0, 100)) / 100f },
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = accent,
                    trackColor = Color.Transparent
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                if (!showEditor) {
                    // TV okuma pill'i — OK ile arama/URL düzenleme
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 46.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                            .focusProperties { down = pageContentFocusRequester }
                            .focusRequester(focusRequester)
                            .tvFocusRing(enabled = true, shape = RoundedCornerShape(24.dp))
                            .clickable {
                                tvArmed = true
                                beginEditSelectAll()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            when {
                                secret -> Icons.Default.Shield
                                isSecure -> Icons.Default.Lock
                                else -> Icons.Default.Search
                            },
                            contentDescription = null,
                            tint = if (isSecure) MakayPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            displayValue.ifBlank {
                                if (secret) "Gizli — ara veya URL" else "Ara veya URL gir (OK)"
                            },
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 10.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    installedWebApp?.let { app ->
                        InstalledWebAppShortcut(app, isTv) { onOpenInstalledWebApp(app) }
                    }
                    IconButton(onClick = onReload, modifier = Modifier.tvFocusRing(true, RoundedCornerShape(24.dp))) {
                        Icon(Icons.Default.Refresh, contentDescription = "Yenile", modifier = Modifier.size(20.dp))
                    }
                } else {
                    OutlinedTextField(
                        value = if (editing) fieldValue else TextFieldValue(displayValue),
                        onValueChange = {
                            editing = true
                            if (pendingSelectAll && it.text == fieldValue.text) {
                                // Android TextField ilk dokunuşta imleç seçimini de bildirir.
                                // Bu geçici seçim, tam-adres seçimini ezmesin; kullanıcı yazmaya
                                // başladığında (metin değişince) normal düzenleme devam eder.
                            } else {
                                pendingSelectAll = false
                                fieldValue = it
                                onAddress(it.text)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 46.dp)
                            .focusRequester(focusRequester)
                            .onFocusChanged { focus ->
                                if (focus.isFocused) {
                                    // İlk dokunuş: adresi tamamen seç (Samsung/Chrome davranışı)
                                    if (!editing) beginEditSelectAll()
                                } else {
                                    editing = false
                                    keyboard?.hide()
                                    if (isTv) tvArmed = false
                                }
                            },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        placeholder = {
                            Text(if (secret) "Gizli — ara veya URL" else "Ara veya URL gir")
                        },
                        leadingIcon = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 2.dp)
                            ) {
                                IconButton(
                                    onClick = onToggleBookmark,
                                    enabled = pageUrl.isNotBlank(),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        if (isBookmarked) Icons.Default.Star else Icons.Default.StarBorder,
                                        contentDescription = "Yer imi",
                                        tint = if (isBookmarked) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onOpenSiteInfo,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        when {
                                            secret -> Icons.Default.Shield
                                            isSecure -> Icons.Default.Lock
                                            else -> Icons.Default.Search
                                        },
                                        contentDescription = "Site bilgisi",
                                        tint = if (isSecure) MakayPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!editing && installedWebApp != null) {
                                    InstalledWebAppShortcut(installedWebApp, isTv) {
                                        onOpenInstalledWebApp(installedWebApp)
                                    }
                                }
                                if (adsBlocked + trackersBlocked > 0 && !editing) {
                                    IconButton(onClick = onOpenPrivacy, modifier = Modifier.size(36.dp)) {
                                        Icon(
                                            Icons.Default.Shield,
                                            contentDescription = "Gizlilik: ${adsBlocked + trackersBlocked}",
                                            tint = MakayPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                IconButton(onClick = {
                                    if (editing) {
                                        pendingSelectAll = false
                                        fieldValue = TextFieldValue("")
                                        onAddress("")
                                    } else onReload()
                                }) {
                                    Icon(
                                        if (editing) Icons.Default.Close else Icons.Default.Refresh,
                                        contentDescription = if (editing) "Temizle" else "Yenile",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(
                            onGo = {
                                finishEditAndHideKeyboard(
                                    if (editing) fieldValue.text.ifBlank { uiAddress } else displayValue
                                )
                            },
                            onSearch = {
                                finishEditAndHideKeyboard(
                                    if (editing) fieldValue.text.ifBlank { uiAddress } else displayValue
                                )
                            },
                            onDone = {
                                finishEditAndHideKeyboard(
                                    if (editing) fieldValue.text.ifBlank { uiAddress } else displayValue
                                )
                            }
                        ),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent
                        )
                    )
                }
            }
        }
        if (suggestions.isNotEmpty() && barHeightPx > 0) {
            Popup(
                alignment = Alignment.TopStart,
                offset = suggestionOffset,
                properties = PopupProperties(focusable = false)
            ) {
                Surface(
                    modifier = Modifier
                        .width(suggestionWidth)
                        .heightIn(max = 320.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp
                ) {
                    LazyColumn {
                        itemsIndexed(suggestions, key = { _, item -> item.url }) { index, item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        pendingSelectAll = false
                                        fieldValue = TextFieldValue(
                                            text = item.url,
                                            selection = TextRange(item.url.length)
                                        )
                                        onAddress(item.url)
                                        finishEditAndHideKeyboard(item.url)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    Icons.Default.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(
                                        item.title.ifBlank { UrlUtils.displayHost(item.url) },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = FontWeight.Medium,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        UrlUtils.displayForOmnibox(item.url).ifBlank { item.url },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteSuggestion(item) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Öneriyi sil",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            if (index < suggestions.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InstalledWebAppShortcut(
    app: InstalledWebApp,
    isTv: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val icon = remember(app.packageName) {
        runCatching {
            context.packageManager.getApplicationIcon(app.packageName)
                .toBitmap(width = 96, height = 96)
                .asImageBitmap()
        }.getOrNull()
    }
    IconButton(
        onClick = onClick,
        modifier = Modifier.tvFocusRing(isTv, RoundedCornerShape(12.dp)).size(40.dp)
    ) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = "${app.label} uygulamasında aç",
                modifier = Modifier.size(26.dp)
            )
        } else {
            Icon(Icons.Default.Home, contentDescription = "${app.label} uygulamasında aç")
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BottomNavBar(
    secret: Boolean,
    tabCount: Int,
    canBack: Boolean,
    canForward: Boolean,
    homeFocusRequester: FocusRequester? = null,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onHomeLong: () -> Unit,
    onBookmarks: () -> Unit,
    onTabs: () -> Unit,
    onTabsLong: () -> Unit,
    onMenu: () -> Unit,
    onMenuLong: () -> Unit,
    onSettings: () -> Unit = onMenuLong,
    onSwipeTabs: (Int) -> Unit
) {
    // Samsung pratik kısayollar: telefon = uzun basma; TV = tek tık + odak halkası
    val isTv = LocalContext.current.isLeanbackTv()
    val accent = if (secret) Color(0xFFBF5AF2) else MaterialTheme.colorScheme.onSurface
    val barBg = if (secret) Color(0xFF2C1A3A) else MaterialTheme.colorScheme.surface
    var dragAcc by remember { mutableFloatStateOf(0f) }
    Row(
        Modifier
            .fillMaxWidth()
            .background(barBg)
            .then(
                if (isTv) Modifier else Modifier.pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            when {
                                dragAcc > 80f -> onSwipeTabs(-1)
                                dragAcc < -80f -> onSwipeTabs(1)
                            }
                            dragAcc = 0f
                        },
                        onHorizontalDrag = { _, amount -> dragAcc += amount }
                    )
                }
            )
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            enabled = canBack,
            modifier = Modifier.tvFocusRing(isTv, RoundedCornerShape(24.dp))
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Geri",
                tint = if (canBack) accent else accent.copy(alpha = 0.35f)
            )
        }
        IconButton(
            onClick = onForward,
            enabled = canForward,
            modifier = Modifier.tvFocusRing(isTv, RoundedCornerShape(24.dp))
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "İleri",
                tint = if (canForward) accent else accent.copy(alpha = 0.35f)
            )
        }
        if (isTv) {
            IconButton(
                onClick = onHome,
                modifier = Modifier
                    .then(if (homeFocusRequester != null) Modifier.focusRequester(homeFocusRequester) else Modifier)
                    .tvFocusRing(true, RoundedCornerShape(24.dp))
            ) {
                Icon(Icons.Default.Home, contentDescription = "Ana sayfa", tint = accent)
            }
            IconButton(
                onClick = onHomeLong,
                modifier = Modifier.tvFocusRing(true, RoundedCornerShape(24.dp))
            ) {
                Icon(Icons.Default.Search, contentDescription = "Ara / adres", tint = accent)
            }
        } else {
            Box(
                Modifier
                    .size(48.dp)
                    .combinedClickable(onClick = onHome, onLongClick = onHomeLong),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Home, contentDescription = "Ana sayfa (uzun bas: ara)", tint = accent)
            }
        }
        IconButton(
            onClick = onBookmarks,
            modifier = Modifier.tvFocusRing(isTv, RoundedCornerShape(24.dp))
        ) {
            Icon(Icons.Default.Bookmarks, contentDescription = "Yer imleri", tint = accent)
        }
        if (isTv) {
            IconButton(
                onClick = onTabs,
                modifier = Modifier.tvFocusRing(true, RoundedCornerShape(24.dp))
            ) {
                Box(
                    Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(accent.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (tabCount > 99) "99+" else "$tabCount",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                }
            }
            IconButton(
                onClick = onMenu,
                modifier = Modifier.tvFocusRing(true, RoundedCornerShape(24.dp))
            ) {
                Icon(Icons.Default.MoreVert, contentDescription = "Araçlar", tint = accent)
            }
            IconButton(
                onClick = onSettings,
                modifier = Modifier.tvFocusRing(true, RoundedCornerShape(24.dp))
            ) {
                Icon(Icons.Default.Settings, contentDescription = "Ayarlar", tint = accent)
            }
        } else {
            Box(
                Modifier
                    .size(48.dp)
                    .combinedClickable(onClick = onTabs, onLongClick = onTabsLong),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(accent.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (tabCount > 99) "99+" else "$tabCount",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                }
            }
            Box(
                Modifier
                    .size(48.dp)
                    .combinedClickable(onClick = onMenu, onLongClick = onMenuLong),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.MoreVert, contentDescription = "Menü (uzun bas: ayarlar)", tint = accent)
            }
        }
    }
}

@Composable
internal fun BookmarkStrip(items: List<BookmarkEntity>, onOpen: (BookmarkEntity) -> Unit) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items(items.take(24), key = { it.id }) { bookmark ->
            TextButton(onClick = { onOpen(bookmark) }) {
                Text(
                    bookmark.title.ifBlank { UrlUtils.displayHost(bookmark.url) },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 13.sp
                )
            }
        }
    }
}
