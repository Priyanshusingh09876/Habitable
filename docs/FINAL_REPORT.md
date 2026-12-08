# Habitable: Final Report

**CS 501 E1 · Final Project · December 8, 2026**\
**Team:** Ankita Patra, Priyanshu Singh · **Repository:** github.com/Priyanshusingh09876/Habitable\
**Version:** 1.0 · Kotlin, Jetpack Compose, Room, DataStore, WorkManager, Retrofit, Bluetooth LE; Node/Express backend

## 1. The problem and the product

In Massachusetts a landlord must keep a rented apartment at **68 °F from 7 am to 11 pm and 64 °F at night**, from September 15 to May 31 (105 CMR 410.180). Tenants who complain about no heat are usually asked for proof, and "it was freezing" is not proof. **Habitable** turns a cold apartment into evidence:

- A **real Bluetooth thermometer** (Govee H5075) records the room all night, with the phone's screen off.
- Every reading is compared with the legal minimum **for that time of day and season**; a cold period of two hours opens a **"No heat" issue** and a notification (also mirrored to a paired Wear OS watch).
- Photos are **fingerprinted with SHA-256** the moment they are taken.
- The tenant sends a dated **notice letter** citing the regulation, follows the legal steps (notice, inspection, certified, resolved), and exports a **PDF evidence packet** with the chart, timeline and photo fingerprints.
- After sign-in, readings, issue summaries and photo fingerprints are **backed up** to our server; photos and the address never leave the phone.

## 2. Architecture and technical implementation

### 2.1 Layers

```
Compose screens  →  ViewModels  →  Repositories  →  Room · DataStore · Retrofit · Bluetooth
      ↑                                                         │
      └──────────── Flow from Room updates the screens ─────────┘
```

| Layer | Where | Responsibility |
| --- | --- | --- |
| UI | `ui/*/…Screen.kt` (Compose only, one `MainActivity`, no XML layouts or Fragments) | Render state, send user intents |
| State | `ui/*/…ViewModel.kt` | One `StateFlow<UiState>` per screen; input validation; survives rotation |
| Data | `data/repository/*`, `data/settings/SettingsRepository.kt` | The only code that touches storage, network or Bluetooth |
| Domain | `domain/rules`, `domain/quality`, `domain/usecase`, `domain/text` | The law, violation detection, quality checks, report content, input limits: pure Kotlin, no Android |
| Background | `service/SensorForegroundService.kt`, `work/SyncWorker.kt`, `work/ReminderWorker.kt` | Recording with the screen off; sync every 6 h; daily reminders |
| Wiring | `di/AppContainer.kt`, `ui/HabitableViewModelFactory.kt` | Manual dependency injection |

**Room is the source of truth.** Screens collect with `collectAsStateWithLifecycle()`, so they stop listening in the background, and after rotation or process death the UI is rebuilt from the database.

### 2.2 One ingest path

Every temperature sample, from the real thermometer, the simulator or the recorded "cold night" replay, goes through **`ReadingsRepository.ingest()`** in **one Room transaction**: store the reading, attach quality flags (`DataQualityChecker`: gaps, impossible jumps), compare with the legal limit (`HeatRules.requiredMinimumF`), open or extend a cold period (`ViolationDetector`), open the heat issue when the period reaches two hours, and write the timeline event. Because there is one path, the demo replay exercises exactly the code that runs overnight. A gap longer than 30 minutes **ends** a cold period at the last real reading, so unmeasured time is never counted as cold.

### 2.3 Navigation

Navigation Compose with **type-safe `@Serializable` routes** (`ui/navigation/HabitableNavHost.kt`). Bottom-bar tabs keep their own back stacks; pushed screens pop to their tab; Home always pops straight back (this fixed a real "stuck on the full chart" bug). Setup is removed from the back stack once completed. `imePadding()` around the NavHost keeps the keyboard from covering fields in edge-to-edge mode, and the content is a centred column of at most 720 dp on tablets and in landscape.

### 2.4 Persistence

**Room, version 2** (eight tables: apartments, sensors, readings, violations, issues, timeline events, outdoor weather, photos) with a written `MIGRATION_1_2` and an exported schema. **DataStore** holds settings: sensor mode, thermometer address, reading interval and the sign-in token.

