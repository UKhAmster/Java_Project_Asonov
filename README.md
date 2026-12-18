# VK API REST client

Консольное приложение на Java 21. Ищет пользователей города через [VK API](https://dev.vk.com/ru/method),
выбирает среди открытых профилей тот, у которого больше всего друзей, и считает статистику по друзьям,
сообществам и записям на стене этого человека. 

Вариант 2, Ростов-на-Дону (`city_id = 119`). Фамилия Асонов: А = 1, 1 % 20 + 1 = 2.

## Запуск

Нужен JDK 21 или новее. Maven ставить не нужно, в проекте есть `./mvnw`.

```bash
cp config.properties.example config.properties   # затем вписать токен в vk.api.token
./mvnw clean package                             # сборка и тесты

java -jar target/vk-api-client.jar               # поиск по городу и статистика
java -jar target/vk-api-client.jar 12345         # статистика для конкретного id
java -jar target/vk-api-client.jar --mock        # без токена, на синтетических данных
```

Токен можно не писать в файл, а передать переменной `VK_API_TOKEN`. Сам `config.properties` лежит
в `.gitignore`. Путь к другому конфигу задаётся через `-Dconfig=/путь/к/файлу`.

### Токен

Нужен пользовательский токен с правами `friends`, `groups`, `wall`, `offline`. С сервисным ключом
`users.search` не работает.

Через vkhost.github.io получить токен не удалось: для VK Admin приходит ответ
`application is blocked`, для Kate Mobile `Service blocked`. К тому же такой токен открывает полный
доступ к аккаунту. Если токена нет, используйте `--mock`.

## Демо-режим `--mock`

```bash
java -jar target/vk-api-client.jar --mock          # весь сценарий за пару секунд
java -jar target/vk-api-client.jar --mock 12345    # любой id, профиль сгенерируется
```

Программа запускает на `127.0.0.1` заглушку `MockVkServer`, которая отвечает в формате `api.vk.com`,
и направляет клиент на неё через `vk.api.base-url`. HTTP-клиент, DTO, статистика и экспорт при этом
те же, что и в обычном режиме.

Заглушка повторяет поведение VK: отдаёт не больше 1000 результатов поиска, на `friends.get` без
`fields` возвращает только id, отвечает ошибками 5, 18, 30 и 260, а при `mock.emulate-rate-limit=true`
ещё и ошибкой 6. Данные генерирует `VkWorld` по `mock.seed`: 80 тысяч жителей с русскими именами,
около трети закрытых профилей, у большинства 50–300 друзей, у единиц до 10 000. Есть сообщества
и посты с лайками, репостами и комментариями. С одним seed данные всегда одинаковые.

Заглушку можно запустить отдельно, например для отладки из IDE:

```bash
java -cp target/vk-api-client.jar org.example.mock.MockVkServer 8080
# в config.properties: vk.api.base-url=http://127.0.0.1:8080/method/, токен любой непустой
```

## Конфигурация

Все параметры с пояснениями есть в [`config.properties.example`](config.properties.example).

| Ключ | По умолчанию | Что задаёт |
|---|---|---|
| `vk.api.token` | | токен (или `VK_API_TOKEN`) |
| `vk.api.version` | `5.199` | версия API |
| `vk.api.base-url` | `https://api.vk.com/method/` | адрес API |
| `vk.api.request-delay-ms` | `350` | пауза между запросами, VK разрешает 3 в секунду |
| `vk.api.max-retries` | `3` | число повторов при временных ошибках |
| `vk.api.timeout-seconds` | `30` | таймаут HTTP |
| `search.city-id`, `search.city-name` | `119`, `Ростов-на-Дону` | город |
| `search.target-users` | `5000` | сколько пользователей собрать |
| `search.age-from`, `search.age-to` | `14`, `80` | диапазон возрастов для поиска |
| `selection.max-candidates` | `0` | сколько открытых профилей проверить, 0 значит все |
| `stats.friends-sample-size` | `50` | размер выборки «первые N друзей» |
| `stats.wall-posts` | `100` | сколько последних записей анализировать |
| `stats.top-cities`, `top-groups`, `top-posts` | `5`, `10`, `3` | размеры топов |
| `export.dir`, `export.csv` | `exports`, `true` | папка экспорта и включение CSV |
| `mock.*` | | параметры демо-режима |

## Методы VK API

Все запросы имеют один вид: `GET https://api.vk.com/method/{method}?{params}&access_token=...&v=...`

| Метод | Параметры | DTO | Зачем |
|---|---|---|---|
| [`users.search`](https://dev.vk.com/ru/method/users.search) | `city`, `sex`, `age_from`, `age_to`, `birth_month`, `offset`, `count` до 1000, `fields=city` | `UserSearchResponse`, `UserSearchResult` | поиск жителей города |
| [`friends.get`](https://dev.vk.com/ru/method/friends.get) | `user_id`, `offset`, `count` до 5000, `fields=city` | `FriendsResponse`, `Friend` | друзья с городами и признаком закрытого профиля |
| [`friends.get`](https://dev.vk.com/ru/method/friends.get) | `user_id`, `count=1` | только `count` | число друзей |
| [`groups.get`](https://dev.vk.com/ru/method/groups.get) | `user_id`, `extended=1`, `fields=members_count,city`, `offset`, `count` до 1000 | `GroupsResponse`, `Group` | сообщества и число участников |
| [`wall.get`](https://dev.vk.com/ru/method/wall.get) | `owner_id`, `filter=all`, `offset`, `count` до 100 | `WallResponse`, `Post`, `Counter` | записи со стены |
| [`users.get`](https://dev.vk.com/ru/method/users.get) | `user_ids`, `fields=city,photo_200` | `User` | имя, если id передан аргументом |

VK отвечает либо `{"response": ...}`, либо `{"error": {...}}`. Эту обёртку разбирает `VkResponse<T>`,
а в классах `XxxResponse` лежит только содержимое `response`: `count` и `items`.

## Структура

```
org.example
├── Main            точка входа
├── config/         AppConfig
├── client/         VkApiClient: HTTP, пауза между запросами, повторы, логи
├── dto/            records для ответов VK
├── service/        VkApiService (методы API), UserCollector, CandidateSelector, StatisticsService
├── stats/          подсчёт статистики, model/ с records отчёта
├── export/         JSON и CSV
├── report/         вывод в консоль
└── mock/           заглушка VK для демо-режима
```

Классы в `stats/` не ходят в сеть: они получают списки DTO и возвращают records. Сервисы работают
с интерфейсом `VkApi`, поэтому в тестах вместо VK подставляется заглушка в памяти.

## Как решены основные задачи

### 5000 пользователей при лимите в 1000

`users.search` не отдаёт больше 1000 результатов на один набор фильтров. `UserCollector` делит поиск
на части по возрасту (ровно N лет) и полу. Если в какой-то части больше 1000 человек, она делится ещё
и по месяцу рождения. Повторы отсекаются по id. Для Ростова хватает нескольких десятков запросов.

### Выбор пользователя

Число друзей `users.search` не возвращает, поэтому для каждого открытого профиля вызывается
`friends.get` с `count=1`. Закрытые профили пропускаются, как советует FAQ задания. При трёх запросах
в секунду проверка примерно 3000 профилей занимает 15–20 минут, прогресс виден в консоли. Для отладки
количество проверяемых профилей можно ограничить через `selection.max-candidates`.

### Статистика

Вся статистика считается на Stream API.

- Друзья: общее число, топ-5 городов, доля закрытых профилей, среднее число друзей у первых 50 друзей.
  Проценты по городам считаются от загруженных друзей, при равенстве города идут по алфавиту. Закрытые
  и удалённые профили среди первых 50 пропускаются, в отчёте видно, по скольким посчитано среднее.
- Сообщества: общее число, топ-10 по `members_count`, средний размер, самое маленькое и самое большое.
  У заблокированных сообществ размера нет, они в расчёт размеров не идут.
- Записи: последние 100, средняя активность (лайки, репосты и комментарии вместе), топ-3, средняя
  длина текста по всем записям, число записей каждого `post_type`, включая нулевые.

Если сообщества или стена скрыты (ошибки 15, 30, 260), отчёт всё равно строится, а раздел
помечается `"available": false`.

### Лимиты и ошибки

Между запросами выдерживается пауза `vk.api.request-delay-ms`. Ошибки VK 6, 9 и 10, ответы HTTP 5xx
и 429 и сетевые сбои повторяются с паузой 1, 2, 4 секунды. Ошибка авторизации 5 останавливает
программу с подсказкой проверить токен. Параметры запроса кодируются через `URLEncoder`.

## Логирование

SLF4J и Logback, файл `logs/vk-api-client.log`, формат `[TIMESTAMP] [LEVEL] [CLASS] - Message`.
Токен в логе заменяется на `***`:

```
[2026-12-17 12:33:32] [INFO] [VkApiClient] - GET https://api.vk.com/method/users.get?user_ids=1&fields=city%2Cphoto_200&access_token=***&v=5.199 -> HTTP 200 (259ms, 278 chars)
[2026-12-17 12:33:32] [ERROR] [VkApiClient] - VK API Error [5]: User authorization failed: invalid access_token (4). (method users.get)
```

## Экспорт

Файлы пишутся в `exports/`, папка в `.gitignore`.

- `statistics_[userId]_[yyyyMMdd_HHmmss].json`: весь отчёт с полями в snake_case.
- `friends_[userId]_[timestamp].csv`: `ID,FirstName,LastName,City,FriendsCount`.
- `groups_[userId]_[timestamp].csv`: `ID,Name,City,MembersCount`.

CSV в UTF-8, экранирование по RFC 4180. `FriendsCount` заполнен только для первых 50 друзей:
для остальных пришлось бы делать отдельный запрос на каждого.

## Тесты

```bash
./mvnw test
```

68 тестов на JUnit 5, настоящий VK не нужен.

- `DtoDeserializationTest`: разбор DTO на JSON из `src/test/resources/json`.
- `VkApiClientTest`: клиент против локального `HttpServer`. Проверяются параметры, кодирование,
  ошибки VK, повтор при ошибке 6, HTTP 500, битый JSON и маскировка токена.
- `UserCollectorTest`, `PaginationTest`, `CandidateSelectorTest`, `StatisticsServiceTest`: сервисы
  на заглушке `FakeVkApi`.
- `MockVkServerTest`: весь сценарий от поиска 5000 пользователей до отчёта через настоящий HTTP-клиент.
  `VkWorldTest` проверяет генератор.
- Подсчёт статистики, экспорт, вывод в консоль, склонения, конфигурация.

## Дополнительные задания

- Stream API во всей статистике, в сборе пользователей и выборе кандидата.
- CSV-экспорт друзей и сообществ.
- 68 тестов.
- Чего в задании не было: демо-режим с заглушкой VK, повторы при временных ошибках, ограничение частоты
  запросов, маскировка токена в логах, токен из переменной окружения, статистика по заданному id,
  fat-jar и Maven Wrapper.
