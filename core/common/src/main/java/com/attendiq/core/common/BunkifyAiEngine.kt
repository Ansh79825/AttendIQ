package com.attendiq.core.common

import com.attendiq.core.model.AiCardType
import com.attendiq.core.model.AiChatMessage
import com.attendiq.core.model.AttendanceSummary
import com.attendiq.core.model.LectureInstanceModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID

data class BunkifyAiContext(
    val studentName: String,
    val nowDate: LocalDate,
    val overallSummary: AttendanceSummary,
    val subjectSummaries: Map<String, AttendanceSummary>,
    val subjectNames: Map<String, String>,
    val allInstances: List<LectureInstanceModel>,
    val holidayMap: Map<String, String>,
    val pendingAssignments: List<Pair<String, String>>, // (subjectCode, title + due)
    val upcomingExams: List<Pair<String, String>>,      // (subjectCode, title + date)
    val importantNoteTopics: List<String>,
    val noteSummaries: List<String>,
    val remainingTeachingDays: Int
)

/**
 * Deterministic, hallucination-free local academic assistant ("Bunkify AI").
 * Performs ALL attendance math, timetable lookups, bunk checks, and revision scheduling
 * directly on the student's real local data with zero external API calls or hardcoded keys.
 */
object BunkifyAiEngine {

    val SUGGESTED_PROMPTS = listOf(
        "Can I bunk tomorrow?",
        "What classes do I have tomorrow?",
        "Which subject has my lowest attendance?",
        "How many lectures do I need to attend?",
        "When is my next free period?",
        "Can I skip college on Monday?",
        "What assignments are pending?",
        "Create a revision plan for my exams",
        "Summarize my lecture notes",
        "Show my important topics",
        "How many teaching days are remaining?"
    )

