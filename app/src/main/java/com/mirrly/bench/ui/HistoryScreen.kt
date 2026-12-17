package com.mirrly.bench.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mirrly.bench.ObserveScrollDirection
import com.mirrly.bench.core.BenchStrings
import com.mirrly.bench.core.HistoryRunItem
import com.mirrly.bench.core.resolveSubtitleDiscipline
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    strings: BenchStrings,
    colors: BenchColors,
    items: List<HistoryRunItem>,
    onScrollHideTop: (Boolean) -> Unit,
    onOpenItem: (HistoryRunItem) -> Unit,
    onCompareItems: (List<HistoryRunItem>) -> Unit,
    onImportJson: () -> Unit,
    onDeleteItem: (String) -> Unit
) {
    val haptics = LocalBenchHaptics.current
    val selectedIds = remember { mutableStateListOf<String>() }
    var armedDeleteId by remember { mutableStateOf<String?>(null) }
    val sdf = remember { SimpleDateFormat("dd.MM HH:mm", Locale.US) }

    val scrollState = rememberScrollState()
    ObserveScrollDirection(scrollState, onScrollHideTop)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .fadingEdges(scrollState, maxTopFadeHeight = 20.dp, maxBottomFadeHeight = 56.dp)
            .verticalScroll(scrollState)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .staggeredEntrance(0),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SecondaryActionPill(
                text = strings.importJson,
                iconTint = colors.slotA,
                colors = colors,
                modifier = Modifier.weight(1f),
                icon = { ImportIcon(it) },
                onClick = onImportJson
            )
            val canCompare = selectedIds.size in 2..5
            SecondaryActionPill(
                text = "${strings.compareSelected} · ${selectedIds.size}/5",
                iconTint = if (canCompare) colors.accent else colors.textMuted,
                colors = colors,
                active = canCompare,
                modifier = Modifier.weight(1f),
                icon = { CompareIcon(it) },
                onClick = {
                    if (canCompare) {
                        val chosen = selectedIds.mapNotNull { id -> items.firstOrNull { it.id == id } }
                        if (chosen.size >= 2) {
                            haptics?.click()
                            onCompareItems(chosen)
                            selectedIds.clear()
                        }
                    }
                }
            )
        }

        val mixedSelected = remember(selectedIds.toList(), items) {
            if (selectedIds.size < 2) false
            else selectedIds.mapNotNull { id -> items.firstOrNull { it.id == id } }
                .map { resolveSubtitleDiscipline(it.subtitle) }
                .toSet()
                .size > 1
        }
        if (mixedSelected) {
            Text(
                text = strings.mixedDisciplineWarning,
                style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.5.sp),
                color = colors.warn,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(BenchThemeTokens.ControlShape)
                    .background(colors.warn.copy(alpha = 0.10f))
                    .border(1.dp, colors.warn.copy(alpha = 0.45f), BenchThemeTokens.ControlShape)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        GroupBlock(
            title = strings.historyHeader,
            colors = colors,
            modifier = Modifier.staggeredEntrance(1)
        ) {
            if (items.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NavHistoryIcon(colors.textMuted, active = false)
                    Text(
                        text = strings.historyEmpty,
                        style = BenchThemeTokens.LabelStyle,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                items.forEachIndexed { idx, item ->
                    if (idx > 0) Hairline(colors)
                    val selIdx = selectedIds.indexOf(item.id)
                    val checked = selIdx >= 0
                    val armed = armedDeleteId == item.id

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                haptics?.tick()
                                armedDeleteId = null
                                onOpenItem(item)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val scoreStr = when {
                                    item.entries.size > 2 ->
                                        item.entries.take(3).joinToString("·") { "${it.score}" } +
                                            if (item.entries.size > 3) "…" else ""
                                    item.scoreB != null -> "${item.scoreA} vs ${item.scoreB}"
                                    else -> "${item.scoreA}"
                                }
                                val bestScore = if (item.entries.isNotEmpty()) {
                                    item.entries.maxOf { it.score }
                                } else {
                                    maxOf(item.scoreA, item.scoreB ?: 0)
                                }
                                val scoreCol = when {
                                    bestScore >= 800 -> colors.pass
                                    bestScore >= 550 -> colors.warn
                                    else -> colors.fail
                                }
                                StatusPillBadge(
                                    text = scoreStr,
                                    color = scoreCol,
                                    colors = colors
                                )
                                Text(
                                    text = item.title,
                                    style = BenchThemeTokens.LabelStyle,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                val kindBadge = when {
                                    item.entries.size >= 3 -> "${item.entries.size}x"
                                    item.isDuel -> strings.duelBadge
                                    else -> strings.singleBadge
                                }
                                StatusPillBadge(
                                    text = kindBadge,
                                    color = if (item.entries.size >= 3) colors.pass else if (item.isDuel) colors.slotB else colors.slotA,
                                    colors = colors
                                )
                                StatusPillBadge(
                                    text = strings.disciplineLabel(resolveSubtitleDiscipline(item.subtitle)),
                                    color = colors.slotA,
                                    colors = colors
                                )
                                val metaStr = buildString {
                                    append(sdf.format(Date(item.timestampMs)))
                                    if (item.subtitle.isNotBlank()) append(" · ").append(item.subtitle)
                                    if (item.deliveryA > 0.0) {
                                        append(" · ").append(String.format(Locale.US, "%.1f%%", item.deliveryA))
                                    }
                                }
                                Text(
                                    text = metaStr,
                                    style = BenchThemeTokens.MonoSmallStyle.copy(fontSize = 10.sp),
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val slotTint = if (checked) colors.slotColors[selIdx.coerceIn(0, 4)] else colors.slotB
                            CompactChip(
                                text = if (checked) "#${selIdx + 1}" else "+",
                                selected = checked,
                                accent = slotTint,
                                colors = colors,
                                onClick = {
                                    if (checked) {
                                        selectedIds.remove(item.id)
                                    } else {
                                        if (selectedIds.size >= 5) selectedIds.removeAt(0)
                                        selectedIds.add(item.id)
                                    }
                                }
                            )
                            if (armed) {
                                CompactChip(
                                    text = strings.deleteConfirmWord,
                                    selected = true,
                                    accent = colors.fail,
                                    colors = colors,
                                    onClick = {
                                        haptics?.heavyClick()
                                        selectedIds.remove(item.id)
                                        onDeleteItem(item.id)
                                        armedDeleteId = null
                                    }
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(colors.surfaceElevated)
                                        .border(1.dp, colors.cardBorder, CircleShape)
                                        .pressScale {
                                            haptics?.tick()
                                            armedDeleteId = item.id
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    TrashIcon(colors.textSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(86.dp))
    }
}
