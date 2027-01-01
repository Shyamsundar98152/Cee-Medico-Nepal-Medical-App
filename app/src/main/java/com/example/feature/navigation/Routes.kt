package com.example.feature.navigation

import kotlinx.serialization.Serializable

@Serializable
data object DashboardRoute

@Serializable
data object PracticeRoute

@Serializable
data object PracticeSessionRoute

@Serializable
data object MockRoute

@Serializable
data object MockExamRoute

@Serializable
data class MockResultRoute(val attemptId: String)

@Serializable
data object StudyCardsRoute

@Serializable
data object StudyCardReaderRoute

@Serializable
data object MoreRoute

@Serializable
data object DailyPyqRoute

@Serializable
data object PyqBankRoute

@Serializable
data object MistakesRoute

@Serializable
data object BookmarksRoute

@Serializable
data object AnalyticsRoute

@Serializable
data object LeaderboardRoute

@Serializable
data object ScheduleRoute

@Serializable
data object HistoryRoute

@Serializable
data object SubscriptionRoute

@Serializable
data object ProfileRoute

@Serializable
data object SettingsRoute
