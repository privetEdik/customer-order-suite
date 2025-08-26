# Customer Order Suite

Мини-набор сервисов для демо бизнес-правил заказов: создание, отложенная обработка, профит/долг клиента, деактивация клиента «на лету», конкурентные сценарии.  
Проект рассчитан на запуск **из IDE** (Docker — только для БД).

## Состав

- **customer-order-service** — основной API (порт `8080`)
- **scenario-runner** — «стрелялка» сценариев для демо гонок и проверок (порт `8081`)
- **docker-compose.yml** — PostgreSQL (и, опционально, Adminer)

## Требования

- Java 21
- Maven 3.9+
- Docker & Docker Compose v2
- IDE: IntelliJ IDEA (рекомендовано)

## Быстрый старт

1) Поднять БД:
```bash
  docker compose up -d
```
docker-compose.yml ожидает Postgres на localhost:5435, БД orders, юзер/пароль app/app.

2) Запустить сервисы из IDE:

- customer-order-service (порт 8080)

- scenario-runner (порт 8081)

3) Проверить OpenAPI:

- JSON: http://localhost:8080/v3/api-docs/public

- UI: http://localhost:8080/swagger-ui.html


## Сценарии (scenario-runner)

`scenario-runner` стреляет в `customer-order-service` по базовому URL (`sim.base-url`, по умолчанию `http://localhost:8080`). Использовал Bruno(можно Postman) для отправки запросов.

Эндпоинты раннера (порт `8081`):

1) POST `http://localhost:8081/simulate/duplicates?n=15`  
- Ожидание: из 15 одинаковых заказов создаётся ровно 1, остальные — 409 (дубль).  
- Результат: счётчики `created/conflicts/errors`.

2) POST `http://localhost:8081/simulate/descending`  
   — Доводит профит потребителя до `−970`, затем стреляет ценами `100..10`.  
   — Ожидание: пройдёт только один (остальные — 409) благодаря резервированию `pending`.

3) a) POST `http://localhost:8081/simulate/deactivate-with-delay?count=20&price=5&deactivateAfterMs=2500`

- Одновременный залп `count` заказов, **деактивация** через `deactivateAfterMs` мс.  
- Ожидание: **смешанный** итог — часть `PROCESSED` (успели до деактивации), часть `REJECTED`.
- Можно добавить/убавить время - это повлияет на соотношение статусов. 

3) б) POST `http://localhost:8081/simulate/deactivate-after-first-processed?count=20&price=5`  
- Деактивация запускается автоматически, как только **первый** заказ завершится `PROCESSED`.  
- Ожидание: обычно 1–несколько `PROCESSED`, остальные `REJECTED` (недетерминировано из-за случайной задержки финализации).

