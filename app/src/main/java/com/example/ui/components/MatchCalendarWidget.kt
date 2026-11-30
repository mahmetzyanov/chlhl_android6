package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.CachePolicy
import com.example.ui.theme.LocalChlhlColors
import com.example.ui.theme.TabularStatStyle
import com.example.ui.theme.TabularTimeStyle
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

object MatchCalendarHelper {
    private val dateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale("ru", "RU"))

    val weekdayHeadersRu: List<String> = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

    fun todayChelyabinsk(): LocalDate = LocalDate.now(CachePolicy.CHELYABINSK_ZONE)

    fun formatDateLabel(date: LocalDate): String = date.format(dateFormatter)

    fun parseDateLabel(raw: String?): LocalDate? {
        if (raw.isNullOrBlank()) return null
        return runCatching { LocalDate.parse(raw.trim(), dateFormatter) }.getOrNull()
    }

    fun shortWeekdayRu(date: LocalDate): String = when (date.dayOfWeek) {
        DayOfWeek.MONDAY -> "Пн"
        DayOfWeek.TUESDAY -> "Вт"
        DayOfWeek.WEDNESDAY -> "Ср"
        DayOfWeek.THURSDAY -> "Чт"
        DayOfWeek.FRIDAY -> "Пт"
        DayOfWeek.SATURDAY -> "Сб"
        DayOfWeek.SUNDAY -> "Вс"
    }

    fun shortMonthRu(month: Month): String = when (month) {
        Month.JANUARY -> "янв"
        Month.FEBRUARY -> "фев"
        Month.MARCH -> "мар"
        Month.APRIL -> "апр"
        Month.MAY -> "май"
        Month.JUNE -> "июн"
        Month.JULY -> "июл"
        Month.AUGUST -> "авг"
        Month.SEPTEMBER -> "сен"
        Month.OCTOBER -> "окт"
        Month.NOVEMBER -> "ноя"
        Month.DECEMBER -> "дек"
    }

    fun fullMonthYearRu(yearMonth: YearMonth): String {
        val monthName = when (yearMonth.month) {
            Month.JANUARY -> "Январь"
            Month.FEBRUARY -> "Февраль"
            Month.MARCH -> "Март"
            Month.APRIL -> "Апрель"
            Month.MAY -> "Май"
            Month.JUNE -> "Июнь"
            Month.JULY -> "Июль"
            Month.AUGUST -> "Август"
            Month.SEPTEMBER -> "Сентябрь"
            Month.OCTOBER -> "Октябрь"
            Month.NOVEMBER -> "Ноябрь"
            Month.DECEMBER -> "Декабрь"
        }
        return "$monthName ${yearMonth.year}"
    }

    /**
     * Строит плоскую сетку ячеек месяца с началом недели в понедельник.
     * Пустые ведущие/замыкающие ячейки представлены как null, число строк кратно 7.
     */
    fun buildMonthCells(yearMonth: YearMonth): List<LocalDate?> {
        val firstOfMonth = yearMonth.atDay(1)
        val leadingBlanks = firstOfMonth.dayOfWeek.value - 1 // Monday=1 -> 0 blanks
        val daysInMonth = yearMonth.lengthOfMonth()
        val cells = ArrayList<LocalDate?>(42)
        repeat(leadingBlanks) { cells.add(null) }
        for (day in 1..daysInMonth) {
            cells.add(yearMonth.atDay(day))
        }
        while (cells.size % 7 != 0) {
            cells.add(null)
        }
        return cells
    }
}

