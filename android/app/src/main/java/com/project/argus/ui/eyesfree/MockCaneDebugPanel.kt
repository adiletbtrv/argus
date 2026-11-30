package com.project.argus.ui.eyesfree

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.project.argus.domain.model.CaneDirection
import kotlin.math.roundToInt

// Compact AVD emulator and jury demo control panel driving MockCaneSource and IndoorDemoController.
@Composable
fun MockCaneDebugPanel(
    isMockCaneActive: Boolean,
    mockDistanceCm: Int,
    mockDirection: CaneDirection,
    onToggleMockCane: (Boolean) -> Unit,
    onDistanceChanged: (Int) -> Unit,
    onDirectionChanged: (CaneDirection) -> Unit,
    onNextDemoStepClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sliderValue = mockDistanceCm.coerceIn(5, 200).toFloat()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Виртуальная трость (Mock)",
                color = Color(0xFFF8FAFC),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Switch(
                checked = isMockCaneActive,
                onCheckedChange = onToggleMockCane,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFF0A0E14),
                    checkedTrackColor = Color(0xFF2DD4BF),
                    uncheckedThumbColor = Color(0xFFCBD5E1),
                    uncheckedTrackColor = Color(0xFF1E293B)
                ),
                modifier = Modifier.semantics {
                    contentDescription = if (isMockCaneActive) {
                        "Виртуальная трость включена"
                    } else {
                        "Виртуальная трость выключена"
                    }
                }
            )
        }

        Text(
            text = if (mockDistanceCm <= 0) "Дистанция: > 200 см" else "Дистанция: $mockDistanceCm см",
            color = if (mockDistanceCm in 1 until 60) Color(0xFFFCA5A5) else Color(0xFFE2E8F0),
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold
        )

        Slider(
            value = sliderValue,
            onValueChange = { onDistanceChanged(it.roundToInt()) },
            valueRange = 5f..200f,
            colors = SliderDefaults.colors(
                thumbColor = Color(0xFF2DD4BF),
                activeTrackColor = Color(0xFF2DD4BF),
                inactiveTrackColor = Color(0xFF334155)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = "Ползунок дистанции виртуальной трости: $mockDistanceCm сантиметров"
                }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PresetButton(
                label = "30 см (P1)",
                containerColor = Color(0xFF991B1B),
                onClick = { onDistanceChanged(30) },
                modifier = Modifier.weight(1f)
            )
            PresetButton(
                label = "55 см (P1)",
                containerColor = Color(0xFFB45309),
                onClick = { onDistanceChanged(55) },
                modifier = Modifier.weight(1f)
            )
            PresetButton(
                label = "120 см (OK)",
                containerColor = Color(0xFF166534),
                onClick = { onDistanceChanged(120) },
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DirectionChoiceButton(
                label = "LEFT",
                selected = mockDirection == CaneDirection.LEFT,
                onClick = { onDirectionChanged(CaneDirection.LEFT) },
                modifier = Modifier.weight(1f)
            )
            DirectionChoiceButton(
                label = "CENTER",
                selected = mockDirection == CaneDirection.CENTER,
                onClick = { onDirectionChanged(CaneDirection.CENTER) },
                modifier = Modifier.weight(1f)
            )
            DirectionChoiceButton(
                label = "RIGHT",
                selected = mockDirection == CaneDirection.RIGHT,
                onClick = { onDirectionChanged(CaneDirection.RIGHT) },
                modifier = Modifier.weight(1f)
            )
        }

        Button(
            onClick = onNextDemoStepClicked,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF1D4ED8),
                contentColor = Color(0xFFF8FAFC)
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
        ) {
            Text(
                text = "Следующий шаг демо",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun PresetButton(
    label: String,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = Color(0xFFFFFFFF)
        ),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun DirectionChoiceButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (selected) Color(0xFF0F766E) else Color(0xFF111827),
            contentColor = Color(0xFFF8FAFC)
        ),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) Color(0xFF2DD4BF) else Color(0xFF475569)
        ),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
