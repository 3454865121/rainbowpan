package cn.ju0.rainbowpan.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.ju0.rainbowpan.data.FileItem
import cn.ju0.rainbowpan.ui.theme.LocalPalette
import kotlinx.coroutines.launch

/**
 * 长按文件弹出的操作面板。
 *
 * 前缀图标是类型标识，下面列出全部可执行动作：
 * 打开/预览、下载、复制下载链接、复制页面链接、查看详情、删除（移入回收站）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileActionSheet(
    item: FileItem,
    onDismiss: () -> Unit,
    onPreview: () -> Unit,
    onDownload: () -> Unit,
    onCopyDownload: () -> Unit,
    onCopyPage: () -> Unit,
    onDetail: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    onAccess: () -> Unit = {},
    onMove: () -> Unit = {},
    onMultiSelect: () -> Unit = {}
) {
    val p = LocalPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    fun close(then: () -> Unit) {
        scope.launch {
            runCatching { sheetState.hide() }
            onDismiss()
            then()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = p.bg,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
            // 文件信息头
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    iconForType(item.type), null,
                    tint = p.accent, modifier = Modifier.size(26.dp)
                )
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        item.name.ifEmpty { "未命名" },
                        fontSize = 14.sp, fontWeight = FontWeight.Medium, color = p.ink,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${item.sizeText}${if (item.type.isNotEmpty()) " · " + item.type.uppercase() else ""}",
                        fontSize = 11.sp, color = p.inkDim3
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            SheetAction("打开 / 预览", Icons.Default.PlayArrow) { close(onPreview) }
            SheetAction("下载文件", Icons.Default.Download) { close(onDownload) }
            SheetAction("复制下载链接", Icons.Default.Link) { close(onCopyDownload) }
            SheetAction("复制页面链接", Icons.Default.Link) { close(onCopyPage) }
            SheetAction(
                if (isFavorite) "取消收藏" else "收藏",
                if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder
            ) { close(onToggleFavorite) }
            SheetAction("分享（生成链接/二维码）", Icons.Default.Share) { close(onShare) }
            SheetAction("多选", Icons.Default.Checklist) { close(onMultiSelect) }
            SheetAction("移动到文件夹", Icons.Default.DriveFileMove) { close(onMove) }
            SheetAction("访问权限（隐藏/加密）", Icons.Default.Lock) { close(onAccess) }
            SheetAction("查看详情", Icons.Default.Info) { close(onDetail) }
            SheetAction("删除（移入回收站）", Icons.Default.Delete, danger = true) {
                close(onDelete)
            }
        }
    }
}

@Composable
private fun SheetAction(
    label: String,
    icon: ImageVector,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    val tint = if (danger) androidx.compose.ui.graphics.Color(0xFFEF4444) else p.accent
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp))
        Spacer(Modifier.size(14.dp))
        Text(label, fontSize = 13.5.sp, color = if (danger) tint else p.ink)
    }
}