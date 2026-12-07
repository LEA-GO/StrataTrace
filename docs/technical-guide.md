# StrataTrace: Technical Guide

**Kotlin · Jetpack Compose · ASP.NET Core 10 · PostgreSQL · MongoDB**  
**App version:** `2.0` · **Android application ID:** `za.co.stratatrace.mobile`

StrataTrace is a native Android application for monitoring structural defects in infrastructure such as bridges. An inspector can register a structure, open a monitoring case against one of its elements, record crack measurements and photographic evidence, and follow changes in structural risk over time. Cases that require attention can be escalated for an engineer's review, with the resulting decision preserved as part of the case record.

Version 2.0 adds biometric access control, durable offline observation capture, Firebase Cloud Messaging, multilingual settings, cloud evidence storage and a NoSQL document store. The original inspection, risk-analysis and engineering-review workflows remain central to the application.

This guide covers the features, architecture, offline synchronisation, storage, the API, the risk rules, setup, testing and the release in depth. For a short overview, see the [project README](../README.md).

**Team:** Neha Singh, Oarabile Marwane, Mofenyi Kubheka and Leago Tema.  
**API health endpoint:** https://stratatrace-api-v2.onrender.com/api/v1/health

---

## What the application does

**Account registration and secure sign-in.** Users can register and sign in using Firebase email authentication, including email verification and password recovery. Google and Microsoft browser-based SSO are also supported when those identity providers are configured on the API. The SSO callback returns a single-use authorization code to `stratatrace://auth/callback`; the app exchanges it with the API for a session JWT rather than exposing the JWT in a redirect URL. The backend also supports exchanging a verified Firebase ID token for its own session JWT.

**Code:** [AuthScreens.kt](../android/app/src/main/java/za/co/stratatrace/mobile/ui/feature/auth/AuthScreens.kt) · [AuthController.cs](../backend/src/StrataTrace.Api/Controllers/AuthController.cs) · [FirebaseSessionController.cs](../backend/src/StrataTrace.Api/Controllers/FirebaseSessionController.cs)

**Biometric protection.** After an authenticated session has been established, the user can enable an AndroidX Biometric gate. Supported devices can use the system biometric prompt, with optional device-credential fallback. The gate can protect access when the application returns to the foreground; it does not replace server-side session verification.

AndroidX Biometric provides the system authentication interface used by the local access gate (Android Developers, 2026a).

**Code:** [BiometricGateCoordinator.kt](../android/app/src/main/java/za/co/stratatrace/mobile/security/BiometricGateCoordinator.kt) · [BiometricGate.kt](../android/app/src/main/java/za/co/stratatrace/mobile/security/BiometricGate.kt)

**Portfolio and structure management.** The dashboard presents monitoring-case counts and urgent work. Users can create and browse structures, open individual structure records, inspect structural elements and navigate to related monitoring cases. Each structure has an asset code and can have geographic coordinates.

The interface uses Compose components for Android declarative UI (Android Developers, 2026d).

**Code:** [PortfolioScreens.kt](../android/app/src/main/java/za/co/stratatrace/mobile/ui/feature/portfolio/PortfolioScreens.kt) · [StructuresController.cs](../backend/src/StrataTrace.Api/Controllers/StructuresController.cs)

**Asset map and local weather.** An OpenStreetMap map, displayed using osmdroid, plots structures using their stored positions. Selecting a structure can display location-specific weather obtained from Open-Meteo. Map tiles and live weather require connectivity; the current Android build does not use the Google Maps SDK.

**Code:** [PortfolioScreens.kt](../android/app/src/main/java/za/co/stratatrace/mobile/ui/feature/portfolio/PortfolioScreens.kt) · [WeatherApi.kt](../android/app/src/main/java/za/co/stratatrace/mobile/data/remote/weather/WeatherApi.kt)

**Inspection and observation capture.** Inspectors create cases with defect categories and severity, then record defect measurements, orientation, notes and observation time. Validation runs in the app and is enforced by the API. Evidence can be selected from the gallery or captured with the phone camera and uploaded against an existing observation.

**Code:** [InspectionScreens.kt](../android/app/src/main/java/za/co/stratatrace/mobile/ui/feature/inspection/InspectionScreens.kt) · [MonitoringCasesController.cs](../backend/src/StrataTrace.Api/Controllers/MonitoringCasesController.cs)

**Offline recording and synchronisation.** When a supported observation cannot be submitted online, the app can retain the operation in an account-scoped SQLite queue. WorkManager retries eligible operations when the required network connection returns. Users can see pending or unresolved operations; a `409` version conflict is retained for review instead of silently overwriting another person's changes. This queue covers observation writes, not every possible app operation.

WorkManager supports persistent background work subject to device and network constraints (Android Developers, 2026c).

