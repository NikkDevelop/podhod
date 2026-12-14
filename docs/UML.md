# UML и схемы взаимодействия

Диаграммы отражают текущую реализацию 0.9.6. Это не формальная модель всех классов: показаны подсистемы, которые важны для понимания поведения.

## 1. Диаграмма классов

```mermaid
classDiagram
    class MainActivity {
        +onResume()
        +onPause()
        +askStepsPermissionOnce()
    }
    class PodhodApp {
        +onCreate()
    }
    class AppViewModel {
        +uiState: StateFlow
        +startSession()
        +finishSession()
        +updateSetWeight()
        +toggleSet()
        +addSet()
        +runCoach()
        +checkUpdates()
        +downloadUpdate()
        +onAppForeground()
        +onAppBackground()
    }
    class AppUiState {
        +data
        +settings
        +active
        +steps
        +rest
        +logs
        +loading
    }
    class PodhodRepository {
        +bundle: Flow
        +ensureSeeded()
        +saveSession()
        +saveWeight()
        +addActivity()
        +saveStepsActivity()
        +replaceAll()
    }
    class PodhodDao {
        +exercises()
        +sessions()
        +activities()
        +stepDays()
        +saveSession()
        +removeSession()
        +activityByNote()
        +upsertStepDays()
    }
    class AppDatabase {
        +dao()
        +MIGRATION_1_2
        +MIGRATION_2_3
    }
    class StepsTracker {
        +state: StateFlow
        +start()
        +stop()
    }
    class StepsMath {
        +state: StateFlow
        +init()
        +apply()
        +addDetectedStep()
    }
    class StepHistory {
        +record()
        +flush()
        +read()
        +sync()
    }
    class StepsService {
        +onCreate()
        +onSensorChanged()
    }
    class RestTimer {
        +state: StateFlow
        +start()
        +stop()
        +onAppForeground()
    }
    class CoachStore {
        +config: StateFlow
        +setToken()
        +getToken()
    }
    class TokenCipher {
        +encrypt()
        +decrypt()
    }
    class CoachClient {
        +health()
        +ask()
    }
    class CoachSummary {
        +build()
    }
    class UpdateClient {
        +check()
        +download()
        +install()
    }
    class JsonBackup {
        +export()
        +parse()
    }
    class AutoBackup {
        +maybeRun()
    }
    class ErrorLog {
        +append()
        +installGlobalHandler()
    }
    class CrashUploader {
        +uploadIfNeeded()
    }

    MainActivity --> AppViewModel
    AppViewModel --> AppUiState
    AppViewModel --> PodhodRepository
    AppViewModel --> StepsTracker
    AppViewModel --> RestTimer
    AppViewModel --> CoachClient
    AppViewModel --> CoachSummary
    AppViewModel --> UpdateClient
    AppViewModel --> JsonBackup
    AppViewModel --> ErrorLog
    AppViewModel --> CrashUploader
    PodhodRepository --> PodhodDao
    PodhodDao --> AppDatabase
    StepsTracker --> StepsMath
    StepsMath --> StepHistory
    StepsService --> StepsMath
    CoachClient --> CoachStore
    CoachStore --> TokenCipher
    AutoBackup --> JsonBackup
    StepsService --> StepHistory
```

`AppUiState` - снимок состояния для Compose. Экраны не хранят ссылку на DAO и не делают запросы к Room напрямую.

## 2. Последовательность запуска

```mermaid
sequenceDiagram
    participant App as PodhodApp
    participant MA as MainActivity
    participant VM as AppViewModel
    participant DB as AppDatabase
    participant Repo as PodhodRepository
    participant SH as StepHistory
    participant ST as StepsTracker
    participant UI as AppRoot

    App->>App: создать каналы и ErrorLog
    MA->>VM: создать ViewModel
    VM->>DB: get().dao()
    VM->>Repo: ensureSeeded()
    Repo->>DB: seed exercises, templates, schedule
    VM->>SH: sync(context, dao)
    VM->>Repo: bundle.first()
    VM->>ST: init and start
    VM->>VM: loading = false
    VM-->>UI: AppUiState
    VM->>VM: autoCheckUpdates()
    VM->>VM: CrashUploader.uploadIfNeeded()
```

## 3. Последовательность тренировки

```mermaid
sequenceDiagram
    participant U as Пользователь
    participant W as WorkoutScreen
    participant VM as AppViewModel
    participant Repo as PodhodRepository
    participant DB as Room
    participant RT as RestTimer

    U->>W: выбрать шаблон или пустую тренировку
    W->>VM: startSession(templateId)
    VM->>Repo: загрузить данные шаблона
    VM->>DB: сохранить активную сессию
    U->>W: ввести вес и повторы
    W->>VM: updateSetWeight / updateSetReps
    U->>W: отметить подход
    W->>VM: toggleSet()
    VM->>Repo: saveSession(snapshot)
    Repo->>DB: заменить подходы и упражнения
    VM->>RT: start(restSec)
    U->>W: завершить тренировку
    W->>VM: finishSession(note)
    VM->>Repo: saveSession(finished)
    Repo->>DB: записать ended_at и duration
    VM-->>W: перейти в историю
```

