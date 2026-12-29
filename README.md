# GitPulse

Android-клиент для **GitHub**, предназначенный для удобных коммитов, пуша, управления ветками и просмотра истории изменений в стиле **Material Design 3 Expressive**.

> Текущая версия: **0.1.0**

## Основные возможности

- **Авторизация через GitHub (PAT):** вход по классическому или fine-grained токену с безопасным хранением через аппаратный **Android Keystore** (`AES-256-GCM`).
- **Репозитории и ветки:** просмотр публичных и приватных репозиториев, поиск, фильтрация, переключение между ветками и создание новых веток прямо из приложения.
- **История коммитов и Diff:** визуальная лента коммитов с графом веток, поиском, копированием SHA и просмотром детального цветного diff по каждому изменённому файлу.
- **Атомарные коммиты и Push:** редактирование существующих файлов из репозитория, создание новых файлов, удаление файлов, локальная очередь подготовленных изменений (Room), предпросмотр diff до отправки, быстрые префиксы (`feat:`, `fix:`, `docs:`, `refactor:`) и отправка нескольких файлов одним коммитом через **GitHub Git Data API**.
- **Оформление и адаптивность:** поддержка системной, светлой и тёмной тем, динамических цветов Material You (Android 12+), шрифтов *Unbounded*, *Manrope* и *JetBrains Mono*, а также адаптивной навигации (`NavigationBar` / `NavigationRail`).

## Требуемые права токена GitHub

- **Classic token:** область `repo`.
- **Fine-grained token:** `Contents` (`Read and write`) и `Metadata` (`Read-only`).

Создать токен можно прямо со страницы входа в приложении (кнопка «Создать токен на GitHub»).

## Безопасность

- Токен GitHub шифруется ключом из `AndroidKeyStore` (`AES/GCM/NoPadding`) и хранится в `DataStore`, который исключён из облачных бэкапов и переноса между устройствами (`backup_rules.xml`, `data_extraction_rules.xml`).
- Сетевые запросы идут напрямую к `https://api.github.com/` без сторонних серверов и без логирования токена.
- Внешние ссылки проверяются на использование `https://`.
- Запросы к локальной базе черновиков (Room) параметризованы; пути файлов и имена веток валидируются перед отправкой.

## Стек технологий

- **Язык:** Kotlin
- **UI:** Jetpack Compose, Material Design 3
- **Навигация:** Navigation Compose
- **Архитектура:** MVVM (`ViewModel`, `StateFlow`, `AppContainer`)
- **Сеть:** Retrofit, OkHttp, Moshi
- **Хранение данных:** Room (локальная очередь изменений), DataStore Preferences (настройки и зашифрованный токен)
- **Изображения:** Coil

## Локальная сборка

Требования: Android Studio / JDK 21 / Android SDK (`compileSdk 37`, `minSdk 24`).

```bash
# Сборка debug APK
./gradlew :app:assembleDebug

# Сборка release APK (требуются KEYSTORE_PATH, STORE_PASSWORD, KEY_PASSWORD)
./gradlew :app:assembleRelease
```

## CI/CD и автоматические релизы (GitHub Actions)

Workflow находится в [`.github/workflows/build-release.yml`](.github/workflows/build-release.yml):

1. Запускается при пуше в ветку `main`, при пуше тега `v*` или вручную через `workflow_dispatch`.
2. Использует предустановленный Android SDK на `ubuntu-latest` (без дополнительного шага настройки SDK).
3. Автоматически считывает `versionName` из `app/build.gradle.kts` (например, `0.1.0`).
4. Сразу после сборки публикует **GitHub Release** с тегом `v<versionName>`, заголовком `GitPulse v<versionName>` и прикреплённым `.apk`-файлом.

### Секреты для релизной подписи

Чтобы CI собирал подписанный release APK (под `keyAlias = "upload"`), добавьте в **Settings → Secrets and variables → Actions**:

- `RELEASE_KEYSTORE_BASE64` — содержимое `.jks`-файла в кодировке Base64
- `STORE_PASSWORD` — пароль хранилища ключей
- `KEY_PASSWORD` — пароль ключа

Если эти секреты не заданы, workflow автоматически использует `debug.keystore.base64` и прикрепит к релизу debug APK.