**Code:** [OfflineOperationStore.kt](../android/app/src/main/java/za/co/stratatrace/mobile/data/offline/OfflineOperationStore.kt) · [SyncWorker.kt](../android/app/src/main/java/za/co/stratatrace/mobile/data/offline/SyncWorker.kt)

**Risk analysis and engineer review.** The API calculates crack-growth rates and assigns LOW, MODERATE or HIGH risk using the documented thresholds. High-risk cases raise an engineering-review warning. An authorised reviewer can record a decision, update case status and generate an audit event.

**Code:** [RiskClassifier.kt](../android/app/src/main/java/za/co/stratatrace/mobile/domain/analysis/RiskClassifier.kt) · [RiskAnalysisService.cs](../backend/src/StrataTrace.Application/Services/RiskAnalysisService.cs) · [ReviewsController.cs](../backend/src/StrataTrace.Api/Controllers/ReviewsController.cs)

**Push notifications.** Firebase Cloud Messaging (FCM) provides the notification integration. The app registers refreshed device tokens with the API, manages a notification channel, requests notification permission where Android requires it and applies the user's alert preferences. Actual push delivery depends on valid Firebase configuration and a functioning deployed backend.

The notification registration and delivery flow uses the Android Firebase Cloud Messaging model (Firebase, 2026).

**Code:** [StrataTraceMessagingService.kt](../android/app/src/main/java/za/co/stratatrace/mobile/notifications/StrataTraceMessagingService.kt) · [PushAlertService.cs](../backend/src/StrataTrace.Api/Services/PushAlertService.cs)

**Settings and languages.** Preferences are stored locally with Jetpack DataStore, including biometrics, device-credential fallback, screenshot protection, upload quality, synchronisation behaviour and notification categories. The app includes English, Afrikaans and isiZulu string resources and retains the selected language across restarts.

DataStore provides asynchronous, persistent preference storage (Android Developers, 2026b).

**Code:** [SettingsStore.kt](../android/app/src/main/java/za/co/stratatrace/mobile/data/local/SettingsStore.kt) · [OperationsScreens.kt](../android/app/src/main/java/za/co/stratatrace/mobile/ui/feature/operations/OperationsScreens.kt)

**Additional field tools.** A Google Code Scanner QR-code flow helps locate a known asset from its code; a monitoring-case report screen generates a PDF locally using Android's `PdfDocument` and offers a save/export flow.

**Code:** [OperationsScreens.kt](../android/app/src/main/java/za/co/stratatrace/mobile/ui/feature/operations/OperationsScreens.kt)

---

## Feature map

