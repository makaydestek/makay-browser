package com.makay.browser.ui

import android.content.Intent
import android.graphics.drawable.Drawable
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.makay.browser.browser.BookmarkExporter
import com.makay.browser.browser.BrowserViewModel
import com.makay.browser.browser.InstalledBrowserApp
import com.makay.browser.browser.InstalledBrowsers
import com.makay.browser.ui.theme.MakayPrimary

@Composable
fun BookmarkTransferSheet(vm: BrowserViewModel) {
    val context = LocalContext.current
    var preserveFolders by remember { mutableStateOf(true) }
    var showAdvanced by remember { mutableStateOf(false) }
    var browsers by remember { mutableStateOf<List<InstalledBrowserApp>>(emptyList()) }
    var lastBrowserLabel by remember { mutableStateOf("Genel") }
    val busy by vm.bookmarkTransferBusy.collectAsState()
    val needFile by vm.bookmarkTransferNeedFile.collectAsState()
    val transferStatus by vm.bookmarkTransferStatus.collectAsState()

    LaunchedEffect(Unit) {
        browsers = InstalledBrowsers.list(context)
        vm.clearBookmarkTransferStatus()
    }

    fun startImport(uri: Uri?) {
        if (uri == null) return
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        vm.importBookmarksFromUri(
            uri = uri,
            preserveFolders = preserveFolders,
            targetFolder = lastBrowserLabel.ifBlank { "Genel" }
        )
    }

    // OpenDocument: kalıcı izin; bazı OEM’lerde Downloads filtreleri kısıtlı
    val importOpenDoc = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> startImport(uri) }

    // GetContent: Samsung/Chrome İndirilenler için daha güvenilir
    val importGetContent = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> startImport(uri) }

    fun launchFilePicker() {
        // Önce GetContent (*/*) — .txt/.html seçimi Samsung’da daha az takılır
        runCatching { importGetContent.launch("*/*") }
            .onFailure {
                importOpenDoc.launch(
                    arrayOf(
                        "text/html",
                        "text/plain",
                        "text/*",
                        "application/json",
                        "application/octet-stream",
                        "*/*"
                    )
                )
            }
    }

    // Tek tık başarısız olunca bir kez dosya seçici aç
    LaunchedEffect(needFile) {
        val label = needFile ?: return@LaunchedEffect
        if (label.isBlank()) return@LaunchedEffect
        lastBrowserLabel = label
        vm.clearBookmarkTransferNeedFile()
        launchFilePicker()
    }

    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.openSheet(com.makay.browser.browser.BrowserSheet.Bookmarks) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
            }
            Text("Yer imi aktarımı", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Spacer(Modifier.weight(1f))
            if (busy) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            }
        }

        Text(
            "Mobil tarayıcılar arasında masaüstü gibi doğrudan senkron yok. " +
                "Samsung/Chrome/Firefox’tan dışa aktardığınız .html veya .txt dosyasını buradan içe aktarın.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        // —— Dışa aktar (tek tık) ——
        Button(
            onClick = {
                if (busy) return@Button
                vm.exportBookmarksOneTap(preserveFolders) { shareUri, _ ->
                    if (shareUri == null) return@exportBookmarksOneTap
                    val send = BookmarkExporter.shareIntent(context, shareUri)
                    context.startActivity(
                        Intent.createChooser(send, "Yer imlerini tarayıcıya gönder")
                    )
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Share, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Dışa aktar — diğer tarayıcıya gönder")
        }
        Text(
            "İndirilenler’e hem .html hem .txt yazılır; paylaşım menüsü açılır. " +
                "Hedef tarayıcı HTML kabul etmezse .txt ile Makay’a geri aktarabilirsiniz.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
        )

        // —— İçe aktar ——
        Text("Kurulu tarayıcıdan içe aktar", fontWeight = FontWeight.SemiBold)
        Text(
            "Önce doğrudan okumayı dener. Olmazsa Samsung’un .txt / .html dışa aktarımını seçin.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
        )

        if (browsers.isEmpty()) {
            Text(
                "Başka tarayıcı bulunamadı.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp
            )
        }

        LazyColumn(Modifier.heightIn(max = 360.dp)) {
            items(browsers, key = { it.packageName }) { browser ->
                BrowserImportRow(
                    browser = browser,
                    enabled = !busy,
                    onImport = {
                        lastBrowserLabel = browser.label
                        vm.importBookmarksFromBrowser(
                            packageName = browser.packageName,
                            browserLabel = browser.label,
                            preserveFolders = preserveFolders,
                            targetFolder = browser.label
                        )
                    },
                    onSend = {
                        vm.exportBookmarksOneTap(preserveFolders) { shareUri, _ ->
                            if (shareUri == null) return@exportBookmarksOneTap
                            val send = BookmarkExporter.shareIntent(context, shareUri)
                            // Önce doğrudan hedef tarayıcıya; kabul etmezse genel paylaşım
                            val targeted = Intent(send).setPackage(browser.packageName)
                            val launched = runCatching {
                                context.startActivity(targeted)
                                true
                            }.getOrDefault(false)
                            if (!launched) {
                                context.startActivity(
                                    Intent.createChooser(send, "${browser.label} — yer imi gönder")
                                )
                            }
                        }
                    }
                )
                HorizontalDivider()
            }
        }

        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                vm.clearBookmarkTransferNeedFile()
                vm.clearBookmarkTransferStatus()
                launchFilePicker()
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.FileOpen, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Dosyadan içe aktar (.html / .txt / .json)")
        }
        if (!transferStatus.isNullOrBlank()) {
            Text(
                transferStatus.orEmpty(),
                fontSize = 13.sp,
                color = if (transferStatus!!.contains("başarısız", true) ||
                    transferStatus!!.contains("yok", true)
                ) {
                    MaterialTheme.colorScheme.error
                } else {
                    MakayPrimary
                },
                modifier = Modifier.padding(top = 10.dp)
            )
        }
        Text(
            "Samsung/Chrome: İndirilenler’deki .txt veya .html dosyasını seçin. " +
                "Dosya UTF-16 olsa bile okunur. Hâlâ boşsa dosyayı bir metin editöründe açıp " +
                "içinde https:// satırları olduğundan emin olun.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )

        TextButton(onClick = { showAdvanced = !showAdvanced }) {
            Text(if (showAdvanced) "Seçenekleri gizle" else "Klasör seçenekleri")
        }
        if (showAdvanced) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = preserveFolders,
                    onClick = { preserveFolders = true },
                    label = { Text("Klasörleri koru") },
                    leadingIcon = { Icon(Icons.Default.Folder, null, Modifier.size(18.dp)) }
                )
                FilterChip(
                    selected = !preserveFolders,
                    onClick = { preserveFolders = false },
                    label = { Text("Düz aktar") },
                    leadingIcon = { Icon(Icons.Default.Upload, null, Modifier.size(18.dp)) }
                )
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun BrowserImportRow(
    browser: InstalledBrowserApp,
    enabled: Boolean,
    onImport: () -> Unit,
    onSend: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BrowserIcon(browser.icon)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(browser.label, fontWeight = FontWeight.SemiBold)
            Text(
                "Tek dokunuş",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = onSend, enabled = enabled) {
            Text("Gönder")
        }
        Button(
            onClick = onImport,
            enabled = enabled,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = 14.dp,
                vertical = 8.dp
            )
        ) {
            Text("İçe aktar")
        }
    }
}

@Composable
private fun BrowserIcon(drawable: Drawable?) {
    if (drawable == null) {
        Icon(
            Icons.Default.Folder,
            contentDescription = null,
            modifier = Modifier.size(40.dp),
            tint = MakayPrimary
        )
        return
    }
    val bmp = remember(drawable) {
        runCatching { drawable.toBitmap(96, 96) }.getOrNull()
    }
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier.size(40.dp)
        )
    } else {
        Icon(Icons.Default.Folder, null, Modifier.size(40.dp), tint = MakayPrimary)
    }
}
