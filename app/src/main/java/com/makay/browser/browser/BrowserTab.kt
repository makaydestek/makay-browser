package com.makay.browser.browser

import java.util.UUID

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Yeni sekme",
    val url: String = "",
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isSecret: Boolean = false,
    val groupId: Long? = null,
    val desktopMode: Boolean = false,
    val readerMode: Boolean = false,
    val faviconUrl: String? = null
)

data class BrowserSession(
    val tabs: List<BrowserTab> = listOf(BrowserTab()),
    val activeTabId: String = tabs.firstOrNull()?.id.orEmpty(),
    val secretMode: Boolean = false
)
