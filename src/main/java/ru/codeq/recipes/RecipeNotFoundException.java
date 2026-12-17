package ru.codeq.recipes;

public class RecipeNotFoundException extends RuntimeException {
  public RecipeNotFoundException(long id) {
    super("Рецепт с идентификатором " + id + " не найден");
  }
}
