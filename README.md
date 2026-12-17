# Что приготовить?

Учебный MVP по кейсу БД №4: пользователь выбирает продукты, приложение ранжирует рецепты по доле совпавших ингредиентов. Каталог можно просматривать и редактировать. [Техническое задание](SPEC.md).

Java 21 · Spring Boot · Maven · PostgreSQL · Flyway · HTML/CSS/JavaScript. Приложение и API работают на одном адресе. В демонстрационной БД 24 ингредиента и 10 рецептов.

## Запуск

С установленным Docker и запущенным Docker Engine:

```shell
docker compose up --build -d
```

Открыть <http://localhost:8080>. Остановка: `docker compose down`. Данные PostgreSQL сохраняются в Docker volume; не удаляйте volume, если хотите сохранить каталог.

Без Docker нужны JDK 21 и доступ к Maven Central при первой сборке. Установите `JAVA_HOME` на каталог JDK, затем:

```powershell
.\mvnw.cmd spring-boot:run
```

На Linux/macOS: `sh mvnw spring-boot:run`. Этот режим использует H2 в `data/recipes`, данные сохраняются между запусками. PostgreSQL включается профилем `postgres` и переменными `DB_URL`, `DB_USER`, `DB_PASSWORD`. Локальный сервер слушает только loopback. Порт меняется через `PORT`.

## Проверки

```powershell
.\mvnw.cmd -B -ntp verify
python scripts/metrics.py --label local --output reports/local/metrics.json
node --check src/main/resources/static/app.js
```

Отчёт покрытия: `target/site/jacoco/index.html`. JaCoCo проверяет минимум 60% строк каждой компоненты `*Service`/`*Matcher`. Форматирование: `.\mvnw.cmd spotless:apply`; проверка входит в `verify`. Python нужен только для отчёта метрик, Node — только для проверки JavaScript.

## REST API

| Метод | Путь | Результат |
|---|---|---|
| GET | `/api/ingredients` | Каталог ингредиентов `{id,name}` |
| GET | `/api/recipes` | Все рецепты |
| GET | `/api/recipes/{id}` | Один рецепт, 404 если отсутствует |
| POST | `/api/recipes` | Создание, 201 и Location |
| PUT | `/api/recipes/{id}` | Полная замена полей рецепта |
| DELETE | `/api/recipes/{id}` | Удаление, 204 |
| POST | `/api/search` | Отсортированные совпадения |
| GET | `/actuator/health` | Состояние приложения |

Поиск:

```shell
curl -H "Content-Type: application/json" -d '{"ingredientIds":[1,2,3]}' http://localhost:8080/api/search
```

Создание или обновление:

```json
{"title":"Омлет","instructions":"Взбейте и обжарьте.","cookingMinutes":10,"ingredientIds":[1,2]}
```

Рецепт содержит `id`, `title`, `instructions`, `cookingMinutes`, `ingredients:[{id,name}]`. Элемент результата поиска содержит `recipe`, `matchedCount`, `totalCount`, `matchPercentage` и `missingIngredients`. Процент округлён до одного знака; сортировка использует точную долю, затем название и id. Пустой поиск возвращает `[]`, повторения продуктов не увеличивают совпадение, неизвестные id дают 400. Ошибка: `{"message":"...","errors":{}}`; для ошибок полей `errors` содержит названия полей.

Это локальное учебное приложение: управление каталогом не требует входа. Для публикации в интернете потребуются авторизация и разграничение прав. Внешние рецептурные API, количества и замены ингредиентов в ТЗ не входят.
