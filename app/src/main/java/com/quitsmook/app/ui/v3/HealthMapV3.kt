package com.quitsmook.app.ui.v3

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quitsmook.app.data.HEALTH_GROUP_LABELS
import com.quitsmook.app.data.HealthDataset
import com.quitsmook.app.data.HealthNode
import com.quitsmook.app.data.HealthRecovery
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.IconRoundButton
import com.quitsmook.app.ui.components.PillTag
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.QuitAlertDialog
import com.quitsmook.app.ui.components.QuitBottomSheet
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.QuitTextField
import com.quitsmook.app.ui.theme.LocalQuitPalette
import java.time.Instant
import java.time.ZoneId
import kotlin.math.max

private fun healthEvidenceLabel(evidence: String): String = when {
    evidence.startsWith("A") -> "A 较一致"
    evidence.startsWith("B") -> "B 中等/观察性"
    evidence.startsWith("C") -> "C 证据有限"
    else -> "混合证据"
}

private fun healthStatusLabel(node: HealthNode, status: String): String = when {
    node.kind == "transition" -> "过渡体验 · 非成就"
    node.kind == "note" -> "安全提示"
    node.kind == "cancer" -> "长期 / 因癌种而异"
    node.kind == "long_term" -> "长期参考"
    status == "passed" -> "已走过"
    status == "current" -> "正在经历"
    status == "upcoming" -> "接下来"
    else -> "参考"
}

