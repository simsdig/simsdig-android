# Arsitektur & Struktur Modul — CoreApp

Dokumen ini adalah **rujukan wajib** saat membuat fitur baru atau memigrasi fitur lama.
Prinsip: **MVVM murni + Clean Architecture per-feature module**, DI pakai **Koin**, build di-drive oleh **convention plugins** (`build-logic`).

Referensi implementasi hidup: **`:feature:lms`** — tiru struktur & gayanya, jangan tiru kode legacy di `:app/ui/screen/*`.

---

## 1. Topologi Modul

```
build-logic/                 composite build — convention plugins (tidak diubah rutin)
:app                         composition root — MainActivity, CoreApplication, NavigationGraph, scaffold/BottomBar, Koin aggregation

:core:common                 com.android.core.common       — Resource, Constant, provider, session/datastore + shared kernel (upload/presigned, current-user)
:core:network                com.android.core.network      — Retrofit/OkHttp/Gson, interceptor, qualifier retrofit & uploadOkHttpClient
:core:designsystem           com.android.core.designsystem — theme + design token + komponen Compose reusable
:core:question               com.android.core.question     — kontrak Question JSON (9 tipe soal): model, DTO/mapper, dan field jawaban Compose; dipakai bareng :feature:cbt (ujian) & :feature:lms (kuis)

:feature:auth                login + school selection + splash
:feature:home                dashboard
:feature:announcement
:feature:attendance
:feature:achievement
:feature:letter
:feature:profile
:feature:lms                 reference implementation
```

> Selama migrasi, `:domain` + `:data` legacy masih ada sebagai "bucket sisa" dan dihapus setelah kosong.

### Aturan Dependensi (WAJIB)

```
:app                → semua :feature:* + semua :core:*
:feature:*          → :core:common, :core:network, :core:designsystem, :core:question   (HANYA ini)
:core:network       → :core:common
:core:designsystem  → :core:common (opsional)
:core:question      → :core:designsystem
:core:common        → (tidak depend modul lain)
```

- ❌ Feature **dilarang** depend `:data`, `:domain`, `:app`, atau `:feature:*` lain.
- ❌ Tidak boleh ada siklus. Core tidak pernah depend feature.
- ✅ Berbagi bean lintas modul lewat **named Koin qualifier**, bukan module dependency.
- ✅ Concern **lintas-fitur** (upload/presigned, current-user) tinggal di `:core:common` (shared kernel), bukan diduplikasi tiap feature atau dikunci di satu feature. Feature meng-konsumsinya via `:core:common`.

---

## 2. Struktur Folder Feature Module (canonical)

```
feature/<name>/
├── build.gradle.kts                     plugins { id("coreapp.android.feature") }
│                                         deps: :core:common, :core:network, :core:designsystem
└── src/main/java/com/android/feature/<name>/
    ├── data/
    │   ├── remote/
    │   │   ├── <Name>ApiService.kt       Retrofit interface (path relatif "api/...")
    │   │   └── dto/                       request/response DTO (+ envelope generik, Gson adapter)
    │   ├── mapper/
    │   │   └── <Name>Mappers.kt          Dto.toDomain() — SEMUA nullability diserap di sini
    │   └── repository/
    │       └── <Name>RepositoryImpl.kt   implement interface domain; return Flow<Resource<T>>
    ├── domain/
    │   ├── model/                        model Kotlin murni (null-free)
    │   ├── repository/
    │   │   └── <Name>Repository.kt       INTERFACE saja
    │   └── usecase/                      tipis, satu tanggung jawab, operator fun invoke()
    ├── ui/
    │   ├── <screen>/                     SATU folder per screen
    │   │   ├── <Screen>ViewModel.kt      plain ViewModel; StateFlow + Channel effect
    │   │   ├── <Screen>UiState.kt        data class immutable (+ sealed interface <Screen>Effect)
    │   │   ├── <Screen>Screen.kt         STATEFUL — punya VM, collect state, map effect → navigasi
    │   │   └── <Screen>Content.kt        STATELESS — terima uiState + lambda on...()
    │   └── components/                   composable milik feature
    ├── di/
    │   └── <Name>Module.kt               Koin: single(repo/api) + factory(usecase) + viewModel(VM)
    └── navigation/
        ├── <Name>Routes.kt               konstanta route + builder type-safe (Routes.detail(id))
        └── <Name>NavGraph.kt             NavGraphBuilder.<name>NavGraph(navController) — satu-satunya API publik
```

Tambahan opsional:
- **Form screen** → `<Screen>FormState.kt` + `<Screen>FormErrors.kt`.
- **UI shaping** → `<Name>UiMapper.kt` / `<Name>UiModel.kt`.
- **Bottom-tab root** → ekspor `<Name>TabRoute(navController)` dari `navigation/`.

---

## 3. Aturan Gaya MVVM (murni — TANPA MVI)

| Aspek | Aturan |
|---|---|
| **State** | Satu `data class <Screen>UiState` immutable → di-expose `StateFlow`; derived value pakai property `get()`. |
| **Intent** | **Public function** di ViewModel (`refresh()`, `submit()`, `openCourse(id)`). **BUKAN** `sealed Event` + `onEvent()`. |
| **One-off effect** | `sealed interface <Screen>Effect` via `Channel(...).receiveAsFlow()` (navigasi, toast). |
| **ViewModel** | Plain `androidx.lifecycle.ViewModel`, dikonstruksi Koin. Tanpa `@HiltViewModel`. |
| **Screen vs Content** | `Screen` = stateful (`koinViewModel()` + `collectAsStateWithLifecycle()` + handle effect). `Content` = stateless (`uiState` + lambda), previewable/testable. |
| **Alur data** | `ViewModel → UseCase (operator invoke) → Repository interface → RepositoryImpl → ApiService/DataStore`, dibungkus `Resource<T>` sebagai `Flow`. |

