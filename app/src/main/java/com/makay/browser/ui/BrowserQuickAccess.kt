package com.makay.browser.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makay.browser.browser.UrlUtils
import com.makay.browser.data.db.QuickAccessEntity
import com.makay.browser.ui.theme.MakayPrimary
import com.makay.browser.ui.tv.tvFocusRing
import com.makay.browser.util.isLeanbackTv
import kotlin.math.abs

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun QuickAccessHome(
    items: List<com.makay.browser.data.db.QuickAccessEntity>,
    secret: Boolean,
    ads: Long,
    trackers: Long,
    onOpen: (QuickAccessEntity) -> Unit,
    onSearch: (String) -> Unit,
    onPin: (QuickAccessEntity) -> Unit = {},
    onDelete: (QuickAccessEntity) -> Unit = {},
    onAdd: (String, String) -> Unit = { _, _ -> },
    onUpdate: (QuickAccessEntity, String, String) -> Unit = { _, _, _ -> },
    onMove: (QuickAccessEntity, Int) -> Unit = { _, _ -> }
) {
    var q by remember { mutableStateOf("") }
    var actionsFor by remember { mutableStateOf<QuickAccessEntity?>(null) }
    var editor by remember { mutableStateOf<QuickAccessEntity?>(null) }
    var adding by remember { mutableStateOf(false) }
    var draftTitle by remember { mutableStateOf("") }
    var draftUrl by remember { mutableStateOf("") }
    val isTv = LocalContext.current.isLeanbackTv()
    val keyboard = LocalSoftwareKeyboardController.current
    var searchArmed by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }

    androidx.compose.runtime.LaunchedEffect(searchArmed) {
        if (isTv && searchArmed) {
            kotlinx.coroutines.delay(60)
            runCatching { searchFocusRequester.requestFocus() }
            keyboard?.show()
        }
    }
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(28.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppBrandLogo(size = 40.dp, corner = 10.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    if (secret) "Gizli mod" else "Makay Browser",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Text(
                    if (isTv) "Kumanda ile gezinin · Ara için OK" else "Adres yazın veya arayın",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        if (isTv && !searchArmed) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .focusRequester(searchFocusRequester)
                    .tvFocusRing(true, RoundedCornerShape(28.dp))
                    .clickable { searchArmed = true }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Icon(Icons.Default.Search, null, tint = MakayPrimary)
                Spacer(Modifier.width(10.dp))
                Text(
                    "Adres veya ara (OK)",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            OutlinedTextField(
                value = q,
                onValueChange = { q = it },
                modifier = Modifier.fillMaxWidth().focusRequester(searchFocusRequester),
                shape = RoundedCornerShape(28.dp),
                placeholder = { Text("Adres veya ara (ör. google.com)") },
                leadingIcon = { Icon(Icons.Default.Language, null, tint = MakayPrimary) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(
                    onGo = {
                        if (q.isNotBlank()) onSearch(q)
                        if (isTv) {
                            searchArmed = false
                            keyboard?.hide()
                        }
                    },
                    onSearch = {
                        if (q.isNotBlank()) onSearch(q)
                        if (isTv) {
                            searchArmed = false
                            keyboard?.hide()
                        }
                    },
                    onDone = {
                        if (q.isNotBlank()) onSearch(q)
                        if (isTv) {
                            searchArmed = false
                            keyboard?.hide()
                        }
                    }
                ),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
        Spacer(Modifier.height(16.dp))
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            )
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("Gizlilik raporu", fontWeight = FontWeight.SemiBold)
                Text(
                    "$ads reklam · $trackers izleyici engellendi",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Hızlı erişim", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            TextButton(onClick = {
                draftTitle = ""
                draftUrl = ""
                adding = true
            }) { Text("Ekle") }
        }
        Spacer(Modifier.height(10.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(items, key = { it.id }) { item ->
                Column(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .combinedClickable(
                            onClick = { onOpen(item) },
                            onLongClick = { actionsFor = item }
                        )
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MakayPrimary.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            UrlUtils.faviconLetter(item.title, item.url),
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = MakayPrimary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (item.pinned) "📌 ${item.title}" else item.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 11.sp
                    )
                }
            }
        }
        Text(
            "Uzun bas: sabitle, sırala, düzenle veya kaldır",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
    }

    actionsFor?.let { item ->
        AlertDialog(
            onDismissRequest = { actionsFor = null },
            title = { Text(item.title) },
            text = { Text(item.url, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            confirmButton = {},
            dismissButton = {
                Column {
                    TextButton(onClick = { onPin(item); actionsFor = null }) {
                        Text(if (item.pinned) "Sabitlemeyi kaldır" else "Sabitle")
                    }
                    TextButton(onClick = { onMove(item, -1); actionsFor = null }) { Text("Yukarı") }
                    TextButton(onClick = { onMove(item, 1); actionsFor = null }) { Text("Aşağı") }
                    TextButton(onClick = {
                        draftTitle = item.title
                        draftUrl = item.url
                        editor = item
                        actionsFor = null
                    }) { Text("Düzenle") }
                    TextButton(onClick = { onDelete(item); actionsFor = null }) { Text("Kaldır") }
                    TextButton(onClick = { actionsFor = null }) { Text("Kapat") }
                }
            }
        )
    }

    if (adding || editor != null) {
        AlertDialog(
            onDismissRequest = { adding = false; editor = null },
            title = { Text(if (editor != null) "Hızlı erişimi düzenle" else "Hızlı erişim ekle") },
            text = {
                Column {
                    OutlinedTextField(
                        value = draftTitle,
                        onValueChange = { draftTitle = it },
                        label = { Text("Ad") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draftUrl,
                        onValueChange = { draftUrl = it },
                        label = { Text("Adres") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val editing = editor
                    if (editing != null) onUpdate(editing, draftTitle, draftUrl)
                    else onAdd(draftTitle, draftUrl)
                    adding = false
                    editor = null
                }) { Text("Kaydet") }
            },
            dismissButton = {
                TextButton(onClick = { adding = false; editor = null }) { Text("İptal") }
            }
        )
    }
}
