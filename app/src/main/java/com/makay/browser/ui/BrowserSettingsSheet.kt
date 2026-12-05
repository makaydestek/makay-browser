package com.makay.browser.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makay.browser.BuildConfig
import com.makay.browser.data.SearchEngine
import com.makay.browser.data.TrackingProtection
import com.makay.browser.ui.theme.MakayPrimary
import com.makay.browser.ui.theme.ThemeMode
import com.makay.browser.ui.tv.tvFocusRing
import com.makay.browser.util.MakayEcosystemHelper
import com.makay.browser.util.isLeanbackTv

// Geçici olarak ayarlardaki ekosistem alanını gizle; gerekince true yapılabilir.
private const val SHOW_INSTALLED_MAKAY_APPS = false

@Composable
internal fun SettingsSectionTitle(text: String) {
    Text(
        text,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        color = MakayPrimary,
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
    )
}

@Composable
private fun SettingsGroupCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), content = content)
    }
}

@Composable
internal fun SettingsNavRow(
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    val isTv = LocalContext.current.isLeanbackTv()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .tvFocusRing(isTv, RoundedCornerShape(10.dp))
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
    adBlocking: Boolean,
    customAdFilters: Set<String>,
    safeBrowsing: Boolean,
    videoAssist: Boolean,
    videoAutoplayDelaySec: Int,
    forceDark: Boolean,
    dataSaver: Boolean,
    scrollButtons: Boolean,
    textZoom: Int,
    blockPopups: Boolean,
    vpnEnabled: Boolean,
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
    onAdBlocking: (Boolean) -> Unit,
    onCustomAdFilters: (Collection<String>) -> Unit,
    onSafe: (Boolean) -> Unit,
    onVideo: (Boolean) -> Unit,
    onVideoAutoplayDelay: (Int) -> Unit,
    onDark: (Boolean) -> Unit,
    onData: (Boolean) -> Unit,
    onScrollButtons: (Boolean) -> Unit,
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
    var showAdFilterEditor by remember { mutableStateOf(false) }
    var adFilterDraft by remember(customAdFilters) {
        mutableStateOf(customAdFilters.sorted().joinToString("\n"))
    }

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

    if (showAdFilterEditor) {
        AlertDialog(
            onDismissRequest = { showAdFilterEditor = false },
            title = { Text("Özel reklam filtreleri") },
            text = {
                Column {
                    Text(
                        "Reklam bağlantısında veya reklam alanı metninde geçen kelime, marka ya da kodu yazın. Her satıra bir ifade veya virgülle ayırarak birden çok ifade ekleyin. Eşleşme büyük/küçük harfe duyarsızdır; *B20* gibi yıldızlar isteğe bağlıdır.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    OutlinedTextField(
                        value = adFilterDraft,
                        onValueChange = { adFilterDraft = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 4,
                        maxLines = 8,
                        label = { Text("Kelime veya kodlar") },
                        placeholder = { Text("B20\nB21\nBahis markası") }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onCustomAdFilters(adFilterDraft.split(',', ';', '\n', '\r'))
                    showAdFilterEditor = false
                }) { Text("Kaydet") }
            },
            dismissButton = {
                TextButton(onClick = { showAdFilterEditor = false }) { Text("İptal") }
            }
        )
    }

    val context = LocalContext.current
    val webViewPackage = remember { android.webkit.WebView.getCurrentWebViewPackage() }
    val makayApps = remember {
        if (SHOW_INSTALLED_MAKAY_APPS) MakayEcosystemHelper.installedApps(context)
        else emptyList()
    }

    LazyColumn(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        item {
            Text("Ayarlar", fontWeight = FontWeight.Bold, fontSize = 24.sp)
        }

        item { SettingsSectionTitle("Ana sayfa") }
        item {
            SettingsGroupCard {
                SettingsNavRow("Ana sayfa adresi", homePage) { showHomeEditor = true }
                SettingsNavRow(
                    "Ana sayfaya git",
                    "Ev (⌂) düğmesi de aynı adresi açar"
                ) { onGoHome() }
                SwitchRow("Hızlı erişim ana sayfası", quickAccessHome, onQuickAccessHome)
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
                SwitchRow("Yer imi çubuğu", bookmarkBar, onBookmarkBar)
            }
        }

        item { SettingsSectionTitle("Temel") }
        item {
            SettingsGroupCard {
                SettingsNavRow("Arama motoru", searchEngine.label) {
                    val next = SearchEngine.entries.let { e ->
                        e[(e.indexOf(searchEngine) + 1) % e.size]
                    }
                    onEngine(next)
                }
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
                SettingsNavRow(
                    "Varsayılan tarayıcı",
                    if (isDefaultBrowser) "Makay Browser" else "Ayarla"
                ) { onSetDefaultBrowser() }
            }
        }

        item { SettingsSectionTitle("Tarayıcı bileşeni") }
        item {
            SettingsGroupCard {
                val webViewLabel = webViewPackage?.let { "${it.packageName} · ${it.versionName}" }
                    ?: "Android sistem bileşeni"
                SettingsNavRow("WebView sürümü", webViewLabel) {
                    val packageName = webViewPackage?.packageName ?: return@SettingsNavRow
                    val market = android.content.Intent(
                        android.content.Intent.ACTION_VIEW,
                        android.net.Uri.parse("market://details?id=$packageName")
                    )
                    runCatching { context.startActivity(market) }.onFailure {
                        context.startActivity(android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse("https://play.google.com/store/apps/details?id=$packageName")
                        ))
                    }
                }
                Text(
                    "Sayfa uyumluluğu Android System WebView güncellemelerine bağlıdır. Güncel tutmak bazı görüntüleme ve güvenlik sorunlarını çözebilir.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
        }

        item { SettingsSectionTitle("Gizlilik ve güvenlik") }
        item {
            SettingsGroupCard {
                SwitchRow("Reklam engelleme", adBlocking, onAdBlocking)
                SettingsNavRow(
                    "Özel reklam filtreleri",
                    if (customAdFilters.isEmpty()) "Kelime, marka veya kod ekle"
                    else "${customAdFilters.size} ifade etkin"
                ) {
                    adFilterDraft = customAdFilters.sorted().joinToString("\n")
                    showAdFilterEditor = true
                }
                Text(
                    "Akıllı izleme engelleme",
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 8.dp)
                )
                TrackingLevelPicker(trackingProtection, onTracking)
                SwitchRow("Korumalı tarama", safeBrowsing, onSafe)
                SwitchRow("Açılır pencereleri engelle", blockPopups, onBlockPopups)
                SettingsNavRow("Gizlilik panosu", "Engellenenler") { onOpenPrivacy() }
                SettingsNavRow("Tarama verilerini temizle") { onClearData() }
                SettingsNavRow("Şifreler", "Yalnızca bu cihaz · otomatik öner") { onOpenPasswords() }
                SettingsNavRow("Gizli mod PIN") { onSetSecretPin() }
                SettingsNavRow(
                    "WireGuard VPN",
                    if (vpnEnabled) "Açık" else "Kapalı / yapılandır"
                ) { onOpenVpn() }
            }
        }

        item { SettingsSectionTitle("Kullanışlı özellikler") }
        item {
            SettingsGroupCard {
                SettingsNavRow("Araçları düzenle", "Sıra ve görünürlük") { onEditMenu() }
                Column(Modifier.padding(vertical = 8.dp)) {
                    Text("Metin boyutu %$textZoom", fontWeight = FontWeight.Medium)
                    Slider(
                        value = textZoom.toFloat(),
                        onValueChange = { onTextZoom(it.toInt()) },
                        valueRange = 50f..200f,
                        steps = 14
                    )
                }
                SwitchRow("Video asistanı", videoAssist, onVideo)
                Text(
                    "Açıkken yalnızca sayfada video varsa ▶ düğmesi görünür.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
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
                SwitchRow("Koyu tema zorla", forceDark, onDark)
                SwitchRow("Veri tasarrufu", dataSaver, onData)
                SwitchRow("Yukarı / aşağı kaydırma düğmeleri", scrollButtons, onScrollButtons)
                Text(
                    "Açıkken sayfada aşağı kaydırınca sağ altta yukarı ve aşağı düğmeleri görünür.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                SettingsNavRow("QR kod tara") { onScanQr() }
                SettingsNavRow("Eklentiler") { onOpenExt() }
            }
        }

        item { SettingsSectionTitle("Hesap ve güncelleme") }
        item {
            SettingsGroupCard {
                SettingsNavRow(
                    "Makay hesap",
                    "Yerel yedek · bulut senkronu yok"
                ) { onOpenAccount() }
            }
        }
        item {
            Button(
                onClick = onCheckUpdate,
                enabled = !updateChecking && !updateDownloading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(top = 12.dp)
            ) {
                Text(
                    when {
                        updateChecking -> "Kontrol ediliyor…"
                        updateDownloading -> "İndiriliyor…"
                        else -> "Güncelleme kontrol et"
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
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }

        if (SHOW_INSTALLED_MAKAY_APPS && makayApps.isNotEmpty()) {
            item { SettingsSectionTitle("Makay uygulamaları") }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "Bu cihazda yüklü Makay uygulamaları:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        makayApps.forEach { app ->
                            TextButton(
                                onClick = {
                                    MakayEcosystemHelper.openApp(context, app.packageName)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(app.label) }
                        }
                    }
                }
            }
        }

        item {
            Text(
                "ℹ️ Hakkında",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
            )
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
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
        item {
            SettingsGroupCard {
                SettingsNavRow("Gizlilik politikası") { onOpenPrivacyPolicy() }
                SettingsNavRow("GitHub Releases") { onOpenReleases() }
                SettingsNavRow("Kaynak depo", BuildConfig.UPDATE_GITHUB_URL) { onOpenGithub() }
            }
        }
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
