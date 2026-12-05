package com.cassiofernando.happi.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cassiofernando.happi.data.Birthday
import com.cassiofernando.happi.data.BirthdayDraft
import com.cassiofernando.happi.data.BirthdayRepository
import com.cassiofernando.happi.data.HappiData
import com.cassiofernando.happi.data.TagMutationResult
import com.cassiofernando.happi.domain.BirthdayGroup
import com.cassiofernando.happi.domain.BirthdayMath
import com.cassiofernando.happi.domain.UpcomingBirthday
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime

data class HappiUiState(
    val isLoading: Boolean = true,
    val today: LocalDate = LocalDate.now(),
    val birthdays: List<Birthday> = emptyList(),
    val tags: List<String> = emptyList(),
    val upcoming: List<UpcomingBirthday> = emptyList(),
    val groups: List<BirthdayGroup> = emptyList(),
    val activeTag: String? = null,
    val searchQuery: String = "",
    val groupByTag: Boolean = false,
    val calendarMonth: YearMonth = YearMonth.now(),
    val selectedDay: Int? = null,
    val calendarBirthdays: List<UpcomingBirthday> = emptyList(),
    val agenda: List<UpcomingBirthday> = emptyList(),
) {
    val hasBirthdays: Boolean get() = birthdays.isNotEmpty()
    val isFiltering: Boolean get() = activeTag != null || searchQuery.isNotBlank()
}

sealed interface HappiEvent {
    data class BirthdaysImported(val count: Int) : HappiEvent
    data object BirthdaySaved : HappiEvent
    data object BirthdayDeleted : HappiEvent
    data object TagCreated : HappiEvent
    data object TagRenamed : HappiEvent
    data object TagDeleted : HappiEvent
    data object TagDuplicate : HappiEvent
    data object Failure : HappiEvent
}

enum class CreateTagOutcome {
    Created,
    Invalid,
    Duplicate,
}

class HappiViewModel(private val repository: BirthdayRepository) : ViewModel() {

    private data class Filters(
        val activeTag: String? = null,
        val query: String = "",
        val groupByTag: Boolean = false,
        val month: YearMonth = YearMonth.now(),
        val selectedDay: Int? = null,
    )

    private val filters = MutableStateFlow(Filters())
    private val today = MutableStateFlow(LocalDate.now())

    private val _events = MutableSharedFlow<HappiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<HappiEvent> = _events.asSharedFlow()

    val uiState: StateFlow<HappiUiState> = combine(repository.data, filters, today) { data, filter, date ->
        buildState(data, filter, date)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = HappiUiState(isLoading = true, today = today.value),
    )

