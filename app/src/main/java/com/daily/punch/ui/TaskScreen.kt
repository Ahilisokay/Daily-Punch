package com.daily.punch.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daily.punch.ui.theme.AccentSwatches
import com.daily.punch.ui.theme.DailyColors
import com.daily.punch.ui.theme.InterFamily
import com.daily.punch.ui.theme.MonoFamily

@Composable
fun TaskScreen(
    state: PunchUiState,
    onBack: () -> Unit,
    onSelectTask: (Long) -> Unit,
    onCreateTask: (String, Int) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onMoveTask: (Long, Int) -> Unit,
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<TaskSummary?>(null) }
    val canDelete = state.tasks.size > 1

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DailyColors.Black),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleGlyphButton(
                contentDescription = "Back",
                glyph = Glyph.Back,
                onClick = onBack,
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "TASKS",
                color = DailyColors.Zinc,
                fontFamily = MonoFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 9.sp,
                letterSpacing = 2.2.sp,
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        NewTaskBar(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            onClick = { showCreateDialog = true },
        )

        Spacer(modifier = Modifier.height(18.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(
                items = state.tasks,
                key = { task -> task.id },
            ) { task ->
                val index = state.tasks.indexOfFirst { it.id == task.id }
                TaskRow(
                    task = task,
                    isActive = task.id == state.selectedTaskId,
                    canMoveUp = index > 0,
                    canMoveDown = index in 0 until state.tasks.lastIndex,
                    canDelete = canDelete,
                    onSelect = { onSelectTask(task.id) },
                    onMove = { delta -> onMoveTask(task.id, delta) },
                    onDelete = { pendingDelete = task },
                )
            }
        }
    }

    if (showCreateDialog) {
        CreateTaskDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name, color ->
                onCreateTask(name, color)
                showCreateDialog = false
            },
        )
    }

    pendingDelete?.let { task ->
        DeleteTaskDialog(
            task = task,
            onDismiss = { pendingDelete = null },
            onConfirm = {
                onDeleteTask(task.id)
                pendingDelete = null
            },
        )
    }
}

@Composable
private fun NewTaskBar(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val shape = RoundedCornerShape(3.dp)
    val background = if (isPressed) DailyColors.RecordedSurface else DailyColors.Charcoal
    val scale = if (isPressed) 0.994f else 1f

    Box(
        modifier = modifier
            .height(52.dp)
            .scale(scale)
            .clip(shape)
            .background(background)
            .border(1.dp, DailyColors.RecordedBorder, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "+ NEW TASK",
            color = DailyColors.OffWhite,
            fontFamily = MonoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            letterSpacing = 2.2.sp,
        )
    }
}

@Composable
private fun TaskRow(
    task: TaskSummary,
    isActive: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    canDelete: Boolean,
    onSelect: () -> Unit,
    onMove: (Int) -> Unit,
    onDelete: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(3.dp)
    val accent = Color(task.colorArgb)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(DailyColors.Charcoal)
            .border(
                width = 1.dp,
                color = if (isActive) accent.copy(alpha = 0.62f) else DailyColors.Hairline,
                shape = shape,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onSelect,
            )
            .semantics {
                selected = isActive
                contentDescription =
                    "${task.name}, ${task.totalDays} days completed" +
                    if (isActive) ", active task" else ""
            }
            .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(accent, CircleShape),
        )
        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = task.name,
                color = DailyColors.OffWhite,
                fontFamily = InterFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                letterSpacing = 0.4.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${task.totalDays} DAYS",
                    color = DailyColors.Zinc,
                    fontFamily = MonoFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 9.sp,
                    letterSpacing = 1.3.sp,
                )
                if (isActive) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ACTIVE",
                        color = accent.copy(alpha = 0.80f),
                        fontFamily = MonoFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 8.sp,
                        letterSpacing = 1.3.sp,
                    )
                }
            }
        }

        ReorderControl(
            up = true,
            enabled = canMoveUp,
            onClick = { onMove(-1) },
        )
        ReorderControl(
            up = false,
            enabled = canMoveDown,
            onClick = { onMove(1) },
        )

        Box(
            modifier = Modifier
                .size(32.dp)
                .clickable(
                    enabled = canDelete,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onDelete,
                )
                .semantics {
                    contentDescription = "Delete ${task.name}"
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "×",
                color = if (canDelete) DailyColors.Zinc else DailyColors.Future,
                fontFamily = MonoFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 19.sp,
            )
        }
    }
}

