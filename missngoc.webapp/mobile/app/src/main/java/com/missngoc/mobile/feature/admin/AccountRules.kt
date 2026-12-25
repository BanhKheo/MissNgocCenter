package com.missngoc.mobile.feature.admin

import androidx.annotation.StringRes
import com.missngoc.mobile.R
import com.missngoc.mobile.core.auth.Pms
import com.missngoc.mobile.core.designsystem.components.TagTone
import com.missngoc.mobile.data.remote.UserRowDto
import java.security.SecureRandom
import java.util.Locale
import java.util.Random

// Quản lý nhân sự and Vai trò và quyền (web: UsersPage.tsx, RolesPage.tsx; server: iam/dto)

/** The role that always has every permission: "Xem" instead of "Sửa quyền", tag in blue. */
const val ADMIN_ROLE = "ADMIN"

const val PASSWORD_MIN = 8

/** Readable temporary passwords: no 0/O, 1/l/I (UsersPage.tsx randomPassword). */
const val PASSWORD_CHARS = "abcdefghjkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789"
const val PASSWORD_LENGTH = 10

fun randomPassword(random: Random = SecureRandom()): String =
    String(CharArray(PASSWORD_LENGTH) { PASSWORD_CHARS[random.nextInt(PASSWORD_CHARS.length)] })

val USERNAME_PATTERN = Regex("^[a-z0-9.]{3,30}$")

/** "Tên đăng nhập" as typed: lower case, no spaces (the web's normalize). */
fun normalizeUsername(text: String): String = text.lowercase(Locale.ROOT).replace(Regex("\\s"), "")

@StringRes
fun usernameError(username: String): Int? = when {
    username.isEmpty() -> R.string.user_username_required
    !USERNAME_PATTERN.matches(username) -> R.string.user_username_invalid
    else -> null
}

val ROLE_NAME_PATTERN = Regex("^[A-Z][A-Z0-9_]{1,39}$")

/** "Tên vai trò" as typed: upper case, spaces become "_" (the web's normalize). */
fun normalizeRoleName(text: String): String = text.uppercase(Locale.ROOT).replace(Regex("\\s+"), "_")

@StringRes
fun roleNameError(name: String): Int? = when {
    name.isEmpty() -> R.string.role_name_required
    !ROLE_NAME_PATTERN.matches(name) -> R.string.role_name_invalid
    else -> null
}

@StringRes
fun fullNameError(name: String): Int? = if (name.isBlank()) R.string.user_full_name_required else null

@StringRes
fun passwordError(password: String): Int? = if (password.length < PASSWORD_MIN) R.string.user_password_short else null

/** The status tag of an account: Đã khoá, then Chưa đổi mật khẩu tạm, else Hoạt động. */
enum class UserStatus(@StringRes val label: Int, val tone: TagTone) {
    Banned(R.string.user_banned, TagTone.Red),
    MustChange(R.string.user_must_change, TagTone.Orange),
    Active(R.string.user_active, TagTone.Green),
}

fun userStatus(user: UserRowDto): UserStatus = when {
    user.status == "BANNED" -> UserStatus.Banned
    user.mustChangePassword -> UserStatus.MustChange
    else -> UserStatus.Active
}

/** Khoá: never your own account, and only an active one. */
fun canLock(meId: String?, user: UserRowDto): Boolean = user.id != meId && user.status == "ACTIVE"

/** Mở khoá: never your own account, and only a locked one. */
fun canUnlock(meId: String?, user: UserRowDto): Boolean = user.id != meId && user.status != "ACTIVE"

fun roleTone(roleName: String): TagTone = if (roleName == ADMIN_ROLE) TagTone.Blue else TagTone.Neutral

/** packages/core APP_PERMISSIONS: what each permission allows, shown on a long press of its chip. */
val PERMISSION_NAMES: Map<String, String> = linkedMapOf(
    Pms.SYS_AD to "Mẫu bảng điểm, sổ điểm, hệ số loại bài, nhật ký thao tác",
    Pms.USER_AD to "Tài khoản, vai trò, ma trận quyền",
    Pms.CLS_AD to "Lớp, học sinh, nhập học sinh từ Excel",
    Pms.ATT_USER to "Điểm danh, bài tập về nhà, nhập điểm tay (lớp mình dạy)",
    Pms.EXAM_AD to "Bài kiểm tra, đáp án, chấm lại",
    Pms.GRD_USER to "Chụp và tải ảnh, chấm bài, duyệt kết quả",
    Pms.RPT_AD to "Xem, xuất Excel và thống kê mọi lớp",
    Pms.RPT_USER to "Xem bảng điểm và thống kê lớp mình dạy",
)
