package com.example.feature.cards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.di.AppContainer
import com.example.domain.model.ExamModule
import com.example.domain.model.StudyCard
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class StudyCardsViewModel(
    private val container: AppContainer,
    private val currentUserId: String
) : ViewModel() {

    private var currentPathOverride: String = ""
    private var hasInitialized = false
    private var bookmarkObserverJob: Job? = null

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

    val cards: StateFlow<List<StudyCard>> = container.studyCardRepository
        .observeStudyCards()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun ensureLoaded(pathOverride: String = "") {
        val cleanOverride = pathOverride.trim()
        if (!hasInitialized || currentPathOverride != cleanOverride) {
            hasInitialized = true
            currentPathOverride = cleanOverride
            refresh(force = false, pathOverride = cleanOverride)
            loadLastRead()
        }
    }

    fun loadLastRead() {
        viewModelScope.launch {
            _lastReadCard.value = container.studyCardRepository.getLastReadCard()
        }
    }

    fun refresh(force: Boolean = true, pathOverride: String = currentPathOverride) {
        currentPathOverride = pathOverride.trim()
        viewModelScope.launch {
            _isRefreshing.value = true
            _refreshMessage.value = null
            val res = container.studyCardRepository.refreshStudyCards(
                force = force,
                customPath = currentPathOverride
            )
            container.studyCardRepository.syncStudentStudyProgress(currentUserId)
            if (res.isFailure) {
                _refreshMessage.value = res.exceptionOrNull()?.localizedMessage
                    ?: "Study notes path could not be loaded."
            }
            loadLastRead()
            _isRefreshing.value = false
        }
    }

    fun openCard(card: StudyCard, bookmarkModule: ExamModule = ExamModule.NMCLE) {
        _selectedCard.value = card
        val compositeId = "${StudyCard.GLOBAL_MODULE_ID}_${card.id}"
        bookmarkObserverJob?.cancel()
        viewModelScope.launch {
            container.studyCardRepository.markCardOpened(currentUserId, card)
            _isCardCompleted.value = container.studyCardRepository.isCardCompleted(compositeId)
            _cardNote.value = container.studyCardRepository.getCardNote(compositeId)
            loadLastRead()
        }
        bookmarkObserverJob = viewModelScope.launch {
            container.progressRepository.observeBookmarks(currentUserId, bookmarkModule)
                .collect { bookmarks ->
                    _isBookmarked.value = bookmarks.any {
                        it.targetType == "study_card" && it.targetId == card.id
                    }
                }
        }
    }

    fun openAdjacentCard(offset: Int, bookmarkModule: ExamModule = ExamModule.NMCLE): Boolean {
        val current = _selectedCard.value ?: return false
        val list = cards.value
        val idx = list.indexOfFirst { it.id == current.id }
        if (idx < 0) return false
        val next = list.getOrNull(idx + offset) ?: return false
        openCard(next, bookmarkModule)
        return true
    }

    fun adjacentState(card: StudyCard): Pair<Boolean, Boolean> {
        val list = cards.value
        val idx = list.indexOfFirst { it.id == card.id }
        return Pair(idx > 0, idx >= 0 && idx < list.lastIndex)
    }

    fun toggleCompleted(card: StudyCard) {
        val next = !_isCardCompleted.value
        _isCardCompleted.value = next
        viewModelScope.launch {
            container.studyCardRepository.setCardCompleted(currentUserId, card, next)
        }
    }

    fun saveNote(card: StudyCard, note: String) {
        _cardNote.value = note
        viewModelScope.launch {
            container.studyCardRepository.saveCardNote(currentUserId, card, note)
        }
    }

    fun toggleBookmark(card: StudyCard, bookmarkModule: ExamModule = ExamModule.NMCLE) {
        viewModelScope.launch {
            val nowBookmarked = container.progressRepository.toggleBookmark(
                uid = currentUserId,
                module = bookmarkModule,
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
