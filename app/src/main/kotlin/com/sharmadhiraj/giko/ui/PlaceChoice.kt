package com.sharmadhiraj.giko.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sharmadhiraj.giko.WorkPlace

/** The person picks where the work happens, with one line on what that means. */
@Composable
fun PlaceChoice(place: WorkPlace, modifier: Modifier = Modifier) {
    val isOnScreen by place.isOnScreen.collectAsStateWithLifecycle()
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf(false to "Background", true to "My screen").forEachIndexed { index, (choice, label) ->
                SegmentedButton(
                    isOnScreen == choice, { place.choose(choice) }, SegmentedButtonDefaults.itemShape(index, 2), icon = {}, contentPadding = PaddingValues(horizontal = 8.dp),
                ) { Text(label, textAlign = TextAlign.Center) }
            }
        }
        Text(
            if (isOnScreen) "You watch it work in the real apps" else "You keep using your phone meanwhile",
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
        )
    }
}
