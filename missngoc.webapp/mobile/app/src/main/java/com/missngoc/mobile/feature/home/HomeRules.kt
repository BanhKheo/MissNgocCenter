package com.missngoc.mobile.feature.home

import com.missngoc.mobile.core.util.SubmissionStatus
import com.missngoc.mobile.data.remote.ClassDto
import com.missngoc.mobile.data.remote.ExamDto

// Rules of the web's Tổng quan (DashboardPage.tsx), as pure functions.

private fun ExamDto.count(status: String) = counts[status] ?: 0

/** Papers expected: every student except the absent. */
fun expectedOf(exam: ExamDto): Int = exam.count("total") - exam.count(SubmissionStatus.ABSENT)

/** "Đã chấm x / y" of an exam card. */
fun gradedText(exam: ExamDto): String = "${exam.count(SubmissionStatus.GRADED)} / ${expectedOf(exam)}"

private fun awaitingOf(exam: ExamDto) = exam.count(SubmissionStatus.UPLOADED) + exam.count(SubmissionStatus.FAILED)

/** The headline: what to do first. */
sealed interface Lead {
    data class Review(val count: Int) : Lead
    data class Grade(val count: Int) : Lead
    data object Nothing : Lead
}

data class HomeSummary(
    val needsReview: Int,
    /** New photos and failed papers: "bài chờ chấm". */
    val awaiting: Int,
    val graded: Int,
    val expected: Int,
    /** "Mở {exam}": the first exam with papers to review, else the first with papers to grade. */
    val nextExam: ExamDto?,
    val lead: Lead,
    /** "và N bài chờ chấm" under a review headline. */
    val alsoAwaiting: Int?,
)

fun homeSummary(exams: List<ExamDto>): HomeSummary {
    val needsReview = exams.sumOf { it.count(SubmissionStatus.NEEDS_REVIEW) }
    val awaiting = exams.sumOf(::awaitingOf)
    return HomeSummary(
        needsReview = needsReview,
        awaiting = awaiting,
        graded = exams.sumOf { it.count(SubmissionStatus.GRADED) },
        expected = exams.sumOf(::expectedOf),
        nextExam = exams.firstOrNull { it.count(SubmissionStatus.NEEDS_REVIEW) > 0 } ?: exams.firstOrNull { awaitingOf(it) > 0 },
        lead = when {
            needsReview > 0 -> Lead.Review(needsReview)
            awaiting > 0 -> Lead.Grade(awaiting)
            else -> Lead.Nothing
        },
        alsoAwaiting = awaiting.takeIf { needsReview > 0 && it > 0 },
    )
}

/** "Bài kiểm tra gần đây": six open exams, latest exam date first. */
fun recentExams(exams: List<ExamDto>): List<ExamDto> = exams.sortedByDescending { it.examDate }.take(6)

/** "Lớp học": the first six active classes. */
fun topClasses(classes: List<ClassDto>): List<ClassDto> = classes.take(6)

fun studentTotal(classes: List<ClassDto>): Int = classes.sumOf { it.studentCount }
