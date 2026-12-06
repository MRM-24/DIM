package com.dim.android.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.dim.android.security.KeystoreCrypto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class DictationEntry(
  val id: Long,
  val text: String,
  val originalText: String? = null,
  val createdAtMillis: Long,
  val durationMs: Long,
  val mode: String,
  val toneMode: String = ContextToneMode.CLEAN.name,
  val wordCount: Int,
)

object RetentionPruner {
  fun cutoffMillis(policy: RetentionPolicy, nowMillis: Long): Long? {
    val span = policy.millis ?: return null
    return if (span == 0L) Long.MAX_VALUE else nowMillis - span
  }

  fun countWords(text: String): Int {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return 0
    return trimmed.split(Regex("\\s+")).size
  }
}

class HistoryRepository(context: Context) {
  private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val dbHelper = HistoryDbHelper(context.applicationContext)
  private val _entries = MutableStateFlow<List<DictationEntry>>(emptyList())
  val entries: StateFlow<List<DictationEntry>> = _entries.asStateFlow()

  init {
    refreshAsync()
  }

  fun refreshAsync() {
    ioScope.launch { _entries.value = readAllAndMigratePlaintext() }
  }

  fun recordDictation(
    text: String,
    durationMs: Long,
    mode: TranscriptionMode,
    policy: RetentionPolicy,
    toneMode: ContextToneMode = ContextToneMode.CLEAN,
    originalRawText: String? = null,
    nowMillis: Long = System.currentTimeMillis(),
  ) {
    val clean = text.trim()
    if (clean.isEmpty()) return
    val cleanOriginal =
      originalRawText?.trim()?.takeIf { it.isNotEmpty() && it != clean }
    ioScope.launch {
      if (policy == RetentionPolicy.DONT_SAVE) {
        pruneSync(policy, nowMillis)
        return@launch
      }
      val values =
        ContentValues().apply {
          put(COL_TEXT, encryptField(clean))
          if (cleanOriginal != null) {
            put(COL_ORIGINAL_TEXT, encryptField(cleanOriginal))
          } else {
            putNull(COL_ORIGINAL_TEXT)
          }
          put(COL_CREATED_AT, nowMillis)
          put(COL_DURATION_MS, durationMs)
          put(COL_MODE, mode.name)
          put(COL_TONE_MODE, toneMode.name)
          put(COL_WORD_COUNT, RetentionPruner.countWords(clean))
        }
      dbHelper.writableDatabase.insert(TABLE_NAME, null, values)
      pruneSync(policy, nowMillis)
    }
  }

  fun applyReformattedVariant(
    id: Long,
    reformattedText: String,
    targetTone: ContextToneMode,
  ) {
    val clean = reformattedText.trim()
    if (clean.isEmpty()) return
    ioScope.launch {
      val current = readEntrySync(id) ?: return@launch
      val preservedOriginal = current.originalText ?: current.text
      val values =
        ContentValues().apply {
          put(COL_TEXT, encryptField(clean))
          put(COL_ORIGINAL_TEXT, encryptField(preservedOriginal))
          put(COL_TONE_MODE, targetTone.name)
          put(COL_WORD_COUNT, RetentionPruner.countWords(clean))
        }
      dbHelper.writableDatabase.update(TABLE_NAME, values, "$COL_ID = ?", arrayOf(id.toString()))
      _entries.value = readAllAndMigratePlaintext()
    }
  }

  fun undoReformat(id: Long) {
    ioScope.launch {
      val current = readEntrySync(id) ?: return@launch
      val orig = current.originalText?.trim()?.takeIf { it.isNotEmpty() } ?: return@launch
      val values =
        ContentValues().apply {
          put(COL_TEXT, encryptField(orig))
          putNull(COL_ORIGINAL_TEXT)
          put(COL_TONE_MODE, ContextToneMode.CLEAN.name)
          put(COL_WORD_COUNT, RetentionPruner.countWords(orig))
        }
      dbHelper.writableDatabase.update(TABLE_NAME, values, "$COL_ID = ?", arrayOf(id.toString()))
      _entries.value = readAllAndMigratePlaintext()
    }
  }

  fun pruneExpired(policy: RetentionPolicy, nowMillis: Long = System.currentTimeMillis()) {
    ioScope.launch { pruneSync(policy, nowMillis) }
  }

  fun deleteEntry(id: Long) {
    ioScope.launch {
      dbHelper.writableDatabase.delete(TABLE_NAME, "$COL_ID = ?", arrayOf(id.toString()))
      _entries.value = readAllAndMigratePlaintext()
    }
  }

  fun clearAll() {
    ioScope.launch {
      dbHelper.writableDatabase.delete(TABLE_NAME, null, null)
      _entries.value = emptyList()
    }
  }

  @Synchronized
  private fun pruneSync(policy: RetentionPolicy, nowMillis: Long) {
    val cutoff = RetentionPruner.cutoffMillis(policy, nowMillis)
    if (cutoff != null) {
      if (cutoff == Long.MAX_VALUE) {
        dbHelper.writableDatabase.delete(TABLE_NAME, null, null)
      } else {
        dbHelper.writableDatabase.delete(
          TABLE_NAME,
          "$COL_CREATED_AT < ?",
          arrayOf(cutoff.toString()),
        )
      }
    }
    _entries.value = readAllAndMigratePlaintext()
  }

