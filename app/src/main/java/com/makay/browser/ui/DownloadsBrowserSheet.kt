package com.makay.browser.ui

import android.content.Intent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makay.browser.browser.BrowserViewModel
import com.makay.browser.data.db.DownloadEntity

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DownloadsBrowserSheet(
    viewModel: BrowserViewModel,
    downloads: List<DownloadEntity>
) {
    val context = LocalContext.current
    var selectionMode by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var pendingSingle by remember { mutableStateOf<DownloadEntity?>(null) }

    androidx.activity.compose.BackHandler(selectionMode) {
        selectionMode = false
        selected = emptySet()
    }

    fun toggle(id: Long) {
        selected = if (id in selected) selected - id else selected + id
        if (selected.isEmpty()) selectionMode = false
    }

    fun enterSelect(id: Long) {
        selectionMode = true
        selected = selected + id
    }

    Column(Modifier.padding(16.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (selectionMode) "${selected.size} seçili" else "İndirmeler",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
            Row {
                if (selectionMode) {
                    IconButton(onClick = {
                        selectionMode = false
                        selected = emptySet()
                    }) {
                        Icon(Icons.Default.Close, contentDescription = "Seçimi kapat")
                    }
                    IconButton(
                        onClick = { if (selected.isNotEmpty()) confirmDelete = true },
                        enabled = selected.isNotEmpty()
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Sil")
                    }
                } else if (downloads.isNotEmpty()) {
                    TextButton(onClick = viewModel::openDownloadsFolder) { Text("Klasörü aç") }
                    TextButton(onClick = {
                        selectionMode = true
                        selected = emptySet()
                    }) { Text("Seç") }
                }
            }
        }

        Text(
            "Basılı tutarak çoklu seçim yapabilirsiniz. Silinen dosyalar listeden ve cihaz depolamasından kaldırılır.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        if (downloads.isEmpty()) {
            Text("Henüz indirme yok", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        LazyColumn {
            items(downloads, key = { it.id }) { d ->
                val checked = d.id in selected
                Row(
                    Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = {
                                when {
                                    selectionMode -> toggle(d.id)
                                    d.status.startsWith("completed:") -> viewModel.openDownload(d)
                                    else -> viewModel.snackMessage(com.makay.browser.browser.DownloadPolicy.label(d.status))
                                }
                            },
                            onLongClick = {
                                if (!selectionMode) enterSelect(d.id)
                                else toggle(d.id)
                            }
                        )
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (selectionMode) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { toggle(d.id) }
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            d.fileName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            com.makay.browser.browser.DownloadPolicy.label(d.status),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!selectionMode) {
                        IconButton(onClick = {
                            val send = viewModel.shareDownload(d)
                            if (send != null) {
                                context.startActivity(Intent.createChooser(send, "Paylaş"))
                            } else {
                                viewModel.snackMessage("Dosya henüz paylaşılamıyor")
                            }
                        }) {
                            Icon(Icons.Default.Share, contentDescription = "Paylaş")
                        }
                        TextButton(onClick = { pendingSingle = d }) { Text("Sil") }
                    }
                }
                HorizontalDivider()
            }
        }
    }

    if (confirmDelete || pendingSingle != null) {
        val count = if (pendingSingle != null) 1 else selected.size
        AlertDialog(
            onDismissRequest = {
                confirmDelete = false
                pendingSingle = null
            },
            title = { Text("Dosyaları sil") },
            text = {
                Text(
                    "$count indirme hem listeden hem cihaz depolamasından (İndirilenler klasörü) kalıcı olarak silinecek. Bu işlem geri alınamaz."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val items = pendingSingle?.let { listOf(it) }
                        ?: downloads.filter { it.id in selected }
                    viewModel.deleteDownloadsFromDevice(items)
                    confirmDelete = false
                    pendingSingle = null
                    selectionMode = false
                    selected = emptySet()
                }) { Text("Sil") }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    pendingSingle = null
                }) { Text("Vazgeç") }
            }
        )
    }
}
