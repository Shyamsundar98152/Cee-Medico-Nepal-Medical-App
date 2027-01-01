const { onValueCreated, onValueUpdated } = require("firebase-functions/v2/database");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const admin = require("firebase-admin");

admin.initializeApp();

const DATABASE_URL = "https://nmcle-94a3d-default-rtdb.asia-southeast1.firebasedatabase.app";
const NEPAL_TZ = "Asia/Kathmandu";

function todayNstKey() {
  const formatter = new Intl.DateTimeFormat("en-CA", {
    timeZone: NEPAL_TZ,
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  });
  return formatter.format(new Date());
}

/**
 * 07:30 AM NST Daily PYQ reminder
 */
exports.dailyPyqMorningReminder = onSchedule(
  {
    schedule: "every day 07:30",
    timeZone: NEPAL_TZ,
    region: "asia-southeast1",
  },
  async () => {
    const today = todayNstKey();
    const db = admin.database(DATABASE_URL);
    const snap = await db.ref("dailyQuizzes").get();
    if (!snap.exists()) return;

    const modulesWithQuiz = [];
    snap.forEach((modSnap) => {
      if (modSnap.child(today).exists()) {
        modulesWithQuiz.push(modSnap.key.toUpperCase());
      }
    });
    if (modulesWithQuiz.length === 0) return;

    await admin.messaging().send({
      topic: "daily_pyq",
      notification: {
        title: "Daily PYQ Challenge Live!",
        body: `Today's (${today} NST) challenge is ready for ${modulesWithQuiz.join(", ")}.`,
      },
      data: {
        route: "daily_pyq",
        dateKey: today,
      },
    });
  }
);

/**
 * Check upcoming scheduled exams every 30 minutes (Asia/Kathmandu)
 */
exports.examScheduleReminder = onSchedule(
  {
    schedule: "every 30 minutes",
    timeZone: NEPAL_TZ,
    region: "asia-southeast1",
  },
  async () => {
    const now = Date.now();
    const windowEnd = now + 35 * 60 * 1000;
    const db = admin.database(DATABASE_URL);

    for (const root of ["examSchedules", "schedules"]) {
      const snap = await db.ref(root).get();
      if (!snap.exists()) continue;

      const tasks = [];
      snap.forEach((child) => {
        const val = child.val();
        if (!val || typeof val !== "object") return;
        const startAt = Number(val.startTimeMillis || val.startTime || val.startAt || 0);
        if (startAt > now && startAt <= windowEnd && !val.notifiedBeforeStart) {
          tasks.push(
            admin
              .messaging()
              .send({
                topic: "exam_schedules",
                notification: {
                  title: `Exam Starting Soon: ${val.title || "Mock Exam"}`,
                  body: "Your scheduled exam starts within 30 minutes in Nepal Standard Time.",
                },
                data: {
                  route: "schedule",
                  scheduleId: child.key || "",
                },
              })
              .then(() => child.ref.update({ notifiedBeforeStart: true }))
          );
        }
      });
      await Promise.all(tasks);
    }
  }
);

/**
 * Notify students when admin publishes a new Study Card topic in global study_notes
 */
exports.onStudyNoteCreated = onValueCreated(
  {
    ref: "/study_notes/{subject}/{chapter}/{topic}",
    region: "asia-southeast1",
  },
  async (event) => {
    const val = event.data.val() || {};
    const title = val.title || event.params.topic;
    await admin.messaging().send({
      topic: "study_notes",
      notification: {
        title: "New Study Card Published",
        body: `${event.params.subject}: ${title}`,
      },
      data: {
        route: "dashboard",
        subject: event.params.subject,
        chapter: event.params.chapter,
      },
    });
  }
);

/**
 * Notify student personally when admin approves or updates their payment request
 */
exports.onPaymentRequestUpdated = onValueUpdated(
  {
    ref: "/paymentRequests/{requestId}",
    region: "asia-southeast1",
  },
  async (event) => {
    const before = event.data.before.val() || {};
    const after = event.data.after.val() || {};
    if (before.status === after.status || !after.userId) return;

    const db = admin.database(DATABASE_URL);
    const tokenSnap = await db.ref(`users/${after.userId}/fcmToken`).get();
    const token = tokenSnap.val();
    if (!token || typeof token !== "string") return;

    const isApproved = String(after.status).toLowerCase() === "approved";
    await admin.messaging().send({
      token,
      notification: {
        title: isApproved ? "Subscription Activated!" : "Payment Request Update",
        body: isApproved
          ? `Your ${after.planName || "Premium"} access is now active.`
          : `Status updated to: ${after.status}. Check the app for details.`,
      },
      data: {
        route: "subscription",
        requestId: event.params.requestId,
      },
    });
  }
);
