# Sunfire Review

- **Repository:** C:\Projects\Podhod-security-scan
- **Scope:** the whole repository (working tree at 4bebdeaa6ca4)
- **Run:** 20261213-185024-f0bdd1, 2026-12-13T18:50:24.043Z
- Strategy: depth (depth v3). Coverage (declared): quick pass read 38 of 66 files in scope, as declared by the agent (33 in full, 5 in part; 4954 of 13944 lines); 28 not read.
- Depth review: 66 file(s) by 22 sub-agent(s); 66 reviewed.
- **Findings:** 0 critical, 0 high, 1 medium, 6 low

Findings come from reading the code, without running it. Each one is a hypothesis to confirm.

## Findings

### 1. MEDIUM: Insecure storage of bearer token in `podhod/app.js:391`

- **CWE:** [CWE-922](https://cwe.mitre.org/data/definitions/922.html) Insecure Storage of Sensitive Information
- **Source:** `db.settings.coachToken`
- **Sink:** `localStorage.setItem(DB_KEY, JSON.stringify(db))`
- **Why:** The web prototype keeps the whole db object in localStorage, and db.settings.coachToken is part of it. The token is set from the settings field at line 1964 and from /api/token at line 474, so the bearer token is persisted in clear text in browser storage. Any same-origin script, browser extension with page access, or XSS can read it.
- **Impact:** Theft of the coach bearer token allows an attacker to call /api/coach and /api/crash, consume the LLM quota and upload crash logs. The Android client encrypts the same token with Android Keystore, but the served PWA does not.

### 2. LOW: Квадратичный перебор id при импорте резервной копии in `podhod-android/app/src/main/java/dev/nikk/podhod/data/JsonBackup.kt:422`

- **CWE:** [CWE-407](https://cwe.mitre.org/data/definitions/407.html) Inefficient Algorithmic Complexity
- **Source:** `text(obj, "id")`
- **Sink:** `while (used.contains(candidate))`
- **Why:** parse() разбирает присланный пользователю файл резервной копии; вызывающий код (AppViewModel.kt:728-736) ограничивает только размер файла в 16 МБ и ничем не ограничивает число элементов и длину id. Каждый элемент exercises/sessions/templates/weights/activities передаёт свой id в uniqueId (JsonBackup.kt:180, 211, 294, 337, 358). При совпадении uniqueId перебирает «$base-2», «$base-3», … и на каждой новой копии заново проверяет весь уже занятый набор: для N элементов с одинаковым id цикл делает ~N²/2 итераций, создавая новую строку на каждой. Элемент вида {"id":"a","name":"x"} занимает около 22 байт, поэтому разрешённый файл в 2-16 МБ даёт 10^9-10^11 итераций — импорт висит десятки минут или часы, нагружая CPU. Никакого лимита на число элементов или на длину id нет (name/note обрезаются через take(), id — нет). Это не исключение, а зависание, поэтому catch (Throwable) в AppViewModel.kt:753 его не прерывает.
- **Impact:** Пользователь, импортировавший присланный ему файл резервной копии, получает зависший импорт: приложение часами нагружает CPU и батарею, импорт не завершается, помогает только принудительная остановка. Данные не теряются, так как replaceAll выполняется после parse, поэтому low.

### 3. LOW: HTML injection through profile name in `podhod/app.js:848`

- **CWE:** [CWE-79](https://cwe.mitre.org/data/definitions/79.html) Improper Neutralization of Input During Web Page Generation (XSS)
- **Source:** `db.settings.name`
- **Sink:** `'<h1 class="t-title greet-title">' + greeting() + '</h1></div>'`
- **Why:** greeting() concatenates db.settings.name without esc(), and homeHTML() puts the result into innerHTML. The name is set from the settings input at line 1969 and from imported backups. CSP blocks inline scripts, so this is HTML injection; without CSP it is stored XSS.
- **Impact:** A crafted name or backup can inject links or fake UI into the home screen. If CSP is absent or bypassed, script execution can read the coach token and training data from browser storage.

### 4. LOW: Cross-site scripting (stored) in `podhod/app.js:892`

- **CWE:** [CWE-79](https://cwe.mitre.org/data/definitions/79.html) Improper Neutralization of Input During Web Page Generation ('Cross-site Scripting')
- **Source:** `plan.from / plan.to (db.schedule row loaded from an imported JSON)`
- **Sink:** `'<div class="plan-time">' + plan.from + ' - ' + plan.to + '</div>'`
- **Why:** homeHTML() writes the schedule row's from/to fields straight into the page string; the same fields are written at line 907 for the next planned day. Nothing escapes them (the app's own esc() helper exists at line 106 and is used for plan.title at line 891, but not for from/to). The values come from db.schedule, which the import handler fills verbatim: the change listener on #import-file (lines 2017-2028) does JSON.parse of the chosen file, checks only Array.isArray(data.exercises) and passes it to parseDB (line 270), which merges the row objects without touching their strings; the settings input at line 1998 stores t.value the same way. An attacker who sends the user a crafted backup file and gets it imported (the 'Импорт JSON' button, line 1484) can put e.g. from="<img src=x onerror=...>" in a row with on:true and dow equal to the current weekday, so the payload is rendered on the default Home tab at the next render(), into the innerHTML sink at line 792. Requires the user to import the file, hence low.
- **Impact:** Script runs in the origin of the local server (http://127.0.0.1:8765): it can read db.settings.coachToken from localStorage/IndexedDB, call /api/token and /api/coach with the owner's token and Mistral key, and read or rewrite the whole training diary.

### 5. LOW: Cross-site scripting (stored) in `podhod/app.js:1472`

- **CWE:** [CWE-79](https://cwe.mitre.org/data/definitions/79.html) Improper Neutralization of Input During Web Page Generation ('Cross-site Scripting')
- **Source:** `x.from / x.to (db.schedule row loaded from an imported JSON)`
- **Sink:** `value="' + x.from + '"`
- **Why:** settingsHTML() renders every schedule row as an input whose value attribute is built with the raw stored string (line 1472 for from, line 1473 for to); neighbouring fields escape their values (line 1476 esc(...title), line 1449 esc(name)), so this is a gap, not a convention. Because the injection is inside value="...", a crafted from of '"><img src=x onerror=...>' closes the attribute and the tag. The values are attacker-supplied through the import path (lines 2017-2028 -> parseDB line 270, which does not sanitize schedule rows) and are rendered as soon as the victim opens Settings, into the innerHTML sink at line 792. Requires importing a crafted backup, hence low.
- **Impact:** The injected script runs on the local server origin when the user opens Settings and can read the stored coach token and the whole diary, then spend the owner's Mistral key through /api/coach.

### 6. LOW: Stored HTML injection through imported exercise id in `podhod/app.js:1561`

- **CWE:** [CWE-79](https://cwe.mitre.org/data/definitions/79.html) Improper Neutralization of Input During Web Page Generation (XSS)
- **Source:** `e.id`
- **Sink:** `data-arg="' + e.id + '"`
- **Why:** Exercise ids from an imported backup are preserved by parseDB and inserted into the data-arg attribute without esc(). The string is later assigned to innerHTML at line 792. A crafted backup can break out of the attribute and add arbitrary HTML or action attributes. The server CSP blocks inline scripts, so the immediate impact is HTML/UI injection rather than script execution; without CSP it becomes stored XSS.
- **Impact:** A malicious backup can alter the visible interface, inject fake controls or trigger existing data-changing actions when the user clicks. If CSP is missing or bypassed, it can execute script in the app origin and read the coach token from localStorage.

### 7. LOW: Access-control allowlist bypass (path casing) in `podhod/serve.js:371`

- **CWE:** [CWE-178](https://cwe.mitre.org/data/definitions/178.html) Improper Handling of Case Sensitivity
- **Source:** `req.url`
- **Sink:** `parts[0] === "crashes" || parts[0] === "vps" || parts[0] === "tls"`
- **Why:** serveStatic hides the crashes, vps and tls directories by comparing the first URL segment to those names with a case-sensitive exact match (line 371), but the path it then builds is resolved by the operating system: line 374 path.resolve(root, "." + urlPath) and line 378 fs.statSync(file). On the Windows host this app is meant to run on (readCoachToken writes the token with mode 0o600, a no-op on Windows, and serve.js is started on the user machine), the Win32 lookup is case-insensitive and also strips trailing dots and spaces, so "/CRASHES/crashes-2026-12-13.jsonl" or "/crashes./crashes-2026-12-13.jsonl" does not match line 371, passes the containment test at line 375 unchanged (the string still starts with root + path.sep) and statSync resolves it to the real crashes directory. handleCrash (line 310-313) writes exactly crashes-<date>.jsonl, so the name is guessable. The same bypass reaches /VPS/deploy.sh, /vps/install.sh, /vps/podhod.service and, if the deployment has that directory, /TLS/<key file>, which the author excluded at line 371 on purpose. Only the server host filesystem semantics decide whether the trick works, hence low.
- **Impact:** Any unauthenticated client that can reach port 8765 (the server binds 0.0.0.0 and the unit opens 8765/tcp) can read the crash journal with other clients IPs, devices, app versions and stack traces, and the deployment scripts under vps/; on an HTTPS deployment the tls/ directory holding the certificate private key is covered by the same mismatch.

## Coverage of the quick pass (declared)

The main agent reviewed the files in scope with its own tools (read_file, grep, bash), which the Sunfire Review server cannot see. These counts are what the agent declared it read (`scan_record`), plus any lines the plugin's `repo_read` returned; they are not measured.

- Read in full: 33
- Read in part: 5
- Not read: 28
- Lines read: 4954 of 13944

| File | Lines | Hints | Quick pass | Lines read | Findings |
| --- | --- | --- | --- | --- | --- |
| `podhod-android/app/build.gradle.kts` | 111 | 0 | read in full | all | 0 |
| `podhod-android/app/proguard-rules.pro` | 3 | 0 | read in full | all | 0 |
| `podhod-android/app/src/main/AndroidManifest.xml` | 75 | 0 | read in full | all | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/AppDatabase.kt` | 67 | 5 | read in full | all | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/AutoBackup.kt` | 58 | 1 | read in full | all | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/CoachClient.kt` | 163 | 8 | read in full | all | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/CoachStore.kt` | 141 | 8 | read in full | all | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/CrashUploader.kt` | 78 | 8 | read in full | all | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/ErrorLog.kt` | 150 | 0 | read in full | all | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/JsonBackup.kt` | 442 | 28 | read in full | all | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/PodhodDao.kt` | 231 | 59 | read in full | all | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/SettingsStore.kt` | 119 | 0 | read in full | all | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/TokenCipher.kt` | 71 | 10 | read in full | all | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/UpdateClient.kt` | 244 | 3 | read in full | all | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/MainActivity.kt` | 153 | 7 | read in full | all | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/notify/Notifications.kt` | 218 | 3 | read in full | all | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/notify/RestAlarmReceiver.kt` | 15 | 0 | read in full | all | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/notify/StepsBootReceiver.kt` | 22 | 0 | read in full | all | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/notify/StepsService.kt` | 193 | 1 | read in full | all | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/PodhodApp.kt` | 13 | 0 | read in full | all | 0 |
| `podhod-android/app/src/main/res/xml/backup_rules.xml` | 7 | 0 | read in full | all | 0 |
| `podhod-android/app/src/main/res/xml/data_extraction_rules.xml` | 13 | 0 | read in full | all | 0 |
| `podhod-android/app/src/main/res/xml/file_paths.xml` | 4 | 0 | read in full | all | 0 |
| `podhod-android/app/src/main/res/xml/network_security_config.xml` | 9 | 0 | read in full | all | 0 |
| `podhod-android/build.gradle.kts` | 6 | 0 | read in full | all | 0 |
| `podhod-android/gradle.properties` | 9 | 0 | read in full | all | 0 |
| `podhod-android/settings.gradle.kts` | 18 | 0 | read in full | all | 0 |
| `podhod/.env.example` | 18 | 0 | read in full | all | 0 |
| `podhod/serve.js` | 466 | 44 | read in full | all | 1 |
| `podhod/sw.js` | 105 | 20 | read in full | all | 0 |
| `podhod/vps/deploy.sh` | 45 | 5 | read in full | all | 0 |
| `podhod/vps/install.sh` | 33 | 7 | read in full | all | 0 |
| `podhod/vps/podhod.service` | 26 | 0 | read in full | all | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/AppViewModel.kt` | 1070 | 49 | read in part | 680-790, 800-1070 | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/CoachSummary.kt` | 281 | 11 | read in part | 1-220 | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/ui/screens/SettingsScreen.kt` | 573 | 8 | read in part | 320-410, 520-573 | 0 |
| `podhod/app.js` | 2602 | 118 | read in part | 120-150, 250-330, 455-485, 760-810, 838-920, 1480-1540, 1555-1615, 1750-1835, 1945-1975, 2005-2038, 2280-2420, 2480-2595 | 3 |
| `podhod/index.html` | 393 | 7 | read in part | 1-60, 380-393 | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/CoachModels.kt` | 46 | 2 | not read |  | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/Models.kt` | 267 | 11 | not read |  | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/PodhodRepository.kt` | 410 | 34 | not read |  | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/SeedData.kt` | 91 | 0 | not read |  | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/Stats.kt` | 189 | 35 | not read |  | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/StepHistory.kt` | 89 | 2 | not read |  | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/StepsMath.kt` | 186 | 0 | not read |  | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/StepsTracker.kt` | 114 | 3 | not read |  | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/UpdateModels.kt` | 14 | 0 | not read |  | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/notify/RestTimer.kt` | 214 | 7 | not read |  | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/ui/AppActions.kt` | 10 | 2 | not read |  | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/ui/AppRoot.kt` | 210 | 6 | not read |  | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/ui/components/Charts.kt` | 252 | 0 | not read |  | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/ui/components/Components.kt` | 826 | 4 | not read |  | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/ui/screens/BodyScreen.kt` | 461 | 0 | not read |  | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/ui/screens/ExercisesScreen.kt` | 214 | 4 | not read |  | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/ui/screens/HistoryScreen.kt` | 239 | 26 | not read |  | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/ui/screens/HomeScreen.kt` | 409 | 16 | not read |  | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/ui/screens/ProgressScreen.kt` | 331 | 6 | not read |  | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/ui/screens/WorkoutScreen.kt` | 654 | 34 | not read |  | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/ui/theme/Theme.kt` | 164 | 0 | not read |  | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/util/CoachText.kt` | 25 | 0 | not read |  | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/util/Dates.kt` | 137 | 3 | not read |  | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/util/Format.kt` | 108 | 0 | not read |  | 0 |
| `podhod-android/app/src/main/java/dev/nikk/podhod/util/Ids.kt` | 6 | 0 | not read |  | 0 |
| `podhod/android-version.json` | 10 | 0 | not read |  | 0 |
| `podhod/manifest.webmanifest` | 18 | 0 | not read |  | 0 |
| `podhod/version.json` | 5 | 0 | not read |  | 0 |

## Depth review

New sub-agents reviewed these files after the quick pass, starting from its findings.

| File | Why |
| --- | --- |
| `podhod/app.js` | 3 quick-pass findings to confirm, deepen or drop; flagged suspicious: innerHTML renders imported exercise ids, profile name and schedule fields without escaping; coach token is persisted in localStorage. |
| `podhod/serve.js` | 1 quick-pass finding to confirm, deepen or drop; flagged logic: Check token gate and rate-limit order, static path allowlist, TLS fallback and error disclosure. |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/UpdateClient.kt` | flagged suspicious: APK size cap only applies when Content-Length or manifest size is positive; SHA-256 comes from the same manifest. |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/JsonBackup.kt` | flagged suspicious: Imported ids and arrays are not bounded within the 16 MB file limit, and import replaces all tables. |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/CoachSummary.kt` | flagged suspicious: User-controlled exercise names and groups are embedded in the LLM prompt. |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/CrashUploader.kt` | flagged logic: Reads the bearer token and posts the log to the configured server; check host validation and 120k stack versus 64k server limit. |
| `podhod-android/app/src/main/AndroidManifest.xml` | flagged logic: Exported boot receiver, install packages, battery optimization and backup rules need a second look. |
| `podhod-android/app/src/main/res/xml/network_security_config.xml` | flagged logic: Only a custom CA is trusted; verify this covers every endpoint and does not widen loopback exceptions. |
| `podhod-android/app/src/main/java/dev/nikk/podhod/ui/screens/SettingsScreen.kt` | flagged logic: Token field and server URL handling; check masking, autofill, logging and URL persistence. |
| `podhod-android/app/src/main/java/dev/nikk/podhod/AppViewModel.kt` | flagged logic: Import replaces data, update downloads and installs an APK, coach sends summaries; check state and error paths. |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/TokenCipher.kt` | flagged logic: AES-GCM key and IV handling, Keystore aliases and legacy plaintext fallback. |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/PodhodDao.kt` | 59 lines mention inputs, routing or dangerous operations |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/Stats.kt` | 35 lines mention inputs, routing or dangerous operations |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/PodhodRepository.kt` | 34 lines mention inputs, routing or dangerous operations |
| `podhod-android/app/src/main/java/dev/nikk/podhod/ui/screens/WorkoutScreen.kt` | 34 lines mention inputs, routing or dangerous operations |
| `podhod-android/app/src/main/java/dev/nikk/podhod/ui/screens/HistoryScreen.kt` | 26 lines mention inputs, routing or dangerous operations |
| `podhod/sw.js` | 20 lines mention inputs, routing or dangerous operations |
| `podhod-android/app/src/main/java/dev/nikk/podhod/ui/screens/HomeScreen.kt` | 16 lines mention inputs, routing or dangerous operations |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/Models.kt` | 11 lines mention inputs, routing or dangerous operations |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/CoachClient.kt` | 8 lines mention inputs, routing or dangerous operations |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/CoachStore.kt` | 8 lines mention inputs, routing or dangerous operations |
| `podhod-android/app/src/main/java/dev/nikk/podhod/MainActivity.kt` | 7 lines mention inputs, routing or dangerous operations |
| `podhod-android/app/src/main/java/dev/nikk/podhod/notify/RestTimer.kt` | 7 lines mention inputs, routing or dangerous operations |
| `podhod/index.html` | 7 lines mention inputs, routing or dangerous operations |
| `podhod/vps/install.sh` | 7 lines mention inputs, routing or dangerous operations |
| `podhod-android/app/src/main/java/dev/nikk/podhod/ui/AppRoot.kt` | 6 lines mention inputs, routing or dangerous operations |
| `podhod-android/app/src/main/java/dev/nikk/podhod/ui/screens/ProgressScreen.kt` | 6 lines mention inputs, routing or dangerous operations |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/AppDatabase.kt` | 5 lines mention inputs, routing or dangerous operations |
| `podhod/vps/deploy.sh` | 5 lines mention inputs, routing or dangerous operations |
| `podhod-android/app/src/main/java/dev/nikk/podhod/ui/components/Components.kt` | 4 lines mention inputs, routing or dangerous operations |
| `podhod-android/app/src/main/java/dev/nikk/podhod/ui/screens/ExercisesScreen.kt` | 4 lines mention inputs, routing or dangerous operations |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/StepsTracker.kt` | 3 lines mention inputs, routing or dangerous operations |
| `podhod-android/app/src/main/java/dev/nikk/podhod/notify/Notifications.kt` | 3 lines mention inputs, routing or dangerous operations |
| `podhod-android/app/src/main/java/dev/nikk/podhod/util/Dates.kt` | 3 lines mention inputs, routing or dangerous operations |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/CoachModels.kt` | 2 lines mention inputs, routing or dangerous operations |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/StepHistory.kt` | 2 lines mention inputs, routing or dangerous operations |
| `podhod-android/app/src/main/java/dev/nikk/podhod/ui/AppActions.kt` | 2 lines mention inputs, routing or dangerous operations |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/AutoBackup.kt` | 1 line mention inputs, routing or dangerous operations |
| `podhod-android/app/src/main/java/dev/nikk/podhod/notify/StepsService.kt` | 1 line mention inputs, routing or dangerous operations |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/ErrorLog.kt` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/SeedData.kt` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/SettingsStore.kt` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/StepsMath.kt` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod-android/app/src/main/java/dev/nikk/podhod/data/UpdateModels.kt` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod-android/app/src/main/java/dev/nikk/podhod/notify/RestAlarmReceiver.kt` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod-android/app/src/main/java/dev/nikk/podhod/notify/StepsBootReceiver.kt` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod-android/app/src/main/java/dev/nikk/podhod/PodhodApp.kt` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod-android/app/src/main/java/dev/nikk/podhod/ui/components/Charts.kt` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod-android/app/src/main/java/dev/nikk/podhod/ui/screens/BodyScreen.kt` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod-android/app/src/main/java/dev/nikk/podhod/ui/theme/Theme.kt` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod-android/app/src/main/java/dev/nikk/podhod/util/CoachText.kt` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod-android/app/src/main/java/dev/nikk/podhod/util/Format.kt` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod-android/app/src/main/java/dev/nikk/podhod/util/Ids.kt` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod-android/app/build.gradle.kts` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod-android/app/proguard-rules.pro` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod-android/app/src/main/res/xml/backup_rules.xml` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod-android/app/src/main/res/xml/data_extraction_rules.xml` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod-android/app/src/main/res/xml/file_paths.xml` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod-android/build.gradle.kts` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod-android/gradle.properties` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod-android/settings.gradle.kts` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod/.env.example` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod/android-version.json` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod/manifest.webmanifest` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod/version.json` | no hint, reviewed because the scope is small (under 100 files) |
| `podhod/vps/podhod.service` | no hint, reviewed because the scope is small (under 100 files) |

### Quick-pass findings the depth review dropped

- `podhod/serve.js:207` low Unauthenticated quota exhaustion on coach endpoint (CWE-770): Refuted by the limiter key: rateLimited(clientIp(req)) at line 207 uses clientIp = String(req.socket.remoteAddress || "unknown") (serve.js:145-147) and rateHits is keyed by that peer address (serve.js:149-163), a value the client cannot set and nothing proxies, so an unauthenticated request only spends its own 5-minute bucket and cannot exhaust another client quota; the paid Mistral quota is still gated by tokenOk (serve.js:212) after the limiter, and the sibling handleCrash (serve.js:298-301) keeps the same per-IP limiter after its token check, so no shared quota exists to exhaust.


## Sub-agents

Each sub-agent reviewed its list in rounds, woken by the server's dispatcher; a file taken over from another sub-agent says which, and why.

| Sub-agent | Files (status, findings) |
| --- | --- |
| sunfire-1 | `podhod/app.js` (done, 5)<br>`podhod/serve.js` (done, 1)<br>`podhod/index.html` (done, 0) |
| sunfire-2 | `podhod-android/app/src/main/java/dev/nikk/podhod/data/UpdateClient.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/data/JsonBackup.kt` (done, 1)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/data/CoachSummary.kt` (done, 0) |
| sunfire-3 | `podhod-android/app/src/main/java/dev/nikk/podhod/data/CrashUploader.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/data/TokenCipher.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/data/PodhodDao.kt` (done, 0) |
| sunfire-4 | `podhod-android/app/src/main/AndroidManifest.xml` (done, 0)<br>`podhod-android/app/src/main/res/xml/network_security_config.xml` (done, 0)<br>`podhod-android/app/src/main/res/xml/backup_rules.xml` (done, 0) |
| sunfire-5 | `podhod-android/app/src/main/java/dev/nikk/podhod/ui/screens/SettingsScreen.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/ui/screens/WorkoutScreen.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/ui/screens/HistoryScreen.kt` (done, 0) |
| sunfire-6 | `podhod-android/app/src/main/java/dev/nikk/podhod/AppViewModel.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/MainActivity.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/PodhodApp.kt` (done, 0) |
| sunfire-7 | `podhod-android/app/src/main/java/dev/nikk/podhod/data/Stats.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/data/PodhodRepository.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/data/Models.kt` (done, 0) |
| sunfire-8 | `podhod/sw.js` (done, 0)<br>`podhod/.env.example` (done, 0)<br>`podhod/android-version.json` (done, 0) |
| sunfire-9 | `podhod-android/app/src/main/java/dev/nikk/podhod/ui/screens/HomeScreen.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/ui/screens/ProgressScreen.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/ui/screens/ExercisesScreen.kt` (done, 0) |
| sunfire-10 | `podhod-android/app/src/main/java/dev/nikk/podhod/data/CoachClient.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/data/CoachStore.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/data/AppDatabase.kt` (done, 0) |
| sunfire-11 | `podhod-android/app/src/main/java/dev/nikk/podhod/notify/RestTimer.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/notify/Notifications.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/notify/StepsService.kt` (done, 0) |
| sunfire-12 | `podhod/vps/install.sh` (done, 0)<br>`podhod/vps/deploy.sh` (done, 0)<br>`podhod/vps/podhod.service` (done, 0) |
| sunfire-13 | `podhod-android/app/src/main/java/dev/nikk/podhod/ui/AppRoot.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/ui/AppActions.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/ui/components/Components.kt` (done, 0) |
| sunfire-14 | `podhod-android/app/src/main/java/dev/nikk/podhod/data/StepsTracker.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/data/CoachModels.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/data/StepHistory.kt` (done, 0) |
| sunfire-15 | `podhod-android/app/src/main/java/dev/nikk/podhod/util/Dates.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/util/CoachText.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/util/Format.kt` (done, 0) |
| sunfire-16 | `podhod-android/app/src/main/java/dev/nikk/podhod/data/AutoBackup.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/data/ErrorLog.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/data/SeedData.kt` (done, 0) |
| sunfire-17 | `podhod-android/app/src/main/java/dev/nikk/podhod/data/SettingsStore.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/data/StepsMath.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/data/UpdateModels.kt` (done, 0) |
| sunfire-18 | `podhod-android/app/src/main/java/dev/nikk/podhod/notify/RestAlarmReceiver.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/notify/StepsBootReceiver.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/ui/components/Charts.kt` (done, 0) |
| sunfire-19 | `podhod-android/app/src/main/java/dev/nikk/podhod/ui/screens/BodyScreen.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/ui/theme/Theme.kt` (done, 0)<br>`podhod-android/app/src/main/java/dev/nikk/podhod/util/Ids.kt` (done, 0) |
| sunfire-20 | `podhod-android/app/build.gradle.kts` (done, 0)<br>`podhod-android/app/proguard-rules.pro` (done, 0)<br>`podhod-android/app/src/main/res/xml/data_extraction_rules.xml` (done, 0) |
| sunfire-21 | `podhod-android/app/src/main/res/xml/file_paths.xml` (done, 0)<br>`podhod-android/build.gradle.kts` (done, 0)<br>`podhod-android/gradle.properties` (done, 0) |
| sunfire-22 | `podhod-android/settings.gradle.kts` (done, 0)<br>`podhod/manifest.webmanifest` (done, 0)<br>`podhod/version.json` (done, 0) |

- Left out by the skip rules: 1 repository metadata.
