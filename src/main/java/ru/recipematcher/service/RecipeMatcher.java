package ru.recipematcher.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;
import ru.recipematcher.dto.MatchDto;
import ru.recipematcher.mapper.RecipeMapper;
import ru.recipematcher.model.Ingredient;
import ru.recipematcher.model.Recipe;

@Component
public class RecipeMatcher {
  private final RecipeMapper recipeMapper;

  public RecipeMatcher(RecipeMapper recipeMapper) {
    this.recipeMapper = recipeMapper;
  }

  public List<MatchDto> match(List<Recipe> recipes, Set<Long> availableIds) {
    if (availableIds.isEmpty()) {
      return List.of();
    }
    List<MatchDto> matches = new ArrayList<>();
    for (Recipe recipe : recipes) {
      matchRecipe(recipe, availableIds).ifPresent(matches::add);
    }
    matches.sort(this::compareMatches);
    return List.copyOf(matches);
  }

  private Optional<MatchDto> matchRecipe(Recipe recipe, Set<Long> availableIds) {
    List<Ingredient> missing =
        recipe.getIngredients().stream()
            .filter(ingredient -> !availableIds.contains(ingredient.getId()))
            .toList();
    int total = recipe.getIngredients().size();
    int matched = total - missing.size();
    if (matched == 0) {
      return Optional.empty();
    }
    return Optional.of(
        new MatchDto(
            recipeMapper.toDto(recipe),
            matched,
            total,
            percentage(matched, total),
            recipeMapper.toIngredientDtos(missing)));
  }

  private BigDecimal percentage(int matched, int total) {
    return BigDecimal.valueOf(matched)
        .multiply(BigDecimal.valueOf(100))
        .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
  }

  private int compareMatches(MatchDto first, MatchDto second) {
    int ratioOrder =
        Long.compare(
            (long) second.matchedCount() * first.totalCount(),
            (long) first.matchedCount() * second.totalCount());
    return ratioOrder != 0
        ? ratioOrder
        : recipeMapper.compareRecipes(first.recipe(), second.recipe());
  }
}
