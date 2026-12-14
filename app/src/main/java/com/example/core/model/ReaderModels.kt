package com.example.core.model

import androidx.compose.ui.graphics.Color

enum class BookFormat(val label: String, val mimeTypes: List<String>, val extensions: List<String>) {
    PDF("PDF", listOf("application/pdf"), listOf("pdf")),
    EPUB("EPUB", listOf("application/epub+zip", "application/epub"), listOf("epub")),
    TXT("TXT", listOf("text/plain"), listOf("txt")),
    MARKDOWN("MD", listOf("text/markdown", "text/x-markdown"), listOf("md", "markdown"));

    companion object {
        fun fromExtensionOrMime(fileName: String, mimeType: String?): BookFormat? {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            entries.find { ext in it.extensions }?.let { return it }
            if (mimeType != null) {
                entries.find { mimeType.lowercase() in it.mimeTypes }?.let { return it }
            }
            return null
        }
    }
}

enum class ImportMode(val displayName: String, val description: String) {
    COPY("Copy to Library", "Copies the book into Apex Reader's private storage so it remains available even if moved."),
    REFERENCE("Keep in Original Location", "Links to the original file via Android Storage Access. Removing it from Apex Reader will not delete the original file.")
}

enum class CoverStyle(val id: String, val displayName: String) {
    CLASSIC("classic", "Classic Book"),
    MODERN("modern", "Modern Minimal"),
    VINTAGE("vintage", "Vintage"),
    DARK_PRO("dark_pro", "Dark Professional"),
    GRADIENT("gradient", "Editorial Gradient"),
    TECHNICAL("technical", "Technical Manual");

    companion object {
        fun fromId(id: String): CoverStyle = entries.find { it.id == id } ?: CLASSIC
    }
}

enum class LibraryViewMode(val displayName: String) {
    BOOKSHELF("Bookshelf"),
    GRID("Cover Grid"),
    LIST("Detailed List"),
    COMPACT("Compact List")
}

enum class BookshelfStyle(val id: String, val displayName: String, val plankTop: Long, val plankBottom: Long, val edgeColor: Long, val backdrop: Long) {
    CLASSIC_WOOD("classic_wood", "Classic Oak", 0xFF6B4423, 0xFF4A2C13, 0xFF361E0B, 0xFF1A1410),
    DARK_WALNUT("dark_walnut", "Dark Walnut", 0xFF3E2719, 0xFF28180F, 0xFF1A0F09, 0xFF120D0A),
    MODERN_MINIMAL("modern_minimal", "Modern Minimal", 0xFF2C2C32, 0xFF202026, 0xFF16161B, 0xFF101114),
    AMOLED_BLACK("amoled_black", "AMOLED Black", 0xFF18181D, 0xFF0E0E12, 0xFF060608, 0xFF000000),
    WHITE_CONTEMPORARY("white_contemporary", "White Studio", 0xFFE8E4DC, 0xFFD4CFC4, 0xFFBFB9AC, 0xFFF5F2EC);

    companion object {
        fun fromId(id: String): BookshelfStyle = entries.find { it.id == id } ?: DARK_WALNUT
    }
}

enum class LibraryFilter(val label: String) {
    ALL("All"),
    CURRENTLY_READING("Reading"),
    UNREAD("Unread"),
    COMPLETED("Completed"),
    FAVORITES("Favorites"),
    PDF("PDF"),
    EPUB("EPUB"),
    TXT("Text"),
    ARCHIVED("Archived")
}

enum class LibrarySort(val label: String) {
    LAST_READ("Last Read"),
    DATE_ADDED("Date Added"),
    TITLE("Title A–Z"),
    AUTHOR("Author"),
    PROGRESS("Progress"),
    FILE_SIZE("File Size")
}

enum class PageTurnAnimationStyle(val id: String, val displayName: String, val subtitle: String) {
    REALISTIC_CURL("curl", "Realistic 3D Page Curl", "Interactive finger-following curved paper with backside & fold shadow"),
    BOOK_FLIP("flip", "Classic Book Flip", "3D hinge rotation around book spine"),
    HORIZONTAL_SLIDE("slide_h", "Horizontal Slide", "Smooth horizontal page glide"),
    VERTICAL_SLIDE("slide_v", "Vertical Slide", "Vertical page transition"),
    FADE("fade", "Soft Crossfade", "Gentle opacity dissolve"),
    PAPER_FOLD("fold", "Paper Fold", "Creased folding panel transition"),
    INSTANT("instant", "Instant Change", "Zero motion for low power & accessibility"),
    CONTINUOUS_SCROLL("scroll", "Continuous Scroll", "Uninterrupted vertical scroll");

