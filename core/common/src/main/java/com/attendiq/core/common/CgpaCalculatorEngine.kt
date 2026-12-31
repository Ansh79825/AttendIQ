package com.attendiq.core.common

import com.attendiq.core.model.GradePointRule
import com.attendiq.core.model.SemesterGpaRecord
import com.attendiq.core.model.SubjectGradeInput
import com.attendiq.core.model.TargetCgpaProjection

/**
 * Configurable 10-point SGPA / CGPA calculator.
 * NOTE: Grade mappings are user-configurable defaults. Verify against your official
 * DTU Ordinance / marksheet before treating as official university calculations.
 */
object CgpaCalculatorEngine {

    val DEFAULT_TEN_POINT_SCALE: List<GradePointRule> = listOf(
        GradePointRule("O", 10.0, "Outstanding"),
        GradePointRule("A+", 9.0, "Excellent"),
        GradePointRule("A", 8.0, "Very Good"),
        GradePointRule("B+", 7.0, "Good"),
        GradePointRule("B", 6.0, "Above Average"),
        GradePointRule("C", 5.0, "Average"),
        GradePointRule("P", 4.0, "Pass"),
        GradePointRule("F", 0.0, "Fail")
    )

    fun pointsForGrade(grade: String, scale: List<GradePointRule> = DEFAULT_TEN_POINT_SCALE): Double =
        scale.firstOrNull { it.grade.equals(grade, ignoreCase = true) }?.points ?: 0.0

    fun calculateSgpa(
        subjects: List<SubjectGradeInput>,
        scale: List<GradePointRule> = DEFAULT_TEN_POINT_SCALE
    ): Double {
        val valid = subjects.filter { it.credits > 0.0 }
        val totalCredits = valid.sumOf { it.credits }
        if (totalCredits == 0.0) return 0.0
        val weighted = valid.sumOf { it.credits * pointsForGrade(it.grade, scale) }
        return weighted / totalCredits
    }

    fun calculateCgpa(semesters: List<SemesterGpaRecord>): Double {
        val valid = semesters.filter { it.totalCredits > 0.0 }
        val totalCredits = valid.sumOf { it.totalCredits }
        if (totalCredits == 0.0) return 0.0
        return valid.sumOf { it.totalCredits * it.sgpa } / totalCredits
    }

    fun calculateTargetCgpa(
        previousSemesters: List<SemesterGpaRecord>,
        targetCgpa: Double,
        nextSemesterCredits: Double
    ): TargetCgpaProjection {
        val completedCredits = previousSemesters.filter { it.totalCredits > 0 }.sumOf { it.totalCredits }
        val currentCgpa = calculateCgpa(previousSemesters)
        val safeNext = nextSemesterCredits.coerceAtLeast(1.0)
        val required = ((targetCgpa * (completedCredits + safeNext)) - (currentCgpa * completedCredits)) / safeNext
        val clampedNeeded = required.coerceAtLeast(0.0)
        val achievable = clampedNeeded <= 10.0

        val msg = when {
            required <= 0.0 -> "You're already comfortably above your target CGPA of ${String.format("%.2f", targetCgpa)}!"
            achievable -> "Score ${String.format("%.2f", clampedNeeded)} SGPA across $safeNext credits next semester to reach ${String.format("%.2f", targetCgpa)} CGPA."
            else -> "Reaching ${String.format("%.2f", targetCgpa)} in one semester needs ${String.format("%.2f", clampedNeeded)} SGPA (> 10.0). Best possible after next semester: ${String.format("%.2f", (currentCgpa * completedCredits + 10.0 * safeNext) / (completedCredits + safeNext))}."
        }

        return TargetCgpaProjection(
            currentCgpa = currentCgpa,
            completedCredits = completedCredits,
            targetCgpa = targetCgpa,
            nextSemesterCredits = safeNext,
            requiredNextSgpa = clampedNeeded,
            isAchievableOnTenScale = achievable,
            message = msg
        )
    }
}
