package com.zc.hsahcguide.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zc.hsahcguide.vm.AppViewModel

@Composable
fun GlossaryDetailScreen(
    vm: AppViewModel,
    termId: String,
    onBack: () -> Unit,
    onGuide: (String) -> Unit
) {
    val term = vm.term(termId)
    if (term == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val related = vm.guidesLinkingTo("term", term.id)
    LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
        item {
            DemoHeader(title = "术语", subtitle = "黑话/别名可被搜索与跳转", onBack = onBack)
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                androidx.compose.material3.Text(
                    term.term,
                    style = androidx.compose.material3.MaterialTheme.typography.headlineMedium
                )
                if (term.aliases.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    androidx.compose.foundation.layout.Row(
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)
                    ) {
                        term.aliases.forEach { TagChip(it) }
                    }
                }
                Spacer(Modifier.height(14.dp))
                androidx.compose.material3.Surface(
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
                    color = androidx.compose.material3.MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(Modifier.padding(16.dp)) {
                        androidx.compose.material3.Text(
                            term.body,
                            style = androidx.compose.material3.MaterialTheme.typography.bodyLarge
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                androidx.compose.material3.Text(
                    "分类：${term.category.ifBlank { "黑话" }} · 别名也会参与搜索",
                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item { SectionTitle("提到这个术语的攻略", "${related.size} 篇") }
        if (related.isEmpty()) {
            item {
                androidx.compose.material3.Text(
                    "还没有攻略链接到它。在编辑器里用 [[term:${term.id}|${term.term}]] 可以插入。",
                    modifier = Modifier.padding(horizontal = 20.dp),
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(related, key = { it.id }) { g ->
            GuideCard(vm, g, onClick = { onGuide(g.id) })
        }
    }
}