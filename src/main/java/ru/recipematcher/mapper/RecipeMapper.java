package ru.recipematcher.mapper;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;
import ru.recipematcher.dto.IngredientDto;
import ru.recipematcher.dto.MatchDto;
import ru.recipematcher.dto.RecipeDto;
import ru.recipematcher.model.Ingredient;
import ru.recipematcher.model.Recipe;
import ru.recipematcher.model.RecipeMatch;
import ru.recipematcher.model.RecipeOrder;

@Component
public class RecipeMapper {
  private static final Comparator<Ingredient> INGREDIENT_ORDER =
      Comparator.comparing(Ingredient::getName, String.CASE_INSENSITIVE_ORDER)
          .thenComparing(Ingredient::getId);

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
    return recipes.stream().sorted(RecipeOrder.BY_TITLE_THEN_ID).map(this::toDto).toList();
  }

  public List<MatchDto> toMatchDtos(List<RecipeMatch> matches) {
    return matches.stream()
        .map(
            match ->
                new MatchDto(
                    toDto(match.recipe()),
                    match.matchedCount(),
                    match.totalCount(),
                    match.matchPercentage(),
                    toIngredientDtos(match.missingIngredients())))
        .toList();
  }
}
