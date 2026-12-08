package com.missngoc.mobile.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.missngoc.mobile.AppContainer
import com.missngoc.mobile.appContainer
import com.missngoc.mobile.data.local.dao.PendingUploadDao
import com.missngoc.mobile.data.local.entity.PendingUpload
import com.missngoc.mobile.data.remote.MissNgocApi
import com.missngoc.mobile.data.remote.isRetryableStatus
import com.missngoc.mobile.data.remote.toUserMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import retrofit2.HttpException
import java.io.File
import java.io.IOException

/**
 * Uploads the signed-in account's PENDING photos, oldest first, as the web's photo queue does. Each photo is
 * claimed before sending, so the Capture screen and this worker never send the same one. Network errors and the
 * web's retryable codes retry later with backoff; a refusal from the server (bad photo, archived exam) marks the photo
 * FAILED for the user, with a notification when the app is in the background.
 */
class UploadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = applicationContext.appContainer
        container.uploadRecovery.await() // leftover claims from a killed process are reset first
        val dao = container.database.pendingUploadDao()
        val store = container.sessionStore
        if (store.token() == null) return Result.success() // resumes after the next login
        val user = store.profile() ?: return Result.success()
        if (user.mustChangePassword) return Result.success() // the server refuses uploads until then

        while (true) {
            if (store.profile()?.id != user.id) return Result.success() // signed out or another account
            val next = dao.getWaiting(user.id).firstOrNull() ?: return Result.success()
            if (dao.claim(next._id) == 0) continue // the Capture screen is sending it right now
            when (send(next, dao, container.api, container)) {
                Outcome.Done, Outcome.Refused -> Unit
                Outcome.TryLater -> return Result.retry()
                Outcome.SignedOut -> return Result.success()
            }
        }
    }

    private enum class Outcome { Done, Refused, TryLater, SignedOut }

    private suspend fun send(item: PendingUpload, dao: PendingUploadDao, api: MissNgocApi, container: AppContainer): Outcome {
        val file = File(item.filePath)
        if (!file.exists()) {
            refuse(item, MISSING_FILE, dao, container)
            return Outcome.Refused
        }
        return try {
            val part = MultipartBody.Part.createFormData("file", file.name, file.asRequestBody("image/jpeg".toMediaType()))
            api.uploadImage(item.examId, item.studentId, part)
            finish(item, file, dao)
        } catch (e: HttpException) {
            val message = e.toUserMessage()
            when (failureFor(e.code(), message)) {
                Failure.SignedOut -> release(item, dao, Outcome.SignedOut)
                Failure.TryLater -> release(item, dao, Outcome.TryLater)
                Failure.AlreadyThere -> finish(item, file, dao)
                Failure.Refused -> Outcome.Refused.also { refuse(item, message, dao, container) }
            }
        } catch (e: IOException) {
            release(item, dao, Outcome.TryLater)
        } catch (e: CancellationException) {
            withContext(NonCancellable) { dao.release(item._id) }
            throw e
        }
    }

    /** Refused photos wait for the user. With the app in the background a notification says so; in front, the banner does. */
    private suspend fun refuse(item: PendingUpload, message: String, dao: PendingUploadDao, container: AppContainer) {
        dao.markFailed(item._id, message)
        val inFront = ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        if (!inFront) container.notifier.uploadRefused(item._id, item.examId, item.studentName, message)
    }

    private suspend fun finish(item: PendingUpload, file: File, dao: PendingUploadDao): Outcome {
        file.delete()
        dao.delete(item)
        return Outcome.Done
    }

    private suspend fun release(item: PendingUpload, dao: PendingUploadDao, outcome: Outcome): Outcome {
        dao.release(item._id)
        return outcome
    }

    companion object {
        const val NAME = "upload-queue"
        private const val MISSING_FILE = "Không tìm thấy file ảnh"

        /** The server's answer when this photo is already stored for the student. */
        fun isAlreadyUploaded(serverMessage: String): Boolean = serverMessage.contains("đã tải lên cho học sinh này")

        /** What an HTTP error on one photo means for the queue. */
        enum class Failure { SignedOut, TryLater, AlreadyThere, Refused }

        /**
         * Same rules as the web's photoQueue.ts: 401 waits for the next login; 408, 429, 502, 503, 504 mean "later";
         * "already uploaded" means the photo arrived last time but the answer was lost; anything else is final.
         */
        fun failureFor(code: Int, serverMessage: String): Failure = when {
            code == 401 -> Failure.SignedOut
            isRetryableStatus(code) -> Failure.TryLater
            isAlreadyUploaded(serverMessage) -> Failure.AlreadyThere
            else -> Failure.Refused
        }
    }
}
