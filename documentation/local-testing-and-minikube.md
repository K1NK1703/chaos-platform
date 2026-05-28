# Локальное тестирование и деплой в Minikube (Windows 11 / macOS)

## Требования

| Инструмент | Windows | macOS |
|---|---|---|
| Docker Desktop | https://www.docker.com/products/docker-desktop | https://www.docker.com/products/docker-desktop |
| Minikube | https://minikube.sigs.k8s.io/docs/start | `brew install minikube` |
| kubectl | устанавливается вместе с Minikube или отдельно | `brew install kubectl` |
| Java 21 | https://adoptium.net | `brew install --cask temurin@21` |

> **macOS:** если Homebrew не установлен — `/bin/bash -c "$(curl -fsSL https://raw.githubusercontent.com/Homebrew/install/HEAD/install.sh)"`

---

## Важные особенности macOS

Перед началом прочитайте этот раздел — он поможет избежать ошибок.

### Порт 5000 занят AirPlay Receiver

На macOS Monterey и новее порт 5000 занят системным процессом `ControlCenter` (AirPlay Receiver). Docker-реестр не запустится.

**Решение A** — отключить AirPlay Receiver:
System Settings → General → AirDrop & Handoff → AirPlay Receiver → выключить.

**Решение B** — изменить порт реестра в `docker/.env`:
```
REGISTRY_PORT_MAPPING=5001:5000
```
Тогда везде в командах ниже заменить `registry.local:5000` на `registry.local:5001`, а в Docker Desktop добавить `"registry.local:5001"` в insecure-registries.

> В этой документации macOS-команды используют **порт 5001** (решение B).

### Java 21 не в PATH при нескольких версиях

Если установлены несколько версий Java, Gradle может использовать не ту. Перед Gradle-командами добавляйте:
```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
```
Или добавьте строку в `~/.zshrc`, чтобы не вводить каждый раз.

Проверить доступные версии:
```bash
/usr/libexec/java_home -V
```

### chaos-api нужно запускать локально (не через Docker Compose)

chaos-api использует `~/.kube/config` для подключения к Minikube. При запуске через Docker Compose этот файл недоступен внутри контейнера. На macOS всегда запускайте chaos-api через `./gradlew :chaos-api:bootRun`.

### Контейнеры останавливаются после рестарта Docker Desktop

При изменении настроек Docker Desktop (например, добавление insecure-registries) требуется **Apply & Restart**. После перезапуска все запущенные контейнеры останавливаются. После рестарта выполните:
```bash
docker compose -f docker/docker-compose.dev.yml up -d postgres registry
```

---

## Часть 1 — Локальное тестирование chaos-target-app

Перед деплоем в Minikube убедимся, что приложение работает локально.

### Шаг 1.1 — Запустить PostgreSQL и реестр через Docker Compose

Из корня проекта:

**Windows (PowerShell):**
```powershell
docker compose -f docker/docker-compose.dev.yml up -d postgres registry
docker compose -f docker/docker-compose.dev.yml ps
```

**macOS (Terminal/zsh):**
```bash
docker compose -f docker/docker-compose.dev.yml up -d postgres registry
docker compose -f docker/docker-compose.dev.yml ps
```

PostgreSQL будет доступен на `localhost:5433`, реестр на `localhost:5000` (Windows) / `localhost:5001` (macOS при порте 5001).

> **Примечание:** порт хоста PostgreSQL намеренно выбран `5433`, чтобы избежать конфликта с локальной установкой PostgreSQL.

### Шаг 1.2 — Создать базу данных для chaos-target-app

Подключиться к PostgreSQL и создать базу (команда одинаковая для обеих ОС):

```bash
docker exec -it <имя контейнера postgres> psql -U chaos -c "CREATE DATABASE chaos_target;"
```

Имя контейнера postgres можно посмотреть через `docker ps`.

### Шаг 1.3 — Собрать JAR

Из корня проекта:

**Windows (PowerShell):**
```powershell
gradlew.bat :chaos-target-app:bootJar -x test
```

**macOS (Terminal/zsh):**
```bash
# Если установлено несколько версий Java:
export JAVA_HOME=$(/usr/libexec/java_home -v 21)

./gradlew :chaos-target-app:bootJar -x test
```

JAR появится в `chaos-target-app/build/libs/chaos-target-app.jar`.

### Шаг 1.4 — Запустить приложение

**Windows (PowerShell):**
```powershell
java -jar chaos-target-app/build/libs/chaos-target-app.jar `
  --spring.datasource.url=jdbc:postgresql://localhost:5433/chaos_target `
  --spring.datasource.username=chaos `
  --spring.datasource.password=chaos
```

