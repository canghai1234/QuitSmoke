package com.quitsmook.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quitsmook.app.data.BadgeStatus
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.BadgeMedallion
import com.quitsmook.app.ui.components.CircularGauge
import com.quitsmook.app.ui.components.PageHeading
import com.quitsmook.app.ui.components.PillTag
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.ProgressLine
import com.quitsmook.app.ui.components.QuitBottomSheet
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.SheetHeading
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.util.formatShort
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AchievementsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val palette = LocalQuitPalette.current
    val badges = vm.snapshot.badges
    val unlockedCount = badges.count { it.unlocked }
    val categories = remember(badges) { listOf("全部") + badges.map { it.def.category }.distinct() }
    var category by rememberSaveable { mutableStateOf("全部") }
    var selected by remember { mutableStateOf<BadgeStatus?>(null) }
    val filtered = remember(badges, category) {
        badges.filter { category == "全部" || it.def.category == category }
            .sortedWith(compareByDescending<BadgeStatus> { it.unlocked }.thenByDescending { it.progress })
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(top = 12.dp)
            .padding(bottom = 26.dp)
            .padding(horizontal = 22.dp),
    ) {
        PageHeading(
            title = "成就徽章",
            subtitle = "不是考核，是你认真生活过的痕迹。",
            onBack = onBack,
        )
        Spacer(Modifier.height(16.dp))
        QuitCard(color = palette.goldSoft, border = false, contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularGauge(
                    progress = if (badges.isNotEmpty()) unlockedCount.toFloat() / badges.size else 0f,
                    size = 90.dp,
                    strokeWidth = 7.dp,
                    color = palette.gold,
                    trackColor = palette.gold.copy(alpha = 0.16f),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$unlockedCount", style = MaterialTheme.typography.headlineMedium)
                        Text("/ ${badges.size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.width(15.dp))
                Column(Modifier.weight(1f)) {
                    Text("已点亮 $unlockedCount 枚徽章", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "每一枚都来自一个具体的选择。没有烟瘾也是很好的进展，不必为了徽章给自己压力。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(15.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            categories.forEach { item ->
                PillTag(item, category == item, { category = item })
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (category == "全部") "已收获 $unlockedCount / ${badges.size} 枚 · 点击查看条件与获得时间"
            else "${category} · ${filtered.count { it.unlocked }} / ${filtered.size} 枚已收获",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        filtered.chunked(3).forEachIndexed { rowIndex, row ->
            if (rowIndex > 0) Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                row.forEach { badge ->
                    BadgeTile(
                        badge = badge,
                        modifier = Modifier.weight(1f),
                        onClick = { selected = badge },
                    )
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }

    selected?.let { badge ->
        QuitBottomSheet(onDismiss = { selected = null }) {
            SheetHeading(title = if (badge.unlocked) "已点亮的徽章" else "正在路上的徽章")
            Row(verticalAlignment = Alignment.CenterVertically) {
                BadgeMedallion(badge.def.category, badge.unlocked, size = 78.dp)
                Spacer(Modifier.width(15.dp))
                Column(Modifier.weight(1f)) {
                    Text(badge.def.title, style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(4.dp))
                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Text(
                            badge.def.category,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(badge.def.description, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(14.dp))
            ProgressLine(
                progress = badge.progress,
                color = if (badge.unlocked) palette.gold else palette.success,
                height = 7.dp,
            )
            Spacer(Modifier.height(7.dp))
            Text(
                if (badge.unlocked) {
                    val date = runCatching { LocalDate.parse(badge.unlockedAt) }.getOrNull()
                    "获得于 ${date?.format(DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA)) ?: badge.unlockedAt}"
                } else {
                    "已完成 ${(badge.progress * 100).roundToInt()}%。继续走自己的节奏，徽章会在合适的时候亮起来。"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(18.dp))
            PrimaryButton(
                text = "继续走我自己的路",
                onClick = { selected = null },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun BadgeTile(badge: BadgeStatus, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val palette = LocalQuitPalette.current
    Surface(
        modifier = modifier.height(172.dp).clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = if (badge.unlocked) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, if (badge.unlocked) palette.gold.copy(alpha = 0.35f) else palette.outlineSoft.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 11.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BadgeMedallion(badge.def.category, badge.unlocked, size = 52.dp)
            Spacer(Modifier.height(7.dp))
            Text(
                badge.def.title,
                style = MaterialTheme.typography.labelLarge,
                color = if (badge.unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 17.sp,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                if (badge.unlocked) {
                    val date = runCatching { LocalDate.parse(badge.unlockedAt) }.getOrNull()
                    date?.formatShort() ?: "已获得"
                } else {
                    "${(badge.progress * 100).roundToInt()}%"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (badge.unlocked) palette.gold else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            if (!badge.unlocked) {
                Spacer(Modifier.weight(1f))
                ProgressLine(progress = badge.progress, color = palette.success, height = 4.dp)
            } else {
                Spacer(Modifier.weight(1f))
                Text(
                    badge.def.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.gold.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
