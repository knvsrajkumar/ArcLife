package com.arclife.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.arclife.app.ui.design.GlowBarChart
import com.arclife.app.ui.design.GlowLineChart

/** Bar chart (Canvas, animated entry, gradient bars). [target] draws a dashed guide line. */
@Composable
fun BarChart(values: List<Double>, description: String, modifier: Modifier = Modifier, target: Double? = null) {
    GlowBarChart(values, description, modifier, target)
}

/** Line chart (Canvas, animated draw-in, glowing gradient line). */
@Composable
fun LineChart(values: List<Double>, description: String, modifier: Modifier = Modifier) {
    GlowLineChart(values, description, modifier)
}
