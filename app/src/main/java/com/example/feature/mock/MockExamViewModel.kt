package com.example.feature.mock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.di.AppContainer
import com.example.domain.model.ActiveMockExamState
import com.example.domain.model.ExamModule
import com.example.domain.model.MarkingScheme
import com.example.domain.model.McqQuestion
import com.example.domain.model.MockExamConfig
import com.example.domain.model.MockExamResult
import com.example.domain.model.QuestionPaletteState
import com.example.domain.model.UserProfile
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MockExamViewModel(
    private val container: AppContainer,
    private val currentUserId: String
) : ViewModel() {

    private val _activeExam = MutableStateFlow<ActiveMockExamState?>(null)
    val activeExam: StateFlow<ActiveMockExamState?> = _activeExam.asStateFlow()

    private val _lastSubmittedResult = MutableStateFlow<MockExamResult?>(null)
    val lastSubmittedResult: StateFlow<MockExamResult?> = _lastSubmittedResult.asStateFlow()

    private val _reviewQuestions = MutableStateFlow<List<McqQuestion>>(emptyList())
    val reviewQuestions: StateFlow<List<McqQuestion>> = _reviewQuestions.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _submitError = MutableStateFlow<String?>(null)
    val submitError: StateFlow<String?> = _submitError.asStateFlow()

    private val _flagMessage = MutableStateFlow<String?>(null)
    val flagMessage: StateFlow<String?> = _flagMessage.asStateFlow()

    private var timerJob: Job? = null
    private var activeProfile: UserProfile = UserProfile(uid = currentUserId)

    fun setProfile(profile: UserProfile) {
        activeProfile = profile
    }

    fun restoreSavedExam(module: ExamModule, onRestored: () -> Unit = {}) {
        viewModelScope.launch {
            container.mockExamRepository.observeActiveExam(currentUserId, module).collectLatest { saved ->
                if (saved != null && _activeExam.value == null) {
                    _activeExam.value = saved
                    startTimerLoop()
                    onRestored()
                }
            }
        }
    }

    fun startMockExam(
        config: MockExamConfig,
        onStarted: () -> Unit,
        onEmpty: (String) -> Unit
    ) {
        viewModelScope.launch {
            val module = ExamModule.fromId(config.moduleId)
            container.mcqRepository.refreshModuleQuestions(module, force = false)
            val pool = container.mcqRepository.getFilteredQuestions(module = module)
                .filter { q ->
                    (config.subjects.isEmpty() || q.subject in config.subjects) &&
                        (config.chapters.isEmpty() || q.chapter in config.chapters)
                }
            if (pool.isEmpty()) {
                onEmpty("No questions available locally for ${module.shortName}. Please sync while online.")
                return@launch
            }
            val selected = (if (config.randomized) pool.shuffled() else pool)
                .take(config.questionCount.coerceAtLeast(1))
            val started = container.mockExamRepository.startMockExam(currentUserId, config, selected)
            _activeExam.value = started
            _lastSubmittedResult.value = null
            _reviewQuestions.value = selected
            startTimerLoop()
            onStarted()
        }
    }

    fun startDirectQuiz(
        config: MockExamConfig,
        questions: List<McqQuestion>,
        onStarted: () -> Unit
    ) {
        if (questions.isEmpty()) return
        viewModelScope.launch {
            val started = container.mockExamRepository.startMockExam(currentUserId, config, questions)
            _activeExam.value = started
            _lastSubmittedResult.value = null
            _reviewQuestions.value = questions
            startTimerLoop()
            onStarted()
        }
    }

    fun selectAnswer(optionIndex: Int) {
        val current = _activeExam.value ?: return
        val q = current.questions.getOrNull(current.currentIndex) ?: return
        val updated = current.copy(
            selectedAnswers = current.selectedAnswers + (q.id to optionIndex),
            visitedQuestionIds = current.visitedQuestionIds + q.id
        )
        _activeExam.value = updated
        persistProgress(updated)
    }

    fun clearAnswer() {
        val current = _activeExam.value ?: return
        val q = current.questions.getOrNull(current.currentIndex) ?: return
        val updated = current.copy(
            selectedAnswers = current.selectedAnswers - q.id
        )
        _activeExam.value = updated
        persistProgress(updated)
    }

    fun toggleMarkForReview() {
        val current = _activeExam.value ?: return
        val q = current.questions.getOrNull(current.currentIndex) ?: return
        val nextMarked = if (q.id in current.markedForReview) {
            current.markedForReview - q.id
        } else {
            current.markedForReview + q.id
        }
        val updated = current.copy(markedForReview = nextMarked)
        _activeExam.value = updated
        persistProgress(updated)
    }

    fun toggleStrikeOption(questionId: String, optionIndex: Int) {
        val current = _activeExam.value ?: return
        val existing = current.eliminatedOptions[questionId].orEmpty()
        val updatedSet = if (optionIndex in existing) existing - optionIndex else existing + optionIndex
        _activeExam.value = current.copy(
            eliminatedOptions = current.eliminatedOptions + (questionId to updatedSet)
        )
    }

    fun toggleFlag(question: McqQuestion) {
        val current = _activeExam.value ?: return
        val nextFlag = question.id !in current.flaggedQuestionIds
        val updatedFlags = if (nextFlag) {
            current.flaggedQuestionIds + question.id
        } else {
            current.flaggedQuestionIds - question.id
        }
        _activeExam.value = current.copy(flaggedQuestionIds = updatedFlags)
        viewModelScope.launch {
            val res = container.progressRepository.flagQuestion(currentUserId, question, nextFlag)
            _flagMessage.value = res.fold(
                onSuccess = { flagged ->
                    if (flagged) "Question flagged for admin review." else "Question flag removed."
                },
                onFailure = { err -> err.localizedMessage ?: "Unable to update flag status." }
            )
        }
    }

    fun clearFlagMessage() {
        _flagMessage.value = null
    }

    fun jumpToQuestion(index: Int) {
        val current = _activeExam.value ?: return
        if (index !in current.questions.indices) return
        val targetId = current.questions[index].id
        val updated = current.copy(
            currentIndex = index,
            visitedQuestionIds = current.visitedQuestionIds + targetId
        )
        _activeExam.value = updated
        persistProgress(updated)
    }

    fun nextQuestion() {
        val current = _activeExam.value ?: return
        if (current.currentIndex < current.questions.lastIndex) {
            jumpToQuestion(current.currentIndex + 1)
        }
    }

    fun previousQuestion() {
        val current = _activeExam.value ?: return
        if (current.currentIndex > 0) {
            jumpToQuestion(current.currentIndex - 1)
        }
    }

    fun paletteStateFor(index: Int): QuestionPaletteState {
        val current = _activeExam.value ?: return QuestionPaletteState.NOT_VISITED
        val q = current.questions.getOrNull(index) ?: return QuestionPaletteState.NOT_VISITED
        val isAnswered = current.selectedAnswers.containsKey(q.id)
        val isMarked = current.markedForReview.contains(q.id)
        val isVisited = current.visitedQuestionIds.contains(q.id)
        return when {
            isAnswered && isMarked -> QuestionPaletteState.ANSWERED_AND_MARKED
            isMarked -> QuestionPaletteState.MARKED_FOR_REVIEW
            isAnswered -> QuestionPaletteState.ANSWERED
            isVisited -> QuestionPaletteState.VISITED_UNANSWERED
            else -> QuestionPaletteState.NOT_VISITED
        }
    }

    fun submitExam(onSubmitted: (String) -> Unit) {
        val current = _activeExam.value ?: return
        if (_isSubmitting.value) return
        timerJob?.cancel()
        viewModelScope.launch {
            _isSubmitting.value = true
            _submitError.value = null
            val res = container.mockExamRepository.submitMockExam(currentUserId, activeProfile, current)
            _isSubmitting.value = false
            res.fold(
                onSuccess = { result ->
                    _lastSubmittedResult.value = result
                    _reviewQuestions.value = current.questions
                    _activeExam.value = null
                    onSubmitted(result.attemptId)
                },
                onFailure = { err ->
                    _submitError.value = err.localizedMessage ?: "Submission failed. Saved locally."
                }
            )
        }
    }

    fun discardActiveExam(onDiscarded: () -> Unit) {
        val current = _activeExam.value ?: return
        timerJob?.cancel()
        viewModelScope.launch {
            container.mockExamRepository.discardActiveExam(
                currentUserId,
                current.sessionId,
                ExamModule.fromId(current.config.moduleId)
            )
            _activeExam.value = null
            onDiscarded()
        }
    }

    fun loadResultForReview(attemptId: String) {
        viewModelScope.launch {
            val res = container.mockExamRepository.getResultById(attemptId) ?: return@launch
            _lastSubmittedResult.value = res
            val allModuleQs = container.mcqRepository.getFilteredQuestions(ExamModule.fromId(res.moduleId))
            val byId = allModuleQs.associateBy { it.id }
            val matched = res.questionIds.mapNotNull { byId[it] }
            if (matched.isNotEmpty()) {
                _reviewQuestions.value = matched
            }
        }
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            var tickCounter = 0
            while (true) {
                delay(1000L)
                val current = _activeExam.value ?: break
                if (current.remainingSeconds <= 1L) {
                    val expired = current.copy(remainingSeconds = 0L)
                    _activeExam.value = expired
                    submitExam {}
                    break
                }
                val next = current.copy(remainingSeconds = current.remainingSeconds - 1L)
                _activeExam.value = next
                tickCounter++
                if (tickCounter % 5 == 0) {
                    persistProgress(next)
                }
            }
        }
    }

    private fun persistProgress(state: ActiveMockExamState) {
        viewModelScope.launch {
            container.mockExamRepository.saveExamProgress(currentUserId, state)
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }
}