@Composable
fun MatchCalendarWidget(
    availableDatesForTab: List<Pair<String, Int>>,
    matchCountsByDateForTab: Map<String, Int>,
    matchCountsByDateAll: Map<String, Int>,
    selectedDateLabel: String?,
    onSelectDate: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalChlhlColors.current
    val today = remember { MatchCalendarHelper.todayChelyabinsk() }
    val todayLabel = remember(today) { MatchCalendarHelper.formatDateLabel(today) }
    val selectedDate = remember(selectedDateLabel) { MatchCalendarHelper.parseDateLabel(selectedDateLabel) }

    val defaultMonth = remember(selectedDate, availableDatesForTab, today) {
        val anchor = selectedDate
            ?: availableDatesForTab.firstOrNull()?.first?.let { MatchCalendarHelper.parseDateLabel(it) }
            ?: today
        YearMonth.from(anchor)
    }

    var expanded by rememberSaveable { mutableStateOf(false) }
    var displayedYear by rememberSaveable { mutableStateOf(defaultMonth.year) }
    var displayedMonthValue by rememberSaveable { mutableStateOf(defaultMonth.monthValue) }
    val displayedMonth = YearMonth.of(displayedYear, displayedMonthValue)

    LaunchedEffect(selectedDate) {
        if (selectedDate != null) {
            displayedYear = selectedDate.year
            displayedMonthValue = selectedDate.monthValue
        }
    }

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "calendar_chevron_rotation"
    )

    val stripDates = remember(availableDatesForTab, selectedDateLabel, matchCountsByDateForTab) {
        val list = availableDatesForTab.toMutableList()
        if (selectedDateLabel != null && list.none { it.first == selectedDateLabel }) {
            list.add(0, selectedDateLabel to (matchCountsByDateForTab[selectedDateLabel] ?: 0))
        }
        list
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("match_calendar_widget"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (selectedDateLabel != null || expanded) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                extended.cardBorder
            }
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Заголовок календаря + быстрые действия
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                    .testTag("calendar_toggle_header"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selectedDateLabel != null) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = null,
                            tint = if (selectedDateLabel != null) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (selectedDate != null) {
                            "${MatchCalendarHelper.formatDateLabel(selectedDate)} (${MatchCalendarHelper.shortWeekdayRu(selectedDate)})"
                        } else if (selectedDateLabel != null) {
                            selectedDateLabel
                        } else {
                            "Календарь матчей"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitleText = when {
                        selectedDateLabel != null -> {
                            val count = matchCountsByDateForTab[selectedDateLabel] ?: 0
                            if (count > 0) "Выбран день · матчей: $count" else "На эту дату матчей нет"
                        }
                        availableDatesForTab.isNotEmpty() -> {
                            "Игровых дней: ${availableDatesForTab.size} · нажмите для выбора даты"
                        }
                        else -> "Нажмите, чтобы выбрать дату"
                    }
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selectedDateLabel != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (selectedDateLabel != null) {
                    IconButton(
                        onClick = { onSelectDate(null) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("calendar_clear_date_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Сбросить выбранную дату",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    TextButton(
                        onClick = {
                            displayedYear = today.year
                            displayedMonthValue = today.monthValue
                            onSelectDate(todayLabel)
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("calendar_today_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Today,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Сегодня",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("calendar_expand_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Свернуть календарь" else "Развернуть календарь",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.rotate(chevronRotation)
                    )
                }
            }

            // Быстрая горизонтальная лента игровых дат
            if (stripDates.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("match_date_strip")
                ) {
                    item(key = "all_dates") {
                        QuickDateCard(
                            topLabel = "Все",
                            mainLabel = "даты",
                            count = availableDatesForTab.sumOf { it.second },
                            selected = selectedDateLabel == null,
                            isToday = false,
                            onClick = { onSelectDate(null) },
                            tag = "date_strip_all"
                        )
                    }
                    items(stripDates, key = { it.first }) { (dateLabel, count) ->
                        val parsed = MatchCalendarHelper.parseDateLabel(dateLabel)
                        val topText = parsed?.let { MatchCalendarHelper.shortWeekdayRu(it) } ?: "Дата"
                        val mainText = parsed?.let {
                            "${it.dayOfMonth} ${MatchCalendarHelper.shortMonthRu(it.month)}"
                        } ?: dateLabel.split(".").take(2).joinToString(".")
                        QuickDateCard(
                            topLabel = topText,
                            mainLabel = mainText,
                            count = count,
                            selected = selectedDateLabel == dateLabel,
                            isToday = dateLabel == todayLabel,
                            onClick = {
                                onSelectDate(if (selectedDateLabel == dateLabel) null else dateLabel)
                            },
                            tag = "date_strip_$dateLabel"
                        )
                    }
                }
            }

            // Раскрываемая сетка календаря на месяц
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(animationSpec = tween(240)) + fadeIn(animationSpec = tween(200)),
                exit = shrinkVertically(animationSpec = tween(200)) + fadeOut(animationSpec = tween(160))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("calendar_month_grid")
                ) {
                    HorizontalDivider(color = extended.cardBorder)
                    Spacer(modifier = Modifier.height(6.dp))

                    // Навигация по месяцам
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = {
                                val prev = displayedMonth.minusMonths(1)
                                displayedYear = prev.year
                                displayedMonthValue = prev.monthValue
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("calendar_prev_month_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Предыдущий месяц"
                            )
                        }

                        Text(
                            text = MatchCalendarHelper.fullMonthYearRu(displayedMonth),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("calendar_month_title")
                        )

                        IconButton(
                            onClick = {
                                val next = displayedMonth.plusMonths(1)
                                displayedYear = next.year
                                displayedMonthValue = next.monthValue
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("calendar_next_month_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Следующий месяц"
                            )
                        }
                    }

                    // Дни недели (Пн..Вс)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        MatchCalendarHelper.weekdayHeadersRu.forEachIndexed { idx, dayName ->
                            val isWeekend = idx >= 5
                            Text(
                                text = dayName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isWeekend) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Сетка чисел месяца
                    val cells = remember(displayedYear, displayedMonthValue) {
                        MatchCalendarHelper.buildMonthCells(displayedMonth)
                    }
                    cells.chunked(7).forEach { week ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            week.forEach { date ->
                                if (date == null) {
                                    Spacer(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                    )
                                } else {
                                    val label = MatchCalendarHelper.formatDateLabel(date)
                                    val tabMatchCount = matchCountsByDateForTab[label] ?: 0
                                    val anyMatchCount = matchCountsByDateAll[label] ?: 0
                                    val isSelected = selectedDateLabel == label
                                    val isToday = date == today

                                    CalendarDayCell(
                                        dayNumber = date.dayOfMonth,
                                        isSelected = isSelected,
                                        isToday = isToday,
                                        tabMatchCount = tabMatchCount,
                                        hasOtherTabMatches = tabMatchCount == 0 && anyMatchCount > 0,
                                        onClick = {
                                            onSelectDate(if (isSelected) null else label)
                                        },
                                        tag = "calendar_day_$label",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(color = extended.cardBorder)

                    // Легенда + быстрые действия внизу календаря
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Text(
                                    text = "Есть матчи",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                )
                                Text(
                                    text = "Сегодня",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (displayedMonth != YearMonth.from(today) || selectedDateLabel != todayLabel) {
                                TextButton(
                                    onClick = {
                                        displayedYear = today.year
                                        displayedMonthValue = today.monthValue
                                        onSelectDate(todayLabel)
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Text(
                                        text = "Сегодня",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                            if (selectedDateLabel != null) {
                                TextButton(
                                    onClick = { onSelectDate(null) },
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier.height(40.dp)
                                ) {
                                    Text(
                                        text = "Все даты",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickDateCard(
    topLabel: String,
    mainLabel: String,
    count: Int,
    selected: Boolean,
    isToday: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val extended = LocalChlhlColors.current
    val bgColor = when {
        selected -> MaterialTheme.colorScheme.primary
        isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }
    val borderColor = when {
        selected -> MaterialTheme.colorScheme.primary
        isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
        else -> extended.cardBorder
    }
    val primaryTextColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = if (selected) {
        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = Modifier
            .height(54.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = topLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = secondaryTextColor
                )
                Text(
                    text = mainLabel,
                    style = TabularTimeStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    color = primaryTextColor
                )
            }
            if (count > 0) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                ) {
                    Text(
                        text = count.toString(),
                        style = TabularStatStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    dayNumber: Int,
    isSelected: Boolean,
    isToday: Boolean,
    tabMatchCount: Int,
    hasOtherTabMatches: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    val containerColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        tabMatchCount > 0 -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.surface
    }
    val textColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        tabMatchCount > 0 -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(containerColor)
            .then(
                if (isToday && !isSelected) {
                    Modifier.border(
                        width = 1.5.dp,
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(10.dp)
                    )
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = dayNumber.toString(),
                style = TabularStatStyle.copy(
                    fontSize = 13.sp,
                    fontWeight = if (isSelected || tabMatchCount > 0 || isToday) FontWeight.Bold else FontWeight.Normal
                ),
                color = textColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            when {
                tabMatchCount > 0 -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        val dotCount = tabMatchCount.coerceAtMost(3)
                        repeat(dotCount) {
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.primary
                                    )
                            )
                        }
                    }
                }
                hasOtherTabMatches -> {
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
                                else MaterialTheme.colorScheme.outline
                            )
                    )
                }
                else -> {
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }
}
