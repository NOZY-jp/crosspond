package sh.zeron.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import sh.zeron.android.core.ActivityList
import sh.zeron.android.core.AppModel
import sh.zeron.android.design.ZIcons
import uniffi.zeron_core.SessionRow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Sleep's times, as the iOS swipe's "Sleep Until" action sheet: each preset
 * says when it wakes, then Custom… opens the date/time picker. Tapping one
 * puts the chat to sleep on every device and closes the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SleepUntilSheet(
    model: AppModel,
    row: SessionRow,
    onDismiss: () -> Unit,
    onCustom: () -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val now = remember { System.currentTimeMillis() }
    val presets = remember(now) { ActivityList.presets(now) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 28.dp)) {
            Text(
                "Sleep Until",
                style = MaterialTheme.typography.headlineSmallEmphasized,
                modifier = Modifier.padding(start = 8.dp),
            )
            Text(
                row.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 8.dp, top = 2.dp, bottom = 12.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                val count = presets.size + 1
                presets.forEachIndexed { i, preset ->
                    SegmentedListItem(
                        onClick = {
                            model.sleep(row.id, preset.untilMs)
                            onDismiss()
                        },
                        shapes = segmentedShapes(i, count),
                        colors = ListItemDefaults.segmentedColors(containerColor = cardColor()),
                        leadingContent = { IconTile(ZIcons.Queue) },
                        supportingContent = { Text(preset.detail) },
                    ) { Text(preset.title) }
                }
                SegmentedListItem(
                    onClick = onCustom,
                    shapes = segmentedShapes(presets.size, count),
                    colors = ListItemDefaults.segmentedColors(containerColor = cardColor()),
                    leadingContent = { IconTile(ZIcons.Automation) },
                    supportingContent = { Text("Pick a date and time") },
                ) { Text("Custom…") }
            }
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Cancel")
            }
        }
    }
}

/**
 * Sleep → Custom…: date and time pickers opening on tomorrow at 9, never
 * earlier than a minute from now, with the same summary sentence as iOS's
 * `SleepPickerViewController`. Cancel, or Sleep.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepPickerSheet(
    chatTitle: String?,
    onDismiss: () -> Unit,
    onSleep: (Long) -> Unit,
) {
    val context = LocalContext.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val zone = remember { TimeZone.getDefault() }
    val now = remember { System.currentTimeMillis() }
    val initial = remember { ActivityList.customStart(now, zone) }
    val initialCal = remember {
        Calendar.getInstance(zone).apply { timeInMillis = initial }
    }
    val utc = remember { TimeZone.getTimeZone("UTC") }
    val dateState = rememberDatePickerState(
        initialSelectedDateMillis = Calendar.getInstance(utc).apply {
            clear()
            set(
                initialCal.get(Calendar.YEAR),
                initialCal.get(Calendar.MONTH),
                initialCal.get(Calendar.DAY_OF_MONTH),
            )
        }.timeInMillis,
    )
    val timeState = rememberTimePickerState(
        initialHour = initialCal.get(Calendar.HOUR_OF_DAY),
        initialMinute = initialCal.get(Calendar.MINUTE),
        is24Hour = android.text.format.DateFormat.is24HourFormat(context),
    )
    val selectedUtc = Calendar.getInstance(utc).apply {
        timeInMillis = dateState.selectedDateMillis ?: 0L
    }
    val selected = Calendar.getInstance(zone).apply {
        clear()
        set(
            selectedUtc.get(Calendar.YEAR),
            selectedUtc.get(Calendar.MONTH),
            selectedUtc.get(Calendar.DAY_OF_MONTH),
            timeState.hour,
            timeState.minute,
            0,
        )
    }.timeInMillis
    val until = maxOf(selected, now + 60_000L)
    val whenText = remember(until) {
        SimpleDateFormat("EEEE, MMM d 'at' h:mm a", Locale.getDefault()).apply { timeZone = zone }.format(Date(until))
    }
    val name = chatTitle?.let { "“$it”" } ?: "This chat"
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Text(
                    "Sleep Until",
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onSleep(maxOf(selected, System.currentTimeMillis() + 60_000L)) }) { Text("Sleep") }
            }
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cardColor(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                DatePicker(
                    state = dateState,
                    title = null,
                    headline = null,
                    showModeToggle = false,
                    modifier = Modifier.padding(8.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cardColor(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                TimePicker(state = timeState, modifier = Modifier.padding(8.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "$name moves to Asleep until $whenText, on every device. It wakes early if it asks you something, needs an approval or fails.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}
