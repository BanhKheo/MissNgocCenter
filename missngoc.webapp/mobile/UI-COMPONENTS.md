# Ms Ngoc Mobile: components

Shared composables in `core/designsystem/components/`. Tokens, type and shapes are defined in [UI-STYLE.md](UI-STYLE.md); screens that use these are in [UI-SCREENS.md](UI-SCREENS.md).

**Built (07/12/2026, phases 1 to 7):** `AssistantFab`, `AssistantOrb`, `AssistantWelcome`, `TypedText`, `WelcomePill`, `LocalFabSpace`, `SecureDialog`, `rememberPhotoPicker` and `SearchField(onSearch)` in phase 7; `AnswerBubbles`, `TitledPanel`, `KeyPreview`, `ImportScreen`, `rememberFilePicker`, `copyText` and `shareText` in phase 6; `FrozenTable`, `TableCell`, `TableHeader`, `MonthField`, `rememberFileSaver` and the snackbar action in phase 5; `FormScaffold`, `UnsavedGuard`, `DateField`, `TimeRangeField`, `CodeChips`, `SaveBar`, `SegmentedChoice`, `CheckboxRow`, `MultiChoiceChips` and `OverflowMenu` in phase 4; `ZoomablePhoto`, `AnswerCell` and the bottom bar badge in phase 3; `GridPaper`, `InkBlock`, `BubbleMeter`, `LoginArt`, `ListCard`, `StudentRow`, `AdaptiveList`, `LoadingCards`, `EmptyState`, `StatusTag`, `SubmissionStatusTag`, `ScoreBadge`, `StatTile`, `StatTileRow`, `PhotoThumb`, `CropBox`, the buttons, `ConfirmDialog`, `LabeledField`, `PasswordField`, `SearchField`, `SelectField`, `FilterMenu`, `Banner`, `MissNgocSnackbarHost`, `MissNgocBottomBar`, `MissNgocTabs`, `MissNgocTopBar`. Not yet built: the rest. Where the built code differs from this page, the difference is noted under the component.

Rules for every component:

- Stateless: values in, events out. No ViewModel, repository or navigation inside.
- `modifier: Modifier = Modifier` is the first optional parameter.
- Reads colors, type and shapes from the theme only.
- Has a `@Preview` per state listed here.
- Screens do not restyle Material components. If a variant is missing, add it here first.

## Inventory

Every component family in the web app, and what happens to it on Android.

| Web source | Android | Note |
| --- | --- | --- |
| `BubbleMeter` | `BubbleMeter` | Same fill rule |
| `MobileCards` | `ListCard`, `AdaptiveList`, `LoadingCards`, `EmptyState` | Split into parts |
| `PageHeader` | `MissNgocTopBar` | No breadcrumbs |
| `StatusTag` | `StatusTag` | |
| `buttons` | `PrimaryButton`, `SecondaryButton`, `AccentButton`, `DangerTextButton`, `RowAction`, `ConfirmDialog` | |
| `LoadError` | `Banner`, `LoadErrorBanner` | |
| `AuthImage` | `PhotoThumb`, `ZoomablePhoto` | Local files, and server photos through the signed-in client |
| Capture student row (`.capture-student`) | `StudentRow` | |
| `.score-badge` | `ScoreBadge` | |
| `.stat-tile` | `StatTile`, `StatTileRow` | |
| `.dash-ink` | `InkBlock` | |
| `LoginArt` | `LoginArt` | |
| Grid background | `GridPaper` | |
| antd `Form`, `Input` | `LabeledField`, `PasswordField`, `SearchField` | |
| `Select` | `SelectField`, `FilterMenu` | Short lists: menu. Long lists: searchable sheet |
| `DatePicker`, `TimePicker` | `DateField`, `TimeRangeField`, `MonthField` | Material pickers |
| `Tabs`, `Segmented` | `MissNgocTabs`, `SegmentedChoice` | |
| Gradebook, report table | `FrozenTable` | |
| `.att-chip` | `CodeChips` | |
| `.save-bar` | `SaveBar` | |
| `.answer-cell` | `AnswerCell` | |
| `.key-bubble` | `AnswerBubbles` | |
| `Modal` form | `FormScaffold` | Full screen or dialog |
| `message.*` | `MissNgocSnackbarHost` | |
| `CropBox` | `CropBox` | Same drag rules |
| `RouteBoundary` | Not needed | No lazily loaded routes |
| `AppSider`, `AppHeader`, `nav` | `MissNgocBottomBar`, `MissNgocShell`, Tài khoản screen | Bottom bar instead of the left menu |
| `ReviewBell` | Cần duyệt tab with badge | |
| `AssistantFab`, `AssistantWelcome`, `TypedText`, `SparkIcon` | `AssistantFab`, `AssistantWelcome`, `TypedText`, `AssistantOrb` | |
| `DslEditor` | `CodeEditor` | |
| `ImportModal` | `ImportScreen` | Students and answer keys |
| `ColorSwatch` | `ColorField` | |
| `useUnsavedGuard` | `UnsavedGuard` | |
| `PhoneQr` | Not ported | The user is already on the phone |

