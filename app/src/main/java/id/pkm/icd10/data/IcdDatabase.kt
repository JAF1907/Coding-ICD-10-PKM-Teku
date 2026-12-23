package id.pkm.icd10.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.File
import java.io.IOException

class IcdDatabase private constructor(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    init {
        copyBundledDatabaseIfNeeded(context)
    }

    fun icdDao(): IcdDao = IcdDao(this)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS icd10_master (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                code TEXT NOT NULL UNIQUE,
                code_nodot TEXT NOT NULL,
                parent_code TEXT,
                chapter TEXT,
                desc_en TEXT NOT NULL,
                desc_id TEXT DEFAULT '',
                is_billable INTEGER DEFAULT 1,
                notes TEXT DEFAULT ''
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_icd10_code_nodot ON icd10_master(code_nodot)",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_icd10_parent ON icd10_master(parent_code)",
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS pkm_shortcuts (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                alias TEXT NOT NULL,
                code TEXT NOT NULL,
                unit TEXT DEFAULT 'Umum',
                note TEXT DEFAULT ''
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS idx_shortcuts_alias ON pkm_shortcuts(alias)",
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS favorites (
                code TEXT PRIMARY KEY,
                unit TEXT DEFAULT 'Umum',
                pinned_at INTEGER DEFAULT (strftime('%s', 'now'))
            )
            """.trimIndent(),
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        throw IllegalStateException("No database migration from $oldVersion to $newVersion")
    }

    private fun copyBundledDatabaseIfNeeded(context: Context) {
        val target = context.getDatabasePath(DATABASE_NAME)
        if (target.exists() || context.assets.list("")?.contains(DATABASE_NAME) != true) return

        val parent = target.parentFile
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw IOException("Unable to create database directory: $parent")
        }

        val temporary = File(target.parentFile, "$DATABASE_NAME.tmp")
        context.assets.open(DATABASE_NAME).use { input ->
            temporary.outputStream().use { output -> input.copyTo(output) }
        }
        if (!temporary.renameTo(target)) {
            temporary.delete()
            throw IOException("Unable to install bundled database: $target")
        }
    }

    companion object {
        private const val DATABASE_NAME = "icd10.db"
        private const val DATABASE_VERSION = 1

        @Volatile
        private var instance: IcdDatabase? = null

        fun getInstance(context: Context): IcdDatabase =
            instance ?: synchronized(this) {
                instance ?: IcdDatabase(context.applicationContext).also { instance = it }
            }
    }
}
