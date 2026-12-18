package ru.recipematcher.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.recipematcher.exception.InvalidRequestException;
import ru.recipematcher.model.Ingredient;
import ru.recipematcher.repository.IngredientRepository;

class IngredientResolverTest {
  private IngredientRepository repository;
  private IngredientResolver resolver;

  @BeforeEach
  void setUp() {
    repository = mock(IngredientRepository.class);
    resolver = new IngredientResolver(repository);
  }

  @Test
  void duplicateRecipeIngredientsAreRejectedBeforeDatabaseAccess() {
    assertThatThrownBy(() -> resolver.resolveRecipeIngredients(List.of(1L, 1L)))
        .isInstanceOf(InvalidRequestException.class)
        .hasMessage("Ингредиенты рецепта не должны повторяться");
    verifyNoInteractions(repository);
  }

  @Test
  void knownRecipeIngredientsAreResolvedOnce() {
    Ingredient egg = new Ingredient("Яйцо");
    Ingredient milk = new Ingredient("Молоко");
    when(repository.findAllById(any())).thenReturn(List.of(egg, milk));
    assertThat(resolver.resolveRecipeIngredients(List.of(2L, 1L))).containsExactly(egg, milk);
    verify(repository).findAllById(Set.of(1L, 2L));
  }

  @Test
  void partiallyUnknownRecipeIngredientsAreRejected() {
    when(repository.findAllById(any())).thenReturn(List.of(new Ingredient("Яйцо")));
    assertThatThrownBy(() -> resolver.resolveRecipeIngredients(List.of(1L, 999L)))
        .isInstanceOf(InvalidRequestException.class)
        .hasMessage("Рецепт содержит неизвестные ингредиенты");
  }

  @Test
  void emptyPantryDoesNotAccessDatabase() {
    assertThat(resolver.resolveAvailableIds(List.of())).isEmpty();
    verifyNoInteractions(repository);
  }

  @Test
  void pantryDuplicatesAreDeduplicatedBeforeValidation() {
    when(repository.findAllById(any())).thenReturn(List.of(new Ingredient("Яйцо")));
    Set<Long> result = resolver.resolveAvailableIds(List.of(1L, 1L, 1L));
    assertThat(result).containsExactly(1L);
    verify(repository).findAllById(Set.of(1L));
    assertThatThrownBy(() -> result.add(2L)).isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void unknownPantryIngredientsUsePantryErrorMessage() {
    when(repository.findAllById(any())).thenReturn(List.of());
    assertThatThrownBy(() -> resolver.resolveAvailableIds(List.of(999L)))
        .isInstanceOf(InvalidRequestException.class)
        .hasMessage("Выбраны неизвестные ингредиенты");
  }
}
