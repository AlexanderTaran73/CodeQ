package ru.recipematcher.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import ru.recipematcher.model.Ingredient;
import ru.recipematcher.model.Recipe;
import ru.recipematcher.model.RecipeMatch;

class RecipeMatcherTest {
  private final RecipeMatcher matcher = new RecipeMatcher();

  @Test
  void emptyPantryAndRecipesProduceNoMatches() {
    assertThat(matcher.match(List.of(recipe(1, "Омлет", ingredient(1, "Яйцо"))), Set.of()))
        .isEmpty();
    assertThat(matcher.match(List.of(), Set.of(1L))).isEmpty();
  }

  @Test
  void fullMatchHasAllIngredientsAndNoMissingProducts() {
    Recipe recipe = recipe(1, "Омлет", ingredient(1, "Яйцо"), ingredient(2, "Молоко"));
    RecipeMatch match = matcher.match(List.of(recipe), Set.of(1L, 2L)).getFirst();
    assertThat(match.matchedCount()).isEqualTo(2);
    assertThat(match.totalCount()).isEqualTo(2);
    assertThat(match.matchPercentage()).isEqualByComparingTo("100.0");
    assertThat(match.missingIngredients()).isEmpty();
  }

  @Test
  void noOverlapAndEmptyRecipeAreExcluded() {
    assertThat(
            matcher.match(
                List.of(recipe(1, "Молоко", ingredient(2, "Молоко")), emptyLegacyRecipe()),
                Set.of(1L)))
        .isEmpty();
  }

  @Test
  void partialMatchUsesHalfUpRoundingAndIdentifiesMissingIngredients() {
    Recipe recipe =
        recipe(1, "Выпечка", ingredient(1, "Яйцо"), ingredient(2, "Мука"), ingredient(3, "Молоко"));
    RecipeMatch match = matcher.match(List.of(recipe), Set.of(1L, 2L)).getFirst();
    assertThat(match.matchPercentage()).isEqualByComparingTo("66.7");
    assertThat(match.matchedCount()).isEqualTo(2);
    assertThat(match.missingIngredients())
        .extracting(Ingredient::getName)
        .containsExactly("Молоко");

    RecipeMatch oneOfThree = matcher.match(List.of(recipe), Set.of(1L)).getFirst();
    assertThat(oneOfThree.matchPercentage()).isEqualByComparingTo("33.3");
    assertThat(oneOfThree.missingIngredients())
        .extracting(Ingredient::getName)
        .containsExactlyInAnyOrder("Молоко", "Мука");
  }

  @Test
  void rankingUsesFractionThenCaseInsensitiveTitleThenId() {
    Ingredient egg = ingredient(1, "Яйцо");
    Ingredient milk = ingredient(2, "Молоко");
    Ingredient flour = ingredient(3, "Мука");
    List<Recipe> recipes =
        List.of(
            recipe(5, "Яичный", egg, flour),
            recipe(4, "Блины", egg, milk, flour),
            recipe(3, "Омлет", egg),
            recipe(2, "альфа", egg, flour),
            recipe(1, "Альфа", egg, flour));
    assertThat(matcher.match(recipes, Set.of(1L, 2L)))
        .extracting(match -> match.recipe().getId())
        .containsExactly(3L, 4L, 1L, 2L, 5L);
  }

  @Test
  void equalFractionsUseRecipeTitleInsteadOfMatchedCount() {
    Ingredient egg = ingredient(1, "Яйцо");
    Ingredient milk = ingredient(2, "Молоко");
    Ingredient flour = ingredient(3, "Мука");
    Ingredient salt = ingredient(4, "Соль");
    List<Recipe> recipes =
        List.of(recipe(1, "Б", egg, milk, flour, salt), recipe(2, "А", egg, flour));
    assertThat(matcher.match(recipes, Set.of(1L, 2L)))
        .extracting(match -> match.recipe().getId())
        .containsExactly(2L, 1L);
  }

  @Test
  void resultIsReadOnlyAndInputOrderIsUnchanged() {
    Recipe second = recipe(2, "Б", ingredient(1, "Яйцо"));
    Recipe first = recipe(1, "А", ingredient(1, "Яйцо"));
    List<Recipe> recipes = new ArrayList<>(List.of(second, first));
    List<RecipeMatch> result = matcher.match(recipes, Set.of(1L));
    assertThat(recipes).containsExactly(second, first);
    assertThatThrownBy(result::clear).isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(result.getFirst().missingIngredients()::clear)
        .isInstanceOf(UnsupportedOperationException.class);
  }

  private static Recipe emptyLegacyRecipe() {
    Recipe recipe = recipe(2, "Пустой", ingredient(3, "Соль"));
    ReflectionTestUtils.setField(recipe, "ingredients", new ArrayList<Ingredient>());
    return recipe;
  }

  private static Ingredient ingredient(long id, String name) {
    Ingredient ingredient = new Ingredient(name);
    ReflectionTestUtils.setField(ingredient, "id", id);
    return ingredient;
  }

  private static Recipe recipe(long id, String title, Ingredient... ingredients) {
    Recipe recipe = new Recipe(title, "Приготовьте блюдо.", 15, List.of(ingredients));
    ReflectionTestUtils.setField(recipe, "id", id);
    return recipe;
  }
}
