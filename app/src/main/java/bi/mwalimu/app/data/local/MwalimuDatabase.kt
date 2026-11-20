package bi.mwalimu.app.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import bi.mwalimu.app.data.LEGACY_CHAPTER_ID_MIGRATIONS
import bi.mwalimu.app.data.model.QuizAttempt
import bi.mwalimu.app.data.model.StudySession

/**
 * Stockage local de l'application.
 *
 * Le contenu pédagogique n'est volontairement pas stocké ici : il provient de
 * la source de contenu de l'application (puis, à terme, de l'Education Core).
 * Cette base ne conserve que la progression de l'apprenant et les sessions de
 * l'Orchestrateur.
 */
class MwalimuDatabase(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE quiz_attempts (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                chapter_id TEXT NOT NULL,
                score INTEGER NOT NULL,
                total INTEGER NOT NULL,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE study_sessions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                started_at INTEGER NOT NULL,
                ended_at INTEGER NOT NULL,
                minutes INTEGER NOT NULL
            )
            """.trimIndent()
        )
        createOrchestratorSessionsTable(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            createOrchestratorSessionsTable(db)
        }
        if (oldVersion < 3) {
            // Nettoyage des anciennes tables de contenu et de chat : elles
            // dupliquaient respectivement l'Education Core et l'Orchestrateur.
            db.execSQL("DROP TABLE IF EXISTS chat_messages")
            db.execSQL("DROP TABLE IF EXISTS quiz_questions")
            db.execSQL("DROP TABLE IF EXISTS chapters")
        }
        if (oldVersion < 4) {
            // Les chapitres de démonstration sont remplacés par les leçons du
            // module Education Core. On conserve les résultats déjà enregistrés
            // en réécrivant uniquement leurs anciens identifiants.
            LEGACY_CHAPTER_ID_MIGRATIONS.forEach { (legacyId, currentId) ->
                db.execSQL(
                    "UPDATE quiz_attempts SET chapter_id = ? WHERE chapter_id = ?",
                    arrayOf(currentId, legacyId),
                )
            }
        }
    }

    private fun createOrchestratorSessionsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS orchestrator_sessions (
                session_id TEXT PRIMARY KEY,
                student_id TEXT NOT NULL,
                status TEXT NOT NULL,
                updated_at INTEGER NOT NULL,
                last_interaction_at INTEGER NOT NULL,
                payload TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS idx_orchestrator_sessions_student
            ON orchestrator_sessions(student_id, last_interaction_at DESC)
            """.trimIndent()
        )
    }

    fun saveOrchestratorSession(
        sessionId: String,
        studentId: String,
        status: String,
        updatedAt: Long,
        lastInteractionAt: Long,
        payload: String,
    ) {
        val rowId = writableDatabase.insertWithOnConflict(
            "orchestrator_sessions",
            null,
            android.content.ContentValues().apply {
                put("session_id", sessionId)
                put("student_id", studentId)
                put("status", status)
                put("updated_at", updatedAt)
                put("last_interaction_at", lastInteractionAt)
                put("payload", payload)
            },
            SQLiteDatabase.CONFLICT_REPLACE,
        )
        check(rowId != -1L) {
            "SQLite a refusé l'enregistrement de la session $sessionId."
        }
    }

    fun orchestratorSession(sessionId: String): StoredOrchestratorSession? =
        readableDatabase.rawQuery(
            "SELECT * FROM orchestrator_sessions WHERE session_id = ? LIMIT 1",
            arrayOf(sessionId),
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.toStoredOrchestratorSession() else null
        }

    fun latestOrchestratorSession(studentId: String): StoredOrchestratorSession? =
        readableDatabase.rawQuery(
            """
            SELECT * FROM orchestrator_sessions
            WHERE student_id = ? AND status IN ('ACTIVE', 'PAUSED')
            ORDER BY last_interaction_at DESC
            LIMIT 1
            """.trimIndent(),
            arrayOf(studentId),
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.toStoredOrchestratorSession() else null
        }

    fun deleteOrchestratorSession(sessionId: String) {
        writableDatabase.delete(
            "orchestrator_sessions",
            "session_id = ?",
            arrayOf(sessionId),
        )
    }

    private fun android.database.Cursor.toStoredOrchestratorSession() =
        StoredOrchestratorSession(
            sessionId = getString(getColumnIndexOrThrow("session_id")),
            studentId = getString(getColumnIndexOrThrow("student_id")),
            status = getString(getColumnIndexOrThrow("status")),
            updatedAt = getLong(getColumnIndexOrThrow("updated_at")),
            lastInteractionAt = getLong(getColumnIndexOrThrow("last_interaction_at")),
            payload = getString(getColumnIndexOrThrow("payload")),
        )

    fun saveQuizAttempt(chapterId: String, score: Int, total: Int) {
        writableDatabase.insert(
            "quiz_attempts",
            null,
            android.content.ContentValues().apply {
                put("chapter_id", chapterId)
                put("score", score)
                put("total", total)
                put("created_at", System.currentTimeMillis())
            }
        )
    }

    fun quizAttempts(): List<QuizAttempt> =
        readableDatabase.rawQuery(
            "SELECT * FROM quiz_attempts ORDER BY created_at DESC",
            null
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        QuizAttempt(
                            id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                            chapterId = cursor.getString(cursor.getColumnIndexOrThrow("chapter_id")),
                            score = cursor.getInt(cursor.getColumnIndexOrThrow("score")),
                            total = cursor.getInt(cursor.getColumnIndexOrThrow("total")),
                            createdAt = cursor.getLong(cursor.getColumnIndexOrThrow("created_at")),
                        )
                    )
                }
            }
        }

    fun saveStudySession(startedAt: Long, endedAt: Long, minutes: Int) {
        writableDatabase.insert(
            "study_sessions",
            null,
            android.content.ContentValues().apply {
                put("started_at", startedAt)
                put("ended_at", endedAt)
                put("minutes", minutes)
            }
        )
    }

    fun studySessions(): List<StudySession> =
        readableDatabase.rawQuery(
            "SELECT * FROM study_sessions ORDER BY started_at DESC",
            null
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        StudySession(
                            id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                            startedAt = cursor.getLong(cursor.getColumnIndexOrThrow("started_at")),
                            endedAt = cursor.getLong(cursor.getColumnIndexOrThrow("ended_at")),
                            minutes = cursor.getInt(cursor.getColumnIndexOrThrow("minutes")),
                        )
                    )
                }
            }
        }

    fun resetLearningData() {
        writableDatabase.execSQL("DELETE FROM quiz_attempts")
        writableDatabase.execSQL("DELETE FROM study_sessions")
        writableDatabase.execSQL("DELETE FROM orchestrator_sessions")
    }

    companion object {
        private const val DATABASE_NAME = "mwalimu.db"
        private const val DATABASE_VERSION = 4
    }
}

data class StoredOrchestratorSession(
    val sessionId: String,
    val studentId: String,
    val status: String,
    val updatedAt: Long,
    val lastInteractionAt: Long,
    val payload: String,
)
