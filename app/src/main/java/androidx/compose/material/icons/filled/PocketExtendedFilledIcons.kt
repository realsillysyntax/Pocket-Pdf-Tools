@file:Suppress("UnusedReceiverParameter")

package androidx.compose.material.icons.filled

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.vector.ImageVector

private var _autoAwesome: ImageVector? = null

val Icons.Filled.AutoAwesome: ImageVector
  get() {
    _autoAwesome?.let { return it }
    val built = materialIcon(name = "Filled.AutoAwesome") {
      materialPath {
        moveTo(19.0f, 9.0f)
        lineToRelative(1.25f, -2.75f)
        lineTo(23.0f, 5.0f)
        lineToRelative(-2.75f, -1.25f)
        lineTo(19.0f, 1.0f)
        lineToRelative(-1.25f, 2.75f)
        lineTo(15.0f, 5.0f)
        lineToRelative(2.75f, 1.25f)
        lineTo(19.0f, 9.0f)
        close()
        moveTo(11.5f, 9.5f)
        lineTo(9.0f, 4.0f)
        lineTo(6.5f, 9.5f)
        lineTo(1.0f, 12.0f)
        lineToRelative(5.5f, 2.5f)
        lineTo(9.0f, 20.0f)
        lineToRelative(2.5f, -5.5f)
        lineTo(17.0f, 12.0f)
        lineToRelative(-5.5f, -2.5f)
        close()
        moveTo(19.0f, 15.0f)
        lineToRelative(-1.25f, 2.75f)
        lineTo(15.0f, 19.0f)
        lineToRelative(2.75f, 1.25f)
        lineTo(19.0f, 23.0f)
        lineToRelative(1.25f, -2.75f)
        lineTo(23.0f, 19.0f)
        lineToRelative(-2.75f, -1.25f)
        lineTo(19.0f, 15.0f)
        close()
      }
    }
    _autoAwesome = built
    return built
  }

private var _autoStories: ImageVector? = null

val Icons.Filled.AutoStories: ImageVector
  get() {
    _autoStories?.let { return it }
    val built = materialIcon(name = "Filled.AutoStories") {
      materialPath {
        moveTo(19.0f, 1.0f)
        lineToRelative(-5.0f, 5.0f)
        verticalLineToRelative(11.0f)
        lineToRelative(5.0f, -4.5f)
        lineTo(19.0f, 1.0f)
        close()
        moveTo(1.0f, 6.0f)
        verticalLineToRelative(14.65f)
        curveToRelative(0.0f, 0.25f, 0.25f, 0.5f, 0.5f, 0.5f)
        curveToRelative(0.1f, 0.0f, 0.15f, -0.05f, 0.25f, -0.05f)
        curveTo(3.1f, 20.45f, 5.05f, 20.0f, 6.5f, 20.0f)
        curveToRelative(1.95f, 0.0f, 4.05f, 0.4f, 5.5f, 1.5f)
        lineTo(12.0f, 6.0f)
        curveToRelative(-1.45f, -1.1f, -3.55f, -1.5f, -5.5f, -1.5f)
        reflectiveCurveTo(2.45f, 4.9f, 1.0f, 6.0f)
        close()
        moveTo(23.0f, 19.5f)
        lineTo(23.0f, 6.0f)
        curveToRelative(-0.6f, -0.45f, -1.25f, -0.75f, -2.0f, -1.0f)
        verticalLineToRelative(13.5f)
        curveToRelative(-1.1f, -0.35f, -2.3f, -0.5f, -3.5f, -0.5f)
        curveToRelative(-1.7f, 0.0f, -4.15f, 0.65f, -5.5f, 1.5f)
        verticalLineToRelative(2.0f)
        curveToRelative(1.35f, -0.85f, 3.8f, -1.5f, 5.5f, -1.5f)
        curveToRelative(1.65f, 0.0f, 3.35f, 0.3f, 4.75f, 1.05f)
        curveToRelative(0.1f, 0.05f, 0.15f, 0.05f, 0.25f, 0.05f)
        curveToRelative(0.25f, 0.0f, 0.5f, -0.25f, 0.5f, -0.5f)
        verticalLineToRelative(-1.1f)
        close()
      }
    }
    _autoStories = built
    return built
  }

private var _badge: ImageVector? = null

val Icons.Filled.Badge: ImageVector
  get() {
    _badge?.let { return it }
    val built = materialIcon(name = "Filled.Badge") {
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
        reflectiveCurveTo(9.83f, 15.0f, 9.0f, 15.0f)
        reflectiveCurveToRelative(-1.5f, -0.67f, -1.5f, -1.5f)
        reflectiveCurveTo(8.17f, 12.0f, 9.0f, 12.0f)
        close()
        moveTo(12.0f, 18.0f)
        horizontalLineTo(6.0f)
        verticalLineToRelative(-0.75f)
        curveToRelative(0.0f, -1.0f, 2.0f, -1.5f, 3.0f, -1.5f)
        reflectiveCurveToRelative(3.0f, 0.5f, 3.0f, 1.5f)
        verticalLineTo(18.0f)
        close()
        moveTo(13.0f, 9.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineTo(4.0f)
        horizontalLineToRelative(2.0f)
        verticalLineTo(9.0f)
        close()
        moveTo(18.0f, 16.5f)
        horizontalLineToRelative(-4.0f)
        verticalLineTo(15.0f)
        horizontalLineToRelative(4.0f)
        verticalLineTo(16.5f)
        close()
        moveTo(18.0f, 13.5f)
        horizontalLineToRelative(-4.0f)
        verticalLineTo(12.0f)
        horizontalLineToRelative(4.0f)
        verticalLineTo(13.5f)
        close()
      }
    }
    _badge = built
    return built
  }

