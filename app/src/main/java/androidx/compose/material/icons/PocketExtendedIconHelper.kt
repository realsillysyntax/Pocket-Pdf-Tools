package androidx.compose.material.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

internal fun pocketExtendedIcon(
  name: String,
  vararg paths: String,
  autoMirror: Boolean = false,
): ImageVector {
  val builder =
    ImageVector.Builder(
      name = name,
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
      autoMirror = autoMirror,
    )
  val parser = PathParser()
  for (pathData in paths) {
    parser.clear()
    builder.addPath(
      pathData = parser.parsePathString(pathData).toNodes(),
      fill = SolidColor(Color.Black),
    )
  }
  return builder.build()
}
