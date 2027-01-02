package com.example.core.firebase

import android.util.Log
import com.example.core.common.NepalTime
import com.example.core.common.StudyUrlUtils
import com.example.domain.model.AppUpdateConfig
import com.example.domain.model.DailyPyqQuiz
import com.example.domain.model.ExamModule
import com.example.domain.model.ExamScheduleItem
import com.example.domain.model.FlashcardItem
import com.example.domain.model.LeaderboardEntry
import com.example.domain.model.MarkingScheme
import com.example.domain.model.McqQuestion
import com.example.domain.model.MockExamResult
import com.example.domain.model.PaymentConfig
import com.example.domain.model.PaymentRequestRecord
import com.example.domain.model.SelfTestItem
import com.example.domain.model.StudyCard
import com.example.domain.model.StudyImage
import com.example.domain.model.StudyNoteSection
import com.example.domain.model.SubjectPerformance
import com.example.domain.model.UserProfile
import com.google.firebase.database.DataSnapshot

/**
 * Resilient RTDB DataSnapshot mappers that adapt to common CEE Medico Nepal RTDB node layouts
 * without crashing on extra keys, numeric type variance (Long vs Int vs Double), or nested vs flat sets.
 */
object RtdbMapper {
    private const val TAG = "RtdbMapper"

    fun parseUserProfile(uid: String, email: String, name: String, photoUrl: String, snapshot: DataSnapshot): UserProfile {
        if (!snapshot.exists()) {
            return UserProfile(uid = uid, email = email, name = name, photoUrl = photoUrl)
        }
        val profileNode = snapshot.child("profile")
        val accessNode = snapshot.child("access")

        val statusRaw = accessNode.readString("status", "subscriptionStatus", "accountStatus", "accessStatus")
            ?: snapshot.readString("subscriptionStatus", "status", "accountStatus", "accessStatus")
            ?: ""

        val normalizedStatus = statusRaw.lowercase()
        val isApprovedFlag = accessNode.readBoolean("approved", "isApproved", "isPremium", "premium")
            ?: snapshot.readBoolean("approved", "isApproved", "isPremium", "premium")
            ?: (normalizedStatus in setOf("approved", "active", "premium"))
        val isBlockedFlag = accessNode.readBoolean("blocked", "isBlocked", "disabled")
            ?: snapshot.readBoolean("blocked", "isBlocked", "disabled")
            ?: (normalizedStatus == "blocked")

        val expiresRaw = accessNode.readLong("subscriptionExpiresAt", "expiryDate", "expiresAt", "validUntil")
            ?: NepalTime.parseIsoOrDateToMillis(accessNode.readString("subscriptionExpiresAt", "expiryDate", "expiresAt", "validUntil"))
            ?: snapshot.readLong("subscriptionExpiresAt", "expiryDate", "expiresAt", "validUntil")
            ?: NepalTime.parseIsoOrDateToMillis(snapshot.readString("subscriptionExpiresAt", "expiryDate", "expiresAt"))
            ?: 0L

        val registeredAt = accessNode.readLong("registeredAt")
            ?: NepalTime.parseIsoOrDateToMillis(accessNode.readString("registeredAt"))
            ?: 0L
        val demoStarted = accessNode.readLong("demoStartedAt", "trialStartedAt", "registeredAt")
            ?: NepalTime.parseIsoOrDateToMillis(accessNode.readString("demoStartedAt", "registeredAt"))
            ?: snapshot.readLong("demoStartedAt", "trialStartedAt")
            ?: NepalTime.parseIsoOrDateToMillis(snapshot.readString("demoStartedAt"))
            ?: registeredAt
        val demoExpires = accessNode.readLong("demoExpiresAt", "trialExpiresAt")
            ?: NepalTime.parseIsoOrDateToMillis(accessNode.readString("demoExpiresAt"))
            ?: snapshot.readLong("demoExpiresAt", "trialExpiresAt")
            ?: NepalTime.parseIsoOrDateToMillis(snapshot.readString("demoExpiresAt"))
            ?: if (demoStarted > 0L && (normalizedStatus == "demo" || statusRaw.isBlank())) {
                demoStarted + com.example.domain.model.AccessControlEvaluator.ONE_DAY_MILLIS
            } else {
                0L
            }
        val createdAt = profileNode.readLong("createdAt", "joinedAt")
            ?: NepalTime.parseIsoOrDateToMillis(profileNode.readString("createdAt"))
            ?: registeredAt.takeIf { it > 0L }
            ?: snapshot.readLong("createdAt", "joinedAt")
            ?: NepalTime.parseIsoOrDateToMillis(snapshot.readString("createdAt"))
            ?: 0L

        val selectedCourseRaw = profileNode.readString("selectedCourse", "selectedModule", "module")
            ?: snapshot.readString("selectedCourse", "selectedModule", "module")

        return UserProfile(
            uid = uid,
            name = profileNode.readString("name", "displayName", "fullName")
                ?: snapshot.readString("name", "displayName", "fullName")
                ?: name,
            publicName = profileNode.readString("publicName", "leaderboardName")
                ?: snapshot.readString("publicName", "leaderboardName")
                ?: "",
            email = profileNode.readString("email")
                ?: accessNode.readString("email")
                ?: snapshot.readString("email")
                ?: email,
            photoUrl = profileNode.readString("photoUrl", "photoURL", "avatarUrl", "photo")
                ?: snapshot.readString("photoUrl", "photoURL", "avatarUrl", "photo")
                ?: photoUrl,
            selectedModule = ExamModule.fromId(selectedCourseRaw),
            hasSelectedCourseOnServer = !selectedCourseRaw.isNullOrBlank(),
            role = profileNode.readString("role")
                ?: accessNode.readString("role")
                ?: snapshot.readString("role")
                ?: "student",
            isBlocked = isBlockedFlag,
            blockedReason = accessNode.readString("blockedReason", "blockReason", "reason")
                ?: snapshot.readString("blockedReason", "blockReason", "reason")
                ?: "",
            isApproved = isApprovedFlag,
            subscriptionStatus = statusRaw.ifBlank { if (isApprovedFlag) "approved" else "none" },
            subscriptionPlan = accessNode.readString("subscriptionPlan", "plan", "planName")
                ?: snapshot.readString("subscriptionPlan", "plan", "planName")
                ?: "",
            subscriptionExpiresAtMillis = expiresRaw,
            demoStartedAtMillis = demoStarted,
            demoExpiresAtMillis = demoExpires,
            createdAtMillis = createdAt,
            lastActiveAtMillis = profileNode.readLong("lastActiveAt")
                ?: snapshot.readLong("lastActiveAt")
                ?: 0L,
            pendingPaymentId = profileNode.readString("pendingPaymentId")
                ?: accessNode.readString("pendingPaymentId")
                ?: snapshot.readString("pendingPaymentId")
                ?: "",
            pendingPlanName = profileNode.readString("pendingPlanName")
                ?: accessNode.readString("pendingPlanName")
                ?: snapshot.readString("pendingPlanName")
                ?: ""
        )
    }

