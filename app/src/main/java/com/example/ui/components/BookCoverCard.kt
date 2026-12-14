package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.database.BookEntity
import com.example.core.model.CoverStyle
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PlayfairDisplayFamily
import java.io.File
import kotlin.math.abs

/**
 * Renders either the real extracted EPUB/PDF cover image via Coil or a museum-grade
 * typographic cover in one of 6 editorial styles, complete with book spine lighting crease,
 * format badge, favorite star, and reading progress strip.
 */
@Composable
fun BookCoverView(
    book: BookEntity,
    modifier: Modifier = Modifier,
    showProgressStrip: Boolean = true,
    showFormatBadge: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    val coverExists = remember(book.coverPath) {
        book.coverPath.isNotBlank() && File(book.coverPath).exists()
    }
    val style = CoverStyle.fromId(book.coverStyleId)
    val palette = remember(book.title, style) { coverGradientFor(book.title, style) }

    val shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 10.dp, bottomEnd = 10.dp)

    Box(
        modifier = modifier
            .aspectRatio(0.67f)
            .shadow(elevation = 8.dp, shape = shape, clip = false)
            .clip(shape)
            .background(Brush.linearGradient(palette))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        if (coverExists) {
            AsyncImage(
                model = File(book.coverPath),
                contentDescription = "Cover of ${book.title}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            GeneratedEditorialCover(book = book, style = style)
        }

        // Physical hardcover spine lighting crease on the left edge
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(12.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.42f),
                            Color.White.copy(alpha = 0.16f),
                            Color.Black.copy(alpha = 0.18f),
                            Color.Transparent
                        )
                    )
                )
        )

        // Subtle outer border sheen
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(0.75.dp, Color.White.copy(alpha = 0.14f), shape)
        )

        // Format badge top-right
        if (showFormatBadge) {
            Surface(
                color = Color.Black.copy(alpha = 0.62f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
            ) {
                Text(
                    text = book.format,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    ),
                    color = ChampagneGold,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }

        // Favorite / Private icon top-left
        if (book.isFavorite || book.isPrivate) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 10.dp, top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (book.isFavorite) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = "Favorite",
                        tint = ChampagneGold,
                        modifier = Modifier.size(14.dp)
                    )
                }
                if (book.isPrivate) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Private",
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        // Bottom reading progress ribbon
        if (showProgressStrip && book.progress > 0.005f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(Color.Black.copy(alpha = 0.45f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(book.progress.coerceIn(0f, 1f))
                        .background(ChampagneGold)
                )
            }
        }
    }
}

@Composable
private fun GeneratedEditorialCover(book: BookEntity, style: CoverStyle) {
    val accent = when (style) {
        CoverStyle.VINTAGE -> Color(0xFFD8B27A)
        CoverStyle.TECHNICAL -> Color(0xFF7DD3FC)
        CoverStyle.MODERN -> Color(0xFFE5B978)
        else -> Color(0xFFF3DEC0)
    }

    Box(modifier = Modifier.fillMaxSize().padding(start = 14.dp, end = 10.dp, top = 24.dp, bottom = 14.dp)) {
        // Decorative frame rule for classic / vintage styles
        if (style == CoverStyle.CLASSIC || style == CoverStyle.VINTAGE) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    color = accent.copy(alpha = 0.28f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f)
                )
                drawLine(
                    color = accent.copy(alpha = 0.55f),
                    start = Offset(14f, size.height * 0.68f),
                    end = Offset(size.width - 14f, size.height * 0.68f),
                    strokeWidth = 2f
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = book.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = if (style == CoverStyle.TECHNICAL) JetBrainsMonoFamily else PlayfairDisplayFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    lineHeight = 16.sp
                ),
                color = Color(0xFFF7F4EE),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(4.dp))

            Column {
                if (book.author.isNotBlank()) {
                    Text(
                        text = book.author,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = accent.copy(alpha = 0.9f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (book.progress > 0.01f) {
                    Text(
                        text = "${(book.progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = Color.White.copy(alpha = 0.65f)
                    )
                }
            }
        }
    }
}

private fun coverGradientFor(seed: String, style: CoverStyle): List<Color> {
    if (style == CoverStyle.DARK_PRO) {
        return listOf(Color(0xFF23252D), Color(0xFF131419))
    }
    if (style == CoverStyle.TECHNICAL) {
        return listOf(Color(0xFF142838), Color(0xFF0C1722))
    }
    if (style == CoverStyle.VINTAGE) {
        return listOf(Color(0xFF4F3424), Color(0xFF2B1A11))
    }
    val palettes = listOf(
        listOf(Color(0xFF3E2920), Color(0xFF1F130E)), // Mahogany
        listOf(Color(0xFF1D332B), Color(0xFF0E1B16)), // British Racing Green
        listOf(Color(0xFF202A42), Color(0xFF101626)), // Midnight Navy
        listOf(Color(0xFF44242F), Color(0xFF221017)), // Oxblood Velvet
        listOf(Color(0xFF312A3E), Color(0xFF191522)), // Aubergine
        listOf(Color(0xFF3A3422), Color(0xFF1E1A10))  // Antique Bronze
    )
    return palettes[abs(seed.hashCode()) % palettes.size]
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "Unknown"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> String.format("%.1f MB", mb)
        kb >= 1.0 -> String.format("%.0f KB", kb)
        else -> "$bytes B"
    }
}

fun formatDuration(seconds: Long): String {
    if (seconds < 60L) return "${seconds}s"
    val mins = seconds / 60L
    val hrs = mins / 60L
    val remMins = mins % 60L
    return if (hrs > 0) "${hrs}h ${remMins}m" else "${mins}m"
}
