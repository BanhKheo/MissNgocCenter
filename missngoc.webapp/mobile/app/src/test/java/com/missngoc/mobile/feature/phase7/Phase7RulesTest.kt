package com.missngoc.mobile.feature.phase7

import com.missngoc.mobile.R
import com.missngoc.mobile.core.designsystem.components.TagTone
import com.missngoc.mobile.core.util.UiText
import com.missngoc.mobile.core.util.formatDateTime
import com.missngoc.mobile.data.remote.ChatMessage
import com.missngoc.mobile.data.remote.FeedbackReplyDto
import com.missngoc.mobile.data.remote.PersonRef
import com.missngoc.mobile.feature.admin.PASSWORD_CHARS
import com.missngoc.mobile.feature.admin.PERMISSION_NAMES
import com.missngoc.mobile.feature.admin.UserStatus
import com.missngoc.mobile.feature.admin.canLock
import com.missngoc.mobile.feature.admin.canUnlock
import com.missngoc.mobile.feature.admin.normalizeRoleName
import com.missngoc.mobile.feature.admin.normalizeUsername
import com.missngoc.mobile.feature.admin.passwordError
import com.missngoc.mobile.feature.admin.randomPassword
import com.missngoc.mobile.feature.admin.roleNameError
import com.missngoc.mobile.feature.admin.roleTone
import com.missngoc.mobile.feature.admin.userStatus
import com.missngoc.mobile.feature.admin.usernameError
import com.missngoc.mobile.feature.assistant.SUGGESTIONS
import com.missngoc.mobile.feature.assistant.greetingOf
import com.missngoc.mobile.feature.assistant.messagesToSend
import com.missngoc.mobile.feature.assistant.questionDelayMs
import com.missngoc.mobile.feature.assistant.typedChars
import com.missngoc.mobile.feature.feedback.FEEDBACK_STATUS_LABEL
import com.missngoc.mobile.feature.feedback.FEEDBACK_TYPE_LABEL
import com.missngoc.mobile.feature.feedback.FeedbackScope
import com.missngoc.mobile.feature.feedback.feedbackContentError
import com.missngoc.mobile.feature.feedback.feedbackEmptyText
import com.missngoc.mobile.feature.feedback.feedbackSentMessage
import com.missngoc.mobile.feature.feedback.feedbackStatusTone
import com.missngoc.mobile.feature.feedback.feedbackTitleError
import com.missngoc.mobile.feature.feedback.isAdminReply
import com.missngoc.mobile.testing.userRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Random
import java.util.TimeZone

/** Phase 7 rules, with the web's own test cases where it has them (greeting.test.ts, TypedText.test.tsx). */
class Phase7RulesTest {

    // ───── Trợ lý AI: greeting.test.ts ─────

    @Test
    fun `greeting by the hour of the day`() {
        assertEquals(
            listOf("tối", "sáng", "sáng", "trưa", "trưa", "chiều", "chiều", "tối", "tối").map { "Chào buổi $it!" },
            listOf(2, 4, 10, 11, 12, 13, 17, 18, 23).map { greetingOf(it, null) },
        )
    }

    @Test
    fun `greeting calls the given name, not the whole name`() = assertEquals("Chào buổi tối, Khánh!", greetingOf(20, "Nguyễn Tấn Khánh "))

    @Test
    fun `greeting without a name only greets`() = assertEquals("Chào buổi sáng!", greetingOf(8, "  "))

    // ───── TypedText.test.tsx: whole letters, never split marks ─────

    @Test
    fun `typed characters keep Vietnamese letters whole`() {
        assertEquals(listOf("C", "h", "à", "o", " ", "N", "g", "ọ", "c"), typedChars("Chào Ngọc"))
        // Decomposed input (o + dot below) is typed as one letter too
        assertEquals(listOf("N", "g", "ọ", "c"), typedChars("Ngọc"))
        assertEquals(4, typedChars("Việt").size)
    }

    @Test
    fun `the question line waits for the greeting`() = assertEquals(1100L + (9 + 4) * 34L, questionDelayMs("Chào Ngọc"))

    @Test
    fun `only the last 20 messages are sent`() {
        val messages = (1..25).map { ChatMessage(if (it % 2 == 1) "user" else "assistant", "m$it") }
        val sent = messagesToSend(messages)
        assertEquals(20, sent.size)
        assertEquals("m6", sent.first().content)
        assertEquals("m25", sent.last().content)
        assertEquals(3, messagesToSend(messages.take(3)).size)
    }

    @Test
    fun `four suggestions send the full question`() {
        assertEquals(listOf("Tạo buổi học", "Chấm bài", "Câu điền từ", "Xuất điểm"), SUGGESTIONS.map { it.label })
        assertEquals("Cách xuất bảng điểm ra Excel?", SUGGESTIONS.last().question)
    }

    // ───── Góp ý ─────

    @Test
    fun `feedback status colors as statusColor ts`() {
        assertEquals(
            listOf(TagTone.Neutral, TagTone.Blue, TagTone.Green, TagTone.Red),
            listOf("NEW", "IN_PROGRESS", "DONE", "REJECTED").map(::feedbackStatusTone),
        )
    }

    @Test
    fun `feedback form checks title 3 and content 5`() {
        assertEquals(R.string.fb_title_required, feedbackTitleError("  "))
        assertEquals(R.string.fb_title_short, feedbackTitleError("ab"))
        assertNull(feedbackTitleError("abc"))
        assertEquals(R.string.fb_content_required, feedbackContentError(""))
        assertEquals(R.string.fb_content_short, feedbackContentError("abcd"))
        assertNull(feedbackContentError("abcde"))
    }

