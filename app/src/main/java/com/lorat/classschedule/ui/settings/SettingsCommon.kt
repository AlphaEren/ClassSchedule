@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.lorat.classschedule.ui.settings

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorat.classschedule.i18n.Text
import com.lorat.classschedule.ui.argbOrNull
import com.lorat.classschedule.ui.components.AppChoiceRow
import com.lorat.classschedule.ui.components.AppRow
import com.lorat.classschedule.ui.components.AppSection
import com.lorat.classschedule.ui.components.AppSliderRow
import com.lorat.classschedule.ui.components.AppSwitchRow
import com.lorat.classschedule.ui.toArgbLong

/** 带标题的设置分组卡片。 */
@Composable
fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    AppSection(title = title, content = content)
}

@Composable
fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    subtitle: String = "",
    onChange: (Boolean) -> Unit,
) {
    AppSwitchRow(title = title, checked = checked, subtitle = subtitle, onChange = onChange)
}

@Composable
fun SettingsNavRow(title: String, value: String = "", subtitle: String = "", onClick: () -> Unit) {
    AppRow(title = title, subtitle = subtitle, value = value, onClick = onClick)
}

@Composable
fun SettingsSliderRow(
    title: String,
    value: Int,
    range: IntRange,
    suffix: String = "",
    step: Int = 1,
    onChange: (Int) -> Unit,
) {
    AppSliderRow(title = title, value = value, range = range, suffix = suffix, step = step, onChange = onChange)
}

@Composable
fun SettingsChoiceRow(
    title: String,
    options: List<Pair<Int, String>>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    AppChoiceRow(title = title, options = options, selected = selected, onSelect = onSelect)
}

@Composable
fun SettingsColorRow(title: String, value: Long, onPick: (Long) -> Unit) {
    var showDialog by remember { mutableStateOf(false) }
    AppRow(
        title = title,
        value = if (value == 0L) "跟随默认" else "",
        onClick = { showDialog = true },
        chevron = false,
        trailing = {
            Box(
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(argbOrNull(value) ?: MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
            )
        },
    )
    if (showDialog) {
        ColorPickerDialog(
            value = value,
            onPick = { onPick(it); showDialog = false },
            onDismiss = { showDialog = false },
        )
    }
}

/** 预设色板。 */
private val PickerColors = listOf(
    Color(0xFF000000), Color(0xFF5F6368), Color(0xFF9AA0A6), Color(0xFFFFFFFF),
    Color(0xFFEF6C6C), Color(0xFFF2A03D), Color(0xFF8FA31E), Color(0xFF57BB8A),
    Color(0xFF4FB3C7), Color(0xFF5B8DEF), Color(0xFF9B6BDF), Color(0xFFE06CA8),
    Color(0xFFB71C1C), Color(0xFFE65100), Color(0xFF33691E), Color(0xFF00695C),
    Color(0xFF0D47A1), Color(0xFF4A148C), Color(0xFF880E4F), Color(0xFF3E2723),
)

@Composable
private fun ColorPickerDialog(value: Long, onPick: (Long) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择颜色") },
        text = {
            Column {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(PickerColors) { color ->
                        val packed = color.toArgbLong()
                        val ring = if (packed == value) {
                            Modifier.border(3.dp, MaterialTheme.colorScheme.primary, CircleShape)
                        } else {
                            Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        }
                        Box(
                            Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(color)
                                .then(ring)
                                .clickable { onPick(packed) },
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { onPick(0L) }) { Text("恢复默认（跟随主题）") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
    )
}
