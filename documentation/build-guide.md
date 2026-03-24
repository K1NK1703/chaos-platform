# Сборка проекта chaos-platform

## Требования

| Инструмент | Версия     |
|------------|------------|
| Java       | 21+        |
| Gradle     | 9.1.0 (через wrapper) |
| Docker     | 24+        |
| Minikube   | 1.32+      |

> Gradle устанавливать отдельно не нужно — проект использует Gradle Wrapper (`gradlew` / `gradlew.bat`).

---

## Структура модулей

```
chaos-platform/
├── chaos-api/          — управляющий сервис (REST API, K8s-деплой)
├── chaos-db/           — Liquibase-миграции базы данных
└── chaos-target-app/   — приложение-жертва для хаос-экспериментов
```

---

## Сборка всего проекта

Из корня репозитория:

```bash
# Linux / macOS
./gradlew build

# Windows
gradlew.bat build
```

Собирает все модули последовательно с учётом зависимостей между ними.

### Сборка без тестов

```bash
./gradlew build -x test
```

### Сборка конкретного модуля

```bash
./gradlew :chaos-api:build
./gradlew :chaos-db:build
./gradlew :chaos-target-app:build
```

---

## Артефакты сборки

После успешной сборки JAR-файлы находятся в:

| Модуль           | Путь                                               |
|------------------|----------------------------------------------------|
| chaos-api        | `chaos-api/build/libs/chaos-api.jar`               |
| chaos-target-app | `chaos-target-app/build/libs/chaos-target-app.jar` |
| chaos-db         | не исполняемый, используется как зависимость       |

---

## Запуск локально (без Docker)

### Предварительно

Запустить PostgreSQL (например, через Docker):

```bash
docker compose -f docker/docker-compose.dev.yml up -d postgres
```

### chaos-api

```bash
./gradlew :chaos-api:bootRun
```

Или через JAR:

```bash
java -jar chaos-api/build/libs/chaos-api.jar
```

Swagger UI будет доступен по адресу: `http://localhost:8080/swagger-ui/index.html`

### chaos-target-app

```bash
./gradlew :chaos-target-app:bootRun
```

Или через JAR:

```bash
java -jar chaos-target-app/build/libs/chaos-target-app.jar
```

Доступен по адресу: `http://localhost:8081`

---

## Сборка Docker-образов

### chaos-api

```bash
docker build -t chaos-api:latest -f chaos-api/Dockerfile .
```

### chaos-target-app

```bash
docker build -t chaos-target-app:latest -f chaos-target-app/Dockerfile .
```

### Публикация в приватный реестр

```bash
docker tag chaos-target-app:latest registry.local:5000/chaos-target-app:1.0
docker push registry.local:5000/chaos-target-app:1.0
```

> Убедитесь, что Minikube настроен с флагом `--insecure-registry=registry.local:5000`.

---

## Полная среда через Docker Compose

```bash
docker compose -f docker/docker-compose.dev.yml up --build
```

Запускает: PostgreSQL, chaos-api, и при необходимости дополнительные сервисы.

---

## Версии зависимостей

Все версии централизованно хранятся в `gradle/libs.versions.toml`:

| Библиотека              | Версия  |
|-------------------------|---------|
| Spring Boot             | 3.5.6   |
| PostgreSQL driver       | 42.7.8  |
| Liquibase               | 5.0.1   |
| Kubernetes Java Client  | 24.0.0  |
| Lombok                  | 1.18.42 |
| Testcontainers          | 1.21.3  |
| SpringDoc OpenAPI       | 2.8.14  |

---

## Частые проблемы

### `Could not find or load main class org.gradle.wrapper.GradleWrapperMain`

Файл `gradle/wrapper/gradle-wrapper.jar` повреждён или отсутствует.
Решение: запустить Gradle напрямую через `java -cp`:

```bash
java -cp gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain build -x test
```

Либо переинициализировать wrapper, если установлена локальная версия Gradle:

```bash
gradle wrapper --gradle-version 9.1.0
```

### `Connection refused` при запуске chaos-api

PostgreSQL не запущен или переменные окружения не заданы.
Проверьте значения: `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`.