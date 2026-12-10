# Car Rental

Учебный backend аренды автомобилей на Java 21. Пользователь регистрируется, выбирает машину и период, получает счёт и завершает аренду. Отдельные сервисы отвечают за каталог, бронирования, платежи и уведомления. Оплата моделируется локальным изменением статуса.

[Спецификация и ограничения](docs/specification.md) · [Контракт OpenAPI 3 для импорта в Postman или Swagger Editor](docs/openapi.json)

## Архитектура

Проект собирается в шесть Spring Boot-приложений. REST-запросы клиента проходят через API Gateway. Шлюз проверяет access-токен для защищённых маршрутов и направляет запрос сервису, который отвечает за ресурс. Изменения, затрагивающие несколько сервисов, распространяются через Kafka.

```mermaid
flowchart LR
    client["Клиент / Swagger UI"] -->|HTTP| gw["API Gateway"]
    gw -->|/auth, /users| users["User Service · профили и токены"]
    gw -->|/cars| cars["Car Service · каталог и статус машин"]
    gw -->|/booking| booking["Booking Service · периоды и стоимость аренды"]
    gw -->|/payments| payments["Payment Service · счета и оплата"]
    booking <--> kafka["Kafka"]
    payments <--> kafka
    kafka --> cars
    kafka --> notify["Notification Service"]
    notify -->|SMTP| mail["Mailpit"]
    notify -->|STOMP| subscriber["Подписчик уведомлений"]
```

В локальном стенде один экземпляр PostgreSQL обслуживает четыре отдельные базы. User Service хранит пользователей и refresh-токены в `users`, Car Service ведёт каталог в `cars`, Booking Service записывает брони в `bookingdb`, Payment Service хранит счета в `payments`. Каждый из этих сервисов применяет миграции к своей базе.

Например, `POST /booking` возвращает `202 Accepted` после создания брони. Booking Service публикует запрос на выставление счёта в `payment.requests`. Payment Service создаёт счёт и публикует `payment.new`. Это событие читают два сервиса: Booking Service добавляет `paymentId` к брони, а Notification Service отправляет уведомление. Поэтому в первом ответе на создание брони `paymentId` может быть пустым.

### Как устроен код

Сервисы пользователей, автомобилей, бронирования и платежей разделены на четыре Maven-модуля. На примере [booking-service](booking-service):

| Модуль | Что в нём искать |
| --- | --- |
| [booking-web](booking-service/booking-web) | REST-контроллеры, входные и выходные DTO, проверка HTTP-запросов и точка запуска сервиса. |
| [booking-application](booking-service/booking-application) | Сценарии создания и завершения брони, расчёт стоимости, отмена по тайм-ауту и публикация событий. |
| [booking-domain](booking-service/booking-domain) | Модель брони, доменные события и интерфейс репозитория `BookingRepository`. |
| [booking-infrastructure](booking-service/booking-infrastructure) | Реализация репозитория, JPA-сущности, SQL-миграции и обработчики входящих событий об оплате. |

[common-module](common-module) собирается в библиотеку с общими DTO, типами событий, статусами и классами для работы с JWT. [API Gateway](api-gateway) и [Notification Service](notification-service) собираются как отдельные приложения без такого деления на слои.

## Инструменты и их назначение

