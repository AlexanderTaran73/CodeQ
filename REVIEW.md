# Code review исходного MVP

Всего по трём этапам ревью зафиксировано 19 замечаний. Последние семь приведены в [повторном ревью](#повторное-ревью-текущей-реализации-r13r19).

Проверена версия из [неизменяемого архива MVP](snapshots/mvp-source.zip). Для проверки происхождения сохранены [SHA-256 архива](snapshots/mvp-source.sha256) и [манифест файлов](snapshots/mvp-source.manifest.json). Проверка выполнена 16 декабря 2026 года.

Все номера строк ниже относятся **к файлам внутри архива**, после первоначального форматирования и до исправлений и рефакторинга. Ссылки «Текущий код» открывают соответствующие файлы рабочей версии; их номера строк могут отличаться. Исходный код доступен в [ветка mvp](https://github.com/AlexanderTaran73/recipe-matcher/tree/mvp), [история PR](https://github.com/AlexanderTaran73/recipe-matcher/pulls?q=is%3Apr+is%3Amerged).

Найдено 10 замечаний: критических — 0, важных — 5, рекомендательных — 5. Подтверждённый поведенческий дефект исходной метрики — **один, R01**. Проблемы сопровождения, проверок и воспроизводимости не приравниваются к дефектам при расчёте плотности. R08 классифицирован в исходном подсчёте как пробел контракта, а не второй воспроизведённый дефект.

Исходный `verify` прошёл: 38 тестов. [Исходные метрики](reports/mvp/metrics.json): 404 приблизительных SLOC production Java, максимум цикломатической сложности обычного метода — 5, покрытие строк и ветвей `RecipeService` — 100%. Основания для изменений — конкретные обязанности, повторения и план загрузки данных; высокий процент покрытия сам по себе их не устраняет. Термин God Class к этому небольшому классу не применяется.

## Статусы решений

| ID | Приоритет | Тип | Состояние |
| --- | --- | --- | --- |
| R01 | P1, важное | Поведенческий дефект | Исправлено отдельно; локальная API-регрессия и внешний HTTP-прогон на PostgreSQL прошли |
| R02 | P1, важное | План загрузки данных | Fetch-план и H2-тест прошли: 11 запросов MVP против 1 текущего; функциональная проверка PostgreSQL также прошла |
| R03 | P2, важное | Разделение обязанностей | Выделены matcher, mapper и resolver; исходные сценарии и новые тесты прошли |
| R04 | P2, рекомендательное | Long Method | Поиск разделён на именованные операции; тесты прошли |
| R05 | P2, рекомендательное | Дублирование | Маппинг и порядок ингредиентов объединены; тесты прошли |
| R06 | P2, важное | Инкапсуляция | Защита коллекции и копирование входа проверены двумя тестами сущности |
| R07 | P1, важное | Автоматическая проверка | Общая локальная проверка прошла: 61 тест, Checkstyle 0 ошибок, Spotless и синтаксис JS |
| R08 | P2, рекомендательное | Контракт API | Обработчик неверного path id добавлен; контрактный API-тест прошёл |
| R09 | P1, рекомендательное | Проверка PostgreSQL | Compose, 13 API-проверок и сохранение записи после пересоздания контейнеров прошли |
| R10 | P3, рекомендательное | Воспроизводимость Docker | Все три образа закреплены по digest; сборка и Compose прошли, манифест сохранён |

Приоритет обозначает порядок работы в этом проекте. P1 у проверки PostgreSQL означает необходимость подтвердить выбранный способ запуска до сдачи; наличие дефекта PostgreSQL не утверждается.

Итоговые свидетельства: [общий журнал проверок](reports/final/quality.log), [Surefire XML](reports/final/surefire), [PostgreSQL API](reports/final/postgres-smoke.json), [регрессия R01](reports/final/trim-regression.json), [сохранение данных](reports/final/persistence.json), [Compose](reports/final/compose.log), [образы Docker](reports/final/docker-images.json). Все локальные решения R01–R10 проверены. Облачная проверка итоговой версии также [прошла успешно](https://github.com/AlexanderTaran73/recipe-matcher/actions/runs/50008146804).

## Важные замечания

### R01. Ограничение длины применяется раньше нормализации

**Исходное место:** `src/main/java/ru/codeq/recipes/RecipeRequest.java:13`, `RecipeService.java:52`; правило — `SPEC.md:17` внутри архива.

```java
@NotBlank @Size(max = 120) String title,
@NotBlank @Size(max = 5000) String instructions,
```

```java
request.title().strip(),
request.instructions().strip(),
```

MVC-валидация выполняется до вызова сервиса. Название из 120 букв с внешними пробелами отклоняется HTTP 400, хотя после `strip()` допустимо по ТЗ. Такое же расхождение существует для инструкции на границе длины. [Исходное воспроизведение](reports/mvp/trim-regression.json) фиксирует фактический HTTP 400 и ожидаемый по спецификации HTTP 201; поле `passed` означает успешное воспроизведение поведения исходной версии.

**Решение:** нормализовать ненулевые строки в компактном конструкторе `RecipeRequest` до Bean Validation. Проверить POST и PUT на допустимых строках с внешними пробелами, на превышении длины после нормализации и на пустых значениях. Это исправление поведения, описываемое отдельно от рефакторинга.

**Результат:** API-тесты прошли; [внешний HTTP-прогон на PostgreSQL](reports/final/trim-regression.json) получил ожидаемый статус 201, тестовая запись удалена с HTTP 204.

**Текущий код:** [RecipeRequest](src/main/java/ru/recipematcher/dto/RecipeRequest.java), [API-тесты](src/test/java/ru/recipematcher/integration/RecipeApiTest.java).

### R02. Не задан fetch-план для списка рецептов с ингредиентами

**Исходное место:** `src/main/java/ru/codeq/recipes/RecipeRepository.java:5`, `Recipe.java:31`, `RecipeService.java:35` и `RecipeService.java:87` внутри архива.

```java
public interface RecipeRepository extends JpaRepository<Recipe, Long> {}
```

```java
@ManyToMany
```

```java
for (Recipe recipe : recipeRepository.findAll()) {
  List<Ingredient> ingredients = recipe.getIngredients();
```

Рецепты загружаются отдельно от ленивых коллекций. Затем поиск и маппинг каталога обходят коллекцию каждого рецепта. План создаёт N+1: запрос рецептов и дополнительные запросы их ингредиентов. Отдельная [диагностика восстановленного MVP](reports/mvp/query-count.json) измерила 11 prepared statements для 10 рецептов; текущий `RecipeFetchPlanTest` прошёл с одним запросом. На небольшом демонстрационном каталоге это прежде всего лишние обращения к БД; ускорение времени ответа отдельно не измерялось.

Исходный архив и все 39 восстановленных оригинальных файлов сверены по hash; в изолированную копию добавлен только [диагностический тест](reports/mvp/RecipeQueryProbeTest.java). Его [журнал](reports/mvp/query-count.log) и [XML результата](reports/mvp/query-count-test.xml) сохранены отдельно. Этот дополнительный probe не входит в исходные 38 unit/API cases.

**Решение:** определить `@EntityGraph(attributePaths = "ingredients")` для необходимых чтений. Проверять число SQL-запросов в отдельном свежем persistence context без предварительного прогрева коллекций; сохранить одинаковый функциональный результат. Глобальный перевод связи в EAGER не требуется.

**Текущий код:** [RecipeRepository](src/main/java/ru/recipematcher/repository/RecipeRepository.java), [интеграционные тесты](src/test/java/ru/recipematcher/integration/RecipeApiTest.java).

### R03. Сервис объединяет координацию БД и несколько независимых правил

**Исходное место:** `src/main/java/ru/codeq/recipes/RecipeService.java:15`, `RecipeService.java:76`, `RecipeService.java:132` и `RecipeService.java:144` внутри архива.

```java
public class RecipeService {
  private final IngredientRepository ingredientRepository;
  private final RecipeRepository recipeRepository;
```

Один класс отвечает за транзакции и CRUD, проверку существования и повторений ингредиентов, вычисление доли совпадения, ранжирование и создание DTO. Изменения правил поиска затрагивают класс доступа к данным. Для проверки чистых правил приходится создавать сервис с двумя моками репозиториев.

**Решение:** оставить координацию операций в сервисе; выделить `RecipeMatcher` для вычисления и ранжирования, `IngredientResolver` для разрешения идентификаторов и `RecipeMapper` для представления. Размер приложения не требует внедрения дополнительных архитектурных слоёв без конкретной обязанности.

**Текущий код:** [RecipeService](src/main/java/ru/recipematcher/service/RecipeService.java), [RecipeMatcher](src/main/java/ru/recipematcher/service/RecipeMatcher.java), [IngredientResolver](src/main/java/ru/recipematcher/service/IngredientResolver.java), [RecipeMapper](src/main/java/ru/recipematcher/mapper/RecipeMapper.java).

### R06. Getter открывает изменяемую коллекцию JPA-сущности

**Исходное место:** `src/main/java/ru/codeq/recipes/Recipe.java:70`; изменение коллекции — `Recipe.java:50` внутри архива.

```java
public List<Ingredient> getIngredients() {
  return ingredients;
}
```

Вызывающий код может выполнить `getIngredients().clear()` и обойти предусмотренный путь изменения состава. Для управляемой сущности JPA такая операция может попасть в БД при flush. Дополнительно замена состава через `clear(); addAll(ingredients)` требует защиты от передачи той же коллекции в качестве аргумента. Через текущий REST-поток такое нарушение не воспроизведено; замечание относится к инкапсуляции и безопасному контракту сущности.

**Решение:** возвращать неизменяемое представление, а входную коллекцию сначала копировать и только затем изменять внутреннюю. Проверить запрет внешней модификации, независимость от последующих изменений входного списка и замену состава аргументом, полученным из getter.

**Текущий код:** [Recipe](src/main/java/ru/recipematcher/model/Recipe.java).

### R07. В исходном verify есть форматтер, но отсутствует линтер

**Исходное место:** `pom.xml:44`, `SPEC.md:23` внутри архива.

```xml
<groupId>com.diffplug.spotless</groupId>
<artifactId>spotless-maven-plugin</artifactId>
```

Spotless с google-java-format проверяет оформление. В исходном списке Maven-плагинов нет отдельного линтера, хотя ТЗ требует оба инструмента. Успешный `verify` исходной версии поэтому не подтверждает выполнение требования о линтере.

**Решение:** добавить один небольшой конфигурируемый набор проверок Checkstyle и привязать его к `verify`. Локально и в CI выполнять одну и ту же команду; ошибки проверки должны завершать сборку с ненулевым кодом.

**Текущий код:** [pom.xml](pom.xml). Отдельно gate покрытия распространяется на семейства `*Service`, `*Matcher`, `*Resolver`, `*Mapper`; узкий бизнес-срез скрипта метрик `*Service`/`*Matcher` не следует выдавать за покрытие всех четырёх семейств.

## Рекомендательные замечания

### R04. Метод search смешивает несколько уровней абстракции

**Исходное место:** `src/main/java/ru/codeq/recipes/RecipeService.java:76`; вложенный компаратор — `RecipeService.java:108` внутри архива.

```java
public List<MatchDto> search(SearchRequest request) {
```

```java
matches.sort(
    (first, second) -> {
      int ratioOrder =
          Long.compare(
```

Метод занимает около 50 физических строк: подготавливает запрос, обращается к репозиториям, вычисляет результат одного рецепта, округляет отображаемую долю и сортирует. Длинный вложенный компаратор скрывает самостоятельное правило. Замечание касается читаемости; измеренная сложность не позволяет называть метод высокосложным.

**Решение:** разделить координацию, `matchRecipe`, `percentage` и именованный `compareMatches`. Сохранить сравнение точных дробей, сортировку названия без учёта регистра и последний tie-break по id. R03 относится к обязанностям классов, R04 — к структуре отдельной операции.

**Текущий код:** [RecipeMatcher](src/main/java/ru/recipematcher/service/RecipeMatcher.java), [RecipeService](src/main/java/ru/recipematcher/service/RecipeService.java).

### R05. Порядок и преобразование ингредиентов повторяются

**Исходное место:** `src/main/java/ru/codeq/recipes/RecipeService.java:28`, `RecipeService.java:94` и `RecipeService.java:148` внутри архива.

```java
Comparator.comparing(Ingredient::getName, String.CASE_INSENSITIVE_ORDER)
    .thenComparing(Ingredient::getId)
```

```java
.map(ingredient -> new IngredientDto(ingredient.getId(), ingredient.getName()))
```

Одинаковые сортировка и маппинг скопированы в каталог ингредиентов, список недостающих продуктов и преобразование полного состава рецепта. Одно изменение представления потребует трёх согласованных правок.

**Решение:** использовать единый компаратор и метод преобразования коллекции. Проверить, что полный состав и недостающие продукты сохраняют тот же порядок.

**Текущий код:** [RecipeMapper](src/main/java/ru/recipematcher/mapper/RecipeMapper.java).

### R08. Единый формат API-ошибки не охватывает неверный тип path id

**Исходное место:** `src/main/java/ru/codeq/recipes/RecipeController.java:39`, `ApiExceptionHandler.java:17`, описание формата — `README.md:60` внутри архива.

```java
public RecipeDto recipe(@PathVariable @Positive long id) {
```

Advice исходной версии охватывает ошибки валидации, чтения JSON и целостности, но не `MethodArgumentTypeMismatchException`. Для `/api/recipes/not-a-number` преобразование `long` завершается до вызова метода, и обработка передаётся стандартному resolver Spring. Поэтому объявленный формат `{message, errors}` для такого ответа не обеспечен.

**Решение:** добавлены явный обработчик неверного path id с HTTP 400 и контрактный API-тест. Тест прошёл; сценарий также проверен внешним запросом в [PostgreSQL API-прогоне](reports/final/postgres-smoke.json). Классификация исходной метрики не менялась задним числом.

**Текущий код:** [ApiExceptionHandler](src/main/java/ru/recipematcher/exception/ApiExceptionHandler.java), [RecipeApiTest](src/test/java/ru/recipematcher/integration/RecipeApiTest.java).

### R09. H2-тесты не проверяют выбранный запуск на PostgreSQL

**Исходное место:** `src/test/resources/application.yaml:3`, `RecipeApiTest.java:25` и `compose.yaml:3` внутри архива.

```yaml
url: jdbc:h2:mem:recipes-test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1
```

```yaml
image: postgres:17-alpine
```

Интеграционные тесты выполняются на H2. Режим совместимости полезен для быстрых проверок, но его успешный результат не подтверждает работу Flyway и JPA на настоящем PostgreSQL. Наличие несовместимости в текущих миграциях не утверждается.

**Решение:** дополнить быстрые тесты воспроизводимой проверкой Compose: дождаться готовности приложения, выполнить CRUD и поиск, проверить миграции и сохранение данных после перезапуска. Успех фиксировать реальным журналом, а не наличием файла compose.

**Результат:** [сборка и запуск Compose](reports/final/compose.log) завершились успешно. На настоящем PostgreSQL прошли [13 API-проверок](reports/final/postgres-smoke.json), включая seed, CRUD, поиск и ошибки. [Отдельная проверка сохранения данных](reports/final/persistence.json) создала запись, выполнила `down` без удаления volume и новый `up`, прочитала ту же запись при новых идентификаторах обоих контейнеров и удалила probe.

**Текущий код:** [compose.yaml](compose.yaml), [тестовая конфигурация H2](src/test/resources/application-test.yaml).

### R10. Теги контейнеров не фиксируют точное содержимое образов

**Исходное место:** `Dockerfile:7`, `compose.yaml:3` внутри архива.

```dockerfile
FROM eclipse-temurin:21-jre
```

```yaml
image: postgres:17-alpine
```

Теги могут указывать на обновлённые образы. Повторный запуск тех же исходников позднее способен использовать другой patch JRE или PostgreSQL. Это ограничивает точную воспроизводимость окружения, хотя само по себе не доказывает функциональную ошибку.

**Решение текущего этапа:** ссылки обоих базовых образов Dockerfile и PostgreSQL в Compose закреплены по digest, полученным при фактической загрузке. Закреплены Maven `sha256:3a4ab3276a087bf276f79cae96b1af04f53731bec53fb2e651aca79e4b10211e`, JRE `sha256:29a28010cbba870b62ada5c495c258393aef8476c9ba886059de4901024bbd6b` и PostgreSQL `sha256:af0fdbc877fc571fd90e131fc083cd84b6ab35e2123a34192592c016cffb8428`. [Повторная сборка и Compose](reports/final/compose.log) с закреплёнными ссылками прошли; [манифест образов](reports/final/docker-images.json) сохранён. Плановое обслуживание и обновление этих digest остаются в [бэклоге](TODO.md).

**Текущий код:** [Dockerfile](Dockerfile), [compose.yaml](compose.yaml). Проверка PostgreSQL подтверждается отдельными журналами R09.

## Правила интерпретации результатов

- Сохранённый MVP не изменяется. Все приведённые исходные места можно проверить в архиве независимо от текущего кода.
- R01 исправляет расхождение со спецификацией. Извлечение matcher/mapper/resolver должно сохранять остальные результаты существующих сценариев.
- Добавленные регрессионные тесты и проверки PostgreSQL перечисляются отдельно от исходного набора из 38 тестов. Сравнение покрытия должно указывать использованные наборы.
- Рост числа классов и внутренних рёбер после выделения обязанностей возможен. Он не означает автоматическое ухудшение или улучшение качества; глобальное уменьшение coupling не обещается.
- Полный просмотр небольшого каталога принят границами MVP. Пагинация и перенос поиска в БД находятся в бэклоге; они не выдаются за обязательное исправление текущего алгоритма.
- Итоговые результаты прогонов, сверка статусов и дальнейший технический долг обновляются только по фактическим свидетельствам в `reports/` и [TODO.md](TODO.md).


## Дополнительное ревью архитектуры

Проверена [версия после первого рефакторинга](https://github.com/AlexanderTaran73/recipe-matcher/tree/6e0a286216e04ca086fc0d660732b7f9d9601a4d). Исходные R01–R10 и их доказательства выше сохраняют историческую привязку к MVP. Здесь зафиксированы ещё два замечания по сопровождаемости кода.

| ID | Приоритет | Тип | Статус |
| --- | --- | --- | --- |
| R11 | P2, рекомендательное | Организация пакетов | Устранено, [PR #9](https://github.com/AlexanderTaran73/recipe-matcher/pull/9) |
| R12 | P2, важное | SRP и зависимость бизнес-логики от представления | Устранено, [PR #10](https://github.com/AlexanderTaran73/recipe-matcher/pull/10) |

### R11. Все классы приложения находились в одном пакете

**Проблема.** Контроллеры, сервисы, JPA-сущности, репозитории и DTO размещались вместе. По структуре исходников трудно определить ответственность класса и границы слоя.

**Код:** [пакет ru.codeq.recipes](https://github.com/AlexanderTaran73/recipe-matcher/tree/6e0a286216e04ca086fc0d660732b7f9d9601a4d/src/main/java/ru/codeq/recipes).

**Решение.** Разместить классы в пакетах controller, service, repository, model, dto, mapper и exception. Согласовать тесты, Maven, Dockerfile и JaCoCo. После перемещения 61 тест прошёл без изменений сценариев.

**Результат:** [структура приложения](src/main/java/ru/recipematcher), [PR #9](https://github.com/AlexanderTaran73/recipe-matcher/pull/9).

### R12. RecipeMatcher зависит от маппера HTTP DTO

**Проблема.** Алгоритм вычисляет совпадение, формирует MatchDto и использует RecipeMapper для сортировки. Изменение представления ответа может затронуть расчёт и тесты ранжирования. Это смешивает обязанности вычисления и представления.

**Код:** [RecipeMatcher, строки 12–32](https://github.com/AlexanderTaran73/recipe-matcher/blob/6e0a286216e04ca086fc0d660732b7f9d9601a4d/src/main/java/ru/codeq/recipes/RecipeMatcher.java#L12-L32).

**Решение.** Ввести доменный результат RecipeMatch и общий компаратор RecipeOrder. RecipeMatcher работает с сущностями и возвращает доменный результат, RecipeMapper преобразует его в HTTP DTO, RecipeService координирует вызовы. Отдельно проверять порядок недостающих ингредиентов в маппере.

**Результат:** [matcher](src/main/java/ru/recipematcher/service/RecipeMatcher.java), [mapper](src/main/java/ru/recipematcher/mapper/RecipeMapper.java), [PR #10](https://github.com/AlexanderTaran73/recipe-matcher/pull/10). 62 теста проходят, покрытие каждого из четырёх проверяемых компонентов составляет 100% строк.


## Повторное ревью текущей реализации (R13–R19)

Проверена [версия после R11–R12](https://github.com/AlexanderTaran73/recipe-matcher/tree/a9ee6fbab94f02f9e29f3e9f2ac21af9fed3f087). Дефекты R13 и R14 воспроизведены на работающем API и на JavaScript с подставленными ответами API соответственно. Остальные замечания относятся к сопровождаемости, тестам и отчётности.

| ID | Приоритет | Тип | Статус |
| --- | --- | --- | --- |
| R13 | P1, важное | Строгий контракт API | Устранено, [PR #12](https://github.com/AlexanderTaran73/recipe-matcher/pull/12) |
| R14 | P1, важное | Актуальность состояния UI | Устранено, [PR #12](https://github.com/AlexanderTaran73/recipe-matcher/pull/12) |
| R15 | P2, важное | Связность use case | Устранено, [PR #13](https://github.com/AlexanderTaran73/recipe-matcher/pull/13) |
| R16 | P2, важное | Инварианты модели | Устранено, [PR #13](https://github.com/AlexanderTaran73/recipe-matcher/pull/13) |
| R17 | P2, важное | Транзакционные границы тестов | Устранено, [PR #14](https://github.com/AlexanderTaran73/recipe-matcher/pull/14) |
| R18 | P2, рекомендательное | Автоматическое качество frontend | Устранено, [PR #14](https://github.com/AlexanderTaran73/recipe-matcher/pull/14) |
| R19 | P3, рекомендательное | Актуальность отчётов | Устранено, [PR #15](https://github.com/AlexanderTaran73/recipe-matcher/pull/15) |

### R13. Строгий контракт API

**Проблема.** Поиск принимал дробное 24.9, строку "24" и второй JSON-объект после запроса, возвращая HTTP 200. Обработчики 405/415 возвращали стандартный формат Spring.

**Код до изменений:** [исходный участок](https://github.com/AlexanderTaran73/recipe-matcher/blob/a9ee6fbab94f02f9e29f3e9f2ac21af9fed3f087/src/main/resources/application.yaml#L12-L14).

**Решение.** Отключить coercion скаляров и дробных чисел в целые, отклонять остаточные токены; унифицировать 405/415 и сообщения валидации. Проверить создание, поиск и ошибки на H2/PostgreSQL. [PR #12](https://github.com/AlexanderTaran73/recipe-matcher/pull/12).

### R14. Актуальность состояния UI

**Проблема.** Обработчик деталей искал id только в закэшированном каталоге. При новом рецепте из поиска диалог не открывался, при обновлённом рецепте показывал старое название. HTML maxlength ограничивал текст до нормализации.

**Код до изменений:** [исходный участок](https://github.com/AlexanderTaran73/recipe-matcher/blob/a9ee6fbab94f02f9e29f3e9f2ac21af9fed3f087/src/main/resources/static/app.js#L316-L326).

**Решение.** Читать актуальный рецепт по id; проверять длину нормализованного текста; добавить браузерный сценарий с рецептом, созданным после загрузки страницы. [PR #12](https://github.com/AlexanderTaran73/recipe-matcher/pull/12).

### R15. Связность use case

**Проблема.** RecipeService и RecipeController совмещали каталог ингредиентов, CRUD и подбор. Fan-out сервиса составлял 12.

**Код до изменений:** [исходный участок](https://github.com/AlexanderTaran73/recipe-matcher/blob/a9ee6fbab94f02f9e29f3e9f2ac21af9fed3f087/src/main/java/ru/recipematcher/service/RecipeService.java#L20-L84).

**Решение.** Выделить IngredientService/Controller и RecipeSearchService/Controller, оставить CRUD в RecipeService. REST-маршруты сохранить. [PR #13](https://github.com/AlexanderTaran73/recipe-matcher/pull/13).

### R16. Инварианты модели

**Проблема.** Recipe.update изменял поля без контроля времени, названия и состава. Ограничения HTTP DTO нельзя гарантировать при прямом вызове модели.

**Код до изменений:** [исходный участок](https://github.com/AlexanderTaran73/recipe-matcher/blob/a9ee6fbab94f02f9e29f3e9f2ac21af9fed3f087/src/main/java/ru/recipematcher/model/Recipe.java#L41-L54).

**Решение.** Проверять поля и состав до изменения объекта, защищать от дубликатов, сохранять прежнее состояние при отказе. Добавить тесты прямого вызова модели. [PR #13](https://github.com/AlexanderTaran73/recipe-matcher/pull/13).

### R17. Транзакционные границы тестов

**Проблема.** MockMvc-сценарии выполнялись в общей test-managed транзакции; проверка чтения могла использовать тот же persistence context.

**Код до изменений:** [исходный участок](https://github.com/AlexanderTaran73/recipe-matcher/blob/a9ee6fbab94f02f9e29f3e9f2ac21af9fed3f087/src/test/java/ru/recipematcher/integration/RecipeApiTest.java#L27-L74).

**Решение.** Проверить отказ изменения и чтение сохранённого рецепта отдельными транзакциями; добавить аналогичный сценарий PostgreSQL smoke. [PR #14](https://github.com/AlexanderTaran73/recipe-matcher/pull/14).

### R18. Автоматическое качество frontend

**Проблема.** node --check проверял только синтаксис, Spotless — завершающие пробелы. Браузерный smoke запускался отдельно.

**Код до изменений:** [исходный участок](https://github.com/AlexanderTaran73/recipe-matcher/blob/a9ee6fbab94f02f9e29f3e9f2ac21af9fed3f087/scripts/verify.py#L18-L19).

**Решение.** Зафиксировать ESLint и Prettier, запускать clean verify и frontend gate в pre-commit/CI, добавить браузерный smoke. Кэш Docker снижает повторные скачивания Maven. [PR #14](https://github.com/AlexanderTaran73/recipe-matcher/pull/14).

### R19. Актуальность отчётов

**Проблема.** README и отчёты содержали несколько исторических наборов измерений, что усложняло поиск показателей текущего кода.

**Код до изменений:** [исходный участок](https://github.com/AlexanderTaran73/recipe-matcher/blob/a9ee6fbab94f02f9e29f3e9f2ac21af9fed3f087/ANALYSIS.md#L151-L170).

**Решение.** Выделить итоговые метрики и условия сравнения, сохранить исторические отчёты и актуализировать презентацию. [PR #15](https://github.com/AlexanderTaran73/recipe-matcher/pull/15).

Итого 19 замечаний по всем этапам: 0 критических, 11 важных, 8 рекомендательных. [Результаты текущих проверок](reports/review/tests.json), [PostgreSQL](reports/review/postgres-smoke.json), [браузер](reports/review/ui-smoke.json).