| Feature | Implementation and code |
| --- | --- |
| Native Android app | Kotlin and Jetpack Compose - [MainActivity.kt](../android/app/src/main/java/za/co/stratatrace/mobile/MainActivity.kt), [build.gradle.kts](../android/app/build.gradle.kts) |
| Biometric authentication | AndroidX Biometric - [BiometricGateCoordinator.kt](../android/app/src/main/java/za/co/stratatrace/mobile/security/BiometricGateCoordinator.kt), [BiometricGate.kt](../android/app/src/main/java/za/co/stratatrace/mobile/security/BiometricGate.kt) |
| Offline mode | SQLite queue and WorkManager - [OfflineOperationStore.kt](../android/app/src/main/java/za/co/stratatrace/mobile/data/offline/OfflineOperationStore.kt), [SyncWorker.kt](../android/app/src/main/java/za/co/stratatrace/mobile/data/offline/SyncWorker.kt) |
| Real-time notifications | Firebase Cloud Messaging - [StrataTraceMessagingService.kt](../android/app/src/main/java/za/co/stratatrace/mobile/notifications/StrataTraceMessagingService.kt), [FirebaseBootstrap.kt](../android/app/src/main/java/za/co/stratatrace/mobile/notifications/FirebaseBootstrap.kt), [PushAlertService.cs](../backend/src/StrataTrace.Api/Services/PushAlertService.cs) |
| Multi-language | English, Afrikaans and isiZulu - [values/strings.xml](../android/app/src/main/res/values/strings.xml), [values-af/strings.xml](../android/app/src/main/res/values-af/strings.xml), [values-zu/strings.xml](../android/app/src/main/res/values-zu/strings.xml), [SettingsStore.kt](../android/app/src/main/java/za/co/stratatrace/mobile/data/local/SettingsStore.kt) |
| Structure QR identification | Google Code Scanner - [OperationsScreens.kt](../android/app/src/main/java/za/co/stratatrace/mobile/ui/feature/operations/OperationsScreens.kt) |
| Monitoring report PDF export | Android `PdfDocument` - [OperationsScreens.kt](../android/app/src/main/java/za/co/stratatrace/mobile/ui/feature/operations/OperationsScreens.kt) |
| User interface | Compose design, navigation and validation - [StrataTraceNavGraph.kt](../android/app/src/main/java/za/co/stratatrace/mobile/ui/navigation/StrataTraceNavGraph.kt), [Theme.kt](../android/app/src/main/java/za/co/stratatrace/mobile/ui/theme/Theme.kt), [InspectionValidator.kt](../android/app/src/main/java/za/co/stratatrace/mobile/domain/validation/InspectionValidator.kt) |
| Play Store preparation | App version, release build and signing configuration - [build.gradle.kts](../android/app/build.gradle.kts), [icon](play-store/StrataTrace_PlayStore_Icon.png), [feature graphic](play-store/StrataTrace_Feature_Graphic.png) |
| CI and automated testing | [android-ci.yml](../.github/workflows/android-ci.yml), [api-ci.yml](../.github/workflows/api-ci.yml), [ci.yml](../.github/workflows/ci.yml), and the Android and backend tests |
| Cloud blob storage | Private S3-compatible storage or Azure Blob - [S3EvidenceBlobStore.cs](../backend/src/StrataTrace.Infrastructure/Cloud/S3EvidenceBlobStore.cs), [AzureEvidenceBlobStore.cs](../backend/src/StrataTrace.Infrastructure/Cloud/AzureEvidenceBlobStore.cs), [OperationalDataController.cs](../backend/src/StrataTrace.Api/Controllers/OperationalDataController.cs) |
| NoSQL write and read | MongoDB operational events and device registrations - [MongoOperationalDocumentStore.cs](../backend/src/StrataTrace.Infrastructure/Cloud/MongoOperationalDocumentStore.cs), [OperationalDataController.cs](../backend/src/StrataTrace.Api/Controllers/OperationalDataController.cs) |
| Custom REST API | ASP.NET Core - [Program.cs](../backend/src/StrataTrace.Api/Program.cs), [StrataTraceApi.kt](../android/app/src/main/java/za/co/stratatrace/mobile/data/remote/StrataTraceApi.kt), [MonitoringCasesController.cs](../backend/src/StrataTrace.Api/Controllers/MonitoringCasesController.cs) |
| Persistent relational data | PostgreSQL through Entity Framework Core - [StrataTraceDbContext.cs](../backend/src/StrataTrace.Infrastructure/Persistence/StrataTraceDbContext.cs) |
| Settings and logging | DataStore, Android Logcat and ASP.NET Core - [SettingsStore.kt](../android/app/src/main/java/za/co/stratatrace/mobile/data/local/SettingsStore.kt), [SyncWorker.kt](../android/app/src/main/java/za/co/stratatrace/mobile/data/offline/SyncWorker.kt), [Program.cs](../backend/src/StrataTrace.Api/Program.cs) |

---

## How the system fits together

```mermaid
flowchart LR
    subgraph Phone[Android phone]
        UI[Jetpack Compose screens] --> VM[AppViewModel]
        VM --> Repo[StrataTraceRepository]
        Repo --> ST[Retrofit / StrataTraceApi]
        Repo --> WX[WeatherApi]
        VM --> Local[DataStore / SQLite queue]
        UI --> Map[OpenStreetMap / osmdroid]
        FCM[Firebase Messaging Service] --> UI
        Worker[WorkManager SyncWorker] --> ST
        Local --> Worker
    end

    ST -->|HTTPS + JWT| API[ASP.NET Core REST API]
    WX --> OpenMeteo[Open-Meteo]
    API --> PG[(PostgreSQL)]
    API --> Mongo[(MongoDB operational documents)]
    API --> Blob[(Private S3-compatible evidence bucket)]
    API --> Firebase[Firebase Admin / FCM]
    API <-->|OAuth when configured| SSO[Google / Microsoft]
```

The Android app does **not** connect directly to PostgreSQL, MongoDB or object storage. Authenticated requests pass through the API. The backend uses ASP.NET Core 10, which is part of .NET 10 (Microsoft, 2025). PostgreSQL holds the structured inspection records; MongoDB holds operational documents such as device registrations and events; S3-compatible private storage holds uploaded image bytes. The API stores the relationship between an observation and its uploaded evidence in PostgreSQL. Public Open-Meteo weather data is requested separately by the mobile app.

### Mobile architecture

The Kotlin app uses Compose screens, a central `AppViewModel`, `StrataTraceRepository`, Retrofit and domain models. `AppContainer` creates the application services and separate API clients. `AuthInterceptor` attaches the session JWT only to requests for the StrataTrace backend; the weather client is unauthenticated. `SessionStore` and `SettingsStore` persist session and user settings data, while `OfflineOperationStore` stores queued observation writes in SQLite.

Key folders:

