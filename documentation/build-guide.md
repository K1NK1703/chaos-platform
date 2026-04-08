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
├── chaos-api-spec/     — OpenAPI спецификации и генерация интерфейсов/DTO
├── chaos-core/         — ядро хаос-экспериментов (PodKill, ResourceStress, NetworkDelay)
├── chaos-db/           — Liquibase-миграции, JPA-сущности и репозитории
└── chaos-target-app/   — приложение-жертва для хаос-экспериментов
```

### Зависимости между модулями

```
chaos-api  →  chaos-api-spec  (сгенерированные интерфейсы контроллеров и DTO)
chaos-api  →  chaos-core      (запуск экспериментов)
chaos-api  →  chaos-db        (сущности, репозитории)
chaos-core →  chaos-db        (сущности, репозитории)
```

---

## Сборка всего проекта

Из корня репозитория:

```bash
# Linux / macOS
./gradlew build -x test

# Windows
gradlew.bat build -x test
```

Собирает все модули последовательно с учётом зависимостей между ними.

### Сборка с тестами

```bash
# Требуется запущенный Docker (для Testcontainers)
./gradlew build
```

### Сборка конкретного модуля

```bash
./gradlew :chaos-api:build -x test
./gradlew :chaos-api-spec:build
./gradlew :chaos-core:build -x test
./gradlew :chaos-db:build -x test
./gradlew :chaos-target-app:build -x test
```

---

## Генерация кода из OpenAPI

Модуль `chaos-api-spec` автоматически генерирует Java-интерфейсы и DTO из OpenAPI спецификаций при компиляции:

```bash
./gradlew :chaos-api-spec:compileJava
```

Спецификации находятся в `chaos-api-spec/src/main/resources/openapi/`:
- `deployments-api.yaml` — API деплойментов
- `experiments-api.yaml` — API экспериментов

Сгенерированный код: `chaos-api-spec/build/generated/src/main/java/`
- `ru.romanov.chaos.spec.api` — интерфейсы `DeploymentsApi`, `ExperimentsApi`
- `ru.romanov.chaos.spec.model` — DTO-модели (`ExperimentRequest`, `ExperimentResponse` и т.д.)

---

## Артефакты сборки

После успешной сборки JAR-файлы находятся в:

| Модуль           | Путь                                               |
|------------------|----------------------------------------------------|
| chaos-api        | `chaos-api/build/libs/chaos-api.jar`               |
| chaos-target-app | `chaos-target-app/build/libs/chaos-target-app.jar` |
| chaos-api-spec   | библиотека, используется как зависимость           |
| chaos-core       | библиотека, используется как зависимость           |
| chaos-db         | библиотека, используется как зависимость           |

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

## API эндпоинты

### Deployments API (`/api/v1/chaos/deployments`)

| Метод  | Путь                | Описание                         |
|--------|---------------------|----------------------------------|
| POST   | `/`                 | Деплой Docker Compose в K8s      |
| GET    | `/`                 | Список всех деплойментов         |
| GET    | `/{id}`             | Получить деплоймент по ID        |
| DELETE | `/{id}`             | Удалить деплоймент и namespace   |

### Experiments API (`/api/v1/chaos/experiments`)

| Метод | Путь                        | Описание                         |
|-------|-----------------------------|----------------------------------|
| POST  | `/`                         | Запустить хаос-эксперимент       |
| GET   | `/`                         | Список экспериментов             |
| GET   | `/?deploymentId={uuid}`     | Фильтрация по деплойменту        |
| GET   | `/{id}`                     | Получить эксперимент по ID       |

### Типы экспериментов

| Тип              | Описание                                           |
|------------------|-----------------------------------------------------|
| `POD_KILL`       | Удаление случайного/целевого пода                   |
| `RESOURCE_STRESS`| Создание stress-пода (CPU/память)                   |
| `NETWORK_DELAY`  | Блокировка сетевого трафика через NetworkPolicy      |

---

## Сборка Docker-образов

### chaos-api

```bash
docker build -t chaos-api:latest -f docker/Dockerfile .
```

### chaos-target-app

```bash
docker build -t chaos-target-app:latest -f docker/Dockerfile.target .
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
| MapStruct               | 1.6.3   |
| OpenAPI Generator       | 7.12.0  |
| Testcontainers          | 1.21.3  |
| SpringDoc OpenAPI       | 2.8.14  |

---

## Тестирование

Проект использует **Testcontainers** для интеграционных тестов (требуется Docker):

```bash
./gradlew :chaos-api:test
```

Тестовые классы:
- `DeploymentIntegrationTest` — 8 тестов CRUD деплойментов
- `ExperimentIntegrationTest` — 7 тестов API экспериментов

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

### Тесты падают с `DockerClientProviderStrategy`

Docker не запущен. Testcontainers требует работающий Docker для создания временной PostgreSQL.