  private fun readEntrySync(id: Long): DictationEntry? {
    val cursor =
      dbHelper.readableDatabase.query(
        TABLE_NAME,
        arrayOf(
          COL_ID,
          COL_TEXT,
          COL_ORIGINAL_TEXT,
          COL_CREATED_AT,
          COL_DURATION_MS,
          COL_MODE,
          COL_TONE_MODE,
          COL_WORD_COUNT,
        ),
        "$COL_ID = ?",
        arrayOf(id.toString()),
        null,
        null,
        null,
        "1",
      )
    cursor.use { c ->
      if (!c.moveToFirst()) return null
      val decodedText = decodeField(c.getString(1)).first
      val decodedOrig = c.getString(2)?.let { decodeField(it).first }?.takeIf { it.isNotEmpty() }
      return DictationEntry(
        id = c.getLong(0),
        text = decodedText,
        originalText = decodedOrig,
        createdAtMillis = c.getLong(3),
        durationMs = c.getLong(4),
        mode = c.getString(5),
        toneMode = c.getString(6) ?: ContextToneMode.CLEAN.name,
        wordCount = c.getInt(7),
      )
    }
  }

  private fun readAllAndMigratePlaintext(): List<DictationEntry> {
    val list = mutableListOf<DictationEntry>()
    val pendingMigration = mutableListOf<Triple<Long, String, String?>>()
    val cursor =
      dbHelper.readableDatabase.query(
        TABLE_NAME,
        arrayOf(
          COL_ID,
          COL_TEXT,
          COL_ORIGINAL_TEXT,
          COL_CREATED_AT,
          COL_DURATION_MS,
          COL_MODE,
          COL_TONE_MODE,
          COL_WORD_COUNT,
        ),
        null,
        null,
        null,
        null,
        "$COL_CREATED_AT DESC",
        "250",
      )
    cursor.use { c ->
      while (c.moveToNext()) {
        val id = c.getLong(0)
        val (text, textWasLegacy) = decodeField(c.getString(1))
        val rawOrig = c.getString(2)
        val decodedOrigPair = rawOrig?.let { decodeField(it) }
        val origText = decodedOrigPair?.first?.takeIf { it.isNotEmpty() }
        val origWasLegacy = decodedOrigPair?.second == true

        if (text.isNotEmpty() && (textWasLegacy || origWasLegacy)) {
          pendingMigration.add(Triple(id, text, origText))
        }
        if (text.isNotEmpty()) {
          list.add(
            DictationEntry(
              id = id,
              text = text,
              originalText = origText,
              createdAtMillis = c.getLong(3),
              durationMs = c.getLong(4),
              mode = c.getString(5),
              toneMode = c.getString(6) ?: ContextToneMode.CLEAN.name,
              wordCount = c.getInt(7),
            ),
          )
        }
      }
    }

    if (pendingMigration.isNotEmpty()) {
      val db = dbHelper.writableDatabase
      for ((id, plainText, plainOrig) in pendingMigration) {
        runCatching {
          val values =
            ContentValues().apply {
              put(COL_TEXT, encryptField(plainText))
              if (plainOrig != null) put(COL_ORIGINAL_TEXT, encryptField(plainOrig))
            }
          db.update(TABLE_NAME, values, "$COL_ID = ?", arrayOf(id.toString()))
        }
      }
    }
    return list
  }

  private fun encryptField(plaintext: String): String =
    ENC_PREFIX + KeystoreCrypto.encrypt(plaintext)

  private fun decodeField(stored: String?): Pair<String, Boolean> {
    if (stored.isNullOrEmpty()) return "" to false
    return if (stored.startsWith(ENC_PREFIX)) {
      val cipher = stored.removePrefix(ENC_PREFIX)
      KeystoreCrypto.decrypt(cipher) to false
    } else {
      stored to true
    }
  }

  private class HistoryDbHelper(context: Context) :
    SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {
    override fun onCreate(db: SQLiteDatabase) {
      db.execSQL(
        """
        CREATE TABLE $TABLE_NAME (
          $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
          $COL_TEXT TEXT NOT NULL,
          $COL_ORIGINAL_TEXT TEXT,
          $COL_CREATED_AT INTEGER NOT NULL,
          $COL_DURATION_MS INTEGER NOT NULL,
          $COL_MODE TEXT NOT NULL,
          $COL_TONE_MODE TEXT NOT NULL DEFAULT 'CLEAN',
          $COL_WORD_COUNT INTEGER NOT NULL
        )
        """.trimIndent(),
      )
      db.execSQL("CREATE INDEX idx_history_created ON $TABLE_NAME($COL_CREATED_AT DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
      if (oldVersion < 2) {
        db.execSQL("ALTER TABLE $TABLE_NAME ADD COLUMN $COL_ORIGINAL_TEXT TEXT")
        db.execSQL("ALTER TABLE $TABLE_NAME ADD COLUMN $COL_TONE_MODE TEXT NOT NULL DEFAULT 'CLEAN'")
      }
    }
  }

  companion object {
    private const val ENC_PREFIX = "enc_v1:"
    private const val DB_NAME = "dictation_history.db"
    private const val DB_VERSION = 2
    private const val TABLE_NAME = "history"
    private const val COL_ID = "id"
    private const val COL_TEXT = "text"
    private const val COL_ORIGINAL_TEXT = "original_text"
    private const val COL_CREATED_AT = "created_at"
    private const val COL_DURATION_MS = "duration_ms"
    private const val COL_MODE = "mode"
    private const val COL_TONE_MODE = "tone_mode"
    private const val COL_WORD_COUNT = "word_count"
  }
}
