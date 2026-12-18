package ru.recipematcher.model;

import java.util.Comparator;

public final class RecipeOrder {
  public static final Comparator<Recipe> BY_TITLE_THEN_ID =
      Comparator.comparing(Recipe::getTitle, String.CASE_INSENSITIVE_ORDER)
          .thenComparing(Recipe::getId);

  private RecipeOrder() {}
}
