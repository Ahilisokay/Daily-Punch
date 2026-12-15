package com.daily.punch.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daily.punch.data.SyncStatus
import com.daily.punch.ui.theme.AccentSwatches
import com.daily.punch.ui.theme.DailyColors
import com.daily.punch.ui.theme.InterFamily
import com.daily.punch.ui.theme.MonoFamily

@Composable
fun HomeScreen(
    state: PunchUiState,
    syncStatus: SyncStatus,
    onPunch: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenTasks: () -> Unit,
    onCreateSyncFile: () -> Unit,
    onOpenSyncFile: () -> Unit,
) {
    var showSyncDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DailyColors.Black),
    ) {
        HomeTopBar(
            streak = state.selectedTask?.streak ?: 0,
            isPunchedToday = state.isPunchedToday,
            syncStatus = syncStatus,
            onOpenCalendar = onOpenCalendar,
            onOpenTasks = onOpenTasks,
            onOpenSync = { showSyncDialog = true },
        )

        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            val diameter = minOf(
                220.dp,
                maxWidth * 0.62f,
                maxHeight * 0.30f,
            ).coerceAtLeast(160.dp)
            val task = state.selectedTask

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                PunchButton(
                    recordedAtMillis = task?.todayTimestampMillis,
                    accentColor = Color(task?.colorArgb ?: AccentSwatches.first()),
                    diameter = diameter,
                    onPunch = onPunch,
                )

                if (task != null) {
                    Text(
                        text = task.name,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .offset(y = -(diameter / 2 + 26.dp))
                            .padding(horizontal = 32.dp),
                        color = DailyColors.Zinc,
                        fontFamily = MonoFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.sp,
                        letterSpacing = 2.6.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Text(
            text = state.today.stampLabel(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 18.dp),
            color = DailyColors.Zinc.copy(alpha = 0.82f),
            fontFamily = MonoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 10.sp,
            letterSpacing = 2.8.sp,
        )
    }

    if (showSyncDialog) {
        SyncDialog(
            syncStatus = syncStatus,
            onCreateSyncFile = onCreateSyncFile,
            onOpenSyncFile = onOpenSyncFile,
            onDismiss = { showSyncDialog = false },
        )
    }
}

@Composable
private fun HomeTopBar(
    streak: Int,
    isPunchedToday: Boolean,
    syncStatus: SyncStatus,
    onOpenCalendar: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenSync: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 22.dp, top = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            MenuPill(
                expanded = menuExpanded,
                onClick = { menuExpanded = true },
            )

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                modifier = Modifier
                    .background(DailyColors.Charcoal)
                    .border(
                        width = 1.dp,
                        color = DailyColors.Hairline,
                        shape = RoundedCornerShape(4.dp),
                    ),
                offset = DpOffset(x = 0.dp, y = 8.dp),
                shape = RoundedCornerShape(4.dp),
                containerColor = DailyColors.Charcoal,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
            ) {
                Box(modifier = Modifier.width(206.dp)) {
                    Column {
                        MenuAction(
                            label = "CALENDAR",
                            onClick = {
                                menuExpanded = false
                                onOpenCalendar()
                            },
                        )
                        MenuAction(
                            label = "TASKS",
                            onClick = {
                                menuExpanded = false
                                onOpenTasks()
                            },
                        )
                        MenuAction(
                            label = "SYNC",
                            onClick = {
                                menuExpanded = false
                                onOpenSync()
                            },
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp)
                                .height(1.dp)
                                .background(DailyColors.Hairline),
                        )
                        Text(
                            text = "SYNC // ${syncStatus.label}",
                            modifier = Modifier.padding(
                                start = 16.dp,
                                end = 16.dp,
                                top = 11.dp,
                                bottom = 13.dp,
                            ),
                            color = syncStatus.tintColor().copy(alpha = 0.72f),
                            fontFamily = MonoFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 8.sp,
                            letterSpacing = 1.6.sp,
                        )
                    }
                }
            }
        }

        Text(
            text = "STREAK // ${streak}D",
            color = if (isPunchedToday) DailyColors.OffWhite else DailyColors.Zinc,
            fontFamily = MonoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 10.sp,
            letterSpacing = 1.2.sp,
            modifier = Modifier.semantics {
                contentDescription = "Current streak, $streak days"
            },
        )
    }
}

@Composable
private fun MenuAction(
    label: String,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Text(
                text = label,
                color = DailyColors.OffWhite,
                fontFamily = MonoFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                letterSpacing = 1.6.sp,
                maxLines = 1,
            )
        },
        onClick = onClick,
        modifier = Modifier.height(46.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = 16.dp,
            vertical = 0.dp,
        ),
    )
}