    fun parseMcqCollection(snapshot: DataSnapshot, module: ExamModule): List<McqQuestion> {
        if (!snapshot.exists()) return emptyList()
        val result = mutableListOf<McqQuestion>()
        extractMcqsRecursive(
            node = snapshot,
            module = module,
            pathSegments = emptyList(),
            out = result
        )
        return result.distinctBy { it.id }
    }

    private fun extractMcqsRecursive(
        node: DataSnapshot,
        module: ExamModule,
        pathSegments: List<String>,
        out: MutableList<McqQuestion>
    ) {
        if (!node.exists()) return

        if (looksLikeMcqObject(node)) {
            val inferredSubject = pathSegments.getOrNull(0).orEmpty().ifBlank { "General" }
            val inferredChapter = pathSegments.getOrNull(1).orEmpty().ifBlank { "Core Concepts" }
            val inferredTopic = pathSegments.getOrNull(2).orEmpty()
            val q = parseSingleMcq(
                snapshot = node,
                module = module,
                fallbackId = (pathSegments + (node.key ?: "q")).joinToString("_"),
                fallbackSubject = inferredSubject,
                fallbackChapter = inferredChapter,
                fallbackTopic = inferredTopic
            )
            if (q != null) out.add(q)
            return
        }

        // If node has a "questions" child array/map alongside metadata (e.g., set { name, subject, chapter, questions: [...] })
        val nestedQuestions = node.child("questions")
        if (nestedQuestions.exists() && nestedQuestions.childrenCount > 0) {
            val isTopLevelSet = pathSegments.size <= 1
            val subject = node.readString("subject", "subjectName")
                ?: if (isTopLevelSet) "Other" else pathSegments.getOrNull(0)
                ?: "Other"
            val chapter = node.readString(
                "chapter",
                "chapterName",
                "chapterTitle",
                "setName",
                "setTitle",
                "name",
                "title",
                "label"
            )
                ?: pathSegments.getOrNull(1)?.let { formatNodeKeyAsLabel(it) }
                ?: node.key?.let { formatNodeKeyAsLabel(it) }
                ?: "Practice Set"
            val topic = node.readString("topic", "topicName")
                ?: pathSegments.getOrNull(2).orEmpty()
            val isPyqSet = node.readBoolean("isPyq", "pyq") ?: false
            val yearSet = node.readString("year", "examYear").orEmpty()
            val sourceSet = node.readString("source").orEmpty()
            val setKeyPrefix = pathSegments.joinToString("_").ifBlank { node.key ?: "set" }

            for (child in nestedQuestions.children) {
                val parsed = parseSingleMcq(
                    snapshot = child,
                    module = module,
                    fallbackId = "${module.id}_${setKeyPrefix}_${child.key}",
                    fallbackSubject = subject,
                    fallbackChapter = chapter,
                    fallbackTopic = topic,
                    defaultPyq = isPyqSet,
                    defaultYear = yearSet,
                    defaultSource = sourceSet
                )
                if (parsed != null) out.add(parsed)
            }
            return
        }

        for (child in node.children) {
            val key = child.key ?: continue
            if (key in METADATA_KEYS) continue
            extractMcqsRecursive(
                node = child,
                module = module,
                pathSegments = pathSegments + key,
                out = out
            )
        }
    }

    private fun looksLikeMcqObject(node: DataSnapshot): Boolean {
        val hasQuestionText = node.hasChild("question") || node.hasChild("q") ||
            node.hasChild("questionText") || node.hasChild("stem")
        val hasOptions = node.hasChild("options") || node.hasChild("choices") ||
            (node.hasChild("a") && node.hasChild("b"))
        return hasQuestionText && hasOptions
    }