private var _cameraAlt: ImageVector? = null

val Icons.Filled.CameraAlt: ImageVector
  get() {
    _cameraAlt?.let { return it }
    val built = materialIcon(name = "Filled.CameraAlt") {
      materialPath {
        moveTo(12.0f, 12.0f)
        moveToRelative(-3.2f, 0.0f)
        arcToRelative(3.2f, 3.2f, 0.0f, true, true, 6.4f, 0.0f)
        arcToRelative(3.2f, 3.2f, 0.0f, true, true, -6.4f, 0.0f)
      }
      materialPath {
        moveTo(9.0f, 2.0f)
        lineTo(7.17f, 4.0f)
        lineTo(4.0f, 4.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(12.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(16.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(22.0f, 6.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        horizontalLineToRelative(-3.17f)
        lineTo(15.0f, 2.0f)
        lineTo(9.0f, 2.0f)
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

private var _cloudDone: ImageVector? = null

val Icons.Filled.CloudDone: ImageVector
  get() {
    _cloudDone?.let { return it }
    val built = materialIcon(name = "Filled.CloudDone") {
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
        moveTo(10.0f, 17.0f)
        lineToRelative(-3.5f, -3.5f)
        lineToRelative(1.41f, -1.41f)
        lineTo(10.0f, 14.17f)
        lineTo(15.18f, 9.0f)
        lineToRelative(1.41f, 1.41f)
        lineTo(10.0f, 17.0f)
        close()
      }
    }
    _cloudDone = built
    return built
  }

private var _cloudOff: ImageVector? = null

val Icons.Filled.CloudOff: ImageVector
  get() {
    _cloudOff?.let { return it }
    val built = materialIcon(name = "Filled.CloudOff") {
      materialPath {
        moveTo(19.35f, 10.04f)
        curveTo(18.67f, 6.59f, 15.64f, 4.0f, 12.0f, 4.0f)
        curveToRelative(-1.48f, 0.0f, -2.85f, 0.43f, -4.01f, 1.17f)
        lineToRelative(1.46f, 1.46f)
        curveTo(10.21f, 6.23f, 11.08f, 6.0f, 12.0f, 6.0f)
        curveToRelative(3.04f, 0.0f, 5.5f, 2.46f, 5.5f, 5.5f)
        verticalLineToRelative(0.5f)
        horizontalLineTo(19.0f)
        curveToRelative(1.66f, 0.0f, 3.0f, 1.34f, 3.0f, 3.0f)
        curveToRelative(0.0f, 1.13f, -0.64f, 2.11f, -1.56f, 2.62f)
        lineToRelative(1.45f, 1.45f)
        curveTo(23.16f, 18.16f, 24.0f, 16.68f, 24.0f, 15.0f)
        curveToRelative(0.0f, -2.64f, -2.05f, -4.78f, -4.65f, -4.96f)
        close()
        moveTo(3.0f, 5.27f)
        lineToRelative(2.75f, 2.74f)
        curveTo(2.56f, 8.15f, 0.0f, 10.77f, 0.0f, 14.0f)
        curveToRelative(0.0f, 3.31f, 2.69f, 6.0f, 6.0f, 6.0f)
        horizontalLineToRelative(11.73f)
        lineToRelative(2.0f, 2.0f)
        lineTo(21.0f, 20.73f)
        lineTo(4.27f, 4.0f)
        lineTo(3.0f, 5.27f)
        close()
        moveTo(7.73f, 10.0f)
        lineToRelative(8.0f, 8.0f)
        horizontalLineTo(6.0f)
        curveToRelative(-2.21f, 0.0f, -4.0f, -1.79f, -4.0f, -4.0f)
        reflectiveCurveToRelative(1.79f, -4.0f, 4.0f, -4.0f)
        horizontalLineToRelative(1.73f)
        close()
      }
    }
    _cloudOff = built
    return built
  }

private var _code: ImageVector? = null

val Icons.Filled.Code: ImageVector
  get() {
    _code?.let { return it }
    val built = materialIcon(name = "Filled.Code") {
      materialPath {
        moveTo(9.4f, 16.6f)
        lineTo(4.8f, 12.0f)
        lineToRelative(4.6f, -4.6f)
        lineTo(8.0f, 6.0f)
        lineToRelative(-6.0f, 6.0f)
        lineToRelative(6.0f, 6.0f)
        lineToRelative(1.4f, -1.4f)
        close()
        moveTo(14.6f, 16.6f)
        lineToRelative(4.6f, -4.6f)
        lineToRelative(-4.6f, -4.6f)
        lineTo(16.0f, 6.0f)
        lineToRelative(6.0f, 6.0f)
        lineToRelative(-6.0f, 6.0f)
        lineToRelative(-1.4f, -1.4f)
        close()
      }
    }
    _code = built
    return built
  }

private var _compress: ImageVector? = null

val Icons.Filled.Compress: ImageVector
  get() {
    _compress?.let { return it }
    val built = materialIcon(name = "Filled.Compress") {
      materialPath {
        moveTo(8.0f, 19.0f)
        horizontalLineToRelative(3.0f)
        verticalLineToRelative(3.0f)
        horizontalLineToRelative(2.0f)
        verticalLineToRelative(-3.0f)
        horizontalLineToRelative(3.0f)
        lineToRelative(-4.0f, -4.0f)
        lineToRelative(-4.0f, 4.0f)
        close()
        moveTo(16.0f, 4.0f)
        horizontalLineToRelative(-3.0f)
        lineTo(13.0f, 1.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineToRelative(3.0f)
        lineTo(8.0f, 4.0f)
        lineToRelative(4.0f, 4.0f)
        lineToRelative(4.0f, -4.0f)
        close()
        moveTo(4.0f, 9.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(16.0f)
        lineTo(20.0f, 9.0f)
        lineTo(4.0f, 9.0f)
        close()
      }
      materialPath {
        moveTo(4.0f, 12.0f)
        horizontalLineToRelative(16.0f)
        verticalLineToRelative(2.0f)
        horizontalLineTo(4.0f)
        close()
      }
    }
    _compress = built
    return built
  }

private var _contentCopy: ImageVector? = null

val Icons.Filled.ContentCopy: ImageVector
  get() {
    _contentCopy?.let { return it }
    val built = materialIcon(name = "Filled.ContentCopy") {
      materialPath {
        moveTo(16.0f, 1.0f)
        lineTo(4.0f, 1.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(14.0f)
        horizontalLineToRelative(2.0f)
        lineTo(4.0f, 3.0f)
        horizontalLineToRelative(12.0f)
        lineTo(16.0f, 1.0f)
        close()
        moveTo(19.0f, 5.0f)
        lineTo(8.0f, 5.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(14.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(11.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(21.0f, 7.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(19.0f, 21.0f)
        lineTo(8.0f, 21.0f)
        lineTo(8.0f, 7.0f)
        horizontalLineToRelative(11.0f)
        verticalLineToRelative(14.0f)
        close()
      }
    }
    _contentCopy = built
    return built
  }

private var _darkMode: ImageVector? = null

val Icons.Filled.DarkMode: ImageVector
  get() {
    _darkMode?.let { return it }
    val built = materialIcon(name = "Filled.DarkMode") {
      materialPath {
        moveTo(12.0f, 3.0f)
        curveToRelative(-4.97f, 0.0f, -9.0f, 4.03f, -9.0f, 9.0f)
        reflectiveCurveToRelative(4.03f, 9.0f, 9.0f, 9.0f)
        reflectiveCurveToRelative(9.0f, -4.03f, 9.0f, -9.0f)
        curveToRelative(0.0f, -0.46f, -0.04f, -0.92f, -0.1f, -1.36f)
        curveToRelative(-0.98f, 1.37f, -2.58f, 2.26f, -4.4f, 2.26f)
        curveToRelative(-2.98f, 0.0f, -5.4f, -2.42f, -5.4f, -5.4f)
        curveToRelative(0.0f, -1.81f, 0.89f, -3.42f, 2.26f, -4.4f)
        curveTo(12.92f, 3.04f, 12.46f, 3.0f, 12.0f, 3.0f)
        lineTo(12.0f, 3.0f)
        close()
      }
    }
    _darkMode = built
    return built
  }

private var _description: ImageVector? = null

val Icons.Filled.Description: ImageVector
  get() {
    _description?.let { return it }
    val built = materialIcon(name = "Filled.Description") {
      materialPath {
        moveTo(14.0f, 2.0f)
        lineTo(6.0f, 2.0f)
        curveToRelative(-1.1f, 0.0f, -1.99f, 0.9f, -1.99f, 2.0f)
        lineTo(4.0f, 20.0f)
        curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 1.99f, 2.0f)
        lineTo(18.0f, 22.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        lineTo(20.0f, 8.0f)
        lineToRelative(-6.0f, -6.0f)
        close()
        moveTo(16.0f, 18.0f)
        lineTo(8.0f, 18.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineToRelative(8.0f)
        verticalLineToRelative(2.0f)
        close()
        moveTo(16.0f, 14.0f)
        lineTo(8.0f, 14.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineToRelative(8.0f)
        verticalLineToRelative(2.0f)
        close()
        moveTo(13.0f, 9.0f)
        lineTo(13.0f, 3.5f)
        lineTo(18.5f, 9.0f)
        lineTo(13.0f, 9.0f)
        close()
      }
    }
    _description = built
    return built
  }

private var _documentScanner: ImageVector? = null

val Icons.Filled.DocumentScanner: ImageVector
  get() {
    _documentScanner?.let { return it }
    val built = materialIcon(name = "Filled.DocumentScanner") {
      materialPath {
        moveTo(7.0f, 3.0f)
        horizontalLineTo(4.0f)
        verticalLineToRelative(3.0f)
        horizontalLineTo(2.0f)
        verticalLineTo(1.0f)
        horizontalLineToRelative(5.0f)
        verticalLineTo(3.0f)
        close()
        moveTo(22.0f, 6.0f)
        verticalLineTo(1.0f)
        horizontalLineToRelative(-5.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(3.0f)
        verticalLineToRelative(3.0f)
        horizontalLineTo(22.0f)
        close()
        moveTo(7.0f, 21.0f)
        horizontalLineTo(4.0f)
        verticalLineToRelative(-3.0f)
        horizontalLineTo(2.0f)
        verticalLineToRelative(5.0f)
        horizontalLineToRelative(5.0f)
        verticalLineTo(21.0f)
        close()
        moveTo(20.0f, 18.0f)
        verticalLineToRelative(3.0f)
        horizontalLineToRelative(-3.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(5.0f)
        verticalLineToRelative(-5.0f)
        horizontalLineTo(20.0f)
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
        moveTo(15.0f, 8.0f)
        horizontalLineTo(9.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(6.0f)
        verticalLineTo(8.0f)
        close()
        moveTo(15.0f, 11.0f)
        horizontalLineTo(9.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(6.0f)
        verticalLineTo(11.0f)
        close()
        moveTo(15.0f, 14.0f)
        horizontalLineTo(9.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(6.0f)
        verticalLineTo(14.0f)
        close()
      }
    }
    _documentScanner = built
    return built
  }

private var _editNote: ImageVector? = null

val Icons.Filled.EditNote: ImageVector
  get() {
    _editNote?.let { return it }
    val built = materialIcon(name = "Filled.EditNote") {
      materialPath {
        moveTo(3.0f, 10.0f)
        horizontalLineToRelative(11.0f)
        verticalLineToRelative(2.0f)
        horizontalLineTo(3.0f)
        verticalLineTo(10.0f)
        close()
        moveTo(3.0f, 8.0f)
        horizontalLineToRelative(11.0f)
        verticalLineTo(6.0f)
        horizontalLineTo(3.0f)
        verticalLineTo(8.0f)
        close()
        moveTo(3.0f, 16.0f)
        horizontalLineToRelative(7.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineTo(3.0f)
        verticalLineTo(16.0f)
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
        lineToRelative(-5.3f, 5.3f)
        verticalLineTo(21.0f)
        horizontalLineToRelative(2.12f)
        lineToRelative(5.3f, -5.3f)
        lineTo(17.3f, 13.58f)
        close()
      }
    }
    _editNote = built
    return built
  }

private var _errorOutline: ImageVector? = null

val Icons.Filled.ErrorOutline: ImageVector
  get() {
    _errorOutline?.let { return it }
    val built = materialIcon(name = "Filled.ErrorOutline") {
      materialPath {
        moveTo(11.0f, 15.0f)
        horizontalLineToRelative(2.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(-2.0f)
        close()
        moveTo(11.0f, 7.0f)
        horizontalLineToRelative(2.0f)
        verticalLineToRelative(6.0f)
        horizontalLineToRelative(-2.0f)
        close()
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
      }
    }
    _errorOutline = built
    return built
  }

private var _expandLess: ImageVector? = null

val Icons.Filled.ExpandLess: ImageVector
  get() {
    _expandLess?.let { return it }
    val built = materialIcon(name = "Filled.ExpandLess") {
      materialPath {
        moveTo(12.0f, 8.0f)
        lineToRelative(-6.0f, 6.0f)
        lineToRelative(1.41f, 1.41f)
        lineTo(12.0f, 10.83f)
        lineToRelative(4.59f, 4.58f)
        lineTo(18.0f, 14.0f)
        close()
      }
    }
    _expandLess = built
    return built
  }

private var _expandMore: ImageVector? = null

val Icons.Filled.ExpandMore: ImageVector
  get() {
    _expandMore?.let { return it }
    val built = materialIcon(name = "Filled.ExpandMore") {
      materialPath {
        moveTo(16.59f, 8.59f)
        lineTo(12.0f, 13.17f)
        lineTo(7.41f, 8.59f)
        lineTo(6.0f, 10.0f)
        lineToRelative(6.0f, 6.0f)
        lineToRelative(6.0f, -6.0f)
        close()
      }
    }
    _expandMore = built
    return built
  }

private var _fileOpen: ImageVector? = null

val Icons.Filled.FileOpen: ImageVector
  get() {
    _fileOpen?.let { return it }
    val built = materialIcon(name = "Filled.FileOpen") {
      materialPath {
        moveTo(14.0f, 2.0f)
        horizontalLineTo(6.0f)
        curveTo(4.9f, 2.0f, 4.0f, 2.9f, 4.0f, 4.0f)
        verticalLineToRelative(16.0f)
        curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 1.99f, 2.0f)
        horizontalLineTo(15.0f)
        verticalLineToRelative(-8.0f)
        horizontalLineToRelative(5.0f)
        verticalLineTo(8.0f)
        lineTo(14.0f, 2.0f)
        close()
        moveTo(13.0f, 9.0f)
        verticalLineTo(3.5f)
        lineTo(18.5f, 9.0f)
        horizontalLineTo(13.0f)
        close()
        moveTo(17.0f, 21.66f)
        verticalLineTo(16.0f)
        horizontalLineToRelative(5.66f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(-2.24f)
        lineToRelative(2.95f, 2.95f)
        lineToRelative(-1.41f, 1.41f)
        lineTo(19.0f, 19.41f)
        lineToRelative(0.0f, 2.24f)
        horizontalLineTo(17.0f)
        close()
      }
    }
    _fileOpen = built
    return built
  }

private var _fileUpload: ImageVector? = null

val Icons.Filled.FileUpload: ImageVector
  get() {
    _fileUpload?.let { return it }
    val built = materialIcon(name = "Filled.FileUpload") {
      materialPath {
        moveTo(9.0f, 16.0f)
        horizontalLineToRelative(6.0f)
        verticalLineToRelative(-6.0f)
        horizontalLineToRelative(4.0f)
        lineToRelative(-7.0f, -7.0f)
        lineToRelative(-7.0f, 7.0f)
        horizontalLineToRelative(4.0f)
        close()
        moveTo(5.0f, 18.0f)
        horizontalLineToRelative(14.0f)
        verticalLineToRelative(2.0f)
        lineTo(5.0f, 20.0f)
        close()
      }
    }
    _fileUpload = built
    return built
  }

private var _folderCopy: ImageVector? = null

val Icons.Filled.FolderCopy: ImageVector
  get() {
    _folderCopy?.let { return it }
    val built = materialIcon(name = "Filled.FolderCopy") {
      materialPath {
        moveTo(3.0f, 6.0f)
        horizontalLineTo(1.0f)
        verticalLineToRelative(13.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(17.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineTo(3.0f)
        verticalLineTo(6.0f)
        close()
      }
      materialPath {
        moveTo(21.0f, 4.0f)
        horizontalLineToRelative(-7.0f)
        lineToRelative(-2.0f, -2.0f)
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

private var _fontDownload: ImageVector? = null

val Icons.Filled.FontDownload: ImageVector
  get() {
    _fontDownload?.let { return it }
    val built = materialIcon(name = "Filled.FontDownload") {
      materialPath {
        moveTo(9.93f, 13.5f)
        horizontalLineToRelative(4.14f)
        lineTo(12.0f, 7.98f)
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
        moveTo(15.95f, 18.5f)
        lineToRelative(-1.14f, -3.0f)
        lineTo(9.17f, 15.5f)
        lineToRelative(-1.12f, 3.0f)
        lineTo(5.96f, 18.5f)
        lineToRelative(5.11f, -13.0f)
        horizontalLineToRelative(1.86f)
        lineToRelative(5.11f, 13.0f)
        horizontalLineToRelative(-2.09f)
        close()
      }
    }
    _fontDownload = built
    return built
  }

private var _image: ImageVector? = null

val Icons.Filled.Image: ImageVector
  get() {
    _image?.let { return it }
    val built = materialIcon(name = "Filled.Image") {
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
        moveTo(8.5f, 13.5f)
        lineToRelative(2.5f, 3.01f)
        lineTo(14.5f, 12.0f)
        lineToRelative(4.5f, 6.0f)
        horizontalLineTo(5.0f)
        lineToRelative(3.5f, -4.5f)
        close()
      }
    }
    _image = built
    return built
  }

private var _language: ImageVector? = null

val Icons.Filled.Language: ImageVector
  get() {
    _language?.let { return it }
    val built = materialIcon(name = "Filled.Language") {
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
        curveToRelative(0.0f, 0.68f, 0.06f, 1.34f, 0.14f, 2.0f)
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
        curveToRelative(0.0f, -0.68f, 0.07f, -1.35f, 0.16f, -2.0f)
        horizontalLineToRelative(4.68f)
        curveToRelative(0.09f, 0.65f, 0.16f, 1.32f, 0.16f, 2.0f)
        curveToRelative(0.0f, 0.68f, -0.07f, 1.34f, -0.16f, 2.0f)
        close()
        moveTo(14.59f, 19.56f)
        curveToRelative(0.6f, -1.11f, 1.06f, -2.31f, 1.38f, -3.56f)
        horizontalLineToRelative(2.95f)
        curveToRelative(-0.96f, 1.65f, -2.49f, 2.93f, -4.33f, 3.56f)
        close()
        moveTo(16.36f, 14.0f)
        curveToRelative(0.08f, -0.66f, 0.14f, -1.32f, 0.14f, -2.0f)
        curveToRelative(0.0f, -0.68f, -0.06f, -1.34f, -0.14f, -2.0f)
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

val Icons.Filled.Layers: ImageVector
  get() {
    _layers?.let { return it }
    val built = materialIcon(name = "Filled.Layers") {
      materialPath {
        moveTo(11.99f, 18.54f)
        lineToRelative(-7.37f, -5.73f)
        lineTo(3.0f, 14.07f)
        lineToRelative(9.0f, 7.0f)
        lineToRelative(9.0f, -7.0f)
        lineToRelative(-1.63f, -1.27f)
        lineToRelative(-7.38f, 5.74f)
        close()
        moveTo(12.0f, 16.0f)
        lineToRelative(7.36f, -5.73f)
        lineTo(21.0f, 9.0f)
        lineToRelative(-9.0f, -7.0f)
        lineToRelative(-9.0f, 7.0f)
        lineToRelative(1.63f, 1.27f)
        lineTo(12.0f, 16.0f)
        close()
      }
    }
    _layers = built
    return built
  }

private var _lightMode: ImageVector? = null

val Icons.Filled.LightMode: ImageVector
  get() {
    _lightMode?.let { return it }
    val built = materialIcon(name = "Filled.LightMode") {
      materialPath {
        moveTo(12.0f, 7.0f)
        curveToRelative(-2.76f, 0.0f, -5.0f, 2.24f, -5.0f, 5.0f)
        reflectiveCurveToRelative(2.24f, 5.0f, 5.0f, 5.0f)
        reflectiveCurveToRelative(5.0f, -2.24f, 5.0f, -5.0f)
        reflectiveCurveTo(14.76f, 7.0f, 12.0f, 7.0f)
        lineTo(12.0f, 7.0f)
        close()
        moveTo(2.0f, 13.0f)
        lineToRelative(2.0f, 0.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineToRelative(-2.0f, 0.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        reflectiveCurveTo(1.45f, 13.0f, 2.0f, 13.0f)
        close()
        moveTo(20.0f, 13.0f)
        lineToRelative(2.0f, 0.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
        lineToRelative(-2.0f, 0.0f)
        curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
        reflectiveCurveTo(19.45f, 13.0f, 20.0f, 13.0f)
        close()
        moveTo(11.0f, 2.0f)
        verticalLineToRelative(2.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineTo(2.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        reflectiveCurveTo(11.0f, 1.45f, 11.0f, 2.0f)
        close()
        moveTo(11.0f, 20.0f)
        verticalLineToRelative(2.0f)
        curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
        reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineToRelative(-2.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        curveTo(11.45f, 19.0f, 11.0f, 19.45f, 11.0f, 20.0f)
        close()
        moveTo(5.99f, 4.58f)
        curveToRelative(-0.39f, -0.39f, -1.03f, -0.39f, -1.41f, 0.0f)
        curveToRelative(-0.39f, 0.39f, -0.39f, 1.03f, 0.0f, 1.41f)
        lineToRelative(1.06f, 1.06f)
        curveToRelative(0.39f, 0.39f, 1.03f, 0.39f, 1.41f, 0.0f)
        reflectiveCurveToRelative(0.39f, -1.03f, 0.0f, -1.41f)
        lineTo(5.99f, 4.58f)
        close()
        moveTo(18.36f, 16.95f)
        curveToRelative(-0.39f, -0.39f, -1.03f, -0.39f, -1.41f, 0.0f)
        curveToRelative(-0.39f, 0.39f, -0.39f, 1.03f, 0.0f, 1.41f)
        lineToRelative(1.06f, 1.06f)
        curveToRelative(0.39f, 0.39f, 1.03f, 0.39f, 1.41f, 0.0f)
        curveToRelative(0.39f, -0.39f, 0.39f, -1.03f, 0.0f, -1.41f)
        lineTo(18.36f, 16.95f)
        close()
        moveTo(19.42f, 5.99f)
        curveToRelative(0.39f, -0.39f, 0.39f, -1.03f, 0.0f, -1.41f)
        curveToRelative(-0.39f, -0.39f, -1.03f, -0.39f, -1.41f, 0.0f)
        lineToRelative(-1.06f, 1.06f)
        curveToRelative(-0.39f, 0.39f, -0.39f, 1.03f, 0.0f, 1.41f)
        reflectiveCurveToRelative(1.03f, 0.39f, 1.41f, 0.0f)
        lineTo(19.42f, 5.99f)
        close()
        moveTo(7.05f, 18.36f)
        curveToRelative(0.39f, -0.39f, 0.39f, -1.03f, 0.0f, -1.41f)
        curveToRelative(-0.39f, -0.39f, -1.03f, -0.39f, -1.41f, 0.0f)
        lineToRelative(-1.06f, 1.06f)
        curveToRelative(-0.39f, 0.39f, -0.39f, 1.03f, 0.0f, 1.41f)
        reflectiveCurveToRelative(1.03f, 0.39f, 1.41f, 0.0f)
        lineTo(7.05f, 18.36f)
        close()
      }
    }
    _lightMode = built
    return built
  }

private var _lockOpen: ImageVector? = null

val Icons.Filled.LockOpen: ImageVector
  get() {
    _lockOpen?.let { return it }
    val built = materialIcon(name = "Filled.LockOpen") {
      materialPath {
        moveTo(12.0f, 17.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
        reflectiveCurveToRelative(-2.0f, 0.9f, -2.0f, 2.0f)
        reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
        close()
        moveTo(18.0f, 8.0f)
        horizontalLineToRelative(-1.0f)
        lineTo(17.0f, 6.0f)
        curveToRelative(0.0f, -2.76f, -2.24f, -5.0f, -5.0f, -5.0f)
        reflectiveCurveTo(7.0f, 3.24f, 7.0f, 6.0f)
        horizontalLineToRelative(1.9f)
        curveToRelative(0.0f, -1.71f, 1.39f, -3.1f, 3.1f, -3.1f)
        curveToRelative(1.71f, 0.0f, 3.1f, 1.39f, 3.1f, 3.1f)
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
        moveTo(18.0f, 20.0f)
        lineTo(6.0f, 20.0f)
        lineTo(6.0f, 10.0f)
        horizontalLineToRelative(12.0f)
        verticalLineToRelative(10.0f)
        close()
      }
    }
    _lockOpen = built
    return built
  }

private var _palette: ImageVector? = null

val Icons.Filled.Palette: ImageVector
  get() {
    _palette?.let { return it }
    val built = materialIcon(name = "Filled.Palette") {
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

private var _pictureAsPdf: ImageVector? = null

val Icons.Filled.PictureAsPdf: ImageVector
  get() {
    _pictureAsPdf?.let { return it }
    val built = materialIcon(name = "Filled.PictureAsPdf") {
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
        verticalLineToRelative(2.0f)
        lineTo(7.5f, 13.0f)
        lineTo(7.5f, 7.0f)
        lineTo(10.0f, 7.0f)
        curveToRelative(0.83f, 0.0f, 1.5f, 0.67f, 1.5f, 1.5f)
        verticalLineToRelative(1.0f)
        close()
        moveTo(16.5f, 11.5f)
        curveToRelative(0.0f, 0.83f, -0.67f, 1.5f, -1.5f, 1.5f)
        horizontalLineToRelative(-2.5f)
        lineTo(12.5f, 7.0f)
        lineTo(15.0f, 7.0f)
        curveToRelative(0.83f, 0.0f, 1.5f, 0.67f, 1.5f, 1.5f)
        verticalLineToRelative(3.0f)
        close()
        moveTo(20.5f, 8.5f)
        lineTo(19.0f, 8.5f)
        verticalLineToRelative(1.0f)
        horizontalLineToRelative(1.5f)
        lineTo(20.5f, 11.0f)
        lineTo(19.0f, 11.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(-1.5f)
        lineTo(17.5f, 7.0f)
        horizontalLineToRelative(3.0f)
        verticalLineToRelative(1.5f)
        close()
        moveTo(9.0f, 9.5f)
        horizontalLineToRelative(1.0f)
        verticalLineToRelative(-1.0f)
        lineTo(9.0f, 8.5f)
        verticalLineToRelative(1.0f)
        close()
        moveTo(4.0f, 6.0f)
        lineTo(2.0f, 6.0f)
        verticalLineToRelative(14.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(14.0f)
        verticalLineToRelative(-2.0f)
        lineTo(4.0f, 20.0f)
        lineTo(4.0f, 6.0f)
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

val Icons.Filled.PlayCircle: ImageVector
  get() {
    _playCircle?.let { return it }
    val built = materialIcon(name = "Filled.PlayCircle") {
      materialPath {
        moveTo(12.0f, 2.0f)
        curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
        reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
        reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
        reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
        close()
        moveTo(9.5f, 16.5f)
        verticalLineToRelative(-9.0f)
        lineToRelative(7.0f, 4.5f)
        lineTo(9.5f, 16.5f)
        close()
      }
    }
    _playCircle = built
    return built
  }

private var _privacyTip: ImageVector? = null

val Icons.Filled.PrivacyTip: ImageVector
  get() {
    _privacyTip?.let { return it }
    val built = materialIcon(name = "Filled.PrivacyTip") {
      materialPath {
        moveTo(12.0f, 1.0f)
        lineTo(3.0f, 5.0f)
        verticalLineToRelative(6.0f)
        curveToRelative(0.0f, 5.55f, 3.84f, 10.74f, 9.0f, 12.0f)
        curveToRelative(5.16f, -1.26f, 9.0f, -6.45f, 9.0f, -12.0f)
        verticalLineTo(5.0f)
        lineTo(12.0f, 1.0f)
        lineTo(12.0f, 1.0f)
        close()
        moveTo(11.0f, 7.0f)
        horizontalLineToRelative(2.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineTo(7.0f)
        close()
        moveTo(11.0f, 11.0f)
        horizontalLineToRelative(2.0f)
        verticalLineToRelative(6.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineTo(11.0f)
        close()
      }
    }
    _privacyTip = built
    return built
  }

private var _shield: ImageVector? = null

val Icons.Filled.Shield: ImageVector
  get() {
    _shield?.let { return it }
    val built = materialIcon(name = "Filled.Shield") {
      materialPath {
        moveTo(12.0f, 1.0f)
        lineTo(3.0f, 5.0f)
        verticalLineToRelative(6.0f)
        curveToRelative(0.0f, 5.55f, 3.84f, 10.74f, 9.0f, 12.0f)
        curveToRelative(5.16f, -1.26f, 9.0f, -6.45f, 9.0f, -12.0f)
        verticalLineTo(5.0f)
        lineToRelative(-9.0f, -4.0f)
        close()
      }
    }
    _shield = built
    return built
  }

private var _stars: ImageVector? = null

val Icons.Filled.Stars: ImageVector
  get() {
    _stars?.let { return it }
    val built = materialIcon(name = "Filled.Stars") {
      materialPath {
        moveTo(11.99f, 2.0f)
        curveTo(6.47f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
        reflectiveCurveToRelative(4.47f, 10.0f, 9.99f, 10.0f)
        curveTo(17.52f, 22.0f, 22.0f, 17.52f, 22.0f, 12.0f)
        reflectiveCurveTo(17.52f, 2.0f, 11.99f, 2.0f)
        close()
        moveTo(16.23f, 18.0f)
        lineTo(12.0f, 15.45f)
        lineTo(7.77f, 18.0f)
        lineToRelative(1.12f, -4.81f)
        lineToRelative(-3.73f, -3.23f)
        lineToRelative(4.92f, -0.42f)
        lineTo(12.0f, 5.0f)
        lineToRelative(1.92f, 4.53f)
        lineToRelative(4.92f, 0.42f)
        lineToRelative(-3.73f, 3.23f)
        lineTo(16.23f, 18.0f)
        close()
      }
    }
    _stars = built
    return built
  }

private var _systemUpdate: ImageVector? = null

val Icons.Filled.SystemUpdate: ImageVector
  get() {
    _systemUpdate?.let { return it }
    val built = materialIcon(name = "Filled.SystemUpdate") {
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
        moveTo(16.0f, 13.0f)
        horizontalLineToRelative(-3.0f)
        lineTo(13.0f, 8.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineToRelative(5.0f)
        lineTo(8.0f, 13.0f)
        lineToRelative(4.0f, 4.0f)
        lineToRelative(4.0f, -4.0f)
        close()
      }
    }
    _systemUpdate = built
    return built
  }

private var _verified: ImageVector? = null

val Icons.Filled.Verified: ImageVector
  get() {
    _verified?.let { return it }
    val built = materialIcon(name = "Filled.Verified") {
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
        moveTo(10.09f, 16.72f)
        lineToRelative(-3.8f, -3.81f)
        lineToRelative(1.48f, -1.48f)
        lineToRelative(2.32f, 2.33f)
        lineToRelative(5.85f, -5.87f)
        lineToRelative(1.48f, 1.48f)
        lineTo(10.09f, 16.72f)
        close()
      }
    }
    _verified = built
    return built
  }

private var _wallpaper: ImageVector? = null

val Icons.Filled.Wallpaper: ImageVector
  get() {
    _wallpaper?.let { return it }
    val built = materialIcon(name = "Filled.Wallpaper") {
      materialPath {
        moveTo(4.0f, 4.0f)
        horizontalLineToRelative(7.0f)
        lineTo(11.0f, 2.0f)
        lineTo(4.0f, 2.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(7.0f)
        horizontalLineToRelative(2.0f)
        lineTo(4.0f, 4.0f)
        close()
        moveTo(10.0f, 13.0f)
        lineToRelative(-4.0f, 5.0f)
        horizontalLineToRelative(12.0f)
        lineToRelative(-3.0f, -4.0f)
        lineToRelative(-2.03f, 2.71f)
        lineTo(10.0f, 13.0f)
        close()
        moveTo(17.0f, 8.5f)
        curveToRelative(0.0f, -0.83f, -0.67f, -1.5f, -1.5f, -1.5f)
        reflectiveCurveTo(14.0f, 7.67f, 14.0f, 8.5f)
        reflectiveCurveToRelative(0.67f, 1.5f, 1.5f, 1.5f)
        reflectiveCurveTo(17.0f, 9.33f, 17.0f, 8.5f)
        close()
        moveTo(20.0f, 2.0f)
        horizontalLineToRelative(-7.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(7.0f)
        verticalLineToRelative(7.0f)
        horizontalLineToRelative(2.0f)
        lineTo(22.0f, 4.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(20.0f, 20.0f)
        horizontalLineToRelative(-7.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(7.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineToRelative(-7.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineToRelative(7.0f)
        close()
        moveTo(4.0f, 13.0f)
        lineTo(2.0f, 13.0f)
        verticalLineToRelative(7.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(7.0f)
        verticalLineToRelative(-2.0f)
        lineTo(4.0f, 20.0f)
        verticalLineToRelative(-7.0f)
        close()
      }
    }
    _wallpaper = built
    return built
  }

private var _warningAmber: ImageVector? = null

val Icons.Filled.WarningAmber: ImageVector
  get() {
    _warningAmber?.let { return it }
    val built = materialIcon(name = "Filled.WarningAmber") {
      materialPath {
        moveTo(12.0f, 5.99f)
        lineTo(19.53f, 19.0f)
        horizontalLineTo(4.47f)
        lineTo(12.0f, 5.99f)
        moveTo(12.0f, 2.0f)
        lineTo(1.0f, 21.0f)
        horizontalLineToRelative(22.0f)
        lineTo(12.0f, 2.0f)
        lineTo(12.0f, 2.0f)
        close()
      }
      materialPath {
        moveTo(13.0f, 16.0f)
        lineToRelative(-2.0f, 0.0f)
        lineToRelative(0.0f, 2.0f)
        lineToRelative(2.0f, 0.0f)
        close()
      }
      materialPath {
        moveTo(13.0f, 10.0f)
        lineToRelative(-2.0f, 0.0f)
        lineToRelative(0.0f, 5.0f)
        lineToRelative(2.0f, 0.0f)
        close()
      }
    }
    _warningAmber = built
    return built
  }

private var _wifiOff: ImageVector? = null

val Icons.Filled.WifiOff: ImageVector
  get() {
    _wifiOff?.let { return it }
    val built = materialIcon(name = "Filled.WifiOff") {
      materialPath {
        moveTo(22.99f, 9.0f)
        curveTo(19.15f, 5.16f, 13.8f, 3.76f, 8.84f, 4.78f)
        lineToRelative(2.52f, 2.52f)
        curveToRelative(3.47f, -0.17f, 6.99f, 1.05f, 9.63f, 3.7f)
        lineToRelative(2.0f, -2.0f)
        close()
        moveTo(18.99f, 13.0f)
        curveToRelative(-1.29f, -1.29f, -2.84f, -2.13f, -4.49f, -2.56f)
        lineToRelative(3.53f, 3.53f)
        lineToRelative(0.96f, -0.97f)
        close()
        moveTo(2.0f, 3.05f)
        lineTo(5.07f, 6.1f)
        curveTo(3.6f, 6.82f, 2.22f, 7.78f, 1.0f, 9.0f)
        lineToRelative(1.99f, 2.0f)
        curveToRelative(1.24f, -1.24f, 2.67f, -2.16f, 4.2f, -2.77f)
        lineToRelative(2.24f, 2.24f)
        curveTo(7.81f, 10.89f, 6.27f, 11.73f, 5.0f, 13.0f)
        verticalLineToRelative(0.01f)
        lineTo(6.99f, 15.0f)
        curveToRelative(1.36f, -1.36f, 3.14f, -2.04f, 4.92f, -2.06f)
        lineTo(18.98f, 20.0f)
        lineToRelative(1.27f, -1.26f)
        lineTo(3.29f, 1.79f)
        lineTo(2.0f, 3.05f)
        close()
        moveTo(9.0f, 17.0f)
        lineToRelative(3.0f, 3.0f)
        lineToRelative(3.0f, -3.0f)
        curveToRelative(-1.65f, -1.66f, -4.34f, -1.66f, -6.0f, 0.0f)
        close()
      }
    }
    _wifiOff = built
    return built
  }

