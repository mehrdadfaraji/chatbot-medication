package com.example.chatbot.medication.ui.trackers

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.chatbot.medication.ui.theme.MediAlarmColors
import kotlin.math.roundToInt

/**
 * Shared form primitives for the four `Log*Screen`s.
 *
 * Every log screen has the same skeleton — AI banner (optional),
 * form body, sticky bottom bar with Save (and Delete in edit mode),
 * error banner above the save button. Pulling those pieces here
 * keeps each screen at a readable ~100 lines while leaving the
 * interesting bit (which form fields + which chips) in the screen
 * itself.
 */

/**
 * Sticky bottom-bar save button themed to the caller's tracker
 * accent colour. Doubles as the disabled/spinner state while the
 * parent VM is in [LogEntryUiState.Saving] or [LogEntryUiState.Deleting],
 * so users can't double-tap through a slow write.
 */
@Composable
fun LogFormSaveButton(
    label: String,
    accent: Color,
    isBusy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = !isBusy,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(30.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = accent,
            disabledContainerColor = accent.copy(alpha = 0.6f),
        ),
    ) {
        if (isBusy) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp),
            )
        } else {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
            )
        }
    }
}

/**
 * Outlined Delete button shown in edit mode. Muted colour by
 * default so Save stays the primary CTA; the destructive tint only
 * surfaces on press via Material's default ripple, which is enough
 * contrast at the size we draw it.
 */
@Composable
fun LogFormDeleteButton(
    isBusy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = !isBusy,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(30.dp),
    ) {
        Text(
            text = "Delete",
            style = MaterialTheme.typography.labelLarge,
            color = MediAlarmColors.StatusMissed,
        )
    }
}

/**
 * Error banner shown above the save button when a write failed.
 * Uses the existing accent-pale warn style so it reads as
 * "something needs your attention" without stealing focus from the
 * primary save CTA.
 */
@Composable
fun LogFormErrorBanner(message: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MediAlarmColors.Accent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
            .background(MediAlarmColors.AccentPale)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MediAlarmColors.Accent,
        )
    }
}

/**
 * 1–10 slider themed per tracker. Used only by [LogPainScreen] today
 * but extracted so a future "sleep restfulness" or "exhaustion"
 * slider can drop in without copy-paste.
 */
@Composable
fun IntensitySlider(
    value: Int,
    onChange: (Int) -> Unit,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = 1f..10f,
            steps = 8,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = MediAlarmColors.Border,
            ),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "1 \u2014 Mild",
                style = MaterialTheme.typography.labelSmall,
                color = MediAlarmColors.TextTertiary,
            )
            Text(
                text = "5 \u2014 Moderate",
                style = MaterialTheme.typography.labelSmall,
                color = MediAlarmColors.TextTertiary,
            )
            Text(
                text = "10 \u2014 Severe",
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontSize = 11.sp,
            )
        }
    }
}

/**
 * Two-column vertical bar holding Save + Delete for edit screens.
 * Single-column Save-only for create screens. Pulled into one
 * composable so the sticky bottom-bar layout stays consistent
 * across the four kinds even when one screen is in edit mode and
 * another isn't.
 */
@Composable
fun LogFormBottomBar(
    isEditMode: Boolean,
    isBusy: Boolean,
    saveLabel: String,
    accent: Color,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LogFormSaveButton(
            label = saveLabel,
            accent = accent,
            isBusy = isBusy,
            onClick = onSave,
        )
        if (isEditMode) {
            LogFormDeleteButton(isBusy = isBusy, onClick = onDelete)
        }
    }
}

/** Convenience: Stack that spaces its children by [gap]. */
@Composable
fun FormSpacer(gap: Int = 20) {
    Spacer(Modifier.height(gap.dp))
}
