package com.example.ui.registration

import android.icu.util.Calendar
import android.icu.util.ULocale
import android.widget.NumberPicker
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.viewinterop.AndroidView
import com.example.guideTarget
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
internal fun SolarBirthDate(
    iso: String,
    label: String,
    invalid: Boolean,
    select: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val formatter = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val solar =
        remember(iso) {
            Calendar.getInstance(ULocale("fa_IR@calendar=persian")).apply {
                if (iso.isNotBlank()) time = requireNotNull(formatter.parse(iso))
            }
        }
    val year = solar.get(Calendar.YEAR)
    val month = solar.get(Calendar.MONTH) + 1
    val day = solar.get(Calendar.DATE)
    OutlinedButton(
        { open = true },
        Modifier.fillMaxWidth().guideTarget("birth").testTag("reg_dob_input"),
    ) {
        Text(
            if (iso.isBlank()) label else "$label   $year / $month / $day",
            color =
                if (invalid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        )
    }
    if (!open) return
    val today = Calendar.getInstance(ULocale("fa_IR@calendar=persian"))
    val maxYear = today.get(Calendar.YEAR)
    var y by remember { mutableIntStateOf(if (iso.isBlank()) maxYear - 18 else year) }
    var m by remember { mutableIntStateOf(month) }
    var d by remember { mutableIntStateOf(day) }
    val chosen = (today.clone() as Calendar).apply { set(y, m - 1, 1) }
    val days = chosen.getActualMaximum(Calendar.DATE)
    chosen.set(Calendar.DATE, d.coerceAtMost(days))
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(label) },
        text = {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Wheel(maxYear - 120, maxYear, y) { y = it }
                    Wheel(1, 12, m) { m = it }
                    Wheel(1, days, d.coerceAtMost(days)) { d = it }
                }
            }
        },
        confirmButton = {
            Button(
                {
                    select(formatter.format(chosen.time))
                    open = false
                },
                enabled = !chosen.after(today),
            ) {
                Text(androidx.compose.ui.res.stringResource(android.R.string.ok))
            }
        },
    )
}

@Composable
private fun Wheel(min: Int, max: Int, current: Int, change: (Int) -> Unit) {
    AndroidView(
        factory = {
            NumberPicker(it).apply {
                descendantFocusability = NumberPicker.FOCUS_BLOCK_DESCENDANTS
                minValue = min
                maxValue = max
                value = current
                setOnValueChangedListener { _, _, v -> change(v) }
            }
        },
        update = {
            it.maxValue = max
            it.value = current
        },
    )
}
