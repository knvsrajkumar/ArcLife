package com.arclife.app.ui.appearance

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.arclife.app.domain.BrandingRules
import com.arclife.app.domain.CropRect
import com.arclife.app.domain.LogoShape
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.design.ArcChip
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.LabeledSlider
import com.arclife.app.ui.theme.Arc
import kotlin.math.roundToInt

/** Drag to move, pinch (or the slider) to zoom; the circle or rounded square shows the result. */
@Composable
fun LogoCropDialog(
    source: Bitmap,
    shape: LogoShape,
    busy: Boolean,
    onShape: (LogoShape) -> Unit,
    onSave: (CropRect) -> Unit,
    onCancel: () -> Unit
) {
    val t = Arc.tokens
    val image = remember(source) { source.asImageBitmap() }
    val w = source.width
    val h = source.height
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var viewport by remember { mutableFloatStateOf(0f) }

    fun clamp(p: Offset, z: Float): Offset {
        if (viewport <= 0f) return p
        val s = BrandingRules.coverScale(w, h, viewport) * z
        val mx = BrandingRules.maxPan(w, s, viewport)
        val my = BrandingRules.maxPan(h, s, viewport)
        return Offset(p.x.coerceIn(-mx, mx), p.y.coerceIn(-my, my))
    }

    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxWidth(0.94f)
                .clip(t.shape)
                .background(t.colors.surfaceHigh)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Crop your logo", style = MaterialTheme.typography.titleLarge, color = t.colors.heading)
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black)
                    .onSizeChanged { viewport = it.width.toFloat() }
                    .pointerInput(source) {
                        detectTransformGestures { _, panChange, zoomChange, _ ->
                            val z = (zoom * zoomChange).coerceIn(1f, 8f)
                            zoom = z
                            pan = clamp(pan + panChange, z)
                        }
                    }
                    .semantics { contentDescription = "Crop area. Drag to move the picture, pinch or use the slider to zoom." }
                    .drawBehind {
                        val v = size.width
                        val scale = BrandingRules.coverScale(w, h, v) * zoom
                        val dw = w * scale
                        val dh = h * scale
                        val left = v / 2f - dw / 2f + pan.x
                        val top = v / 2f - dh / 2f + pan.y
                        drawImage(
                            image,
                            srcOffset = IntOffset.Zero,
                            srcSize = IntSize(w, h),
                            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                            dstSize = IntSize(dw.roundToInt(), dh.roundToInt())
                        )
                        val mask = Path().apply {
                            if (shape == LogoShape.CIRCLE) addOval(Rect(0f, 0f, v, v))
                            else addRoundRect(RoundRect(Rect(0f, 0f, v, v), CornerRadius(v * 0.22f, v * 0.22f)))
                        }
                        clipPath(mask, clipOp = ClipOp.Difference) { drawRect(Color.Black.copy(alpha = 0.6f)) }
                        drawPath(mask, Color.White.copy(alpha = 0.9f), style = Stroke(2.dp.toPx()))
                    }
            )
            LabeledSlider("Zoom", zoom, 1f..8f, "${"%.1f".format(zoom)}×", { z ->
                zoom = z
                pan = clamp(pan, z)
            })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LogoShape.entries.forEach { s -> ArcChip(s.label, selected = shape == s, onClick = { onShape(s) }) }
            }
            Hint("Your logo stays on this phone (and in your own backups).")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ArcButton("Cancel", onCancel, style = ArcButtonStyle.GHOST, modifier = Modifier.weight(1f))
                ArcButton("Centre", { zoom = 1f; pan = Offset.Zero }, style = ArcButtonStyle.SECONDARY, modifier = Modifier.weight(1f))
                ArcButton(
                    if (busy) "Saving…" else "Save",
                    { if (viewport > 0f) onSave(BrandingRules.cropRect(w, h, viewport, zoom, pan.x, pan.y)) },
                    enabled = !busy && viewport > 0f,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
