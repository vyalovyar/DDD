# FastFood Network

Учебное веб-приложение на Java для ресторанной сети. Реализует обязательные контексты курсового проекта: Purchasing, Inventory и Orders, а также аналитическую модель в ClickHouse.

## Технологии

- Java 21+ (проект можно запускать на JDK 26)
- Spring Boot 4.2
- Spring MVC + Thymeleaf
- Spring Data JPA + Hibernate для PostgreSQL
- Официальный ClickHouse JDBC Driver для аналитических запросов
- PostgreSQL 18 — операционные данные
- ClickHouse 26.8 — аналитические данные
- Flyway — миграции PostgreSQL
- JUnit 5, Mockito, ArchUnit — тестирование
- Docker Compose — запуск баз данных

## Запуск

1. Открыть проект в IntelliJ IDEA Ultimate.
2. Создать локальный файл окружения:

```bash
cp .env.example .env
```

3. Запустить PostgreSQL и ClickHouse:

```bash
docker compose up -d
```

4. Запустить приложение:

```bash
mvn spring-boot:run
```

5. Открыть веб-интерфейс:

```text
http://localhost:8080
```

Проверка сервера: `http://localhost:8080/api/health`.

Flyway автоматически применяет новые миграции. Не удаляйте Docker volumes, если нужно сохранить локальные данные. Hibernate настроен в режиме `validate` и проверяет соответствие Java-сущностей существующим таблицам; структуру БД изменяет Flyway. Миграция `V5` приводит `orders.customer_orders.currency` к `VARCHAR(3)`, чтобы тип столбца совпадал с JPA-маппингом.

## Архитектура

Приложение — модульный монолит. Внутри одного Spring Boot приложения есть четыре бизнес-модуля: `purchasing`, `inventory`, `orders`, `analytics`.

Структура модулей использует понятные слои:

```text
module/
├── controller/       # HTTP-контроллеры
├── service/          # сценарии приложения
├── domain/           # бизнес-модели и правила
├── dto/              # запросы и ответы API
├── repository/       # интерфейс хранения (где он нужен)
│   └── jpa/          # реализация репозитория
└── persistence/
    ├── entity/       # JPA-сущности
    └── repository/   # Spring Data JPA
```

### Используемые архитектурные подходы

- **Layered Architecture:** контроллеры, сервисы, домен и хранение разделены по ответственности.
- **Hexagonal Architecture:** в Purchasing сервис зависит от интерфейса `PurchaseRepository`, а `JpaPurchaseRepository` реализует его через Spring Data JPA. Контроллер является входящим адаптером.
- **CQRS:** операционные команды изменяют модель PostgreSQL, аналитический запрос читает отдельную модель ClickHouse. Обычные операционные запросы (текущий заказ и остатки) остаются в PostgreSQL.
- **Transactional Outbox:** завершение заказа и событие `CustomerOrderCompleted` записываются в одной транзакции PostgreSQL. Фоновый обработчик передаёт событие в ClickHouse, повторяет неудачные попытки и сохраняет их состояние.

Layered и Hexagonal Architecture частично пересекаются; в пояснительной записке нужно показать разные принципы каждого подхода и не считать их автоматически двумя независимыми паттернами без согласования с преподавателем.

## Purchasing API

- `GET /api/purchasing/suppliers` — активные поставщики.
- `GET /api/purchasing/products` — активные продукты.
- `GET /api/purchasing/orders` — список закупок.
- `POST /api/purchasing/orders` — создать черновик (`supplierId`).
- `GET /api/purchasing/orders/{id}` — получить закупку.
- `POST /api/purchasing/orders/{id}/lines` — добавить продукт (`productId`, `quantity`).
- `DELETE /api/purchasing/orders/{id}/lines/{productId}` — удалить продукт.
- `POST /api/purchasing/orders/{id}/submit` — отправить поставщику.
- `POST /api/purchasing/orders/{id}/supplier-confirmation` — подтверждение поставщика.
- `POST /api/purchasing/orders/{id}/supplier-rejection` — отказ поставщика.
- `POST /api/purchasing/orders/{id}/ship` — отгрузить.
- `POST /api/purchasing/orders/{id}/arrive` — зафиксировать прибытие.
- `POST /api/purchasing/orders/{id}/inspection` — принять или вернуть поставку.

Для полной приёмки нужно передать `accepted: true` и `lines` со сроком годности каждой строки поставки. Продукция оприходуется в отдельные складские партии. Повторная приёмка блокируется статусом, проверкой строки поставки и уникальным `source_delivery_line_id`.

## Inventory API

