package ru.recipematcher.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import ru.recipematcher.dto.IngredientDto;
import ru.recipematcher.dto.MatchDto;
import ru.recipematcher.dto.RecipeDto;
import ru.recipematcher.dto.RecipeRequest;
import ru.recipematcher.dto.SearchRequest;
import ru.recipematcher.exception.InvalidRequestException;
import ru.recipematcher.exception.RecipeNotFoundException;
import ru.recipematcher.mapper.RecipeMapper;
import ru.recipematcher.model.Ingredient;
import ru.recipematcher.model.Recipe;
import ru.recipematcher.repository.IngredientRepository;
import ru.recipematcher.repository.RecipeRepository;

class RecipeServiceTest {
  private IngredientRepository ingredients;
  private RecipeRepository recipes;
  private RecipeService service;
  private Ingredient egg;
  private Ingredient milk;
  private Ingredient flour;

  @BeforeEach
  void setUp() {
    ingredients = mock(IngredientRepository.class);
    recipes = mock(RecipeRepository.class);
    RecipeMapper mapper = new RecipeMapper();
    service =
        new RecipeService(
            ingredients,
            recipes,
            new IngredientResolver(ingredients),
            mapper,
            new RecipeMatcher(mapper));
    egg = ingredient(1, "Яйцо");
    milk = ingredient(2, "Молоко");
    flour = ingredient(3, "Мука");
  }

  @Test
  void emptyPantryDoesNotQueryDatabase() {
    assertThat(service.search(new SearchRequest(List.of()))).isEmpty();
    verifyNoInteractions(ingredients, recipes);
  }

  @Test
  void fullMatchHasNoMissingIngredients() {
    available(egg, milk);
    when(recipes.findAll()).thenReturn(List.of(recipe(1, "Омлет", egg, milk)));
    MatchDto result = service.search(new SearchRequest(List.of(1L, 2L))).getFirst();
    assertThat(result.matchPercentage()).isEqualByComparingTo("100.0");
    assertThat(result.matchedCount()).isEqualTo(2);
    assertThat(result.totalCount()).isEqualTo(2);
    assertThat(result.missingIngredients()).isEmpty();
  }

  @Test
  void partialMatchRoundsForDisplayAndListsMissingProducts() {
    available(egg);
    when(recipes.findAll()).thenReturn(List.of(recipe(1, "Блины", egg, milk, flour)));
    MatchDto result = service.search(new SearchRequest(List.of(1L))).getFirst();
    assertThat(result.matchPercentage()).isEqualByComparingTo("33.3");
    assertThat(result.missingIngredients())
        .extracting(IngredientDto::name)
        .containsExactly("Молоко", "Мука");
  }

  @Test
  void repeatedPantryIdsDoNotIncreaseMatch() {
    available(egg);
    when(recipes.findAll()).thenReturn(List.of(recipe(1, "Омлет", egg, milk)));
    MatchDto result = service.search(new SearchRequest(List.of(1L, 1L, 1L))).getFirst();
    assertThat(result.matchPercentage()).isEqualByComparingTo("50.0");
    assertThat(result.matchedCount()).isEqualTo(1);
  }

  @Test
  void recipesWithoutMatchesAreExcluded() {
    available(egg);
    when(recipes.findAll()).thenReturn(List.of(recipe(1, "Каша", milk, flour)));
    assertThat(service.search(new SearchRequest(List.of(1L)))).isEmpty();
  }

  @Test
  void unknownPantryIngredientIsRejectedBeforeLoadingRecipes() {
    when(ingredients.findAllById(any())).thenReturn(List.of());
    assertThatThrownBy(() -> service.search(new SearchRequest(List.of(999L))))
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
    assertThat(service.search(new SearchRequest(List.of(1L, 2L))))
        .extracting(match -> match.recipe().id())
        .containsExactly(3L, 4L, 1L, 2L, 5L);
  }

  @Test
  void equalFractionsUseTitleRegardlessOfIngredientCount() {
    available(egg, milk);
    Ingredient salt = ingredient(4, "Соль");
    when(recipes.findAll())
        .thenReturn(List.of(recipe(1, "Б", egg, flour), recipe(2, "А", egg, milk, flour, salt)));
    assertThat(service.search(new SearchRequest(List.of(1L, 2L))))
        .extracting(match -> match.recipe().id())
        .containsExactly(2L, 1L);
  }

  @Test
  void listIngredientsHasStableAlphabeticalOrder() {
    when(ingredients.findAll()).thenReturn(List.of(egg, flour, milk));
    assertThat(service.listIngredients())
        .extracting(IngredientDto::name)
        .containsExactly("Молоко", "Мука", "Яйцо");
  }

