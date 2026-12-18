# Что приготовить?

Учебный MVP по кейсу БД №4: пользователь выбирает продукты, приложение ранжирует рецепты по доле совпавших ингредиентов. Каталог можно просматривать и редактировать. [Техническое задание](SPEC.md).

Java 21 · Spring Boot · Maven · PostgreSQL · Flyway · HTML/CSS/JavaScript. Приложение и API работают на одном адресе. В демонстрационной БД 24 ингредиента и 10 рецептов.

Текущая версия: 72 теста без ошибок, 100% покрытия строк шести проверяемых компонентов, 95,79% строк Java. Checkstyle, Spotless, ESLint и Prettier пройдены. [Метрики](reports/review/metrics.json), [тесты](reports/review/tests.json), [PostgreSQL — 17 проверок](reports/review/postgres-smoke.json), [браузер — 7 проверок](reports/review/ui-smoke.json).

## Архитектура

Пакеты Java разделены по ответственности: controller, service, repository, model, dto, mapper и exception. RecipeMatcher вычисляет совпадения на доменной модели, RecipeMapper формирует ответы API, RecipeService отвечает за CRUD, IngredientService — за каталог ингредиентов, RecipeSearchService — за поиск. Контроллеры разделены по соответствующим сценариям.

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
python scripts/metrics.py --label final --output reports/local/metrics.json --confirmed-defects 0
npm ci
npm run lint
npm run format:check
```

Отчёт покрытия: `target/site/jacoco/index.html`. JaCoCo проверяет минимум 60% строк каждой компоненты `*Service`/`*Matcher`/`*Resolver`/`*Mapper`. Checkstyle проверяет Java-код, Spotless — форматирование; обе проверки входят в `verify`. Исправить форматирование: `.\mvnw.cmd spotless:apply`. Python нужен для вспомогательных скриптов, Node 24 — для ESLint, Prettier и браузерного smoke. Перед первой проверкой выполните `npm ci`. Исправление форматирования frontend: `npm run format`.

Общая команда локально и в CI после `npm ci`: `python scripts/verify.py` (нужны JDK 21, Python 3 и Node 24). В рабочем клоне hook установлен и [проверен через Git](reports/github/pre-commit.json). Для нового клона установите `pre-commit` в виртуальное окружение и выполните `pre-commit install`; конфигурация [.pre-commit-config.yaml](.pre-commit-config.yaml) запускает ту же команду.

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

## Отчёты и защита

- [Метрики и методика измерения](ANALYSIS.md).
- [Code review: 19 замечаний](REVIEW.md).
- [Рефакторинг и отдельные исправления](REFACTORING.md).
- [Приоритетный бэклог и оставшиеся шаги сдачи](TODO.md).
- [Презентация к защите: 5 слайдов в PDF](presentation.pdf).
- [Исходный MVP](snapshots/mvp-source.zip), [контрольная сумма](snapshots/mvp-source.sha256), [манифест файлов](snapshots/mvp-source.manifest.json).
- [Исходные метрики](reports/mvp/metrics.json) и [итоговые метрики](reports/final/metrics.json).

## GitHub и CI

[![Quality](https://github.com/AlexanderTaran73/recipe-matcher/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/AlexanderTaran73/recipe-matcher/actions/workflows/ci.yml)

Исходный MVP сохранён в [ветка mvp](https://github.com/AlexanderTaran73/recipe-matcher/tree/mvp), [история PR](https://github.com/AlexanderTaran73/recipe-matcher/pulls?q=is%3Apr+is%3Amerged). Репозиторий создан 17 декабря после локальной разработки 16 декабря. История импортирована из сохранённого снимка и разделена на PR по задачам. `main` защищена обязательными проверками `quality` и `postgres-smoke`; прямые изменения и принудительные push запрещены. Ветка `mvp` заблокирована для изменений. [Настройки защиты](reports/github/branch-protection.json) и [история проверенных PR](reports/github/pull-requests.json) сохранены.

[Успешный запуск GitHub Actions первой версии рефакторинга](https://github.com/AlexanderTaran73/recipe-matcher/actions/runs/50008146804) — 61 тест, Checkstyle без ошибок, покрытие выше порога, 13 проверок API PostgreSQL. Сохранены [логи quality](reports/github/quality.log), [логи PostgreSQL](reports/github/postgres-smoke.log) и [результат запуска](reports/github/run.json).

После двух сбоев загрузки Maven Wrapper на GitHub Runner CI использует предустановленный Maven с выводом его версии и кэшем зависимостей. Локальный запуск по-прежнему использует Maven Wrapper 3.9.9. Оба режима выполняют `clean verify`, ESLint и Prettier. CI также запускает браузерные сценарии на PostgreSQL; сборка Docker использует закреплённые образы и кэш GitHub Actions.

В опубликованных локальных отчётах обезличены пути и идентификаторы рабочей машины, а из Surefire XML исключены избыточные значения системного пути поиска библиотек. [Манифест публикации](reports/publication.json) сохраняет исходные и опубликованные контрольные суммы. Все численные показатели сохранены; архив исходного MVP неизменен. Git нормализует окончания строк в соответствии с `.gitattributes`.
