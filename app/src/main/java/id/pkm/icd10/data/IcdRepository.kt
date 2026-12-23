package id.pkm.icd10.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class IcdRepository(private val dao: IcdDao) {
    suspend fun search(query: String): List<Icd10Entry> =
        withContext(Dispatchers.IO) {
            if (query.isBlank()) emptyList() else dao.search(query)
        }

    suspend fun shortcuts(): List<PkmShortcut> =
        withContext(Dispatchers.IO) { dao.shortcuts() }

    suspend fun favoriteCodes(): Set<String> =
        withContext(Dispatchers.IO) { dao.favoriteCodes() }

    suspend fun hasEntries(): Boolean =
        withContext(Dispatchers.IO) { dao.entryCount() > 0 }

    suspend fun toggleFavorite(code: String, isFavorite: Boolean) =
        withContext(Dispatchers.IO) { dao.toggleFavorite(code, isFavorite) }
}
