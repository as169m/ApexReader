package com.example.engine.backup

import android.util.Base64
import com.example.core.database.BackupPayload
import com.example.core.database.BookEntity
import com.example.core.database.BookNoteEntity
import com.example.core.database.BookmarkEntity
import com.example.core.database.HighlightEntity
import com.example.core.database.ReadingPositionEntity
import com.example.core.database.ReadingSessionEntity
import com.example.core.database.VocabularyWordEntity
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Authenticated AES-256-GCM encrypted portable backup & restore engine
 * using PBKDF2WithHmacSHA256 key derivation and random salt/IV.
 */
object BackupEngine {
    private const val FORMAT_VERSION = 1
    private const val PBKDF2_ITERATIONS = 65_536
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    fun encryptRawBytes(plainBytes: ByteArray, passphrase: String): ByteArray {
        require(passphrase.length >= 4) { "Passphrase must be at least 4 characters." }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plainBytes)
        return ByteArray(SALT_BYTES + IV_BYTES + ciphertext.size).apply {
            System.arraycopy(salt, 0, this, 0, SALT_BYTES)
            System.arraycopy(iv, 0, this, SALT_BYTES, IV_BYTES)
            System.arraycopy(ciphertext, 0, this, SALT_BYTES + IV_BYTES, ciphertext.size)
        }
    }

    fun decryptRawBytes(packed: ByteArray, passphrase: String): ByteArray {
        require(packed.size > SALT_BYTES + IV_BYTES) { "Corrupted encrypted payload." }
        val salt = packed.copyOfRange(0, SALT_BYTES)
        val iv = packed.copyOfRange(SALT_BYTES, SALT_BYTES + IV_BYTES)
        val ciphertext = packed.copyOfRange(SALT_BYTES + IV_BYTES, packed.size)
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    fun encryptBackup(payload: BackupPayload, passphrase: String): ByteArray {
        require(passphrase.length >= 4) { "Passphrase must be at least 4 characters." }
        val plainJson = serializePayload(payload).toByteArray(Charsets.UTF_8)

        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }

        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plainJson)

        val envelope = JSONObject().apply {
            put("app", "ApexReader")
            put("version", FORMAT_VERSION)
            put("cipher", "AES-256-GCM")
            put("kdf", "PBKDF2WithHmacSHA256")
            put("iterations", PBKDF2_ITERATIONS)
            put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            put("data", Base64.encodeToString(ciphertext, Base64.NO_WRAP))
        }
        return envelope.toString(2).toByteArray(Charsets.UTF_8)
    }

    fun decryptBackup(encryptedBytes: ByteArray, passphrase: String): BackupPayload {
        val envelope = JSONObject(String(encryptedBytes, Charsets.UTF_8))
        val salt = Base64.decode(envelope.getString("salt"), Base64.NO_WRAP)
        val iv = Base64.decode(envelope.getString("iv"), Base64.NO_WRAP)
        val data = Base64.decode(envelope.getString("data"), Base64.NO_WRAP)
        val iterations = envelope.optInt("iterations", PBKDF2_ITERATIONS)

        val key = deriveKey(passphrase, salt, iterations)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plainBytes = cipher.doFinal(data)
        return deserializePayload(String(plainBytes, Charsets.UTF_8))
    }

    fun exportNotebookMarkdown(
        bookmarks: List<BookmarkEntity>,
        highlights: List<HighlightEntity>,
        notes: List<BookNoteEntity>,
        vocabulary: List<VocabularyWordEntity>
    ): String = buildString {
        appendLine("# Apex Reader Notebook Export")
        appendLine()
        if (highlights.isNotEmpty()) {
            appendLine("## Highlights (${highlights.size})")
            highlights.forEach { hl ->
                appendLine("- **${hl.bookTitle}** (${hl.chapterTitle.ifBlank { "Page ${hl.pageIndex + 1}" }})")
                appendLine("  > ${hl.selectedText}")
                if (hl.note.isNotBlank()) appendLine("  - Note: ${hl.note}")
            }
            appendLine()
        }
        if (notes.isNotEmpty()) {
            appendLine("## Personal Notes (${notes.size})")
            notes.forEach { n ->
                appendLine("### ${n.title} — *${n.bookTitle}*")
                appendLine(n.content)
                if (n.tags.isNotBlank()) appendLine("_Tags: ${n.tags}_")
                appendLine()
            }
        }
        if (bookmarks.isNotEmpty()) {
            appendLine("## Bookmarks (${bookmarks.size})")
            bookmarks.forEach { bm ->
                appendLine("- **${bm.bookTitle}** — ${bm.title} (${(bm.progression * 100).toInt()}%)")
                if (bm.excerpt.isNotBlank()) appendLine("  > ${bm.excerpt}")
            }
            appendLine()
        }
        if (vocabulary.isNotEmpty()) {
            appendLine("## Vocabulary (${vocabulary.size})")
            vocabulary.forEach { v ->
                appendLine("- **${v.word}**: ${v.meaning} _(${v.bookTitle})_")
            }
        }
    }

    private fun deriveKey(passphrase: String, salt: ByteArray, iterations: Int = PBKDF2_ITERATIONS): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        val bytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }

    private fun serializePayload(payload: BackupPayload): String {
        val root = JSONObject()
        root.put("exportedAt", System.currentTimeMillis())

        val booksArr = JSONArray()
        payload.books.forEach { b ->
            booksArr.put(JSONObject().apply {
                put("id", b.id); put("title", b.title); put("subtitle", b.subtitle)
                put("author", b.author); put("publisher", b.publisher); put("publishedDate", b.publishedDate)
                put("language", b.language); put("isbn", b.isbn); put("description", b.description)
                put("subjects", b.subjects); put("format", b.format); put("filePath", b.filePath)
                put("originalUri", b.originalUri); put("isLocalCopy", b.isLocalCopy)
                put("fileSizeBytes", b.fileSizeBytes); put("sha256Hash", b.sha256Hash)
                put("pageCount", b.pageCount); put("chapterCount", b.chapterCount)
                put("coverStyleId", b.coverStyleId); put("isFavorite", b.isFavorite)
                put("isArchived", b.isArchived); put("isPrivate", b.isPrivate)
                put("rating", b.rating.toDouble()); put("progress", b.progress.toDouble())
                put("totalReadingSeconds", b.totalReadingSeconds); put("dateAdded", b.dateAdded)
                put("lastOpenedAt", b.lastOpenedAt); put("completedAt", b.completedAt)
            })
        }
        root.put("books", booksArr)

        val posArr = JSONArray()
        payload.positions.forEach { p ->
            posArr.put(JSONObject().apply {
                put("bookId", p.bookId); put("format", p.format); put("resourceHref", p.resourceHref)
                put("chapterIndex", p.chapterIndex); put("pageIndex", p.pageIndex); put("charOffset", p.charOffset)
                put("publicationProgression", p.publicationProgression.toDouble())
                put("resourceProgression", p.resourceProgression.toDouble())
                put("textAnchor", p.textAnchor); put("updatedAt", p.updatedAt)
            })
        }
        root.put("positions", posArr)

        val bmArr = JSONArray()
        payload.bookmarks.forEach { bm ->
            bmArr.put(JSONObject().apply {
                put("bookId", bm.bookId); put("bookTitle", bm.bookTitle)
                put("chapterIndex", bm.chapterIndex); put("pageIndex", bm.pageIndex)
                put("charOffset", bm.charOffset); put("progression", bm.progression.toDouble())
                put("title", bm.title); put("excerpt", bm.excerpt); put("note", bm.note)
                put("colorId", bm.colorId); put("createdAt", bm.createdAt)
            })
        }
        root.put("bookmarks", bmArr)

        val hlArr = JSONArray()
        payload.highlights.forEach { hl ->
            hlArr.put(JSONObject().apply {
                put("bookId", hl.bookId); put("bookTitle", hl.bookTitle)
                put("chapterIndex", hl.chapterIndex); put("chapterTitle", hl.chapterTitle)
                put("pageIndex", hl.pageIndex); put("startCharOffset", hl.startCharOffset)
                put("endCharOffset", hl.endCharOffset); put("progression", hl.progression.toDouble())
                put("selectedText", hl.selectedText); put("note", hl.note)
                put("colorId", hl.colorId); put("styleId", hl.styleId); put("createdAt", hl.createdAt)
            })
        }
        root.put("highlights", hlArr)

        val notesArr = JSONArray()
        payload.notes.forEach { n ->
            notesArr.put(JSONObject().apply {
                put("bookId", n.bookId); put("bookTitle", n.bookTitle)
                put("chapterIndex", n.chapterIndex); put("pageIndex", n.pageIndex)
                put("title", n.title); put("content", n.content); put("tags", n.tags)
                put("isFavorite", n.isFavorite); put("createdAt", n.createdAt); put("updatedAt", n.updatedAt)
            })
        }
        root.put("notes", notesArr)

        val vocabArr = JSONArray()
        payload.vocabulary.forEach { v ->
            vocabArr.put(JSONObject().apply {
                put("word", v.word); put("meaning", v.meaning); put("exampleSentence", v.exampleSentence)
                put("bookId", v.bookId); put("bookTitle", v.bookTitle)
                put("sourceLocation", v.sourceLocation); put("learned", v.learned)
                put("reviewCount", v.reviewCount); put("createdAt", v.createdAt)
            })
        }
        root.put("vocabulary", vocabArr)

        val sessionsArr = JSONArray()
        payload.sessions.forEach { s ->
            sessionsArr.put(JSONObject().apply {
                put("bookId", s.bookId); put("startedAt", s.startedAt); put("endedAt", s.endedAt)
                put("activeDurationSeconds", s.activeDurationSeconds); put("pagesAdvanced", s.pagesAdvanced)
                put("startProgression", s.startProgression.toDouble()); put("endProgression", s.endProgression.toDouble())
            })
        }
        root.put("sessions", sessionsArr)

        return root.toString()
    }

    private fun deserializePayload(jsonStr: String): BackupPayload {
        val root = JSONObject(jsonStr)
        val books = mutableListOf<BookEntity>()
        val booksArr = root.optJSONArray("books") ?: JSONArray()
        for (i in 0 until booksArr.length()) {
            val o = booksArr.getJSONObject(i)
            books.add(
                BookEntity(
                    id = o.optLong("id"), title = o.getString("title"),
                    subtitle = o.optString("subtitle"), author = o.optString("author"),
                    publisher = o.optString("publisher"), publishedDate = o.optString("publishedDate"),
                    language = o.optString("language"), isbn = o.optString("isbn"),
                    description = o.optString("description"), subjects = o.optString("subjects"),
                    format = o.getString("format"), filePath = o.optString("filePath"),
                    originalUri = o.optString("originalUri"), isLocalCopy = o.optBoolean("isLocalCopy", true),
                    fileSizeBytes = o.optLong("fileSizeBytes"), sha256Hash = o.optString("sha256Hash"),
                    pageCount = o.optInt("pageCount"), chapterCount = o.optInt("chapterCount"),
                    coverStyleId = o.optString("coverStyleId", "classic"),
                    isFavorite = o.optBoolean("isFavorite"), isArchived = o.optBoolean("isArchived"),
                    isPrivate = o.optBoolean("isPrivate"), rating = o.optDouble("rating", 0.0).toFloat(),
                    progress = o.optDouble("progress", 0.0).toFloat(),
                    totalReadingSeconds = o.optLong("totalReadingSeconds"),
                    dateAdded = o.optLong("dateAdded"), lastOpenedAt = o.optLong("lastOpenedAt"),
                    completedAt = o.optLong("completedAt")
                )
            )
        }

        val positions = mutableListOf<ReadingPositionEntity>()
        val posArr = root.optJSONArray("positions") ?: JSONArray()
        for (i in 0 until posArr.length()) {
            val o = posArr.getJSONObject(i)
            positions.add(
                ReadingPositionEntity(
                    bookId = o.getLong("bookId"), format = o.optString("format", "EPUB"),
                    resourceHref = o.optString("resourceHref"), chapterIndex = o.optInt("chapterIndex"),
                    pageIndex = o.optInt("pageIndex"), charOffset = o.optInt("charOffset"),
                    publicationProgression = o.optDouble("publicationProgression", 0.0).toFloat(),
                    resourceProgression = o.optDouble("resourceProgression", 0.0).toFloat(),
                    textAnchor = o.optString("textAnchor"), updatedAt = o.optLong("updatedAt")
                )
            )
        }

        val bookmarks = mutableListOf<BookmarkEntity>()
        val bmArr = root.optJSONArray("bookmarks") ?: JSONArray()
        for (i in 0 until bmArr.length()) {
            val o = bmArr.getJSONObject(i)
            bookmarks.add(
                BookmarkEntity(
                    bookId = o.getLong("bookId"), bookTitle = o.optString("bookTitle"),
                    chapterIndex = o.optInt("chapterIndex"), pageIndex = o.optInt("pageIndex"),
                    charOffset = o.optInt("charOffset"), progression = o.optDouble("progression", 0.0).toFloat(),
                    title = o.optString("title"), excerpt = o.optString("excerpt"),
                    note = o.optString("note"), colorId = o.optString("colorId", "yellow"),
                    createdAt = o.optLong("createdAt")
                )
            )
        }

        val highlights = mutableListOf<HighlightEntity>()
        val hlArr = root.optJSONArray("highlights") ?: JSONArray()
        for (i in 0 until hlArr.length()) {
            val o = hlArr.getJSONObject(i)
            highlights.add(
                HighlightEntity(
                    bookId = o.getLong("bookId"), bookTitle = o.optString("bookTitle"),
                    chapterIndex = o.optInt("chapterIndex"), chapterTitle = o.optString("chapterTitle"),
                    pageIndex = o.optInt("pageIndex"), startCharOffset = o.optInt("startCharOffset"),
                    endCharOffset = o.optInt("endCharOffset"), progression = o.optDouble("progression", 0.0).toFloat(),
                    selectedText = o.getString("selectedText"), note = o.optString("note"),
                    colorId = o.optString("colorId", "yellow"), styleId = o.optString("styleId", "background"),
                    createdAt = o.optLong("createdAt")
                )
            )
        }

        val notes = mutableListOf<BookNoteEntity>()
        val notesArr = root.optJSONArray("notes") ?: JSONArray()
        for (i in 0 until notesArr.length()) {
            val o = notesArr.getJSONObject(i)
            notes.add(
                BookNoteEntity(
                    bookId = o.getLong("bookId"), bookTitle = o.optString("bookTitle"),
                    chapterIndex = o.optInt("chapterIndex"), pageIndex = o.optInt("pageIndex"),
                    title = o.optString("title"), content = o.optString("content"),
                    tags = o.optString("tags"), isFavorite = o.optBoolean("isFavorite"),
                    createdAt = o.optLong("createdAt"), updatedAt = o.optLong("updatedAt")
                )
            )
        }

        val vocabulary = mutableListOf<VocabularyWordEntity>()
        val vocabArr = root.optJSONArray("vocabulary") ?: JSONArray()
        for (i in 0 until vocabArr.length()) {
            val o = vocabArr.getJSONObject(i)
            vocabulary.add(
                VocabularyWordEntity(
                    word = o.getString("word"), meaning = o.optString("meaning"),
                    exampleSentence = o.optString("exampleSentence"), bookId = o.optLong("bookId"),
                    bookTitle = o.optString("bookTitle"), sourceLocation = o.optString("sourceLocation"),
                    learned = o.optBoolean("learned"), reviewCount = o.optInt("reviewCount"),
                    createdAt = o.optLong("createdAt")
                )
            )
        }

        val sessions = mutableListOf<ReadingSessionEntity>()
        val sessionsArr = root.optJSONArray("sessions") ?: JSONArray()
        for (i in 0 until sessionsArr.length()) {
            val o = sessionsArr.getJSONObject(i)
            sessions.add(
                ReadingSessionEntity(
                    bookId = o.getLong("bookId"), startedAt = o.optLong("startedAt"),
                    endedAt = o.optLong("endedAt"), activeDurationSeconds = o.optLong("activeDurationSeconds"),
                    pagesAdvanced = o.optInt("pagesAdvanced"),
                    startProgression = o.optDouble("startProgression", 0.0).toFloat(),
                    endProgression = o.optDouble("endProgression", 0.0).toFloat()
                )
            )
        }

        return BackupPayload(books, positions, bookmarks, highlights, notes, vocabulary, sessions)
    }
}
