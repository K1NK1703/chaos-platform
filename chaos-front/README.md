# chaos-front

Веб-интерфейс платформы chaos-platform. Три страницы:
- **Деплойменты** — список, загрузка `docker-compose.yml`, удаление, переход к метрикам
- **Эксперименты** — фильтр по деплойменту, запуск (POD_KILL / NETWORK_DELAY / RESOURCE_STRESS), история
- **Метрики** — uptime/MTTR/MTBF/error-rate по экспериментам, графики (Recharts)

## Стек

- React 18 + Vite 5 + TypeScript 5
- Ant Design 5 (UI), Recharts (графики), axios (HTTP), react-router-dom 6
- `openapi-typescript` для генерации TS-типов из спек `chaos-api-spec`

## Запуск

```bash
npm install
npm run gen:api    # сгенерировать src/api/generated/*.d.ts из YAML-спек
npm run dev        # http://localhost:5173, запросы /api проксируются на http://localhost:8080
```

Перед запуском поднять `chaos-api` (порт 8080) и зависимости из `docker/docker-compose.dev.yml`.

## Сборка

```bash
npm run build      # tsc -b && vite build → dist/
npm run preview    # отдать собранную сборку локально
```

## Конфигурация

- **Vite proxy** (`vite.config.ts`) перенаправляет `/api/*` на `http://localhost:8080` — в dev CORS не нужен.
- **CORS на бэкенде** — `WebCorsConfig` в `chaos-api` разрешает `http://localhost:5173` по умолчанию.
  Изменить через `chaos.cors.allowed-origins` (запятая-разделённый список).

## Структура

```
src/
  api/
    generated/         # сгенерированные TS-типы (в .gitignore)
    types.ts           # ре-экспорт нужных типов из generated/
    client.ts          # axios + ChaosApiError
    deployments.ts     # service-методы для /api/v1/chaos/deployments
    experiments.ts     # service-методы для /api/v1/chaos/experiments
    metrics.ts         # service-методы для /api/v1/chaos/metrics
  components/
    StatusTag.tsx
  pages/
    DeploymentsPage.tsx
    ExperimentsPage.tsx
    MetricsPage.tsx
  utils/
    format.ts          # форматирование дат/процентов/секунд
  App.tsx              # layout + роуты
  main.tsx             # entrypoint, ConfigProvider, BrowserRouter
```

## Регенерация типов

При изменении OpenAPI-спек в `chaos-api-spec/src/main/resources/openapi/` запустить:

```bash
npm run gen:api
```