```text
android/
  app/src/main/java/za/co/stratatrace/mobile/
    core/di/          Application dependency container
    data/local/       Session and settings persistence
    data/offline/     SQLite queue and WorkManager sync
    data/remote/      Retrofit API contracts and weather client
    data/repository/  Repository and DTO-to-domain mapping
    domain/           Models, risk classification, validation
    notifications/    Firebase messaging integration
    security/         Biometric protection
    ui/               Compose screens, navigation, theme
  app/src/test/       JVM unit tests
  app/src/androidTest/ Instrumented device tests
```

### Backend architecture

```text
backend/
  src/StrataTrace.Api/             REST controllers, authentication and startup
  src/StrataTrace.Application/     Service contracts and risk-analysis logic
  src/StrataTrace.Domain/          Entities and enumerations
  src/StrataTrace.Infrastructure/  EF Core, security, MongoDB and blob stores
  tests/StrataTrace.UnitTests/     xUnit tests
```

`StrataTrace.Domain` defines the domain entities without depending on the API or database implementation. The main relationship is `Organisation → User → Structure → Element → MonitoringCase → Observation → Measurement`; engineering reviews, audit events and evidence records connect to the relevant case or observation. `Version` fields are used to detect stale updates.

### Authentication and session exchange

```mermaid
sequenceDiagram
    participant Phone as Android app
    participant Browser as Browser Custom Tab
    participant Identity as Google / Microsoft
    participant API as StrataTrace API
    Phone->>Browser: Begin configured SSO
    Browser->>API: /auth/sso/start/{provider}
    API->>Identity: OAuth challenge
    Identity-->>API: Verified provider callback
    API-->>Phone: stratatrace://auth/callback?code=...
    Phone->>API: POST /auth/sso/exchange
    API-->>Phone: JWT + user profile
    Phone->>API: Protected requests with Bearer JWT
```

Firebase email registration/login is a second path: Firebase authenticates the user, the app sends the resulting Firebase ID token to `POST /api/v1/auth/firebase/exchange`, and the backend verifies it before issuing a StrataTrace session JWT. The biometric prompt is an additional local access gate over an already authenticated session.

---

## Offline synchronisation and conflict management

The offline design specifically protects observation submissions when an inspection site has an unreliable connection.

1. The app validates the observation and keeps a supported write in a local SQLite table when offline submission is required.
2. The queue records operation type, target, payload, creation time, retry state and **owner user ID**; another signed-in account cannot replay the record.
3. WorkManager schedules network-constrained synchronisation according to the saved setting: any network, Wi-Fi-only or manual sync.
4. When a request succeeds, the record is removed from the queue. Temporary connection/server problems trigger retries with backoff.
5. If the API returns a non-retryable client error (including HTTP `409`), the entry is retained as unresolved for user review instead of being deleted or repeatedly overwritten.

The recovery design reflects the use of persistent, network-constrained work (Android Developers, 2026c). The API uses optimistic concurrency: an observation is submitted with the case's `baseVersion`. When another user has changed the case, the API responds with a `SYNC_CONFLICT` result and its current server version.

```json
{
  "status": 409,
  "code": "SYNC_CONFLICT",
  "clientBaseVersion": 5,
  "serverVersion": 7,
  "resolution": "USER_REVIEW_REQUIRED"
}
```

---

## Cloud persistence and storage

| Data | Production implementation | Development / test behaviour |
| --- | --- | --- |
| Structures, cases, measurements, reviews, media metadata | PostgreSQL through EF Core | EF Core in-memory provider when configured |
| Operational events and push device tokens | MongoDB via `IOperationalDocumentStore` | LiteDB in `App_Data/stratatrace-nosql.db` |
| Image evidence bytes | Private S3-compatible object storage; Azure Blob is also supported | Local blob directory in `App_Data/evidence-blobs` |
| Unsynchronised mobile observations | On-device SQLite, scoped to the current account | Same local queue on the test phone |
| User preferences | Android Jetpack DataStore | Same local store on the test phone |

The production startup requires persistent MongoDB and a persistent evidence-storage provider when using the real PostgreSQL database. It does not silently fall back to an ephemeral local file on a production host. For a Supabase-based deployment, S3-compatible endpoint credentials and a private bucket are configured on the server; the bucket is not made public to the Android app.

The evidence endpoint accepts image JPEG, PNG or WebP files up to **10 MB**, links each upload to a valid observation, calculates its SHA-256 checksum and saves the database metadata only after the blob-store operation succeeds. Protected readback endpoints return the content or evidence listing to an authorised user.

### REST API overview

All routes below are under `/api/v1`; application-data routes require a valid bearer token. SSO/Firebase exchange routes have their own authentication flows.

