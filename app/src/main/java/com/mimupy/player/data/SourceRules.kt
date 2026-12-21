package com.mimupy.player.data

/**
 * User controlled import / exclusion rules, stored as strings (URIs) in DataStore.
 */
data class SourceRules(
    val importedFiles: Set<String> = emptySet(),
    val importedFolders: Set<String> = emptySet(),
    val excludedFiles: Set<String> = emptySet(),
    val excludedFolders: Set<String> = emptySet(),
) {
    val isEmpty: Boolean
        get() = importedFiles.isEmpty() && importedFolders.isEmpty() &&
            excludedFiles.isEmpty() && excludedFolders.isEmpty()
}
