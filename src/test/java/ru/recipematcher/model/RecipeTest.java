package ru.recipematcher.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import ru.recipematcher.exception.InvalidRequestException;

class RecipeTest {
  @Test
  void ingredientsCannotBeChangedThroughTheGetter() {
    Recipe recipe = new Recipe("Name", "Text", 1, List.of(new Ingredient("Соль")));
    assertThatThrownBy(() -> recipe.getIngredients().clear())
        .isInstanceOf(UnsupportedOperationException.class);
    assertThat(recipe.getIngredients()).hasSize(1);
  }

  @Test
  void invalidDomainValuesAreRejected() {
    Ingredient salt = new Ingredient("Соль");
    assertThatThrownBy(() -> new Recipe(" ", "Text", 1, List.of(salt)))
        .isInstanceOf(InvalidRequestException.class);
    assertThatThrownBy(() -> new Recipe("Name", "Text", 0, List.of(salt)))
        .isInstanceOf(InvalidRequestException.class);
    assertThatThrownBy(() -> new Recipe("Name", "Text", 1, List.of()))
        .isInstanceOf(InvalidRequestException.class);
    assertThatThrownBy(() -> new Recipe("Name", "Text", 1, List.of(salt, salt)))
        .isInstanceOf(InvalidRequestException.class);
    Ingredient sameSalt = new Ingredient("Соль");
    ReflectionTestUtils.setField(salt, "id", 1L);
    ReflectionTestUtils.setField(sameSalt, "id", 1L);
    assertThatThrownBy(() -> new Recipe("Name", "Text", 1, List.of(salt, sameSalt)))
        .isInstanceOf(InvalidRequestException.class);
  }

  @Test
  void invalidUpdateDoesNotChangeAnyFields() {
    Ingredient salt = new Ingredient("Соль");
    Recipe recipe = new Recipe("Name", "Text", 1, List.of(salt));
    assertThatThrownBy(() -> recipe.update("Other", "New text", 2, List.of()))
        .isInstanceOf(InvalidRequestException.class);
    assertThat(recipe.getTitle()).isEqualTo("Name");
    assertThat(recipe.getInstructions()).isEqualTo("Text");
    assertThat(recipe.getCookingMinutes()).isEqualTo(1);
    assertThat(recipe.getIngredients()).containsExactly(salt);
  }

  @Test
  void updatingWithItsOwnIngredientsPreservesThem() {
    Ingredient salt = new Ingredient("Соль");
    Recipe recipe = new Recipe("Name", "Text", 1, List.of(salt));
    recipe.update("Other", "Text", 2, recipe.getIngredients());
    assertThat(recipe.getIngredients()).containsExactly(salt);
  }
}
