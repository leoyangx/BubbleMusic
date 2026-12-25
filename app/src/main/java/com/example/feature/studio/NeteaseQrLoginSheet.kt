package com.example.feature.studio

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.remote.QrLoginSession
import com.example.data.remote.QrPollState
import com.example.ui.theme.GlassWhite16
import com.example.ui.theme.GlassWhite24
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SodaMint

/**
 * NetEase Cloud Music QR Code Login Bottom Sheet:
 *  - Renders live base64 QR image returned by /login/qr/create?qrimg=true
 *  - Real-time polling status: 等待扫码 / 已扫码待手机确认 / 已过期点击刷新 / 登录成功
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NeteaseQrLoginSheet(
    qrSession: QrLoginSession?,
    pollState: QrPollState,
    isLoading: Boolean,
    onRefreshQr: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val qrBitmap = remember(qrSession?.qrImageBase64) {
        val raw = qrSession?.qrImageBase64.orEmpty()
        if (raw.isBlank()) null
        else runCatching {
            val pureBase64 = raw.substringAfter("base64,", raw)
            val bytes = Base64.decode(pureBase64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = InkPrimary,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(GlassWhite24)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp)
                .testTag("netease_qr_login_sheet"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.QrCode2,
                    contentDescription = null,
                    tint = SodaMint,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "网易云音乐扫码登录",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = InkPrimary
                )
            }

            Text(
                text = "登录后同步你的网易云歌单、每日推荐，并解锁账号黑胶无损音质",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary,
                textAlign = TextAlign.Center
            )

            // Crisp White QR Card
            Box(
                modifier = Modifier
                    .size(214.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.White)
                    .border(1.5.dp, SodaMint.copy(alpha = 0.45f), RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center
            ) {
                when {
                    isLoading -> {
                        CircularProgressIndicator(color = Color(0xFF151822), strokeWidth = 2.8.dp)
                    }
                    qrBitmap != null -> {
                        Image(
                            bitmap = qrBitmap,
                            contentDescription = "网易云登录二维码",
                            modifier = Modifier
                                .size(192.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        if (pollState is QrPollState.Expired) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(Color.Black.copy(alpha = 0.72f))
                                    .clickable(onClick = onRefreshQr),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "刷新二维码",
                                        tint = SodaMint,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Text(
                                        text = "二维码已过期\n点击刷新",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .clickable(onClick = onRefreshQr)
                                .padding(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "重试",
                                tint = Color(0xFF1A1C24),
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = "加载失败，点击重试",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFF1A1C24)
                            )
                        }
                    }
                }
            }

            // Live Polling Status Pill
            val (statusText, statusColor) = when (pollState) {
                is QrPollState.WaitingScan -> "请打开「网易云音乐」App 扫一扫上方二维码" to InkSecondary
                is QrPollState.WaitingConfirm -> {
                    val who = pollState.nickname.ifBlank { "账号" }
                    "已扫码（$who），请在网易云 App 点击确认登录" to SodaMint
                }
                is QrPollState.Expired -> "二维码已过期，请点击刷新重新获取" to Color(0xFFFF8A8A)
                is QrPollState.Success -> "登录成功，正在同步歌单与音质权益…" to SodaMint
                is QrPollState.Failed -> pollState.message to Color(0xFFFF8A8A)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (pollState is QrPollState.WaitingConfirm || pollState is QrPollState.Success) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = SodaMint,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                    color = statusColor,
                    textAlign = TextAlign.Center
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(GlassWhite16)
                        .clickable(onClick = onRefreshQr),
                    contentAlignment = Alignment.Center
                ) {
                    Text("刷新二维码", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Text("暂不登录", style = MaterialTheme.typography.labelLarge, color = InkMuted)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
