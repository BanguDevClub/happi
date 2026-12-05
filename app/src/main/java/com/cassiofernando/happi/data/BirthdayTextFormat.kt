package com.cassiofernando.happi.data

import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.Locale

/** Maximum amount of text accepted by the in-app importer. */
const val MAX_IMPORT_CHARACTERS: Int = 1_000_000

private const val MIN_BIRTH_YEAR = 1900
private const val FIELD_SEPARATOR = "|"
private const val SEPARATOR = " | "
private val KEY_WHITESPACE = Regex("\\s+")

/**
 * A birthday ready to be written to local storage. It is used by the text importer
 * and by bulk repository operations.
 */
data class BirthdayDraft(val name: String, val date: LocalDate, val tags: List<String> = emptyList())

data class BirthdayTextImport(val birthdays: List<BirthdayDraft>, val invalidLineCount: Int)

/**
 * Duplicate detection for imported birthdays. Names are compared without case or
 * repeated spaces so a backup does not create near-duplicates.
 */
data class BirthdayIdentityKey(val normalizedName: String, val epochDay: Long)

fun Birthday.identityKey(): BirthdayIdentityKey = BirthdayIdentityKey(
    normalizedName = normalizedNameForKey(name),
    epochDay = epochDay,
)

fun BirthdayDraft.identityKey(): BirthdayIdentityKey = BirthdayIdentityKey(
    normalizedName = normalizedNameForKey(name),
    epochDay = date.toEpochDay(),
)

fun normalizedNameForKey(name: String): String = name.trim().replace(KEY_WHITESPACE, " ").lowercase(Locale.ROOT)

/**
 * Human-readable text backup.
 *
 * Every non-empty line is one birthday:
 * `name | YYYY-MM-DD | optional tag | optional tag`.
 * Backslashes and pipes inside fields are escaped with a backslash.
 */
object BirthdayTextFormat {

    fun export(birthdays: List<Birthday>): String {
        if (birthdays.isEmpty()) return ""
        return birthdays
            .sortedWith(compareBy<Birthday>({ normalizedNameForKey(it.name) }, { it.date }))
            .joinToString(separator = "\n", postfix = "\n") { birthday ->
                buildString {
                    append(escape(birthday.name.trim()))
                    append(SEPARATOR)
                    append(birthday.date)
                    birthday.tags.forEach { tag ->
                        append(SEPARATOR)
                        append(escape(tag.trim()))
                    }
                }
            }
    }

    fun parse(text: String, today: LocalDate): BirthdayTextImport {
        var invalidLines = 0
        val birthdays = mutableListOf<BirthdayDraft>()
        text.removePrefix("\uFEFF").lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach
            val fields = splitFields(line)
            if (fields.size < 2) {
                invalidLines++
                return@forEach
            }
            val name = fields[0].trim()
            val date = parseDate(fields[1].trim(), today)
            if (name.isEmpty() || date == null) {
                invalidLines++
                return@forEach
            }
            val tags = fields
                .drop(2)
                .map(String::trim)
                .filter(String::isNotEmpty)
                .distinctBy { it.lowercase(Locale.ROOT) }
            birthdays += BirthdayDraft(name = name, date = date, tags = tags)
        }
        return BirthdayTextImport(birthdays = birthdays, invalidLineCount = invalidLines)
    }

    private fun parseDate(raw: String, today: LocalDate): LocalDate? {
        val date = try {
            LocalDate.parse(raw)
        } catch (error: DateTimeParseException) {
            return null
        }
        return date.takeIf { it.year >= MIN_BIRTH_YEAR && !it.isAfter(today) }
    }

    private fun splitFields(line: String): List<String> {
        val fields = mutableListOf<String>()
        val current = StringBuilder()
        var index = 0
        while (index < line.length) {
            val character = line[index]
            if (character == '\\' && index + 1 < line.length) {
                val next = line[index + 1]
                if (next == '\\' || next == '|') {
                    current.append(next)
                    index += 2
                    continue
                }
            }
            if (character == '|') {
                fields += current.toString()
                current.setLength(0)
            } else {
                current.append(character)
            }
            index++
        }
        fields += current.toString()
        return fields
    }

    private fun escape(field: String): String = field.replace("\\", "\\\\").replace(FIELD_SEPARATOR, "\\|")
}
