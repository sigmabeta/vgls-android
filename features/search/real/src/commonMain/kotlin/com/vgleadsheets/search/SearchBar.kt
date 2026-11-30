package com.vgleadsheets.search

import com.vgleadsheets.composables.Dimensions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import net.sigmabeta.sage.ui.composables.subs.MenuActionIcon
import com.vgleadsheets.strings.VglsStringId
import net.sigmabeta.sage.ui.composables.text
import net.sigmabeta.sage.appcomm.ActionSink
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.ui.Icon

@Composable
@Suppress("LongMethod", "MagicNumber")
fun SearchBar(
    text: String,
    textFieldUpdater: (String) -> Unit,
    actionSink: ActionSink,
    modifier: Modifier,
) {
    val shape = RoundedCornerShape(32.dp)

    val commonModifier = modifier
        .fillMaxWidth()
        .padding(horizontal = Dimensions.marginSide)

    val actualModifier = commonModifier.shadow(
        elevation = 4.dp,
        shape = shape
    )

    Surface(
        modifier = actualModifier,
    ) {
        Row(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.primaryContainer),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MenuActionIcon(
                icon = Icon.Back,
                contentDescription = VglsStringId.ACCY_CDESC_TOPBAR_BACK,
                onClick = { actionSink.sendAction(SageAction.AppBack) }
            )

            val textEmpty = text.isEmpty()

            Box(
                modifier = Modifier
                    .weight(1.0f)
                    .padding(vertical = 4.dp),
            ) {
                val focusRequester = remember { FocusRequester() }
                // Skip the auto-focus under Paparazzi / @Preview: the IME show it triggers routes
                // through Layoutlib's HandlerThread mock, which calls Thread.setPosixNicenessInternal
                // and crashes on JDK >= 25 (Paparazzi 2.0.0-alpha05 / layoutlib). LocalInspectionMode
                // is true under both Paparazzi and Android Studio previews; runtime is unaffected.
                val skipFocus = LocalInspectionMode.current
                LaunchedEffect(Unit) { if (!skipFocus) focusRequester.requestFocus() }

                // The String overload of BasicTextField starts with its cursor at 0, which is wrong when
                // returning to this screen with a query already entered. Own the selection instead, and
                // put the cursor at the end for any text that wasn't typed into this field.
                var lastFieldValue by remember { mutableStateOf(textFieldValueWithCursorAtEnd(text)) }
                val fieldValue = if (lastFieldValue.text == text) {
                    lastFieldValue
                } else {
                    textFieldValueWithCursorAtEnd(text)
                }
                SideEffect { lastFieldValue = fieldValue }

                BasicTextField(
                    value = fieldValue,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.onPrimaryContainer),
                    onValueChange = { newValue ->
                        // Also called for cursor and selection changes, which aren't new queries.
                        val textChanged = newValue.text != lastFieldValue.text
                        lastFieldValue = newValue

                        if (textChanged) {
                            textFieldUpdater(newValue.text)
                            actionSink.sendAction(SageAction.SearchQueryEntered(newValue.text))
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )

                this@Row.AnimatedVisibility(visible = textEmpty) {
                    Text(
                        text = VglsStringId.HINT_SEARCH.text(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier
                            .alpha(0.5f)
                            .fillMaxWidth()
                    )
                }
            }

            AnimatedVisibility(visible = !textEmpty) {
                MenuActionIcon(
                    icon = Icon.Clear,
                    contentDescription = VglsStringId.ACCY_CDESC_SEARCH_CLEAR,
                    onClick = { actionSink.sendAction(SageAction.SearchClearClicked) }
                )
            }
        }
    }
}

private fun textFieldValueWithCursorAtEnd(text: String) = TextFieldValue(
    text = text,
    selection = TextRange(text.length),
)
