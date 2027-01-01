# CEE Medico Nepal — Firebase Schema & Integration Mapping

**Firebase Project ID:** `nmcle-94a3d`  
**Realtime Database URL:** `https://nmcle-94a3d-default-rtdb.asia-southeast1.firebasedatabase.app`  
**Cloud Storage Bucket:** `nmcle-94a3d.firebasestorage.app`  
**Android Application ID:** `com.ceemediconepal.app`  
**Website Source of Truth:** `https://ceemediconepal.xyz/` (`index (5).html`)

---

## 1. Examination Module Paths (Isolated)

MCQ banks and progress metrics stay isolated per course:

| Module | `ExamModule.id` | Firebase RTDB MCQ Path | Daily Quiz Module Key |
|---|---|---|---|
| **NMCLE** | `nmcle` | `mcq_sets` | `nmcle` |
| **PGCEE** | `pgcee` | `neetpg_mcq_sets` | `pgcee` |
| **Nursing License** | `nursing` | `nursing_license_mcq_sets` | `nursing` |

### Resilient MCQ Schema Parsing (`RtdbMapper.parseMcqCollection`)
- Direct `subject -> chapter -> topic -> question` trees and `{ subject, chapter, topic, questions: [...] }` sets
- Option formats: array (`options: [...]`), letter map (`A..D`), or flat fields (`optionA..optionD`, `a..d`)
- Answer formats: `correctIndex`, `correctAnswerIndex`, `correct`, `answer`, `ans` (`0..3`, `1..4`, `"A".."D"`, option text)
- PYQ tags & media: `isPyq`, `pyq`, `year`, `examYear`, `source`, `imageUrl`/`diagramUrl`

---

## 2. Global Study Cards Library (`study_notes`) — Shared Across All Courses

Study Cards are **GLOBAL** and never separated by course:
- **Shared Library Path:** `study_notes/{subject}/{chapter}/{topic}` (no `users/$uid/study_notes`, `nmcle_study_notes`, `pgcee_study_notes`, or `nursing_study_notes` paths are ever created).
- **Android Local Cache:** Stored in Room (`cached_study_cards`) under `moduleId = "global"` with 6-hour TTL; switching courses preserves the shared library.
- **Fields Supported:** `title`, `summary`, `difficulty`, `metadata.topicType`, `metadata.source`, `metadata.tags`, `learningObjectives`, `quickRevision`, `noteSections` (`heading`, `content`, `points`), string `notes`, `clinicalPearls`, `mnemonics`, `flashcards` (`front`, `back`, `hint`), `selfTest` (`question`, `answer`, `explanation`), `references`, and normalized `media` / `images` / `diagrams` (`placement`, `afterSection`, `placementIndex`, `order`, `fallbackUrl`, `sourcePage`, `caption`, `attribution`).
- **Google Drive & Inline Links:** Automatically normalizes Drive links to `https://drive.google.com/thumbnail?id={id}&sz=w1600` with `fallbackUrl` recovery, renders YouTube video links, and extracts markdown `![alt](url)` & bare image URLs.
- **Personal Progress Path:** `student_study_progress/{uid}/{subject__chapter__topic}` (`reviewed`, `note`, `lastOpenedAt`, `updatedAt`).

---

## 3. Question Flags (`question_flags`)

- **Path:** `question_flags/{urlEncodedQuestionId}/{uid}`
- **Fields Written:** `questionId`, `question`, `subject`, `module`, `userId`, `userEmail`, `status: "open"`, `flaggedAt: ServerValue.TIMESTAMP`.
- Unflagging calls `.removeValue()` on that entry.

---

## 4. Daily PYQ & Exam Schedules (`Asia/Kathmandu`)

- **Daily Config:** `dailyConfig`
- **Daily Quizzes / Index:** `dailyQuizzes/{module}/{yyyy-MM-dd}`, `dailyIndex/{module}/{yyyy-MM-dd}`
- **Single-Attempt Tracking:** `dailyHistory/{module}/{yyyy-MM-dd}/{uid}`
- **Schedules:** Reads both `examSchedules` and website `schedules` (`startTimeMillis`/`startAt`, `endTimeMillis`/`endAt`, `durationMinutes`/`duration`, `questionCount`/`count`, `subject`, `allowReattempt`, `correctMarks`/`pos`, `negativeMarks`/`neg`).

---

## 5. Student Profile, Access Control & Revision Notebook

- **Profile:** `users/{uid}/profile` (`name`, `publicName`, `email`, `photoUrl`/`photoURL`, `selectedCourse`, `role`, `lastActiveAt`)
- **Access (Admin/Server Controlled):** `users/{uid}/access` (`approved`, `blocked`, `status`, `plan`, `subscriptionExpiresAt`, `demoStartedAt`, `demoExpiresAt`)
- **Revision Notebook:**
  - Wrong: `users/{uid}/revisionQuestions/wrong/{questionId}`
  - Skipped/Unattempted: `users/{uid}/revisionQuestions/unattempted/{questionId}`
  - Also pulls legacy `users/{uid}/revisionQuestions/{module}` if present.
- **Exam Results & Reviews:** `users/{uid}/examResults/{moduleId}/{attemptId}` (includes both Android fields and website keys `marks`, `maxMarks`, `correct`, `wrong`, `skipped`, `total`, `accuracy`, `durationSec`, `submittedAt`) and `users/{uid}/reviews/{moduleId}/{attemptId}`.

---

## 6. Daily & National Leaderboard (`leaderboard`)

- **Path:** `leaderboard/{entryId}` queried via `.orderByChild("submittedAt").limitToLast(500)` with 5-minute memory cache + force refresh.
- **Privacy Guarantee:** Writes `name = profile.effectivePublicName()` (truncated to 24 chars, never exposing email addresses). Editing Public Name in Profile updates `users/{uid}/profile/publicName` and existing `leaderboard` rows owned by `uid`.
- **Aggregations:** Daily Ranking Today (NST) + National Leaderboard filtered by Course (`All`, `NMCLE`, `PGCEE`, `Nursing`) and Period (`Today`, `This Week`, `This Month`, `Overall`), displaying rank, percentile, attempts, and gap to #1.

---

## 7. Security Rules & Cloud Functions

- Production RTDB rules: `/docs/firebase-database-rules.json` (removes root `.read: true`/`.write: true`, validates `leaderboard` & `question_flags`, protects `users/$uid/access`).
- Cloud Functions v2 (scheduled NST reminders + RTDB triggers): `/docs/cloud-functions/index.js`.