| Method | Path | Purpose |
| --- | --- | --- |
| `GET` | `/health` | API and database status |
| `GET` | `/auth/sso/start/{provider}` | Begin an enabled Google/Microsoft SSO flow |
| `POST` | `/auth/sso/exchange` | Exchange a one-time SSO callback code |
| `POST` | `/auth/firebase/exchange` | Verify a Firebase ID token and issue a session |
| `GET` | `/portfolio` | Monitoring dashboard and urgent cases |
| `GET`, `POST` | `/structures` | Browse or register structures |
| `GET` | `/structures/{id}` | Structure details, elements and cases |
| `POST` | `/monitoring-cases` | Open a monitoring case |
| `GET` | `/monitoring-cases/{id}` | Read an individual case |
| `POST` | `/monitoring-cases/{id}/observations` | Record an observation |
| `GET` | `/monitoring-cases/{id}/observations` | List observations for a case |
| `GET` | `/monitoring-cases/{id}/analysis` | Risk analysis and trend data |
| `POST` | `/reviews` | Engineer decision |
| `POST`, `GET` | `/operational-events` | Write and read NoSQL operational events |
| `POST` | `/devices/push-token` | Store/update an FCM device registration |
| `POST` | `/evidence` | Upload an image to blob storage |
| `GET` | `/observations/{observationId}/evidence` | List an observation's evidence |
| `GET` | `/monitoring-cases/{caseId}/evidence` | List all evidence for a case |
| `GET` | `/evidence/{mediaId}/content` | Authenticated image readback |

The full route definitions are maintained in [backend/src/StrataTrace.Api/Controllers/](../backend/src/StrataTrace.Api/Controllers/) and `android/app/src/main/.../data/remote/StrataTraceApi.kt`. Swagger/OpenAPI is available in the **Development** environment only.

---

## How risk is calculated

The service compares the latest two crack-width measurements and divides the width difference by the elapsed time in days. It classifies the case from the larger applicable risk tier of crack width and growth rate. Both Android and the API implement the same thresholds.

| Tier | Crack growth rate | Crack width |
| --- | --- | --- |
| LOW | Below `0.005 mm/day` | Below `1.5 mm` |
| MODERATE | `0.005 mm/day` or above | `1.5 mm` or above |
| HIGH | `0.015 mm/day` or above | `3.0 mm` or above |

The result can include `ENGINEER_REVIEW_REQUIRED`, `INSUFFICIENT_DATA` or `INSUFFICIENT_TREND_DATA` warnings. The server implementation is [RiskAnalysisService.cs](../backend/src/StrataTrace.Application/Services/RiskAnalysisService.cs); the matching local implementation is [RiskClassifier.kt](../android/app/src/main/java/za/co/stratatrace/mobile/domain/analysis/RiskClassifier.kt). These are rules for monitoring and escalation, not a substitute for a qualified structural-engineering assessment.

### Validation rules

The mobile client checks these field formats before submission, and the API independently enforces its relevant field and access constraints. Not every client-side format rule is duplicated identically on the server.

| Field | Applied constraint |
| --- | --- |
| Case title | 5–180 characters |
| Defect category | Cracking, spalling, corrosion, moisture, displacement or other |
| Severity | Low, moderate, high or critical |
| Crack width | Finite numeric value from 0–1,000 mm |
| Crack length | Finite numeric value from 0–100,000 mm |
| Observation notes | 10–1,000 characters |
| Observation timestamp | Cannot be more than five minutes in the future |
| Asset code | Client-side format: `STR-` followed by at least four letters/digits; the structure-creation API separately checks length and uniqueness |
| Engineer review | Decision required; comments 10–1,000 characters |
| Image evidence | JPEG/PNG/WebP, 1 byte to 10 MB, existing accessible observation |

---

## Running the project

### Requirements

- Android Studio with **Android SDK 36** and **JDK 17**.
- An Android phone or emulator running Android 8.0 (API 26) or later.
- Internet access for cloud API, SSO, push registration and object-storage operations.
- **.NET SDK 10** for local backend development; Docker Desktop when running the complete container-based setup.
- Your own Firebase project and backend configuration for the full end-to-end flow (Firebase sign-in and push notifications).

### 1. Run the Android app

1. Open [android/](../android/) as the Android Studio project and allow Gradle synchronisation to complete.
2. Copy [android/local.properties.example](../android/local.properties.example) to `android/local.properties` and set the machine-specific Android SDK path. The Firebase config file is not committed to this public repository: for Firebase sign-in and push notifications, add your own project's `google-services.json` to `android/app/` or set the Firebase values in `local.properties` (see below). The app still builds without it. Private backend service credentials are configured on the API host.
3. Connect a physical Android phone with USB debugging, select it in Android Studio and run the app.
4. Alternatively, from a terminal in [android/](../android/), build a debug APK:

