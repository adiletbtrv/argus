package com.project.argus.ui.eyesfree

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.project.argus.domain.audio.AudioPriorityRouter
import com.project.argus.domain.model.CaneDirection
import com.project.argus.ui.theme.TelemetryReading
import kotlin.math.roundToInt

@Composable
fun MockCaneDebugPanel(
    isMockCaneActive: Boolean,
    mockDistanceCm: Int,
    mockDirection: CaneDirection,
    onToggleMockCane: (Boolean) -> Unit,
    onDistanceChanged: (Int) -> Unit,
    onDirectionChanged: (CaneDirection) -> Unit,
    onNextDemoStepClicked: () -> Unit,
    demoActionLabel: String,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Виртуальная трость", style = type.titleLarge, modifier = Modifier.semantics { heading() })
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .toggleable(value = isMockCaneActive, role = Role.Switch, onValueChange = onToggleMockCane),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Использовать Mock", modifier = Modifier.weight(1f))
            Switch(checked = isMockCaneActive, onCheckedChange = null)
        }

        val critical = mockDistanceCm in 1 until AudioPriorityRouter.CRITICAL_SONAR_THRESHOLD_CM
        Column {
            Text(if (critical) "Стоп, препятствие" else "Дистанция сонара", style = type.titleMedium)
            Text(
                if (mockDistanceCm > 0) "$mockDistanceCm см" else "Нет эха",
                color = if (critical) colors.error else colors.onSurface,
                style = TelemetryReading
            )
        }
        Slider(
            value = mockDistanceCm.coerceIn(5, 200).toFloat(),
            onValueChange = { onDistanceChanged(it.roundToInt()) },
            valueRange = 5f..200f,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics {
                contentDescription = "Дистанция виртуальной трости, в сантиметрах"
            }
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (distance in listOf(30, 55, 120)) {
                OutlinedButton(
                    onClick = { onDistanceChanged(distance) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text("$distance см")
                }
            }
        }

        Text("Наклон", style = type.titleMedium)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for ((direction, label) in listOf(
                CaneDirection.LEFT to "Влево",
                CaneDirection.CENTER to "Прямо",
                CaneDirection.RIGHT to "Вправо"
            )) {
                val isSelected = mockDirection == direction
                OutlinedButton(
                    onClick = { onDirectionChanged(direction) },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { selected = isSelected },
                    border = BorderStroke(
                        if (isSelected) 2.dp else 1.dp,
                        if (isSelected) colors.secondary else colors.outline
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(label)
                }
            }
        }

        OutlinedButton(
            onClick = onNextDemoStepClicked,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = MaterialTheme.shapes.small
        ) {
            Text(demoActionLabel)
        }
    }
}
