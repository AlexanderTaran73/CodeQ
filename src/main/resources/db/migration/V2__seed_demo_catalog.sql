INSERT INTO ingredient(name) VALUES
    ('Яйцо'),
    ('Молоко'),
    ('Мука'),
    ('Сахар'),
    ('Соль'),
    ('Картофель'),
    ('Лук'),
    ('Морковь'),
    ('Помидор'),
    ('Огурец'),
    ('Сыр'),
    ('Куриное филе'),
    ('Рис'),
    ('Макароны'),
    ('Гречка'),
    ('Шампиньоны'),
    ('Сливочное масло'),
    ('Растительное масло'),
    ('Сметана'),
    ('Белокочанная капуста'),
    ('Чеснок'),
    ('Хлеб'),
    ('Творог'),
    ('Банан');

INSERT INTO recipe(title, instructions, cooking_minutes) VALUES
    ('Омлет', 'Взбейте яйца с молоком и солью. Растопите сливочное масло на сковороде, влейте смесь и готовьте под крышкой на небольшом огне до готовности.', 10),
    ('Блины', 'Смешайте яйца, молоко, муку, сахар и соль до однородности. Добавьте растительное масло. Выпекайте тонкие блины на горячей сковороде с двух сторон.', 30),
    ('Овощной салат', 'Нарежьте помидоры, огурцы и лук. Посолите, заправьте растительным маслом и перемешайте непосредственно перед подачей.', 10),
    ('Курица с рисом', 'Нарежьте куриное филе, лук и морковь. Обжарьте их на растительном масле. Добавьте промытый рис, соль и воду. Тушите под крышкой до готовности риса и курицы.', 40),
    ('Гречка с грибами', 'Отварите гречку в подсоленной воде. Обжарьте нарезанные шампиньоны и лук на сливочном масле. Соедините с гречкой и прогрейте.', 30),
    ('Макароны с сыром', 'Отварите макароны в подсоленной воде согласно инструкции на упаковке. Слейте воду, добавьте сливочное масло и натёртый сыр. Перемешайте и подавайте горячими.', 15),
    ('Картофельное пюре', 'Очистите картофель и отварите в подсоленной воде до мягкости. Слейте воду. Добавьте тёплое молоко и сливочное масло, разомните до однородности.', 30),
    ('Сырники', 'Разомните творог, добавьте яйцо, сахар и муку. Сформируйте небольшие сырники. Обжарьте на растительном масле с двух сторон до готовности.', 25),
    ('Банановые оладьи', 'Разомните банан, смешайте с яйцом, молоком и мукой. Выкладывайте тесто ложкой на сковороду с растительным маслом. Готовьте небольшие оладьи с двух сторон.', 20),
    ('Гренки с сыром', 'Взбейте яйцо с молоком и солью. Обмакните ломтики хлеба, обжарьте на сливочном масле. Посыпьте сыром и прогрейте под крышкой, пока он не расплавится.', 15);

INSERT INTO recipe_ingredient(recipe_id, ingredient_id)
SELECT recipe.id, ingredient.id FROM recipe CROSS JOIN ingredient
WHERE recipe.title = 'Омлет' AND ingredient.name IN ('Яйцо', 'Молоко', 'Соль', 'Сливочное масло');

INSERT INTO recipe_ingredient(recipe_id, ingredient_id)
SELECT recipe.id, ingredient.id FROM recipe CROSS JOIN ingredient
WHERE recipe.title = 'Блины' AND ingredient.name IN ('Яйцо', 'Молоко', 'Мука', 'Сахар', 'Соль', 'Растительное масло');

INSERT INTO recipe_ingredient(recipe_id, ingredient_id)
SELECT recipe.id, ingredient.id FROM recipe CROSS JOIN ingredient
WHERE recipe.title = 'Овощной салат' AND ingredient.name IN ('Помидор', 'Огурец', 'Лук', 'Соль', 'Растительное масло');

INSERT INTO recipe_ingredient(recipe_id, ingredient_id)
SELECT recipe.id, ingredient.id FROM recipe CROSS JOIN ingredient
WHERE recipe.title = 'Курица с рисом' AND ingredient.name IN ('Куриное филе', 'Рис', 'Лук', 'Морковь', 'Соль', 'Растительное масло');

INSERT INTO recipe_ingredient(recipe_id, ingredient_id)
SELECT recipe.id, ingredient.id FROM recipe CROSS JOIN ingredient
WHERE recipe.title = 'Гречка с грибами' AND ingredient.name IN ('Гречка', 'Шампиньоны', 'Лук', 'Соль', 'Сливочное масло');

INSERT INTO recipe_ingredient(recipe_id, ingredient_id)
SELECT recipe.id, ingredient.id FROM recipe CROSS JOIN ingredient
WHERE recipe.title = 'Макароны с сыром' AND ingredient.name IN ('Макароны', 'Сыр', 'Соль', 'Сливочное масло');

INSERT INTO recipe_ingredient(recipe_id, ingredient_id)
SELECT recipe.id, ingredient.id FROM recipe CROSS JOIN ingredient
WHERE recipe.title = 'Картофельное пюре' AND ingredient.name IN ('Картофель', 'Молоко', 'Соль', 'Сливочное масло');

INSERT INTO recipe_ingredient(recipe_id, ingredient_id)
SELECT recipe.id, ingredient.id FROM recipe CROSS JOIN ingredient
WHERE recipe.title = 'Сырники' AND ingredient.name IN ('Творог', 'Яйцо', 'Сахар', 'Мука', 'Растительное масло');

INSERT INTO recipe_ingredient(recipe_id, ingredient_id)
SELECT recipe.id, ingredient.id FROM recipe CROSS JOIN ingredient
WHERE recipe.title = 'Банановые оладьи' AND ingredient.name IN ('Банан', 'Яйцо', 'Молоко', 'Мука', 'Растительное масло');

INSERT INTO recipe_ingredient(recipe_id, ingredient_id)
SELECT recipe.id, ingredient.id FROM recipe CROSS JOIN ingredient
WHERE recipe.title = 'Гренки с сыром' AND ingredient.name IN ('Хлеб', 'Яйцо', 'Молоко', 'Соль', 'Сливочное масло', 'Сыр');
