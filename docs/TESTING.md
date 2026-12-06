# Test plan and results

**176 automated tests** across the whole test pyramid, plus 28 manual test cases.
Run on: Windows 11, Android Studio, Node 22; devices in §5. Last full run: November 8, 2026 (117 tests); the 39 added on November 18 are run with `run-all-tests.ps1` before Update 2.

| Level of the pyramid | What we test there | Tests |
| --- | --- | --- |
| Unit (many, fast, no Android) | Rules, limits, boundaries, and view models with a **fake repository** injected through an interface | 140 |
| Integration (on the emulator) | Real Room database; **forced errors** from a fake weather service (offline, server error, empty answer) | 15 |
| UI / end to end (on the emulator) | Real screens, view models and database: one complete task each, found by test tag or visible text | 8 |
| Backend | The sync API | 13 |

| Suite | Tests | How to run | Report |
| --- | --- | --- | --- |
| Android unit tests (JVM) | 140 | `cd android` → `.\gradlew testDebugUnitTest` | `android/app/build/reports/tests/testDebugUnitTest/index.html` |
| Android instrumented + Compose UI (emulator) | 23 | `cd android` → `.\gradlew connectedDebugAndroidTest` | `android/app/build/reports/androidTests/connected/debug/index.html` |
| Backend API | 13 | `cd backend` → `npm test` | Terminal output (`# pass 13`) |
| **Total** | **176** | | |

CI (`.github/workflows/ci.yml`) runs the backend tests and the Android build + unit tests on every push to `main`.

---

## 1. Android unit tests — 140

Pure Kotlin, no emulator needed. They cover the logic a tenant's PDF depends on.

### HeatRulesTest — 13 · Massachusetts heat rules (105 CMR 410.180)

| # | Test | What it proves |
| --- | --- | --- |
| U1 | season starts on September 15 | Sept 14 has no heat requirement; Sept 15 does |
| U2 | season ends on May 31 | May 31 is in season; June 1 is not |
| U3 | season wraps the new year | Dec 31 and Jan 1 are both in season; July is not |
| U4 | 7:00 AM is daytime, 6:59 AM is night | Morning switch from 64 °F to 68 °F at exactly 7:00 |
| U5 | 11:00 PM is still daytime, 11:01 PM is night | Evening switch at exactly 11:01 PM, as written in the regulation |
| U6 | required minimum is 68 by day and 64 at night | Correct limit returned for each period |
| U7 | no minimum outside the season | No limit and no maximum in July |
| U8 | epoch millis overload agrees with ZonedDateTime overload | Two entry points give the same answer |
| U9 | evaluate flags below minimum with the shortfall | 61.4 °F by day = 6.6° below 68 °F |
| U10 | evaluate is compliant at exactly the limit | 68.0 by day and 64.0 at night are legal |
| U11 | 65 degrees is legal at night but not by day | Same temperature, different verdict by time |
| U12 | evaluate flags above the 78 maximum | Overheating is a violation too |
| U13 | out of season in July regardless of temperature | 40 °F in July is not a heat violation |

### ViolationDetectorTest — 12 · turning readings into violation periods

| # | Test | What it proves |
| --- | --- | --- |
| U14 | a compliant reading with nothing open does nothing | No false violations |
| U15 | a cold reading opens a BELOW_MINIMUM violation | Violation starts at the first cold reading |
| U16 | subsequent cold readings continue and track the minimum | Lowest temperature is recorded |
| U17 | a warm reading closes the violation with the reading time | Violation end time is exact |
| U18 | the limit dropping to 64 at 11 PM closes a violation at 65° | The step limit is applied correctly |
| U19 | detectAll finds the cold night's violations in order | A whole night produces the right periods |
| U20 | an issue opens only after the minimum duration | No issue for under 2 hours of cold |
| U21 | an issue never opens twice for the same violation | No duplicate issues |
| U22 | totalBelowMillis sums closed and open violations | The "hours below limit" stat is correct |
| U67 | a long gap ends the open violation at the last reading before it | Phone off for 12 days: the period counts one measured hour, not 12 days |
| U68 | a normal interval or no open violation closes nothing | 30 minutes or less between readings is not a gap; 31 minutes is |
| U69 | stepping reading by reading splits a cold period at a long gap | The same loop the app runs produces two periods around a two-day hole |

### DataQualityCheckerTest — 6 · tamper and gap flags

