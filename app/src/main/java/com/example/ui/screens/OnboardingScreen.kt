package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.model.PageTurnAnimationStyle
import com.example.core.model.ReaderSettings
import com.example.core.model.ReaderThemes
import com.example.ui.theme.ReaderFontOption

@Composable
fun OnboardingScreen(
    settings: ReaderSettings,
    onUpdateSettings: ((ReaderSettings) -> ReaderSettings) -> Unit,
    onSaveDailyGoalMinutes: (Int) -> Unit,
    onImportBookNow: () -> Unit,
    onComplete: (includeWelcomeGuide: Boolean) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var includeGuideBook by remember { mutableStateOf(true) }
    var dailyGoalMinutes by remember { mutableFloatStateOf(20f) }

    val selectedTheme = ReaderThemes.byId(settings.themeId)
    val selectedFont = ReaderFontOption.fromId(settings.fontId)
    val selectedAnim = PageTurnAnimationStyle.fromId(settings.animationStyleId)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Skip bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) { idx ->
                    Box(
                        modifier = Modifier
                            .height(4.dp)
                            .width(if (idx == step) 28.dp else 10.dp)
                            .clip(CircleShape)
                            .background(
                                if (idx == step) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline
                            )
                    )
                }
            }
            TextButton(
                onClick = { onComplete(includeGuideBook) },
                modifier = Modifier.testTag("onboarding_skip_button")
            ) {
                Text("Skip", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        AnimatedContent(
            targetState = step,
            modifier = Modifier.weight(1f),
            label = "onboarding_step"
        ) { currentStep ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                when (currentStep) {
                    0 -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(22.dp))
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_onboarding_hero_1797286861756),
                                contentDescription = "Warm library reading desk",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(18.dp)
                            ) {
                                Text(
                                    text = "APEX READER",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Every Book. Every Page.\nYour World.",
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = Color(0xFFF5F5F4)
                                )
                            }
                        }

                        Text(
                            text = "A calm, offline-first sanctuary for your PDF and EPUB books—crafted to feel like fine paper in your hands.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OnboardingHighlightRow(
                            title = "Realistic 3D Page Turning",
                            subtitle = "Drag corners to curl pages smoothly with dynamic shadows and paper grain."
                        )
                        OnboardingHighlightRow(
                            title = "Zero Cloud Lock-In",
                            subtitle = "No accounts, no ads, no broad storage permissions. Your library stays private on your device."
                        )
                        OnboardingHighlightRow(
                            title = "Deep Study & Read Aloud",
                            subtitle = "Highlights, marginalia notes, vocabulary flashcards, full-text search, and offline Text-to-Speech."
                        )
                    }

                    1 -> {
                        Text("Craft Your Reading Surface", style = MaterialTheme.typography.headlineLarge)
                        Text(
                            "Preview paper tones, serif typefaces, and page-turn physics.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Live paper preview card
                        Surface(
                            color = selectedTheme.paperColor,
                            shape = RoundedCornerShape(18.dp),
                            tonalElevation = 4.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                Text(
                                    text = "CHAPTER I",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = selectedTheme.secondaryTextColor
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "“A great book asks for nothing more than unhurried attention, warm paper, and crisp ink.”",
                                    fontFamily = selectedFont.family,
                                    fontSize = 17.sp,
                                    lineHeight = 27.sp,
                                    color = selectedTheme.textColor
                                )
                            }
                        }

                        Text("Reading Theme", style = MaterialTheme.typography.titleMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(ReaderThemes.all.take(8)) { preset ->
                                val isSelected = preset.id == settings.themeId
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onUpdateSettings { it.copy(themeId = preset.id) } }
                                        .padding(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(preset.paperColor)
                                            .border(
                                                width = if (isSelected) 2.5.dp else 1.dp,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSelected) {
                                            Icon(Icons.Filled.Check, contentDescription = null, tint = preset.textColor, modifier = Modifier.size(20.dp))
                                        } else {
                                            Text("Aa", fontSize = 13.sp, color = preset.textColor, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        preset.name.substringBefore(" "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Text("Typeface", style = MaterialTheme.typography.titleMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ReaderFontOption.entries) { opt ->
                                val active = opt.id == settings.fontId
                                Surface(
                                    color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .border(
                                            1.dp,
                                            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onUpdateSettings { it.copy(fontId = opt.id) } }
                                ) {
                                    Text(
                                        text = opt.displayName,
                                        fontFamily = opt.family,
                                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }

                        Text("Page-Turn Style", style = MaterialTheme.typography.titleMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(
                                listOf(
                                    PageTurnAnimationStyle.REALISTIC_CURL,
                                    PageTurnAnimationStyle.BOOK_FLIP,
                                    PageTurnAnimationStyle.HORIZONTAL_SLIDE,
                                    PageTurnAnimationStyle.INSTANT
                                )
                            ) { anim ->
                                val active = anim == selectedAnim
                                Surface(
                                    color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .border(
                                            1.dp,
                                            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onUpdateSettings { it.copy(animationStyleId = anim.id) } }
                                ) {
                                    Text(
                                        text = anim.displayName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }

                    2 -> {
                        Text("Begin Your Library", style = MaterialTheme.typography.headlineLarge)
                        Text(
                            "Set a gentle daily reading rhythm and choose how you'd like to populate your bookshelf.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Daily Reading Goal", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${dailyGoalMinutes.toInt()} min / day",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Slider(
                                    value = dailyGoalMinutes,
                                    onValueChange = { dailyGoalMinutes = it },
                                    valueRange = 5f..90f,
                                    steps = 16
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { includeGuideBook = !includeGuideBook }
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = includeGuideBook,
                                    onCheckedChange = { includeGuideBook = it }
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Add Built-in EPUB 3 Guide Book", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "\"The Craft of Deep Reading\" — a real multi-chapter EPUB 3 file to try page curl, highlights, and read-aloud immediately.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = onImportBookNow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("onboarding_import_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null)
                            Spacer(Modifier.width(10.dp))
                            Text("Import PDF / EPUB From Device")
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }

        // Bottom Continue / Start button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (step > 0) {
                TextButton(onClick = { step-- }) {
                    Text("Back")
                }
            } else {
                Spacer(Modifier.width(48.dp))
            }

            Button(
                onClick = {
                    if (step < 2) {
                        step++
                    } else {
                        onSaveDailyGoalMinutes(dailyGoalMinutes.toInt())
                        onComplete(includeGuideBook)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("onboarding_next_button")
            ) {
                Icon(
                    imageVector = if (step < 2) Icons.AutoMirrored.Filled.ArrowForward else Icons.Filled.AutoStories,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(if (step < 2) "Continue" else "Enter Library")
            }
        }
    }
}

@Composable
private fun OnboardingHighlightRow(title: String, subtitle: String) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
