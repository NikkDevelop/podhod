# Аудит по внешним ресурсам, «Подход» 0.9.3

Дата: 8 декабря 2026. Проверял: вручную. Сканер Sunfire Review не отвечал,
поэтому методики применялись вручную, сторонний код не запускался.

## Оценка: 86 / 100

| Категория | Вес | Оценка |
|---|---:|---:|
| Android-клиент | 30% | 92 |
| Токен тренера | 25% | 95 |
| Ключи | 20% | 65 |
| Канал обновлений | 15% | 84 |
| Сервер приложения | 10% | 90 |

Потолок держат ключи: BitLocker выключен, `keystore.properties` и CA-ключ
лежат на том же диске. Всё остальное по этому контуру закрыто хорошо.

## Какие ресурсы чем оказались

| Ресурс | Тип | Что взято | Вердикт |
|---|---|---|---|
| cloudflare/security-audit-skill | настоящий скил | фазы, mobile/IPC, AI/LLM, supply chain, API | сильный, применимый, без запуска кода |
| Anthropic-Cybersecurity-Skills | 818 скилов | mobile pentest, storage, intents, API auth, LLM guardrails | применимо, но скрипты не запускал |
| agent-audit | CLI-инструмент | 66 правил OWASP Agentic Top 10, идея secret scan | для нашего ИИ-тренера почти не применим: нет tools |
| LLM mobile pentest platform | платформа | 10 фаз, OWASP Mobile Top 10, API Top 10, CWE | использованы фазы 1-6 и 9, Frida/RAG не запускались |
| HackTricks | вики | Android: exported, backup, FileProvider, tapjacking, pinning | подтвердил проверки, новых дыр нет |
| awesome-ai-agents-security | список ссылок | категории угроз AI-агентов | у нас нет tool-calling, риск низкий |

Из шести ресурсов скилами являются только Cloudflare и Anthropic.
Остальные - инструмент, платформа, вики и список. Их код и скрипты
не запускались, только читались инструкции и чек-листы.

## Что нашли и исправили

### 1. Настоящий токен в тестовом коде (средний)

В `TokenSecurityTest.kt` в качестве примера был вставлен реальный
токен тренера. Он попадал в исходники и в собранный androidTest APK,
хотя в release APK не входил.

Исправлено: тест переведён на `test-token-0123456789abcdef`.
Старый токен отозван: запрос с ним теперь даёт 401, новый токен - 200.
Сам токен в отчёте и в чате больше не приводится, он лежит в
`podhod/.coach-token`.

### 2. `allowBackup=true` и база в бэкапе (средний)

Anthropic storage skill и HackTricks прямо считают `allowBackup=true`
проблемой, если в правилах бэкапа есть база или настройки. У нас токен
исключался, но база тренировок и вес попадали в облачную копию и adb backup.

Исправлено: `android:allowBackup="false"`. Проверено на телефоне:
в флагах пакета больше нет `ALLOW_BACKUP`.

### 3. Автобэкап во внешнюю папку (низкий)

`AutoBackup` писал JSON в `Android/data/.../files/backups`, то есть
в общую внешнюю область. На Android 11+ она ограничена, но файловые
менеджеры и root её читают.

Исправлено: бэкапы пишутся во внутреннюю `filesDir/backups`, доступную
только приложению. Ручной экспорт через SAF остался.

### 4. Fail-open при сбое Keystore (низкий)

Если Android Keystore не срабатывал, `CoachStore` сохранял токен
открытым текстом. Теперь при ошибке шифрования токен не сохраняется
и вводится заново. Это fail closed.

### 5. Остаточные низкие риски

- Нет `FLAG_SECURE` и фильтра касаний при перекрытии окна: возможен
  tapjacking и скриншот экрана с настройками. Для личного приложения
  терпимо, но можно добавить.
- Нет проверки root и tamper: MASVS-RESILIENCE не закрыт. Для sideload-приложения
  без Play Protect это ожидаемо.
- База Room не шифруется. Защищает песочница Android, при root данные читаемы.
- Токен один на все устройства, без срока и отзыва. Ротация ручная,
  сейчас старый токен уже отозван.
- `keystore.properties` и CA-ключ лежат на незашифрованном диске.

## OWASP Mobile Top 10

| Пункт | Статус |
|---|---|
| M1 Improper Platform Usage | ок: exported только launcher и boot receiver, provider и service закрыты |
| M2 Insecure Data Storage | ок: токен в Keystore, backup off, бэкапы внутри; база без шифрования |
| M3 Insecure Communication | ок: TLS 1.3, пиннинг CA, cleartext off |
| M4 Insecure Authentication | частично: токен 144 бита, но общий и без срока |
| M5 Insufficient Cryptography | ок: AES-256-GCM, RSA-4096, SHA-256 |
| M6 Insecure Authorization | ок: API за токеном, объектов других пользователей нет |
| M7 Client Code Quality | ок: Kotlin/Compose, без JNI и рефлексии |
| M8 Code Tampering | частично: подпись и non-debuggable, но без anti-tamper |
| M9 Reverse Engineering | частично: R8 выключен, но секретов в APK нет |
| M10 Extraneous Functionality | ок: debug-сборки и тестовых экранов в release нет |

## OWASP API Top 10

| Пункт | Статус |
|---|---|
| API1 BOLA | не применимо: один пользователь, нет объектов по ID |
| API2 Broken Authentication | частично: статический bearer, 144 бита, без срока |
| API3 Mass Assignment | низкий: summary уходит в модель как есть |
| API4 Resource Consumption | ок: 12/5 мин на тренера, 60/час на краши, тело 200 КБ |
| API7 SSRF | ок: сервер не ходит по URL клиента, APK только same-origin |
| API8 Misconfiguration | ок: TLS, HSTS, без wildcard CORS |

## Проверки на устройстве

- `run-as dev.nikk.podhod` -> `package not debuggable`.
- `am startservice .notify.StepsService` -> `Requires permission not exported`.
- `content query content://dev.nikk.podhod.files/` -> `SecurityException`,
  provider не exported.
- В флагах пакета нет `ALLOW_BACKUP`.
- В logcat нет токена, `Bearer` и старых символов токена.
- APK 0.9.3: versionCode 12, release-подпись, хеш на сервере совпадает.
- Старый токен 401, новый 200, `/tls/server.key` 404, `/%zz` 400, HSTS есть.
- 4 инструментальных теста шифрования и миграции токена прошли ранее
  на телефоне и эмуляторе.

## Ограничения

- MobSF, Frida, Objection, jadx и динамический перехват трафика не запускались.
- Платформа LLM mobile pentest не разворачивалась: для её фаз 7-8 нужны
  Docker, Ollama и rooted-устройство.
- Оценка ручная, не сертификация. 100 не достигается, пока ключи лежат
  на незашифрованном ноутбуке.
