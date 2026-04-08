# Локальное тестирование и деплой в Minikube (Windows 11)

## Требования

| Инструмент | Где взять |
|---|---|
| Docker Desktop | https://www.docker.com/products/docker-desktop |
| Minikube | https://minikube.sigs.k8s.io/docs/start |
| kubectl | устанавливается вместе с Minikube или отдельно |
| Java 21 | https://adoptium.net |

---

## Часть 1 — Локальное тестирование chaos-target-app

Перед деплоем в Minikube убедимся, что приложение работает локально.

### Шаг 1.1 — Запустить PostgreSQL и реестр через Docker Compose

Из корня проекта:

```powershell
docker compose -f docker/docker-compose.dev.yml up -d postgres registry
```

Проверить, что контейнеры запущены:

```powershell
docker compose -f docker/docker-compose.dev.yml ps
```

PostgreSQL будет доступен на `localhost:5433`, реестр на `localhost:5000`.

> **Примечание:** порт хоста намеренно выбран `5433` (не `5432`), чтобы избежать конфликта с локальной установкой PostgreSQL на Windows, которая по умолчанию занимает порт `5432`.

### Шаг 1.2 — Создать базу данных для chaos-target-app

Подключиться к PostgreSQL и создать базу:

```powershell
docker exec -it <имя контейнера postgres> psql -U chaos -c "CREATE DATABASE chaos_target;"
```

Имя контейнера postgres можно посмотреть через `docker ps`.

### Шаг 1.3 — Собрать JAR

Из корня проекта:

```powershell
gradlew.bat :chaos-target-app:bootJar -x test
```

JAR появится в `chaos-target-app/build/libs/chaos-target-app.jar`.

### Шаг 1.4 — Запустить приложение

```powershell
java -jar chaos-target-app/build/libs/chaos-target-app.jar `
  --spring.datasource.url=jdbc:postgresql://localhost:5433/chaos_target `
  --spring.datasource.username=chaos `
  --spring.datasource.password=chaos
```

### Шаг 1.5 — Проверить эндпоинты

```powershell
# Здоровье приложения
curl http://localhost:8081/actuator/health

# Создать item
curl -X POST http://localhost:8081/api/items `
  -H "Content-Type: application/json" `
  -d '{"name": "test-item", "description": "test"}'

# Получить список
curl http://localhost:8081/api/items

# Тест задержки (3 секунды по умолчанию)
curl http://localhost:8081/api/slow

# CPU-нагрузка
curl http://localhost:8081/api/stress
```

---

## Часть 2 — Сборка Docker-образа и пуш в реестр

### Шаг 2.1 — Настроить Docker Desktop для работы с insecure registry

Открыть Docker Desktop -> Settings -> Docker Engine.
Добавить в JSON:

```json
{
  "insecure-registries": ["registry.local:5000"]
}
```

Нажать **Apply & Restart**.

### Шаг 2.2 — Добавить registry.local в hosts

Открыть `C:\Windows\System32\drivers\etc\hosts` **от имени администратора** (Блокнот -> Запуск от администратора -> Открыть файл).

Добавить строку:

```
127.0.0.1  registry.local
```

Сохранить файл.

Проверить:

```powershell
ping registry.local
```

Должен ответить `127.0.0.1`.

### Шаг 2.3 — Убедиться, что реестр запущен

```powershell
docker compose -f docker/docker-compose.dev.yml up -d registry
curl http://registry.local:5000/v2/
```

Ответ должен быть `{}` — реестр работает.

### Шаг 2.4 — Собрать Docker-образ

Из **корня проекта** (контекст сборки — root, иначе Dockerfile не найдёт gradle wrapper):

```powershell
docker build -t registry.local:5000/chaos-target-app:1.0 -f docker/Dockerfile.target .
```

Сборка занимает 2-5 минут при первом запуске (скачивает зависимости).

### Шаг 2.5 — Запушить образ в реестр

```powershell
docker push registry.local:5000/chaos-target-app:1.0
```

Проверить, что образ появился в реестре:

```powershell
curl http://registry.local:5000/v2/_catalog
```

Ответ: `{"repositories":["chaos-target-app"]}`.

---

## Часть 3 — Настройка Minikube

### Шаг 3.1 — Запустить Minikube с поддержкой insecure registry

Если Minikube ещё не запущен:

```powershell
minikube start --insecure-registry="registry.local:5000"
```

> Флаг `--insecure-registry` нужно передать **при первом запуске**. Если Minikube уже запущен без него — удалить кластер и пересоздать:
> ```powershell
> minikube delete
> minikube start --insecure-registry="registry.local:5000"
> ```

### Шаг 3.2 — Прописать registry.local внутри Minikube

Minikube (Docker driver на Windows) добавляет в свой `/etc/hosts` запись `host.minikube.internal` — это и есть IP хост-машины. Убедиться, что она там есть:

```powershell
minikube ssh "cat /etc/hosts | grep host.minikube.internal"
```

Запомнить IP из этой строки (обычно `192.168.65.254`).

Добавить `registry.local` с тем же IP:

```powershell
minikube ssh "sudo sh -c 'grep -v registry.local /etc/hosts > /tmp/h && echo 192.168.65.254 registry.local >> /tmp/h && cat /tmp/h > /etc/hosts'"
```

