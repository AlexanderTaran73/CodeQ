package ru.recipematcher.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import ru.recipematcher.dto.IngredientDto;
import ru.recipematcher.dto.MatchDto;
import ru.recipematcher.exception.InvalidRequestException;
import ru.recipematcher.mapper.RecipeMapper;
import ru.recipematcher.model.Ingredient;
import ru.recipematcher.model.Recipe;
import ru.recipematcher.repository.IngredientRepository;
import ru.recipematcher.repository.RecipeRepository;

class RecipeSearchServiceTest {
  private IngredientRepository ingredients;
  private RecipeRepository recipes;
  private RecipeSearchService service;
  private Ingredient egg;
  private Ingredient milk;
  private Ingredient flour;

  @BeforeEach
  void setUp() {
    ingredients = mock(IngredientRepository.class);
    recipes = mock(RecipeRepository.class);
    RecipeMapper mapper = new RecipeMapper();
    service =
        new RecipeSearchService(
            recipes, new IngredientResolver(ingredients), new RecipeMatcher(), mapper);
    egg = ingredient(1, "Яйцо");
    milk = ingredient(2, "Молоко");
    flour = ingredient(3, "Мука");
  }

  @Test
  void emptyPantryDoesNotQueryDatabase() {
    assertThat(service.search(List.of())).isEmpty();
    verifyNoInteractions(ingredients, recipes);
  }

  @Test
  void fullMatchHasNoMissingIngredients() {
    available(egg, milk);
    when(recipes.findAll()).thenReturn(List.of(recipe(1, "Омлет", egg, milk)));
    MatchDto result = service.search(List.of(1L, 2L)).getFirst();
    assertThat(result.matchPercentage()).isEqualByComparingTo("100.0");
    assertThat(result.matchedCount()).isEqualTo(2);
    assertThat(result.totalCount()).isEqualTo(2);
    assertThat(result.missingIngredients()).isEmpty();
  }

  @Test
  void partialMatchRoundsForDisplayAndListsMissingProducts() {
    available(egg);
    when(recipes.findAll()).thenReturn(List.of(recipe(1, "Блины", egg, milk, flour)));
    MatchDto result = service.search(List.of(1L)).getFirst();
    assertThat(result.matchPercentage()).isEqualByComparingTo("33.3");
    assertThat(result.missingIngredients())
        .extracting(IngredientDto::name)
        .containsExactly("Молоко", "Мука");
  }

  @Test
  void repeatedPantryIdsDoNotIncreaseMatch() {
    available(egg);
    when(recipes.findAll()).thenReturn(List.of(recipe(1, "Омлет", egg, milk)));
    MatchDto result = service.search(List.of(1L, 1L, 1L)).getFirst();
    assertThat(result.matchPercentage()).isEqualByComparingTo("50.0");
    assertThat(result.matchedCount()).isEqualTo(1);
  }

  @Test
  void recipesWithoutMatchesAreExcluded() {
    available(egg);
    when(recipes.findAll()).thenReturn(List.of(recipe(1, "Каша", milk, flour)));
    assertThat(service.search(List.of(1L))).isEmpty();
  }

  @Test
  void unknownPantryIngredientIsRejectedBeforeLoadingRecipes() {
    when(ingredients.findAllById(any())).thenReturn(List.of());
    assertThatThrownBy(() -> service.search(List.of(999L)))
        .isInstanceOf(InvalidRequestException.class);
    verifyNoInteractions(recipes);
  }

  @Test
  void rankingUsesFractionThenTitleThenId() {
    available(egg, milk);
    when(recipes.findAll())
        .thenReturn(
            List.of(
                recipe(5, "Яичный", egg, flour),
                recipe(4, "Блины", egg, milk, flour),
                recipe(3, "Омлет", egg),
                recipe(2, "альфа", egg, flour),
                recipe(1, "Альфа", egg, flour)));
    assertThat(service.search(List.of(1L, 2L)))
        .extracting(match -> match.recipe().id())
        .containsExactly(3L, 4L, 1L, 2L, 5L);
  }

  @Test
  void equalFractionsUseTitleRegardlessOfIngredientCount() {
    available(egg, milk);
    Ingredient salt = ingredient(4, "Соль");
    when(recipes.findAll())
        .thenReturn(List.of(recipe(1, "Б", egg, flour), recipe(2, "А", egg, milk, flour, salt)));
    assertThat(service.search(List.of(1L, 2L)))
        .extracting(match -> match.recipe().id())
        .containsExactly(2L, 1L);
  }

  private void available(Ingredient... values) {
    when(ingredients.findAllById(any())).thenReturn(List.of(values));
  }

  private static Ingredient ingredient(long id, String name) {
    Ingredient value = new Ingredient(name);
    ReflectionTestUtils.setField(value, "id", id);
    return value;
  }

  private static Recipe recipe(long id, String title, Ingredient... values) {
    Recipe value = new Recipe(title, "Приготовьте блюдо.", 15, new ArrayList<>(List.of(values)));
    ReflectionTestUtils.setField(value, "id", id);
    return value;
  }
}
