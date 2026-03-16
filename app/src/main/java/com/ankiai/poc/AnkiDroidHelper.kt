package com.ankiai.poc

import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri

/**
 * Helper class that wraps all AnkiDroid ContentProvider operations.
 *
 * IMPORTANT LIMITATIONS of the CardContentProvider API:
 * - UPDATE operations are NOT supported. To "update" a card, you must delete and re-add,
 *   however DELETE is also NOT supported via this API.
 * - The ContentProvider is read-write only for INSERT and QUERY.
 * - Any merge/delete UI buttons in this app are documented limitations and will show appropriate
 *   messages to the user rather than crash.
 *
 * All methods that access the ContentProvider must be called on a background dispatcher
 * (Dispatchers.IO), NEVER on the main thread.
 */
class AnkiDroidHelper(private val context: Context) {
    var lastError: String? = null

    companion object {
        const val ANKI_PACKAGE = "com.ichi2.anki"
        const val ANKI_PERMISSION = "com.ichi2.anki.permission.READ_WRITE_DATABASE"

        val NOTE_URI: Uri = Uri.parse("content://com.ichi2.anki.flashcards/notes")
        val DECK_URI: Uri = Uri.parse("content://com.ichi2.anki.flashcards/decks/selected")
    }

    /**
     * Returns true if AnkiDroid is installed on this device.
     */
    fun isAnkiDroidInstalled(): Boolean {
        return try {
            context.packageManager.getPackageInfo(ANKI_PACKAGE, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    /**
     * Returns true if the READ_WRITE_DATABASE permission has been granted by the user.
     */
    fun hasPermission(): Boolean {
        return context.checkSelfPermission(ANKI_PERMISSION) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Queries AnkiDroid for the currently selected (default) deck ID.
     * Returns 1L if the query fails or no deck is found.
     */
    fun getDefaultDeckId(): Long {
        try {
            val cursor = context.contentResolver.query(
                DECK_URI, null, null, null, null
            )
            cursor?.use {
                if (it.moveToFirst()) {
                    val colIndex = it.getColumnIndex("id")
                    if (colIndex >= 0) return it.getLong(colIndex)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return 1L
    }

    /**
     * Queries AnkiDroid for the first available note model ID.
     * Returns 1L if no models exist.
     * Note: modelId is required when inserting notes.
     */
    fun getModelId(): Long {
        try {
            val modelUri = Uri.parse("content://com.ichi2.anki.flashcards/models")
            val cursor = context.contentResolver.query(
                modelUri, null, null, null, null
            )
            
            cursor?.use {
                if (it.count == 0) return -1L

                // 1. Try to find a "Basic" card first (ideal)
                while (it.moveToNext()) {
                    val idCol = it.getColumnIndex("id").let { idx -> if (idx < 0) it.getColumnIndex("_id") else idx }
                    val nameCol = it.getColumnIndex("name")
                    if (idCol >= 0) {
                        val name = if (nameCol >= 0) it.getString(nameCol) ?: "" else ""
                        if (name.contains("Basic", ignoreCase = true)) {
                            return it.getLong(idCol)
                        }
                    }
                }

                // 2. Fallback: Any model is better than none
                if (it.moveToFirst()) {
                    val idCol = it.getColumnIndex("id").let { idx -> if (idx < 0) it.getColumnIndex("_id") else idx }
                    if (idCol >= 0) return it.getLong(idCol)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return -1L
    }

    /**
     * Inserts a new note (flashcard) into AnkiDroid.
     *
     * @param front  The front (question) side of the card
     * @param back   The back (answer) side of the card
     * @param deckId The target deck ID obtained from getAllDecks() or getDefaultDeckId()
     * @param modelId The note model ID obtained from getModelId()
     * @return true if the note was inserted successfully, false otherwise
     *
     * Fields are joined with the AnkiDroid field separator (\u001f = ASCII 31).
     */
    fun addNote(front: String, back: String, deckId: Long, modelId: Long): Boolean {
        lastError = null
        return try {
            val values = ContentValues().apply {
                put("mid", modelId)
                put("flds", "$front\u001f$back")
                put("tags", "AnkiAI")
            }
            // Traditional API often requires deckId in the query parameter
            val uri = Uri.parse("content://com.ichi2.anki.flashcards/notes?deckId=$deckId")
            val result = context.contentResolver.insert(uri, values)
            if (result == null) {
                lastError = "Insertion returned null"
                false
            } else {
                true
            }
        } catch (e: Exception) {
            lastError = e.message
            e.printStackTrace()
            false
        }
    }

    /**
     * Returns all decks available in AnkiDroid.
     * The "due" count is always 0 as the ContentProvider does not expose scheduling data.
     */
    fun getAllDecks(): List<DeckItem> {
        val decks = mutableListOf<DeckItem>()
        try {
            val cursor = context.contentResolver.query(
                Uri.parse("content://com.ichi2.anki.flashcards/decks"),
                null, null, null, null
            )
            cursor?.use {
                while (it.moveToNext()) {
                    val idCol = it.getColumnIndex("id")
                    val nameCol = it.getColumnIndex("name")
                    if (idCol >= 0 && nameCol >= 0) {
                        val id = it.getLong(idCol)
                        val name = it.getString(nameCol)
                        decks.add(DeckItem(id, name, 0, 0))
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return decks
    }
}

/**
 * Data class representing an AnkiDroid deck.
 *
 * @param id         Unique deck ID from AnkiDroid
 * @param name       Human-readable deck name
 * @param totalCards Total card count (may be 0 if not available from ContentProvider)
 * @param dueCards   Cards due today (always 0 via ContentProvider; scheduling data not exposed)
 */
data class DeckItem(
    val id: Long,
    val name: String,
    val totalCards: Int,
    val dueCards: Int
)