Contoh minimal (lihat `feature/lms/ui/courses/` untuk versi lengkap):

```kotlin
// <Screen>UiState.kt
data class CoursesUiState(
    val isLoading: Boolean = false,
    val courses: List<Course> = emptyList(),
    val error: String? = null,
) {
    val isEmpty: Boolean get() = !isLoading && error == null && courses.isEmpty()
}

sealed interface CoursesEffect {
    data class NavigateToCourse(val courseId: String) : CoursesEffect
    data class ShowToast(val message: String) : CoursesEffect
}

// <Screen>ViewModel.kt — intent = public function
class CoursesViewModel(private val getCourses: GetCoursesUseCase) : ViewModel() {
    private val _uiState = MutableStateFlow(CoursesUiState())
    val uiState = _uiState.asStateFlow()
    private val _effect = Channel<CoursesEffect>()
    val effect = _effect.receiveAsFlow()

    fun refresh() = load()
    fun openCourse(id: String) { _effect.trySend(CoursesEffect.NavigateToCourse(id)) }
    // ...
}
```

---

## 4. DI (Koin) — konvensi scoping

- `single` → repository + API service.
- `factory` → use case.
- `viewModel` → ViewModel (di-inject di Compose via `koinViewModel()`).
- Tiap modul punya **satu** module val (`<name>Module`); di-aggregate di `CoreApplication.startKoin { modules(...) }`.
- Bean network dibagi lewat qualifier: `named("retrofit")`, `named("uploadOkHttpClient")`.

```kotlin
val announcementModule = module {
    single { get<Retrofit>(qualifier = named("retrofit")).create(AnnouncementApiService::class.java) }
    single<AnnouncementRepository> { AnnouncementRepositoryImpl(api = get()) }
    factory { GetAnnouncementsUseCase(get()) }
    viewModel { AnnouncementListViewModel(get()) }
}
```

---

## 5. Navigasi antar-modul

- Feature meng-expose **hanya** `<Name>Routes` (konstanta + builder) dan `NavGraphBuilder.<name>NavGraph(navController)`.
- Screen/ViewModel internal **tak pernah** disebut dari `:app`.
- `:app` `NavigationGraph.kt` memanggil tiap `<name>NavGraph(navController)` di dalam `NavHost`-nya (pola `lmsNavGraph(navController)`).
- Arg dilewatkan sebagai path segment (`announcement/detail/{slug}`) dan dibaca dari `backStackEntry.arguments`.

---

## 6. Isi Core Module

**`:core:common`** — kernel bersama non-UI. **Inti:** `Resource`, `Constant`, `SessionExpiredEvent`, provider `AuthTokenProvider` & `SchoolProvider`, session/token DataStore (`AuthPreferences` + `dataStoreModule`). **Shared cross-feature concerns** (dipakai banyak fitur → diangkat ke sini supaya feature tak saling-depend): **upload/presigned** (`upload/`: `CreatePresigned`/`Presigned`, `PresignedApiService`, `UploadRepository`, `CreatePresignedUrlUseCase`, `uploadModule`) dan **current-user** (`user/`: `CurrentUser`+`UserType`(+model bersarang), `UserRepository`, `GetCurrentUserUseCase`, `userModule`). Modul ini punya dep `retrofit`/`gson` + `coroutines`; `*ApiService` shared dibuat via `get<Retrofit>(named("retrofit"))` (runtime, tanpa compile-dep ke `:core:network`).

**`:core:network`** — `NetworkModule` (Gson, OkHttp default + `uploadOkHttpClient`, Retrofit `retrofit`), interceptor (`AuthInterceptor`, `DynamicBaseUrlInterceptor`, `TokenAuthenticator`, `WebViewCookieJar`, `RetryUtils`), BuildConfig `BASE_URL`/`IS_DEVELOPMENT` + flavor `development`/`production`. Base URL runtime dari `SchoolProvider` via `DynamicBaseUrlInterceptor`. `*ApiService` per-fitur **tidak** di sini — dibuat di feature module via `get<Retrofit>(named("retrofit")).create(...)`.

**`:core:designsystem`** — theme (`Theme`, `Color`, `AppColors`, `Type`, `Shape`, `Dimensions`), design token (lihat `.docs/DESIGN_SYSTEM.md` + `.docs/Color.md`), komponen Compose reusable (button, field, toast, dialog, loading, permission handler).

---

## 7. Checklist bikin feature module baru

1. `settings.gradle.kts` → `include(":feature:<name>")`.
2. `feature/<name>/build.gradle.kts` → `id("coreapp.android.feature")`; deps hanya `:core:*`.
3. Bangun folder sesuai §2; ikuti gaya MVVM §3.
4. Buat `<name>Module` (§4), daftarkan di `CoreApplication`.
5. Ekspos `<Name>Routes` + `<name>NavGraph()`, daftarkan di `:app` `NavigationGraph.kt`.
6. Verifikasi: `./gradlew :feature:<name>:assembleDevelopmentDebug` lalu `:app:assembleDevelopmentDebug` hijau; pastikan tidak ada `project(":data")`/`project(":domain")`/`project(":app")` di build script feature.
