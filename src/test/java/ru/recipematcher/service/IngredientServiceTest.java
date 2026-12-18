package ru.recipematcher.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import ru.recipematcher.dto.IngredientDto;
import ru.recipematcher.mapper.RecipeMapper;
import ru.recipematcher.model.Ingredient;
import ru.recipematcher.repository.IngredientRepository;

class IngredientServiceTest {
  private IngredientRepository ingredients;
  private IngredientService service;
  private Ingredient egg;
  private Ingredient milk;
  private Ingredient flour;

  @BeforeEach
  void setUp() {
    ingredients = mock(IngredientRepository.class);
    RecipeMapper mapper = new RecipeMapper();
    service = new IngredientService(ingredients, mapper);
    egg = ingredient(1, "Яйцо");
    milk = ingredient(2, "Молоко");
    flour = ingredient(3, "Мука");
  }

  @Test
  void listIngredientsHasStableAlphabeticalOrder() {
    when(ingredients.findAll()).thenReturn(List.of(egg, flour, milk));
    assertThat(service.listIngredients())
        .extracting(IngredientDto::name)
        .containsExactly("Молоко", "Мука", "Яйцо");
  }

  private static Ingredient ingredient(long id, String name) {
    Ingredient value = new Ingredient(name);
    ReflectionTestUtils.setField(value, "id", id);
    return value;
  }
}
