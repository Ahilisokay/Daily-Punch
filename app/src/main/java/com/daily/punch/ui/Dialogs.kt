package com.daily.punch.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.daily.punch.data.SyncStatus
import com.daily.punch.ui.theme.DailyColors
import com.daily.punch.ui.theme.MonoFamily

/** Matte charcoal dialog shell: no elevation, no tonal surface, hairline border. */
@Composable
fun MatteDialog(
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(4.dp)

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .clip(shape)
                    .background(DailyColors.Charcoal)
                    .border(1.dp, DailyColors.Hairline, shape)
                    .padding(20.dp),
                content = content,
            )
        }
    }
}

@Composable
fun DialogTitle(text: String) {
    Text(
        text = text,
        color = DailyColors.OffWhite,
        fontFamily = MonoFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        letterSpacing = 2.2.sp,
    )
}

@Composable
fun DialogDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(DailyColors.Hairline),
    )
}

@Composable
fun DialogButton(
    label: String,
    onClick: () -> Unit,
    primary: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(3.dp)
    val borderColor = when {
        destructive -> DailyColors.MissedRing
        primary -> DailyColors.OffWhite
        else -> DailyColors.RecordedBorder
    }
    val textColor = when {
        !enabled -> DailyColors.Zinc.copy(alpha = 0.35f)
        primary -> DailyColors.OnOrange
        destructive -> DailyColors.MissedText
        else -> DailyColors.OffWhite
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(shape)
            .background(if (primary && enabled) DailyColors.OffWhite else Color.Transparent)
            .border(1.dp, if (enabled) borderColor else DailyColors.Hairline, shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = textColor,
            fontFamily = MonoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 10.sp,
            letterSpacing = 1.8.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun SyncDialog(
    syncStatus: SyncStatus,
    onCreateSyncFile: () -> Unit,
    onOpenSyncFile: () -> Unit,
    onDismiss: () -> Unit,
) {
    MatteDialog(onDismissRequest = onDismiss) {
        DialogTitle(text = "SYNC")
        Spacer(modifier = Modifier.height(11.dp))
        Text(
            text = "STATUS // ${syncStatus.label}",
            color = syncStatus.tintColor().copy(alpha = 0.85f),
            fontFamily = MonoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 9.sp,
            letterSpacing = 1.6.sp,
        )
        Spacer(modifier = Modifier.height(18.dp))
        DialogDivider()
        Spacer(modifier = Modifier.height(16.dp))
        DialogButton(
            label = "NEW SYNC FILE",
            primary = true,
            onClick = {
                onDismiss()
                onCreateSyncFile()
            },
        )
        Spacer(modifier = Modifier.height(9.dp))
        DialogButton(
            label = "LINK EXISTING FILE",
            onClick = {
                onDismiss()
                onOpenSyncFile()
            },
        )
        Spacer(modifier = Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "CLOSE",
                color = DailyColors.Zinc,
                fontFamily = MonoFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 9.sp,
                letterSpacing = 1.8.sp,
            )
        }
    }
}

internal fun SyncStatus.tintColor(): Color = when (this) {
    SyncStatus.Off -> DailyColors.Zinc
    SyncStatus.Linked -> DailyColors.Sage
    SyncStatus.Pending -> DailyColors.SafetyOrange
    SyncStatus.Error -> DailyColors.MissedText
}
