# Ms Ngoc Mobile: screens

Every screen of the Android app, in portrait and landscape. It has the **same functions, words and steps as the web** ([WEB-PARITY.md](WEB-PARITY.md) lists functions, permissions and endpoints). Components: [UI-COMPONENTS.md](UI-COMPONENTS.md). Tokens: [UI-STYLE.md](UI-STYLE.md). Not built yet; wireframes show order and proportion, not exact pixels.

Where a text is not given here, copy it from the linked web page. Server messages are shown unchanged.

## Contents

| Group | Screens |
| --- | --- |
| Rules | [Shell](#1-shell-and-navigation) · [Layout](#2-layout-rules) · [Common states](#3-common-states-and-forms) |
| Account | [Đăng nhập](#4-đăng-nhập) · [Đổi mật khẩu](#5-đổi-mật-khẩu) |
| Daily work | [Tổng quan](#6-tổng-quan) · [Chụp bài](#7-chụp-bài) · [Chụp một học sinh](#8-chụp-một-học-sinh) |
| Classes | [Quản lý lớp học](#9-quản-lý-lớp-học) · [Lớp](#10-lớp) · [Buổi học](#11-buổi-học) · [Sổ điểm](#12-sổ-điểm) |
| Exams | [Danh sách](#13-danh-sách-bài-kiểm-tra) · [Bài kiểm tra](#14-bài-kiểm-tra) · [Đáp án](#15-đáp-án) · [ExamDSL](#16-soạn-đề-bằng-examdsl) |
| Review | [Bài cần duyệt](#17-bài-cần-duyệt) · [Duyệt bài](#18-duyệt-bài) · [Bảng điểm](#19-bảng-điểm) |
| Support, admin | [Góp ý](#20-góp-ý--báo-lỗi) · [Trợ lý AI](#21-trợ-lý-ai) · [Quản trị](#22-quản-trị) |
| Reference | [Notifications](#23-notifications) · [Server rules](#24-server-rules-on-screen) |

## 1. Shell and navigation

The app has a **bottom bar with a raised center button**, modeled on style 06 "Center FAB" of the reference image, in Ms Ngoc colors. It replaces the web's left menu. There is no drawer, side bar or rail in any size or orientation.

```text
Portrait (staff, GRD.USER)             Landscape (short height)
┌──────────────────────────┐           ┌─────────────────────────────────────┐
│ Tổng quan                │           │ Tổng quan                           │
├──────────────────────────┤           ├─────────────────────────────────────┤
│                          │           │               content               │
│         content          │           │                                (✦) │
│                     (✦)  │           │                 ___                 │
│           ___            │           │╭───────────────( ▣ )───────────────╮│
│╭─────────( ▣ )─────────╮ │           ││ ⌂ Tổng quan  ☷ Lớp  Chụp  🔔  ☺   ││
││  ⌂    ☷  Chụp  🔔   ☺ │ │           └─────────────────────────────────────┘
││ Tổng  Lớp  bài  Cần Tài│ │             56dp bar, icon beside label
││ quan  học      duyệt khoản
└──────────────────────────┘
```

(Glyphs stand for icons from the icon set; ✦ is the Trợ lý AI button.)

### Tabs

| Position | Tab | Icon | Opens | Shown to |
| --- | --- | --- | --- | --- |
| 1 | Tổng quan | `appstore` | Tổng quan | `VIEW_EXAMS` or `VIEW_CLASSES` |
| 2 | Lớp học | `team` | Quản lý lớp học | `VIEW_CLASSES` |
| **Center button** | **Chụp bài** | `camera` | Chụp bài | `GRD.USER` |
| 3 | Cần duyệt | `bell`, with count | All open exams with papers to review | `GRD.USER` |
| 3 (instead) | Bài kiểm tra | `file-text` | Exam list | `VIEW_EXAMS` without `GRD.USER` |
| 1 (instead) | Nhân sự | `team` | Quản lý nhân sự | `USER.AD` when neither Tổng quan nor Lớp học is allowed |
| 4 | Tài khoản | `user`, dot when feedback has a reply | Tài khoản | everyone |

By default role:

| Role | Bar |
| --- | --- |
| Admin, Giáo vụ | Tổng quan · Lớp học · **(Chụp bài)** · Cần duyệt · Tài khoản |
| Giáo viên | Tổng quan · Lớp học · Bài kiểm tra · Tài khoản (flat bar, no center button) |
| Account with only `USER.AD` | Nhân sự · Tài khoản (flat bar) |

The bar changes when `GET auth/me` returns other permissions. If the open tab disappears, the app goes to the first one. An account with no permission has only Tài khoản.

### Behavior

- **First screen:** Chụp bài if `GRD.USER` (as on the web's phone layout); otherwise the first tab.
- Each tab keeps its own back stack and scroll. Tapping the selected tab returns to its first screen, then scrolls to top. System Back on another tab's first screen goes to the first screen of the app; there, it leaves the app.
- Deeper screens keep their tab selected: class, session, gradebook, exam and report → Lớp học (or the tab they were opened from); review → Cần duyệt. A notification opens its screen with the right parent, so Back works.
- **Visible** on tabs and browsing screens. **Hidden** on focused tasks, which have their own bottom action: capturing one student and cropping, Buổi học, Sổ điểm (more rows), Duyệt bài, Đáp án, ExamDSL, all forms, import, Trợ lý AI, and while the keyboard is open. It returns on Back.
- Leaving a screen with unsaved changes by a tab asks first, like Back.
- **Trợ lý AI** button: 52dp circle, bottom right, 16dp above the bar, when `assistant/status` is enabled. It is separate from the center button. Content has bottom space of the bar plus 84dp (`LocalFabSpace`); a save bar leaves 76dp free at its end. Shown with the bar only: hidden on focused tasks, forms, the photo steps, with the keyboard and while the chat is open. `assistant/status` is read again on each return to the front and after a failed answer.
- **Unread dot** on Tài khoản and on "Góp ý & báo lỗi": `feedback/unread-count` on each return to the front and every 60 s while in front; opening a feedback with a reply reads it again at once.

### Top bar

Title and, on deeper screens, Back to the parent named by the web's back button. No menu icon, bell or avatar: these are tabs now. Deeper screens may have one icon action and an overflow menu.

### Cần duyệt

The web's bell list as a screen. Card: exam, class, "N bài" → [Bài cần duyệt](#17-bài-cần-duyệt). Badge: total papers, "9+" above 9. Empty: "Không có bài nào cần duyệt".

### Tài khoản

Holds everything else from the web's menu and account menu. Two columns when wide.

```text
┌──────────────────────────┐
│ Tài khoản                │
├──────────────────────────┤
│ (NL) Nguyễn Thị Lan      │
│      STAFF               │
│ Nhân sự                  │
│  Quản lý nhân sự       › │
│  Vai trò và quyền      › │
│ Quản trị hệ thống        │
│  Trợ lý AI             › │
│  Mẫu bảng điểm         › │
│  Sổ điểm và trọng số   › │
│  Nhật ký thao tác      › │
│ Hỗ trợ                   │
│  Góp ý & báo lỗi     ● › │
│  Hướng dẫn nhanh       › │
│ Tài khoản của tôi        │
│  Tải lại dữ liệu         │
│  Đổi mật khẩu          › │
│  Đăng xuất               │
└──────────────────────────┘
```

| Group | Items | Permission |
| --- | --- | --- |
| Nhân sự | Quản lý nhân sự, Vai trò và quyền | `USER.AD` |
| Quản trị hệ thống | Trợ lý AI, Mẫu bảng điểm, Sổ điểm và trọng số, Nhật ký thao tác | `SYS.AD` |
| Hỗ trợ | Góp ý & báo lỗi (dot), Hướng dẫn nhanh | everyone |
| Tài khoản của tôi | Tải lại dữ liệu, Đổi mật khẩu, Đăng xuất | everyone |

Groups and items keep the web's names and order; empty groups disappear. Opening a screen without permission shows "Không có quyền" / "Tài khoản của bạn không được mở trang này."

**Đăng xuất** asks when there are unsaved changes (web text) or photos waiting: title "Còn ảnh chưa tải lên", text "Còn %d ảnh chưa tải lên. Ảnh được giữ trên máy cho tài khoản này." Buttons "Ở lại" / "Đăng xuất". Both texts are the app's own; the web has no waiting photos.

Until a screen is built (phase 8: Trợ lý AI quản trị, Mẫu bảng điểm, Sổ điểm và trọng số, Nhật ký thao tác), its row opens a placeholder with the screen's title and "Màn hình này sẽ có trong bản cập nhật sau. Trong lúc chờ, bạn dùng chức năng này trên web."

## 2. Layout rules

Decide by window size class, never by orientation. Orientation is not locked.

| Screen type | Compact | Medium | Expanded |
| --- | --- | --- | --- |
| List | 1 column | Grid, 320dp minimum | Grid, 320dp minimum |
| Detail with tabs | Tabs, one column | Tabs, two columns inside | Same |
| Capture, review, grading | Stacked | Two panes | Two panes |
| Form | Full-screen | Dialog, max 560dp | Dialog, max 560dp |
| Quick edit | Bottom sheet | Bottom sheet, max 560dp | Dialog |

- Short height (< 480dp, phone landscape): 56dp bar, no subtitle; the main button of Chụp and Duyệt stays visible without scrolling.
- Content clears the bottom bar, system bars, cutout and keyboard. The bottom bar stays at the bottom in landscape and on tablets, its items centered within 640dp. Text columns max 720dp.
- Rotation, split screen and process death keep: route, tab, scroll, search, filters, form values, unsaved edits, open sheet, camera `Uri`, crop frame.

## 3. Common states and forms

Every data screen: first load (skeleton) · content · empty · refresh failed with data kept (warning banner "Chưa cập nhật được {what}, đang hiện dữ liệu cũ", "Thử lại") · failed without data (error banner "Không tải được {what}").

Server-paged lists load 20 per page (audit 50) as you scroll; sessions 15 at a time. Search waits 300 ms after typing; feedback searches on the keyboard's search key, like the web.

Forms: label above field, errors below, primary button "Lưu" or the web's verb, Back/"Huỷ". The server's refusal shows as an error banner inside the form; input stays. Leaving Buổi học, Đáp án or ExamDSL with changes: "Còn thay đổi chưa lưu" / "Nếu rời đi bây giờ, các thay đổi này sẽ mất." with "Ở lại" / "Rời trang"; this covers the Back gesture too.

Date and time use Material pickers, shown as `dd/MM/yyyy` and `HH:mm` (5-minute steps). Long option lists (class, teacher, student) use a searchable sheet.

## 4. Đăng nhập

```text
Compact                              Medium / Expanded
┌──────────────────────────┐         ┌──────────────┬───────────────┐
│▓▓ ink, 220dp: the sheet ▓│         │▓▓▓▓▓▓▓▓▓▓▓▓▓▓│  (logo)       │
│▓▓ fills into a bulb  ●● ▓│         │▓▓    ●●●   ▓▓│  Ms Ngoc      │
│▓▓▓▓▓▓▓▓▓(logo)▓▓▓▓▓▓▓▓▓▓▓│         │▓▓   ●●●●●  ▓▓│  Chấm bài…    │
│         Ms Ngoc          │         │▓▓    ●●●   ▓▓│  [ Tên … ]    │
│  Chấm bài trắc nghiệm    │         │▓▓    ===   ▓▓│  [ Mật khẩu ] │
│  Tên đăng nhập           │         │▓▓▓▓▓▓▓▓▓▓▓▓▓▓│  ( Đăng nhập )│
│  [ user               ]  │         └──────────────┴───────────────┘
│  Mật khẩu                │          art 1.2 : form 1, form scrolls
│  [ lock           eye ]  │
│  (     Đăng nhập      )  │
│ Quên mật khẩu? Liên hệ…  │
│ Máy chủ: http://…        │
└──────────────────────────┘
```

- Web: [LoginPage](../apps/web/src/views/auth/LoginPage.tsx).
- Logo 72dp circle, 4dp `bg` ring, overlapping the ink edge by 36dp (not in two panes). Title `displayMedium`, tagline `titleSmall` weight 400 `muted`. Form max 400dp.
- Compact: the ink header is 220dp **below the status bar** (it also fills behind the status bar, whose icons are light there). The bulb fits between the status bar and the half of the logo that overlaps the edge, so the whole bulb shows; the web lets the logo cover its base ([WEB-PARITY](WEB-PARITY.md#4-where-the-app-differs-and-why)). The circles cover the whole header.
- Two panes: the art starts below the status bar, so the status bar is paper across the whole width with dark icons. The form is centered while it fits and scrolls when it doesn't.
- Errors: "Nhập tên đăng nhập", "Nhập mật khẩu"; refusal as an error banner above the form. On submit, focus goes to the first wrong field.
- Keyboard: Tên đăng nhập "Next", Mật khẩu "Done" (submits). With the keyboard open the page scrolls so the focused field stays above it; the art scrolls away. Autofill hints for username and password.
- The web splits at 860 px; the app at 600dp (any width class above compact) so phone landscape is usable.
- Login is not a navigation route: the session decides between Login, the forced Đổi mật khẩu and the app, and signing in or out replaces the whole app (no old back stack).

## 5. Đổi mật khẩu

Web: [ChangePasswordPage](../apps/web/src/views/auth/ChangePasswordPage.tsx). Card, max 420dp, on grid paper, centered while it fits and scrolling when it doesn't. Three password fields, "Lưu mật khẩu mới", then "Quay lại" and "Đăng xuất". No bottom bar on this screen.

| Field | Errors |
| --- | --- |
| Mật khẩu hiện tại | Nhập mật khẩu hiện tại |
| Mật khẩu mới | Nhập mật khẩu mới · Ít nhất 8 ký tự |
| Nhập lại mật khẩu mới | Nhập lại mật khẩu mới · Hai mật khẩu chưa khớp |

Temporary password: info banner "Bạn đang dùng mật khẩu tạm do Admin cấp. Hãy đặt mật khẩu mới trước khi bắt đầu."; no "Quay lại", and system Back leaves the app. Opened from Tài khoản: "Quay lại". Success: "Đã đổi mật khẩu".

## 6. Tổng quan

Web: [DashboardPage](../apps/web/src/views/dashboard/DashboardPage.tsx).

```text
Compact                              Medium / Expanded
┌──────────────────────────┐         ┌───────────────────┬─────────┐
│▓ Xin chào, Nguyễn Lan    │         │▓ ink block        │ tile    │
│▓ 3 bài cần duyệt         │         │▓                  │ tile    │
│▓ và 5 bài chờ chấm       │         │▓                  │ tile    │
│▓ ( Mở Unit 5 Test )      │         ├───────────────────┴─────────┤
│▓ ●●●●●●●●●●●●●●○         │         │ Bài kiểm tra gần đây (grid) │
│▓ Đã chấm 41 / 60 bài …   │         │ Lớp học (grid)              │
│ [Lớp 6][Học sinh 148][KT 4]        └─────────────────────────────┘
│ Bài kiểm tra gần đây     │
│ ┌ card ┐                 │
│ Lớp học                  │
└──────────────────────────┘
```

- Headline: "N bài cần duyệt", else "N bài chờ chấm", else "Không có bài nào đang chờ". Accent button "Mở {exam}" for the first exam that needs review, else the first that needs grading.
- Tiles: "Lớp đang hoạt động" and "Bài kiểm tra đang mở" open their lists; "Học sinh" does not. A failed tile shows "—".
- Six recent open exams by date; six classes. Text as on the web.

## 7. Chụp bài

Web: [CapturePage](../apps/web/src/views/capture/CapturePage.tsx). The app's most used screen.

```text
Compact                              Medium / Expanded
┌──────────────────────────┐         ┌──────────────┬──────────────────┐
│ Chụp bài                 │         │ [Lớp 6A   ▾] │ [search]         │
├──────────────────────────┤         │ [Unit 5 · ▾] │ ┌ row ┐ ┌ row ┐  │
│ [! 2 ảnh đang chờ … Thử ngay]      │ 18/28 …      │ ┌ row ┐ ┌ row ┐  │
│ [ Lớp 6A               ▾]│         │ ●●●●●●○○○○   │                  │
│ [ Unit 5 · 16/10/2026  ▾]│         │ Mở trang chấm│                  │
│ 18/28 đã có ảnh  Mở trang chấm     └──────────────┴──────────────────┘
│ ●●●●●●○○○○               │
│ [ Tìm theo tên         ] │
│ ┌ ✓ Nguyễn Văn An      ┐ │
│ │   HS001    (Đã chấm) │ │
│ ┌ ▣ Trần Thị Bình      ┐ │
│ │   HS002 (Chưa có ảnh)│ │
└──────────────────────────┘
```

- **Class:** last used on this phone, else the first. **Exam:** open, AI-graded only; last used for that class, else the first with papers missing or waiting, else the first. Opened from an exam: that class and exam. Offline: choices come from Room.
- Progress counts students in the class who are not `ABSENT`; a photo on the phone counts.
- Row: icon, name, code, " · N trang" above 1, status tag; photos on the phone replace the tag ("Chờ tải", or "Tải ảnh lỗi"). Tap → [Chụp một học sinh](#8-chụp-một-học-sinh). No score here, as on the web.
- Banner for waiting photos: "N ảnh đang chờ, sẽ tự tải khi có mạng." / "N ảnh bị lỗi, cần xử lý." / "Ảnh đã được giữ trên máy."; each refused one shows "{student}: {reason}" with "Bỏ ảnh này" (asks first) and "Thử ngay" retries all.
- All done: "Đã chụp đủ cả lớp" / "Mở trang bài kiểm tra và bấm Chấm bài mới." with "Mở trang chấm".
- Empty: "Chưa có lớp nào", "Lớp chưa có bài kiểm tra", "Lớp chưa có học sinh". List reloads every 15 s while visible. Offline with cached names: tag "Chưa rõ"; capturing works.

## 8. Chụp một học sinh

Web: [StudentCapture](../apps/web/src/views/capture/StudentCapture.tsx).

```text
Step 1: choose                        Step 2: check and crop
┌──────────────────────────┐         ┌──────────────────────────┐
│ ←  Danh sách  Unit 5 Test│         │ ┌──────────────────────┐ │
├──────────────────────────┤         │ │ photo with crop frame│ │
│ [✓ Vừa lưu ảnh cho … Thêm trang]   │ │ ◤                  ◥ │ │
│      Trần Thị Bình       │         │ │ ◣                  ◢ │ │
│  HS002  (Chưa có ảnh)    │         │ └──────────────────────┘ │
│ (▣      Chụp bài       ) │ 64dp    │ Kéo 4 góc để chỉ giữ …   │
│ (  Chọn ảnh có sẵn     ) │         │ [! Ảnh hơi tối. …]       │
│ ( Vắng )(Học sinh tiếp…) │         │ (Chụp lại)(Dùng ảnh này) │
│ Ảnh đã tải (2 trang)     │         │ Ảnh của Trần Thị Bình    │
│ ┌──┐ Trang 1  ⇄ 🗑       │         └──────────────────────────┘
└──────────────────────────┘
Landscape step 1: name, code, status left; buttons and photos right.
Landscape step 2: photo left (full height); warnings, buttons, name right.
```

1. Name 30sp bold, centered, **the largest text on the screen**, in both steps reachable without scrolling ("Ảnh của {name}" in step 2).
2. "Chụp bài", or "Chụp thêm trang" when the student has photos. "Chọn ảnh có sẵn" opens the photo picker. "Đang xử lý ảnh..." while preparing.
3. Check: drag the frame or its 4 corners (48dp touch area; not smaller than 10 % of the photo). Warnings copied from the web (dark, blurred); they never block. TalkBack and switch users can use the photo uncropped with one button.
4. **"Dùng ảnh này"** saves the photo on the phone first, then uploads with a progress bar. Result:

| Result | What happens |
| --- | --- |
| Accepted | "Đã lưu ảnh cho {name}"; go to the **next student without a photo** |
| No network, timeout, 5xx | Photo stays in the queue; "Chưa tải được: ảnh được giữ lại và sẽ tự tải khi có mạng"; go to the next student |
| Refused (400, 409…) | Server message; stay on step 2 with the photo, as on the web |

5. After moving on: banner "Vừa lưu ảnh cho {previous}" with "Thêm trang", which returns to that student. No student left: back to the list.
6. "Học sinh tiếp theo" skips. "Vắng" / "Bỏ đánh vắng" (disabled when there are photos); marking absent moves on.
7. Uploaded photos: page number, "Chuyển sang học sinh khác" (sheet "Gắn nhầm học sinh? Chuyển ảnh sang em khác", searchable, "Chuyển" → "Đã chuyển ảnh"), "Xoá ảnh" ("Xoá ảnh này?" → "Đã xoá ảnh"). Tap a photo to enlarge it.
8. `QUEUED` / `PROCESSING`: photo, move and delete disabled, info banner. `ABSENT`: photo buttons disabled.
9. Unreadable photo: "Không đọc được ảnh. Chụp lại giúp mình nhé". No camera app: "Máy không có ứng dụng chụp ảnh". Changing student replaces the route, so Back returns to the list.

## 9. Quản lý lớp học

Web: [ClassListPage](../apps/web/src/views/classes/ClassListPage.tsx). Search, teacher filter (`CLS.AD` or `USER.AD`), status ("Tất cả trạng thái", "Đang hoạt động", "Đã kết thúc"), "Có lịch học hôm nay" toggle. Compact: search, then one row of scrolling filters. Wide: one row.

Card: name; "{code} · {teacher}" or "Chưa có giáo viên", schedule on a second line; tags status and "N học sinh". `CLS.AD`: "Thêm lớp học"; card menu "Lưu trữ lớp" / "Mở lại lớp" with the web's confirmation.

Form "Thêm lớp học" / "Sửa lớp": Mã lớp (upper-case, optional, unique), Tên lớp (required), Giáo viên, Thứ học trong tuần, Giờ học. Saving a new class opens it.

Built (phase 4): the card menu confirms "Lưu trữ lớp {name}?" with the web's text, then "Đã lưu trữ lớp {name}"; "Mở lại lớp" needs no confirmation. The list reloads after any change saved elsewhere (a form, Lớp).

## 10. Lớp

Web: [ClassDetailPage](../apps/web/src/views/classes/ClassDetailPage.tsx). Title: class; subtitle: teacher, schedule, status. Menu (`CLS.AD`): Sửa, Lưu trữ / Mở lại. Tabs (scrollable; opens on **Học sinh**):

| Tab | Content |
| --- | --- |
| Chung | The ten facts of the web, in two columns when wide |
| Học sinh | Search "Tìm học sinh (tên, mã)"; "Hiển thị học sinh đã nghỉ / đã chuyển lớp" with "Đã nghỉ (N)". Row: name, code, tag "Đã nghỉ"; tapping expands birth date, parent phone, joined date. `CLS.AD`: "Thêm học sinh vào lớp", "Nhập từ Excel"; row menu Sửa, Chuyển lớp, Rời lớp (web confirmations) |
| Lịch học | Weekly schedule card (days in two columns, hours, "Lưu lịch", unsaved banner); "Tạo buổi theo lịch", "Cập nhật buổi tương lai theo lịch", "Thêm buổi học" with date; order "Gần nhất trước" / "Theo số buổi"; session cards as on the web; menu Điểm danh buổi này, Xoá buổi |
| Theo dõi | Tiles Sĩ số, Số buổi đã học, Buổi đã điểm danh; "Mở sổ điểm" |
| Kiểm tra | `EXAM.AD`: "Tạo bài kiểm tra". Cards: title; date · category · tối đa; tags Đã chấm, Nhập điểm tay, Đang mở / Đã lưu trữ |

Student form: Họ và tên (required), Mã HS ("Để trống thì hệ thống tự tạo"), Ngày sinh, SĐT phụ huynh (10 digits starting with 0).

Built (phase 4), with these choices:

- The Học sinh tab needs `VIEW_STUDENTS` (`CLS.AD`, `EXAM.AD`, `GRD.USER`, `RPT.AD`, `RPT.USER`), the roles the server lets read the list. Without it (an `ATT.USER`-only teacher) the tab is hidden, Lớp opens on **Lịch học**, and Sĩ số comes from the class.
- "Nhập từ Excel" (phase 6) sits beside "Thêm học sinh vào lớp" for `CLS.AD`. "Mở sổ điểm" on Theo dõi opens Sổ điểm (phase 5).
- The menu's Lưu trữ / Mở lại asks the web's question ("Lưu trữ lớp? Lớp sẽ ẩn khỏi danh sách, điểm vẫn giữ.", "Mở lại lớp này?") and then shows "Đã cập nhật".
- "Chuyển lớp" opens a sheet of the other classes with "Điểm ở lớp cũ vẫn được giữ." and "Chuyển"; a refusal keeps the sheet open.
- Lịch học: the weekly card keeps an unsaved draft through rotation and process death; it starts again when the saved schedule changes. "Tạo buổi theo lịch" and "Cập nhật buổi tương lai theo lịch" need a saved schedule. Sessions load 15 at a time as the list nears its end; changing the order starts again at 15. Session cards: "Buổi N", tags "Hôm nay" / "Buổi tới", "Dự kiến" / "Đã học", "Điểm danh x/y" or "Chưa điểm danh", and one tag per linked exam.
- Kiểm tra: cards have a "Sửa bài kiểm tra" menu for `EXAM.AD`.
- The forms (class, student, exam) are routes: full screen on compact, a dialog of at most 560dp when wider. The bottom bar is hidden on them and on Buổi học.

**Nhập từ Excel** (students and answer keys; web [ImportModal](../apps/web/src/components/ImportModal.tsx)): full screen, steps down the page: required format, "Tải file mẫu", "Tạo prompt cho chatbot" (copy or share), choose `.xlsx`/`.csv` → preview: counts, file errors, rows with errors first → "Lưu N dòng" only when the whole file is valid.

Built (phase 6), `ImportRoute(type, targetId)`:

```text
Compact                                Medium / Expanded: the same in a 560dp dialog
┌──────────────────────────────┐
│ ✕  Nhập từ Excel: Học sinh [Lưu 12 dòng]
│ ┌ File cần đúng định dạng sau ┐
│ │ ┌ Họ tên          (Bắt buộc)│
│ │ │ Định dạng  Chữ            │
│ │ │ Ví dụ      Nguyễn An · …  │
│ │ • rules…                    │
│ │ (Tải file mẫu)(Tạo prompt…) │
│ ┌ ( Chọn file .xlsx / .csv )  ┐
│ │ Đã chọn: lop.xlsx. Chọn …   │
│ (Tổng 12 dòng)(Hợp lệ 11)(Lỗi 1)
│ ▲ Còn dòng lỗi nên chưa lưu…  │
│ ┌ Dòng 3   errors in red     ┐
│ ┌ Dòng 2          (Cập nhật) ┐
└──────────────────────────────┘
```

- The format comes from `GET import-specs/{type}?classId|examId`: one card per column (Cột, Bắt buộc, Định dạng, Ví dụ), then the rules. "Tải file mẫu" saves `import-specs/{type}/template` with the "save to" picker, then "Chia sẻ".
- "Tạo prompt cho chatbot": a bottom sheet "Lời nhắn cho chatbot" with the web's text, the privacy note as a warning, the prompt in monospace (selectable), "Sao chép", "Chia sẻ", "Đóng".
- "Chọn file .xlsx / .csv" opens the system picker; the file is sent with `dryRun=true`, streamed from its `content://` address under its real name. A progress bar "Đang kiểm tra file" shows meanwhile.
- Preview: tags Tổng, Hợp lệ, Lỗi, Tạo mới (students only), Cập nhật; "File chưa đúng định dạng" with its list; "Còn dòng lỗi…" or "File hợp lệ. Bấm Lưu để lưu."; for answer keys "Dò lại với đáp án giấy trước khi lưu"; rows as cards, errors first, 50 at a time.
- "Lưu N dòng" is enabled only when the server says `canSave`. Saved: "Đã lưu N dòng", the screen closes and the list behind reloads. Still refused: the new preview and "File còn lỗi, chưa lưu dòng nào".
- The chosen file and the preview stay through rotation; after process death the file is checked again, or forgotten quietly if it can no longer be read. A file too large shows the server's refusal.

## 11. Buổi học

Web: [SessionPage](../apps/web/src/views/classes/SessionPage.tsx), phone version.

```text
Compact                              Medium / Expanded: two student columns,
┌──────────────────────────┐         save bar across the bottom
│ ← Buổi 12 — 24/11/2026   │
│ Sĩ số 28 Có mặt 20 Vắng 1 Chưa 7   │
│ [ Tìm tên hoặc mã …    ] │
│ □ Còn lại: Có mặt        │
│ □ Còn lại: Đã làm bài tập│
│ Nguyễn Văn An      HS001 │
│ (C Có mặt)(V Vắng)(M Học bù)       │
│ (D Làm)(ND Không làm)    │
│ Unit 5 Test       8.5/10 │
├──────────────────────────┤
│ 3 học sinh có thay đổi … (Bỏ thay đổi)(Lưu)
└──────────────────────────┘
```

Codes, labels and colors come from `gradebook-template` (those above are examples). Tapping the selected code clears it. Edited rows are marked with a 3dp `primary` line and the text "Đã sửa" for TalkBack; the web uses the same line. "Lưu" sends only changes → "Đã lưu N học sinh". Counts update at once. Exam tags open the exam. View only without `EDIT_SESSIONS`.

Built (phase 4): edits, "Còn lại" boxes and the search live in the saved state, so rotation and process death keep them. "Lưu" with nothing changed says "Không có thay đổi để lưu". After saving, the session reloads before the edits clear. Exam scores show "{score}/{max}", or "Đang chấm" while grading. View only: no "Còn lại" boxes and no save bar. Exams open from here on their own route, so Back returns to Buổi học.

## 12. Sổ điểm

Web: [GradebookPage](../apps/web/src/views/gradebook/GradebookPage.tsx). A table in both orientations, as on the web's phone layout; landscape shows more columns.

- Period "Cả khoá" / "Theo tháng" + month. The name column and header row stay fixed; the rest scrolls both ways. Cell and header colors, values, averages and ranks come from the server.
- Cells at least 48 × 44dp. Tap (editable, student in class) → sheet titled "{student} · {column}":

| Column | Sheet |
| --- | --- |
| Điểm danh, Bài tập | Code buttons, "Xoá" |
| Manual score | Number 0–max, step 0.25, "Lưu", "Vắng", "Xoá điểm" |
| AI score | No sheet: opens Duyệt bài. "*" means waiting for review |

- The sheet has previous/next student arrows, so a column can be filled without closing it (the touch equivalent of the web's arrow keys).
- Session header menu: "Học sinh chưa điểm danh: {code}", "Xoá buổi học" (web confirmation). Score header opens the exam.
- Menu: "Thêm buổi học" (Ngày học, Ghi chú), "Thêm cột điểm" (manual exam form), "Xuất Excel". Legend text below the table.
- TalkBack: each cell reads student, column, value.

Built (phase 5), with these choices:

- Opens from Lớp → Theo dõi → "Mở sổ điểm" and from a manual exam's "Nhập điểm trong sổ điểm". The bottom bar is hidden.
- On a phone only Họ tên stays fixed; on a wider window every column up to Họ tên. Rows load lazily; all rows share one horizontal scroll.
- "Theo tháng" starts on this month; the month field opens a dialog with year arrows and twelve "Tháng N" chips. Period, open sheet and typed score survive rotation and process death.
- A code shows in the cell at once, then the gradebook reloads; a refusal shows the server's words and reloads. A score is sent with `PUT exams/{id}/scores/{studentId}`; "Lưu" with an empty field clears it, as on the web. Out-of-range numbers are brought into range with at most 2 decimals.
- The sheet stays open after each change. The arrows skip students who left the class.
- "Thêm cột điểm" opens the manual exam form; in a past month its date starts on the first day of that month. After saving it returns to Sổ điểm.
- An account without `EDIT_SESSIONS` sees the table, the legend and "Xuất Excel" only; tapping a cell does nothing except on an AI score with a result.

## 13. Danh sách bài kiểm tra

Web: [ExamListPage](../apps/web/src/views/exams/ExamListPage.tsx). Opened from the Tổng quan tile. Search, class, status (Đang mở / Đã lưu trữ). Card: title; class · date · N câu; tags "Đã chấm x/y", "N cần duyệt", key status. "Tạo bài kiểm tra" (`EXAM.AD`).

Exam form ([ExamFormModal](../apps/web/src/views/exams/ExamFormModal.tsx)): Lớp (hidden when known), Tên bài kiểm tra, Ngày kiểm tra, Điểm tối đa (1–1000), Buổi học, Loại bài (trọng số). Date and session follow each other as on the web. Editing an AI exam adds Số câu and Bộ lựa chọn (locked once graded). Without `EXAM.AD`, only manual exams can be created.

Built (phase 4): a new exam starts on today, links today's session if there is one, and takes the first Loại bài. Session options read "Buổi 12 · T3 24/11/2026", nearest to today first (the later one on a tie), after "Không gắn buổi học". Out-of-range numbers are brought into range on "Lưu", as antd's InputNumber does. "Lưu" on a new exam opens it ("Đã tạo bài kiểm tra"); on an edit it returns ("Đã lưu").

## 14. Bài kiểm tra

Web: [ExamDetailPage](../apps/web/src/views/exams/ExamDetailPage.tsx). Title "Chấm bằng ảnh" or "Nhập điểm"; subtitle: exam, date, max, weight, session link. Menu: Xuất Excel (`VIEW_REPORT`, AI), Sửa thông tin bài, Mở bảng điểm, Lưu trữ bài / Mở lại bài.

Built (phase 4): the menu "Cài đặt" holds Sửa thông tin bài and Lưu trữ bài / Mở lại bài, for `EXAM.AD`, or `ATT.USER` on a manual exam (as the web). Xuất Excel and Mở bảng điểm come with phase 5.

Built (phase 5): an Excel icon in the top bar (`VIEW_REPORT`, AI exam) saves Bảng điểm, with a progress bar while it downloads. "Mở bảng điểm" is in Cài đặt with `VIEW_REPORT`, as on the web (see the known gap in WEB-PARITY.md). The Thống kê câu sai tab shows only with `VIEW_REPORT`. A manual exam shows "Nhập điểm trong sổ điểm" above the hint.

Built (phase 6): the Đáp án tab shows with `EXAM.AD` or `GRD.USER` (the server refuses the keys to others); Back asks first while it has unsaved edits.

Tabs, AI exam: **Bài làm (x/y)**, **Đáp án**, **Thống kê câu sai**. Manual exam: **Điểm**, **Thông tin**.

```text
Bài làm, compact                      Medium / Expanded
┌──────────────────────────┐         ┌───────────────┬──────────────┐
│ ←  Chấm bằng ảnh      ⋮  │         │▓ grading      │ [search] [▾] │
│ (Bài làm)(Đáp án)(Thống kê)        │▓ ●●●●●●○○○    │ ┌ row ┐      │
│▓ Đã chấm 18/28 bài       │         │▓ (Chấm 12 …)  │ ┌ row ┐      │
│▓ ●●●●●●●●●○○○○○          │         ├───────────────┤ ┌ row ┐      │
│▓ ( Chấm 12 bài mới )     │         │ tiles         │              │
│ (Chấm lại tất cả)        │         │ actions       │              │
│ [tiles…]                 │         └───────────────┴──────────────┘
│ (Tải cả xấp ảnh)(Duyệt (3))
│ [search][Tất cả ▾][Theo tên ▾]
│ ┌ An   8.5 Giỏi (Đã chấm) ⋮
└──────────────────────────┘
```

- **Grading** block: idle "Đã chấm x/y bài"; running "Đang chấm {done}/{total} bài…" with bubbles, buttons disabled. Buttons need `GRD.USER` and an open exam: accent "Chấm N bài mới" (0: "Chấm bài mới", disabled, "Không có bài mới cần chấm"); "Chấm lại tất cả" when anything is graded, confirm "Chấm lại N bài?" with the web's text. Start: "Đã đưa N bài vào hàng đợi chấm". Finished: banner "Lượt chấm gần nhất: …" (warning if any failed). Progress every 2 s.
- **Tiles** as [SubmissionStats](../apps/web/src/views/exams/SubmissionStats.tsx): Có ảnh, Chờ chấm, Đang chấm, Cần duyệt, Đã chấm, Lỗi (if any), Vắng, Điểm TB, Cao / thấp. Compact: a horizontally scrolling row. Average has two decimals, as on the web.
- "Tải cả xấp ảnh" → Chụp bài for this exam; "Duyệt (N)" → Bài cần duyệt. "Làm mới" is pull to refresh.
- Search ignores accents; status filter with counts (only statuses present); sort Theo tên (A–Z), Điểm cao → thấp, Điểm thấp → cao.
- Row: name, "Đã rời lớp", "Tên trên bài khác", code, attendance tag when linked to a session, status, score + rating, "Đúng a/b", "N câu cần duyệt" or "Duyệt: {user}", "Đã vào" / "Chờ duyệt". Tap opens Duyệt bài when there is a result.
- Row menu: Chụp bài, Xem bài đã chấm, Sửa kết quả chấm, Đánh vắng / Bỏ đánh vắng, Xoá ảnh bài làm, with the web's conditions and confirmations.
- **Thống kê câu sai**: questions with the most errors first: Câu, Đáp án, Đúng / đã làm, % đúng (bar plus number, red below 50 %), Sai nhiều nhất; grouped by version code.
- **Manual:** "Nhập điểm trong sổ điểm" → Sổ điểm, rows with scores; Thông tin: Cách chấm, Thang điểm.

## 15. Đáp án

Web: [AnswerKeyPanel](../apps/web/src/views/exams/AnswerKeyPanel.tsx). 1 column compact, 2 medium, 3 expanded; grouped by exam part, or "Part N · câu a–b" of 20.

- Version selector: "Mã đề chung", "Mã đề X", "+ Thêm mã đề mới". Delete asks first. Switching with unsaved edits asks first.
- Choice question: answer **bubbles** A–D/E (30dp circles inside 48dp targets), tap to fill; "Cho phép nhiều đáp án đúng". "Điền từ" switches to text: one field per accepted spelling, "+ đáp án đúng khác", "đổi sang A–D". Missing question numbers are red and listed on save.
- "Dán nhanh đáp án" with "Điền". Sticky save bar: "đã điền x/y", "Có thay đổi chưa lưu", "Lưu đáp án"; results as on the web (rescored, needs regrade). Saved points per question are kept.
- Menu: Soạn đáp án bằng AI, Nhập từ Excel, Soạn bằng ExamDSL. View only without `EXAM.AD`.

**Soạn đáp án bằng AI** ([AiAnswerModal](../apps/web/src/views/exams/AiAnswerModal.tsx)): full screen, three steps: Tải Excel mẫu (save or share) · Sao chép prompt · Chọn file Excel AI trả về, or paste tables and "Đọc bảng đã dán". Then preview (errors, warnings, parts, keys) → "Lưu đáp án" with the web's confirmation when papers are graded.

Built (phase 6):

```text
Đáp án, compact                         Expanded (3 columns)
┌──────────────────────────────┐       ┌─────────────────────────────────────────┐
│ 40 câu · lựa chọn A, B, C, D │       │ 40 câu · … · đã điền 38/40               │
│ [Mã đề 101            ▾]     │       │ [Mã đề 101 ▾] (Xoá…)(Soạn bằng AI)(Excel)│
│ (Xoá đáp án mã đề này)       │       │ Part 1 · câu 1–20                        │
│ (Soạn đáp án bằng AI)(Excel) │       │ 1. Ⓐ B C D   2. A Ⓑ C D   3. A B Ⓒ D    │
│ Dán nhanh đáp án  [Cho phép…]│       │ …                                        │
│ Part 1 · câu 1–20            │       ├─────────────────────────────────────────┤
│ 1.  Ⓐ  B  C  D   Điền từ     │       │ Có thay đổi chưa lưu      (Lưu đáp án)   │
│ 2.  [eight hours        ]    │       └─────────────────────────────────────────┘
│     + đáp án đúng khác · đổi sang A–D
├──────────────────────────────┤
│ Đã điền 38/40 câu (Lưu đáp án)
└──────────────────────────────┘
```

- Header: "{N} câu · lựa chọn A, B, C, D · thang điểm {max}" and, for editors, " · đã điền x/y". The selector "Mã đề" shows for editors or when there are several versions: "Mã đề chung" (when it exists or nothing does), "Mã đề X", "+ Thêm mã đề mới", which adds the field "Mã đề mới" ("Ví dụ 101"). "Xoá đáp án mã đề này" asks "Xoá đáp án mã đề này?"; then the next version shows. Changing version with unsaved edits asks "Còn thay đổi chưa lưu" with "Đổi mã đề" / "Ở lại".
- Groups: the exam's parts when they end at the last question ("{name} · câu a–b · Trắc nghiệm/Điền từ · N điểm", numbers as on paper), otherwise "Part N · câu a–b" of 20. A lazy grid of 1, 2 or 3 columns.
- Choice: `AnswerBubbles`; a tap replaces the answer, or adds to it with "Cho phép nhiều đáp án đúng" on; "Điền từ" makes it a text question. Text: one field per accepted spelling, ✕ on the extra ones, "+ đáp án đúng khác", "đổi sang A–D". An empty question's number is red and read "Câu N, chưa có đáp án".
- "Dán nhanh đáp án" opens a field with "Điền" and the web's hint: "Đã điền N câu", or the web's warning when nothing is read.
- Save bar (editors): "Có thay đổi chưa lưu" or "Đã điền x/y câu", "Lưu đáp án" (also enabled for a new version without edits). Before sending: "Còn thiếu câu: 1, 2…" (15, then "…"), a code of `^[A-Z0-9-]{1,10}$` ("Mã đề gồm chữ, số, tối đa 10 ký tự"), "Mã đề X đã có. Chọn mã đề này trong danh sách để sửa". Results: "Đã lưu đáp án và chấm lại N bài", or the long warning when papers need regrading. Saved points per question go back unchanged. Then the exam, its papers, Thống kê câu sai, Sổ điểm and the class reload.
- "Soạn đáp án bằng AI", "Nhập từ Excel" (answer keys) and "Soạn bằng ExamDSL" sit above the grid for `EXAM.AD`. Without `EXAM.AD` the tab only shows.
- The draft, version, typed code and paste box live in `SavedStateHandle`. Back with unsaved edits asks "Rời trang" / "Ở lại"; a bottom tab keeps the draft. A draft stays through a reload as long as the saved key it was edited from is unchanged; keys saved by AI or import replace it.

Soạn đáp án bằng AI, `AiAnswerRoute(examId)`: full screen on a phone, a 560dp dialog when wider, "Lưu đáp án" in the bar. Steps 1–3 as the web, with "Chia sẻ" beside "Sao chép prompt" and a read-only prompt box. The preview: errors ("Chưa lưu được…") and warnings ("Lưu ý"); tags Điểm tối đa, trang ảnh / học sinh, sheet type, Lựa chọn, N câu, mã đề, "Số câu đổi từ X thành Y"; one card per part (Phần, Loại, Câu trên giấy, Câu hệ thống, Điểm phần, Ghi chú); per version an expandable "Đáp án mã đề X (N câu) — dò lại với đáp án giấy" with "q-A" or "q-[a/b/c…]". "Bỏ kết quả này"; "Lưu đáp án" asks "Thay đáp án hiện tại và chấm lại N bài đã chấm?" when papers are graded, then shows the result and returns to Đáp án.

## 16. Soạn đề bằng ExamDSL

Web: [ExamDslPage](../apps/web/src/views/exams/ExamDslPage.tsx). Compact: tabs Mã nguồn · Tổng quan · Đáp án · Mô phỏng duyệt · JSON. Expanded and phone landscape: source left, other tabs right.

Editor: Consolas-like monospace 14sp, line numbers, syntax colors, wavy underline for errors, horizontal scroll, no autocorrect. Checks 300 ms after typing; problem list jumps to the line. Tags "N lỗi" / "Hợp lệ" / "Chưa lưu". AI prompt section, "Tải file .exam", "Cập nhật cả mẫu bảng điểm" (`SYS.AD`), "Lưu vào bài kiểm tra" with the web's confirmation list. Compiler unreachable: warning banner "Chưa gọi được trình biên dịch ExamDSL", saving disabled. Manual exam: the web's info text.

Built (phase 8), `ExamDslRoute(examId)`, a focused task (no bottom bar, no Trợ lý AI button):

```text
Phone, portrait                          Landscape or wide
┌──────────────────────────────┐        ┌──────────────────────────────────────────────┐
│ ← Soạn đề bằng ExamDSL    ⤓  │        │ ← Soạn đề bằng ExamDSL                     ⤓  │
│   Unit 5 Test · Lớp 6A       │        │ [Hợp lệ] [Chưa lưu]   ✦ Soạn bằng AI (…)   +  │
│ [1 lỗi] [Chưa lưu]           │        │ ┌ Mã nguồn ─────────────┐ Tổng quan│Đáp án│… │
│ ✦ Soạn bằng AI (Gemini…)  +  │        │ │ 1 exam "Unit 5" {     │ Unit 5 Test        │
│ Mã nguồn│Tổng quan│Đáp án│…  │        │ │ 2   questions 40      │ Bộ lựa chọn A B C D│
│  1 exam "Unit 5 Test" {      │        │ │ 3   optons A B        │ Số câu 40 · Mã đề 1│
│  2   questions 40            │        │ └───────────────────────┘ …                  │
│  3   optons A B C D          │        │ ☐ Cập nhật cả mẫu bảng điểm                   │
│      ~~~~~~                  │        ├──────────────────────────────────────────────┤
│ ● Không mong đợi 'optons' ·  │        │ Có thay đổi chưa lưu   (Lưu vào bài kiểm tra) │
│   pha cú pháp · 3:3          │        └──────────────────────────────────────────────┘
├──────────────────────────────┤
│ Có thay đổi chưa lưu  (Lưu…) │
└──────────────────────────────┘
```

- Opens with the source saved on the exam, else one built from the app's keys, else the starting file, as the web's `dslSource.ts`. The text, the source as opened and the template box live in `SavedStateHandle`.
- `CodeEditor`: each edit is sent to the compiler 300 ms after typing stops; a newer check cancels the older. Tags: "Đang kiểm tra…", "N lỗi", "Hợp lệ · N cảnh báo", "Hợp lệ", and "Chưa lưu" while the text differs from the saved source. The problem list ("Không có lỗi" when empty) shows "message · pha … · line:column"; a tap selects the problem and scrolls to its line.
- The AI section opens at first for an exam without keys (closed on a short landscape window): "Sao chép prompt", "Chia sẻ", the web's hint and the read-only prompt.
- Tabs: Tổng quan (title, options and versions, Số câu, Mã đề, Thang điểm, Luật duyệt, the parts as cards with "Cộng", score bands with the file's colors, rules), Đáp án (a version menu and one cell per question: "Câu N", points, answers joined by " hoặc " or " / "), Mô phỏng duyệt (the graded papers are read when the tab opens; "Chạy trên N bài đã chấm" runs the file's rules on all of them, nothing is written; tiles and one card per paper), JSON gửi app (a menu of the four parts, monospace). Without a valid file: "Sửa hết lỗi để xem phần này".
- "Lưu vào bài kiểm tra" compiles once more, then asks "Lưu đề vào bài kiểm tra?" with the web's notes (papers to regrade, versions removed, the shared report template) when there are any. Writes in the web's order: PATCH the exam, PUT each key, DELETE removed versions, PUT the report template (only with "Cập nhật cả mẫu bảng điểm", `SYS.AD`), PUT the source. A refusal stops the rest and shows the server's message. Then "Đã lưu đề: N câu, M mã đề", and the exam, Đáp án and Bài làm reload.
- "Tải file .exam" (top bar) saves `{title}.exam` through the "save to" picker, then offers Chia sẻ.
- Back with an edited text asks "Rời trang" / "Ở lại".
- The compiler's address: `BuildConfig.DSL_URL`, from `missngoc.dslUrl` in `local.properties`, else the API address with `/api/v1/` replaced by `/dsl/api/`. It is called without the sign-in token, as the web does.

## 17. Bài cần duyệt

Web: [ReviewQueuePage](../apps/web/src/views/review/ReviewQueuePage.tsx). "Bắt đầu duyệt (N bài)" then cards: name, "N câu không chắc", "Tên trên bài khác", "Thiếu mã đề?". Done: "Không còn bài nào cần duyệt" with "Mở bảng điểm" (only with `VIEW_REPORT`).

Built (phase 5): "Mở bảng điểm" opens Bảng điểm of this exam.

## 18. Duyệt bài

Web: [SubmissionReviewPage](../apps/web/src/views/review/SubmissionReviewPage.tsx).

```text
Compact                              Medium / Expanded (and phone landscape)
┌──────────────────────────┐         ┌──────────────┬───────────────┐
│ ←  Nguyễn Văn An         │         │  photo       │ Mã đề ▾       │
│ (Cần duyệt)(8.5 · 34/40) │         │  zoom, pan   │ ☑ Chỉ câu cần…│
│ ┌ photo, zoom and pan  ┐ │         │  (Trang 1|2) │ ┌──┐┌──┐┌──┐  │
│ │  (Trang 1)(Trang 2)  │ │         │              │ │ 7││12││18│  │
│ └──────────────────────┘ │         │              │ └──┘└──┘└──┘  │
│ Mã đề ▾ Chỉ câu cần duyệt│         └──────────────┴───────────────┘
│ ┌──┐┌──┐┌──┐┌──┐         │          (Bỏ qua)        (Duyệt xong)
│ │ 7││12││18││ … │        │
├──────────────────────────┤
│ (Bỏ qua)   (Duyệt xong)  │
└──────────────────────────┘
```

- Compact: photo about 40 % of the height and pinned, so photo and cells are visible together; a drag handle changes the split.
- Cell: "Câu N", answer, right/wrong icon, "Đúng: X" when wrong, "Không chắc" / "Nhiều đáp án" / "Bỏ trống" · "đã duyệt". Uncertain cells: `uncertainBg` with `uncertainBorder` and an icon.
- Tap (`GRD.USER`) → sheet: "Câu 7: AI đọc B (Không chắc) · Đáp án: C"; large choice buttons plus "–", or the text field "Chữ học sinh viết" with the web's hint. One tap saves and closes. 412 → conflict message and reload.
- Version code selector when there are several; warnings for a name mismatch and an unread version code, as on the web.
- "Chỉ câu cần duyệt" is on by default when there are any. "Duyệt xong" → "Đã duyệt bài của {name}" → next paper, or "Đã duyệt hết bài cần duyệt". "Bỏ qua" → next.
- View only without `GRD.USER`.

## 19. Bảng điểm

Web: [ReportPage](../apps/web/src/views/report/ReportPage.tsx). Summary: Đã chấm, Điểm trung bình, Cao nhất, Thấp nhất, Cần duyệt, Vắng. Tabs Bảng điểm, Thống kê câu sai. Compact: student cards with server colors, score and rank. Wide: the full table with fixed first columns. Tap → Duyệt bài (`GRD.USER`). "Chấm bằng ảnh", "Xuất Excel" (save or share).

Built (phase 5), with these choices:

- Cần duyệt and Vắng tiles show only above 0; with papers to review a yellow note explains the yellow rows.
- A row opens Duyệt bài only when the paper is graded or waiting for review and the account has `GRD.USER`.
- "Chấm bằng ảnh" goes back when Bảng điểm was opened from the exam, otherwise opens the exam.
- Thống kê câu sai (also a tab on Bài kiểm tra): one card per question, most missed first, unanswered last; "Câu N", "Đáp án", "Đúng / đã làm", a bar with "N% đúng" (red below 50%), "Sai nhiều nhất". With several version codes, a title "Mã đề X · N bài" above each group. Cards sit in columns of at least 300dp.
- "Xuất Excel" (here and on Sổ điểm): `format=xlsx` streamed to the app's cache under the server's file name, then the Android "save to" picker, then "Đã lưu {file}" with "Chia sẻ".

## 20. Góp ý & báo lỗi

Web: [FeedbackPage](../apps/web/src/views/support/FeedbackPage.tsx), [support/](../apps/web/src/views/support/). Tabs Góp ý của tôi (dot) / Cả trung tâm; search, status, type. Card: unread dot, title, author and time, tags. Detail: text, photos (enlarge), replies, reply box, status selector (`SYS.AD`). Form "Gửi góp ý / báo lỗi": Loại, Tiêu đề (3–200), Nội dung (5–5,000), up to 5 photos; a failed photo does not lose the feedback. Wide: list and detail side by side.

Built (phase 7):

```text
Góp ý & báo lỗi, compact               Expanded
┌──────────────────────────────┐       ┌───────────────────┬─────────────────────┐
│ Góp ý & báo lỗi   (Thêm mới) │       │ (Góp ý của tôi ●) │ Lỗi ảnh             │
│ (Góp ý của tôi ●)(Cả trung tâm)      │ [Tìm…]            │ Báo lỗi · Mới       │
│ [Tìm tiêu đề, nội dung…]     │       │ ● Lỗi ảnh       › │ text, photos        │
│ [Trạng thái ▾] [Loại ▾]      │       │   Góp ý màu     › │ replies             │
│ ● Lỗi ảnh                    │       │                   │ [Viết phản hồi…]    │
│ Lan · 07/12/2026 09:30       │       │                   │ (Gửi)               │
│ [Báo lỗi] [Mới]              │       └───────────────────┴─────────────────────┘
└──────────────────────────────┘
```

- `FeedbackRoute` in the Tài khoản graph. "Cả trung tâm" for `SYS.AD` only. Search on the keyboard's search key; status and type filters; "Xoá bộ lọc". 20 per page, "Xem thêm". Empty texts as the web, by tab and filter.
- Card: "●" before an unread title, author, date and time (`dd/MM/yyyy HH:mm`), type and status tags in the web's colors.
- Details (`FeedbackDetailRoute`, or the right pane when wide): type, status, author, time, text, photos (tap to enlarge in `PhotoViewer`), replies with the tag "Quản trị" on replies from someone other than the author. Reply box "Viết phản hồi…" (admin) or "Trả lời thêm…" when `canReply`. Status selector for `SYS.AD`.
- Form `FeedbackFormRoute` "Gửi góp ý / báo lỗi": Loại, Tiêu đề (3–200), Nội dung (5–5,000), "Thêm ảnh" with the photo picker, up to 5, each removable. "Gửi" sends the feedback, then each photo. A refused photo keeps the feedback: "Đã gửi góp ý, nhưng N ảnh không tải lên được: {server reason}". The new feedback opens.

## 21. Trợ lý AI

Web: [AssistantFab](../apps/web/src/components/AssistantFab.tsx). Compact: full screen. Wide: 440dp side sheet. Welcome: orb, four suggestions, greeting by time of day, "Mình giúp gì được cho bạn?". Messages, "Đang trả lời…", "Trò chuyện mới", up to 2,000 characters; the last 20 messages are sent. Paused: warning banner and input disabled. The chat is kept only while the app is open, as on the web.

Built (phase 7): an overlay of the shell, not a route, so the screen behind keeps its state. Back or the scrim closes it. The chat lives in an activity-scoped view model: it survives rotation and tab changes and is cleared when another account signs in. Welcome: `AssistantOrb`, `TypedText` greeting ("Chào buổi sáng/chiều/tối, {name}!") and question at the web's speed (34 ms a character, after 1.1 s); with animations removed both show whole. The four suggestions as chips. Answers show whole, as on the web. A failed answer shows the server's message and reads `assistant/status` again. The input "Câu hỏi cho Trợ lý AI" keeps "Gửi" disabled while empty, over 2,000 characters or while waiting.

## 22. Quản trị

| Screen | Content (texts as on the web) |
| --- | --- |
| Quản lý nhân sự | Search; cards: name ("Bạn"), username, role, status, last login; menu Sửa, Đặt lại mật khẩu, Khoá / Mở khoá (not for yourself). Forms Cấp tài khoản, Sửa, Đặt lại: "Tạo ngẫu nhiên", "Sao chép"; then a dialog with the login details to copy |
| Vai trò và quyền | Cards: name, "Mặc định", description, permissions, account count; Sửa quyền / Xem (ADMIN), Xoá vai trò. Full-screen matrix by group; Tạo vai trò (`A–Z0–9_`) |
| Trợ lý AI | Tabs Sử dụng & chi phí (month, state, budget bar, tiles, by person, feature, day) and Cài đặt (switch, budget, "Kiểm tra kết nối") |
| Mẫu bảng điểm | Title, columns, switches, colors, score bands; live preview; "Lưu" |
| Sổ điểm và hệ số | Loại bài (each change saves at once), titles and colors, low-score rule, attendance and homework codes; "Lưu mẫu sổ điểm" |
| Nhật ký thao tác | Filter; cards: time, person, action, object; expand for before and after |

Web: [UsersPage](../apps/web/src/views/admin/UsersPage.tsx), [RolesPage](../apps/web/src/views/admin/RolesPage.tsx), [AiAssistantPage](../apps/web/src/views/admin/AiAssistantPage.tsx), [ReportTemplatePage](../apps/web/src/views/admin/ReportTemplatePage.tsx), [GradebookSettingsPage](../apps/web/src/views/admin/GradebookSettingsPage.tsx), [AuditLogsPage](../apps/web/src/views/admin/AuditLogsPage.tsx).

Built (phase 7) for Quản lý nhân sự and Vai trò và quyền:

- **Quản lý nhân sự** (`UsersRoute`, also the Nhân sự tab): "Cấp tài khoản" in the top bar. Search (300 ms after typing). Card: name and "Bạn", username, role tag (ADMIN in blue), status tag "Hoạt động" / "Chưa đổi mật khẩu tạm" / "Đã khoá", last login; "⋮" "Thao tác với {username}": Sửa, Đặt lại mật khẩu, Khoá (asks first) / Mở khoá; none of these locks yourself.
- `UserFormRoute(mode)`: Cấp tài khoản (Tên đăng nhập, Họ tên, Vai trò, Mật khẩu tạm), Sửa (Họ tên, Vai trò), Đặt lại mật khẩu. "Tạo ngẫu nhiên" makes 10 characters with `SecureRandom`. The password stays in the view model only, never in `SavedStateHandle`. After saving, `SecureDialog` shows the login details with "Sao chép". Editing yourself reloads your permissions.
- **Vai trò và quyền** (`RolesRoute`): "Tạo vai trò". Card: name, "Mặc định", description, permission chips (code; name on long press), "N tài khoản"; Sửa quyền, or Xem for ADMIN; "Xoá vai trò" asks first, not for "Mặc định" roles; the server refuses a role still in use.
- `RoleRoute(id)` / `RoleFormRoute`: `FormScaffold` with Tên vai trò (`A–Z0–9_`, create only), Mô tả, then one card per permission group with "CODE — tên quyền" checkboxes. ADMIN is read only. Back with changes asks "Rời trang" / "Ở lại". Saving a role you hold reloads your permissions.

Built (phase 8), all `SYS.AD`, opened from Tài khoản:

- **Trợ lý AI** (`AiAdminRoute`): subtitle "Theo dõi lượt dùng AI và chi phí của trung tâm, đặt ngân sách mỗi tháng." Tab Sử dụng & chi phí: "Tháng này" / "Tháng trước" chips (as the web's segmented control), state tag (AI đang bật / tắt / Đã tạm dừng), "Đã dùng tháng …" with the amount over the budget or "không giới hạn", percent and bar (red from 100 %), the web's note, tiles Câu hỏi trợ lý AI · Người đã dùng · Lỗi, cards Theo nhân sự and Theo tính năng, bars Theo ngày. Amounts as `Intl` vi-VN writes them: "2,39 $", "< 0,01 $". Tab Cài đặt: "Bật trợ lý AI", "Ngân sách mỗi tháng (USD)" (0–10 000, two decimals), "Lưu cài đặt" (then the Trợ lý AI button follows at once); Kết nối AI with the two engines, the note on keys and "Kiểm tra kết nối" with a success, test-mode or error banner.
- **Mẫu bảng điểm** (`ReportTemplateRoute`, focused): Tiêu đề và cột (title with the web's hint, column chips kept in the web's order, "Hiện đáp án từng câu", colors of the header, wrong and blank cells and the review row), one card per score band (Từ điểm, Xếp loại, Nền, Chữ, sample, "Xoá dải điểm" when more than one; "Thêm dải"), a sample report with three students. Saved highest band first with "Lưu"; "Đã lưu mẫu bảng điểm".
- **Sổ điểm và hệ số** (`GradebookSettingsRoute`, focused; the menu says "Sổ điểm và trọng số"): Loại bài và hệ số as cards (name, Hệ số, Thứ tự saved when the field is left or Done is pressed, colors when picked; "Số bài: N"; "Xoá loại bài" asks "Xoá loại bài "…"?" with the web's text when exams use it). "Thêm loại bài" asks Tên loại bài and Hệ số and adds it last. Then the template: title, the four header rows with samples, Nền ô điểm, "Tô màu điểm dưới" N / 10 with sample "4,3", the two switches, decimals; Mã điểm danh and Mã bài tập về nhà as cards that open a form (Mã, Ý nghĩa, Tính có mặt, Nền ô, Chữ, "Xoá mã" unless it is the last). "Lưu mẫu sổ điểm" in the save bar; Back with changes asks.
- **Nhật ký thao tác** (`AuditRoute`): "Lọc theo thao tác, ví dụ answer-key" searches on the keyboard's search key. Cards: the action's label (the web's `ACTION_LABEL`, unknown codes as they are), time with seconds, person, "Đối tượng: entity · 8 characters of the id". A tap opens `{ trước, sau }` in monospace. 50 at a time, "Xem thêm (còn N)".

Tables with editable rows become cards that open a form. Colors use `ColorField` (swatch, `#RRGGBB`, sheet with hue and tone sliders). Passwords are never logged, and the app blocks screenshots of the login-details dialog.

## 23. Notifications

Channels and triggers: [README](README.md#6-notifications-).

| | Grading finished | Upload refused |
| --- | --- | --- |
| Title | Đã chấm xong {exam} | Tải ảnh lỗi |
| Text | {graded}/{total} bài · {n} cần duyệt | {student}: {server message} |
| Opens | Bài kiểm tra → Bài làm | Chụp bài for that exam |

Small icon `ic_check_circle`, color `primary`, grouped per exam, not shown for the screen in front. Before the Android 13+ permission, the first time grading starts: "Cho phép thông báo để biết khi chấm bài xong." with "Để sau" / "Cho phép"; not asked again by itself. A tap after logout goes to Login first, then on.

## 24. Server rules on screen

| Server rule | Message | Screen |
| --- | --- | --- |
| Paper being graded | Bài đang được chấm, chờ chấm xong rồi … | Actions disabled, info banner |
| Exam archived | Bài kiểm tra đã lưu trữ | Actions hidden |
| Same photo again (409) | Ảnh này đã tải lên cho … | Check step; in the queue it turns red, unless it is the same student (counts as done) |
| Absent with photos | Học sinh đã có ảnh bài làm. Xoá ảnh trước khi đánh vắng | "Vắng" disabled |
| Not in class | Học sinh không thuộc lớp của bài kiểm tra này | Queue item red |
| Over 15 MB | Ảnh quá lớn, tối đa 15 MB | Not expected |
| No or incomplete answer key; nothing to grade | Server message | Snackbar on Bài làm |
| Paper changed by someone else (412) | Bài này vừa được người khác sửa. Đã tải lại bản mới nhất | Duyệt bài reloads |
| Not your class (403) | Bạn chỉ xem được lớp mình dạy | Error state |
| 401 | | Login, "Phiên đăng nhập hết hạn. Đăng nhập lại." Unsaved edits are lost, as on the web; photos are kept |
| 403 `PASSWORD_CHANGE_REQUIRED` | Cần đổi mật khẩu trước khi tiếp tục | Đổi mật khẩu |
| 429 on login | Thử quá nhiều lần. Chờ 1 phút rồi thử lại. | Banner on Login |
| No network | Không kết nối được máy chủ… | Saved data with a warning; editing screens keep input |

## Review checklist

- [ ] Same function, words, order and permission as the web for every row of [WEB-PARITY.md](WEB-PARITY.md#3-function-map)
- [ ] Wrong-student risk: name visible and largest when capturing
- [ ] Every photo is on the server, in its owner's queue, or deliberately deleted
- [ ] Each screen at 360 × 640, 640 × 360, 800 × 360 and 840 × 1180dp; font scale 1.0 and 2.0
- [ ] Tested as Admin, Staff and Teacher
- [ ] Offline, slow network, 401, 403, 409 and 412 as above
- [ ] Bottom bar: right tabs for Admin, Staff and Teacher; state kept per tab; covers no content; hidden on tasks and with the keyboard
- [ ] TalkBack on each screen; animations removed
