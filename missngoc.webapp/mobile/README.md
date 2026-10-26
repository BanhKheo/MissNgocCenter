# MissNgoc Mobile (Android, Kotlin + XML)

Android client for staff who photograph student answer sheets. It calls the same REST API as the React web app (`missngoc.webapp/apps/web`), so **no backend code is needed**: the app logs in, lists classes, exams and students, uploads photos, starts grading and shows scores.

Admin features stay on the web app: users and roles, ExamDSL editor, answer keys, reviewing uncertain answers, Excel export.

## Scope

| In the app | Web only |
| --- | --- |
| Login, change password on first login | Users, roles, permissions |
| Class list → exam list → student list | ExamDSL editor, answer key import |
| Take or pick photos, upload per student (works offline) | Reviewing answers the AI wasn't sure about |
| Start grading, watch progress, view scores | Report and gradebook templates, Excel export |

Main flow: **log in → pick class → pick exam → pick student → take photos → (auto upload) → Results → Grade**.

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

3. Run the app (▶ in Android Studio, or `gradlew installDebug`). Log in with an account the Admin created on the web.

| Command (from `missngoc.webapp/mobile/`) | What it does |
| --- | --- |
| `gradlew assembleDebug` | Builds `app/build/outputs/apk/debug/app-debug.apk` |
| `gradlew installDebug` | Installs on the running emulator or connected phone |
| `gradlew testDebugUnitTest` | JVM unit tests: JSON parsing, error messages, image sizing |
| `gradlew connectedDebugAndroidTest` | Room database tests on the emulator or phone (Lesson 9) |

The login screen shows the API address the build uses, at the bottom.

## Tech stack (follows the Android Kotlin course)

| Part | Library | Version | Lecture |
| --- | --- | --- | --- |
| Language | Kotlin (JVM 17) | 2.1.20 | 1–3 |
| UI | XML layouts, ViewBinding, Material Components 3 | 1.12.0 | 4, 5, 13 |
| Navigation | Navigation component + Safe Args, one Activity with Fragments | 2.8.5 | 6, 7 |
| State | ViewModel (`AndroidViewModel`) + LiveData | 2.8.7 | 8 |
| Lists | RecyclerView + `ListAdapter` + `DiffUtil` | | 10 |
| Network | Retrofit + Moshi + OkHttp | 2.11.0 / 1.15.1 / 4.12.0 | 11 |
| Images | Coil | 2.7.0 | 11 |
| Local database | Room (Entity, DAO, Database) with kapt | 2.7.1 | 9 |
| Async work | Coroutines: `suspend`, `viewModelScope`, `Dispatchers`, `withContext` | | 9 |
| Login token | DataStore Preferences | 1.1.1 | 9 |
| Database tests | In-memory Room + AndroidJUnit4 | | 9 |
| Data layer | Repository pattern | | 12 |
| Background upload | WorkManager | 2.10.0 | 12 |

Build: Android Gradle Plugin 8.9.2, Gradle 8.14.1, compileSdk/targetSdk 35, minSdk 24.

## Architecture

```text
Fragment (XML + ViewBinding)
   │ observes LiveData, calls ViewModel functions
   ▼
AndroidViewModel ── viewModelScope.launch { ... }
   │
   ▼
Repository (AuthRepository, ClassRepository, SubmissionRepository)
   │                         │
   ▼                         ▼
Room DAOs (local cache,    Retrofit MissNgocApi (NestJS REST API)
 upload queue)               + AuthInterceptor (Bearer token)
   ▲
   └── UploadWorker (WorkManager) sends queued photos when there is network
```

Screens never call Retrofit directly. Lists show data from Room; a refresh downloads from the API and writes into Room, and Room's `LiveData` updates the screen. `AppContainer` creates one instance of each repository, the database, the API client and the token store; ViewModels and the worker get them from `application.appContainer`.

### Package layout