## Foundations

### `GridPaper`

Draws `bg` and 24dp grid lines behind its content, using `drawWithCache`. Lines are 1 physical px. Ignored by TalkBack.

```kotlin
@Composable
fun GridPaper(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit)
```

### `InkBlock`

`ink` surface, `Shape.Ink` corners, padding 22/20/24dp. Sets the content color to `inkText` and the focus color to `accent`. One per screen at most.

```kotlin
@Composable
fun InkBlock(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit)
```

### `BubbleMeter`

Progress as answer bubbles. Always placed next to the same numbers as text, so it is hidden from TalkBack.

| | On light | On ink |
| --- | --- | --- |
| Size, gap | 12dp, 4dp | 14dp, 6dp |
| Empty | 1.5dp `iconMuted` outline | 1.5dp `inkMuted` outline |
| Filled | `primary` | `accent` |
| Count | 10 | 30, in two rows of 15 |

Fill rule (`filledBubbles`, pure function, unit tested): 0 when `total` or `value` is 0; all when `value >= total`; otherwise rounded, but at least 1 and never all.

New bubbles animate as in [Motion](UI-STYLE.md#7-motion). On a narrow pane, ink bubbles wrap by available width instead of overflowing.

```kotlin
@Composable
fun BubbleMeter(value: Int, total: Int, modifier: Modifier = Modifier, count: Int = 10, onInk: Boolean = false)
```

### `LoginArt`

A `Canvas` port of the web illustration: 47 × 34 grid of 24-unit cells, circles of radius 9, letters A–D in the empty ones, and the 15 × 18 bulb pattern copied from `LoginArt.tsx`.

- Viewport 456 × 504 units centered on the bulb, scaled to fit inside `contentPadding` (status bar, the logo overlapping the bottom edge, side insets). The circles are tiled over the whole block at the same scale, past the sheet's 47 × 34 cells, so any size or padding is covered.
- `LoginArt(modifier, shape, contentPadding, finished)`. `finished = true` draws the end state (previews, tests). Decorative: no content description.
- Outlines `inkLine`, 1.2 units. Letters `inkMuted` at 45 %. Bulb dots `accent`; base dots `inkText`.
- Dot delay: `200 + (26 - row) * 55 + ((col * 7) % 5) * 24` ms, where `row` is the sheet row (8–25).
- Plays once per app start. Rotation or returning to Login shows the finished bulb.
- Draw on one canvas from one time value; do not create a composable per dot.

## Lists

### `ListCard`

Classes and exams. `surface`, 1dp `divider`, `Card` shape, padding 14/16dp, minimum height 56dp, no elevation.

Content, 4dp apart: title (`bodyLarge`, `heading`), meta (`bodySmall`, `muted`), tags in a `FlowRow` (6dp gap, 4dp above).

| State | Look |
| --- | --- |
| Pressed | `pressed` fill, `primary` border |
| Disabled | 60 % alpha, still clickable when there is a reason to explain |

The whole card is the button. No chevron or icon button inside.

```kotlin
@Composable
fun ListCard(
    title: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    meta: String? = null, dimmed: Boolean = false,
    tags: (@Composable FlowRowScope.() -> Unit)? = null,
    menu: (@Composable () -> Unit)? = null,
)
```

Built, one exception to "no icon button inside": `menu` puts an `OverflowMenu` beside the title, for the card menus the web has as row actions (Lưu trữ lớp / Mở lại lớp, Sửa bài kiểm tra). The card stays the button; the 48dp menu button is its own target.

### `StudentRow`

`surface`, 1dp `border`, `Field` shape, padding 14/16dp, minimum height 64dp.

Left to right: icon 22dp (`camera` in `iconMuted`, or filled `check-circle` in `successBright` when a photo exists on the server **or** the phone) → name (`titleSmall`, 2 lines at most) over code (`bodySmall`, `muted`; plus " · N trang" when above 1) → trailing `ScoreBadge` when scored (Bài làm only; Chụp bài shows no score), above the `StatusTag`. On Bài làm a menu button follows.

A `FAILED` paper adds its error as a muted line under the code, 2 lines at most. At font scale 1.5 or more, the trailing part moves under the name.

`onClick = null` when there is nothing to open: no ripple, no button role.

```kotlin
@Composable
fun StudentRow(item: StudentItem, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null)
```

Built in `Rows.kt` with plain values instead of `StudentItem`: `StudentRow(name, code, pages, done, modifier, onClick, error, extra, menu, trailing)`. Chụp bài and Bài làm pass their own tags and score as `trailing`.

### `AdaptiveList`

One column on compact width; `GridCells.Adaptive(320.dp)` on wider. Owns the 16dp padding, gaps, 720dp one-column limit (grids may fill the pane), system-bar insets, pull to refresh, and stable item keys.

Built: a `header` and `footer` span the full width (filters, status banners, "load more" errors). `onNearEnd` asks for the next page; `loadingMore` shows a spinner at the end. Pull to refresh is the separate `RefreshBox` around it.

### `LoadingCards`, `EmptyState`

- `LoadingCards`: 4 skeletons, the same height as the real item, `tableHead` bars at 55 % and 80 % width. One TalkBack label: "Đang tải danh sách lớp". Only when there is no cached data.
- `EmptyState`: centered, 32dp above, one line in `muted`, optional text button. No illustration.

| Case | Text | Action |
| --- | --- | --- |
| No classes | Chưa có lớp nào. Admin thêm lớp trên web. | |
| No exams | Lớp chưa có bài kiểm tra đang mở. | |
| No students | Lớp chưa có học sinh | |
| Search or filter hides all | Không tìm thấy học sinh phù hợp / Không có lớp nào phù hợp | Xoá bộ lọc |
| Load failed, nothing cached | Không tải được dữ liệu | Thử lại |

## Data display

### `StatusTag`

Pill `Surface`, padding 2/12dp, `labelMedium`, no border, not clickable. Colors: [Status tags](UI-STYLE.md#status-tags). Long labels wrap; the shape then becomes `Card`.

```kotlin
enum class TagTone { Neutral, Blue, Cyan, Gold, Green, Red, Orange, Purple }

@Composable fun StatusTag(label: String, tone: TagTone, modifier: Modifier = Modifier)
@Composable fun SubmissionStatusTag(item: StudentItem, modifier: Modifier = Modifier) // phone state first
```

### `ScoreBadge`

Minimum width 48dp, padding 2/10dp, `Small` shape, 15sp bold, `tnum`.

| `score / maxScore` | Background | Text |
| --- | --- | --- |
| ≥ 0.8 | `scoreHighBg` | `success` |
| ≥ 0.5 | `uncertainBg` | `text` |
| below | `errorRow` | `danger` |

TalkBack: "Điểm 8.5 trên 10". `maxScore <= 0` counts as ratio 0. `scoreTone()` is a pure, unit-tested function.

### `StatTile`, `StatTileRow`

`surface`, 1dp `border`, `Card` shape, padding 14dp. Label (`bodySmall`, `muted`) over value (`headlineMedium`). Tones: `heading`, `success`, `warning`. Tiles share the row equally, minimum 100dp each, 12dp apart, and wrap when they do not fit. Each reads as one item: "Cần duyệt, 2".

### `PhotoThumb`

72dp square, `Small` shape, `imageBg`, 1dp `border`, Coil `AsyncImage`, `contentDescription` "Ảnh bài làm".

### `PendingPhotoCard`

A photo on the phone. `PhotoThumb`, then status text, then actions.

| State | Look | Actions |
| --- | --- | --- |
| Waiting | `surface`, `cloud-upload` icon, "Đang chờ tải lên" | Delete |
| Refused | `errorRow`, server message in `danger` | Thử lại, Xoá |

Delete asks first (`ConfirmDialog`): the file exists nowhere else.

### `ZoomablePhoto`

Pinch, double tap and drag, up to 5×; buttons to zoom for people who cannot pinch. `imageBg` behind. Page tabs when there are several. Loading skeleton and retry.

Built twice: `PhotoViewer`, a full-screen dialog with Phóng to, Thu nhỏ and Đóng, for one photo; and `ZoomablePhoto(model, key, modifier)` in place (Duyệt bài), with 48dp Phóng to / Thu nhỏ buttons in a corner, zoom kept per photo across rotation, drag that pans only while zoomed, and "Thử lại" when the photo fails. Page tabs (`MissNgocTabs`, "Trang N") sit above it on Duyệt bài. `PhotoPreparing` covers the photo while it is resized. Server photos load through `LocalPhotoLoader`, the signed-in Coil loader.

### `CropBox`

Photo with a 2dp white frame, 45 % black outside, 28dp corner marks in 48dp touch areas. Drag a corner or the frame; never outside the photo, never below 10 %. Frame kept on rotation as fractions of the photo.

Built: `CropBox(model, aspect, value, onChange, modifier)`; the drag rule `applyDrag` is a pure, unit-tested function.

### `AnswerCell`

Minimum 64 × 52dp, `Small` shape, `border`; text questions span two columns. Uncertain: `uncertainBg`, `uncertainBorder`, icon. Right `success`, wrong `danger` plus "Đúng: X", each with an icon. Read as one item.

Built in `feature/review` (it shows a `CellLook` from the review rules), with `AnswerSheet`, the correction sheet. TalkBack reads, for example, "Câu 7, B, sai, Đúng: C, Không chắc".

### `FrozenTable`

Header row and first column stay; body scrolls both ways and only visible cells are composed. Cells at least 48 × 44dp, colors from the server, `tnum`. Each cell reads row name, column name and value. Used by Sổ điểm, Bảng điểm (wide) and import previews.

Built: `FrozenTable(rows, rowKey, frozen, scrolling, header, cell, modifier, top, bottom, listState, horizontal, contentPadding)` with `TableColumn(key, width)`. It is one `LazyColumn`: `top` scrolls away, the header is a `stickyHeader`, rows are lazy and all lines share one horizontal `ScrollState`, so the header and every row move together. Only rows are lazy; the columns of a visible row are all composed (a class has tens of columns, not thousands). The frozen part ends with a 2dp line. Rows are 48dp, the header 56dp, cells at least `TableCellMinWidth` (48dp) wide. `TableCell(text, description, fill, font, bold, alignStart, secondLine, onClick)` reads only its `description` ("An · 01/09 · T3: X") and is a button when it has `onClick`; `TableHeader(title, subtitle, fill, font, description, trailing, onClick)` is the header cell.

## Actions

| Component | Look | Use |
| --- | --- | --- |
| `PrimaryButton` | Pill, `primary`, 48dp | The screen's one main action |
| `PrimaryButton(size = Shoot)` | 64dp, 20sp, 24dp icon | Capture only |
| `SecondaryButton` | Pill, `surface`, 1dp `border`, `text` | Other actions |
| `AccentButton` | Pill, `accent`, `onAccent` | Main action inside an `InkBlock` (replaces `PrimaryButton` on that screen) |
| `MissNgocTextButton` | `primary` text | "Xoá bộ lọc", "Thử lại" in a banner |
| `DangerTextButton` | `danger` text | Confirm in destructive dialogs |
| `OverflowMenu` | 48dp "⋮" button opening a Material menu of `MenuAction(label, icon, danger, enabled, onClick)` | Top bar and card menus (`Menus.kt`); the description names the object: "Thao tác với buổi 12" |
| `RowAction` | 48dp `IconButton` | Retry, delete; description required |

All take `loading` and `enabled`. Labels never change while loading. Two buttons in a row share the width; they stack below 320dp or at font scale 1.5.

### `ConfirmDialog`

`AlertDialog`, `Panel` shape, title in `titleMedium`. Cancel on the left ("Huỷ"), a verb on the right ("Xoá", "Chấm lại"), never "OK" or "Có". Destructive: `DangerTextButton`. Open state lives in the ViewModel.

## Input

### `LabeledField`, `PasswordField`

Label **above** the field (`bodyMedium`), like the web's vertical forms; not Material's floating label. `OutlinedTextField`, `Field` shape, 48dp minimum, border `iconMuted`, focus `primary` 2dp, leading icon `iconMuted`. Error or hint text below.

- Username: no auto-capital, no autocorrect. Autofill types: username, current password, new password.
- `PasswordField`: show/hide button, "Hiện mật khẩu" / "Ẩn mật khẩu".
- Validate on submit, then live while an error shows.
- `ImeAction.Next` between fields, `Done` on the last submits.
- Text is kept with `rememberSaveable`, except passwords, which stay in the ViewModel only.

### `SearchField`

One line, `search` icon, clear button ("Xoá tìm kiếm"), `ImeAction.Search` hides the keyboard. Placeholders: "Tìm theo tên lớp", "Tìm theo tên hoặc mã học sinh". Filters as you type; ignores case and Vietnamese accents.

Built (phase 7): optional `onSearch`, run by the keyboard's search key, for lists searched on the server (Góp ý & báo lỗi).

### `SelectField`, `FilterMenu`

Built: `FilterToggle(label, checked, onChange, modifier, icon)` for on/off filters such as "Có lịch học hôm nay". `OptionSheet` takes an optional `footer` for an action under the list ("Chuyển" when moving a photo).

48dp, `Field` shape, value and down arrow. Up to 8 options: Material exposed dropdown. More: bottom sheet with search. `FilterMenu` is the compact pill version used in filter rows: `surface` and `border` when default, `primarySoft` and `primary` when set, with a clear button. Status options show counts: "Cần duyệt (3)".

### `DateField`, `TimeRangeField`, `MonthField`

Read-only fields that open Material pickers; values as `dd/MM/yyyy`, `HH:mm – HH:mm`, `MM/yyyy`. Dates are calendar dates, never shifted by time zone.

Built: `DateField(label, value, onChange, modifier, enabled, clearable)` and `TimeRangeField(label, start, end, onChange, modifier, enabled)`. Dates are `yyyy-MM-dd` strings; the picker's UTC midnight converts with `dateOfUtcMillis` / `utcMillisOf` (`core/util/Dates.kt`, no `java.time` on API 24). The range opens the start picker, then the end one. The Material time picker has no minute step, so a picked time is rounded down to 5 minutes (`fiveMinutes`), the web's `minuteStep={5}`. `MonthField(label, value, onChange, modifier, enabled)` takes `yyyy-MM`: a picker field that opens a dialog with "Năm trước" / "Năm sau" arrows and twelve "Tháng N" chips (Material has no month picker).

### `FormScaffold`, `UnsavedGuard`

`FormScaffold`: full-screen form with close, title and save action on compact; dialog of at most 560dp when wider. Error banner at the top. `UnsavedGuard(dirty)` intercepts Back, bottom tabs and logout with the web's dialog.

Built: `FormScaffold(title, onClose, onSave, saving, saveEnabled, error, content)` is a navigation route, not a dialog destination: on a wider window it draws a scrim and a card of at most 560dp with "Huỷ" / "Lưu" under the fields. The bottom bar is hidden on form routes. `FieldGroup(label, hint, error)` wraps a field that is not a text field; `CheckboxRow` and `MultiChoiceChips` are the web's `Checkbox` and `Checkbox.Group`. `UnsavedGuard(dirty, asking, onAsk, onStay, onLeave)` takes Back and the system gesture; the bottom bar is hidden on Buổi học, so tabs and logout cannot be reached with changes.

### `CodeChips`

Attendance and homework codes: bold code and label, 48dp target, `Field` shape, wraps. Selected: the code's own colors from the server, or `primary`. Tapping again clears. `Role.RadioButton` inside a named group: "Điểm danh {student}".

Built: `CodeChips(groupLabel, codes, selected, onTap, modifier, enabled)` with `CodeChip(code, label, fill, font)`; `serverColor("#RRGGBB")` turns the template's colors into `Color`, anything else gives the default look. Each chip reads "P, Có mặt" with "Đã chọn" / "Chưa chọn". An edited row gets `Modifier.editedLine(edited, color)` and the state "Đã sửa".

### `AnswerBubbles`

Circles of 30dp in 48dp targets, 1.5dp `iconMuted` outline; selected `primary` fill with `onPrimary` letter. Read-only keeps the fill at full strength. Label: "Câu 7, đáp án B".

Built (phase 6) in `core/designsystem/components/AnswerKeys.kt`: `AnswerBubbles(question, options, selected, onToggle, modifier, enabled)`. Each circle is a toggleable 48dp target that reads "Câu N, đáp án X" with "Đã chọn" / "Chưa chọn". The same file has `TitledPanel(title) { }`, the bordered panel with a small heading used for the key groups and the AI preview parts. `feature/answerkeys/KeyPreview.kt` has `KeyPreview`, `KeyItems` and `ExpandableKeys` for read-only keys (import preview, AI preview).

### `ColorField`

Swatch, `#RRGGBB` text field and a sheet with hue, saturation and brightness sliders; "Bỏ màu" where allowed.

Built (phase 8) in `core/designsystem/components/ColorField.kt`: `ColorField(label, value, onChange, modifier, allowClear, enabled)`. A 48dp swatch and a `#RRGGBB` field that accepts a typed color when it is valid (`normalizeHex`). The swatch opens a bottom sheet with a large sample, the three sliders (`hexToHsv`, `hsvToHex`), "Bỏ màu" when `allowClear`, and "Xong". The swatch reads the label and the color or "Không màu". Colors come from the server's templates (data), so they are the only colors outside the theme.

## Feedback

### `Banner`

Inline message at the top of content. `Panel` shape, 12/16dp padding, 16dp filled icon, optional text action. Colors: info blue, success green, warning gold, error red (tag tone pairs). Warning and info use a polite live region, error an assertive one.

| Situation | Tone | Text | Action |
| --- | --- | --- | --- |
| Refresh failed, cached data shown | Warning | Chưa cập nhật được danh sách lớp, đang hiện dữ liệu cũ | Thử lại |
| Load failed, nothing cached | Error | Không tải được danh sách lớp, then the error message | Thử lại |
| Just saved | Success | Vừa lưu ảnh cho {name} | Thêm trang |
| Paper being graded | Info | Bài đang được chấm, chờ chấm xong rồi thêm ảnh | |
| Temporary password | Info | Bạn đang dùng mật khẩu tạm… | |
| Login refused | Error | Server message | |

A failed refresh never removes data already on screen.

### `MissNgocSnackbarHost`

`ink` background, `inkText`, action in `accent`. One per `Scaffold`.

Built: one host in the shell, reached through `LocalMessenger` (`Messenger.show(text, long)`), so a message stays when the screen that sent it closes ("Đã lưu ảnh cho …" while the next student opens). For results of actions ("Đã lưu ảnh cho …", server refusals). Short; long when it has an action. Never `Toast`.

Built in phase 5: `Messenger.show(text, actionLabel, onAction)` shows a long message whose action runs when tapped ("Đã lưu {file}" with "Chia sẻ").

| Use a… | When |
| --- | --- |
| Field error | One input is wrong |
| Banner | A condition that lasts |
| Snackbar | The result of something just done |
| Dialog | A choice that cannot be undone |

### `SaveBar`

At the bottom, above the system bar, in place of the bottom bar: `surface`, 1dp `border`, `Panel` shape. Left: "3 học sinh có thay đổi chưa lưu" (polite live region). Right: "Bỏ thay đổi", "Lưu". Leaves 76dp on the right for the AI button on compact.

Built: `SaveBar(text, dirty, onDiscard, onSave, modifier, saving, saveLabel, saveEnabled)`. Phase 6 made `onDiscard` nullable (no "Bỏ thay đổi" when null, as on Đáp án), added `saveLabel` ("Lưu đáp án") and `saveEnabled` (defaults to `dirty`). Phase 7: while the Trợ lý AI button shows (`LocalFabSpace` > 0), the bar leaves 76dp free at its end so the button does not cover the save button.

### Progress

Known amount: text plus `BubbleMeter`. Unknown: 18dp spinner in a button, pull-to-refresh on lists. No full-screen spinner.

### File saving

Built in `feature/common/FileSaver.kt`: `rememberFileSaver()` returns a function that takes an `ExportedFile(path, name)` (already streamed to `cache/exports` by the repository, under the server's name from `Content-Disposition`). It opens the Android "save to" picker (`CreateDocument`) with that name, copies the file on the IO dispatcher, then shows "Đã lưu {name}" with "Chia sẻ", or "Không lưu được file". "Chia sẻ" sends the cached copy through the app's `FileProvider` (`exports/` cache path). Used by Sổ điểm, Bảng điểm and Bài kiểm tra.

### File picking and clipboard

Built (phase 6) in `feature/common/FilePicker.kt`: `rememberFilePicker(mimes, onPicked)` opens the system picker (`OpenDocument`) for the given types and gives back a `PickedFile(uri, name, size)` read through `describe(resolver, uri)`. The file is never copied: `ContentUriRequestBody` streams it from the `ContentResolver` into the multipart "file" part (chunked, no length). Size limits are the server's; its refusal message is shown. `copyText(context, label, text)` puts text on the clipboard and returns true only below API 33, where the app shows its own "Đã sao chép" (API 33+ shows the system's). `shareText` opens the share sheet.

Built (phase 7): `rememberPhotoPicker(remaining, onPicked)` opens the Android photo picker (`PickMultipleVisualMedia`; JPEG, PNG and WebP kept, as the web's file input) for at most `remaining` photos (Góp ý: 5 in all) and gives back `PickedFile`s, streamed the same way. No storage permission is needed.

### `SecureDialog`

Built (phase 7) in `SecureDialog.kt`: an `AlertDialog` that sets `FLAG_SECURE` on the activity and on the dialog's own window while it is open and clears it on close, so the temporary password cannot be captured by screenshots, screen recording or the recent-apps preview. Used for the login details after Cấp tài khoản and Đặt lại mật khẩu.

## Features

### `ImportScreen`

Built (phase 6) in `feature/imports/ImportScreen.kt`, a full-screen task on `FormScaffold` (bottom bar hidden). From top: the format card (columns with required marks, formats and examples), "Tải file mẫu", "Prompt cho AI" (bottom sheet with `PromptBox`: copy and share), the file row with "Chọn file", then the preview after the dry run: summary chips (`summaryChips`), invalid rows first with their errors, an "Cập nhật" tag on rows that change existing data, 50 rows at a time with "Xem thêm", and the answer-key `KeyPreview` when importing keys. The save button reads "Lưu N dòng" and is enabled only when the server says `canSave`. Used for Học sinh (CLS.AD) and Đáp án (EXAM.AD).

### `CodeEditor`

Monospace text field with line numbers, syntax colors, wavy underlines and a problem list that moves the cursor. Horizontal scroll, no autocorrect or suggestions. Highlighting runs off the main thread for long sources.

Built (phase 8) in `core/designsystem/components/CodeEditor.kt`: `CodeEditor(value: TextFieldValue, onValueChange, highlight, marks, label, modifier, controller, readOnly)`. A `BasicTextField` in monospace 14sp on 22sp lines, with a gutter of line numbers (hidden from TalkBack), horizontal and vertical scroll. `highlight(text)` returns the colored spans (the screen passes the ExamDSL tokenizer, `tokenize` in `DslRules.kt`, with the `code*` theme colors); above 3,000 characters it runs on `Dispatchers.Default`. `marks` (line → `CodeMark(from, to, error)`) draw wavy underlines, red for errors and amber for warnings. The keyboard is asked for no suggestions or autocorrect (`TYPE_TEXT_FLAG_NO_SUGGESTIONS`). `CodeEditorController.reveal(line)` scrolls to a line; the problem list sets the selection through `problemSelection`.

### `AssistantFab`, `AssistantWelcome`

FAB: 52dp circle, `accent`, spark icon in `onAccent`, "Mở Trợ lý AI"; Material's default FAB shadow. Welcome: orb (slow turn; still when animations are removed), four suggestion pills, typed greeting (shown at once when animations are removed).

Built (phase 7) in `Assistant.kt`: `AssistantFab(onClick)`, `AssistantOrb(size, animate)`, `AssistantWelcome(greeting, greetingChars, question, questionChars, greetingDelayMs, questionDelayMs, pills, disabled, …)` with `WelcomePill` items, and `TypedText(text, chars, modifier, delayMs, stepMs, …, restartKey)`. `TypedText` gets the text already split into characters (`typedChars`: `BreakIterator` on NFC text, so Vietnamese marks are never split), types one every `stepMs` (34 ms) after `delayMs` (the greeting starts after 1.1 s) and keeps the untyped rest invisible in place, so lines do not move; TalkBack reads the whole text at once. The shell places the FAB in its `Scaffold` and provides `LocalFabSpace` (84dp while it shows, else 0), which `AdaptiveList` and `FrozenTable` add to their bottom padding. The chat itself is `AssistantSheet` in `feature/assistant`, an overlay of the shell.

## Navigation

### `MissNgocShell`

`Scaffold` with `MissNgocTopBar`, content, `MissNgocBottomBar` and the AI button. Receives a ready list of tabs; permissions are decided outside.

### `MissNgocBottomBar`

Bottom bar with a notch and a raised center button, after style 06 "Center FAB" in the reference image. The soft highlight behind the selected icon follows Material 3 (and style 05). The image's purple, gradient and gray shades are not copied; colors are ours.

| Part | Spec |
| --- | --- |
| Bar | `surface`, full width, 72dp plus the navigation-bar inset, 22dp top corners, 1dp `divider` along the top edge and notch, shadow 8dp |
| Notch | Smooth curve around the center button, 36dp radius, 8dp rounded shoulders. No notch when there is no center button |
| Center button | 56dp circle, `primary`, `camera` icon 26dp in `onPrimary`, center on the bar's top edge (half above), shadow 4dp; label "Chụp bài" below it, level with the others |
| Item | Equal width, 48dp target or more; icon 24dp over label 12sp |
| Normal | Outlined icon and label in `muted`, weight 500 |
| Selected | Icon and label in `primary`, label weight 700, 56 × 32dp `primarySoft` pill behind the icon |
| Center selected | Label in `primary`, weight 700; 3dp `primarySoft` ring around the button |
| Pressed | `pressed` ripple inside the pill; center button darkens by 10 % |
| Badge | `badge` fill, white 11sp 700, "9+" above 9; unread dot 8dp |
| Short height | 56dp bar, icon beside label, center button 48dp raised by 12dp |
| Wide (over 640dp) | Bar full width, items centered within 640dp |
| Large font | Labels may use 2 lines and the bar grows; never truncated or hidden |

Motion: selected pill grows 150 ms; the bar slides in or out in 220 ms when a task opens or closes; none when animations are removed.

Accessibility: items are `Role.Tab` with `selected`; the group is named "Điều hướng chính". Badge reads "Cần duyệt, 3 bài"; dot reads "Tài khoản, có phản hồi mới". Reading order is left to right, with Chụp bài in the middle. The center button's touch area includes its raised half.

```kotlin
data class BottomTab(val route: Any, val label: Int, val icon: Int, val badge: TabBadge = TabBadge.None)

@Composable
fun MissNgocBottomBar(
    tabs: List<BottomTab>,
    center: BottomTab?,            // null: flat bar without notch
    selected: Any?,
    onSelect: (BottomTab) -> Unit,
    modifier: Modifier = Modifier,
)
```

Previews: staff, teacher, badge 12, selected center, short landscape, tablet, font scale 2.0.

### `MissNgocTabs`, `SegmentedChoice`

Scrollable Material tabs, 14sp 600 on compact, selected `primary` with a 2dp line. `SegmentedChoice` for two or three options of equal weight.

### `MissNgocTopBar`

`surface`, 1dp `divider` below, no elevation. Back ("Quay lại") on deeper screens, nothing on tabs. Title `titleLarge`, one line with ellipsis; subtitle `bodySmall`, `muted`. At most one icon action plus an overflow menu.

Height 72dp. On a short screen (height class Compact): 56dp, title `titleMedium`, subtitle hidden. The bar stays in place while lists scroll.
