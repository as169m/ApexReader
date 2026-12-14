package com.example.engine.statistics

import com.example.core.database.BookEntity
import com.example.core.database.ReadingSessionEntity
import java.util.Calendar
import java.util.concurrent.TimeUnit

data class DailyReadingPoint(
    val dayLabel: String,
    val minutes: Int,
    val dayStartMillis: Long
)

data class AchievementStatus(
    val id: String,
    val title: String,
    val description: String,
    val unlocked: Boolean,
    val progressLabel: String
)

data class ReadingStatsSummary(
    val todayMinutes: Int = 0,
    val weekMinutes: Int = 0,
    val monthMinutes: Int = 0,
    val totalMinutes: Int = 0,
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val averageSessionMinutes: Int = 0,
    val booksStarted: Int = 0,
    val booksCompleted: Int = 0,
    val currentlyReadingCount: Int = 0,
    val last7Days: List<DailyReadingPoint> = emptyList(),
    val heatmap28Days: List<Int> = List(28) { 0 },
    val achievements: List<AchievementStatus> = emptyList()
)

/**
 * Pure statistics calculation engine strictly derived from real ReadingSessionEntity
 * and BookEntity records (zero fabricated stats).
 */
object ReadingStatisticsEngine {

    fun compute(
        books: List<BookEntity>,
        sessions: List<ReadingSessionEntity>,
        vocabularyCount: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): ReadingStatsSummary {
        val todayStart = startOfDayMillis(nowMillis)
        val weekStart = todayStart - TimeUnit.DAYS.toMillis(6)
        val monthStart = todayStart - TimeUnit.DAYS.toMillis(29)

        val todaySec = sessions.filter { it.startedAt >= todayStart }.sumOf { it.activeDurationSeconds }
        val weekSec = sessions.filter { it.startedAt >= weekStart }.sumOf { it.activeDurationSeconds }
        val monthSec = sessions.filter { it.startedAt >= monthStart }.sumOf { it.activeDurationSeconds }
        val totalSec = sessions.sumOf { it.activeDurationSeconds }

        val avgSessionMin = if (sessions.isNotEmpty()) {
            ((totalSec / sessions.size) / 60L).toInt().coerceAtLeast(if (totalSec > 0) 1 else 0)
        } else 0

        // Group sessions by day index (days since epoch in local timezone)
        val secondsByDay = mutableMapOf<Long, Long>()
        for (s in sessions) {
            val dayKey = startOfDayMillis(s.startedAt)
            secondsByDay[dayKey] = (secondsByDay[dayKey] ?: 0L) + s.activeDurationSeconds
        }

        // Last 7 days bar chart
        val dayLabels = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        val cal = Calendar.getInstance()
        val last7 = (6 downTo 0).map { offset ->
            val dayMillis = todayStart - TimeUnit.DAYS.toMillis(offset.toLong())
            cal.timeInMillis = dayMillis
            val label = dayLabels[cal.get(Calendar.DAY_OF_WEEK) - 1]
            val mins = ((secondsByDay[dayMillis] ?: 0L) / 60L).toInt()
            DailyReadingPoint(dayLabel = label, minutes = mins, dayStartMillis = dayMillis)
        }

        // Last 28 days heatmap minutes
        val heatmap = (27 downTo 0).map { offset ->
            val dayMillis = todayStart - TimeUnit.DAYS.toMillis(offset.toLong())
            ((secondsByDay[dayMillis] ?: 0L) / 60L).toInt()
        }

        // Current & longest streak (days with >= 60s active reading)
        val activeDays = secondsByDay.filterValues { it >= 60L }.keys.sorted()
        var longestStreak = 0
        var run = 0
        var prevDay: Long? = null
        for (d in activeDays) {
            if (prevDay != null && (d - prevDay) in TimeUnit.HOURS.toMillis(20)..TimeUnit.HOURS.toMillis(28)) {
                run++
            } else {
                run = 1
            }
            if (run > longestStreak) longestStreak = run
            prevDay = d
        }

        var currentStreak = 0
        var checkDay = if ((secondsByDay[todayStart] ?: 0L) >= 60L) {
            todayStart
        } else {
            todayStart - TimeUnit.DAYS.toMillis(1)
        }
        while ((secondsByDay[checkDay] ?: 0L) >= 60L) {
            currentStreak++
            checkDay -= TimeUnit.DAYS.toMillis(1)
        }

        val booksStarted = books.count { it.progress > 0.01f || it.lastOpenedAt > 0L }
        val booksCompleted = books.count { it.progress >= 0.99f || it.completedAt > 0L }
        val currentlyReading = books.count { it.progress in 0.01f..0.989f && !it.isArchived }
        val totalHours = (totalSec / 3600L).toInt()

        val achievements = listOf(
            AchievementStatus(
                id = "first_book",
                title = "Curator's Shelf",
                description = "Add your first book to Apex Reader",
                unlocked = books.isNotEmpty(),
                progressLabel = "${books.size.coerceAtMost(1)}/1"
            ),
            AchievementStatus(
                id = "first_complete",
                title = "Final Chapter",
                description = "Finish reading your first book",
                unlocked = booksCompleted >= 1,
                progressLabel = "${booksCompleted.coerceAtMost(1)}/1"
            ),
            AchievementStatus(
                id = "streak_7",
                title = "Seven-Day Ritual",
                description = "Maintain a 7-day reading streak",
                unlocked = longestStreak >= 7,
                progressLabel = "${longestStreak.coerceAtMost(7)}/7 days"
            ),
            AchievementStatus(
                id = "ten_books",
                title = "Devoted Bibliophile",
                description = "Complete 10 books in your library",
                unlocked = booksCompleted >= 10,
                progressLabel = "${booksCompleted.coerceAtMost(10)}/10"
            ),
            AchievementStatus(
                id = "vocab_25",
                title = "Lexicon Builder",
                description = "Collect 25 vocabulary words",
                unlocked = vocabularyCount >= 25,
                progressLabel = "${vocabularyCount.coerceAtMost(25)}/25"
            ),
            AchievementStatus(
                id = "hours_100",
                title = "Century of Reading",
                description = "Accumulate 100 hours of active reading",
                unlocked = totalHours >= 100,
                progressLabel = "${totalHours.coerceAtMost(100)}/100 hrs"
            )
        )

        return ReadingStatsSummary(
            todayMinutes = (todaySec / 60L).toInt(),
            weekMinutes = (weekSec / 60L).toInt(),
            monthMinutes = (monthSec / 60L).toInt(),
            totalMinutes = (totalSec / 60L).toInt(),
            currentStreakDays = currentStreak,
            longestStreakDays = longestStreak,
            averageSessionMinutes = avgSessionMin,
            booksStarted = booksStarted,
            booksCompleted = booksCompleted,
            currentlyReadingCount = currentlyReading,
            last7Days = last7,
            heatmap28Days = heatmap,
            achievements = achievements
        )
    }

    private fun startOfDayMillis(timestamp: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timestamp
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }
}