    @Test
    fun `sent message says how many photos failed`() {
        assertEquals(UiText.Res(R.string.fb_sent), feedbackSentMessage(0))
        assertEquals(UiText.Res(R.string.fb_sent_photos_failed, listOf(2)), feedbackSentMessage(2))
        assertEquals(UiText.Res(R.string.fb_sent_photos_failed_reason, listOf(1, "Ảnh quá lớn")), feedbackSentMessage(1, "Ảnh quá lớn"))
    }

    @Test
    fun `replies not from the author are tagged Quan tri`() {
        val by = PersonRef("u", "A")
        assertTrue(isAdminReply(FeedbackReplyDto("1", "x", "t", by, fromAuthor = false)))
        assertFalse(isAdminReply(FeedbackReplyDto("1", "x", "t", by, fromAuthor = true)))
    }

    @Test
    fun `empty text depends on the tab`() {
        assertEquals(R.string.fb_empty_mine, feedbackEmptyText(FeedbackScope.Mine))
        assertEquals(R.string.fb_empty_all, feedbackEmptyText(FeedbackScope.All))
    }

    // ───── Quản lý nhân sự, Vai trò ─────

    @Test
    fun `username is lower case without spaces`() {
        assertEquals("giaovu.lan", normalizeUsername("GiaoVu. Lan"))
        assertNull(usernameError("giaovu.lan"))
        assertEquals(R.string.user_username_required, usernameError(""))
        assertEquals(R.string.user_username_invalid, usernameError("ab"))
        assertEquals(R.string.user_username_invalid, usernameError("lan_1"))
        assertEquals(R.string.user_username_invalid, usernameError("a".repeat(31)))
    }

    @Test
    fun `role name is upper case with underscores`() {
        assertEquals("GIAOVU_GIAOVIEN", normalizeRoleName("giaovu  giaovien"))
        assertNull(roleNameError("GIAOVU_GIAOVIEN"))
        assertEquals(R.string.role_name_required, roleNameError(""))
        assertEquals(R.string.role_name_invalid, roleNameError("1ABC"))
        assertEquals(R.string.role_name_invalid, roleNameError("A"))
    }

    @Test
    fun `temporary passwords are 10 readable characters`() {
        val random = Random(7)
        repeat(200) {
            val p = randomPassword(random)
            assertEquals(10, p.length)
            assertTrue(p.all { it in PASSWORD_CHARS })
            assertTrue(p.none { it in "0O1lI" })
            assertNull(passwordError(p))
        }
        assertEquals(R.string.user_password_short, passwordError("1234567"))
    }

    @Test
    fun `status tag, lock and unlock`() {
        assertEquals(UserStatus.Banned, userStatus(userRow("a", status = "BANNED", mustChange = true)))
        assertEquals(UserStatus.MustChange, userStatus(userRow("a", mustChange = true)))
        assertEquals(UserStatus.Active, userStatus(userRow("a")))
        assertTrue(canLock("me", userRow("a")))
        assertFalse(canLock("a", userRow("a")))
        assertFalse(canLock("me", userRow("a", status = "BANNED")))
        assertTrue(canUnlock("me", userRow("a", status = "BANNED")))
        assertFalse(canUnlock("a", userRow("a", status = "BANNED")))
        assertEquals(TagTone.Blue, roleTone("ADMIN"))
        assertEquals(TagTone.Neutral, roleTone("STAFF"))
    }

    @Test
    fun `date and time as the web shows them`() {
        val hcm = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
        assertEquals("01/12/2026 09:00", formatDateTime("2026-12-01T02:00:00.000Z", hcm))
        assertEquals("01/12/2026 09:00", formatDateTime("2026-12-01T02:00:00Z", hcm))
        assertEquals("", formatDateTime(null, hcm))
        assertEquals("", formatDateTime("x", hcm))
    }

    // ───── WEB-PARITY section 7: labels compared with the web's own lists ─────

    private fun webFile(path: String): File? = File("../../$path").takeIf { it.exists() }

    /** `KEY: 'Label'` pairs of one `const NAME ... = { ... }` object in a TypeScript file. */
    private fun tsObject(source: String, name: String): Map<String, String> {
        val body = Regex("""$name[^=]*=\s*\{([^}]*)\}""").find(source)!!.groupValues[1]
        return Regex("""(\w+):\s*'([^']*)'""").findAll(body).associate { it.groupValues[1] to it.groupValues[2] }
    }

    @Test
    fun `feedback labels match the web`() {
        val types = webFile("apps/web/src/api/types.ts")
        assumeTrue("web sources not checked out", types != null)
        val source = types!!.readText()
        assertEquals(tsObject(source, "FEEDBACK_TYPE_LABEL"), FEEDBACK_TYPE_LABEL)
        assertEquals(tsObject(source, "FEEDBACK_STATUS_LABEL"), FEEDBACK_STATUS_LABEL)
        assertEquals(tsObject(source, "FEEDBACK_STATUS_LABEL").keys.toList(), FEEDBACK_STATUS_LABEL.keys.toList())
    }

    @Test
    fun `permission names match packages core`() {
        val file = webFile("packages/core/src/permissions.ts")
        assumeTrue("core sources not checked out", file != null)
        val source = file!!.readText()
        val codes = Regex("""(\w+)\s*=\s*'([A-Z]+\.[A-Z]+)'""").findAll(source).associate { it.groupValues[1] to it.groupValues[2] }
        val names = Regex("""code:\s*PMS\.(\w+),\s*displayName:\s*'([^']*)'""").findAll(source)
            .associate { codes.getValue(it.groupValues[1]) to it.groupValues[2] }
        assertEquals(names, PERMISSION_NAMES)
    }
}