    companion object {
        fun fromId(id: String): PageTurnAnimationStyle = entries.find { it.id == id } ?: REALISTIC_CURL
    }
}

enum class ReaderTextAlignment(val id: String, val displayName: String) {
    START("start", "Left"),
    JUSTIFY("justify", "Justified"),
    CENTER("center", "Centered");

    companion object {
        fun fromId(id: String): ReaderTextAlignment = entries.find { it.id == id } ?: JUSTIFY
    }
}

enum class HighlightStyle(val id: String, val displayName: String) {
    BACKGROUND("background", "Highlight"),
    UNDERLINE("underline", "Underline"),
    STRIKETHROUGH("strikethrough", "Strikethrough"),
    COLORED_UNDERLINE("colored_underline", "Accent Line");

    companion object {
        fun fromId(id: String): HighlightStyle = entries.find { it.id == id } ?: BACKGROUND
    }
}

enum class HighlightColorOption(val id: String, val label: String, val colorLong: Long) {
    YELLOW("yellow", "Amber", 0xFFF5D76E),
    GREEN("green", "Sage", 0xFF86EFAC),
    BLUE("blue", "Sky", 0xFF93C5FD),
    PINK("pink", "Rose", 0xFFF9A8D4),
    ORANGE("orange", "Apricot", 0xFFFDBA74),
    PURPLE("purple", "Iris", 0xFFD8B4FE);

    companion object {
        fun fromId(id: String): HighlightColorOption = entries.find { it.id == id } ?: YELLOW
    }
}

/**
 * 15 curated reading themes matching the Apex Reader visual identity.
 */
data class ReaderThemePreset(
    val id: String,
    val name: String,
    val paperHex: Long,
    val textHex: Long,
    val secondaryTextHex: Long,
    val linkHex: Long,
    val highlightHex: Long,
    val isDark: Boolean,
    val hasPaperGrain: Boolean = true,
    val pdfInvert: Boolean = false
) {
    val paperColor: Color get() = Color(paperHex)
    val textColor: Color get() = Color(textHex)
    val secondaryTextColor: Color get() = Color(secondaryTextHex)
    val linkColor: Color get() = Color(linkHex)
    val highlightColor: Color get() = Color(highlightHex)
}

object ReaderThemes {
    val all: List<ReaderThemePreset> = listOf(
        ReaderThemePreset("kindle_cream", "Kindle Cream", 0xFFF5ECD9, 0xFF302820, 0xFF786B5B, 0xFF9A5B13, 0xFFF5D76E, false, true),
        ReaderThemePreset("classic_white", "Classic White", 0xFFFCFCFA, 0xFF1A1A1A, 0xFF6B6B6B, 0xFF1D4ED8, 0xFFFDE68A, false, false),
        ReaderThemePreset("warm_sepia", "Warm Sepia", 0xFFEFE1C6, 0xFF3B2B1E, 0xFF7D6550, 0xFF8B4513, 0xFFECC96B, false, true),
        ReaderThemePreset("vintage_paper", "Vintage Paper", 0xFFE5D4B3, 0xFF2D2118, 0xFF6E5945, 0xFF7C3E18, 0xFFE5BA5A, false, true),
        ReaderThemePreset("soft_ivory", "Soft Ivory", 0xFFF8F4EB, 0xFF2B2723, 0xFF756D65, 0xFF2563EB, 0xFFF7DD7E, false, true),
        ReaderThemePreset("dark_charcoal", "Dark Charcoal", 0xFF1C1C20, 0xFFE4E2DD, 0xFF96938D, 0xFFE5B978, 0xFF6B5A28, true, false, pdfInvert = true),
        ReaderThemePreset("midnight_amoled", "Midnight AMOLED", 0xFF000000, 0xFFD8D6D0, 0xFF807D77, 0xFFE5B978, 0xFF5A4A1F, true, false, pdfInvert = true),
        ReaderThemePreset("forest_green", "Forest Green", 0xFF14221B, 0xFFDCE8DF, 0xFF8FA896, 0xFF86EFAC, 0xFF2B593F, true, false, pdfInvert = true),
        ReaderThemePreset("ocean_blue", "Ocean Blue", 0xFF101D2C, 0xFFDCE7F3, 0xFF88A0BA, 0xFF7DD3FC, 0xFF234B6E, true, false, pdfInvert = true),
        ReaderThemePreset("lavender", "Lavender Mist", 0xFFF2EEF9, 0xFF29223B, 0xFF6B5E88, 0xFF6D28D9, 0xFFD8B4FE, false, false),
        ReaderThemePreset("coffee_brown", "Coffee Roast", 0xFF231A14, 0xFFEADBC8, 0xFFA68E79, 0xFFE5B978, 0xFF694E2C, true, true, pdfInvert = true),
        ReaderThemePreset("minimal_gray", "Minimal Gray", 0xFFE9EAEC, 0xFF202226, 0xFF636870, 0xFF2563EB, 0xFFFCE07A, false, false),
        ReaderThemePreset("high_contrast", "High Contrast", 0xFF000000, 0xFFFFFFFF, 0xFFCCCCCC, 0xFFFFD700, 0xFF665200, true, false, pdfInvert = true),
        ReaderThemePreset("eye_comfort_amber", "Eye Comfort Amber", 0xFF221A10, 0xFFF2D8A7, 0xFFB09364, 0xFFF59E0B, 0xFF5C4319, true, true, pdfInvert = true),
        ReaderThemePreset("custom", "Custom Theme", 0xFFF3EFE6, 0xFF26231F, 0xFF6E675F, 0xFFB45309, 0xFFF5D76E, false, true)
    )

