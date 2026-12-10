# Car Rental

Учебный backend аренды автомобилей на Java 21. Пользователь регистрируется, выбирает машину и период, получает счёт и завершает аренду. Отдельные сервисы отвечают за каталог, бронирования, платежи и уведомления. Оплата моделируется локальным изменением статуса.

[Спецификация и ограничения](docs/specification.md) · [Контракт OpenAPI 3 для импорта в Postman или Swagger Editor](docs/openapi.json)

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

## Первая аренда в PowerShell

Команды создают нового клиента и автомобиль. Первый запрос к бронированию возвращает `202`. Идентификатор счёта появится после обработки события Kafka.

```powershell
$api = 'http://localhost:8081'
$suffix = [guid]::NewGuid().ToString('N').Substring(0,8)
$user = @{ email = "client-$suffix@example.org"; username = "client-$suffix"; password = [guid]::NewGuid().ToString('N') }
$tokens = Invoke-RestMethod "$api/users/register" -Method Post -ContentType application/json -Body ($user | ConvertTo-Json)
$auth = @{ Authorization = "Bearer $($tokens.accessToken)" }
$vehicle = @{ make = 'Toyota'; model = 'Camry'; plateNumber = "T-$suffix" }
$car = Invoke-RestMethod "$api/cars" -Method Post -Headers $auth -ContentType application/json -Body ($vehicle | ConvertTo-Json)
$from = [DateTime]::UtcNow.AddDays(1)
$period = @{ carId = $car.id; rentFrom = $from.ToString('o'); rentTo = $from.AddHours(2).ToString('o') }
$booking = Invoke-RestMethod "$api/booking" -Method Post -Headers $auth -ContentType application/json -Body ($period | ConvertTo-Json)
$url = "$api/booking/$($booking.id)"
function Wait-Booking($field, $expected) {
    for ($i = 0; $i -lt 60; $i++) {
        $current = Invoke-RestMethod $url -Headers $auth
        if ($current.$field -and (!$expected -or $current.$field -eq $expected)) { return $current }
        Start-Sleep 1
    }
    throw "Состояние бронирования не обновилось за 60 секунд: $field"
}
$booking = Wait-Booking 'paymentId' $null
Invoke-RestMethod "$api/payments/$($booking.paymentId)/pay" -Method Post -Headers $auth
$booking = Wait-Booking 'status' 'PAID'
Invoke-RestMethod "$url/finish" -Method Post -Headers $auth
```

В ответе на последний запрос ожидается статус `COMPLETED`. Для двух часов сумма составит `2000`. История пользователя доступна по `GET /booking/history/me`.

## Логи и остановка

```sh
docker compose --env-file .env -f docker/docker-compose.yml logs --tail 100 gateway users booking payments
docker compose --env-file .env -f docker/docker-compose.yml down
```

Если шлюз отвечает `502` или `503` сразу после старта, проверьте логи целевого сервиса и дождитесь завершения миграций. Ошибка вида `Unable to access jarfile` означает, что контейнер не видит собранный JAR. Проверьте результат `mvn clean verify` и путь к артефакту в Compose. Данные PostgreSQL сохраняются в именованном томе `pgdata`.
