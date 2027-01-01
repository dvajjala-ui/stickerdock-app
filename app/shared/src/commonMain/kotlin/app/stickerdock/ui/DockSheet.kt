package app.stickerdock.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable

/**
 * Every sheet from below. A sheet is a window of its own, so the app's choice of light or dark has to be told to it
 * again: on a phone in light mode the dark app's sheets ended in a white strip (S24, 2 Jan).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DockSheet(onDismissRequest: () -> Unit, sheetState: SheetState = rememberModalBottomSheetState(), content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest, sheetState = sheetState, containerColor = MaterialTheme.sd.raised,
        contentColor = MaterialTheme.colorScheme.onSurface) {
        DialogBars(isDarkSd())
        content()
    }
}

/** Inside a dialog or a sheet: its system bars follow the app's theme. Only Android gives a dialog a window with bars. */
@Composable
internal expect fun DialogBars(dark: Boolean)