| Инструмент | Для чего используется в проекте |
| --- | --- |
| Java 21, Spring Boot, Maven | На Java написаны сервисы. Spring Boot запускает каждый из них как самостоятельное приложение, Maven собирает модули в порядке зависимостей, выполняет тесты и упаковывает исполняемые JAR. |
| Spring Cloud Gateway, WebFlux | Принимают HTTP-запросы на порту 8081 и маршрутизируют их к четырём REST-сервисам. |
| Spring MVC, Jakarta Validation | Контроллеры принимают JSON и проверяют входные DTO, например даты начала и окончания аренды. |
| Spring Security, JJWT | Spring Security проверяет права пользователя и доступ к ресурсу. JJWT подписывает и проверяет JWT. |
| PostgreSQL 16, Spring Data JPA, Hibernate | PostgreSQL хранит данные и запрещает пересечение активных броней одной машины. Spring Data JPA предоставляет репозитории, Hibernate связывает Java-сущности с таблицами. |
| Flyway | При старте сервиса последовательно применяет версионные SQL-миграции, включая ограничение на пересечение периодов. |
| Apache Kafka, Spring Kafka, ZooKeeper | Kafka передаёт события между сервисами. Код публикует их через `KafkaTemplate` и принимает через `@KafkaListener`. ZooKeeper координирует брокер в конфигурации Compose. |
| Spring Mail, Mailpit, WebSocket/STOMP и SockJS | Сервис уведомлений отправляет письма через SMTP в локальный Mailpit и публикует сообщения для подписчиков `/topic/notifications`. SockJS предоставляет клиенту транспорт для STOMP-соединения. |
| OpenAPI 3, springdoc, Swagger UI | OpenAPI описывает контракт. На шлюзе springdoc предоставляет Swagger UI, который загружает общий контракт и позволяет выполнить запрос с токеном пользователя. |
| JUnit 5, Mockito | Модульные тесты проверяют бизнес-правила. Mockito подменяет зависимости, например репозиторий и Kafka, поэтому для этих тестов не требуется запускать контейнеры. |
| Docker Compose | Запускает шесть приложений и инфраструктуру в общей сети, подключает тома для данных и публикует локальные порты шлюза, уведомлений и почтового интерфейса. |

## Запуск с нуля

Нужны Git, JDK 21, Maven 3.9 и работающий Docker Engine в режиме Linux-контейнеров с Compose v2. Сборка скачивает библиотеки из Maven Central, Compose загружает образы при первом запуске. Для клонирования нужен доступ к репозиторию.

```sh
git clone https://github.com/MIGHits/car-rental-backend.git
cd car-rental-backend
mvn -version
mvn clean verify
```

В выводе `mvn -version` проверьте Java 21. Выполняйте остальные команды из каталога с корневым `pom.xml`. Compose использует шесть JAR из каталогов `target`, поэтому дождитесь `BUILD SUCCESS`.

Один раз создайте локальный `.env` в корне. Сохраните его для следующих запусков с тем же томом PostgreSQL. В PowerShell:

```powershell
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
function New-LocalSecret {
    $bytes = New-Object byte[] 32
    $rng.GetBytes($bytes)
    [Convert]::ToBase64String($bytes)
}
if (Test-Path .env) { throw 'Файл .env уже существует' }
@("JWT_SECRET=$(New-LocalSecret)", "DB_PASSWORD=$(New-LocalSecret)") | Set-Content .env -Encoding ascii
$rng.Dispose()
```

В Bash с OpenSSL:

```bash
( set -C; printf 'JWT_SECRET=%s\nDB_PASSWORD=%s\n' "$(openssl rand -hex 32)" "$(openssl rand -hex 24)" > .env )
```

Запустите стек и проверьте состояние:

```sh
docker compose --env-file .env -f docker/docker-compose.yml up -d
docker compose --env-file .env -f docker/docker-compose.yml ps
```

При первом старте PostgreSQL создаст четыре базы, Flyway применит миграции, а сервисы подключатся к Kafka. После запуска откройте [каталог автомобилей](http://localhost:8081/cars). На новой базе ответом будет `[]` и HTTP 200. [Проверка шлюза](http://localhost:8081/actuator/health) показывает состояние самого шлюза. Письма появляются в [локальном почтовом ящике Mailpit](http://localhost:8025).

## Swagger UI

После запуска проекта откройте [Swagger UI](http://localhost:8081/swagger-ui.html). В нём собраны все 30 операций API с параметрами, схемами запросов и ответов. Чтобы попробовать публичный запрос, выберите `GET /cars`, нажмите **Try it out**, затем **Execute**.

Для защищённых операций выполните `POST /users/register` или `POST /auth/login`. Скопируйте `accessToken` из ответа, нажмите **Authorize** и вставьте токен без префикса `Bearer`.

## Логи и остановка

```sh
docker compose --env-file .env -f docker/docker-compose.yml logs --tail 100 gateway users booking payments
docker compose --env-file .env -f docker/docker-compose.yml down
```

Если шлюз отвечает `502` или `503` сразу после старта, проверьте логи целевого сервиса и дождитесь завершения миграций. Ошибка вида `Unable to access jarfile` означает, что контейнер не видит собранный JAR. Проверьте результат `mvn clean verify` и путь к артефакту в Compose. Данные PostgreSQL сохраняются в именованном томе `pgdata`.
