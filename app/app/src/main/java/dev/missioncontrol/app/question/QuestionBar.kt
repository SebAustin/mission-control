package dev.missioncontrol.app.question

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TextField
import dev.missioncontrol.app.R
import dev.missioncontrol.app.theme.MissionTheme

/**
 * The Question Bar: where the user types a Question. It is the anchor every Slot is placed from.
 * [onAsk] receives the normalized Question; it is only called when [QuestionRules.canAsk] passes and
 * no Briefing is being prepared. [status] is a one-line message shown under the field, if any.
 */
@Composable
fun QuestionBar(
    onAsk: (String) -> Unit,
    onHistory: () -> Unit,
    isAsking: Boolean,
    status: String?,
    modifier: Modifier = Modifier,
    prefill: String? = null,
) {
    var draft by rememberSaveable { mutableStateOf("") }
    // An example Question tapped on the Welcome Panel appears in the field, as if typed.
    LaunchedEffect(prefill) { prefill?.let { draft = it.take(QuestionRules.MAX_LENGTH) } }
    val canAsk = QuestionRules.canAsk(draft) && !isAsking
    val submit = {
        if (canAsk) onAsk(QuestionRules.normalize(draft))
    }

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(text = stringResource(R.string.question_bar_title).uppercase(), style = MissionTheme.Type.tag.copy(color = MissionTheme.Palette.SUMMARY))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TextField(
                value = draft,
                onValueChange = { draft = it.take(QuestionRules.MAX_LENGTH) },
                modifier = Modifier.weight(1f),
                placeholder = { Text(text = stringResource(R.string.question_bar_placeholder)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submit() }),
            )
            Button(onClick = submit, enabled = canAsk) {
                Text(text = stringResource(if (isAsking) R.string.question_bar_asking else R.string.question_bar_ask))
            }
            Button(onClick = onHistory, enabled = !isAsking) {
                Text(text = stringResource(R.string.question_bar_history))
            }
        }
        status?.let { Text(text = it, style = MissionTheme.Type.caption) }
    }
}