| # | Test | What it proves |
| --- | --- | --- |
| U23 | first reading has no flags beyond its own | Nothing to compare yet |
| U24 | a steady room is not flagged | No false alarms |
| U25 | a fridge-sized jump is flagged | 70 → 40 °F in 10 min = IMPLAUSIBLE_JUMP |
| U26 | a 35 minute silence is a gap, 25 minutes is not | Missing readings are flagged, not hidden |
| U27 | annotate sorts by time and summarize counts each flag | Flags are computed in time order |
| U28 | summary all clear needs at least one reading | "All clear" never shows on an empty record |

### WeatherCrossCheckTest — 6 · is the sensor outdoors?

| # | Test | What it proves |
| --- | --- | --- |
| U29 | an honest cold apartment is not flagged | A 59 °F room on a 27 °F night is fine |
| U30 | a sensor hung out of the window is flagged as a span | Indoor tracking outdoor for 3 h is caught |
| U31 | one odd sample is not a span | A single reading never accuses anyone |
| U32 | mild weather disables the comparison | No check when it's warm outside |
| U33 | no outdoor data means no flags | Works offline without false flags |
| U34 | readings far from any outdoor hour are skipped | Only compares nearby times |

### SimulatedSensorSourceTest — 6 · the demo sensor

| # | Test | What it proves |
| --- | --- | --- |
| U35 | cold night has one sample every 10 minutes for 16 hours | 97 readings at the production cadence |
| U36 | cold night starts warm, bottoms near 59 and ends at 61.4 | Matches the curve in the proposal |
| U37 | cold night produces about 13 hours below the legal limit | Simulator + rules agree end to end |
| U38 | replay mode with speedup 0 emits everything immediately | "Replay cold night" button is instant |
| U39 | live mode emits on the configured interval | Live monitoring ticks correctly |
| U40 | interpolation is continuous at the knots | No jumps in the simulated curve |

### LimitSeriesAndChartDataTest — 8 · what the chart draws

| # | Test | What it proves |
| --- | --- | --- |
| U41 | limit series steps at 11:01 PM and 7 AM | Chart draws a vertical step, not a slope |
| U42 | limit series is empty for an inverted window | Bad input doesn't crash |
| U43 | nextBoundary moves day → night → next day | Boundary walk is correct |
| U44 | chart data finds violation spans and axis bounds | Shading covers only real violations |
| U45 | chart data with no readings is empty but has a limit line | Empty state is handled |
| U91 | a short series is drawn unchanged | Downsampling never touches a normal day of readings |
| U92 | a month of one-minute readings is thinned to at most 800 points, keeping the coldest dip, both ends and time order | The chart stays smooth without hiding a violation |
| U93 | violation spans and axis bounds use every reading, not the thinned line | Shading and the y-axis are exact even when the line is thinned |

### ConvertersAndDecodersTest — 9 · storage, BLE and validation

| # | Test | What it proves |
| --- | --- | --- |
| U46 | flags round-trip through the string column | Room stores flags without loss |
| U47 | unknown enum strings fall back to the default | Corrupt data doesn't crash the app |
| U48 | issue status next actions follow the legal order | Escalate = notice → inspection → certified → reminder |
| U49 | govee payload decodes to Fahrenheit and humidity | BLE decoder math is correct |
| U50 | govee decoder rejects short or absurd payloads | Bad Bluetooth data is ignored |
| U70 | a real H5075 packet decodes to its temperature, humidity and battery | The bytes an H5075 broadcasts (`00 03 2B 0F 64 00`) give 69.3 °F, 63.1 %, battery 100 % |
| U71 | a below-freezing packet sets the sign bit | Negative Celsius values decode correctly |
| U72 | battery is null when the packet is short or the byte is out of range | A malformed battery byte is ignored |
| U51 | setup email validation | Invalid landlord emails are rejected |

### PickPlaceTest — 3 · which city the weather is for

| # | Test | What it proves |
| --- | --- | --- |
| U73 | a Massachusetts match wins over an earlier result elsewhere | "Cambridge" means Cambridge, MA, not Maryland or Ohio |
| U74 | without a Massachusetts match the first result is used | Other cities still get their own weather |
| U75 | no results or impossible coordinates give null | A bad answer from the geocoder is ignored and the saved coordinates are kept |

### NoticeTemplateTest — 4 · the letter sent to the landlord