**macOS (Terminal/zsh):**
```bash
java -jar chaos-target-app/build/libs/chaos-target-app.jar \
  --spring.datasource.url=jdbc:postgresql://localhost:5433/chaos_target \
  --spring.datasource.username=chaos \
  --spring.datasource.password=chaos
```

### Шаг 1.5 — Проверить эндпоинты

Команды одинаковы для обеих ОС (на macOS `curl` идёт без суффикса `.exe`):

```bash
# Здоровье приложения
curl http://localhost:8081/actuator/health

# Создать item
curl -X POST http://localhost:8081/api/items \
  -H "Content-Type: application/json" \
  -d '{"name": "test-item", "description": "test"}'

# Получить список
curl http://localhost:8081/api/items

# Тест задержки (3 секунды по умолчанию)
curl http://localhost:8081/api/slow

# CPU-нагрузка
curl http://localhost:8081/api/stress
```

> **Windows:** использовать обратный апостроф (`` ` ``) вместо `\` для переноса строк в PowerShell.

---

## Часть 2 — Сборка Docker-образа и пуш в реестр

### Шаг 2.1 — Настроить Docker Desktop для работы с insecure registry

Открыть Docker Desktop → Settings → Docker Engine.

**Windows:**
```json
{
  "insecure-registries": ["registry.local:5000"]
}
```

**macOS (если используется порт 5001):**
```json
{
  "insecure-registries": ["registry.local:5001"]
}
```

Нажать **Apply & Restart**.

> **macOS:** после рестарта Docker Desktop все контейнеры останавливаются — не забудьте перезапустить postgres и registry.

### Шаг 2.2 — Добавить registry.local в hosts

**Windows:**

Открыть `C:\Windows\System32\drivers\etc\hosts` **от имени администратора** (Блокнот → Запуск от администратора → Открыть файл).

Добавить строку:
```
127.0.0.1  registry.local
```

**macOS:**

```bash
sudo sh -c 'echo "127.0.0.1  registry.local" >> /etc/hosts'
```

Или отредактировать вручную:
```bash
sudo nano /etc/hosts
```

Добавить строку `127.0.0.1  registry.local`, сохранить (`Ctrl+O`, `Enter`, `Ctrl+X`).

После внесения изменений на macOS сбросить DNS-кэш:
```bash
sudo dscacheutil -flushcache && sudo killall -HUP mDNSResponder
```

**Проверить (обе ОС):**
```bash
ping registry.local
```

Должен ответить `127.0.0.1`.

### Шаг 2.3 — Убедиться, что реестр запущен

**Windows:**
```bash
docker compose -f docker/docker-compose.dev.yml up -d registry
curl http://registry.local:5000/v2/
```

**macOS (порт 5001):**
```bash
docker compose -f docker/docker-compose.dev.yml up -d registry
curl http://registry.local:5001/v2/
```

Ответ должен быть `{}` — реестр работает.

### Шаг 2.4 — Собрать Docker-образ

Из **корня проекта** (контекст сборки — root, иначе Dockerfile не найдёт gradle wrapper):

**Windows:**
```bash
docker build -t registry.local:5000/chaos-target-app:1.0 -f docker/Dockerfile.target .
```

**macOS (порт 5001):**
```bash
docker build -t registry.local:5001/chaos-target-app:1.0 -f docker/Dockerfile.target .
```

Сборка занимает 2-5 минут при первом запуске (скачивает зависимости).

### Шаг 2.5 — Запушить образ в реестр

**Windows:**
```bash
docker push registry.local:5000/chaos-target-app:1.0
curl http://registry.local:5000/v2/_catalog
```

**macOS (порт 5001):**
```bash
docker push registry.local:5001/chaos-target-app:1.0
curl http://registry.local:5001/v2/_catalog
```

Ответ: `{"repositories":["chaos-target-app"]}`.

---

## Часть 3 — Настройка Minikube

### Шаг 3.1 — Запустить Minikube с поддержкой insecure registry

**Windows:**
```bash
minikube start --insecure-registry="registry.local:5000"
```

**macOS (порт 5001):**
```bash
minikube start --insecure-registry="registry.local:5001"
```

> Флаг `--insecure-registry` нужно передать **при первом запуске**. Если Minikube уже запущен без него — удалить кластер и пересоздать:
> ```bash
> minikube delete
> minikube start --insecure-registry="registry.local:5001"   # macOS
> ```

> **macOS:** если установлен Docker Desktop, Minikube по умолчанию использует Docker driver (`--driver=docker`). Это поведение корректно и дополнительной настройки не требует.

### Шаг 3.2 — Прописать registry.local внутри Minikube

Minikube добавляет в свой `/etc/hosts` запись `host.minikube.internal` — IP хост-машины. Убедиться, что она есть:

```bash
minikube ssh "cat /etc/hosts | grep host.minikube.internal"
```

Запомнить IP из этой строки.

> **Windows и macOS (Docker driver):** обычно `192.168.65.254` — но всегда уточняйте командой выше, так как значение может отличаться.

Добавить `registry.local` с тем же IP (подставить реальный IP вместо `<HOST_IP>`):

```bash
minikube ssh "sudo sh -c 'grep -v registry.local /etc/hosts > /tmp/h && echo <HOST_IP> registry.local >> /tmp/h && cat /tmp/h > /etc/hosts'"
```

> **Важно:** не использовать `sed -i` — в Minikube `/etc/hosts` смонтирован так, что переименование временного файла запрещено (`Device or resource busy`). Команда выше перезаписывает файл напрямую через `cat`.

> **Важно:** не использовать gateway из `ip route` (`192.168.49.1`) — это адрес внутри сети Minikube, а не хост-машина. Нужен именно `host.minikube.internal`.

Проверить:

**Windows:**
```bash
minikube ssh "curl http://registry.local:5000/v2/"
```

**macOS (порт 5001):**
```bash
minikube ssh "curl http://registry.local:5001/v2/"
```

Должен вернуть `{}`.

### Шаг 3.3 — Проверить доступ к образу из Minikube

**Windows:**
```bash
minikube ssh "curl http://registry.local:5000/v2/chaos-target-app/tags/list"
```

**macOS (порт 5001):**
```bash
minikube ssh "curl http://registry.local:5001/v2/chaos-target-app/tags/list"
```

Ответ: `{"name":"chaos-target-app","tags":["1.0"]}`.

---

## Часть 4 — Деплой через chaos-api

### Шаг 4.1 — Запустить chaos-api

> **macOS:** запускайте chaos-api **только локально** (через `./gradlew`), не через Docker Compose. chaos-api использует `~/.kube/config` для подключения к Minikube — этот файл недоступен внутри Docker-контейнера.

**Windows — через Docker Compose (рекомендуется):**
```powershell
docker compose -f docker/docker-compose.dev.yml up -d postgres chaos-api
```

**Windows — локально:**
```powershell
gradlew.bat :chaos-api:bootRun
```

**macOS — только локально:**
```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)

