# CRM KMP

Мини-CRM для отдела продаж на **Kotlin Multiplatform + Compose Multiplatform**:
одна общая логика и один UI работают на **Android**, **Windows** и **Linux**.

Старт — с нуля: 0 контактов, 0 сделок, 0 задач. Демо-набор (6 контактов, 7 сделок,
5 задач) загружается кнопкой и очищается с подтверждением. Состояние сохраняется между
запусками: Android — `SharedPreferences("crm_kmp")`, Desktop — `~/.crm-kmp/crm.state.v1`
(JSON, версия схемы `1`; повреждённые данные игнорируются).

## Что умеет

- **Обзор**: метрики (контакты, открытые сделки, сумма в работе, выиграно, конверсия,
  задачи и просрочки), распределение сделок по этапам, последние сделки и ближайшие задачи;
- **Контакты**: имя, компания, должность, email, телефон; поиск по всем полям;
  удаление с отвязкой сделок и задач;
- **Сделки**: название, сумма, комментарий, привязка к контакту; стадии
  `Новая → Переговоры → Предложение → Успех / Провал`; переключение этапа чипами
  и кнопками «Назад / Вперёд»;
- **Задачи**: название, срок `ГГГГ-ММ-ДД`, контакт, отметка «выполнено», фильтр
  «Все / Открытые / Выполненные», подсветка просроченных;
- валидация форм: обязательные поля, длины, email, сумма `> 0`, корректная дата;
- тёмная «космическая» палитра портфолио, белые кнопки без градиентов;
- общая доменная логика (`CrmState`, метрики, фильтры, формат денег/дат, демо) в `commonMain`;
- `expect/actual`: `platformName()`, `todayIso()` и `LocalStore` для Android/Desktop.

## Платформы и запуск

Нужен JDK 17+ (проверено на JDK 21). Для Android — Android SDK с платформой 37.

```bash
# desktop: окно приложения (Linux / Windows / macOS)
./gradlew :composeApp:run

# тесты общей логики на JVM
./gradlew :composeApp:desktopTest

# Android debug APK
./gradlew :composeApp:assembleDebug
# → composeApp/build/outputs/apk/debug/composeApp-debug.apk

# Linux: app-image с рантаймом и .deb-пакет
./gradlew :composeApp:createDistributable :composeApp:packageDeb
# → composeApp/build/compose/binaries/main/app/CRM/bin/CRM
# → composeApp/build/compose/binaries/main/deb/crm_1.0.0_amd64.deb
```

Windows (PowerShell, JDK 21):

```powershell
.\gradlew.bat :composeApp:desktopTest :composeApp:createDistributable
Compress-Archive -Path composeApp\build\compose\binaries\main\app\CRM\* `
  -DestinationPath composeApp\build\compose\binaries\main\CRM-windows-x64.zip
```

Готовый `CRM.exe` запускается без установленного JDK: рантайм лежит рядом в `runtime/`.

> Windows-сборка на локальной Linux-машине не проверялась: её собирает Windows-джоба
> GitHub Actions. Локально проверены `desktopTest`, Android APK, Linux app-image и `.deb`.

## Структура

```
composeApp/
├── build.gradle.kts
└── src/
    ├── commonMain/kotlin/com/fpvboy/crm/
    │   ├── Crm.kt          # модели, CrmState, метрики, фильтры, демо, CrmStore
    │   ├── App.kt          # Compose UI: обзор / контакты / сделки / задачи
    │   └── Platform.kt     # expect platformName / todayIso / LocalStore
    ├── commonTest/kotlin/com/fpvboy/crm/CrmTest.kt   # 10 тестов
    ├── androidMain/        # MainActivity, AndroidManifest, actual (SharedPreferences)
    └── desktopMain/        # Main.kt (Window), actual (файлы в ~/.crm-kmp)
```

## Как устроено

- `CrmState` — неизменяемое состояние: контакты, сделки, задачи, `isDemo`, `nextId`.
  Методы `addContact`, `addDeal`, `addTask` валидируют ввод и возвращают новое состояние
  (при ошибке бросают `IllegalArgumentException` с понятным текстом).
- Удаление контакта не удаляет его сделки и задачи, а обнуляет ссылку `contactId`.
- Метрики (`computeMetrics`) и сводки по этапам (`stageSummaries`) считаются из списка
  сделок; конверсия — доля успешных среди закрытых (успех + провал).
- `CrmStore` сериализует состояние через `kotlinx.serialization` в `LocalStore`;
  при ошибке чтения/декодирования возвращается пустой `CrmState`.
- UI вызывает только методы состояния; Android и Desktop отличаются лишь точкой входа
  (`MainActivity` / `Main.kt`) и реализацией `LocalStore`.

### AGP 9 и KMP

В `gradle.properties` включены `android.builtInKotlin=false` и `android.newDsl=false`:
это временный обход несовместимости AGP 9 с `org.jetbrains.kotlin.multiplatform` для
`com.android.application`. Когда приложение переедет на модуль-библиотеку с
`com.android.kotlin.multiplatform.library`, обход можно убрать.

## CI

`.github/workflows/ci.yml` на каждый push и pull request:

- **linux** — `desktopTest`, `assembleDebug`, `packageDeb`; артефакты APK и `.deb`;
- **windows** — `desktopTest`, `createDistributable`; артефакт `CRM-windows-x64.zip` с `CRM.exe`.

## Ограничения

- Нет редактирования существующих записей — только добавление, смена этапа/статуса и удаление.
- Нет синхронизации между устройствами и экспорта данных.
- Нет подписи release-APK: собирается debug-вариант.