| # | Test | What it proves |
| --- | --- | --- |
| U52 | heat notice is addressed to the landlord with the record | Correct recipient, subject, date, regulation, hours below limit and lowest temperature |
| U53 | reminder uses follow-up wording | Reminder letters read as a follow-up |
| U54 | non-heat issue quotes the description | Other issue types get the tenant's own words |
| U55 | missing apartment still produces a usable letter | No crash if setup is incomplete |

### IssueSyncMappingTest — 2 · what an issue looks like on the server (Ankita)

| # | Test | What it proves |
| --- | --- | --- |
| U56 | issue maps to the fields the backend validates, without the description | JSON keys match `PUT /issues`; the tenant's private description never leaves the phone |
| U57 | long titles are cut to the backend limit and resolved issues keep closedAt | No 400 errors from long titles; closing an issue syncs its end date |

### IssueSearchTest — 3 · searching the issue list (Ankita)

| # | Test | What it proves |
| --- | --- | --- |
| U58 | empty query with ALL returns every issue in order | No accidental filtering |
| U59 | active hides resolved and resolved shows only resolved | The three scope chips are correct |
| U60 | query matches title, description and category, ignoring case | Search finds issues by any of their words |

### TimelineExportTest — 3 · sharing an issue as text (Ankita)

| # | Test | What it proves |
| --- | --- | --- |
| U61 | header has title, address, status and opened time | The shared text identifies the problem and place |
| U62 | events are listed oldest first with labels and notes | Timeline reads in order even if stored out of order |
| U63 | missing apartment and a closed issue are handled | No crash; closed date included |

### IssueClockTest — 3 · days open and since notice (Ankita)

| # | Test | What it proves |
| --- | --- | --- |
| U64 | counts calendar days open and since the first notice | The first notice starts the count, not a later reminder |
| U65 | same day and no notice read naturally | "Open since today" instead of "0 days" |
| U66 | a resolved issue stops counting at its close date | Resolved issues don't keep ageing |

### Sha256Test — 3 · photo fingerprints (Ankita)

| # | Test | What it proves |
| --- | --- | --- |
| U76 | matches the published test vectors | Our SHA-256 gives the standard answers for "abc" and for empty input |
| U77 | a stream larger than the buffer hashes the same as the bytes | A multi-megabyte photo read in 8 KB blocks gets the right fingerprint |
| U78 | changing one byte changes the fingerprint | An edited photo no longer matches; hashes are 64 lower-case hex characters |

### ReminderRulesTest — 5 · when to nudge the tenant (Ankita)

| # | Test | What it proves |
| --- | --- | --- |
| U79 | a notice with no update for a week asks for an inspection | The reminder names the issue, the wait and the next legal step |
| U80 | nothing before the threshold and then once a week, not daily | Day 7 and day 14 remind; days 6, 8 and 13 do not |
| U81 | each step has its own wait and next step | Inspection requested (7 days) and certified (3 days) get their own wording |
| U82 | sending a reminder letter restarts the clock for a certified issue | No nagging the day after the tenant acted |
| U83 | open, resolved and issues without the step event are left alone | No reminders for issues that are not waiting on anyone |

### EvidenceReportTest — 10 · what the PDF packet says (Ankita)

| # | Test | What it proves |
| --- | --- | --- |
| U84 | facts identify the place, the landlord and the issue | Address, landlord, category, status and opened time are on page one |
| U85 | summary adds closed and open cold periods and reports the lowest | "9 h" below the limit = 8 closed + 1 still open; lowest 59.1 °F against its 64 °F limit |
| U86 | the chart covers the cold periods and has readings to draw | The chart window starts two hours before the first cold reading and never runs into the future |
| U87 | timeline and photos are listed oldest first with full fingerprints | All 64 hash characters are printed, with whether the server has seen them |
| U88 | data notes are honest about simulated readings, gaps and jumps | The packet says when data is demo data or has holes |
| U89 | a non-heat issue has no rule, summary or chart and still builds | A leak or mold issue exports cleanly without sensor sections |
| U90 | durations read naturally | "45 min", "2 h", "13 h 20 min" |

### TextInputTest — 12 · limits on every text field (boundaries and the Gettysburg Address)