    fun parseSingleMcq(
        snapshot: DataSnapshot,
        module: ExamModule,
        fallbackId: String,
        fallbackSubject: String = "General",
        fallbackChapter: String = "Core",
        fallbackTopic: String = "",
        defaultPyq: Boolean = false,
        defaultYear: String = "",
        defaultSource: String = ""
    ): McqQuestion? {
        val questionText = snapshot.readString("question", "q", "questionText", "stem", "text")
            ?.trim()
            ?: return null
        if (questionText.isBlank()) return null

        val options = extractOptions(snapshot)
        if (options.size < 2) return null

        val correctIndex = extractCorrectIndex(snapshot, options)
        val id = snapshot.readString("id", "qid", "questionId") ?: fallbackId
        val subject = snapshot.readString("subject", "subjectName")?.ifBlank { fallbackSubject } ?: fallbackSubject
        val chapter = snapshot.readString("chapter", "chapterName", "setName", "chapterTitle")
            ?.takeIf { it.isNotBlank() && !it.equals("Practice Set", ignoreCase = true) }
            ?: fallbackChapter
        val topic = snapshot.readString("topic", "topicName")?.ifBlank { fallbackTopic } ?: fallbackTopic
        val explanation = snapshot.readString("explanation", "exp", "rationale", "solution") ?: ""
        val source = snapshot.readString("source", "reference")?.ifBlank { defaultSource } ?: defaultSource
        val year = snapshot.readString("year", "examYear")?.ifBlank { defaultYear } ?: defaultYear
        val isPyq = snapshot.readBoolean("isPyq", "pyq")
            ?: (defaultPyq || year.isNotBlank() || source.contains("PYQ", ignoreCase = true) ||
                source.contains("CEE", ignoreCase = true) || source.contains("NMCLE", ignoreCase = true))
        val rawImageUrl = snapshot.readString(
            "imageUrl",
            "image_url",
            "imageLink",
            "image",
            "img",
            "diagramUrl",
            "diagram_url",
            "diagram",
            "photoUrl",
            "photo",
            "pic",
            "picture"
        ) ?: extractFirstMediaUrl(snapshot)
        val imageUrl = StudyUrlUtils.normalizeImageUrl(rawImageUrl).ifBlank { rawImageUrl.trim() }

        return McqQuestion(
            id = id,
            moduleId = module.id,
            subject = subject,
            chapter = chapter,
            topic = topic,
            question = questionText,
            options = options,
            correctIndex = correctIndex.coerceIn(0, options.lastIndex),
            explanation = explanation,
            source = source,
            year = year,
            isPyq = isPyq,
            imageUrl = imageUrl
        )
    }

    private fun extractFirstMediaUrl(snapshot: DataSnapshot): String {
        for (key in listOf("media", "images", "imageUrls", "diagrams")) {
            val container = snapshot.child(key)
            if (!container.exists()) continue
            for (child in container.children) {
                val url = if (child.childrenCount > 0) {
                    child.readString("url", "imageUrl", "src", "link")
                } else {
                    child.value?.toString()?.trim()?.takeIf { it.isNotBlank() && it != "null" }
                }
                if (!url.isNullOrBlank()) return url
            }
        }
        return ""
    }

