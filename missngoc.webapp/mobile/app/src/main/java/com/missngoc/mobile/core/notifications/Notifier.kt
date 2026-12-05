package com.missngoc.mobile.core.notifications

import androidx.core.net.toUri
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.missngoc.mobile.MainActivity
import com.missngoc.mobile.R
import java.util.concurrent.ConcurrentHashMap

/**
 * The two notifications (README section 6): "Đã chấm xong" and "Tải ảnh lỗi". Channels are created at app start.
 * A tap opens the right screen through a `missngoc://app/…` link handled by [MainActivity].
 */
class Notifier(private val context: Context) {
    /** Exams whose Bài làm is on screen now: that screen already shows the result, so no notification. */
    private val examsOnScreen = ConcurrentHashMap.newKeySet<String>()

    fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(CHANNEL_GRADING, context.getString(R.string.channel_grading), NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel(CHANNEL_UPLOADS, context.getString(R.string.channel_uploads), NotificationManager.IMPORTANCE_DEFAULT),
            )
        )
    }

    fun examShown(examId: String) {
        examsOnScreen.add(examId)
    }

    fun examHidden(examId: String) {
        examsOnScreen.remove(examId)
    }

    fun isExamShown(examId: String): Boolean = examId in examsOnScreen

    /** Android 13+ asks the user once; before that, notifications are allowed unless turned off in settings. */
    fun canPost(): Boolean =
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** "Đã chấm xong {exam}" / "{graded}/{total} bài · {n} cần duyệt". Opens Bài kiểm tra → Bài làm. */
    fun gradingFinished(examId: String, examTitle: String, graded: Int, total: Int, needsReview: Int) {
        if (isExamShown(examId)) return
        val notification = base(CHANNEL_GRADING, examId)
            .setContentTitle(context.getString(R.string.notify_grading_title, examTitle))
            .setContentText(context.getString(R.string.notify_grading_text, graded, total, needsReview))
            .setContentIntent(open(examLink(examId)))
            .build()
        post(examId.hashCode(), notification)
    }

    /** "Tải ảnh lỗi" / "{student}: {server message}". Opens Chụp bài for that exam. One stack per exam. */
    fun uploadRefused(uploadId: Int, examId: String, studentName: String?, message: String) {
        val text = if (studentName.isNullOrBlank()) message else "$studentName: $message"
        val notification = base(CHANNEL_UPLOADS, examId)
            .setContentTitle(context.getString(R.string.notify_upload_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open(captureLink(examId)))
            .build()
        post(UPLOAD_ID_BASE + uploadId, notification)
    }

    private fun base(channel: String, examId: String) = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_check_circle)
        .setColor(ContextCompat.getColor(context, R.color.brand))
        .setGroup("exam-$examId")
        .setAutoCancel(true)

    private fun open(link: Uri): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW, link, context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context, link.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun post(id: Int, notification: android.app.Notification) {
        if (!canPost()) return
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (e: SecurityException) {
            // Permission withdrawn in the meantime: the screens still show everything
        }
    }

    companion object {
        const val CHANNEL_GRADING = "grading"
        const val CHANNEL_UPLOADS = "uploads"
        private const val UPLOAD_ID_BASE = 100_000

        fun examLink(examId: String): Uri = "missngoc://app/exams/$examId".toUri()
        fun captureLink(examId: String): Uri = "missngoc://app/capture?examId=$examId".toUri()
    }
}
