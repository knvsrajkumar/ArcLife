package com.arclife.app.ui.appearance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arclife.app.domain.TextSpec
import com.arclife.app.domain.ThemeMode
import com.arclife.app.domain.ThemeSpec
import com.arclife.app.ui.design.ArcBackdrop
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import androidx.compose.runtime.CompositionLocalProvider
import com.arclife.app.ui.design.LocalThemeImages
import com.arclife.app.ui.design.ThemeImages
import com.arclife.app.ui.design.ThemeEmblem
import com.arclife.app.ui.design.rememberThemeImages
import com.arclife.app.ui.design.withPairing
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.GlowBarChart
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.LocalBranding
import com.arclife.app.ui.design.ProgressBar
import com.arclife.app.ui.design.ProgressRing
import com.arclife.app.ui.design.arcClickable
import com.arclife.app.ui.theme.Arc
import com.arclife.app.ui.theme.ArcThemeFromSpec

/**
 * A miniature app drawn with [spec] and [text]: header, card with ring and bar, buttons,
 * chat bubbles and a chart. It is a picture of the theme, so touches are blocked and
 * screen readers hear one description.
 */
@Composable
fun ThemePreview(
    spec: ThemeSpec,
    text: TextSpec,
    mode: ThemeMode,
    modifier: Modifier = Modifier,
    height: Dp = 360.dp
) {
    val brand = LocalBranding.current.displayName
    val images = rememberThemeImages(spec)
    ArcThemeFromSpec(spec, text.withPairing(spec), mode) {
      CompositionLocalProvider(LocalThemeImages provides images) {
        val t = Arc.tokens
        val c = t.colors
        Box(
            modifier
                .fillMaxWidth()
                .height(height)
                .clip(t.shape)
                .border(1.dp, t.glassBorder, t.shape)
                .clearAndSetSemantics { contentDescription = "Live preview of the ${spec.name} theme" }
        ) {
            ArcBackdrop()
            Column(Modifier.padding(t.space(4)), verticalArrangement = Arrangement.spacedBy(t.space(3))) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ThemeEmblem(36.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(brand, style = MaterialTheme.typography.titleLarge, color = c.heading)
                }
                GlassCard(highlight = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProgressRing(0.68f, 68.dp, stroke = 8.dp, center = "68%", description = "")
                        Spacer(Modifier.width(14.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Today's water", style = MaterialTheme.typography.titleMedium)
                            Hint("1,700 of 2,500 ml")
                            ProgressBar(0.68f)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ArcButton("Apply", {}, compact = true)
                    ArcButton("Tweak", {}, style = ArcButtonStyle.SECONDARY, compact = true)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text(
                        "Make it darker",
                        color = c.onPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp))
                            .background(t.primaryGradient)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
                Text(
                    "Done. Here's a preview.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .widthIn(max = 240.dp)
                        .clip(RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp))
                        .background(t.glassFillHigh)
                        .border(1.dp, t.glassBorder, RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
                GlowBarChart(listOf(3.0, 5.0, 4.0, 7.0, 6.0, 8.0, 5.0), description = "", height = 54.dp, target = 6.0)
            }
            // A picture, not controls: swallow taps so nothing here looks clickable but does nothing.
            Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { } })
        }
      }
    }
}

/** Small tile for the pack gallery. */
@Composable
fun PackTile(spec: ThemeSpec, selected: Boolean, mode: ThemeMode, onClick: () -> Unit) {
    // Packs have no user images; don't show the active theme's images on them.
    ArcThemeFromSpec(spec, TextSpec().withPairing(spec), mode) {
      CompositionLocalProvider(LocalThemeImages provides ThemeImages()) {
        val t = Arc.tokens
        val c = t.colors
        Box(
            Modifier
                .size(width = 128.dp, height = 164.dp)
                .arcClickable(onClick = onClick, corner = t.corner, onClickLabel = if (selected) "${spec.name}, selected" else "Apply ${spec.name}")
                .border(if (selected) 2.dp else 1.dp, if (selected) t.accentGradient else t.glassBorder, t.shape)
        ) {
            ArcBackdrop(still = true)
            Column(
                Modifier
                    .padding(10.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeEmblem(72.dp)
                Text(spec.name, style = MaterialTheme.typography.labelLarge, color = c.heading, maxLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(c.primary, c.secondary, c.accent).forEach {
                        Box(Modifier.size(12.dp).clip(RoundedCornerShape(50)).background(it))
                    }
                }
            }
        }
      }
    }
}