```powershell
cd android
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug
```

The debug APK is normally written to `android/app/build/outputs/apk/debug/`. The committed `BuildConfig.API_BASE_URL` default is `https://stratatrace-api-v2.onrender.com/`; that URL, not a localhost/emulator address, must be reachable from the phone.

`local.properties` may supply fallback Firebase values (`FIREBASE_APPLICATION_ID`, `FIREBASE_API_KEY`, `FIREBASE_PROJECT_ID` and `FIREBASE_SENDER_ID`). If Firebase cannot initialise, live push delivery and Firebase sign-in are unavailable. The current map uses OpenStreetMap tiles, so a Google Maps API key is not part of its setup.

### 2. Run the API locally

The development settings use a local in-memory relational database and can use local LiteDB/blob storage. From the repository root:

```powershell
cd backend
dotnet restore StrataTrace.sln
dotnet run --project src/StrataTrace.Api
```

Use `http://localhost:5050/api/v1/health` where the supplied launch profile listens on port 5050. Development-only Swagger is available at `/swagger` on the running local API.

For an Android emulator, the host-machine loopback alias is `http://10.0.2.2:5050/`. A physical phone cannot reach that address, so it must use the hosted HTTPS API or a correctly configured, reachable LAN host.

To override the default API URL without changing committed source, set `STRATATRACE_API_BASE_URL` in your Gradle properties before building.

### 3. Run with Docker

From the repository root, copy [.env.example](../.env.example) to `.env`, supply the required values, and run:

```powershell
docker compose up --build
```

The Compose file defines the API and PostgreSQL with a PostgreSQL health check. For a production-style Docker environment, configure the API container with the required MongoDB and object-storage environment variables in addition to the PostgreSQL settings. Keep `.env` and runtime data out of Git.

---

## Production environment and security

Production settings belong on the cloud host (for example, Render), **not** in the APK, source repository or public documentation.

| Setting | Purpose |
| --- | --- |
| `ConnectionStrings__StrataTrace` | PostgreSQL connection |
| `Authentication__SessionJwt__SigningKey` | Session JWT signing secret |
| `Authentication__Google__ClientId` / `Authentication__Google__ClientSecret` | Google SSO, when enabled |
| `Firebase__ServiceAccountJson` | Firebase Admin verification / messaging on the API |
| `Storage__Mongo__ConnectionString` | Persistent production NoSQL database |
| `Storage__Mongo__Database` | MongoDB database name |
| `Storage__S3__Endpoint` | Private S3-compatible evidence endpoint |
| `Storage__S3__Region` / `Storage__S3__Bucket` | Region and evidence bucket |
| `Storage__S3__AccessKeyId` / `Storage__S3__SecretAccessKey` | Server-side object-storage credentials |

Azure Blob Storage can instead be enabled with `Storage__AzureBlobConnectionString` and, optionally, `Storage__AzureBlobContainer`. The code selects S3 when complete S3 settings are present, otherwise an explicitly configured Azure provider; a production deployment without persistent evidence storage is rejected at startup.

Security measures in the code include verified identity-token exchange, JWT validation, backend authorisation, organisation-scoped case/evidence access, role restrictions on engineering reviews, HTTPS deployment configuration, private object storage, file-type/size validation, explicit offline-conflict handling and release-sensitive logging. App preferences can enable Android `FLAG_SECURE` to restrict screenshots. These controls address security topics covered by OWASP MASVS and NIST secure development guidance (OWASP, 2023; NIST, 2022).

No password, OAuth client secret, storage access key, Firebase Admin service account, Firebase app configuration or production keystore is committed to this repository.

---

## Testing and automated quality checks

The repository includes **79 Android JVM test methods** across 10 test classes, **4 Android instrumented test methods** across two classes and **33 backend xUnit `[Fact]`/`[Theory]` methods** across five classes. Parameterised backend tests may execute multiple cases.

### Android unit tests

