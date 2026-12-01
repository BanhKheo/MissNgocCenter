# MissNgoc Mobile: UI style spec (Jetpack Compose)

How the Android app should look and behave so that it matches the React web app (`missngoc.webapp/apps/web`) and follows the rules the NestJS API (`missngoc.services/api`) enforces. A teacher who uses both should see the same colors, the same status names and the same messages.

Read this before adding a screen, a composable or a color. For setup, architecture, navigation and the API contract, see [README.md](README.md).

> **Status (29/11/2026):** the app still uses XML layouts. This spec is written for the Compose version (see the status note in the README). [Section 10](#10-current-app-vs-this-spec) lists what has to change.

## Where the rules come from

The web app has one place for each kind of rule. The Android app copies from these files and doesn't invent its own values.

| Rule | Web source (single source of truth) | Android copy |
| --- | --- | --- |
| Colors, light and dark | [theme.ts](../apps/web/src/theme.ts) (`palettes.light`, `palettes.dark`) | `ui/theme/Color.kt` |
| Type sizes | [theme.ts](../apps/web/src/theme.ts) `buildAntdTheme`, [styles.css](../apps/web/src/styles.css) | `ui/theme/Type.kt` |
| Radius, spacing, card and tag shapes | [styles.css](../apps/web/src/styles.css) | `ui/theme/Shape.kt`, `ui/theme/Dimens.kt` |
| Shared components | [components/](../apps/web/src/components/) (`MobileCards`, `StatusTag`, `PageHeader`, `buttons`) | `ui/components/` |
| Status names (Vietnamese) | [packages/core/src/domain.ts](../packages/core/src/domain.ts) `SUBMISSION_STATUS_LABEL`, `GRADING_MODE_LABEL` | `res/values/strings.xml` (`status_*`) |
| Status colors | [StatusTag.tsx](../apps/web/src/components/StatusTag.tsx) `COLORS` | `ui/components/StatusTag.kt` |
| Date and score format | [utils/format.ts](../apps/web/src/utils/format.ts) | `util/Format.kt` |
| Error messages | The API's `message` field ([submissions.service.ts](../../missngoc.services/api/src/modules/submissions/services/submissions.service.ts) and the other services) | `data/remote/ApiErrors.kt`, shown as is |
| Which actions are allowed | API services (`BUSY`, exam `status`, `gradingMode`) | ViewModels set `enabled = false` in the UI state; the server still decides |

The web follows one rule that we keep too: **screens never write a color code or a text size.** Web pages use `--mn-*` CSS variables or shared components; Compose screens use `MaterialTheme.colorScheme`, `MaterialTheme.typography`, `MissNgocTheme.colors` and the components in `ui/components/`. A `Color(0xFF…)` or `fontSize = …sp` outside `ui/theme/` is a review comment.

## 1. Colors

Names follow the web tokens: `primarySoft` on the web is `primarySoft` in `MissNgocColors`. `Color.kt` defines `LightColors` and `DarkColors`; `MissNgocTheme` picks one with `isSystemInDarkTheme()`.

Don't use Material You dynamic color (`dynamicLightColorScheme`): the app must look the same as the web on every phone.

### Base colors

| Token | Light | Dark | Used for |
| --- | --- | --- | --- |
| `primary` | `#2563EB` | `#5B94FF` | Primary buttons, links, selected tab and chip, progress bar |
| `primarySoft` | `#EAF1FF` | `#1B2A4A` | Selected item background, `PROCESSING` tag background |
| `text` | `#1F2937` | `#E5E7EB` | Body text |
| `heading` | `#111827` | `#F9FAFB` | Screen titles, card titles, big numbers |
| `muted` | `#6B7280` | `#9CA3AF` | Subtitles, student code, hints, field placeholders |
| `iconMuted` | `#9CA3AF` | `#6B7280` | Inactive icons (student without photo) |
| `success` | `#15803D` | `#4ADE80` | Good numbers, high scores |
| `successBright` | `#52C41A` | `#52C41A` | "Done" check icon next to a student |
| `danger` | `#C62828` | `#F87171` | Errors, delete, low scores |
| `warning` | `#B45309` | `#FBBF24` | Warning numbers ("needs review" count) |
| `border` | `#E5E7EB` | `#2B3445` | Text field and stat tile borders |
| `divider` | `#F0F2F5` | `#232B3A` | Card borders, list dividers |
| `bg` | `#F5F7FB` | `#0B1220` | Screen background (behind cards) |
| `surface` | `#FFFFFF` | `#111A2B` | Cards, top bar, bottom sheets, dialogs |
| `pressed` | `#EEF3F8` | `#1B2A44` | Card pressed state (ripple) |
| `uncertainBg` | `#FFF2CC` | `#3A2F10` | Medium score background |
| `errorRow` | `#FFF1F0` | `#3A1A1A` | Low score background, failed upload card |
| `scoreHighBg` | `#DCFCE7` | `#12351F` | High score background |
| `imageBg` | `#FAFAFA` | `#0F172A` | Behind photo thumbnails |

### Status tag text colors

Antd's default tag colors are too light on a pale background (about 3:1). The web overrides them with these, and so do we:

| Token | Light | Dark |
| --- | --- | --- |
| `tagGreen` | `#237804` | `#73D13D` |
| `tagGold` | `#8C5A00` | `#FFC53D` |
| `tagCyan` | `#006D75` | `#5CDBD3` |
| `tagBlue` | `#0B5BD3` | `#69B1FF` |
| `tagRed` | `#A8071A` | `#FF7875` |
| `tagPurple` | `#531DAB` | `#B37FEB` |
| `tagOrange` | `#AD4E00` | `#FFA940` |

Tag backgrounds in light mode are antd's pale preset colors: green `#F6FFED`, gold `#FFFBE6`, cyan `#E6FFFB`, blue `#E6F4FF`, red `#FFF1F0`, purple `#F9F0FF`, orange `#FFF7E6`, default `#F5F5F5` with `text`. In dark mode, use the tag's text color at 15 % opacity (`tagGreen.copy(alpha = 0.15f)`) on `surface`.

### Theme code

Material's `ColorScheme` holds the colors Material components need; everything else (tags, score backgrounds, muted text) is in `MissNgocColors`, provided through a `CompositionLocal`:

```kotlin
@Immutable
data class MissNgocColors(
    val primarySoft: Color, val heading: Color, val muted: Color, val iconMuted: Color,
    val success: Color, val successBright: Color, val warning: Color,
    val divider: Color, val pressed: Color,
    val uncertainBg: Color, val errorRow: Color, val scoreHighBg: Color, val imageBg: Color,
    val tagGreen: Color, val tagGold: Color, val tagCyan: Color, val tagBlue: Color,
    val tagRed: Color, val tagPurple: Color, val tagOrange: Color,
)

private val LocalMissNgocColors = staticCompositionLocalOf { LightMissNgocColors }

private fun scheme(c: Palette, dark: Boolean) = (if (dark) darkColorScheme() else lightColorScheme()).copy(
    primary = c.primary,
    onPrimary = Color.White,
    primaryContainer = c.primarySoft,
    onPrimaryContainer = c.primary,
    error = c.danger,
    background = c.bg,
    surface = c.surface,
    onBackground = c.text,
    onSurface = c.text,
    onSurfaceVariant = c.muted,
    outline = c.border,
    outlineVariant = c.divider,
)

@Composable
fun MissNgocTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalMissNgocColors provides if (dark) DarkMissNgocColors else LightMissNgocColors) {
        MaterialTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            typography = MissNgocTypography,
            shapes = MissNgocShapes,
            content = content,
        )
    }
}

object MissNgocTheme {
    val colors: MissNgocColors
        @Composable @ReadOnlyComposable get() = LocalMissNgocColors.current
}
```

Status bar: `enableEdgeToEdge()` in `MainActivity`, with dark icons in light mode and light icons in dark mode. Screens use `Scaffold`, so content stays clear of the system bars.

## 2. Type, spacing and shape

The web uses `px` at a 15 px base. Compose uses `sp` for text and `dp` for everything else, with the same numbers.

### Typography (`Type.kt`)

| Role | Web | Compose style | Where |
| --- | --- | --- | --- |
| Screen title | 22 px bold (phone width) | `titleLarge`: 22sp bold, `heading` | Top bar title |
| Screen subtitle | 15 px, muted | `bodyMedium` 14sp, `muted` | Under the top bar title (exam name, class name) |
| Card title | 16 px bold, heading | `titleMedium`: 16sp bold, `heading` | Class, exam, student name in a list |
| Card meta | 13 px, muted | `bodySmall`: 13sp, `muted` | "12 học sinh", "16/10/2026 · 40 câu", student code |
| Body | 15 px | `bodyLarge`: 15sp, `text` | Paragraphs, dialogs |
| Hint | 13 px, muted | `bodySmall`, `muted` | Help text under a button or field |
| Tag | 12 px, weight 600 | `labelMedium`: 12sp, SemiBold | Status tags, filter chips |
| Big number | 26 px bold | `headlineSmall`: 26sp bold | Stat tiles on Results |
| Student name on Capture | 30 px bold, centered | `headlineMedium`: 30sp bold | So the photo is never attached to the wrong student |

Font: the web uses Inter, falling back to Roboto. Use `FontFamily.Default` (Roboto); don't bundle Inter.

### Spacing and shape (`Dimens.kt`, `Shape.kt`)

| Element | Web value | Compose value |
| --- | --- | --- |
| Screen padding | 16 px | `16.dp` |
| Gap between list cards | 8 px | `Arrangement.spacedBy(8.dp)` |
| Card padding | 14 px top/bottom, 16 px sides | `PaddingValues(horizontal = 16.dp, vertical = 14.dp)` |
| Card minimum height | 56 px | `Modifier.heightIn(min = 56.dp)` |
| Card corner radius | 12 px (list cards), 14 px (big cards) | `shapes.medium = RoundedCornerShape(12.dp)`, `shapes.large = RoundedCornerShape(14.dp)` |
| Button and field radius | 10 px | `shapes.small = RoundedCornerShape(10.dp)` |
| Field and normal button height | 40 px | `48.dp` minimum (Android touch target) |
| Large button height | 48 px | `56.dp` |
| Capture "take photo" button | 64 px, 20 px text | `64.dp`, 20sp |
| Tag | pill (999 px radius), no border, 2/12 px padding | `RoundedCornerShape(50)`, no border, `2.dp`/`12.dp` padding |
| Stat tile | 12 px radius, 1 px `border`, 14 px padding | same in dp |

## 3. Components (`ui/components/`)

Each web component has one composable. Build it once and reuse it; don't restyle Material components inside a screen.

### `ListCard` (web `MobileCards`)

The web shows lists on phones as tappable cards with a title, a meta line and tags.

- `OutlinedCard(onClick = …)`: **outlined, not elevated**. Border 1dp `divider`, shape `shapes.medium`, container `surface`, no shadow.
- Pressed: ripple in `pressed`, border turns `primary` (web `.m-card:active`). Use the card's `interactionSource` and `collectIsPressedAsState()`.
- Content, top to bottom: title (`titleMedium`), meta (`bodySmall`, `muted`), then a `FlowRow` of tags 4dp below, spaced 6dp.
- A trailing slot on the right for a `ScoreBadge`.
- The whole card is the button. No small "open" arrow buttons inside the card.

```kotlin
@Composable
fun ListCard(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    meta: String? = null,
    enabled: Boolean = true,
    tags: @Composable FlowRowScope.() -> Unit = {},
    trailing: @Composable (() -> Unit)? = null,
)
```

### `LoadingCards`, `EmptyState`

- First load: 4 placeholder cards with grey bars (web `Skeleton`), with `contentDescription` "Đang tải …".
- Later refreshes: `PullToRefreshBox` (pull down), not placeholders.
- Empty list: one centered muted line ("Không có dữ liệu", or the specific `no_*` string). When a search or filter hides everything, say so: "Không tìm thấy học sinh phù hợp", with a "Xoá bộ lọc" text button.

### `StatusTag` (web `StatusTag`)

A pill-shaped label, never colored plain text. Not clickable, so it's a `Surface(shape = RoundedCornerShape(50), color = background)` with a `labelMedium` `Text`, not a Material `AssistChip`. Height about 24dp. Colors from the table in [section 5](#5-statuses).

```kotlin
@Composable
fun StatusTag(status: String?, modifier: Modifier = Modifier) // label and colors from the status
@Composable
fun StatusTag(label: String, tone: TagTone, modifier: Modifier = Modifier) // phone-only states
```

### `ScoreBadge` (web `.score-badge`)

The score on a student card or on Results, colored by how good it is, as in [ExamDetailPage.tsx](../apps/web/src/views/exams/ExamDetailPage.tsx) `scoreTone`:

| Score / max score | Background | Text |
| --- | --- | --- |
| ≥ 80 % | `scoreHighBg` | `success` |
| ≥ 50 % | `uncertainBg` | `text` |
| < 50 % | `errorRow` | `danger` |

Badge: `widthIn(min = 48.dp)`, radius 8dp, padding 2dp/10dp, bold, centered. Format with `formatScore()` (`8.5`, `10`).

### `StatTile` (web `.stat-tile`)

The Results summary uses small tiles, not one sentence: label (`bodySmall`, `muted`) above the value (`headlineSmall`). Values: "Đã chấm" in `success`, "Cần duyệt" in `warning` when above 0, "Điểm TB" in `heading`. Tile: 1dp `border`, radius 12dp, padding 14dp, `surface`. Tiles sit in a `Row` with `Modifier.weight(1f)` each.

### `MissNgocTopBar` (web `PageHeader`)

The web header has breadcrumbs, a back arrow, a title, a subtitle and action buttons. In Compose:

- `TopAppBar` on `surface`, with a back `IconButton` (`contentDescription` "Quay lại") on every screen except Classes and Login.
- Title: the current item (class name, exam title, student name). Subtitle: the parent ("Lớp 6A", exam date) on a second line. No breadcrumbs.
- Actions: at most one icon action with a label in its `contentDescription`; others go in an overflow menu with text items the web uses ("Kết quả và chấm bài", "Đăng xuất").
- Lists scroll under the bar with `TopAppBarDefaults.enterAlwaysScrollBehavior()`; in landscape use the small bar (no large title).

### `SearchField` and `StatusFilterChips`

- `SearchField`: `OutlinedTextField`, one line, leading search icon, trailing clear icon (`contentDescription` "Xoá tìm kiếm") when not empty, `ImeAction.Search` closes the keyboard. Placeholder like the web: "Tìm theo tên hoặc mã học sinh...". Full width in portrait; in landscape it shares the row with the chips.
- `StatusFilterChips`: a horizontally scrolling `Row` of `FilterChip`s, one selected at a time. Selected: container `primarySoft`, text and check icon `primary`. Label with count: "Cần duyệt (3)". Chips stay visible while the list scrolls.

### Buttons (web `buttons.tsx`)

| Web preset | Compose | Label |
| --- | --- | --- |
| `AddButton`, `SaveButton` (primary) | `Button` (filled, `primary`) | Always says what it does: "Lưu", "Chấm bài mới" |
| Default button | `OutlinedButton` | "Chọn ảnh", "Huỷ" |
| `RowAction` (icon only) | `IconButton` with a Vietnamese `contentDescription` | Retry, delete on a pending photo |
| `danger` | `TextButton` with `contentColor = colorScheme.error` | "Xoá" |
| Button while a request runs | `Button(enabled = false)` with a small `CircularProgressIndicator` before the label | |

One filled button per screen: the main action (Login: "Đăng nhập"; Capture: "Chụp ảnh"; Results: "Chấm bài mới"). Everything else is outlined or text.

Actions that can't be undone ask first, like the web's `Popconfirm`: an `AlertDialog` with "Đồng ý" / "Huỷ" (deleting a photo, "Chấm lại tất cả"). The confirm button of a destructive dialog uses `error` color.

### Forms

Like the web's `Form`:

- `OutlinedTextField` with the label above the value (`label = { Text(…) }`), shape `shapes.small`.
- Errors under the field with `isError = true` and `supportingText`, in `error` color. Not in a dialog, not only in a Snackbar.
- Validate on submit, then live while the user fixes the field.
- Password fields have a show/hide icon (`contentDescription` "Hiện mật khẩu" / "Ẩn mật khẩu").
- `ImeAction.Next` between fields, `ImeAction.Done` on the last one submits.
- Field values use `rememberSaveable` or live in the ViewModel, so rotation doesn't clear them.

### Messages (web `message.success` / `message.error`)

| Web | Compose |
| --- | --- |
| `message.success('Đã lưu ảnh cho …')` | `SnackbarHostState.showSnackbar(…, duration = Short)` |
| `message.error(errorMessage(err))` | Snackbar, `Long`, text is the server's `message`; with "Thử lại" action when retrying makes sense |
| `Alert type="success"` at the top of a screen | A tinted `Surface` at the top (`scoreHighBg` / `success`) |
| `modal.confirm` | `AlertDialog` |

Don't use `Toast`. Each screen has one `SnackbarHost` in its `Scaffold`.

### Capture screen (web `StudentCapture`)

Same content as the web:

1. Exam title in muted text.
2. Student name, 30sp bold, centered, then the student code below in muted text. This is what prevents attaching a photo to the wrong student, so nothing else on the screen should be bigger.
3. The student's `StatusTag` and "Đã có N ảnh trên máy chủ".
4. "Chụp ảnh": filled, full width, 64dp, 20sp. "Chọn ảnh": outlined, full width, below it. Camera with `rememberLauncherForActivityResult(TakePicture())`, gallery with `PickVisualMedia()`.
5. Photos waiting to upload as `ListCard`s with a thumbnail (`AsyncImage` on `imageBg`); a failed one uses `errorRow` with the server's message and Retry/Delete.

When the status is `QUEUED` or `PROCESSING`, disable both photo buttons and show "Bài đang được chấm, chờ chấm xong rồi thêm ảnh" (see [section 6](#6-api-rules-the-screens-must-follow)). Landscape layout is in [section 4](#4-layout-portrait-and-landscape).

## 4. Layout: portrait and landscape

`MainActivity` passes `calculateWindowSizeClass(this)` down; screens decide by **width class**, never by `Configuration.orientation`. The orientation is not locked.

| Screen | Compact width (phone, portrait) | Medium / Expanded width (phone landscape, tablet) |
| --- | --- | --- |
| Login, Change password | Form centered, full width with 16dp padding | Form centered, `widthIn(max = 480.dp)`, scrolls if the keyboard covers it |
| Classes, Exams, Students | `LazyColumn` of `ListCard`s | `LazyVerticalGrid(GridCells.Adaptive(minSize = 320.dp))` |
| Students search + chips | Search field, then chips below | Search field and chips on one row |
| Capture | Name → status → buttons → queue, one column, scrolls | Two panes `Row`: left (weight 1) name, code, status; right (weight 1) buttons and queue |
| Results | Progress → tiles → scores | Two panes: left progress, buttons and tiles; right the score list |

Rules:

- One `AdaptiveList` component decides column vs grid, so every list screen behaves the same.
- Content max width 840dp on very wide screens, centered, so cards don't stretch across a tablet.
- In phone landscape the height is short (about 360dp): use the small top bar, keep the main button visible without scrolling on Capture, and let everything else scroll.
- Rotation keeps: the scroll position (`rememberLazyListState` / `rememberLazyGridState` are saveable), the search text and chip, half-filled forms, open dialogs (state in the ViewModel), and the camera output `Uri` (`SavedStateHandle`).
- Each `…Content` composable has `@Preview`s for phone portrait, phone landscape (`device = "spec:width=800dp,height=360dp"`) and dark mode.

## 5. Statuses

### Submission status

Labels come from `SUBMISSION_STATUS_LABEL` and colors from `StatusTag.tsx`. If the web changes either, change `strings.xml` and `StatusTag.kt` in the same pull request.

| API value | Label | Web tag color | Compose text | Compose background (light) |
| --- | --- | --- | --- | --- |
| `NO_IMAGE` | Chưa có ảnh | `default` | `text` | `#F5F5F5` |
| `UPLOADED` | Đã có ảnh | `blue` | `tagBlue` | `#E6F4FF` |
| `QUEUED` | Trong hàng đợi | `cyan` | `tagCyan` | `#E6FFFB` |
| `PROCESSING` | Đang đọc ảnh | `processing` | `primary` | `primarySoft` |
| `NEEDS_REVIEW` | Cần duyệt | `gold` | `tagGold` | `#FFFBE6` |
| `GRADED` | Đã chấm | `green` | `tagGreen` | `#F6FFED` |
| `FAILED` | Lỗi | `red` | `tagRed` | `#FFF1F0` |
| `ABSENT` | Vắng | `purple` | `tagPurple` | `#F9F0FF` |
| anything else | Chưa rõ | | `muted` | `#F5F5F5` |

Photos still on the phone matter more to the person holding it than the server's status, so they replace the tag (the web does the same with its pending list):

| Phone state | Label | Text | Background |
| --- | --- | --- | --- |
| Waiting to upload | Chờ tải N ảnh | `tagOrange` | `#FFF7E6` |
| Upload refused | Tải ảnh lỗi | `tagRed` | `#FFF1F0` |

On the web, `FAILED` shows the error as a tooltip. On the phone, show it as a muted line under the tag, since there is no hover.

### Grading mode

| API value | Label | On the phone |
| --- | --- | --- |
| `AI` | Chụp ảnh, AI chấm | Normal exam card |
| `MANUAL` | Nhập điểm tay | Card at 60 % alpha with a default tag "Nhập điểm tay". Tapping shows "Bài nhập điểm tay: nhập điểm trên web." in a Snackbar. The web capture page hides these exams completely |

## 6. API rules the screens must follow

The server is the one that decides; the app only avoids offering an action the server will refuse. When it does refuse, show its `message` unchanged: the server's Vietnamese messages are already written for the user.

| Rule (server) | Server message | What the screen does |
| --- | --- | --- |
| Status `QUEUED` or `PROCESSING` (`BUSY` in `submissions.service.ts`) | "Bài đang được chấm, chờ chấm xong rồi thêm ảnh" | Photo buttons disabled, message shown as a hint |
| Exam not `OPEN` | "Bài kiểm tra đã lưu trữ" | Archived exams aren't listed (`exams?status=OPEN`) |
| Same photo uploaded twice (409) | "Ảnh này đã tải lên cho …" | Pending card turns red with this text, Retry/Delete |
| Student not in the class | "Học sinh không thuộc lớp của bài kiểm tra này" | Same as above |
| Photo over 15 MB | "Ảnh quá lớn, tối đa 15 MB" | Shouldn't happen: `ImageUtils` resizes to 2000 px first |
| `ABSENT` | | Tag "Vắng"; not counted when picking the next student to photograph (web `nextAfter`) |
| 403 `PASSWORD_CHANGE_REQUIRED` | "Cần đổi mật khẩu trước khi tiếp tục" | Navigate to Change password |
| 401 | | Navigate to Login, clearing the back stack, with "Phiên đăng nhập hết hạn. Đăng nhập lại." |
| No network | | "Không kết nối được máy chủ. Đang hiện dữ liệu đã lưu." and keep showing Room data |

Things only the web does stay off the phone, with a one-line pointer instead of a button: reviewing uncertain answers ("Câu AI không chắc được duyệt trên web."), MANUAL score entry, Excel export.

## 7. Notifications

Behavior and channels are in the [README](README.md#6-notifications-). Style:

- Small icon: a white, single-color version of the app icon (`ic_notification`, vector). Accent `setColor(primary)`.
- Title says what happened, text says the numbers, in the same words as the app: "Đã chấm xong Unit 5 Test" / "28/30 bài · 2 cần duyệt".
- Tapping opens the matching screen (Results or Capture), never just the app's start screen.
- No sound or vibration beyond the channel default; never notify for something the user is looking at right now.
- Group per exam (`setGroup(examId)`) so many failed photos are one stack.
- Before the system permission dialog (Android 13+), show one line in the app explaining why: "Cho phép thông báo để biết khi chấm bài xong." If denied, don't ask again on every visit.

## 8. Text

- All user-facing text is Vietnamese and lives in `strings.xml`, read with `stringResource()`. Code, comments and resource names are English. No hard-coded strings in composables (previews may use sample data).
- Use the web's words for the same thing: "Lớp học", "Bài kiểm tra", "Học sinh", "Chụp bài", "Cần duyệt", "Lưu trữ", "Huỷ", "Đồng ý", "Xoá", "Tìm kiếm". Spell "Huỷ" and "Xoá" with the accent on the y/a, as the web does.
- Sentence case. No exclamation marks, no "Lỗi:" prefix in front of the server's message.
- Dates `dd/MM/yyyy`, date and time `dd/MM/yyyy HH:mm` (web `formatDate` / `formatDateTime`). Missing value: "—".
- Scores without trailing zeros: `8.5`, `10` (`formatScore`).
- Students in the server's order (Vietnamese names sort by given name). Search and filters hide rows but don't re-sort.
- Friendly, short instructions, as on the web: "Không đọc được ảnh. Chụp lại giúp mình nhé".

## 9. Accessibility

The web enforces these and so does the app:

- Touch targets at least 48dp (`Modifier.minimumInteractiveComponentSize()` is on by default for Material components; keep it). List cards are at least 56dp tall.
- Text contrast at least 4.5:1. That's why the tag colors above are darker than Material's or antd's defaults; don't swap them for lighter ones.
- Icon-only buttons have a Vietnamese `contentDescription` (web `aria-label`), e.g. "Thử lại", "Xoá ảnh", "Quay lại". Decorative icons use `contentDescription = null`.
- A `ListCard` reads as one item: `Modifier.semantics(mergeDescendants = true)` (OutlinedCard does this when clickable).
- Status is never shown by color alone: every tag has its label.
- Respect the system font size: `sp` for text, no fixed heights on text containers; check screens at the largest font size, in portrait and landscape.
- Animations are short and off when the system's "Remove animations" setting is on (web `prefers-reduced-motion`).

## 10. Current app vs this spec

What the app does today and needs to change to match:

| Area | Now | Should be |
| --- | --- | --- |
| UI toolkit | XML layouts, ViewBinding, Fragments | Compose screens, `ComponentActivity` |
| Navigation | `nav_graph.xml` with Safe Args | Navigation Compose, type-safe routes |
| Screen state | `LiveData` + `Event` wrapper | `StateFlow<UiState>` + `collectAsStateWithLifecycle()` |
| Brand color | `brand` `#1677FF` (antd default blue) | `primary` `#2563EB` |
| Colors | `res/values/colors.xml` (`brand`, `status_ok`, `status_warn`, …) | `ui/theme/Color.kt`, names from [section 1](#1-colors) |
| Dark mode | Not supported | Dark palette in `MissNgocTheme` |
| Landscape | Same layout stretched | Width-class layouts ([section 4](#4-layout-portrait-and-landscape)) |
| Cards | `CardView.Elevated` with shadow, 4–6dp margin | Outlined `ListCard`, 8dp gap |
| Status | Colored plain text; `UPLOADED`, `QUEUED`, `PROCESSING`, `NEEDS_REVIEW` all orange; `ABSENT` grey | `StatusTag` pills, one color per status ([section 5](#5-statuses)) |
| Score | Large number in brand color | `ScoreBadge` colored by ratio |
| Results summary | One sentence "N bài đã chấm · …" | `StatTile`s |
| Capture | Student name not emphasized | Name 30sp bold centered, 64dp "Chụp ảnh" button |
| Busy submission | Photo buttons always on | Disabled during `QUEUED` / `PROCESSING` |
| Search and filters | None | `SearchField` on Classes and Students, `StatusFilterChips` on Students |
| Notifications | None | Grading finished, upload failed ([section 7](#7-notifications)) |

## Checklist for a new screen or composable

- [ ] No `Color(0x…)`, `fontSize` or raw `dp` sizes outside `ui/theme/`: only theme values and `ui/components/`
- [ ] Split into `…Screen` (ViewModel, `collectAsStateWithLifecycle`) and `…Content` (state in, events out)
- [ ] Previews for phone portrait, phone landscape and dark mode
- [ ] Rotating keeps the scroll position, search text, form input and open dialogs
- [ ] Lists use `ListCard` in `AdaptiveList`; statuses use `StatusTag`; scores use `ScoreBadge`
- [ ] Labels match the web and `packages/core` word for word, from `strings.xml`
- [ ] Server error messages shown unchanged in a Snackbar
- [ ] Buttons for actions the server would refuse are disabled, with the reason shown
- [ ] Touch targets ≥ 48dp, icon buttons have a `contentDescription`
- [ ] Checked at the largest system font size
