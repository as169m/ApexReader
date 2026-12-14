package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.database.ReadingGoalEntity
import com.example.engine.statistics.DailyReadingPoint
import com.example.engine.statistics.ReadingStatsSummary
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.SoftLavender

@Composable
fun StatisticsScreen(
    stats: ReadingStatsSummary,
    goals: List<ReadingGoalEntity>,
    achievementsEnabled: Boolean,
    onSaveGoal: (ReadingGoalEntity) -> Unit,
    onDeleteGoal: (ReadingGoalEntity) -> Unit
) {
    var showAddGoalDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column {
                Text("Reading Statistics", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "Recorded strictly from your real reading sessions on this device",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Top Metric Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatTile("Today", "${stats.todayMinutes} min", "Avg ${stats.averageSessionMinutes}m / session", Modifier.weight(1f))
                    StatTile("This Week", "${stats.weekMinutes} min", "${stats.monthMinutes}m this month", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatTile("Reading Streak", "${stats.currentStreakDays} days", "Best: ${stats.longestStreakDays} days", Modifier.weight(1f), accent = ChampagneGold)
                    StatTile("Books Finished", "${stats.booksCompleted}", "${stats.currentlyReadingCount} reading · ${stats.booksStarted} started", Modifier.weight(1f), accent = SoftLavender)
                }
            }
        }

        // 7-Day Reading Minutes Bar Chart
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Last 7 Days", style = MaterialTheme.typography.titleMedium)
                        Text("${stats.weekMinutes} min total", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    WeeklyReadingBarChart(points = stats.last7Days)
                }
            }
        }

        // 28-Day Reading Calendar Heatmap
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("28-Day Reading Activity", style = MaterialTheme.typography.titleMedium)
                    val weeks = stats.heatmap28Days.chunked(7)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        weeks.forEach { week ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                week.forEach { mins ->
                                    val intensity = when {
                                        mins >= 45 -> 1f
                                        mins >= 20 -> 0.72f
                                        mins >= 5 -> 0.42f
                                        mins > 0 -> 0.22f
                                        else -> 0f
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1.4f)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(
                                                if (intensity > 0f) MaterialTheme.colorScheme.primary.copy(alpha = intensity)
                                                else MaterialTheme.colorScheme.surfaceVariant
                                            )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Reading Goals Section
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Reading Goals", style = MaterialTheme.typography.titleLarge)
                    TextButton(
                        onClick = { showAddGoalDialog = true },
                        modifier = Modifier.testTag("stats_add_goal_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Goal")
                    }
                }

                goals.forEach { goal ->
                    val currentValue = when (goal.type) {
                        "DAILY_MINUTES" -> stats.todayMinutes
                        "WEEKLY_MINUTES" -> stats.weekMinutes
                        "MONTHLY_BOOKS", "ANNUAL_BOOKS" -> stats.booksCompleted
                        else -> stats.todayMinutes
                    }
                    val unit = if (goal.type.contains("MINUTES")) "min" else "books"
                    val pct = (currentValue.toFloat() / goal.targetValue.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(goal.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "$currentValue / ${goal.targetValue} $unit",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(onClick = { onDeleteGoal(goal) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete goal", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            LinearProgressIndicator(
                                progress = { pct },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Optional Achievements
        if (achievementsEnabled) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Milestones", style = MaterialTheme.typography.titleLarge)
                    stats.achievements.forEach { ach ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (ach.unlocked) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else Color.Transparent,
                                    RoundedCornerShape(14.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (ach.unlocked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (ach.id.contains("streak")) Icons.Filled.LocalFireDepartment else Icons.Filled.EmojiEvents,
                                        contentDescription = null,
                                        tint = if (ach.unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ach.title, style = MaterialTheme.typography.titleSmall)
                                    Text(ach.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    ach.progressLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (ach.unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddGoalDialog) {
        var goalType by remember { mutableStateOf("DAILY_MINUTES") }
        var goalTitle by remember { mutableStateOf("Daily Reading Habit") }
        var targetText by remember { mutableStateOf("30") }

        AlertDialog(
            onDismissRequest = { showAddGoalDialog = false },
            title = { Text("Create Reading Goal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("DAILY_MINUTES" to "Daily Min", "WEEKLY_MINUTES" to "Weekly Min", "ANNUAL_BOOKS" to "Yearly Books").forEach { (id, lbl) ->
                            FilterChip(
                                selected = goalType == id,
                                onClick = {
                                    goalType = id
                                    goalTitle = when (id) {
                                        "DAILY_MINUTES" -> "Daily Reading"
                                        "WEEKLY_MINUTES" -> "Weekly Reading"
                                        else -> "Annual Books"
                                    }
                                },
                                label = { Text(lbl) }
                            )
                        }
                    }
                    OutlinedTextField(value = goalTitle, onValueChange = { goalTitle = it }, label = { Text("Goal Name") }, singleLine = true)
                    OutlinedTextField(value = targetText, onValueChange = { targetText = it.filter { c -> c.isDigit() } }, label = { Text("Target Value") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val target = targetText.toIntOrNull()?.coerceAtLeast(1) ?: 20
                    onSaveGoal(ReadingGoalEntity(type = goalType, title = goalTitle.ifBlank { "Reading Goal" }, targetValue = target))
                    showAddGoalDialog = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showAddGoalDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    caption: String,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = accent)
            Text(caption, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WeeklyReadingBarChart(points: List<DailyReadingPoint>) {
    val maxVal = (points.maxOfOrNull { it.minutes } ?: 10).coerceAtLeast(10)
    val barColorTop = MaterialTheme.colorScheme.primary
    val barColorBottom = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp)
        ) {
            if (points.isEmpty()) return@Canvas
            val barSlot = size.width / points.size
            val barWidth = (barSlot * 0.48f).coerceAtMost(36.dp.toPx())
            points.forEachIndexed { idx, pt ->
                val cx = idx * barSlot + barSlot * 0.5f
                val left = cx - barWidth * 0.5f
                // Background track
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, 8f),
                    size = Size(barWidth, size.height - 8f),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                val ratio = (pt.minutes.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                val barH = (size.height - 8f) * ratio
                if (barH > 2f) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(barColorTop, barColorBottom)),
                        topLeft = Offset(left, size.height - barH),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            points.forEach { pt ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(pt.dayLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${pt.minutes}m", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
