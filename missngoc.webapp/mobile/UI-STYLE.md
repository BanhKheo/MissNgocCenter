# Ms Ngoc Mobile: design system

Design rules for the Android app (Jetpack Compose, Material 3): brand, color, type, shape, motion, icons, wording and accessibility.

> **Status (08/12/2026): built.** Every screen is Compose with this theme; the XML layouts are removed. [Section 13](#13-current-app-vs-this-spec) records what the XML app looked like before.
>
> This version replaces the 29/11/2026 spec. That one described an earlier web palette (`#2563EB`, light and dark, Roboto) which the web no longer uses.

| File | Read it for |
| --- | --- |
| **UI-STYLE.md** (this file) | Foundations: tokens, brand, wording, icons, motion, accessibility |
| [UI-COMPONENTS.md](UI-COMPONENTS.md) | Every shared composable: look, states, signature |
| [WEB-PARITY.md](WEB-PARITY.md) | Every web function and where it is in the app |
| [UI-SCREENS.md](UI-SCREENS.md) | Every screen in portrait and landscape, flows, server rules |
| [README.md](README.md) | Setup, architecture, data, course requirements |
| [SKILL.md](SKILL.md) | Entry point for AI coding agents |

## 1. Product context

Ms Ngoc is an English center ("Anh ngữ Ms. Ngọc"). Staff photograph paper multiple-choice answer sheets, AI reads them, and staff review the uncertain answers. The Android app has the same functions as the web and is used the same way. Its most frequent job decides the priorities: **photograph a class's answer sheets quickly, in a classroom with weak Wi-Fi, without attaching a photo to the wrong student.**

Design consequences:

- Used standing up, often one-handed, under time pressure: large targets, one main action per screen.
- The student's name is the largest text on the Capture screen.
- Photos kept on the phone are always visible as such. The user never wonders whether a photo was lost.
- Staff use both products: same colors, same words, same status labels as the web.

### Sources

Values below are copied from these files, not estimated. The web wins unless [section 12](#12-decisions-for-review) says otherwise.

| What | Source |
| --- | --- |
| Colors, fonts, control sizes | [theme.ts](../apps/web/src/theme.ts) |
| Card, tag, tile, capture, login and bubble styles; motion | [styles.css](../apps/web/src/styles.css) |
| Shared components | [components/](../apps/web/src/components/) |
| Login illustration | [LoginArt.tsx](../apps/web/src/views/auth/LoginArt.tsx) |
| Status labels | [domain.ts](../packages/core/src/domain.ts) |
| Pale tag backgrounds | antd 6.6.6 preset colors |
| Logo | [logo.webp](../apps/web/public/logo.webp) |

No Figma file, brand guideline or slide deck was provided.

## 2. The idea: ink on an answer sheet

The web theme describes its own concept: *a multiple-choice answer sheet; blue ink on grid paper, with light-bulb yellow as the accent.* The bulb comes from the center's logo. Five motifs carry the brand. Use them where listed and nowhere else.

| Motif | What it looks like | Where it appears |
| --- | --- | --- |
| **Grid paper** | `bg` with 24dp squares, 1px `grid` lines | Background of every screen. Cards, bars and dialogs cover it so text never sits on lines unless it is large |
| **Ink block** | Solid `ink` block with one tight corner (22/22/22/6dp) | Login header, Tổng quan, grading on Bài làm |
| **Bubbles** | Small circles, filled like a marked answer | Progress: photos taken, papers graded; answer-key choices |
| **Bulb yellow** | `accent` fill with `onAccent` text | One accent action per ink block, the AI button, filled bubbles on ink |
| **Round display type** | Baloo 2, the rounded letters of the logo | Titles and big numbers |

Login is the memorable moment: the answer sheet fills itself in, bottom to top, until it becomes the light bulb. The other screens stay quiet, because they are work screens.

### Not part of this brand

Gradients, photos as backgrounds, texture other than the grid, glass or blur, emoji, card shadows, colored left borders on cards, Material You dynamic color. The purple/blue orb is used only on the AI assistant's welcome screen. Colors chosen by the center (gradebook, reports, attendance codes) come from the server and are shown as they are.

## 3. Colors

`core/designsystem/theme/Color.kt` is the only place with hex values. The app is **light only**, like the web ([decision D1](#12-decisions-for-review)).

### Brand and ink

| Token | Value | Use |
| --- | --- | --- |
| `primary` | `#1F44B5` | Main button, center button and selected tab of the bottom bar, links, selected chip, focus border, filled bubble |
| `onPrimary` | `#FFFFFF` | Text on `primary` |
| `primarySoft` | `#E3EAFB` | Selected chip background, soft highlight |
| `accent` | `#FFC83D` | Bulb yellow. Only as a fill, or on `ink` |
| `onAccent` | `#14205A` | Text on `accent` |
| `ink` | `#17307F` | Ink blocks, Snackbar background |
| `inkText` | `#F4F7FF` | Main text on `ink` |
| `inkMuted` | `#B9C7F0` | Secondary text and empty bubbles on `ink` |
| `inkLine` | white 16 % (`0x29FFFFFF`) | Circle outlines on `ink` |

### Neutrals

| Token | Value | Use |
| --- | --- | --- |
| `bg` | `#EFF3FB` | Screen background under the grid |
| `grid` | `#1F44B5` at 7 % (`0x121F44B5`) | Grid lines |
| `surface` | `#FFFFFF` | Cards, top bar, bottom bar, dialogs, sheets, fields |
| `tableHead` | `#F3F6FD` | Soft neutral fill, skeleton bars |
| `pressed` | `#E6ECF9` | Pressed card |
| `imageBg` | `#F7F9FE` | Behind photo thumbnails |
| `heading` | `#14205A` | Titles, card titles, big numbers |
| `text` | `#1D2747` | Body text |
| `muted` | `#5A6688` | Secondary text, placeholders, hints |
| `iconMuted` | `#7C87A9` | Inactive icons, **field borders**, empty bubbles |
| `border` | `#CBD5EA` | Student rows, stat tiles, large cards, secondary buttons |
| `divider` | `#E2E8F5` | List-card border, top-bar line |

### Meaning

| Token | Value | Use |
| --- | --- | --- |
| `success` | `#137536` | Good numbers, high score |
| `successBright` | `#52C41A` | "Has photo" check icon only |
| `warning` | `#B45309` | "Needs review" number above 0 |
| `danger` | `#C62828` | Errors, delete, low score |
| `scoreHighBg` | `#DCFCE7` | High score background |
| `uncertainBg` | `#FFF2CC` | Middle score background |
| `errorRow` | `#FFF1F0` | Low score background, failed-upload card |

### Feature colors

Used only by the named feature.

| Token | Value | Use |
| --- | --- | --- |
| `uncertainBorder` | `#F0B400` | Uncertain answer cell |
| `badge` | `#C62828` | Cần duyệt count, unread dot |
| `chatBg` | `#FBFBFD` | AI assistant background |
| `chatPill` | `#F0F1F5` | AI suggestion |
| `chatFrom` | `#1668D8` | AI greeting gradient start |
| `chatTo` | `#8A3FD6` | AI greeting gradient end |
| `orbCyan` | `#5FF0EE` | AI orb |
| `orbSky` | `#7CC4FB` | AI orb |
| `orbIce` | `#D5F1FF` | AI orb |
| `orbBlue` | `#3F7BFF` | AI orb |
| `orbViolet` | `#8B6BFF` | AI orb |
| `orbPink` | `#E43BF0` | AI orb |
| `codeKeyword` | `#0F766E` | ExamDSL source |
| `codeString` | `#9A3412` | ExamDSL source |
| `codeNumber` | `#1F44B5` | ExamDSL source |
| `codeLetter` | `#7C3AED` | ExamDSL source |
| `codeColor` | `#BE185D` | ExamDSL source |
| `codeComment` | `#6B7280` | ExamDSL source |

Cells colored by the server: if the text contrast is below 4.5:1, draw the text in `text` or white, whichever is higher; keep the background.

### Status tags

| Tone | Text token | Text | Background |
| --- | --- | --- | --- |
| Neutral | `text` | `#1D2747` | `#F5F5F5` |
| Blue | `tagBlue` | `#0B5BD3` | `#E6F4FF` |
| Cyan | `tagCyan` | `#006D75` | `#E6FFFB` |
| Gold | `tagGold` | `#8C5A00` | `#FFFBE6` |
| Green | `tagGreen` | `#237804` | `#F6FFED` |
| Red | `tagRed` | `#A8071A` | `#FFF1F0` |
| Orange | `tagOrange` | `#AD4E00` | `#FFF7E6` |
| Purple | `tagPurple` | `#531DAB` | `#F9F0FF` |

### Contrast (measured, WCAG 2.x)

| Pair | Ratio | Allowed for |
| --- | --- | --- |
| `onPrimary` on `primary` | 8.23 | Any text |
| `text` on `surface` | 14.65 | Any text |
| `muted` on `surface` / `bg` | 5.69 / 5.12 | Any text |
| `inkMuted` on `ink` | 7.07 | Any text |
| `onAccent` on `accent` | 9.81 | Any text |
| `accent` on `ink` | 7.69 | Any text, bubbles |
| All eight tag tones | 5.09 or more | Any text |
| `success` / `danger` on their score backgrounds | 5.27 / 5.11 | Any text |
| `iconMuted` on `surface` / `bg` | 3.56 / 3.20 | Icons and borders only, **never text** |
| `successBright` on `surface` | 2.27 | Only beside a text label that says the same |
| `accent` on `surface` | 1.55 | **Never** as text, icon or border on a light background |

### Material 3 mapping

Every slot a Material component can read must be set; otherwise Material's default lavender appears in dialogs, chips and menus.

```kotlin
internal val MissNgocColorScheme = lightColorScheme(
    primary = Primary, onPrimary = OnPrimary,
    primaryContainer = PrimarySoft, onPrimaryContainer = Primary,
    secondary = Primary, onSecondary = OnPrimary,
    secondaryContainer = PrimarySoft, onSecondaryContainer = Primary, // selected FilterChip
    tertiary = Accent, onTertiary = OnAccent,
    tertiaryContainer = Accent, onTertiaryContainer = OnAccent,
    background = Bg, onBackground = Text,
    surface = Surface, onSurface = Text,
    surfaceVariant = TableHead, onSurfaceVariant = Muted,
    surfaceDim = Bg, surfaceBright = Surface, surfaceTint = Surface,
    surfaceContainerLowest = Surface, surfaceContainerLow = Surface,
    surfaceContainer = Surface, surfaceContainerHigh = Surface, surfaceContainerHighest = Surface,
    outline = IconMuted,       // text-field border, 3:1
    outlineVariant = Divider,
    error = Danger, onError = OnPrimary, errorContainer = ErrorRow, onErrorContainer = Danger,
    inverseSurface = Ink, inverseOnSurface = InkText, inversePrimary = Accent, // Snackbar
)
```

Tokens without a Material slot (`heading`, `muted`, `ink…`, score and tag colors) live in an `@Immutable data class MissNgocColors`, provided by a `staticCompositionLocalOf` and read as `MissNgocTheme.colors.muted`.

## 4. Typography

| Family | Weights to bundle | Use |
| --- | --- | --- |
| **Baloo 2** | Bold 700, ExtraBold 800 | Titles, big numbers (`FontDisplay`) |
| **Be Vietnam Pro** | 400, 500, 600, 700 | Everything else (`FontBody`) |

Both cover Vietnamese and are under the SIL Open Font License. Bundle **static `.ttf` files** in `res/font/` and include both license texts. The web's `.woff2` files do not work on Android, and variable fonts need API 26 while minSdk is 24. Do not use downloadable fonts: the app must look right offline. Fonts not yet in the repo: [open item O2](#12-decisions-for-review).

| Style | Font, size, weight | Line height | Use |
| --- | --- | --- | --- |
| `displayMedium` | Baloo 2, 44sp, 800, −0.02em | 1.1 | "Ms Ngoc" on Login |
| `displaySmall` | Baloo 2, 32sp, 700, −0.015em | 1.15 | Lead number on an ink block |
| `headlineLarge` | Be Vietnam Pro, 30sp, 700 | 1.2 | **Student name on Capture** |
| `headlineMedium` | Baloo 2, 30sp, 700, `tnum` | 1.2 | Stat tile value |
| `titleLarge` | Baloo 2, 26sp, 700, −0.01em | 1.25 | Screen title |
| `titleMedium` | Baloo 2, 19sp, 700 | 1.3 | Panel and dialog title; screen title on short screens |
| `titleSmall` | Be Vietnam Pro, 17sp, 600 | 1.35 | Student name in a row; Login tagline (400) |
| `bodyLarge` | Be Vietnam Pro, 16sp, 700 | 1.4 | List-card title, progress label (600) |
| `bodyMedium` | Be Vietnam Pro, 15sp, 400 | 23sp | Body, field text |
| `bodySmall` | Be Vietnam Pro, 13sp, 400 | 1.5 | Meta line, hint, student code, tile label |
| `labelLarge` | Be Vietnam Pro, 15sp, 600 | 1.4 | Buttons |
| `labelMedium` | Be Vietnam Pro, 12sp, 600 | 20sp | Tags |

- The "take photo" button uses 20sp, 600 (`MissNgocTheme.typeExtras.shootButton`).
- `includeFontPadding = false` is not used: Vietnamese stacked marks (Ễ, Ộ) must not be clipped. Use `LineHeightStyle(alignment = Center, trim = None)`.
- Numbers that change or align in columns use `fontFeatureSettings = "tnum"`.
- Never shrink text to fit. Names wrap up to 3 lines on Capture and 2 lines in lists, then end with an ellipsis.

## 5. Spacing, shape, depth

| Item | Value |
| --- | --- |
| Spacing steps | 4, 6, 8, 12, 16, 20, 24, 28 dp |
| Screen side padding | 16dp (Login form 20dp) |
| List-card padding / gap | 14dp vertical, 16dp horizontal / 8dp |
| Student-row padding / gap | 14dp vertical, 16dp horizontal, 12dp icon gap / 6dp |
| Stat-tile padding / gap | 14dp / 12dp |
| Ink block padding | 22dp top, 20dp sides, 24dp bottom |
| Max content width | 720dp for text columns, 640dp for Chụp (stacked), 400dp for the Login form |

| Shape | Radius | Use |
| --- | --- | --- |
| `Pill` | 50 % | All buttons, tags, chips |
| `Small` | 8dp | Score badge, photo thumbnail |
| `Field` | 10dp | Text fields, student rows |
| `Card` | 12dp | List cards, stat tiles, skeletons |
| `Panel` | 14dp | Dialogs, large cards, banners |
| `Ink` | 22 / 22 / 22 / 6dp (bottom-start tight) | Ink block |

Depth comes from borders, not shadows: every surface has `0.dp` elevation and a 1dp border. Shadows only on things that float above content: the bottom bar (8dp), its center button (4dp), the AI button, dialogs and menus. Shadow color is `ink` at 18 %.

Heights: bottom bar 72dp (56dp on short screens), buttons and fields 48dp minimum, main capture button 64dp, list card 56dp minimum, student row 64dp minimum, tag 24dp.

## 6. Backgrounds and imagery

- `GridPaper` draws the grid behind the content. It does not scroll, so lists move over still paper.
- No full-bleed imagery. The only photos are answer sheets, shown as thumbnails on `imageBg` with a 1dp `border`, cropped with `ContentScale.Crop` in lists and uncropped (`Fit`) when enlarged.
- Scrim behind dialogs and sheets: black 45 %.
- Transparency is used only for `grid`, `inkLine`, the scrim and disabled states.

## 7. Motion

Motion shows that something was filled in or that a screen changed level. Nothing loops except the progress spinner, the skeleton and the AI orb.

| Moment | Spec |
| --- | --- |
| Easing | `CubicBezierEasing(0.2f, 0f, 0f, 1f)` everywhere |
| Press feedback | 150 ms: background to `pressed`, border to `primary` |
| Bubble fill | 320 ms each, 22 ms stagger, scale 0.6 → 1 |
| Login bulb | 360 ms per dot, scale 0.2 → 1 and fade, bottom row first; total about 1.65 s, once per app start |
| Screen change | 220 ms horizontal slide plus fade between list levels; fade between bottom tabs |
| Skeleton | Alpha 0.5 ↔ 1, 900 ms |

When the system's animator duration scale is 0 ("Remove animations"): show final states immediately, no skeleton pulse, no slides. Login shows the finished bulb. Never delay input for an animation.

## 8. States

| State | Treatment |
| --- | --- |
| Pressed | Card or row: `pressed` fill and `primary` border. Filled button: 10 % black overlay. No size change |
| Focused (keyboard, switch access) | 2dp `primary` outline, 2dp offset; on ink, `accent` |
| Selected chip | `primarySoft` fill, `primary` text, 1dp `primary` border, check icon |
| Disabled | 38 % content on 12 % container (Material default), with the reason as a hint below |
| Loading button | Disabled, 18dp spinner before the same label; width does not change |
| Error field | `danger` border, message below |
| Hover (mouse, ChromeOS) | Same as pressed, fill only |

## 9. Wording

All user text is Vietnamese, in `strings.xml`. Code and resource names are English.

**Voice:** a helpful colleague. Short, concrete, calm. Says what happened and what to do next. The app does not refer to itself; it addresses the user as "bạn" only when needed, and may say "giúp mình nhé" when asking for a retake, as the web does.

| Do | Don't |
| --- | --- |
| "Không đọc được ảnh. Chụp lại giúp mình nhé" | "Lỗi: decode failed!" |
| "Chưa tải được: ảnh được giữ lại và sẽ tự tải khi có mạng" | "Upload thất bại" |
| "Chấm 12 bài mới" (the button says how many) | "Bắt đầu" |
| "Đã chụp đủ cả lớp" | "Hoàn thành xuất sắc 🎉" |

Rules:

- Sentence case. No emoji or "Lỗi:" prefix. No exclamation marks, except in texts copied from the web (the AI greeting, the feedback thanks). No full stop at the end of a label or single-sentence message.
- A button names its action; the same action keeps its name in the confirmation and the result ("Xoá" → "Đã xoá ảnh").
- Spell "Huỷ", "Xoá", "Lưu trữ" as the web does.
- The server's `message` is shown unchanged.
- Dates `dd/MM/yyyy`; date and time `dd/MM/yyyy HH:mm`; missing value "—". Scores without trailing zeros (`8.5`, `10`). Counts as `12/30`.
- Product name in the interface: **Ms Ngoc**. Package and code names stay `missngoc`.

### Strings that change to match the web

| Resource | Now | New |
| --- | --- | --- |
| `app_name` | MissNgoc | Ms Ngoc |
| `login_title` | Chấm bài MissNgoc | Ms Ngoc |
| `login_subtitle` | Đăng nhập bằng tài khoản trung tâm cấp | Chấm bài trắc nghiệm |
| `login_forgot` (new) | | Quên mật khẩu? Liên hệ Admin |
| `login_required` | Nhập tên đăng nhập và mật khẩu | Two field errors: "Nhập tên đăng nhập" / "Nhập mật khẩu" |
| `change_password_hint` | Tài khoản mới cấp cần đổi mật khẩu trước khi dùng. | Bạn đang dùng mật khẩu tạm do Admin cấp. Hãy đặt mật khẩu mới trước khi bắt đầu. |
| `save` (Change password) | Lưu | Lưu mật khẩu mới |
| `password_too_short` | Mật khẩu mới phải có ít nhất 8 ký tự | Ít nhất 8 ký tự |
| `password_mismatch` | Hai lần nhập mật khẩu mới không giống nhau | Hai mật khẩu chưa khớp |
| `take_photo` | Chụp ảnh | Chụp bài, or "Chụp thêm trang" when the student has photos |
| `pick_photo` | Chọn ảnh | Chọn ảnh có sẵn |
| `grade_new` | Chấm bài mới | "Chấm %d bài mới" when above 0, otherwise "Chấm bài mới" (disabled) |
| `run_progress` | Đã chấm %d/%d bài | Đang chấm %d/%d bài… |
| `review_on_web`, `manual_exam_on_web` | … trên web | Removed: the app does both |
| `regrade_confirm` | Chấm lại tất cả bài đã có ảnh? … | Title "Chấm lại %d bài?", body "AI sẽ đọc lại mọi bài có ảnh. Các câu đã sửa khi duyệt sẽ bị thay bằng kết quả mới." |
| `offline_cached` | Không kết nối được máy chủ. Đang hiện dữ liệu đã lưu. | Banner "Chưa cập nhật được %s, đang hiện dữ liệu cũ" with "Thử lại" |

## 10. Statuses

Labels come from `SUBMISSION_STATUS_LABEL`; tones from [StatusTag.tsx](../apps/web/src/components/StatusTag.tsx).

| API value | Label | Tone |
| --- | --- | --- |
| `NO_IMAGE` | Chưa có ảnh | Neutral |
| `UPLOADED` | Đã có ảnh | Blue |
| `QUEUED` | Trong hàng đợi | Cyan |
| `PROCESSING` | Đang đọc ảnh | Blue (antd `processing`; same colors as `UPLOADED`, only the label differs) |
| `NEEDS_REVIEW` | Cần duyệt | Gold |
| `GRADED` | Đã chấm | Green |
| `FAILED` | Lỗi | Red, with `lastError` as a muted line below (the web uses a tooltip) |
| `ABSENT` | Vắng | Purple |
| Offline, not known yet (app only) | Chưa rõ | Neutral |

A photo still on the phone replaces the server status, because it matters more to the person holding the phone:

| Phone state | Label | Tone |
| --- | --- | --- |
| Waiting | Chờ tải | Orange |
| Refused by the server | Tải ảnh lỗi | Red |

If a student has both, show "Tải ảnh lỗi": it needs an action.

Other tags: `MANUAL` exam → "Nhập điểm tay", Purple. Student no longer in class → "Đã rời lớp", Neutral. `nameMismatch` → "Tên trên bài khác", Orange.

## 11. Icons, logo and accessibility

### Icons

The web uses Ant Design Icons, outlined. The app uses **the same icons**, converted from the SVG files already installed in the monorepo root's `node_modules/@ant-design/icons-svg` (MIT; not in `missngoc.webapp/node_modules`) to Android vector drawables named `ic_<name>`. Do not add Material's extended icon library, icon fonts, emoji or text characters as icons, and do not draw icons by hand.

| Use | Icon |
| --- | --- |
| Take photo / student without photo | `camera` |
| Student with photo | `check-circle` (filled) |
| Pick from gallery | `picture` |
| Waiting to upload | `cloud-upload` |
| Search / clear | `search` / `close-circle` (filled) |
| Back / overflow menu | `arrow-left` / `more` |
| Grade new / regrade all | `thunderbolt` / `redo` |
| Retry, refresh / delete | `reload` / `delete` |
| Username / password | `user` / `lock` |
| Show / hide password | `eye` / `eye-invisible` |
| Log out | `logout` |
| Tài khoản list | `right`, `team`, `safety`, `bg-colors`, `table`, `audit`, `comment` |
| Bottom bar | `appstore`, `team`, `camera`, `bell`, `file-text`, `user` |
| Help, password, feedback | `question-circle`, `key`, `comment` |
| Add, edit, save, archive, reopen | `plus`, `edit`, `save`, `inbox`, `undo` |
| Student added, moved, left | `user-add`, `swap`, `user-delete` |
| Session, gradebook, report | `calendar`, `table`, `book` |
| Excel, download, upload, copy, send | `file-excel`, `download`, `upload`, `copy`, `send` |
| Right, wrong, uncertain, skip | `check`, `close`, `exclamation-circle`, `step-forward` |
| AI assistant | the web's own spark ([SparkIcon.tsx](../apps/web/src/components/SparkIcon.tsx)) |
| Banner: info, warning, error, success | `info-circle`, `exclamation-circle`, `close-circle`, `check-circle` (filled) |

Sizes: 24dp in the top and bottom bars (26dp on the center button), 22dp in student rows, 18dp in buttons, 16dp in banners and fields. Color follows the text beside it; inactive icons use `iconMuted`.

### Logo

- File: `logo.webp`, copied to `res/drawable-nodpi/`. Always a circle (`CircleShape`), never recolored, stretched, redrawn or animated.
- The file is only **96 × 96 px**. At 72dp on a typical phone it needs about 216 px, so it will look soft until [open item O1](#12-decisions-for-review) is resolved.
- The current launcher icon (blue circle with a check) is not the center's logo. It stays until a large logo is supplied. Nobody should redraw the logo to fill the gap.
- Notification small icon: the white `check-circle` outline icon, not the logo.

### Accessibility

- Touch targets 48dp or more, 8dp apart.
- Text 4.5:1 or more; borders that identify a control and meaningful icons 3:1 or more.
- Status is never color alone: each tag, score and bubble row has text.
- Icon-only buttons have a Vietnamese `contentDescription`; decorative art, bubbles and the grid have none.
- A card or row reads as one item: name, code, status, score. Progress text is a polite live region.
- Correct at 200 % font size: text containers have no fixed height, tiles wrap, button rows stack.
- Screen title is marked `heading()`. Reading order equals visual order, in both panes.
- Field errors use `Modifier.semantics { error(…) }` and focus moves to the first invalid field.

## 12. Decisions for review

Decided: **same functions as the web, used the same way** (01/12/2026). This replaces the earlier capture-and-grade scope.

Defaults below are used unless you say otherwise.

| # | Question | Default in these docs | Why |
| --- | --- | --- | --- |
| D1 | Dark mode? | **No, light only** | The web has none |
| D2 | Copy the web's fonts? | **Yes**, bundle 6 static files | The type is a large part of the brand |
| D3 | Bubbles for class photo progress? | **Yes** | The web uses a plain bar here; bubbles are the brand's own progress form |
| D4 | Open offline with saved data? | **Yes**, for capturing | The web blocks; the current app already allows it |
| D5 | Store other data on the phone (gradebook, student phones)? | **No** | Privacy; they need the server anyway |
| D6 | Separate Gradle modules? | **No**, one package per feature | The course accepts "module or class"; simpler to build |
| D7 | Which bottom bar from the reference image? | **06 Center FAB**, with a soft highlight on the selected tab | Chụp bài is the one main action; the raised button makes it reachable with either thumb |
| D8 | Bottom bar on focused tasks? | **Hidden** | Those screens have their own bottom action; two bars would cover the photo and the list |

| # | Open item | Needed from |
| --- | --- | --- |
| O1 | Large logo: SVG, or PNG of at least 512 px | Center owner |
| O2 | Static TTF files for Baloo 2 and Be Vietnam Pro, from Google Fonts, in phase 1 | Developer |
| O3 | Confirm the course accepts a light-only theme | You |
| O4 | Deadline, to choose which phases are in the submission | You |
| O5 | ExamDSL from a phone in development: the compiler must listen on the LAN, not only on the PC | Developer |

### Intentional additions

Not on the web's phone layout: the **bottom bar** (your request, 01/12/2026), the Cần duyệt and Tài khoản screens that go with it, `GridPaper` and `InkBlock` as composables, landscape two-pane layouts, notifications, the ink block around grading on Bài làm (built from the web's dashboard block), previous/next in the gradebook sheet, the split handle on Duyệt bài.

## 13. Current app vs this spec

Written before the rewrite; the XML app is gone and the right column is what was built.

| Area | XML app (before) | Should be |
| --- | --- | --- |
| UI toolkit | XML, ViewBinding, Fragments | Compose, one `ComponentActivity` |
| Theme | `Theme.Material3.DayNight`, `#1677FF` | Light theme, tokens from section 3 |
| Font | Roboto | Baloo 2, Be Vietnam Pro |
| Background | Plain | Grid paper |
| Buttons | Material default | Pill, weight 600 |
| Cards | Elevated `CardView` | Bordered, no shadow |
| Status | Colored plain text, several statuses share orange | Tag per status |
| Score | Large brand-colored number | `ScoreBadge`, by ratio; needs `maxScore` in Room |
| Functions | Capture, grading, scores | Same as the web ([WEB-PARITY.md](WEB-PARITY.md)) |
| Navigation | Linear list screens | Bottom bar with a raised Chụp bài button |
| Login | Plain form | Ink block with bulb, logo, form |
| Capture | Student name in the app bar, no crop, manual next | Name 30sp bold on the page, crop and check, next student automatically |
| Grading | Sentence plus bar | Ink block with bubbles, stat tiles |
| Photo buttons | Enabled while a paper is being graded | Disabled while `QUEUED`, `PROCESSING` or `ABSENT` |
| Search, filters, landscape, notifications | None | As specified |

## Checklist for any UI change

- [ ] No hex color, `fontSize`, font or radius outside `core/designsystem/theme/`
- [ ] Uses components from [UI-COMPONENTS.md](UI-COMPONENTS.md); a new one is added there first
- [ ] One filled main action per screen; accent only on ink
- [ ] Text in `strings.xml`, same words as the web
- [ ] Loading, empty, error, offline and disabled states exist
- [ ] Previews: portrait, landscape (800 × 360dp), font scale 2.0
- [ ] Rotation keeps input, scroll, filters and open dialogs
- [ ] TalkBack reads it correctly; works with animations removed
