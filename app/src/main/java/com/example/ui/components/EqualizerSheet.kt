package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.EqualizerConfig
import com.example.model.EqualizerPreset
import kotlin.math.roundToInt

private val EQ_BAND_LABELS = listOf(
    "60 Hz · 超低音",
    "230 Hz · 低频厚实度",
    "910 Hz · 中频人声",
    "3.6 kHz · 乐器清晰度",
    "14 kHz · 高频空气感"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EqualizerSheet(
    config: EqualizerConfig,
    onUpdateConfig: ((EqualizerConfig) -> EqualizerConfig) -> Unit,
    onDismiss: () -> Unit
) {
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
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Equalizer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text("音效均衡器", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = if (config.enabled) "已开启 · ${config.preset.label}" else "当前为无损原声直出",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = config.enabled,
                    onCheckedChange = { on -> onUpdateConfig { it.copy(enabled = on) } },
                    modifier = Modifier.testTag("eq_master_switch")
                )
            }

            Text(
                text = "预设音效风格",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EqualizerPreset.entries.filter { it != EqualizerPreset.CUSTOM }.forEach { preset ->
                    FilterChip(
                        selected = config.enabled && config.preset == preset,
                        onClick = {
                            onUpdateConfig {
                                it.copy(
                                    enabled = true,
                                    preset = preset,
                                    bandLevelsDb = preset.bandLevelsDb,
                                    bassBoostStrength = preset.defaultBass,
                                    virtualizerStrength = preset.defaultVirtualizer
                                )
                            }
                        },
                        label = { Text(preset.label) },
                        modifier = Modifier.testTag("eq_preset_${preset.name.lowercase()}")
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = config.preset.desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }

            HorizontalDivider()

            Text(
                text = "声场与低音增强",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )

            Smooth120HzLabeledSlider(
                title = "重低音增强",
                subtitle = "加强低频鼓点下潜与弹性，佩戴耳机效果更明显",
                value = config.bassBoostStrength.toFloat(),
                valueRange = 0f..100f,
                valueFormatter = { "${it.roundToInt()}%" },
                onCommit = { v ->
                    onUpdateConfig {
                        it.copy(
                            enabled = true,
                            bassBoostStrength = v.roundToInt().coerceIn(0, 100)
                        )
                    }
                }
            )

            Smooth120HzLabeledSlider(
                title = "3D 环绕声场",
                subtitle = "拓宽左右声道空间感，营造立体听感",
                value = config.virtualizerStrength.toFloat(),
                valueRange = 0f..100f,
                valueFormatter = { "${it.roundToInt()}%" },
                onCommit = { v ->
                    onUpdateConfig {
                        it.copy(
                            enabled = true,
                            virtualizerStrength = v.roundToInt().coerceIn(0, 100)
                        )
                    }
                }
            )

            HorizontalDivider()

            Text(
                text = "5 段专业频响微调 (-12 dB ~ +12 dB)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )

            EQ_BAND_LABELS.forEachIndexed { idx, label ->
                val bandVal = config.bandLevelsDb.getOrElse(idx) { 0f }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = String.format("%+.1f dB", bandVal),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Smooth120HzSlider(
                        value = bandVal,
                        valueRange = -12f..12f,
                        onValueChangeFinished = { newDb ->
                            onUpdateConfig { cur ->
                                val nextBands = cur.bandLevelsDb.toMutableList()
                                while (nextBands.size < 5) nextBands.add(0f)
                                nextBands[idx] = (newDb * 2f).roundToInt() / 2f
                                cur.copy(
                                    enabled = true,
                                    preset = EqualizerPreset.CUSTOM,
                                    bandLevelsDb = nextBands
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    onUpdateConfig { EqualizerConfig(enabled = false, preset = EqualizerPreset.FLAT) }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("eq_reset_button")
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("重置为原声直出")
            }
        }
    }
}