### 2.5 Third-party API: Open-Meteo

`WeatherRepository` calls Open-Meteo (no API key) through Retrofit and coroutines and **caches every answer in Room**. Its state is explicit: **Loading**, **Fresh**, **Error with cache** ("Showing saved outdoor weather" + Retry) and **Error without cache**; an empty answer is treated as an error, never as an empty chart. The same API looks up the city during setup and returns `null` offline, so setup never blocks.

### 2.6 Device capability: the Bluetooth thermometer

The Govee H5075 broadcasts its temperature in its Bluetooth advertisement every two seconds; the app **never connects**, it listens and decodes the manufacturer data (`BleSensorSource.decodeGovee`). `BleDeviceScanner` lists nearby thermometers with their live temperature so the user picks theirs. Permissions are requested only in Bluetooth mode; `BleSupport.problem()` turns every missing condition (permission, Bluetooth off, Location off) into a sentence telling the user what to do. Location is required because Android hides beacon-like devices without it; the app never reads the position.

**Battery.** Waking the processor for every broadcast (about 1,800 times an hour) is what drains a phone, not the radio. The scan is **low-power, filtered to the paired address in the Bluetooth chip, and batched** (`ScanSettings.setReportDelay`): the chip collects broadcasts and hands them over once per interval, so the phone sleeps in between. The user chooses the interval (1, 5 or 10 minutes; default 5, about 12 wake-ups an hour). Phones without hardware batching fall back to a filtered scan with one stored reading per interval. A watchdog posts **"Thermometer not heard"** once if no reading arrives for 15 minutes.

### 2.7 Evidence: camera, fingerprints, notice, PDF

- **Photos** use the system camera (`ActivityResultContracts.TakePicture`) writing into the app's private folder through a `FileProvider`, so the app needs **no camera permission**. `PhotosRepository.add()` hashes the file with **SHA-256** and stores the photo row and the "Photo added" timeline event in one transaction.
- **Notice:** `NoticeTemplate` writes a dated letter citing 105 CMR 410.180 with the landlord's name; it opens in the email app. `IssueStatus` only allows the legal order Open → Notice sent → Inspection requested → Certified → Resolved.
- **Photo viewer:** tapping a thumbnail opens it full screen with pinch-to-zoom and the selectable 64-character fingerprint (`PhotoViewer.kt`).
- **"Did you send it?"** The email app cannot report whether Send was pressed, so the notice step is logged only after the tenant confirms on return (`ActivityResultContracts.StartActivityForResult`).
- **PDF:** `EvidenceReport` (pure Kotlin, unit-tested) decides every word and number; `PdfEvidenceWriter` draws it with Android's built-in `PdfDocument`, including the chart, page breaks and each photo's 64-character fingerprint. The summary pairs the coldest indoor reading with the outdoor temperature at that hour ("21°F outdoors while the apartment was 58°F"), which shows the cold came from missing heat.
- **CSV export:** every reading with Boston time, the legal limit at that moment, whether it was below, and its quality flags (`ReadingsCsv`, unit-tested), shared through the `FileProvider`.

### 2.8 Alerts that lead to evidence

The "No heat" alert carries **Open issue** and **Add photo** buttons; "Add photo" opens the new issue and the camera in one tap. The buttons reach `MainActivity` as intent extras (also through `onNewIntent` when the app is open) and navigate with a type-safe `Route.IssueDetail(issueId, addPhoto)`. **Mold risk:** `MoldRisk` (pure, tested) flags 24 hours with every humidity reading at or above 60 % and no hour-long gap; `ingest()` then opens one automatic mold issue with the same alert buttons. Both alerts are mirrored to a paired Wear OS watch.

### 2.9 Chart

The chart is drawn by us on a Compose **Canvas** (`TemperatureChart.kt`, `drawWithCache`). We first tried the Vico chart library, but it drew the legal limit as a **slanted line** between points, while the law changes in a **step** at 7 am and 11 pm. A Canvas gives an exact stepped limit and shading for every period below it. `BuildChartData` thins long histories to at most 800 points while keeping each bucket's minimum and maximum, so a cold dip is never hidden; spans and axes still use every reading.

