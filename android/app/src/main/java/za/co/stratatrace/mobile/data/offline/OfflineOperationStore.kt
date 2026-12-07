package za.co.stratatrace.mobile.data.offline

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log

data class PendingOperation(
    val id: Long,
    val type: String,
    val targetId: String,
    val payloadJson: String,
    val createdAtEpochMs: Long,
    val attempts: Int,
    val lastError: String?,
    val ownerUserId: String
)

/** Durable offline observations are strictly scoped to the account that created them.
 * Never replay an old user's evidence under a newly signed-in account. */
class OfflineOperationStore(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE pending_operations (
            id INTEGER PRIMARY KEY AUTOINCREMENT, type TEXT NOT NULL, target_id TEXT NOT NULL,
            payload_json TEXT NOT NULL, created_at INTEGER NOT NULL,
            attempts INTEGER NOT NULL DEFAULT 0, last_error TEXT,
            terminal INTEGER NOT NULL DEFAULT 0, owner_user_id TEXT NOT NULL
        )""")
        db.execSQL("CREATE INDEX idx_pending_owner ON pending_operations(owner_user_id, terminal, created_at)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL("ALTER TABLE pending_operations ADD COLUMN terminal INTEGER NOT NULL DEFAULT 0")
        if (oldVersion < 3) {
            // Old queued records have no verified owner. Preserve but quarantine them.
            db.execSQL("ALTER TABLE pending_operations ADD COLUMN owner_user_id TEXT NOT NULL DEFAULT ''")
            db.execSQL("UPDATE pending_operations SET terminal=1,last_error='Legacy record requires account verification before recovery' WHERE owner_user_id = ''")
            db.execSQL("CREATE INDEX idx_pending_owner ON pending_operations(owner_user_id, terminal, created_at)")
        }
    }

    fun enqueue(type: String, targetId: String, payloadJson: String, ownerUserId: String): Long {
        require(type in SUPPORTED_TYPES) { "Unsupported offline operation type: $type" }
        require(targetId.isNotBlank() && payloadJson.isNotBlank() && ownerUserId.isNotBlank()) {
            "Cannot queue an observation without a known target, payload and signed-in account."
        }
        val values = ContentValues().apply {
            put("type", type); put("target_id", targetId); put("payload_json", payloadJson)
            put("created_at", System.currentTimeMillis()); put("attempts", 0)
            put("owner_user_id", ownerUserId)
        }
        val id = writableDatabase.insertOrThrow("pending_operations", null, values)
        Log.i(TAG, "Queued offline operation id=$id type=$type")
        return id
    }

    fun pending(ownerUserId: String): List<PendingOperation> = list(ownerUserId, terminal = false)
    fun unresolvedOperations(ownerUserId: String): List<PendingOperation> = list(ownerUserId, terminal = true)
    private fun list(ownerUserId: String, terminal: Boolean): List<PendingOperation> {
        if (ownerUserId.isBlank()) return emptyList()
        return readableDatabase.query(
            "pending_operations", null, "owner_user_id=? AND terminal=?",
            arrayOf(ownerUserId, if (terminal) "1" else "0"), null, null, "created_at ASC, id ASC"
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(PendingOperation(
                    id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                    type = cursor.getString(cursor.getColumnIndexOrThrow("type")),
                    targetId = cursor.getString(cursor.getColumnIndexOrThrow("target_id")),
                    payloadJson = cursor.getString(cursor.getColumnIndexOrThrow("payload_json")),
                    createdAtEpochMs = cursor.getLong(cursor.getColumnIndexOrThrow("created_at")),
                    attempts = cursor.getInt(cursor.getColumnIndexOrThrow("attempts")),
                    lastError = cursor.getString(cursor.getColumnIndexOrThrow("last_error")),
                    ownerUserId = cursor.getString(cursor.getColumnIndexOrThrow("owner_user_id"))
                ))
            }
        }
    }
    fun remove(id: Long) { writableDatabase.delete("pending_operations", "id=?", arrayOf(id.toString())) }
    fun markFailed(id: Long, message: String) {
        writableDatabase.execSQL("UPDATE pending_operations SET attempts=attempts+1,last_error=? WHERE id=?", arrayOf(message.take(300), id.toString()))
    }
    fun markTerminal(id: Long, message: String) {
        writableDatabase.execSQL("UPDATE pending_operations SET attempts=attempts+1,last_error=?,terminal=1 WHERE id=?", arrayOf(message.take(300), id.toString()))
    }
    fun requeue(id: Long, ownerUserId: String) {
        require(ownerUserId.isNotBlank())
        writableDatabase.execSQL("UPDATE pending_operations SET terminal=0,attempts=0,last_error=NULL WHERE id=? AND owner_user_id=?",
            arrayOf(id.toString(), ownerUserId))
    }
    fun unresolved(ownerUserId: String) = unresolvedOperations(ownerUserId).size
    fun count(ownerUserId: String) = pending(ownerUserId).size + unresolved(ownerUserId)

    companion object {
        const val TYPE_OBSERVATION = "CREATE_OBSERVATION"
        val SUPPORTED_TYPES = setOf(TYPE_OBSERVATION)
        private const val DB_NAME = "stratatrace_offline.db"
        private const val DB_VERSION = 3
        private const val TAG = "StrataTraceOffline"
    }
}
