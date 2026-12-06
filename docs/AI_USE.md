# Generative AI use

**Tool:** Claude (Anthropic), used throughout the project by both students.

## Design decisions it helped us make

| Problem | What the AI suggested | What we did |
| --- | --- | --- |
| The Govee thermometer was never found on the Android emulator | The emulator cannot reach the laptop's Bluetooth; test on a real phone instead | Built a release APK, installed it on a phone and wrote the steps in `REAL_DEVICE.md` |
| Waking the phone for every 2-second Bluetooth broadcast would drain the battery overnight | The cost is processor wake-ups, not the radio: use hardware **batched scanning** and let the user choose the interval | Batched, low-power, address-filtered scan; reading every 1, 5 or 10 minutes (default 5) in `BleSensorSource.kt` |
| The Vico chart library drew the legal limit as a slanted line between points, but the law changes in a step at 7 am and 11 pm | Draw the chart ourselves on a Compose Canvas, and downsample long histories | `TemperatureChart.kt` + `BuildChartData.kt`: exact stepped limit, shading, at most 800 points without hiding a dip |

## Code suggestions and explanations

For features we specified, the AI also suggested Kotlin code, tests and documentation, and explained Android APIs when we asked. We reviewed, ran, tested and changed every suggestion before it was merged.

## How we verified it

- Every change was built and run on our machines, the emulator and a real phone, and merged only through a pull request reviewed by the other student.
- Logic is covered by unit tests at the legal and input boundaries; data and UI paths by on-device and Compose UI tests (`docs/TESTING.md`).
- When AI output was wrong (a test that did not compile, button text that was cut off, a back-navigation bug), we found it by running the app or the tests, reported it, and re-tested the fix.
- Legal facts were checked against 105 CMR 410.180; API behaviour against the Android and Open-Meteo documentation.

## What stayed ours

The problem and user stories, their priority, the scope cuts (system camera instead of CameraX, no separate watch app), the thermometer, the demo data and every merge decision. We are responsible for all submitted code and can explain and locate any part of it.
