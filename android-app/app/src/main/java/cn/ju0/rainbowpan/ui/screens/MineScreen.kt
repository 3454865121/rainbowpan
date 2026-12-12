package cn.ju0.rainbowpan.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.ju0.rainbowpan.Config
import cn.ju0.rainbowpan.ui.components.SurfaceCard
import cn.ju0.rainbowpan.ui.components.RowDivider
import cn.ju0.rainbowpan.ui.theme.LocalPalette

/** 我的 */
@Composable
fun MineScreen(
    loggedIn: Boolean,
    nickname: String,
    email: String,
    avatar: String,
    dark: Boolean,
    onToggleTheme: () -> Unit,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onCheckSite: () -> Unit,
    onOpenTrash: () -> Unit,
    onCheckUpdate: () -> Unit,
    onOpenFolders: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenFavorites: () -> Unit,
    siteStatus: String
) {
    val p = LocalPalette.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Text("我的", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = p.ink)
        Spacer(Modifier.height(16.dp))

        // 账号卡
        SurfaceCard(Modifier.fillMaxWidth(), corner = 22.dp) {
            Row(
                Modifier.fillMaxWidth().padding(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (avatar.isNotEmpty()) {
                    coil.compose.AsyncImage(
                        model = avatar,
                        contentDescription = "头像",
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(p.line)
                    )
                } else {
                    Icon(
                        Icons.Default.AccountCircle, null,
                        tint = p.accent, modifier = Modifier.size(46.dp)
                    )
                }
                Spacer(Modifier.size(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (loggedIn) nickname.ifEmpty { "已登录" } else "未登录",
                        fontSize = 16.sp, fontWeight = FontWeight.Medium, color = p.ink
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (loggedIn) email.ifEmpty { "—" } else "点击登录你的账号",
                        fontSize = 11.5.sp, color = p.inkDim3
                    )
                }
                if (loggedIn) {
                    SmallAction("退出", Icons.AutoMirrored.Filled.Logout, onLogout)
                } else {
                    SmallAction("登录", Icons.Default.AccountCircle, onLogin)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 设置组
        SurfaceCard(Modifier.fillMaxWidth(), corner = 20.dp) {
            Column {
                SettingRow(
                    icon = if (dark) Icons.Default.DarkMode else Icons.Default.LightMode,
                    title = "外观",
                    value = if (dark) "深色" else "浅色",
                    onClick = onToggleTheme
                )
                RowDivider()
                SettingRow(
                    icon = Icons.Default.Folder,
                    title = "文件夹",
                    value = "",
                    onClick = onOpenFolders
                )
                RowDivider()
                SettingRow(
                    icon = Icons.Default.History,
                    title = "浏览记录",
                    value = "",
                    onClick = onOpenHistory
                )
                RowDivider()
                SettingRow(
                    icon = Icons.Default.Star,
                    title = "我的收藏",
                    value = "",
                    onClick = onOpenFavorites
                )
                RowDivider()
                SettingRow(
                    icon = Icons.Default.Delete,
                    title = "回收站",
                    value = "30 天内可恢复",
                    onClick = onOpenTrash
                )
                RowDivider()
                SettingRow(
                    icon = Icons.Default.Cloud,
                    title = "站点状态",
                    value = siteStatus.ifEmpty { "点击检测" },
                    onClick = onCheckSite
                )
                RowDivider()
                SettingRow(
                    icon = Icons.Default.Refresh,
                    title = "检查更新",
                    value = "v${Config.VERSION}",
                    onClick = onCheckUpdate
                )
                RowDivider()
                SettingRow(
                    icon = Icons.Default.Info,
                    title = "关于",
                    value = Config.APP_NAME,
                    onClick = {}
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        Text(
            "服务器：${Config.site}",
            fontSize = 10.5.sp, color = p.inkDim3,
            modifier = Modifier.padding(start = 4.dp)
        )
    }
}

@Composable
private fun SmallAction(text: String, icon: ImageVector, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = p.inkDim3, modifier = Modifier.size(15.dp))
        Spacer(Modifier.size(4.dp))
        Text(text, fontSize = 12.sp, color = p.inkDim)
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit
) {
    val p = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = p.accent, modifier = Modifier.size(19.dp))
        Spacer(Modifier.size(14.dp))
        Text(title, fontSize = 13.5.sp, color = p.ink, modifier = Modifier.weight(1f))
        Text(value, fontSize = 12.sp, color = p.inkDim3)
        Spacer(Modifier.size(6.dp))
        Text("›", fontSize = 15.sp, color = p.inkDim3)
    }
}