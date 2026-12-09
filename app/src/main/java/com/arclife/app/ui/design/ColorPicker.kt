package com.arclife.app.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.arclife.app.domain.ColorMath
import com.arclife.app.domain.DesignRules
import com.arclife.app.domain.ThemeCodec
import kotlin.math.roundToInt

private fun hsvOf(c: Long): FloatArray {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV((c and 0xFFFFFFFFL).toInt(), hsv)
    return hsv
}

private fun colorOf(h: Float, s: Float, v: Float): Long =
    DesignRules.opaque(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)).toLong() and 0xFFFFFFFFL)

/** Hue / saturation / brightness picker with hex entry and quick swatches. */
@Composable
fun ColorPickerDialog(
    title: String,
    initial: Long,
    presets: List<Long>,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val start = remember { hsvOf(initial) }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var sat by remember { mutableFloatStateOf(start[1]) }
    var value by remember { mutableFloatStateOf(start[2]) }
    var hex by remember { mutableStateOf(ThemeCodec.hex(initial).removePrefix("#FF")) }
    val current = colorOf(hue, sat, value)

    fun setFrom(c: Long) {
        val hsv = hsvOf(c)
        hue = hsv[0]; sat = hsv[1]; value = hsv[2]
        hex = ThemeCodec.hex(c).removePrefix("#FF")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(current))
                        .semantics { contentDescription = "Chosen colour #$hex" }
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Brush.horizontalGradient((0..6).map { Color(colorOf(it * 60f % 360f, 1f, 1f)) }))
                )
                LabeledSlider("Hue", hue, 0f..360f, "${hue.roundToInt()}°", { hue = it; hex = ThemeCodec.hex(colorOf(it, sat, value)).removePrefix("#FF") })
                LabeledSlider("Saturation", sat, 0f..1f, "${(sat * 100).roundToInt()}%", { sat = it; hex = ThemeCodec.hex(colorOf(hue, it, value)).removePrefix("#FF") })
                LabeledSlider("Brightness", value, 0f..1f, "${(value * 100).roundToInt()}%", { value = it; hex = ThemeCodec.hex(colorOf(hue, sat, it)).removePrefix("#FF") })
                OutlinedTextField(
                    value = hex,
                    onValueChange = { raw ->
                        val clean = raw.removePrefix("#").take(6)
                        hex = clean
                        ThemeCodec.color(clean)?.let { c ->
                            val hsv = hsvOf(c)
                            hue = hsv[0]; sat = hsv[1]; value = hsv[2]
                        }
                    },
                    label = { Text("Hex (RRGGBB)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (presets.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(presets) { p ->
                            Box(
                                Modifier
                                    .size(40.dp)
                                    .arcClickable(onClick = { setFrom(p) }, corner = 20.dp, onClickLabel = "Use ${ThemeCodec.hex(p)}")
                                    .padding(4.dp)
                            ) { Swatch(Color(p), 32.dp) }
                        }
                    }
                }
                val lum = ColorMath.luminance(current)
                Hint(if (lum < 0.03) "Very dark colour" else if (lum > 0.85) "Very light colour" else "Text colours are adjusted automatically if needed.")
            }
        },
        confirmButton = { TextButton(onClick = { onPick(current) }) { Text("Use colour") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** Swatch + label + hex row that opens the picker. */
@Composable
fun ColorRow(label: String, color: Long, onClick: () -> Unit) {
    val t = com.arclife.app.ui.theme.Arc.tokens
    Row(
        Modifier
            .fillMaxWidth()
            .arcClickable(onClick = onClick, corner = t.cornerSmall, onClickLabel = "Change $label")
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Swatch(Color(color), 32.dp)
        Text(label, modifier = Modifier.weight(1f))
        Hint(ThemeCodec.hex(color).replace("#FF", "#"))
    }
}
