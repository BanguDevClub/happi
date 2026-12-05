package com.cassiofernando.happi.data

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

enum class TagMutationResult {
    Success,
    Invalid,
    Duplicate,
    NotFound,
}

/**
 * Single source of truth for local data. All writes happen inside DataStore transactions so
 * birthday/tag references can never be torn apart by concurrent edits.
 */
class BirthdayRepository(private val dataStore: DataStore<Preferences>) {

    val data: Flow<HappiData> = dataStore.data
        .catch { error ->
            if (error is IOException) {
                Log.e(TAG, "Unable to read Happi data", error)
                emit(emptyPreferences())
            } else {
                throw error
            }
        }
        .map { preferences -> decode(preferences[DATA_KEY]).sanitized() }

    suspend fun saveBirthday(id: String?, name: String, date: LocalDate, selectedTags: List<String>) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return

        update { current ->
            val tagAccumulator = TagAccumulator(current.tags)
            val canonicalSelection = tagAccumulator.canonicalize(selectedTags)
            val birthday = Birthday(
                id = id ?: UUID.randomUUID().toString(),
                name = cleanName,
                epochDay = date.toEpochDay(),
                tags = canonicalSelection,
            )
            val birthdays = if (id != null && current.birthdays.any { it.id == id }) {
                current.birthdays.map { existing -> if (existing.id == id) birthday else existing }
            } else {
                current.birthdays + birthday
            }
            current.copy(tags = tagAccumulator.tags, birthdays = birthdays)
        }
    }

    /**
     * Adds imported birthdays in one transaction. Existing birthdays with the same
     * case-insensitive name and date are skipped; new tags are merged case-insensitively.
     *
     * @return how many birthdays were actually added.
     */
    suspend fun importBirthdays(drafts: List<BirthdayDraft>): Int {
        if (drafts.isEmpty()) return 0
        var imported = 0
        mutate { current ->
            var attemptImported = 0
            val seen = current.birthdays.mapTo(mutableSetOf()) { it.identityKey() }
            val tagAccumulator = TagAccumulator(current.tags)
            val newBirthdays = mutableListOf<Birthday>()
            drafts.forEach { draft ->
                val cleanName = draft.name.trim()
                if (cleanName.isEmpty()) return@forEach
                if (!seen.add(draft.identityKey())) return@forEach
                newBirthdays += Birthday(
                    id = UUID.randomUUID().toString(),
                    name = cleanName,
                    epochDay = draft.date.toEpochDay(),
                    tags = tagAccumulator.canonicalize(draft.tags),
                )
                attemptImported++
            }
            imported = attemptImported
            if (newBirthdays.isEmpty()) {
                current
            } else {
                current.copy(
                    tags = tagAccumulator.tags,
                    birthdays = current.birthdays + newBirthdays,
                )
            }
        }
        return imported
    }

    suspend fun deleteBirthday(id: String) {
        update { current -> current.copy(birthdays = current.birthdays.filterNot { it.id == id }) }
    }

    suspend fun createTag(rawName: String): TagMutationResult {
        val name = cleanTagName(rawName)
        if (name.isEmpty()) return TagMutationResult.Invalid
        var result = TagMutationResult.Success
        mutate { current ->
            if (current.tags.any { it.equals(name, ignoreCase = true) }) {
                result = TagMutationResult.Duplicate
                current
            } else {
                current.copy(tags = current.tags + name)
            }
        }
        return result
    }

    suspend fun renameTag(oldName: String, rawNewName: String): TagMutationResult {
        val newName = cleanTagName(rawNewName)
        if (newName.isEmpty()) return TagMutationResult.Invalid
        var result = TagMutationResult.Success
        mutate { current ->
            val oldCanonical = current.tags.firstOrNull { it.equals(oldName, ignoreCase = true) }
            when {
                oldCanonical == null -> {
                    result = TagMutationResult.NotFound
                    current
                }

                oldCanonical == newName -> current

                current.tags.any { !it.equals(oldCanonical, true) && it.equals(newName, true) } -> {
                    result = TagMutationResult.Duplicate
                    current
                }

                else -> current.copy(
                    tags = current.tags.map { if (it == oldCanonical) newName else it },
                    birthdays = current.birthdays.map { birthday ->
                        birthday.copy(
                            tags = birthday.tags.map { if (it == oldCanonical) newName else it },
                        )
                    },
                )
            }
        }
        return result
    }

    suspend fun deleteTag(name: String) {
        mutate { current ->
            val canonical = current.tags.firstOrNull { it.equals(name, ignoreCase = true) }
                ?: return@mutate current
            current.copy(
                tags = current.tags.filterNot { it == canonical },
                birthdays = current.birthdays.map { birthday ->
                    birthday.copy(tags = birthday.tags.filterNot { it == canonical })
                },
            )
        }
    }

    private suspend fun update(transform: (HappiData) -> HappiData) {
        mutate(transform)
    }

    private suspend fun mutate(transform: (HappiData) -> HappiData) {
        dataStore.edit { preferences ->
            val current = decode(preferences[DATA_KEY]).sanitized()
            preferences[DATA_KEY] = json.encodeToString(HappiData.serializer(), transform(current))
        }
    }

    private fun decode(raw: String?): HappiData {
        if (raw.isNullOrBlank()) return HappiData()
        return try {
            json.decodeFromString(HappiData.serializer(), raw)
        } catch (error: SerializationException) {
            Log.e(TAG, "Stored Happi data is unreadable, starting empty", error)
            HappiData()
        } catch (error: IllegalArgumentException) {
            Log.e(TAG, "Stored Happi data is invalid, starting empty", error)
            HappiData()
        }
    }

    private fun HappiData.sanitized(): HappiData {
        val cleanTags = tags
            .map(::cleanTagName)
            .filter(String::isNotEmpty)
            .distinctBy { it.lowercase(Locale.ROOT) }
        val canonicalTags = cleanTags.associateBy { it.lowercase(Locale.ROOT) }
        val cleanBirthdays = birthdays.mapNotNull { birthday ->
            val cleanName = birthday.name.trim()
            if (cleanName.isEmpty()) {
                null
            } else {
                birthday.copy(
                    name = cleanName,
                    tags = birthday.tags
                        .mapNotNull { tag -> canonicalTags[cleanTagName(tag).lowercase(Locale.ROOT)] }
                        .distinct(),
                )
            }
        }
        return HappiData(birthdays = cleanBirthdays, tags = cleanTags)
    }

    private class TagAccumulator(initial: List<String>) {
        private val mutableTags = initial.toMutableList()
        private val canonicalByLower = initial.associateByTo(
            mutableMapOf(),
        ) { it.lowercase(Locale.ROOT) }

        val tags: List<String>
            get() = mutableTags.toList()

        fun canonicalize(rawTags: List<String>): List<String> = rawTags
            .map(::cleanTagName)
            .filter(String::isNotEmpty)
            .mapNotNull { tag ->
                val lower = tag.lowercase(Locale.ROOT)
                canonicalByLower[lower] ?: run {
                    mutableTags += tag
                    canonicalByLower[lower] = tag
                    tag
                }
            }
            .distinct()

        private fun cleanTagName(raw: String): String = BirthdayRepository.cleanTagName(raw)
    }

    companion object {
        private const val TAG = "BirthdayRepository"
        private val DATA_KEY = stringPreferencesKey("happi_data_v1")
        private val WHITESPACE = Regex("\\s+")
        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            explicitNulls = false
        }

        fun cleanTagName(raw: String): String = raw.trim().replace(WHITESPACE, " ")
    }
}
