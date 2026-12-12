package com.mochyy.mochymusic.ui.oceans

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.mochyy.mochymusic.ui.component.BottomSheetState

// The dock leaves composition while the player is open. Keep its measured rectangle only.
internal class OceansCoverMotion {
    var dock by mutableStateOf<Rect?>(null)
    var sheet: LayoutCoordinates? = null
    var target by mutableStateOf<Rect?>(null)

    fun measureDock(coords: LayoutCoordinates) {
        dock = Rect(coords.positionInRoot(), coords.size.toSize())
    }

    fun measureCover(coords: LayoutCoordinates) {
        val parent = sheet?.takeIf { it.isAttached } ?: return
        target = Rect(parent.localPositionOf(coords, Offset.Zero), coords.size.toSize())
    }
}

@Composable
internal fun OceansMovingCover(motion: OceansCoverMotion, state: BottomSheetState, art: Any?) {
    val start = motion.dock ?: return
    val end = motion.target ?: return
    if (end.width <= 0f || start.width <= 0f) return
    val moving by remember(state) { derivedStateOf { state.progress < 1f } }
    if (!moving) return
    var origin by remember { mutableStateOf(Offset.Zero) }
    val side = with(LocalDensity.current) { end.width.toDp() }
    Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
        OceanCover(art, Modifier.size(side).graphicsLayer {
            val p = state.progress.coerceIn(0f, 1f)
            val scale = (start.width / end.width) * (1f - p) + p
            transformOrigin = TransformOrigin(0f, 0f)
            scaleX = scale
            scaleY = scale
            translationX = (start.left - origin.x) * (1f - p) + end.left * p
            translationY = (start.top - origin.y) * (1f - p) + end.top * p
            shape = RoundedCornerShape((10f + p * 10f).dp / scale)
            clip = true
        })
    }
}
