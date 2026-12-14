# База данных

Локальная база: Room поверх SQLite, файл `podhod.db`, текущая версия схемы **3**. Схемы лежат в [`app/schemas/dev.nikk.podhod.data.AppDatabase`](../podhod-android/app/schemas/dev.nikk.podhod.data.AppDatabase).

## 1. ER-диаграмма

```mermaid
erDiagram
    EXERCISES {
        TEXT id PK
        TEXT name
        TEXT grp
        TEXT alt
        INTEGER custom
    }
    SESSIONS {
        TEXT id PK
        TEXT date
        TEXT started_at
        TEXT ended_at
        INTEGER duration_ms
        INTEGER timer_accum
        INTEGER timer_since
        TEXT note
        TEXT template
    }
    SESSION_ITEMS {
        TEXT session_id PK
        INTEGER pos PK
        TEXT ex_id
        TEXT name
        TEXT grp
        INTEGER done
        TEXT fb_failure
        INTEGER fb_soreness
        INTEGER fb_pain
        TEXT fb_note
    }
    ITEM_SETS {
        TEXT session_id PK
        INTEGER item_pos PK
        INTEGER pos PK
        TEXT w
        TEXT r
        INTEGER done
    }
    TEMPLATES {
        TEXT id PK
        TEXT name
        INTEGER pos
    }
    TEMPLATE_ITEMS {
        TEXT template_id PK
        INTEGER pos PK
        TEXT ex_id
        INTEGER set_count
    }
    SCHEDULE {
        INTEGER dow PK
        INTEGER enabled
        TEXT from_time
        TEXT to_time
        TEXT title
    }
    WEIGHTS {
        TEXT id PK
        TEXT date
        REAL kg
    }
    ACTIVITIES {
        TEXT id PK
        TEXT date
        TEXT kind
        INTEGER minutes
        INTEGER steps
        REAL km
        TEXT note
    }
    STEP_DAYS {
        TEXT date PK
        INTEGER steps
        INTEGER updated_at
    }

    EXERCISES ||--o{ SESSION_ITEMS : "ex_id"
    SESSIONS ||--o{ SESSION_ITEMS : "session_id"
    SESSION_ITEMS ||--o{ ITEM_SETS : "session_id + item_pos"
    EXERCISES ||--o{ TEMPLATE_ITEMS : "ex_id"
    TEMPLATES ||--o{ TEMPLATE_ITEMS : "template_id"
```

`SCHEDULE`, `WEIGHTS`, `ACTIVITIES` и `STEP_DAYS` не связаны внешними ключами с тренировками. Это независимые дневники.

## 2. Таблицы

### `exercises`

Справочник упражнений. Заполняется из `SeedData` при первом запуске, пользователь может добавить своё.

| Поле | Тип | Ограничения | Смысл |
|---|---|---|---|
| `id` | TEXT | PK | Стабильный идентификатор |
| `name` | TEXT | NOT NULL | Название |
| `grp` | TEXT | NOT NULL | Группа мышц |
| `alt` | TEXT | NOT NULL | Альтернативные названия для поиска |
| `custom` | INTEGER | NOT NULL | 1 для пользовательского упражнения |

### `sessions`

Одна тренировка.

| Поле | Тип | Ограничения | Смысл |
|---|---|---|---|
| `id` | TEXT | PK | Идентификатор |
| `date` | TEXT | NOT NULL, индекс | Дата в ISO `YYYY-MM-DD` |
| `started_at` | TEXT | NOT NULL | Время старта в ISO |
| `ended_at` | TEXT | NULL | Время завершения |
| `duration_ms` | INTEGER | NULL | Зафиксированная длительность |
| `timer_accum` | INTEGER | NOT NULL | Накопленное время таймера |
| `timer_since` | INTEGER | NULL | Момент запуска текущего отрезка |
| `note` | TEXT | NOT NULL | Заметка |
| `template` | TEXT | NOT NULL | Название шаблона |

Индекс `index_sessions_date` ускоряет историю и статистику.

### `session_items`

Упражнение внутри тренировки. Первичный ключ составной: `session_id + pos`.

| Поле | Тип | Ограничения | Смысл |
|---|---|---|---|
| `session_id` | TEXT | PK, часть ключа | Ссылка на `sessions.id` |
| `pos` | INTEGER | PK, часть ключа | Порядок в тренировке |
| `ex_id` | TEXT | NOT NULL | Ссылка на `exercises.id` |
| `name` | TEXT | NOT NULL | Копия названия на момент тренировки |
| `grp` | TEXT | NOT NULL | Копия группы |
| `done` | INTEGER | NOT NULL | Признак выполнения |
| `fb_failure` | TEXT | NULL | `yes`, `almost`, `no` |
| `fb_soreness` | INTEGER | NULL | Оценка 1-5 |
| `fb_pain` | INTEGER | NULL | Была ли боль |
| `fb_note` | TEXT | NULL | Короткая заметка |

### `item_sets`

Подходы. Первичный ключ: `session_id + item_pos + pos`.

