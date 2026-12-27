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
import androidx.compose.foundation.verticalScroll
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
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp)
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
private fun SettingsNote(text: String) {
    Text(
        text,
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
    )
}

@Composable
private fun SettingsSliderRow(
    title: String,
    note: String?,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp)) {
        Text(title, fontWeight = FontWeight.Medium, fontSize = 16.sp)
        if (!note.isNullOrBlank()) SettingsNote(note)
        Slider(value = value, onValueChange = onChange, valueRange = range, steps = steps)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
}

@Composable
private fun SettingsInfoRow(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontWeight = FontWeight.Medium, fontSize = 16.sp)
        Text(value, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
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
    kidsMode: Boolean,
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
    onKidsMode: (Boolean) -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenVideoPip: () -> Unit
) {
    var homeDraft by remember(homePage) { mutableStateOf(homePage) }
    var showHomeEditor by remember { mutableStateOf(false) }
    var showAdFilterEditor by remember { mutableStateOf(false) }
    var showPermissionsInfo by remember { mutableStateOf(false) }
    val permissionContext = LocalContext.current
    val notificationsEnabled = remember {
        runCatching {
            permissionContext.getSystemService(android.app.NotificationManager::class.java)
                .areNotificationsEnabled()
        }.getOrDefault(true)
    }
    var adFilterDraft by remember(customAdFilters) {
        mutableStateOf(customAdFilters.sorted().joinToString("\n"))
    }

    if (showPermissionsInfo) {
        AlertDialog(
            onDismissRequest = { showPermissionsInfo = false },
            title = { Text("İzinler ve bildirimler") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "İzinler yalnız gerekli olduğunda sorulur. Vermek istemediğiniz bir izin " +
                            "uygulamayı çalışmaktan alıkoymaz.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    val items = listOf(
                        "İnternet" to "Web sayfalarını açmak, güncelleme denetimi ve reklam filtre listelerini indirmek için.",
                        "Bildirimler" to "Yeni sürüm, tamamlanan indirme ve açık VPN bildirimi için. Kapalıysa uygulama içi uyarılar çalışmaya devam eder.",
                        "Kamera" to "QR kod taramak ve yalnız siz izin verirseniz bir sitenin kamera isteği için.",
                        "Mikrofon" to "Yalnızca bir site ses isteyip siz onay verirseniz kullanılır.",
                        "Konum" to "Yalnızca bir site konum isteyip siz onay verirseniz kullanılır.",
                        "Depolama (Android 9 ve altı)" to "İndirilen dosyayı ve yer imi dışa aktarımını İndirilenler klasörüne kaydetmek için. Android 10 ve üzerinde istenmez.",
                        "Biyometrik" to "Yalnızca gizli mod kilidini açmak için.",
                        "VPN" to "Yalnızca siz WireGuard bağlantısını başlatırsanız kullanılır.",
                        "Bilinmeyen uygulama kurulumu" to "Yalnızca SHA-256 ve imzası doğrulanmış güncelleme APK’sını kurmak için istenir."
                    )
                    items.forEach { (name, reason) ->
                        Text(name, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        Text(
                            reason,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPermissionsInfo = false }) { Text("Tamam") }
            },
            dismissButton = {
                TextButton(onClick = {
                    val intent = android.content.Intent(
                        android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
                    ).putExtra(
                        android.provider.Settings.EXTRA_APP_PACKAGE,
                        permissionContext.packageName
                    )
                    runCatching { permissionContext.startActivity(intent) }.onFailure {
                        runCatching {
                            permissionContext.startActivity(
                                android.content.Intent(
                                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    android.net.Uri.parse("package:${permissionContext.packageName}")
                                )
                            )
                        }
                    }
                }) { Text("Bildirim ayarları") }
            }
        )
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

    LazyColumn(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        item {
            Text(
                "Ayarlar",
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }

        // Genel: başlangıç, arama ve varsayılan tarayıcı
        item { SettingsSectionTitle("Genel") }
        item {
            SettingsGroupCard {
                SettingsNavRow("Ana sayfa adresi", homePage) { showHomeEditor = true }
                SettingsNavRow("Ana sayfaya git", "Ev (⌂) düğmesi de aynı adresi açar") {
                    onGoHome()
                }
                SwitchRow("Hızlı erişim ana sayfası", quickAccessHome, onQuickAccessHome)
                SettingsNote(
                    if (quickAccessHome) {
                        "Ev düğmesi boş hızlı erişim ızgarasını açar. Kayıtlı adres durur; anahtarı kapatınca yeniden yüklenir."
                    } else {
                        "Ev düğmesi kayıtlı adresi açar. Uygulama kapanınca sekmeler temizlenir."
                    }
                )
                SettingsNavRow("Arama motoru", searchEngine.label) {
                    val next = SearchEngine.entries.let { e ->
                        e[(e.indexOf(searchEngine) + 1) % e.size]
                    }
                    onEngine(next)
                }
                SettingsNavRow(
                    "Varsayılan tarayıcı",
                    if (isDefaultBrowser) "Makay Browser" else "Ayarla"
                ) { onSetDefaultBrowser() }
            }
        }

        // Görünüm: tema, metin ve sayfa düzeni
        item { SettingsSectionTitle("Görünüm") }
        item {
            SettingsGroupCard {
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
                SwitchRow("Koyu tema zorla", forceDark, onDark)
                SettingsSliderRow(
                    title = "Metin boyutu %$textZoom",
                    note = null,
                    value = textZoom.toFloat(),
                    range = 50f..200f,
                    steps = 14,
                    onChange = { onTextZoom(it.toInt()) }
                )
                SwitchRow("Yer imi çubuğu", bookmarkBar, onBookmarkBar)
                SwitchRow("Yukarı / aşağı kaydırma düğmeleri", scrollButtons, onScrollButtons)
                SettingsNote(
                    "Açıkken sayfada aşağı kaydırınca sağ altta yukarı ve aşağı düğmeleri görünür."
                )
            }
        }

        // Gizlilik ve güvenlik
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
                    modifier = Modifier.padding(top = 12.dp)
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
                SwitchRow("Çocuk modu", kidsMode, onKidsMode)
            }
        }

        // Video ve medya
        item { SettingsSectionTitle("Video ve medya") }
        item {
            SettingsGroupCard {
                SwitchRow("Video asistanı", videoAssist, onVideo)
                SettingsNote("Açıkken yalnızca sayfada video varsa ▶ düğmesi görünür.")
                SettingsSliderRow(
                    title = if (videoAutoplayDelaySec == 0) {
                        "Otomatik oynatma: Kapalı (yalnızca dokununca)"
                    } else {
                        "Otomatik oynatma: $videoAutoplayDelaySec sn sonra"
                    },
                    note = "Kaydırırken videolar hemen oynamaz; üzerinde bu kadar bekleyince başlar.",
                    value = videoAutoplayDelaySec.toFloat(),
                    range = 0f..5f,
                    steps = 4,
                    onChange = { onVideoAutoplayDelay(it.toInt()) }
                )
            }
        }

        // Gelişmiş: performans ve sayfa uyumluluğu
        item { SettingsSectionTitle("Gelişmiş") }
        item {
            SettingsGroupCard {
                SwitchRow("Veri tasarrufu", dataSaver, onData)
                SettingsNavRow(
                    "WebView sürümü",
                    webViewPackage?.let { "${it.packageName} · ${it.versionName}" }
                        ?: "Android sistem bileşeni"
                ) {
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
                SettingsNote(
                    "Sayfa uyumluluğu Android System WebView güncellemelerine bağlıdır. Güncel tutmak bazı görüntüleme ve güvenlik sorunlarını çözebilir."
                )
            }
        }

        // Araçlar
        item { SettingsSectionTitle("Araçlar") }
        item {
            SettingsGroupCard {
                SettingsNavRow("Araçları düzenle", "Menü sırası ve görünürlük") { onEditMenu() }
                SettingsNavRow("QR kod tara") { onScanQr() }
                SettingsNavRow("Eklentiler") { onOpenExt() }
            }
        }

        // Hesap ve güncelleme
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
                    .height(52.dp)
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
                SettingsGroupCard {
                    SettingsNote("Bu cihazda yüklü Makay uygulamaları:")
                    makayApps.forEach { app ->
                        SettingsNavRow(app.label) {
                            MakayEcosystemHelper.openApp(context, app.packageName)
                        }
                    }
                }
            }
        }

        // Hakkında
        item { SettingsSectionTitle("Hakkında") }
        item {
            SettingsGroupCard {
                SettingsInfoRow("Uygulama", "Makay Browser")
                SettingsInfoRow("Sürüm", BuildConfig.VERSION_NAME)
                SettingsInfoRow("Geliştirici", "Murat AKAY")
                SettingsNote(
                    "Bu uygulamanın tasarımı ve geliştirmesi Murat AKAY tarafından yapılmıştır. © 2026 Tüm hakları saklıdır. Sideload / yerel dağıtım için hazırlanmıştır."
                )
            }
        }
        item {
            SettingsGroupCard {
                SettingsNavRow(
                    "İzinler ve bildirimler",
                    if (notificationsEnabled) "Bildirimler açık" else "Bildirimler kapalı"
                ) { showPermissionsInfo = true }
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