    init {
        viewModelScope.launch {
            while (isActive) {
                val now = ZonedDateTime.now()
                val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
                delay(Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1_000L))
                today.value = LocalDate.now()
            }
        }
    }

    fun refreshToday() {
        today.value = LocalDate.now()
    }

    fun setActiveTag(tag: String?) {
        filters.update { it.copy(activeTag = tag) }
    }

    fun setSearchQuery(query: String) {
        filters.update { it.copy(query = query) }
    }

    fun toggleGrouping() {
        filters.update { it.copy(groupByTag = !it.groupByTag) }
    }

    fun clearFilters() {
        filters.update { it.copy(activeTag = null, query = "") }
    }

    fun changeMonth(months: Long) {
        filters.update { it.copy(month = it.month.plusMonths(months), selectedDay = null) }
    }

    fun selectDay(day: Int) {
        filters.update { it.copy(selectedDay = if (it.selectedDay == day) null else day) }
    }

    fun clearSelectedDay() {
        filters.update { it.copy(selectedDay = null) }
    }

    fun saveBirthday(id: String?, name: String, date: LocalDate, tags: List<String>) {
        viewModelScope.launch {
            try {
                repository.saveBirthday(id = id, name = name, date = date, selectedTags = tags)
                _events.emit(HappiEvent.BirthdaySaved)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _events.emit(HappiEvent.Failure)
            }
        }
    }

    fun deleteBirthday(id: String) {
        viewModelScope.launch {
            try {
                repository.deleteBirthday(id)
                _events.emit(HappiEvent.BirthdayDeleted)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _events.emit(HappiEvent.Failure)
            }
        }
    }

    fun importBirthdays(drafts: List<BirthdayDraft>) {
        if (drafts.isEmpty()) return
        viewModelScope.launch {
            try {
                val imported = repository.importBirthdays(drafts)
                if (imported > 0) {
                    _events.emit(HappiEvent.BirthdaysImported(imported))
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _events.emit(HappiEvent.Failure)
            }
        }
    }

    fun createTag(rawName: String): CreateTagOutcome {
        val name = BirthdayRepository.cleanTagName(rawName)
        if (name.isEmpty()) return CreateTagOutcome.Invalid
        if (uiState.value.tags.any { it.equals(name, ignoreCase = true) }) {
            return CreateTagOutcome.Duplicate
        }
        viewModelScope.launch {
            when (repository.createTag(name)) {
                TagMutationResult.Success -> _events.emit(HappiEvent.TagCreated)
                TagMutationResult.Duplicate -> _events.emit(HappiEvent.TagDuplicate)
                else -> _events.emit(HappiEvent.Failure)
            }
        }
        return CreateTagOutcome.Created
    }

    fun renameTag(oldName: String, newName: String) {
        val cleanName = BirthdayRepository.cleanTagName(newName)
        if (cleanName.isEmpty()) {
            viewModelScope.launch { _events.emit(HappiEvent.Failure) }
            return
        }
        viewModelScope.launch {
            when (repository.renameTag(oldName, cleanName)) {
                TagMutationResult.Success -> {
                    filters.update { current ->
                        if (current.activeTag.equals(oldName, ignoreCase = true)) {
                            current.copy(activeTag = cleanName)
                        } else {
                            current
                        }
                    }
                    _events.emit(HappiEvent.TagRenamed)
                }

                TagMutationResult.Duplicate -> _events.emit(HappiEvent.TagDuplicate)

                else -> _events.emit(HappiEvent.Failure)
            }
        }
    }

    fun deleteTag(name: String) {
        viewModelScope.launch {
            try {
                repository.deleteTag(name)
                filters.update { current ->
                    if (current.activeTag.equals(name, ignoreCase = true)) {
                        current.copy(activeTag = null)
                    } else {
                        current
                    }
                }
                _events.emit(HappiEvent.TagDeleted)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _events.emit(HappiEvent.Failure)
            }
        }
    }

    private fun buildState(data: HappiData, filters: Filters, today: LocalDate): HappiUiState {
        val activeTag = filters.activeTag?.takeIf { candidate ->
            data.tags.any { it.equals(candidate, ignoreCase = true) }
        }
        val upcoming = BirthdayMath.upcoming(
            birthdays = data.birthdays,
            today = today,
            activeTag = activeTag,
            query = filters.query,
        )
        val monthBirthdays = BirthdayMath.monthBirthdays(
            birthdays = data.birthdays,
            month = filters.month,
            today = today,
            activeTag = activeTag,
        )
        val agenda = filters.selectedDay?.let { day ->
            monthBirthdays.filter { it.birthday.date.dayOfMonth == day }
        } ?: monthBirthdays
        return HappiUiState(
            isLoading = false,
            today = today,
            birthdays = data.birthdays,
            tags = data.tags,
            upcoming = upcoming,
            groups = if (filters.groupByTag) BirthdayMath.groupByTag(upcoming) else emptyList(),
            activeTag = activeTag,
            searchQuery = filters.query,
            groupByTag = filters.groupByTag,
            calendarMonth = filters.month,
            selectedDay = filters.selectedDay,
            calendarBirthdays = monthBirthdays,
            agenda = agenda,
        )
    }

    class Factory(private val repository: BirthdayRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = HappiViewModel(repository) as T
    }
}
