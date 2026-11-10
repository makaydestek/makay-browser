package com.makay.browser.ui

import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makay.browser.browser.UrlUtils
import com.makay.browser.data.db.BookmarkEntity
import com.makay.browser.ui.theme.MakayPrimary
import com.makay.browser.ui.tv.tvFocusRing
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
    focusRequester: FocusRequester,
    forceEditToken: Long = 0L,
    onEditingChange: (Boolean) -> Unit = {},
    onAddress: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onReload: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenSiteInfo: () -> Unit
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
    val displayValue = when {
        editing -> uiAddress
        pageUrl.isBlank() -> uiAddress
        else -> UrlUtils.displayForOmnibox(pageUrl).ifBlank { uiAddress }
    }
    val barBg = if (secret) Color(0xFF2C1A3A) else MaterialTheme.colorScheme.surface
    val accent = if (secret) Color(0xFFBF5AF2) else MakayPrimary
    val showEditor = !isTv || tvArmed

    fun beginEditSelectAll() {
        val full = pageUrl.ifBlank { uiAddress }
        editing = true
        onAddress(full)
        fieldValue = TextFieldValue(
            text = full,
            selection = TextRange(0, full.length)
        )
        onEditingChange(true)
    }

    fun finishEditAndHideKeyboard(submitText: String? = null) {
        if (submitText != null) onSubmit(submitText)
        editing = false
        if (isTv) tvArmed = false
        keyboard?.hide()
        focusManager.clearFocus(force = true)
        onEditingChange(false)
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

    Column(
        Modifier
            .fillMaxWidth()
            .background(barBg)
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
                    IconButton(onClick = onReload, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Refresh, contentDescription = "Yenile", modifier = Modifier.size(20.dp))
                    }
                }
            } else {
                OutlinedTextField(
                    value = if (editing) fieldValue else TextFieldValue(displayValue),
                    onValueChange = {
                        editing = true
                        fieldValue = it
                        onAddress(it.text)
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
