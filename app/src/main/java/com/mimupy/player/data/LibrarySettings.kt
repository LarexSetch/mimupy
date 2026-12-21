package com.mimupy.player.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.rulesDataStore: DataStore<Preferences> by preferencesDataStore(name = "library_rules")

/**
 * Persistent import/exclusion rules. Track metadata itself is never cached here; it is
 * re-read from MediaStore and the imported documents whenever rules or permissions change.
 */
class LibrarySettings(context: Context) {
    private val dataStore = context.applicationContext.rulesDataStore

    val rules: Flow<SourceRules> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { preferences ->
            SourceRules(
                importedFiles = preferences[IMPORTED_FILES].orEmpty(),
                importedFolders = preferences[IMPORTED_FOLDERS].orEmpty(),
                excludedFiles = preferences[EXCLUDED_FILES].orEmpty(),
                excludedFolders = preferences[EXCLUDED_FOLDERS].orEmpty(),
            )
        }

    suspend fun addImportedFiles(uris: Collection<String>) {
        val added = uris.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        if (added.isEmpty()) return
        dataStore.edit { preferences ->
            preferences[IMPORTED_FILES] = preferences[IMPORTED_FILES].orEmpty() + added
            preferences[EXCLUDED_FILES] = preferences[EXCLUDED_FILES].orEmpty() - added
        }
    }

    suspend fun addImportedFolder(treeUri: String) {
        val uri = canonicalTreeUri(treeUri)
        dataStore.edit { preferences ->
            preferences[IMPORTED_FOLDERS] = preferences[IMPORTED_FOLDERS].orEmpty() + uri
            preferences[EXCLUDED_FOLDERS] = preferences[EXCLUDED_FOLDERS].orEmpty() - uri
        }
    }

    suspend fun excludeFiles(uris: Collection<String>) {
        val added = uris.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        if (added.isEmpty()) return
        dataStore.edit { preferences ->
            preferences[EXCLUDED_FILES] = preferences[EXCLUDED_FILES].orEmpty() + added
            preferences[IMPORTED_FILES] = preferences[IMPORTED_FILES].orEmpty() - added
        }
    }

    suspend fun excludeFolder(treeUri: String) {
        val uri = canonicalTreeUri(treeUri)
        dataStore.edit { preferences ->
            preferences[EXCLUDED_FOLDERS] = preferences[EXCLUDED_FOLDERS].orEmpty() + uri
            preferences[IMPORTED_FOLDERS] = preferences[IMPORTED_FOLDERS].orEmpty() - uri
        }
    }

    suspend fun removeImportedFile(uri: String) {
        dataStore.edit { preferences ->
            preferences[IMPORTED_FILES] = preferences[IMPORTED_FILES].orEmpty() - uri
        }
    }

    suspend fun removeImportedFolder(uri: String) {
        dataStore.edit { preferences ->
            preferences[IMPORTED_FOLDERS] = preferences[IMPORTED_FOLDERS].orEmpty() - canonicalTreeUri(uri)
        }
    }

    suspend fun removeExcludedFile(uri: String) {
        dataStore.edit { preferences ->
            preferences[EXCLUDED_FILES] = preferences[EXCLUDED_FILES].orEmpty() - uri
        }
    }

    suspend fun removeExcludedFolder(uri: String) {
        dataStore.edit { preferences ->
            preferences[EXCLUDED_FOLDERS] = preferences[EXCLUDED_FOLDERS].orEmpty() - canonicalTreeUri(uri)
        }
    }

    private companion object {
        val IMPORTED_FILES = stringSetPreferencesKey("imported_files")
        val IMPORTED_FOLDERS = stringSetPreferencesKey("imported_folders")
        val EXCLUDED_FILES = stringSetPreferencesKey("excluded_files")
        val EXCLUDED_FOLDERS = stringSetPreferencesKey("excluded_folders")
    }
}
