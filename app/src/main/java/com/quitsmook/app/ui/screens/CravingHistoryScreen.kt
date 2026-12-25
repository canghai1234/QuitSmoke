package com.quitsmook.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.quitsmook.app.data.CravingItem
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.EmptyState
import com.quitsmook.app.ui.components.PageHeading
import com.quitsmook.app.ui.components.PillTag
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.theme.LocalQuitPalette
import kotlin.math.roundToInt

@Composable
fun CravingHistoryScreen(vm: AppViewModel, onBack: () -> Unit) {
    val palette = LocalQuitPalette.current
    val cravings = remember(vm.dataRevision) { vm.repository.getCravings(600) }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<CravingItem?>(null) }
    val filtered = when (filter) {
        1 -> cravings.filter { it.resisted == 1 }
        2 -> cravings.filter { it.resisted == 0 }
        3 -> cravings.filter { it.resisted == null }
        else -> cravings
    }
    val resisted = cravings.count { it.resisted == 1 }
    val smoked = cravings.count { it.resisted == 0 }
    val pending = cravings.count { it.resisted == null }
    val known = resisted + smoked
    val resistRate = if (known > 0) 100.0 * resisted / known else 0.0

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
            title = "烟瘾记录",
            subtitle = "回头看时，你会发现：冲动真的会过去。",
            onBack = onBack,
        )
        Spacer(Modifier.height(16.dp))
        QuitCard(color = palette.sage, border = false, contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                HistoryMetric("累计记录", "${cravings.size} 次")
                HistoryMetric("成功抵抗", "$resisted 次")
                HistoryMetric("抵抗率", if (known > 0) "${resistRate.roundToInt()}%" else "—")
            }
        }
        Spacer(Modifier.height(13.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PillTag("全部 ${cravings.size}", filter == 0, { filter = 0 })
            PillTag("扛过去了 $resisted", filter == 1, { filter = 1 })
            PillTag("吸了烟 $smoked", filter == 2, { filter = 2 })
            PillTag("待补充 $pending", filter == 3, { filter = 3 })
        }
        Spacer(Modifier.height(14.dp))
        if (filtered.isEmpty()) {
            QuitCard {
                EmptyState(
                    icon = Icons.Rounded.Spa,
                    title = if (cravings.isEmpty()) "还没有烟瘾记录" else "这里暂时没有记录",
                    text = if (cravings.isEmpty()) "下一次想抽烟时，先到「应对」页陪自己呼吸一会儿，再决定要不要记下它。" else "换一个筛选条件，或再等下一次如实记录。",
                )
            }
        } else {
            filtered.forEachIndexed { index, craving ->
                if (index > 0) Spacer(Modifier.height(9.dp))
                CravingRecordCard(craving, onClick = { editing = craving })
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "结果未知的记录保留原样，不计入抵抗率。删除记录会同步修正当天的吸烟支数。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    editing?.let { craving ->
        CravingSheet(
            vm = vm,
            existing = craving,
            initialTs = craving.ts,
            initialDuration = craving.durationSec,
            initialOutcome = craving.resisted,
            onDismiss = { editing = null },
            onSaved = { editing = null },
        )
    }
}

@Composable
private fun HistoryMetric(label: String, value: String) {
    val palette = LocalQuitPalette.current
    Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = palette.onSage)
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.onSage.copy(alpha = 0.7f))
    }
}