| Test class | Coverage |
| --- | --- |
| [InspectionValidatorTest.kt](../android/app/src/test/java/za/co/stratatrace/mobile/domain/validation/InspectionValidatorTest.kt) | Case and observation validation boundaries |
| [RiskClassifierTest.kt](../android/app/src/test/java/za/co/stratatrace/mobile/domain/analysis/RiskClassifierTest.kt) | Crack-width and growth-rate thresholds |
| [AnalysisUiStateTest.kt](../android/app/src/test/java/za/co/stratatrace/mobile/domain/model/AnalysisUiStateTest.kt) | Risk-analysis presentation state |
| [TrendSeriesTest.kt](../android/app/src/test/java/za/co/stratatrace/mobile/domain/analysis/TrendSeriesTest.kt) | Trend series and measurement ordering |
| [EngineerReviewValidatorTest.kt](../android/app/src/test/java/za/co/stratatrace/mobile/domain/validation/EngineerReviewValidatorTest.kt) | Review decision and comment validation |
| [ReviewSubmissionRepositoryTest.kt](../android/app/src/test/java/za/co/stratatrace/mobile/data/repository/ReviewSubmissionRepositoryTest.kt) | Review submission handling |
| [AppViewModelReviewTest.kt](../android/app/src/test/java/za/co/stratatrace/mobile/ui/AppViewModelReviewTest.kt) | View-model review actions |
| [FirebaseRuntimeConfigTest.kt](../android/app/src/test/java/za/co/stratatrace/mobile/notifications/FirebaseRuntimeConfigTest.kt) | Firebase startup configuration |
| [NotificationPermissionPolicyTest.kt](../android/app/src/test/java/za/co/stratatrace/mobile/notifications/NotificationPermissionPolicyTest.kt) | Android notification permission behaviour |
| [BottomNavigationTest.kt](../android/app/src/test/java/za/co/stratatrace/mobile/ui/components/BottomNavigationTest.kt) | Navigation selection logic |

### Instrumented Android tests

[SessionStoreTest.kt](../android/app/src/androidTest/java/za/co/stratatrace/mobile/data/local/SessionStoreTest.kt) tests session persistence and clearing. [SettingsStorePersistenceTest.kt](../android/app/src/androidTest/java/za/co/stratatrace/mobile/data/local/SettingsStorePersistenceTest.kt) tests settings storage across reads and writes.

### Backend unit tests

| Test class | Coverage |
| --- | --- |
| [RiskAnalysisServiceTests.cs](../backend/tests/StrataTrace.UnitTests/RiskAnalysisServiceTests.cs) | Growth-rate calculations and risk classification |
| [MonitoringCasesControllerTests.cs](../backend/tests/StrataTrace.UnitTests/MonitoringCasesControllerTests.cs) | Case updates, concurrency and conflicts |
| [ReviewsControllerTests.cs](../backend/tests/StrataTrace.UnitTests/ReviewsControllerTests.cs) | Engineering review rules |
| [OperationalStorageTests.cs](../backend/tests/StrataTrace.UnitTests/OperationalStorageTests.cs) | NoSQL and evidence-storage services |
| [ApiRouteCompatibilityTests.cs](../backend/tests/StrataTrace.UnitTests/ApiRouteCompatibilityTests.cs) | API route compatibility |

### Build and test commands

| Test group | Focus | Command |
| --- | --- | --- |
| Android unit tests | Validation, risk thresholds, trends, view-model review flow, navigation, notification configuration | `cd android` → `./gradlew testDebugUnitTest` |
| Android instrumented | Session persistence and saved settings on a device | `cd android` → `./gradlew connectedDebugAndroidTest` |
| Android lint | Static quality checks | `cd android` → `./gradlew lintDebug` |
| Backend xUnit | Risk rules, case concurrency, review validation, operational storage and route compatibility | `cd backend` → `dotnet test StrataTrace.sln --configuration Release` |
| Android APK build | Debug package compilation | `cd android` → `./gradlew assembleDebug` |
| Backend Release build | Compiled server output | `cd backend` → `dotnet build StrataTrace.sln --configuration Release` |

### GitHub Actions and collaboration

The project provides the following workflows in [.github/workflows/](../.github/workflows/). Automated testing and release checks are consistent with secure development guidance (NIST, 2022):

| Workflow | Trigger | Scope |
| --- | --- | --- |
| [android-ci.yml](../.github/workflows/android-ci.yml) | Push, pull request, manual | Android unit tests, lint, instrumented-test compilation, debug APK artifact |
| [api-ci.yml](../.github/workflows/api-ci.yml) | Push, pull request, manual | .NET restore/build/test checks |
| [ci.yml](../.github/workflows/ci.yml) | Push and pull request | Combined Android test/build and backend test pipeline |
| [docker-publish.yml](../.github/workflows/docker-publish.yml) | **Manual dispatch only** | Build and test Docker image; optionally publish immutable SHA-tagged image |

The Docker publishing workflow is deliberately non-destructive by default. It only publishes after an authorised manual run with `publish=true` and the required repository variable/secrets; it does not overwrite a production `latest` image.

---

## Play Store preparation

The release build is configured for Play Store distribution as a signed Android App Bundle. Google Play uses Android App Bundles for store distribution, while APK files can be installed directly on supported Android devices (Android Developers, 2026e). The release build targets API level 36, in line with the 2026 target API requirement (Android Developers, 2026f). The signing keystore and the signed packages are kept out of this repository; the store assets and screenshots below are included.

