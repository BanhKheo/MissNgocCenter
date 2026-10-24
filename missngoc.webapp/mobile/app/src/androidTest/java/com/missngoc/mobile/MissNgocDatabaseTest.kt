package com.missngoc.mobile

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.missngoc.mobile.data.local.MissNgocDatabase
import com.missngoc.mobile.data.local.dao.PendingUploadDao
import com.missngoc.mobile.data.local.dao.StudentDao
import com.missngoc.mobile.data.local.entity.PendingUpload
import com.missngoc.mobile.data.local.entity.StudentEntity
import com.missngoc.mobile.data.local.entity.UploadStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

/** Lesson 9 "Testing databases": a fresh in-memory database for each test. */
@RunWith(AndroidJUnit4::class)
class MissNgocDatabaseTest {
    private lateinit var db: MissNgocDatabase
    private lateinit var uploadDao: PendingUploadDao
    private lateinit var studentDao: StudentDao

    @Before
    fun createDb() {
        val context: Context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MissNgocDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        uploadDao = db.pendingUploadDao()
        studentDao = db.studentDao()
    }

    @After
    @Throws(IOException::class)
    fun closeDb() = db.close()

    @Test
    fun insertAndRetrieveWaitingUploads() = runBlocking {
        uploadDao.insert(
            PendingUpload(examId = "e1", studentId = "s1", filePath = "/a.jpg", createdAt = 1),
            PendingUpload(examId = "e1", studentId = "s2", filePath = "/b.jpg", createdAt = 2),
        )
        val waiting = uploadDao.getWaiting()
        assertEquals(2, waiting.size)
        assertEquals("/a.jpg", waiting[0].filePath) // oldest first
    }

    @Test
    fun failedUploadIsNotRetriedAutomatically() = runBlocking {
        uploadDao.insert(PendingUpload(examId = "e1", studentId = "s1", filePath = "/a.jpg"))
        val upload = uploadDao.getWaiting().single()

        uploadDao.update(upload.copy(status = UploadStatus.FAILED, error = "Ảnh này đã tải lên cho học sinh này"))
        assertTrue(uploadDao.getWaiting().isEmpty())

        uploadDao.delete(upload)
        assertTrue(uploadDao.getWaiting().isEmpty())
    }

    @Test
    fun sameStudentInTwoClassesIsStoredTwice() = runBlocking {
        studentDao.insert(
            StudentEntity(id = "s1", classId = "c1", studentCode = "HS001", fullName = "Nguyễn An"),
            StudentEntity(id = "s1", classId = "c2", studentCode = "HS001", fullName = "Nguyễn An"),
        )
        assertEquals(1, countStudents("c1"))
        assertEquals(1, countStudents("c2"))

        // Refreshing class c1 must not remove the student from class c2
        studentDao.clearClass("c1")
        assertEquals(0, countStudents("c1"))
        assertEquals(1, countStudents("c2"))
    }

    private fun countStudents(classId: String): Int =
        db.openHelper.readableDatabase
            .query("SELECT COUNT(*) FROM students WHERE class_id = ?", arrayOf(classId))
            .use { cursor ->
                cursor.moveToFirst()
                cursor.getInt(0)
            }
}
