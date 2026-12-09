package com.arclife.app.ui.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Original 24×24 glyphs drawn for ARC LIFE (the bundled material-icons-core set has no water,
 * food, workout or sleep symbols). Tinted by Icon like any other ImageVector.
 */
object ArcIcons {
    private fun icon(name: String, path: String, evenOdd: Boolean = false): ImageVector =
        ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(
                pathData = addPathNodes(path),
                pathFillType = if (evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
                fill = SolidColor(Color.Black)
            )
            .build()

    val Water: ImageVector by lazy {
        icon("Water", "M12,2.5 C12,2.5 5,10.2 5,14.5 A7,7 0 0,0 19,14.5 C19,10.2 12,2.5 12,2.5 Z M9,14 A3,3 0 0,0 12,18 L12,16.4 A1.6,1.6 0 0,1 10.6,14 Z", evenOdd = true)
    }
    val Food: ImageVector by lazy {
        icon("Food", "M2.5,11 H21.5 A9.5,8 0 0,1 2.5,11 Z M11,3 H13 V9 H11 Z M7,5 H9 V9 H7 Z M15,5 H17 V9 H15 Z")
    }
    val Workout: ImageVector by lazy {
        icon("Workout", "M2,10 H4 V14 H2 Z M4.5,7 H7.5 V17 H4.5 Z M7.5,11 H16.5 V13 H7.5 Z M16.5,7 H19.5 V17 H16.5 Z M20,10 H22 V14 H20 Z")
    }
    val Sleep: ImageVector by lazy {
        icon("Sleep", "M20,14.5 A8.5,8.5 0 1,1 9.5,4 A7,7 0 0,0 20,14.5 Z M15,4 H19 V5.2 L16.6,7.6 H19 V9 H15 V7.8 L17.4,5.4 H15 Z")
    }
    val Calendar: ImageVector by lazy {
        icon(
            "Calendar",
            "M5,5 H19 A2,2 0 0,1 21,7 V19 A2,2 0 0,1 19,21 H5 A2,2 0 0,1 3,19 V7 A2,2 0 0,1 5,5 Z M5,9.5 V19 H19 V9.5 Z " +
                "M7,2 H9 V6 H7 Z M15,2 H17 V6 H15 Z M7,11.5 H10.5 V15 H7 Z",
            evenOdd = true
        )
    }
    val Bell: ImageVector by lazy {
        icon("Bell", "M12,3 A6,6 0 0,1 18,9 V13 L20,16 V17 H4 V16 L6,13 V9 A6,6 0 0,1 12,3 Z M10,18.5 H14 A2,2 0 0,1 10,18.5 Z")
    }
    val Checklist: ImageVector by lazy {
        icon("Checklist", "M3.5,4.5 H7.5 V8.5 H3.5 Z M9.5,5.5 H20.5 V7.5 H9.5 Z M3.5,10.5 H7.5 V14.5 H3.5 Z M9.5,11.5 H20.5 V13.5 H9.5 Z M3.5,16.5 H7.5 V20.5 H3.5 Z M9.5,17.5 H20.5 V19.5 H9.5 Z")
    }
    val Body: ImageVector by lazy {
        icon(
            "Body",
            "M5,3 H19 A2,2 0 0,1 21,5 V19 A2,2 0 0,1 19,21 H5 A2,2 0 0,1 3,19 V5 A2,2 0 0,1 5,3 Z " +
                "M12,6 A6,6 0 0,0 6,12 H8.4 A3.6,3.6 0 0,1 11,8.6 L12.4,12 L13.8,11.4 L12.6,8.6 A3.6,3.6 0 0,1 15.6,12 H18 A6,6 0 0,0 12,6 Z",
            evenOdd = true
        )
    }
    val Coach: ImageVector by lazy {
        icon(
            "Coach",
            "M4,4 H20 A2,2 0 0,1 22,6 V15 A2,2 0 0,1 20,17 H11 L6,21 V17 H4 A2,2 0 0,1 2,15 V6 A2,2 0 0,1 4,4 Z " +
                "M7,9.5 A1.5,1.5 0 1,0 7,9.51 Z M12,9.5 A1.5,1.5 0 1,0 12,9.51 Z M17,9.5 A1.5,1.5 0 1,0 17,9.51 Z",
            evenOdd = true
        )
    }
    val Stats: ImageVector by lazy {
        icon("Stats", "M3.5,13 H7 V20.5 H3.5 Z M10.25,8 H13.75 V20.5 H10.25 Z M17,3.5 H20.5 V20.5 H17 Z")
    }
    val Plan: ImageVector by lazy {
        icon("Plan", "M12,2 A10,10 0 1,0 12,22 A10,10 0 1,0 12,2 Z M11,6 V13 L16.2,16.1 L17.2,14.4 L13,11.9 V6 Z", evenOdd = true)
    }
    val Spark: ImageVector by lazy {
        icon("Spark", "M12,2 L14.2,9.8 L22,12 L14.2,14.2 L12,22 L9.8,14.2 L2,12 L9.8,9.8 Z")
    }
    val Palette: ImageVector by lazy {
        icon(
            "Palette",
            "M12,2 A10,10 0 0,0 12,22 C13.4,22 14,21 13.6,19.9 C13.1,18.6 14,17.5 15.4,17.5 H17 A5,5 0 0,0 22,12.5 C22,6.7 17.5,2 12,2 Z " +
                "M7,10 A1.6,1.6 0 1,0 7,10.01 Z M10,6.5 A1.6,1.6 0 1,0 10,6.51 Z M15,6.5 A1.6,1.6 0 1,0 15,6.51 Z M18,10.5 A1.6,1.6 0 1,0 18,10.51 Z",
            evenOdd = true
        )
    }
}