    private fun formatNodeKeyAsLabel(rawKey: String): String {
        val cleaned = rawKey.trim()
        if (cleaned.isEmpty()) return "Practice Set"
        return cleaned
            .replace(Regex("[_]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun extractOptions(snapshot: DataSnapshot): List<String> {
        val optionsNode = snapshot.child("options").takeIf { it.exists() }
            ?: snapshot.child("choices").takeIf { it.exists() }
        if (optionsNode != null) {
            val list = mutableListOf<String>()
            // Support both array/numeric keys and map {"A": "...", "B": "..."}
            val children = optionsNode.children.toList()
            val keyed = children.associateBy { it.key?.uppercase() }
            if (keyed.containsKey("A") && keyed.containsKey("B")) {
                listOf("A", "B", "C", "D").forEach { k ->
                    keyed[k]?.getValue(String::class.java)?.let { if (it.isNotBlank()) list.add(it) }
                }
            } else {
                children.forEach { child ->
                    val v = child.value?.toString()?.trim()
                    if (!v.isNullOrBlank()) list.add(v)
                }
            }
            if (list.isNotEmpty()) return list
        }
        return listOfNotNull(
            snapshot.readString("optionA", "a", "A"),
            snapshot.readString("optionB", "b", "B"),
            snapshot.readString("optionC", "c", "C"),
            snapshot.readString("optionD", "d", "D")
        ).filter { it.isNotBlank() }
    }

    private fun extractCorrectIndex(snapshot: DataSnapshot, options: List<String>): Int {
        val raw = snapshot.child("correctIndex").value
            ?: snapshot.child("correctAnswerIndex").value
            ?: snapshot.child("correct").value
            ?: snapshot.child("answer").value
            ?: snapshot.child("ans").value
            ?: return 0

        return when (raw) {
            is Number -> {
                val n = raw.toInt()
                if (n in options.indices) n else if (n - 1 in options.indices) n - 1 else 0
            }
            is String -> {
                val trimmed = raw.trim()
                when (trimmed.uppercase()) {
                    "A", "OPTION_A" -> 0
                    "B", "OPTION_B" -> 1
                    "C", "OPTION_C" -> 2
                    "D", "OPTION_D" -> 3
                    else -> trimmed.toIntOrNull()?.let { idx ->
                        if (idx in options.indices) idx else if (idx - 1 in options.indices) idx - 1 else 0
                    } ?: options.indexOfFirst { it.equals(trimmed, ignoreCase = true) }.coerceAtLeast(0)
                }
            }
            else -> 0
        }
    }

    fun parseDailyPyq(
        quizSnapshot: DataSnapshot,
        indexSnapshot: DataSnapshot?,
        configSnapshot: DataSnapshot?,
        module: ExamModule,
        dateKey: String
    ): DailyPyqQuiz {
        if (!quizSnapshot.exists() && (indexSnapshot == null || !indexSnapshot.exists())) {
            return DailyPyqQuiz(dateKey = dateKey, module = module, isConfigured = false)
        }
        val sourceNode = if (quizSnapshot.exists()) quizSnapshot else indexSnapshot!!
        val questionsNode = sourceNode.child("questions").takeIf { it.exists() } ?: sourceNode
        val questions = mutableListOf<McqQuestion>()
        for (child in questionsNode.children) {
            if (child.key in METADATA_KEYS) continue
            parseSingleMcq(
                snapshot = child,
                module = module,
                fallbackId = "daily_${module.id}_${dateKey}_${child.key}",
                fallbackSubject = child.readString("subject") ?: "Daily PYQ",
                fallbackChapter = dateKey,
                defaultPyq = true,
                defaultYear = dateKey.take(4),
                defaultSource = "Daily PYQ Challenge ($dateKey)"
            )?.let { questions.add(it) }
        }

        val moduleConfig = configSnapshot?.child(module.dailyModuleKey)?.takeIf { it.exists() } ?: configSnapshot
        val durationMin = sourceNode.readInt("durationMinutes", "duration")
            ?: moduleConfig?.readInt("durationMinutes", "duration")
            ?: (questions.size.coerceAtLeast(10))
        val singleAttempt = sourceNode.readBoolean("singleAttempt", "oneAttemptOnly")
            ?: moduleConfig?.readBoolean("singleAttempt", "oneAttemptOnly")
            ?: true

        val marking = MarkingScheme(
            correctMarks = sourceNode.readDouble("correctMarks")
                ?: moduleConfig?.readDouble("correctMarks") ?: 1.0,
            negativeMarks = sourceNode.readDouble("negativeMarks")
                ?: moduleConfig?.readDouble("negativeMarks") ?: 0.25,
            unansweredMarks = 0.0
        )

        val availableFrom = sourceNode.readLong("availableFrom", "startTime")
            ?: NepalTime.parseIsoOrDateToMillis(sourceNode.readString("availableFrom", "startTime"))
            ?: 0L
        val availableUntil = sourceNode.readLong("availableUntil", "endTime")
            ?: NepalTime.parseIsoOrDateToMillis(sourceNode.readString("availableUntil", "endTime"))
            ?: 0L

        return DailyPyqQuiz(
            dateKey = dateKey,
            module = module,
            title = sourceNode.readString("title", "name") ?: "Daily PYQ Challenge • $dateKey",
            description = sourceNode.readString("description")
                ?: "Today's curated previous year questions in Nepal Standard Time.",
            questions = questions,
            durationMinutes = durationMin,
            markingScheme = marking,
            singleAttemptOnly = singleAttempt,
            availableFromMillis = availableFrom,
            availableUntilMillis = availableUntil,
            isConfigured = questions.isNotEmpty()
        )
    }

    fun parseExamSchedules(snapshot: DataSnapshot, filterModule: ExamModule? = null): List<ExamScheduleItem> {
        if (!snapshot.exists()) return emptyList()
        val list = mutableListOf<ExamScheduleItem>()
        for (child in snapshot.children) {
            // Support either direct map of schedule items or module-grouped schedules
            if (child.hasChild("title") || child.hasChild("startTime") || child.hasChild("startAt") || child.hasChild("date")) {
                parseSingleSchedule(child, null)?.let { list.add(it) }
            } else {
                val inferredModule = ExamModule.fromId(child.key)
                for (nested in child.children) {
                    parseSingleSchedule(nested, inferredModule)?.let { list.add(it) }
                }
            }
        }
        return list
            .filter { filterModule == null || it.module == filterModule }
            .sortedBy { it.startTimeMillis }
    }

    private fun parseSingleSchedule(node: DataSnapshot, fallbackModule: ExamModule?): ExamScheduleItem? {
        val title = node.readString("title", "name", "examTitle") ?: return null
        val module = node.readString("module", "examModule")?.let { ExamModule.fromId(it) }
            ?: fallbackModule
            ?: ExamModule.NMCLE
        val startMillis = node.readLong("startTimeMillis", "startTimestamp", "startTime", "startAt")
            ?: NepalTime.parseIsoOrDateToMillis(node.readString("startTime", "startAt", "dateTime", "date"))
            ?: 0L
        val durationMin = node.readInt("durationMinutes", "duration") ?: 45
        val endMillis = node.readLong("endTimeMillis", "endTimestamp", "endTime", "endAt")
            ?: NepalTime.parseIsoOrDateToMillis(node.readString("endTime", "endAt"))
            ?: if (startMillis > 0L) startMillis + durationMin * 60_000L else 0L

        return ExamScheduleItem(
            id = node.key ?: title.hashCode().toString(),
            title = title,
            module = module,
            subjectFilter = node.readString("subject") ?: "",
            dateDisplay = node.readString("date") ?: NepalTime.formatDateOnly(startMillis),
            startTimeMillis = startMillis,
            endTimeMillis = endMillis,
            durationMinutes = durationMin,
            questionCount = node.readInt("questionCount", "totalQuestions", "count") ?: 50,
            instructions = node.readString("instructions", "description")
                ?: "Negative marking applies as configured. Ensure stable power before starting.",
            isWeeklyMock = node.readBoolean("isWeeklyMock", "weekly") ?: false,
            allowReattempt = node.readBoolean("allowReattempt", "allowRetake") ?: false,
            markingScheme = MarkingScheme(
                correctMarks = node.readDouble("correctMarks", "pos") ?: 1.0,
                negativeMarks = node.readDouble("negativeMarks", "neg") ?: 0.25,
                unansweredMarks = 0.0
            )
        )
    }

    fun parseStudyCards(
        snapshot: DataSnapshot,
        moduleId: String = StudyCard.GLOBAL_MODULE_ID
    ): List<StudyCard> {
        if (!snapshot.exists()) return emptyList()
        val out = mutableListOf<StudyCard>()
        extractStudyCardsRecursive(snapshot, moduleId, emptyList(), out)
        return out
            .distinctBy { it.id }
            .sortedWith(compareBy({ it.subject.lowercase() }, { it.chapter.lowercase() }, { it.title.lowercase() }))
    }

    fun parseStudyCards(snapshot: DataSnapshot, module: ExamModule): List<StudyCard> =
        parseStudyCards(snapshot, module.id)

    private fun extractStudyCardsRecursive(
        node: DataSnapshot,
        moduleId: String,
        path: List<String>,
        out: MutableList<StudyCard>
    ) {
        if (!node.exists()) return
        val looksLikeCard = path.size >= 3 ||
            node.hasChild("title") || node.hasChild("definitions") ||
            node.hasChild("importantPoints") || node.hasChild("examPearls") ||
            node.hasChild("learningObjectives") || node.hasChild("quickRevision") ||
            node.hasChild("noteSections") || node.hasChild("notesSections") ||
            node.hasChild("clinicalPearls") || node.hasChild("flashcards") ||
            node.hasChild("selfTest") || node.hasChild("notes") ||
            node.hasChild("summary") || node.hasChild("content")

        // Ensure a subject or chapter container isn't misidentified if its children are topics
        val hasTopicChildren = path.size < 3 && !node.hasChild("title") &&
            !node.hasChild("noteSections") && !node.hasChild("quickRevision") &&
            !node.hasChild("flashcards") && !node.hasChild("selfTest") &&
            !node.hasChild("summary") && !node.hasChild("definitions") &&
            node.childrenCount > 0 && node.children.any { it.hasChild("title") || it.hasChild("noteSections") || it.hasChild("flashcards") || it.hasChild("quickRevision") || it.hasChild("summary") }

        if (looksLikeCard && !hasTopicChildren) {
            val subjectKey = path.getOrNull(0) ?: node.readString("subject") ?: "General"
            val chapterKey = path.getOrNull(1) ?: node.readString("chapter") ?: "Core"
            val topicKey = path.getOrNull(2) ?: node.key ?: "Topic"

            val subject = node.readString("subject") ?: subjectKey
            val chapter = node.readString("chapter") ?: chapterKey
            val topic = node.readString("topic") ?: topicKey
            val title = node.readString("title", "topicTitle", "name") ?: topic
            val cardId = "${subjectKey}_${chapterKey}_${topicKey}"

            val media = parseNormalizedStudyMedia(node)

            val metaNode = node.child("metadata")
            val topicType = metaNode.readString("topicType") ?: node.readString("topicType") ?: ""
            val metaSource = metaNode.readString("source") ?: node.readString("source") ?: ""
            val tags = metaNode.readStringList("tags").ifEmpty { node.readStringList("tags") }

            val noteSections = parseNoteSections(
                node.child("noteSections").takeIf { it.exists() }
                    ?: node.child("notesSections").takeIf { it.exists() }
                    ?: node.child("sections").takeIf { it.exists() }
            )
            val notesText = if (node.child("notes").exists() && node.child("notes").value is String) {
                node.readString("notes") ?: ""
            } else {
                ""
            }

            val flashcards = node.child("flashcards").children.mapNotNull { fc ->
                val front = fc.readString("front", "question", "q") ?: return@mapNotNull null
                val back = fc.readString("back", "answer", "a") ?: return@mapNotNull null
                val hint = fc.readString("hint") ?: ""
                FlashcardItem(front = front, back = back, hint = hint)
            }

            val selfTest = node.child("selfTest").children.mapNotNull { q ->
                val question = q.readString("question", "q") ?: return@mapNotNull null
                val answer = q.readString("answer", "a") ?: ""
                val explanation = q.readString("explanation", "exp", "rationale") ?: ""
                SelfTestItem(question = question, answer = answer, explanation = explanation)
            }

            val pearls = node.readStringList("clinicalPearls", "pearls", "examPearls", "highYield")

            out.add(
                StudyCard(
                    id = node.readString("id") ?: cardId,
                    moduleId = moduleId,
                    subjectKey = subjectKey,
                    chapterKey = chapterKey,
                    topicKey = topicKey,
                    subject = subject,
                    chapter = chapter,
                    topic = topic,
                    title = title,
                    subheading = node.readString("subheading", "subtitle") ?: "",
                    summary = node.readString("summary") ?: "",
                    difficulty = node.readString("difficulty") ?: "",
                    topicType = topicType,
                    tags = tags,
                    learningObjectives = node.readStringList("learningObjectives", "objectives"),
                    quickRevision = node.readStringList("quickRevision", "keyPoints"),
                    noteSections = noteSections,
                    notesText = notesText,
                    clinicalPearls = pearls,
                    definitions = node.readStringList("definitions", "definition"),
                    importantPoints = node.readStringList("importantPoints", "points", "content"),
                    classification = node.readStringList("classification", "classifications"),
                    drugExamples = node.readStringList("drugExamples", "drugs"),
                    clinicalCorrelations = node.readStringList("clinicalCorrelations", "clinical"),
                    pathogenesis = node.readString("pathogenesis") ?: "",
                    diagnosis = node.readString("diagnosis") ?: "",
                    investigations = node.readStringList("investigations"),
                    management = node.readStringList("management", "treatment"),
                    examPearls = pearls,
                    mnemonics = node.readStringList("mnemonics", "mnemonic"),
                    flashcards = flashcards,
                    selfTest = selfTest,
                    references = node.readStringList("references"),
                    selfAssessmentQuestionIds = node.readStringList("selfAssessmentQuestionIds", "questionIds"),
                    images = media,
                    source = metaSource,
                    updatedAtMillis = node.readLong("updatedAt", "updatedAtMillis") ?: 0L
                )
            )
            return
        }

        for (child in node.children) {
            val key = child.key ?: continue
            extractStudyCardsRecursive(child, moduleId, path + key, out)
        }
    }

    private fun parseNoteSections(sectionsNode: DataSnapshot?): List<StudyNoteSection> {
        if (sectionsNode == null || !sectionsNode.exists()) return emptyList()
        return sectionsNode.children.mapNotNull { sec ->
            val heading = sec.readString("heading", "title") ?: "Notes"
            val content = sec.readString("content", "body", "text") ?: ""
            val points = sec.readStringList("points", "bullets")
            if (content.isBlank() && points.isEmpty() && heading == "Notes") return@mapNotNull null
            StudyNoteSection(heading = heading, content = content, points = points)
        }
    }

    private fun parseNormalizedStudyMedia(topicNode: DataSnapshot): List<StudyImage> {
        val rawNodes = mutableListOf<Any>()

        val mediaNode = topicNode.child("media")
        if (mediaNode.exists()) {
            mediaNode.children.forEach { rawNodes.add(it) }
        }
        listOf("images", "imageUrls", "diagrams").forEach { key ->
            val legacy = topicNode.child(key)
            if (legacy.exists()) {
                legacy.children.forEach { child ->
                    if (child.childrenCount > 0) {
                        rawNodes.add(child)
                    } else {
                        child.value?.toString()?.takeIf { it.isNotBlank() }?.let { rawNodes.add(it) }
                    }
                }
            }
        }
        topicNode.readString("imageUrl")?.let { url ->
            rawNodes.add(mapOf("url" to url, "caption" to (topicNode.readString("imageCaption") ?: "")))
        }
        topicNode.readString("diagramUrl")?.let { url ->
            rawNodes.add(mapOf("url" to url, "caption" to (topicNode.readString("diagramCaption") ?: "")))
        }

        val seen = mutableSetOf<String>()
        val parsed = mutableListOf<StudyImage>()

        rawNodes.forEachIndexed { idx, entry ->
            when (entry) {
                is String -> {
                    val norm = StudyUrlUtils.normalizeImageUrl(entry)
                    if (norm.isNotBlank()) {
                        val key = "$norm|topic||"
                        if (seen.add(key)) {
                            parsed.add(
                                StudyImage(
                                    id = "media_$idx",
                                    type = if (StudyUrlUtils.isYouTubeUrl(norm)) "video" else "image",
                                    url = norm,
                                    placement = "topic",
                                    alt = "Study diagram",
                                    order = idx
                                )
                            )
                        }
                    }
                }
                is Map<*, *> -> {
                    val rawUrl = entry["url"]?.toString()?.trim().orEmpty()
                    val norm = StudyUrlUtils.normalizeImageUrl(rawUrl)
                    if (norm.isNotBlank()) {
                        val cap = entry["caption"]?.toString()?.trim().orEmpty()
                        val key = "$norm|topic||"
                        if (seen.add(key)) {
                            parsed.add(
                                StudyImage(
                                    id = "media_$idx",
                                    type = if (StudyUrlUtils.isYouTubeUrl(norm)) "video" else "image",
                                    url = norm,
                                    caption = cap,
                                    alt = cap.ifBlank { "Study diagram" },
                                    placement = "topic",
                                    order = idx
                                )
                            )
                        }
                    }
                }
                is DataSnapshot -> {
                    val rawUrl = entry.readString("url", "imageUrl", "src")
                        ?: entry.value?.toString()?.takeIf { entry.childrenCount == 0L }
                    val norm = StudyUrlUtils.normalizeImageUrl(rawUrl)
                    if (norm.isNotBlank()) {
                        val placementNode = entry.child("placement")
                        val placementIsObject = placementNode.exists() && placementNode.childrenCount > 0
                        val afterSection = (if (placementIsObject) placementNode.readString("afterSection") else null)
                            ?: entry.readString("afterSection")
                            ?: ""
                        var placement = (if (!placementIsObject) entry.readString("placement", "section") else null)
                            ?: entry.readString("section")
                            ?: "topic"
                        placement = placement.trim().lowercase()
                        if (afterSection.isNotBlank()) placement = "after-section"

                        val placementIndex = entry.readInt("placementIndex")
                        val orderVal = (if (placementIsObject) placementNode.readInt("order") else null)
                            ?: entry.readInt("order")
                            ?: idx
                        val rawType = (entry.readString("mediaType", "type") ?: "image").lowercase()
                        val finalType = if (rawType == "video" || StudyUrlUtils.isYouTubeUrl(norm)) "video" else rawType

                        val key = "$norm|$placement|$afterSection|${placementIndex?.toString() ?: ""}"
                        if (seen.add(key)) {
                            val title = entry.readString("title") ?: ""
                            val caption = entry.readString("caption", "title", "altText", "alt") ?: ""
                            parsed.add(
                                StudyImage(
                                    id = entry.readString("id") ?: "media_$idx",
                                    type = finalType,
                                    url = norm,
                                    fallbackUrl = StudyUrlUtils.normalizeImageUrl(entry.readString("fallbackUrl")),
                                    sourcePage = StudyUrlUtils.normalizeImageUrl(entry.readString("sourcePage")),
                                    category = entry.readString("category") ?: "",
                                    caption = caption,
                                    title = title,
                                    description = entry.readString("description") ?: "",
                                    alt = entry.readString("altText", "alt") ?: caption.ifBlank { title.ifBlank { "Study diagram" } },
                                    placement = placement,
                                    afterSection = afterSection,
                                    placementIndex = placementIndex,
                                    attribution = entry.readString("attribution", "source") ?: "",
                                    order = orderVal
                                )
                            )
                        }
                    }
                }
            }
        }
        return parsed.sortedBy { it.order }
    }

    fun parseLeaderboard(snapshot: DataSnapshot, currentUserId: String): List<LeaderboardEntry> {
        if (!snapshot.exists()) return emptyList()
        val raw = mutableListOf<LeaderboardEntry>()
        for (child in snapshot.children) {
            val uid = child.readString("userId", "uid") ?: child.key ?: continue
            val name = child.readString("displayName", "name", "studentName") ?: "Medical Aspirant"
            val score = child.readDouble("score", "totalScore") ?: 0.0
            val correct = child.readInt("correctCount", "correct") ?: 0
            val incorrect = child.readInt("incorrectCount", "incorrect", "wrong") ?: 0
            val unanswered = child.readInt("unansweredCount", "unanswered", "skipped") ?: 0
            val timeTaken = child.readLong("timeTakenSeconds", "timeTaken") ?: Long.MAX_VALUE
            val submittedAt = child.readLong("submittedAtMillis", "submittedAt", "timestamp") ?: 0L
            raw.add(
                LeaderboardEntry(
                    userId = uid,
                    displayName = name,
                    photoUrl = child.readString("photoUrl", "avatar") ?: "",
                    score = score,
                    correctCount = correct,
                    incorrectCount = incorrect,
                    unansweredCount = unanswered,
                    timeTakenSeconds = if (timeTaken == Long.MAX_VALUE) 0L else timeTaken,
                    submittedAtMillis = submittedAt,
                    isCurrentUser = uid == currentUserId
                )
            )
        }
        // Deterministic ranking & tie-breaking: highest score -> highest correct -> fastest time -> earliest submission -> userId
        val sorted = raw.sortedWith(
            compareByDescending<LeaderboardEntry> { it.score }
                .thenByDescending { it.correctCount }
                .thenBy { if (it.timeTakenSeconds > 0L) it.timeTakenSeconds else Long.MAX_VALUE }
                .thenBy { if (it.submittedAtMillis > 0L) it.submittedAtMillis else Long.MAX_VALUE }
                .thenBy { it.userId }
        )
        return sorted.mapIndexed { index, entry -> entry.copy(rank = index + 1) }
    }

    fun parseExamHistory(snapshot: DataSnapshot): List<MockExamResult> {
        if (!snapshot.exists()) return emptyList()
        val results = mutableListOf<MockExamResult>()
        for (child in snapshot.children) {
            try {
                val breakdown = child.child("subjectBreakdown").children.map { sub ->
                    SubjectPerformance(
                        subject = sub.readString("subject") ?: "General",
                        totalQuestions = sub.readInt("totalQuestions") ?: 0,
                        correctCount = sub.readInt("correctCount") ?: 0,
                        incorrectCount = sub.readInt("incorrectCount") ?: 0,
                        unansweredCount = sub.readInt("unansweredCount") ?: 0,
                        accuracyPercentage = sub.readDouble("accuracyPercentage") ?: 0.0
                    )
                }
                val selectedAnswers = mutableMapOf<String, Int>()
                child.child("selectedAnswers").children.forEach { ansNode ->
                    val qId = ansNode.key ?: return@forEach
                    val ansVal = (ansNode.value as? Number)?.toInt() ?: return@forEach
                    selectedAnswers[qId] = ansVal
                }
                val questionIds = child.child("questionIds").children.mapNotNull { it.value?.toString() }
                val moduleStr = child.readString("moduleId", "module") ?: ExamModule.NMCLE.id
                val totalQ = child.readInt("totalQuestions", "total") ?: 0
                val correct = child.readInt("correctCount", "correct") ?: 0
                val wrong = child.readInt("incorrectCount", "wrong") ?: 0
                val skipped = child.readInt("unansweredCount", "skipped") ?: 0
                val marks = child.readDouble("totalScore", "marks") ?: 0.0
                val maxMarks = child.readDouble("maxScore", "maxMarks") ?: totalQ.toDouble()
                val acc = child.readDouble("accuracyPercentage", "accuracy") ?: 0.0
                val pct = child.readDouble("percentage")
                    ?: if (maxMarks > 0.0) (marks * 100.0 / maxMarks).coerceIn(0.0, 100.0) else acc
                results.add(
                    MockExamResult(
                        attemptId = child.readString("attemptId") ?: child.key ?: "",
                        examId = child.readString("examId", "scheduleId") ?: "",
                        title = child.readString("title") ?: "Mock Examination",
                        moduleId = ExamModule.fromId(moduleStr).id,
                        totalQuestions = totalQ,
                        correctCount = correct,
                        incorrectCount = wrong,
                        unansweredCount = skipped,
                        totalScore = marks,
                        maxScore = maxMarks,
                        percentage = pct,
                        accuracyPercentage = acc,
                        timeTakenSeconds = child.readLong("timeTakenSeconds", "durationSec") ?: 0L,
                        completedAtMillis = child.readLong("completedAtMillis", "submittedAt") ?: 0L,
                        isDailyPyq = child.readBoolean("isDailyPyq") ?: false,
                        dailyDateKey = child.readString("dailyDateKey") ?: "",
                        subjectBreakdown = breakdown,
                        selectedAnswers = selectedAnswers,
                        questionIds = questionIds
                    )
                )
            } catch (e: Exception) {
                Log.w(TAG, "Skipping malformed history entry ${child.key}", e)
            }
        }
        return results.sortedByDescending { it.completedAtMillis }
    }

    fun parsePaymentConfig(snapshot: DataSnapshot): PaymentConfig {
        if (!snapshot.exists()) return PaymentConfig()
        return PaymentConfig(
            esewaId = snapshot.readString("esewaId", "merchantId", "phone") ?: "9800000000",
            accountName = snapshot.readString("accountName", "name") ?: "CEE Medico Nepal",
            qrImageUrl = snapshot.readString("qrImageUrl", "qrUrl") ?: "",
            instructions = snapshot.readString("instructions")
                ?: PaymentConfig().instructions
        )
    }

    fun parsePaymentRequests(snapshot: DataSnapshot, uid: String): List<PaymentRequestRecord> {
        if (!snapshot.exists()) return emptyList()
        return snapshot.children.mapNotNull { child ->
            val recordUid = child.readString("userId", "uid") ?: ""
            if (recordUid.isNotBlank() && recordUid != uid) return@mapNotNull null
            PaymentRequestRecord(
                id = child.readString("id") ?: child.key ?: "",
                userId = recordUid.ifBlank { uid },
                userEmail = child.readString("userEmail", "email") ?: "",
                planId = child.readString("planId") ?: "",
                planName = child.readString("planName") ?: "",
                amountNpr = child.readInt("amountNpr", "amount") ?: 0,
                referenceCode = child.readString("referenceCode", "transactionId") ?: "",
                screenshotUrl = child.readString("screenshotUrl") ?: "",
                status = child.readString("status") ?: "pending",
                submittedAtMillis = child.readLong("submittedAtMillis", "createdAt") ?: 0L,
                adminNotes = child.readString("adminNotes", "remarks") ?: ""
            )
        }.sortedByDescending { it.submittedAtMillis }
    }

    fun parseAppUpdateConfig(snapshot: DataSnapshot): AppUpdateConfig? {
        if (!snapshot.exists()) return null

        val rawValue = snapshot.value
        if (rawValue is String && rawValue.isNotBlank() && rawValue != "null") {
            return AppUpdateConfig(latestVersionName = rawValue.trim())
        }
        if (rawValue is Number) {
            return AppUpdateConfig(latestVersionCode = rawValue.toInt())
        }

        // Check nested common admin layouts: appConfig/version, appConfig/android, appConfig/update
        val versionChild = snapshot.child("version")
        if (versionChild.exists()) {
            val vVal = versionChild.value
            if (vVal is String && vVal.isNotBlank() && vVal != "null") {
                return AppUpdateConfig(
                    latestVersionName = vVal.trim(),
                    latestVersionCode = snapshot.readInt("versionCode", "latestVersionCode", "buildNumber"),
                    downloadUrl = snapshot.readString("downloadUrl", "updateUrl", "apkUrl", "url")
                        ?.takeIf { it.startsWith("https://", true) || it.startsWith("http://", true) }
                        ?: AppUpdateConfig.DEFAULT_DOWNLOAD_URL,
                    title = snapshot.readString("title", "updateTitle") ?: "App Update Required",
                    message = snapshot.readString("message", "updateMessage", "description")
                        ?: "A newer version of CEE Medico Nepal is available. Please update the app to continue.",
                    releaseNotes = snapshot.readString("releaseNotes", "changelog", "notes").orEmpty(),
                    forceUpdate = snapshot.readBoolean("forceUpdate", "required", "mandatory") ?: true
                )
            }
            if (vVal is Number) {
                return AppUpdateConfig(
                    latestVersionName = snapshot.readString("versionName", "latestVersion", "latestVersionName").orEmpty(),
                    latestVersionCode = vVal.toInt(),
                    downloadUrl = snapshot.readString("downloadUrl", "updateUrl", "apkUrl", "url")
                        ?.takeIf { it.startsWith("https://", true) || it.startsWith("http://", true) }
                        ?: AppUpdateConfig.DEFAULT_DOWNLOAD_URL,
                    title = snapshot.readString("title", "updateTitle") ?: "App Update Required",
                    message = snapshot.readString("message", "updateMessage", "description")
                        ?: "A newer version of CEE Medico Nepal is available. Please update the app to continue.",
                    releaseNotes = snapshot.readString("releaseNotes", "changelog", "notes").orEmpty(),
                    forceUpdate = snapshot.readBoolean("forceUpdate", "required", "mandatory") ?: true
                )
            }
            if (versionChild.childrenCount > 0) {
                return parseAppUpdateConfig(versionChild)
            }
        }

        val androidChild = snapshot.child("android")
        if (androidChild.exists() && androidChild.childrenCount > 0) {
            return parseAppUpdateConfig(androidChild)
        }

        val updateChild = snapshot.child("update")
        if (updateChild.exists() && updateChild.childrenCount > 0) {
            return parseAppUpdateConfig(updateChild)
        }

        val latestVersionName = snapshot.readString(
            "versionName",
            "latestVersion",
            "latestVersionName",
            "appVersion",
            "currentVersion",
            "version"
        ).orEmpty()
        val latestVersionCode = snapshot.readInt(
            "versionCode",
            "latestVersionCode",
            "buildNumber",
            "minVersionCode"
        )
        if (latestVersionName.isBlank() && latestVersionCode == null) return null

        val downloadUrl = snapshot.readString("downloadUrl", "updateUrl", "apkUrl", "url", "link")
            ?.takeIf { it.startsWith("https://", true) || it.startsWith("http://", true) }
            ?: AppUpdateConfig.DEFAULT_DOWNLOAD_URL

        return AppUpdateConfig(
            latestVersionName = latestVersionName,
            latestVersionCode = latestVersionCode,
            downloadUrl = downloadUrl,
            title = snapshot.readString("title", "updateTitle") ?: "App Update Required",
            message = snapshot.readString("message", "updateMessage", "description")
                ?: "A newer version of CEE Medico Nepal is available. Please update the app to continue.",
            releaseNotes = snapshot.readString("releaseNotes", "changelog", "notes").orEmpty(),
            forceUpdate = snapshot.readBoolean("forceUpdate", "required", "mandatory") ?: true
        )
    }

    private val METADATA_KEYS = setOf(
        "title", "name", "label", "setName", "setTitle", "description", "duration", "durationMinutes", "singleAttempt",
        "oneAttemptOnly", "correctMarks", "negativeMarks", "availableFrom", "availableUntil",
        "startTime", "endTime", "subject", "subjectName", "chapter", "chapterName", "chapterTitle",
        "topic", "topicName", "isPyq", "pyq", "year", "examYear", "source", "updatedAt"
    )
}

private fun DataSnapshot.readString(vararg keys: String): String? {
    for (k in keys) {
        val c = child(k)
        if (c.exists() && c.value != null && c.value !is Map<*, *> && c.value !is List<*>) {
            val s = c.value.toString().trim()
            if (s.isNotEmpty() && s != "null") return s
        }
    }
    return null
}

private fun DataSnapshot.readInt(vararg keys: String): Int? {
    for (k in keys) {
        val v = child(k).value
        when (v) {
            is Number -> return v.toInt()
            is String -> v.trim().toIntOrNull()?.let { return it }
        }
    }
    return null
}

private fun DataSnapshot.readLong(vararg keys: String): Long? {
    for (k in keys) {
        val v = child(k).value
        when (v) {
            is Number -> return v.toLong()
            is String -> v.trim().toLongOrNull()?.let { return it }
        }
    }
    return null
}

private fun DataSnapshot.readDouble(vararg keys: String): Double? {
    for (k in keys) {
        val v = child(k).value
        when (v) {
            is Number -> return v.toDouble()
            is String -> v.trim().toDoubleOrNull()?.let { return it }
        }
    }
    return null
}

private fun DataSnapshot.readBoolean(vararg keys: String): Boolean? {
    for (k in keys) {
        val v = child(k).value
        when (v) {
            is Boolean -> return v
            is String -> when (v.trim().lowercase()) {
                "true", "1", "yes" -> return true
                "false", "0", "no" -> return false
            }
            is Number -> return v.toInt() != 0
        }
    }
    return null
}

private fun DataSnapshot.readStringList(vararg keys: String): List<String> {
    for (k in keys) {
        val c = child(k)
        if (c.exists()) {
            if (c.childrenCount > 0) {
                return c.children.mapNotNull { it.value?.toString()?.trim() }.filter { it.isNotBlank() }
            }
            val single = c.value?.toString()?.trim()
            if (!single.isNullOrBlank() && single != "null") return listOf(single)
        }
    }
    return emptyList()
}
