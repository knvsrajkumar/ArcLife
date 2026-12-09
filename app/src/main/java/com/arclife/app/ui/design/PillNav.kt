package com.arclife.app.ui.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arclife.app.ui.theme.Arc

/** Extra bottom space a screen must leave so its last item isn't hidden by the floating nav. */
val LocalBottomBarSpace = compositionLocalOf { 0.dp }

/** Height the floating pill nav takes above the system navigation bar. */
val PillNavHeight: Dp = 88.dp

class NavItem(val label: String, val icon: ImageVector)

/**
 * Floating glass pill navigation. The active indicator morphs between tabs: its leading
 * edge springs ahead and the trailing edge follows, so it stretches and then settles.
 */
@Composable
fun PillNavBar(items: List<NavItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val t = Arc.tokens
    val c = t.colors
    val count = items.size.coerceAtLeast(1)
    val sel = selected.coerceIn(-1, count - 1)
    var last by remember { mutableIntStateOf(sel.coerceAtLeast(0)) }
    val target = if (sel < 0) last else sel
    val goingRight = target >= last
    LaunchedEffect(target) { last = target }
    val fast = if (t.animate) spring<Float>(dampingRatio = 0.75f, stiffness = 700f) else tween(0)
    val slow = if (t.animate) spring<Float>(dampingRatio = 0.85f, stiffness = 180f) else tween(0)
    val left by animateFloatAsState(target.toFloat(), if (goingRight) slow else fast, label = "navLeft")
    val right by animateFloatAsState(target + 1f, if (goingRight) fast else slow, label = "navRight")
    val pill = RoundedCornerShape(100.dp)

    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .height(64.dp)
            .glow(c.primary, t.glow * 0.45f, 32.dp, 12.dp)
            .clip(pill)
            .background(t.glassFillHigh)
            .border(1.dp, t.glassBorder, pill)
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(6.dp)) {
            val slot = maxWidth / count
            if (sel >= 0) {
                Box(
                    Modifier
                        .offset(x = slot * left)
                        .width(slot * (right - left).coerceAtLeast(0.2f))
                        .fillMaxHeight()
                        .glow(c.accent, t.glow * 0.6f, 28.dp, 8.dp)
                        .clip(pill)
                        .background(t.primaryGradient)
                )
            }
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly) {
                items.forEachIndexed { i, item ->
                    val isSel = i == sel
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .arcClickable(onClick = { onSelect(i) }, corner = 28.dp, role = Role.Tab, onClickLabel = item.label)
                            .semantics { this.selected = isSel },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(item.icon, contentDescription = null, tint = if (isSel) c.onPrimary else c.muted, modifier = Modifier.size(22.dp))
                        Text(
                            item.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSel) c.onPrimary else c.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
