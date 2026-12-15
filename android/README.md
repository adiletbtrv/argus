# Argus Android Application

> Мобильный голосовой навигатор Eyes-Free (адаптация WeWALK Smart Cane 2) и ассистент компьютерного зрения для незрячих и слабовидящих пользователей на базе Jetpack Compose, HeiGIT / OpenRouteService, CameraX, LiteRT и ML Kit.

[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?style=flat&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-3DDC84?style=flat&logo=android&logoColor=white)](https://developer.android.com/)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202026.02.01-4285F4?style=flat&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![LiteRT](https://img.shields.io/badge/LiteRT-1.4.2-00796B?style=flat&logo=google&logoColor=white)](https://developers.google.com/edge/litert/android)
[![ML Kit](https://img.shields.io/badge/ML%20Kit-Image%20Labeling-FBBC04?style=flat&logo=google&logoColor=white)](https://developers.google.com/ml-kit)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg?style=flat)](../LICENSE)

---

Android-приложение системы **Argus** объединяет одностороннюю телеметрию умной трости (Bluetooth Classic SPP) с голосовым навигатором **Eyes-Free** (`AudioPriorityRouter`, HeiGIT / OpenRouteService `RouteEngine`, живой GPS `LocationTracker`, локальный `IndoorDemoController`, виртуальная трость `MockCaneSource`) и локальным компьютерным зрением по запросу (`OnDemandVisionCapture` + `DescribeSceneUseCase` `"Что передо мной?"` на 23 навигационных классах COCO + ML Kit).

Весь анализ изображений (`EfficientDet-Lite2` int8 и ML Kit) выполняется **100% локально на устройстве** - видеокадры никогда не передаются в сеть. Интернет-соединение (`INTERNET`) используется только для текстового геокодирования и построения пешего маршрута через единый HeiGIT API при заданном `ORS_API_KEY` (для офлайн-показа есть отдельный демо-маршрут). Приложение входит в состав общего репозитория [Argus](../README.md) и может работать как в паре с аппаратной тростью, так и автономно в эмуляторе AVD.

---


## Язык подсказок и проверка без выхода на улицу

Откройте "Голос" - "Кыргызча". Интерфейс, подсказки и запрос диктовки адреса меняются вместе. В "Үн" выберите "Назгүл" или "Азамат", темп и "Угуп көрүү". Оба голоса распаковываются из APK в закрытое хранилище при первом запуске. Отдельное приложение и сеть для синтеза не нужны. Для русского языка в APK есть голос "Анна". Откройте "Голос", выберите "Русский" и нажмите "Прослушать". Установленные офлайн-голоса Android можно выбрать отдельно. Системные настройки TalkBack сохраняются.

Диктовка использует системный SpeechRecognizer, который может обращаться к сети. Проверьте разрешение микрофона, поддержку ky-KG и отказ от доступа. Перед поиском подтвердите или исправьте адрес. Если распознавание недоступно, введите адрес вручную.

Внутренняя сборка для проверки. До публикации проверьте лицензии данных и нативного движка, соберите JNI с поддержкой страниц 16 КБ, проверьте чистую установку на ARM, TalkBack и прерывание маршрута на реальной трости. См. app/src/main/assets/rhvoice/NOTICE.txt.

- Включите демо-маршрут. Прослушайте пять шагов и повторите один из них. На активном шаге переведите имитацию трости с 90 на 45 см. Фраза "Токтоңуз!" должна прервать маршрут, одновременно проверьте вибрацию. Отключите имитацию перед проверкой настоящей трости.
- В "Обзоре маршрута" укажите два разных адреса. Нужны интернет и ключ ORS. Для озвучки используются [коды маневров ORS](https://giscience.github.io/openrouteservice/api-reference/endpoints/directions/instruction-types), название дороги, расстояние и направление старта. Для неизвестного кода сохраняется исходная инструкция. Ведение при обзоре не запускается.
- Убедитесь, что смена языка не сдвигает текущий шаг. Проверьте сохранение языка после перезапуска. Проверьте названия Чүй, Ала-Тоо и Өрүк с носителем кыргызского языка.
- Включите TalkBack, увеличьте системный шрифт до 200%, пройдите экран свайпами в обеих ориентациях. Проверьте ввод без микрофона, повтор, остановку, отказ в доступе к камере и возврат из настроек. Проверяйте речь и доступность на устройстве перед полевым тестом.

## Содержание

- [Статус проекта](#статус-проекта)
- [Возможности](#возможности)
- [Требования к окружению](#требования-к-окружению)
- [Установка и запуск](#установка-и-запуск)
  - [Android Studio](#android-studio)
  - [Настройка ключа OpenRouteService](#настройка-ключа-openrouteservice)
  - [Командная строка](#командная-строка)
  - [Сборка Release APK](#сборка-release-apk)
- [Использование и голосовой интерфейс Eyes-Free](#использование-и-голосовой-интерфейс-eyes-free)
- [Как это работает](#как-это-работает)
  - [Конвейер Eyes-Free и AudioPriorityRouter](#конвейер-eyes-free-и-audiopriorityrouter)
  - [Пространственные зоны и оценка дистанции](#пространственные-зоны-и-оценка-дистанции)
  - [Классификация опасностей и дедупликация речи](#классификация-опасностей-и-дедупликация-речи)
- [Архитектура](#архитектура)
  - [Структура каталогов](#структура-каталогов)
  - [Стек технологий](#стек-технологий)
- [Разрешения Android](#разрешения-android)
- [Конфиденциальность и безопасность](#конфиденциальность-и-безопасность)
- [Тестирование](#тестирование)
- [Планы развития](#планы-развития)
- [Полезные ссылки](#полезные-ссылки)
- [Лицензия](#лицензия)

---

## Статус проекта

Текущая стадия: локальная сборка для стенда (**версия 1.0, versionCode 1**, **203 модульных JVM-теста в 30 наборовх** + 15 инструментальных тестов).

| Функция | Реализация | Состояние |
|:---|:---|:---:|
| **Трехуровневый аудиороутер (`AudioPriorityRouter`)** | `P1_CRITICAL` (сонар `< 60 см` -> `QUEUE_FLUSH` `"Стоп, препятствие X см"`, кулдаун `1500 мс` через `HapticCooldownGate`), `P2_NAVIGATION` (подсказки маршрута), `P3_ON_DEMAND` (`"Что передо мной?"` и статус BT, не перебивает P1/P2) | Реализовано, покрыто тестами |
| **Пешая навигация HeiGIT / OpenRouteService (`RouteEngine`, `OpenRouteServiceClient`, `LocationTracker`)** | `GET https://api.heigit.org/pelias/v1/search` (`Authorization` header, фокус Бишкек `42.8746, 74.5698`, `boundary.country=KG`), `POST https://api.heigit.org/openrouteservice/v2/directions/foot-walking/geojson` (`language="ru"`), живой GPS через `LocationManager`, переключение шага по `Haversine < 15 м` | Реализовано, покрыто тестами |
| **Локальный демо-маршрут и виртуальная трость** | `IndoorDemoController` (маршрут по Бишкеку / Ала-Тоо для защиты без GPS с живым P1 сонаром) и `MockCaneSource` (`5..200 см` + `LEFT`/`CENTER`/`RIGHT` для AVD) | Реализовано, покрыто тестами |
| **Главный экран `EyesFreeScreen` и адаптивный `EyesFreeLayout`** | Палитра Argus Digital Twin, режимы `COMPACT_PORTRAIT`, `STANDARD_PORTRAIT`, `LANDSCAPE_TWO_PANE` и `TABLET_WIDE`, edge-to-edge отступы, состояния сонара и Bluetooth, `FLAG_KEEP_SCREEN_ON` | Реализовано, покрыто тестами |
| **Однокадровый захват (`OnDemandVisionCapture`, `DescribeSceneUseCase`)** | CameraX `ImageAnalysis` (`640x480`, `YUV_420_888`) привязывается строго на 1 кадр, защищен `runCatching` (включая `UnsatisfiedLinkError` на `x86_64` AVD), мгновенно освобождает камеру и `VisionAnalyzer` | Реализовано, покрыто тестами |
| **Детекция объектов (23 класса COCO), фильтры и трекинг** | LiteRT (`EfficientDet-Lite2` int8, порог `0.45`, до 25 выходных кандидатов) + `ObstacleCatalog` (`dangerPriority` `1..3`) + `BitmapAppearanceExtractor` + `PersonShadowFilter` + `ClothingAnimalDisambiguator` + `TemporalObjectTracker` | Реализовано, покрыто тестами |
| **Классификация окружения и Sensor Fusion** | Google ML Kit Image Labeling + `HazardClassifier` (лестницы с мебельной защитой, стены, двери) + 5-уровневый арбитраж (`EvaluateHazardsUseCase` + `EvaluateSensorFusionUseCase`) | Реализовано, покрыто тестами |
| **Озвучка TTS, Bluetooth SPP и виброотклик** | RHVoice (ru-RU, ky-KG) и Android TTS (ru-RU) + `SpeechCooldownPolicy` на `SystemClock::elapsedRealtime`, односторонний прием `HC-05`/`HC-06`/`ARGUS` (`AtomicReference` + `connectionGeneration`), двойной импульс `AndroidHapticFeedbackService` | Реализовано, покрыто тестами |

---

### Модель камеры

В APK входит `EfficientDet-Lite2` COCO int8 с входом RGB 448x448 и встроенным подавлением дублирующих рамок. Модель работает в LiteRT на CPU без загрузки при первом запуске. Из 80 классов COCO Argus использует существующий набор из 23 классов. ML Kit добавляет контекст сцены. Модель обучена на общих объектах COCO. Рамки и оценка уверенности не подтверждают, что проход безопасен.

- [Исходный файл Google](https://storage.googleapis.com/download.tensorflow.org/models/tflite/task_library/object_detection/android/lite-model_efficientdet_lite2_detection_metadata_1.tflite) и [карточка TensorFlow](https://www.kaggle.com/models/tensorflow/efficientdet/tfLite/lite2-detection-metadata/1).
- SHA-256 `6fd32c84ab1eb0f7e7f3a7a20a20d7df1530daa8378728f7c79571096286bd52`. Лицензия [Apache 2.0](app/src/main/assets/efficientdet_lite2_LICENSE.txt).
- Проверка в LiteRT CPU на Windows. На пустом кадре нет результатов с уверенностью от 0.45, а на [контрольном фото Coral](https://github.com/google-coral/test_data/blob/master/cat.bmp) найден класс `cat` с уверенностью 0.695. Это проверка формата и инференса. Она не измеряет качество на маршрутах и задержку на Android.
- JVM-тесты проверяют перенос координат рамки, фильтрацию ошибочных значений и порог уверенности. Android-тест запускает саму модель из установленного APK на пустом кадре.


## Возможности

- **Трехуровневая защита речевого канала (`AudioPriorityRouter`)**: критические сигналы сонара (`< 60 см`) мгновенно прерывают любую текущую фразу через `QUEUE_FLUSH` и вызывают тактильный виброотклик с защитой от дребезга (`1500 мс`), навигационные маневры идут в `P2_NAVIGATION`, а описания сцены и статусы в `P3_ON_DEMAND` никогда не перебивают P1 и P2.
- **Пешая маршрутизация HeiGIT / OpenRouteService + живой GPS + отдельное офлайн-демо**: диктовка адреса на русском или кыргызском языке (`VoiceRouteHelper`, `ru-RU` / `ky-KG` с безопасной инициализацией `SpeechRecognizer` и диалогом ручного ввода при недоступности распознавания), живые координаты через `LocationTracker` (`LocationManager`), геокодирование `api.heigit.org/pelias/v1/search` с заголовком `Authorization` и пошаговые маршруты `api.heigit.org/openrouteservice/v2/directions/foot-walking/geojson` с живой геопозицией и явным сообщением при сбое. Офлайн-демо запускается отдельной кнопкой.
- **Однокадровое описание сцены (`"Что передо мной?"`)**: по нажатию кнопки `OnDemandVisionCapture` захватывает один кадр `640x480`, прогоняет его через `VisionAnalyzer` и `DescribeSceneUseCase`, немедленно освобождает камеру и озвучивает краткую сводку (лестница/стена/дверь + до 2 приоритетных препятствий с зоной и дальностью). При недоступности камеры на эмуляторе `onOneShotCaptureFailed` чисто сбрасывает ожидание и сообщает `"Камера недоступна"` в `P3_ON_DEMAND`.
- **Виртуальная трость для AVD и демонстрации (`MockCaneSource` + `MockCaneDebugPanel`)**: встроенная отладочная панель позволяет переключать источник телеметрии на виртуальную трость, задавать дистанцию `5..200 см` и направление `LEFT`/`CENTER`/`RIGHT`, тестируя мгновенный перехват `P1_CRITICAL` без физического `HC-05`.
- **Курированный каталог 23 классов COCO (`ObstacleCatalog`) и антифлуд-фильтры**:
  - `dangerPriority = 3` (`6` классов): `person`, `car`, `bus`, `truck`, `motorcycle`, `bicycle`;
  - `dangerPriority = 2` (`14` классов): `dog`, `cat`, `chair`, `couch`, `bench`, `dining table`, `bed`, `potted plant`, `suitcase`, `backpack`, `fire hydrant`, `stop sign`, `traffic light`, `parking meter`;
  - `dangerPriority = 1` (`3` класса, не вызывают срочную тревогу и вибрацию): `handbag`, `umbrella`, `sports ball` (`isCompact = true`).
  - `BitmapAppearanceExtractor`, `PersonShadowFilter`, `ClothingAnimalDisambiguator` и `TemporalObjectTracker` отсекают тени, ложных животных на меховой одежде и однокадровый шум, сохраняя мгновенный пропуск уверенных (`>= 0.55`) и близких (`NEAR`) объектов.
- **Адаптивная верстка, TalkBack и удержание экрана**: `EyesFreeLayout` подстраивает компоновку под узкие смартфоны и крупный шрифт (`COMPACT_PORTRAIT`), стандартные смартфоны (`STANDARD_PORTRAIT`), ландшафт (`LANDSCAPE_TWO_PANE`) и планшеты (`TABLET_WIDE`); основные зоны от `112 dp`, кнопки от `48 dp`, `navigationBarsPadding()` + `imePadding()`, озвучка сонара в сантиметрах и удержание `FLAG_KEEP_SCREEN_ON`.

---

## Требования к окружению

| Компонент | Требование | Примечание |
|:---|:---|:---|
| **Android Studio** | Ladybug / Meerkat или новее | Поддержка Android Gradle Plugin 9.4.1 |
| **Android SDK** | Platform 37, Build-Tools 36.0.0 | Min SDK 26 (Android 8.0 Oreo), Target SDK 37 |
| **JDK** | Java 17 или Java 21 | Gradle daemon настроен на `toolchainVersion=21` (`gradle-daemon-jvm.properties`) |
| **Gradle** | 9.6.0 | Запускается через встроенный Gradle Wrapper (`./gradlew`) |
| **Устройство / AVD** | Android 8.0+ (смартфон или AVD) | Поддерживается автономная работа и тестирование в эмуляторе через `MockCaneSource` и `IndoorDemoController` |
| **Синтезатор речи** | Google TTS или аналогичный движок | Установленный русский голос или встроенный кыргызский |

---

## Установка и запуск

### Android Studio

1. Откройте каталог `android/` через меню **File -> Open**.
2. Дождитесь окончания синхронизации Gradle и загрузки зависимостей.
3. При необходимости настройте `ORS_API_KEY` в `android/local.properties` (см. раздел ниже).
4. Подключите реальное Android-устройство по USB или запустите эмулятор AVD, выберите модуль `app` и нажмите **Run** (`Shift + F10`).

### Настройка ключа OpenRouteService

Для онлайн-геокодирования (`https://api.heigit.org/pelias/v1/search`) и построения пеших маршрутов (`https://api.heigit.org/openrouteservice/v2/directions/foot-walking/geojson`) добавьте токен HeiGIT / OpenRouteService в локальный файл `android/local.properties` (файл исключен из Git, секрет не коммитится):

```properties
ORS_API_KEY=ваш_ключ_openrouteservice
```

Скрипт `android/app/build.gradle.kts` передает значение в `BuildConfig.ORS_API_KEY` (ключ отправляется строго в HTTP-заголовке `Authorization`, а не в query-параметре URL). Если геопозиция или маршрут недоступны, приложение показывает и озвучивает причину, которую удалось определить. Для репетиции без сети и GPS нажмите `Демо-маршрут`.

### Командная строка

Сборка Debug APK и установка на подключенное устройство:

```bash
# Перейдите в каталог проекта
cd android

# Linux / macOS:
./gradlew assembleDebug
./gradlew installDebug

# Windows (PowerShell / CMD):
.\gradlew.bat assembleDebug
.\gradlew.bat installDebug
```

Собранный установочный пакет формируется по пути:

```text
android/app/build/outputs/apk/debug/app-debug.apk
```

### Сборка Release APK

```bash
./gradlew assembleRelease
```

В конфигурации release активирована оптимизация R8 для библиотек `androidx.**`, `kotlin.**` и `kotlinx.**`, а также включены keep-правила для JNI-библиотек LiteRT (`rules.keep`). Для распространения APK подпишите файл вашим release-ключом в соответствии с [официальным руководством по подписи](https://developer.android.com/studio/publish/app-signing).

---

## Использование и голосовой интерфейс Eyes-Free

1. **Неблокирующий запуск и разрешения**: при старте приложение неблокирующе запрашивает разрешения `CAMERA`, `RECORD_AUDIO`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` и `BLUETOOTH_CONNECT` (Android 12+), удерживает экран активным (`FLAG_KEEP_SCREEN_ON`) и сразу открывает `EyesFreeScreen`.
2. **Телеметрия трости**: панель показывает дистанцию и наклон трости, статус Bluetooth или источник Mock. "Нет данных" означает, что достоверного пакета пока нет. "Нет эха" соответствует полученному `DIST:-1`. Для 1-59 см панель показывает значок предупреждения и надпись "Стоп, препятствие".
3. **"Маршрут голосом"** начинает диктовку адреса. Проверьте результат и подтвердите поиск. При недоступности распознавания или отказе в доступе к микрофону можно ввести адрес вручную. При наличии GPS (`LocationTracker`) маршрут строится от реального местоположения пользователя; во время маршрута эта зона показывает текущий шаг и инструкцию, а кнопка "Остановить маршрут" завершает навигацию.
4. **"Что передо мной?"** запрашивает описание одного кадра. Если доступ к камере запрещен, по нажатию приложение запрашивает разрешение или открывает настройки приложения.
5. **"Демо-маршрут"** запускает локальный маршрут по Бишкеку без GPS. "Следующий шаг демо" переключает инструкцию. В панели "Виртуальная трость" можно включить Mock и задать дистанцию 5-200 см и наклон независимо от маршрута.

### Таблица приоритетов AudioPriorityRouter

| Уровень | Источник | Голосовое поведение и тактильный отклик | Прерывание |
|:---:|:---|:---|:---:|
| **`P1_CRITICAL`** | Сонар трости `1-59 см` (физический HC-05 или `MockCaneSource`) | `"Стоп, препятствие X см"` + двойной виброимпульс (`HapticCooldownGate` `1500 мс`) | **`QUEUE_FLUSH` (перебивает P2 и P3)** |
| **`P2_NAVIGATION`** | Пошаговые инструкции `RouteEngine` (HeiGIT ORS / `IndoorDemoController`) | `"Маршрут до ..."` / текущий пеший маневр (`Haversine < 15 м`) | Нет (не перебивает P1) |
| **`P3_ON_DEMAND`** | `"Что передо мной?"` (`DescribeSceneUseCase`), ошибка камеры, статус BT / остановка маршрута | Краткая локализованная сводка сцены или статус | Нет (никогда не перебивает P1 и P2) |

> **Режим непрерывного мониторинга (`CameraPreviewView.kt`):** сохранен 5-уровневый арбитраж (`EvaluateHazardsUseCase` + `EvaluateSensorFusionUseCase`: сонар `< 35 см` / лестница -> боковой Sensor Fusion -> стена / `NEAR` с `dangerPriority >= 2` -> дверной проем -> `MEDIUM` / `dangerPriority == 1` коридор) и доменная политика `SpeechCooldownPolicy` (`sameTextCooldownMs = 4000L`, `globalCooldownMs = 2500L`, `urgentSameTextCooldownMs = 1500L` с `recentUrgentPhrases`).

---

## Как это работает

### Конвейер Eyes-Free и AudioPriorityRouter

```text
  [ BluetoothCaneClient (HC-05 SPP) ]     [ MockCaneSource (AVD / Demo) ]
                  │                                      │
                  └──────────────────┬───────────────────┘
                                     ▼ CaneTelemetry
                   ┌──────────────────────────────────────┐
  [ LocationTracker ] ────────────► │        MainViewModel (UDF)           │
  (LocationManager)                 ├──────────────────┬───────────────────┤
  [ VoiceRouteHelper (ru-RU / ky-KG) ]      │                  │ [ OnDemandVisionCapture ]
         │                          │                  │ (CameraX 640x480, 1 кадр)
         ▼                          │                  ▼
  [ OpenRouteServiceClient ]        │      [ VisionAnalyzer -> DescribeSceneUseCase ]
  api.heigit.org/pelias + directions│                  │
         │ (демо по кнопке     )   │                  │
         ▼                          │                  │
  [ RouteEngine (Haversine < 15м) ] │                  │
         │ P2_NAVIGATION            │ P1_CRITICAL      │ P3_ON_DEMAND
         └───────────────┬──────────┴─────────┬────────┘
                         ▼                    ▼
             ┌─────────────────────────────────────────────┐
             │      AudioPriorityRouter (P1 > P2 > P3)     │
             └───────────┬─────────────────────┬───────────┘
                         ▼                     ▼
              [ AndroidVoiceAlertService ] [ AndroidHapticFeedbackService ]
              (TTS ru-RU / ky-KG + Cooldown)       (HapticCooldownGate 1500 мс)
```

### Пространственные зоны и оценка дистанции

- **Горизонтальные зоны (`HorizontalZone`)**: вычисляются по горизонтальному центру рамки объекта (`centerX`):
  - `LEFT`: центр рамки левее 33% ширины кадра;
  - `CENTER`: центр рамки в диапазоне от 33% до 66% ширины кадра;
  - `RIGHT`: центр рамки правее 66% ширины кадра.
- **Категории дистанции (`DistanceCategory`)**: рассчитываются по доле площади кадра (`SpatialClassifier`):
  - Стандартный профиль (`isCompact = false`): `NEAR >= 28%`, `MEDIUM 12%-28%`, `FAR 6%-12%` (без озвучки), `< 6%` игнорируется;
  - Компактный профиль (`isCompact = true`, `sports ball`): `NEAR >= 14%`, `MEDIUM 5%-14%`, `FAR 2%-5%`, `< 2%` игнорируется;
  - Отфильтрованные объекты сортируются по `(dangerPriority desc, distanceCategory asc, confidence desc)`.

### Классификация опасностей и дедупликация речи

1. **Лестницы и защита от мебельной обивки**: метки `stair`, `step`, `tread` (`>= 0.65`) подтверждаются на двух кадрах подряд в окне `< 750 мс`. При мебельном контексте (`armrest >= 0.40` или `chair`/`couch`/`sofa`/`furniture >= 0.55` при `stairs < 0.72`) ложная лестница подавляется без речевого шума.
2. **Глухие стены и дверные проемы**: `wall` (`>= 0.65`) срабатывает только при `!hasPhysicalObjects`; `door` (`>= 0.55`) формирует `DoorAhead`.
3. **Временная стабилизация (`TemporalObjectTracker`)**: уверенные (`>= 0.55`) и близкие (`NEAR`) объекты проходят на 1-м кадре, а пограничные (`0.45..0.55`, не `NEAR`) подтверждаются на 2 кадрах в окне `<= 750 мс`.
4. **Разделение ролей TTS и TalkBack**: приоритетную речь ведет `AudioPriorityRouter` -> `AndroidVoiceAlertService`, а Compose-элементы размечены семантикой для навигации жестами TalkBack без перебивания TTS.

---

## Архитектура

Проект построен по принципам **Clean Architecture** и **UDF (Unidirectional Data Flow)** (подробные обоснования см. в [`docs/adr.md`](../docs/adr.md)):
- **UI-слой** (`ui/eyesfree/`, `ui/main/`, `ui/camera/`) подписывается на `StateFlow<MainUiState>`, управляет адаптивной версткой `EyesFreeLayout`, `LocationTracker`, `FLAG_KEEP_SCREEN_ON`, голосовым вводом `ru-RU` / `ky-KG`, однокадровым захватом CameraX и семантикой TalkBack.
- **Domain-слой** (`domain/`) не содержит ни одного импорта `android.*` и `androidx.*` (контролируется в CI скриптом `check_repo_standards.py`) и объединяет `AudioPriorityRouter`, `RouteEngine`, `IndoorDemoController`, `MockCaneSource`, `DescribeSceneUseCase`, `ObstacleCatalog`, `SpeechCooldownPolicy`, `HapticCooldownGate`, `EvaluateHazardsUseCase` и `EvaluateSensorFusionUseCase`.
- **Data-слой** (`data/`) инкапсулирует `OpenRouteServiceClient` (`api.heigit.org`), LiteRT / ML Kit, фильтры теней и одежды, односторонний клиент Bluetooth SPP, системный `TextToSpeech` и `Vibrator` / `VibratorManager`.

### Структура каталогов

```text
android/
├── app/
│   ├── build.gradle.kts                   # Конфигурация модуля app, BuildConfig.ORS_API_KEY, abiFilters
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml        # Разрешения INTERNET, RECORD_AUDIO, GPS, CAMERA, BT, VIBRATE
│       │   ├── assets/
│       │   │   └── efficientdet_lite2.tflite  # Модель детекции COCO (7.56 МБ, int8)
│       │   ├── java/com/project/argus/
│       │   │   ├── ArgusApplication.kt    # Сборка зависимостей (Router, ORS, Demo, MockCane, Vision)
│       │   │   ├── MainActivity.kt        # Compose-хост + удержание FLAG_KEEP_SCREEN_ON
│       │   │   ├── data/
│       │   │   │   ├── bluetooth/         # BluetoothCaneClient (односторонний SPP, поколения сокета)
│       │   │   │   ├── haptic/            # AndroidHapticFeedbackService (VibratorManager / VibrationEffect)
│       │   │   │   ├── navigation/        # OpenRouteServiceClient (api.heigit.org/pelias + directions)
│       │   │   │   ├── tts/               # AndroidVoiceAlertService (ru-RU / ky-KG TTS + SpeechCooldownPolicy)
│       │   │   │   └── vision/            # VisionAnalyzer, VisionResultProcessor, BitmapAppearanceExtractor,
│       │   │   │                          # PersonShadowFilter, ClothingAnimalDisambiguator,
│       │   │   │                          # TemporalObjectTracker, HazardClassifier, SpatialClassifier, LabelFormatter
│       │   │   ├── domain/
│       │   │   │   ├── audio/             # AudioPriority, AudioPriorityRouter (P1 > P2 > P3)
│       │   │   │   ├── bluetooth/         # CaneBluetoothClient, BluetoothConnectionStatus, MockCaneSource
│       │   │   │   ├── haptic/            # HapticFeedbackService, NoOpHapticFeedbackService, HapticCooldownGate
│       │   │   │   ├── model/             # CaneTelemetry, ObstacleCatalog, ObstacleTranslator, VisionResult
│       │   │   │   ├── navigation/        # NavigationModels, RouteEngine, IndoorDemoController
│       │   │   │   ├── tts/               # SpeechOutput, VoiceAlertService, SpeechLifecycle, SpeechCooldownPolicy
│       │   │   │   └── usecase/           # DescribeSceneUseCase, EvaluateHazardsUseCase, EvaluateSensorFusionUseCase
│       │   │   └── ui/
│       │   │       ├── eyesfree/          # EyesFreeScreen, EyesFreeLayout, SonarDisplay, LocationTracker,
│       │   │       │                      # MockCaneDebugPanel, VoiceRouteHelper, OnDemandVisionCapture
│       │   │       ├── camera/            # CameraPreviewView (режим мониторинга жюри) + CaneDistanceDisplay
│       │   │       ├── main/              # MainScreen, MainViewModel, MainUiState
│       │   │       │   └── components/    # HazardBadge, CameraPermissionView
│       │   │       └── theme/             # Color, Theme, Type (Material 3)
│       │   ├── keepRules/
│       │   │   └── rules.keep             # R8/ProGuard keep-правила для LiteRT и protobuf-lite
│       │   └── res/                       # Векторные иконки, строковые ресурсы, цвета, темы
│       ├── test/                          # 30 наборов модульных JVM-тестов (203 теста, JUnit 4 + Coroutines Test)
│       └── androidTest/                   # Инструментальные тесты Android (VisionIntegrationTest, EyesFreeScreenTest)
├── gradle/
│   ├── libs.versions.toml                 # Version Catalog: централизованные зависимости
│   ├── gradle-daemon-jvm.properties       # Конфигурация JVM daemon (toolchain 21)
│   └── wrapper/                           # Gradle Wrapper 9.6.0
├── build.gradle.kts                       # Корневой скрипт сборки
├── settings.gradle.kts                    # Настройки репозиториев (Google, MavenCentral)
└── gradle.properties                      # JVM-аргументы компилятора, configuration-cache
```

### Стек технологий

| Компонент | Версия | Описание |
|:---|:---|:---|
| **Kotlin** | `2.2.10` | Основной язык разработки приложения |
| **Android Gradle Plugin** | `9.4.1` | Система сборки Google Android |
| **Jetpack Compose BOM** | `2026.02.01` | Декларативный UI на базе Material Design 3 |
| **CameraX** | `1.4.1` | Однокадровый и потоковый захват кадров `YUV_420_888` |
| **LiteRT** | `1.4.2` | Локальный runtime детекции объектов COCO |
| **Google ML Kit Image Labeling** | `17.0.9` | Локальная классификация контекста окружения сцены |
| **KotlinX Coroutines** | `1.8.1` | Асинхронные потоки `StateFlow` и корутины |
| **AndroidX Lifecycle** | `2.11.0` | `ViewModel`, `lifecycle-runtime-compose` |

---

## Разрешения Android

| Разрешение | Назначение | Используется в текущей версии |
|:---|:---|:---:|
| `android.permission.INTERNET` | Запросы геокодирования и пешего маршрута HeiGIT / OpenRouteService (только текст и координаты) | **Да** (опционально, для живого маршрута) |
| `android.permission.RECORD_AUDIO` | Голосовой ввод адреса назначения (`ru-RU` через `SpeechRecognizer`) | **Да** (runtime, с ручным фолбэком) |
| `android.permission.ACCESS_FINE_LOCATION` | Точные GPS-координаты для `LocationTracker` и пошагового ведения `RouteEngine` (`Haversine < 15 м`, без `maxSdkVersion=30`) | **Да** (запрашивается в runtime) |
| `android.permission.ACCESS_COARSE_LOCATION` | Приблизительная геолокация и фокус геокодирования | **Да** (запрашивается в runtime) |
| `android.permission.BLUETOOTH_CONNECT` | Подключение к сопряженной трости по Bluetooth SPP (Android 12+) | **Да** (запрашивается в runtime) |
| `android.permission.CAMERA` | Однокадровый захват `"Что передо мной?"` и режим непрерывного зрения | **Да** (запрашивается в runtime) |
| `android.permission.VIBRATE` | Тактильный виброотклик смартфона при `P1` и срочных угрозах | **Да** (`AndroidHapticFeedbackService`) |
| `android.permission.BLUETOOTH_SCAN` | Декларация с флагом `neverForLocation` перед опциональным `cancelDiscovery()` | **Да** |
| `android.permission.BLUETOOTH` / `ADMIN` | Подключение к трости на Android 8.0-11 (`maxSdkVersion=30`) | **Да** (для API 26-30) |

> Видеокадры с камеры и телеметрия трости никогда не покидают устройство: нейросети работают 100% локально, а `INTERNET` задействуется исключительно для текстовых маршрутных запросов HeiGIT / OpenRouteService при настроенном `ORS_API_KEY`.

---

## Конфиденциальность и безопасность

- **100% On-Device Vision**: модели `EfficientDet-Lite2` и ML Kit исполняются локально на устройстве; изображения никогда не отправляются в сеть и не сохраняются на накопитель.
- **Строгий контроль ресурсов и секретов**: `OnDemandVisionCapture` закрывает `VisionAnalyzer`, `ImageAnalysis` и `cameraExecutor` сразу после 1 кадра или ошибки; ключ `ORS_API_KEY` хранится только в `android/local.properties` вне Git и передается только в заголовке `Authorization`.
- **Независимость контуров безопасности**: при закрытии приложения или разряде смартфона трость Argus продолжает автономную работу на базе собственного сонара, гироскопа, прямых LED на `D2`/`D3` и вибромотора в ручке.

---

## Тестирование

Все модульные тесты и компиляция инструментальных тестов автоматически выполняются в GitHub Actions на каждом Pull Request (`.github/workflows/android-ci.yml`).

### Запуск тестов

```bash
cd android

# Запуск всех модульных JVM-тестов, проверка androidTest и сборка APK:
./gradlew testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug

# Запуск инструментальных тестов на подключенном устройстве или эмуляторе:
./gradlew connectedDebugAndroidTest
```

### Состав тестового набора (203 модульных JVM-теста в 30 наборовх + 15 инструментальных)

| Тестовый класс | Тип | Кол-во | Что верифицируется |
|:---|:---:|:---:|:---|
| **`MainViewModelTest`** | Unit (JVM) | 30 | Разрешения, живой GPS (`onLocationUpdated`), `MockCaneSource` P1 `< 60 см`, прерывание P2/P3 сигналом `49 см`, переходы Bluetooth, ручной маршрут, `IndoorDemoController`, онлайн HeiGIT ORS и явное офлайн-демо, `onOneShotFrameAnalyzed`, `onOneShotCaptureFailed` и 5-уровневый Sensor Fusion. |
| **`VisionResultProcessorTest`** | Unit (JVM) | 18 | Курированный список 23 классов COCO, пороги `0.06/0.12/0.28` и `0.02/0.05/0.14`, сортировка угроз, мебельное подавление лестниц, `TemporalObjectTracker`, фильтрация теней и ложных животных на одежде. |
| **`EvaluateHazardsUseCaseTest`** | Unit (JVM) | 17 | Иерархия приоритетов, фильтр лестниц (2 кадра подряд в 750 мс), прямое чтение `DetectedObstacle.dangerPriority`, понижение `dangerPriority == 1` до несрочного уровня 5, приоритет `person` выше `chair`. |
| **`SpeechCooldownPolicyTest`** | Unit (JVM) | 11 | Потокобезопасные кулдауны TTS (`4000 мс` повтор, `2500 мс` общий, поключевые `1500 мс` в `recentUrgentPhrases` против `A->B->A` пинг-понга), откат часов и `reset()`. |
| **`AudioPriorityRouterTest`** | Unit (JVM) | 9 | Иерархия `P1 > P2 > P3`, точные пороги `49`/`50`/`59`/`60 см` с паузой `> 1500 мс`, прерывание P2 и P3 на `49 см` с виброоткликом, наследование часов дефолтным `HapticCooldownGate` и `reset()`. |
| **`OpenRouteServiceClientTest`** | Unit (JVM) | 9 | URL нового HeiGIT API (`api.heigit.org/pelias/v1/search` без `api_key` в query и `openrouteservice/v2/directions/foot-walking/geojson`), парсинг GeoJSON, проверка `NaN` и границ `lat/lon`, пустой ключ и ошибки JSON. |
| **`ObstacleCatalogTest`** | Unit (JVM) | 8 | Точный состав 23 навигационных классов COCO, отсечение бытового шума и `"door"`, градация `dangerPriority` `1..3`, профиль `isCompact` и русские переводы с алиасами. |
| **`TemporalObjectTrackerTest`** | Unit (JVM) | 8 | Мгновенный пропуск при `>= 0.55` или `NEAR`, подтверждение `0.45..0.55` на 2 кадрах в `<= 750 мс`, откат часов, ограничение памяти треков и `reset()`. |
| **`PersonShadowFilterTest`** | Unit (JVM) | 7 | Подавление прикрепленных и плоских темных монохромных теней при гарантированном сохранении уверенных пешеходов (`>= 0.78`) и людей в темной одежде с нормальным контрастом. |
| **`ClothingAnimalDisambiguatorTest`** | Unit (JVM) | 7 | Подавление ложных животных на меховой/шерстяной одежде при гарантированном сохранении уверенных животных (`>= 0.78`), подтвержденного контекста и собак вне торса. |
| **`EvaluateSensorFusionUseCaseTest`** | Unit (JVM) | 6 | Приоритет 1 сонара (`< 35 см`), приоритет 2 бокового Sensor Fusion (`LEFT`/`RIGHT`), отсечение устаревшей телеметрии (`>= 1000 мс`). |
| **`EyesFreeLayoutTest`** | Unit (JVM) | 5 | Адаптивные брейкпоинты `COMPACT_PORTRAIT`, `STANDARD_PORTRAIT`, `LANDSCAPE_TWO_PANE` и `TABLET_WIDE`, учет `fontScale >= 1.35` и минимальная высота главных кнопок `>= 112 dp`. |
| **`SonarDisplayTest`** | Unit (JVM) | 5 | Нет пакета, нет эха, точные границы `49`/`50`/`59`/`60 см`, скрытие старого показания при потере Bluetooth, восстановление при переподключении и независимость Mock от демо-маршрута. |
| **`RouteEngineTest`** | Unit (JVM) | 6 | Формула `Haversine`, запуск маршрута, переход к следующему шагу при `< 15 м`, озвучка финиша и остановка маршрута через `P2_NAVIGATION`. |
| **`BitmapAppearanceExtractorTest`** | Unit (JVM) | 5 | Pure-JVM 16x16 выборка яркости, дисперсии, градиента, цветности, отношения яркости к рамке и отсечение невалидных боксов. |
| **`CaneTelemetryTest`** | Unit (JVM) | 6 | Парсинг протокола `DIST:<см>,DIR:<курс>`, порог `isCriticalDistance` (`1..34 см`), отсутствие валидного эха и отклонение поврежденных пакетов. |
| **`CaneDistanceDisplayTest`** | Unit (JVM) | 5 | Граничные состояния карточки дистанции (`null`, `-1`, `0`, `1`, `34`, `35`, `50`, `51`, `120`), метка `"> 200 СМ"` и полные строки `contentDescription` для TalkBack. |
| **`IndoorDemoControllerTest`** | Unit (JVM) | 4 | Запуск локального маршрута по Бишкеку, ручной переход `nextStep()`, финиш и гарантированная отмена `autoAdvanceJob` при `stopDemo()`. |
| **`MockCaneSourceTest`** | Unit (JVM) | 4 | Подключение/отключение `DEMO_MODE`, обновление дистанции `5..200 см` и направления `LEFT`/`CENTER`/`RIGHT`. |
| **`DescribeSceneUseCaseTest`** | Unit (JVM) | 4 | Разные ответы при отсутствии изображения и отсутствии распознанных объектов в кадре, приоритет лестницы/стены/двери и ограничение до 2 наиболее опасных препятствий с зоной и дальностью. |
| **`HapticCooldownGateTest`** | Unit (JVM) | 4 | Первое срабатывание (включая `t = 0`), подавление повторов внутри окна `1500 мс`, восстановление при откате часов и `NoOpHapticFeedbackService`. |
| **`VisionBenchmarkMetricsTest`** | Unit (JVM) | 4 | Количественный бенчмарк скорости (`< 15 мс` извлечение, `< 10 мс` постобработка) и precision/recall/F1 симуляции для фильтров теней и одежды. |
| **`BluetoothCaneClientTest`** | Unit (JVM) | 2 | Регистронезависимый отбор сопряженных устройств (`HC-05`, `HC-06`, `ARGUS`) и отсечение посторонней гарнитуры. |
| **`ExampleUnitTest`** | Unit (JVM) | 1 | Базовая проверка окружения JUnit 4. |
| **`KyrgyzSpeechTextTest`** | Unit (JVM) | 4 | Подготовка кыргызской речи. |
| **`RussianSpeechTextTest`** | Unit (JVM) | 3 | Подготовка русской речи. |
| **`VoiceStreamTest`** | Unit (JVM) | 3 | Аудиопоток. |
| **`LiteRtDetectionDecoderTest`** | Unit (JVM) | 2 | Разбор результатов LiteRT. |
| **`PreviewWalkingRouteTest`** | Unit (JVM) | 3 | Обзор пешего маршрута. |
| **`VoiceRouteInputTest`** | Unit (JVM) | 3 | Голосовой ввод маршрута. |
| **`EmbeddedVoiceTest`** | Instrumented | 1 | Встроенные голоса. |
| **`VoiceDestinationReviewTest`** | Instrumented | 2 | Проверка места назначения. |
| **`VisionIntegrationTest`** | Instrumented | 5 | Инициализация `AndroidVoiceAlertService` и `VisionAnalyzer` с реальным `Context`, сквозная связка COCO + `DoorAhead`, компактный `sports ball` и подавление ложных ступеней на мебели. |
| **`EyesFreeScreenTest`** | Instrumented | 6 | Семантика P1, активный маршрут и зоны касания при крупном шрифте, ландшафтная двухпанельная верстка `800x360 dp`, индикация микрофона, камеры и потери связи. |
| **`ExampleInstrumentedTest`** | Instrumented | 1 | Проверка `applicationContext` пакета `com.project.argus`. |

---

В локальной сборке от 14.12.2026 инструментальные тесты скомпилированы. Для их запуска нужен телефон или эмулятор.

## Планы развития

- [x] **Голосовой навигатор Eyes-Free (`AudioPriorityRouter`, `RouteEngine`, `IndoorDemoController`, `MockCaneSource`)**: трехуровневый приоритет речи, пешие маршруты HeiGIT / OpenRouteService, живой GPS и автономная демонстрация в AVD.
- [x] **Интеграция Bluetooth SPP клиента**: потокобезопасный односторонний прием телеметрии трости (`DIST:<см>,DIR:<CENTER|LEFT|RIGHT>`).
- [x] **Локализация на русский и кыргызский языки и каталог 23 классов COCO**: локализованные подсказки, однокадровый `OnDemandVisionCapture` и монотонные кулдауны `SpeechCooldownPolicy`.
- [x] **Тактильная виброиндикация смартфона, адаптивный UI и TalkBack**: двойной виброимпульс при `P1`/срочных угрозах (`1500 мс`), брейкпоинты `EyesFreeLayout` и `FLAG_KEEP_SCREEN_ON`.
- [ ] **Оценка глубины через ARCore Depth API**: уточнение дистанции до нависающих препятствий на смартфонах с поддержкой Depth API / ToF.
- [ ] **Пользовательский профиль настроек**: выбор темпа речи TTS и длительности тактильного отклика в интерфейсе приложения.

---

## Полезные ссылки

- [Архитектурные решения проекта Argus (ADR)](../docs/adr.md)
- [Спецификация распиновки и подключения трости](../docs/pinout.md)
- [Таблица состояний выходов индикации поворота D2 / D3](../docs/truth_table.md)
- [Документация OpenRouteService API](https://openrouteservice.org/dev/#/api-docs)
- [Руководство по CameraX ImageAnalysis](https://developer.android.com/media/camera/camerax/analyze)
- [LiteRT для Android](https://developers.google.com/edge/litert/android)
- [EfficientDet-Lite: размеры моделей, задержка и точность](https://developers.google.com/edge/litert/libraries/modify/object_detection)
- [Документация Google ML Kit Image Labeling](https://developers.google.com/ml-kit/vision/image-labeling)
- [Руководство по доступности в Android Accessibility](https://developer.android.com/guide/topics/ui/accessibility)

---

## Лицензия

Исходный код мобильного приложения распространяется под свободной лицензией **MIT**. Подробный текст лицензии приведен в файле [LICENSE](../LICENSE) в корне репозитория.
