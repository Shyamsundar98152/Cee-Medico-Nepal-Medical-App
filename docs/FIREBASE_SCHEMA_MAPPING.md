# CEE Medico Nepal — Firebase Schema & Integration Mapping

**Firebase Project ID:** `nmcle-94a3d`  
**Realtime Database URL:** `https://nmcle-94a3d-default-rtdb.asia-southeast1.firebasedatabase.app`  
**Cloud Storage Bucket:** `nmcle-94a3d.firebasestorage.app`  
**Android Application ID:** `com.ceemediconepal.app`

---

## 1. Examination Module Paths (Isolated)

All three exam modules are completely isolated in both Firebase Realtime Database paths and local Room cache (`moduleId`):

| Module | `ExamModule.id` | Firebase RTDB MCQ Path | Daily Quiz Module Key |
|---|---|---|---|
| **NMCLE** | `nmcle` | `mcq_sets` | `nmcle` |
| **PGCEE** | `pgcee` | `neetpg_mcq_sets` | `pgcee` |
| **Nursing License** | `nursing` | `nursing_license_mcq_sets` | `nursing` |

### Resilient MCQ Schema Parsing (`RtdbMapper.parseMcqCollection`)
The RTDB parser handles multiple existing layouts without duplicating or mutating your database:
- Direct subject -> chapter -> topic -> question objects
- Set objects with `{ subject, chapter, topic, questions: [...] }`
- Option formats: array (`options: [...]`), letter map (`options: { A, B, C, D }`), or flat fields (`optionA..optionD`, `a..d`)
- Answer formats: `correctIndex`, `correctAnswerIndex`, `correct`, `answer`, `ans` (`0..3`, `1..4`, `"A".."D"`, or matching option text)
- PYQ tags: `isPyq`, `pyq`, `year`, `examYear`, `source`
- Diagram URL: `imageUrl`, `image`, `img`, `diagramUrl`

---

## 2. Daily PYQ Challenge (Nepal Standard Time — `Asia/Kathmandu`)

All date keys (`YYYY-MM-DD`) and countdown timers strictly use `Asia/Kathmandu` (UTC+05:45):

- **Daily Config:** `dailyConfig` (optional module sub-key: `durationMinutes`, `singleAttempt`, `correctMarks`, `negativeMarks`)
- **Daily Quizzes:** `dailyQuizzes/{module}/{yyyy-MM-dd}`
- **Daily Index Fallback:** `dailyIndex/{module}/{yyyy-MM-dd}`
- **Single-Attempt & Result History:** `dailyHistory/{module}/{yyyy-MM-dd}/{uid}`
  - Fields written on submission: `attemptId`, `examId`, `title`, `moduleId`, `totalQuestions`, `correctCount`, `incorrectCount`, `unansweredCount`, `totalScore`, `maxScore`, `percentage`, `accuracyPercentage`, `timeTakenSeconds`, `completedAtMillis`, `isDailyPyq`, `dailyDateKey`

---

## 3. Exam Schedules

- **Path:** `examSchedules` (supports flat schedule entries with `module`/`examModule` field or module-grouped child nodes)
- **Fields read:** `title`/`name`, `module`/`examModule`, `date`, `startTimeMillis`/`startTime`, `endTimeMillis`/`endTime`, `durationMinutes`/`duration`, `questionCount`/`totalQuestions`, `instructions`/`description`, `isWeeklyMock`, `correctMarks`, `negativeMarks`

---

## 4. Student Profile, Auth & Access Control

- **Path:** `users/{uid}`
- **Authentication:** Google Sign-In via Android Jetpack `CredentialManager` + Firebase Auth (`OAuth Web Client ID` from `google-services.json`). Anonymous sign-in is disabled.
- **Fields synchronized:**
  - `uid`, `name`, `email`, `photoUrl`, `selectedModule`, `role`, `lastActiveAt`
  - **1-Day Free Demo:** On first login when `createdAt` / `demoStartedAt` are absent, the app writes `createdAt`, `demoStartedAt`, and `demoExpiresAt = now + 24h` (Server-readable timestamps). Never self-approves premium.
  - **Server/Admin Controlled Access Flags (read-only on client):**
    - `blocked` / `isBlocked` + `blockedReason` -> forces `BlockedAccessScreen`
    - `approved` / `isApproved` / `isPremium` + `subscriptionStatus` (`approved`, `active`, `premium`, `pending`, `expired`, `blocked`)
    - `subscriptionExpiresAt` / `expiryDate` / `expiresAt`
    - `subscriptionPlan` / `plan` / `pendingPaymentId` / `pendingPlanName`

### Student Progress Paths (Module-Isolated)
- Bookmarks & Personal Notes: `users/{uid}/bookmarks/{moduleId}/{targetKey}`
- Wrong Answer Notebook: `users/{uid}/wrongQuestions/{moduleId}/{questionId}`
- Exam History: `users/{uid}/examHistory/{moduleId}/{attemptId}`
- Active Exam State Backup: `users/{uid}/activeExams/{moduleId}`
- Daily Activity Metrics: `users/{uid}/activity/{moduleId}/{yyyy-MM-dd}`
- FCM Notification Token: `users/{uid}/fcmToken`

---

## 5. Subscription & eSewa Payment Verification

- **Payment Config Path (read):** `paymentConfig` (`esewaId`, `accountName`, `qrImageUrl`, `instructions`)
- **Payment Requests Path (write + observe user's own requests):** `paymentRequests/{requestId}`
- **Screenshot Upload (Firebase Storage):** `payment_screenshots/{uid}/{requestId}.jpg`
- Also marks `users/{uid}/pendingPaymentId`, `users/{uid}/pendingPlanName`, `users/{uid}/subscriptionStatus = "pending"` so the user immediately enters `Pending Approval` state until verified by the admin panel.

---

## 6. Leaderboards

- **Daily:** `leaderboards/{module}/daily/{yyyy-MM-dd}/{uid}`
- **Weekly:** `leaderboards/{module}/weekly/{uid}`
- **Mock Exams:** `leaderboards/{module}/mock/{uid}`
- Deterministic client ranking sort: highest `score` -> highest `correctCount` -> lowest `timeTakenSeconds` -> earliest `submittedAtMillis` -> `userId`.

---

## 7. Study Cards & Medical Notes

- **Default Path:** `study_cards` (with optional module sub-node `study_cards/{module}` or top-level filtered by `module` field; supports custom override in **Settings -> Custom Study Cards Firebase Path**).
- **Available vs Pending Backend Nodes:** If `study_cards` is empty or restricted by RTDB rules, the app displays a clean empty/guidance state without fake notes.