| Asset | File |
| --- | --- |
| Play Store icon | [StrataTrace_PlayStore_Icon.png](play-store/StrataTrace_PlayStore_Icon.png) |
| Feature graphic | [StrataTrace_Feature_Graphic.png](play-store/StrataTrace_Feature_Graphic.png) |
| Sample engineering report (PDF export from the app) | [StrataTrace_Engineering_Report_2026-10-21.pdf](sample-report/StrataTrace_Engineering_Report_2026-10-21.pdf) |

### App screenshots

The screenshots show StrataTrace's actual interface and core workflows. The assets follow Google Play's guidance to illustrate the app experience (Google Play Console Help, 2026).

| Screenshot | File |
| --- | --- |
| Portfolio dashboard | [01_Portfolio_Dashboard.png](screenshots/01_Portfolio_Dashboard.png) |
| Structures | [02_Structures.png](screenshots/02_Structures.png) |
| Structure map | [03_Structure_Map.png](screenshots/03_Structure_Map.png) |
| Crack progression | [04_Crack_Progression.png](screenshots/04_Crack_Progression.png) |
| Evidence gallery | [05_Evidence_Gallery.png](screenshots/05_Evidence_Gallery.png) |
| Activity events | [06_Activity_Events.png](screenshots/06_Activity_Events.png) |
| QR scanner | [07_QR_Scanner.png](screenshots/07_QR_Scanner.png) |
| Settings and security | [08_Settings_and_Security.png](screenshots/08_Settings_and_Security.png) |

---

## Release notes - version 2.0

Version 1 established the inspection workflow, structural portfolio, risk calculation, engineering review, settings, validation and ASP.NET Core API. Version 2.0 introduces or extends these capabilities:

| Area | Change in version 2.0 |
| --- | --- |
| Authentication | Firebase email registration/sign-in and server-side Firebase token exchange alongside configurable SSO |
| Biometric access | AndroidX Biometric gate with saved preference and optional fallback |
| Offline inspection | Persistent per-account SQLite observation queue, WorkManager sync and unresolved-conflict handling |
| Notifications | FCM receiver, token registration, permission handling and notification settings |
| Internationalisation | English, Afrikaans and isiZulu resource coverage with consistent terminology across screens |
| Evidence | Camera/gallery acquisition, protected image upload, content readback and metadata tracking |
| Cloud data | Production MongoDB operational store; private S3-compatible evidence storage and Azure alternative |
| Field utilities | QR-based structure lookup and PDF monitoring-report export |
| Mapping | OpenStreetMap/osmdroid integration with location-specific weather support |
| Quality and security | Additional tests, logging, API access checks, cloud configuration validation and CI workflows |

---

## References

Android Developers (2026a) *Biometric: Jetpack release notes*. Available at: https://developer.android.com/jetpack/androidx/releases/biometric (Accessed: 18 October 2026).

Android Developers (2026b) *DataStore: Jetpack release notes*. Available at: https://developer.android.com/jetpack/androidx/releases/datastore (Accessed: 20 October 2026).

Android Developers (2026c) *WorkManager: Jetpack release notes*. Available at: https://developer.android.com/jetpack/androidx/releases/work (Accessed: 22 October 2026).

Android Developers (2026d) *Compose: Jetpack release notes*. Available at: https://developer.android.com/jetpack/androidx/releases/compose (Accessed: 24 October 2026).

Android Developers (2026e) *Upload your app to the Play Console*. Available at: https://developer.android.com/studio/publish/upload-bundle (Accessed: 4 November 2026).

Android Developers (2026f) *Meet Google Play's target API level requirement*. Available at: https://developer.android.com/google/play/requirements/target-sdk (Accessed: 5 November 2026).

Firebase (2026) *Get started with Firebase Cloud Messaging in Android apps*. Available at: https://firebase.google.com/docs/cloud-messaging/android/get-started (Accessed: 26 October 2026).

Google Play Console Help (2026) *Add preview assets to showcase your app*. Available at: https://support.google.com/googleplay/android-developer/answer/9866151 (Accessed: 6 November 2026).

Microsoft (2025) *Announcing .NET 10*. 11 November. Available at: https://devblogs.microsoft.com/dotnet/announcing-dotnet-10/ (Accessed: 28 October 2026).

National Institute of Standards and Technology (NIST) (2022) *Secure Software Development Framework (SSDF) version 1.1: Recommendations for mitigating the risk of software vulnerabilities*. NIST Special Publication 800-218. Available at: https://doi.org/10.6028/NIST.SP.800-218 (Accessed: 19 October 2026).

Open Worldwide Application Security Project (OWASP) (2023) *MASVS v2.0.0 release*. 1 April. Available at: https://mas.owasp.org/news/2023/04/01/masvs-v200-release/ (Accessed: 30 October 2026).
