package ru.recipematcher.mapper;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;
import ru.recipematcher.dto.IngredientDto;
import ru.recipematcher.dto.RecipeDto;
import ru.recipematcher.model.Ingredient;
import ru.recipematcher.model.Recipe;

@Component
public class RecipeMapper {
  private static final Comparator<Ingredient> INGREDIENT_ORDER =
      Comparator.comparing(Ingredient::getName, String.CASE_INSENSITIVE_ORDER)
          .thenComparing(Ingredient::getId);
  private static final Comparator<RecipeDto> RECIPE_ORDER =
      Comparator.comparing(RecipeDto::title, String.CASE_INSENSITIVE_ORDER)
          .thenComparingLong(RecipeDto::id);

  public List<IngredientDto> toIngredientDtos(Collection<Ingredient> ingredients) {
    return ingredients.stream()
        .sorted(INGREDIENT_ORDER)
        .map(ingredient -> new IngredientDto(ingredient.getId(), ingredient.getName()))
        .toList();
  }

  public RecipeDto toDto(Recipe recipe) {
    return new RecipeDto(
        recipe.getId(),
        recipe.getTitle(),
        recipe.getInstructions(),
        recipe.getCookingMinutes(),
        toIngredientDtos(recipe.getIngredients()));
  }

  public List<RecipeDto> toRecipeDtos(List<Recipe> recipes) {
    return recipes.stream().map(this::toDto).sorted(RECIPE_ORDER).toList();
  }

  public int compareRecipes(RecipeDto first, RecipeDto second) {
    return RECIPE_ORDER.compare(first, second);
  }
}
