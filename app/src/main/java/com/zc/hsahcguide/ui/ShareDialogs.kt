package com.zc.hsahcguide.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.zc.hsahcguide.data.ShareFormat
import com.zc.hsahcguide.data.ShareRequest
import com.zc.hsahcguide.data.ShareStyle
import com.zc.hsahcguide.data.ShareTarget
import com.zc.hsahcguide.vm.AppViewModel

@Composable
fun ShareExportDialog(
    vm: AppViewModel,
    target: ShareTarget,
    id: String,
    defaultWholeSeries: Boolean = false,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var style by remember { mutableStateOf(ShareStyle.QINGCI) }
    var format by remember { mutableStateOf(ShareFormat.PNG) }
    var watermark by remember { mutableStateOf(vm.watermarkOn) }
    var watermarkText by remember { mutableStateOf(vm.watermarkText) }
    var wholeSeries by remember(defaultWholeSeries) { mutableStateOf(defaultWholeSeries) }
    var pending by remember { mutableStateOf<ShareRequest?>(null) }
    val item = remember(id, vm.items) { vm.item(id) }
    val canWholeSeries = target == ShareTarget.SERIES || (target == ShareTarget.ITEM && item?.seriesId != null)

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/*")) { uri ->
        val request = pending
        if (uri != null && request != null) {
            vm.exportShare(uri, request) { result ->
                result.fold(
                    { Toast.makeText(context, "长图已导出", Toast.LENGTH_SHORT).show() },
                    { Toast.makeText(context, "导出失败：${it.message}", Toast.LENGTH_LONG).show() }
                )
            }
        }
        pending = null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("导出长图") },
        text = {
            Column {
                Text(
                    "选择风格、格式和水印，保存到手机。长图由本机绘制，不联网。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Text("风格", style = MaterialTheme.typography.labelMedium)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    ShareStyle.entries.forEach { s ->
                        CategoryChip(s.label, selected = style == s) { style = s }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("格式", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    ShareFormat.entries.forEach { f ->
                        CategoryChip(f.label, selected = format == f) { format = f }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("水印", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "斜向平铺 + 底部署名",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = watermark, onCheckedChange = { watermark = it })
                }
                if (watermark) {
                    OutlinedTextField(
                        value = watermarkText,
                        onValueChange = { watermarkText = it.take(20) },
                        label = { Text("水印文字") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (canWholeSeries) {
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("整个系列", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "把同系列词条排进同一张长图",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = if (target == ShareTarget.SERIES) true else wholeSeries,
                            enabled = target != ShareTarget.SERIES,
                            onCheckedChange = { wholeSeries = it }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !vm.busy,
                onClick = {
                    val request = ShareRequest(
                        target = target,
                        id = id,
                        style = style,
                        format = format,
                        watermark = watermark,
                        watermarkText = watermarkText.ifBlank { "幻兽攻略" },
                        wholeSeries = if (target == ShareTarget.SERIES) true else wholeSeries
                    )
                    pending = request
                    launcher.launch(vm.suggestedShareName(request))
                }
            ) {
                Text(if (vm.busy) "导出中…" else "导出图片")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}