@Composable
fun HealthMapV3Screen(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalQuitPalette.current
    val dataset = remember { HealthRecovery.load(context) }
    val now = vm.now
    val overview = vm.snapshot.overview
    val planned = overview.anchor > now
    val elapsed = if (overview.anchor > 0 && now > overview.anchor) now - overview.anchor else 0L
    val timeline = dataset.timeline
    val passed = timeline.count { dataset.status(it, elapsed) == "passed" }
    val next = if (planned) null else dataset.nextNode(elapsed)
    var query by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf("all") }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var showInfo by rememberSaveable { mutableStateOf(false) }
    val wide = LocalConfiguration.current.screenWidthDp >= 840
    val filtered = remember(dataset, query, group) {
        val q = query.trim().lowercase()
        val kindOrder = mapOf("timeline" to 0, "cancer" to 1, "long_term" to 2, "transition" to 3, "note" to 4)
        dataset.nodes.filter { n ->
            val inGroup = group == "all" || n.groups.contains(group)
            val hay = (n.title + " " + n.summary + " " + n.detail + " " + n.timeLabel + " " + n.evidence + " " + n.sources.joinToString(" ") { dataset.sourceLabel(it) }).lowercase()
            inGroup && (q.isEmpty() || hay.contains(q))
        }.sortedWith(compareBy<HealthNode> { kindOrder[it.kind] ?: 9 }.thenBy { it.startSec ?: Long.MAX_VALUE }.thenBy { it.id })
    }
    val selected = dataset.nodes.firstOrNull { it.id == selectedId }

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 20.dp)) {
        V3TopBar(
            title = "健康恢复地图",
            subtitle = "按当前这次无烟时长显示；每个人不同。",
            onBack = onBack,
            trailing = { TextButton(onClick = { showInfo = true }, contentPadding = PaddingValues(4.dp)) { Text("ⓘ", style = MaterialTheme.typography.titleLarge) } },
        )
        QuitCard(color = palette.sage, contentPadding = PaddingValues(15.dp)) {
            if (overview.anchor <= 0) {
                Text("开始无烟后，这里会标出你已经走过的参考节点。", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = palette.onSage)
            } else {
                Text(if (planned) "准备期 · 出发后开始标出参考节点" else "从 ${v3DateTime(overview.anchor)} 起 · 已无烟 ${v3Duration(elapsed)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = palette.onSage)
                Spacer(Modifier.height(3.dp))
                Text("已走过 $passed / ${timeline.size} 个有明确时间参考的节点", style = MaterialTheme.typography.bodySmall, color = palette.onSage.copy(alpha = 0.85f))
                Spacer(Modifier.height(3.dp))
                if (next != null) {
                    val status = dataset.status(next, elapsed)
                    Text(
                        if (status == "current") "正在经历 · ${next.timeLabel} · ${next.title}" else "接下来 · ${next.timeLabel} · ${next.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.onSage.copy(alpha = 0.9f),
                    )
                } else Text("有明确时间参考的节点都已走过；长期获益仍在持续。", style = MaterialTheme.typography.bodySmall, color = palette.onSage.copy(alpha = 0.9f))
            }
            Spacer(Modifier.height(4.dp))
            Text("这只是群体参考，不是个人截止日期、健康分数或医生建议。", style = MaterialTheme.typography.labelSmall, color = palette.onSage.copy(alpha = 0.75f))
        }
        Spacer(Modifier.height(8.dp))
        QuitTextField(value = query, onValueChange = { query = it.take(30) }, placeholder = "搜索：咳嗽、心脏、生育、肺癌…", label = null)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HEALTH_GROUP_LABELS.forEach { (id, label) ->
                PillTag(text = label, selected = group == id, onClick = { group = id })
            }
        }
        Spacer(Modifier.height(7.dp))
        Text("显示 ${filtered.size} 条 · 47 条主体内容 + 2 条安全提示 · 内容 ${dataset.contentVersion}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(5.dp))
        if (wide) {
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                HealthNodeList(
                    nodes = filtered,
                    dataset = dataset,
                    elapsed = elapsed,
                    onSelect = { selectedId = it },
                    onClearFilters = { query = ""; group = "all" },
                    modifier = Modifier.weight(1.08f).fillMaxHeight(),
                )
                Column(Modifier.weight(0.92f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = 20.dp)) {
                    if (selected != null) {
                        HealthNodeDetailContent(
                            node = selected,
                            dataset = dataset,
                            status = dataset.status(selected, elapsed),
                            onDismiss = { selectedId = null },
                        )
                    } else {
                        Spacer(Modifier.height(12.dp))
                        QuitCard(contentPadding = PaddingValues(18.dp)) {
                            Text("从左侧选择一条", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(4.dp))
                            Text("详情、证据等级、来源与边界会显示在这里。搜索和分组只影响左侧列表。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        } else {
            HealthNodeList(
                nodes = filtered,
                dataset = dataset,
                elapsed = elapsed,
                onSelect = { selectedId = it },
                onClearFilters = { query = ""; group = "all" },
                modifier = Modifier.weight(1f),
            )
        }
    }

    if (!wide && selected != null) {
        QuitBottomSheet(onDismiss = { selectedId = null }) {
            Column(Modifier.fillMaxWidth().heightIn(max = 720.dp).verticalScroll(rememberScrollState())) {
                HealthNodeDetailContent(
                    node = selected,
                    dataset = dataset,
                    status = dataset.status(selected, elapsed),
                    onDismiss = { selectedId = null },
                )
            }
        }
    }
    if (showInfo) {
        QuitAlertDialog(
            title = "怎么读这份地图",
            text = "每条内容都有时间参考、证据等级与来源。A 表示较一致的公共健康共识；B 中等或观察性证据；C 证据有限。大多数风险比较是“与继续吸烟者相比”，并不是个人预测，也不代表恢复到从未吸烟者。\n\n${if (dataset.reviewStatus == "pending_medical_review") "当前是内部草案 v${dataset.contentVersion}，尚待医学/健康传播审校；正式发布前会更新。" else "内容版本 ${dataset.contentVersion}。"}\n\n如有症状、用药、孕期或筛查问题，请问医生。",
            confirmText = "我知道了",
            onConfirm = { showInfo = false },
            onDismiss = { showInfo = false },
        )
    }
}

@Composable
private fun HealthNodeList(
    nodes: List<HealthNode>,
    dataset: HealthDataset,
    elapsed: Long,
    onSelect: (String) -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalQuitPalette.current
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
        items(nodes, key = { it.id }) { node ->
            val status = dataset.status(node, elapsed)
            val dotColor = when (status) {
                "passed" -> palette.success
                "current" -> palette.accent
                else -> palette.outlineSoft
            }
            QuitCard(
                onClick = { onSelect(node.id) },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(dotColor))
                    Spacer(Modifier.width(9.dp))
                    Column(Modifier.weight(1f)) {
                        Text(node.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(2.dp))
                        Text("${node.timeLabel} · ${healthStatusLabel(node, status)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(node.evidence.take(1), style = MaterialTheme.typography.labelLarge, color = palette.success, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(5.dp))
                    Icon(Icons.Rounded.KeyboardArrowRight, "查看${node.title}", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
        }
        if (nodes.isEmpty()) item {
            QuitCard(contentPadding = PaddingValues(18.dp)) {
                Text("没找到这一条。换个短一点的词试试，如 心脏、咳嗽、生育、肺癌。", style = MaterialTheme.typography.bodyLarge)
                TextButton(onClick = onClearFilters) { Text("清空搜索与筛选") }
            }
        }
    }
}

@Composable
private fun HealthNodeDetailContent(node: HealthNode, dataset: HealthDataset, status: String, onDismiss: () -> Unit) {
    val palette = LocalQuitPalette.current
    Text(node.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(4.dp))
    Text("${node.timeLabel} · ${healthStatusLabel(node, status)} · ${healthEvidenceLabel(node.evidence)}", style = MaterialTheme.typography.labelLarge, color = palette.success)
    Spacer(Modifier.height(10.dp))
    Text(node.detail, style = MaterialTheme.typography.bodyLarge)
    Spacer(Modifier.height(9.dp))
    V3Banner("不要误读：${node.caveat}")
    Spacer(Modifier.height(9.dp))
    Text("来源", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(3.dp))
    node.sources.forEach { id ->
        Text("· ${dataset.sourceLabel(id)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Spacer(Modifier.height(8.dp))
    Text("证据等级 ${healthEvidenceLabel(node.evidence)} · 内容 ${dataset.contentVersion}${if (dataset.reviewStatus == "pending_medical_review") " · 内部草案，待医学审校" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(11.dp))
    PrimaryButton("关闭", onDismiss, Modifier.fillMaxWidth())
}
