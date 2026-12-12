package cn.ju0.rainbowpan.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.ju0.rainbowpan.ui.theme.LocalPalette

/**
 * 基础卡片：纯色底 + 极细描边，不用阴影和渐变。
 * 列表整组用一张卡包住，行之间用 RowDivider 分隔，减少视觉碎片。
 */
@Composable
fun SurfaceCard(
    modifier: Modifier = Modifier,
    corner: Dp = 16.dp,
    bordered: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .clip(shape)
            .background(p.card, shape)
            .then(if (bordered) Modifier.border(1.dp, p.line, shape) else Modifier),
        content = content
    )
}

/** 加载骨架：两行灰色占位 */
@Composable
fun SkeletonRow() {
    val p = LocalPalette.current
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(p.card)
            .padding(horizontal = 12.dp, vertical = 14.dp)
    ) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth(0.55f)
                    .height(13.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(p.line)
            )
            Box(
                Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth(0.3f)
                    .height(10.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(p.line)
            )
        }
    }
}
