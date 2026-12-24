# Media Portal

Учебное REST API для управления статьями, видео и подкастами с эпизодами. Данные хранятся в PostgreSQL, а Flyway применяет миграции при запуске приложения.

## Требования

- Для запуска всего проекта в контейнерах нужны Docker и Docker Compose v2.
- Для запуска из IntelliJ IDEA и выполнения тестов нужны JDK 21 и Docker. Gradle запускается через Wrapper из репозитория.

## Запуск в Docker

```bash
git clone https://github.com/zlefka/media-portal.git
cd media-portal
docker compose up --build -d
```

Первая сборка скачивает зависимости и образы. Готовность приложения можно проверить по строке `Started MediaPortalApplication` в логах.

```bash
docker compose ps
docker compose logs -f app
```

Чтобы выйти из просмотра логов, нажмите Ctrl+C. Контейнеры продолжат работу.

| Что открыть | Адрес |
| --- | --- |
| Базовый URL API | `http://localhost:8080/api/v1` |
| Список статей для проверки запуска | [GET /api/v1/articles](http://localhost:8080/api/v1/articles) |
| Swagger UI | [localhost:8080/swagger-ui/index.html](http://localhost:8080/swagger-ui/index.html) |
| OpenAPI JSON работающего приложения | [localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs) |

Для остановки выполните `docker compose down`. Данные PostgreSQL сохраняются в томе Compose. При запуске обновлённого приложения Flyway применяет миграцию V4 и сохраняет ранее записанные длительности.

### Запуск из IntelliJ IDEA

Выберите JDK 21 в настройках проекта и Gradle JVM. Если приложение запущено в Compose, освободите порт командой `docker compose stop app`. Затем запустите PostgreSQL и приложение.

```bash
docker compose up -d --wait db
./gradlew bootRun
```

В IntelliJ IDEA вместо `bootRun` можно запустить класс `ru.mediaportal.MediaPortalApplication`. По умолчанию приложение подключается к PostgreSQL на `localhost:5433`.

## API и файлы для проверки

- [OpenAPI 3.1](docs/openapi.json) — экспорт из `/v3/api-docs`.
- [Postman-коллекция](postman/media-portal.postman_collection.json) — 15 запросов с примерами JSON и проверками ответов.

В таблице `{resource}` — это `articles`, `videos` или `podcasts`.

| Метод | Путь | Результат |
| --- | --- | --- |
| POST | `/api/v1/{resource}` | `201 Created`, JSON созданной записи и заголовок `Location` |
| GET | `/api/v1/{resource}` | `200 OK`, массив записей |
| GET | `/api/v1/{resource}/{id}` | `200 OK`, запись по идентификатору |
| PUT | `/api/v1/{resource}/{id}` | `200 OK`, обновлённая запись |
| DELETE | `/api/v1/{resource}/{id}` | `204 No Content` |

При обновлении отправляйте полный JSON записи. Дата публикации статьи передаётся в формате `YYYY-MM-DD`. Длительность видео и эпизодов указывается в секундах в поле `durationSec` и должна быть больше нуля. Можно передать целое JSON-число `120` или дробное `120.125`.

Для подкаста в `PUT` передаётся полный желаемый список `episodes`. Поле `number` — положительный целый номер, уникальный в пределах подкаста. Эпизоды в ответе идут по возрастанию номера.

После изменения API можно заново сохранить OpenAPI из запущенного приложения.

```bash
curl -fsS http://localhost:8080/v3/api-docs -o docs/openapi.json
```

## Тесты

При работающем Docker выполните из корня проекта:

```bash
./gradlew test
```

В Windows используйте `gradlew.bat test`. Модульные тесты проверяют сервисы и валидацию URL. Интеграционные тесты используют Spring MockMvc и PostgreSQL, который запускается через Testcontainers. HTML-отчёт создаётся в `build/reports/tests/test/index.html`.

## Демонстрация в Postman

1. Запустите приложение и импортируйте [коллекцию](postman/media-portal.postman_collection.json) через **Import** в Postman. В переменной `baseUrl` уже указан `http://localhost:8080`. Если порт изменён, обновите значение переменной.
2. Выберите **Run collection** и запустите все запросы в исходном порядке. В каждой из трёх папок сначала создаётся запись, затем выполняются чтение списка, чтение по `id`, обновление и удаление. `POST` сохраняет полученный `id` для следующих запросов.
3. Откройте ответ на создание видео и проверьте, что `durationSec` сохранилось как `90.125`. В папке **Подкасты** запрос создания отправляет эпизоды в порядке `2, 1`, а ответ возвращает `1, 2` с дробной длительностью. После обновления в ответе остаются эпизоды `2, 3`. Последний запрос в папке удаляет демонстрационный подкаст.
4. Чтобы показать `404 Not Found`, возьмите `id` из ответа на создание подкаста и после завершения прогона отправьте в Swagger UI `GET /api/v1/podcasts/{id}` с этим значением. В JSON будет код `RESOURCE_NOT_FOUND`.
5. Чтобы показать валидацию, отправьте `POST /api/v1/videos` с примером ниже через Swagger UI. Ожидается `400 Bad Request` с кодом `VALIDATION_FAILED` и полем `durationSec` в массиве `errors`.

```json
{
  "title": "Демо: проверка длительности",
  "url": "https://example.com/videos/api.mp4",
  "durationSec": 0
}
```