> **Важно:** не использовать `sed -i` — в Minikube `/etc/hosts` смонтирован так, что переименование временного файла запрещено (`Device or resource busy`). Команда выше перезаписывает файл напрямую через `cat`.

> **Важно:** не использовать gateway из `ip route` (`192.168.49.1`) — это адрес внутри сети Minikube, а не хост-машина. Нужен именно `host.minikube.internal`.

Проверить:

```powershell
minikube ssh "curl http://registry.local:5000/v2/"
```

Должен вернуть `{}`.

### Шаг 3.3 — Проверить доступ к образу из Minikube

```powershell
minikube ssh "curl http://registry.local:5000/v2/chaos-target-app/tags/list"
```

Ответ: `{"name":"chaos-target-app","tags":["1.0"]}`.

---

## Часть 4 — Деплой через chaos-api

### Шаг 4.1 — Запустить chaos-api локально или через Docker Compose

Через Docker Compose (рекомендуется):

```powershell
docker compose -f docker/docker-compose.dev.yml up -d postgres chaos-api
```

Или локально:

```powershell
gradlew.bat :chaos-api:bootRun
```

Swagger UI: `http://localhost:8080/swagger-ui/index.html`

### Шаг 4.2 — Создать docker-compose.yml для chaos-target-app

Создать файл `chaos-target-compose.yml` (в любом месте):

```yaml
services:
  chaos-target-app:
    image: registry.local:5000/chaos-target-app:1.0
    ports:
      - "8081:8081"
    environment:
      DB_URL: jdbc:postgresql://chaos-target-db:5432/chaos_target
      DB_USERNAME: chaos
      DB_PASSWORD: chaos

  chaos-target-db:
    image: postgres:17.5
    ports:
      - "5432:5432"
    environment:
      POSTGRES_DB: chaos_target
      POSTGRES_USER: chaos
      POSTGRES_PASSWORD: chaos
```

### Шаг 4.3 — Задеплоить через chaos-api

Через Swagger UI (`http://localhost:8080/swagger-ui/index.html`) или через curl:

```powershell
curl.exe -X POST http://localhost:8080/api/v1/chaos/deployments -F "file=@docker/test/chaos-target-compose.yml"
```

### Шаг 4.4 — Проверить статус деплоя

```powershell
# Получить список деплойментов
curl http://localhost:8080/api/v1/chaos/deployments
```

В ответе должен быть deployment со статусом `RUNNING`.

### Шаг 4.5 — Проверить Pod'ы в Minikube

```powershell
kubectl get pods --all-namespaces
kubectl get services --all-namespaces
```

---

## Часть 5 — Запуск хаос-экспериментов

После успешного деплоя можно запускать эксперименты. Подставьте реальный `deploymentId` из ответа шага 4.4.

### PodKill — удаление случайного пода

```powershell
curl.exe -X POST http://localhost:8080/api/v1/chaos/experiments `
  -H "Content-Type: application/json" `
  -d '{\"deploymentId\":\"<UUID>\",\"type\":\"POD_KILL\",\"durationSeconds\":30}'
```

Kubernetes автоматически поднимет новый под через ReplicaSet.

### ResourceStress — нагрузка CPU/памяти

```powershell
curl.exe -X POST http://localhost:8080/api/v1/chaos/experiments `
  -H "Content-Type: application/json" `
  -d '{\"deploymentId\":\"<UUID>\",\"type\":\"RESOURCE_STRESS\",\"durationSeconds\":60,\"cpuLoad\":\"1\",\"memoryLoad\":\"128M\"}'
```

Создаёт stress-под, который грузит 1 CPU ядро и 128 МБ памяти в течение 60 секунд.

### NetworkDelay — блокировка сетевого трафика

```powershell
curl.exe -X POST http://localhost:8080/api/v1/chaos/experiments `
  -H "Content-Type: application/json" `
  -d '{\"deploymentId\":\"<UUID>\",\"type\":\"NETWORK_DELAY\",\"durationSeconds\":30}'
```

Создаёт NetworkPolicy, блокирующую входящий трафик на 30 секунд, затем удаляет её.

### Проверить статус эксперимента

```powershell
# Все эксперименты
curl http://localhost:8080/api/v1/chaos/experiments

# Конкретный эксперимент
curl http://localhost:8080/api/v1/chaos/experiments/<experiment-uuid>

# Эксперименты для конкретного деплоймента
curl "http://localhost:8080/api/v1/chaos/experiments?deploymentId=<UUID>"
```

Статусы: `PENDING` -> `RUNNING` -> `COMPLETED` / `FAILED`

---

## Быстрая шпаргалка

```powershell
# Запустить окружение
docker compose -f docker/docker-compose.dev.yml up -d postgres registry

# Собрать проект
gradlew.bat build -x test

# Запустить chaos-api
gradlew.bat :chaos-api:bootRun

# Собрать и запушить образ target-app
docker build -t registry.local:5000/chaos-target-app:1.0 -f docker/Dockerfile.target .
docker push registry.local:5000/chaos-target-app:1.0

# Проверить реестр
curl http://registry.local:5000/v2/_catalog

# Запустить Minikube
minikube start --insecure-registry="registry.local:5000"

# Запустить тесты
gradlew.bat :chaos-api:test

# Остановить всё
docker compose -f docker/docker-compose.dev.yml down
minikube stop
```