package mihon.icons.custommaterialsymbols.rounded

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import mihon.icons.custommaterialsymbols.CustomMaterialSymbols

// ANZ -->
val CustomMaterialSymbols.Rounded.FolderReindex: ImageVector
    get() = folderReindexIcon

private val folderReindexIcon by lazy {
    ImageVector.Builder(
        name = "CustomMaterialSymbols.Rounded.FolderReindex",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(10f, 19f)
            horizontalLineTo(4f)
            quadTo(2f, 19f, 2f, 17f)
            verticalLineTo(6f)
            quadTo(2f, 4f, 4f, 4f)
            horizontalLineTo(9f)
            lineTo(11f, 6f)
            horizontalLineTo(20f)
            quadTo(22f, 6f, 22f, 8f)
            verticalLineTo(10f)

            moveTo(8f, 9f)
            verticalLineTo(15f)
            moveTo(5.5f, 12.5f)
            lineTo(8f, 15f)
            lineTo(10.5f, 12.5f)

            moveTo(21.5f, 15f)
            arcTo(4.25f, 4.25f, 0f, true, false, 21.5f, 19f)
            moveTo(21.5f, 12f)
            verticalLineTo(15f)
            horizontalLineTo(18.5f)
        }
    }.build()
}
// ANZ <--
