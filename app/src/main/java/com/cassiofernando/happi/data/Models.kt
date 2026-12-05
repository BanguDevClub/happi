package com.cassiofernando.happi.data

import kotlinx.serialization.Serializable
import java.time.LocalDate

/**
 * A birthday stored on-device. [epochDay] keeps serialization independent from the
 * device calendar while [date] offers the java.time representation to the UI.
 */
@Serializable
data class Birthday(val id: String, val name: String, val epochDay: Long, val tags: List<String> = emptyList()) {
    val date: LocalDate
        get() = LocalDate.ofEpochDay(epochDay)
}

/** Everything Happi persists. Tags are user-visible names and act as their own identity. */
@Serializable
data class HappiData(val birthdays: List<Birthday> = emptyList(), val tags: List<String> = emptyList())
