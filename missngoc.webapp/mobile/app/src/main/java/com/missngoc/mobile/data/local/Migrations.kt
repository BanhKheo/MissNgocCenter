package com.missngoc.mobile.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Version 1 → 2: waiting photos get an owner, plus the student's name and the exam's title for messages.
 * A destructive migration would delete photos that exist nowhere else, so every schema change needs one of these.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE pending_uploads ADD COLUMN user_id TEXT")
        db.execSQL("ALTER TABLE pending_uploads ADD COLUMN student_name TEXT")
        db.execSQL("ALTER TABLE pending_uploads ADD COLUMN exam_title TEXT")
    }
}

/**
 * Version 2 → 3: saved exams get their maximum score and paper counts, so score colors and the default exam on
 * Chụp bài work offline. Waiting photos are not touched.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE exams ADD COLUMN max_score REAL NOT NULL DEFAULT 10")
        db.execSQL("ALTER TABLE exams ADD COLUMN graded_count INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE exams ADD COLUMN needs_review_count INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE exams ADD COLUMN missing_count INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE exams ADD COLUMN waiting_count INTEGER NOT NULL DEFAULT 0")
    }
}

val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
