package com.example.ui

import com.example.data.Order
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Reusable automatic calendar rollover model:
 * - Current month: grouped directly by Date (newest first)
 * - Completed months of current year: automatically rolled into Month folders
 * - Completed previous years: automatically rolled into Year folders -> Month folders -> Date folders
 */
internal data class RolloverDatedOrder(
    val order: Order,
    val timestampMillis: Long,
    val year: Int,
    val month: Int, // Calendar.JANUARY (0) .. Calendar.DECEMBER (11)
    val day: Int
)

internal data class RolloverDateBucket(
    val year: Int,
    val month: Int,
    val day: Int,
    val dateLabel: String,
    val weekdayLabel: String,
    val orders: List<RolloverDatedOrder>
) {
    val sortKey: Int get() = year * 10000 + (month + 1) * 100 + day
    val key: String get() = "d_${year}_${month}_$day"
    val totalAmount: Double get() = orders.sumOf { it.order.grandTotal }
}

internal data class RolloverMonthBucket(
    val year: Int,
    val month: Int,
    val monthLabel: String,
    val dateBuckets: List<RolloverDateBucket>
) {
    val sortKey: Int get() = year * 100 + (month + 1)
    val key: String get() = "m_${year}_$month"
    val orderCount: Int get() = dateBuckets.sumOf { it.orders.size }
    val dayCount: Int get() = dateBuckets.size
    val totalAmount: Double get() = dateBuckets.sumOf { it.totalAmount }
}

internal data class RolloverYearBucket(
    val year: Int,
    val monthBuckets: List<RolloverMonthBucket>
) {
    val key: String get() = "y_$year"
    val orderCount: Int get() = monthBuckets.sumOf { it.orderCount }
    val monthCount: Int get() = monthBuckets.size
    val totalAmount: Double get() = monthBuckets.sumOf { it.totalAmount }
}

internal data class AutoRolloverTimeline(
    val currentYear: Int,
    val currentMonth: Int,
    val currentMonthLabel: String,
    val currentMonthDates: List<RolloverDateBucket>,
    val completedMonthsCurrentYear: List<RolloverMonthBucket>,
    val completedYears: List<RolloverYearBucket>
) {
    val isEmpty: Boolean
        get() = currentMonthDates.isEmpty() &&
            completedMonthsCurrentYear.isEmpty() &&
            completedYears.isEmpty()
}

internal sealed interface RolloverArchiveLevel {
    data object Root : RolloverArchiveLevel
    data class YearFolder(val year: Int) : RolloverArchiveLevel
    data class MonthFolder(val year: Int, val month: Int, val fromYearFolder: Boolean) : RolloverArchiveLevel
    data class DateFolder(
        val year: Int,
        val month: Int,
        val day: Int,
        val fromMonthFolder: Boolean,
        val fromYearFolder: Boolean
    ) : RolloverArchiveLevel
}

internal fun formatRolloverDateLabel(year: Int, month: Int, day: Int): Pair<String, String> {
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month)
        set(Calendar.DAY_OF_MONTH, day)
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
    }
    val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
    val dayFmt = SimpleDateFormat("EEEE", Locale.ENGLISH)
    return dateFmt.format(cal.time) to dayFmt.format(cal.time)
}

internal fun formatRolloverMonthLabel(year: Int, month: Int): String {
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    return SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(cal.time)
}

internal fun buildAutoRolloverTimeline(
    orders: List<Order>,
    clockMillis: Long,
    timestampSelector: (Order) -> Long = { ord ->
        if (ord.orderDateMillis > 0L) ord.orderDateMillis else ord.placedDateTimeMillis()
    }
): AutoRolloverTimeline {
    val nowCal = Calendar.getInstance().apply { timeInMillis = clockMillis }
    val currentYear = nowCal.get(Calendar.YEAR)
    val currentMonth = nowCal.get(Calendar.MONTH)

    val cal = Calendar.getInstance()
    val dated = orders.map { ord ->
        val ts = timestampSelector(ord).takeIf { it > 0L } ?: clockMillis
        cal.timeInMillis = ts
        RolloverDatedOrder(
            order = ord,
            timestampMillis = ts,
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH),
            day = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun buildDateBuckets(list: List<RolloverDatedOrder>): List<RolloverDateBucket> =
        list.groupBy { Triple(it.year, it.month, it.day) }
            .map { (k, dayOrders) ->
                val (dateLbl, weekdayLbl) = formatRolloverDateLabel(k.first, k.second, k.third)
                RolloverDateBucket(
                    year = k.first,
                    month = k.second,
                    day = k.third,
                    dateLabel = dateLbl,
                    weekdayLabel = weekdayLbl,
                    orders = dayOrders.sortedByDescending { it.timestampMillis }
                )
            }
            .sortedByDescending { it.sortKey }

    val currentMonthDates = buildDateBuckets(
        dated.filter { it.year == currentYear && it.month == currentMonth }
    )

    val completedMonthsCurrentYear = dated
        .filter { it.year == currentYear && it.month != currentMonth }
        .groupBy { it.month }
        .map { (m, monthOrders) ->
            RolloverMonthBucket(
                year = currentYear,
                month = m,
                monthLabel = formatRolloverMonthLabel(currentYear, m),
                dateBuckets = buildDateBuckets(monthOrders)
            )
        }
        .sortedByDescending { it.sortKey }

    val completedYears = dated
        .filter { it.year != currentYear }
        .groupBy { it.year }
        .map { (yr, yearOrders) ->
            val months = yearOrders
                .groupBy { it.month }
                .map { (m, monthOrders) ->
                    RolloverMonthBucket(
                        year = yr,
                        month = m,
                        monthLabel = formatRolloverMonthLabel(yr, m),
                        dateBuckets = buildDateBuckets(monthOrders)
                    )
                }
                .sortedByDescending { it.sortKey }
            RolloverYearBucket(year = yr, monthBuckets = months)
        }
        .sortedByDescending { it.year }

    return AutoRolloverTimeline(
        currentYear = currentYear,
        currentMonth = currentMonth,
        currentMonthLabel = formatRolloverMonthLabel(currentYear, currentMonth),
        currentMonthDates = currentMonthDates,
        completedMonthsCurrentYear = completedMonthsCurrentYear,
        completedYears = completedYears
    )
}
