# Ms Ngoc Mobile: same functions as the web

Goal: **a person who knows the web app can use the Android app without learning anything new, and can switch between them at any moment.** Same functions, same names, same order of steps, same permissions, same server data.

> **Status (07/12/2026): phases 1 to 6 built in Compose.** "Now" in the tables below says what exists: "Done" for Compose screens, "XML" for old screens nothing opens any more.

Layouts are in [UI-SCREENS.md](UI-SCREENS.md), components in [UI-COMPONENTS.md](UI-COMPONENTS.md), architecture and course rules in the [README](README.md). Web files were read on 01/12/2026 at commit `b63d2af`.

## 1. Same way to use

| Rule | How |
| --- | --- |
| Same functions, phone navigation | Every item of the web's left menu exists, with the same name and permission ([nav.tsx](../apps/web/src/layouts/nav.tsx)), in the bottom bar or under Tài khoản ([Shell](UI-SCREENS.md#1-shell-and-navigation)) |
| Same first screen | Accounts that can photograph papers (`GRD.USER`) open on **Chụp bài**, as on the web's phone layout; others open on **Tổng quan** |
| Same steps | A task has the same steps, in the same order, as on the web's **phone** layout |
| Same words | Titles, tabs, buttons, confirmations, results, empty and error texts are copied from the web |
| Same defaults | Preselected class, exam, filter, tab, date and "Chỉ câu cần duyệt" match |
| Same rules | Same button conditions, validation and sorting (see [section 5](#5-web-rules-to-port)) |
| Same data | Both read and write only through the API; nothing important lives only in one app |
| Same safety | Same confirmations, the same "Còn thay đổi chưa lưu" warning, the same conflict handling (412) |
| Same look | [UI-STYLE.md](UI-STYLE.md) |

When the web offers a desktop table and a phone card list, the app follows the **phone version in portrait** and may use two panes or more columns in landscape. A table that the web also keeps as a table on phones (gradebook) stays a table.

### Switching between web and app

| Situation | Behavior |
| --- | --- |
| Data changed on the web while the app is open | Every screen reloads when it returns to the front and on pull to refresh. Photo status reloads every 15 s and grading every 2 s while visible, as on the web |
| Both edit the same paper | The app sends `If-Match` with the paper's `version`. On 412: "Bài này vừa được người khác sửa. Đã tải lại bản mới nhất", then reload |
| Continue a task on the other device | Saved work is there at once. Unsaved edits and photos still waiting stay on the device where they were made, and are labeled as such |
| Last class and exam on Chụp bài | Remembered per device on both (web: `localStorage`; app: DataStore) |
| Account locked, role or permission changed | The bottom bar and Tài khoản follow `GET auth/me`, reloaded on start and on return to the front. 401 → Login, 403 → "Không có quyền" screen |
| Two accounts on one phone | Photos waiting belong to the account that took them; another account neither sees nor uploads them |

## 2. Roles

Permissions come from the server (`user.permissions`). Default roles ([permissions.ts](../packages/core/src/permissions.ts)); the admin can change them:

| Role | Default permissions | What it can do in the app |
| --- | --- | --- |
| Admin | All | Everything |
| Giáo vụ (Staff) | `CLS.AD`, `ATT.USER`, `GRD.USER`, `RPT.AD` | Classes, students, sessions, attendance, manual scores, capture, grading, review, reports of every class |
| Giáo viên (Teacher) | `ATT.USER`, `RPT.USER` | Own classes only: attendance, homework, manual scores, reports |

Permission groups, as in [permissions.ts](../apps/web/src/auth/permissions.ts): `VIEW_CLASSES`, `VIEW_EXAMS`, `VIEW_REPORT`, `VIEW_SUBMISSION`, `EDIT_SESSIONS` (`ATT.USER` or `GRD.USER`), `CAPTURE` (`GRD.USER`). Keep them in one Kotlin file, `core/auth/Permissions.kt`.

Hidden when not allowed, like the web's `isRender={false}`; disabled with a reason when allowed but not possible now.

## 3. Function map

Phase numbers refer to [section 6](#6-build-order).

### Account and shell

| Web function | App screen | Permission | Endpoint | Now | Phase |
| --- | --- | --- | --- | --- | --- |
| Log in | Login | | `POST auth/login` | Done | 1 |
| Forced and voluntary password change | Đổi mật khẩu | signed in | `PUT auth/me/password` | Done | 1 |
| Reload profile | Start, return to front | signed in | `GET auth/me` | Done | 1 |
| Menu by permission, account menu, quick guide, reload data, log out | Bottom bar, Tài khoản | signed in | | Done | 1 |
| Bell: exams with papers to review | Cần duyệt tab | `GRD.USER` | `GET exams?status=OPEN` | Done | 3 |
| Search classes | Quản lý lớp học | `VIEW_CLASSES` | `GET classes?keyword=` | Done | 2 |

### Overview and classes

| Web function | App screen | Permission | Endpoint | Now | Phase |
| --- | --- | --- | --- | --- | --- |
| Work to do, totals, recent exams, classes | Tổng quan | `VIEW_EXAMS` / `VIEW_CLASSES` | `GET classes`, `GET exams` | Done | 3 |
| List and filter classes (keyword, teacher, status, today) | Quản lý lớp học | `VIEW_CLASSES` | `GET classes`, `iam/users/options` | Done | 2 |
| Create, edit, archive, reopen a class | Quản lý lớp học, Lớp | `CLS.AD` | `POST classes`, `PATCH classes/{id}` | Done | 4 |
| Class info and tracking tabs | Lớp | `VIEW_CLASSES` | `GET classes/{id}` | Done | 4, 5 |
| Students: search, show left, add, edit, transfer, leave | Lớp → Học sinh | view `VIEW_STUDENTS`; `CLS.AD` to edit | `classes/{id}/students…`, `PATCH students/{id}` | Done | 4, 6 |
| Import students from Excel | Lớp → Học sinh → Nhập từ Excel | `CLS.AD` | `import-specs/students`, `students/import` | Done | 6 |
| Weekly schedule | Lớp → Lịch học | `CLS.AD` | `PATCH classes/{id}` | Done | 4 |
| Create sessions from schedule, sync, add, delete | Lớp → Lịch học | `EDIT_SESSIONS` | `classes/{id}/sessions…`, `class-sessions/{id}` | Done | 4 |
| Attendance and homework | Buổi học | view `VIEW_CLASSES`; edit `EDIT_SESSIONS` | `GET class-sessions/{id}`, `gradebook-template`, `PUT class-sessions/{id}/attendance` | Done | 4 |
| Gradebook: period, attendance, homework, manual scores, add session or column | Sổ điểm | view; `EDIT_SESSIONS` | `classes/{id}/gradebook`, `PUT exams/{id}/scores/{studentId}` | Done | 5 |
| Gradebook to Excel | Sổ điểm | `VIEW_CLASSES` | `gradebook?format=xlsx` | Done | 5 |

### Exams, capture, grading, review

| Web function | App screen | Permission | Endpoint | Now | Phase |
| --- | --- | --- | --- | --- | --- |
| List and filter exams | Bài kiểm tra | `VIEW_EXAMS` | `GET exams` | Done | 2 |
| Create, edit, archive an exam | Lớp → Kiểm tra, Bài kiểm tra | `EXAM.AD`, or `ATT.USER` for manual | `POST exams`, `PATCH exams/{id}`, `assessment-categories` | Done | 4 |
| Papers: statistics, search, filter, sort, absent, clear photos | Bài kiểm tra → Bài làm | `VIEW_EXAMS`; `GRD.USER` to act | `GET exams/{id}/submissions` | Done | 2, 3 |
| Take, choose, check and crop a photo; offline queue; next student | Chụp bài | `GRD.USER` | `POST …/{studentId}/images` | Done | 2 |
| Absent, move or delete an uploaded photo | Chụp bài | `GRD.USER` | `PUT …/absent`, `submission-images/{id}…` | Done | 2 |
| Grade new, regrade, progress | Bài làm | `GRD.USER` (progress also `EXAM.AD`) | `exams/{id}/grading-runs…` | Done | 2 |
| Review queue | Bài cần duyệt | `GRD.USER` | `GET exams/{id}/submissions` | Done | 3, 5 |
| View a paper; correct answers, version code, confirm, skip | Duyệt bài | view `VIEW_SUBMISSION`; edit `GRD.USER` | `submissions/{id}…` | Done | 3 |
| Wrong-answer statistics | Thống kê câu sai | `VIEW_REPORT` | `GET exams/{id}/stats` | Done | 5 |
| Score report, Excel | Bảng điểm | `VIEW_REPORT` | `GET exams/{id}/report`, `report?format=xlsx` | Done | 5 |
| Answer keys: versions, choices, text answers, quick paste | Bài kiểm tra → Đáp án | view `EXAM.AD`/`GRD.USER`; edit `EXAM.AD` | `exams/{id}/answer-keys…` | Done | 6 |
| Import answer keys from Excel | Đáp án → Nhập từ Excel | `EXAM.AD` | `import-specs/answer-keys`, `answer-keys/import` | Done | 6 |
| Answer key with AI (template, prompt, read, apply) | Đáp án → Soạn đáp án bằng AI | `EXAM.AD` | `exams/{id}/ai-answer…` | Done | 6 |
| ExamDSL: edit, check, preview, simulate, save, download | Soạn đề bằng ExamDSL | `EXAM.AD` | `exams/{id}/dsl…`, ExamDSL service | Done | 8 |

### Support and administration

| Web function | App screen | Permission | Endpoint | Now | Phase |
| --- | --- | --- | --- | --- | --- |
| Feedback: list, filter, send with photos, replies, unread dot | Góp ý & báo lỗi | signed in; status `SYS.AD` | `feedback…` | Done | 7 |
| AI assistant chat | Trợ lý AI | signed in, when enabled | `assistant/status`, `assistant/chat` | Done | 7 |
| Accounts: create, edit, reset password, lock | Quản lý nhân sự | `USER.AD` | `iam/users…` | Done | 7 |
| Roles and permissions | Vai trò và quyền | `USER.AD` | `iam/roles…`, `iam/permissions` | Done | 7 |
| AI usage, budget, connection test | Trợ lý AI (quản trị) | `SYS.AD` | `ai/usage`, `ai/settings`, `ai/test` | Done | 8 |
| Report template | Mẫu bảng điểm | `SYS.AD` | `report-templates/default` | Done | 8 |
| Gradebook settings | Sổ điểm và trọng số | `SYS.AD` | `gradebook-template`, `assessment-categories` | Done | 8 |
| Audit log | Nhật ký thao tác | `SYS.AD` | `GET audit-logs` | Done | 8 |

The web's menu title "Sổ điểm và trọng số" opens a page titled "Sổ điểm và hệ số". The app keeps both texts; it does not correct the web.

## 4. Where the app differs, and why

Only these. Anything else that differs is a bug.

| Web | App | Reason |
| --- | --- | --- |
| Left menu, header bell and avatar | Bottom bar with a raised Chụp bài button; the rest under Tài khoản. Hidden on focused tasks | Requested; easier to reach with one hand |
| Bell for everyone with `VIEW_EXAMS` | Cần duyệt only with `GRD.USER`; others get Bài kiểm tra there | The web's bell leads people without `GRD.USER` to "Không có quyền" |
| QR code to open the web on a phone (`PhoneQr`) | Not present | The user is already on the phone |
| Keyboard arrows in the gradebook, hover tooltips, breadcrumbs | Touch, inline text, Back arrow | Platform |
| Dropdown, popover, modal form | Exposed menu, bottom sheet; a form is full screen on a phone and a dialog of at most 560dp on a wider window | Material Design on phones |
| Save file by browser download | Android "save to" picker, then Share | Platform |
| App blocked when the server is unreachable at start | Opens with saved data and a warning banner; capturing still works | Classrooms with weak Wi-Fi; existing app behavior |
| Photos resent while the web page is open | Also sent in the background by WorkManager | Platform benefit |
| In-page messages only | Also notifications: grading finished, upload refused | Course requirement |
| Drag and drop a file | File picker | Platform |
| Login: the logo covers the bottom of the bulb on phones | The bulb fits above the logo | The base of the bulb is part of the picture |
| "Mở bảng điểm" on Bài cần duyệt when done, for everyone | Shown only with `VIEW_REPORT` | The server refuses the report to others, so the web's link only leads to an error |
| "Duyệt xong" on the last paper and "Bỏ qua" with none left open the exam (Bài làm) | They return to the screen Duyệt bài was opened from (Bài cần duyệt or Bài làm) | Back stack: the exam is one step back in both cases |
| — | Texts the web has no need for: "Còn ảnh chưa tải lên" before signing out with waiting photos, and the note on screens not built yet (until phase 8) | App only: photos waiting on the phone; screens built phase by phase |
| Lớp shows the Học sinh tab to everyone who can open the class | The tab is hidden for accounts without `VIEW_STUDENTS` (for example `ATT.USER` only), and Lớp opens on Lịch học | The server refuses `GET classes/{id}/students` to them, so the web's tab only shows an error. Sĩ số then comes from the class |
| Thống kê câu sai tab on Bài kiểm tra for everyone who can open the exam | The tab is hidden without `VIEW_REPORT` | The server refuses `GET exams/{id}/stats` to them, so the web's tab only shows an error |
| Sổ điểm: a popover on the cell, closed after each change | A bottom sheet "{student} · {column}" that stays open, with arrows to the previous and next student | Fill a whole column without reopening; the cell still changes at once |
| Sổ điểm: one wide table with fixed STT, Mã HS and Họ tên | On a phone only Họ tên stays fixed; on a wider window everything up to Họ tên | Width of a phone |
| Bảng điểm: one table | Cards on a phone, the full table on a wider window | Width of a phone |
| Score field with arrow keys | "−" and "+" buttons of 0.25 beside the field | Touch |
| Time range picker with a 5-minute step | Material time picker for the start, then the end; the time is rounded down to 5 minutes | The Material picker has no minute step |
| Lưu trữ / Mở lại on Lớp: confirm button "Đồng ý" | Confirm button "Lưu trữ" or "Mở lại" | Material dialogs name the action on the button. The question text is the web's |
| Leaving Buổi học with changes: browser dialog "Rời trang" / "Ở lại" | The same texts in an app dialog, also on the system Back gesture | Platform |
| Đáp án tab for everyone who can open the exam | The tab is hidden without `EXAM.AD` or `GRD.USER` | The server refuses the keys to them, so the web's tab only shows a spinner forever |
| Đáp án: "Lưu đáp án" in the panel header | A save bar at the bottom of the tab: "Có thay đổi chưa lưu" or "Đã điền x/y câu", "Lưu đáp án" | Reachable with the thumb under a long grid |
| Đáp án: one grid of 3 columns | 1 column on a phone, 2 on a medium window, 3 on a wide one | Width of a phone |
| Đáp án: Soạn đáp án bằng AI, Nhập từ Excel, Soạn bằng ExamDSL beside "Lưu đáp án" | The three as buttons above the grid | "Lưu đáp án" is in the save bar at the bottom |
| Leaving Bài kiểm tra through the menu with unsaved keys asks | Back asks the same ("Rời trang" / "Ở lại"); a bottom tab keeps the draft, which is there on return | A tab switch on the phone is not leaving the page; the draft also survives rotation and process death |
| Nhập từ Excel and Soạn đáp án bằng AI: modal dialogs | Full screen on a phone, a dialog of at most 560dp when wider; the bottom bar is hidden | Material Design on phones |
| Import preview: one table with a page of 50 rows | One card per row, errors first, 50 at a time with "Xem thêm dòng" | Width of a phone |
| "Tạo prompt cho chatbot": a dialog with "Sao chép" | A bottom sheet with "Sao chép" and "Chia sẻ" (to the chatbot app) | Platform |
| "Đã sao chép prompt…" after copying | Shown only below Android 13; from 13 Android shows its own copy confirmation | Platform: two messages for one copy |
| Upload of a file too large: the server's refusal | The same: the phone does not check the size first | One rule, on the server |
| Góp ý & báo lỗi: a table, the details in a drawer | Cards on a phone; Back from the details returns to the list. On a wider window the list and the details side by side | Width of a phone |
| "Đã gửi góp ý, nhưng x ảnh không tải lên được" | The same text, followed by the server's reason for the first refused photo (for example "Ảnh quá lớn, tối đa 15 MB") | The teacher knows whether to retry or pick a smaller photo |
| Photos for Góp ý from a file input | Android photo picker, at most 5 photos | Platform |
| Trợ lý AI: a button at the bottom right on every page, the chat in a drawer | The button on tabs and lists, hidden on forms, focused tasks, photo steps and while the keyboard is open; the chat full screen on a phone and a 440dp side sheet on a wider window | The button would cover the save button and the camera. The chat is kept while the app runs and cleared on another account |
| Unread Góp ý: a dot on the avatar and on "Góp ý & báo lỗi" in the account menu, checked every 60 s | A dot on the Tài khoản tab and on the "Góp ý & báo lỗi" row, checked on return to the front and every 60 s while in front | The tab stands for the avatar. No checks while the app is in the background |
| Quản lý nhân sự, Vai trò và quyền: tables, forms in modals | Cards on a phone; forms full screen on a phone and a dialog of at most 560dp when wider; the row actions in a "⋮" menu | Width of a phone |
| Permission tags on Vai trò và quyền: the name on hover | The code on the chip, the name on long press | No hover on a touch screen |
| Temporary password after "Cấp tài khoản" and "Đặt lại mật khẩu" shown in a modal | The same details in a dialog with "Sao chép"; screenshots and the recent-apps preview are blocked while it is open | The password is on a phone that is passed around and photographed |
| ExamDSL editor beside the preview | Editor and preview as tabs in portrait, side by side in wide landscape | Space. Everything works, but long editing is easier on a computer |
| ExamDSL: header buttons "Cập nhật cả mẫu bảng điểm", "Tải file .exam", "Lưu vào bài kiểm tra" | The checkbox under the editor, "Tải file .exam" as a top bar icon, "Lưu vào bài kiểm tra" in the save bar | Reachable with the thumb |
| ExamDSL: errors listed under the editor, a click moves the cursor | The same; the list is under the editor in its own tab on a phone, and the editor scrolls to the line | Platform |
| ExamDSL prompt: "Sao chép prompt" | "Sao chép prompt" and "Chia sẻ" (to the chatbot app); the panel starts closed on a short landscape window | Platform; the open panel would push the editor out of a 400dp-high window |
| ExamDSL: "Đã sao chép prompt…" | Shown only below Android 13, as for the import prompt | Platform: two messages for one copy |
| ExamDSL compiler at the web's `/dsl/api` | The same service; its address comes from the API address (`…/api/v1/` → `…/dsl/api/`) or `missngoc.dslUrl` in `local.properties` | The phone has no web server in front of it during development |
| Trợ lý AI (quản trị), Nhật ký thao tác: tables | Cards on a phone, with the table's columns as lines | Width of a phone |
| Mẫu bảng điểm, Sổ điểm và hệ số: color swatches with a popover picker | A swatch that opens a bottom sheet with sliders for hue, saturation and brightness and a hex field | Touch; no popover on a phone |
| Mẫu bảng điểm: a table of score bands | One card per band; a sample of the report under the form (beside it on a wide window) | Width of a phone; the colors are seen before saving |
| Mẫu bảng điểm, Sổ điểm và hệ số: "Lưu" in the page header | In the save bar at the bottom, with "Có thay đổi chưa lưu"; Back asks before leaving with changes | Reachable with the thumb; the web loses the changes on leaving |
| Sổ điểm và hệ số: codes in an editable table | One card per code; tapping opens a form with Mã, Ý nghĩa, Tính có mặt, Nền ô and Chữ | Width of a phone |
| Nhật ký thao tác: pages of 50 with page numbers, a row opens to show the change | 50 at a time with "Xem thêm"; a card opens to show trước / sau in monospace, scrolling sideways | A list on a phone |

## 5. Web rules to port

These run in the browser, so they must be rewritten in Kotlin as pure functions with unit tests that use the same examples as the web's tests. Where the web has no test (the phase 4 rules of Lịch học, Buổi học and the exam form), the tests use the cases its code comments describe.

| Rule | Web source |
| --- | --- |
| Accent-insensitive search (`fold`, `matches`) | [text.ts](../apps/web/src/utils/text.ts) |
| Bubble fill | [bubbles.ts](../apps/web/src/utils/bubbles.ts) |
| Score color and rating (Giỏi ≥ 8, Khá ≥ 6.5, Trung bình ≥ 5, Yếu) | [SubmissionsTab.tsx](../apps/web/src/views/exams/SubmissionsTab.tsx) |
| Statistics tiles | [SubmissionStats.tsx](../apps/web/src/views/exams/SubmissionStats.tsx) |
| Next student without a photo; default exam; progress | [CapturePage.tsx](../apps/web/src/views/capture/CapturePage.tsx) |
| Photo size (2,400 px long side, JPEG 0.85, about 0.6 MB), dark and blurred warnings, crop | [image.ts](../apps/web/src/utils/image.ts), [CropBox.tsx](../apps/web/src/components/CropBox.tsx) |
| Queue: own photos only; "đã tải lên cho học sinh này" on resend counts as success | [photoQueue.ts](../apps/web/src/uploads/photoQueue.ts) |
| New and regrade counts | [GeneratePanel.tsx](../apps/web/src/views/exams/GeneratePanel.tsx) |
| Schedule text ("T3 + T5 (18h00-19h30)") | [schedule.ts](../packages/core/src/schedule.ts) |
| Session order "Gần nhất trước", next session, generate message | [ClassScheduleTab.tsx](../apps/web/src/views/classes/ClassScheduleTab.tsx) → `ClassroomRules.kt` |
| Attendance counts and changes, "Còn lại: …" | [SessionPage.tsx](../apps/web/src/views/classes/SessionPage.tsx) → `SessionRules.kt` |
| Exam date ↔ session link, session options, locked AI fields | [ExamFormModal.tsx](../apps/web/src/views/exams/ExamFormModal.tsx) → `ExamFormRules.kt` |
| Answer key grid, quick paste, text answers, unsaved check, the tap with and without "nhiều đáp án đúng", missing questions, version codes and options, groups by part or by 20, "q-[a/b/c…]" | [answer-key.ts](../packages/core/src/answer-key.ts), [answerKeyGrid.ts](../apps/web/src/views/exams/answerKeyGrid.ts), [AnswerKeyPanel.tsx](../apps/web/src/views/exams/AnswerKeyPanel.tsx), [AiAnswerModal.tsx](../apps/web/src/views/exams/AiAnswerModal.tsx) → `AnswerKeyRules.kt` |
| Import rows with errors first, summary tags, "Cập nhật" tag | [ImportModal.tsx](../apps/web/src/components/ImportModal.tsx) → `ImportRules.kt` |
| ExamDSL source and prompt from an exam | [dslSource.ts](../apps/web/src/views/exams/dslSource.ts) |
| Gradebook period (Theo tháng), editable cells, AI cells to Duyệt bài, cell names, "Học sinh chưa điểm danh", the on-screen code change, score range and 0.25 steps | [GradebookPage.tsx](../apps/web/src/views/gradebook/GradebookPage.tsx) → `GradebookRules.kt` |
| Rows that open Duyệt bài, summary texts | [ReportPage.tsx](../apps/web/src/views/report/ReportPage.tsx) → `ReportRules.kt` |
| Most-missed order, ratio, top wrong answer, version titles | [QuestionStats.tsx](../apps/web/src/views/exams/QuestionStats.tsx) → `ReportRules.kt` |
| File name from `Content-Disposition` | [client.ts](../apps/web/src/api/client.ts) `downloadBlob` → `FileNames.kt` |
| Next task and headline on Tổng quan | [DashboardPage.tsx](../apps/web/src/views/dashboard/DashboardPage.tsx) |
| Temporary password, initials | [UsersPage.tsx](../apps/web/src/views/admin/UsersPage.tsx), [AppHeader.tsx](../apps/web/src/layouts/AppHeader.tsx) |
| Feedback type and status labels, status colors, admin reply, empty texts | [types.ts](../apps/web/src/api/types.ts), [FeedbackPage.tsx](../apps/web/src/views/support/FeedbackPage.tsx), [FeedbackDrawer.tsx](../apps/web/src/views/support/FeedbackDrawer.tsx), [FeedbackFormModal.tsx](../apps/web/src/views/support/FeedbackFormModal.tsx) → `FeedbackRules.kt` |
| Assistant greeting by hour, suggestions, last 20 messages sent, typing speed and delay | [AssistantFab.tsx](../apps/web/src/components/AssistantFab.tsx), [AssistantWelcome.tsx](../apps/web/src/components/AssistantWelcome.tsx), [TypedText.tsx](../apps/web/src/components/TypedText.tsx) → `AssistantRules.kt` |
| Username and role name checks, account status, lock and unlock, permission names | [UsersPage.tsx](../apps/web/src/views/admin/UsersPage.tsx), [RolesPage.tsx](../apps/web/src/views/admin/RolesPage.tsx), [permissions.ts](../packages/core/src/permissions.ts) → `AccountRules.kt` |
| Audit action names | [AuditLogsPage.tsx](../apps/web/src/views/admin/AuditLogsPage.tsx) |

The server still decides everything: scores, averages, ranks, permissions and cell colors come from the API and are only displayed.

## 6. Build order

Each phase ends with a working app, tests, and a review. Phases 0–3 already cover the five course rules; later phases add parity.

| Phase | Content |
| --- | --- |
| 0 | Build and run tests of the current app; settle the Gradle version |
| 1 | Compose, theme, navigation, bottom bar and Tài khoản by permission, Login, Đổi mật khẩu, database migration |
| 2 | Chụp bài complete, class and exam lists, Bài làm, grading, notifications; database 2 → 3 (`exams.max_score` and counts) |
| 3 | Duyệt bài, Cần duyệt, Tổng quan; portrait and landscape of everything so far |
| 4 | Class details, students, sessions, attendance, exam forms |
| 5 | Sổ điểm, Bảng điểm, statistics, Excel saving |
| 6 | Answer keys, Excel import, AI answer key |
| 7 | Góp ý, Trợ lý AI, accounts, roles |
| 8 | ExamDSL, admin settings, audit log; remove XML code |

## 7. Keeping them the same

- A web change that affects users updates this file and the app in the same pull request, or adds a row to the list below.
- Each release: one tester performs every function in section 3 on both, with an Admin, a Staff and a Teacher account, switching device halfway.
- Labels are compared against the web sources in a unit test where they come from a shared list (statuses, weekdays, feedback types).

| Known gap | Since |
| --- | --- |
| All functions marked "No" or "Partly" in section 3 | 01/12/2026 |
| "Mở bảng điểm" on Bài kiểm tra sits only in Cài đặt, as on the web, so an account with `VIEW_REPORT` but without `EXAM.AD` (for example `RPT.USER`) reaches Bảng điểm only from Bài cần duyệt or by URL on the web. The app keeps the web's place | 06/12/2026 |
