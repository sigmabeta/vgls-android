package com.vgleadsheets.ui.viewer

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import net.sigmabeta.sage.ui.Icon
import net.sigmabeta.sage.ui.list.LocalListSideInsets
import net.sigmabeta.sage.ui.pagestrip.TurnDirection
import net.sigmabeta.sage.ui.vector

/**
 * One of the viewer's Turn buttons, at the edge of the screen in [direction]'s side. Fully transparent
 * when not [visible] (still tappable, as before), faint when it [canTurn] no further.
 */
@Composable
internal fun BoxScope.TurnButton(
    direction: TurnDirection,
    canTurn: Boolean,
    visible: Boolean,
    onClick: () -> Unit,
) {
    val (alignment, icon, tag) = when (direction) {
        TurnDirection.BACKWARD -> Triple(Alignment.CenterStart, Icon.Back, ViewerTags.BUTTON_PREVIOUS)
        TurnDirection.FORWARD -> Triple(Alignment.CenterEnd, Icon.Forward, ViewerTags.BUTTON_NEXT)
    }

    val alpha by animateFloatAsState(
        when {
            !visible -> ALPHA_TRANSPARENT
            canTurn -> ALPHA_ENABLED
            else -> ALPHA_DISABLED
        },
    )
    val tint by animateColorAsState(if (canTurn) Color.White else Color.Gray)

    Box(
        modifier = Modifier
            .alpha(alpha)
            // The page stays full-bleed, but the buttons must clear cutouts and the landscape nav bar.
            .windowInsetsPadding(LocalListSideInsets.current)
            .padding(8.dp)
            .fillMaxWidth(WIDTH_PERCENT_BUTTON)
            .fillMaxHeight(HEIGHT_PERCENT_BUTTON)
            .align(alignment)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0, 0, 0, ALPHA_BACKGROUND_BUTTON_INT))
            .testTag(tag)
            .tapOnly(enabled = canTurn, onTap = onClick),
    ) {
        Icon(
            imageVector = icon.vector(),
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(WIDTH_PERCENT_ICON)
                .aspectRatio(1.0f),
        )
    }
}

/**
 * A button that answers taps only. Unlike `clickable`, it shares its pointer input with the siblings
 * beneath it, so a drag that starts on it still reaches the page strip and scrolls it.
 */
private fun Modifier.tapOnly(enabled: Boolean, onTap: () -> Unit): Modifier = this
    .semantics {
        role = Role.Button
        if (!enabled) disabled()
        onClick {
            if (enabled) onTap()
            enabled
        }
    }
    .then(TapOnlyElement(enabled, onTap))

private data class TapOnlyElement(val enabled: Boolean, val onTap: () -> Unit) : ModifierNodeElement<TapOnlyNode>() {
    override fun create() = TapOnlyNode(enabled, onTap)

    override fun update(node: TapOnlyNode) {
        node.enabled = enabled
        node.onTap = onTap
    }
}

/**
 * A press and release within the touch slop, inside the bounds, is a tap: it calls [onTap] and
 * consumes the release. It watches the Initial pass, before the strip beneath sees the events, so the
 * strip takes the consumed release as no tap of its own, and two quick taps as no double tap (which
 * would zoom); the press and moves are left to the strip, so a drag still scrolls it.
 */
private class TapOnlyNode(
    var enabled: Boolean,
    var onTap: () -> Unit,
) : Modifier.Node(),
    PointerInputModifierNode,
    CompositionLocalConsumerModifierNode {
    private var pressed: PointerId? = null
    private var pressedAt = Offset.Zero

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        if (pass != PointerEventPass.Initial) return
        val change = pointerEvent.changes.firstOrNull() ?: return
        when {
            change.changedToDownIgnoreConsumed() -> {
                pressed = change.id
                pressedAt = change.position
            }

            change.id != pressed -> Unit

            change.changedToUpIgnoreConsumed() -> {
                val inside = change.position.x in 0f..bounds.width.toFloat() &&
                    change.position.y in 0f..bounds.height.toFloat()
                if (enabled && inside) {
                    change.consume()
                    onTap()
                }
                pressed = null
            }

            (change.position - pressedAt).getDistance() > currentValueOf(LocalViewConfiguration).touchSlop ->
                pressed = null
        }
    }

    override fun onCancelPointerInput() {
        pressed = null
    }

    override fun sharePointerInputWithSiblings() = true
}

private const val WIDTH_PERCENT_ICON = 0.5f
private const val WIDTH_PERCENT_BUTTON = 0.3f
private const val HEIGHT_PERCENT_BUTTON = 0.5f

private const val ALPHA_TRANSPARENT = 0.0f
private const val ALPHA_DISABLED = 0.2f
private const val ALPHA_ENABLED = 1.0f
private const val ALPHA_BACKGROUND_BUTTON = 0.25f
private const val ALPHA_BACKGROUND_BUTTON_INT = (ALPHA_BACKGROUND_BUTTON * 255).toInt()