| # | Test | What it proves |
| --- | --- | --- |
| U94 | length boundaries: one below, at, one above the limit | 79 and 80 characters are kept; the 81st is cut |
| U95 | empty input stays empty | Nothing breaks on an empty field; no counter is shown |
| U96 | one-line fields turn pasted line breaks and tabs into one space | A pasted paragraph becomes one line in a title or address |
| U97 | spaces the user typed are kept | Typing "No " keeps its space |
| U98 | multi-line fields keep paragraphs, Windows line endings normalised | Descriptions and notes keep their shape |
| U99 | email fields drop every kind of whitespace | Pasted spaces or line breaks cannot sneak into an address |
| U100 | cutting never splits an emoji in half | No broken character at the end of cut text |
| U101 | counter appears at 80 % and says when the limit is reached | 79/100 shows nothing, 80/100 shows "80 / 100", 100 shows "Limit reached: 100 characters" |
| U102 | Gettysburg in every one-line field is cut to that field's limit, on one line | Address, unit, city, name, title, case number, search |
| U103 | Gettysburg in the description is kept whole with its paragraphs | 1,450 characters fit in the 2,000 limit |
| U104 | Gettysburg in a note is cut to 500 and the counter says so | The tenant is told, not silently cut |
| U105 | Gettysburg in an email field is one word within the limit | The field cannot overflow |

### SetupValidationTest — 4 · what the setup form accepts

| # | Test | What it proves |
| --- | --- | --- |
| U106 | address needs at least 3 characters, spaces not counted | "", "   ", "ab", " ab " rejected; "1 A" accepted |
| U107 | the longest address allowed is still valid | 120 characters save |
| U108 | email boundaries | "a@b.co" accepted; "a@b.c", "landlord@example", "@example.com", "" rejected |
| U109 | a pasted speech in the email field is rejected, not crashing | Validation copes with nonsense |

### NewIssueViewModelTest — 11 · the Report issue view model with a fake repository

The view model depends on the small `IssueWriter` interface, so the test injects `FakeIssueWriter` (records what would be saved, and can be told to fail). Each test: known data → one action → read the state → assert.

| # | Test | What it proves |
| --- | --- | --- |
| U110 | starts with Heat selected and nothing typed | Initial state; Save disabled |
| U111 | empty title shows an error and saves nothing | Validation before storage |
| U112 | title boundary: 2 characters rejected, 3 accepted | Exact boundary; typing clears the error |
| U113 | spaces do not count toward the title | "  a  " cannot be saved |
| U114 | a valid issue is saved trimmed and reports its id | What reaches storage, and the screen is told where to go |
| U115 | choosing a category fills an empty title, never overwrites typed text | No lost typing |
| U116 | storage failure keeps the text and shows an error | **Forced error:** the fake throws; the form says "Could not save the issue" and keeps the title |
| U117 | retry after a failure clears the error | Recovery works |
| U118 | Gettysburg pasted into the title is cut to 80 on one line and saves | Stress input end to end through the view model |
| U119 | Gettysburg pasted into the description is kept whole | Long text is stored as typed |
| U120 | a description longer than 2,000 characters is cut | Upper limit |

### SensorWatchdogTest — 5 · when a silent thermometer raises "Thermometer not heard"

| # | Test | What it proves |
| --- | --- | --- |
| U121 | 1- and 5-minute intervals use the 15-minute floor | No false alarm from a normally late batch |
| U122 | a 10-minute interval waits two intervals plus five minutes (25 min) | Slow intervals are not flagged early |
| U123 | alert boundary: one millisecond before vs. exactly at the threshold | Exact boundary |
| U124 | alerts only once per silence | No repeated buzzing all night |
| U125 | silent minutes round down and are never negative | The notification text is right |

### EvidenceReportTest (added) — outdoor context in the PDF

| # | Test | What it proves |
| --- | --- | --- |
| U126 | the coldest indoor reading is paired with the nearest outdoor hour | "21.3°F outdoors while the apartment was 58.4°F" |
| U127 | no outdoor row when the nearest outdoor hour is more than 90 minutes away | The PDF never pairs unrelated times |
| U128 | readings outside every cold period are ignored | Only cold-period readings count |

### MoldRiskTest — 6 · when humidity becomes a mold risk

| # | Test | What it proves |
| --- | --- | --- |
| U129 | humid all day is a risk | The rule fires |
| U130 | exactly 60 % is a risk, 59.9 % is not | Exact boundary |
| U131 | one dry reading breaks the run | A short dry spell resets it |
| U132 | less than a day of readings is not enough | Needs a full 24 hours |
| U133 | a gap longer than an hour means we do not know | No alarm from missing data |
| U134 | no humidity readings is never a risk | Sensors without humidity are safe |

