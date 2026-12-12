package cn.ju0.rainbowpan.ui.components

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.ju0.rainbowpan.data.LibraryApi
import cn.ju0.rainbowpan.ui.theme.LocalPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 评论区块（内嵌在详情页里，不再是弹窗）。
 * 直接渲染评论列表 + 输入框，跟随外层滚动。
 */
@Composable
fun CommentsSection(hash: String) {
    val ctx = LocalContext.current
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var sending by remember { mutableStateOf(false) }
    var comments by remember { mutableStateOf<List<LibraryApi.Comment>>(emptyList()) }
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    fun reload() {
        loading = true
        error = ""
        scope.launch {
            val r = withContext(Dispatchers.IO) { LibraryApi.comments(hash) }
            loading = false
            if (r.ok) comments = r.comments else error = r.error
        }
    }

    LaunchedEffect(hash) { reload() }

    SurfaceCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp), corner = 16.dp) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "评论", fontSize = 14.sp,
                    fontWeight = FontWeight.Medium, color = p.ink
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    "(${comments.size})", fontSize = 12.5.sp, color = p.inkDim3
                )
            }

            Spacer(Modifier.height(10.dp))

            when {
                loading -> Box(
                    Modifier.fillMaxWidth().height(60.dp),
                    Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = p.accent, strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                }

                error.isNotEmpty() -> Text(
                    error, fontSize = 12.sp, color = p.inkDim3,
                    modifier = Modifier.padding(vertical = 8.dp)
                )

                comments.isEmpty() -> Text(
                    "还没有评论，来说两句",
                    fontSize = 12.sp, color = p.inkDim3,
                    modifier = Modifier.padding(vertical = 8.dp)
                )

                else -> Column {
                    comments.forEach { c ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 7.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        c.name, fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium, color = p.ink
                                    )
                                    Spacer(Modifier.size(7.dp))
                                    Text(
                                        c.createdAt, fontSize = 10.sp, color = p.inkDim3
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(c.content, fontSize = 13.sp, color = p.inkDim)
                            }
                            if (c.canDelete) {
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            val (ok, msg) = withContext(Dispatchers.IO) {
                                                LibraryApi.deleteComment(c.id)
                                            }
                                            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                                            if (ok) reload()
                                        }
                                    }
                                ) { Text("删除", fontSize = 11.sp, color = p.danger) }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 500) text = it },
                    placeholder = { Text("写评论…", fontSize = 12.5.sp) },
                    maxLines = 3,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = p.accent,
                        unfocusedBorderColor = p.line,
                        focusedTextColor = p.ink,
                        unfocusedTextColor = p.ink
                    ),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.size(4.dp))
                IconButton(
                    enabled = text.isNotBlank() && !sending,
                    onClick = {
                        sending = true
                        scope.launch {
                            val (ok, msg) = withContext(Dispatchers.IO) {
                                LibraryApi.addComment(hash, text)
                            }
                            sending = false
                            if (ok) {
                                text = ""
                                reload()
                            } else {
                                Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) {
                    if (sending) {
                        CircularProgressIndicator(
                            color = p.accent, strokeWidth = 1.5.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            Icons.Default.Send, "发送",
                            tint = if (text.isNotBlank()) p.accent else p.inkDim3,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