- `GET /api/inventory/stock` — сводные остатки всех продуктов.
- `GET /api/inventory/critical-stock` — продукты ниже критического остатка.
- `GET /api/inventory/alerts` — сохранённые активные уведомления менеджера о критическом запасе. Уведомления хранятся в PostgreSQL и не дублируются для одного продукта, пока активны.
- `GET /api/inventory/products/{productId}/batches` — партии продукта.
- `GET /api/inventory/movements` — последние складские движения; необязательный `productId` фильтрует операции.
- `POST /api/inventory/consumptions` — расход по FEFO (`productId`, `quantity`, необязательный `note`).
- `POST /api/inventory/write-offs/expired` — списать партии с истёкшим сроком годности; необязательное тело: `{"asOfDate":"2026-12-20"}`.
- `POST /api/inventory/counts` — начать инвентаризацию.
- `GET /api/inventory/counts/{countId}` — получить инвентаризацию.
- `PUT /api/inventory/counts/{countId}/lines/{lineId}` — записать фактическое количество (`countedQuantity`).
- `POST /api/inventory/counts/{countId}/complete` — проверить версии партий и применить корректировки.

FEFO расходует партии с ближайшим сроком годности. Просроченная на дату ресторана партия не расходуется; срок годности включителен. Перед расходом проверяется общий пригодный остаток, поэтому недостаточный расход не приводит к частичному изменению склада. Инвентаризация сравнивает версию партии с версией на момент подсчёта и отклоняет устаревшую корректировку.

## Orders API

Проверка критического запаса выполняется при расходе и приёмке, после списания и завершения инвентаризации, а также планово раз в минуту. Интервал настраивается параметром `app.inventory.stock-alert-reconcile-ms`. Плановая проверка обнаруживает снижение пригодного остатка из-за наступления срока годности и формирует уведомление, если продукт уже ниже порога. При восстановлении запаса уведомление разрешается; новое создаётся при следующем переходе ниже порога.


- `POST /api/orders` — создать черновик заказа.
- `GET /api/orders` — список заказов.
- `GET /api/orders/{orderId}` — получить заказ.
- `GET /api/orders/kitchen-board` — заказы на кухне и готовые к выдаче.
- `GET /api/orders/{orderId}/history` — история состояний.
- `GET /api/orders/menu` — демонстрационные блюда и цены.
- `POST /api/orders/{orderId}/lines` — добавить позицию (`menuItemId`, `quantity`); цена и название берутся на сервере.
- `PUT /api/orders/{orderId}/lines/{lineId}` — изменить количество (`quantity`).
- `DELETE /api/orders/{orderId}/lines/{lineId}` — удалить позицию.
- `POST /api/orders/{orderId}/submit` — передать непустой заказ на кухню.
- `POST /api/orders/{orderId}/start-preparation` — начать приготовление.
- `POST /api/orders/{orderId}/lines/{lineId}/ready` — отметить позицию готовой.
- `POST /api/orders/{orderId}/complete` — выдать полностью готовый заказ.
- `POST /api/orders/{orderId}/cancel` — отменить до начала приготовления.

Название блюда и цена сохраняются в строке заказа как snapshot. Заказ становится READY только после готовности всех позиций. Оплата и автоматическое списание ингредиентов при оформлении заказа не реализованы — они не входят в обязательный объём задания.

## Analytics и Outbox

- `GET /api/analytics/completed-orders?from=2026-12-01&to=2026-12-31` — отчёт из ClickHouse за период.
- `GET /api/analytics/outbox-status` — количество необработанных, обработанных и повторно отправляемых событий.

При завершении заказа приложение сохраняет его статус, историю и Outbox-событие в одной транзакции PostgreSQL. Планировщик опрашивает Outbox каждые 5 секунд и отправляет события в ClickHouse. Целевая задержка обновления аналитики в штатном режиме — до 10 секунд. При ошибке событие остаётся необработанным и получает время следующей попытки: 5, 10, 15 и далее секунд, максимум 300 секунд. После восстановления ClickHouse доставка возобновляется автоматически. Отчёт группирует записи ClickHouse по `order_id`, поэтому повторная доставка одного события не увеличивает число заказов и сумму.

Период отчёта определяется по времени выдачи в часовом поясе ресторана (`RESTAURANT_TIMEZONE`, по умолчанию Europe/Moscow). Общая сумма заказов не является выручкой: оплата не моделируется.

## Демо-данные

Миграция `V2` создаёт учебного поставщика и три складских продукта: картофель, говядину и булочку для бургера. Миграция `V4` добавляет демонстрационное меню: бургеры, картофель фри и напиток. Полноценный контекст Menu не реализуется; справочник нужен только для оформления заказа.

## Тесты

```bash
mvn clean test
```

Архитектурные тесты проверяют, что Domain не зависит от Spring/JPA, контроллеры не обращаются к репозиториям, а сервисы не зависят от контроллеров и JPA-адаптера Purchasing.

## Материалы для пояснительной записки

- `ARCHITECTURE.md` и `docs/ARCHITECTURE_DECISIONS.md` — описание архитектуры, альтернатив и обоснование решений.
- `docs/REQUIREMENTS.md` и `docs/REQUIREMENTS_TRACEABILITY.md` — требования, допущения и связь требований с кодом.
- `docs/DEMO_SCENARIOS.md` — последовательность демонстрации для защиты.
- Архитектурные диаграммы и диаграммы бизнес-процессов находятся в `docs/diagrams/` (PlantUML). Исходные EventStorming-схемы предоставлены преподавателем и повторно не моделируются.