### ReadingsCsvTest — 6 · the readings export

| # | Test | What it proves |
| --- | --- | --- |
| U135 | header and one row per reading, oldest first, Boston time, the legal limit per row | Night 64 °F, day 68 °F |
| U136 | a reading exactly at the limit is not below | Boundary |
| U137 | outside the heating season there is no limit | Season rule in the export |
| U138 | flags are listed and sorted | Stable, honest output |
| U139 | commas, quotes and line breaks are escaped (RFC 4180) | Opens correctly in spreadsheets |
| U140 | no readings gives just the header | Empty state |

---

## 2. Android instrumented tests — 23 (on the emulator)

### ReadingsPipelineTest — 6 · the end-to-end data path on a real Room database

| # | Test | What it proves |
| --- | --- | --- |
| I1 | replayColdNight → stores readings, opens one issue, with timeline | **The vertical slice:** 97 readings saved → violations detected → exactly one heat issue opened automatically → timeline written → both violation runs linked to that issue |
| I2 | ingest flags fridge jump and gap | Flags are computed and stored in Room, and the quality summary counts them |
| I3 | escalate moves through the legal order | OPEN → NOTICE_SENT → INSPECTION_REQUESTED → CERTIFIED → reminder → RESOLVED, each step writing a timeline event |
| I3b | editing the apartment keeps readings and issues | More → Edit → Continue updates the apartment in place; before the fix, Room's REPLACE deleted the row and the cascade wiped every reading and issue |
| I3c | a long gap in readings ends the cold period | Phone off for two weeks in the middle of a cold spell: the period ends at the last real reading, the next reading is flagged GAP_BEFORE, and "hours below the limit" counts 20 measured minutes, not two weeks |
| I3d | a second sensor keeps its own readings | Pairing the Bluetooth thermometer adds a sensor next to the simulated one; each keeps its own readings and the screens can follow either |

### PhotosRepositoryTest — 2 · photos on a real database and real app storage (Ankita)

| # | Test | What it proves |
| --- | --- | --- |
| I3e | adding a photo stores its fingerprint and writes a timeline event | The hash of the saved file equals the hash of the bytes the camera wrote; the timeline gains PHOTO_ADDED with the start of the hash |
| I3f | an empty capture is discarded and leaves no row or file | Backing out of the camera leaves nothing behind |

### HomeScreenTest — 3 · Compose UI test of the key screen

| # | Test | What it proves |
| --- | --- | --- |
| I4 | shows reading, status and issue, and routes taps | Current temp, "7.0° below the 68°F limit", sensor chip and the open issue all render; tapping the card opens Sensors, the button opens Report issue, and tapping the issue opens it |
| I5 | weather error shows Retry | Error state for the Open-Meteo API, and Retry calls the ViewModel |
| I6 | loading state shows spinner, not content | Loading state is handled |

### WeatherRepositoryErrorTest — 7 · integration with forced errors

A real (in-memory) Room cache and a fake Open-Meteo that we switch to "offline" or "server error" on purpose.

| # | Test | What it proves |
| --- | --- | --- |
| I7 | offline with nothing cached reports an error without cache | Home can say "Outdoor weather unavailable" |
| I8 | offline after a successful fetch keeps the cached hours | "Showing saved outdoor weather"; the chart keeps its outdoor line |
| I9 | a server error is reported with its message, not a crash | HTTP 503 becomes a readable error |
| I10 | an empty answer is an error, not an empty chart | Bad data is not stored |
| I11 | missing hourly values are skipped | Partial data still works |
| I12 | city lookup offline returns nothing, so setup still saves | Setup never blocks on the network |
| I13 | a one-letter city is not sent to the server | No wasted calls |

### ReportIssueFlowTest — 5 · end-to-end UI: real screens, view models and database

| # | Test | What it proves |
| --- | --- | --- |
| I14 | report an issue: type title and description, tap Save | **One complete task:** the issue is in the database with the right title, description and category |
| I15 | Gettysburg pasted into the title | The field holds the first 80 characters and the screen shows "Limit reached: 80 characters" |
| I16 | Gettysburg pasted into the description is saved whole | 1,450 characters with paragraphs reach the database |
| I17 | the issue list: search filters, tapping opens the issue | Both issues listed; typing "leak" hides the other; tapping opens the right id |
| I18 | Gettysburg pasted into search | Search keeps 60 characters and shows "Nothing here yet" instead of crashing |