## 4. Последовательность шагов и активности

```mermaid
sequenceDiagram
    participant Sensor as Датчик
    participant Tracker as StepsTracker или StepsService
    participant Math as StepsMath
    participant Hist as StepHistory
    participant VM as AppViewModel
    participant Repo as PodhodRepository
    participant DAO as PodhodDao
    participant UI as BodyScreen

    Sensor->>Tracker: событие шагомера
    Tracker->>Math: apply(raw) или addDetectedStep()
    Math->>Hist: record(date, steps)
    Math-->>VM: StateFlow(State)
    VM->>Repo: saveStepsActivity(date, steps)
    Repo->>DAO: activityByNote(date, "с шагомера")
    alt запись есть
        Repo->>DAO: upsertActivity(existing.copy(steps))
    else записи нет
        Repo->>DAO: upsertActivity(new ActivityEntity)
    end
    Room-->>UI: Flow<List<ActivityEntity>>
    UI-->>UI: показать «Ходьба» в активностях
```

При открытии приложения ViewModel дополнительно вызывает `backfillStepActivities()`: берёт до 90 дней из `StepHistory` и создаёт пропущенные активности.

## 5. Последовательность запроса к тренеру

```mermaid
sequenceDiagram
    participant U as Пользователь
    participant UI as ProgressScreen
    participant VM as AppViewModel
    participant Sum as CoachSummary
    participant Client as CoachClient
    participant Store as CoachStore
    participant Srv as serve.js
    participant LLM as LLM API

    U->>UI: выбрать период и нажать «Разобрать»
    UI->>VM: runCoach()
    VM->>Sum: build(period, sessions, weights, settings)
    Sum-->>VM: JSONObject summary
    VM->>Store: getToken()
    Store-->>VM: расшифрованный токен
    VM->>Client: ask(server, token, period, summary)
    Client->>Srv: POST /api/coach + Bearer
    Srv->>Srv: Origin, token, rate limit
    Srv->>LLM: chat/completions
    LLM-->>Srv: текст ответа
    Srv-->>Client: 200 {text, model, usage}
    Client-->>VM: CoachReply
    VM->>VM: кэшировать по периоду
    VM-->>UI: CoachState с ответом
```

В сводку не входят имя пользователя, заметки и произвольный текст. Передаются числа, названия упражнений, группы, веса, повторы, 1ПМ, обратная связь и параметры тела из настроек.

## 6. Последовательность обновления

```mermaid
sequenceDiagram
    participant VM as AppViewModel
    participant UC as UpdateClient
    participant Srv as serve.js
    participant OS as Android

    VM->>UC: check(server)
    UC->>Srv: GET /api/android/version
    Srv-->>UC: versionCode, apk, sha256, size
    UC-->>VM: UpdateInfo
    alt versionCode больше текущего
        VM->>UC: download(cacheDir, server, info)
        UC->>Srv: GET /android/podhod.apk
        Srv-->>UC: APK
        UC->>UC: проверить SHA-256
        UC-->>VM: File
        VM->>UC: install(file)
        UC->>OS: ACTION_VIEW через FileProvider
        OS-->>OS: системный установщик
    else версия актуальна
        UC-->>VM: обновление не нужно
    end
```

## 7. Варианты использования

```mermaid
flowchart LR
    U((Пользователь))
    subgraph Phone[Android-приложение]
        UC1([Начать и вести тренировку])
        UC2([Повторить прошлую тренировку])
        UC3([Смотреть историю и детали])
        UC4([Искать упражнения])
        UC5([Смотреть прогресс и 1ПМ])
        UC6([Вести вес и активности])
        UC7([Смотреть шаги за сегодня])
        UC8([Настроить отдых и расписание])
        UC9([Получить разбор тренера])
        UC10([Проверить и установить обновление])
        UC11([Экспортировать и импортировать JSON])
        UC12([Смотреть журнал ошибок])
    end
    subgraph Server[Сервер]
        UC13([Выдать манифест OTA])
        UC14([Принять crash-лог])
        UC15([Передать сводку в LLM])
    end
    U --> UC1
    U --> UC2
    U --> UC3
    U --> UC4
    U --> UC5
    U --> UC6
    U --> UC7
    U --> UC8
    U --> UC9
    U --> UC10
    U --> UC11
    U --> UC12
    UC9 --> UC15
    UC10 --> UC13
    UC12 --> UC14
```

Это карта вариантов использования, а не строгая UML-диаграмма: Mermaid не имеет отдельного типа use-case diagram, поэтому применена блок-схема с актором и вариантами.

## 8. Границы ответственности

| Класс | Не должен делать |
|---|---|
| `MainActivity` | Считать статистику, писать в Room, разбирать JSON |
| Экраны Compose | Ходить в сеть или DAO напрямую |
| `AppViewModel` | Содержать SQL и форматирование HTTP |
| `PodhodRepository` | Показывать сообщения пользователю |
| `PodhodDao` | Содержать бизнес-правила и форматирование |
| `StepsMath` | Работать с UI и Room |
| `CoachClient` | Формировать сводку из тренировок |
| `UpdateClient` | Решать, показывать ли баннер обновления |
| `serve.js` | Хранить пользовательские тренировки |
