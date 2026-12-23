package id.pkm.icd10.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.pkm.icd10.data.Icd10Entry
import id.pkm.icd10.data.PkmShortcut

@Composable
fun SearchScreen(
    query: String,
    results: List<Icd10Entry>,
    shortcuts: List<PkmShortcut>,
    favoriteCodes: Set<String>,
    hasEntries: Boolean,
    onQueryChange: (String) -> Unit,
    onShortcutClick: (String) -> Unit,
    onFavoriteClick: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "ICD-10 PKM Teku",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Cari kode atau diagnosis",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Kode atau kata kunci") },
                singleLine = true,
            )
        }

        if (shortcuts.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Pintasan PKM", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        shortcuts.forEach { shortcut ->
                            AssistChip(
                                onClick = { onShortcutClick(shortcut.code) },
                                label = { Text("${shortcut.alias} · ${shortcut.code}") },
                            )
                        }
                    }
                }
            }
        }

        if (!hasEntries) {
            item {
                Text(
                    text = "Database ICD-10 belum tersedia. Buat app/src/main/assets/icd10.db " +
                        "dengan build_icd10_db.py, lalu build ulang aplikasi.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else if (query.isNotBlank() && results.isEmpty()) {
            item {
                Text(
                    text = "Tidak ada hasil untuk “$query”.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        items(results, key = { it.code }) { entry ->
            EntryCard(
                entry = entry,
                isFavorite = entry.code in favoriteCodes,
                onFavoriteClick = { onFavoriteClick(entry.code) },
            )
        }
    }
}

@Composable
private fun EntryCard(
    entry: Icd10Entry,
    isFavorite: Boolean,
    onFavoriteClick: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 12.dp, end = 8.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = entry.code,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                val description = entry.descriptionIndonesian
                    ?.takeIf(String::isNotBlank)
                    ?: entry.descriptionEnglish
                Text(description, style = MaterialTheme.typography.bodyMedium)
                if (!entry.descriptionIndonesian.isNullOrBlank()) {
                    Text(
                        text = entry.descriptionEnglish,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!entry.notes.isNullOrBlank()) {
                    Text(
                        text = entry.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            TextButton(
                onClick = onFavoriteClick,
                modifier = Modifier.size(width = 88.dp, height = 48.dp),
                contentPadding = PaddingValues(horizontal = 4.dp),
            ) {
                Text(if (isFavorite) "Tersimpan" else "Simpan")
            }
        }
    }
}
