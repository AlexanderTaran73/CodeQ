package ru.recipematcher.service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;
import ru.recipematcher.exception.InvalidRequestException;
import ru.recipematcher.model.Ingredient;
import ru.recipematcher.repository.IngredientRepository;

@Component
public class IngredientResolver {
  private final IngredientRepository ingredientRepository;

  public IngredientResolver(IngredientRepository ingredientRepository) {
    this.ingredientRepository = ingredientRepository;
  }

  public List<Ingredient> resolveRecipeIngredients(List<Long> ingredientIds) {
    Set<Long> uniqueIds = new HashSet<>(ingredientIds);
    if (uniqueIds.size() != ingredientIds.size()) {
      throw new InvalidRequestException("Ингредиенты рецепта не должны повторяться");
    }
    return findKnownIngredients(uniqueIds, "Рецепт содержит неизвестные ингредиенты");
  }

  public Set<Long> resolveAvailableIds(List<Long> ingredientIds) {
    Set<Long> uniqueIds = new HashSet<>(ingredientIds);
    if (!uniqueIds.isEmpty()) {
      findKnownIngredients(uniqueIds, "Выбраны неизвестные ингредиенты");
    }
    return Set.copyOf(uniqueIds);
  }

  private List<Ingredient> findKnownIngredients(Set<Long> ingredientIds, String errorMessage) {
    List<Ingredient> ingredients = ingredientRepository.findAllById(ingredientIds);
    if (ingredients.size() != ingredientIds.size()) {
      throw new InvalidRequestException(errorMessage);
    }
    return ingredients;
  }
}
