# ЧЛХЛ — Android-приложение Челябинской любительской хоккейной лиги

Нативное Android-приложение для отслеживания турнирных таблиц по дивизионам, статистики игроков и команд, расписания предстоящих и результатов прошедших матчей на основе данных с официального сайта [`www.chlhl.ru`](https://www.chlhl.ru).

- **Минимальная версия Android:** Android 6.0 Marshmallow (API 23)
- **Целевая версия Android:** Android 16 (API 36)
- **Идентификатор приложения (`applicationId`):** `com.aistudio.chlhl.hkxmpz`
- **Документация проекта:**
  - [Подробная спецификация приложения](SPECIFICATION.md)
  - [План разработки и этапы реализации](DEVELOPMENT_PLAN.md)

---

## Основные возможности

Нижняя панель навигации содержит 5 разделов (слева направо): **Лига**, **Игроки**, **Матчи**, **Команды**, **Избранное**.

- **Лига (Турнирная таблица и рейтинги):** данные по дивизионам (место, команда, игры, победы, ВО, поражения, ПО, шайбы, разница шайб, очки), закреплённая строка поиска команд в реальном времени, сортировка по столбцам, кнопка-сердечко для добавления команды в избранное, сводка лидеров по очкам, атаке и обороне, рейтинги бомбардиров, снайперов, ассистентов и штрафников, а также быстрое обновление таблицы свайпом вниз.
- **Игроки:** поиск хоккеистов, фильтры по амплуа и команде, подробные карточки игроков (антропометрия, хват клюшки, статистика, история клубов, достижения) с обновлением профиля по свайпу вниз.
- **Матчи (Предстоящие / LIVE / Прошедшие):** дата, время вбрасывания (часовой пояс Челябинска), ледовая арена с быстрым открытием на карте, счёт по периодам, протокол голов и штрафов, интерактивный **виджет календаря** (быстрая лента игровых дней, кнопка «Сегодня» и раскрываемая сетка месяца с индикаторами матчей), а также фильтры по дивизиону, дате, арене, поиску и любимым командам.
- **Команды:** каталог всех команд лиги с подробной командной статистикой (игры, победы, поражения, шайбы, разница шайб, процент побед, очки, форма последних матчей, средняя результативность и ближайший матч), закреплённой панелью поиска, фильтрами по дивизионам и любимым командам, сортировкой (по очкам, победам, атаке, обороне, названию) и переходом в профиль команды.
- **Избранное (`favorites` в Room):** отдельное представление для отслеживания выбранных команд с текущей позицией в таблице, показателями и ближайшим матчем, статус-баннер уведомлений, а также список избранных игроков.
- **Плавная навигация:** направленные анимации переходов (Material 3 Shared-Axis X) между основными разделами, плавные переходы для детальных экранов, анимированная смена заголовка в верхней панели и пружинный отклик активной вкладки.
- **Pull-to-Refresh (обновление по свайпу вниз):** реализован на базе Material 3 `PullToRefreshBox` (`ChlhlPullToRefreshBox`) для всех 5 основных разделов (**Лига**, **Игроки**, **Матчи**, **Команды**, **Избранное**) и всех 3 детальных экранов (**Протокол матча**, **Профиль команды**, **Карточка игрока**):
  - работает даже при пустых списках, активных фильтрах или состоянии первичной загрузки благодаря обёртке `ScrollableEmptyContainer`;
  - на вкладке **«Таблица»** раздела «Лига» запускает целевую синхронизацию турнирной таблицы (`syncStandingsOnly()`), на детальных экранах матча и игрока обновляет конкретный объект с автоматическим переходом на обновление списка, если прямая ссылка (`sourceUrl`) отсутствует;
  - сопровождается тактильной отдачей (haptic feedback), индикатором в цветах текущей темы и всплывающим подтверждением **Snackbar** (`MainViewModel.refreshEvents` + `SnackbarHost`).
- **Push-уведомления о матчах любимых команд (WorkManager):** периодическая фоновая проверка расписания и результатов (`UpcomingMatchNotificationWorker` + `MatchNotificationScheduler`) с независимым включением напоминаний перед стартом (за 30 мин — 24 ч) и уведомлений с итоговым счётом и счётом по периодам сразу после завершения матча, выбором интервала проверки (15 / 30 / 60 мин), запросом разрешения `POST_NOTIFICATIONS` (Android 13+), защитой от дублирования и спама старыми результатами, а также переходом прямо в протокол матча по нажатию.
- **Динамическая смена тем:** мгновенное переключение светлой («Холодный лёд») и тёмной («Графит арены») тем кнопкой в верхней панели или в настройках, поддержка Material You на Android 12+ и сохранение выбора в **DataStore**.
- **Офлайн-режим и синхронизация:** загрузка данных с `www.chlhl.ru` через **OkHttp + Jsoup**, локальное кэширование в **Room**, ручное обновление по кнопке (на карточках пустого состояния: **«Сайт лиги»** слева, **«Обновить»** справа) или свайпом вниз, а также фоновая синхронизация раз в час через **WorkManager**.

---

## Подробная инструкция: как собрать APK-файл на локальном компьютере (Windows / Linux / macOS)

В проекте настроены:
- **Gradle:** `9.3.1` (указан в `gradle/wrapper/gradle-wrapper.properties`)
- **JDK:** Java 17 или Java 21 (рекомендуется **JDK 17** или **JDK 21 LTS**)
- **Android SDK:** `compileSdk = 36` (minor 1 / Android 16), `minSdk = 23`
- **Ключ подписи для Debug-сборки (`debug.keystore`):** `app/build.gradle.kts` ожидает файл `debug.keystore` в корне проекта (пароль `android`, алиас `androiddebugkey`). При экспорте архива или публикации на GitHub файл `debug.keystore.base64` может отсутствовать — в этом случае просто **создайте `debug.keystore` одной командой `keytool`** (или скопируйте системный `~/.android/debug.keystore`), см. инструкцию ниже.

Ниже приведены инструкции для **Windows**, **Linux** и **macOS**, а также самый простой вариант через графический интерфейс **Android Studio**.

---

### Быстрый способ (для всех ОС): сборка APK через Android Studio

Если вы не хотите настраивать переменные среды и SDK вручную:

1. Установите актуальную версию **Android Studio** с [developer.android.com/studio](https://developer.android.com/studio).
2. Распакуйте архив проекта или клонируйте репозиторий на компьютер.
3. **Создайте файл `debug.keystore` в корне проекта** (один раз перед первой сборкой):
   - Выполните в терминале (в корневой папке проекта):
     ```bash
     keytool -genkeypair -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
     ```
   - *(Альтернатива: если Android Studio уже запускалась на этом компьютере, можно просто скопировать готовый `~/.android/debug.keystore` — на Windows `%USERPROFILE%\.android\debug.keystore` — в корень проекта.)*
4. Откройте корневую папку проекта в **Android Studio → Open**.
5. Дождитесь завершения синхронизации **Gradle Sync** (Android Studio автоматически скачает нужный Android SDK Platform 36 и Build-Tools).
6. В верхнем меню выберите **Build → Generate App Bundles or APKs → Generate APKs** (или **Build → Build Bundle(s) / APK(s) → Build APK(s)**).
7. После завершения сборки нажмите **locate** во всплывающем уведомлении — готовый файл будет находиться по пути:
   ```text
   app/build/outputs/apk/debug/app-debug.apk
   ```

---

### Сборка APK через командную строку на Windows

#### Шаг 1. Установите необходимые инструменты
1. **JDK 17 или 21** (например, Eclipse Temurin):
   ```powershell
   winget install EclipseAdoptium.Temurin.21.JDK
   ```
2. **Android SDK:** установите **Android Studio** (SDK автоматически установится в `%LOCALAPPDATA%\Android\Sdk`) или скачайте *Command line tools only* со страницы Android Studio.
3. **Gradle 9.3.1** (если в папке проекта нет файла `gradlew.bat`):
   - Установите через `winget` или [gradle.org/releases](https://gradle.org/releases/):
     ```powershell
     winget install Gradle.Gradle
     ```
   - Если в папке проекта присутствует `gradlew.bat`, устанавливать Gradle отдельно не требуется — используйте `.\gradlew.bat`.

#### Шаг 2. Настройте переменные окружения (PowerShell)
Откройте **PowerShell** в корневой папке проекта и укажите пути к JDK и Android SDK (подставьте ваш фактический путь к JDK, если версия отличается):
```powershell
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:ANDROID_SDK_ROOT = "$env:LOCALAPPDATA\Android\Sdk"
$env:PATH = "$env:ANDROID_HOME\cmdline-tools\latest\bin;$env:ANDROID_HOME\platform-tools;$env:PATH"
```
*(Чтобы сохранить переменные навсегда, добавьте `ANDROID_HOME` и `ANDROID_SDK_ROOT` через «Параметры системы → Переменные среды».)*

#### Шаг 3. Установите компоненты Android SDK 36 и примите лицензии
```powershell
sdkmanager --licenses
sdkmanager "platforms;android-36" "platforms;android-36.1" "build-tools;36.0.0" "platform-tools"
```
*(Если какой-либо пакет уже установлен через Android Studio, `sdkmanager` просто пропустит его.)*

#### Шаг 4. Создайте файл `debug.keystore` в корне проекта
В корне проекта выполните в PowerShell (утилита `keytool` входит в состав установленного JDK):
```powershell
keytool -genkeypair -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
```
*(Если на ПК уже есть стандартный ключ Android Studio, можно скопировать его: `Copy-Item "$env:USERPROFILE\.android\debug.keystore" "$PWD\debug.keystore"`. Если же в папке присутствует `debug.keystore.base64`, его можно декодировать командой `certutil -decode debug.keystore.base64 debug.keystore`.)*

#### Шаг 5. Соберите Debug APK
```powershell
# Если есть gradlew.bat:
.\gradlew.bat :app:assembleDebug

# Или при использовании установленного системного Gradle:
gradle :app:assembleDebug
```
Готовый APK появится здесь:
```text
app\build\outputs\apk\debug\app-debug.apk
```

---

### Сборка APK через командную строку на Linux (Ubuntu / Debian / Fedora / Arch)

#### Шаг 1. Установите JDK, unzip и Gradle
- **Ubuntu / Debian:**
  ```bash
  sudo apt update
  sudo apt install -y openjdk-21-jdk wget unzip
  ```
- **Fedora:**
  ```bash
  sudo dnf install -y java-21-openjdk-devel wget unzip
  ```
- **Arch Linux:**
  ```bash
  sudo pacman -S jdk21-openjdk wget unzip gradle
  ```

Если в проекте нет `./gradlew`, установите Gradle 9.3.1 (например, через [SDKMAN!](https://sdkman.io/)):
```bash
curl -s "https://get.sdkman.io" | bash
source "$HOME/.sdkman/bin/sdkman-init.sh"
sdk install gradle 9.3.1
```

#### Шаг 2. Установите Android SDK (если Android Studio не установлена)
```bash
export ANDROID_HOME="$HOME/Android/Sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
mkdir -p "$ANDROID_HOME/cmdline-tools"

wget -O /tmp/cmdline-tools.zip https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
unzip -q /tmp/cmdline-tools.zip -d "$ANDROID_HOME/cmdline-tools"
mv "$ANDROID_HOME/cmdline-tools/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"

export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
```
*(Если Android Studio уже установлена, Android SDK обычно уже лежит в `~/Android/Sdk` — просто выполните `export ANDROID_HOME=...` и `export PATH=...`.)*

Установите платформы и примите лицензии:
```bash
yes | sdkmanager --licenses
sdkmanager "platforms;android-36" "platforms;android-36.1" "build-tools;36.0.0" "platform-tools"
```

#### Шаг 3. Создайте `debug.keystore` и соберите APK
Перейдите в корневую папку проекта и выполните:
```bash
# Сгенерировать debug.keystore (если его ещё нет в корне проекта):
keytool -genkeypair -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"

# Либо скопировать существующий ключ Android SDK (если он есть):
# cp ~/.android/debug.keystore ./debug.keystore

# Если в проекте есть ./gradlew:
chmod +x ./gradlew
./gradlew :app:assembleDebug

# Или с системным Gradle:
gradle :app:assembleDebug
```
Готовый APK будет находиться по пути:
```text
app/build/outputs/apk/debug/app-debug.apk
```

---

### Сборка APK через командную строку на macOS (Apple Silicon и Intel)

#### Шаг 1. Установите JDK 21, Android Command-Line Tools и Gradle через Homebrew
Убедитесь, что установлен [Homebrew](https://brew.sh/), и выполните в терминале:
```bash
brew install openjdk@21 gradle
brew install --cask android-commandlinetools
```
*(Либо установите `brew install --cask android-studio`, и SDK будет находиться в `~/Library/Android/sdk`.)*

#### Шаг 2. Настройте переменные среды (`~/.zshrc`)
Для **Apple Silicon (M1/M2/M3/M4):**
```bash
export JAVA_HOME="/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="$JAVA_HOME/bin:/opt/homebrew/share/android-commandlinetools/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
```
Для **Intel Mac** замените `/opt/homebrew` на `/usr/local`.

#### Шаг 3. Установите Android SDK 36 и примите лицензии
```bash
yes | sdkmanager --licenses
sdkmanager --sdk_root="$ANDROID_HOME" "platforms;android-36" "platforms;android-36.1" "build-tools;36.0.0" "platform-tools"
```

#### Шаг 4. Создайте `debug.keystore` и соберите APK
В корневой папке проекта выполните:
```bash
# Сгенерировать debug.keystore (если его ещё нет в корне проекта):
keytool -genkeypair -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"

# Либо скопировать существующий ключ Android SDK (если он есть):
# cp ~/.android/debug.keystore ./debug.keystore

# Если в проекте есть ./gradlew:
chmod +x ./gradlew
./gradlew :app:assembleDebug

# Или с системным Gradle:
gradle :app:assembleDebug
```
Готовый APK будет находиться по пути:
```text
app/build/outputs/apk/debug/app-debug.apk
```

---

### Сборка подписанного Release APK (для всех ОС)

Если вам нужен релизный `app-release.apk`, подписанный собственным ключом:

1. **Создайте собственный файл ключей** (алиас ключа в `app/build.gradle.kts` — `upload`):
   ```bash
   keytool -genkeypair -v -keystore my-upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
   ```
2. **Передайте параметры ключа через переменные окружения и запустите сборку:**
   - **Linux / macOS:**
     ```bash
     export KEYSTORE_PATH="$(pwd)/my-upload-key.jks"
     export STORE_PASSWORD="ваш_пароль_хранилища"
     export KEY_PASSWORD="ваш_пароль_ключа"
     gradle :app:assembleRelease
     ```
   - **Windows (PowerShell):**
     ```powershell
     $env:KEYSTORE_PATH = "$PWD\my-upload-key.jks"
     $env:STORE_PASSWORD = "ваш_пароль_хранилища"
     $env:KEY_PASSWORD = "ваш_пароль_ключа"
     gradle :app:assembleRelease
     ```
3. Готовый релизный файл появится по пути:
   ```text
   app/build/outputs/apk/release/app-release.apk
   ```

> **Проверка тестами перед установкой:** в любой ОС вы можете прогнать все модульные и Robolectric-тесты командой `gradle :app:testDebugUnitTest` (или `./gradlew :app:testDebugUnitTest`).

---

## Подробная инструкция по установке приложения на телефон

Установить собранный APK на смартфон с Android 6.0 и выше можно тремя способами: скопировав APK-файл на телефон, напрямую из Android Studio или через ADB.

### Способ 1. Установка готового APK-файла напрямую на телефон (самый простой)

Подходит, если у вас уже есть собранный файл `app-debug.apk` или `app-release.apk`.

#### Шаг 1. Перенесите APK на смартфон
Выберите любой удобный способ:
- Подключите телефон к компьютеру по USB-кабелю в режиме **«Передача файлов (MTP)»** и скопируйте `.apk` в папку `Download` («Загрузки»).
- Или отправьте `.apk` себе через облачное хранилище (Google Диск, Яндекс Диск) или мессенджер и скачайте файл на телефон.

#### Шаг 2. Разрешите установку приложений из неизвестных источников
Так как файл устанавливается не из Google Play, Android попросит разрешение:

- **На Android 8.0 и выше (Android 8–16):**
  1. Откройте файловый менеджер (например, **«Файлы» / Files**) и нажмите на скачанный `.apk`.
  2. При появлении запроса нажмите **«Настройки»**.
  3. Включите переключатель **«Разрешить установку из этого источника»** для файлового менеджера (или браузера/мессенджера, из которого открываете файл).
  4. Вернитесь назад и нажмите **«Установить»**.

- **На Android 6.0 – 7.1:**
  1. Откройте **Настройки телефона → Безопасность** (или **Экран блокировки и защита**).
  2. Включите пункт **«Неизвестные источники»** и подтвердите действие.
  3. Откройте файловый менеджер, найдите `.apk` в папке `Download` и нажмите **«Установить»**.
  4. После установки при желании отключите пункт «Неизвестные источники» обратно.

#### Шаг 3. Запустите приложение
1. После завершения установки нажмите **«Открыть»** (или найдите иконку **«ЧЛХЛ»** на рабочем столе телефона).
2. Убедитесь, что на смартфоне включён интернет (Wi-Fi или мобильная сеть) — при первом запуске приложение загрузит актуальные матчи, турнирную таблицу, команды и статистику с `www.chlhl.ru` и сохранит их в локальную базу Room.

---

### Способ 2. Установка на телефон через Android Studio (по USB или Wi-Fi)

#### Шаг 1. Подготовьте телефон (включите отладку по USB)
1. Откройте на телефоне **Настройки → О телефоне** (на некоторых моделях: **Сведения о ПО**).
2. Нажмите **7 раз подряд** на пункт **«Номер сборки»** (на Xiaomi/MIUI — «Версия MIUI/HyperOS»), пока не появится сообщение *«Вы стали разработчиком»*.
3. Вернитесь в **Настройки → Система → Для разработчиков** (или **Расширенные настройки → Для разработчиков**).
4. Включите **«Отладка по USB»** (USB Debugging).
   - *Для Xiaomi/Redmi/POCO:* также рекомендуется включить пункт **«Установка через USB»** (Install via USB).

#### Шаг 2. Подключите телефон и запустите проект
1. Откройте проект в **Android Studio** и дождитесь завершения **Gradle Sync**.
2. Подключите телефон к компьютеру кабелем USB и на телефоне нажмите **«Разрешить отладку по USB»**.
   - *Альтернатива без кабеля (Android 11+):* в Android Studio откройте **Device Manager → Pair Devices Using Wi-Fi** и отсканируйте QR-код из меню телефона **Для разработчиков → Отладка по Wi-Fi**.
3. Выберите свой смартфон в списке устройств в верхней панели Android Studio и нажмите **Run (▶)** (`Shift + F10` / `Ctrl + R`).

---

### Способ 3. Установка собранного APK через ADB (терминал)

1. Проверьте, что телефон виден компьютеру:
   ```bash
   adb devices
   ```
   В списке должно отображаться `<ID_устройства>    device`.

2. Установите собранный APK на телефон:
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
   *(Для релизной сборки укажите путь `app/build/outputs/apk/release/app-release.apk`.)*

---

## Частые вопросы и решение проблем при сборке и установке

| Проблема | Причина и решение |
|---|---|
| **Ошибка сборки: `Keystore file '.../debug.keystore' not found`** | При экспорте проекта файл ключа подписи не включается в архив. Создайте его одной командой в корне проекта: `keytool -genkeypair -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"` (или скопируйте `~/.android/debug.keystore`). |
| **Ошибка сборки: `SDK location not found`** | Не заданы переменные среды `ANDROID_HOME` / `ANDROID_SDK_ROOT`. Укажите путь к папке Android SDK или откройте проект в Android Studio. |
| **Ошибка сборки: `Unsupported class file major version` / версия Java** | Проверьте `java -version`. Для сборки требуется **JDK 17** или **JDK 21** (установите `JAVA_HOME` на нужную версию JDK). |
| **«Приложение не установлено» / конфликт пакета** | На телефоне уже установлена версия приложения с другой цифровой подписью. Удалите предыдущую версию **«ЧЛХЛ»** и повторите установку APK. |
| **Предупреждение Google Play Защиты** | Стандартное уведомление для APK, собранных локально вне Google Play. Нажмите **«Подробнее» → «Всё равно установить»**. |
| **«Ошибка синтаксического анализа пакета»** | Файл APK скачался не полностью или версия Android ниже 6.0 (API 23). Скачайте APK повторно и проверьте версию Android в настройках устройства. |
| **Android Studio не видит телефон по USB** | Переключите режим USB на телефоне с «Только зарядка» на «Передача файлов», попробуйте другой кабель и проверьте, включена ли «Отладка по USB». |
| **Данные не загружаются при первом запуске** | Проверьте подключение к интернету. Если сайт лиги сменил адрес или домен, откройте в приложении **Настройки (⚙) → Источник данных**, укажите актуальный URL и нажмите **«Сохранить» → «Обновить все данные»**. |

---

## Стек технологий

- **Язык и UI:** Kotlin, Jetpack Compose, Material Design 3 (`enableEdgeToEdge`, адаптивная навигация `NavigationBar` / `NavigationRail`, `PullToRefreshBox`, `SnackbarHost`)
- **Архитектура:** MVVM, Repository Pattern, StateFlow / SharedFlow / Kotlin Coroutines
- **Хранение данных:** Room (SQLite, KSP, схема v2 с таблицами `divisions`, `teams`, `standings`, `matches`, `players`, `favorites`), Jetpack DataStore Preferences
- **Загрузка данных:** OkHttp, Jsoup (HTML-парсинг `www.chlhl.ru` с автоопределением кодировки UTF-8 / Windows-1251 и HTTPS/HTTP fallback, выборочная синхронизация матчей, таблиц, игроков и детальных карточек)
- **Фоновое обновление и уведомления:** WorkManager (ежечасная синхронизация данных + периодическая проверка расписания любимых команд и отправка локальных push-уведомлений через `NotificationCompat`)
- **Медиа и совместимость:** Coil (асинхронная загрузка логотипов и фото), Core Library Desugaring (`java.time` на Android 6.0+)
- **Тестирование:** JUnit 4, Kotlin Coroutines Test, Robolectric
