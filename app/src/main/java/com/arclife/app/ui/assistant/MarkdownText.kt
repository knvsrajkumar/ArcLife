package com.arclife.app.ui.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arclife.app.domain.MarkdownLite

/** Renders an AI reply's Markdown: headings, lists, bold/italic, inline code and code blocks. */
@Composable
fun MarkdownText(text: String, color: Color, accent: Color, codeBackground: Color) {
    val blocks = remember(text) { MarkdownLite.parse(text) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        blocks.forEach { b ->
            when (b) {
                is MarkdownLite.Block.Para -> Text(styled(b.spans, accent, codeBackground), style = MaterialTheme.typography.bodyLarge, color = color)
                is MarkdownLite.Block.Heading -> Text(
                    styled(b.spans, accent, codeBackground),
                    style = if (b.level <= 2) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = color,
                    modifier = Modifier.padding(top = 4.dp)
                )
                is MarkdownLite.Block.Bullet -> Row(Modifier.padding(start = (b.indent * 14).dp)) {
                    Text(b.marker, style = MaterialTheme.typography.bodyLarge, color = accent, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    Text(styled(b.spans, accent, codeBackground), style = MaterialTheme.typography.bodyLarge, color = color)
                }
                is MarkdownLite.Block.Code -> Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.35f))
                        .padding(12.dp)
                ) {
                    if (b.language.isNotBlank()) Text(b.language, style = MaterialTheme.typography.labelSmall, color = accent)
                    Text(
                        b.text,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        color = Color(0xFFE6EDF3),
                        softWrap = false,
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    )
                }
                MarkdownLite.Block.Gap -> Spacer(Modifier.height(4.dp))
            }
        }
    }
}

private fun styled(spans: List<MarkdownLite.Span>, accent: Color, codeBackground: Color): AnnotatedString = buildAnnotatedString {
    spans.forEach { s ->
        when (s.style) {
            MarkdownLite.Style.PLAIN -> append(s.text)
            MarkdownLite.Style.BOLD -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(s.text) }
            MarkdownLite.Style.ITALIC -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(s.text) }
            MarkdownLite.Style.BOLD_ITALIC -> withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)) { append(s.text) }
            MarkdownLite.Style.CODE -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBackground, color = accent)) { append(s.text) }
        }
    }
}
