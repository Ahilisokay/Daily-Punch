package com.daily.punch.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.daily.punch.ui.theme.DailyColors
import com.daily.punch.ui.theme.MonoFamily
import java.time.LocalDate
import java.time.YearMonth

private const val CalendarColumns = 7
private const val CalendarRows = 6
private val WeekdayLabels = listOf("M", "T", "W", "T", "F", "S", "S")

@Composable
fun CalendarScreen(
    state: PunchUiState,
    onBack: () -> Unit,
) {
    val today = state.today
    val currentMonth = YearMonth.from(today)
    val earliestDate = state.tasks.minOfOrNull { it.startDate }
    val earliestMonth = earliestDate?.let(YearMonth::from) ?: currentMonth

    var visibleYear by rememberSaveable { mutableStateOf(today.year) }
    var visibleMonthValue by rememberSaveable { mutableStateOf(today.monthValue) }
    var selectedEpochDay by rememberSaveable { mutableStateOf(today.toEpochDay()) }
    val visibleMonth = YearMonth.of(visibleYear, visibleMonthValue)

    LaunchedEffect(today, earliestMonth) {
        when {
            visibleMonth > currentMonth -> {
                visibleYear = currentMonth.year
                visibleMonthValue = currentMonth.monthValue
            }

            visibleMonth < earliestMonth -> {
                visibleYear = earliestMonth.year
                visibleMonthValue = earliestMonth.monthValue
            }
        }
    }

    fun moveMonth(months: Long) {
        val target = visibleMonth.plusMonths(months)
        if (target in earliestMonth..currentMonth) {
            visibleYear = target.year
            visibleMonthValue = target.monthValue
        }
    }

    val punchedDays = remember(state.entriesByTask) {
        val days = HashSet<Long>()
        state.entriesByTask.values.forEach { entries ->
            days.addAll(entries.keys)
        }
        days
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DailyColors.Black)
            .navigationBarsPadding(),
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
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(modifier = Modifier.height(18.dp))

            MonthNavigator(
                month = visibleMonth,
                canGoBack = visibleMonth > earliestMonth,
                canGoForward = visibleMonth < currentMonth,
                onPrevious = { moveMonth(-1L) },
                onNext = { moveMonth(1L) },
            )

            Spacer(modifier = Modifier.height(16.dp))

            CalendarCard(
                month = visibleMonth,
                today = today,
                punchedDays = punchedDays,
                tasks = state.tasks,
                selectedEpochDay = selectedEpochDay,
                onSelectDate = { selectedEpochDay = it },
            )

            SummaryStrip(
                totalPunched = state.totalPunched,
                missedDays = state.missedDays,
            )

            DateDetailCard(
                selectedDate = LocalDate.ofEpochDay(selectedEpochDay),
                today = today,
                tasks = state.tasks,
                entriesByTask = state.entriesByTask,
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun MonthNavigator(
    month: YearMonth,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlainGlyphButton(
            contentDescription = "Previous month",
            glyph = Glyph.Left,
            enabled = canGoBack,
            onClick = onPrevious,
        )

        Text(
            text = month.atDay(1).monthHeaderLabel(),
            modifier = Modifier.weight(1f),
            color = DailyColors.OffWhite,
            fontFamily = MonoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 15.sp,
            letterSpacing = 1.8.sp,
            textAlign = TextAlign.Center,
        )

        PlainGlyphButton(
            contentDescription = "Next month",
            glyph = Glyph.Right,
            enabled = canGoForward,
            onClick = onNext,
        )
    }
}

@Composable
private fun CalendarCard(
    month: YearMonth,
    today: LocalDate,
    punchedDays: Set<Long>,
    tasks: List<TaskSummary>,
    selectedEpochDay: Long,
    onSelectDate: (Long) -> Unit,
) {
    val shape = RoundedCornerShape(3.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(shape)
            .background(DailyColors.Charcoal)
            .border(1.dp, DailyColors.Hairline, shape)
            .padding(horizontal = 10.dp, vertical = 14.dp),
    ) {
        WeekdayHeader()

        Spacer(modifier = Modifier.height(7.dp))

        CalendarGrid(
            month = month,
            today = today,
            punchedDays = punchedDays,
            tasks = tasks,
            selectedEpochDay = selectedEpochDay,
            onSelectDate = onSelectDate,
        )
    }
}

@Composable
private fun WeekdayHeader() {
    Row(modifier = Modifier.fillMaxWidth()) {
        WeekdayLabels.forEach { label ->
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                color = DailyColors.Zinc,
                fontFamily = MonoFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 9.sp,
                letterSpacing = 1.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun CalendarGrid(
    month: YearMonth,
    today: LocalDate,
    punchedDays: Set<Long>,
    tasks: List<TaskSummary>,
    selectedEpochDay: Long,
    onSelectDate: (Long) -> Unit,
) {
    val leadingBlanks = month.atDay(1).dayOfWeek.value - 1
    val daysInMonth = month.lengthOfMonth()
    val todayEpochDay = today.toEpochDay()

    Column(modifier = Modifier.fillMaxWidth()) {
        repeat(CalendarRows) { row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                repeat(CalendarColumns) { column ->
                    val cellIndex = row * CalendarColumns + column
                    val dayNumber = cellIndex - leadingBlanks + 1

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (dayNumber in 1..daysInMonth) {
                            val date = month.atDay(dayNumber)
                            val epochDay = date.toEpochDay()
                            val isFuture = epochDay > todayEpochDay
                            val anyTaskExisted = tasks.any { it.startDate <= date }

                            DayCell(
                                date = date,
                                epochDay = epochDay,
                                hasActivity = punchedDays.contains(epochDay),
                                anyTaskExisted = anyTaskExisted,
                                isToday = epochDay == todayEpochDay,
                                isFuture = isFuture,
                                isSelected = epochDay == selectedEpochDay,
                                onClick = { onSelectDate(epochDay) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    epochDay: Long,
    hasActivity: Boolean,
    anyTaskExisted: Boolean,
    isToday: Boolean,
    isFuture: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(4.dp)

    val textColor = when {
        isFuture -> DailyColors.Future.copy(alpha = 0.55f)
        hasActivity -> DailyColors.OffWhite
        !anyTaskExisted -> DailyColors.Future
        else -> DailyColors.Zinc
    }

    val markerColor = when {
        hasActivity -> DailyColors.OffWhite
        isToday -> DailyColors.SafetyOrange
        else -> null
    }

    val description = buildString {
        append(date.fullLabel())
        when {
            isFuture -> append(", upcoming")
            hasActivity -> append(", activity recorded")
            !anyTaskExisted -> append(", no tasks tracked yet")
            else -> append(", no activity")
        }
        if (isToday) append(", today")
    }

    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(shape)
            .then(
                if (isSelected) {
                    Modifier.border(1.dp, DailyColors.OffWhite, shape)
                } else {
                    Modifier
                },
            )
            .clickable(
                enabled = !isFuture,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                contentDescription = description
                selected = isSelected
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = date.dayOfMonth.toString(),
                color = textColor,
                fontFamily = MonoFamily,
                fontWeight = if (hasActivity) FontWeight.Bold else FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 12.sp,
            )
            if (markerColor != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .size(2.5.dp)
                        .background(markerColor, CircleShape),
                )
            }
        }
    }
}

@Composable
private fun SummaryStrip(
    totalPunched: Int,
    missedDays: Int,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(DailyColors.Hairline),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            SummaryStat(
                label = "TOTAL PUNCHED",
                value = totalPunched,
                valueColor = DailyColors.OffWhite,
                alignEnd = false,
            )
            SummaryStat(
                label = "MISSED DAYS",
                value = missedDays,
                valueColor = if (missedDays > 0) {
                    DailyColors.MissedText
                } else {
                    DailyColors.OffWhite
                },
                alignEnd = true,
            )
        }
    }
}

@Composable
private fun SummaryStat(
    label: String,
    value: Int,
    valueColor: Color,
    alignEnd: Boolean,
) {
    Column(
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
    ) {
        Text(
            text = label,
            color = DailyColors.Zinc,
            fontFamily = MonoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 9.sp,
            letterSpacing = 1.5.sp,
        )
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = value.toString().padStart(2, '0'),
            color = valueColor,
            fontFamily = MonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            letterSpacing = 0.5.sp,
        )
    }
}

@Composable
private fun DateDetailCard(
    selectedDate: LocalDate,
    today: LocalDate,
    tasks: List<TaskSummary>,
    entriesByTask: Map<Long, Map<Long, Long>>,
) {
    val existingTasks = tasks.filter { !it.startDate.isAfter(selectedDate) }
    val epochDay = selectedDate.toEpochDay()
    val shape = RoundedCornerShape(3.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 16.dp)
            .clip(shape)
            .background(DailyColors.Charcoal)
            .border(1.dp, DailyColors.Hairline, shape)
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = selectedDate.detailLabel(),
                color = DailyColors.OffWhite,
                fontFamily = MonoFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                letterSpacing = 1.6.sp,
            )
            Spacer(modifier = Modifier.weight(1f))
            if (selectedDate == today) {
                Text(
                    text = "TODAY",
                    color = DailyColors.Zinc,
                    fontFamily = MonoFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 8.sp,
                    letterSpacing = 1.6.sp,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(DailyColors.Hairline),
        )

        if (existingTasks.isEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "NO TASKS TRACKED",
                color = DailyColors.Zinc,
                fontFamily = MonoFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 9.sp,
                letterSpacing = 1.6.sp,
            )
            Spacer(modifier = Modifier.height(4.dp))
        } else {
            existingTasks.forEach { task ->
                DetailTaskRow(
                    task = task,
                    selectedDate = selectedDate,
                    today = today,
                    timestampMillis = entriesByTask[task.id]?.get(epochDay),
                )
            }
        }
    }
}

@Composable
private fun DetailTaskRow(
    task: TaskSummary,
    selectedDate: LocalDate,
    today: LocalDate,
    timestampMillis: Long?,
) {
    val accent = Color(task.colorArgb)
    val isMissed = timestampMillis == null && selectedDate.isBefore(today)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .background(
                    color = if (isMissed) accent.copy(alpha = 0.35f) else accent,
                    shape = CircleShape,
                ),
        )
        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = task.name,
            modifier = Modifier.weight(1f),
            color = if (isMissed) DailyColors.Zinc else DailyColors.OffWhite,
            fontFamily = MonoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 10.sp,
            letterSpacing = 1.4.sp,
            maxLines = 1,
        )

        when {
            timestampMillis != null -> {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "PUNCHED",
                        color = DailyColors.Sage,
                        fontFamily = MonoFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 8.sp,
                        letterSpacing = 1.6.sp,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = timestampMillis.timestampLabel(),
                        color = DailyColors.OffWhite,
                        fontFamily = MonoFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.sp,
                        letterSpacing = 0.8.sp,
                    )
                }
            }

            isMissed -> {
                Text(
                    text = "MISSED",
                    color = DailyColors.MissedText,
                    fontFamily = MonoFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 8.sp,
                    letterSpacing = 1.6.sp,
                )
            }

            else -> {
                Text(
                    text = "OPEN",
                    color = DailyColors.Zinc,
                    fontFamily = MonoFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 8.sp,
                    letterSpacing = 1.6.sp,
                )
            }
        }
    }
}
