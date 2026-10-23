---
paths:
  - 'app/src/main/java/**'
  - 'core/*/src/main/java/**'
  - 'feature/*/src/main/java/**'
  - 'app/src/main/res/values/**'
  - 'core/*/src/main/res/values/**'
  - 'feature/*/src/main/res/values/**'
---

# Module layout

Sources sit under `src/main/java` even though they are Kotlin, in `com.android.feature.<name>`,
`com.android.core.<name>` and `com.android.coreapp` (`:app`). A feature depends on `:core:*` except
`:core:network` (the shared Retrofit arrives through Koin), and `:app` is the only module that sees
every feature's routes and Koin modules.

## One feature, one tree

| Folder | Holds |
|---|---|
| `data/remote/<Name>ApiService.kt`, `data/remote/dto/` | the Retrofit interface and Gson DTOs, `@SerializedName` on every field |
| `data/mapper/` | DTO to domain, where every nullable field is absorbed |
| `data/repository/<Name>RepositoryImpl.kt`, `<Name>Errors.kt` | the `Flow<Resource<T>>` implementation and its error-code mapping |
| `data/local/` | only when something is saved on the phone (DataStore) |
| `domain/model/`, `domain/repository/<Name>Repository.kt`, `domain/usecase/<Verb><Noun>UseCase.kt` | pure Kotlin, no Android |
| `di/<Name>Module.kt` | the one Koin `module` (`single`, `factory`, `viewModel`) |
| `navigation/<Name>Routes.kt`, `<Name>NavGraph.kt` | route constants and `fun NavGraphBuilder.<name>NavGraph(navController)` |
| `ui/<screen>/` | `<Name>Screen.kt`, `<Name>Content.kt`, `<Name>UiState.kt`, `<Name>ViewModel.kt` |
| `ui/components/`, `ui/preview/<Name>Previews.kt` | shared pieces, and the previews that render each `Content` light and dark |

`:feature:calendar` is a small, complete example of the tree.

## Conventions the code relies on

- **Network.** A feature creates its service from the shared Retrofit:
  `get<Retrofit>(qualifier = named("retrofit")).create(XApiService::class.java)`. The base URL per
  school, the `Authorization` header, token refresh, the User-Agent and the error envelope are OkHttp
  interceptors in `:core:network`; a feature adds none of them.
- **Results.** Repositories return `Flow<Resource<T>>` (`:core:common`). `Resource.Error` carries
  `isUnauthorized`, `fieldErrors` and `isOffline`; `Resource.kt` says what each one is for.
- **Error codes.** Compare with `ApiErrorCode.matches(code, "E-xxxxxx")`, never `==` on the string;
  the KDoc on `ApiErrorCode` says why. Parse bodies through `ApiErrorEnvelope`.
- **R8.** `app/proguard-rules.pro` keeps every `**.dto.**`. A class that is persisted on the phone as
  Gson JSON needs its own `-keepclassmembers … { <fields>; }` in the module's `consumer-rules.pro`
  (`feature/attendance/consumer-rules.pro` says why), or the next update reads it back shifted.
- **Screen / Content / ViewModel.** `XScreen` takes `navController` and `koinViewModel()`, collects
  `uiState` with `collectAsStateWithLifecycle()`, collects `effect` in `LaunchedEffect(Unit)` and
  shows messages through `ToastManager.showToast`. `XContent` is stateless — `uiState` in, lambdas
  out — and is what the previews render. The ViewModel holds `MutableStateFlow<XUiState>` and
  `Channel<XEffect>().receiveAsFlow()`; intents are plain public functions (`fun onRefresh()`), not a
  sealed Event class (`HomeContract.kt` in `:app` is the one legacy exception). Derived state is a
  `val … get()` on the `UiState`, not computed in the composable.
- **Design tokens.** Colours from `MaterialTheme.colorScheme` or `LocalAppColors.current`, type from
  `MaterialTheme.typography` (Plus Jakarta Sans), radius from `BorderRadius`, spacing from `Dimens`,
  all in `:core:designsystem` and wrapped by `CoreAppTheme`. The frame to match is the Figma link in
  the feature's KB article (SG-A-5's children), light and dark both.
- **UI text is Indonesian**, kept the way the surrounding screen keeps it: inline in most features,
  `res/values/strings.xml` in `:feature:calendar`.

Comments say why, never what or how it got here; what a comment may carry and where everything else
goes is `CONTRIBUTING.md`, "Comments and docs".

Registering a new module: `build-logic.md`.
