package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiParsedMilestone
import com.example.data.AiPassportService
import com.example.data.AiTaskState
import com.example.data.BuilderPassport
import com.example.data.MilestoneStamp
import com.example.data.PassportRepository
import com.example.data.StampCategory
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

private const val TAG = "PassportViewModel"

class PassportViewModel(
    private val repository: PassportRepository,
    private val aiService: AiPassportService,
    private val defaultDisplayName: String,
    private val currentYearDefault: Int = 2026
) : ViewModel() {

    private val _selectedYear = MutableStateFlow(currentYearDefault)
    val selectedYear: StateFlow<Int> = _selectedYear.asStateFlow()

    private val _aiBiodataState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val aiBiodataState: StateFlow<AiTaskState> = _aiBiodataState.asStateFlow()

    private val _aiParseState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val aiParseState: StateFlow<AiTaskState> = _aiParseState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _parsedDraft = MutableStateFlow<AiParsedMilestone?>(null)
    val parsedDraft: StateFlow<AiParsedMilestone?> = _parsedDraft.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val passportState: StateFlow<UiState<BuilderPassport?>> = _selectedYear
        .flatMapLatest { year ->
            repository.observePassport(year)
                .map<BuilderPassport?, UiState<BuilderPassport?>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    emit(UiState.Error(rootError.message ?: "Unable to load passport."))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val milestonesState: StateFlow<UiState<List<MilestoneStamp>>> = _selectedYear
        .flatMapLatest { year ->
            repository.observeMilestones(year)
                .map<List<MilestoneStamp>, UiState<List<MilestoneStamp>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    emit(UiState.Error(rootError.message ?: "Unable to load stamps."))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    init {
        ensureCurrentYearPassport()
    }

    fun selectYear(year: Int) {
        if (year in 2024..2027 && year != _selectedYear.value) {
            _selectedYear.value = year
            _aiBiodataState.value = AiTaskState.Idle
            ensureCurrentYearPassport()
        }
    }

    fun ensureCurrentYearPassport() {
        val year = _selectedYear.value
        viewModelScope.launch {
            repository.ensurePassportExists(
                year = year,
                defaultName = defaultDisplayName.ifBlank { "Builder" }
            ).onFailure { err ->
                Log.w(TAG, "Failed to initialize passport doc: ${err.message}")
            }
        }
    }

    fun updateProfile(
        fullName: String,
        roleTitle: String,
        location: String,
        language: String
    ) {
        val cleanName = fullName.trim()
        if (cleanName.isEmpty()) {
            _toastMessage.value = "Please enter your name."
            return
        }
        val year = _selectedYear.value
        viewModelScope.launch {
            repository.ensurePassportExists(year, cleanName, roleTitle, location, language)
            repository.updatePassportProfile(year, cleanName, roleTitle, location, language)
                .onSuccess { _toastMessage.value = "Passport details updated." }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to save profile." }
        }
    }

    fun toggleLanguage(currentPassport: BuilderPassport) {
        val nextLang = if (currentPassport.language == "hinglish") "en" else "hinglish"
        viewModelScope.launch {
            repository.updatePassportProfile(
                year = currentPassport.year,
                fullName = currentPassport.fullName.ifBlank { defaultDisplayName.ifBlank { "Builder" } },
                roleTitle = currentPassport.roleTitle,
                location = currentPassport.location,
                language = nextLang
            ).onSuccess {
                _toastMessage.value = if (nextLang == "hinglish") {
                    "AI language set to Hinglish."
                } else {
                    "AI language set to English."
                }
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Could not switch language."
            }
        }
    }

    fun generateAiBiodata(passport: BuilderPassport, milestones: List<MilestoneStamp>) {
        if (milestones.isEmpty()) {
            _toastMessage.value = "Pehle kam se kam 1 stamp add karein (Stamps tab mein)."
            return
        }
        if (_aiBiodataState.value is AiTaskState.Working) return

        viewModelScope.launch {
            _aiBiodataState.value = AiTaskState.Working
            try {
                val result = aiService.generateAnnualBiodata(
                    passport = passport,
                    milestones = milestones,
                    language = passport.language
                )
                repository.ensurePassportExists(
                    year = passport.year,
                    defaultName = passport.fullName.ifBlank { defaultDisplayName.ifBlank { "Builder" } },
                    defaultRole = passport.roleTitle,
                    defaultLocation = passport.location,
                    defaultLanguage = passport.language
                )
                val saveResult = repository.saveAiBiodata(
                    year = passport.year,
                    language = passport.language,
                    biodata = result
                )
                saveResult.onSuccess {
                    _aiBiodataState.value = AiTaskState.Success("AI biodata updated!")
                    _toastMessage.value = "Builder Passport AI biodata ready!"
                }.onFailure { err ->
                    _aiBiodataState.value = AiTaskState.Error(
                        err.localizedMessage ?: "Generated biodata could not be saved."
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI biodata generation timed out", e)
                _aiBiodataState.value = AiTaskState.Error("AI request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI biodata generation failed", e)
                _aiBiodataState.value = AiTaskState.Error(
                    e.localizedMessage ?: "Could not generate AI biodata."
                )
            }
        }
    }

    fun parseMilestoneNote(rawNote: String) {
        val cleaned = rawNote.trim()
        if (cleaned.length < 6) {
            _toastMessage.value = "Write a short line about what you built or achieved."
            return
        }
        if (_aiParseState.value is AiTaskState.Working) return

        viewModelScope.launch {
            _aiParseState.value = AiTaskState.Working
            try {
                val currentMonth = Calendar.getInstance().get(Calendar.MONTH) + 1
                val parsed = aiService.parseMilestoneFromNote(
                    rawNote = cleaned,
                    year = _selectedYear.value,
                    currentMonth = currentMonth
                )
                _parsedDraft.value = parsed
                _aiParseState.value = AiTaskState.Success("Details extracted!")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI milestone parse timed out", e)
                _aiParseState.value = AiTaskState.Error("AI request timed out. Try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI milestone parse failed", e)
                _aiParseState.value = AiTaskState.Error(
                    e.localizedMessage ?: "Could not extract stamp details."
                )
            }
        }
    }

    fun consumeParsedDraft() {
        _parsedDraft.value = null
        _aiParseState.value = AiTaskState.Idle
    }

    fun resetAiBiodataBanner() {
        _aiBiodataState.value = AiTaskState.Idle
    }

    fun addMilestone(
        title: String,
        description: String,
        category: StampCategory,
        month: Int,
        impactMetric: String,
        skillsText: String
    ) {
        val skills = skillsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        viewModelScope.launch {
            repository.addMilestone(
                year = _selectedYear.value,
                title = title,
                description = description,
                category = category,
                month = month,
                impactMetric = impactMetric,
                skills = skills
            ).onSuccess {
                _toastMessage.value = "Stamp added to ${_selectedYear.value} passport!"
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Failed to save stamp."
            }
        }
    }

    fun updateMilestone(
        milestoneId: String,
        title: String,
        description: String,
        category: StampCategory,
        month: Int,
        impactMetric: String,
        skillsText: String
    ) {
        val skills = skillsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        viewModelScope.launch {
            repository.updateMilestone(
                milestoneId = milestoneId,
                year = _selectedYear.value,
                title = title,
                description = description,
                category = category,
                month = month,
                impactMetric = impactMetric,
                skills = skills
            ).onSuccess {
                _toastMessage.value = "Stamp updated."
            }.onFailure {
                _toastMessage.value = it.localizedMessage ?: "Failed to update stamp."
            }
        }
    }

    fun deleteMilestone(milestoneId: String) {
        viewModelScope.launch {
            repository.deleteMilestone(milestoneId)
                .onSuccess { _toastMessage.value = "Stamp removed." }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to delete stamp." }
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }
}
