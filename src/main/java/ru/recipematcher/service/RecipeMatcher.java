package ru.recipematcher.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;
import ru.recipematcher.model.Ingredient;
import ru.recipematcher.model.Recipe;
import ru.recipematcher.model.RecipeMatch;
import ru.recipematcher.model.RecipeOrder;

@Component
public class RecipeMatcher {
  public List<RecipeMatch> match(List<Recipe> recipes, Set<Long> availableIds) {
    if (availableIds.isEmpty()) {
      return List.of();
    }
    List<RecipeMatch> matches = new ArrayList<>();
    for (Recipe recipe : recipes) {
      matchRecipe(recipe, availableIds).ifPresent(matches::add);
    }
    matches.sort(this::compareMatches);
    return List.copyOf(matches);
  }

  private Optional<RecipeMatch> matchRecipe(Recipe recipe, Set<Long> availableIds) {
    List<Ingredient> ingredients = recipe.getIngredients();
    List<Ingredient> missing =
        ingredients.stream()
            .filter(ingredient -> !availableIds.contains(ingredient.getId()))
            .toList();
    int total = ingredients.size();
    int matched = total - missing.size();
    if (matched == 0) {
      return Optional.empty();
    }
    BigDecimal percentage =
        BigDecimal.valueOf(matched)
            .multiply(BigDecimal.valueOf(100))
            .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
    return Optional.of(new RecipeMatch(recipe, matched, total, percentage, missing));
  }

  private int compareMatches(RecipeMatch first, RecipeMatch second) {
    int ratioOrder =
        Long.compare(
            (long) second.matchedCount() * first.totalCount(),
            (long) first.matchedCount() * second.totalCount());
    return ratioOrder != 0
        ? ratioOrder
        : RecipeOrder.BY_TITLE_THEN_ID.compare(first.recipe(), second.recipe());
  }
}