@Composable
private fun MenuPill(
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val shape = CircleShape

    Row(
        modifier = Modifier
            .height(38.dp)
            .clip(shape)
            .background(DailyColors.Charcoal)
            .border(1.dp, DailyColors.Hairline, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .semantics {
                contentDescription = if (expanded) "Close menu" else "Open menu"
            }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(modifier = Modifier.size(width = 14.dp, height = 10.dp)) {
            val stroke = 1.2.dp.toPx()
            drawLine(
                color = DailyColors.OffWhite,
                start = Offset(0f, size.height * 0.28f),
                end = Offset(size.width, size.height * 0.28f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = DailyColors.OffWhite,
                start = Offset(0f, size.height * 0.72f),
                end = Offset(size.width, size.height * 0.72f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
        Spacer(modifier = Modifier.width(9.dp))
        Text(
            text = "MENU",
            color = DailyColors.OffWhite,
            fontFamily = MonoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 9.sp,
            letterSpacing = 1.5.sp,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PunchButton(
    recordedAtMillis: Long?,
    accentColor: Color,
    diameter: Dp,
    onPunch: () -> Unit,
) {
    val isRecorded = recordedAtMillis != null
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    val shape = CircleShape

    val scale by animateFloatAsState(
        targetValue = when {
            isRecorded -> 0.96f
            isPressed -> 0.972f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "punch-button-scale",
    )

    val fillColor by animateColorAsState(
        targetValue = if (isRecorded) DailyColors.RecordedSurface else accentColor,
        animationSpec = tween(durationMillis = 360),
        label = "punch-button-fill",
    )

    val borderColor by animateColorAsState(
        targetValue = if (isRecorded) {
            DailyColors.RecordedBorder
        } else {
            accentColor.copy(alpha = 0.90f)
        },
        animationSpec = tween(durationMillis = 360),
        label = "punch-button-border",
    )

    Box(
        modifier = Modifier
            .size(diameter)
            .scale(scale)
            .clip(shape)
            .background(fillColor)
            .border(1.dp, borderColor, shape)
            .combinedClickable(
                enabled = !isRecorded,
                role = androidx.compose.ui.semantics.Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onLongClickLabel = "Punch in",
                onLongClick = {
                    if (!isRecorded) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onPunch()
                    }
                },
                onClick = {
                    if (!isRecorded) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onPunch()
                    }
                },
            )
            .semantics {
                if (isRecorded) {
                    disabled()
                    contentDescription =
                        "Recorded today at ${recordedAtMillis?.timestampLabel().orEmpty()}"
                } else {
                    contentDescription = "Punch in"
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                color = if (isRecorded) {
                    Color.White.copy(alpha = 0.035f)
                } else {
                    Color.White.copy(alpha = 0.20f)
                },
                radius = size.minDimension / 2f - 1.5.dp.toPx(),
                style = Stroke(width = 1.dp.toPx()),
            )
            if (!isRecorded) {
                drawCircle(
                    color = Color.Black.copy(alpha = 0.08f),
                    radius = size.minDimension / 2f - 11.dp.toPx(),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
        }

        AnimatedContent(
            targetState = recordedAtMillis,
            contentAlignment = Alignment.Center,
            transitionSpec = {
                (
                    fadeIn(tween(240)) +
                        scaleIn(initialScale = 0.92f, animationSpec = tween(280))
                    ) togetherWith (
                    fadeOut(tween(130)) +
                        scaleOut(targetScale = 0.96f, animationSpec = tween(160))
                    )
            },
            label = "punch-button-content",
        ) { timestamp ->
            if (timestamp == null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "PUNCH IN",
                        color = DailyColors.OnOrange,
                        fontFamily = InterFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        letterSpacing = 0.8.sp,
                    )
                    Spacer(modifier = Modifier.height(7.dp))
                    Text(
                        text = "TAP TO RECORD",
                        color = DailyColors.OnOrange.copy(alpha = 0.62f),
                        fontFamily = MonoFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 8.sp,
                        letterSpacing = 2.1.sp,
                    )
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .background(DailyColors.Sage, CircleShape),
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = "RECORDED",
                            color = DailyColors.OffWhite,
                            fontFamily = InterFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            letterSpacing = 1.8.sp,
                        )
                    }
                    Spacer(modifier = Modifier.height(9.dp))
                    Text(
                        text = timestamp.timestampLabel(),
                        color = DailyColors.Zinc,
                        fontFamily = MonoFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        letterSpacing = 1.sp,
                    )
                }
            }
        }
    }
}
