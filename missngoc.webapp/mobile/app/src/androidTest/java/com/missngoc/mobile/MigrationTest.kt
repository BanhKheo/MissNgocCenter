package com.missngoc.mobile

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.missngoc.mobile.data.local.ALL_MIGRATIONS
import com.missngoc.mobile.data.local.MIGRATION_1_2
import com.missngoc.mobile.data.local.MissNgocDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Database version 1 → 2 keeps photos that are still waiting: they exist nowhere else. The schemas come from
 * app/schemas (exported by Room), so the test builds a real version 1 database first.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val dbName = "migration-test"

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), MissNgocDatabase::class.java)

    @Test
    fun waitingPhotosSurviveTheUpdate() {
        helper.createDatabase(dbName, 1).use { db ->
            db.insert("pending_uploads", SQLiteDatabase.CONFLICT_NONE, ContentValues().apply {
                put("exam_id", "e1")
                put("student_id", "s1")
                put("file_path", "/captures/a.jpg")
                put("status", "PENDING")
                put("created_at", 1L)
            })
            db.insert("pending_uploads", SQLiteDatabase.CONFLICT_NONE, ContentValues().apply {
                put("exam_id", "e1")
                put("student_id", "s2")
                put("file_path", "/captures/b.jpg")
                put("status", "FAILED")
                put("error", "Bài đang được chấm")
                put("created_at", 2L)
            })
        }

        // Room also checks that the migrated schema equals version 2 exactly
        helper.runMigrationsAndValidate(dbName, 2, true, MIGRATION_1_2).use { db ->
            db.query("SELECT file_path, status, error, user_id FROM pending_uploads ORDER BY created_at").use { c ->
                assertEquals(2, c.count)
                c.moveToFirst()
                assertEquals("/captures/a.jpg", c.getString(0))
                assertEquals("PENDING", c.getString(1))
                assertNull(c.getString(3)) // no owner until an account signs in
                c.moveToNext()
                assertEquals("FAILED", c.getString(1))
                assertEquals("Bài đang được chấm", c.getString(2))
            }
        }
    }

    @Test
    fun theAppOpensAMigratedDatabase() {
        helper.createDatabase(dbName, 1).use { db ->
            db.execSQL(
                "INSERT INTO pending_uploads (exam_id, student_id, file_path, status, created_at) " +
                    "VALUES ('e1', 's1', '/a.jpg', 'PENDING', 1)"
            )
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.databaseBuilder(context, MissNgocDatabase::class.java, dbName)
            .addMigrations(*ALL_MIGRATIONS)
            .build()
        try {
            runBlocking {
                val dao = db.pendingUploadDao()
                assertEquals(1, dao.adoptOrphans("staff-a")) // the account signed in at the first start
                assertEquals("/a.jpg", dao.getWaiting("staff-a").single().filePath)
            }
        } finally {
            db.close()
        }
    }
}
