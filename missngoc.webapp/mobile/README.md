# MissNgoc Mobile (Android, Kotlin + Jetpack Compose)

Android client for staff who photograph student answer sheets. It calls the same REST API as the React web app (`missngoc.webapp/apps/web`), so **no backend code is needed**: the app logs in, lists classes, exams and students, uploads photos, starts grading, shows scores, and sends a notification when grading finishes.

Admin features stay on the web app: users and roles, ExamDSL editor, answer keys, reviewing uncertain answers, Excel export.

UI rules (colors, type, components, status tags, layouts, notifications) that keep the app consistent with the web: [UI-STYLE.md](UI-STYLE.md).

> **Status (29/11/2026):** the code in `app/` still uses XML layouts, ViewBinding and Fragments. This README describes the Compose version that meets the course requirements. Items marked 🔧 are planned and not in the code yet; everything else already exists and only moves from Fragments to Compose screens. The data layer (Retrofit, Room, DataStore, WorkManager, repositories) stays as it is.

## Course requirements

Where each requirement and rubric item is met.

| Requirement / rubric item | How MissNgoc meets it | Where | Status |
| --- | --- | --- | --- |
| Jetpack Compose UI | Every screen is a `@Composable`; one `ComponentActivity` | `ui/*/…Screen.kt` | 🔧 |
| Material Design | Material 3 components, `MissNgocTheme` with light and dark color schemes | `ui/theme/` | 🔧 (Material 3 exists in XML today) |
| Portrait and landscape | Layout chosen from `WindowSizeClass`: one column on phones in portrait, two panes or a grid in landscape | [Responsive layout](#responsive-layout-portrait-and-landscape) | 🔧 |
| MVVM: ViewModel, LiveData, StateFlow | `AndroidViewModel` exposes `StateFlow<UiState>`; the upload queue's WorkManager status is `LiveData` | [Architecture](#architecture) | 🔧 StateFlow (ViewModel + LiveData exist) |
| Separate module or class per feature | One package per feature: screen, ViewModel, UI state | [Package layout](#package-layout) | ✅ |
| Room / Retrofit + Coroutines | Retrofit `suspend` calls to the NestJS API, Room cache and upload queue | Sections [1](#1-connecting-to-the-api) and [2](#2-persistence-room--coroutines-lesson-9) | ✅ |
| DataStore / SharedPreferences | Login token and the last opened class in DataStore Preferences | `TokenStore` | ✅ token, 🔧 last class |
| Jetpack Navigation, 2–3+ screens | Navigation Compose with type-safe routes, 7 screens | [Screens](#3-screens-and-navigation) | 🔧 (Navigation with Fragments exists) |
| Interactivity: form, search, filter | Login and change-password forms with validation; search on classes and students; status filter chips on students | [Search, filters and forms](#4-search-filters-and-forms) | ✅ forms, 🔧 search and filters |
| Notifications | "Grading finished" and "photo upload failed" notifications | [Notifications](#6-notifications) | 🔧 |
| Error handling | Server messages, 401/403/429, offline mode, upload retry | [Session rules](#login-token-and-session-rules), [Offline upload](#5-offline-photos-and-background-upload-lesson-12) | ✅ |
| Unit tests (3+ on core functions) | JSON parsing, error messages, image sizing, formatting, search and filter | [Tests](#7-tests) | ✅ (filter test 🔧) |

## Scope

| In the app | Web only |
| --- | --- |
| Login, change password on first login | Users, roles, permissions |
| Class list → exam list → student list, with search and filters | ExamDSL editor, answer key import |
| Take or pick photos, upload per student (works offline) | Reviewing answers the AI wasn't sure about |
| Start grading, watch progress, view scores, get notified when done | Report and gradebook templates, Excel export |

Main flow: **log in → pick class → pick exam → pick student → take photos → (auto upload) → Results → Grade → notification "Đã chấm xong"**.

## Run it

Requirements: Android Studio (or JDK 17 + Android SDK 35), an emulator or a phone, and the backend running (`npm run dev` from the repo root, see the root [README](../../README.md)).

1. Open `missngoc.webapp/mobile/` in Android Studio, or use the Gradle wrapper from that folder.
2. Set the API address in `local.properties` (this file is not committed; Android Studio creates it with `sdk.dir`):

   ```properties
   # Emulator: 10.0.2.2 is the PC the emulator runs on
   missngoc.apiUrl=http://10.0.2.2:3000/api/v1/
   # Real phone on the same Wi-Fi: the PC's IP, and allow port 3000 in Windows Firewall
   # missngoc.apiUrl=http://192.168.1.20:3000/api/v1/
   ```

3. Run the app (▶ in Android Studio, or `gradlew installDebug`). Log in with an account the Admin created on the web. On Android 13+, allow notifications when asked.

| Command (from `missngoc.webapp/mobile/`) | What it does |
| --- | --- |
| `gradlew assembleDebug` | Builds `app/build/outputs/apk/debug/app-debug.apk` |
| `gradlew installDebug` | Installs on the running emulator or connected phone |
| `gradlew testDebugUnitTest` | JVM unit tests: JSON parsing, error messages, image sizing, search and filter |
| `gradlew connectedDebugAndroidTest` | Room database tests on the emulator or phone (Lesson 9) |

The login screen shows the API address the build uses, at the bottom.

## Tech stack

| Part | Library | Rubric item |
| --- | --- | --- |
| Language | Kotlin 2.1.20 (JVM 17) + Compose compiler plugin `org.jetbrains.kotlin.plugin.compose` 2.1.20 | Code quality |
| UI | Jetpack Compose (Compose BOM), Material 3, `activity-compose` | UI and UX |
| Responsive layout | `material3-window-size-class` (`WindowSizeClass`) | Responsiveness |
| Navigation | Navigation Compose 2.8.5, type-safe routes (`@Serializable`, `kotlinx-serialization` plugin) | Ease of use |
| State | `AndroidViewModel` + `StateFlow` (`collectAsStateWithLifecycle`), `LiveData` (`observeAsState`) for WorkManager status, lifecycle 2.8.7 | Architecture |
| Network | Retrofit 2.11.0 + Moshi 1.15.1 + OkHttp 4.12.0 | Remote data |
| Images | Coil 2.7.0 (`coil-compose`) | UI |
| Local database | Room 2.7.1 (Entity, DAO, Database) with kapt, `Flow` queries | Data persistence |
| Async work | Coroutines: `suspend`, `viewModelScope`, `Dispatchers`, `withContext`, `Flow` | Architecture |
| Preferences | DataStore Preferences 1.1.1 | Data persistence |
| Background work | WorkManager 2.10.0 (photo upload, grading watch) | Data management |
| Notifications | `NotificationCompat`, notification channels, `POST_NOTIFICATIONS` permission | User interactivity |
| Tests | JUnit 4, in-memory Room + AndroidJUnit4 | Testing |

Build: Android Gradle Plugin 8.9.2, Gradle 8.14.1, compileSdk/targetSdk 35, minSdk 24. Use the latest stable Compose BOM that works with Kotlin 2.1.20 when adding Compose.

## Architecture

MVVM with a repository layer:

```text
Composable screen (stateless content + Screen wrapper)
   │ collects StateFlow<UiState>, sends events (onQueryChange, onRefresh, onTakePhoto…)
   ▼
AndroidViewModel ── viewModelScope.launch { ... }
   │ combines repository Flows into one UiState with stateIn(...)
   ▼
Repository (AuthRepository, ClassRepository, SubmissionRepository)
   │                          │
   ▼                          ▼
Room DAOs (Flow queries,    Retrofit MissNgocApi (NestJS REST API)
 local cache, upload queue)   + AuthInterceptor (Bearer token)
   ▲
   ├── UploadWorker (WorkManager) sends queued photos when there is network
   └── GradingWatchWorker checks the grading run and posts the "done" notification
```

Rules:

- Screens never call Retrofit or Room. They get one `UiState` from their ViewModel and call its functions.
- Each screen is split in two: `ClassListScreen(viewModel)` collects state, and `ClassListContent(state, onEvent…)` only draws it. The content composable has no ViewModel, so it has `@Preview`s for portrait, landscape and dark mode.
- Lists show data from Room. A refresh downloads from the API and writes into Room, and Room's `Flow` updates the screen.
- `AppContainer` creates one instance of each repository, the database, the API client, the token store and the notifier; ViewModels and workers get them from `application.appContainer` (manual dependency injection).

### StateFlow and LiveData

| Type | Used for | Read in Compose with |
| --- | --- | --- |
| `StateFlow<UiState>` | Everything a screen shows: lists, query, filter, refreshing, message | `collectAsStateWithLifecycle()` |
| `Flow<List<…>>` from Room | Inputs to the ViewModel's state | combined in the ViewModel, not read by screens |
| `LiveData<List<WorkInfo>>` | Whether the upload worker is running, from `WorkManager.getWorkInfosForUniqueWorkLiveData` | `observeAsState()` on the Capture screen |

A one-time message (Snackbar) is a nullable `message` field in the state. The screen shows it, then calls `viewModel.messageShown()`. This replaces the old `Event` wrapper.

### Package layout

```text
app/src/main/java/com/missngoc/mobile/
├─ MainActivity.kt          ComponentActivity: setContent { MissNgocTheme { MissNgocApp(windowSizeClass) } }
├─ MissNgocApplication.kt   creates AppContainer and the notification channels
├─ AppContainer.kt          shared instances (manual dependency injection)
├─ data/
│  ├─ remote/      MissNgocApi, ApiModels (DTOs), ApiClient, AuthInterceptor, SessionEvents, ApiErrors
│  ├─ local/       MissNgocDatabase, TokenStore, entity/Entities.kt, dao/*Dao.kt
│  └─ repository/  AuthRepository, ClassRepository, SubmissionRepository
├─ ui/
│  ├─ theme/       Color.kt, Type.kt, Shape.kt, Theme.kt (MissNgocTheme)
│  ├─ components/  ListCard, StatusTag, ScoreBadge, StatTile, SearchField, StatusFilterChips,
│  │               EmptyState, LoadingCards, MissNgocTopBar, AdaptiveList
│  ├─ navigation/  Routes.kt (type-safe routes), MissNgocNavHost.kt
│  ├─ login/       LoginScreen, LoginViewModel, ChangePasswordScreen, ChangePasswordViewModel
│  ├─ classes/     ClassListScreen, ClassListViewModel, ClassListUiState
│  ├─ exams/       ExamListScreen, ExamListViewModel, ExamListUiState
│  ├─ students/    StudentListScreen, StudentListViewModel, StudentItem, StudentFilter
│  ├─ capture/     CaptureScreen, CaptureViewModel
│  ├─ results/     ResultsScreen, ResultsViewModel
│  └─ UiErrors.kt  message for a failed refresh
├─ notifications/  Notifier (channels, grading finished, upload failed)
├─ util/           ImageUtils (resize, EXIF rotation), Format (dates, scores), Search (accent-insensitive match)
└─ work/           UploadWorker, GradingWatchWorker

app/src/main/res/  values/strings.xml (Vietnamese), values/themes.xml (splash/window only), xml/, drawable/
app/src/test/      ApiParsingTest, ImageUtilsTest, StudentFilterTest
app/src/androidTest/  MissNgocDatabaseTest
```

`res/layout/`, `res/navigation/` and `res/menu/` are removed after the migration: layouts are composables, the navigation graph is `MissNgocNavHost`, and menus are top bar actions.

## 1. Connecting to the API

### HTTP and the base URL

The API listens on port 3000 with the prefix `/api/v1` ([main.ts](../../missngoc.services/api/src/main.ts)). The base URL comes from `local.properties` through `BuildConfig.API_BASE_URL` ([app/build.gradle.kts](app/build.gradle.kts)).

The center runs the API over plain HTTP on its LAN, and Android blocks `http://` by default, so [network_security_config.xml](app/src/main/res/xml/network_security_config.xml) allows cleartext traffic and the manifest references it.

### Response format

Every JSON response is wrapped by [response.interceptor.ts](../../missngoc.services/api/src/common/response.interceptor.ts):

```json
{ "status": 200, "data": { ... }, "timestamp": "...", "path": "/api/v1/..." }
```

List endpoints return a page inside `data` ([pagination.ts](../../missngoc.services/api/src/common/pagination.ts)): `{ items, total, page, pageSize }`. In the app this is `ApiResponse<T>` and `Paged<T>` in [ApiModels.kt](app/src/main/java/com/missngoc/mobile/data/remote/ApiModels.kt). `data` is nullable because `grading-runs/latest` returns `null` before the first run; `requireData()` unwraps it everywhere else.

### Endpoints used

All of these already exist in `missngoc.services/api` ([MissNgocApi.kt](app/src/main/java/com/missngoc/mobile/data/remote/MissNgocApi.kt)):

| Call | Endpoint | Returns |
| --- | --- | --- |
| Login | `POST auth/login` | `{ accessToken, user }` |
| Change password | `PUT auth/me/password` | 204, no body |
| Classes | `GET classes?pageSize=200` | page of classes (with `studentCount`) |
| Exams of a class | `GET exams?classId=…&pageSize=200` | page of open exams (with `gradingMode`) |
| Students + their status | `GET exams/{examId}/submissions` | plain list: one row per student with `status`, `imageCount`, `score` |
| Upload a photo | `POST exams/{examId}/submissions/{studentId}/images` | multipart, part name **`file`**, max 15 MB |
| Start grading | `POST exams/{examId}/grading-runs` body `{ "regrade": false }` | run progress |
| Grading progress | `GET exams/{examId}/grading-runs/latest` | run progress or `null` (also used by `GradingWatchWorker`) |

`exams/{id}/submissions` already includes every enrolled student, so the app doesn't call `classes/{id}/students`. Search and filters run on the phone over this list and the cached classes; no new endpoint is needed.

### Login token and session rules

- After login, [AuthInterceptor](app/src/main/java/com/missngoc/mobile/data/remote/AuthInterceptor.kt) adds `Authorization: Bearer <token>` to every request.
- The token is saved in DataStore by [TokenStore](app/src/main/java/com/missngoc/mobile/data/local/TokenStore.kt). On the next start the app opens the cached classes straight away, even offline.
- **`mustChangePassword = true`**: the app opens Change Password and keeps the token in memory only until the password is changed, so restarting the app can't skip that step. Until then the API answers other calls with 403 `PASSWORD_CHANGE_REQUIRED`.
- **HTTP 401** on any request (account locked, token expired after 30 days): the interceptor clears the token and the app navigates to Login (clearing the back stack) with "Phiên đăng nhập hết hạn".
- **HTTP 403** otherwise (missing permission, or a teacher opening a class they don't teach): the server's message is shown.
- **HTTP 429** on login (more than 10 attempts per minute): "Thử quá nhiều lần".
- Error messages come from the server's `message` field (Vietnamese), parsed in [ApiErrors.kt](app/src/main/java/com/missngoc/mobile/data/remote/ApiErrors.kt). No network: "Không kết nối được máy chủ".

There is no sign-up or forgot-password flow. Accounts are created by the Admin on the web.

## 2. Persistence: Room + coroutines (Lesson 9)

This part follows Lesson 9, *App architecture (persistence)*. The server (NestJS + PostgreSQL) stays the source of truth; the phone keeps a local copy so lists open without network, and photos survive weak Wi-Fi until they are uploaded.

### Where each kind of data is stored

Lesson 9 lists four ways to store data in an Android app. MissNgoc uses three:

| Storage (Lesson 9) | MissNgoc data | Why |
| --- | --- | --- |
| App-specific storage | Photos waiting to upload (`filesDir/captures/`); the camera's full-size shot (`cacheDir/camera/`, deleted after resizing) | Private to the app; deleted after upload |
| Preferences (DataStore) | Login token; 🔧 last opened class and exam, so the app reopens where the user stopped (the web does the same with `localStorage`) | Small key–value data |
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

### Coroutines

Network calls, database access and file writes are long-running tasks; on the main thread they would freeze the app. The lesson's dispatcher table, applied to MissNgoc:

| Dispatcher | Lesson description | MissNgoc work |
| --- | --- | --- |
| `Dispatchers.Main` | UI and short tasks | Update `StateFlow`, navigate, show a Snackbar |
| `Dispatchers.IO` | Network and disk | Write a photo to `filesDir`, delete files (Room `suspend` DAOs and Retrofit `suspend` calls switch threads themselves) |
| `Dispatchers.Default` | CPU intensive | Resize, rotate and compress a photo; filter a long student list |

#### ViewModel with `StateFlow`

ViewModels extend `AndroidViewModel`, launch coroutines in `viewModelScope` (cancelled when the screen leaves the back stack), and expose a single `StateFlow` built from Room's `Flow` plus the screen's own inputs ([ClassListViewModel.kt](app/src/main/java/com/missngoc/mobile/ui/classes/ClassListViewModel.kt)):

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
- [x] Coroutines with Room: screens observe Room queries and keep working offline (`LiveData` today, 🔧 `Flow` + `StateFlow`)
- [x] Database test: in-memory Room tests pass

## 3. Screens and navigation

One `MainActivity` (`ComponentActivity`) calls `setContent { MissNgocTheme { MissNgocApp(windowSizeClass) } }`. `MissNgocNavHost` holds every screen. Routes are type-safe (Navigation Compose 2.8):

```kotlin
@Serializable object LoginRoute
@Serializable object ChangePasswordRoute
@Serializable object ClassesRoute
@Serializable data class ExamsRoute(val classId: String)
@Serializable data class StudentsRoute(val classId: String, val examId: String)
@Serializable data class CaptureRoute(val examId: String, val studentId: String)
@Serializable data class ResultsRoute(val examId: String)
```

- Start destination: `ClassesRoute` when a token is saved, otherwise `LoginRoute`.
- After login or a 401, navigate with `popUpTo(0) { inclusive = true }` so Back doesn't return to a screen that needs the old session.
- `ResultsRoute` has a deep link `missngoc://exams/{examId}/results`, which the "grading finished" notification opens.
- Transitions: Navigation Compose's default fade, and slide horizontally between list levels (classes → exams → students). Respect the system's "Remove animations" setting.

Texts are in Vietnamese in [strings.xml](app/src/main/res/values/strings.xml), read with `stringResource()`, with the same status labels as the web app.

| Screen | What it shows | User input | Data |
| --- | --- | --- | --- |
| Login | Username, password, API address | Form with validation | `auth/login` |
| Change password | Current, new (min 8 characters), confirm | Form with validation | `auth/me/password` |
| Classes | Cards with level and student count; pull to refresh; top bar → Log out | 🔧 Search by class name | Room ← `classes` |
| Exams | Open exams, date and question count. MANUAL exams are greyed out (scores are entered on the web) | | Room ← `exams?classId=` |
| Students | Each student with status tag, score, or "Chờ tải N ảnh" / "Tải ảnh lỗi"; top bar → Results | 🔧 Search by name or code, 🔧 status filter chips | Room students + `exams/{id}/submissions` + upload queue |
| Capture | Student name in large type; take a photo (camera) or pick one; photos waiting to upload with Retry/Delete | Camera, gallery, retry, delete | `pending_uploads` |
| Results | Latest grading run with progress bar, "Chấm bài mới" / "Chấm lại tất cả", stat tiles (graded, needs review, average) and scores | Start grading, confirm regrade | `grading-runs`, `submissions` |

### Responsive layout (portrait and landscape)

🔧 `MainActivity` computes `calculateWindowSizeClass(this)` and passes it down. Screens don't check orientation directly; they check the width class:

| Width class | Typical device | Lists (classes, exams, students) | Capture | Results |
| --- | --- | --- | --- | --- |
| Compact | Phone, portrait | One column (`LazyColumn`) | Name on top, buttons below, queue below | Tiles in a row, scores below |
| Medium / Expanded | Phone in landscape, tablet | Grid (`LazyVerticalGrid(GridCells.Adaptive(320.dp))`) | Two panes: name and status left, buttons and queue right | Two panes: progress and tiles left, scores right |

- The orientation is **not** locked in the manifest.
- State survives rotation: screen data is in the ViewModel; text fields and the selected filter use `rememberSaveable`; the camera's output `Uri` is kept in `SavedStateHandle`, because the system may destroy the activity while the camera app is open.
- Phone landscape is short, so the top bar uses the small variant and long screens scroll.

Details in [UI-STYLE.md](UI-STYLE.md#4-layout-portrait-and-landscape).

## 4. Search, filters and forms

### Forms

Login and Change password validate before calling the API, and show errors under the field (`OutlinedTextField` with `isError` and `supportingText`), not in a dialog:

| Field | Rule | Message |
| --- | --- | --- |
| Username, password | Not empty | "Nhập tên đăng nhập và mật khẩu" |
| New password | At least 8 characters | "Mật khẩu mới phải có ít nhất 8 ký tự" |
| Confirm | Same as new password | "Hai lần nhập mật khẩu mới không giống nhau" |

The keyboard's action button moves to the next field, and on the last field submits (`ImeAction.Next` / `ImeAction.Done`). The submit button shows progress and is disabled while the request runs.

### Search 🔧

- **Classes:** search field above the list, matches the class name.
- **Students:** search field, matches the full name or the student code.
- Matching ignores case and Vietnamese accents ("nguyen" finds "Nguyễn", "d" finds "đ"), the same as the web's search. It lives in `util/Search.kt` (`matchesQuery`) and is unit tested.
- Search runs on the cached list, so it works offline and needs no new API.
- The query stays in the ViewModel, so it survives rotation and coming back from Capture.

### Status filter 🔧

Filter chips above the student list, one selected at a time:

| Chip | Shows |
| --- | --- |
| Tất cả | Everyone |
| Chưa có ảnh | `NO_IMAGE` and no photo waiting on the phone |
| Chờ tải | Photos waiting or failed on the phone |
| Cần duyệt | `NEEDS_REVIEW` |
| Đã chấm | `GRADED` |

Each chip shows its count ("Chưa có ảnh (5)"). Search and filter combine. The filter logic is a pure function in `ui/students/StudentFilter.kt`, so it can be tested without Android.

## 5. Offline photos and background upload (Lesson 12)

Staff take photos in classrooms where Wi-Fi can be weak:

1. A photo is resized, saved in `filesDir/captures/` and added to `pending_uploads` as PENDING, even with no network.
2. `enqueueUploads()` schedules [UploadWorker](app/src/main/java/com/missngoc/mobile/work/UploadWorker.kt) with a "network connected" constraint and exponential backoff (10 s, 20 s, 40 s, …). Unique work with `APPEND_OR_REPLACE` makes sure a photo saved while the worker runs still gets uploaded.
3. The worker uploads each PENDING photo, oldest first. On success it deletes the file and the row.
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
| Grading finished | "Đã chấm xong {exam title}" | "{graded}/{total} bài · {needsReview} cần duyệt" | Results for that exam (deep link) |
| Upload failed | "Tải ảnh lỗi" | "{student name}: {server message}" | Capture for that student |

How "grading finished" works: after **Chấm bài mới** or **Chấm lại tất cả**, the app enqueues `GradingWatchWorker` (unique work per exam, needs network). The worker calls `grading-runs/latest`; if the run is still going it enqueues itself again with a 30 s delay, and when it has finished it posts the notification. If the Results screen is open, the screen already shows the result, so the worker skips the notification.

Permission: on Android 13+ (API 33) the app asks for `POST_NOTIFICATIONS` the first time the user starts grading, with a short explanation first. If the user says no, everything still works; Results shows progress while open. Notifications use the app's small icon and the `mn_primary` accent color, and group per exam so a class of 30 failed photos is one stack.

## 7. Tests

| Test | Type | Core function checked |
| --- | --- | --- |
| `ApiParsingTest` (4 tests) | JVM | Paged classes, submission rows, `null` latest run, server error message parsed from JSON |
| `ImageUtilsTest` (4 tests) | JVM | Photo downscaling for small, normal and huge photos; date and score formatting |
| 🔧 `StudentFilterTest` | JVM | Accent-insensitive search ("nguyen" → "Nguyễn"), status filter, search + filter together, counts per chip |
| `MissNgocDatabaseTest` (3 tests) | Instrumented (Room in memory) | Upload queue order, FAILED photos leave the automatic queue, same student in two classes |

`MissNgocDatabaseTest` follows the lesson's `DatabaseTest`: an in-memory database created before each test and closed after it ([MissNgocDatabaseTest.kt](app/src/androidTest/java/com/missngoc/mobile/MissNgocDatabaseTest.kt)). DAO functions are `suspend`, so each test body runs in `runBlocking`. With `Flow` DAOs, read the first value with `.first()`.

Run JVM tests with `gradlew testDebugUnitTest`, database tests with an emulator started and `gradlew connectedDebugAndroidTest`.

## What has been tested

On the **XML version**, on the Small_Phone emulator (Android 16, API 36) against a mock of the API that returns the same JSON shapes:

- Login: empty form, wrong server address/offline message, successful login, logout and login again, saved session on restart
- Classes → exams → students, including the MANUAL exam message and Vietnamese name order
- Pick a photo and take one with the camera: resized JPEG uploaded as multipart part `file`; temporary files deleted afterwards
- Duplicate photo (409): FAILED card with the server's message, Delete removes it
- Grading: progress bar, scores appear, "no new papers" message from the server
- Offline: cached lists from Room, photo queued as "Chờ tải 1 ảnh", uploaded automatically when the server came back
- Expired token (401): back to Login with "Phiên đăng nhập hết hạn"

Not yet tested against the real NestJS backend and PostgreSQL. Do that next with `npm run dev` and a real account.

🔧 To test on the **Compose version**, in addition to the list above:

- Every screen in portrait and landscape, and rotating while a form is half filled, while searching, and with the camera open
- Light and dark mode; the largest system font size
- Search with and without accents; each filter chip; search + filter together
- Notification permission allowed and denied; "grading finished" with the app in the background, and tapping it opens Results
- Upload refused while the app is in the background: "Tải ảnh lỗi" notification opens Capture

## Troubleshooting

| Problem | Cause and fix |
| --- | --- |
| "Không kết nối được máy chủ" on the emulator | API not running (`npm run api:dev`), or `missngoc.apiUrl` is wrong. The login screen shows the address in use |
| Works on emulator, times out on a phone | Use the PC's Wi-Fi IP in `local.properties`, allow port 3000 in Windows Firewall, same Wi-Fi network |
| `CLEARTEXT communication not permitted` | `network_security_config.xml` missing or not referenced in the manifest |
| Every call returns 401 | Token not saved or not sent: check `AuthInterceptor` |
| 403 right after first login | `mustChangePassword`: change the password first |
| Photo stays "Chờ tải" | No network or the server is down; WorkManager retries with backoff. Check Logcat for `okhttp` lines |
| Moshi error `Required value … missing` | A DTO field doesn't match the JSON: compare with Swagger at http://localhost:3000/api/docs and make optional fields nullable |
| Refresh failed, unclear why | Logcat tag `MissNgoc` logs the exception for every failed refresh |
| No notification after grading | Permission denied (Settings → Apps → MissNgoc → Notifications), or the channel is turned off. Check `GradingWatchWorker` in Logcat |
| Screen state lost after rotating | State kept in a plain `remember` instead of the ViewModel or `rememberSaveable` |
| Compose preview is empty or crashes | The preview calls a `…Screen` that needs a ViewModel; preview the `…Content` composable with sample state instead |
