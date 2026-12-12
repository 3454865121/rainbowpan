package cn.ju0.rainbowpan.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.ju0.rainbowpan.data.FileItem
import cn.ju0.rainbowpan.ui.theme.LocalPalette

/** 按类型挑图标 */
fun iconForType(type: String): ImageVector {
    val t = type.lowercase()
    return when {
        t.matches(Regex("png|jpg|jpeg|gif|bmp|webp|ico|svg|svgz|heic")) -> Icons.Default.Image
        t.matches(Regex("mp3|wav|ogg|m4a|flac|aac")) -> Icons.Default.MusicNote
        t.matches(Regex("mp4|webm|flv|f4v|mov|3gp|avi|mkv|ts|m4v")) -> Icons.Default.Movie
        t.matches(Regex("zip|rar|7z|gz|bz2|tar|xz")) -> Icons.Default.Archive
        t == "apk" -> Icons.Default.Android
        t == "pdf" -> Icons.Default.PictureAsPdf
        t.matches(Regex("txt|md|json|log|csv|xml|yaml|yml|ini|conf|js|css|html|php|java|kt|py")) ->
            Icons.Default.Description
        else -> Icons.Default.InsertDriveFile
    }
}

/** 类型底色（单色系，不用渐变，保持克制） */
private fun tintForType(type: String): Color {
    val t = type.lowercase()
    return when {
        t.matches(Regex("png|jpg|jpeg|gif|bmp|webp|ico|svg|svgz|heic")) -> Color(0xFFE8710A)
        t.matches(Regex("mp3|wav|ogg|m4a|flac|aac")) -> Color(0xFF9334E6)
        t.matches(Regex("mp4|webm|flv|f4v|mov|3gp|avi|mkv|ts|m4v")) -> Color(0xFFD01884)
        t.matches(Regex("zip|rar|7z|gz|bz2|tar|xz")) -> Color(0xFF1A73E8)
        t == "apk" -> Color(0xFF188038)
        t == "pdf" -> Color(0xFFC5221F)
        t.matches(Regex("txt|md|json|log|csv|xml|yaml|yml|ini|conf|js|css|html|php|java|kt|py")) ->
            Color(0xFF3C4043)
        else -> Color(0xFF5F6368)
    }
}

/**
 * 文件行。
 * 布局：类型图标 + (名称 / 大小·时间) + 右侧更多按钮。
 * 点击打开，右侧 ⋯ 打开操作菜单，长按同样打开菜单。
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun FileRow(
    item: FileItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onMore: (() -> Unit)? = null,
    /** 多选模式：非 null 时左侧显示勾选框 */
    selected: Boolean? = null
) {
    val p = LocalPalette.current
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected == true) p.accentSoft else p.card)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(start = 12.dp, end = 4.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 多选模式下显示勾选框
        if (selected != null) {
            Box(
                Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) p.accent else p.line),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        Icons.Default.Check, null,
                        tint = Color.White, modifier = Modifier.size(14.dp)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
        }

        // 类型图标
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tintForType(item.type).copy(alpha = if (p.dark) 0.22f else 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                iconForType(item.type),
                contentDescription = null,
                tint = tintForType(item.type),
                modifier = Modifier.size(21.dp)
            )
        }

        Spacer(Modifier.width(12.dp))

        // 主信息
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                item.name.ifEmpty { "未命名" },
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
                color = p.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(item.sizeText, fontSize = 11.5.sp, color = p.inkDim3)
                if (item.time.isNotEmpty()) {
                    Text(" · ", fontSize = 11.5.sp, color = p.inkDim3)
                    Text(item.time.take(10), fontSize = 11.5.sp, color = p.inkDim3)
                }
                if (item.block > 0) {
                    Text(" · 已冻结", fontSize = 11.5.sp, color = p.danger)
                }
            }
        }

        // 更多（多选模式下隐藏）
        if (onMore != null && selected == null) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onMore),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.MoreVert, "更多",
                    tint = p.inkDim3, modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

/** 分隔线（列表内用） */
@Composable
fun RowDivider(indent: androidx.compose.ui.unit.Dp = 0.dp) {
    val p = LocalPalette.current
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = indent)
            .height(1.dp)
            .background(p.line)
    )
}
