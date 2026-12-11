package com.vgleadsheets.topbar

import androidx.compose.animation.Crossfade
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import com.vgleadsheets.strings.VglsStringId
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.ui.composables.TopBarColors
import net.sigmabeta.sage.ui.composables.TopBarLeading
import net.sigmabeta.sage.ui.composables.TopBarScroll
import net.sigmabeta.sage.ui.composables.SageTopBar
import net.sigmabeta.sage.ui.composables.text

@Composable
fun RemasterTopBar(
    state: TopBarState,
    scroll: TopBarScroll,
    handleAction: (SageAction) -> Unit,
) {
    val leading = if (state.model.shouldShowBack) {
        TopBarLeading.Back(
            description = VglsStringId.ACCY_CDESC_TOPBAR_BACK.text(),
            onClick = { handleAction(SageAction.AppBack) },
            icon = Icons.AutoMirrored.Default.ArrowBack,
        )
    } else {
        TopBarLeading.Menu(
            description = VglsStringId.ACCY_CDESC_TOPBAR_MENU.text(),
            onClick = { handleAction(TopBarAction.Menu) },
            icon = Icons.Default.Menu,
        )
    }

    SageTopBar(
        titleContent = { TitleWithSubtitle(state) },
        scroll = scroll,
        leading = leading,
        modifier = Modifier.fillMaxWidth(),
        visible = state.actualVisibility == TopBarVisibility.VISIBLE,
        centered = true,
        colors = TopBarColors(
            container = MaterialTheme.colorScheme.background,
            scrolledContainer = MaterialTheme.colorScheme.primaryContainer,
            title = MaterialTheme.colorScheme.onBackground,
        ),
        actions = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(end = 4.dp)
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(CircleShape)
                    .clickable { handleAction(TopBarAction.OpenPartPicker) }
            ) {
                Crossfade(
                    targetState = state.selectedPart,
                    label = "Title Animation",
                ) {
                    Text(
                        text = it ?: "",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = TextUnit(SIZE_TEXT_LARGE, TextUnitType.Sp)
                        ),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        },
    )
}

@Composable
private fun TitleWithSubtitle(state: TopBarState) {
    Column(
        modifier = Modifier.animateContentSize()
    ) {
        Crossfade(
            targetState = state.model.title,
            label = "Title Animation",
        ) {
            Text(
                text = it ?: VglsStringId.APP_NAME.text(),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
            )
        }

        val subtitle = state.model.subtitle
        if (subtitle != null) {
            AnimatedVisibility(
                visible = subtitle.isNotEmpty(),
                label = "Subtitle Animation",
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = TextUnit(SIZE_TEXT_SMALL, TextUnitType.Sp)
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                )
            }
        }
    }
}

private const val SIZE_TEXT_SMALL = 12.0f
private const val SIZE_TEXT_LARGE = 16.0f