### 2.10 Backend and sync

A Node/Express API (`backend/`) with JWT sign-in and **bcrypt** password hashing, memory or Postgres storage, and a Render deployment blueprint. `SyncRepository` uploads readings, issue summaries (never the description) and photo fingerprints; the server returns the ids it accepted, the app marks them synced, and re-sending is idempotent. An expired token (HTTP 401) signs the user out with a message. `SyncWorker` repeats the sync every six hours when online.

### 2.11 Key design decisions and trade-offs

| Decision | Why | Trade-off we accepted |
| --- | --- | --- |
| Listen to the thermometer's broadcast instead of connecting | No pairing, works with Govee's own app, survives reconnect problems | Depends on the advertisement format (H5075/H5072 only) |
| Batched scan with a 1/5/10-minute interval | Phone sleeps between readings | Readings arrive in batches, up to one interval late |
| One `ingest()` path for real, simulated and replayed readings | The demo tests the exact overnight code | Replay data is clearly marked `SIMULATED` so it can never pass as evidence |
| A gap ends a cold period | Unmeasured time is never counted as cold, so the evidence stays honest | A sensor dropout can split one cold night into two periods |
| Our own Canvas chart | Exact stepped legal limit; no chart dependency | More code to own and test |
| System camera + FileProvider | No camera permission; less code than CameraX | Less control over the camera screen |
| Room as source of truth, sync as backup | Works fully offline; survives rotation and process death | No restore on a new phone yet |
| Manual dependency injection (`AppContainer`) | Small app, no annotation processing to explain | Wiring is written by hand |

## 3. Testing, quality, security and accessibility

### 3.1 Tests: 176 automated, 28 manual

| Level | Count | Examples |
| --- | --- | --- |
| Unit (JVM, no Android) | 140 | Legal boundaries (6:59 vs 7:00 am, Sept 14 vs 15); violation periods and gaps; text limits at 79/80/81 characters; **ViewModel tests with a fake repository** injected through the `IssueWriter` interface, including a forced save failure; PDF content including outdoor context; thermometer-silence thresholds; the mold-risk rule; the CSV export format |
| Integration (emulator, real Room) | 15 | The ingest pipeline end to end; photos; **forced errors** from a fake Open-Meteo (offline, HTTP 503, empty answer) |
| Compose UI, end to end | 8 | Report an issue and find it in the database; search and open; Home states; the **Gettysburg Address** pasted into title, description and search |
| Backend | 13 | Auth, readings, anchors, issues, validation and error handling |

All automated tests pass in the final run with `run-all-tests.ps1`, which runs all four suites; GitHub Actions runs the backend tests, the Android build and the unit tests on every push. Manual cases M1–M28 (`docs/TESTING.md`) cover the real thermometer, camera, PDF, large text, TalkBack, rotation, tablet and long pasted text.

### 3.2 Failure handling

Every failure ends in a sentence that says what to do, and nothing is lost: cached weather with Retry offline; unsynced data waits for the worker; Bluetooth, Location or permission problems stop recording with the reason; sensor gaps are flagged and never counted as cold; a cancelled camera adds nothing; a failed save keeps the typed text; empty screens say so. **Input** is validated in ViewModels (address and email rules, title length) and limited by `TextInput`: each field keeps its maximum, one-line fields stay one line, and a counter says "Limit reached", which TalkBack announces. The server validates again.

### 3.3 Security and privacy

- Photos and the address never leave the phone; the database and evidence folder are excluded from cloud backup.
- No secrets in the repository: Open-Meteo needs no key, the backend URL is in git-ignored `local.properties`, the server secret in a git-ignored `.env`, and Render generates the JWT secret.
- Passwords are bcrypt-hashed; a wrong password and an unknown email get the same answer; the token is stored only in DataStore and cleared on log out.
- Plain HTTP is allowed only while the configured backend itself is `http://` (the laptop during development) and switches off automatically for an HTTPS backend.
- Network logging is debug-only and never prints tokens or bodies; demos use fictional data only.

### 3.4 Accessibility and adaptive layout

