# Final demo script (5–7 minutes) and Q&A code map

Phone mirrored on the projector (Android Studio → Running Devices), Wear OS watch emulator paired, backend running on the laptop (`cd backend` → `npm run dev`), PowerShell window with `$h` set (see `UPDATE2_SCRIPT.md`). Fictional demo data only.
**Backup:** a recording of this exact run, open in a second window.

## Before you start (on the phone)
More → **Start over**. Bluetooth and Location on. Thermometer next to the phone. Gettysburg Address copied to the clipboard.

## The run

| Time | Who | Do | Say |
| --- | --- | --- | --- |
| 0:00 | Priyanshu | Title on screen | "Habitable turns a cold Boston apartment into evidence an inspector accepts: a real thermometer, the law, photos with fingerprints, and a PDF packet." |
| 0:20 | Ankita | **Setup:** Continue with an empty address → error. Paste the Gettysburg Address into the address → one line, "Limit reached". Fill `12 Pratt St`, `3`, `Boston`, `Mark Rivera`, `landlord@example.com` → Continue | "Validation lives in the ViewModel and is unit-tested. Every field has a limit, so even a pasted speech is handled and the user is told." |
| 1:00 | Priyanshu | More → Bluetooth → **Find my thermometer** → tap it → 1 min → Sensors → **Start monitoring** | "We never connect to it; we decode its broadcast. The Bluetooth chip batches readings, so the phone wakes once per interval instead of every two seconds." |
| 1:40 | Ankita | Issues → + → title "Radiator leaking" → Save | "Issues can be reported by hand too. The ViewModel talks to an interface, which is how we test it with a fake." |
| 2:10 | Priyanshu | Home: real temperature next to the thermometer | "That's the real room temperature, recorded by a foreground service with the screen off." |
| 2:30 | Priyanshu | More → Simulated → Sensors → **Replay cold night** → point at the watch → in the notification tap **Add photo** | "A recorded cold night through the same pipeline: below 68 by day or 64 at night is shaded, the alert reaches the phone and the watch, and a heat issue opened by itself. The alert's Add photo button opens that issue and the camera in one tap." |
| 3:20 | Ankita | Take the picture → tap the thumbnail → pinch to zoom → close | "The system camera, so no camera permission. SHA-256 is taken immediately; the full-screen viewer shows the full fingerprint, the same one that goes in the PDF." |
| 3:50 | Ankita | **Send notice** → email → back → **"Did you send it?" → Yes** → **Request inspection** | "A dated letter citing 105 CMR 410.180. The app can't see the email app, so it asks before logging the step; the steps only go in the legal order." |
| 4:20 | Ankita | **Export PDF** → scroll | "One packet for the inspector: the rule, chart, the outdoor temperature at the coldest moment, the timeline and every photo's full fingerprint, drawn with Android's PdfDocument." |
| 4:50 | Priyanshu | More → sign in → PowerShell count → **Sync now** → count again → issues | "Only readings, issue summaries and fingerprints leave the phone. The server returns the ids it accepted, so syncing twice never duplicates." |
| 5:40 | Priyanshu | Airplane mode on → Home → off | "Offline, weather comes from the Room cache with Retry." |
| 6:00 | Both | Show the "Thermometer not heard" screenshot, then the test report | "If the thermometer goes quiet for 15 minutes the tenant is told. 176 automated tests across unit, integration, Compose UI and backend." |
| 6:30 | Both | — | "Thank you; happy to open any part of the code." |

If anything fails: "We'll switch to our recording." Never debug live.

## Q&A: where to point

Paths start at `android/app/src/main/java/edu/bu/cs501/habitable/`.

| Question | File | One-line answer |
| --- | --- | --- |
| Architecture | `ui/home/HomeViewModel.kt`, `HomeScreen.kt` | Screen → ViewModel → Repository → Room; Flow updates the screen; `collectAsStateWithLifecycle` |
| One reading end to end | `data/repository/ReadingsRepository.kt` → `ingest()` | One transaction: save, flags, law, cold period, issue, timeline |
| The law | `domain/rules/HeatRules.kt`, `ViolationDetector.kt` | 68/64 °F by time and season; two hours opens an issue; a gap ends a period |
| Bluetooth and battery | `data/sensor/BleSensorSource.kt` | `callbackFlow`, `decodeGovee`, `setReportDelay` batching |
| Thermometer silent | `domain/quality/SensorWatchdog.kt`, `service/SensorLostAlert.kt` | 15 min (25 at 10-min interval), once per silence, tested |
| Permissions | `data/sensor/BleSupport.kt` | Asked only in Bluetooth mode; `problem()` says what to fix |
| API states | `data/repository/WeatherRepository.kt` | Loading, Fresh, Error with/without cache; cached in Room |
| Navigation and back | `ui/navigation/HabitableNavHost.kt` | Type-safe routes, `openTab()`, setup removed from the back stack |
| Validation / Gettysburg | `ui/setup/SetupViewModel.kt`, `domain/text/TextInput.kt` | Rules in the ViewModel; limits and "Limit reached" in TextInput |
| Photo + SHA-256 | `data/repository/PhotosRepository.kt` → `add()`, `domain/usecase/Sha256.kt` | Hash at capture, row and timeline in one transaction |
| PDF | `domain/usecase/EvidenceReport.kt`, `data/export/PdfEvidenceWriter.kt` | Content in pure Kotlin (tested), drawn with `PdfDocument` |
| Chart | `ui/components/TemperatureChart.kt`, `domain/usecase/BuildChartData.kt` | Canvas with an exact stepped limit (Vico drew it slanted); 800-point downsampling |
| Sync and security | `data/repository/SyncRepository.kt`, `backend/src/routes/auth.js` | Token, 401 handling, idempotent ids; bcrypt; no secrets in the repo |
| Tests | `test/.../ui/NewIssueViewModelTest.kt`, `androidTest/.../ui/ReportIssueFlowTest.kt`, `androidTest/.../data/WeatherRepositoryErrorTest.kt` | Fake repository; Compose end-to-end; forced errors |
| Notification buttons | `service/ViolationAlert.kt`, `MainActivity.kt` (`onNewIntent`), `HabitableNavHost.kt` | Intent extras → type-safe `Route.IssueDetail(issueId, addPhoto)` |
| Mold risk | `domain/rules/MoldRisk.kt`, `ReadingsRepository.checkMold()` | Every humidity reading ≥ 60 % for 24 h, no hour-long gap; tested |
| CSV export | `domain/usecase/ReadingsCsv.kt` | Boston time, limit per row, RFC 4180 escaping; tested |
| AI use | `docs/AI_USE.md` | Three design decisions plus drafted code; everything verified by running, tests and review |
