# StrataTrace: Structural Monitoring and Inspection

[![Android CI](https://github.com/LEA-GO/stratatrace-structural-monitoring/actions/workflows/android-ci.yml/badge.svg)](https://github.com/LEA-GO/stratatrace-structural-monitoring/actions/workflows/android-ci.yml)
[![API CI](https://github.com/LEA-GO/stratatrace-structural-monitoring/actions/workflows/api-ci.yml/badge.svg)](https://github.com/LEA-GO/stratatrace-structural-monitoring/actions/workflows/api-ci.yml)

StrataTrace is a native Android app, backed by an ASP.NET Core 10 API, for monitoring structural defects in infrastructure such as bridges. Inspectors register structures, open monitoring cases and record crack measurements with photo evidence. The system tracks how each defect's risk changes over time, and high-risk cases are escalated to an engineer, whose decision is kept for the audit trail.

<p>
  <img src="docs/screenshots/01_Portfolio_Dashboard.png" alt="Portfolio dashboard with assigned and high-risk cases" width="200">
  <img src="docs/screenshots/03_Structure_Map.png" alt="Map of monitored structures" width="200">
  <img src="docs/screenshots/04_Crack_Progression.png" alt="Crack progression chart for a monitoring case" width="200">
  <img src="docs/screenshots/05_Evidence_Gallery.png" alt="Photo evidence gallery for an observation" width="200">
</p>

## Highlights

- **Inspection workflow.** Structures, structural elements, monitoring cases and crack observations, validated in the app and enforced again by the API. Photo evidence comes from the camera or the gallery.
- **Risk analysis and engineer review.** Crack-growth rates and LOW, MODERATE or HIGH risk are calculated on the server and mirrored on the device. Authorised reviewers record decisions, and each decision creates an audit event.
- **Offline-first capture.** Observations recorded without a connection wait in an account-scoped SQLite queue, and WorkManager syncs them when the network returns. A `409` version conflict is kept for review instead of silently overwriting someone else's change.
- **Security.** Firebase email sign-in is exchanged on the server for a session JWT, and Google and Microsoft SSO are supported. The app adds an optional biometric gate and screenshot protection, and access is scoped to each organisation.
- **Cloud back end.** PostgreSQL through Entity Framework Core, a MongoDB store for operational events, and private S3-compatible or Azure Blob storage for evidence images.
- **Field tools.** An OpenStreetMap asset map with local weather, QR-code lookup of structures, and PDF export of monitoring reports.
- **Notifications and languages.** Push alerts through Firebase Cloud Messaging, and the app in English, Afrikaans and isiZulu.
- **Quality.** 79 Android unit tests, 4 instrumented tests and 33 backend xUnit tests, run by GitHub Actions for both the Android app and the API, plus a Docker Compose setup for the API and PostgreSQL.

## Tech Stack

| Area | Technologies |
| --- | --- |
| Android | Kotlin, Jetpack Compose, Navigation, WorkManager, DataStore, AndroidX Biometric, Retrofit and OkHttp, osmdroid, Google Code Scanner |
| Backend | ASP.NET Core 10 (C#), Entity Framework Core, PostgreSQL, MongoDB, S3-compatible and Azure Blob storage |
| Identity and messaging | Firebase Authentication, Google and Microsoft SSO, Firebase Cloud Messaging |
| Testing and delivery | JUnit, MockK, Espresso, xUnit, GitHub Actions, Docker |

## My Role

StrataTrace was built by a team of four. I (Leago Tema) worked across the whole system:

- **Android app:** screens and features in Kotlin and Jetpack Compose.
- **Backend and data:** the ASP.NET Core REST API and its PostgreSQL and MongoDB data layer.
- **Testing and DevOps:** Android and backend tests, the GitHub Actions workflows and the Docker setup.
- **Research, design and documentation:** research behind the features, UI design and the project documentation.

## Team

Neha Singh, Oarabile Marwane, Mofenyi Kubheka and Leago Tema.

## Getting Started

### Android app

You need Android Studio with Android SDK 36 and JDK 17. Open the `android/` folder as a project, or build from a terminal:

```bash
cd android
./gradlew testDebugUnitTest assembleDebug
```

The app talks to the hosted API by default. Set `STRATATRACE_API_BASE_URL` in your Gradle properties to use another one. Firebase sign-in and push notifications need your own Firebase project's `google-services.json` in `android/app/`. It is not committed here, and the app still builds and runs without it.

### API

You need the .NET 10 SDK. In development the API uses an in-memory database and local storage, so it needs no other services:

```bash
cd backend
dotnet run --project src/StrataTrace.Api
```

Then open <http://localhost:5050/api/v1/health>. Swagger is at `/swagger` in development.

To run the API with PostgreSQL in Docker instead, copy `.env.example` to `.env`, fill in the values, and run `docker compose up --build`.

### Tests

```bash
cd android && ./gradlew testDebugUnitTest
cd backend && dotnet test StrataTrace.sln --configuration Release
```

## Documentation

The [technical guide](docs/technical-guide.md) covers the architecture, authentication and session exchange, offline sync and conflict handling, storage, the REST API, the risk rules and validation, production settings and security, the tests and the CI workflows. It also has the Play Store assets and the release notes.
