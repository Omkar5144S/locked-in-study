package app.omkar.lockedin.nativeui.ui.revision

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.ErrorReasonTag

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ErrorReasonTagChips(
    selected: ErrorReasonTag?,
    onSelect: (ErrorReasonTag?) -> Unit,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ErrorReasonTag.entries.forEach { tag ->
            val labelRes = when (tag) {
                ErrorReasonTag.CONCEPT_GAP -> R.string.error_tag_concept_gap
                ErrorReasonTag.SILLY_ERROR -> R.string.error_tag_silly_error
                ErrorReasonTag.TIME_PRESSURE -> R.string.error_tag_time_pressure
                ErrorReasonTag.FORGOT_FORMULA -> R.string.error_tag_forgot_formula
            }
            FilterChip(
                selected = selected == tag,
                onClick = { onSelect(if (selected == tag) null else tag) },
                label = {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }
            )
        }
    }
}
