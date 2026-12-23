package id.pkm.icd10.data

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase

class IcdDao(private val database: IcdDatabase) {
    fun search(query: String): List<Icd10Entry> {
        val textTerm = query.trim()
        val codeTerm = textTerm.filter { it.isLetterOrDigit() }
        val sql = """
            SELECT id, code, code_nodot, parent_code, chapter, desc_en, desc_id,
                   is_billable, notes
            FROM icd10_master
            WHERE code_nodot LIKE ? COLLATE NOCASE
               OR code LIKE ? COLLATE NOCASE
               OR desc_en LIKE ? COLLATE NOCASE
               OR desc_id LIKE ? COLLATE NOCASE
               OR notes LIKE ? COLLATE NOCASE
            ORDER BY is_billable DESC, code
            LIMIT 100
        """.trimIndent()
        val wildcardCode = if (codeTerm.isEmpty()) "__no_code_match__" else "%$codeTerm%"
        val wildcardText = "%$textTerm%"
        return database.readableDatabase.rawQuery(
            sql,
            arrayOf(wildcardCode, wildcardText, wildcardText, wildcardText, wildcardText),
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(cursor.toIcd10Entry())
            }
        }
    }

    fun entryCount(): Int =
        database.readableDatabase.rawQuery("SELECT COUNT(*) FROM icd10_master", null).use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }

    fun shortcuts(): List<PkmShortcut> =
        database.readableDatabase.rawQuery(
            "SELECT id, alias, code, unit, note FROM pkm_shortcuts ORDER BY alias",
            null,
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        PkmShortcut(
                            id = cursor.getLong(0),
                            alias = cursor.getString(1),
                            code = cursor.getString(2),
                            unit = cursor.getNullableString(3),
                            note = cursor.getNullableString(4),
                        ),
                    )
                }
            }
        }

    fun favoriteCodes(): Set<String> =
        database.readableDatabase.rawQuery(
            "SELECT code FROM favorites ORDER BY pinned_at DESC",
            null,
        ).use { cursor ->
            buildSet {
                while (cursor.moveToNext()) add(cursor.getString(0))
            }
        }

    fun toggleFavorite(code: String, isFavorite: Boolean) {
        val db = database.writableDatabase
        if (isFavorite) {
            db.delete("favorites", "code = ?", arrayOf(code))
        } else {
            val values = ContentValues().apply {
                put("code", code)
                put("unit", "Umum")
                put("pinned_at", System.currentTimeMillis() / 1000)
            }
            val rowId = db.insertWithOnConflict(
                "favorites",
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE,
            )
            check(rowId != -1L) { "Unable to save favorite for ICD-10 code $code" }
        }
    }

    private fun Cursor.toIcd10Entry(): Icd10Entry =
        Icd10Entry(
            id = getLong(0),
            code = getString(1),
            codeNoDot = getString(2),
            parentCode = getNullableString(3),
            chapter = getNullableString(4),
            descriptionEnglish = getString(5),
            descriptionIndonesian = getNullableString(6),
            isBillable = getNullableInt(7),
            notes = getNullableString(8),
        )

    private fun Cursor.getNullableString(columnIndex: Int): String? =
        if (isNull(columnIndex)) null else getString(columnIndex)

    private fun Cursor.getNullableInt(columnIndex: Int): Int? =
        if (isNull(columnIndex)) null else getInt(columnIndex)
}
