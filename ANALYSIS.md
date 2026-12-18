# Анализ качества кода

Актуальное сравнение и выводы приведены в [итоговом разделе](#итог-после-повторного-ревью). Предыдущие измерения относятся к сохранённым этапам проекта.

Сравниваются исходный работающий MVP из [архива](snapshots/mvp-source.zip) и первая версия после исправления R01 и рефакторинга. Источники чисел: [исходные метрики](reports/mvp/metrics.json), [итоговые метрики](reports/final/metrics.json), исходный [JaCoCo XML](reports/mvp/jacoco.xml) и результаты тестов. Замечания с исходными местами и решениями приведены в [REVIEW.md](REVIEW.md).

Полная локальная проверка `python scripts/verify.py` завершилась с кодом 0: 61 тест без падений, ошибок и пропусков, Checkstyle без ошибок, Spotless и проверка синтаксиса JavaScript прошли. Сохранён [quality.log](reports/final/quality.log). Сборка и запуск закреплённых образов Compose, 13 API-проверок настоящего PostgreSQL, HTTP-регрессия и сохранение записи после пересоздания контейнеров также прошли. [Облачный CI итогового кода](https://github.com/AlexanderTaran73/recipe-matcher/actions/runs/50008146804) подтвердил успех обеих проверок. См. [реальные логи](reports/github/run.json).

## Методика и границы измерений

Измеряется production Java в `src/main/java`, пакет `ru.codeq.recipes` и подпакеты. Тесты, HTML/CSS/JavaScript и инструменты измерения не входят в Java SLOC и граф зависимостей. В общем покрытии и сложности DTO не исключались вручную.

Использован один и тот же [scripts/metrics.py](https://github.com/AlexanderTaran73/recipe-matcher/blob/6e0a286216e04ca086fc0d660732b7f9d9601a4d/scripts/metrics.py), SHA-256 в обоих JSON: `cc872863399abcceafe06c2dba474f43262a94be8e802344b272df0813ba80b0`. `jdeps --version` в обоих измерениях — `21.0.11`; проект компилируется для Java 21, Maven Wrapper фиксирует Maven, JaCoCo — `0.8.13` в обоих POM.

| Показатель | Определение и ограничения |
| --- | --- |
| Цикломатическая сложность, CC | Для каждого конкретного метода берётся `covered + missed` счётчика `COMPLEXITY` JaCoCo. Это сложность bytecode; лямбды могут быть отдельными методами. `try/catch` не добавляет ветвей в этой методике. Основное сравнение исключает `<init>` и `<clinit>`; полный набор сохранён отдельно. [Определение JaCoCo](https://www.jacoco.org/jacoco/trunk/doc/counters.html) |
| Связность | В этом отчёте термин означает **внутренний статический coupling**, а не cohesion. `jdeps -verbose:class -filter:none --ignore-missing-deps` даёт ссылки между скомпилированными production-классами. Считаются уникальные направленные рёбра без ссылок класса на себя; вложенные классы — отдельные вершины. Внешние библиотеки, reflection и динамическое поведение DI в показатель не входят. [Документация JDK 21](https://docs.oracle.com/en/java/javase/21/docs/specs/man/jdeps.html) |
| Fan-out / fan-in | Число различных production-классов, на которые ссылается класс / которые ссылаются на него. Средний fan-out равен числу внутренних рёбер, делённому на число вершин |
| Размер исходников | Приблизительный физический SLOC: непустые строки Java после удаления комментариев с учётом строковых литералов, символов и text blocks. Unicode-escape preprocessing Java не эмулируется. Это оценка размера, а не семантическая метрика |
| Плотность дефектов | `1000 × число известных подтверждённых неустранённых поведенческих дефектов / приблизительный production SLOC`. Число передаётся явно и обосновывается review. Десять замечаний не превращаются в десять дефектов |
| Покрытие | JaCoCo LINE и BRANCH. Общий показатель суммирует счётчики пакетов. Исторический бизнес-срез скрипта — `*Service`/`*Matcher`; более широкий gate текущего POM также включает `*Resolver` и `*Mapper`. Показатели этих областей приводятся раздельно |

Метрики описывают два реальных состояния проекта, но наборы тестов различаются. Все 38 исходных test-case идентификаторов сохранены среди итоговых 61; добавлено 23 случая. Поэтому небольшое изменение общего покрытия не является изолированным эффектом рефакторинга.

## Результаты

| Метрика | MVP | Текущая версия | Интерпретация |
| --- | --- | --- | --- |
| Приблизительный production Java SLOC | 404 | 473 | +69 строк: добавлены явные компоненты и защита контрактов |
| Обычных bytecode-методов | 39 | 46 | +7; `<init>`/`<clinit>` исключены, лямбды учитываются |
| Максимум CC обычного метода | 5 | 3 | Уменьшился размер отдельных решений по потоку управления |
| Средняя CC обычного метода | 1,230769 | 1,195652 | Небольшое снижение; зависит от выделения методов |
| Медиана CC обычного метода | 1 | 1 | Без изменения |
| Сумма CC обычных методов | 48 | 55 | **Выросла**; у каждого нового метода есть базовая сложность 1 |
| Сумма CC с конструкторами и инициализаторами | 65 | 78 | Выросла; этот показатель не смешивается с предыдущим |
| Скомпилированных вершин графа | 16 | 19 | +3 компонента; интерфейсы и вложенные классы также входят |
| Внутренних направленных рёбер | 27 | 40 | **Выросло** число явных зависимостей между меньшими компонентами |
| Средний внутренний fan-out | 1,687500 | 2,105263 | Вырос |
| Максимальный внутренний fan-out | 11 | 12 | Вырос; глобальное уменьшение coupling не достигнуто и не заявляется |
| Максимальный внутренний fan-in | 4 | 5 | Вырос |
| Общее покрытие строк | 151/158 = 95,57% | 158/165 = 95,76% | Примерно +0,19 процентного пункта при расширенном наборе тестов |
| Общее покрытие ветвей | 18/18 = 100% | 22/22 = 100% | Покрыты дополнительные ветви текущего кода |
| Строки бизнес-среза `*Service`/`*Matcher` | 93/93 = 100% | 60/60 = 100% | Правила частично перемещены в resolver/mapper; это не весь текущий core |
| Известных подтверждённых неустранённых дефектов | 1 | 0 | Закрыт R01; отсутствие неизвестных дефектов не утверждается |
| Плотность известных дефектов на KLOC | 2,475248 | 0 | Знаменатель и правило подсчёта одинаковые |
| Test cases, все завершились успешно | 38 | 61 | Исходные 38 сохранены, добавлено 23 |
| SQL statements каталога из 10 рецептов на H2 | 11 | 1 | MVP измерен отдельным diagnostic probe; он не входит в исходные 38 cases |

### Покрытие всех ключевых компонентов текущего кода

| Компонент | Строки JaCoCo | Покрытие строк | Роль |
| --- | --- | --- | --- |
| `RecipeService` | 27/27 | 100% | Координация CRUD, транзакций и поиска |
| `RecipeMatcher` | 33/33 | 100% | Вычисление совпадений, округление и ранжирование |
| `IngredientResolver` | 15/15 | 100% | Известные, уникальные и доступные идентификаторы |
| `RecipeMapper` | 19/19 | 100% | Представление и стабильный порядок ингредиентов/рецептов |

Таблица взята из полных class counters итогового JSON, а не из узкого поля `jacoco.business`. Gate не менее 60% строк проверяется для каждого класса четырёх семейств. Количество JaCoCo-классов с исполняемым кодом отличается от числа вершин `jdeps`: интерфейсы могут не иметь исполняемых методов.

Внешние зависимости намеренно не передаются в classpath `jdeps`: для исходной версии отмечено 55 строк неразрешённых внешних зависимостей, для текущей — 60. Эти строки не превращаются в нулевой coupling. Все внутренние вершины берутся из `target/classes`; отсутствие внутреннего класса завершает измерение ошибкой. Полный граф и его ограничения сохранены в JSON.

## Значимые участки и приоритеты

| Участок исходного MVP | Наблюдение | Почему имеет значение | Решение / приоритет |
| --- | --- | --- | --- |
| `RecipeRequest.java:13`, `RecipeService.java:52` | Длина проверяется до strip, хотя ТЗ задаёт длину после нормализации | Допустимый запрос отклоняется | R01, P1: отдельное исправление поведения и API-регрессия |
| `RecipeRepository.java:5`, `Recipe.java:31`, `RecipeService.java:35` | Ленивые составы рецептов читаются после `findAll()` | N+1 увеличивает число обращений к БД | R02, P1: явный fetch-план и проверка числа запросов |
| `RecipeService.java:15` | CRUD, разрешение id, алгоритм и представление сосредоточены в одном классе | Правила меняются вместе с инфраструктурой; усложняется изолированная проверка | R03, P2: matcher/mapper/resolver |
| `RecipeService.java:76`, `RecipeService.java:108` | Около 50 строк с разными уровнями абстракции и вложенным компаратором | Правила чтения и ранжирования труднее находить | R04, P2: небольшие именованные операции |
| `RecipeService.java:28`, `RecipeService.java:94`, `RecipeService.java:148` | Повторены одинаковые маппинг и порядок ингредиентов | При изменении представления возможны несогласованные правки | R05, P2: один mapper и компаратор |
| `Recipe.java:70` | Открыта изменяемая внутренняя коллекция | Можно обойти явный контракт обновления сущности | R06, P2: неизменяемое представление и копирование входа |
| `pom.xml:44` | Форматирование есть, отдельного линтера нет | Не выполнена часть требований автоматической проверки | R07, P1: Checkstyle в verify |

Остальные замечания — единый формат неверного path id, проверка PostgreSQL и фиксация образов — подробно разобраны в [REVIEW.md](REVIEW.md). Ссылки Maven/JRE/PostgreSQL закреплены по полученным digest; [сборка и Compose](reports/final/compose.log) прошли, [манифест образов](reports/final/docker-images.json) сохранён. Остаточные задачи и границы развития находятся в [TODO.md](TODO.md). Измерения не дают оснований заявлять God Class или Feature Envy; присутствуют конкретные признаки смешения обязанностей, Long Method и дублирования.

### План загрузки данных

В итоговом `RecipeFetchPlanTest` очищается persistence context и статистика Hibernate, затем каталог из не менее 10 рецептов с ингредиентами загружается **одним prepared statement**. Тест прошёл.

Для численного baseline архив MVP восстановлен в отдельный каталог. Все 39 оригинальных файлов сверены с манифестом и оставлены неизменными; добавлен только [RecipeQueryProbeTest](reports/mvp/RecipeQueryProbeTest.java). После очистки persistence context и статистики вызов `RecipeService.listRecipes()` вернул 10 рецептов и выполнил **11 prepared statements**. [Результат и условия измерения](reports/mvp/query-count.json), [журнал](reports/mvp/query-count.log) и [XML](reports/mvp/query-count-test.xml) сохранены. Диагностический тест выполнен отдельно в offline Maven с закешированными зависимостями и не включается в исходные 38 unit/API cases. Таким образом, число обращений за каталогом уменьшено с 11 до 1; ускорение времени ответа отдельно не измерялось.

## Воспроизведение

Нужны JDK 21, Python 3 и доступ к Maven Central при первой загрузке. Для наиболее сопоставимых чисел используйте тот же JDK `21.0.11`, установите `JAVA_HOME`; `jdeps` берётся из этого JDK. Maven Wrapper и версии плагинов лежат в исходниках. Успешный `clean verify` должен предшествовать чтению XML; ошибка сборки не подменяется нулевыми метриками.

Текущая версия, из корня проекта:

```powershell
.\mvnw.cmd -B -ntp clean verify
if ($LASTEXITCODE -ne 0) { throw 'verify failed' }
python scripts/metrics.py --label final --output reports/final/metrics.json --jacoco target/site/jacoco/jacoco.xml --classes target/classes --confirmed-defects 0
if ($LASTEXITCODE -ne 0) { throw 'metrics failed' }
```

Для MVP распакуйте архив в **новый каталог**, не поверх текущей версии. Пример PowerShell из корня проекта; если каталог уже есть, команда останавливается, выберите другое имя:

```powershell
$ErrorActionPreference = 'Stop'
$projectRoot = (Get-Location).Path
$mvpReproduction = Join-Path $projectRoot '.local/mvp-reproduction'
$expectedMvpHash = ((Get-Content -LiteralPath 'snapshots/mvp-source.sha256' -Raw).Trim() -split '\s+')[0]
$actualMvpHash = (Get-FileHash -LiteralPath 'snapshots/mvp-source.zip' -Algorithm SHA256).Hash.ToLowerInvariant()
if ($actualMvpHash -ne $expectedMvpHash) { throw 'MVP archive hash mismatch' }
if (Test-Path -LiteralPath $mvpReproduction) { throw 'Choose a new reproduction directory' }
New-Item -ItemType Directory -Path $mvpReproduction | Out-Null
Expand-Archive -LiteralPath 'snapshots/mvp-source.zip' -DestinationPath $mvpReproduction
Push-Location -LiteralPath $mvpReproduction
try {
    .\mvnw.cmd -B -ntp clean verify
    if ($LASTEXITCODE -ne 0) { throw 'MVP verify failed' }
    python scripts/metrics.py --label mvp --output reports/mvp/metrics.json --jacoco target/site/jacoco/jacoco.xml --classes target/classes --confirmed-defects 1
    if ($LASTEXITCODE -ne 0) { throw 'MVP metrics failed' }
} finally {
    Pop-Location
}
```

`--confirmed-defects` — явно обоснованный счётчик, а не автоматический поиск ошибок. Результат повторного запуска сохраняйте отдельно от приложенных исходных свидетельств. `reports/mvp/trim-regression.json` фиксирует HTTP 400 исходного поведения вместо ожидаемого по ТЗ 201. [Итоговая проверка внешним HTTP на PostgreSQL](reports/final/trim-regression.json) получила 201, probe удалён с 204; добавленные API-тесты также прошли.

Для независимого повторения query-count диагностики, после успешного исходного `verify` скопируйте probe только в восстановленный каталог и запустите только его. Архив и оригинальные исходники при этом не меняются:

```powershell
Copy-Item -LiteralPath 'reports/mvp/RecipeQueryProbeTest.java' -Destination (Join-Path $mvpReproduction 'src/test/java/ru/codeq/recipes/RecipeQueryProbeTest.java')
Push-Location -LiteralPath $mvpReproduction
try {
    .\mvnw.cmd -o -Dtest=RecipeQueryProbeTest test
    if ($LASTEXITCODE -ne 0) { throw 'MVP query-count probe failed' }
} finally {
    Pop-Location
}
```

Это отдельный дополнительный тест, а не изменение числа исходных сценариев и не новая исходная версия приложения.

Для просмотра всех случаев используются Surefire XML: исходные сохранены в [reports/mvp/surefire](reports/mvp/surefire), итоговые — в [reports/final/surefire](reports/final/surefire). При новом запуске они создаются в `target/surefire-reports`. Полный успешный локальный прогон сохранён в [quality.log](reports/final/quality.log).

## Итоговые свидетельства запуска

| Проверка | Результат | Свидетельство |
| --- | --- | --- |
| Локальные автоматические проверки | 61 case, 0 падений/ошибок/пропусков; Checkstyle 0 ошибок; Spotless и JS syntax прошли | [quality.log](reports/final/quality.log), [Surefire](reports/final/surefire), [Checkstyle XML](reports/final/checkstyle.xml), [JaCoCo XML](reports/final/jacoco.xml) |
| Закреплённые образы Docker и Compose | `up --build -d` завершился с кодом 0 | [Compose](reports/final/compose.log), [манифест образов](reports/final/docker-images.json) |
| Настоящий PostgreSQL | 13 API-проверок прошли: health, миграции/seed, CRUD, поиск, ошибки и очистка | [postgres-smoke.json](reports/final/postgres-smoke.json) |
| Регрессия R01 | Внешний POST получил 201; удаление probe — 204 | [trim-regression.json](reports/final/trim-regression.json) |
| Сохранение данных | Запись прочитана после `down` без `-v` и нового `up`; идентификаторы app и db изменились, содержимое сохранилось | [persistence.json](reports/final/persistence.json) |
| Браузер на финальном PostgreSQL | 6/6 проверок прошли, `browserErrors` пуст; тестовая запись удалена | [UI JSON](reports/final/ui-smoke.json), [desktop](reports/final/ui-desktop.png), [mobile](reports/final/ui-mobile.png) |
| Презентация | PDF, 5 страниц | [presentation.pdf](presentation.pdf), [проверка PDF](reports/review/presentation-check.json) |

Эти результаты подтверждают локальные проверки и контейнерный запуск. Отдельно проверен [облачный запуск GitHub Actions](https://github.com/AlexanderTaran73/recipe-matcher/actions/runs/50008146804). Исходная версия размещена в [ветка mvp](https://github.com/AlexanderTaran73/recipe-matcher/tree/mvp), [история PR](https://github.com/AlexanderTaran73/recipe-matcher/pulls?q=is%3Apr+is%3Amerged); правила защиты main требуют успешных проверок. Ссылка на репозиторий предназначена для передачи преподавателю.


## Повторное измерение после R11 и R12

[Метрики текущей архитектуры](reports/architecture/metrics.json) получены после чистой сборки и 62 успешных тестов. Ранее приведённые таблицы и reports/final относятся к [первой версии рефакторинга](https://github.com/AlexanderTaran73/recipe-matcher/tree/6e0a286216e04ca086fc0d660732b7f9d9601a4d). В новом измерении область production Java переименована в ru.recipematcher и её подпакеты. Формулы JaCoCo и jdeps остались прежними, поэтому сравнение сохраняет смысл. Хеш скрипта изменился из-за нового имени пакета.

| Метрика | MVP | Первая версия рефакторинга | Текущая версия |
| --- | ---: | ---: | ---: |
| Успешные тесты | 38 | 61 | 62 |
| Приблизительный Java SLOC | 404 | 473 | 523 |
| Максимальная CC обычного метода | 5 | 3 | 3 |
| Внутренние направленные зависимости | 27 | 40 | 45 |
| Общее покрытие строк | 95,57% | 95,76% | 95,95% |
| Подтверждённые неустранённые дефекты | 1 | 0 | 0 |
| Плотность дефектов на KLOC | 2,475 | 0 | 0 |
| SQL-запросы каталога на H2 | 11 | 1 | 1 |

Fan-out RecipeMatcher снизился с 5 до 4: исчезли зависимости от mapper и двух DTO, появились доменный результат и компаратор. Все четыре оставшиеся зависимости принадлежат model. Fan-out RecipeService сохранился на уровне 12. Общее число рёбер выросло на 5 из-за явного представления доменного результата и преобразования в DTO. Перенос пакетов сам по себе не уменьшает цикломатическую сложность.

Покрытие строк RecipeService — 27/27, RecipeMatcher — 30/30, IngredientResolver — 15/15, RecipeMapper — 24/24. Известных воспроизводимых поведенческих дефектов в проверенных сценариях не осталось.

Сохранены [JaCoCo XML](reports/architecture/jacoco.xml), [результаты тестов](reports/architecture/tests.json) и [выдержка журнала сборки](reports/architecture/quality.log). Проверка PostgreSQL и отчёты CI доступны в [PR #9, CI](https://github.com/AlexanderTaran73/recipe-matcher/actions/runs/50244924031) и [PR #10, CI](https://github.com/AlexanderTaran73/recipe-matcher/actions/runs/50245348096).

### Проверка SOLID

- SRP. Controller отвечает за HTTP и валидацию, service координирует транзакции, matcher вычисляет совпадения, mapper формирует представление. Устранён обнаруженный конфликт обязанностей R12.
- OCP. Добавление нового правила ранжирования потребует изменения matcher. ТЗ предусматривает один фиксированный алгоритм, поэтому отдельная система стратегий пока не нужна.
- LSP. Прикладной код не вводит иерархию взаимозаменяемых реализаций. Нарушений контракта подтипов не выявлено.
- ISP. Репозитории представлены отдельными интерфейсами Spring Data, сервисы не требуют общих избыточных интерфейсов.
- DIP. Service использует интерфейсы репозиториев и внедрение зависимостей через конструктор. Matcher зависит только от доменных типов, а не от репозитория и HTTP-представления.

## Итог после повторного ревью

| Метрика | MVP | До повторного ревью | После R13–R19 |
| --- | ---: | ---: | ---: |
| Успешные тесты | 38 | 62 | 72 |
| Java SLOC | 404 | 523 | 652 |
| Максимальная CC обычного метода | 5 | 3 | 8 |
| Средняя CC обычного метода | 1,231 | 1,196 | 1,420 |
| Внутренние направленные зависимости | 27 | 45 | 51 |
| Fan-out RecipeService | 11 | 12 | 7 |
| Общее покрытие строк Java | 95,57% | 95,95% | 95,79% |
| SQL-запросы каталога на H2 | 11 | 1 | 1 |
| Выявленные неустранённые дефекты backend на момент измерения | 1 | 1 | 0 |
| Плотность дефектов backend на KLOC | 2,475 | 1,912 | 0 |

R13 подтверждён повторным ревью текущего API. R14 относится к JavaScript и учитывается отдельно от плотности дефектов backend с знаменателем Java SLOC. В предыдущем отчёте количество известных дефектов составляло 0 на дату предыдущей проверки; повторное ревью обнаружило дополнительные дефекты. Методика плотности основана на подтверждённых дефектах, а не на количестве замечаний или статических предупреждений.

Максимальная CC выросла из-за проверок инвариантов Recipe.validateIngredients (8 при пороге Checkstyle 10). Это отдельная проверка состава, не усложнение ранжирования. Fan-out RecipeService уменьшился с 12 до 7 после выделения IngredientService (3) и RecipeSearchService (5); RecipeMatcher сохраняет fan-out 4. Общее число рёбер выросло вследствие появления явных границ use case. Все шесть компонентов сервиса, resolver, matcher и mapper покрыты по строкам на 100%; Recipe — 36/38 (94,74%). Анализ отражает рост объёма проверок, уменьшение зависимостей центрального сервиса и увеличение сложности в доменной валидации.

Сценарии исходного MVP сохранены, тесты каталога и поиска перенесены в соответствующие тестовые классы, параметризованные проверки дополнены. Тест пустого исторического рецепта оставлен как защитный сценарий matcher с имитацией некорректной записи.

[Метрики](reports/review/metrics.json), [JaCoCo](reports/review/jacoco.xml), [72 теста](reports/review/tests.json), [журнал](reports/review/quality.log), [17 проверок PostgreSQL](reports/review/postgres-smoke.json), [7 браузерных сценариев](reports/review/ui-smoke.json). CI: [PR #12](https://github.com/AlexanderTaran73/recipe-matcher/pull/12), [PR #13](https://github.com/AlexanderTaran73/recipe-matcher/pull/13), [PR #14](https://github.com/AlexanderTaran73/recipe-matcher/pull/14). ESLint и Prettier входят в единый gate; браузер проверяется на реальном PostgreSQL.