```text
app/src/main/java/com/missngoc/mobile/
├─ MainActivity.kt          single activity: toolbar + NavHostFragment, sends user to Login on 401
├─ MissNgocApplication.kt   creates AppContainer
├─ AppContainer.kt          shared instances (manual dependency injection)
├─ data/
│  ├─ remote/      MissNgocApi, ApiModels (DTOs), ApiClient, AuthInterceptor, SessionEvents, ApiErrors
│  ├─ local/       MissNgocDatabase, TokenStore, entity/Entities.kt, dao/*Dao.kt
│  └─ repository/  AuthRepository, ClassRepository, SubmissionRepository
├─ ui/
│  ├─ login/       LoginFragment/ViewModel, ChangePasswordFragment/ViewModel
│  ├─ classes/     ClassListFragment/ViewModel, ClassAdapter
│  ├─ exams/       ExamListFragment/ViewModel, ExamAdapter
│  ├─ students/    StudentListFragment/ViewModel, StudentAdapter, StudentItem (status labels)
│  ├─ capture/     CaptureFragment/ViewModel, PendingUploadAdapter
│  ├─ results/     ResultsFragment/ViewModel
│  └─ UiErrors.kt  message for a failed refresh
├─ util/           ImageUtils (resize, EXIF rotation), Event, Format (dates, scores)
└─ work/           UploadWorker

app/src/main/res/  layout/, navigation/nav_graph.xml, menu/, values/strings.xml (Vietnamese), xml/
app/src/test/      ApiParsingTest, ImageUtilsTest
app/src/androidTest/  MissNgocDatabaseTest
```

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
| Grading progress | `GET exams/{examId}/grading-runs/latest` | run progress or `null` |

`exams/{id}/submissions` already includes every enrolled student, so the app doesn't call `classes/{id}/students`.

### Login token and session rules

- After login, [AuthInterceptor](app/src/main/java/com/missngoc/mobile/data/remote/AuthInterceptor.kt) adds `Authorization: Bearer <token>` to every request.
- The token is saved in DataStore by [TokenStore](app/src/main/java/com/missngoc/mobile/data/local/TokenStore.kt). On the next start the app opens the cached classes straight away, even offline.
- **`mustChangePassword = true`**: the app opens Change Password and keeps the token in memory only until the password is changed, so restarting the app can't skip that step. Until then the API answers other calls with 403 `PASSWORD_CHANGE_REQUIRED`.
- **HTTP 401** on any request (account locked, token expired after 30 days): the interceptor clears the token and `MainActivity` returns to Login with "Phiên đăng nhập hết hạn".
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
| Preferences | Login token (DataStore Preferences) | Small key–value data |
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

Following the lesson:
- Queries that a screen watches return `LiveData` and are **not** `suspend`: Room runs them in the background and updates the screen when the table changes (slide "Query").
- One-time actions are `suspend` (slide "Add suspend modifier to DAO methods").

