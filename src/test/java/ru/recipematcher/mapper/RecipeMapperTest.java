package ru.recipematcher.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import ru.recipematcher.dto.IngredientDto;
import ru.recipematcher.dto.RecipeDto;
import ru.recipematcher.model.Ingredient;
import ru.recipematcher.model.Recipe;

class RecipeMapperTest {
  private final RecipeMapper mapper = new RecipeMapper();

  @Test
  void ingredientOrderUsesCaseInsensitiveNameThenIdentifier() {
    List<Ingredient> ingredients =
        List.of(ingredient(3, "яйцо"), ingredient(2, "Яйцо"), ingredient(1, "Молоко"));
    assertThat(mapper.toIngredientDtos(ingredients))
        .extracting(IngredientDto::id)
        .containsExactly(1L, 2L, 3L);
  }

  @Test
  void mapsAllRecipeFieldsWithoutReorderingEntityCollection() {
    Ingredient egg = ingredient(1, "Яйцо");
    Ingredient milk = ingredient(2, "Молоко");
    Recipe recipe = new Recipe("Омлет", "Взбейте и обжарьте.", 10, List.of(egg, milk));
    ReflectionTestUtils.setField(recipe, "id", 7L);
    RecipeDto result = mapper.toDto(recipe);
    assertThat(result.id()).isEqualTo(7L);
    assertThat(result.title()).isEqualTo("Омлет");
    assertThat(result.instructions()).isEqualTo("Взбейте и обжарьте.");
    assertThat(result.cookingMinutes()).isEqualTo(10);
    assertThat(result.ingredients()).extracting(IngredientDto::id).containsExactly(2L, 1L);
    assertThat(recipe.getIngredients()).containsExactly(egg, milk);
  }

  @Test
  void recipeOrderUsesSameTitleComparatorAsMatching() {
    Recipe first = recipe(1, "Альфа");
    Recipe second = recipe(2, "альфа");
    Recipe third = recipe(3, "Яйцо");
    List<Recipe> recipes = new ArrayList<>(List.of(third, second, first));
    List<RecipeDto> result = mapper.toRecipeDtos(recipes);
    assertThat(result).extracting(RecipeDto::id).containsExactly(1L, 2L, 3L);
    assertThat(mapper.compareRecipes(result.get(0), result.get(1))).isNegative();
    assertThat(mapper.compareRecipes(result.get(1), result.get(2))).isNegative();
    assertThat(recipes).containsExactly(third, second, first);
  }

  @Test
  void emptyCollectionsMapToEmptyCollections() {
    assertThat(mapper.toIngredientDtos(List.of())).isEmpty();
    assertThat(mapper.toRecipeDtos(List.of())).isEmpty();
  }

  private static Ingredient ingredient(long id, String name) {
    Ingredient ingredient = new Ingredient(name);
    ReflectionTestUtils.setField(ingredient, "id", id);
    return ingredient;
  }

  private static Recipe recipe(long id, String title) {
    Recipe recipe = new Recipe(title, "Приготовьте блюдо.", 15, List.of());
    ReflectionTestUtils.setField(recipe, "id", id);
    return recipe;
  }
}
