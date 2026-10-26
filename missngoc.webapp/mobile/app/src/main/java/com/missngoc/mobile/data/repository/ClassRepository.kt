package com.missngoc.mobile.data.repository

import androidx.lifecycle.LiveData
import androidx.room.withTransaction
import com.missngoc.mobile.data.local.MissNgocDatabase
import com.missngoc.mobile.data.local.entity.ClassEntity
import com.missngoc.mobile.data.local.entity.ExamEntity
import com.missngoc.mobile.data.remote.ClassDto
import com.missngoc.mobile.data.remote.ExamDto
import com.missngoc.mobile.data.remote.MissNgocApi
import com.missngoc.mobile.data.remote.requireData

/** Screens read classes and exams from Room; refresh() downloads fresh copies into Room. */
class ClassRepository(
    private val api: MissNgocApi,
    private val db: MissNgocDatabase,
) {
    val classes: LiveData<List<ClassEntity>> = db.classDao().getAll()

    fun exams(classId: String): LiveData<List<ExamEntity>> = db.examDao().getByClass(classId)

    suspend fun refreshClasses() {
        val fresh = api.classes().requireData().items.map { it.toEntity() }
        db.withTransaction {
            db.classDao().clear()
            db.classDao().insert(*fresh.toTypedArray())
        }
    }

    suspend fun refreshExams(classId: String) {
        val fresh = api.exams(classId).requireData().items.map { it.toEntity(classId) }
        db.withTransaction {
            db.examDao().clearClass(classId)
            db.examDao().insert(*fresh.toTypedArray())
        }
    }
}

fun ClassDto.toEntity() = ClassEntity(id, name, level, status, studentCount)

fun ExamDto.toEntity(classId: String) =
    ExamEntity(id, classId, title, examDate, gradingMode, questionCount, status)