    fun byId(id: String, customPaper: Long = 0xFFF3EFE6, customText: Long = 0xFF26231F): ReaderThemePreset {
        if (id == "custom") {
            val isDark = luminance(customPaper) < 0.35
            return ReaderThemePreset(
                id = "custom",
                name = "Custom Theme",
                paperHex = customPaper,
                textHex = customText,
                secondaryTextHex = if (isDark) 0xFF9E9A94 else 0xFF6E675F,
                linkHex = if (isDark) 0xFFE5B978 else 0xFF9A5B13,
                highlightHex = if (isDark) 0xFF6B5A28 else 0xFFF5D76E,
                isDark = isDark,
                hasPaperGrain = true,
                pdfInvert = isDark
            )
        }
        return all.find { it.id == id } ?: all.first()
    }

    private fun luminance(argb: Long): Double {
        val r = ((argb shr 16) and 0xFF) / 255.0
        val g = ((argb shr 8) and 0xFF) / 255.0
        val b = (argb and 0xFF) / 255.0
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }
}

data class ReaderSettings(
    val themeId: String = "kindle_cream",
    val customPaperHex: Long = 0xFFF3EFE6,
    val customTextHex: Long = 0xFF26231F,
    val fontId: String = "literata",
    val fontSizeSp: Float = 18f,
    val lineHeightMultiplier: Float = 1.55f,
    val marginHorizontalDp: Int = 22,
    val paragraphSpacingDp: Int = 12,
    val letterSpacingEm: Float = 0.01f,
    val textAlignmentId: String = "justify",
    val animationStyleId: String = "curl",
    val animationDurationMs: Int = 420,
    val foldShadowIntensity: Float = 0.75f,
    val reducedMotion: Boolean = false,
    val paperTextureEnabled: Boolean = true,
    val bindingShadowEnabled: Boolean = true,
    val stackedEdgesEnabled: Boolean = true,
    val dualPageLandscape: Boolean = true,
    val warmOverlayStrength: Float = 0f,
    val customBrightness: Float = -1f, // -1f means follow system brightness
    val keepScreenAwake: Boolean = true,
    val showClockAndBattery: Boolean = true,
    val showReadingFooter: Boolean = true,
    val readingRulerEnabled: Boolean = false,
    val volumeKeysTurnPage: Boolean = true,
    val appThemeId: String = "classic_library",
    val bookshelfStyleId: String = "dark_walnut",
    val defaultImportMode: ImportMode = ImportMode.COPY,
    val onboardingCompleted: Boolean = false,
    val achievementsEnabled: Boolean = true,
    val privatePinHash: String = "",
    val ttsSpeed: Float = 1.0f,
    val ttsPitch: Float = 1.0f
)

data class TocEntry(
    val index: Int,
    val title: String,
    val href: String,
    val level: Int = 0,
    val pageIndex: Int = 0
)

data class BookSearchHit(
    val chapterIndex: Int,
    val chapterTitle: String,
    val pageIndex: Int,
    val charOffset: Int,
    val excerpt: String,
    val matchLength: Int
)
