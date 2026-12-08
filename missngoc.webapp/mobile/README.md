# Ms Ngoc Mobile (Android, Kotlin + Jetpack Compose)

Android app with the **same functions as the React web app** (`missngoc.webapp/apps/web`), used the same way, so people can switch between the two without learning anything new. It calls the same REST API, so **no backend code is needed**.

## Documents

| File | Contents |
| --- | --- |
| README.md (this file) | Setup, architecture, data layer, course requirements, tests |
| [UI-STYLE.md](UI-STYLE.md) | Design system: brand, tokens, type, wording, icons, accessibility, **decisions waiting for review** |
| [UI-COMPONENTS.md](UI-COMPONENTS.md) | Shared composables and their states |
| [WEB-PARITY.md](WEB-PARITY.md) | Every web function, where it is in the app, permissions, endpoints, differences, build order |
| [UI-SCREENS.md](UI-SCREENS.md) | Every screen in portrait and landscape, server rules |
| [SKILL.md](SKILL.md) | Short entry point for AI coding agents |

> **Status (08/12/2026):** phases 1 to 8 are built: every screen is Compose, and the old XML layouts, ViewBinding and Fragments are removed. Items still marked 🔧 are planned and not in the code yet. Which web functions exist today: [WEB-PARITY.md](WEB-PARITY.md#3-function-map). The data layer (Retrofit, Room, DataStore, WorkManager, repositories) stays, except for the changes in [Data layer changes](#data-layer-changes-).

## Course requirements

The rules given for the course (items 2–5), and where each one is met.

| Course rule | How the app meets it | Where | Status |
| --- | --- | --- | --- |
| **2. UI & UX:** Jetpack Compose | Every screen is a `@Composable`; one `ComponentActivity`; no XML layouts or Fragments at the end | `feature/*/…Screen.kt` | ✅ |
| Material Design | Material 3 components with the Ms Ngoc theme | [UI-STYLE.md](UI-STYLE.md), `core/designsystem/` | ✅ |
| Responsive, portrait and landscape | Layout from `WindowSizeClass`; a wide layout for every screen; state kept on rotation | [Responsive layout](#responsive-layout-portrait-and-landscape) | ✅ |
| **3. Architecture:** MVVM with ViewModel, LiveData, StateFlow | One `ViewModel` per screen exposing `StateFlow<UiState>`; `LiveData` for background upload and grading status | [StateFlow and LiveData](#stateflow-and-livedata) | ✅ |
| Each feature in a separate module or class | One package per feature with its own screen, ViewModel and state; features do not import each other | [Package layout](#package-layout) | 🔧 |
| **4. Data:** Room, or Retrofit + coroutines, real-time | Both: Retrofit `suspend` calls; Room for saved lists and the photo queue; live updates by `Flow` and polling | [Real-time updates](#real-time-updates), sections [1](#1-connecting-to-the-api), [2](#2-persistence-room--coroutines-lesson-9) | ✅ base, 🔧 new features |
| SharedPreferences or DataStore for preferences | DataStore: login, profile, last class and exam | [Storage](#where-each-kind-of-data-is-stored) | ✅ token, 🔧 the rest |
| **5. Navigation:** Jetpack Navigation, 2–3+ screens | Navigation Compose, type-safe routes, about 25 destinations | [Screens](#3-screens-and-navigation) | ✅ |

Also provided: forms, search and filters ([section 4](#4-search-filters-and-forms)), offline upload ([5](#5-offline-photos-and-background-upload-lesson-12)), notifications ([6](#6-notifications-)), unit and database tests ([7](#7-tests)).

## Scope

Same functions as the web, limited only by the account's permissions. The complete list, the few differences and their reasons, and the build order are in [WEB-PARITY.md](WEB-PARITY.md).

Main flow (staff): **log in → Chụp bài → pick class and exam → tap a student → photo, crop, "Dùng ảnh này" → next student → Mở trang chấm → Chấm bài mới → notification → Duyệt bài → Bảng điểm**.

Main flow (teacher): **log in → Tổng quan → class → Lịch học → Buổi học → điểm danh → Sổ điểm**.

The course rules are met by phases 0–3 of the build order; later phases complete parity.

## Run it

Requirements: Android Studio (or JDK 17 + Android SDK 35), an emulator or a phone, and the backend running (`npm run dev` from the repo root, see the root [README](../../README.md)).

1. Open `missngoc.webapp/mobile/` in Android Studio, or use the Gradle wrapper from that folder.
2. Set the API address in `local.properties` (this file is not committed; Android Studio creates it with `sdk.dir`):

   ```properties
   # Emulator: 10.0.2.2 is the PC the emulator runs on
   missngoc.apiUrl=http://10.0.2.2:3000/api/v1/
   # Real phone on the same Wi-Fi: the PC's IP, and allow port 3000 in Windows Firewall
   # missngoc.apiUrl=http://192.168.1.20:3000/api/v1/
   # ExamDSL compiler (only for Soạn đề bằng ExamDSL); dev service on port 8010
   missngoc.dslUrl=http://10.0.2.2:8010/api/

   # Center server: only port 80 is open (deploy/nginx.conf)
   # missngoc.apiUrl=http://<server>/api/v1/
   # missngoc.dslUrl=http://<server>/dsl/api/
   ```

3. Run the app (▶ in Android Studio, or `gradlew installDebug`). Log in with an account the Admin created on the web. On Android 13+, allow notifications when asked.

| Command (from `missngoc.webapp/mobile/`) | What it does |
| --- | --- |
| `gradlew assembleDebug` | Builds `app/build/outputs/apk/debug/app-debug.apk` |
| `gradlew installDebug` | Installs on the running emulator or connected phone |
| `gradlew testDebugUnitTest` | JVM unit tests: JSON parsing, error messages, image sizing, search and filter |
| `gradlew connectedDebugAndroidTest` | Room, worker, token and Compose UI tests on the emulator or phone (Lesson 9) |
| `gradlew assembleRelease` | Release APK with R8 (code and resource shrinking), signed as described below |
| `gradlew lintDebug` | Android lint; fails on any issue not listed in `app/lint-baseline.xml` |

**Release signing.** Add the release key to `local.properties` (or the same names as env vars `MISSNGOC_SIGNING_STOREFILE`, `…_STOREPASSWORD`, `…_KEYALIAS`, `…_KEYPASSWORD` on CI):

```properties
missngoc.signing.storeFile=../keys/missngoc-release.jks
missngoc.signing.storePassword=…
missngoc.signing.keyAlias=missngoc
missngoc.signing.keyPassword=…
```

Without them the release APK is signed with the debug key, only so it can be installed for testing. Never hand that APK out. Keep the `.jks` file and its passwords out of git.

The login screen shows the API address the build uses, at the bottom.

## Tech stack

| Part | Library | Rubric item |
| --- | --- | --- |
| Language | Kotlin 2.1.20 (JVM 17) + Compose compiler plugin `org.jetbrains.kotlin.plugin.compose` 2.1.20. Versions live in [gradle/libs.versions.toml](gradle/libs.versions.toml) | Code quality |
| UI | Jetpack Compose (Compose BOM), Material 3, `activity-compose` | UI and UX |
| Responsive layout | `material3-window-size-class` (`WindowSizeClass`) | Responsiveness |
| Navigation | Navigation Compose 2.8.5, type-safe routes (`@Serializable`, `kotlinx-serialization` plugin) | Ease of use |
| State | `AndroidViewModel` + `StateFlow` (`collectAsStateWithLifecycle`), `LiveData` (`observeAsState`) for WorkManager status; `lifecycle-runtime-compose` and `lifecycle-viewmodel-compose` 2.8.7, `compose.runtime:runtime-livedata` (version from the Compose BOM) | Architecture |
| Network | Retrofit 2.11.0 + Moshi 1.15.1 (adapters generated by `moshi-kotlin-codegen` through KSP, `@JsonClass(generateAdapter = true)` on every DTO) + OkHttp 4.12.0 | Remote data |
| Images | Coil 2.7.0 (`coil-compose`) | UI |
| Fonts and icons | Baloo 2 and Be Vietnam Pro (bundled static TTF, OFL), Ant Design Icons as vector drawables (MIT) | UI |
| Local database | Room 2.7.1 (Entity, DAO, Database) with KSP 2.1.20-2.0.1, `Flow` queries | Data persistence |
| Async work | Coroutines: `suspend`, `viewModelScope`, `Dispatchers`, `withContext`, `Flow` | Architecture |
| Preferences | DataStore Preferences 1.1.1; the login token is encrypted with an Android Keystore key (AES-256-GCM, [TokenCipher](app/src/main/java/com/missngoc/mobile/data/local/TokenCipher.kt)) | Data persistence |
| Background work | WorkManager 2.10.0 (photo upload, grading watch) | Data management |
| Notifications | `NotificationCompat`, notification channels, `POST_NOTIFICATIONS` permission | User interactivity |
| Tests | JUnit 4, in-memory Room + AndroidJUnit4 | Testing |

Build: Android Gradle Plugin 8.9.2, Gradle 9.7.1 (wrapper; not in git, so CI installs 9.7.1 itself), compileSdk/targetSdk 35, minSdk 24. Kept on these versions on purpose; AGP 8.13 fails on this Gradle (it uses an internal API removed in Gradle 9.6), so a version update means moving to AGP 9. Builds were verified on Android Studio's bundled JDK (25.0.3); the app itself targets JVM 17.

> **Verified in phase 0 (01/12/2026):** this toolchain builds the app from clean, and compiles Compose in a trial copy with Compose BOM 2025.04.01, activity-compose 1.9.3, Navigation Compose 2.8.5 with type-safe routes (kotlinx-serialization-json 1.7.3), lifecycle-compose 2.8.7, runtime-livedata and window size classes. Keep Gradle 9.7.1. Deprecation warnings say it will not work with Gradle 10.

## Architecture

MVVM with a repository layer. Every feature has the same shape:

```text
feature/<name>                                  UI (Jetpack Compose)
  XxxContent   stateless, draws UiState, sends events
  XxxScreen    collects state from the ViewModel
      │  StateFlow<UiState>  (screen state)
      │  LiveData<WorkInfo>  (background work, where the feature has any)
      ▼
  XxxViewModel ── viewModelScope.launch { … }   ViewModel
      ▼
data/repository                                 one repository per area (see Package layout)
      │                                   │
      ▼                                   ▼
Retrofit + coroutines (NestJS API)   Room (Flow queries)      DataStore
all features                         offline set only:        token, profile,
                                     classes, exams,          last class and exam
                                     students, photo queue
      ▲                                   ▲
      └──────────── work/ ────────────────┘
        UploadWorker       sends waiting photos when there is network
        GradingWatchWorker watches a grading run and posts the notification
```

Rules:

- Screens never call Retrofit, Room, DataStore or WorkManager. They read their ViewModel and call its functions.
- Each screen is split in two: `ClassListScreen(viewModel)` collects state, and `ClassListContent(state, onEvent…)` only draws it. The content composable has no ViewModel, so it has `@Preview`s for portrait, landscape and large font.
- **Two kinds of data, decided by whether capturing needs it offline:**

| Data | Where it is kept | How a screen gets it |
| --- | --- | --- |
| **Offline set:** classes, exams, students, waiting photos | Room | Room `Flow` → `StateFlow`. A refresh downloads from the API into Room, and the `Flow` updates the screen |
| **Online data:** everything else (papers and scores, sessions, gradebook, reports, answer keys, accounts, feedback, settings) | Memory, in the ViewModel | Retrofit `suspend` call → `StateFlow`. Not stored on the phone, because it contains personal data |

- `AppContainer` creates one instance of each repository, the database, the API client, the stores and the notifier; ViewModels and workers get them from `application.appContainer` (manual dependency injection).

### StateFlow and LiveData

| Type | Exposed by the ViewModel for | Read in Compose with |
| --- | --- | --- |
| `StateFlow<UiState>` | Everything a screen shows: data, query, filter, refreshing, message. One per ViewModel | `collectAsStateWithLifecycle()` |
| `LiveData<List<WorkInfo>>` | Status of background work, which WorkManager provides as `LiveData` | `observeAsState()` |

`LiveData` is used in two ViewModels:

| ViewModel | Property | Shows |
| --- | --- | --- |
| `CaptureViewModel` | `uploadWork` | Whether waiting photos are being sent now, waiting for network, or waiting to retry |
| `ExamViewModel` | `gradingWork` | Whether the app is watching a grading run in the background |

```kotlin
class CaptureViewModel(application: Application) : AndroidViewModel(application) {
    private val uploads = application.appContainer.uploadRepository

    val uiState: StateFlow<CaptureUiState> = /* Room Flow + inputs, stateIn(...) */

    /** From WorkManager.getWorkInfosForUniqueWorkLiveData(UploadWorker.NAME), wrapped by the repository. */
    val uploadWork: LiveData<List<WorkInfo>> = uploads.workStatus()
}

@Composable
fun CaptureScreen(viewModel: CaptureViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val work by viewModel.uploadWork.observeAsState(emptyList())
    CaptureContent(state, sending = work.any { it.state == WorkInfo.State.RUNNING })
}
```

Room `Flow`s are inputs to the ViewModel and are not read by screens. A one-time message (Snackbar) is a nullable `message` field in the state. The screen shows it, then calls `viewModel.messageShown()`. This replaces the old `Event` wrapper.

### Real-time updates

The API has no push channel, so live data is polled **while its screen is visible** (`repeatOnLifecycle(STARTED)`), at the web's intervals. This is the only place that defines them.

| Data | Screen | Updates | How |
| --- | --- | --- | --- |
| Waiting photos and their errors | Chụp bài | Immediately | Room `Flow` |
| Is a photo being sent? | Chụp bài | Immediately | `LiveData` from WorkManager |
| Upload progress of the current photo | Chụp một học sinh | Continuously | OkHttp progress → `StateFlow` |
| Paper status of each student | Chụp bài | Every 15 s | `exams/{id}/submissions` |
| Grading progress and new scores | Bài kiểm tra → Bài làm | Every 2 s until finished | `grading-runs/{runId}`, then `submissions` |
| Grading finished, app in background | Notification | About every 30 s | `GradingWatchWorker` |
| Permissions and profile | Whole app | On start and return to the front | `auth/me` |
| Cần duyệt count | Bottom bar | On return to the front, after grading, after each review | `exams?status=OPEN` |
| Feedback dot | Bottom bar | On return to the front, after reading a reply | `feedback/unread-count` |
| Everything else | Its screen | When opened, on return to the front, on pull to refresh, after saving | API call |

Polling stops when the screen is hidden and is skipped while a previous call is still running. A failed poll keeps the data on screen and tries again at the next interval.

### Package layout

One Gradle module (`app`), one package per feature ("separate module or class"). `feature.*` may use `core.*` and `data.*`, never another feature; they meet only through navigation routes. `data.*` never uses UI.

```text
app/src/main/java/com/missngoc/mobile/
├─ MainActivity.kt, MissNgocApplication.kt, AppContainer.kt
├─ core/
│  ├─ designsystem/  theme/ (Color, Type, Shape, Dimens, Motion, Theme), components/ (UI-COMPONENTS.md)
│  ├─ auth/          Permissions.kt (groups as on the web), Session
│  ├─ navigation/    Routes.kt, MissNgocNavHost.kt, deep links
│  ├─ notifications/ Notifier
│  └─ util/          ImageUtils, PhotoQuality, Format, Search, Bubbles, Schedule
├─ data/
│  ├─ remote/        ApiClient, AuthInterceptor, ApiErrors; one Retrofit interface and DTO file per area
│  ├─ local/         MissNgocDatabase, dao/, entity/, SessionStore and PreferencesStore (DataStore)
│  └─ repository/    Auth, Class, Student, Session, Gradebook, Exam, AnswerKey, Submission, Upload,
│                    Grading, Review, Report, Import, Dsl, Assistant, Feedback, User, Role, Settings, Audit
├─ feature/
│  ├─ shell/         bottom bar, top bar, Cần duyệt, Tài khoản
│  ├─ login/         Login, ChangePassword
│  ├─ dashboard/
│  ├─ capture/       class and exam choice, student capture, crop
│  ├─ classes/       list, detail tabs, class and student forms
│  ├─ sessions/      attendance
│  ├─ gradebook/
│  ├─ exams/         list, detail, papers, grading, exam form
│  ├─ answerkeys/    answer keys, AI answer key
│  ├─ dsl/
│  ├─ review/        queue, paper review
│  ├─ report/        score report, question statistics
│  ├─ importer/      Excel import
│  ├─ assistant/
│  ├─ feedback/
│  └─ admin/         users, roles, ai, reporttemplate, gradebooksettings, audit
└─ work/             UploadWorker, GradingWatchWorker
```

Each feature package: `XxxRoute` wiring, `XxxScreen` (ViewModel), `XxxContent` (stateless), `XxxViewModel`, `XxxUiState`, and pure rule files with their tests. There is no `res/layout/`, `res/navigation/` or `res/menu/`: the XML screens were removed in phase 8.

## 1. Connecting to the API

### HTTP and the base URL

The API listens on port 3000 with the prefix `/api/v1` ([main.ts](../../missngoc.services/api/src/main.ts)). The base URL comes from `local.properties` through `BuildConfig.API_BASE_URL` ([app/build.gradle.kts](app/build.gradle.kts)). On the center's server only port 80 is open: [nginx.conf](../../deploy/nginx.conf) forwards `/api/` to the API and `/dsl/` to the ExamDSL compiler.

The center runs the API over plain HTTP on its LAN, and Android blocks `http://` by default. The build generates `network_security_config.xml` (task `generate<Variant>NetworkSecurityConfig` in [app/build.gradle.kts](app/build.gradle.kts)): plain HTTP is allowed only for the hosts of `missngoc.apiUrl` and `missngoc.dslUrl` when they use `http://`, plus `10.0.2.2` and `localhost` in debug builds. Every other host must use HTTPS. After changing the server address, rebuild.

### Response format

Every JSON response is wrapped by [response.interceptor.ts](../../missngoc.services/api/src/common/response.interceptor.ts):

```json
{ "status": 200, "data": { ... }, "timestamp": "...", "path": "/api/v1/..." }
```

List endpoints return a page inside `data` ([pagination.ts](../../missngoc.services/api/src/common/pagination.ts)): `{ items, total, page, pageSize }`. In the app this is `ApiResponse<T>` and `Paged<T>` in [ApiModels.kt](app/src/main/java/com/missngoc/mobile/data/remote/ApiModels.kt). `data` is nullable because `grading-runs/latest` returns `null` before the first run; `requireData()` unwraps it everywhere else.

### Endpoints used

The current app uses the calls below ([MissNgocApi.kt](app/src/main/java/com/missngoc/mobile/data/remote/MissNgocApi.kt)). The endpoints for the remaining functions already exist too and are listed per function in [WEB-PARITY.md](WEB-PARITY.md#3-function-map); DTOs follow the web's [types.ts](../apps/web/src/api/types.ts).

- Changes to a paper send `If-Match: {version}`; 412 means someone else changed it.
- Excel files are streamed to a location the user picks (`CreateDocument`), then can be shared; imports use `OpenDocument`. No storage permission.
- Photos on the server (`submission-images/{id}/file`, `feedback-images/{id}/file`) need the token, so Coil uses the same OkHttp client. They are kept in memory only, not in the disk cache, because they show student names.
- Timeouts: 60 s, uploads and files 120 s, ExamDSL 20 s, as on the web.

| Call | Endpoint | Returns |
| --- | --- | --- |
| Login | `POST auth/login` | `{ accessToken, user }` |
| Change password | `PUT auth/me/password` | 204, no body |
| Classes | `GET classes?pageSize=200` | page of classes (with `studentCount`) |
| Exams of a class | `GET exams?classId=…&pageSize=200` | page of open exams (the server's default `status`), with `gradingMode` and `maxScore` |
| Students + their status | `GET exams/{examId}/submissions` | plain list: one row per student with `status`, `imageCount`, `score` |
| Upload a photo | `POST exams/{examId}/submissions/{studentId}/images` | multipart, part name **`file`**, max 15 MB |
| Start grading | `POST exams/{examId}/grading-runs` body `{ "regrade": false }` | run progress |
| Grading progress | `GET exams/{examId}/grading-runs/latest` | run progress or `null` (also used by `GradingWatchWorker`) |

`exams/{id}/submissions` already includes every enrolled student, so Chụp bài doesn't call `classes/{id}/students` (which the class screen uses, because it also returns birth dates, phones and students who left).

### Login token and session rules

- After login, [AuthInterceptor](app/src/main/java/com/missngoc/mobile/data/remote/AuthInterceptor.kt) adds `Authorization: Bearer <token>` to every request.
- The token is saved in DataStore by [SessionStore](app/src/main/java/com/missngoc/mobile/data/local/SessionStore.kt), encrypted with a Keystore key. A token left in plain text by an older build is encrypted on first start. If the key is gone (data restored to another phone), the user signs in again. On the next start the app opens the cached classes straight away, even offline.
- **`mustChangePassword = true`**: the app opens Change Password and keeps the token in memory only until the password is changed, so restarting the app can't skip that step. Until then the API answers other calls with 403 `PASSWORD_CHANGE_REQUIRED`.
- **HTTP 401** on any request (account locked, token expired after 30 days): the interceptor clears the token and the app navigates to Login (clearing the back stack) with "Phiên đăng nhập hết hạn". Only a request sent with the current token does this, so several 401s at once sign out once, and a late 401 from an old token never signs out a newer session.
- **HTTP 403** otherwise (missing permission, or a teacher opening a class they don't teach): the server's message is shown.
- 🔧 **Profile:** `GET auth/me` runs at start and when the app returns to the front, and its permissions decide the bottom bar and buttons. The last profile is kept in DataStore so the app can open offline; the server still checks every call.
- **HTTP 429** on login (more than 10 attempts per minute): "Thử quá nhiều lần".
- Error messages come from the server's `message` field (Vietnamese), parsed in [ApiErrors.kt](app/src/main/java/com/missngoc/mobile/data/remote/ApiErrors.kt). No network: "Không kết nối được máy chủ".

There is no sign-up or forgot-password flow. Accounts are created by the Admin on the web.

## 2. Persistence: Room + coroutines (Lesson 9)

This part follows Lesson 9, *App architecture (persistence)*. The server (NestJS + PostgreSQL) stays the source of truth; the phone keeps a local copy of what capturing needs (classes, exams, students), so it works without network, and photos survive weak Wi-Fi until they are uploaded.

### Where each kind of data is stored

Lesson 9 lists four ways to store data in an Android app. MissNgoc uses three:

| Storage (Lesson 9) | MissNgoc data | Why |
| --- | --- | --- |
| App-specific storage | Photos waiting to upload (`filesDir/captures/`); the camera's full-size shot (`cacheDir/camera/`, deleted after resizing) | Private to the app; deleted after upload |
| Preferences (DataStore) | Login token; 🔧 profile and permissions; 🔧 last class, and last exam of each class, on Chụp bài (the web uses `localStorage`) | Small key–value data |
| Database (Room on SQLite) | Classes, exams, students, upload queue | Structured, queried, survives app restarts |
| Shared storage | Not used | Answer sheets show student names; keep them out of the Gallery |

### Room: Entity, DAO, Database

Same three pieces as the lesson's ColorValue app:

| Room piece | Lesson example | MissNgoc |
| --- | --- | --- |
| Entity (one table) | `Color` | `ClassEntity`, `ExamEntity`, `StudentEntity`, `PendingUpload` ([Entities.kt](app/src/main/java/com/missngoc/mobile/data/local/entity/Entities.kt)) |
| DAO (queries) | `ColorDao` | `ClassDao`, `ExamDao`, `StudentDao`, `PendingUploadDao` ([dao/](app/src/main/java/com/missngoc/mobile/data/local/dao/)) |
| Database | `ColorDatabase` | `MissNgocDatabase` ([MissNgocDatabase.kt](app/src/main/java/com/missngoc/mobile/data/local/MissNgocDatabase.kt)) |

#### Entities

Column names follow the server tables in [schema.prisma](../../missngoc.services/api/prisma/schema.prisma). Server rows already have UUIDs, so their `@PrimaryKey` is that string, not `autoGenerate`. Only the upload queue, which exists only on the phone, uses `autoGenerate = true` like the lesson's `Color`.

```kotlin
@Entity(tableName = "classes")
data class ClassEntity(
    @PrimaryKey val id: String,
    val name: String,
    val level: String?,
    val status: String,
    @ColumnInfo(name = "student_count") val studentCount: Int,
)

@Entity(tableName = "exams")
data class ExamEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "class_id") val classId: String,
    val title: String,
    @ColumnInfo(name = "exam_date") val examDate: String,
    @ColumnInfo(name = "grading_mode") val gradingMode: String, // AI or MANUAL (MANUAL has no photos)
    @ColumnInfo(name = "question_count") val questionCount: Int,
    val status: String,
)

// A student can be enrolled in several classes, so the key is (class_id, id)
@Entity(tableName = "students", primaryKeys = ["class_id", "id"])
data class StudentEntity(
    val id: String,
    @ColumnInfo(name = "class_id") val classId: String,
    @ColumnInfo(name = "student_code") val studentCode: String,
    @ColumnInfo(name = "full_name") val fullName: String,
    val position: Int = 0, // the server's order: Vietnamese names sort by given name, which SQL can't do
)

@Entity(tableName = "pending_uploads")
data class PendingUpload(
    @PrimaryKey(autoGenerate = true) val _id: Int = 0,
    @ColumnInfo(name = "exam_id") val examId: String,
    @ColumnInfo(name = "student_id") val studentId: String,
    @ColumnInfo(name = "file_path") val filePath: String,
    val status: String = UploadStatus.PENDING, // PENDING or FAILED
    val error: String? = null,                 // the server's reason when FAILED
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
)
```

Repositories convert API DTOs to entities, e.g. `fun ClassDto.toEntity() = ClassEntity(id, name, level, status, studentCount)`.

#### DAOs

- Queries that a screen watches return `Flow` and are **not** `suspend`: Room runs them in the background and emits again when the table changes. (The XML version returned `LiveData`; with Compose and `StateFlow`, `Flow` is the natural choice and works the same way.)
- One-time actions are `suspend` (Lesson 9 slide "Add suspend modifier to DAO methods").

```kotlin
@Dao
interface ClassDao {
    @Query("SELECT * FROM classes ORDER BY name")
    fun getAll(): Flow<List<ClassEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(vararg classes: ClassEntity)

    @Query("DELETE FROM classes")
    suspend fun clear()
}

@Dao
interface PendingUploadDao {
    @Query("SELECT * FROM pending_uploads WHERE exam_id = :examId ORDER BY created_at")
    fun getByExam(examId: String): Flow<List<PendingUpload>>

    @Query("SELECT * FROM pending_uploads WHERE exam_id = :examId AND student_id = :studentId ORDER BY created_at")
    fun getForStudent(examId: String, studentId: String): Flow<List<PendingUpload>>

    @Query("SELECT * FROM pending_uploads WHERE status = 'PENDING' ORDER BY created_at")
    suspend fun getWaiting(): List<PendingUpload>

    @Insert suspend fun insert(vararg uploads: PendingUpload)
    @Update suspend fun update(upload: PendingUpload)
    @Delete suspend fun delete(upload: PendingUpload)
}
```

`ExamDao` and `StudentDao` follow the same shape, filtered by `class_id`.

#### Database

The lesson's singleton pattern (slides "Example Room database" and "Create database instance"):

```kotlin
@Database(
    entities = [ClassEntity::class, ExamEntity::class, StudentEntity::class, PendingUpload::class],
    version = 1,
    exportSchema = false,
)
abstract class MissNgocDatabase : RoomDatabase() {
    abstract fun classDao(): ClassDao
    abstract fun examDao(): ExamDao
    abstract fun studentDao(): StudentDao
    abstract fun pendingUploadDao(): PendingUploadDao

    companion object {
        @Volatile
        private var INSTANCE: MissNgocDatabase? = null

        fun getInstance(context: Context): MissNgocDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MissNgocDatabase::class.java, "missngoc_database"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
```

Room 2.7 replaced the lesson's `fallbackToDestructiveMigration()` with this overload; the behavior is the same.

**About destructive migration:** when you change an entity and bump `version`, Room deletes every table and starts empty. That's fine for classes, exams and students, which are downloaded again, but photos still waiting in `pending_uploads` would be forgotten. Make sure the queue is empty before installing a build with a new database version, or write a `Migration` instead. Changing DAO return types from `LiveData` to `Flow` doesn't change the schema, so it needs no new version.

### Data layer changes 🔧

| Change | Why |
| --- | --- |
| `pending_uploads`: add `user_id`, `student_name`, `exam_title`; add status `UPLOADING` | Photos belong to the account that took them, as on the web. **Today the next account to log in would upload them.** Names are for the banner and notifications |
| Claim a photo with one `UPDATE … SET status = 'UPLOADING' WHERE _id = :id AND status = 'PENDING'`; reset leftover `UPLOADING` rows at app start, before work is scheduled | The Capture screen uploads at once while `UploadWorker` may run; a photo must not be sent twice |
| "đã tải lên cho học sinh này" on a resend counts as done | The photo had arrived but the answer was lost; same rule as the web |
| `exams`: add `max_score` (default 10) and the graded, review, missing and waiting counts (done in phase 2, migration 2 → 3) | Score colors and the default exam on Chụp bài, also offline |
| Photos: 2,400 px long side and quality warnings, then crop, as on the web (done in phase 2) | Same input to the AI from both apps |
| Database `version = 2` with a real `Migration(1, 2)` and a test that waiting photos survive. Old rows have no owner; the account signed in at the first start after the update becomes the owner | A destructive migration would lose photos |
| DAO queries return `Flow`; DTOs complete the web's types | `StateFlow`; no schema change |

Room keeps only the offline set; other data stays in memory (see [Architecture](#architecture)).

On logout: token, profile, remembered choices and cached lists are deleted; waiting photos stay for their owner.

Done in phase 1: the `pending_uploads` columns and `UPLOADING`, claiming, the resend rule and the migration 1 → 2 ([Migrations.kt](app/src/main/java/com/missngoc/mobile/data/local/Migrations.kt), schemas exported to `app/schemas`). The entity and database code above still shows version 1; Done in phase 2: the `exams` columns with the migration 2 → 3, and photos at 2,400 px with quality warnings and crop.

**Photos per account.** Screens use the per-account queries (`getWaiting(userId)`, `countForUser(userId)`). The XML screens' queries that listed every account's photos were removed with them in phase 8.

### Coroutines

Network calls, database access and file writes are long-running tasks; on the main thread they would freeze the app. The lesson's dispatcher table, applied to MissNgoc:

| Dispatcher | Lesson description | MissNgoc work |
| --- | --- | --- |
| `Dispatchers.Main` | UI and short tasks | Update `StateFlow`, navigate, show a Snackbar |
| `Dispatchers.IO` | Network and disk | Write a photo to `filesDir`, delete files (Room `suspend` DAOs and Retrofit `suspend` calls switch threads themselves) |
| `Dispatchers.Default` | CPU intensive | Resize, rotate and compress a photo; filter a long student list |

#### ViewModel with `StateFlow`

ViewModels extend `AndroidViewModel`, launch coroutines in `viewModelScope` (cancelled when the screen leaves the back stack), and expose a single `StateFlow`. For the offline set it is built from Room's `Flow` plus the screen's own inputs, as below; for online data the API result takes the place of the Room `Flow` ([ClassListViewModel.kt](app/src/main/java/com/missngoc/mobile/feature/classes/ClassListViewModel.kt)):

```kotlin
data class ClassListUiState(
    val classes: List<ClassEntity> = emptyList(),
    val query: String = "",
    val refreshing: Boolean = false,
    val message: String? = null,
)

class ClassListViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = application.appContainer.classRepository
    private val query = MutableStateFlow("")
    private val refreshing = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ClassListUiState> =
        combine(repository.classes, query, refreshing, message) { classes, q, busy, msg ->
            ClassListUiState(classes.filter { matchesQuery(q, it.name) }, q, busy, msg)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ClassListUiState())

    init {
        refresh()
    }

    fun onQueryChange(value: String) { query.value = value }

    fun refresh() {
        viewModelScope.launch {
            refreshing.value = true
            try {
                repository.refreshClasses() // API → Room, in one transaction
            } catch (e: Exception) {
                message.value = getApplication<Application>().refreshErrorMessage(e)
            } finally {
                refreshing.value = false
            }
        }
    }

    fun messageShown() { message.value = null }
}
```

The screen collects it:

```kotlin
@Composable
fun ClassListScreen(onOpenClass: (String) -> Unit, viewModel: ClassListViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ClassListContent(
        state = state,
        onQueryChange = viewModel::onQueryChange,
        onRefresh = viewModel::refresh,
        onOpenClass = onOpenClass,
        onMessageShown = viewModel::messageShown,
    )
}
```

Screens that need navigation arguments read them from `SavedStateHandle` with `savedStateHandle.toRoute<ExamsRoute>()`, e.g. `ExamListViewModel(application, savedState)`.

#### Saving a photo with `withContext`

From [SubmissionRepository.kt](app/src/main/java/com/missngoc/mobile/data/repository/SubmissionRepository.kt):

```kotlin
suspend fun addPhoto(source: Uri, examId: String, studentId: String) {
    val bytes = withContext(Dispatchers.Default) { ImageUtils.resizeAndCompress(context, source) } // CPU work
    val file = withContext(Dispatchers.IO) { // disk work
        File(capturesDir, "${UUID.randomUUID()}.jpg").apply {
            parentFile?.mkdirs()
            writeBytes(bytes)
        }
    }
    uploadDao.insert(PendingUpload(examId = examId, studentId = studentId, filePath = file.path))
    enqueueUploads()
}
```

[ImageUtils](app/src/main/java/com/missngoc/mobile/util/ImageUtils.kt) scales the photo to 2000 px on the long side, applies the camera's EXIF rotation (re-encoding drops EXIF) and saves JPEG at quality 85. A phone photo becomes roughly 100–500 KB, far below the API's 15 MB limit.

### Lesson 9 checklist

- [x] Room set up: 4 entities, 4 DAOs, `MissNgocDatabase` singleton
- [x] Coroutines: `suspend` DAOs, `viewModelScope.launch` in ViewModels, `withContext` for photo work
- [x] Coroutines with Room: screens observe Room queries and keep working offline (`Flow` + `StateFlow`)
- [x] Database test: in-memory Room tests pass

## 3. Screens and navigation

One `MainActivity` (`ComponentActivity`) calls `setContent { MissNgocTheme { MissNgocApp(windowSizeClass) } }`. The shell (top bar, bottom bar, AI button) surrounds `MissNgocNavHost`; each tab is a nested graph with `saveState` / `restoreState`. Routes are type-safe and mirror the web's paths ([routes.ts](../packages/core/src/routes.ts)):

| Route | Web path | Screen |
| --- | --- | --- |
| Session gate (not a route), `ChangePasswordRoute` | `/login`, `/change-password` | Đăng nhập, Đổi mật khẩu |
| `HomeRoute` | `/` | Tổng quan |
| `ReviewInboxRoute`, `AccountRoute` | header bell, left menu | Cần duyệt, Tài khoản |
| `CaptureRoute(examId?)`, `StudentCaptureRoute(examId, studentId)` | `/capture` | Chụp bài |
| `ClassesRoute(keyword?)`, `ClassRoute(id)` | `/classes`, `/classes/:id` | Quản lý lớp học, Lớp |
| `GradebookRoute(classId)` | `/classes/:id/gradebook` | Sổ điểm |
| `SessionRoute(classId, sessionId)` | `/classes/:id/sessions/:sessionId` | Buổi học |
| `ExamsRoute`, `ExamRoute(id)` | `/exams`, `/exams/:id` | Danh sách, Bài kiểm tra |
| `ExamDslRoute(examId)` | `/exams/:id/dsl` | Soạn đề bằng ExamDSL |
| `ReviewQueueRoute(examId)`, `ReviewRoute(examId, submissionId)` | `/exams/:id/review…` | Bài cần duyệt, Duyệt bài |
| `ReportRoute(examId)` | `/exams/:id/report` | Bảng điểm |
| `FeedbackRoute(id?)`, `AssistantRoute` | `/feedback`, chat panel | Góp ý, Trợ lý AI |
| `UsersRoute`, `RolesRoute`, `AiAdminRoute`, `ReportTemplateRoute`, `GradebookSettingsRoute`, `AuditRoute` | `/admin/…` | Quản trị |

Full-screen forms (class, student, exam, import, AI answer key, feedback, user, role) are routes too, so rotation and Back work.

- Start: the saved session decides Login or the first screen ([Shell](UI-SCREENS.md#1-shell-and-navigation)). Login and the forced password change are **not routes**: `MissNgocApp` shows Login, the forced Đổi mật khẩu or the shell from `AuthRepository.state` (`SessionState`). Signing in, signing out and a 401 replace the whole shell, so no old back stack is left and Back from Login closes the app. Đổi mật khẩu from Tài khoản is the normal `ChangePasswordRoute`.
- Each permission-limited route checks it and shows "Không có quyền" otherwise.
- Deep links for notifications: `missngoc://app/exams/{id}` and `missngoc://app/capture?examId={id}`; an unsigned-in user goes to Login first.
- Unsaved changes use `BackHandler` and a guard on bottom tabs and logout.
- Transitions follow [Motion](UI-STYLE.md#7-motion).

Texts are in Vietnamese in [strings.xml](app/src/main/res/values/strings.xml), read with `stringResource()`, with the web's words. Every screen is described in [UI-SCREENS.md](UI-SCREENS.md).

### Responsive layout (portrait and landscape)

🔧 `MainActivity` computes `calculateWindowSizeClass(this)` and passes it down. Screens check width and height class, not orientation:

| Class | Typical device | Bottom bar | Lists | Capture, review, grading |
| --- | --- | --- | --- | --- |
| Compact width | Phone, portrait | 72dp | One column | Stacked |
| Medium or wider, short height | Phone, landscape | 56dp, icon beside label | Grid | Two panes, 56dp bar |
| Medium, tall | Small tablet | 72dp, items within 640dp | Grid | Two panes |
| Expanded, tall | Tablet | 72dp, items within 640dp | Grid or list and detail | Two panes |

- The orientation is **not** locked in the manifest.
- State survives rotation and process death: data and unsaved edits in the ViewModel (with `SavedStateHandle` for input), UI state in `rememberSaveable`, camera `Uri` and crop frame in `SavedStateHandle`.

Wireframes in [UI-SCREENS.md](UI-SCREENS.md#2-layout-rules).

## 4. Search, filters and forms

### Forms

All forms validate before calling the API with the web's rules and messages ([UI-SCREENS.md](UI-SCREENS.md#3-common-states-and-forms)). Login and Change password, for example, and show errors under the field (`OutlinedTextField` with `isError` and `supportingText`), not in a dialog:

| Field | Rule | Message |
| --- | --- | --- |
| Username / password | Not empty | "Nhập tên đăng nhập" / "Nhập mật khẩu" |
| Current password | Not empty | "Nhập mật khẩu hiện tại" |
| New password | Not empty, at least 8 characters | "Nhập mật khẩu mới" / "Ít nhất 8 ký tự" |
| Confirm | Not empty, same as new password | "Nhập lại mật khẩu mới" / "Hai mật khẩu chưa khớp" |

The keyboard's action button moves to the next field, and on the last field submits (`ImeAction.Next` / `ImeAction.Done`). The submit button shows progress and is disabled while the request runs.

### Search 🔧

- **On the phone** (students, papers, attendance, teachers and class pickers): matches name or code as you type.
- **On the server** (classes, exams, accounts, feedback, audit log): sends `keyword`, with paging, like the web.
- Matching ignores case and Vietnamese accents ("nguyen" finds "Nguyễn", "d" finds "đ"), the same as the web's search. It lives in `util/Search.kt` (`matchesQuery`) and is unit tested.
- The query stays in the ViewModel, so it survives rotation and coming back. Needs no new API.

### Filters 🔧

Same filters, order and defaults as the web:

| Screen | Filters |
| --- | --- |
| Quản lý lớp học | Teacher, status, "Có lịch học hôm nay" |
| Bài kiểm tra (list) | Class, status |
| Bài làm | Status with counts (only statuses present), sort by name or score |
| Học sinh | "Hiển thị học sinh đã nghỉ / đã chuyển lớp" |
| Lịch học | "Gần nhất trước" / "Theo số buổi" |
| Sổ điểm | Whole course or month |
| Duyệt bài | "Chỉ câu cần duyệt" |
| Góp ý | Mine or everyone, status, type |

Filter and sort logic on the phone is in pure functions, tested without Android.

## 5. Offline photos and background upload (Lesson 12)

Staff take photos in classrooms where Wi-Fi can be weak:

1. A photo is resized (🔧 checked and cropped), saved in `filesDir/captures/` and added to `pending_uploads` as PENDING for the signed-in account, even with no network. 🔧 With network, the Capture screen then uploads it at once and shows progress.
2. `enqueueUploads()` schedules [UploadWorker](app/src/main/java/com/missngoc/mobile/work/UploadWorker.kt) with a "network connected" constraint and exponential backoff (10 s, 20 s, 40 s, …). Unique work with `APPEND_OR_REPLACE` makes sure a photo saved while the worker runs still gets uploaded.
3. The worker uploads each PENDING photo 🔧 of the signed-in account, oldest first. On success it deletes the file and the row.
4. If the network or server fails (timeout, 5xx), the photo stays PENDING and WorkManager retries later.
5. If the server refuses it (400/409: duplicate photo, student not in class, exam archived, grading in progress), the photo becomes FAILED with the server's message. The user taps **Thử lại** (retry) or **Xoá** (delete). 🔧 If the app is in the background, a notification says so (see below).
6. If the token is rejected (401), the worker stops; uploads resume after the next login.

## 6. Notifications 🔧

Two notification channels, created in `MissNgocApplication.onCreate()` by `Notifier`:

| Channel id | Name (shown in system settings) | Importance | Sent when |
| --- | --- | --- | --- |
| `grading` | Kết quả chấm bài | Default | A grading run the user started has finished |
| `uploads` | Tải ảnh bài làm | Default | `UploadWorker` marks a photo FAILED |

| Notification | Title | Text | Tap opens |
| --- | --- | --- | --- |
| Grading finished | "Đã chấm xong {exam title}" | "{graded}/{total} bài · {needsReview} cần duyệt" | Bài kiểm tra → Bài làm (deep link) |
| Upload failed | "Tải ảnh lỗi" | "{student name}: {server message}" | Chụp bài for that exam (deep link) |

How "grading finished" works: after **Chấm bài mới** or **Chấm lại tất cả**, the app enqueues `GradingWatchWorker` (unique work per exam, needs network). The worker calls `grading-runs/latest`; if the run is still going it enqueues itself again with a 30 s delay, and when it has finished it posts the notification. If Bài làm of that exam is open, the screen already shows the result, so the worker skips the notification.

Permission: on Android 13+ (API 33) the app asks for `POST_NOTIFICATIONS` the first time the user starts grading, with a short explanation first. If the user says no, everything still works; Bài làm shows progress while open. Notifications use `ic_check_circle` and the `primary` color, and group per exam so a class of 30 failed photos is one stack.

## 7. Tests

| Test | Type | Core function checked |
| --- | --- | --- |
| `ApiParsingTest` (4 tests) | JVM | Paged classes, submission rows, `null` latest run, server error message parsed from JSON |
| `ImageUtilsTest` (6 tests) | JVM | Photo downscaling for small, normal and huge photos; JPEG quality steps; crop in pixels; date and score formatting |
| `UtilRulesTest` (18 tests) | JVM | Accent-insensitive search, schedules, crop drag rules, status labels and filters, as on the web |
| `CaptureRulesTest` (10 tests) | JVM | Default exam, row order and progress on Chụp bài, phone photos before server state, next student |
| `ExamRulesTest` (9 tests) | JVM | Paper search, filter and sort, graded counts, answer key state, last run summary |
| `AppLinksTest` (3 tests) | JVM | Notification links open the right exam or Chụp bài |
| `ViewModelTest` (15 tests) | JVM | Class and exam lists with filters and paging; Chụp một học sinh accepted, offline and refused; grading start and regrade; absent and clear photos |
| 🔧 `SearchFilterTest` | JVM | Accent-insensitive search ("nguyen" → "Nguyễn"), status filter, search + filter together, counts, sort by name and score |
| 🔧 Rule tests, one class per feature | JVM | Every rule in [WEB-PARITY.md](WEB-PARITY.md#5-web-rules-to-port), with the web's own test examples |
| 🔧 ViewModel tests | JVM | Capture results (accepted, offline, refused), review conflict (412), attendance changes, permission-based actions |
| `PermissionsTest` (9 tests) | JVM | Bottom bar, Tài khoản items and first screen for Admin, Staff and Teacher; group lists match the web |
| `LoginRulesTest` (5 tests) | JVM | Login and Đổi mật khẩu field rules and messages, as on the web |
| `ShellRulesTest` (4 tests) | JVM | Avatar initials, Login bulb timing and fit, "đã tải lên" resend rule |
| `ShellUiTest` (4 tests) | Instrumented (Compose) | Staff and teacher bottom bars, teacher's Tài khoản, Login field messages |
| `Phase2UiTest` (8 tests) | Instrumented (Compose) | Chụp bài, Chụp một học sinh, class list, exam list and Bài làm, each in portrait and landscape |
| 🔧 Compose tests | Instrumented | Review in portrait and landscape; rotation keeps edits; unsaved-changes dialog |
| `MissNgocDatabaseTest` (7 tests) | Instrumented (Room in memory) | Upload queue order, FAILED photos leave the automatic queue, same student in two classes, owner of photos, no double upload, reset after a killed process, photos without owner |
| `MigrationTest` (4 tests) | Instrumented (`MigrationTestHelper`) | Waiting photos survive version 1 → 2 and 2 → 3; version 3 adds the exam counts; version 1 updates straight to the latest; the app opens a migrated database |
| `WorkerRulesTest` (7 tests) | JVM | What `UploadWorker` does on 401, 408/429/5xx, "đã tải lên" and other errors; when `GradingWatchWorker` stops or retries |
| `WorkerTest` (3 tests) | Instrumented (`TestListenableWorkerBuilder`) | Both workers do nothing while signed out; the grading watch fails without an exam. Signs out the emulator's session |
| `TokenCipherTest` (3 tests) | Instrumented (Android Keystore) | Token round trip, a fresh IV each time, damaged or plain values read as signed out |
| `ApiContractTest` (5 tests) | JVM against a running API | Signs in and reads every list and detail screen's endpoint with the app's own DTOs. Skipped unless `MISSNGOC_CONTRACT_URL`, `MISSNGOC_CONTRACT_USER` and `MISSNGOC_CONTRACT_PASSWORD` are set. Read-only |

`MissNgocDatabaseTest` follows the lesson's `DatabaseTest`: an in-memory database created before each test and closed after it ([MissNgocDatabaseTest.kt](app/src/androidTest/java/com/missngoc/mobile/MissNgocDatabaseTest.kt)). DAO functions are `suspend`, so each test body runs in `runBlocking`. With `Flow` DAOs, read the first value with `.first()`.

Run JVM tests with `gradlew testDebugUnitTest`, database tests with an emulator started and `gradlew connectedDebugAndroidTest`. CI ([.github/workflows/ci.yml](../../.github/workflows/ci.yml), job "Ứng dụng Android") runs unit tests, lint and both builds on every pull request.

Contract test against the local API (an Admin account that has already changed its first password):

```bash
MISSNGOC_CONTRACT_URL=http://localhost:3000/api/v1/ MISSNGOC_CONTRACT_USER=admin MISSNGOC_CONTRACT_PASSWORD=… \
  ./gradlew :app:testDebugUnitTest --tests "*ApiContractTest*"
```

## What has been tested

### Phase 2 (04/12/2026, Chụp bài, classes, exams, Bài làm)

| Check | Result |
| --- | --- |
| `testDebugUnitTest` | 83 of 83 passed |
| `connectedDebugAndroidTest` on Pixel_9 emulator | 23 of 23 passed, including migrations and `Phase2UiTest` in both orientations |
| `lintDebug`, `assembleDebug` | 0 errors; build passed |
| By hand on Pixel_9 | Login in landscape: the ink art fills behind the status bar, icons light |
| Signed-in screens against the real API | Not tested by hand yet: needs the test account (do not use the admin account, it may ask for a new password) |

Not in phase 2: Duyệt and "Xem/Sửa kết quả" (phase 3), the class tabs other than Kiểm tra and the exam forms (phase 4), Đáp án and Thống kê câu sai (phases 5 and 6). The class screen opens on Kiểm tra until its Học sinh tab exists.

### Phase 1 (02/12/2026, Compose shell)

| Check | Result |
| --- | --- |
| `testDebugUnitTest` | 26 of 26 passed |
| `connectedDebugAndroidTest` on Pixel_8 (Android 17, API 37) | 13 of 13 passed |
| `lintDebug` | 0 errors; warnings are newer library versions, Vietnamese "plurals" (Vietnamese has none), and long icon paths copied from Ant Design |
| By hand on Pixel_8, against a mock of the three auth endpoints | Login: bulb plays once, field messages, Next/Done keys, focused field scrolls above the keyboard, autofill offers to save the password. Staff: Chụp bài first, bar with the raised button, Tài khoản without administration, Đổi mật khẩu without the bar, sign-out keeps the username. Landscape: two panes |
| Real API and photo upload | Not tested: the backend was not running |

The emulator must use the computer's graphics card (`-gpu host`); with software graphics every app window is black.

### Phase 0 baseline (01/12/2026, XML version, no code changed)

| Check | Result |
| --- | --- |
| Clean `assembleDebug` | Passed, APK 9.9 MB |
| `testDebugUnitTest` | 8 of 8 passed |
| `connectedDebugAndroidTest` on Pixel_8 (Android 17, API 37) | 3 of 3 passed |
| `lintDebug` | 0 errors, 30 warnings (21 are newer library versions) |
| Launch, portrait and landscape | Login screen shows, no crash. The landscape form is only stretched, and the app follows the phone's dark mode; both change in phase 1 |
| Real API and photo upload | Not tested: the backend was not running |

### Code review fixes (08/12/2026)

| Check | Result |
| --- | --- |
| Unit tests | 370 pass, `ApiContractTest` skipped (no credentials given) |
| Instrumented tests on Pixel_8 | 101 pass |
| Lint | 0 errors; 143 warnings kept in `lint-baseline.xml` (81 of them are "newer version available": versions are kept on purpose) |
| Release APK (R8) on the emulator | Starts, shows Login, a wrong password reaches the real API and shows "Sai tên đăng nhập hoặc mật khẩu" |
| Generated network config | Release: plain HTTP only for the `missngoc.apiUrl` host. Debug: also `10.0.2.2`, `localhost` |
| Real login with an Admin, Staff and Teacher account | Still to do by hand |

### Earlier tests

The XML screens were removed in phase 8. These checks were made on the **XML version**, on the Small_Phone emulator (Android 16, API 36) against a mock of the API that returns the same JSON shapes:

- Login: empty form, wrong server address/offline message, successful login, logout and login again, saved session on restart
- Classes → exams → students, including the MANUAL exam message and Vietnamese name order
- Pick a photo and take one with the camera: resized JPEG uploaded as multipart part `file`; temporary files deleted afterwards
- Duplicate photo (409): FAILED card with the server's message, Delete removes it
- Grading: progress bar, scores appear, "no new papers" message from the server
- Offline: cached lists from Room, photo queued as "Chờ tải 1 ảnh", uploaded automatically when the server came back
- Expired token (401): back to Login with "Phiên đăng nhập hết hạn"

The Compose version was checked against the real API for login errors only (see above). A full pass with real accounts is still to do.

🔧 To test on the **Compose version**, in addition to the list above and the [parity test](WEB-PARITY.md#7-keeping-them-the-same):

- Every screen in portrait and landscape, and rotating while a form is half filled, while searching, and with the camera open
- The largest system font size, TalkBack, "Remove animations", and a phone set to dark mode (the app stays light)
- Search with and without accents; each filter; search + filter together
- Notification permission allowed and denied; "grading finished" with the app in the background, and tapping it opens Bài làm
- Upload refused while the app is in the background: "Tải ảnh lỗi" notification opens Chụp bài
- Two accounts on one phone: the second neither sees nor uploads the first one's photos
- Installing an **older** build over a newer one empties the database (`fallbackToDestructiveMigrationOnDowngrade`), including photos still waiting to upload. Testers: upload or delete waiting photos before installing an older APK

## Troubleshooting

| Problem | Cause and fix |
| --- | --- |
| "Không kết nối được máy chủ" on the emulator | API not running (`npm run api:dev`), or `missngoc.apiUrl` is wrong. The login screen shows the address in use |
| Works on emulator, times out on a phone | Use the PC's Wi-Fi IP in `local.properties`, allow port 3000 in Windows Firewall, same Wi-Fi network |
| `CLEARTEXT communication not permitted` | The server's host is not in the generated `network_security_config.xml`: set `missngoc.apiUrl`/`missngoc.dslUrl` to that address and rebuild, or use HTTPS |
| Signed out after restoring the phone from a backup | Expected: the token's Keystore key stays on the old phone. Sign in again |
| Every call returns 401 | Token not saved or not sent: check `AuthInterceptor` |
| 403 right after first login | `mustChangePassword`: change the password first |
| Photo stays "Chờ tải" | No network or the server is down; WorkManager retries with backoff. Check Logcat for `okhttp` lines |
| Moshi error `Required value … missing` | A DTO field doesn't match the JSON: compare with Swagger at http://localhost:3000/api/docs and make optional fields nullable |
| Refresh failed, unclear why | Logcat tag `MissNgoc` logs the exception for every failed refresh |
| No notification after grading | Permission denied (Settings → Apps → MissNgoc → Notifications), or the channel is turned off. Check `GradingWatchWorker` in Logcat |
| Screen state lost after rotating | State kept in a plain `remember` instead of the ViewModel or `rememberSaveable` |
| Compose preview is empty or crashes | The preview calls a `…Screen` that needs a ViewModel; preview the `…Content` composable with sample state instead |