---

## 3. Backend API tests — 13

| # | Area | Test | What it proves |
| --- | --- | --- | --- |
| B1 | Health | reports ok and the store type | Server is up |
| B2 | Auth | register returns a token, login works, duplicates rejected | JWT auth works; one account per email |
| B3 | Auth | wrong password and unknown email give the same 401 | API doesn't leak which emails exist |
| B4 | Auth | short password and bad email are 400 | Input validation |
| B5 | Auth | protected routes need a bearer token | No data without a valid token |
| B6 | Readings | batch upload accepts readings and is idempotent | Re-sending doesn't duplicate data |
| B7 | Readings | list by time window | Range queries are correct |
| B8 | Readings | rejects an empty batch and out-of-range values | Validation (e.g. 999 °F rejected) |
| B9 | Readings | users cannot see each other's readings | Privacy between accounts |
| B10 | Evidence | re-anchoring returns the original timestamp | A photo hash can't be re-dated later |
| B11 | Evidence | rejects a malformed hash | Validation |
| B12 | Issues | upsert by clientId and list; notices | Issue and notice sync |
| B13 | Errors | unknown route is 404, malformed JSON is 400 | Graceful error handling |

---

## 4. Manual test cases — 28 (emulator, plus a real phone for M13–M14)

Run in order on a fresh install (App info → Storage → Clear storage). Backend running with `npm run dev`.

| # | Feature | Steps | Expected result | Result |
| --- | --- | --- | --- | --- |
| M1 | Setup | Launch the app | "Set up your apartment" opens | Pass |
| M2 | Validation | Leave address empty, type `abc` as landlord email, tap Continue | Both fields show an error; nothing saved | Pass |
| M3 | Persistence | Fill in valid details → Continue → close and reopen the app | Opens straight to Home; address shown | Pass |
| M4 | API | Look at Home | Outside temperature from Open-Meteo shown | Pass |
| M5 | Device service | Sensors → Start monitoring | Notification appears; a new reading every 30 s; chip says "Simulated" | Pass |
| M6 | Lifecycle | Rotate the emulator, then press Home and return | Chart and readings unchanged | Pass |
| M7 | Vertical slice | Sensors → Replay cold night | Chart with step limit, shading and outdoor line; hours-below stat; Data checks "All clear" | Pass |
| M8 | Auto issue | Go to Home | Current reading, "below the 68°F limit", and an auto-opened "No heat · living room" issue | Pass |
| M9 | Navigation | Tap the issue, then Back | Issue detail with timeline; Back returns to Home | Pass |
| M10 | Notice email | Tap Send notice | Email app opens with landlord address, subject and dated letter filled in; back in the app, status is "Notice sent" | Pass |
| M10b | Escalate | Tap Escalate → Request inspection | Status chip and button text change; timeline gains an event | Pass |
| M11 | Error state | Turn on airplane mode → Sensors → Replay cold night | "Outdoor weather from cache" banner with Retry; indoor chart still draws | Pass |
| M12 | Sync | Airplane mode off → More → sign in → Sync now, then Sync now again | "Uploaded N readings · 1 issue backed up", then "Everything is already synced · 1 issue backed up"; `GET /issues` on the laptop shows the issue with its current status | Pass |
| M13 | Real sensor | On a phone: More → Bluetooth → Find my thermometer → tap it → Sensors → Start monitoring | The thermometer is listed with the temperature on its screen; Home shows it within a minute; chip says "Sensor live" | Not run yet |
| M14 | Sensor failure | While monitoring over Bluetooth, turn Bluetooth off | Monitoring stops and Sensors says "Turn on Bluetooth to read the thermometer." | Not run yet |
| M15 | Photo | Open an issue → Add photo → take a picture → OK | Thumbnail appears with the time and the start of its fingerprint; the timeline gains "Photo added" | Not run yet |
| M16 | Photo cancelled | Add photo → press Back in the camera | No thumbnail and no timeline event | Not run yet |
| M17 | PDF | Open the heat issue → Export PDF evidence packet → open it in Drive or a PDF viewer | Address, legal standard, summary, chart with the step limit and shading, timeline, photos with 64-character fingerprints, data notes, "not legal advice" on every page | Not run yet |
| M18 | Empty states | Fresh install → Issues, Sensors; open a manually reported issue | "No issues yet", "Nothing recorded yet", "No photos yet", and the PDF exports without a chart | Not run yet |
| M19 | Large text | Settings → Display → Font size largest → open every screen | Nothing is cut off; buttons still readable; screens scroll | Not run yet |
| M20 | TalkBack | Turn on TalkBack → swipe through Home and an issue | Section titles are announced as headings; buttons say what they do; the chart is described | Not run yet |
| M21 | Tablet / landscape | Rotate the phone; run on a tablet emulator | Content stays in a centred column at most 720 dp wide; nothing overlaps | Not run yet |
| M22 | Gettysburg Address everywhere | Copy the speech (search "Gettysburg Address text"), paste it into every field: setup, report issue, search, note, case number, sign-in email and password, thermometer address | No crash; one-line fields stay on one line; the counter says "Limit reached"; Save still works where the input is valid | Not run yet |
| M23 | Long text in the PDF and letter | Report an issue with the speech as its description → Export PDF and Send notice | The PDF wraps the text across pages without running off the edge; the email opens | Not run yet |
| M24 | Thermometer not heard | Bluetooth mode, Start monitoring, then take the thermometer out of range (another room) for 16 minutes | One "Thermometer not heard" notification; it disappears when the thermometer is back in range; the next reading is flagged GAP_BEFORE | Not run yet |
| M25 | Photo viewer | Open an issue with a photo → tap the thumbnail; pinch, drag, double-tap; close | Full screen, zooms up to 5×, double-tap resets, full 64-character fingerprint can be selected | Not run yet |
| M26 | "Did you send it?" | Next step Send notice → email app opens → come back without sending → "Not yet"; repeat and answer "Yes" | Status changes only after "Yes, I sent it"; the timeline shows "Notice sent" once | Not run yet |
| M27 | Notification buttons | Replay cold night → in the notification tap "Add photo"; repeat with "Open issue" | The new issue opens; "Add photo" also opens the camera once; Back returns to the previous screen | Not run yet |
| M28 | CSV export | More → Export all readings (CSV) → share to Drive or email → open in a spreadsheet | One row per reading with Boston time, °F, humidity, limit, below yes/no and flags | Not run yet |

