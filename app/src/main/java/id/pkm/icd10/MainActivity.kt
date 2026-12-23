package id.pkm.icd10

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import id.pkm.icd10.data.IcdDatabase
import id.pkm.icd10.data.Icd10Entry
import id.pkm.icd10.data.IcdRepository
import id.pkm.icd10.data.PkmShortcut
import id.pkm.icd10.ui.SearchScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val repository = IcdRepository(IcdDatabase.getInstance(this).icdDao())
        setContent {
            val scope = rememberCoroutineScope()
            var query by remember { mutableStateOf("") }
            var results by remember { mutableStateOf(emptyList<Icd10Entry>()) }
            var shortcuts by remember { mutableStateOf(emptyList<PkmShortcut>()) }
            var favorites by remember { mutableStateOf(emptySet<String>()) }
            var hasEntries by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                hasEntries = repository.hasEntries()
                shortcuts = repository.shortcuts()
                favorites = repository.favoriteCodes()
            }

            LaunchedEffect(query) {
                delay(250)
                results = repository.search(query)
            }

            MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF176B58))) {
                SearchScreen(
                    query = query,
                    results = results,
                    shortcuts = shortcuts,
                    favoriteCodes = favorites,
                    hasEntries = hasEntries,
                    onQueryChange = { query = it },
                    onShortcutClick = { query = it },
                    onFavoriteClick = { code ->
                        scope.launch {
                            repository.toggleFavorite(code, code in favorites)
                            favorites = repository.favoriteCodes()
                        }
                    },
                )
            }
        }
    }
}
