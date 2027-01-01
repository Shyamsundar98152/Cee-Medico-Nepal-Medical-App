package com.example.feature.cards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.di.AppContainer
import com.example.domain.model.ExamModule
import com.example.domain.model.StudyCard
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class StudyCardsViewModel(
    private val container: AppContainer,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedModule = MutableStateFlow(ExamModule.NMCLE)
    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _refreshMessage = MutableStateFlow<String?>(null)
    val refreshMessage: StateFlow<String?> = _refreshMessage.asStateFlow()

    private val _selectedCard = MutableStateFlow<StudyCard?>(null)
    val selectedCard: StateFlow<StudyCard?> = _selectedCard.asStateFlow()

    private val _lastReadCard = MutableStateFlow<StudyCard?>(null)
    val lastReadCard: StateFlow<StudyCard?> = _lastReadCard.asStateFlow()

    private val _isCardCompleted = MutableStateFlow(false)
    val isCardCompleted: StateFlow<Boolean> = _isCardCompleted.asStateFlow()

    private val _cardNote = MutableStateFlow("")
    val cardNote: StateFlow<String> = _cardNote.asStateFlow()

    private val _isBookmarked = MutableStateFlow(false)
    val isBookmarked: StateFlow<Boolean> = _isBookmarked.asStateFlow()

    val cards: StateFlow<List<StudyCard>> = _selectedModule
        .flatMapLatest { module -> container.studyCardRepository.observeStudyCards(module) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun setModule(module: ExamModule, pathOverride: String = "") {
        if (_selectedModule.value != module) {
            _selectedModule.value = module
            refresh(module, pathOverride)
            loadLastRead(module)
        }
    }

    fun loadLastRead(module: ExamModule = _selectedModule.value) {
        viewModelScope.launch {
            _lastReadCard.value = container.studyCardRepository.getLastReadCard(module)
        }
    }

    fun refresh(module: ExamModule = _selectedModule.value, pathOverride: String = "") {
        viewModelScope.launch {
            _isRefreshing.value = true
            _refreshMessage.value = null
            val res = container.studyCardRepository.refreshStudyCards(module, pathOverride)
            if (res.isFailure) {
                _refreshMessage.value = res.exceptionOrNull()?.localizedMessage
                    ?: "Study cards path not available yet on server."
            }
            _isRefreshing.value = false
        }
    }

    fun openCard(card: StudyCard) {
        _selectedCard.value = card
        val compositeId = "${card.moduleId}_${card.id}"
        viewModelScope.launch {
            container.studyCardRepository.markCardOpened(compositeId)
            _isCardCompleted.value = container.studyCardRepository.isCardCompleted(compositeId)
            _cardNote.value = container.studyCardRepository.getCardNote(compositeId)
            container.progressRepository.observeBookmarks(currentUserId, ExamModule.fromId(card.moduleId))
                .collect { bookmarks ->
                    _isBookmarked.value = bookmarks.any {
                        it.targetType == "study_card" && it.targetId == card.id
                    }
                }
        }
    }

    fun toggleCompleted(card: StudyCard) {
        val compositeId = "${card.moduleId}_${card.id}"
        val next = !_isCardCompleted.value
        _isCardCompleted.value = next
        viewModelScope.launch {
            container.studyCardRepository.setCardCompleted(compositeId, next)
        }
    }

    fun saveNote(card: StudyCard, note: String) {
        val compositeId = "${card.moduleId}_${card.id}"
        _cardNote.value = note
        viewModelScope.launch {
            container.studyCardRepository.saveCardNote(compositeId, note)
        }
    }

    fun toggleBookmark(card: StudyCard) {
        viewModelScope.launch {
            val module = ExamModule.fromId(card.moduleId)
            val nowBookmarked = container.progressRepository.toggleBookmark(
                uid = currentUserId,
                module = module,
                targetType = "study_card",
                targetId = card.id,
                title = card.title,
                subject = card.subject,
                chapter = card.chapter
            )
            _isBookmarked.value = nowBookmarked
        }
    }
}
