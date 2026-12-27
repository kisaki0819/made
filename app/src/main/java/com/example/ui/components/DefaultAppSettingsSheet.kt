package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AppSettingsAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

data class DefaultPlayerStatus(
    val isDefaultAudio: Boolean = false,
    val isDefaultVideo: Boolean = false,
    val currentAudioApp: String = "未固定（每次询问）",
    val currentVideoApp: String = "未固定（每次询问）"
)

fun queryDefaultPlayerStatus(context: Context): DefaultPlayerStatus {
    val pm = context.packageManager
    val myPkg = context.packageName

    fun resolveFor(mimeType: String, sampleUri: String): Pair<Boolean, String> {
        val probeIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(sampleUri), mimeType)
            addCategory(Intent.CATEGORY_DEFAULT)
        }
        val info = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.resolveActivity(
                    probeIntent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.resolveActivity(probeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            }
        }.getOrNull()

        val resolvedPkg = info?.activityInfo?.packageName
        if (resolvedPkg == null || resolvedPkg == "android" || resolvedPkg.contains("resolver", ignoreCase = true)) {
            return false to "未固定（打开文件时询问）"
        }
        if (resolvedPkg == myPkg) {
            return true to "聆影（已设为默认）"
        }
        val label = runCatching { info.loadLabel(pm).toString() }.getOrNull()
            ?.takeIf { it.isNotBlank() } ?: "其他应用"
        return false to "当前默认：$label"
    }

    val (audioDefault, audioLabel) = resolveFor("audio/mpeg", "content://media/external/audio/media/1")
    val (videoDefault, videoLabel) = resolveFor("video/mp4", "content://media/external/video/media/1")
    return DefaultPlayerStatus(
        isDefaultAudio = audioDefault,
        isDefaultVideo = videoDefault,
        currentAudioApp = audioLabel,
        currentVideoApp = videoLabel
    )
}

fun openSystemDefaultAppsSettings(context: Context): Boolean {
    val candidates = listOf(
        Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
    )
    for (intent in candidates) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val launched = runCatching { context.startActivity(intent); true }.getOrDefault(false)
        if (launched) return true
    }
    return false
}

fun openAppDetailsDefaultOpenSettings(context: Context): Boolean {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null)
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching { context.startActivity(intent); true }.getOrDefault(false)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DefaultAppSettingsSheet(
    onEmitMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var status by remember { mutableStateOf(queryDefaultPlayerStatus(context)) }

    // Refresh live status immediately whenever returning from Android System Settings
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                status = queryDefaultPlayerStatus(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        HighRefreshRateModalEffect()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AppSettingsAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
                Column {
                    Text("设为系统默认播放器", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "在文件管理、微信或相册点击音视频时，直接用聆影无损播放",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Live status rows
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DefaultStatusRow(
                        icon = Icons.Rounded.MusicNote,
                        title = "默认音频播放器",
                        subtitle = status.currentAudioApp,
                        isDefault = status.isDefaultAudio
                    )
                    DefaultStatusRow(
                        icon = Icons.Rounded.Videocam,
                        title = "默认视频播放器",
                        subtitle = status.currentVideoApp,
                        isDefault = status.isDefaultVideo
                    )
                }
            }

            Button(
                onClick = {
                    val ok = openSystemDefaultAppsSettings(context)
                    if (!ok) onEmitMessage("当前系统不支持直接跳转，请前往「设置 → 应用 → 默认应用」设置")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_system_default_apps_button")
            ) {
                Icon(Icons.Rounded.SettingsApplications, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("前往系统「默认应用」设置")
            }

            FilledTonalButton(
                onClick = {
                    val ok = openAppDetailsDefaultOpenSettings(context)
                    if (!ok) onEmitMessage("无法打开应用详情页，请在系统设置中搜索「聆影」")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_app_default_open_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("打开聆影「应用详情 / 默认打开」")
            }

            // Practical guide for Android / MIUI / ColorOS / HarmonyOS
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "快速设为默认的小技巧",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "1. 如果系统默认应用页里有「音乐 / 视频」选项，直接选择「聆影」即可。\n" +
                            "2. 若当前系统没有单独列出音乐或视频项，可先在原有播放器应用详情里点「清除默认设置」。\n" +
                            "3. 随后在手机文件管理中点击任意歌曲或视频，在弹出窗口选择「聆影」并点「始终」，即可永久设为默认！",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun DefaultStatusRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    isDefault: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = if (isDefault) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceContainerHighest,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.size(42.dp)
        ) {
            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isDefault) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (isDefault) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = if (isDefault) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = if (isDefault) "已设为默认" else "未设为默认",
            tint = if (isDefault) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outline
        )
    }
}
