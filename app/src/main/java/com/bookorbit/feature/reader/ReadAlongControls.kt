package com.bookorbit.feature.reader

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bookorbit.R

@Composable
internal fun ReadAlongControls(state: ReaderEvent.ReadAlong, onCommand: (String, Double) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.read_along), modifier = Modifier.weight(1f))
            TextButton(onClick = { onCommand("previous", state.rate) }) {
                Text(stringResource(R.string.read_along_previous))
            }
            Button(onClick = { onCommand("toggle", state.rate) }) {
                Text(
                    stringResource(
                        if (state.playing) R.string.read_along_pause else R.string.read_along_play
                    )
                )
            }
            TextButton(onClick = { onCommand("next", state.rate) }) {
                Text(stringResource(R.string.read_along_next))
            }
        }
        Slider(
            value = state.rate.toFloat(),
            onValueChange = { onCommand("rate", it.toDouble()) },
            valueRange = .5f..4f,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            stringResource(R.string.read_along_speed, state.rate),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}
