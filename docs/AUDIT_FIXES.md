# Исправления по результатам аудита

## 1. Согласование типа currency

В PostgreSQL миграция V1 создавала `orders.customer_orders.currency` как `CHAR(3)`.
JPA-сущность использует Java `String`, для которого Hibernate ожидает `VARCHAR(3)`.

Исправление: добавлена миграция V5, переводящая столбец в `VARCHAR(3)`. В сущности
`CustomerOrderEntity` удалён `columnDefinition = "char(3)"`; оставлено `length = 3`.
Существующие значения, например `RUB`, сохраняются через `BTRIM`.

## 2. Тест аналитики

Запрос ClickHouse вызывается с явным массивом параметров `Object[]`. Тест теперь
мокирует и проверяет именно varargs-массив, а не отдельные аргументы перегруженного
метода `JdbcTemplate.queryForMap`. Дополнительно чтение результата учитывает регистр
названий колонок, что повышает совместимость с JDBC-драйверами.

## 3. Проверка после обновления

Выполнить из корня проекта:

```bash
mvn clean test
mvn spring-boot:run
```

При запуске Flyway должен применить V5, после чего Hibernate должен пройти `ddl-auto: validate`.
Отдельно проверить тип столбца:

```bash
docker compose exec postgres psql -U fastfood -d fastfood -c \
  "SELECT column_name, data_type, character_maximum_length FROM information_schema.columns WHERE table_schema='orders' AND table_name='customer_orders' AND column_name='currency';"
```

Ожидается `character varying`, длина `3`.

Проверить тест аналитики отдельно:

```bash
mvn -Dtest=AnalyticsServiceTest test
```