```kotlin
@Dao
interface ClassDao {
    @Query("SELECT * FROM classes ORDER BY name")
    fun getAll(): LiveData<List<ClassEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(vararg classes: ClassEntity)

    @Query("DELETE FROM classes")
    suspend fun clear()
}

@Dao
interface PendingUploadDao {
    @Query("SELECT * FROM pending_uploads WHERE exam_id = :examId ORDER BY created_at")
    fun getByExam(examId: String): LiveData<List<PendingUpload>>

    @Query("SELECT * FROM pending_uploads WHERE exam_id = :examId AND student_id = :studentId ORDER BY created_at")
    fun getForStudent(examId: String, studentId: String): LiveData<List<PendingUpload>>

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

**About destructive migration:** when you change an entity and bump `version`, Room deletes every table and starts empty. That's fine for classes, exams and students, which are downloaded again, but photos still waiting in `pending_uploads` would be forgotten. Make sure the queue is empty before installing a build with a new database version, or write a `Migration` instead.

### Coroutines

Network calls, database access and file writes are long-running tasks; on the main thread they would freeze the app. The lesson's dispatcher table, applied to MissNgoc:

| Dispatcher | Lesson description | MissNgoc work |
| --- | --- | --- |
| `Dispatchers.Main` | UI and short tasks | Update `LiveData`, show a score, navigate |
| `Dispatchers.IO` | Network and disk | Write a photo to `filesDir`, delete files (Room `suspend` DAOs and Retrofit `suspend` calls switch threads themselves) |
| `Dispatchers.Default` | CPU intensive | Resize, rotate and compress a photo before upload |

#### ViewModel with `viewModelScope`

As in the lesson's `ColorViewModel`, ViewModels extend `AndroidViewModel` and launch coroutines in `viewModelScope`, which are cancelled when the screen closes. The screen shows Room's data; refresh writes the API's data into Room ([ClassListViewModel.kt](app/src/main/java/com/missngoc/mobile/ui/classes/ClassListViewModel.kt)):

```kotlin
class ClassListViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = application.appContainer.classRepository

    val classes: LiveData<List<ClassEntity>> = repository.classes // from Room

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _refreshing.value = true
            try {
                repository.refreshClasses() // API → Room, in one transaction
            } catch (e: Exception) {
                getApplication<Application>().refreshErrorMessage(e)?.let { _message.value = Event(it) }
            } finally {
                _refreshing.value = false
            }
        }
    }
}
```

Screens that need navigation arguments read them from `SavedStateHandle` (Safe Args puts them there), e.g. `ExamListViewModel(application, savedState)`.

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

### Testing the database

As in the lesson's `DatabaseTest`: an in-memory database created before each test and closed after it ([MissNgocDatabaseTest.kt](app/src/androidTest/java/com/missngoc/mobile/MissNgocDatabaseTest.kt)). DAO functions are `suspend`, so each test body runs in `runBlocking`.

| Test | Checks |
| --- | --- |
| `insertAndRetrieveWaitingUploads` | Inserted photos come back from `getWaiting()`, oldest first |
| `failedUploadIsNotRetriedAutomatically` | A FAILED photo leaves the automatic queue until the user retries it |
| `sameStudentInTwoClassesIsStoredTwice` | The `(class_id, id)` key keeps a student in both classes; refreshing one class doesn't remove them from the other |

Run with an emulator started: `gradlew connectedDebugAndroidTest`, or right-click the class → **Run** in Android Studio.

### Lesson 9 checklist

- [x] Room set up: 4 entities, 4 DAOs, `MissNgocDatabase` singleton
- [x] Coroutines: `suspend` DAOs, `viewModelScope.launch` in ViewModels, `withContext` for photo work
- [x] Coroutines with Room: screens observe `LiveData` from DAOs and keep working offline
- [x] Database test: in-memory Room tests pass

## 3. Screens

One `MainActivity` hosts all screens as Fragments in [nav_graph.xml](app/src/main/res/navigation/nav_graph.xml). IDs are passed with Safe Args: `classId → examId → studentId`. Texts are in Vietnamese in [strings.xml](app/src/main/res/values/strings.xml), with the same status labels as the web app.

| Screen | What it shows | Data |
| --- | --- | --- |
| Login | Username, password, API address | `auth/login` |
| Change password | Current, new (min 8 characters), confirm | `auth/me/password` |
| Classes | Cards with level and student count; pull to refresh; menu → Log out | Room ← `classes` |
| Exams | Open exams, date and question count. MANUAL exams are greyed out (scores are entered on the web) | Room ← `exams?classId=` |
| Students | Each student with status (Chưa có ảnh, Đã có ảnh, Đã chấm, …), score, or "Chờ tải N ảnh" / "Tải ảnh lỗi" for photos still on the phone; menu → Results | Room students + `exams/{id}/submissions` + upload queue |
| Capture | Take a photo (camera app) or pick one; photos waiting to upload with Retry/Delete; number of photos already on the server | `pending_uploads` |
| Results | Latest grading run with progress bar, "Chấm bài mới" / "Chấm lại tất cả", summary (graded, needs review, average) and scores | `grading-runs`, `submissions` |

## 4. Offline photos and background upload (Lesson 12)

Staff take photos in classrooms where Wi-Fi can be weak:

1. A photo is resized, saved in `filesDir/captures/` and added to `pending_uploads` as PENDING, even with no network.
2. `enqueueUploads()` schedules [UploadWorker](app/src/main/java/com/missngoc/mobile/work/UploadWorker.kt) with a "network connected" constraint and exponential backoff (10 s, 20 s, 40 s, …). Unique work with `APPEND_OR_REPLACE` makes sure a photo saved while the worker runs still gets uploaded.
3. The worker uploads each PENDING photo, oldest first. On success it deletes the file and the row.
4. If the network or server fails (timeout, 5xx), the photo stays PENDING and WorkManager retries later.
5. If the server refuses it (400/409: duplicate photo, student not in class, exam archived, grading in progress), the photo becomes FAILED with the server's message. The user taps **Thử lại** (retry) or **Xoá** (delete).
6. If the token is rejected (401), the worker stops; uploads resume after the next login.

## What has been tested

Tested on the Small_Phone emulator (Android 16, API 36) against a mock of the API that returns the same JSON shapes:

- Login: empty form, wrong server address/offline message, successful login, logout and login again, saved session on restart
- Classes → exams → students, including the MANUAL exam message and Vietnamese name order
- Pick a photo and take one with the camera: resized JPEG uploaded as multipart part `file`; temporary files deleted afterwards
- Duplicate photo (409): FAILED card with the server's message, Delete removes it
- Grading: progress bar, scores appear, "no new papers" message from the server
- Offline: cached lists from Room, photo queued as "Chờ tải 1 ảnh", uploaded automatically when the server came back
- Expired token (401): back to Login with "Phiên đăng nhập hết hạn"

Not yet tested against the real NestJS backend and PostgreSQL. Do that next with `npm run dev` and a real account.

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
