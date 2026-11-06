package com.makay.browser.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.makay.browser.browser.BrowserViewModel
import com.makay.browser.data.db.HistoryEntity
import com.makay.browser.ui.theme.MakayPrimary
import com.makay.browser.ui.tv.tvFocusRing
import com.makay.browser.util.isLeanbackTv
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class HistoryFilter { ALL, TODAY, WEEK, MONTH }

private sealed class HistoryPath {
    data object Root : HistoryPath()
    data class Year(val year: Int) : HistoryPath()
    data class Month(val year: Int, val month: Int) : HistoryPath()
    data class Day(val year: Int, val month: Int, val day: Int) : HistoryPath()
}

@Composable
internal fun HistoryBrowserSheet(
    viewModel: BrowserViewModel,
    history: List<HistoryEntity>,
    historyQuery: String,
    onQueryChange: (String) -> Unit
) {
    var filter by remember { mutableStateOf(HistoryFilter.ALL) }
    var path by remember { mutableStateOf<HistoryPath>(HistoryPath.Root) }
    val isTv = LocalContext.current.isLeanbackTv()
    var searchArmed by remember { mutableStateOf(false) }

    val filtered = remember(history, filter, historyQuery) {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()
        val base = when (filter) {
            HistoryFilter.ALL -> history
            HistoryFilter.TODAY -> {
                cal.timeInMillis = now
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis
                history.filter { it.visitedAt >= start }
            }
            HistoryFilter.WEEK -> history.filter { it.visitedAt >= now - 7L * 24 * 60 * 60 * 1000 }
            HistoryFilter.MONTH -> {
                cal.timeInMillis = now
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                history.filter { it.visitedAt >= cal.timeInMillis }
            }
        }
        if (historyQuery.isBlank()) base
        else {
            val q = historyQuery.lowercase(Locale.getDefault())
            base.filter {
                it.title.lowercase(Locale.getDefault()).contains(q) ||
                    it.url.lowercase(Locale.getDefault()).contains(q)
            }
        }
    }

    Column(Modifier.padding(16.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (path !is HistoryPath.Root) {
                    IconButton(onClick = {
                        path = when (val p = path) {
                            is HistoryPath.Day -> HistoryPath.Month(p.year, p.month)
                            is HistoryPath.Month -> HistoryPath.Year(p.year)
                            is HistoryPath.Year -> HistoryPath.Root
                            HistoryPath.Root -> HistoryPath.Root
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                    }
                }
                Text("Geçmiş", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }
            TextButton(onClick = {
                when (val p = path) {
                    HistoryPath.Root -> viewModel.clearHistory()
                    is HistoryPath.Year -> viewModel.deleteHistoryYear(p.year)
                    is HistoryPath.Month -> viewModel.deleteHistoryMonth(p.year, p.month)
                    is HistoryPath.Day -> viewModel.deleteHistoryDay(p.year, p.month, p.day)
                }
                if (path !is HistoryPath.Root) {
                    path = when (val p = path) {
                        is HistoryPath.Day -> HistoryPath.Month(p.year, p.month)
                        is HistoryPath.Month -> HistoryPath.Year(p.year)
                        else -> HistoryPath.Root
                    }
                }
            }) {
                Text(if (path is HistoryPath.Root) "Temizle" else "Bu klasörü sil")
            }
        }

        Text(
            breadcrumb(path),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp)
        )

        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = filter == HistoryFilter.ALL,
                onClick = { filter = HistoryFilter.ALL; path = HistoryPath.Root },
                label = { Text("Tümü") }
            )
            FilterChip(
                selected = filter == HistoryFilter.TODAY,
                onClick = { filter = HistoryFilter.TODAY; path = HistoryPath.Root },
                label = { Text("Bugün") }
            )
            FilterChip(
                selected = filter == HistoryFilter.WEEK,
                onClick = { filter = HistoryFilter.WEEK; path = HistoryPath.Root },
                label = { Text("Bu hafta") }
            )
            FilterChip(
                selected = filter == HistoryFilter.MONTH,
                onClick = { filter = HistoryFilter.MONTH; path = HistoryPath.Root },
                label = { Text("Bu ay") }
            )
        }

        if (isTv && !searchArmed && historyQuery.isBlank()) {
            TextButton(
                onClick = { searchArmed = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .tvFocusRing(true, RoundedCornerShape(12.dp))
            ) {
                Icon(Icons.Default.Search, contentDescription = null)
                Spacer(Modifier.padding(horizontal = 6.dp))
                Text("Geçmişte ara (OK)")
            }
        } else {
            OutlinedTextField(
                value = historyQuery,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                singleLine = true,
                placeholder = { Text("Geçmişte ara") },
                leadingIcon = { Icon(Icons.Default.Search, null) }
            )
        }

        if (filtered.isEmpty()) {
            Text(
                if (historyQuery.isBlank()) "Geçmiş boş" else "Sonuç yok",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (historyQuery.isNotBlank()) {
            // Arama: düz liste
            LazyColumn {
                items(filtered, key = { it.id }) { h ->
                    HistorySiteRow(h) { viewModel.openHistoryItem(h) }
                }
            }
        } else {
            when (val p = path) {
                HistoryPath.Root -> {
                    val years = remember(filtered) {
                        filtered
                            .map { yearOf(it.visitedAt) }
                            .distinct()
                            .sortedDescending()
                    }
                    LazyColumn {
                        items(years, key = { it }) { y ->
                            val count = filtered.count { yearOf(it.visitedAt) == y }
                            FolderRow("$y", "$count kayıt") {
                                path = HistoryPath.Year(y)
                            }
                        }
                    }
                }
                is HistoryPath.Year -> {
                    val months = remember(filtered, p.year) {
                        filtered
                            .filter { yearOf(it.visitedAt) == p.year }
                            .map { monthOf(it.visitedAt) }
                            .distinct()
                            .sortedDescending()
                    }
                    LazyColumn {
                        items(months, key = { it }) { m ->
                            val count = filtered.count {
                                yearOf(it.visitedAt) == p.year && monthOf(it.visitedAt) == m
                            }
                            FolderRow(monthLabel(m), "$count kayıt") {
                                path = HistoryPath.Month(p.year, m)
                            }
                        }
                    }
                }
                is HistoryPath.Month -> {
                    val days = remember(filtered, p.year, p.month) {
                        filtered
                            .filter {
                                yearOf(it.visitedAt) == p.year && monthOf(it.visitedAt) == p.month
                            }
                            .map { dayOf(it.visitedAt) }
                            .distinct()
                            .sortedDescending()
                    }
                    LazyColumn {
                        items(days, key = { it }) { d ->
                            val count = filtered.count {
                                yearOf(it.visitedAt) == p.year &&
                                    monthOf(it.visitedAt) == p.month &&
                                    dayOf(it.visitedAt) == d
                            }
                            FolderRow(
                                String.format(Locale.getDefault(), "%02d %s %d", d, monthLabel(p.month), p.year),
                                "$count kayıt"
                            ) {
                                path = HistoryPath.Day(p.year, p.month, d)
                            }
                        }
                    }
                }
                is HistoryPath.Day -> {
                    val sites = remember(filtered, p) {
                        filtered.filter {
                            yearOf(it.visitedAt) == p.year &&
                                monthOf(it.visitedAt) == p.month &&
                                dayOf(it.visitedAt) == p.day
                        }.sortedByDescending { it.visitedAt }
                    }
                    LazyColumn {
                        items(sites, key = { it.id }) { h ->
                            HistorySiteRow(h) { viewModel.openHistoryItem(h) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderRow(title: String, subtitle: String, onClick: () -> Unit) {
    val isTv = LocalContext.current.isLeanbackTv()
    Row(
        Modifier
            .fillMaxWidth()
            .tvFocusRing(isTv, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Folder, contentDescription = null, tint = MakayPrimary)
        Spacer(Modifier.padding(horizontal = 8.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium, fontSize = 16.sp)
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
}

@Composable
private fun HistorySiteRow(item: HistoryEntity, onClick: () -> Unit) {
    val isTv = LocalContext.current.isLeanbackTv()
    val timeFmt = remember {
        SimpleDateFormat("HH:mm", Locale.getDefault())
    }
    Column(
        Modifier
            .fillMaxWidth()
            .tvFocusRing(isTv, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp)
    ) {
        Text(
            item.title.ifBlank { item.url },
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            item.url,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            timeFmt.format(Date(item.visitedAt)),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
}

private fun breadcrumb(path: HistoryPath): String = when (path) {
    HistoryPath.Root -> "Yıl › Ay › Gün"
    is HistoryPath.Year -> "${path.year}"
    is HistoryPath.Month -> "${path.year} › ${monthLabel(path.month)}"
    is HistoryPath.Day ->
        "${path.year} › ${monthLabel(path.month)} › ${path.day}"
}

private fun yearOf(ms: Long): Int {
    val c = Calendar.getInstance(); c.timeInMillis = ms; return c.get(Calendar.YEAR)
}

private fun monthOf(ms: Long): Int {
    val c = Calendar.getInstance(); c.timeInMillis = ms; return c.get(Calendar.MONTH)
}

private fun dayOf(ms: Long): Int {
    val c = Calendar.getInstance(); c.timeInMillis = ms; return c.get(Calendar.DAY_OF_MONTH)
}

private fun monthLabel(month: Int): String {
    val names = arrayOf(
        "Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
        "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık"
    )
    return names.getOrElse(month) { (month + 1).toString() }
}
