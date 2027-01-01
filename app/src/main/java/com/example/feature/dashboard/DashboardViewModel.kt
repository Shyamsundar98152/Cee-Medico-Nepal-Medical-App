package com.example.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.NepalTime
import com.example.core.common.UiState
import com.example.data.di.AppContainer
import com.example.domain.model.ActiveMockExamState
import com.example.domain.model.DailyPyqQuiz
import com.example.domain.model.ExamModule
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class DashboardViewModel(
    private val container: AppContainer,
    private val currentUserId: String
) : ViewModel() {

    private val _dailyPyqState = MutableStateFlow<UiState<DailyPyqQuiz>>(UiState.Loading)
    val dailyPyqState: StateFlow<UiState<DailyPyqQuiz>> = _dailyPyqState.asStateFlow()

    private val _activeExam = MutableStateFlow<ActiveMockExamState?>(null)
    val activeExam: StateFlow<ActiveMockExamState?> = _activeExam.asStateFlow()

    private val _countdownText = MutableStateFlow("")
    val countdownText: StateFlow<String> = _countdownText.asStateFlow()

    private var loadedModule: ExamModule? = null

    init {
        startCountdownTicker()
    }

    fun onModuleChanged(module: ExamModule) {
        if (loadedModule != module) {
            loadedModule = module
            loadDailyPyq(module)
            observeActiveMock(module)
        }
    }

    fun loadDailyPyq(module: ExamModule) {
        viewModelScope.launch {
            _dailyPyqState.value = UiState.Loading
            val res = container.mcqRepository.getDailyPyq(module, currentUserId)
            _dailyPyqState.value = res.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Failed to load today's Daily PYQ.") }
            )
        }
    }

    private fun observeActiveMock(module: ExamModule) {
        viewModelScope.launch {
            container.mockExamRepository.observeActiveExam(currentUserId, module).collectLatest { state ->
                _activeExam.value = state
            }
        }
    }

    private fun startCountdownTicker() {
        viewModelScope.launch {
            while (true) {
                val now = System.currentTimeMillis()
                val remainingMs = NepalTime.millisUntilMidnightNepal(now)
                _countdownText.value = NepalTime.formatDurationSeconds(remainingMs / 1000L)
                delay(1000L)
            }
        }
    }
}