./gradlew :chaos-api:bootRun \
  --args='--spring.datasource.url=jdbc:postgresql://localhost:5433/chaos --spring.datasource.username=chaos --spring.datasource.password=chaos'
```

Swagger UI: `http://localhost:8080/swagger-ui/index.html`

### Шаг 4.2 — Создать docker-compose.yml для chaos-target-app

Файл `docker/test/chaos-target-compose.yml` уже есть в репозитории. При необходимости создать свой:

**Windows (образ с портом 5000):**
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

**macOS (образ с портом 5001):**
```yaml
services:
  chaos-target-app:
    image: registry.local:5001/chaos-target-app:1.0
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

**Windows:**
```powershell
curl.exe -X POST http://localhost:8080/api/v1/chaos/deployments -F "file=@docker/test/chaos-target-compose.yml"
```

**macOS:**
```bash
curl -X POST http://localhost:8080/api/v1/chaos/deployments -F "file=@docker/test/chaos-target-compose.yml"
```

### Шаг 4.4 — Проверить статус деплоя

```bash
curl http://localhost:8080/api/v1/chaos/deployments
```

В ответе должен быть deployment со статусом `RUNNING`.

### Шаг 4.5 — Проверить Pod'ы в Minikube

```bash
kubectl get pods --all-namespaces
kubectl get services --all-namespaces
```

> **Примечание:** при первом деплое `chaos-target-app` может несколько раз перезапуститься (`Error` → `CrashLoopBackOff`), пока `chaos-target-db` не поднимется. Это нормально — Kubernetes сам восстановит под, как только БД будет готова.

---

## Часть 5 — Запуск хаос-экспериментов

После успешного деплоя можно запускать эксперименты. Подставьте реальный `deploymentId` из ответа шага 4.4.

### PodKill — удаление случайного пода

**Windows:**
```powershell
curl.exe -X POST http://localhost:8080/api/v1/chaos/experiments `
  -H "Content-Type: application/json" `
  -d '{\"deploymentId\":\"<UUID>\",\"type\":\"POD_KILL\",\"durationSeconds\":30}'
```

