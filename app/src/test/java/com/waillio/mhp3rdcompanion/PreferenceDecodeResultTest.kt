package com.waillio.mhp3rdcompanion

import com.waillio.mhp3rdcompanion.data.PreferenceDecodeResult
import com.waillio.mhp3rdcompanion.data.ReferenceEntryCodec
import com.waillio.mhp3rdcompanion.data.FavoriteEntry
import com.waillio.mhp3rdcompanion.data.ReferenceEntityType
import com.waillio.mhp3rdcompanion.data.CharmSavedSearch
import com.waillio.mhp3rdcompanion.data.preserveMalformedList
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class PreferenceDecodeResultTest {
    @Test
    fun absentValidEmptyAndMalformedHistoryHaveDistinctInternalResults() {
        assertTrue(ReferenceEntryCodec.decodeFavoritesResult(null) is PreferenceDecodeResult.Absent)
        assertEquals(
            PreferenceDecodeResult.Valid(emptyList<com.waillio.mhp3rdcompanion.data.FavoriteEntry>()),
            ReferenceEntryCodec.decodeFavoritesResult("[]")
        )
        val malformed = ReferenceEntryCodec.decodeFavoritesResult("legacy")
        assertTrue(malformed is PreferenceDecodeResult.Malformed)
        assertEquals(emptyList<Any>(), ReferenceEntryCodec.decodeFavorites("legacy"))
    }

    @Test
    fun validExistingAndAbsentValuesDoNotCreateBackups() {
        val key = stringPreferencesKey("favorites_v1")
        val entries = listOf(FavoriteEntry(ReferenceEntityType.MONSTER, "monster_agnaktor", 123L))
        val encoded = ReferenceEntryCodec.encodeFavorites(entries)
        val preferences = mutablePreferencesOf(key to encoded)
        assertEquals(entries, preferences.preserveMalformedList(key, ReferenceEntryCodec::decodeFavoritesResult))
        assertEquals(encoded, preferences[key])
        assertEquals(1, preferences.asMap().size)
        preferences.remove(key)
        assertTrue(preferences.preserveMalformedList(key, ReferenceEntryCodec::decodeFavoritesResult).isEmpty())
        assertTrue(preferences.asMap().isEmpty())
    }

    @Test
    fun malformedValueIsPreservedExactlyAndExistingBackupNeverOverwritten() {
        val key = stringPreferencesKey("recent_v1")
        val firstBackup = stringPreferencesKey("recent_v1_malformed_backup_first")
        val secondBackup = stringPreferencesKey("recent_v1_malformed_backup_second")
        val raw = "{broken data: ☃"
        val preferences = mutablePreferencesOf(key to raw, firstBackup to "older backup")
        val ids = listOf("first", "second").iterator()
        assertTrue(preferences.preserveMalformedList(key, ReferenceEntryCodec::decodeRecentResult) { ids.next() }.isEmpty())
        preferences[key] = "[]"
        assertEquals("older backup", preferences[firstBackup])
        assertEquals(raw, preferences[secondBackup])
        assertEquals("[]", preferences[key])
        assertNull(preferences[stringPreferencesKey("favorites_v1")])
    }

    @Test
    fun malformedCharmSearchesAreBackedUpBeforeReplacement() {
        val key = stringPreferencesKey("charm_saved_searches_v1")
        val backup = stringPreferencesKey("charm_saved_searches_v1_malformed_backup_test")
        val preferences = mutablePreferencesOf(key to "[not valid json]")
        val result = preferences.preserveMalformedList(
            key,
            decode = { ReferenceEntryCodec.decodeListResult<CharmSavedSearch>(it) },
            backupId = { "test" }
        )
        assertTrue(result.isEmpty())
        preferences[key] = "[]"
        assertEquals("[not valid json]", preferences[backup])
    }
}
