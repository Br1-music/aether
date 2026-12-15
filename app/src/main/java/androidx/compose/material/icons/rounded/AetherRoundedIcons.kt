package androidx.compose.material.icons.rounded

import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Unified Aether Linear Geometric Icon Pack (precision 1.8dp stroke & sculpted geometric fills)
 * replacing legacy Material Rounded extended icons across Settings, Profiles, Details, and Player.
 */
private fun geoIcon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = "AetherGeo.$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()

private fun ImageVector.Builder.gStroke(
    strokeWidth: Float = 1.8f,
    builder: PathBuilder.() -> Unit
) {
    path(
        stroke = SolidColor(Color.Black),
        strokeLineWidth = strokeWidth,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = builder
    )
}

private fun ImageVector.Builder.gFill(
    evenOdd: Boolean = false,
    builder: PathBuilder.() -> Unit
) {
    path(
        fill = SolidColor(Color.Black),
        pathFillType = if (evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
        pathBuilder = builder
    )
}

private var _accessTime: ImageVector? = null
val Icons.Rounded.AccessTime: ImageVector
    get() = _accessTime ?: geoIcon("AccessTime") {
        gStroke {
            moveTo(12f, 3.4f); arcTo(8.6f, 8.6f, 0f, true, true, 11.99f, 3.4f); close()
            moveTo(12f, 7.6f); lineTo(12f, 12.2f); lineTo(15.4f, 14f)
        }
    }.also { _accessTime = it }

val Icons.Rounded.Schedule: ImageVector get() = Icons.Rounded.AccessTime

private var _apps: ImageVector? = null
val Icons.Rounded.Apps: ImageVector
    get() = _apps ?: geoIcon("Apps") {
        gStroke {
            for (y in listOf(4.2f, 10.4f, 16.6f)) {
                for (x in listOf(4.2f, 10.4f, 16.6f)) {
                    moveTo(x + 0.7f, y); lineTo(x + 2.5f, y)
                    quadTo(x + 3.2f, y, x + 3.2f, y + 0.7f); lineTo(x + 3.2f, y + 2.5f)
                    quadTo(x + 3.2f, y + 3.2f, x + 2.5f, y + 3.2f); lineTo(x + 0.7f, y + 3.2f)
                    quadTo(x, y + 3.2f, x, y + 2.5f); lineTo(x, y + 0.7f)
                    quadTo(x, y, x + 0.7f, y); close()
                }
            }
        }
    }.also { _apps = it }

private var _audiotrack: ImageVector? = null
val Icons.Rounded.Audiotrack: ImageVector
    get() = _audiotrack ?: geoIcon("Audiotrack") {
        gStroke {
            moveTo(11f, 16.5f); arcTo(2.7f, 2.7f, 0f, true, true, 10.99f, 16.5f); close()
            moveTo(13.7f, 16.5f); lineTo(13.7f, 5.2f); lineTo(19.2f, 4.0f); lineTo(19.2f, 8.0f); lineTo(13.7f, 9.2f)
        }
    }.also { _audiotrack = it }

private var _bookmark: ImageVector? = null
val Icons.Rounded.Bookmark: ImageVector
    get() = _bookmark ?: geoIcon("Bookmark") {
        gFill {
            moveTo(7.0f, 3.4f); lineTo(17.0f, 3.4f); quadTo(18.6f, 3.4f, 18.6f, 5.0f)
            lineTo(18.6f, 20.4f); lineTo(12.0f, 16.6f); lineTo(5.4f, 20.4f)
            lineTo(5.4f, 5.0f); quadTo(5.4f, 3.4f, 7.0f, 3.4f); close()
        }
    }.also { _bookmark = it }

private var _bookmarkBorder: ImageVector? = null
val Icons.Rounded.BookmarkBorder: ImageVector
    get() = _bookmarkBorder ?: geoIcon("BookmarkBorder") {
        gStroke {
            moveTo(7.2f, 3.8f); lineTo(16.8f, 3.8f); quadTo(18.2f, 3.8f, 18.2f, 5.2f)
            lineTo(18.2f, 20.0f); lineTo(12.0f, 16.4f); lineTo(5.8f, 20.0f)
            lineTo(5.8f, 5.2f); quadTo(5.8f, 3.8f, 7.2f, 3.8f); close()
        }
    }.also { _bookmarkBorder = it }

private var _calendarToday: ImageVector? = null
val Icons.Rounded.CalendarToday: ImageVector
    get() = _calendarToday ?: geoIcon("CalendarToday") {
        gStroke {
            moveTo(5.4f, 5.2f); lineTo(18.6f, 5.2f); quadTo(20.4f, 5.2f, 20.4f, 7.0f)
            lineTo(20.4f, 18.6f); quadTo(20.4f, 20.4f, 18.6f, 20.4f)
            lineTo(5.4f, 20.4f); quadTo(3.6f, 20.4f, 3.6f, 18.6f)
            lineTo(3.6f, 7.0f); quadTo(3.6f, 5.2f, 5.4f, 5.2f); close()
            moveTo(3.6f, 10.0f); lineTo(20.4f, 10.0f)
            moveTo(8.2f, 3.2f); lineTo(8.2f, 6.4f); moveTo(15.8f, 3.2f); lineTo(15.8f, 6.4f)
            moveTo(8.4f, 14.6f); lineTo(11.2f, 14.6f)
        }
    }.also { _calendarToday = it }

val Icons.Rounded.CalendarMonth: ImageVector get() = Icons.Rounded.CalendarToday

private var _closedCaption: ImageVector? = null
val Icons.Rounded.ClosedCaption: ImageVector
    get() = _closedCaption ?: geoIcon("ClosedCaption") {
        gStroke {
            moveTo(4.6f, 5.2f); lineTo(19.4f, 5.2f); quadTo(21.0f, 5.2f, 21.0f, 6.8f)
            lineTo(21.0f, 17.2f); quadTo(21.0f, 18.8f, 19.4f, 18.8f)
            lineTo(4.6f, 18.8f); quadTo(3.0f, 18.8f, 3.0f, 17.2f)
            lineTo(3.0f, 6.8f); quadTo(3.0f, 5.2f, 4.6f, 5.2f); close()
            moveTo(10.6f, 9.8f); lineTo(8.2f, 9.8f); quadTo(7.4f, 9.8f, 7.4f, 10.6f)
            lineTo(7.4f, 13.4f); quadTo(7.4f, 14.2f, 8.2f, 14.2f); lineTo(10.6f, 14.2f)
            moveTo(16.6f, 9.8f); lineTo(14.2f, 9.8f); quadTo(13.4f, 9.8f, 13.4f, 10.6f)
            lineTo(13.4f, 13.4f); quadTo(13.4f, 14.2f, 14.2f, 14.2f); lineTo(16.6f, 14.2f)
        }
    }.also { _closedCaption = it }

private var _subtitles: ImageVector? = null
val Icons.Rounded.Subtitles: ImageVector
    get() = _subtitles ?: geoIcon("Subtitles") {
        gStroke {
            moveTo(4.6f, 5.2f); lineTo(19.4f, 5.2f); quadTo(21.0f, 5.2f, 21.0f, 6.8f)
            lineTo(21.0f, 17.2f); quadTo(21.0f, 18.8f, 19.4f, 18.8f)
            lineTo(4.6f, 18.8f); quadTo(3.0f, 18.8f, 3.0f, 17.2f)
            lineTo(3.0f, 6.8f); quadTo(3.0f, 5.2f, 4.6f, 5.2f); close()
            moveTo(6.6f, 12.8f); lineTo(11.8f, 12.8f); moveTo(14.8f, 12.8f); lineTo(17.4f, 12.8f)
            moveTo(6.6f, 15.8f); lineTo(9.2f, 15.8f); moveTo(12.2f, 15.8f); lineTo(17.4f, 15.8f)
        }
    }.also { _subtitles = it }

private var _deleteOutline: ImageVector? = null
val Icons.Rounded.DeleteOutline: ImageVector
    get() = _deleteOutline ?: geoIcon("DeleteOutline") {
        gStroke {
            moveTo(4.6f, 6.6f); lineTo(19.4f, 6.6f)
            moveTo(9.0f, 6.6f); lineTo(9.0f, 4.4f); quadTo(9.0f, 3.8f, 9.6f, 3.8f)
            lineTo(14.4f, 3.8f); quadTo(15.0f, 3.8f, 15.0f, 4.4f); lineTo(15.0f, 6.6f)
            moveTo(6.6f, 6.6f); lineTo(7.4f, 18.8f); quadTo(7.5f, 20.2f, 8.9f, 20.2f)
            lineTo(15.1f, 20.2f); quadTo(16.5f, 20.2f, 16.6f, 18.8f); lineTo(17.4f, 6.6f)
            moveTo(10.2f, 10.6f); lineTo(10.2f, 16.4f); moveTo(13.8f, 10.6f); lineTo(13.8f, 16.4f)
        }
    }.also { _deleteOutline = it }

private var _deleteSweep: ImageVector? = null
val Icons.Rounded.DeleteSweep: ImageVector
    get() = _deleteSweep ?: geoIcon("DeleteSweep") {
        gStroke {
            moveTo(3.4f, 7.2f); lineTo(13.8f, 7.2f)
            moveTo(6.2f, 7.2f); lineTo(6.2f, 5.0f); lineTo(11.0f, 5.0f); lineTo(11.0f, 7.2f)
            moveTo(4.8f, 7.2f); lineTo(5.6f, 18.8f); lineTo(11.6f, 18.8f); lineTo(12.4f, 7.2f)
            moveTo(15.4f, 9.2f); lineTo(20.8f, 9.2f)
            moveTo(15.4f, 13.0f); lineTo(19.6f, 13.0f)
            moveTo(15.4f, 16.8f); lineTo(18.2f, 16.8f)
        }
    }.also { _deleteSweep = it }

private var _explore: ImageVector? = null
val Icons.Rounded.Explore: ImageVector
    get() = _explore ?: geoIcon("Explore") {
        gStroke {
            moveTo(10.6f, 3.6f); arcTo(7.0f, 7.0f, 0f, true, true, 10.59f, 3.6f); close()
            moveTo(15.8f, 15.8f); lineTo(20.4f, 20.4f)
            moveTo(10.6f, 8.0f); lineTo(10.6f, 13.2f); moveTo(8.0f, 10.6f); lineTo(13.2f, 10.6f)
        }
    }.also { _explore = it }

private var _fastForward: ImageVector? = null
val Icons.Rounded.FastForward: ImageVector
    get() = _fastForward ?: geoIcon("FastForward") {
        gStroke {
            moveTo(4.2f, 7.2f); lineTo(11.2f, 12.0f); lineTo(4.2f, 16.8f); close()
            moveTo(12.6f, 7.2f); lineTo(19.6f, 12.0f); lineTo(12.6f, 16.8f); close()
        }
    }.also { _fastForward = it }

private var _fastRewind: ImageVector? = null
val Icons.Rounded.FastRewind: ImageVector
    get() = _fastRewind ?: geoIcon("FastRewind") {
        gStroke {
            moveTo(19.8f, 7.2f); lineTo(12.8f, 12.0f); lineTo(19.8f, 16.8f); close()
            moveTo(11.4f, 7.2f); lineTo(4.4f, 12.0f); lineTo(11.4f, 16.8f); close()
        }
    }.also { _fastRewind = it }

private var _folderOpen: ImageVector? = null
val Icons.Rounded.FolderOpen: ImageVector
    get() = _folderOpen ?: geoIcon("FolderOpen") {
        gStroke {
            moveTo(3.4f, 7.2f); quadTo(3.4f, 5.2f, 5.4f, 5.2f); lineTo(9.6f, 5.2f); lineTo(11.6f, 7.6f)
            lineTo(18.6f, 7.6f); quadTo(20.6f, 7.6f, 20.6f, 9.6f); lineTo(20.6f, 17.4f)
            quadTo(20.6f, 19.4f, 18.6f, 19.4f); lineTo(5.4f, 19.4f); quadTo(3.4f, 19.4f, 3.4f, 17.4f); close()
            moveTo(3.4f, 11.2f); lineTo(20.6f, 11.2f)
        }
    }.also { _folderOpen = it }

private var _forward10: ImageVector? = null
val Icons.Rounded.Forward10: ImageVector
    get() = _forward10 ?: geoIcon("Forward10") {
        gStroke(strokeWidth = 1.85f) {
            moveTo(12f, 5f); arcTo(7.5f, 7.5f, 0f, true, false, 19.3f, 13.5f)
            moveTo(12f, 2.6f); lineTo(15f, 5.2f); lineTo(12f, 7.8f)
            moveTo(9.4f, 11f); lineTo(9.4f, 15.5f)
            moveTo(13.6f, 11f); arcTo(1.6f, 2.25f, 0f, true, true, 13.59f, 11f); close()
        }
    }.also { _forward10 = it }

private var _replay10: ImageVector? = null
val Icons.Rounded.Replay10: ImageVector
    get() = _replay10 ?: geoIcon("Replay10") {
        gStroke(strokeWidth = 1.85f) {
            moveTo(12f, 5f); arcTo(7.5f, 7.5f, 0f, true, true, 4.7f, 13.5f)
            moveTo(12f, 2.6f); lineTo(9f, 5.2f); lineTo(12f, 7.8f)
            moveTo(9.4f, 11f); lineTo(9.4f, 15.5f)
            moveTo(13.6f, 11f); arcTo(1.6f, 2.25f, 0f, true, true, 13.59f, 11f); close()
        }
    }.also { _replay10 = it }

private var _fullscreen: ImageVector? = null
val Icons.Rounded.Fullscreen: ImageVector
    get() = _fullscreen ?: geoIcon("Fullscreen") {
        gStroke {
            moveTo(4.2f, 9.0f); lineTo(4.2f, 5.4f); quadTo(4.2f, 4.2f, 5.4f, 4.2f); lineTo(9.0f, 4.2f)
            moveTo(15.0f, 4.2f); lineTo(18.6f, 4.2f); quadTo(19.8f, 4.2f, 19.8f, 5.4f); lineTo(19.8f, 9.0f)
            moveTo(19.8f, 15.0f); lineTo(19.8f, 18.6f); quadTo(19.8f, 19.8f, 18.6f, 19.8f); lineTo(15.0f, 19.8f)
            moveTo(9.0f, 19.8f); lineTo(5.4f, 19.8f); quadTo(4.2f, 19.8f, 4.2f, 18.6f); lineTo(4.2f, 15.0f)
        }
    }.also { _fullscreen = it }

private var _fullscreenExit: ImageVector? = null
val Icons.Rounded.FullscreenExit: ImageVector
    get() = _fullscreenExit ?: geoIcon("FullscreenExit") {
        gStroke {
            moveTo(4.2f, 9.0f); lineTo(7.8f, 9.0f); quadTo(9.0f, 9.0f, 9.0f, 7.8f); lineTo(9.0f, 4.2f)
            moveTo(15.0f, 4.2f); lineTo(15.0f, 7.8f); quadTo(15.0f, 9.0f, 16.2f, 9.0f); lineTo(19.8f, 9.0f)
            moveTo(19.8f, 15.0f); lineTo(16.2f, 15.0f); quadTo(15.0f, 15.0f, 15.0f, 16.2f); lineTo(15.0f, 19.8f)
            moveTo(9.0f, 19.8f); lineTo(9.0f, 16.2f); quadTo(9.0f, 15.0f, 7.8f, 15.0f); lineTo(4.2f, 15.0f)
        }
    }.also { _fullscreenExit = it }

private var _graphicEq: ImageVector? = null
val Icons.Rounded.GraphicEq: ImageVector
    get() = _graphicEq ?: geoIcon("GraphicEq") {
        gStroke(strokeWidth = 2.0f) {
            moveTo(4.4f, 10.2f); lineTo(4.4f, 13.8f)
            moveTo(8.2f, 6.4f); lineTo(8.2f, 17.6f)
            moveTo(12.0f, 3.6f); lineTo(12.0f, 20.4f)
            moveTo(15.8f, 7.2f); lineTo(15.8f, 16.8f)
            moveTo(19.6f, 10.2f); lineTo(19.6f, 13.8f)
        }
    }.also { _graphicEq = it }

private var _gridView: ImageVector? = null
val Icons.Rounded.GridView: ImageVector
    get() = _gridView ?: geoIcon("GridView") {
        gStroke {
            moveTo(5.2f, 4.0f); lineTo(9.0f, 4.0f); quadTo(10.2f, 4.0f, 10.2f, 5.2f)
            lineTo(10.2f, 9.0f); quadTo(10.2f, 10.2f, 9.0f, 10.2f); lineTo(5.2f, 10.2f)
            quadTo(4.0f, 10.2f, 4.0f, 9.0f); lineTo(4.0f, 5.2f); quadTo(4.0f, 4.0f, 5.2f, 4.0f); close()

            moveTo(15.0f, 4.0f); lineTo(18.8f, 4.0f); quadTo(20.0f, 4.0f, 20.0f, 5.2f)
            lineTo(20.0f, 9.0f); quadTo(20.0f, 10.2f, 18.8f, 10.2f); lineTo(15.0f, 10.2f)
            quadTo(13.8f, 10.2f, 13.8f, 9.0f); lineTo(13.8f, 5.2f); quadTo(13.8f, 4.0f, 15.0f, 4.0f); close()

            moveTo(5.2f, 13.8f); lineTo(9.0f, 13.8f); quadTo(10.2f, 13.8f, 10.2f, 15.0f)
            lineTo(10.2f, 18.8f); quadTo(10.2f, 20.0f, 9.0f, 20.0f); lineTo(5.2f, 20.0f)
            quadTo(4.0f, 20.0f, 4.0f, 18.8f); lineTo(4.0f, 15.0f); quadTo(4.0f, 13.8f, 5.2f, 13.8f); close()

            moveTo(15.0f, 13.8f); lineTo(18.8f, 13.8f); quadTo(20.0f, 13.8f, 20.0f, 15.0f)
            lineTo(20.0f, 18.8f); quadTo(20.0f, 20.0f, 18.8f, 20.0f); lineTo(15.0f, 20.0f)
            quadTo(13.8f, 20.0f, 13.8f, 18.8f); lineTo(13.8f, 15.0f); quadTo(13.8f, 13.8f, 15.0f, 13.8f); close()
        }
    }.also { _gridView = it }

private var _history: ImageVector? = null
val Icons.Rounded.History: ImageVector
    get() = _history ?: geoIcon("History") {
        gStroke {
            moveTo(4.6f, 9.2f); arcTo(8.0f, 8.0f, 0f, true, true, 4.6f, 15.4f)
            moveTo(4.2f, 5.0f); lineTo(4.4f, 9.4f); lineTo(8.8f, 9.0f)
            moveTo(12.0f, 8.0f); lineTo(12.0f, 12.3f); lineTo(15.2f, 14.0f)
        }
    }.also { _history = it }

private var _restartAlt: ImageVector? = null
val Icons.Rounded.RestartAlt: ImageVector
    get() = _restartAlt ?: geoIcon("RestartAlt") {
        gStroke {
            moveTo(5.6f, 8.2f); arcTo(7.5f, 7.5f, 0f, true, true, 4.8f, 14.2f)
            moveTo(5.2f, 4.5f); lineTo(5.4f, 8.4f); lineTo(9.3f, 8.2f)
        }
    }.also { _restartAlt = it }

private var _key: ImageVector? = null
val Icons.Rounded.Key: ImageVector
    get() = _key ?: geoIcon("Key") {
        gStroke {
            moveTo(7.8f, 8.5f); arcTo(3.5f, 3.5f, 0f, true, true, 7.79f, 8.5f); close()
            moveTo(11.3f, 12.0f); lineTo(20.6f, 12.0f); lineTo(20.6f, 14.8f)
            moveTo(17.2f, 12.0f); lineTo(17.2f, 14.8f)
        }
    }.also { _key = it }

private var _link: ImageVector? = null
val Icons.Rounded.Link: ImageVector
    get() = _link ?: geoIcon("Link") {
        gStroke {
            moveTo(10.0f, 8.2f); lineTo(7.4f, 8.2f); arcTo(3.8f, 3.8f, 0f, false, false, 7.4f, 15.8f); lineTo(10.0f, 15.8f)
            moveTo(14.0f, 8.2f); lineTo(16.6f, 8.2f); arcTo(3.8f, 3.8f, 0f, false, true, 16.6f, 15.8f); lineTo(14.0f, 15.8f)
            moveTo(8.4f, 12.0f); lineTo(15.6f, 12.0f)
        }
    }.also { _link = it }

private var _liveTv: ImageVector? = null
val Icons.Rounded.LiveTv: ImageVector
    get() = _liveTv ?: geoIcon("LiveTv") {
        gStroke {
            moveTo(5.2f, 5.2f); lineTo(18.8f, 5.2f); quadTo(21.2f, 5.2f, 21.2f, 7.6f)
            lineTo(21.2f, 15.8f); quadTo(21.2f, 18.2f, 18.8f, 18.2f)
            lineTo(5.2f, 18.2f); quadTo(2.8f, 18.2f, 2.8f, 15.8f)
            lineTo(2.8f, 7.6f); quadTo(2.8f, 5.2f, 5.2f, 5.2f); close()
            moveTo(8.6f, 20.8f); lineTo(15.4f, 20.8f)
            moveTo(8.5f, 11.7f); arcTo(0.8f, 0.8f, 0f, true, true, 8.49f, 11.7f)
            moveTo(11.4f, 9.6f); quadTo(13.2f, 11.7f, 11.4f, 13.8f)
            moveTo(14.0f, 8.1f); quadTo(16.9f, 11.7f, 14.0f, 15.3f)
        }
    }.also { _liveTv = it }

private var _tv: ImageVector? = null
val Icons.Rounded.Tv: ImageVector
    get() = _tv ?: geoIcon("Tv") {
        gStroke {
            moveTo(5.0f, 4.8f); lineTo(19.0f, 4.8f); quadTo(21.0f, 4.8f, 21.0f, 6.8f)
            lineTo(21.0f, 15.4f); quadTo(21.0f, 17.4f, 19.0f, 17.4f)
            lineTo(5.0f, 17.4f); quadTo(3.0f, 17.4f, 3.0f, 15.4f)
            lineTo(3.0f, 6.8f); quadTo(3.0f, 4.8f, 5.0f, 4.8f); close()
            moveTo(8.4f, 20.4f); lineTo(15.6f, 20.4f)
        }
    }.also { _tv = it }

private var _mic: ImageVector? = null
val Icons.Rounded.Mic: ImageVector
    get() = _mic ?: geoIcon("Mic") {
        gStroke {
            moveTo(9.2f, 6.0f); arcTo(2.8f, 2.8f, 0f, false, true, 14.8f, 6.0f)
            lineTo(14.8f, 11.4f); arcTo(2.8f, 2.8f, 0f, false, true, 9.2f, 11.4f); close()
            moveTo(5.8f, 11.0f); arcTo(6.2f, 6.2f, 0f, false, false, 18.2f, 11.0f)
            moveTo(12.0f, 17.2f); lineTo(12.0f, 20.6f); moveTo(8.8f, 20.6f); lineTo(15.2f, 20.6f)
        }
    }.also { _mic = it }

private var _micOff: ImageVector? = null
val Icons.Rounded.MicOff: ImageVector
    get() = _micOff ?: geoIcon("MicOff") {
        gStroke {
            moveTo(9.2f, 6.0f); arcTo(2.8f, 2.8f, 0f, false, true, 14.8f, 6.0f); lineTo(14.8f, 11.0f)
            moveTo(5.8f, 11.0f); arcTo(6.2f, 6.2f, 0f, false, false, 16.4f, 15.6f)
            moveTo(12.0f, 17.2f); lineTo(12.0f, 20.6f); moveTo(8.8f, 20.6f); lineTo(15.2f, 20.6f)
            moveTo(4.2f, 4.2f); lineTo(19.8f, 19.8f)
        }
    }.also { _micOff = it }

private var _movie: ImageVector? = null
val Icons.Rounded.Movie: ImageVector
    get() = _movie ?: geoIcon("Movie") {
        gStroke {
            moveTo(5.2f, 3.6f); lineTo(18.8f, 3.6f); quadTo(20.6f, 3.6f, 20.6f, 5.4f)
            lineTo(20.6f, 18.6f); quadTo(20.6f, 20.4f, 18.8f, 20.4f)
            lineTo(5.2f, 20.4f); quadTo(3.4f, 20.4f, 3.4f, 18.6f)
            lineTo(3.4f, 5.4f); quadTo(3.4f, 3.6f, 5.2f, 3.6f); close()
            moveTo(7.4f, 3.6f); lineTo(7.4f, 20.4f)
            moveTo(16.6f, 3.6f); lineTo(16.6f, 20.4f)
            moveTo(3.4f, 8.2f); lineTo(7.4f, 8.2f); moveTo(3.4f, 12.0f); lineTo(7.4f, 12.0f); moveTo(3.4f, 15.8f); lineTo(7.4f, 15.8f)
            moveTo(16.6f, 8.2f); lineTo(20.6f, 8.2f); moveTo(16.6f, 12.0f); lineTo(20.6f, 12.0f); moveTo(16.6f, 15.8f); lineTo(20.6f, 15.8f)
            moveTo(7.4f, 12.0f); lineTo(16.6f, 12.0f)
        }
    }.also { _movie = it }

val Icons.Rounded.MovieFilter: ImageVector get() = Icons.Rounded.Movie
val Icons.Rounded.Theaters: ImageVector get() = Icons.Rounded.Movie

private var _networkCheck: ImageVector? = null
val Icons.Rounded.NetworkCheck: ImageVector
    get() = _networkCheck ?: geoIcon("NetworkCheck") {
        gStroke {
            moveTo(3.4f, 12.0f); lineTo(7.2f, 12.0f); lineTo(9.8f, 5.8f)
            lineTo(14.0f, 18.2f); lineTo(16.8f, 12.0f); lineTo(20.6f, 12.0f)
        }
    }.also { _networkCheck = it }

private var _newReleases: ImageVector? = null
val Icons.Rounded.NewReleases: ImageVector
    get() = _newReleases ?: geoIcon("NewReleases") {
        gStroke {
            moveTo(12.0f, 3.2f); lineTo(14.4f, 9.6f); lineTo(20.8f, 12.0f)
            lineTo(14.4f, 14.4f); lineTo(12.0f, 20.8f); lineTo(9.6f, 14.4f)
            lineTo(3.2f, 12.0f); lineTo(9.6f, 9.6f); close()
        }
    }.also { _newReleases = it }

private var _nightsStay: ImageVector? = null
val Icons.Rounded.NightsStay: ImageVector
    get() = _nightsStay ?: geoIcon("NightsStay") {
        gStroke {
            moveTo(14.5f, 3.6f); arcTo(8.4f, 8.4f, 0f, true, false, 20.4f, 14.5f)
            arcTo(6.4f, 6.4f, 0f, false, true, 14.5f, 3.6f); close()
        }
    }.also { _nightsStay = it }

private var _openInNew: ImageVector? = null
val Icons.Rounded.OpenInNew: ImageVector
    get() = _openInNew ?: geoIcon("OpenInNew") {
        gStroke {
            moveTo(14.2f, 4.2f); lineTo(19.8f, 4.2f); lineTo(19.8f, 9.8f)
            moveTo(10.2f, 13.8f); lineTo(19.8f, 4.2f)
            moveTo(17.8f, 14.0f); lineTo(17.8f, 18.2f); quadTo(17.8f, 19.8f, 16.2f, 19.8f)
            lineTo(5.8f, 19.8f); quadTo(4.2f, 19.8f, 4.2f, 18.2f)
            lineTo(4.2f, 7.8f); quadTo(4.2f, 6.2f, 5.8f, 6.2f); lineTo(10.0f, 6.2f)
        }
    }.also { _openInNew = it }

private var _pause: ImageVector? = null
val Icons.Rounded.Pause: ImageVector
    get() = _pause ?: geoIcon("Pause") {
        gFill {
            moveTo(7.5f, 5f); lineTo(8.5f, 5f); quadTo(10f, 5f, 10f, 6.5f)
            lineTo(10f, 17.5f); quadTo(10f, 19f, 8.5f, 19f); lineTo(7.5f, 19f)
            quadTo(6f, 19f, 6f, 17.5f); lineTo(6f, 6.5f); quadTo(6f, 5f, 7.5f, 5f); close()
            moveTo(15.5f, 5f); lineTo(16.5f, 5f); quadTo(18f, 5f, 18f, 6.5f)
            lineTo(18f, 17.5f); quadTo(18f, 19f, 16.5f, 19f); lineTo(15.5f, 19f)
            quadTo(14f, 19f, 14f, 17.5f); lineTo(14f, 6.5f); quadTo(14f, 5f, 15.5f, 5f); close()
        }
    }.also { _pause = it }

private var _pip: ImageVector? = null
val Icons.Rounded.PictureInPictureAlt: ImageVector
    get() = _pip ?: geoIcon("PictureInPictureAlt") {
        gStroke {
            moveTo(4.6f, 5.2f); lineTo(19.4f, 5.2f); quadTo(21.0f, 5.2f, 21.0f, 6.8f)
            lineTo(21.0f, 17.2f); quadTo(21.0f, 18.8f, 19.4f, 18.8f)
            lineTo(4.6f, 18.8f); quadTo(3.0f, 18.8f, 3.0f, 17.2f)
            lineTo(3.0f, 6.8f); quadTo(3.0f, 5.2f, 4.6f, 5.2f); close()
            moveTo(12.2f, 11.4f); lineTo(18.0f, 11.4f); lineTo(18.0f, 15.8f); lineTo(12.2f, 15.8f); close()
        }
    }.also { _pip = it }

private var _playCircle: ImageVector? = null
val Icons.Rounded.PlayCircle: ImageVector
    get() = _playCircle ?: geoIcon("PlayCircle") {
        gStroke {
            moveTo(12.0f, 3.4f); arcTo(8.6f, 8.6f, 0f, true, true, 11.99f, 3.4f); close()
            moveTo(10.0f, 8.8f); lineTo(15.8f, 12.0f); lineTo(10.0f, 15.2f); close()
        }
    }.also { _playCircle = it }

private var _radioUnchecked: ImageVector? = null
val Icons.Rounded.RadioButtonUnchecked: ImageVector
    get() = _radioUnchecked ?: geoIcon("RadioButtonUnchecked") {
        gStroke {
            moveTo(12.0f, 3.6f); arcTo(8.4f, 8.4f, 0f, true, true, 11.99f, 3.6f); close()
        }
    }.also { _radioUnchecked = it }

private var _security: ImageVector? = null
val Icons.Rounded.Security: ImageVector
    get() = _security ?: geoIcon("Security") {
        gStroke {
            moveTo(12.0f, 3.4f); lineTo(19.4f, 6.2f); lineTo(19.4f, 11.6f)
            quadTo(19.4f, 17.4f, 12.0f, 20.8f); quadTo(4.6f, 17.4f, 4.6f, 11.6f)
            lineTo(4.6f, 6.2f); close()
        }
    }.also { _security = it }

private var _verifiedUser: ImageVector? = null
val Icons.Rounded.VerifiedUser: ImageVector
    get() = _verifiedUser ?: geoIcon("VerifiedUser") {
        gStroke {
            moveTo(12.0f, 3.4f); lineTo(19.4f, 6.2f); lineTo(19.4f, 11.6f)
            quadTo(19.4f, 17.4f, 12.0f, 20.8f); quadTo(4.6f, 17.4f, 4.6f, 11.6f)
            lineTo(4.6f, 6.2f); close()
            moveTo(8.8f, 12.0f); lineTo(11.0f, 14.2f); lineTo(15.6f, 9.6f)
        }
    }.also { _verifiedUser = it }

private var _skipNext: ImageVector? = null
val Icons.Rounded.SkipNext: ImageVector
    get() = _skipNext ?: geoIcon("SkipNext") {
        gFill {
            moveTo(6.4f, 6.8f); curveTo(6.4f, 5.8f, 7.5f, 5.2f, 8.3f, 5.8f)
            lineTo(15.0f, 10.9f); curveTo(15.6f, 11.4f, 15.6f, 12.6f, 15.0f, 13.1f)
            lineTo(8.3f, 18.2f); curveTo(7.5f, 18.8f, 6.4f, 18.2f, 6.4f, 17.2f); close()
        }
        gStroke(strokeWidth = 2.2f) {
            moveTo(17.6f, 6.4f); lineTo(17.6f, 17.6f)
        }
    }.also { _skipNext = it }

private var _sortByAlpha: ImageVector? = null
val Icons.Rounded.SortByAlpha: ImageVector
    get() = _sortByAlpha ?: geoIcon("SortByAlpha") {
        gStroke {
            moveTo(4.2f, 16.0f); lineTo(7.6f, 7.2f); lineTo(11.0f, 16.0f)
            moveTo(5.4f, 13.4f); lineTo(9.8f, 13.4f)
            moveTo(14.2f, 8.0f); lineTo(19.8f, 8.0f); lineTo(14.2f, 16.0f); lineTo(19.8f, 16.0f)
        }
    }.also { _sortByAlpha = it }

private var _speed: ImageVector? = null
val Icons.Rounded.Speed: ImageVector
    get() = _speed ?: geoIcon("Speed") {
        gStroke {
            moveTo(4.2f, 17.0f); arcTo(8.4f, 8.4f, 0f, true, true, 19.8f, 17.0f)
            moveTo(12.0f, 14.0f); lineTo(16.4f, 9.6f)
            moveTo(12.0f, 14.0f); arcTo(1.2f, 1.2f, 0f, true, true, 11.99f, 14.0f)
        }
    }.also { _speed = it }

private var _systemUpdate: ImageVector? = null
val Icons.Rounded.SystemUpdate: ImageVector
    get() = _systemUpdate ?: geoIcon("SystemUpdate") {
        gStroke {
            moveTo(5.6f, 4.0f); lineTo(18.4f, 4.0f); quadTo(20.0f, 4.0f, 20.0f, 5.6f)
            lineTo(20.0f, 18.4f); quadTo(20.0f, 20.0f, 18.4f, 20.0f)
            lineTo(5.6f, 20.0f); quadTo(4.0f, 20.0f, 4.0f, 18.4f)
            lineTo(4.0f, 5.6f); quadTo(4.0f, 4.0f, 5.6f, 4.0f); close()
            moveTo(12.0f, 8.0f); lineTo(12.0f, 15.6f)
            moveTo(8.8f, 12.6f); lineTo(12.0f, 15.8f); lineTo(15.2f, 12.6f)
        }
    }.also { _systemUpdate = it }

private var _tune: ImageVector? = null
val Icons.Rounded.Tune: ImageVector
    get() = _tune ?: geoIcon("Tune") {
        gStroke {
            moveTo(3.6f, 6.4f); lineTo(12.4f, 6.4f); moveTo(17.2f, 6.4f); lineTo(20.4f, 6.4f)
            moveTo(14.8f, 4.2f); arcTo(2.2f, 2.2f, 0f, true, true, 14.79f, 4.2f); close()
            moveTo(3.6f, 12.0f); lineTo(6.8f, 12.0f); moveTo(11.6f, 12.0f); lineTo(20.4f, 12.0f)
            moveTo(9.2f, 9.8f); arcTo(2.2f, 2.2f, 0f, true, true, 9.19f, 9.8f); close()
            moveTo(3.6f, 17.6f); lineTo(12.4f, 17.6f); moveTo(17.2f, 17.6f); lineTo(20.4f, 17.6f)
            moveTo(14.8f, 15.4f); arcTo(2.2f, 2.2f, 0f, true, true, 14.79f, 15.4f); close()
        }
    }.also { _tune = it }

private var _viewAgenda: ImageVector? = null
val Icons.Rounded.ViewAgenda: ImageVector
    get() = _viewAgenda ?: geoIcon("ViewAgenda") {
        gStroke {
            moveTo(5.0f, 4.6f); lineTo(19.0f, 4.6f); quadTo(20.4f, 4.6f, 20.4f, 6.0f)
            lineTo(20.4f, 9.2f); quadTo(20.4f, 10.6f, 19.0f, 10.6f)
            lineTo(5.0f, 10.6f); quadTo(3.6f, 10.6f, 3.6f, 9.2f)
            lineTo(3.6f, 6.0f); quadTo(3.6f, 4.6f, 5.0f, 4.6f); close()
            moveTo(5.0f, 13.4f); lineTo(19.0f, 13.4f); quadTo(20.4f, 13.4f, 20.4f, 14.8f)
            lineTo(20.4f, 18.0f); quadTo(20.4f, 19.4f, 19.0f, 19.4f)
            lineTo(5.0f, 19.4f); quadTo(3.6f, 19.4f, 3.6f, 18.0f)
            lineTo(3.6f, 14.8f); quadTo(3.6f, 13.4f, 5.0f, 13.4f); close()
        }
    }.also { _viewAgenda = it }

private var _visibility: ImageVector? = null
val Icons.Rounded.Visibility: ImageVector
    get() = _visibility ?: geoIcon("Visibility") {
        gStroke {
            moveTo(2.8f, 12.0f); quadTo(12.0f, 4.8f, 21.2f, 12.0f)
            quadTo(12.0f, 19.2f, 2.8f, 12.0f); close()
            moveTo(12.0f, 9.3f); arcTo(2.7f, 2.7f, 0f, true, true, 11.99f, 9.3f); close()
        }
    }.also { _visibility = it }

private var _moreHoriz: ImageVector? = null
val Icons.Rounded.MoreHoriz: ImageVector
    get() = _moreHoriz ?: geoIcon("MoreHoriz") {
        gFill {
            moveTo(6.0f, 10.3f); arcTo(1.7f, 1.7f, 0f, true, true, 5.99f, 10.3f); close()
            moveTo(12.0f, 10.3f); arcTo(1.7f, 1.7f, 0f, true, true, 11.99f, 10.3f); close()
            moveTo(18.0f, 10.3f); arcTo(1.7f, 1.7f, 0f, true, true, 17.99f, 10.3f); close()
        }
    }.also { _moreHoriz = it }