**macOS:**
```bash
curl -X POST http://localhost:8080/api/v1/chaos/experiments \
  -H "Content-Type: application/json" \
  -d '{"deploymentId":"<UUID>","type":"POD_KILL","durationSeconds":30}'
```

Kubernetes автоматически поднимет новый под через ReplicaSet.

### ResourceStress — нагрузка CPU/памяти

**Windows:**
```powershell
curl.exe -X POST http://localhost:8080/api/v1/chaos/experiments `
  -H "Content-Type: application/json" `
  -d '{\"deploymentId\":\"<UUID>\",\"type\":\"RESOURCE_STRESS\",\"durationSeconds\":60,\"cpuLoad\":\"1\",\"memoryLoad\":\"128M\"}'
```

**macOS:**
```bash
curl -X POST http://localhost:8080/api/v1/chaos/experiments \
  -H "Content-Type: application/json" \
  -d '{"deploymentId":"<UUID>","type":"RESOURCE_STRESS","durationSeconds":60,"cpuLoad":"1","memoryLoad":"128M"}'
```

Создаёт stress-под, который грузит 1 CPU ядро и 128 МБ памяти в течение 60 секунд.

### NetworkDelay — блокировка сетевого трафика

**Windows:**
```powershell
curl.exe -X POST http://localhost:8080/api/v1/chaos/experiments `
  -H "Content-Type: application/json" `
  -d '{\"deploymentId\":\"<UUID>\",\"type\":\"NETWORK_DELAY\",\"durationSeconds\":30}'
```

**macOS:**
```bash
curl -X POST http://localhost:8080/api/v1/chaos/experiments \
  -H "Content-Type: application/json" \
  -d '{"deploymentId":"<UUID>","type":"NETWORK_DELAY","durationSeconds":30}'
```

Создаёт NetworkPolicy, блокирующую входящий трафик на 30 секунд, затем удаляет её.

### Проверить статус эксперимента

```bash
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

### Windows (PowerShell)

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

### macOS (Terminal/zsh, реестр на порту 5001)

```bash
# Установить JAVA_HOME (если несколько версий Java)
export JAVA_HOME=$(/usr/libexec/java_home -v 21)

# Запустить окружение
docker compose -f docker/docker-compose.dev.yml up -d postgres registry

# Собрать проект
./gradlew build -x test

# Запустить chaos-api (только локально — нужен доступ к ~/.kube/config)
./gradlew :chaos-api:bootRun \
  --args='--spring.datasource.url=jdbc:postgresql://localhost:5433/chaos --spring.datasource.username=chaos --spring.datasource.password=chaos'

# Собрать и запушить образ target-app
docker build -t registry.local:5001/chaos-target-app:1.0 -f docker/Dockerfile.target .
docker push registry.local:5001/chaos-target-app:1.0

# Проверить реестр
curl http://registry.local:5001/v2/_catalog

# Запустить Minikube
minikube start --insecure-registry="registry.local:5001"

# Прописать registry.local внутри Minikube (192.168.65.254 — уточнить командой ниже)
minikube ssh "cat /etc/hosts | grep host.minikube.internal"
minikube ssh "sudo sh -c 'grep -v registry.local /etc/hosts > /tmp/h && echo 192.168.65.254 registry.local >> /tmp/h && cat /tmp/h > /etc/hosts'"

# Запустить тесты
./gradlew :chaos-api:test

# Остановить всё
docker compose -f docker/docker-compose.dev.yml down
minikube stop
```

---

## Ключевые отличия macOS от Windows

| Аспект | Windows (PowerShell) | macOS (zsh/bash) |
|---|---|---|
| Gradle wrapper | `gradlew.bat` | `./gradlew` |
| Перенос строки в команде | `` ` `` (backtick) | `\` (backslash) |
| curl | `curl.exe` | `curl` |
| JSON в теле запроса | `'{\"key\":\"val\"}'` | `'{"key":"val"}'` |
| Редактирование hosts | Блокнот от администратора | `sudo nano /etc/hosts` |
| Путь к hosts | `C:\Windows\System32\drivers\etc\hosts` | `/etc/hosts` |
| Сброс DNS-кэша после hosts | не требуется | `sudo dscacheutil -flushcache && sudo killall -HUP mDNSResponder` |
| Установка инструментов | installer / winget | `brew install` |
| Порт реестра | `5000` | `5001` (5000 занят AirPlay Receiver) |
| Запуск chaos-api | Docker Compose или локально | **только локально** (нужен `~/.kube/config`) |
| Java 21 в PATH | автоматически | `export JAVA_HOME=$(/usr/libexec/java_home -v 21)` |