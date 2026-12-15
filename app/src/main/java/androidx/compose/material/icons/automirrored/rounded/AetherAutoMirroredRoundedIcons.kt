package androidx.compose.material.icons.automirrored.rounded

import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

private fun geoMirroredIcon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = "AetherGeo.AutoMirrored.$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = true
    ).apply(block).build()

private fun ImageVector.Builder.gmStroke(
    width: Float = 1.85f,
    builder: PathBuilder.() -> Unit
) {
    path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = width,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = builder
    )
}

private var _sort: ImageVector? = null
val Icons.AutoMirrored.Rounded.Sort: ImageVector
    get() = _sort ?: geoMirroredIcon("Sort") {
        gmStroke(width = 2.0f) {
            moveTo(4.0f, 6.8f); lineTo(20.0f, 6.8f)
            moveTo(4.0f, 12.0f); lineTo(14.6f, 12.0f)
            moveTo(4.0f, 17.2f); lineTo(9.4f, 17.2f)
        }
    }.also { _sort = it }

private var _viewList: ImageVector? = null
val Icons.AutoMirrored.Rounded.ViewList: ImageVector
    get() = _viewList ?: geoMirroredIcon("ViewList") {
        gmStroke {
            moveTo(4.4f, 6.6f); lineTo(6.2f, 6.6f); moveTo(9.8f, 6.6f); lineTo(19.8f, 6.6f)
            moveTo(4.4f, 12.0f); lineTo(6.2f, 12.0f); moveTo(9.8f, 12.0f); lineTo(19.8f, 12.0f)
            moveTo(4.4f, 17.4f); lineTo(6.2f, 17.4f); moveTo(9.8f, 17.4f); lineTo(19.8f, 17.4f)
        }
    }.also { _viewList = it }

private var _volumeOff: ImageVector? = null
val Icons.AutoMirrored.Rounded.VolumeOff: ImageVector
    get() = _volumeOff ?: geoMirroredIcon("VolumeOff") {
        gmStroke {
            moveTo(4.2f, 9.6f); lineTo(7.8f, 9.6f); lineTo(12.2f, 5.8f); lineTo(12.2f, 18.2f)
            lineTo(7.8f, 14.4f); lineTo(4.2f, 14.4f); close()
            moveTo(15.6f, 9.4f); lineTo(20.4f, 14.2f)
            moveTo(20.4f, 9.4f); lineTo(15.6f, 14.2f)
        }
    }.also { _volumeOff = it }

private var _volumeUp: ImageVector? = null
val Icons.AutoMirrored.Rounded.VolumeUp: ImageVector
    get() = _volumeUp ?: geoMirroredIcon("VolumeUp") {
        gmStroke {
            moveTo(4.2f, 9.6f); lineTo(7.8f, 9.6f); lineTo(12.2f, 5.8f); lineTo(12.2f, 18.2f)
            lineTo(7.8f, 14.4f); lineTo(4.2f, 14.4f); close()
            moveTo(15.6f, 9.2f); quadTo(18.0f, 12.0f, 15.6f, 14.8f)
            moveTo(18.4f, 6.6f); quadTo(22.0f, 12.0f, 18.4f, 17.4f)
        }
    }.also { _volumeUp = it }
