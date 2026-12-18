package ru.recipematcher.model;

import java.math.BigDecimal;
import java.util.List;

/** Result of evaluating one recipe against available ingredients. */
public record RecipeMatch(
    Recipe recipe,
    int matchedCount,
    int totalCount,
    BigDecimal matchPercentage,
    List<Ingredient> missingIngredients) {
  public RecipeMatch {
    missingIngredients = List.copyOf(missingIngredients);
  }
}