@Composable
private fun ReorderControl(
    up: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(width = 26.dp, height = 24.dp)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                contentDescription = if (up) "Move up" else "Move down"
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (up) "▲" else "▼",
            color = if (enabled) DailyColors.OffWhite else DailyColors.Future.copy(alpha = 0.6f),
            fontFamily = MonoFamily,
            fontSize = 9.sp,
        )
    }
}

@Composable
private fun CreateTaskDialog(
    onDismiss: () -> Unit,
    onCreate: (String, Int) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var color by remember { mutableIntStateOf(AccentSwatches.first()) }
    val canCreate = name.isNotBlank()

    MatteDialog(onDismissRequest = onDismiss) {
        DialogTitle(text = "NEW TASK")
        Spacer(modifier = Modifier.height(14.dp))

        BasicTextField(
            value = name,
            onValueChange = { value ->
                name = value.uppercase().take(PunchViewModel.MAX_TASK_NAME_LENGTH)
            },
            singleLine = true,
            textStyle = TextStyle(
                color = DailyColors.OffWhite,
                fontFamily = MonoFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                letterSpacing = 1.4.sp,
            ),
            cursorBrush = SolidColor(DailyColors.SafetyOrange),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    if (canCreate) onCreate(name.trim().uppercase(), color)
                },
            ),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { innerTextField ->
                val fieldShape = RoundedCornerShape(3.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(fieldShape)
                        .background(DailyColors.Black)
                        .border(1.dp, DailyColors.Hairline, fieldShape)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (name.isEmpty()) {
                        Text(
                            text = "TASK NAME",
                            color = DailyColors.Zinc,
                            fontFamily = MonoFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 10.sp,
                            letterSpacing = 1.6.sp,
                        )
                    }
                    innerTextField()
                }
            },
        )

        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "COLOR",
            color = DailyColors.Zinc,
            fontFamily = MonoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 8.sp,
            letterSpacing = 1.6.sp,
        )
        Spacer(modifier = Modifier.height(10.dp))

        AccentSwatches.chunked(5).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                row.forEach { argb ->
                    ColorSwatch(
                        argb = argb,
                        selected = argb == color,
                        onClick = { color = argb },
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        Spacer(modifier = Modifier.height(6.dp))
        DialogDivider()
        Spacer(modifier = Modifier.height(16.dp))

        DialogButton(
            label = "CANCEL",
            onClick = onDismiss,
        )
        Spacer(modifier = Modifier.height(8.dp))
        DialogButton(
            label = "CREATE",
            primary = true,
            enabled = canCreate,
            onClick = { onCreate(name.trim().uppercase(), color) },
        )
    }
}

@Composable
private fun ColorSwatch(
    argb: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .size(34.dp)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) DailyColors.OffWhite else DailyColors.Hairline,
                shape = CircleShape,
            )
            .padding(if (selected) 4.dp else 0.dp)
            .clip(CircleShape)
            .background(Color(argb))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics {
                contentDescription = "Task color"
                this.selected = selected
            },
    )
}

@Composable
private fun DeleteTaskDialog(
    task: TaskSummary,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    MatteDialog(onDismissRequest = onDismiss) {
        DialogTitle(text = "DELETE TASK & ALL HISTORY?")
        Spacer(modifier = Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(Color(task.colorArgb), CircleShape),
            )
            Spacer(modifier = Modifier.width(9.dp))
            Text(
                text = task.name,
                color = DailyColors.OffWhite,
                fontFamily = MonoFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                letterSpacing = 1.6.sp,
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "${task.totalDays} PUNCHED " +
                (if (task.totalDays == 1) "DAY" else "DAYS") +
                " WILL BE REMOVED PERMANENTLY.",
            color = DailyColors.Zinc,
            fontFamily = MonoFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 9.sp,
            lineHeight = 15.sp,
            letterSpacing = 0.8.sp,
        )
        Spacer(modifier = Modifier.height(18.dp))
        DialogDivider()
        Spacer(modifier = Modifier.height(16.dp))
        DialogButton(
            label = "CANCEL",
            onClick = onDismiss,
        )
        Spacer(modifier = Modifier.height(8.dp))
        DialogButton(
            label = "DELETE",
            destructive = true,
            onClick = onConfirm,
        )
    }
}