  @Test
  void recipeListAndItsIngredientsHaveStableOrder() {
    when(recipes.findAll()).thenReturn(List.of(recipe(2, "Б", egg, milk), recipe(1, "А", flour)));
    List<RecipeDto> result = service.listRecipes();
    assertThat(result).extracting(RecipeDto::title).containsExactly("А", "Б");
    assertThat(result.get(1).ingredients())
        .extracting(IngredientDto::name)
        .containsExactly("Молоко", "Яйцо");
  }

  @Test
  void getRecipeMapsAllFields() {
    when(recipes.findById(7L)).thenReturn(Optional.of(recipe(7, "Омлет", egg)));
    RecipeDto result = service.getRecipe(7);
    assertThat(result.id()).isEqualTo(7);
    assertThat(result.title()).isEqualTo("Омлет");
    assertThat(result.instructions()).isEqualTo("Приготовьте блюдо.");
    assertThat(result.cookingMinutes()).isEqualTo(15);
  }

  @Test
  void missingRecipeIsReported() {
    when(recipes.findById(999L)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.getRecipe(999)).isInstanceOf(RecipeNotFoundException.class);
  }

  @Test
  void createTrimsTextAndPersistsRecipe() {
    available(egg);
    when(recipes.save(any()))
        .thenAnswer(
            invocation -> {
              Recipe value = invocation.getArgument(0);
              ReflectionTestUtils.setField(value, "id", 10L);
              return value;
            });
    RecipeDto result =
        service.createRecipe(new RecipeRequest("  Омлет  ", "  Взбейте.  ", 5, List.of(1L)));
    assertThat(result.id()).isEqualTo(10);
    assertThat(result.title()).isEqualTo("Омлет");
    assertThat(result.instructions()).isEqualTo("Взбейте.");
    assertThat(result.cookingMinutes()).isEqualTo(5);
  }

  @Test
  void duplicateRecipeIngredientsAreRejected() {
    assertThatThrownBy(() -> service.createRecipe(request(List.of(1L, 1L))))
        .isInstanceOf(InvalidRequestException.class);
    verifyNoInteractions(ingredients, recipes);
  }

  @Test
  void unknownRecipeIngredientsAreRejected() {
    when(ingredients.findAllById(any())).thenReturn(List.of());
    assertThatThrownBy(() -> service.createRecipe(request(List.of(999L))))
        .isInstanceOf(InvalidRequestException.class);
    verify(recipes, never()).save(any());
  }

  @Test
  void updateChangesExistingRecipe() {
    available(milk);
    Recipe existing = recipe(1, "Омлет", egg);
    when(recipes.findById(1L)).thenReturn(Optional.of(existing));
    when(recipes.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    RecipeDto result =
        service.updateRecipe(1, new RecipeRequest(" Каша ", " Варите. ", 20, List.of(2L)));
    assertThat(result.title()).isEqualTo("Каша");
    assertThat(result.ingredients()).extracting(IngredientDto::id).containsExactly(2L);
    assertThat(result.cookingMinutes()).isEqualTo(20);
  }

  @Test
  void failedUpdateDoesNotMutateRecipe() {
    Recipe existing = recipe(1, "Омлет", egg);
    when(recipes.findById(1L)).thenReturn(Optional.of(existing));
    when(ingredients.findAllById(any())).thenReturn(List.of());
    assertThatThrownBy(() -> service.updateRecipe(1, request(List.of(999L))))
        .isInstanceOf(InvalidRequestException.class);
    assertThat(existing.getTitle()).isEqualTo("Омлет");
    assertThat(existing.getIngredients()).containsExactly(egg);
  }

  @Test
  void deleteRemovesOnlyFoundRecipe() {
    Recipe existing = recipe(1, "Омлет", egg);
    when(recipes.findById(1L)).thenReturn(Optional.of(existing));
    service.deleteRecipe(1);
    verify(recipes).delete(existing);
  }

  @Test
  void deleteMissingRecipeDoesNotWrite() {
    when(recipes.findById(999L)).thenReturn(Optional.empty());
    assertThatThrownBy(() -> service.deleteRecipe(999)).isInstanceOf(RecipeNotFoundException.class);
    verify(recipes, never()).delete(any());
  }

  private void available(Ingredient... values) {
    when(ingredients.findAllById(any())).thenReturn(List.of(values));
  }

  private static RecipeRequest request(List<Long> ids) {
    return new RecipeRequest("Название", "Инструкция", 15, ids);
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
