@file:Suppress("UnusedReceiverParameter")

package androidx.compose.material.icons.automirrored.filled

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.pocketExtendedIcon
import androidx.compose.ui.graphics.vector.ImageVector

private var _openInNew: ImageVector? = null
val Icons.AutoMirrored.Filled.OpenInNew: ImageVector
  get() = _openInNew ?: pocketExtendedIcon("AutoMirrored.Filled.OpenInNew", "M19,19H5V5h7V3H5c-1.11,0 -2,0.9 -2,2v14c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2v-7h-2v7ZM14,3v2h3.59l-9.83,9.83l1.41,1.41L19,6.41V10h2V3h-7Z", autoMirror = true).also { _openInNew = it }
