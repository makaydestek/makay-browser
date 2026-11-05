package com.makay.browser.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makay.browser.BuildConfig
import com.makay.browser.data.SearchEngine
import com.makay.browser.data.TrackingProtection
import com.makay.browser.ui.theme.MakayPrimary
import com.makay.browser.ui.theme.ThemeMode

@Composable
internal fun SettingsSectionTitle(text: String) {
    Text(
        text,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        color = MakayPrimary,
        modifier = Modifier.padding(top = 16.dp, bottom = 6.dp)
    )
}

@Composable
internal fun SettingsNavRow(
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp)
    ) {
        Text(title, fontWeight = FontWeight.Medium, fontSize = 16.sp)
        if (!subtitle.isNullOrBlank()) {
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
}

@Composable
internal fun SettingsSheet(
    themeMode: ThemeMode,
    searchEngine: SearchEngine,
    homePage: String,
    quickAccessHome: Boolean,
    bookmarkBar: Boolean,
    trackingProtection: TrackingProtection,
    safeBrowsing: Boolean,
    videoAssist: Boolean,
    videoAutoplayDelaySec: Int,
    forceDark: Boolean,
    dataSaver: Boolean,
    textZoom: Int,
    blockPopups: Boolean,
    vpnEnabled: Boolean,
    accountEmail: String,
    updateChecking: Boolean,
    updateDownloading: Boolean,
    updateMessage: String?,
    updateError: Boolean,
    isDefaultBrowser: Boolean,
    onTheme: (ThemeMode) -> Unit,
    onEngine: (SearchEngine) -> Unit,
    onHomePage: (String) -> Unit,
    onGoHome: () -> Unit,
    onQuickAccessHome: (Boolean) -> Unit,
    onBookmarkBar: (Boolean) -> Unit,
    onEditMenu: () -> Unit,
    onTracking: (TrackingProtection) -> Unit,
    onSafe: (Boolean) -> Unit,
    onVideo: (Boolean) -> Unit,
    onVideoAutoplayDelay: (Int) -> Unit,
    onDark: (Boolean) -> Unit,
    onData: (Boolean) -> Unit,
    onTextZoom: (Int) -> Unit,
    onBlockPopups: (Boolean) -> Unit,
    onOpenAccount: () -> Unit,
    onOpenExt: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onCheckUpdate: () -> Unit,
    onOpenGithub: () -> Unit,
    onOpenReleases: () -> Unit,
    onSetDefaultBrowser: () -> Unit,
    onClearData: () -> Unit,
    onSetSecretPin: () -> Unit,
    onScanQr: () -> Unit,
    onOpenPasswords: () -> Unit,
    onOpenVpn: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenVideoPip: () -> Unit
) {
    var homeDraft by remember(homePage) { mutableStateOf(homePage) }
    var showHomeEditor by remember { mutableStateOf(false) }

    if (showHomeEditor) {
        AlertDialog(
            onDismissRequest = { showHomeEditor = false },
            title = { Text("Başlangıç sayfası") },
            text = {
                OutlinedTextField(
                    value = homeDraft,
                    onValueChange = { homeDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("URL") },
                    placeholder = { Text("https://www.google.com/") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onHomePage(homeDraft)
                    showHomeEditor = false
                }) { Text("Kaydet") }
            },
            dismissButton = {
                TextButton(onClick = {
                    homeDraft = "https://www.google.com/"
                    onHomePage(homeDraft)
                    showHomeEditor = false
                }) { Text("Google") }
            }
        )
    }

    // Samsung Internet tarzı: bölümlü liste
    LazyColumn(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        item {
            Text("Ayarlar", fontWeight = FontWeight.Bold, fontSize = 24.sp)
        }

        item { SettingsSectionTitle("Ana sayfa") }
        item {
            SettingsNavRow(
                "Ana sayfa adresi",
                homePage
            ) { showHomeEditor = true }
        }
        item {
            SettingsNavRow(
                "Ana sayfaya git",
                "Ev (⌂) düğmesi de aynı adresi açar"
            ) { onGoHome() }
        }
        item {
            SwitchRow("Hızlı erişim ana sayfası", quickAccessHome, onQuickAccessHome)
        }
        item {
            Text(
                if (quickAccessHome) {
                    "Ev düğmesi boş hızlı erişim ızgarasını açar. Kayıtlı adres durur; anahtarı kapatınca yeniden yüklenir."
                } else {
                    "Ev düğmesi kayıtlı adresi açar. Uygulama kapanınca sekmeler temizlenir."
                },
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }
        item { SwitchRow("Yer imi çubuğu", bookmarkBar, onBookmarkBar) }

        item { SettingsSectionTitle("Temel") }
        item {
            SettingsNavRow(
                "Arama motoru",
                searchEngine.label
            ) {
                val next = SearchEngine.entries.let { e ->
                    e[(e.indexOf(searchEngine) + 1) % e.size]
                }
                onEngine(next)
            }
        }
        item {
            SettingsNavRow(
                "Tema",
                when (themeMode) {
                    ThemeMode.SYSTEM -> "Sistem"
                    ThemeMode.LIGHT -> "Açık"
                    ThemeMode.DARK -> "Koyu"
                }
            ) {
                val next = ThemeMode.entries.let { e ->
                    e[(e.indexOf(themeMode) + 1) % e.size]
                }
                onTheme(next)
            }
        }
        item {
            SettingsNavRow(
                "Varsayılan tarayıcı",
                if (isDefaultBrowser) "Makay Browser" else "Ayarla"
            ) { onSetDefaultBrowser() }
        }

        item { SettingsSectionTitle("Gizlilik ve güvenlik") }
        item {
            Text("Akıllı izleme engelleme", fontWeight = FontWeight.Medium)
            TrackingLevelPicker(trackingProtection, onTracking)
        }
        item { SwitchRow("Korumalı tarama", safeBrowsing, onSafe) }
        item { SwitchRow("Açılır pencereleri engelle", blockPopups, onBlockPopups) }
        item { SettingsNavRow("Gizlilik panosu", "Engellenenler") { onOpenPrivacy() } }
        item { SettingsNavRow("Tarama verilerini temizle") { onClearData() } }
        item { SettingsNavRow("Şifreler", "Yalnızca bu cihaz · otomatik öner") { onOpenPasswords() } }
        item { SettingsNavRow("Gizli mod PIN") { onSetSecretPin() } }
        item {
            SettingsNavRow(
                "WireGuard VPN",
                if (vpnEnabled) "Açık" else "Kapalı / yapılandır"
            ) { onOpenVpn() }
        }

        item { SettingsSectionTitle("Kullanışlı özellikler") }
        item { SettingsNavRow("Araçları düzenle", "Sıra ve görünürlük") { onEditMenu() } }
        item {
            Column(Modifier.padding(vertical = 8.dp)) {
                Text("Metin boyutu %$textZoom", fontWeight = FontWeight.Medium)
                Slider(
                    value = textZoom.toFloat(),
                    onValueChange = { onTextZoom(it.toInt()) },
                    valueRange = 50f..200f,
                    steps = 14
                )
            }
        }
        item {
            SwitchRow(
                "Video asistanı",
                videoAssist,
                onVideo
            )
        }
        item {
            Text(
                "Açıkken yalnızca sayfada video varsa ▶ düğmesi görünür.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        item {
            Column(Modifier.padding(vertical = 8.dp)) {
                Text(
                    if (videoAutoplayDelaySec == 0) {
                        "Video otomatik oynatma: Kapalı (yalnızca dokununca)"
                    } else {
                        "Video otomatik oynatma: ${videoAutoplayDelaySec} sn sonra"
                    },
                    fontWeight = FontWeight.Medium
                )
                Text(
                    "Kaydırırken videolar hemen oynamaz; üzerinde bu kadar bekleyince başlar.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                )
                Slider(
                    value = videoAutoplayDelaySec.toFloat(),
                    onValueChange = { onVideoAutoplayDelay(it.toInt()) },
                    valueRange = 0f..5f,
                    steps = 4
                )
            }
        }
        item { SwitchRow("Koyu tema zorla", forceDark, onDark) }
        item { SwitchRow("Veri tasarrufu", dataSaver, onData) }
        item { SettingsNavRow("QR kod tara") { onScanQr() } }
        item { SettingsNavRow("Eklentiler") { onOpenExt() } }

        item { SettingsSectionTitle("Laboratuvar / hesap") }
        item {
            SettingsNavRow(
                "Makay hesap",
                accountEmail.ifBlank { "Beklemede — yerel yedek" }
            ) { onOpenAccount() }
        }

        item {
            Button(
                onClick = onCheckUpdate,
                enabled = !updateChecking && !updateDownloading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(top = 8.dp)
            ) {
                Text(
                    when {
                        updateChecking -> "Kontrol ediliyor…"
                        updateDownloading -> "İndiriliyor…"
                        else -> "🔄 Güncelleme kontrol et"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
        item {
            if (!updateMessage.isNullOrBlank()) {
                Text(
                    updateMessage,
                    fontSize = 12.sp,
                    color = if (updateError) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            Text(
                "ℹ️ Hakkında",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)
            )
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "Makay Browser",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Sürüm: ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Geliştirici",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Bu uygulamanın tasarımı ve geliştirmesi Murat AKAY tarafından yapılmıştır.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "© 2026 Tüm hakları saklıdır. Sideload / yerel dağıtım için hazırlanmıştır.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item { SettingsNavRow("Gizlilik politikası") { onOpenPrivacyPolicy() } }
        item { SettingsNavRow("GitHub Releases") { onOpenReleases() } }
        item { SettingsNavRow("Kaynak depo", BuildConfig.UPDATE_GITHUB_URL) { onOpenGithub() } }
        item { Spacer(Modifier.height(28.dp)) }
    }
}

@Composable
internal fun TrackingLevelPicker(
    level: TrackingProtection,
    onSelect: (TrackingProtection) -> Unit
) {
    Row(
        Modifier
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TrackingProtection.entries.forEach { item ->
            FilterChip(
                selected = level == item,
                onClick = { onSelect(item) },
                label = { Text(item.label) }
            )
        }
    }
    Text(
        level.summary,
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}