    fun answer(query: String, ctx: BunkifyAiContext): AiChatMessage {
        val q = query.trim().lowercase()
        val holidayDates = ctx.holidayMap.keys
        val meta = ctx.subjectNames.mapValues { it.value to 0xFF3949ABL }

        return when {
            q.contains("bunk") || q.contains("skip") || q.contains("take off") || q.contains("leave") -> {
                val targetDate = when {
                    q.contains("monday") -> SmartBunkPlannerEngine.nextWeekday(ctx.nowDate, DayOfWeek.MONDAY)
                    q.contains("tuesday") -> SmartBunkPlannerEngine.nextWeekday(ctx.nowDate, DayOfWeek.TUESDAY)
                    q.contains("wednesday") -> SmartBunkPlannerEngine.nextWeekday(ctx.nowDate, DayOfWeek.WEDNESDAY)
                    q.contains("thursday") -> SmartBunkPlannerEngine.nextWeekday(ctx.nowDate, DayOfWeek.THURSDAY)
                    q.contains("friday") -> SmartBunkPlannerEngine.nextWeekday(ctx.nowDate, DayOfWeek.FRIDAY)
                    q.contains("today") -> ctx.nowDate
                    else -> ctx.nowDate.plusDays(1)
                }
                val isWeek = q.contains("week")
                val plan = if (isWeek) {
                    SmartBunkPlannerEngine.planDateRange(
                        label = "Next 7 Days",
                        startDate = ctx.nowDate.plusDays(1),
                        endDate = ctx.nowDate.plusDays(7),
                        instances = ctx.allInstances,
                        summariesBySubject = ctx.subjectSummaries,
                        overallSummary = ctx.overallSummary,
                        subjectMeta = meta,
                        holidayDates = holidayDates
                    )
                } else {
                    SmartBunkPlannerEngine.planDay(
                        label = CampusClock.formatDisplayDate(targetDate.format(CampusClock.DATE_FMT)),
                        date = targetDate,
                        instances = ctx.allInstances,
                        summariesBySubject = ctx.subjectSummaries,
                        overallSummary = ctx.overallSummary,
                        subjectMeta = meta,
                        holidayDates = holidayDates
                    )
                }
                AiChatMessage(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    text = "${plan.recommendation}\n\nNote: Predictions are calculated locally from your recorded classes and may differ from official ERP records.",
                    cardType = AiCardType.BUNK_VERDICT,
                    cardTitle = "${plan.label} • ${plan.totalClassesToSkip} classes",
                    cardBadge = plan.overallVerdict.label,
                    cardBullets = if (plan.subjectProjections.isEmpty()) listOf("No active scheduled lectures in this period.")
                    else plan.subjectProjections.map {
                        "${it.subjectCode}: ${AttendanceCalculationEngine.formatPct(it.currentPercentage)} → ${AttendanceCalculationEngine.formatPct(it.projectedAfterMissPercentage)} (${it.verdict.label})"
                    }
                )
            }

            q.contains("class") && (q.contains("tomorrow") || q.contains("today")) -> {
                val d = if (q.contains("today")) ctx.nowDate else ctx.nowDate.plusDays(1)
                val iso = d.format(CampusClock.DATE_FMT)
                val hol = ctx.holidayMap[iso]
                val list = ctx.allInstances.filter { it.date == iso && (it.isExtraClass || iso !in holidayDates) }.sortedBy { it.startTime }
                val label = if (q.contains("today")) "Today's Classes" else "Tomorrow's Classes"
                AiChatMessage(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    text = when {
                        hol != null && list.isEmpty() -> "No classes! It's $hol 🎉"
                        list.isEmpty() -> "You have no scheduled classes for ${CampusClock.formatDisplayDate(iso)}."
                        else -> "You have ${list.size} scheduled ${if (list.size == 1) "class" else "classes"} on ${CampusClock.formatDisplayDate(iso)}."
                    },
                    cardType = AiCardType.TIMETABLE_LIST,
                    cardTitle = label,
                    cardBadge = "${list.size} slots",
                    cardBullets = list.map { "${it.startTime}–${it.endTime}  •  ${it.subjectCode} (${it.lectureType.shortCode})  •  ${it.room}" }
                )
            }

            q.contains("lowest") || q.contains("worst") || q.contains("danger") || q.contains("risk") -> {
                val sorted = ctx.subjectSummaries.values.filter { it.totalConducted > 0 }.sortedBy { it.percentage }
                if (sorted.isEmpty()) {
                    AiChatMessage(
                        id = UUID.randomUUID().toString(),
                        isUser = false,
                        text = "No classes have been marked yet. Once you confirm a few completed lectures, I'll highlight subjects that need attention."
                    )
                } else {
                    val low = sorted.first()
                    val code = low.subjectCode ?: "Unknown"
                    val pred = AttendanceCalculationEngine.predict(low.totalAttended, low.totalConducted, low.targetPercentage)
                    AiChatMessage(
                        id = UUID.randomUUID().toString(),
                        isUser = false,
                        text = "$code is currently your lowest subject at ${AttendanceCalculationEngine.formatPct(low.percentage)}. ${pred.insightMessage}",
                        cardType = AiCardType.SUBJECT_RISK_LIST,
                        cardTitle = "Attendance Ranking (Lowest First)",
                        cardBadge = code,
                        cardBullets = sorted.take(5).map {
                            "${it.subjectCode}: ${AttendanceCalculationEngine.formatPct(it.percentage)} (${it.totalAttended}/${it.totalConducted}, goal ${it.targetPercentage.toInt()}%)"
                        }
                    )
                }
            }

            q.contains("need") || q.contains("recover") || q.contains("75") || q.contains("how many") -> {
                val overallPred = AttendanceCalculationEngine.predict(
                    ctx.overallSummary.totalAttended,
                    ctx.overallSummary.totalConducted,
                    ctx.overallSummary.targetPercentage
                )
                val bullets = ctx.subjectSummaries.values
                    .filter { it.totalConducted > 0 }
                    .mapNotNull { s ->
                        val p = AttendanceCalculationEngine.predict(s.totalAttended, s.totalConducted, s.targetPercentage)
                        if (p.classesNeededToReachTarget > 0) "${s.subjectCode}: Attend next ${p.classesNeededToReachTarget} consecutive class(es)"
                        else "${s.subjectCode}: Safe — can miss ${p.classesCanSafelyMiss}"
                    }
                AiChatMessage(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    text = overallPred.insightMessage,
                    cardType = AiCardType.ATTENDANCE_SUMMARY,
                    cardTitle = "Recovery & Safe Bunk Guide",
                    cardBadge = AttendanceCalculationEngine.formatPct(ctx.overallSummary.percentage),
                    cardBullets = bullets.ifEmpty { listOf("Mark attendance for a few completed classes to unlock recovery math.") }
                )
            }

            q.contains("free") || q.contains("gap") || q.contains("break") -> {
                val iso = ctx.nowDate.format(CampusClock.DATE_FMT)
                val analysis = FreePeriodFinder.analyzeDay(iso, ctx.allInstances, CampusClock.nowTime())
                val bullets = analysis.allGaps.map {
                    "${it.startTime}–${it.endTime} (${FreePeriodFinder.formatDuration(it.durationMinutes)}) before ${it.nextSubject ?: "end"}"
                }
                val text = when {
                    analysis.currentFreePeriod != null -> "You're in a free period right now until ${analysis.currentFreePeriod!!.endTime} (${FreePeriodFinder.formatDuration(analysis.currentFreePeriod!!.durationMinutes)} total)!"
                    analysis.nextFreePeriod != null -> "Your next free period is ${analysis.nextFreePeriod!!.startTime}–${analysis.nextFreePeriod!!.endTime} (${FreePeriodFinder.formatDuration(analysis.nextFreePeriod!!.durationMinutes)})."
                    analysis.firstClassStart == null -> "Today is completely free — no regular lectures scheduled!"
                    else -> "Your classes today run back-to-back with no long breaks between ${analysis.firstClassStart} and ${analysis.lastClassEnd}."
                }
                AiChatMessage(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    text = text,
                    cardType = AiCardType.FREE_PERIODS,
                    cardTitle = "Today's Free-Period Radar",
                    cardBadge = FreePeriodFinder.formatDuration(analysis.totalFreeMinutes),
                    cardBullets = bullets
                )
            }

            q.contains("assignment") || q.contains("homework") || q.contains("pending") -> {
                AiChatMessage(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    text = if (ctx.pendingAssignments.isEmpty()) "Nice! You have no pending assignments right now."
                    else "You have ${ctx.pendingAssignments.size} pending assignment(s).",
                    cardType = AiCardType.TIMETABLE_LIST,
                    cardTitle = "Pending Assignments",
                    cardBadge = "${ctx.pendingAssignments.size}",
                    cardBullets = ctx.pendingAssignments.map { "${it.first}: ${it.second}" }
                )
            }

            q.contains("exam") || q.contains("revision") || q.contains("plan") -> {
                val bullets = buildList {
                    ctx.upcomingExams.take(4).forEach { add("Exam • ${it.first}: ${it.second}") }
                    ctx.importantNoteTopics.take(5).forEach { add("Revise topic: $it") }
                    if (isEmpty()) {
                        add("Add your upcoming exam dates in Academic Tools → Exams for a targeted countdown.")
                        ctx.subjectNames.entries.take(4).forEach { add("Day slot: Revise ${it.key} (${it.value.take(28)}) — 60 min + 15 min PYQs") }
                    }
                }
                AiChatMessage(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    text = "Here's a structured local study plan built from your actual subjects, exams, and bookmarked note topics:",
                    cardType = AiCardType.REVISION_PLAN,
                    cardTitle = "Smart Revision Plan",
                    cardBadge = "${ctx.upcomingExams.size} exams",
                    cardBullets = bullets
                )
            }

            q.contains("topic") || q.contains("important") -> {
                AiChatMessage(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    text = if (ctx.importantNoteTopics.isEmpty()) "You haven't saved any 'Important Topics' inside your lecture notes yet. Add them in Notes → Personal Notes to review them here!"
                    else "Found ${ctx.importantNoteTopics.size} important topic(s) across your notes:",
                    cardType = AiCardType.REVISION_PLAN,
                    cardTitle = "Bookmarked Important Topics",
                    cardBadge = "${ctx.importantNoteTopics.size}",
                    cardBullets = ctx.importantNoteTopics.take(10)
                )
            }

            q.contains("summarize") || q.contains("summary") || q.contains("note") -> {
                AiChatMessage(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    text = if (ctx.noteSummaries.isEmpty()) "No local lecture notes found yet. Add notes in Bunkify Notes, and I'll digest your key takeaways instantly (offline, zero API keys needed!)."
                    else "Here's a quick digest of your latest lecture notes (local extractive summary — connect an optional backend LLM later for deep AI rewrites):",
                    cardType = AiCardType.REVISION_PLAN,
                    cardTitle = "Lecture Notes Digest",
                    cardBadge = "${ctx.noteSummaries.size} notes",
                    cardBullets = ctx.noteSummaries.take(8)
                )
            }

            q.contains("day") && (q.contains("left") || q.contains("remain") || q.contains("teaching")) -> {
                AiChatMessage(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    text = "There are ${ctx.remainingTeachingDays} teaching days remaining in your current academic session (weekends & holidays excluded).",
                    cardType = AiCardType.ATTENDANCE_SUMMARY,
                    cardTitle = "Session Countdown",
                    cardBadge = "${ctx.remainingTeachingDays} days",
                    cardBullets = listOf("Current overall attendance: ${AttendanceCalculationEngine.formatPct(ctx.overallSummary.percentage)}")
                )
            }

            else -> {
                AiChatMessage(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    text = "Hey ${ctx.studentName.substringBefore(" ")}! I run 100% locally on your real Bunkify data (never fabricating numbers or leaking keys). Try asking:\n• \"Can I bunk tomorrow?\"\n• \"Which subject has my lowest attendance?\"\n• \"When is my next free period?\"\n• \"Create a revision plan for my exams\""
                )
            }
        }
    }
}
