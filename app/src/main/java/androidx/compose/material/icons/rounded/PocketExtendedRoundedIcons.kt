@file:Suppress("UnusedReceiverParameter")

package androidx.compose.material.icons.rounded

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.vector.ImageVector

private var _addPhotoAlternate: ImageVector? = null

val Icons.Rounded.AddPhotoAlternate: ImageVector
  get() {
    _addPhotoAlternate?.let { return it }
    val built = materialIcon(name = "Rounded.AddPhotoAlternate") {
      materialPath {
        moveTo(21.02f, 5.0f)
        horizontalLineTo(19.0f)
        verticalLineTo(2.98f)
        curveToRelative(0.0f, -0.54f, -0.44f, -0.98f, -0.98f, -0.98f)
        horizontalLineToRelative(-0.03f)
        curveToRelative(-0.55f, 0.0f, -0.99f, 0.44f, -0.99f, 0.98f)
        verticalLineTo(5.0f)
        horizontalLineToRelative(-2.01f)
        curveToRelative(-0.54f, 0.0f, -0.98f, 0.44f, -0.99f, 0.98f)
        verticalLineToRelative(0.03f)
        curveToRelative(0.0f, 0.55f, 0.44f, 0.99f, 0.99f, 0.99f)
        horizontalLineTo(17.0f)
        verticalLineToRelative(2.01f)
        curveToRelative(0.0f, 0.54f, 0.44f, 0.99f, 0.99f, 0.98f)
        horizontalLineToRelative(0.03f)
        curveToRelative(0.54f, 0.0f, 0.98f, -0.44f, 0.98f, -0.98f)
        verticalLineTo(7.0f)
        horizontalLineToRelative(2.02f)
        curveToRelative(0.54f, 0.0f, 0.98f, -0.44f, 0.98f, -0.98f)
        verticalLineToRelative(-0.04f)
        curveToRelative(0.0f, -0.54f, -0.44f, -0.98f, -0.98f, -0.98f)
        close()
        moveTo(16.0f, 9.01f)
        verticalLineTo(8.0f)
        horizontalLineToRelative(-1.01f)
        curveToRelative(-0.53f, 0.0f, -1.03f, -0.21f, -1.41f, -0.58f)
        curveToRelative(-0.37f, -0.38f, -0.58f, -0.88f, -0.58f, -1.44f)
        curveToRelative(0.0f, -0.36f, 0.1f, -0.69f, 0.27f, -0.98f)
        horizontalLineTo(5.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(12.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(12.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineToRelative(-8.28f)
        curveToRelative(-0.3f, 0.17f, -0.64f, 0.28f, -1.02f, 0.28f)
        curveToRelative(-1.09f, -0.01f, -1.98f, -0.9f, -1.98f, -1.99f)
        close()
        moveTo(15.96f, 19.0f)
        horizontalLineTo(6.0f)
        curveToRelative(-0.41f, 0.0f, -0.65f, -0.47f, -0.4f, -0.8f)
        lineToRelative(1.98f, -2.63f)
        curveToRelative(0.21f, -0.28f, 0.62f, -0.26f, 0.82f, 0.02f)
        lineTo(10.0f, 18.0f)
        lineToRelative(2.61f, -3.48f)
        curveToRelative(0.2f, -0.26f, 0.59f, -0.27f, 0.79f, -0.01f)
        lineToRelative(2.95f, 3.68f)
        curveToRelative(0.26f, 0.33f, 0.03f, 0.81f, -0.39f, 0.81f)
        close()
      }
    }
    _addPhotoAlternate = built
    return built
  }

private var _arrowDownward: ImageVector? = null

val Icons.Rounded.ArrowDownward: ImageVector
  get() {
    _arrowDownward?.let { return it }
    val built = materialIcon(name = "Rounded.ArrowDownward") {
      materialPath {
        moveTo(11.0f, 5.0f)
        verticalLineToRelative(11.17f)
        lineToRelative(-4.88f, -4.88f)
        curveToRelative(-0.39f, -0.39f, -1.03f, -0.39f, -1.42f, 0.0f)
        curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
        lineToRelative(6.59f, 6.59f)
        curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
        lineToRelative(6.59f, -6.59f)
        curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
        curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
        lineTo(13.0f, 16.17f)
        verticalLineTo(5.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
        close()
      }
    }
    _arrowDownward = built
    return built
  }

private var _arrowUpward: ImageVector? = null

val Icons.Rounded.ArrowUpward: ImageVector
  get() {
    _arrowUpward?.let { return it }
    val built = materialIcon(name = "Rounded.ArrowUpward") {
      materialPath {
        moveTo(13.0f, 19.0f)
        verticalLineTo(7.83f)
        lineToRelative(4.88f, 4.88f)
        curveToRelative(0.39f, 0.39f, 1.03f, 0.39f, 1.42f, 0.0f)
        curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
        lineToRelative(-6.59f, -6.59f)
        curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
        lineToRelative(-6.6f, 6.58f)
        curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
        curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
        lineTo(11.0f, 7.83f)
        verticalLineTo(19.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
        close()
      }
    }
    _arrowUpward = built
    return built
  }

private var _article: ImageVector? = null

val Icons.Rounded.Article: ImageVector
  get() {
    _article?.let { return it }
    val built = materialIcon(name = "Rounded.Article") {
      materialPath {
        moveTo(19.0f, 3.0f)
        horizontalLineTo(5.0f)
        curveTo(3.9f, 3.0f, 3.0f, 3.9f, 3.0f, 5.0f)
        verticalLineToRelative(14.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(14.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineTo(5.0f)
        curveTo(21.0f, 3.9f, 20.1f, 3.0f, 19.0f, 3.0f)
        close()
        moveTo(13.0f, 17.0f)
        horizontalLineTo(8.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(5.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        curveTo(14.0f, 16.55f, 13.55f, 17.0f, 13.0f, 17.0f)
        close()
        moveTo(16.0f, 13.0f)
        horizontalLineTo(8.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(8.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        curveTo(17.0f, 12.55f, 16.55f, 13.0f, 16.0f, 13.0f)
        close()
        moveTo(16.0f, 9.0f)
        horizontalLineTo(8.0f)
        curveTo(7.45f, 9.0f, 7.0f, 8.55f, 7.0f, 8.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(8.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        curveTo(17.0f, 8.55f, 16.55f, 9.0f, 16.0f, 9.0f)
        close()
      }
    }
    _article = built
    return built
  }

private var _aspectRatio: ImageVector? = null

val Icons.Rounded.AspectRatio: ImageVector
  get() {
    _aspectRatio?.let { return it }
    val built = materialIcon(name = "Rounded.AspectRatio") {
      materialPath {
        moveTo(18.0f, 12.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(-2.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(3.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineToRelative(-3.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        close()
        moveTo(7.0f, 9.0f)
        horizontalLineToRelative(2.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(6.0f, 7.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(3.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
        lineTo(7.0f, 9.0f)
        close()
        moveTo(21.0f, 3.0f)
        lineTo(3.0f, 3.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(14.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(18.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(23.0f, 5.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(20.0f, 19.01f)
        lineTo(4.0f, 19.01f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        lineTo(3.0f, 5.99f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(16.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        verticalLineToRelative(12.02f)
        curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
        close()
      }
    }
    _aspectRatio = built
    return built
  }

private var _autoAwesome: ImageVector? = null

val Icons.Rounded.AutoAwesome: ImageVector
  get() {
    _autoAwesome?.let { return it }
    val built = materialIcon(name = "Rounded.AutoAwesome") {
      materialPath {
        moveTo(19.46f, 8.0f)
        lineToRelative(0.79f, -1.75f)
        lineTo(22.0f, 5.46f)
        curveToRelative(0.39f, -0.18f, 0.39f, -0.73f, 0.0f, -0.91f)
        lineToRelative(-1.75f, -0.79f)
        lineTo(19.46f, 2.0f)
        curveToRelative(-0.18f, -0.39f, -0.73f, -0.39f, -0.91f, 0.0f)
        lineToRelative(-0.79f, 1.75f)
        lineTo(16.0f, 4.54f)
        curveToRelative(-0.39f, 0.18f, -0.39f, 0.73f, 0.0f, 0.91f)
        lineToRelative(1.75f, 0.79f)
        lineTo(18.54f, 8.0f)
        curveTo(18.72f, 8.39f, 19.28f, 8.39f, 19.46f, 8.0f)
        close()
        moveTo(11.5f, 9.5f)
        lineTo(9.91f, 6.0f)
        curveTo(9.56f, 5.22f, 8.44f, 5.22f, 8.09f, 6.0f)
        lineTo(6.5f, 9.5f)
        lineTo(3.0f, 11.09f)
        curveToRelative(-0.78f, 0.36f, -0.78f, 1.47f, 0.0f, 1.82f)
        lineToRelative(3.5f, 1.59f)
        lineTo(8.09f, 18.0f)
        curveToRelative(0.36f, 0.78f, 1.47f, 0.78f, 1.82f, 0.0f)
        lineToRelative(1.59f, -3.5f)
        lineToRelative(3.5f, -1.59f)
        curveToRelative(0.78f, -0.36f, 0.78f, -1.47f, 0.0f, -1.82f)
        lineTo(11.5f, 9.5f)
        close()
        moveTo(18.54f, 16.0f)
        lineToRelative(-0.79f, 1.75f)
        lineTo(16.0f, 18.54f)
        curveToRelative(-0.39f, 0.18f, -0.39f, 0.73f, 0.0f, 0.91f)
        lineToRelative(1.75f, 0.79f)
        lineTo(18.54f, 22.0f)
        curveToRelative(0.18f, 0.39f, 0.73f, 0.39f, 0.91f, 0.0f)
        lineToRelative(0.79f, -1.75f)
        lineTo(22.0f, 19.46f)
        curveToRelative(0.39f, -0.18f, 0.39f, -0.73f, 0.0f, -0.91f)
        lineToRelative(-1.75f, -0.79f)
        lineTo(19.46f, 16.0f)
        curveTo(19.28f, 15.61f, 18.72f, 15.61f, 18.54f, 16.0f)
        close()
      }
    }
    _autoAwesome = built
    return built
  }

private var _autoStories: ImageVector? = null

val Icons.Rounded.AutoStories: ImageVector
  get() {
    _autoStories?.let { return it }
    val built = materialIcon(name = "Rounded.AutoStories") {
      materialPath {
        moveTo(18.15f, 1.35f)
        lineToRelative(-4.0f, 4.0f)
        curveTo(14.05f, 5.45f, 14.0f, 5.57f, 14.0f, 5.71f)
        verticalLineToRelative(8.17f)
        curveToRelative(0.0f, 0.43f, 0.51f, 0.66f, 0.83f, 0.37f)
        lineToRelative(4.0f, -3.6f)
        curveToRelative(0.11f, -0.09f, 0.17f, -0.23f, 0.17f, -0.37f)
        verticalLineTo(1.71f)
        curveTo(19.0f, 1.26f, 18.46f, 1.04f, 18.15f, 1.35f)
        close()
        moveTo(22.47f, 5.2f)
        curveTo(22.0f, 4.96f, 21.51f, 4.76f, 21.0f, 4.59f)
        verticalLineToRelative(12.03f)
        curveTo(19.86f, 16.21f, 18.69f, 16.0f, 17.5f, 16.0f)
        curveToRelative(-1.9f, 0.0f, -3.78f, 0.54f, -5.5f, 1.58f)
        verticalLineTo(5.48f)
        curveTo(10.38f, 4.55f, 8.51f, 4.0f, 6.5f, 4.0f)
        curveTo(4.71f, 4.0f, 3.02f, 4.44f, 1.53f, 5.2f)
        curveTo(1.2f, 5.36f, 1.0f, 5.71f, 1.0f, 6.08f)
        verticalLineToRelative(12.08f)
        curveToRelative(0.0f, 0.76f, 0.81f, 1.23f, 1.48f, 0.87f)
        curveTo(3.69f, 18.4f, 5.05f, 18.0f, 6.5f, 18.0f)
        curveToRelative(2.07f, 0.0f, 3.98f, 0.82f, 5.5f, 2.0f)
        curveToRelative(1.52f, -1.18f, 3.43f, -2.0f, 5.5f, -2.0f)
        curveToRelative(1.45f, 0.0f, 2.81f, 0.4f, 4.02f, 1.04f)
        curveTo(22.19f, 19.4f, 23.0f, 18.93f, 23.0f, 18.17f)
        verticalLineTo(6.08f)
        curveTo(23.0f, 5.71f, 22.8f, 5.36f, 22.47f, 5.2f)
        close()
      }
    }
    _autoStories = built
    return built
  }

private var _badge: ImageVector? = null

val Icons.Rounded.Badge: ImageVector
  get() {
    _badge?.let { return it }
    val built = materialIcon(name = "Rounded.Badge") {
      materialPath {
        moveTo(20.0f, 7.0f)
        horizontalLineToRelative(-5.0f)
        verticalLineTo(4.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        horizontalLineToRelative(-2.0f)
        curveTo(9.9f, 2.0f, 9.0f, 2.9f, 9.0f, 4.0f)
        verticalLineToRelative(3.0f)
        horizontalLineTo(4.0f)
        curveTo(2.9f, 7.0f, 2.0f, 7.9f, 2.0f, 9.0f)
        verticalLineToRelative(11.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(16.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineTo(9.0f)
        curveTo(22.0f, 7.9f, 21.1f, 7.0f, 20.0f, 7.0f)
        close()
        moveTo(9.0f, 12.0f)
        curveToRelative(0.83f, 0.0f, 1.5f, 0.67f, 1.5f, 1.5f)
        curveToRelative(0.0f, 0.83f, -0.67f, 1.5f, -1.5f, 1.5f)
        reflectiveCurveToRelative(-1.5f, -0.67f, -1.5f, -1.5f)
        curveTo(7.5f, 12.67f, 8.17f, 12.0f, 9.0f, 12.0f)
        close()
        moveTo(12.0f, 18.0f)
        horizontalLineTo(6.0f)
        verticalLineToRelative(-0.43f)
        curveToRelative(0.0f, -0.6f, 0.36f, -1.15f, 0.92f, -1.39f)
        curveTo(7.56f, 15.9f, 8.26f, 15.75f, 9.0f, 15.75f)
        reflectiveCurveToRelative(1.44f, 0.15f, 2.08f, 0.43f)
        curveToRelative(0.55f, 0.24f, 0.92f, 0.78f, 0.92f, 1.39f)
        verticalLineTo(18.0f)
        close()
        moveTo(13.0f, 9.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineTo(4.0f)
        horizontalLineToRelative(2.0f)
        verticalLineTo(9.0f)
        close()
        moveTo(17.25f, 16.5f)
        horizontalLineToRelative(-2.5f)
        curveToRelative(-0.41f, 0.0f, -0.75f, -0.34f, -0.75f, -0.75f)
        verticalLineToRelative(0.0f)
        curveToRelative(0.0f, -0.41f, 0.34f, -0.75f, 0.75f, -0.75f)
        horizontalLineToRelative(2.5f)
        curveToRelative(0.41f, 0.0f, 0.75f, 0.34f, 0.75f, 0.75f)
        verticalLineToRelative(0.0f)
        curveTo(18.0f, 16.16f, 17.66f, 16.5f, 17.25f, 16.5f)
        close()
        moveTo(17.25f, 13.5f)
        horizontalLineToRelative(-2.5f)
        curveToRelative(-0.41f, 0.0f, -0.75f, -0.34f, -0.75f, -0.75f)
        verticalLineToRelative(0.0f)
        curveToRelative(0.0f, -0.41f, 0.34f, -0.75f, 0.75f, -0.75f)
        horizontalLineToRelative(2.5f)
        curveToRelative(0.41f, 0.0f, 0.75f, 0.34f, 0.75f, 0.75f)
        verticalLineToRelative(0.0f)
        curveTo(18.0f, 13.16f, 17.66f, 13.5f, 17.25f, 13.5f)
        close()
      }
    }
    _badge = built
    return built
  }

private var _block: ImageVector? = null

val Icons.Rounded.Block: ImageVector
  get() {
    _block?.let { return it }
    val built = materialIcon(name = "Rounded.Block") {
      materialPath {
        moveTo(12.0f, 2.0f)
        curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
        reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
        reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
        reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
        close()
        moveTo(4.0f, 12.0f)
        curveToRelative(0.0f, -4.42f, 3.58f, -8.0f, 8.0f, -8.0f)
        curveToRelative(1.85f, 0.0f, 3.55f, 0.63f, 4.9f, 1.69f)
        lineTo(5.69f, 16.9f)
        curveTo(4.63f, 15.55f, 4.0f, 13.85f, 4.0f, 12.0f)
        close()
        moveTo(12.0f, 20.0f)
        curveToRelative(-1.85f, 0.0f, -3.55f, -0.63f, -4.9f, -1.69f)
        lineTo(18.31f, 7.1f)
        curveTo(19.37f, 8.45f, 20.0f, 10.15f, 20.0f, 12.0f)
        curveToRelative(0.0f, 4.42f, -3.58f, 8.0f, -8.0f, 8.0f)
        close()
      }
    }
    _block = built
    return built
  }

private var _bolt: ImageVector? = null

val Icons.Rounded.Bolt: ImageVector
  get() {
    _bolt?.let { return it }
    val built = materialIcon(name = "Rounded.Bolt") {
      materialPath {
        moveTo(10.67f, 21.0f)
        lineTo(10.67f, 21.0f)
        curveToRelative(-0.35f, 0.0f, -0.62f, -0.31f, -0.57f, -0.66f)
        lineTo(11.0f, 14.0f)
        horizontalLineTo(7.5f)
        curveToRelative(-0.88f, 0.0f, -0.33f, -0.75f, -0.31f, -0.78f)
        curveToRelative(1.26f, -2.23f, 3.15f, -5.53f, 5.65f, -9.93f)
        curveToRelative(0.1f, -0.18f, 0.3f, -0.29f, 0.5f, -0.29f)
        horizontalLineToRelative(0.0f)
        curveToRelative(0.35f, 0.0f, 0.62f, 0.31f, 0.57f, 0.66f)
        lineTo(13.01f, 10.0f)
        horizontalLineToRelative(3.51f)
        curveToRelative(0.4f, 0.0f, 0.62f, 0.19f, 0.4f, 0.66f)
        curveToRelative(-3.29f, 5.74f, -5.2f, 9.09f, -5.75f, 10.05f)
        curveTo(11.07f, 20.89f, 10.88f, 21.0f, 10.67f, 21.0f)
        close()
      }
    }
    _bolt = built
    return built
  }

private var _bookmarkAdd: ImageVector? = null

val Icons.Rounded.BookmarkAdd: ImageVector
  get() {
    _bookmarkAdd?.let { return it }
    val built = materialIcon(name = "Rounded.BookmarkAdd") {
      materialPath {
        moveTo(21.0f, 6.0f)
        curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
        horizontalLineToRelative(-1.0f)
        verticalLineToRelative(1.0f)
        curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
        reflectiveCurveToRelative(-1.0f, -0.45f, -1.0f, -1.0f)
        verticalLineTo(7.0f)
        horizontalLineToRelative(-1.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(1.0f)
        verticalLineTo(4.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        reflectiveCurveToRelative(1.0f, 0.45f, 1.0f, 1.0f)
        verticalLineToRelative(1.0f)
        horizontalLineToRelative(1.0f)
        curveTo(20.55f, 5.0f, 21.0f, 5.45f, 21.0f, 6.0f)
        close()
        moveTo(19.0f, 19.48f)
        curveToRelative(0.0f, 0.72f, -0.73f, 1.2f, -1.39f, 0.92f)
        lineTo(12.0f, 18.0f)
        lineToRelative(-5.61f, 2.4f)
        curveTo(5.73f, 20.69f, 5.0f, 20.2f, 5.0f, 19.48f)
        verticalLineTo(5.0f)
        curveToRelative(0.0f, -1.1f, 0.9f, -2.0f, 2.0f, -2.0f)
        lineToRelative(7.0f, 0.0f)
        curveToRelative(-0.63f, 0.84f, -1.0f, 1.87f, -1.0f, 3.0f)
        curveToRelative(0.0f, 2.76f, 2.24f, 5.0f, 5.0f, 5.0f)
        curveToRelative(0.34f, 0.0f, 0.68f, -0.03f, 1.0f, -0.1f)
        verticalLineTo(19.48f)
        close()
      }
    }
    _bookmarkAdd = built
    return built
  }

private var _brokenImage: ImageVector? = null

val Icons.Rounded.BrokenImage: ImageVector
  get() {
    _brokenImage?.let { return it }
    val built = materialIcon(name = "Rounded.BrokenImage") {
      materialPath {
        moveTo(21.0f, 5.0f)
        verticalLineToRelative(6.59f)
        lineToRelative(-2.29f, -2.3f)
        curveToRelative(-0.39f, -0.39f, -1.03f, -0.39f, -1.42f, 0.0f)
        lineTo(14.0f, 12.59f)
        lineTo(10.71f, 9.3f)
        curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
        lineTo(6.0f, 12.59f)
        lineTo(3.0f, 9.58f)
        lineTo(3.0f, 5.0f)
        curveToRelative(0.0f, -1.1f, 0.9f, -2.0f, 2.0f, -2.0f)
        horizontalLineToRelative(14.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, 0.9f, 2.0f, 2.0f)
        close()
        moveTo(18.0f, 11.42f)
        lineToRelative(3.0f, 3.01f)
        lineTo(21.0f, 19.0f)
        curveToRelative(0.0f, 1.1f, -0.9f, 2.0f, -2.0f, 2.0f)
        lineTo(5.0f, 21.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, -0.9f, -2.0f, -2.0f)
        verticalLineToRelative(-6.58f)
        lineToRelative(2.29f, 2.29f)
        curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
        lineToRelative(3.3f, -3.3f)
        lineToRelative(3.29f, 3.29f)
        curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
        lineToRelative(3.3f, -3.28f)
        close()
      }
    }
    _brokenImage = built
    return built
  }

private var _brush: ImageVector? = null

val Icons.Rounded.Brush: ImageVector
  get() {
    _brush?.let { return it }
    val built = materialIcon(name = "Rounded.Brush") {
      materialPath {
        moveTo(7.0f, 14.0f)
        curveToRelative(-1.66f, 0.0f, -3.0f, 1.34f, -3.0f, 3.0f)
        curveToRelative(0.0f, 1.31f, -1.16f, 2.0f, -2.0f, 2.0f)
        curveToRelative(0.92f, 1.22f, 2.49f, 2.0f, 4.0f, 2.0f)
        curveToRelative(2.21f, 0.0f, 4.0f, -1.79f, 4.0f, -4.0f)
        curveToRelative(0.0f, -1.66f, -1.34f, -3.0f, -3.0f, -3.0f)
        close()
        moveTo(20.71f, 4.63f)
        lineToRelative(-1.34f, -1.34f)
        curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
        lineTo(9.0f, 12.25f)
        lineTo(11.75f, 15.0f)
        lineToRelative(8.96f, -8.96f)
        curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
        close()
      }
    }
    _brush = built
    return built
  }

private var _bugReport: ImageVector? = null

val Icons.Rounded.BugReport: ImageVector
  get() {
    _bugReport?.let { return it }
    val built = materialIcon(name = "Rounded.BugReport") {
      materialPath {
        moveTo(19.0f, 8.0f)
        horizontalLineToRelative(-1.81f)
        curveToRelative(-0.45f, -0.78f, -1.07f, -1.45f, -1.82f, -1.96f)
        lineToRelative(0.93f, -0.93f)
        curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
        curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
        lineToRelative(-1.47f, 1.47f)
        curveTo(12.96f, 5.06f, 12.49f, 5.0f, 12.0f, 5.0f)
        reflectiveCurveToRelative(-0.96f, 0.06f, -1.41f, 0.17f)
        lineTo(9.11f, 3.7f)
        curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
        curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
        lineToRelative(0.92f, 0.93f)
        curveTo(7.88f, 6.55f, 7.26f, 7.22f, 6.81f, 8.0f)
        lineTo(5.0f, 8.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(1.09f)
        curveToRelative(-0.05f, 0.33f, -0.09f, 0.66f, -0.09f, 1.0f)
        verticalLineToRelative(1.0f)
        lineTo(5.0f, 12.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(1.0f)
        verticalLineToRelative(1.0f)
        curveToRelative(0.0f, 0.34f, 0.04f, 0.67f, 0.09f, 1.0f)
        lineTo(5.0f, 16.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(1.81f)
        curveToRelative(1.04f, 1.79f, 2.97f, 3.0f, 5.19f, 3.0f)
        reflectiveCurveToRelative(4.15f, -1.21f, 5.19f, -3.0f)
        lineTo(19.0f, 18.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineToRelative(-1.09f)
        curveToRelative(0.05f, -0.33f, 0.09f, -0.66f, 0.09f, -1.0f)
        verticalLineToRelative(-1.0f)
        horizontalLineToRelative(1.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineToRelative(-1.0f)
        verticalLineToRelative(-1.0f)
        curveToRelative(0.0f, -0.34f, -0.04f, -0.67f, -0.09f, -1.0f)
        lineTo(19.0f, 10.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        close()
        moveTo(13.0f, 16.0f)
        horizontalLineToRelative(-2.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(2.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
        close()
        moveTo(13.0f, 12.0f)
        horizontalLineToRelative(-2.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(2.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
        close()
      }
    }
    _bugReport = built
    return built
  }

private var _callMerge: ImageVector? = null

val Icons.Rounded.CallMerge: ImageVector
  get() {
    _callMerge?.let { return it }
    val built = materialIcon(name = "Rounded.CallMerge") {
      materialPath {
        moveTo(17.7f, 19.7f)
        curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
        lineToRelative(-2.7f, -2.7f)
        lineTo(13.59f, 17.0f)
        lineToRelative(2.7f, 2.7f)
        curveToRelative(0.39f, 0.39f, 1.03f, 0.39f, 1.41f, 0.0f)
        close()
        moveTo(8.71f, 8.0f)
        horizontalLineTo(11.0f)
        verticalLineToRelative(5.59f)
        lineToRelative(-4.71f, 4.7f)
        curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
        curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
        lineToRelative(5.3f, -5.3f)
        verticalLineTo(8.0f)
        horizontalLineToRelative(2.29f)
        curveToRelative(0.45f, 0.0f, 0.67f, -0.54f, 0.35f, -0.85f)
        lineToRelative(-3.29f, -3.29f)
        curveToRelative(-0.2f, -0.2f, -0.51f, -0.2f, -0.71f, 0.0f)
        lineTo(8.35f, 7.15f)
        curveToRelative(-0.31f, 0.31f, -0.09f, 0.85f, 0.36f, 0.85f)
        close()
      }
    }
    _callMerge = built
    return built
  }

private var _cameraAlt: ImageVector? = null

val Icons.Rounded.CameraAlt: ImageVector
  get() {
    _cameraAlt?.let { return it }
    val built = materialIcon(name = "Rounded.CameraAlt") {
      materialPath {
        moveTo(12.0f, 12.0f)
        moveToRelative(-3.0f, 0.0f)
        arcToRelative(3.0f, 3.0f, 0.0f, true, true, 6.0f, 0.0f)
        arcToRelative(3.0f, 3.0f, 0.0f, true, true, -6.0f, 0.0f)
      }
      materialPath {
        moveTo(20.0f, 4.0f)
        horizontalLineToRelative(-3.17f)
        lineToRelative(-1.24f, -1.35f)
        curveToRelative(-0.37f, -0.41f, -0.91f, -0.65f, -1.47f, -0.65f)
        lineTo(9.88f, 2.0f)
        curveToRelative(-0.56f, 0.0f, -1.1f, 0.24f, -1.48f, 0.65f)
        lineTo(7.17f, 4.0f)
        lineTo(4.0f, 4.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(12.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(16.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(22.0f, 6.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(12.0f, 17.0f)
        curveToRelative(-2.76f, 0.0f, -5.0f, -2.24f, -5.0f, -5.0f)
        reflectiveCurveToRelative(2.24f, -5.0f, 5.0f, -5.0f)
        reflectiveCurveToRelative(5.0f, 2.24f, 5.0f, 5.0f)
        reflectiveCurveToRelative(-2.24f, 5.0f, -5.0f, 5.0f)
        close()
      }
    }
    _cameraAlt = built
    return built
  }

private var _cardGiftcard: ImageVector? = null

val Icons.Rounded.CardGiftcard: ImageVector
  get() {
    _cardGiftcard?.let { return it }
    val built = materialIcon(name = "Rounded.CardGiftcard") {
      materialPath {
        moveTo(20.0f, 6.0f)
        horizontalLineToRelative(-2.18f)
        curveToRelative(0.11f, -0.31f, 0.18f, -0.65f, 0.18f, -1.0f)
        curveToRelative(0.0f, -1.66f, -1.34f, -3.0f, -3.0f, -3.0f)
        curveToRelative(-1.05f, 0.0f, -1.96f, 0.54f, -2.5f, 1.35f)
        lineToRelative(-0.5f, 0.67f)
        lineToRelative(-0.5f, -0.68f)
        curveTo(10.96f, 2.54f, 10.05f, 2.0f, 9.0f, 2.0f)
        curveTo(7.34f, 2.0f, 6.0f, 3.34f, 6.0f, 5.0f)
        curveToRelative(0.0f, 0.35f, 0.07f, 0.69f, 0.18f, 1.0f)
        lineTo(4.0f, 6.0f)
        curveToRelative(-1.11f, 0.0f, -1.99f, 0.89f, -1.99f, 2.0f)
        lineTo(2.0f, 19.0f)
        curveToRelative(0.0f, 1.11f, 0.89f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(16.0f)
        curveToRelative(1.11f, 0.0f, 2.0f, -0.89f, 2.0f, -2.0f)
        lineTo(22.0f, 8.0f)
        curveToRelative(0.0f, -1.11f, -0.89f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(15.0f, 4.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
        reflectiveCurveToRelative(-1.0f, -0.45f, -1.0f, -1.0f)
        reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
        close()
        moveTo(9.0f, 4.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
        reflectiveCurveToRelative(-1.0f, -0.45f, -1.0f, -1.0f)
        reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
        close()
        moveTo(20.0f, 19.0f)
        lineTo(4.0f, 19.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineToRelative(16.0f)
        verticalLineToRelative(2.0f)
        close()
        moveTo(20.0f, 14.0f)
        lineTo(4.0f, 14.0f)
        lineTo(4.0f, 9.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(4.08f)
        lineTo(7.6f, 10.02f)
        curveToRelative(-0.33f, 0.45f, -0.23f, 1.08f, 0.22f, 1.4f)
        curveToRelative(0.44f, 0.32f, 1.07f, 0.22f, 1.39f, -0.22f)
        lineTo(12.0f, 7.4f)
        lineToRelative(2.79f, 3.8f)
        curveToRelative(0.32f, 0.44f, 0.95f, 0.54f, 1.39f, 0.22f)
        curveToRelative(0.45f, -0.32f, 0.55f, -0.95f, 0.22f, -1.4f)
        lineTo(14.92f, 8.0f)
        lineTo(19.0f, 8.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        verticalLineToRelative(5.0f)
        close()
      }
    }
    _cardGiftcard = built
    return built
  }

private var _category: ImageVector? = null

val Icons.Rounded.Category: ImageVector
  get() {
    _category?.let { return it }
    val built = materialIcon(name = "Rounded.Category") {
      materialPath {
        moveTo(11.15f, 3.4f)
        lineTo(7.43f, 9.48f)
        curveToRelative(-0.41f, 0.66f, 0.07f, 1.52f, 0.85f, 1.52f)
        horizontalLineToRelative(7.43f)
        curveToRelative(0.78f, 0.0f, 1.26f, -0.86f, 0.85f, -1.52f)
        lineTo(12.85f, 3.4f)
        curveToRelative(-0.39f, -0.64f, -1.31f, -0.64f, -1.7f, 0.0f)
        close()
      }
      materialPath {
        moveTo(17.5f, 17.5f)
        moveToRelative(-4.5f, 0.0f)
        arcToRelative(4.5f, 4.5f, 0.0f, true, true, 9.0f, 0.0f)
        arcToRelative(4.5f, 4.5f, 0.0f, true, true, -9.0f, 0.0f)
      }
      materialPath {
        moveTo(4.0f, 21.5f)
        horizontalLineToRelative(6.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineToRelative(-6.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineTo(4.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(6.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        close()
      }
    }
    _category = built
    return built
  }

private var _checkBoxOutlineBlank: ImageVector? = null

val Icons.Rounded.CheckBoxOutlineBlank: ImageVector
  get() {
    _checkBoxOutlineBlank?.let { return it }
    val built = materialIcon(name = "Rounded.CheckBoxOutlineBlank") {
      materialPath {
        moveTo(18.0f, 19.0f)
        lineTo(6.0f, 19.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        lineTo(5.0f, 6.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(12.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        verticalLineToRelative(12.0f)
        curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
        close()
        moveTo(19.0f, 3.0f)
        lineTo(5.0f, 3.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(14.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(14.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(21.0f, 5.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        close()
      }
    }
    _checkBoxOutlineBlank = built
    return built
  }

private var _checklist: ImageVector? = null

val Icons.Rounded.Checklist: ImageVector
  get() {
    _checklist?.let { return it }
    val built = materialIcon(name = "Rounded.Checklist") {
      materialPath {
        moveTo(22.0f, 8.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineToRelative(-7.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(7.0f)
        curveTo(21.55f, 9.0f, 22.0f, 8.55f, 22.0f, 8.0f)
        close()
        moveTo(13.0f, 16.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(7.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineToRelative(-7.0f)
        curveTo(13.45f, 15.0f, 13.0f, 15.45f, 13.0f, 16.0f)
        close()
        moveTo(10.47f, 4.63f)
        curveToRelative(0.39f, 0.39f, 0.39f, 1.02f, 0.0f, 1.41f)
        lineToRelative(-4.23f, 4.25f)
        curveToRelative(-0.39f, 0.39f, -1.02f, 0.39f, -1.42f, 0.0f)
        lineTo(2.7f, 8.16f)
        curveToRelative(-0.39f, -0.39f, -0.39f, -1.02f, 0.0f, -1.41f)
        curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0.0f)
        lineToRelative(1.42f, 1.42f)
        lineToRelative(3.54f, -3.54f)
        curveTo(9.45f, 4.25f, 10.09f, 4.25f, 10.47f, 4.63f)
        close()
        moveTo(10.48f, 12.64f)
        curveToRelative(0.39f, 0.39f, 0.39f, 1.02f, 0.0f, 1.41f)
        lineToRelative(-4.23f, 4.25f)
        curveToRelative(-0.39f, 0.39f, -1.02f, 0.39f, -1.42f, 0.0f)
        lineTo(2.7f, 16.16f)
        curveToRelative(-0.39f, -0.39f, -0.39f, -1.02f, 0.0f, -1.41f)
        reflectiveCurveToRelative(1.02f, -0.39f, 1.41f, 0.0f)
        lineToRelative(1.42f, 1.42f)
        lineToRelative(3.54f, -3.54f)
        curveTo(9.45f, 12.25f, 10.09f, 12.25f, 10.48f, 12.64f)
        lineTo(10.48f, 12.64f)
        close()
      }
    }
    _checklist = built
    return built
  }

private var _chevronRight: ImageVector? = null

val Icons.Rounded.ChevronRight: ImageVector
  get() {
    _chevronRight?.let { return it }
    val built = materialIcon(name = "Rounded.ChevronRight") {
      materialPath {
        moveTo(9.29f, 6.71f)
        curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
        lineTo(13.17f, 12.0f)
        lineToRelative(-3.88f, 3.88f)
        curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
        curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
        lineToRelative(4.59f, -4.59f)
        curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
        lineTo(10.7f, 6.7f)
        curveToRelative(-0.38f, -0.38f, -1.02f, -0.38f, -1.41f, 0.01f)
        close()
      }
    }
    _chevronRight = built
    return built
  }

private var _cloud: ImageVector? = null

val Icons.Rounded.Cloud: ImageVector
  get() {
    _cloud?.let { return it }
    val built = materialIcon(name = "Rounded.Cloud") {
      materialPath {
        moveTo(19.35f, 10.04f)
        curveTo(18.67f, 6.59f, 15.64f, 4.0f, 12.0f, 4.0f)
        curveTo(9.11f, 4.0f, 6.6f, 5.64f, 5.35f, 8.04f)
        curveTo(2.34f, 8.36f, 0.0f, 10.91f, 0.0f, 14.0f)
        curveToRelative(0.0f, 3.31f, 2.69f, 6.0f, 6.0f, 6.0f)
        horizontalLineToRelative(13.0f)
        curveToRelative(2.76f, 0.0f, 5.0f, -2.24f, 5.0f, -5.0f)
        curveToRelative(0.0f, -2.64f, -2.05f, -4.78f, -4.65f, -4.96f)
        close()
      }
    }
    _cloud = built
    return built
  }

private var _code: ImageVector? = null

val Icons.Rounded.Code: ImageVector
  get() {
    _code?.let { return it }
    val built = materialIcon(name = "Rounded.Code") {
      materialPath {
        moveTo(8.7f, 15.9f)
        lineTo(4.8f, 12.0f)
        lineToRelative(3.9f, -3.9f)
        curveToRelative(0.39f, -0.39f, 0.39f, -1.01f, 0.0f, -1.4f)
        curveToRelative(-0.39f, -0.39f, -1.01f, -0.39f, -1.4f, 0.0f)
        lineToRelative(-4.59f, 4.59f)
        curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
        lineToRelative(4.59f, 4.6f)
        curveToRelative(0.39f, 0.39f, 1.01f, 0.39f, 1.4f, 0.0f)
        curveToRelative(0.39f, -0.39f, 0.39f, -1.01f, 0.0f, -1.4f)
        close()
        moveTo(15.3f, 15.9f)
        lineToRelative(3.9f, -3.9f)
        lineToRelative(-3.9f, -3.9f)
        curveToRelative(-0.39f, -0.39f, -0.39f, -1.01f, 0.0f, -1.4f)
        curveToRelative(0.39f, -0.39f, 1.01f, -0.39f, 1.4f, 0.0f)
        lineToRelative(4.59f, 4.59f)
        curveToRelative(0.39f, 0.39f, 0.39f, 1.02f, 0.0f, 1.41f)
        lineToRelative(-4.59f, 4.6f)
        curveToRelative(-0.39f, 0.39f, -1.01f, 0.39f, -1.4f, 0.0f)
        curveToRelative(-0.39f, -0.39f, -0.39f, -1.01f, 0.0f, -1.4f)
        close()
      }
    }
    _code = built
    return built
  }

private var _collections: ImageVector? = null

val Icons.Rounded.Collections: ImageVector
  get() {
    _collections?.let { return it }
    val built = materialIcon(name = "Rounded.Collections") {
      materialPath {
        moveTo(22.0f, 16.0f)
        lineTo(22.0f, 4.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        lineTo(8.0f, 2.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(12.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(12.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        close()
        moveTo(11.4f, 12.53f)
        lineToRelative(1.63f, 2.18f)
        lineToRelative(2.58f, -3.22f)
        curveToRelative(0.2f, -0.25f, 0.58f, -0.25f, 0.78f, 0.0f)
        lineToRelative(2.96f, 3.7f)
        curveToRelative(0.26f, 0.33f, 0.03f, 0.81f, -0.39f, 0.81f)
        lineTo(9.0f, 16.0f)
        curveToRelative(-0.41f, 0.0f, -0.65f, -0.47f, -0.4f, -0.8f)
        lineToRelative(2.0f, -2.67f)
        curveToRelative(0.2f, -0.26f, 0.6f, -0.26f, 0.8f, 0.0f)
        close()
        moveTo(2.0f, 7.0f)
        verticalLineToRelative(13.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(13.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(5.0f, 20.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        lineTo(4.0f, 7.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
        close()
      }
    }
    _collections = built
    return built
  }

private var _compare: ImageVector? = null

val Icons.Rounded.Compare: ImageVector
  get() {
    _compare?.let { return it }
    val built = materialIcon(name = "Rounded.Compare") {
      materialPath {
        moveTo(10.0f, 3.0f)
        lineTo(5.0f, 3.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(14.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(5.0f)
        verticalLineToRelative(1.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
        lineTo(12.0f, 2.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(1.0f)
        close()
        moveTo(10.0f, 18.0f)
        lineTo(5.0f, 18.0f)
        lineToRelative(5.0f, -6.0f)
        verticalLineToRelative(6.0f)
        close()
        moveTo(19.0f, 3.0f)
        horizontalLineToRelative(-5.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(4.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        verticalLineToRelative(12.0f)
        lineToRelative(-5.0f, -6.0f)
        verticalLineToRelative(9.0f)
        horizontalLineToRelative(5.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(21.0f, 5.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        close()
      }
    }
    _compare = built
    return built
  }

private var _compress: ImageVector? = null

val Icons.Rounded.Compress: ImageVector
  get() {
    _compress?.let { return it }
    val built = materialIcon(name = "Rounded.Compress") {
      materialPath {
        moveTo(4.0f, 10.0f)
        lineTo(4.0f, 10.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(14.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineToRelative(0.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineTo(5.0f)
        curveTo(4.45f, 9.0f, 4.0f, 9.45f, 4.0f, 10.0f)
        close()
      }
      materialPath {
        moveTo(14.79f, 4.0f)
        horizontalLineTo(13.0f)
        verticalLineTo(2.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineToRelative(0.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(2.0f)
        horizontalLineTo(9.21f)
        curveTo(8.76f, 4.0f, 8.54f, 4.54f, 8.85f, 4.85f)
        lineToRelative(2.79f, 2.79f)
        curveToRelative(0.2f, 0.2f, 0.51f, 0.2f, 0.71f, 0.0f)
        lineToRelative(2.79f, -2.79f)
        curveTo(15.46f, 4.54f, 15.24f, 4.0f, 14.79f, 4.0f)
        close()
      }
      materialPath {
        moveTo(9.21f, 19.0f)
        horizontalLineTo(11.0f)
        verticalLineToRelative(2.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(0.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineToRelative(1.79f)
        curveToRelative(0.45f, 0.0f, 0.67f, -0.54f, 0.35f, -0.85f)
        lineToRelative(-2.79f, -2.79f)
        curveToRelative(-0.2f, -0.2f, -0.51f, -0.2f, -0.71f, 0.0f)
        lineToRelative(-2.79f, 2.79f)
        curveTo(8.54f, 18.46f, 8.76f, 19.0f, 9.21f, 19.0f)
        close()
      }
      materialPath {
        moveTo(5.0f, 14.0f)
        horizontalLineToRelative(14.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineToRelative(0.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineTo(5.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(0.0f)
        curveTo(4.0f, 13.55f, 4.45f, 14.0f, 5.0f, 14.0f)
        close()
      }
    }
    _compress = built
    return built
  }

private var _contentCopy: ImageVector? = null

val Icons.Rounded.ContentCopy: ImageVector
  get() {
    _contentCopy?.let { return it }
    val built = materialIcon(name = "Rounded.ContentCopy") {
      materialPath {
        moveTo(15.0f, 20.0f)
        horizontalLineTo(5.0f)
        verticalLineTo(7.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineToRelative(0.0f)
        curveTo(3.45f, 6.0f, 3.0f, 6.45f, 3.0f, 7.0f)
        verticalLineToRelative(13.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(10.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineToRelative(0.0f)
        curveTo(16.0f, 20.45f, 15.55f, 20.0f, 15.0f, 20.0f)
        close()
        moveTo(20.0f, 16.0f)
        verticalLineTo(4.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        horizontalLineTo(9.0f)
        curveTo(7.9f, 2.0f, 7.0f, 2.9f, 7.0f, 4.0f)
        verticalLineToRelative(12.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(9.0f)
        curveTo(19.1f, 18.0f, 20.0f, 17.1f, 20.0f, 16.0f)
        close()
        moveTo(18.0f, 16.0f)
        horizontalLineTo(9.0f)
        verticalLineTo(4.0f)
        horizontalLineToRelative(9.0f)
        verticalLineTo(16.0f)
        close()
      }
    }
    _contentCopy = built
    return built
  }

private var _contentCut: ImageVector? = null

val Icons.Rounded.ContentCut: ImageVector
  get() {
    _contentCut?.let { return it }
    val built = materialIcon(name = "Rounded.ContentCut") {
      materialPath {
        moveTo(9.64f, 7.64f)
        curveToRelative(0.29f, -0.62f, 0.42f, -1.33f, 0.34f, -2.09f)
        curveToRelative(-0.19f, -1.73f, -1.54f, -3.2f, -3.26f, -3.49f)
        curveToRelative(-2.77f, -0.48f, -5.14f, 1.89f, -4.66f, 4.65f)
        curveToRelative(0.3f, 1.72f, 1.76f, 3.07f, 3.49f, 3.26f)
        curveToRelative(0.76f, 0.08f, 1.46f, -0.05f, 2.09f, -0.34f)
        lineTo(10.0f, 12.0f)
        lineToRelative(-2.36f, 2.36f)
        curveToRelative(-0.62f, -0.29f, -1.33f, -0.42f, -2.09f, -0.34f)
        curveToRelative(-1.73f, 0.19f, -3.2f, 1.54f, -3.49f, 3.26f)
        curveToRelative(-0.48f, 2.77f, 1.89f, 5.13f, 4.65f, 4.65f)
        curveToRelative(1.72f, -0.3f, 3.07f, -1.76f, 3.26f, -3.49f)
        curveToRelative(0.08f, -0.76f, -0.05f, -1.46f, -0.34f, -2.09f)
        lineTo(12.0f, 14.0f)
        lineToRelative(7.59f, 7.59f)
        curveToRelative(0.89f, 0.89f, 2.41f, 0.26f, 2.41f, -1.0f)
        verticalLineToRelative(-0.01f)
        curveToRelative(0.0f, -0.37f, -0.15f, -0.73f, -0.41f, -1.0f)
        lineTo(9.64f, 7.64f)
        close()
        moveTo(6.0f, 8.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, -0.89f, -2.0f, -2.0f)
        reflectiveCurveToRelative(0.9f, -2.0f, 2.0f, -2.0f)
        reflectiveCurveToRelative(2.0f, 0.89f, 2.0f, 2.0f)
        reflectiveCurveToRelative(-0.9f, 2.0f, -2.0f, 2.0f)
        close()
        moveTo(6.0f, 20.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, -0.89f, -2.0f, -2.0f)
        reflectiveCurveToRelative(0.9f, -2.0f, 2.0f, -2.0f)
        reflectiveCurveToRelative(2.0f, 0.89f, 2.0f, 2.0f)
        reflectiveCurveToRelative(-0.9f, 2.0f, -2.0f, 2.0f)
        close()
        moveTo(12.0f, 12.5f)
        curveToRelative(-0.28f, 0.0f, -0.5f, -0.22f, -0.5f, -0.5f)
        reflectiveCurveToRelative(0.22f, -0.5f, 0.5f, -0.5f)
        reflectiveCurveToRelative(0.5f, 0.22f, 0.5f, 0.5f)
        reflectiveCurveToRelative(-0.22f, 0.5f, -0.5f, 0.5f)
        close()
        moveTo(19.59f, 2.41f)
        lineTo(13.0f, 9.0f)
        lineToRelative(2.0f, 2.0f)
        lineToRelative(6.59f, -6.59f)
        curveToRelative(0.26f, -0.26f, 0.41f, -0.62f, 0.41f, -1.0f)
        lineTo(22.0f, 3.4f)
        curveToRelative(0.0f, -1.25f, -1.52f, -1.88f, -2.41f, -0.99f)
        close()
      }
    }
    _contentCut = built
    return built
  }

private var _contentPaste: ImageVector? = null

val Icons.Rounded.ContentPaste: ImageVector
  get() {
    _contentPaste?.let { return it }
    val built = materialIcon(name = "Rounded.ContentPaste") {
      materialPath {
        moveTo(19.0f, 2.0f)
        horizontalLineToRelative(-4.18f)
        curveTo(14.4f, 0.84f, 13.3f, 0.0f, 12.0f, 0.0f)
        reflectiveCurveTo(9.6f, 0.84f, 9.18f, 2.0f)
        lineTo(5.0f, 2.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(16.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(14.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(21.0f, 4.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(12.0f, 2.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
        reflectiveCurveToRelative(-1.0f, -0.45f, -1.0f, -1.0f)
        reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
        close()
        moveTo(18.0f, 20.0f)
        lineTo(6.0f, 20.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        lineTo(5.0f, 5.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(1.0f)
        verticalLineToRelative(1.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(6.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(17.0f, 4.0f)
        horizontalLineToRelative(1.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        verticalLineToRelative(14.0f)
        curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
        close()
      }
    }
    _contentPaste = built
    return built
  }

private var _createNewFolder: ImageVector? = null

val Icons.Rounded.CreateNewFolder: ImageVector
  get() {
    _createNewFolder?.let { return it }
    val built = materialIcon(name = "Rounded.CreateNewFolder") {
      materialPath {
        moveTo(20.0f, 6.0f)
        horizontalLineToRelative(-8.0f)
        lineToRelative(-1.41f, -1.41f)
        curveTo(10.21f, 4.21f, 9.7f, 4.0f, 9.17f, 4.0f)
        lineTo(4.0f, 4.0f)
        curveToRelative(-1.11f, 0.0f, -1.99f, 0.89f, -1.99f, 2.0f)
        lineTo(2.0f, 18.0f)
        curveToRelative(0.0f, 1.11f, 0.89f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(16.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(22.0f, 8.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(18.0f, 14.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineToRelative(2.0f)
        curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
        reflectiveCurveToRelative(-1.0f, -0.45f, -1.0f, -1.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineToRelative(-2.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(2.0f)
        verticalLineToRelative(-2.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        reflectiveCurveToRelative(1.0f, 0.45f, 1.0f, 1.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(2.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
        close()
      }
    }
    _createNewFolder = built
    return built
  }

private var _crop: ImageVector? = null

val Icons.Rounded.Crop: ImageVector
  get() {
    _crop?.let { return it }
    val built = materialIcon(name = "Rounded.Crop") {
      materialPath {
        moveTo(17.0f, 15.0f)
        horizontalLineToRelative(2.0f)
        lineTo(19.0f, 7.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        lineTo(9.0f, 5.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(7.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        verticalLineToRelative(7.0f)
        close()
        moveTo(8.0f, 17.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        lineTo(7.0f, 2.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(3.0f)
        lineTo(2.0f, 5.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(3.0f)
        verticalLineToRelative(10.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(10.0f)
        verticalLineToRelative(3.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineToRelative(-3.0f)
        horizontalLineToRelative(3.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(8.0f, 17.0f)
        close()
      }
    }
    _crop = built
    return built
  }

private var _cropFree: ImageVector? = null

val Icons.Rounded.CropFree: ImageVector
  get() {
    _cropFree?.let { return it }
    val built = materialIcon(name = "Rounded.CropFree") {
      materialPath {
        moveTo(3.0f, 5.0f)
        verticalLineToRelative(3.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
        lineTo(5.0f, 6.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(2.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(5.0f, 3.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        close()
        moveTo(4.0f, 15.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(3.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(3.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(6.0f, 19.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        verticalLineToRelative(-2.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        close()
        moveTo(19.0f, 18.0f)
        curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
        horizontalLineToRelative(-2.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(3.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineToRelative(-3.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(2.0f)
        close()
        moveTo(19.0f, 3.0f)
        horizontalLineToRelative(-3.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(2.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        verticalLineToRelative(2.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
        lineTo(21.0f, 5.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        close()
      }
    }
    _cropFree = built
    return built
  }

private var _deleteOutline: ImageVector? = null

val Icons.Rounded.DeleteOutline: ImageVector
  get() {
    _deleteOutline?.let { return it }
    val built = materialIcon(name = "Rounded.DeleteOutline") {
      materialPath {
        moveTo(6.0f, 19.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(8.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(18.0f, 9.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        lineTo(8.0f, 7.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(10.0f)
        close()
        moveTo(9.0f, 9.0f)
        horizontalLineToRelative(6.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        verticalLineToRelative(8.0f)
        curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
        lineTo(9.0f, 19.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        verticalLineToRelative(-8.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        close()
        moveTo(15.5f, 4.0f)
        lineToRelative(-0.71f, -0.71f)
        curveToRelative(-0.18f, -0.18f, -0.44f, -0.29f, -0.7f, -0.29f)
        lineTo(9.91f, 3.0f)
        curveToRelative(-0.26f, 0.0f, -0.52f, 0.11f, -0.7f, 0.29f)
        lineTo(8.5f, 4.0f)
        lineTo(6.0f, 4.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(12.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineToRelative(-2.5f)
        close()
      }
    }
    _deleteOutline = built
    return built
  }

private var _description: ImageVector? = null

val Icons.Rounded.Description: ImageVector
  get() {
    _description?.let { return it }
    val built = materialIcon(name = "Rounded.Description") {
      materialPath {
        moveTo(14.59f, 2.59f)
        curveToRelative(-0.38f, -0.38f, -0.89f, -0.59f, -1.42f, -0.59f)
        lineTo(6.0f, 2.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(16.0f)
        curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 1.99f, 2.0f)
        lineTo(18.0f, 22.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(20.0f, 8.83f)
        curveToRelative(0.0f, -0.53f, -0.21f, -1.04f, -0.59f, -1.41f)
        lineToRelative(-4.82f, -4.83f)
        close()
        moveTo(15.0f, 18.0f)
        lineTo(9.0f, 18.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(6.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
        close()
        moveTo(15.0f, 14.0f)
        lineTo(9.0f, 14.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(6.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
        close()
        moveTo(13.0f, 8.0f)
        lineTo(13.0f, 3.5f)
        lineTo(18.5f, 9.0f)
        lineTo(14.0f, 9.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        close()
      }
    }
    _description = built
    return built
  }

private var _documentScanner: ImageVector? = null

val Icons.Rounded.DocumentScanner: ImageVector
  get() {
    _documentScanner?.let { return it }
    val built = materialIcon(name = "Rounded.DocumentScanner") {
      materialPath {
        moveTo(3.0f, 6.0f)
        curveTo(2.45f, 6.0f, 2.0f, 5.55f, 2.0f, 5.0f)
        verticalLineTo(2.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(3.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        reflectiveCurveTo(6.55f, 3.0f, 6.0f, 3.0f)
        horizontalLineTo(4.0f)
        verticalLineToRelative(2.0f)
        curveTo(4.0f, 5.55f, 3.55f, 6.0f, 3.0f, 6.0f)
        close()
        moveTo(17.0f, 2.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(2.0f)
        verticalLineToRelative(2.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineTo(2.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineToRelative(-3.0f)
        curveTo(17.45f, 1.0f, 17.0f, 1.45f, 17.0f, 2.0f)
        close()
        moveTo(3.0f, 18.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(3.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(3.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineTo(4.0f)
        verticalLineToRelative(-2.0f)
        curveTo(4.0f, 18.45f, 3.55f, 18.0f, 3.0f, 18.0f)
        close()
        moveTo(17.0f, 22.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(3.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineToRelative(-3.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(-2.0f)
        curveTo(17.45f, 21.0f, 17.0f, 21.45f, 17.0f, 22.0f)
        close()
        moveTo(19.0f, 18.0f)
        curveToRelative(0.0f, 1.1f, -0.9f, 2.0f, -2.0f, 2.0f)
        horizontalLineTo(7.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, -0.9f, -2.0f, -2.0f)
        verticalLineTo(6.0f)
        curveToRelative(0.0f, -1.1f, 0.9f, -2.0f, 2.0f, -2.0f)
        horizontalLineToRelative(10.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, 0.9f, 2.0f, 2.0f)
        verticalLineTo(18.0f)
        close()
        moveTo(9.0f, 9.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(4.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineToRelative(-4.0f)
        curveTo(9.45f, 8.0f, 9.0f, 8.45f, 9.0f, 9.0f)
        close()
        moveTo(9.0f, 12.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(4.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineToRelative(-4.0f)
        curveTo(9.45f, 11.0f, 9.0f, 11.45f, 9.0f, 12.0f)
        close()
        moveTo(9.0f, 15.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(4.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineToRelative(-4.0f)
        curveTo(9.45f, 14.0f, 9.0f, 14.45f, 9.0f, 15.0f)
        close()
      }
    }
    _documentScanner = built
    return built
  }

private var _doneAll: ImageVector? = null

val Icons.Rounded.DoneAll: ImageVector
  get() {
    _doneAll?.let { return it }
    val built = materialIcon(name = "Rounded.DoneAll") {
      materialPath {
        moveTo(17.3f, 6.3f)
        curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
        lineToRelative(-5.64f, 5.64f)
        lineToRelative(1.41f, 1.41f)
        lineTo(17.3f, 7.7f)
        curveToRelative(0.38f, -0.38f, 0.38f, -1.02f, 0.0f, -1.4f)
        close()
        moveTo(21.54f, 6.29f)
        lineToRelative(-9.88f, 9.88f)
        lineToRelative(-3.48f, -3.47f)
        curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
        curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
        lineToRelative(4.18f, 4.18f)
        curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
        lineTo(22.95f, 7.71f)
        curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
        horizontalLineToRelative(-0.01f)
        curveToRelative(-0.38f, -0.4f, -1.01f, -0.4f, -1.4f, -0.01f)
        close()
        moveTo(1.12f, 14.12f)
        lineTo(5.3f, 18.3f)
        curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
        lineToRelative(0.7f, -0.7f)
        lineToRelative(-4.88f, -4.9f)
        curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
        curveToRelative(-0.39f, 0.39f, -0.39f, 1.03f, 0.0f, 1.42f)
        close()
      }
    }
    _doneAll = built
    return built
  }

private var _download: ImageVector? = null

val Icons.Rounded.Download: ImageVector
  get() {
    _download?.let { return it }
    val built = materialIcon(name = "Rounded.Download") {
      materialPath {
        moveTo(16.59f, 9.0f)
        horizontalLineTo(15.0f)
        verticalLineTo(4.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineToRelative(-4.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(5.0f)
        horizontalLineTo(7.41f)
        curveToRelative(-0.89f, 0.0f, -1.34f, 1.08f, -0.71f, 1.71f)
        lineToRelative(4.59f, 4.59f)
        curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
        lineToRelative(4.59f, -4.59f)
        curveToRelative(0.63f, -0.63f, 0.19f, -1.71f, -0.7f, -1.71f)
        close()
        moveTo(5.0f, 19.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(12.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineTo(6.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        close()
      }
    }
    _download = built
    return built
  }

private var _dragIndicator: ImageVector? = null

val Icons.Rounded.DragIndicator: ImageVector
  get() {
    _dragIndicator?.let { return it }
    val built = materialIcon(name = "Rounded.DragIndicator") {
      materialPath {
        moveTo(11.0f, 18.0f)
        curveToRelative(0.0f, 1.1f, -0.9f, 2.0f, -2.0f, 2.0f)
        reflectiveCurveToRelative(-2.0f, -0.9f, -2.0f, -2.0f)
        reflectiveCurveToRelative(0.9f, -2.0f, 2.0f, -2.0f)
        reflectiveCurveToRelative(2.0f, 0.9f, 2.0f, 2.0f)
        close()
        moveTo(9.0f, 10.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
        reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
        reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(9.0f, 4.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
        reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
        reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(15.0f, 8.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
        reflectiveCurveToRelative(-2.0f, 0.9f, -2.0f, 2.0f)
        reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
        close()
        moveTo(15.0f, 10.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
        reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
        reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(15.0f, 16.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
        reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
        reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
        close()
      }
    }
    _dragIndicator = built
    return built
  }

private var _draw: ImageVector? = null

val Icons.Rounded.Draw: ImageVector
  get() {
    _draw?.let { return it }
    val built = materialIcon(name = "Rounded.Draw") {
      materialPath {
        moveTo(18.85f, 10.39f)
        lineToRelative(1.06f, -1.06f)
        curveToRelative(0.78f, -0.78f, 0.78f, -2.05f, 0.0f, -2.83f)
        lineTo(18.5f, 5.09f)
        curveToRelative(-0.78f, -0.78f, -2.05f, -0.78f, -2.83f, 0.0f)
        lineToRelative(-1.06f, 1.06f)
        lineTo(18.85f, 10.39f)
        close()
        moveTo(13.19f, 7.56f)
        lineToRelative(-9.05f, 9.05f)
        curveTo(4.05f, 16.7f, 4.0f, 16.83f, 4.0f, 16.96f)
        verticalLineToRelative(3.54f)
        curveTo(4.0f, 20.78f, 4.22f, 21.0f, 4.5f, 21.0f)
        horizontalLineToRelative(3.54f)
        curveToRelative(0.13f, 0.0f, 0.26f, -0.05f, 0.35f, -0.15f)
        lineToRelative(9.05f, -9.05f)
        lineTo(13.19f, 7.56f)
        close()
        moveTo(19.0f, 17.5f)
        curveToRelative(0.0f, 2.19f, -2.54f, 3.5f, -5.0f, 3.5f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
        curveToRelative(1.54f, 0.0f, 3.0f, -0.73f, 3.0f, -1.5f)
        curveToRelative(0.0f, -0.47f, -0.48f, -0.87f, -1.23f, -1.2f)
        lineToRelative(1.48f, -1.48f)
        curveTo(18.32f, 15.45f, 19.0f, 16.29f, 19.0f, 17.5f)
        close()
        moveTo(4.58f, 13.35f)
        curveTo(3.61f, 12.79f, 3.0f, 12.06f, 3.0f, 11.0f)
        curveToRelative(0.0f, -1.8f, 1.89f, -2.63f, 3.56f, -3.36f)
        curveTo(7.59f, 7.18f, 9.0f, 6.56f, 9.0f, 6.0f)
        curveToRelative(0.0f, -0.41f, -0.78f, -1.0f, -2.0f, -1.0f)
        curveTo(5.74f, 5.0f, 5.2f, 5.61f, 5.17f, 5.64f)
        curveTo(4.82f, 6.05f, 4.19f, 6.1f, 3.77f, 5.76f)
        curveTo(3.36f, 5.42f, 3.28f, 4.81f, 3.62f, 4.38f)
        curveTo(3.73f, 4.24f, 4.76f, 3.0f, 7.0f, 3.0f)
        curveToRelative(2.24f, 0.0f, 4.0f, 1.32f, 4.0f, 3.0f)
        curveToRelative(0.0f, 1.87f, -1.93f, 2.72f, -3.64f, 3.47f)
        curveTo(6.42f, 9.88f, 5.0f, 10.5f, 5.0f, 11.0f)
        curveToRelative(0.0f, 0.31f, 0.43f, 0.6f, 1.07f, 0.86f)
        lineTo(4.58f, 13.35f)
        close()
      }
    }
    _draw = built
    return built
  }

private var _driveFileRenameOutline: ImageVector? = null

val Icons.Rounded.DriveFileRenameOutline: ImageVector
  get() {
    _driveFileRenameOutline?.let { return it }
    val built = materialIcon(name = "Rounded.DriveFileRenameOutline") {
      materialPath {
        moveTo(15.0f, 16.0f)
        lineToRelative(-4.0f, 4.0f)
        horizontalLineToRelative(8.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineToRelative(0.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        horizontalLineTo(15.0f)
        close()
      }
      materialPath {
        moveTo(12.06f, 7.19f)
        lineToRelative(-8.77f, 8.77f)
        curveTo(3.11f, 16.14f, 3.0f, 16.4f, 3.0f, 16.66f)
        verticalLineTo(19.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(2.34f)
        curveToRelative(0.27f, 0.0f, 0.52f, -0.11f, 0.71f, -0.29f)
        lineToRelative(8.77f, -8.77f)
        lineTo(12.06f, 7.19f)
        close()
      }
      materialPath {
        moveTo(18.71f, 8.04f)
        curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
        lineToRelative(-2.34f, -2.34f)
        curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
        lineToRelative(-1.83f, 1.83f)
        lineToRelative(3.75f, 3.75f)
        lineTo(18.71f, 8.04f)
        close()
      }
    }
    _driveFileRenameOutline = built
    return built
  }

private var _editNote: ImageVector? = null

val Icons.Rounded.EditNote: ImageVector
  get() {
    _editNote?.let { return it }
    val built = materialIcon(name = "Rounded.EditNote") {
      materialPath {
        moveTo(14.0f, 11.0f)
        curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
        horizontalLineTo(4.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(9.0f)
        curveTo(13.55f, 10.0f, 14.0f, 10.45f, 14.0f, 11.0f)
        close()
        moveTo(3.0f, 7.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(9.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineTo(4.0f)
        curveTo(3.45f, 6.0f, 3.0f, 6.45f, 3.0f, 7.0f)
        close()
        moveTo(10.0f, 15.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineTo(4.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(5.0f)
        curveTo(9.55f, 16.0f, 10.0f, 15.55f, 10.0f, 15.0f)
        close()
        moveTo(18.01f, 12.87f)
        lineToRelative(0.71f, -0.71f)
        curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0.0f)
        lineToRelative(0.71f, 0.71f)
        curveToRelative(0.39f, 0.39f, 0.39f, 1.02f, 0.0f, 1.41f)
        lineToRelative(-0.71f, 0.71f)
        lineTo(18.01f, 12.87f)
        close()
        moveTo(17.3f, 13.58f)
        lineToRelative(-5.16f, 5.16f)
        curveTo(12.05f, 18.83f, 12.0f, 18.95f, 12.0f, 19.09f)
        verticalLineToRelative(1.41f)
        curveToRelative(0.0f, 0.28f, 0.22f, 0.5f, 0.5f, 0.5f)
        horizontalLineToRelative(1.41f)
        curveToRelative(0.13f, 0.0f, 0.26f, -0.05f, 0.35f, -0.15f)
        lineToRelative(5.16f, -5.16f)
        lineTo(17.3f, 13.58f)
        close()
      }
    }
    _editNote = built
    return built
  }

private var _expandMore: ImageVector? = null

val Icons.Rounded.ExpandMore: ImageVector
  get() {
    _expandMore?.let { return it }
    val built = materialIcon(name = "Rounded.ExpandMore") {
      materialPath {
        moveTo(15.88f, 9.29f)
        lineTo(12.0f, 13.17f)
        lineTo(8.12f, 9.29f)
        curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
        curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
        lineToRelative(4.59f, 4.59f)
        curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
        lineToRelative(4.59f, -4.59f)
        curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
        curveToRelative(-0.39f, -0.38f, -1.03f, -0.39f, -1.42f, 0.0f)
        close()
      }
    }
    _expandMore = built
    return built
  }

private var _fileDownloadDone: ImageVector? = null

val Icons.Rounded.FileDownloadDone: ImageVector
  get() {
    _fileDownloadDone?.let { return it }
    val built = materialIcon(name = "Rounded.FileDownloadDone") {
      materialPath {
        moveTo(19.42f, 4.71f)
        lineTo(19.42f, 4.71f)
        curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
        lineToRelative(-8.48f, 8.49f)
        lineTo(5.99f, 9.66f)
        curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
        lineToRelative(0.0f, 0.0f)
        curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
        lineToRelative(4.24f, 4.24f)
        curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
        lineToRelative(9.19f, -9.19f)
        curveTo(19.82f, 5.73f, 19.82f, 5.1f, 19.42f, 4.71f)
        close()
      }
      materialPath {
        moveTo(6.0f, 20.0f)
        horizontalLineToRelative(12.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineToRelative(0.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineTo(6.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(0.0f)
        curveTo(5.0f, 19.55f, 5.45f, 20.0f, 6.0f, 20.0f)
        close()
      }
    }
    _fileDownloadDone = built
    return built
  }

private var _fileOpen: ImageVector? = null

val Icons.Rounded.FileOpen: ImageVector
  get() {
    _fileOpen?.let { return it }
    val built = materialIcon(name = "Rounded.FileOpen") {
      materialPath {
        moveTo(13.17f, 2.0f)
        horizontalLineTo(6.0f)
        curveTo(4.9f, 2.0f, 4.0f, 2.9f, 4.0f, 4.0f)
        verticalLineToRelative(16.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(9.0f)
        verticalLineToRelative(-6.0f)
        curveToRelative(0.0f, -1.1f, 0.9f, -2.0f, 2.0f, -2.0f)
        horizontalLineToRelative(3.0f)
        verticalLineTo(8.83f)
        curveToRelative(0.0f, -0.53f, -0.21f, -1.04f, -0.59f, -1.41f)
        lineToRelative(-4.83f, -4.83f)
        curveTo(14.21f, 2.21f, 13.7f, 2.0f, 13.17f, 2.0f)
        close()
        moveTo(13.0f, 8.0f)
        verticalLineTo(3.5f)
        lineTo(18.5f, 9.0f)
        horizontalLineTo(14.0f)
        curveTo(13.45f, 9.0f, 13.0f, 8.55f, 13.0f, 8.0f)
        close()
        moveTo(22.66f, 17.0f)
        curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
        horizontalLineToRelative(-1.24f)
        lineToRelative(2.24f, 2.24f)
        curveToRelative(0.39f, 0.39f, 0.39f, 1.02f, 0.0f, 1.41f)
        lineToRelative(0.0f, 0.0f)
        curveToRelative(-0.39f, 0.39f, -1.02f, 0.39f, -1.41f, 0.0f)
        lineTo(19.0f, 19.41f)
        lineToRelative(0.0f, 1.24f)
        curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        verticalLineTo(17.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(3.66f)
        curveTo(22.21f, 16.0f, 22.66f, 16.45f, 22.66f, 17.0f)
        close()
      }
    }
    _fileOpen = built
    return built
  }

private var _filterAltOff: ImageVector? = null

val Icons.Rounded.FilterAltOff: ImageVector
  get() {
    _filterAltOff?.let { return it }
    val built = materialIcon(name = "Rounded.FilterAltOff") {
      materialPath {
        moveTo(19.79f, 5.61f)
        curveTo(20.3f, 4.95f, 19.83f, 4.0f, 19.0f, 4.0f)
        horizontalLineTo(6.83f)
        lineToRelative(7.97f, 7.97f)
        lineTo(19.79f, 5.61f)
        close()
      }
      materialPath {
        moveTo(20.49f, 20.49f)
        lineTo(3.51f, 3.51f)
        curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
        curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
        lineTo(10.0f, 13.0f)
        verticalLineToRelative(5.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineToRelative(-1.17f)
        lineToRelative(5.07f, 5.07f)
        curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
        reflectiveCurveTo(20.88f, 20.88f, 20.49f, 20.49f)
        close()
      }
    }
    _filterAltOff = built
    return built
  }

private var _findInPage: ImageVector? = null

val Icons.Rounded.FindInPage: ImageVector
  get() {
    _findInPage?.let { return it }
    val built = materialIcon(name = "Rounded.FindInPage") {
      materialPath {
        moveTo(20.0f, 19.59f)
        verticalLineTo(8.83f)
        curveToRelative(0.0f, -0.53f, -0.21f, -1.04f, -0.59f, -1.41f)
        lineToRelative(-4.83f, -4.83f)
        curveToRelative(-0.37f, -0.38f, -0.88f, -0.59f, -1.41f, -0.59f)
        horizontalLineTo(6.0f)
        curveToRelative(-1.1f, 0.0f, -1.99f, 0.9f, -1.99f, 2.0f)
        lineTo(4.0f, 20.0f)
        curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 1.99f, 2.0f)
        horizontalLineTo(18.0f)
        curveToRelative(0.45f, 0.0f, 0.85f, -0.15f, 1.19f, -0.4f)
        lineToRelative(-4.43f, -4.43f)
        curveToRelative(-0.86f, 0.56f, -1.89f, 0.88f, -3.0f, 0.82f)
        curveToRelative(-2.37f, -0.11f, -4.4f, -1.96f, -4.72f, -4.31f)
        curveToRelative(-0.44f, -3.35f, 2.45f, -6.18f, 5.83f, -5.61f)
        curveToRelative(1.95f, 0.33f, 3.57f, 1.85f, 4.0f, 3.78f)
        curveToRelative(0.33f, 1.46f, 0.01f, 2.82f, -0.7f, 3.9f)
        lineTo(20.0f, 19.59f)
        close()
        moveTo(9.0f, 13.0f)
        curveToRelative(0.0f, 1.66f, 1.34f, 3.0f, 3.0f, 3.0f)
        reflectiveCurveToRelative(3.0f, -1.34f, 3.0f, -3.0f)
        reflectiveCurveToRelative(-1.34f, -3.0f, -3.0f, -3.0f)
        reflectiveCurveToRelative(-3.0f, 1.34f, -3.0f, 3.0f)
        close()
      }
    }
    _findInPage = built
    return built
  }

private var _findReplace: ImageVector? = null

val Icons.Rounded.FindReplace: ImageVector
  get() {
    _findReplace?.let { return it }
    val built = materialIcon(name = "Rounded.FindReplace") {
      materialPath {
        moveTo(11.0f, 6.0f)
        curveToRelative(1.38f, 0.0f, 2.63f, 0.56f, 3.54f, 1.46f)
        lineToRelative(-1.69f, 1.69f)
        curveToRelative(-0.31f, 0.31f, -0.09f, 0.85f, 0.36f, 0.85f)
        horizontalLineToRelative(4.29f)
        curveToRelative(0.28f, 0.0f, 0.5f, -0.22f, 0.5f, -0.5f)
        lineTo(18.0f, 5.21f)
        curveToRelative(0.0f, -0.45f, -0.54f, -0.67f, -0.85f, -0.35f)
        lineToRelative(-1.2f, 1.2f)
        curveTo(14.68f, 4.78f, 12.93f, 4.0f, 11.0f, 4.0f)
        curveTo(7.96f, 4.0f, 5.38f, 5.94f, 4.42f, 8.64f)
        curveToRelative(-0.24f, 0.66f, 0.23f, 1.36f, 0.93f, 1.36f)
        curveToRelative(0.42f, 0.0f, 0.79f, -0.26f, 0.93f, -0.66f)
        curveTo(6.96f, 7.4f, 8.82f, 6.0f, 11.0f, 6.0f)
        close()
        moveTo(16.64f, 15.14f)
        curveToRelative(0.4f, -0.54f, 0.72f, -1.15f, 0.95f, -1.8f)
        curveToRelative(0.23f, -0.65f, -0.25f, -1.34f, -0.94f, -1.34f)
        curveToRelative(-0.42f, 0.0f, -0.79f, 0.26f, -0.93f, 0.66f)
        curveTo(15.04f, 14.6f, 13.18f, 16.0f, 11.0f, 16.0f)
        curveToRelative(-1.38f, 0.0f, -2.63f, -0.56f, -3.54f, -1.46f)
        lineToRelative(1.69f, -1.69f)
        curveToRelative(0.31f, -0.31f, 0.09f, -0.85f, -0.36f, -0.85f)
        lineTo(4.5f, 12.0f)
        curveToRelative(-0.28f, 0.0f, -0.5f, 0.22f, -0.5f, 0.5f)
        verticalLineToRelative(4.29f)
        curveToRelative(0.0f, 0.45f, 0.54f, 0.67f, 0.85f, 0.35f)
        lineToRelative(1.2f, -1.2f)
        curveTo(7.32f, 17.22f, 9.07f, 18.0f, 11.0f, 18.0f)
        curveToRelative(1.55f, 0.0f, 2.98f, -0.51f, 4.14f, -1.36f)
        lineToRelative(4.11f, 4.11f)
        curveToRelative(0.41f, 0.41f, 1.08f, 0.41f, 1.49f, 0.0f)
        curveToRelative(0.41f, -0.41f, 0.41f, -1.08f, 0.0f, -1.49f)
        lineToRelative(-4.1f, -4.12f)
        close()
      }
    }
    _findReplace = built
    return built
  }

private var _folder: ImageVector? = null

val Icons.Rounded.Folder: ImageVector
  get() {
    _folder?.let { return it }
    val built = materialIcon(name = "Rounded.Folder") {
      materialPath {
        moveTo(10.59f, 4.59f)
        curveTo(10.21f, 4.21f, 9.7f, 4.0f, 9.17f, 4.0f)
        horizontalLineTo(4.0f)
        curveToRelative(-1.1f, 0.0f, -1.99f, 0.9f, -1.99f, 2.0f)
        lineTo(2.0f, 18.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(16.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineTo(8.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        horizontalLineToRelative(-8.0f)
        lineToRelative(-1.41f, -1.41f)
        close()
      }
    }
    _folder = built
    return built
  }

private var _folderCopy: ImageVector? = null

val Icons.Rounded.FolderCopy: ImageVector
  get() {
    _folderCopy?.let { return it }
    val built = materialIcon(name = "Rounded.FolderCopy") {
      materialPath {
        moveTo(2.0f, 6.0f)
        lineTo(2.0f, 6.0f)
        curveTo(1.45f, 6.0f, 1.0f, 6.45f, 1.0f, 7.0f)
        verticalLineToRelative(12.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(16.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineToRelative(0.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineTo(3.0f)
        verticalLineTo(7.0f)
        curveTo(3.0f, 6.45f, 2.55f, 6.0f, 2.0f, 6.0f)
        close()
      }
      materialPath {
        moveTo(21.0f, 4.0f)
        horizontalLineToRelative(-7.0f)
        lineToRelative(-1.41f, -1.41f)
        curveTo(12.21f, 2.21f, 11.7f, 2.0f, 11.17f, 2.0f)
        horizontalLineTo(7.0f)
        curveTo(5.9f, 2.0f, 5.01f, 2.9f, 5.01f, 4.0f)
        lineTo(5.0f, 15.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(14.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineTo(6.0f)
        curveTo(23.0f, 4.9f, 22.1f, 4.0f, 21.0f, 4.0f)
        close()
      }
    }
    _folderCopy = built
    return built
  }

private var _folderOpen: ImageVector? = null

val Icons.Rounded.FolderOpen: ImageVector
  get() {
    _folderOpen?.let { return it }
    val built = materialIcon(name = "Rounded.FolderOpen") {
      materialPath {
        moveTo(20.0f, 6.0f)
        horizontalLineToRelative(-8.0f)
        lineToRelative(-1.41f, -1.41f)
        curveTo(10.21f, 4.21f, 9.7f, 4.0f, 9.17f, 4.0f)
        lineTo(4.0f, 4.0f)
        curveToRelative(-1.1f, 0.0f, -1.99f, 0.9f, -1.99f, 2.0f)
        lineTo(2.0f, 18.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(16.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(22.0f, 8.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(19.0f, 18.0f)
        lineTo(5.0f, 18.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        lineTo(4.0f, 9.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(14.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        verticalLineToRelative(8.0f)
        curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
        close()
      }
    }
    _folderOpen = built
    return built
  }

private var _fontDownload: ImageVector? = null

val Icons.Rounded.FontDownload: ImageVector
  get() {
    _fontDownload?.let { return it }
    val built = materialIcon(name = "Rounded.FontDownload") {
      materialPath {
        moveTo(9.93f, 13.5f)
        horizontalLineToRelative(4.14f)
        lineTo(12.0f, 7.98f)
        lineTo(9.93f, 13.5f)
        close()
        moveTo(20.0f, 2.0f)
        lineTo(4.0f, 2.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(16.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(16.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(22.0f, 4.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(15.71f, 17.88f)
        lineToRelative(-0.9f, -2.38f)
        lineTo(9.17f, 15.5f)
        lineToRelative(-0.89f, 2.37f)
        curveToRelative(-0.14f, 0.38f, -0.5f, 0.63f, -0.91f, 0.63f)
        curveToRelative(-0.68f, 0.0f, -1.15f, -0.69f, -0.9f, -1.32f)
        lineToRelative(4.25f, -10.81f)
        curveToRelative(0.22f, -0.53f, 0.72f, -0.87f, 1.28f, -0.87f)
        reflectiveCurveToRelative(1.06f, 0.34f, 1.27f, 0.87f)
        lineToRelative(4.25f, 10.81f)
        curveToRelative(0.25f, 0.63f, -0.22f, 1.32f, -0.9f, 1.32f)
        curveToRelative(-0.4f, 0.0f, -0.76f, -0.25f, -0.91f, -0.62f)
        close()
      }
    }
    _fontDownload = built
    return built
  }

private var _formatAlignCenter: ImageVector? = null

val Icons.Rounded.FormatAlignCenter: ImageVector
  get() {
    _formatAlignCenter?.let { return it }
    val built = materialIcon(name = "Rounded.FormatAlignCenter") {
      materialPath {
        moveTo(7.0f, 16.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(8.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(8.0f, 15.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        close()
        moveTo(4.0f, 21.0f)
        horizontalLineToRelative(16.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(4.0f, 19.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
        close()
        moveTo(4.0f, 13.0f)
        horizontalLineToRelative(16.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(4.0f, 11.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
        close()
        moveTo(7.0f, 8.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(8.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(8.0f, 7.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        close()
        moveTo(3.0f, 4.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(16.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(4.0f, 3.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        close()
      }
    }
    _formatAlignCenter = built
    return built
  }

private var _formatAlignJustify: ImageVector? = null

val Icons.Rounded.FormatAlignJustify: ImageVector
  get() {
    _formatAlignJustify?.let { return it }
    val built = materialIcon(name = "Rounded.FormatAlignJustify") {
      materialPath {
        moveTo(4.0f, 21.0f)
        horizontalLineToRelative(16.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(4.0f, 19.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
        close()
        moveTo(4.0f, 17.0f)
        horizontalLineToRelative(16.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(4.0f, 15.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
        close()
        moveTo(4.0f, 13.0f)
        horizontalLineToRelative(16.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(4.0f, 11.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
        close()
        moveTo(4.0f, 9.0f)
        horizontalLineToRelative(16.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(4.0f, 7.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
        close()
        moveTo(3.0f, 4.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(16.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(4.0f, 3.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        close()
      }
    }
    _formatAlignJustify = built
    return built
  }

private var _formatBold: ImageVector? = null

val Icons.Rounded.FormatBold: ImageVector
  get() {
    _formatBold?.let { return it }
    val built = materialIcon(name = "Rounded.FormatBold") {
      materialPath {
        moveTo(15.6f, 10.79f)
        curveToRelative(0.97f, -0.67f, 1.65f, -1.77f, 1.65f, -2.79f)
        curveToRelative(0.0f, -2.26f, -1.75f, -4.0f, -4.0f, -4.0f)
        lineTo(8.0f, 4.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(12.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(5.78f)
        curveToRelative(2.07f, 0.0f, 3.96f, -1.69f, 3.97f, -3.77f)
        curveToRelative(0.01f, -1.53f, -0.85f, -2.84f, -2.15f, -3.44f)
        close()
        moveTo(10.0f, 6.5f)
        horizontalLineToRelative(3.0f)
        curveToRelative(0.83f, 0.0f, 1.5f, 0.67f, 1.5f, 1.5f)
        reflectiveCurveToRelative(-0.67f, 1.5f, -1.5f, 1.5f)
        horizontalLineToRelative(-3.0f)
        verticalLineToRelative(-3.0f)
        close()
        moveTo(13.5f, 15.5f)
        lineTo(10.0f, 15.5f)
        verticalLineToRelative(-3.0f)
        horizontalLineToRelative(3.5f)
        curveToRelative(0.83f, 0.0f, 1.5f, 0.67f, 1.5f, 1.5f)
        reflectiveCurveToRelative(-0.67f, 1.5f, -1.5f, 1.5f)
        close()
      }
    }
    _formatBold = built
    return built
  }

private var _formatItalic: ImageVector? = null

val Icons.Rounded.FormatItalic: ImageVector
  get() {
    _formatItalic?.let { return it }
    val built = materialIcon(name = "Rounded.FormatItalic") {
      materialPath {
        moveTo(10.0f, 5.5f)
        curveToRelative(0.0f, 0.83f, 0.67f, 1.5f, 1.5f, 1.5f)
        horizontalLineToRelative(0.71f)
        lineToRelative(-3.42f, 8.0f)
        horizontalLineTo(7.5f)
        curveToRelative(-0.83f, 0.0f, -1.5f, 0.67f, -1.5f, 1.5f)
        reflectiveCurveTo(6.67f, 18.0f, 7.5f, 18.0f)
        horizontalLineToRelative(5.0f)
        curveToRelative(0.83f, 0.0f, 1.5f, -0.67f, 1.5f, -1.5f)
        reflectiveCurveToRelative(-0.67f, -1.5f, -1.5f, -1.5f)
        horizontalLineToRelative(-0.71f)
        lineToRelative(3.42f, -8.0f)
        horizontalLineToRelative(1.29f)
        curveToRelative(0.83f, 0.0f, 1.5f, -0.67f, 1.5f, -1.5f)
        reflectiveCurveTo(17.33f, 4.0f, 16.5f, 4.0f)
        horizontalLineToRelative(-5.0f)
        curveToRelative(-0.83f, 0.0f, -1.5f, 0.67f, -1.5f, 1.5f)
        close()
      }
    }
    _formatItalic = built
    return built
  }

private var _formatUnderlined: ImageVector? = null

val Icons.Rounded.FormatUnderlined: ImageVector
  get() {
    _formatUnderlined?.let { return it }
    val built = materialIcon(name = "Rounded.FormatUnderlined") {
      materialPath {
        moveTo(12.79f, 16.95f)
        curveToRelative(3.03f, -0.39f, 5.21f, -3.11f, 5.21f, -6.16f)
        verticalLineTo(4.25f)
        curveTo(18.0f, 3.56f, 17.44f, 3.0f, 16.75f, 3.0f)
        reflectiveCurveToRelative(-1.25f, 0.56f, -1.25f, 1.25f)
        verticalLineToRelative(6.65f)
        curveToRelative(0.0f, 1.67f, -1.13f, 3.19f, -2.77f, 3.52f)
        curveToRelative(-2.25f, 0.47f, -4.23f, -1.25f, -4.23f, -3.42f)
        verticalLineTo(4.25f)
        curveTo(8.5f, 3.56f, 7.94f, 3.0f, 7.25f, 3.0f)
        reflectiveCurveTo(6.0f, 3.56f, 6.0f, 4.25f)
        verticalLineTo(11.0f)
        curveToRelative(0.0f, 3.57f, 3.13f, 6.42f, 6.79f, 5.95f)
        close()
        moveTo(5.0f, 20.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(12.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineTo(6.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        close()
      }
    }
    _formatUnderlined = built
    return built
  }

private var _fullscreen: ImageVector? = null

val Icons.Rounded.Fullscreen: ImageVector
  get() {
    _fullscreen?.let { return it }
    val built = materialIcon(name = "Rounded.Fullscreen") {
      materialPath {
        moveTo(6.0f, 14.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(3.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(3.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(7.0f, 17.0f)
        verticalLineToRelative(-2.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        close()
        moveTo(6.0f, 10.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        lineTo(7.0f, 7.0f)
        horizontalLineToRelative(2.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(6.0f, 5.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(3.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        close()
        moveTo(17.0f, 17.0f)
        horizontalLineToRelative(-2.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(3.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineToRelative(-3.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(2.0f)
        close()
        moveTo(14.0f, 6.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(2.0f)
        verticalLineToRelative(2.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
        lineTo(19.0f, 6.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineToRelative(-3.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        close()
      }
    }
    _fullscreen = built
    return built
  }

private var _fullscreenExit: ImageVector? = null

val Icons.Rounded.FullscreenExit: ImageVector
  get() {
    _fullscreenExit?.let { return it }
    val built = materialIcon(name = "Rounded.FullscreenExit") {
      materialPath {
        moveTo(6.0f, 16.0f)
        horizontalLineToRelative(2.0f)
        verticalLineToRelative(2.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineToRelative(-3.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(6.0f, 14.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
        close()
        moveTo(8.0f, 8.0f)
        lineTo(6.0f, 8.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(3.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        lineTo(10.0f, 6.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(2.0f)
        close()
        moveTo(15.0f, 19.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineToRelative(2.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineToRelative(-3.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(3.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        close()
        moveTo(16.0f, 8.0f)
        lineTo(16.0f, 6.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(3.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(3.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineToRelative(-2.0f)
        close()
      }
    }
    _fullscreenExit = built
    return built
  }

private var _gesture: ImageVector? = null

val Icons.Rounded.Gesture: ImageVector
  get() {
    _gesture?.let { return it }
    val built = materialIcon(name = "Rounded.Gesture") {
      materialPath {
        moveTo(3.72f, 6.04f)
        curveToRelative(0.47f, 0.46f, 1.21f, 0.48f, 1.71f, 0.06f)
        curveToRelative(0.37f, -0.32f, 0.69f, -0.51f, 0.87f, -0.43f)
        curveToRelative(0.5f, 0.2f, 0.0f, 1.03f, -0.3f, 1.52f)
        curveToRelative(-0.25f, 0.42f, -2.86f, 3.89f, -2.86f, 6.31f)
        curveToRelative(0.0f, 1.28f, 0.48f, 2.34f, 1.34f, 2.98f)
        curveToRelative(0.75f, 0.56f, 1.74f, 0.73f, 2.64f, 0.46f)
        curveToRelative(1.07f, -0.31f, 1.95f, -1.4f, 3.06f, -2.77f)
        curveToRelative(1.21f, -1.49f, 2.83f, -3.44f, 4.08f, -3.44f)
        curveToRelative(1.63f, 0.0f, 1.65f, 1.01f, 1.76f, 1.79f)
        curveToRelative(-3.78f, 0.64f, -5.38f, 3.67f, -5.38f, 5.37f)
        curveToRelative(0.0f, 1.7f, 1.44f, 3.09f, 3.21f, 3.09f)
        curveToRelative(1.63f, 0.0f, 4.29f, -1.33f, 4.69f, -6.1f)
        horizontalLineToRelative(1.21f)
        curveToRelative(0.69f, 0.0f, 1.25f, -0.56f, 1.25f, -1.25f)
        reflectiveCurveToRelative(-0.56f, -1.25f, -1.25f, -1.25f)
        horizontalLineToRelative(-1.22f)
        curveToRelative(-0.15f, -1.65f, -1.09f, -4.2f, -4.03f, -4.2f)
        curveToRelative(-2.25f, 0.0f, -4.18f, 1.91f, -4.94f, 2.84f)
        curveToRelative(-0.58f, 0.73f, -2.06f, 2.48f, -2.29f, 2.72f)
        curveToRelative(-0.25f, 0.3f, -0.68f, 0.84f, -1.11f, 0.84f)
        curveToRelative(-0.45f, 0.0f, -0.72f, -0.83f, -0.36f, -1.92f)
        curveToRelative(0.35f, -1.09f, 1.4f, -2.86f, 1.85f, -3.52f)
        curveToRelative(0.78f, -1.14f, 1.3f, -1.92f, 1.3f, -3.28f)
        curveTo(8.95f, 3.69f, 7.31f, 3.0f, 6.44f, 3.0f)
        curveToRelative(-1.09f, 0.0f, -2.04f, 0.63f, -2.7f, 1.22f)
        curveToRelative(-0.53f, 0.48f, -0.53f, 1.32f, -0.02f, 1.82f)
        close()
        moveTo(13.88f, 18.55f)
        curveToRelative(-0.31f, 0.0f, -0.74f, -0.26f, -0.74f, -0.72f)
        curveToRelative(0.0f, -0.6f, 0.73f, -2.2f, 2.87f, -2.76f)
        curveToRelative(-0.3f, 2.69f, -1.43f, 3.48f, -2.13f, 3.48f)
        close()
      }
    }
    _gesture = built
    return built
  }

private var _gridView: ImageVector? = null

val Icons.Rounded.GridView: ImageVector
  get() {
    _gridView?.let { return it }
    val built = materialIcon(name = "Rounded.GridView") {
      materialPath {
        moveTo(5.0f, 11.0f)
        horizontalLineToRelative(4.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineTo(5.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        horizontalLineTo(5.0f)
        curveTo(3.9f, 3.0f, 3.0f, 3.9f, 3.0f, 5.0f)
        verticalLineToRelative(4.0f)
        curveTo(3.0f, 10.1f, 3.9f, 11.0f, 5.0f, 11.0f)
        close()
      }
      materialPath {
        moveTo(5.0f, 21.0f)
        horizontalLineToRelative(4.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineToRelative(-4.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        horizontalLineTo(5.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(4.0f)
        curveTo(3.0f, 20.1f, 3.9f, 21.0f, 5.0f, 21.0f)
        close()
      }
      materialPath {
        moveTo(13.0f, 5.0f)
        verticalLineToRelative(4.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(4.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineTo(5.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        horizontalLineToRelative(-4.0f)
        curveTo(13.9f, 3.0f, 13.0f, 3.9f, 13.0f, 5.0f)
        close()
      }
      materialPath {
        moveTo(15.0f, 21.0f)
        horizontalLineToRelative(4.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineToRelative(-4.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        horizontalLineToRelative(-4.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(4.0f)
        curveTo(13.0f, 20.1f, 13.9f, 21.0f, 15.0f, 21.0f)
        close()
      }
    }
    _gridView = built
    return built
  }

private var _highlight: ImageVector? = null

val Icons.Rounded.Highlight: ImageVector
  get() {
    _highlight?.let { return it }
    val built = materialIcon(name = "Rounded.Highlight") {
      materialPath {
        moveTo(6.29f, 14.29f)
        lineTo(9.0f, 17.0f)
        verticalLineToRelative(4.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(4.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineToRelative(-4.0f)
        lineToRelative(2.71f, -2.71f)
        curveToRelative(0.19f, -0.19f, 0.29f, -0.44f, 0.29f, -0.71f)
        lineTo(18.0f, 10.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(7.0f, 9.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(3.59f)
        curveToRelative(0.0f, 0.26f, 0.11f, 0.52f, 0.29f, 0.7f)
        close()
        moveTo(12.0f, 2.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        verticalLineToRelative(1.0f)
        curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
        reflectiveCurveToRelative(-1.0f, -0.45f, -1.0f, -1.0f)
        lineTo(11.0f, 3.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        close()
        moveTo(4.21f, 5.17f)
        curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.42f, 0.0f)
        lineToRelative(0.71f, 0.71f)
        curveToRelative(0.39f, 0.39f, 0.39f, 1.02f, 0.0f, 1.41f)
        curveToRelative(-0.39f, 0.39f, -1.02f, 0.39f, -1.41f, 0.0f)
        lineToRelative(-0.72f, -0.71f)
        curveToRelative(-0.39f, -0.39f, -0.39f, -1.02f, 0.0f, -1.41f)
        close()
        moveTo(17.67f, 5.88f)
        lineToRelative(0.71f, -0.71f)
        curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0.0f)
        curveToRelative(0.39f, 0.39f, 0.39f, 1.02f, 0.0f, 1.41f)
        lineToRelative(-0.71f, 0.71f)
        curveToRelative(-0.39f, 0.39f, -1.02f, 0.39f, -1.41f, 0.0f)
        curveToRelative(-0.39f, -0.39f, -0.39f, -1.02f, 0.0f, -1.41f)
        close()
      }
    }
    _highlight = built
    return built
  }

private var _history: ImageVector? = null

val Icons.Rounded.History: ImageVector
  get() {
    _history?.let { return it }
    val built = materialIcon(name = "Rounded.History") {
      materialPath {
        moveTo(13.26f, 3.0f)
        curveTo(8.17f, 2.86f, 4.0f, 6.95f, 4.0f, 12.0f)
        lineTo(2.21f, 12.0f)
        curveToRelative(-0.45f, 0.0f, -0.67f, 0.54f, -0.35f, 0.85f)
        lineToRelative(2.79f, 2.8f)
        curveToRelative(0.2f, 0.2f, 0.51f, 0.2f, 0.71f, 0.0f)
        lineToRelative(2.79f, -2.8f)
        curveToRelative(0.31f, -0.31f, 0.09f, -0.85f, -0.36f, -0.85f)
        lineTo(6.0f, 12.0f)
        curveToRelative(0.0f, -3.9f, 3.18f, -7.05f, 7.1f, -7.0f)
        curveToRelative(3.72f, 0.05f, 6.85f, 3.18f, 6.9f, 6.9f)
        curveToRelative(0.05f, 3.91f, -3.1f, 7.1f, -7.0f, 7.1f)
        curveToRelative(-1.61f, 0.0f, -3.1f, -0.55f, -4.28f, -1.48f)
        curveToRelative(-0.4f, -0.31f, -0.96f, -0.28f, -1.32f, 0.08f)
        curveToRelative(-0.42f, 0.42f, -0.39f, 1.13f, 0.08f, 1.49f)
        curveTo(9.0f, 20.29f, 10.91f, 21.0f, 13.0f, 21.0f)
        curveToRelative(5.05f, 0.0f, 9.14f, -4.17f, 9.0f, -9.26f)
        curveToRelative(-0.13f, -4.69f, -4.05f, -8.61f, -8.74f, -8.74f)
        close()
        moveTo(12.75f, 8.0f)
        curveToRelative(-0.41f, 0.0f, -0.75f, 0.34f, -0.75f, 0.75f)
        verticalLineToRelative(3.68f)
        curveToRelative(0.0f, 0.35f, 0.19f, 0.68f, 0.49f, 0.86f)
        lineToRelative(3.12f, 1.85f)
        curveToRelative(0.36f, 0.21f, 0.82f, 0.09f, 1.03f, -0.26f)
        curveToRelative(0.21f, -0.36f, 0.09f, -0.82f, -0.26f, -1.03f)
        lineToRelative(-2.88f, -1.71f)
        verticalLineToRelative(-3.4f)
        curveToRelative(0.0f, -0.4f, -0.34f, -0.74f, -0.75f, -0.74f)
        close()
      }
    }
    _history = built
    return built
  }

private var _image: ImageVector? = null

val Icons.Rounded.Image: ImageVector
  get() {
    _image?.let { return it }
    val built = materialIcon(name = "Rounded.Image") {
      materialPath {
        moveTo(21.0f, 19.0f)
        verticalLineTo(5.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        horizontalLineTo(5.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(14.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(14.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        close()
        moveTo(8.9f, 13.98f)
        lineToRelative(2.1f, 2.53f)
        lineToRelative(3.1f, -3.99f)
        curveToRelative(0.2f, -0.26f, 0.6f, -0.26f, 0.8f, 0.01f)
        lineToRelative(3.51f, 4.68f)
        curveToRelative(0.25f, 0.33f, 0.01f, 0.8f, -0.4f, 0.8f)
        horizontalLineTo(6.02f)
        curveToRelative(-0.42f, 0.0f, -0.65f, -0.48f, -0.39f, -0.81f)
        lineTo(8.12f, 14.0f)
        curveToRelative(0.19f, -0.26f, 0.57f, -0.27f, 0.78f, -0.02f)
        close()
      }
    }
    _image = built
    return built
  }

private var _imageSearch: ImageVector? = null

val Icons.Rounded.ImageSearch: ImageVector
  get() {
    _imageSearch?.let { return it }
    val built = materialIcon(name = "Rounded.ImageSearch") {
      materialPath {
        moveTo(18.0f, 15.0f)
        verticalLineToRelative(4.0f)
        curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
        lineTo(5.0f, 20.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        lineTo(4.0f, 7.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(3.02f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(4.0f, 4.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(14.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(14.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineToRelative(-5.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
        close()
        moveTo(15.5f, 18.0f)
        lineTo(6.52f, 18.0f)
        curveToRelative(-0.42f, 0.0f, -0.65f, -0.48f, -0.39f, -0.81f)
        lineToRelative(1.74f, -2.23f)
        curveToRelative(0.2f, -0.25f, 0.58f, -0.26f, 0.78f, -0.01f)
        lineToRelative(1.56f, 1.88f)
        lineToRelative(2.35f, -3.02f)
        curveToRelative(0.2f, -0.26f, 0.6f, -0.26f, 0.79f, 0.01f)
        lineToRelative(2.55f, 3.39f)
        curveToRelative(0.25f, 0.32f, 0.01f, 0.79f, -0.4f, 0.79f)
        close()
        moveTo(19.3f, 8.89f)
        curveToRelative(0.48f, -0.77f, 0.75f, -1.67f, 0.69f, -2.66f)
        curveToRelative(-0.13f, -2.15f, -1.84f, -3.97f, -3.97f, -4.2f)
        curveTo(13.3f, 1.73f, 11.0f, 3.84f, 11.0f, 6.5f)
        curveToRelative(0.0f, 2.49f, 2.01f, 4.5f, 4.49f, 4.5f)
        curveToRelative(0.88f, 0.0f, 1.7f, -0.26f, 2.39f, -0.7f)
        lineToRelative(2.41f, 2.41f)
        curveToRelative(0.39f, 0.39f, 1.03f, 0.39f, 1.42f, 0.0f)
        curveToRelative(0.39f, -0.39f, 0.39f, -1.03f, 0.0f, -1.42f)
        lineToRelative(-2.41f, -2.4f)
        close()
        moveTo(15.5f, 9.0f)
        curveTo(14.12f, 9.0f, 13.0f, 7.88f, 13.0f, 6.5f)
        reflectiveCurveTo(14.12f, 4.0f, 15.5f, 4.0f)
        reflectiveCurveTo(18.0f, 5.12f, 18.0f, 6.5f)
        reflectiveCurveTo(16.88f, 9.0f, 15.5f, 9.0f)
        close()
      }
    }
    _imageSearch = built
    return built
  }

private var _language: ImageVector? = null

val Icons.Rounded.Language: ImageVector
  get() {
    _language?.let { return it }
    val built = materialIcon(name = "Rounded.Language") {
      materialPath {
        moveTo(11.99f, 2.0f)
        curveTo(6.47f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
        reflectiveCurveToRelative(4.47f, 10.0f, 9.99f, 10.0f)
        curveTo(17.52f, 22.0f, 22.0f, 17.52f, 22.0f, 12.0f)
        reflectiveCurveTo(17.52f, 2.0f, 11.99f, 2.0f)
        close()
        moveTo(18.92f, 8.0f)
        horizontalLineToRelative(-2.95f)
        curveToRelative(-0.32f, -1.25f, -0.78f, -2.45f, -1.38f, -3.56f)
        curveToRelative(1.84f, 0.63f, 3.37f, 1.91f, 4.33f, 3.56f)
        close()
        moveTo(12.0f, 4.04f)
        curveToRelative(0.83f, 1.2f, 1.48f, 2.53f, 1.91f, 3.96f)
        horizontalLineToRelative(-3.82f)
        curveToRelative(0.43f, -1.43f, 1.08f, -2.76f, 1.91f, -3.96f)
        close()
        moveTo(4.26f, 14.0f)
        curveTo(4.1f, 13.36f, 4.0f, 12.69f, 4.0f, 12.0f)
        reflectiveCurveToRelative(0.1f, -1.36f, 0.26f, -2.0f)
        horizontalLineToRelative(3.38f)
        curveToRelative(-0.08f, 0.66f, -0.14f, 1.32f, -0.14f, 2.0f)
        reflectiveCurveToRelative(0.06f, 1.34f, 0.14f, 2.0f)
        lineTo(4.26f, 14.0f)
        close()
        moveTo(5.08f, 16.0f)
        horizontalLineToRelative(2.95f)
        curveToRelative(0.32f, 1.25f, 0.78f, 2.45f, 1.38f, 3.56f)
        curveToRelative(-1.84f, -0.63f, -3.37f, -1.9f, -4.33f, -3.56f)
        close()
        moveTo(8.03f, 8.0f)
        lineTo(5.08f, 8.0f)
        curveToRelative(0.96f, -1.66f, 2.49f, -2.93f, 4.33f, -3.56f)
        curveTo(8.81f, 5.55f, 8.35f, 6.75f, 8.03f, 8.0f)
        close()
        moveTo(12.0f, 19.96f)
        curveToRelative(-0.83f, -1.2f, -1.48f, -2.53f, -1.91f, -3.96f)
        horizontalLineToRelative(3.82f)
        curveToRelative(-0.43f, 1.43f, -1.08f, 2.76f, -1.91f, 3.96f)
        close()
        moveTo(14.34f, 14.0f)
        lineTo(9.66f, 14.0f)
        curveToRelative(-0.09f, -0.66f, -0.16f, -1.32f, -0.16f, -2.0f)
        reflectiveCurveToRelative(0.07f, -1.35f, 0.16f, -2.0f)
        horizontalLineToRelative(4.68f)
        curveToRelative(0.09f, 0.65f, 0.16f, 1.32f, 0.16f, 2.0f)
        reflectiveCurveToRelative(-0.07f, 1.34f, -0.16f, 2.0f)
        close()
        moveTo(14.59f, 19.56f)
        curveToRelative(0.6f, -1.11f, 1.06f, -2.31f, 1.38f, -3.56f)
        horizontalLineToRelative(2.95f)
        curveToRelative(-0.96f, 1.65f, -2.49f, 2.93f, -4.33f, 3.56f)
        close()
        moveTo(16.36f, 14.0f)
        curveToRelative(0.08f, -0.66f, 0.14f, -1.32f, 0.14f, -2.0f)
        reflectiveCurveToRelative(-0.06f, -1.34f, -0.14f, -2.0f)
        horizontalLineToRelative(3.38f)
        curveToRelative(0.16f, 0.64f, 0.26f, 1.31f, 0.26f, 2.0f)
        reflectiveCurveToRelative(-0.1f, 1.36f, -0.26f, 2.0f)
        horizontalLineToRelative(-3.38f)
        close()
      }
    }
    _language = built
    return built
  }

private var _layers: ImageVector? = null

val Icons.Rounded.Layers: ImageVector
  get() {
    _layers?.let { return it }
    val built = materialIcon(name = "Rounded.Layers") {
      materialPath {
        moveTo(12.6f, 18.06f)
        curveToRelative(-0.36f, 0.28f, -0.87f, 0.28f, -1.23f, 0.0f)
        lineToRelative(-6.15f, -4.78f)
        curveToRelative(-0.36f, -0.28f, -0.86f, -0.28f, -1.22f, 0.0f)
        curveToRelative(-0.51f, 0.4f, -0.51f, 1.17f, 0.0f, 1.57f)
        lineToRelative(6.76f, 5.26f)
        curveToRelative(0.72f, 0.56f, 1.73f, 0.56f, 2.46f, 0.0f)
        lineToRelative(6.76f, -5.26f)
        curveToRelative(0.51f, -0.4f, 0.51f, -1.17f, 0.0f, -1.57f)
        lineToRelative(-0.01f, -0.01f)
        curveToRelative(-0.36f, -0.28f, -0.86f, -0.28f, -1.22f, 0.0f)
        lineToRelative(-6.15f, 4.79f)
        close()
        moveTo(13.23f, 15.04f)
        lineToRelative(6.76f, -5.26f)
        curveToRelative(0.51f, -0.4f, 0.51f, -1.18f, 0.0f, -1.58f)
        lineToRelative(-6.76f, -5.26f)
        curveToRelative(-0.72f, -0.56f, -1.73f, -0.56f, -2.46f, 0.0f)
        lineTo(4.01f, 8.21f)
        curveToRelative(-0.51f, 0.4f, -0.51f, 1.18f, 0.0f, 1.58f)
        lineToRelative(6.76f, 5.26f)
        curveToRelative(0.72f, 0.56f, 1.74f, 0.56f, 2.46f, -0.01f)
        close()
      }
    }
    _layers = built
    return built
  }

private var _lightbulb: ImageVector? = null

val Icons.Rounded.Lightbulb: ImageVector
  get() {
    _lightbulb?.let { return it }
    val built = materialIcon(name = "Rounded.Lightbulb") {
      materialPath {
        moveTo(12.0f, 22.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        horizontalLineToRelative(-4.0f)
        curveTo(10.0f, 21.1f, 10.9f, 22.0f, 12.0f, 22.0f)
        close()
      }
      materialPath {
        moveTo(9.0f, 19.0f)
        horizontalLineToRelative(6.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineToRelative(0.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineTo(9.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(0.0f)
        curveTo(8.0f, 18.55f, 8.45f, 19.0f, 9.0f, 19.0f)
        close()
      }
      materialPath {
        moveTo(12.0f, 2.0f)
        curveTo(7.86f, 2.0f, 4.5f, 5.36f, 4.5f, 9.5f)
        curveToRelative(0.0f, 3.82f, 2.66f, 5.86f, 3.77f, 6.5f)
        horizontalLineToRelative(7.46f)
        curveToRelative(1.11f, -0.64f, 3.77f, -2.68f, 3.77f, -6.5f)
        curveTo(19.5f, 5.36f, 16.14f, 2.0f, 12.0f, 2.0f)
        close()
      }
    }
    _lightbulb = built
    return built
  }

private var _lockOpen: ImageVector? = null

val Icons.Rounded.LockOpen: ImageVector
  get() {
    _lockOpen?.let { return it }
    val built = materialIcon(name = "Rounded.LockOpen") {
      materialPath {
        moveTo(12.0f, 13.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
        reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
        reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(18.0f, 8.0f)
        horizontalLineToRelative(-1.0f)
        lineTo(17.0f, 6.0f)
        curveToRelative(0.0f, -2.76f, -2.24f, -5.0f, -5.0f, -5.0f)
        curveToRelative(-2.28f, 0.0f, -4.27f, 1.54f, -4.84f, 3.75f)
        curveToRelative(-0.14f, 0.54f, 0.18f, 1.08f, 0.72f, 1.22f)
        curveToRelative(0.53f, 0.14f, 1.08f, -0.18f, 1.22f, -0.72f)
        curveTo(9.44f, 3.93f, 10.63f, 3.0f, 12.0f, 3.0f)
        curveToRelative(1.65f, 0.0f, 3.0f, 1.35f, 3.0f, 3.0f)
        verticalLineToRelative(2.0f)
        lineTo(6.0f, 8.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(10.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(12.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(20.0f, 10.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(18.0f, 19.0f)
        curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
        lineTo(7.0f, 20.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        verticalLineToRelative(-8.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(10.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        verticalLineToRelative(8.0f)
        close()
      }
    }
    _lockOpen = built
    return built
  }

private var _moreHoriz: ImageVector? = null

val Icons.Rounded.MoreHoriz: ImageVector
  get() {
    _moreHoriz?.let { return it }
    val built = materialIcon(name = "Rounded.MoreHoriz") {
      materialPath {
        moveTo(6.0f, 10.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
        reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
        reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(18.0f, 10.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
        reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
        reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(12.0f, 10.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
        reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
        reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
        close()
      }
    }
    _moreHoriz = built
    return built
  }

private var _noteAdd: ImageVector? = null

val Icons.Rounded.NoteAdd: ImageVector
  get() {
    _noteAdd?.let { return it }
    val built = materialIcon(name = "Rounded.NoteAdd") {
      materialPath {
        moveTo(14.59f, 2.59f)
        curveToRelative(-0.38f, -0.38f, -0.89f, -0.59f, -1.42f, -0.59f)
        lineTo(6.0f, 2.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(16.0f)
        curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 1.99f, 2.0f)
        lineTo(18.0f, 22.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(20.0f, 8.83f)
        curveToRelative(0.0f, -0.53f, -0.21f, -1.04f, -0.59f, -1.41f)
        lineToRelative(-4.82f, -4.83f)
        close()
        moveTo(15.0f, 16.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineToRelative(2.0f)
        curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
        reflectiveCurveToRelative(-1.0f, -0.45f, -1.0f, -1.0f)
        verticalLineToRelative(-2.0f)
        lineTo(9.0f, 16.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(2.0f)
        verticalLineToRelative(-2.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        reflectiveCurveToRelative(1.0f, 0.45f, 1.0f, 1.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(2.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
        close()
        moveTo(13.0f, 8.0f)
        lineTo(13.0f, 3.5f)
        lineTo(18.5f, 9.0f)
        lineTo(14.0f, 9.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        close()
      }
    }
    _noteAdd = built
    return built
  }

private var _notificationsActive: ImageVector? = null

val Icons.Rounded.NotificationsActive: ImageVector
  get() {
    _notificationsActive?.let { return it }
    val built = materialIcon(name = "Rounded.NotificationsActive") {
      materialPath {
        moveTo(18.0f, 16.0f)
        verticalLineToRelative(-5.0f)
        curveToRelative(0.0f, -3.07f, -1.64f, -5.64f, -4.5f, -6.32f)
        lineTo(13.5f, 4.0f)
        curveToRelative(0.0f, -0.83f, -0.68f, -1.5f, -1.51f, -1.5f)
        reflectiveCurveTo(10.5f, 3.17f, 10.5f, 4.0f)
        verticalLineToRelative(0.68f)
        curveTo(7.63f, 5.36f, 6.0f, 7.92f, 6.0f, 11.0f)
        verticalLineToRelative(5.0f)
        lineToRelative(-1.3f, 1.29f)
        curveToRelative(-0.63f, 0.63f, -0.19f, 1.71f, 0.7f, 1.71f)
        horizontalLineToRelative(13.17f)
        curveToRelative(0.89f, 0.0f, 1.34f, -1.08f, 0.71f, -1.71f)
        lineTo(18.0f, 16.0f)
        close()
        moveTo(11.99f, 22.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        horizontalLineToRelative(-4.0f)
        curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 2.0f, 2.0f)
        close()
        moveTo(6.77f, 4.73f)
        curveToRelative(0.42f, -0.38f, 0.43f, -1.03f, 0.03f, -1.43f)
        curveToRelative(-0.38f, -0.38f, -1.0f, -0.39f, -1.39f, -0.02f)
        curveTo(3.7f, 4.84f, 2.52f, 6.96f, 2.14f, 9.34f)
        curveToRelative(-0.09f, 0.61f, 0.38f, 1.16f, 1.0f, 1.16f)
        curveToRelative(0.48f, 0.0f, 0.9f, -0.35f, 0.98f, -0.83f)
        curveToRelative(0.3f, -1.94f, 1.26f, -3.67f, 2.65f, -4.94f)
        close()
        moveTo(18.6f, 3.28f)
        curveToRelative(-0.4f, -0.37f, -1.02f, -0.36f, -1.4f, 0.02f)
        curveToRelative(-0.4f, 0.4f, -0.38f, 1.04f, 0.03f, 1.42f)
        curveToRelative(1.38f, 1.27f, 2.35f, 3.0f, 2.65f, 4.94f)
        curveToRelative(0.07f, 0.48f, 0.49f, 0.83f, 0.98f, 0.83f)
        curveToRelative(0.61f, 0.0f, 1.09f, -0.55f, 0.99f, -1.16f)
        curveToRelative(-0.38f, -2.37f, -1.55f, -4.48f, -3.25f, -6.05f)
        close()
      }
    }
    _notificationsActive = built
    return built
  }

private var _notificationsNone: ImageVector? = null

val Icons.Rounded.NotificationsNone: ImageVector
  get() {
    _notificationsNone?.let { return it }
    val built = materialIcon(name = "Rounded.NotificationsNone") {
      materialPath {
        moveTo(19.29f, 17.29f)
        lineTo(18.0f, 16.0f)
        verticalLineToRelative(-5.0f)
        curveToRelative(0.0f, -3.07f, -1.64f, -5.64f, -4.5f, -6.32f)
        lineTo(13.5f, 4.0f)
        curveToRelative(0.0f, -0.83f, -0.67f, -1.5f, -1.5f, -1.5f)
        reflectiveCurveToRelative(-1.5f, 0.67f, -1.5f, 1.5f)
        verticalLineToRelative(0.68f)
        curveTo(7.63f, 5.36f, 6.0f, 7.92f, 6.0f, 11.0f)
        verticalLineToRelative(5.0f)
        lineToRelative(-1.29f, 1.29f)
        curveToRelative(-0.63f, 0.63f, -0.19f, 1.71f, 0.7f, 1.71f)
        horizontalLineToRelative(13.17f)
        curveToRelative(0.9f, 0.0f, 1.34f, -1.08f, 0.71f, -1.71f)
        close()
        moveTo(16.0f, 17.0f)
        lineTo(8.0f, 17.0f)
        verticalLineToRelative(-6.0f)
        curveToRelative(0.0f, -2.48f, 1.51f, -4.5f, 4.0f, -4.5f)
        reflectiveCurveToRelative(4.0f, 2.02f, 4.0f, 4.5f)
        verticalLineToRelative(6.0f)
        close()
        moveTo(12.0f, 22.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        horizontalLineToRelative(-4.0f)
        curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 2.0f, 2.0f)
        close()
      }
    }
    _notificationsNone = built
    return built
  }

private var _notificationsOff: ImageVector? = null

val Icons.Rounded.NotificationsOff: ImageVector
  get() {
    _notificationsOff?.let { return it }
    val built = materialIcon(name = "Rounded.NotificationsOff") {
      materialPath {
        moveTo(12.0f, 22.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        horizontalLineToRelative(-4.0f)
        curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 2.0f, 2.0f)
        close()
        moveTo(18.0f, 11.0f)
        curveToRelative(0.0f, -3.07f, -1.64f, -5.64f, -4.5f, -6.32f)
        lineTo(13.5f, 4.0f)
        curveToRelative(0.0f, -0.83f, -0.67f, -1.5f, -1.5f, -1.5f)
        reflectiveCurveToRelative(-1.5f, 0.67f, -1.5f, 1.5f)
        verticalLineToRelative(0.68f)
        curveToRelative(-0.24f, 0.06f, -0.47f, 0.15f, -0.69f, 0.23f)
        lineTo(18.0f, 13.1f)
        lineTo(18.0f, 11.0f)
        close()
        moveTo(5.41f, 3.35f)
        lineTo(4.0f, 4.76f)
        lineToRelative(2.81f, 2.81f)
        curveTo(6.29f, 8.57f, 6.0f, 9.73f, 6.0f, 11.0f)
        verticalLineToRelative(5.0f)
        lineToRelative(-1.29f, 1.29f)
        curveToRelative(-0.63f, 0.63f, -0.19f, 1.71f, 0.7f, 1.71f)
        horizontalLineToRelative(12.83f)
        lineToRelative(1.74f, 1.74f)
        lineToRelative(1.41f, -1.41f)
        lineTo(5.41f, 3.35f)
        close()
      }
    }
    _notificationsOff = built
    return built
  }

private var _offlineBolt: ImageVector? = null

val Icons.Rounded.OfflineBolt: ImageVector
  get() {
    _offlineBolt?.let { return it }
    val built = materialIcon(name = "Rounded.OfflineBolt") {
      materialPath {
        moveTo(12.0f, 2.02f)
        curveToRelative(-5.51f, 0.0f, -9.98f, 4.47f, -9.98f, 9.98f)
        reflectiveCurveToRelative(4.47f, 9.98f, 9.98f, 9.98f)
        reflectiveCurveToRelative(9.98f, -4.47f, 9.98f, -9.98f)
        reflectiveCurveTo(17.51f, 2.02f, 12.0f, 2.02f)
        close()
        moveTo(11.48f, 17.88f)
        verticalLineToRelative(-4.14f)
        lineTo(8.82f, 13.74f)
        curveToRelative(-0.37f, 0.0f, -0.62f, -0.4f, -0.44f, -0.73f)
        lineToRelative(3.68f, -7.17f)
        curveToRelative(0.23f, -0.47f, 0.94f, -0.3f, 0.94f, 0.23f)
        verticalLineToRelative(4.19f)
        horizontalLineToRelative(2.54f)
        curveToRelative(0.37f, 0.0f, 0.61f, 0.39f, 0.45f, 0.72f)
        lineToRelative(-3.56f, 7.12f)
        curveToRelative(-0.24f, 0.48f, -0.95f, 0.31f, -0.95f, -0.22f)
        close()
      }
    }
    _offlineBolt = built
    return built
  }

private var _palette: ImageVector? = null

val Icons.Rounded.Palette: ImageVector
  get() {
    _palette?.let { return it }
    val built = materialIcon(name = "Rounded.Palette") {
      materialPath {
        moveTo(12.0f, 2.0f)
        curveTo(6.49f, 2.0f, 2.0f, 6.49f, 2.0f, 12.0f)
        reflectiveCurveToRelative(4.49f, 10.0f, 10.0f, 10.0f)
        curveToRelative(1.38f, 0.0f, 2.5f, -1.12f, 2.5f, -2.5f)
        curveToRelative(0.0f, -0.61f, -0.23f, -1.2f, -0.64f, -1.67f)
        curveToRelative(-0.08f, -0.1f, -0.13f, -0.21f, -0.13f, -0.33f)
        curveToRelative(0.0f, -0.28f, 0.22f, -0.5f, 0.5f, -0.5f)
        horizontalLineTo(16.0f)
        curveToRelative(3.31f, 0.0f, 6.0f, -2.69f, 6.0f, -6.0f)
        curveTo(22.0f, 6.04f, 17.51f, 2.0f, 12.0f, 2.0f)
        close()
        moveTo(17.5f, 13.0f)
        curveToRelative(-0.83f, 0.0f, -1.5f, -0.67f, -1.5f, -1.5f)
        curveToRelative(0.0f, -0.83f, 0.67f, -1.5f, 1.5f, -1.5f)
        reflectiveCurveToRelative(1.5f, 0.67f, 1.5f, 1.5f)
        curveTo(19.0f, 12.33f, 18.33f, 13.0f, 17.5f, 13.0f)
        close()
        moveTo(14.5f, 9.0f)
        curveTo(13.67f, 9.0f, 13.0f, 8.33f, 13.0f, 7.5f)
        curveTo(13.0f, 6.67f, 13.67f, 6.0f, 14.5f, 6.0f)
        reflectiveCurveTo(16.0f, 6.67f, 16.0f, 7.5f)
        curveTo(16.0f, 8.33f, 15.33f, 9.0f, 14.5f, 9.0f)
        close()
        moveTo(5.0f, 11.5f)
        curveTo(5.0f, 10.67f, 5.67f, 10.0f, 6.5f, 10.0f)
        reflectiveCurveTo(8.0f, 10.67f, 8.0f, 11.5f)
        curveTo(8.0f, 12.33f, 7.33f, 13.0f, 6.5f, 13.0f)
        reflectiveCurveTo(5.0f, 12.33f, 5.0f, 11.5f)
        close()
        moveTo(11.0f, 7.5f)
        curveTo(11.0f, 8.33f, 10.33f, 9.0f, 9.5f, 9.0f)
        reflectiveCurveTo(8.0f, 8.33f, 8.0f, 7.5f)
        curveTo(8.0f, 6.67f, 8.67f, 6.0f, 9.5f, 6.0f)
        reflectiveCurveTo(11.0f, 6.67f, 11.0f, 7.5f)
        close()
      }
    }
    _palette = built
    return built
  }

private var _panToolAlt: ImageVector? = null

val Icons.Rounded.PanToolAlt: ImageVector
  get() {
    _panToolAlt?.let { return it }
    val built = materialIcon(name = "Rounded.PanToolAlt") {
      materialPath {
        moveTo(5.2f, 15.43f)
        curveToRelative(0.0f, -0.65f, 0.6f, -1.13f, 1.24f, -0.99f)
        lineTo(10.0f, 15.24f)
        verticalLineTo(4.5f)
        curveTo(10.0f, 3.67f, 10.67f, 3.0f, 11.5f, 3.0f)
        reflectiveCurveTo(13.0f, 3.67f, 13.0f, 4.5f)
        verticalLineToRelative(6.0f)
        horizontalLineToRelative(0.91f)
        curveToRelative(0.31f, 0.0f, 0.62f, 0.07f, 0.89f, 0.21f)
        lineToRelative(4.09f, 2.04f)
        curveToRelative(0.77f, 0.38f, 1.21f, 1.22f, 1.09f, 2.07f)
        lineToRelative(-0.63f, 4.46f)
        curveTo(19.21f, 20.27f, 18.36f, 21.0f, 17.37f, 21.0f)
        horizontalLineToRelative(-6.16f)
        curveToRelative(-0.53f, 0.0f, -1.29f, -0.21f, -1.66f, -0.59f)
        lineToRelative(-4.07f, -4.29f)
        curveTo(5.3f, 15.94f, 5.2f, 15.69f, 5.2f, 15.43f)
        close()
      }
    }
    _panToolAlt = built
    return built
  }

private var _photoLibrary: ImageVector? = null

val Icons.Rounded.PhotoLibrary: ImageVector
  get() {
    _photoLibrary?.let { return it }
    val built = materialIcon(name = "Rounded.PhotoLibrary") {
      materialPath {
        moveTo(22.0f, 16.0f)
        lineTo(22.0f, 4.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        lineTo(8.0f, 2.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(12.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(12.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        close()
        moveTo(11.4f, 12.53f)
        lineToRelative(1.63f, 2.18f)
        lineToRelative(2.58f, -3.22f)
        curveToRelative(0.2f, -0.25f, 0.58f, -0.25f, 0.78f, 0.0f)
        lineToRelative(2.96f, 3.7f)
        curveToRelative(0.26f, 0.33f, 0.03f, 0.81f, -0.39f, 0.81f)
        lineTo(9.0f, 16.0f)
        curveToRelative(-0.41f, 0.0f, -0.65f, -0.47f, -0.4f, -0.8f)
        lineToRelative(2.0f, -2.67f)
        curveToRelative(0.2f, -0.26f, 0.6f, -0.26f, 0.8f, 0.0f)
        close()
        moveTo(2.0f, 7.0f)
        verticalLineToRelative(13.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(13.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(5.0f, 20.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        lineTo(4.0f, 7.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
        close()
      }
    }
    _photoLibrary = built
    return built
  }

private var _pictureAsPdf: ImageVector? = null

val Icons.Rounded.PictureAsPdf: ImageVector
  get() {
    _pictureAsPdf?.let { return it }
    val built = materialIcon(name = "Rounded.PictureAsPdf") {
      materialPath {
        moveTo(20.0f, 2.0f)
        lineTo(8.0f, 2.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(12.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(12.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(22.0f, 4.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(11.5f, 9.5f)
        curveToRelative(0.0f, 0.83f, -0.67f, 1.5f, -1.5f, 1.5f)
        lineTo(9.0f, 11.0f)
        verticalLineToRelative(1.25f)
        curveToRelative(0.0f, 0.41f, -0.34f, 0.75f, -0.75f, 0.75f)
        reflectiveCurveToRelative(-0.75f, -0.34f, -0.75f, -0.75f)
        lineTo(7.5f, 8.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        lineTo(10.0f, 7.0f)
        curveToRelative(0.83f, 0.0f, 1.5f, 0.67f, 1.5f, 1.5f)
        verticalLineToRelative(1.0f)
        close()
        moveTo(16.5f, 11.5f)
        curveToRelative(0.0f, 0.83f, -0.67f, 1.5f, -1.5f, 1.5f)
        horizontalLineToRelative(-2.0f)
        curveToRelative(-0.28f, 0.0f, -0.5f, -0.22f, -0.5f, -0.5f)
        verticalLineToRelative(-5.0f)
        curveToRelative(0.0f, -0.28f, 0.22f, -0.5f, 0.5f, -0.5f)
        horizontalLineToRelative(2.0f)
        curveToRelative(0.83f, 0.0f, 1.5f, 0.67f, 1.5f, 1.5f)
        verticalLineToRelative(3.0f)
        close()
        moveTo(20.5f, 7.75f)
        curveToRelative(0.0f, 0.41f, -0.34f, 0.75f, -0.75f, 0.75f)
        lineTo(19.0f, 8.5f)
        verticalLineToRelative(1.0f)
        horizontalLineToRelative(0.75f)
        curveToRelative(0.41f, 0.0f, 0.75f, 0.34f, 0.75f, 0.75f)
        reflectiveCurveToRelative(-0.34f, 0.75f, -0.75f, 0.75f)
        lineTo(19.0f, 11.0f)
        verticalLineToRelative(1.25f)
        curveToRelative(0.0f, 0.41f, -0.34f, 0.75f, -0.75f, 0.75f)
        reflectiveCurveToRelative(-0.75f, -0.34f, -0.75f, -0.75f)
        lineTo(17.5f, 8.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(1.25f)
        curveToRelative(0.41f, 0.0f, 0.75f, 0.34f, 0.75f, 0.75f)
        close()
        moveTo(9.0f, 9.5f)
        horizontalLineToRelative(1.0f)
        verticalLineToRelative(-1.0f)
        lineTo(9.0f, 8.5f)
        verticalLineToRelative(1.0f)
        close()
        moveTo(3.0f, 6.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(13.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(13.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(5.0f, 20.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        lineTo(4.0f, 7.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        close()
        moveTo(14.0f, 11.5f)
        horizontalLineToRelative(1.0f)
        verticalLineToRelative(-3.0f)
        horizontalLineToRelative(-1.0f)
        verticalLineToRelative(3.0f)
        close()
      }
    }
    _pictureAsPdf = built
    return built
  }

private var _playCircle: ImageVector? = null

val Icons.Rounded.PlayCircle: ImageVector
  get() {
    _playCircle?.let { return it }
    val built = materialIcon(name = "Rounded.PlayCircle") {
      materialPath {
        moveTo(12.0f, 2.0f)
        curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
        reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
        reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
        reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
        close()
        moveTo(9.5f, 14.67f)
        verticalLineTo(9.33f)
        curveToRelative(0.0f, -0.79f, 0.88f, -1.27f, 1.54f, -0.84f)
        lineToRelative(4.15f, 2.67f)
        curveToRelative(0.61f, 0.39f, 0.61f, 1.29f, 0.0f, 1.68f)
        lineToRelative(-4.15f, 2.67f)
        curveTo(10.38f, 15.94f, 9.5f, 15.46f, 9.5f, 14.67f)
        close()
      }
    }
    _playCircle = built
    return built
  }

private var _preview: ImageVector? = null

val Icons.Rounded.Preview: ImageVector
  get() {
    _preview?.let { return it }
    val built = materialIcon(name = "Rounded.Preview") {
      materialPath {
        moveTo(19.0f, 3.0f)
        horizontalLineTo(5.0f)
        curveTo(3.89f, 3.0f, 3.0f, 3.9f, 3.0f, 5.0f)
        verticalLineToRelative(14.0f)
        curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(14.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineTo(5.0f)
        curveTo(21.0f, 3.9f, 20.11f, 3.0f, 19.0f, 3.0f)
        close()
        moveTo(19.0f, 19.0f)
        horizontalLineTo(5.0f)
        verticalLineTo(7.0f)
        horizontalLineToRelative(14.0f)
        verticalLineTo(19.0f)
        close()
        moveTo(13.5f, 13.0f)
        curveToRelative(0.0f, 0.83f, -0.67f, 1.5f, -1.5f, 1.5f)
        reflectiveCurveToRelative(-1.5f, -0.67f, -1.5f, -1.5f)
        curveToRelative(0.0f, -0.83f, 0.67f, -1.5f, 1.5f, -1.5f)
        reflectiveCurveTo(13.5f, 12.17f, 13.5f, 13.0f)
        close()
        moveTo(12.0f, 9.0f)
        curveToRelative(-2.73f, 0.0f, -5.06f, 1.66f, -6.0f, 4.0f)
        curveToRelative(0.94f, 2.34f, 3.27f, 4.0f, 6.0f, 4.0f)
        reflectiveCurveToRelative(5.06f, -1.66f, 6.0f, -4.0f)
        curveTo(17.06f, 10.66f, 14.73f, 9.0f, 12.0f, 9.0f)
        close()
        moveTo(12.0f, 15.5f)
        curveToRelative(-1.38f, 0.0f, -2.5f, -1.12f, -2.5f, -2.5f)
        curveToRelative(0.0f, -1.38f, 1.12f, -2.5f, 2.5f, -2.5f)
        curveToRelative(1.38f, 0.0f, 2.5f, 1.12f, 2.5f, 2.5f)
        curveTo(14.5f, 14.38f, 13.38f, 15.5f, 12.0f, 15.5f)
        close()
      }
    }
    _preview = built
    return built
  }

private var _print: ImageVector? = null

val Icons.Rounded.Print: ImageVector
  get() {
    _print?.let { return it }
    val built = materialIcon(name = "Rounded.Print") {
      materialPath {
        moveTo(19.0f, 8.0f)
        lineTo(5.0f, 8.0f)
        curveToRelative(-1.66f, 0.0f, -3.0f, 1.34f, -3.0f, 3.0f)
        verticalLineToRelative(4.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(2.0f)
        verticalLineToRelative(2.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(8.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineToRelative(2.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineToRelative(-4.0f)
        curveToRelative(0.0f, -1.66f, -1.34f, -3.0f, -3.0f, -3.0f)
        close()
        moveTo(15.0f, 19.0f)
        lineTo(9.0f, 19.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        verticalLineToRelative(-4.0f)
        horizontalLineToRelative(8.0f)
        verticalLineToRelative(4.0f)
        curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
        close()
        moveTo(19.0f, 12.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
        reflectiveCurveToRelative(1.0f, 0.45f, 1.0f, 1.0f)
        reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
        close()
        moveTo(17.0f, 3.0f)
        lineTo(7.0f, 3.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(2.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(10.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        lineTo(18.0f, 4.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        close()
      }
    }
    _print = built
    return built
  }

private var _privacyTip: ImageVector? = null

val Icons.Rounded.PrivacyTip: ImageVector
  get() {
    _privacyTip?.let { return it }
    val built = materialIcon(name = "Rounded.PrivacyTip") {
      materialPath {
        moveTo(4.19f, 4.47f)
        curveTo(3.47f, 4.79f, 3.0f, 5.51f, 3.0f, 6.3f)
        verticalLineTo(11.0f)
        curveToRelative(0.0f, 5.55f, 3.84f, 10.74f, 9.0f, 12.0f)
        curveToRelative(5.16f, -1.26f, 9.0f, -6.45f, 9.0f, -12.0f)
        verticalLineTo(6.3f)
        curveToRelative(0.0f, -0.79f, -0.47f, -1.51f, -1.19f, -1.83f)
        lineToRelative(-7.0f, -3.11f)
        curveToRelative(-0.52f, -0.23f, -1.11f, -0.23f, -1.62f, 0.0f)
        lineTo(4.19f, 4.47f)
        close()
        moveTo(12.0f, 7.0f)
        lineTo(12.0f, 7.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        verticalLineToRelative(0.0f)
        curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
        horizontalLineToRelative(0.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        verticalLineToRelative(0.0f)
        curveTo(11.0f, 7.45f, 11.45f, 7.0f, 12.0f, 7.0f)
        close()
        moveTo(12.0f, 11.0f)
        lineTo(12.0f, 11.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        verticalLineToRelative(4.0f)
        curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
        horizontalLineToRelative(0.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        verticalLineToRelative(-4.0f)
        curveTo(11.0f, 11.45f, 11.45f, 11.0f, 12.0f, 11.0f)
        close()
      }
    }
    _privacyTip = built
    return built
  }

private var _radioButtonUnchecked: ImageVector? = null

val Icons.Rounded.RadioButtonUnchecked: ImageVector
  get() {
    _radioButtonUnchecked?.let { return it }
    val built = materialIcon(name = "Rounded.RadioButtonUnchecked") {
      materialPath {
        moveTo(12.0f, 2.0f)
        curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
        reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
        reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
        reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
        close()
        moveTo(12.0f, 20.0f)
        curveToRelative(-4.42f, 0.0f, -8.0f, -3.58f, -8.0f, -8.0f)
        reflectiveCurveToRelative(3.58f, -8.0f, 8.0f, -8.0f)
        reflectiveCurveToRelative(8.0f, 3.58f, 8.0f, 8.0f)
        reflectiveCurveToRelative(-3.58f, 8.0f, -8.0f, 8.0f)
        close()
      }
    }
    _radioButtonUnchecked = built
    return built
  }

private var _rateReview: ImageVector? = null

val Icons.Rounded.RateReview: ImageVector
  get() {
    _rateReview?.let { return it }
    val built = materialIcon(name = "Rounded.RateReview") {
      materialPath {
        moveTo(20.0f, 2.0f)
        lineTo(4.0f, 2.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(18.0f)
        lineToRelative(4.0f, -4.0f)
        horizontalLineToRelative(14.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(22.0f, 4.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(6.0f, 14.0f)
        verticalLineToRelative(-2.47f)
        lineToRelative(6.88f, -6.88f)
        curveToRelative(0.2f, -0.2f, 0.51f, -0.2f, 0.71f, 0.0f)
        lineToRelative(1.77f, 1.77f)
        curveToRelative(0.2f, 0.2f, 0.2f, 0.51f, 0.0f, 0.71f)
        lineTo(8.47f, 14.0f)
        lineTo(6.0f, 14.0f)
        close()
        moveTo(17.0f, 14.0f)
        horizontalLineToRelative(-6.5f)
        lineToRelative(2.0f, -2.0f)
        lineTo(17.0f, 12.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
        close()
      }
    }
    _rateReview = built
    return built
  }

private var _remove: ImageVector? = null

val Icons.Rounded.Remove: ImageVector
  get() {
    _remove?.let { return it }
    val built = materialIcon(name = "Rounded.Remove") {
      materialPath {
        moveTo(18.0f, 13.0f)
        horizontalLineTo(6.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(12.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
        close()
      }
    }
    _remove = built
    return built
  }

private var _restartAlt: ImageVector? = null

val Icons.Rounded.RestartAlt: ImageVector
  get() {
    _restartAlt?.let { return it }
    val built = materialIcon(name = "Rounded.RestartAlt") {
      materialPath {
        moveTo(12.0f, 5.0f)
        verticalLineTo(3.21f)
        curveToRelative(0.0f, -0.45f, -0.54f, -0.67f, -0.85f, -0.35f)
        lineTo(8.35f, 5.65f)
        curveToRelative(-0.2f, 0.2f, -0.2f, 0.51f, 0.0f, 0.71f)
        lineToRelative(2.79f, 2.79f)
        curveTo(11.46f, 9.46f, 12.0f, 9.24f, 12.0f, 8.79f)
        verticalLineTo(7.0f)
        curveToRelative(3.31f, 0.0f, 6.0f, 2.69f, 6.0f, 6.0f)
        curveToRelative(0.0f, 2.72f, -1.83f, 5.02f, -4.31f, 5.75f)
        curveTo(13.27f, 18.87f, 13.0f, 19.27f, 13.0f, 19.7f)
        verticalLineToRelative(0.0f)
        curveToRelative(0.0f, 0.65f, 0.62f, 1.16f, 1.25f, 0.97f)
        curveTo(17.57f, 19.7f, 20.0f, 16.64f, 20.0f, 13.0f)
        curveTo(20.0f, 8.58f, 16.42f, 5.0f, 12.0f, 5.0f)
        close()
      }
      materialPath {
        moveTo(6.0f, 13.0f)
        curveToRelative(0.0f, -1.34f, 0.44f, -2.58f, 1.19f, -3.59f)
        curveToRelative(0.3f, -0.4f, 0.26f, -0.95f, -0.09f, -1.31f)
        lineToRelative(0.0f, 0.0f)
        curveTo(6.68f, 7.68f, 5.96f, 7.72f, 5.6f, 8.2f)
        curveTo(4.6f, 9.54f, 4.0f, 11.2f, 4.0f, 13.0f)
        curveToRelative(0.0f, 3.64f, 2.43f, 6.7f, 5.75f, 7.67f)
        curveTo(10.38f, 20.86f, 11.0f, 20.35f, 11.0f, 19.7f)
        verticalLineToRelative(0.0f)
        curveToRelative(0.0f, -0.43f, -0.27f, -0.83f, -0.69f, -0.95f)
        curveTo(7.83f, 18.02f, 6.0f, 15.72f, 6.0f, 13.0f)
        close()
      }
    }
    _restartAlt = built
    return built
  }

private var _rotateLeft: ImageVector? = null

val Icons.Rounded.RotateLeft: ImageVector
  get() {
    _rotateLeft?.let { return it }
    val built = materialIcon(name = "Rounded.RotateLeft") {
      materialPath {
        moveTo(6.56f, 7.98f)
        curveTo(6.1f, 7.52f, 5.31f, 7.6f, 5.0f, 8.17f)
        curveToRelative(-0.28f, 0.51f, -0.5f, 1.03f, -0.67f, 1.58f)
        curveToRelative(-0.19f, 0.63f, 0.31f, 1.25f, 0.96f, 1.25f)
        horizontalLineToRelative(0.01f)
        curveToRelative(0.43f, 0.0f, 0.82f, -0.28f, 0.94f, -0.7f)
        curveToRelative(0.12f, -0.4f, 0.28f, -0.79f, 0.48f, -1.17f)
        curveToRelative(0.22f, -0.37f, 0.15f, -0.84f, -0.16f, -1.15f)
        close()
        moveTo(5.31f, 13.0f)
        horizontalLineToRelative(-0.02f)
        curveToRelative(-0.65f, 0.0f, -1.15f, 0.62f, -0.96f, 1.25f)
        curveToRelative(0.16f, 0.54f, 0.38f, 1.07f, 0.66f, 1.58f)
        curveToRelative(0.31f, 0.57f, 1.11f, 0.66f, 1.57f, 0.2f)
        curveToRelative(0.3f, -0.31f, 0.38f, -0.77f, 0.17f, -1.15f)
        curveToRelative(-0.2f, -0.37f, -0.36f, -0.76f, -0.48f, -1.16f)
        curveToRelative(-0.12f, -0.44f, -0.51f, -0.72f, -0.94f, -0.72f)
        close()
        moveTo(8.16f, 19.02f)
        curveToRelative(0.51f, 0.28f, 1.04f, 0.5f, 1.59f, 0.66f)
        curveToRelative(0.62f, 0.18f, 1.24f, -0.32f, 1.24f, -0.96f)
        verticalLineToRelative(-0.03f)
        curveToRelative(0.0f, -0.43f, -0.28f, -0.82f, -0.7f, -0.94f)
        curveToRelative(-0.4f, -0.12f, -0.78f, -0.28f, -1.15f, -0.48f)
        curveToRelative(-0.38f, -0.21f, -0.86f, -0.14f, -1.16f, 0.17f)
        lineToRelative(-0.03f, 0.03f)
        curveToRelative(-0.45f, 0.45f, -0.36f, 1.24f, 0.21f, 1.55f)
        close()
        moveTo(13.0f, 4.07f)
        verticalLineToRelative(-0.66f)
        curveToRelative(0.0f, -0.89f, -1.08f, -1.34f, -1.71f, -0.71f)
        lineTo(9.17f, 4.83f)
        curveToRelative(-0.4f, 0.4f, -0.4f, 1.04f, 0.0f, 1.43f)
        lineToRelative(2.13f, 2.08f)
        curveToRelative(0.63f, 0.62f, 1.7f, 0.17f, 1.7f, -0.72f)
        lineTo(13.0f, 6.09f)
        curveToRelative(2.84f, 0.48f, 5.0f, 2.94f, 5.0f, 5.91f)
        curveToRelative(0.0f, 2.73f, -1.82f, 5.02f, -4.32f, 5.75f)
        curveToRelative(-0.41f, 0.12f, -0.68f, 0.51f, -0.68f, 0.94f)
        verticalLineToRelative(0.02f)
        curveToRelative(0.0f, 0.65f, 0.61f, 1.14f, 1.23f, 0.96f)
        curveTo(17.57f, 18.71f, 20.0f, 15.64f, 20.0f, 12.0f)
        curveToRelative(0.0f, -4.08f, -3.05f, -7.44f, -7.0f, -7.93f)
        close()
      }
    }
    _rotateLeft = built
    return built
  }

private var _rotateRight: ImageVector? = null

val Icons.Rounded.RotateRight: ImageVector
  get() {
    _rotateRight?.let { return it }
    val built = materialIcon(name = "Rounded.RotateRight") {
      materialPath {
        moveTo(14.83f, 4.83f)
        lineTo(12.7f, 2.7f)
        curveToRelative(-0.62f, -0.62f, -1.7f, -0.18f, -1.7f, 0.71f)
        verticalLineToRelative(0.66f)
        curveTo(7.06f, 4.56f, 4.0f, 7.92f, 4.0f, 12.0f)
        curveToRelative(0.0f, 3.64f, 2.43f, 6.71f, 5.77f, 7.68f)
        curveToRelative(0.62f, 0.18f, 1.23f, -0.32f, 1.23f, -0.96f)
        verticalLineToRelative(-0.03f)
        curveToRelative(0.0f, -0.43f, -0.27f, -0.82f, -0.68f, -0.94f)
        curveTo(7.82f, 17.03f, 6.0f, 14.73f, 6.0f, 12.0f)
        curveToRelative(0.0f, -2.97f, 2.16f, -5.43f, 5.0f, -5.91f)
        verticalLineToRelative(1.53f)
        curveToRelative(0.0f, 0.89f, 1.07f, 1.33f, 1.7f, 0.71f)
        lineToRelative(2.13f, -2.08f)
        curveToRelative(0.4f, -0.38f, 0.4f, -1.02f, 0.0f, -1.42f)
        close()
        moveTo(19.67f, 9.76f)
        curveToRelative(-0.16f, -0.55f, -0.38f, -1.08f, -0.66f, -1.59f)
        curveToRelative(-0.31f, -0.57f, -1.1f, -0.66f, -1.56f, -0.2f)
        lineToRelative(-0.01f, 0.01f)
        curveToRelative(-0.31f, 0.31f, -0.38f, 0.78f, -0.17f, 1.16f)
        curveToRelative(0.2f, 0.37f, 0.36f, 0.76f, 0.48f, 1.16f)
        curveToRelative(0.12f, 0.42f, 0.51f, 0.7f, 0.94f, 0.7f)
        horizontalLineToRelative(0.02f)
        curveToRelative(0.65f, 0.0f, 1.15f, -0.62f, 0.96f, -1.24f)
        close()
        moveTo(13.0f, 18.68f)
        verticalLineToRelative(0.02f)
        curveToRelative(0.0f, 0.65f, 0.62f, 1.14f, 1.24f, 0.96f)
        curveToRelative(0.55f, -0.16f, 1.08f, -0.38f, 1.59f, -0.66f)
        curveToRelative(0.57f, -0.31f, 0.66f, -1.1f, 0.2f, -1.56f)
        lineToRelative(-0.02f, -0.02f)
        curveToRelative(-0.31f, -0.31f, -0.78f, -0.38f, -1.16f, -0.17f)
        curveToRelative(-0.37f, 0.21f, -0.76f, 0.37f, -1.16f, 0.49f)
        curveToRelative(-0.41f, 0.12f, -0.69f, 0.51f, -0.69f, 0.94f)
        close()
        moveTo(17.44f, 16.03f)
        curveToRelative(0.46f, 0.46f, 1.25f, 0.37f, 1.56f, -0.2f)
        curveToRelative(0.28f, -0.51f, 0.5f, -1.04f, 0.67f, -1.59f)
        curveToRelative(0.18f, -0.62f, -0.31f, -1.24f, -0.96f, -1.24f)
        horizontalLineToRelative(-0.02f)
        curveToRelative(-0.44f, 0.0f, -0.82f, 0.28f, -0.94f, 0.7f)
        curveToRelative(-0.12f, 0.4f, -0.28f, 0.79f, -0.48f, 1.17f)
        curveToRelative(-0.21f, 0.38f, -0.13f, 0.86f, 0.17f, 1.16f)
        close()
      }
    }
    _rotateRight = built
    return built
  }

private var _save: ImageVector? = null

val Icons.Rounded.Save: ImageVector
  get() {
    _save?.let { return it }
    val built = materialIcon(name = "Rounded.Save") {
      materialPath {
        moveTo(17.59f, 3.59f)
        curveToRelative(-0.38f, -0.38f, -0.89f, -0.59f, -1.42f, -0.59f)
        lineTo(5.0f, 3.0f)
        curveToRelative(-1.11f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(14.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(14.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(21.0f, 7.83f)
        curveToRelative(0.0f, -0.53f, -0.21f, -1.04f, -0.59f, -1.41f)
        lineToRelative(-2.82f, -2.83f)
        close()
        moveTo(12.0f, 19.0f)
        curveToRelative(-1.66f, 0.0f, -3.0f, -1.34f, -3.0f, -3.0f)
        reflectiveCurveToRelative(1.34f, -3.0f, 3.0f, -3.0f)
        reflectiveCurveToRelative(3.0f, 1.34f, 3.0f, 3.0f)
        reflectiveCurveToRelative(-1.34f, 3.0f, -3.0f, 3.0f)
        close()
        moveTo(13.0f, 9.0f)
        lineTo(7.0f, 9.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, -0.9f, -2.0f, -2.0f)
        reflectiveCurveToRelative(0.9f, -2.0f, 2.0f, -2.0f)
        horizontalLineToRelative(6.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, 0.9f, 2.0f, 2.0f)
        reflectiveCurveToRelative(-0.9f, 2.0f, -2.0f, 2.0f)
        close()
      }
    }
    _save = built
    return built
  }

private var _saveAlt: ImageVector? = null

val Icons.Rounded.SaveAlt: ImageVector
  get() {
    _saveAlt?.let { return it }
    val built = materialIcon(name = "Rounded.SaveAlt") {
      materialPath {
        moveTo(19.0f, 13.0f)
        verticalLineToRelative(5.0f)
        curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
        lineTo(6.0f, 19.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        verticalLineToRelative(-5.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(6.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(14.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineToRelative(-6.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
        close()
        moveTo(13.0f, 12.67f)
        lineToRelative(1.88f, -1.88f)
        curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0.0f)
        curveToRelative(0.39f, 0.39f, 0.39f, 1.02f, 0.0f, 1.41f)
        lineToRelative(-3.59f, 3.59f)
        curveToRelative(-0.39f, 0.39f, -1.02f, 0.39f, -1.41f, 0.0f)
        lineTo(7.7f, 12.2f)
        curveToRelative(-0.39f, -0.39f, -0.39f, -1.02f, 0.0f, -1.41f)
        curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0.0f)
        lineTo(11.0f, 12.67f)
        lineTo(11.0f, 4.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        reflectiveCurveToRelative(1.0f, 0.45f, 1.0f, 1.0f)
        verticalLineToRelative(8.67f)
        close()
      }
    }
    _saveAlt = built
    return built
  }

private var _schedule: ImageVector? = null

val Icons.Rounded.Schedule: ImageVector
  get() {
    _schedule?.let { return it }
    val built = materialIcon(name = "Rounded.Schedule") {
      materialPath {
        moveTo(11.99f, 2.0f)
        curveTo(6.47f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
        reflectiveCurveToRelative(4.47f, 10.0f, 9.99f, 10.0f)
        curveTo(17.52f, 22.0f, 22.0f, 17.52f, 22.0f, 12.0f)
        reflectiveCurveTo(17.52f, 2.0f, 11.99f, 2.0f)
        close()
        moveTo(12.0f, 20.0f)
        curveToRelative(-4.42f, 0.0f, -8.0f, -3.58f, -8.0f, -8.0f)
        reflectiveCurveToRelative(3.58f, -8.0f, 8.0f, -8.0f)
        reflectiveCurveToRelative(8.0f, 3.58f, 8.0f, 8.0f)
        reflectiveCurveToRelative(-3.58f, 8.0f, -8.0f, 8.0f)
        close()
        moveTo(11.78f, 7.0f)
        horizontalLineToRelative(-0.06f)
        curveToRelative(-0.4f, 0.0f, -0.72f, 0.32f, -0.72f, 0.72f)
        verticalLineToRelative(4.72f)
        curveToRelative(0.0f, 0.35f, 0.18f, 0.68f, 0.49f, 0.86f)
        lineToRelative(4.15f, 2.49f)
        curveToRelative(0.34f, 0.2f, 0.78f, 0.1f, 0.98f, -0.24f)
        curveToRelative(0.21f, -0.34f, 0.1f, -0.79f, -0.25f, -0.99f)
        lineToRelative(-3.87f, -2.3f)
        lineTo(12.5f, 7.72f)
        curveToRelative(0.0f, -0.4f, -0.32f, -0.72f, -0.72f, -0.72f)
        close()
      }
    }
    _schedule = built
    return built
  }

private var _screenRotation: ImageVector? = null

val Icons.Rounded.ScreenRotation: ImageVector
  get() {
    _screenRotation?.let { return it }
    val built = materialIcon(name = "Rounded.ScreenRotation") {
      materialPath {
        moveTo(10.23f, 1.75f)
        curveToRelative(-0.59f, -0.59f, -1.54f, -0.59f, -2.12f, 0.0f)
        lineTo(1.75f, 8.11f)
        curveToRelative(-0.59f, 0.59f, -0.59f, 1.54f, 0.0f, 2.12f)
        lineToRelative(12.02f, 12.02f)
        curveToRelative(0.59f, 0.59f, 1.54f, 0.59f, 2.12f, 0.0f)
        lineToRelative(6.36f, -6.36f)
        curveToRelative(0.59f, -0.59f, 0.59f, -1.54f, 0.0f, -2.12f)
        lineTo(10.23f, 1.75f)
        close()
        moveTo(14.12f, 20.48f)
        lineTo(3.52f, 9.88f)
        curveToRelative(-0.39f, -0.39f, -0.39f, -1.02f, 0.0f, -1.41f)
        lineToRelative(4.95f, -4.95f)
        curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0.0f)
        lineToRelative(10.61f, 10.61f)
        curveToRelative(0.39f, 0.39f, 0.39f, 1.02f, 0.0f, 1.41f)
        lineToRelative(-4.95f, 4.95f)
        curveToRelative(-0.39f, 0.38f, -1.03f, 0.38f, -1.42f, -0.01f)
        close()
        moveTo(17.61f, 1.4f)
        curveTo(16.04f, 0.57f, 14.06f, -0.03f, 11.81f, 0.02f)
        curveToRelative(-0.18f, 0.0f, -0.26f, 0.22f, -0.14f, 0.35f)
        lineToRelative(3.48f, 3.48f)
        lineToRelative(1.33f, -1.33f)
        curveToRelative(3.09f, 1.46f, 5.34f, 4.37f, 5.89f, 7.86f)
        curveToRelative(0.06f, 0.41f, 0.44f, 0.69f, 0.86f, 0.62f)
        curveToRelative(0.41f, -0.06f, 0.69f, -0.45f, 0.62f, -0.86f)
        curveToRelative(-0.6f, -3.8f, -2.96f, -7.0f, -6.24f, -8.74f)
        close()
        moveTo(8.85f, 20.16f)
        lineToRelative(-1.33f, 1.33f)
        curveToRelative(-3.09f, -1.46f, -5.34f, -4.37f, -5.89f, -7.86f)
        curveToRelative(-0.06f, -0.41f, -0.44f, -0.69f, -0.86f, -0.62f)
        curveToRelative(-0.41f, 0.06f, -0.69f, 0.45f, -0.62f, 0.86f)
        curveToRelative(0.6f, 3.81f, 2.96f, 7.01f, 6.24f, 8.75f)
        curveToRelative(1.57f, 0.83f, 3.55f, 1.43f, 5.8f, 1.38f)
        curveToRelative(0.18f, 0.0f, 0.26f, -0.22f, 0.14f, -0.35f)
        lineToRelative(-3.48f, -3.49f)
        close()
      }
    }
    _screenRotation = built
    return built
  }

private var _searchOff: ImageVector? = null

val Icons.Rounded.SearchOff: ImageVector
  get() {
    _searchOff?.let { return it }
    val built = materialIcon(name = "Rounded.SearchOff") {
      materialPath {
        moveTo(15.5f, 14.0f)
        horizontalLineToRelative(-0.79f)
        lineToRelative(-0.28f, -0.27f)
        curveToRelative(1.2f, -1.4f, 1.82f, -3.31f, 1.48f, -5.34f)
        curveToRelative(-0.47f, -2.78f, -2.79f, -4.99f, -5.58f, -5.34f)
        curveTo(6.54f, 2.58f, 3.3f, 5.38f, 3.03f, 9.0f)
        horizontalLineToRelative(2.02f)
        curveToRelative(0.24f, -2.12f, 1.92f, -3.8f, 4.06f, -3.98f)
        curveTo(11.65f, 4.8f, 14.0f, 6.95f, 14.0f, 9.5f)
        curveToRelative(0.0f, 2.49f, -2.01f, 4.5f, -4.5f, 4.5f)
        curveToRelative(-0.17f, 0.0f, -0.33f, -0.03f, -0.5f, -0.05f)
        lineToRelative(0.0f, 2.02f)
        curveToRelative(0.0f, 0.0f, 0.0f, 0.0f, 0.01f, 0.01f)
        curveToRelative(1.8f, 0.13f, 3.47f, -0.47f, 4.72f, -1.55f)
        lineTo(14.0f, 14.71f)
        verticalLineToRelative(0.79f)
        lineToRelative(4.25f, 4.25f)
        curveToRelative(0.41f, 0.41f, 1.08f, 0.41f, 1.49f, 0.0f)
        lineToRelative(0.0f, 0.0f)
        curveToRelative(0.41f, -0.41f, 0.41f, -1.08f, 0.0f, -1.49f)
        lineTo(15.5f, 14.0f)
        close()
      }
      materialPath {
        moveTo(6.12f, 11.17f)
        lineTo(4.0f, 13.29f)
        lineToRelative(-2.12f, -2.12f)
        curveToRelative(-0.2f, -0.2f, -0.51f, -0.2f, -0.71f, 0.0f)
        lineToRelative(0.0f, 0.0f)
        curveToRelative(-0.2f, 0.2f, -0.2f, 0.51f, 0.0f, 0.71f)
        lineTo(3.29f, 14.0f)
        lineToRelative(-2.12f, 2.12f)
        curveToRelative(-0.2f, 0.2f, -0.2f, 0.51f, 0.0f, 0.71f)
        lineToRelative(0.0f, 0.0f)
        curveToRelative(0.2f, 0.2f, 0.51f, 0.2f, 0.71f, 0.0f)
        lineTo(4.0f, 14.71f)
        lineToRelative(2.12f, 2.12f)
        curveToRelative(0.2f, 0.2f, 0.51f, 0.2f, 0.71f, 0.0f)
        lineToRelative(0.0f, 0.0f)
        curveToRelative(0.2f, -0.2f, 0.2f, -0.51f, 0.0f, -0.71f)
        lineTo(4.71f, 14.0f)
        lineToRelative(2.12f, -2.12f)
        curveToRelative(0.2f, -0.2f, 0.2f, -0.51f, 0.0f, -0.71f)
        lineToRelative(0.0f, 0.0f)
        curveTo(6.63f, 10.98f, 6.32f, 10.98f, 6.12f, 11.17f)
        close()
      }
    }
    _searchOff = built
    return built
  }

private var _selectAll: ImageVector? = null

val Icons.Rounded.SelectAll: ImageVector
  get() {
    _selectAll?.let { return it }
    val built = materialIcon(name = "Rounded.SelectAll") {
      materialPath {
        moveTo(3.0f, 5.0f)
        horizontalLineToRelative(2.0f)
        lineTo(5.0f, 3.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        close()
        moveTo(3.0f, 13.0f)
        horizontalLineToRelative(2.0f)
        verticalLineToRelative(-2.0f)
        lineTo(3.0f, 11.0f)
        verticalLineToRelative(2.0f)
        close()
        moveTo(7.0f, 21.0f)
        horizontalLineToRelative(2.0f)
        verticalLineToRelative(-2.0f)
        lineTo(7.0f, 19.0f)
        verticalLineToRelative(2.0f)
        close()
        moveTo(3.0f, 9.0f)
        horizontalLineToRelative(2.0f)
        lineTo(5.0f, 7.0f)
        lineTo(3.0f, 7.0f)
        verticalLineToRelative(2.0f)
        close()
        moveTo(13.0f, 3.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(2.0f)
        lineTo(13.0f, 3.0f)
        close()
        moveTo(19.0f, 3.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(2.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(5.0f, 21.0f)
        verticalLineToRelative(-2.0f)
        lineTo(3.0f, 19.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        close()
        moveTo(3.0f, 17.0f)
        horizontalLineToRelative(2.0f)
        verticalLineToRelative(-2.0f)
        lineTo(3.0f, 15.0f)
        verticalLineToRelative(2.0f)
        close()
        moveTo(9.0f, 3.0f)
        lineTo(7.0f, 3.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(2.0f)
        lineTo(9.0f, 3.0f)
        close()
        moveTo(11.0f, 21.0f)
        horizontalLineToRelative(2.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineToRelative(2.0f)
        close()
        moveTo(19.0f, 13.0f)
        horizontalLineToRelative(2.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineToRelative(2.0f)
        close()
        moveTo(19.0f, 21.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineToRelative(2.0f)
        close()
        moveTo(19.0f, 9.0f)
        horizontalLineToRelative(2.0f)
        lineTo(21.0f, 7.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineToRelative(2.0f)
        close()
        moveTo(19.0f, 17.0f)
        horizontalLineToRelative(2.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineToRelative(2.0f)
        close()
        moveTo(15.0f, 21.0f)
        horizontalLineToRelative(2.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineToRelative(2.0f)
        close()
        moveTo(15.0f, 5.0f)
        horizontalLineToRelative(2.0f)
        lineTo(17.0f, 3.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineToRelative(2.0f)
        close()
        moveTo(8.0f, 17.0f)
        horizontalLineToRelative(8.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        lineTo(17.0f, 8.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(8.0f, 7.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(8.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        close()
        moveTo(9.0f, 9.0f)
        horizontalLineToRelative(6.0f)
        verticalLineToRelative(6.0f)
        lineTo(9.0f, 15.0f)
        lineTo(9.0f, 9.0f)
        close()
      }
    }
    _selectAll = built
    return built
  }

private var _shield: ImageVector? = null

val Icons.Rounded.Shield: ImageVector
  get() {
    _shield?.let { return it }
    val built = materialIcon(name = "Rounded.Shield") {
      materialPath {
        moveTo(11.3f, 2.26f)
        lineToRelative(-6.0f, 2.25f)
        curveTo(4.52f, 4.81f, 4.0f, 5.55f, 4.0f, 6.39f)
        verticalLineToRelative(4.7f)
        curveToRelative(0.0f, 4.83f, 3.13f, 9.37f, 7.43f, 10.75f)
        curveToRelative(0.37f, 0.12f, 0.77f, 0.12f, 1.14f, 0.0f)
        curveToRelative(4.3f, -1.38f, 7.43f, -5.91f, 7.43f, -10.75f)
        verticalLineToRelative(-4.7f)
        curveToRelative(0.0f, -0.83f, -0.52f, -1.58f, -1.3f, -1.87f)
        lineToRelative(-6.0f, -2.25f)
        curveTo(12.25f, 2.09f, 11.75f, 2.09f, 11.3f, 2.26f)
        close()
      }
    }
    _shield = built
    return built
  }

private var _slideshow: ImageVector? = null

val Icons.Rounded.Slideshow: ImageVector
  get() {
    _slideshow?.let { return it }
    val built = materialIcon(name = "Rounded.Slideshow") {
      materialPath {
        moveTo(10.0f, 9.04f)
        verticalLineToRelative(5.92f)
        curveToRelative(0.0f, 0.42f, 0.48f, 0.65f, 0.81f, 0.39f)
        lineToRelative(3.7f, -2.96f)
        curveToRelative(0.25f, -0.2f, 0.25f, -0.58f, 0.0f, -0.78f)
        lineToRelative(-3.7f, -2.96f)
        curveToRelative(-0.33f, -0.26f, -0.81f, -0.03f, -0.81f, 0.39f)
        close()
        moveTo(19.0f, 3.0f)
        lineTo(5.0f, 3.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(14.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(14.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(21.0f, 5.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(18.0f, 19.0f)
        lineTo(6.0f, 19.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        lineTo(5.0f, 6.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(12.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        verticalLineToRelative(12.0f)
        curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
        close()
      }
    }
    _slideshow = built
    return built
  }

private var _speed: ImageVector? = null

val Icons.Rounded.Speed: ImageVector
  get() {
    _speed?.let { return it }
    val built = materialIcon(name = "Rounded.Speed") {
      materialPath {
        moveTo(19.46f, 10.0f)
        arcToRelative(1.0f, 1.0f, 0.0f, false, false, -0.07f, 1.0f)
        arcToRelative(7.55f, 7.55f, 0.0f, false, true, 0.52f, 1.81f)
        arcToRelative(8.0f, 8.0f, 0.0f, false, true, -0.69f, 4.73f)
        arcToRelative(1.0f, 1.0f, 0.0f, false, true, -0.89f, 0.53f)
        horizontalLineTo(5.68f)
        arcToRelative(1.0f, 1.0f, 0.0f, false, true, -0.89f, -0.54f)
        arcTo(8.0f, 8.0f, 0.0f, false, true, 13.0f, 6.06f)
        arcToRelative(7.69f, 7.69f, 0.0f, false, true, 2.11f, 0.56f)
        arcToRelative(1.0f, 1.0f, 0.0f, false, false, 1.0f, -0.07f)
        arcToRelative(1.0f, 1.0f, 0.0f, false, false, -0.17f, -1.76f)
        arcTo(10.0f, 10.0f, 0.0f, false, false, 3.35f, 19.0f)
        arcToRelative(2.0f, 2.0f, 0.0f, false, false, 1.72f, 1.0f)
        horizontalLineToRelative(13.85f)
        arcToRelative(2.0f, 2.0f, 0.0f, false, false, 1.74f, -1.0f)
        arcToRelative(10.0f, 10.0f, 0.0f, false, false, 0.55f, -8.89f)
        arcToRelative(1.0f, 1.0f, 0.0f, false, false, -1.75f, -0.11f)
        close()
      }
      materialPath {
        moveTo(10.59f, 12.59f)
        arcToRelative(2.0f, 2.0f, 0.0f, false, false, 2.83f, 2.83f)
        lineToRelative(5.66f, -8.49f)
        close()
      }
    }
    _speed = built
    return built
  }

private var _starOutline: ImageVector? = null

val Icons.Rounded.StarOutline: ImageVector
  get() {
    _starOutline?.let { return it }
    val built = materialIcon(name = "Rounded.StarOutline") {
      materialPath {
        moveTo(19.65f, 9.04f)
        lineToRelative(-4.84f, -0.42f)
        lineToRelative(-1.89f, -4.45f)
        curveToRelative(-0.34f, -0.81f, -1.5f, -0.81f, -1.84f, 0.0f)
        lineTo(9.19f, 8.63f)
        lineToRelative(-4.83f, 0.41f)
        curveToRelative(-0.88f, 0.07f, -1.24f, 1.17f, -0.57f, 1.75f)
        lineToRelative(3.67f, 3.18f)
        lineToRelative(-1.1f, 4.72f)
        curveToRelative(-0.2f, 0.86f, 0.73f, 1.54f, 1.49f, 1.08f)
        lineToRelative(4.15f, -2.5f)
        lineToRelative(4.15f, 2.51f)
        curveToRelative(0.76f, 0.46f, 1.69f, -0.22f, 1.49f, -1.08f)
        lineToRelative(-1.1f, -4.73f)
        lineToRelative(3.67f, -3.18f)
        curveToRelative(0.67f, -0.58f, 0.32f, -1.68f, -0.56f, -1.75f)
        close()
        moveTo(12.0f, 15.4f)
        lineToRelative(-3.76f, 2.27f)
        lineToRelative(1.0f, -4.28f)
        lineToRelative(-3.32f, -2.88f)
        lineToRelative(4.38f, -0.38f)
        lineTo(12.0f, 6.1f)
        lineToRelative(1.71f, 4.04f)
        lineToRelative(4.38f, 0.38f)
        lineToRelative(-3.32f, 2.88f)
        lineToRelative(1.0f, 4.28f)
        lineTo(12.0f, 15.4f)
        close()
      }
    }
    _starOutline = built
    return built
  }

private var _swapHoriz: ImageVector? = null

val Icons.Rounded.SwapHoriz: ImageVector
  get() {
    _swapHoriz?.let { return it }
    val built = materialIcon(name = "Rounded.SwapHoriz") {
      materialPath {
        moveTo(6.14f, 11.86f)
        lineToRelative(-2.78f, 2.79f)
        curveToRelative(-0.19f, 0.2f, -0.19f, 0.51f, 0.0f, 0.71f)
        lineToRelative(2.78f, 2.79f)
        curveToRelative(0.31f, 0.32f, 0.85f, 0.09f, 0.85f, -0.35f)
        lineTo(6.99f, 16.0f)
        lineTo(13.0f, 16.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineTo(6.99f, 14.0f)
        verticalLineToRelative(-1.79f)
        curveToRelative(0.0f, -0.45f, -0.54f, -0.67f, -0.85f, -0.35f)
        close()
        moveTo(20.65f, 8.65f)
        lineToRelative(-2.78f, -2.79f)
        curveToRelative(-0.31f, -0.32f, -0.85f, -0.09f, -0.85f, 0.35f)
        lineTo(17.02f, 8.0f)
        lineTo(11.0f, 8.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(6.01f)
        verticalLineToRelative(1.79f)
        curveToRelative(0.0f, 0.45f, 0.54f, 0.67f, 0.85f, 0.35f)
        lineToRelative(2.78f, -2.79f)
        curveToRelative(0.2f, -0.19f, 0.2f, -0.51f, 0.01f, -0.7f)
        close()
      }
    }
    _swapHoriz = built
    return built
  }

private var _swipe: ImageVector? = null

val Icons.Rounded.Swipe: ImageVector
  get() {
    _swipe?.let { return it }
    val built = materialIcon(name = "Rounded.Swipe") {
      materialPath {
        moveTo(21.15f, 2.85f)
        lineToRelative(-1.02f, 1.02f)
        curveTo(18.69f, 2.17f, 15.6f, 1.0f, 12.0f, 1.0f)
        reflectiveCurveTo(5.31f, 2.17f, 3.87f, 3.87f)
        lineTo(2.85f, 2.85f)
        curveTo(2.54f, 2.54f, 2.0f, 2.76f, 2.0f, 3.21f)
        verticalLineTo(6.5f)
        curveTo(2.0f, 6.78f, 2.22f, 7.0f, 2.5f, 7.0f)
        horizontalLineToRelative(3.29f)
        curveToRelative(0.45f, 0.0f, 0.67f, -0.54f, 0.35f, -0.85f)
        lineTo(4.93f, 4.93f)
        curveToRelative(1.0f, -1.29f, 3.7f, -2.43f, 7.07f, -2.43f)
        reflectiveCurveToRelative(6.07f, 1.14f, 7.07f, 2.43f)
        lineToRelative(-1.22f, 1.22f)
        curveTo(17.54f, 6.46f, 17.76f, 7.0f, 18.21f, 7.0f)
        horizontalLineToRelative(3.29f)
        curveTo(21.78f, 7.0f, 22.0f, 6.78f, 22.0f, 6.5f)
        verticalLineTo(3.21f)
        curveTo(22.0f, 2.76f, 21.46f, 2.54f, 21.15f, 2.85f)
        close()
      }
      materialPath {
        moveTo(14.5f, 12.71f)
        curveToRelative(-0.28f, -0.14f, -0.58f, -0.21f, -0.89f, -0.21f)
        horizontalLineTo(13.0f)
        verticalLineToRelative(-6.0f)
        curveTo(13.0f, 5.67f, 12.33f, 5.0f, 11.5f, 5.0f)
        reflectiveCurveTo(10.0f, 5.67f, 10.0f, 6.5f)
        verticalLineToRelative(10.74f)
        lineToRelative(-3.44f, -0.72f)
        curveToRelative(-0.37f, -0.08f, -0.76f, 0.04f, -1.03f, 0.31f)
        lineToRelative(0.0f, 0.0f)
        curveToRelative(-0.43f, 0.44f, -0.43f, 1.14f, 0.01f, 1.58f)
        lineToRelative(4.01f, 4.01f)
        curveTo(9.92f, 22.79f, 10.43f, 23.0f, 10.96f, 23.0f)
        horizontalLineToRelative(6.41f)
        curveToRelative(1.0f, 0.0f, 1.84f, -0.73f, 1.98f, -1.72f)
        lineToRelative(0.63f, -4.46f)
        curveToRelative(0.12f, -0.85f, -0.32f, -1.69f, -1.09f, -2.07f)
        lineTo(14.5f, 12.71f)
        close()
      }
    }
    _swipe = built
    return built
  }

private var _systemUpdate: ImageVector? = null

val Icons.Rounded.SystemUpdate: ImageVector
  get() {
    _systemUpdate?.let { return it }
    val built = materialIcon(name = "Rounded.SystemUpdate") {
      materialPath {
        moveTo(17.0f, 1.01f)
        lineTo(7.0f, 1.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(18.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(10.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(19.0f, 3.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -1.99f, -2.0f, -1.99f)
        close()
        moveTo(17.0f, 19.0f)
        lineTo(7.0f, 19.0f)
        lineTo(7.0f, 5.0f)
        horizontalLineToRelative(10.0f)
        verticalLineToRelative(14.0f)
        close()
        moveTo(14.79f, 13.0f)
        lineTo(13.0f, 13.0f)
        lineTo(13.0f, 9.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(4.0f)
        lineTo(9.21f, 13.0f)
        curveToRelative(-0.45f, 0.0f, -0.67f, 0.54f, -0.35f, 0.85f)
        lineToRelative(2.79f, 2.79f)
        curveToRelative(0.2f, 0.2f, 0.51f, 0.2f, 0.71f, 0.0f)
        lineToRelative(2.79f, -2.79f)
        curveToRelative(0.31f, -0.31f, 0.09f, -0.85f, -0.36f, -0.85f)
        close()
      }
    }
    _systemUpdate = built
    return built
  }

private var _tableChart: ImageVector? = null

val Icons.Rounded.TableChart: ImageVector
  get() {
    _tableChart?.let { return it }
    val built = materialIcon(name = "Rounded.TableChart") {
      materialPath {
        moveTo(10.0f, 10.02f)
        horizontalLineToRelative(5.0f)
        lineTo(15.0f, 21.0f)
        horizontalLineToRelative(-5.0f)
        lineTo(10.0f, 10.02f)
        close()
        moveTo(17.0f, 21.0f)
        horizontalLineToRelative(3.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineToRelative(-9.0f)
        horizontalLineToRelative(-5.0f)
        verticalLineToRelative(11.0f)
        close()
        moveTo(20.0f, 3.0f)
        lineTo(5.0f, 3.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(3.0f)
        horizontalLineToRelative(19.0f)
        lineTo(22.0f, 5.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(3.0f, 19.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(3.0f)
        lineTo(8.0f, 10.0f)
        lineTo(3.0f, 10.0f)
        verticalLineToRelative(9.0f)
        close()
      }
    }
    _tableChart = built
    return built
  }

private var _taskAlt: ImageVector? = null

val Icons.Rounded.TaskAlt: ImageVector
  get() {
    _taskAlt?.let { return it }
    val built = materialIcon(name = "Rounded.TaskAlt") {
      materialPath {
        moveTo(21.29f, 5.89f)
        lineToRelative(-10.0f, 10.0f)
        curveToRelative(-0.39f, 0.39f, -1.02f, 0.39f, -1.41f, 0.0f)
        lineToRelative(-2.83f, -2.83f)
        curveToRelative(-0.39f, -0.39f, -0.39f, -1.02f, 0.0f, -1.41f)
        lineToRelative(0.0f, 0.0f)
        curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0.0f)
        lineToRelative(2.12f, 2.12f)
        lineToRelative(9.29f, -9.29f)
        curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0.0f)
        lineToRelative(0.0f, 0.0f)
        curveTo(21.68f, 4.87f, 21.68f, 5.5f, 21.29f, 5.89f)
        close()
        moveTo(15.77f, 2.74f)
        curveToRelative(-1.69f, -0.69f, -3.61f, -0.93f, -5.61f, -0.57f)
        curveTo(6.09f, 2.9f, 2.84f, 6.18f, 2.15f, 10.25f)
        curveTo(1.01f, 17.0f, 6.63f, 22.78f, 13.34f, 21.91f)
        curveToRelative(3.96f, -0.51f, 7.28f, -3.46f, 8.32f, -7.31f)
        curveToRelative(0.4f, -1.47f, 0.44f, -2.89f, 0.21f, -4.22f)
        curveToRelative(-0.13f, -0.8f, -1.12f, -1.11f, -1.7f, -0.54f)
        verticalLineToRelative(0.0f)
        curveToRelative(-0.23f, 0.23f, -0.33f, 0.57f, -0.27f, 0.89f)
        curveToRelative(0.22f, 1.33f, 0.12f, 2.75f, -0.52f, 4.26f)
        curveToRelative(-1.16f, 2.71f, -3.68f, 4.7f, -6.61f, 4.97f)
        curveToRelative(-5.1f, 0.47f, -9.33f, -3.85f, -8.7f, -8.98f)
        curveToRelative(0.43f, -3.54f, 3.28f, -6.42f, 6.81f, -6.91f)
        curveToRelative(1.73f, -0.24f, 3.37f, 0.09f, 4.77f, 0.81f)
        curveToRelative(0.39f, 0.2f, 0.86f, 0.13f, 1.17f, -0.18f)
        lineToRelative(0.0f, 0.0f)
        curveToRelative(0.48f, -0.48f, 0.36f, -1.29f, -0.24f, -1.6f)
        curveTo(16.31f, 2.98f, 16.04f, 2.85f, 15.77f, 2.74f)
        close()
      }
    }
    _taskAlt = built
    return built
  }

private var _textDecrease: ImageVector? = null

val Icons.Rounded.TextDecrease: ImageVector
  get() {
    _textDecrease?.let { return it }
    val built = materialIcon(name = "Rounded.TextDecrease") {
      materialPath {
        moveTo(2.61f, 19.0f)
        lineTo(2.61f, 19.0f)
        curveToRelative(0.48f, 0.0f, 0.91f, -0.3f, 1.06f, -0.75f)
        lineToRelative(1.01f, -2.83f)
        horizontalLineToRelative(5.65f)
        lineToRelative(0.99f, 2.82f)
        curveTo(11.48f, 18.7f, 11.91f, 19.0f, 12.39f, 19.0f)
        curveToRelative(0.79f, 0.0f, 1.33f, -0.79f, 1.05f, -1.52f)
        lineTo(9.19f, 6.17f)
        curveTo(8.93f, 5.47f, 8.25f, 5.0f, 7.5f, 5.0f)
        reflectiveCurveTo(6.07f, 5.47f, 5.81f, 6.17f)
        lineTo(1.56f, 17.48f)
        curveTo(1.28f, 18.21f, 1.83f, 19.0f, 2.61f, 19.0f)
        close()
        moveTo(7.44f, 7.6f)
        horizontalLineToRelative(0.12f)
        lineToRelative(2.03f, 5.79f)
        horizontalLineTo(5.41f)
        lineTo(7.44f, 7.6f)
        close()
        moveTo(15.0f, 12.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(6.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
        horizontalLineToRelative(-6.0f)
        curveTo(15.45f, 13.0f, 15.0f, 12.55f, 15.0f, 12.0f)
        close()
      }
    }
    _textDecrease = built
    return built
  }

private var _textFields: ImageVector? = null

val Icons.Rounded.TextFields: ImageVector
  get() {
    _textFields?.let { return it }
    val built = materialIcon(name = "Rounded.TextFields") {
      materialPath {
        moveTo(2.5f, 5.5f)
        curveTo(2.5f, 6.33f, 3.17f, 7.0f, 4.0f, 7.0f)
        horizontalLineToRelative(3.5f)
        verticalLineToRelative(10.5f)
        curveToRelative(0.0f, 0.83f, 0.67f, 1.5f, 1.5f, 1.5f)
        reflectiveCurveToRelative(1.5f, -0.67f, 1.5f, -1.5f)
        verticalLineTo(7.0f)
        horizontalLineTo(14.0f)
        curveToRelative(0.83f, 0.0f, 1.5f, -0.67f, 1.5f, -1.5f)
        reflectiveCurveTo(14.83f, 4.0f, 14.0f, 4.0f)
        horizontalLineTo(4.0f)
        curveToRelative(-0.83f, 0.0f, -1.5f, 0.67f, -1.5f, 1.5f)
        close()
        moveTo(20.0f, 9.0f)
        horizontalLineToRelative(-6.0f)
        curveToRelative(-0.83f, 0.0f, -1.5f, 0.67f, -1.5f, 1.5f)
        reflectiveCurveTo(13.17f, 12.0f, 14.0f, 12.0f)
        horizontalLineToRelative(1.5f)
        verticalLineToRelative(5.5f)
        curveToRelative(0.0f, 0.83f, 0.67f, 1.5f, 1.5f, 1.5f)
        reflectiveCurveToRelative(1.5f, -0.67f, 1.5f, -1.5f)
        verticalLineTo(12.0f)
        horizontalLineTo(20.0f)
        curveToRelative(0.83f, 0.0f, 1.5f, -0.67f, 1.5f, -1.5f)
        reflectiveCurveTo(20.83f, 9.0f, 20.0f, 9.0f)
        close()
      }
    }
    _textFields = built
    return built
  }

private var _textIncrease: ImageVector? = null

val Icons.Rounded.TextIncrease: ImageVector
  get() {
    _textIncrease?.let { return it }
    val built = materialIcon(name = "Rounded.TextIncrease") {
      materialPath {
        moveTo(2.61f, 19.0f)
        lineTo(2.61f, 19.0f)
        curveToRelative(0.48f, 0.0f, 0.91f, -0.3f, 1.06f, -0.75f)
        lineToRelative(1.01f, -2.83f)
        horizontalLineToRelative(5.65f)
        lineToRelative(0.99f, 2.82f)
        curveTo(11.48f, 18.7f, 11.91f, 19.0f, 12.39f, 19.0f)
        curveToRelative(0.79f, 0.0f, 1.33f, -0.79f, 1.05f, -1.52f)
        lineTo(9.19f, 6.17f)
        curveTo(8.93f, 5.47f, 8.25f, 5.0f, 7.5f, 5.0f)
        reflectiveCurveTo(6.07f, 5.47f, 5.81f, 6.17f)
        lineTo(1.56f, 17.48f)
        curveTo(1.28f, 18.21f, 1.83f, 19.0f, 2.61f, 19.0f)
        close()
        moveTo(7.44f, 7.6f)
        horizontalLineToRelative(0.12f)
        lineToRelative(2.03f, 5.79f)
        horizontalLineTo(5.41f)
        lineTo(7.44f, 7.6f)
        close()
        moveTo(15.0f, 12.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(2.0f)
        verticalLineTo(9.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        reflectiveCurveToRelative(1.0f, 0.45f, 1.0f, 1.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(2.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
        reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineToRelative(2.0f)
        curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
        reflectiveCurveToRelative(-1.0f, -0.45f, -1.0f, -1.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineToRelative(-2.0f)
        curveTo(15.45f, 13.0f, 15.0f, 12.55f, 15.0f, 12.0f)
        close()
      }
    }
    _textIncrease = built
    return built
  }

private var _tipsAndUpdates: ImageVector? = null

val Icons.Rounded.TipsAndUpdates: ImageVector
  get() {
    _tipsAndUpdates?.let { return it }
    val built = materialIcon(name = "Rounded.TipsAndUpdates") {
      materialPath {
        moveTo(7.0f, 20.0f)
        horizontalLineToRelative(4.0f)
        curveToRelative(0.0f, 1.1f, -0.9f, 2.0f, -2.0f, 2.0f)
        reflectiveCurveTo(7.0f, 21.1f, 7.0f, 20.0f)
        close()
        moveTo(5.0f, 18.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(6.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineTo(6.0f)
        curveTo(5.45f, 17.0f, 5.0f, 17.45f, 5.0f, 18.0f)
        close()
        moveTo(16.5f, 9.5f)
        curveToRelative(0.0f, 3.82f, -2.66f, 5.86f, -3.77f, 6.5f)
        horizontalLineTo(5.27f)
        curveTo(4.16f, 15.36f, 1.5f, 13.32f, 1.5f, 9.5f)
        curveTo(1.5f, 5.36f, 4.86f, 2.0f, 9.0f, 2.0f)
        reflectiveCurveTo(16.5f, 5.36f, 16.5f, 9.5f)
        close()
        moveTo(21.37f, 7.37f)
        lineTo(20.0f, 8.0f)
        lineToRelative(1.37f, 0.63f)
        lineTo(22.0f, 10.0f)
        lineToRelative(0.63f, -1.37f)
        lineTo(24.0f, 8.0f)
        lineToRelative(-1.37f, -0.63f)
        lineTo(22.0f, 6.0f)
        lineTo(21.37f, 7.37f)
        close()
        moveTo(19.0f, 6.0f)
        lineToRelative(0.94f, -2.06f)
        lineTo(22.0f, 3.0f)
        lineToRelative(-2.06f, -0.94f)
        lineTo(19.0f, 0.0f)
        lineToRelative(-0.94f, 2.06f)
        lineTo(16.0f, 3.0f)
        lineToRelative(2.06f, 0.94f)
        lineTo(19.0f, 6.0f)
        close()
      }
    }
    _tipsAndUpdates = built
    return built
  }

private var _translate: ImageVector? = null

val Icons.Rounded.Translate: ImageVector
  get() {
    _translate?.let { return it }
    val built = materialIcon(name = "Rounded.Translate") {
      materialPath {
        moveTo(12.65f, 15.67f)
        curveToRelative(0.14f, -0.36f, 0.05f, -0.77f, -0.23f, -1.05f)
        lineToRelative(-2.09f, -2.06f)
        lineToRelative(0.03f, -0.03f)
        curveToRelative(1.74f, -1.94f, 2.98f, -4.17f, 3.71f, -6.53f)
        horizontalLineToRelative(1.94f)
        curveToRelative(0.54f, 0.0f, 0.99f, -0.45f, 0.99f, -0.99f)
        verticalLineToRelative(-0.02f)
        curveToRelative(0.0f, -0.54f, -0.45f, -0.99f, -0.99f, -0.99f)
        lineTo(10.0f, 4.0f)
        lineTo(10.0f, 3.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(1.0f)
        lineTo(1.99f, 4.0f)
        curveToRelative(-0.54f, 0.0f, -0.99f, 0.45f, -0.99f, 0.99f)
        curveToRelative(0.0f, 0.55f, 0.45f, 0.99f, 0.99f, 0.99f)
        horizontalLineToRelative(10.18f)
        curveTo(11.5f, 7.92f, 10.44f, 9.75f, 9.0f, 11.35f)
        curveToRelative(-0.81f, -0.89f, -1.49f, -1.86f, -2.06f, -2.88f)
        curveToRelative(-0.16f, -0.29f, -0.45f, -0.47f, -0.78f, -0.47f)
        curveToRelative(-0.69f, 0.0f, -1.13f, 0.75f, -0.79f, 1.35f)
        curveToRelative(0.63f, 1.13f, 1.4f, 2.21f, 2.3f, 3.21f)
        lineTo(3.3f, 16.87f)
        curveToRelative(-0.4f, 0.39f, -0.4f, 1.03f, 0.0f, 1.42f)
        curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.42f, 0.0f)
        lineTo(9.0f, 14.0f)
        lineToRelative(2.02f, 2.02f)
        curveToRelative(0.51f, 0.51f, 1.38f, 0.32f, 1.63f, -0.35f)
        close()
        moveTo(17.5f, 10.0f)
        curveToRelative(-0.6f, 0.0f, -1.14f, 0.37f, -1.35f, 0.94f)
        lineToRelative(-3.67f, 9.8f)
        curveToRelative(-0.24f, 0.61f, 0.22f, 1.26f, 0.87f, 1.26f)
        curveToRelative(0.39f, 0.0f, 0.74f, -0.24f, 0.88f, -0.61f)
        lineToRelative(0.89f, -2.39f)
        horizontalLineToRelative(4.75f)
        lineToRelative(0.9f, 2.39f)
        curveToRelative(0.14f, 0.36f, 0.49f, 0.61f, 0.88f, 0.61f)
        curveToRelative(0.65f, 0.0f, 1.11f, -0.65f, 0.88f, -1.26f)
        lineToRelative(-3.67f, -9.8f)
        curveToRelative(-0.22f, -0.57f, -0.76f, -0.94f, -1.36f, -0.94f)
        close()
        moveTo(15.88f, 17.0f)
        lineToRelative(1.62f, -4.33f)
        lineTo(19.12f, 17.0f)
        horizontalLineToRelative(-3.24f)
        close()
      }
    }
    _translate = built
    return built
  }

private var _trendingUp: ImageVector? = null

val Icons.Rounded.TrendingUp: ImageVector
  get() {
    _trendingUp?.let { return it }
    val built = materialIcon(name = "Rounded.TrendingUp") {
      materialPath {
        moveTo(16.85f, 6.85f)
        lineToRelative(1.44f, 1.44f)
        lineToRelative(-4.88f, 4.88f)
        lineToRelative(-3.29f, -3.29f)
        curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
        lineToRelative(-6.0f, 6.01f)
        curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
        curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
        lineTo(9.41f, 12.0f)
        lineToRelative(3.29f, 3.29f)
        curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
        lineToRelative(5.59f, -5.58f)
        lineToRelative(1.44f, 1.44f)
        curveToRelative(0.31f, 0.31f, 0.85f, 0.09f, 0.85f, -0.35f)
        verticalLineTo(6.5f)
        curveToRelative(0.01f, -0.28f, -0.21f, -0.5f, -0.49f, -0.5f)
        horizontalLineToRelative(-4.29f)
        curveToRelative(-0.45f, 0.0f, -0.67f, 0.54f, -0.36f, 0.85f)
        close()
      }
    }
    _trendingUp = built
    return built
  }

private var _tune: ImageVector? = null

val Icons.Rounded.Tune: ImageVector
  get() {
    _tune?.let { return it }
    val built = materialIcon(name = "Rounded.Tune") {
      materialPath {
        moveTo(3.0f, 18.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(5.0f)
        verticalLineToRelative(-2.0f)
        lineTo(4.0f, 17.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        close()
        moveTo(3.0f, 6.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(9.0f)
        lineTo(13.0f, 5.0f)
        lineTo(4.0f, 5.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        close()
        moveTo(13.0f, 20.0f)
        verticalLineToRelative(-1.0f)
        horizontalLineToRelative(7.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineToRelative(-7.0f)
        verticalLineToRelative(-1.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(4.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
        close()
        moveTo(7.0f, 10.0f)
        verticalLineToRelative(1.0f)
        lineTo(4.0f, 11.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(3.0f)
        verticalLineToRelative(1.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineToRelative(-4.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
        close()
        moveTo(21.0f, 12.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineToRelative(-9.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(9.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        close()
        moveTo(16.0f, 9.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        lineTo(17.0f, 7.0f)
        horizontalLineToRelative(3.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineToRelative(-3.0f)
        lineTo(17.0f, 4.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(4.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        close()
      }
    }
    _tune = built
    return built
  }

private var _upgrade: ImageVector? = null

val Icons.Rounded.Upgrade: ImageVector
  get() {
    _upgrade?.let { return it }
    val built = materialIcon(name = "Rounded.Upgrade") {
      materialPath {
        moveTo(16.0f, 19.0f)
        lineTo(16.0f, 19.0f)
        curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
        horizontalLineTo(9.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        verticalLineToRelative(0.0f)
        curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
        horizontalLineToRelative(6.0f)
        curveTo(15.55f, 18.0f, 16.0f, 18.45f, 16.0f, 19.0f)
        close()
        moveTo(11.0f, 7.99f)
        verticalLineTo(15.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(0.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineTo(7.99f)
        horizontalLineToRelative(1.79f)
        curveToRelative(0.45f, 0.0f, 0.67f, -0.54f, 0.35f, -0.85f)
        lineToRelative(-2.79f, -2.78f)
        curveToRelative(-0.2f, -0.19f, -0.51f, -0.19f, -0.71f, 0.0f)
        lineTo(8.86f, 7.14f)
        curveTo(8.54f, 7.45f, 8.76f, 7.99f, 9.21f, 7.99f)
        horizontalLineTo(11.0f)
        close()
      }
    }
    _upgrade = built
    return built
  }

private var _uploadFile: ImageVector? = null

val Icons.Rounded.UploadFile: ImageVector
  get() {
    _uploadFile?.let { return it }
    val built = materialIcon(name = "Rounded.UploadFile") {
      materialPath {
        moveTo(19.41f, 7.41f)
        lineToRelative(-4.83f, -4.83f)
        curveTo(14.21f, 2.21f, 13.7f, 2.0f, 13.17f, 2.0f)
        horizontalLineTo(6.0f)
        curveTo(4.9f, 2.0f, 4.01f, 2.9f, 4.01f, 4.0f)
        lineTo(4.0f, 20.0f)
        curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 1.99f, 2.0f)
        horizontalLineTo(18.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineTo(8.83f)
        curveTo(20.0f, 8.3f, 19.79f, 7.79f, 19.41f, 7.41f)
        close()
        moveTo(14.8f, 15.0f)
        horizontalLineTo(13.0f)
        verticalLineToRelative(3.0f)
        curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
        reflectiveCurveToRelative(-1.0f, -0.45f, -1.0f, -1.0f)
        verticalLineToRelative(-3.0f)
        horizontalLineTo(9.21f)
        curveToRelative(-0.45f, 0.0f, -0.67f, -0.54f, -0.35f, -0.85f)
        lineToRelative(2.8f, -2.79f)
        curveToRelative(0.2f, -0.19f, 0.51f, -0.19f, 0.71f, 0.0f)
        lineToRelative(2.79f, 2.79f)
        curveTo(15.46f, 14.46f, 15.24f, 15.0f, 14.8f, 15.0f)
        close()
        moveTo(14.0f, 9.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        verticalLineTo(3.5f)
        lineTo(18.5f, 9.0f)
        horizontalLineTo(14.0f)
        close()
      }
    }
    _uploadFile = built
    return built
  }

private var _verified: ImageVector? = null

val Icons.Rounded.Verified: ImageVector
  get() {
    _verified?.let { return it }
    val built = materialIcon(name = "Rounded.Verified") {
      materialPath {
        moveTo(23.0f, 12.0f)
        lineToRelative(-2.44f, -2.79f)
        lineToRelative(0.34f, -3.69f)
        lineToRelative(-3.61f, -0.82f)
        lineTo(15.4f, 1.5f)
        lineTo(12.0f, 2.96f)
        lineTo(8.6f, 1.5f)
        lineTo(6.71f, 4.69f)
        lineTo(3.1f, 5.5f)
        lineTo(3.44f, 9.2f)
        lineTo(1.0f, 12.0f)
        lineToRelative(2.44f, 2.79f)
        lineToRelative(-0.34f, 3.7f)
        lineToRelative(3.61f, 0.82f)
        lineTo(8.6f, 22.5f)
        lineToRelative(3.4f, -1.47f)
        lineToRelative(3.4f, 1.46f)
        lineToRelative(1.89f, -3.19f)
        lineToRelative(3.61f, -0.82f)
        lineToRelative(-0.34f, -3.69f)
        lineTo(23.0f, 12.0f)
        close()
        moveTo(9.38f, 16.01f)
        lineTo(7.0f, 13.61f)
        curveToRelative(-0.39f, -0.39f, -0.39f, -1.02f, 0.0f, -1.41f)
        lineToRelative(0.07f, -0.07f)
        curveToRelative(0.39f, -0.39f, 1.03f, -0.39f, 1.42f, 0.0f)
        lineToRelative(1.61f, 1.62f)
        lineToRelative(5.15f, -5.16f)
        curveToRelative(0.39f, -0.39f, 1.03f, -0.39f, 1.42f, 0.0f)
        lineToRelative(0.07f, 0.07f)
        curveToRelative(0.39f, 0.39f, 0.39f, 1.02f, 0.0f, 1.41f)
        lineToRelative(-5.92f, 5.94f)
        curveTo(10.41f, 16.4f, 9.78f, 16.4f, 9.38f, 16.01f)
        close()
      }
    }
    _verified = built
    return built
  }

private var _verifiedUser: ImageVector? = null

val Icons.Rounded.VerifiedUser: ImageVector
  get() {
    _verifiedUser?.let { return it }
    val built = materialIcon(name = "Rounded.VerifiedUser") {
      materialPath {
        moveTo(11.19f, 1.36f)
        lineToRelative(-7.0f, 3.11f)
        curveTo(3.47f, 4.79f, 3.0f, 5.51f, 3.0f, 6.3f)
        lineTo(3.0f, 11.0f)
        curveToRelative(0.0f, 5.55f, 3.84f, 10.74f, 9.0f, 12.0f)
        curveToRelative(5.16f, -1.26f, 9.0f, -6.45f, 9.0f, -12.0f)
        lineTo(21.0f, 6.3f)
        curveToRelative(0.0f, -0.79f, -0.47f, -1.51f, -1.19f, -1.83f)
        lineToRelative(-7.0f, -3.11f)
        curveToRelative(-0.51f, -0.23f, -1.11f, -0.23f, -1.62f, 0.0f)
        close()
        moveTo(9.29f, 16.29f)
        lineTo(6.7f, 13.7f)
        curveToRelative(-0.39f, -0.39f, -0.39f, -1.02f, 0.0f, -1.41f)
        curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0.0f)
        lineTo(10.0f, 14.17f)
        lineToRelative(5.88f, -5.88f)
        curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0.0f)
        curveToRelative(0.39f, 0.39f, 0.39f, 1.02f, 0.0f, 1.41f)
        lineToRelative(-6.59f, 6.59f)
        curveToRelative(-0.38f, 0.39f, -1.02f, 0.39f, -1.41f, 0.0f)
        close()
      }
    }
    _verifiedUser = built
    return built
  }

private var _viewDay: ImageVector? = null

val Icons.Rounded.ViewDay: ImageVector
  get() {
    _viewDay?.let { return it }
    val built = materialIcon(name = "Rounded.ViewDay") {
      materialPath {
        moveTo(3.0f, 21.0f)
        horizontalLineToRelative(17.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineToRelative(-1.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineTo(3.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(1.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        close()
        moveTo(20.0f, 8.0f)
        horizontalLineTo(3.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        verticalLineToRelative(6.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(17.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineTo(9.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        close()
        moveTo(2.0f, 4.0f)
        verticalLineToRelative(1.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        horizontalLineToRelative(17.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineTo(4.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineTo(3.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        close()
      }
    }
    _viewDay = built
    return built
  }

private var _visibility: ImageVector? = null

val Icons.Rounded.Visibility: ImageVector
  get() {
    _visibility?.let { return it }
    val built = materialIcon(name = "Rounded.Visibility") {
      materialPath {
        moveTo(12.0f, 4.0f)
        curveTo(7.0f, 4.0f, 2.73f, 7.11f, 1.0f, 11.5f)
        curveTo(2.73f, 15.89f, 7.0f, 19.0f, 12.0f, 19.0f)
        reflectiveCurveToRelative(9.27f, -3.11f, 11.0f, -7.5f)
        curveTo(21.27f, 7.11f, 17.0f, 4.0f, 12.0f, 4.0f)
        close()
        moveTo(12.0f, 16.5f)
        curveToRelative(-2.76f, 0.0f, -5.0f, -2.24f, -5.0f, -5.0f)
        reflectiveCurveToRelative(2.24f, -5.0f, 5.0f, -5.0f)
        reflectiveCurveToRelative(5.0f, 2.24f, 5.0f, 5.0f)
        reflectiveCurveToRelative(-2.24f, 5.0f, -5.0f, 5.0f)
        close()
        moveTo(12.0f, 8.5f)
        curveToRelative(-1.66f, 0.0f, -3.0f, 1.34f, -3.0f, 3.0f)
        reflectiveCurveToRelative(1.34f, 3.0f, 3.0f, 3.0f)
        reflectiveCurveToRelative(3.0f, -1.34f, 3.0f, -3.0f)
        reflectiveCurveToRelative(-1.34f, -3.0f, -3.0f, -3.0f)
        close()
      }
    }
    _visibility = built
    return built
  }

private var _warningAmber: ImageVector? = null

val Icons.Rounded.WarningAmber: ImageVector
  get() {
    _warningAmber?.let { return it }
    val built = materialIcon(name = "Rounded.WarningAmber") {
      materialPath {
        moveTo(12.0f, 5.99f)
        lineTo(19.53f, 19.0f)
        lineTo(4.47f, 19.0f)
        lineTo(12.0f, 5.99f)
        moveTo(2.74f, 18.0f)
        curveToRelative(-0.77f, 1.33f, 0.19f, 3.0f, 1.73f, 3.0f)
        horizontalLineToRelative(15.06f)
        curveToRelative(1.54f, 0.0f, 2.5f, -1.67f, 1.73f, -3.0f)
        lineTo(13.73f, 4.99f)
        curveToRelative(-0.77f, -1.33f, -2.69f, -1.33f, -3.46f, 0.0f)
        lineTo(2.74f, 18.0f)
        close()
        moveTo(11.0f, 11.0f)
        verticalLineToRelative(2.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineToRelative(-2.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
        close()
        moveTo(11.0f, 16.0f)
        horizontalLineToRelative(2.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(-2.0f)
        close()
      }
    }
    _warningAmber = built
    return built
  }

private var _wifiOff: ImageVector? = null

val Icons.Rounded.WifiOff: ImageVector
  get() {
    _wifiOff?.let { return it }
    val built = materialIcon(name = "Rounded.WifiOff") {
      materialPath {
        moveTo(20.06f, 10.14f)
        curveToRelative(0.56f, 0.46f, 1.38f, 0.42f, 1.89f, -0.09f)
        curveToRelative(0.59f, -0.59f, 0.55f, -1.57f, -0.1f, -2.1f)
        curveToRelative(-3.59f, -2.94f, -8.2f, -4.03f, -12.55f, -3.26f)
        lineToRelative(2.59f, 2.59f)
        curveToRelative(2.89f, -0.03f, 5.8f, 0.92f, 8.17f, 2.86f)
        close()
        moveTo(17.79f, 11.97f)
        curveToRelative(-0.78f, -0.57f, -1.63f, -1.0f, -2.52f, -1.3f)
        lineToRelative(2.95f, 2.95f)
        curveToRelative(0.24f, -0.58f, 0.1f, -1.27f, -0.43f, -1.65f)
        close()
        moveTo(13.95f, 16.23f)
        curveToRelative(-1.22f, -0.63f, -2.68f, -0.63f, -3.91f, 0.0f)
        curveToRelative(-0.59f, 0.31f, -0.7f, 1.12f, -0.23f, 1.59f)
        lineToRelative(1.47f, 1.47f)
        curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
        lineToRelative(1.47f, -1.47f)
        curveToRelative(0.49f, -0.47f, 0.39f, -1.28f, -0.21f, -1.59f)
        close()
        moveTo(19.68f, 17.9f)
        lineTo(4.12f, 2.34f)
        curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
        curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
        lineTo(5.05f, 6.1f)
        curveToRelative(-1.01f, 0.5f, -1.99f, 1.11f, -2.89f, 1.85f)
        curveToRelative(-0.65f, 0.53f, -0.69f, 1.51f, -0.1f, 2.1f)
        curveToRelative(0.51f, 0.51f, 1.32f, 0.56f, 1.87f, 0.1f)
        curveToRelative(1.0f, -0.82f, 2.1f, -1.46f, 3.25f, -1.93f)
        lineToRelative(2.23f, 2.23f)
        curveToRelative(-1.13f, 0.3f, -2.21f, 0.8f, -3.19f, 1.51f)
        curveToRelative(-0.69f, 0.5f, -0.73f, 1.51f, -0.13f, 2.11f)
        lineToRelative(0.01f, 0.01f)
        curveToRelative(0.49f, 0.49f, 1.26f, 0.54f, 1.83f, 0.13f)
        curveToRelative(1.19f, -0.84f, 2.58f, -1.26f, 3.97f, -1.29f)
        lineToRelative(6.37f, 6.37f)
        curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
        curveToRelative(0.39f, -0.37f, 0.39f, -1.0f, 0.0f, -1.39f)
        close()
      }
    }
    _wifiOff = built
    return built
  }

private var _workspacePremium: ImageVector? = null

val Icons.Rounded.WorkspacePremium: ImageVector
  get() {
    _workspacePremium?.let { return it }
    val built = materialIcon(name = "Rounded.WorkspacePremium") {
      materialPath {
        moveTo(10.92f, 12.75f)
        lineTo(12.0f, 11.93f)
        lineToRelative(1.07f, 0.81f)
        curveToRelative(0.39f, 0.29f, 0.92f, -0.08f, 0.78f, -0.55f)
        lineToRelative(-0.42f, -1.36f)
        lineToRelative(1.2f, -0.95f)
        curveTo(15.0f, 9.6f, 14.79f, 9.0f, 14.31f, 9.0f)
        horizontalLineToRelative(-1.4f)
        lineToRelative(-0.43f, -1.34f)
        curveToRelative(-0.15f, -0.46f, -0.8f, -0.46f, -0.95f, 0.0f)
        lineTo(11.09f, 9.0f)
        horizontalLineTo(9.68f)
        curveTo(9.21f, 9.0f, 9.0f, 9.6f, 9.37f, 9.89f)
        lineToRelative(1.19f, 0.95f)
        lineToRelative(-0.42f, 1.36f)
        curveTo(10.0f, 12.67f, 10.53f, 13.04f, 10.92f, 12.75f)
        close()
        moveTo(6.0f, 21.61f)
        curveToRelative(0.0f, 0.68f, 0.67f, 1.16f, 1.32f, 0.95f)
        lineTo(12.0f, 21.0f)
        lineToRelative(4.68f, 1.56f)
        curveTo(17.33f, 22.78f, 18.0f, 22.3f, 18.0f, 21.61f)
        verticalLineToRelative(-6.33f)
        curveToRelative(1.24f, -1.41f, 2.0f, -3.25f, 2.0f, -5.28f)
        curveToRelative(0.0f, -4.42f, -3.58f, -8.0f, -8.0f, -8.0f)
        reflectiveCurveToRelative(-8.0f, 3.58f, -8.0f, 8.0f)
        curveToRelative(0.0f, 2.03f, 0.76f, 3.87f, 2.0f, 5.28f)
        verticalLineTo(21.61f)
        close()
        moveTo(12.0f, 4.0f)
        curveToRelative(3.31f, 0.0f, 6.0f, 2.69f, 6.0f, 6.0f)
        reflectiveCurveToRelative(-2.69f, 6.0f, -6.0f, 6.0f)
        reflectiveCurveToRelative(-6.0f, -2.69f, -6.0f, -6.0f)
        reflectiveCurveTo(8.69f, 4.0f, 12.0f, 4.0f)
        close()
      }
    }
    _workspacePremium = built
    return built
  }

private var _zoomIn: ImageVector? = null

val Icons.Rounded.ZoomIn: ImageVector
  get() {
    _zoomIn?.let { return it }
    val built = materialIcon(name = "Rounded.ZoomIn") {
      materialPath {
        moveTo(15.5f, 14.0f)
        horizontalLineToRelative(-0.79f)
        lineToRelative(-0.28f, -0.27f)
        curveToRelative(1.2f, -1.4f, 1.82f, -3.31f, 1.48f, -5.34f)
        curveToRelative(-0.47f, -2.78f, -2.79f, -5.0f, -5.59f, -5.34f)
        curveToRelative(-4.23f, -0.52f, -7.78f, 3.04f, -7.27f, 7.27f)
        curveToRelative(0.34f, 2.8f, 2.56f, 5.12f, 5.34f, 5.59f)
        curveToRelative(2.03f, 0.34f, 3.94f, -0.28f, 5.34f, -1.48f)
        lineToRelative(0.27f, 0.28f)
        verticalLineToRelative(0.79f)
        lineToRelative(4.26f, 4.25f)
        curveToRelative(0.41f, 0.41f, 1.07f, 0.41f, 1.48f, 0.0f)
        lineToRelative(0.01f, -0.01f)
        curveToRelative(0.41f, -0.41f, 0.41f, -1.07f, 0.0f, -1.48f)
        lineTo(15.5f, 14.0f)
        close()
        moveTo(9.5f, 14.0f)
        curveTo(7.01f, 14.0f, 5.0f, 11.99f, 5.0f, 9.5f)
        reflectiveCurveTo(7.01f, 5.0f, 9.5f, 5.0f)
        reflectiveCurveTo(14.0f, 7.01f, 14.0f, 9.5f)
        reflectiveCurveTo(11.99f, 14.0f, 9.5f, 14.0f)
        close()
        moveTo(9.5f, 7.0f)
        curveToRelative(-0.28f, 0.0f, -0.5f, 0.22f, -0.5f, 0.5f)
        lineTo(9.0f, 9.0f)
        lineTo(7.5f, 9.0f)
        curveToRelative(-0.28f, 0.0f, -0.5f, 0.22f, -0.5f, 0.5f)
        reflectiveCurveToRelative(0.22f, 0.5f, 0.5f, 0.5f)
        lineTo(9.0f, 10.0f)
        verticalLineToRelative(1.5f)
        curveToRelative(0.0f, 0.28f, 0.22f, 0.5f, 0.5f, 0.5f)
        reflectiveCurveToRelative(0.5f, -0.22f, 0.5f, -0.5f)
        lineTo(10.0f, 10.0f)
        horizontalLineToRelative(1.5f)
        curveToRelative(0.28f, 0.0f, 0.5f, -0.22f, 0.5f, -0.5f)
        reflectiveCurveToRelative(-0.22f, -0.5f, -0.5f, -0.5f)
        lineTo(10.0f, 9.0f)
        lineTo(10.0f, 7.5f)
        curveToRelative(0.0f, -0.28f, -0.22f, -0.5f, -0.5f, -0.5f)
        close()
      }
    }
    _zoomIn = built
    return built
  }

private var _zoomOut: ImageVector? = null

val Icons.Rounded.ZoomOut: ImageVector
  get() {
    _zoomOut?.let { return it }
    val built = materialIcon(name = "Rounded.ZoomOut") {
      materialPath {
        moveTo(15.5f, 14.0f)
        horizontalLineToRelative(-0.79f)
        lineToRelative(-0.28f, -0.27f)
        curveToRelative(1.2f, -1.4f, 1.82f, -3.31f, 1.48f, -5.34f)
        curveToRelative(-0.47f, -2.78f, -2.79f, -5.0f, -5.59f, -5.34f)
        curveToRelative(-4.23f, -0.52f, -7.79f, 3.04f, -7.27f, 7.27f)
        curveToRelative(0.34f, 2.8f, 2.56f, 5.12f, 5.34f, 5.59f)
        curveToRelative(2.03f, 0.34f, 3.94f, -0.28f, 5.34f, -1.48f)
        lineToRelative(0.27f, 0.28f)
        verticalLineToRelative(0.79f)
        lineToRelative(4.26f, 4.25f)
        curveToRelative(0.41f, 0.41f, 1.07f, 0.41f, 1.48f, 0.0f)
        lineToRelative(0.01f, -0.01f)
        curveToRelative(0.41f, -0.41f, 0.41f, -1.07f, 0.0f, -1.48f)
        lineTo(15.5f, 14.0f)
        close()
        moveTo(9.5f, 14.0f)
        curveTo(7.01f, 14.0f, 5.0f, 11.99f, 5.0f, 9.5f)
        reflectiveCurveTo(7.01f, 5.0f, 9.5f, 5.0f)
        reflectiveCurveTo(14.0f, 7.01f, 14.0f, 9.5f)
        reflectiveCurveTo(11.99f, 14.0f, 9.5f, 14.0f)
        close()
        moveTo(7.5f, 9.0f)
        horizontalLineToRelative(4.0f)
        curveToRelative(0.28f, 0.0f, 0.5f, 0.22f, 0.5f, 0.5f)
        reflectiveCurveToRelative(-0.22f, 0.5f, -0.5f, 0.5f)
        horizontalLineToRelative(-4.0f)
        curveToRelative(-0.28f, 0.0f, -0.5f, -0.22f, -0.5f, -0.5f)
        reflectiveCurveToRelative(0.22f, -0.5f, 0.5f, -0.5f)
        close()
      }
    }
    _zoomOut = built
    return built
  }

