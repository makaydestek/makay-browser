package com.makay.browser.ui

import android.content.Intent
import android.graphics.drawable.Drawable
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.makay.browser.browser.BrowserViewModel
import com.makay.browser.browser.InstalledBrowserApp
import com.makay.browser.browser.InstalledBrowsers
import com.makay.browser.ui.theme.MakayPrimary

@Composable
fun BookmarkTransferSheet(vm: BrowserViewModel) {
    val context = LocalContext.current
    var modeImport by remember { mutableStateOf(true) }
    var preserveFolders by remember { mutableStateOf(true) }
    var flatFolder by remember { mutableStateOf("Genel") }
    var selectedBrowser by remember { mutableStateOf<InstalledBrowserApp?>(null) }
    var browsers by remember { mutableStateOf<List<InstalledBrowserApp>>(emptyList()) }
    var pendingExportHtml by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        browsers = InstalledBrowsers.list(context)
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        vm.importBookmarksFromUri(
            uri = uri,
            preserveFolders = preserveFolders,
            targetFolder = if (preserveFolders) "Genel" else flatFolder.trim().ifBlank { "Genel" }
        )
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/html")
    ) { uri: Uri? ->
        val html = pendingExportHtml
        pendingExportHtml = null
        if (uri == null || html == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(html.toByteArray(Charsets.UTF_8))
            }
            vm.snackMessage("Yer imleri dışa aktarıldı")
        }.onFailure {
            vm.snackMessage("Dışa aktarma başarısız")
        }
    }

    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.openSheet(com.makay.browser.browser.BrowserSheet.Bookmarks) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
            }
            Text("Yer imi aktarımı", fontWeight = FontWeight.Bold, fontSize = 20.sp)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = modeImport,
                onClick = { modeImport = true },
                label = { Text("İçe aktar") },
                leadingIcon = { Icon(Icons.Default.Download, null, Modifier.size(18.dp)) }
            )
            FilterChip(
                selected = !modeImport,
                onClick = { modeImport = false },
                label = { Text("Dışa aktar") },
                leadingIcon = { Icon(Icons.Default.Upload, null, Modifier.size(18.dp)) }
            )
        }
        Spacer(Modifier.height(12.dp))
        Text("Aktarım biçimi", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = preserveFolders,
                onClick = { preserveFolders = true },
                label = { Text("Klasör bazlı") },
                leadingIcon = { Icon(Icons.Default.Folder, null, Modifier.size(18.dp)) }
            )
            FilterChip(
                selected = !preserveFolders,
                onClick = { preserveFolders = false },
                label = { Text("Düz aktarım") }
            )
        }
        Text(
            if (preserveFolders) {
                if (modeImport) "HTML içindeki klasör yapısı korunur."
                else "Yer imleri klasörleriyle birlikte HTML olarak kaydedilir."
            } else {
                if (modeImport) "Tüm yer imleri tek bir klasöre yazılır."
                else "Klasörler olmadan düz liste olarak kaydedilir."
            },
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )
        if (modeImport && !preserveFolders) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = flatFolder,
                onValueChange = { flatFolder = it },
                label = { Text("Hedef klasör") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
        }

        Spacer(Modifier.height(16.dp))
        if (modeImport) {
            Text("Kurulu tarayıcılar", fontWeight = FontWeight.SemiBold)
            Text(
                "Kaynak tarayıcıyı seçin, HTML dışa aktarın, ardından dosyayı seçin. Android diğer uygulamaların yer imi veritabanına doğrudan erişime izin vermez.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
            )
            if (browsers.isEmpty()) {
                Text(
                    "Başka tarayıcı bulunamadı. Yine de bir HTML yer imi dosyası seçebilirsiniz.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            }
            LazyColumn(Modifier.heightIn(max = 320.dp)) {
                items(browsers, key = { it.packageName }) { browser ->
                    BrowserRow(
                        browser = browser,
                        selected = selectedBrowser?.packageName == browser.packageName,
                        onClick = { selectedBrowser = browser }
                    )
                    HorizontalDivider()
                }
            }
            selectedBrowser?.let { b ->
                Spacer(Modifier.height(8.dp))
                Text(b.exportHint, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (b.canLaunch) {
                        TextButton(onClick = { InstalledBrowsers.launch(context, b.packageName) }) {
                            Text("Tarayıcıyı aç")
                        }
                    }
                    TextButton(
                        onClick = {
                            if (!preserveFolders && flatFolder.isBlank()) {
                                flatFolder = b.label
                            }
                            importLauncher.launch(arrayOf("text/html", "text/*", "application/octet-stream"))
                        }
                    ) { Text("HTML seç ve aktar") }
                }
            }
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = {
                    importLauncher.launch(arrayOf("text/html", "text/*", "application/octet-stream"))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("HTML dosyasından içe aktar")
            }
        } else {
            Text(
                "Makay Browser yer imlerini Netscape HTML formatında kaydeder. Diğer tarayıcılarda «Yer imlerini içe aktar» ile açabilirsiniz.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            TextButton(
                onClick = {
                    vm.buildBookmarkExportHtml(preserveFolders) { html ->
                        if (html == null) return@buildBookmarkExportHtml
                        pendingExportHtml = html
                        exportLauncher.launch("makay-bookmarks.html")
                    }
                }
            ) {
                Text("HTML olarak kaydet")
            }
            TextButton(
                onClick = {
                    vm.buildBookmarkExportHtml(preserveFolders) { html ->
                        if (html == null) return@buildBookmarkExportHtml
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/html"
                            putExtra(Intent.EXTRA_SUBJECT, "Makay Browser yer imleri")
                            putExtra(Intent.EXTRA_TEXT, html)
                        }
                        context.startActivity(Intent.createChooser(send, "Yer imlerini paylaş"))
                    }
                }
            ) {
                Text("Paylaş")
            }
        }
    }
}

@Composable
private fun BrowserRow(
    browser: InstalledBrowserApp,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BrowserIcon(browser.icon)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                browser.label,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MakayPrimary else MaterialTheme.colorScheme.onSurface
            )
            Text(
                browser.packageName,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        if (selected) {
            Text("Seçili", fontSize = 12.sp, color = MakayPrimary)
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
