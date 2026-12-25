package com.missngoc.mobile.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.preferencesStore by preferencesDataStore(name = "preferences")

/**
 * Small choices kept on this phone, in DataStore Preferences: the last class on Chụp bài and the last exam of each
 * class (the web keeps the same in `localStorage`: `capture.classId`, `capture.exam.{classId}`), and whether the
 * notification permission was asked already.
 */
class PreferencesStore(private val context: Context) {
    private val captureClassKey = stringPreferencesKey("capture.classId")
    private fun captureExamKey(classId: String) = stringPreferencesKey("capture.exam.$classId")
    private val notificationsAskedKey = booleanPreferencesKey("notifications.asked")

    suspend fun captureClass(): String? = context.preferencesStore.data.first()[captureClassKey]

    suspend fun captureExam(classId: String): String? = context.preferencesStore.data.first()[captureExamKey(classId)]

    suspend fun rememberCapture(classId: String, examId: String?) {
        context.preferencesStore.edit {
            it[captureClassKey] = classId
            if (examId != null) it[captureExamKey(classId)] = examId
        }
    }

    suspend fun notificationsAsked(): Boolean = context.preferencesStore.data.first()[notificationsAskedKey] == true

    suspend fun setNotificationsAsked() {
        context.preferencesStore.edit { it[notificationsAskedKey] = true }
    }

    /** On sign-out the remembered choices go with the account. Whether notifications were asked belongs to the phone. */
    suspend fun clearChoices() {
        context.preferencesStore.edit { prefs ->
            val asked = prefs[notificationsAskedKey]
            prefs.clear()
            if (asked != null) prefs[notificationsAskedKey] = asked
        }
    }
}