| Поле | Тип | Ограничения | Смысл |
|---|---|---|---|
| `session_id` | TEXT | PK, часть ключа | Ссылка на тренировку |
| `item_pos` | INTEGER | PK, часть ключа | Позиция упражнения |
| `pos` | INTEGER | PK, часть ключа | Номер подхода |
| `w` | TEXT | NOT NULL | Вес как введён пользователем |
| `r` | TEXT | NOT NULL | Повторы как введены |
| `done` | INTEGER | NOT NULL | Подход выполнен |

Вес и повторы хранятся строками, чтобы не терять ввод и формат. Числа разбираются через `parseNum`.

### `templates` и `template_items`

Шаблоны тренировок.

- `templates`: `id`, `name`, `pos`.
- `template_items`: `template_id + pos` - ключ, `ex_id`, `set_count`.

### `schedule`

План на день недели.

| Поле | Тип | Смысл |
|---|---|---|
| `dow` | INTEGER PK | 1 - понедельник, 7 - воскресенье |
| `enabled` | INTEGER | День активен |
| `from_time`, `to_time` | TEXT | Время в `HH:mm` |
| `title` | TEXT | Название плана |

### `weights`

| Поле | Тип | Смысл |
|---|---|---|
| `id` | TEXT PK | Идентификатор |
| `date` | TEXT | Дата ISO |
| `kg` | REAL | Вес |

Репозиторий хранит одну запись на дату: `saveWeight` ищет существующую строку и обновляет её.

### `activities`

Повседневная активность. Запись «Ходьба» с заметкой `с шагомера` создаётся автоматически.

| Поле | Тип | Смысл |
|---|---|---|
| `id` | TEXT PK | Идентификатор |
| `date` | TEXT | Дата ISO |
| `kind` | TEXT | Вид активности |
| `minutes` | INTEGER | Минуты |
| `steps` | INTEGER | Шаги |
| `km` | REAL | Километры |
| `note` | TEXT | Заметка, у шагомера - `с шагомера` |

Одна автоматическая запись на дату. Повторный вызов обновляет шаги, а не создаёт дубль.

### `step_days`

Дневная история шагов для будущей статистики.

| Поле | Тип | Смысл |
|---|---|---|
| `date` | TEXT PK | Дата ISO, одна строка на день |
| `steps` | INTEGER | Шагов за день |
| `updated_at` | INTEGER | Время последней записи, epoch millis |

Значение только растёт в пределах дня. Это защищает день от обнуления после перезагрузки телефона.

## 3. Логические связи и правила

В Room не объявлены `foreignKeys`, поэтому SQLite не запрещает удалить упражнение, на которое ссылается тренировка. Целостность поддерживается кодом:

- `PodhodDao.removeSession()` в одной транзакции удаляет подходы, упражнения тренировки и саму тренировку.
- `saveSession()` сначала удаляет старые `item_sets` и `session_items`, затем пишет новые.
- `template_items` заменяются вместе с шаблоном.
- `weights` и `activities` удаляются по своим идентификаторам.
- `step_days` не участвует в импорте старых бэкапов и не очищается при восстановлении.

Названия упражнений и групп копируются в `session_items`, чтобы история не менялась при переименовании справочника.

## 4. Версии и миграции

| Версия | Изменение | Миграция |
|---|---|---|
| 1 | Базовая схема | - |
| 2 | Индекс `index_sessions_date` | `MIGRATION_1_2` |
| 3 | Таблица `step_days` | `MIGRATION_2_3` |

Миграция 2 → 3:

```sql
CREATE TABLE IF NOT EXISTS step_days (
  date TEXT NOT NULL,
  steps INTEGER NOT NULL,
  updated_at INTEGER NOT NULL,
  PRIMARY KEY(date)
);
```

Проверка миграции: `MigrationTest` создаёт базу версии 2, добавляет тренировку, применяет миграцию и проверяет сохранность данных и новую таблицу.

## 5. Примеры запросов для будущей статистики

Шаги за месяц:

```sql
SELECT substr(date, 1, 7) AS month, SUM(steps) AS total
FROM step_days
GROUP BY month
ORDER BY month DESC;
```

Шаги за год:

```sql
SELECT substr(date, 1, 4) AS year, SUM(steps) AS total
FROM step_days
GROUP BY year
ORDER BY year DESC;
```

Всего шагов:

```sql
SELECT COALESCE(SUM(steps), 0) FROM step_days;
```

Активности за 30 дней:

```sql
SELECT date, kind, steps, km
FROM activities
WHERE date >= date('now', '-30 day')
ORDER BY date DESC;
```

## 6. Резервное копирование

- `JsonBackup` экспортирует тренировки, упражнения, шаблоны, расписание, вес, активности и настройки.
- `AutoBackup` пишет JSON во внутреннюю папку `filesDir/backups`, хранит 7 файлов.
- `allowBackup=false`, поэтому системный Android-бэкап базы отключён.
- `step_days` в текущий JSON-экспорт не входит. Для полной копии шагов нужна отдельная доработка экспорта или копия базы.