Section titles are announced as headings; icon buttons have descriptions; the chart has a spoken summary; touch targets are at least 48 dp; buttons grow with their text instead of cutting it off; status is never shown by colour alone; live regions announce limits and errors; text scales with the system font; tablets and landscape get a centred 720 dp column; state survives rotation. Results of the large-font, TalkBack, rotation and tablet checks are in `docs/ACCESSIBILITY.md`.

## 4. Responsible AI usage

**Tool:** Claude (Anthropic), used as a design sounding board, not as a code generator. It helped us reason through three design decisions; all of the code, tests and documentation in the repository were written by us.

**Design decisions it helped us make.**

| Problem we hit | Design input from the AI | What we built |
| --- | --- | --- |
| The Govee thermometer was never found on the Android emulator | The emulator cannot reach the laptop's Bluetooth, so testing should move to a real phone | A release APK installed on a real phone, with the steps written in `docs/REAL_DEVICE.md` |
| Our first Bluetooth version woke the phone for every 2-second broadcast, which would drain the battery overnight | The cost is processor wake-ups, not the radio: use hardware batched scanning and let the user choose the interval | A batched, low-power, address-filtered scan; a reading every 1, 5 or 10 minutes, default 5 (`BleSensorSource.kt`) |
| The Vico library drew the legal limit as a slanted line, but the law changes in a step at 7 am and 11 pm | Draw the chart on a Compose Canvas instead of a library, and downsample long histories | `TemperatureChart.kt` + `BuildChartData.kt`: exact stepped limit, shading, at most 800 points without hiding a dip |

In each case we brought a concrete problem, weighed the suggestion against our own reasoning and testing, and then designed and implemented the solution ourselves.

**Where AI was and was not used.**

- **Used for:** discussing the three design problems above and the trade-offs between options.
- **Not used for:** writing the app's Kotlin code, the backend, the tests or the documentation; product decisions; legal facts.

**How we verified its input.**

- **Against real hardware:** the Bluetooth advice was confirmed on a real phone and thermometer, and the batched scan by overnight recordings with the screen off (manual tests in `docs/TESTING.md`).
- **Against our own tests:** the stepped chart limit and the downsampling are covered by unit tests at the 7 am and 11 pm boundaries and on long histories with a single cold dip.
- **Against the source:** legal facts (68/64 °F, the hours, the season) were checked against 105 CMR 410.180 itself; API behaviour against the Android and Open-Meteo documentation.
- **Against each other:** every change went through a pull request reviewed by the other student.

**What stayed ours.** The problem, the user stories and their priority, scope cuts (system camera instead of CameraX, no separate watch app), the choice of thermometer, the demo data, all of the code, tests and documentation, and every merge decision. We can explain and locate any part of the code.

**Privacy.** No personal data was given to the AI; demo data is fictional.

## 5. Repository and documentation

| Item | Where |
| --- | --- |
| App, tests | `android/app/src/main`, `src/test`, `src/androidTest` |
| Backend, tests | `backend/src`, `backend/tests`, `render.yaml` |
| Architecture, testing, accessibility, real device, backlog | `docs/ARCHITECTURE.md`, `docs/TESTING.md`, `docs/ACCESSIBILITY.md`, `docs/REAL_DEVICE.md`, `docs/BACKLOG.md` |
| Updates and slides | `docs/UPDATE1.md`, `docs/UPDATE2.md`, `docs/Update2_Slides.pptx` |
| AI disclosure | `docs/AI_USE.md`, section 4 above |
| Workflow | Every change is a branch and a pull request reviewed by the other student; issue template for bugs; weekly scrum-master rotation; CI on every push |

## 6. Known limitations and future work

- The overnight battery drain has been estimated, not yet measured across phones; some manufacturers' battery savers may stop the service.
- There is no restore from the server on a new phone.
- The Room migration and on-device tests are not yet in CI.
- Future work: restore after sign-in, a two-pane tablet layout, Spanish translation, a small Wear OS app with a glanceable temperature, and publishing on Google Play (target API 36, upload-key signing, privacy policy and Data safety form, then the required 14-day closed test with 12 testers).
