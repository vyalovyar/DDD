# Соответствие курсовому заданию

В таблице указано, где реализованы обязательные требования проекта FastFood Network.

| Требование задания | Реализация в приложении | Проверка |
|---|---|---|
| Создать и отправить заказ поставщику | `purchasing.domain.PurchaseOrder`, `PurchasingService` | `PurchaseOrderLifecycleTest` |
| Ответ поставщика: подтверждение или отказ | `PurchasingService.confirmBySupplier`, `rejectBySupplier` | Проверяется состояниями закупки |
| Зарегистрировать отгрузку и прибытие | `JpaPurchaseRepository.createDelivery`, `markDeliveryArrived` | Сценарий Purchasing |
| Проверить поставку, принять или вернуть | `PurchasingService.inspect`, `JpaPurchaseRepository.acceptDeliveryLine`, `returnDelivery` | Положительная и отрицательная ветви |
| Оприходовать принятую поставку | Создание `StockBatchEntity` и движения `RECEIPT` в той же транзакции | Уникальный `source_delivery_line_id` предотвращает повторный приход |
| Учитывать партии и сроки годности | `inventory.stock_batches`, `StockBatchEntity` | `InventoryDomainServiceTest` |
| Расходовать по FEFO | `InventoryDomainService.consumeFefo` | Тест ближайшего срока годности и FIFO при одинаковом сроке |
| Запретить расход просроченного и сверх остатка | `StockBatch.isUsableOn`, `consumeFefo`, `InventoryService.consume` | Тест срока годности и отсутствия частичного расхода |
| Списывать просрочку | `InventoryService.writeOffExpired` | API `POST /api/inventory/write-offs/expired` |
| Инвентаризация и корректировка | `InventoryService.createCount`, `completeCount` | Проверка версии партии и поступления новых партий |
| Информировать о критическом запасе | `GET /api/inventory/critical-stock`, экран «Критический запас» | Сверка пригодного остатка с порогом |
| Создать и изменить черновик заказа | `CustomerOrderService`, `CustomerOrder` | `CustomerOrderLifecycleTest` |
| Передать заказ на кухню | `submitToKitchen` | Переход `DRAFT → SUBMITTED` |
| Приготовить позиции и отметить готовность каждой | `markLineReady` | Заказ становится `READY` только после всех позиций |
| Выдать готовый заказ | `CustomerOrderService.complete` | Разрешено только из `READY` |
| Допустимая отмена и запрет после начала приготовления | `CustomerOrder.cancel` | Тесты разрешённой и запрещённой отмены |
| Операционные данные PostgreSQL | Spring Data JPA + Hibernate | Hibernate `ddl-auto: validate`, Flyway |
| Аналитика в ClickHouse | `AnalyticsService` и `completed_order_events` | Отчёт по датам, количеству и сумме |
| Синхронизация PostgreSQL → ClickHouse | Transactional Outbox и `OutboxPublisherService` | `OutboxPublisherServiceTest`, статус Outbox |
| Повторная доставка и восстановление | `available_at`, `attempts`, `last_error`, задержка повторной попытки | Тест успешной отправки и недоступности ClickHouse |
| Повторный учёт исключён | Аналитический запрос группирует по `order_id` | SQL отчёта группирует событие по заказу |
| Единый браузерный интерфейс | Thymeleaf + JavaScript, `templates/index.html` | Все основные сценарии доступны через UI |

## Ограничения текущей версии

- Поставщик имитируется действиями в интерфейсе; внешняя интеграция с реальным поставщиком не требуется.
- Оплата не моделируется.
- Списание ингредиентов по рецептуре при заказе посетителя не реализовано.
- Приёмка в текущей версии применяется ко всей поставке целиком, что соответствует упрощению модели задания.
- Сумма выданных заказов не называется выручкой, так как оплата не моделируется.

Для Orders используется демонстрационный справочник `orders.menu_items`: полноценный контекст Menu не реализуется, но заказ получает справочные название и цену блюда. Цена и название фиксируются в строке заказа при добавлении.