Fill in the Result column yourselves after running each one, and change any "Pass" that didn't pass.

---

## 5. Devices and settings

Tests are only trusted on the devices they were run on. Record each run here (device, Android version, font size, orientation).

| Device | Android | Why | Automated | Manual cases | Result |
| --- | --- | --- | --- | --- | --- |
| Pixel XL emulator | 13 (API 33) | Our main emulator | All | M1–M12 | Pass (Nov 8) |
| Pixel 7 emulator | 13 (API 33) | Older, common phone | Instrumented | M19, M22 | Not run yet |
| Pixel 9 emulator | 15 (API 35) | Newest Android | Instrumented | M1–M12 | Not run yet |
| Pixel Tablet emulator | 14 (API 34) | Large screen, landscape | — | M21 | Not run yet |
| Any emulator, font size largest | — | Large text | — | M19 | Not run yet |
| Real Android phone (model: ____ ) | ____ | Real Bluetooth, battery, camera | — | M13–M17, M22 | Not run yet |

## 6. Debugging and bug reports

- Bugs are filed as GitHub issues with the **Bug report** template (`.github/ISSUE_TEMPLATE/bug_report.md`): expected behaviour, smallest steps to reproduce, device and settings, evidence. A fixed bug gets a test so it cannot come back (for example I3b and I3c were written for real bugs).
- Logcat tags are the class names (`BleSensorSource`, `SensorForegroundService`). **Nothing private is logged:** no password, token, email or reading content. Checked on November 18 by searching every `Log.` call; network logging is debug-only at `BASIC` level (method, URL, status code; no headers or bodies, so the sign-in token is never printed).

---

## Evidence for the update

- Screenshot of the unit-test report (140 passed)
- Screenshot of the instrumented-test report (23 passed)
- Screenshot of the backend `npm test` output (13 passed)
- Screenshot of the Android Studio Run window with the green test tree
- Screenshots of M7, M8 and M10 on the emulator
- Link to the passing GitHub Actions run
