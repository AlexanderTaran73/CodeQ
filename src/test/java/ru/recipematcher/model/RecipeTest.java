package ru.recipematcher.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class RecipeTest {
  @Test
  void ingredientsCannotBeChangedThroughTheGetter() {
    Recipe recipe = new Recipe("Name", "Text", 1, List.of(new Ingredient("Соль")));
    assertThatThrownBy(() -> recipe.getIngredients().clear())
        .isInstanceOf(UnsupportedOperationException.class);
    assertThat(recipe.getIngredients()).hasSize(1);
  }

  @Test
  void updatingWithItsOwnIngredientsPreservesThem() {
    Ingredient salt = new Ingredient("Соль");
    Recipe recipe = new Recipe("Name", "Text", 1, List.of(salt));
    recipe.update("Other", "Text", 2, recipe.getIngredients());
    assertThat(recipe.getIngredients()).containsExactly(salt);
  }
}
