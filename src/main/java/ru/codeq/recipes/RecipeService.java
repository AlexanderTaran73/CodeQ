package ru.codeq.recipes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class RecipeService {
  private final IngredientRepository ingredientRepository;
  private final RecipeRepository recipeRepository;

  public RecipeService(
      IngredientRepository ingredientRepository, RecipeRepository recipeRepository) {
    this.ingredientRepository = ingredientRepository;
    this.recipeRepository = recipeRepository;
  }

  public List<IngredientDto> listIngredients() {
    return ingredientRepository.findAll().stream()
        .sorted(
            Comparator.comparing(Ingredient::getName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Ingredient::getId))
        .map(ingredient -> new IngredientDto(ingredient.getId(), ingredient.getName()))
        .toList();
  }

  public List<RecipeDto> listRecipes() {
    return recipeRepository.findAll().stream()
        .sorted(
            Comparator.comparing(Recipe::getTitle, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Recipe::getId))
        .map(this::toDto)
        .toList();
  }

  public RecipeDto getRecipe(long id) {
    return toDto(findRecipe(id));
  }

  @Transactional
  public RecipeDto createRecipe(RecipeRequest request) {
    List<Ingredient> ingredients = resolveRecipeIngredients(request.ingredientIds());
    Recipe recipe =
        new Recipe(
            request.title().strip(),
            request.instructions().strip(),
            request.cookingMinutes(),
            ingredients);
    return toDto(recipeRepository.save(recipe));
  }

  @Transactional
  public RecipeDto updateRecipe(long id, RecipeRequest request) {
    Recipe recipe = findRecipe(id);
    List<Ingredient> ingredients = resolveRecipeIngredients(request.ingredientIds());
    recipe.update(
        request.title().strip(),
        request.instructions().strip(),
        request.cookingMinutes(),
        ingredients);
    return toDto(recipeRepository.save(recipe));
  }

  @Transactional
  public void deleteRecipe(long id) {
    recipeRepository.delete(findRecipe(id));
  }

  public List<MatchDto> search(SearchRequest request) {
    Set<Long> availableIds = new HashSet<>(request.ingredientIds());
    if (availableIds.isEmpty()) {
      return List.of();
    }
    List<Ingredient> availableIngredients = ingredientRepository.findAllById(availableIds);
    if (availableIngredients.size() != availableIds.size()) {
      throw new InvalidRequestException("Выбраны неизвестные ингредиенты");
    }

    List<MatchDto> matches = new ArrayList<>();
    for (Recipe recipe : recipeRepository.findAll()) {
      List<Ingredient> ingredients = recipe.getIngredients();
      int total = ingredients.size();
      List<IngredientDto> missing =
          ingredients.stream()
              .filter(ingredient -> !availableIds.contains(ingredient.getId()))
              .sorted(
                  Comparator.comparing(Ingredient::getName, String.CASE_INSENSITIVE_ORDER)
                      .thenComparing(Ingredient::getId))
              .map(ingredient -> new IngredientDto(ingredient.getId(), ingredient.getName()))
              .toList();
      int matched = total - missing.size();
      if (matched == 0) {
        continue;
      }
      BigDecimal percentage =
          BigDecimal.valueOf(matched)
              .multiply(BigDecimal.valueOf(100))
              .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
      matches.add(new MatchDto(toDto(recipe), matched, total, percentage, missing));
    }
    matches.sort(
        (first, second) -> {
          int ratioOrder =
              Long.compare(
                  (long) second.matchedCount() * first.totalCount(),
                  (long) first.matchedCount() * second.totalCount());
          if (ratioOrder != 0) {
            return ratioOrder;
          }
          int titleOrder =
              String.CASE_INSENSITIVE_ORDER.compare(
                  first.recipe().title(), second.recipe().title());
          if (titleOrder != 0) {
            return titleOrder;
          }
          return Long.compare(first.recipe().id(), second.recipe().id());
        });
    return List.copyOf(matches);
  }

  private Recipe findRecipe(long id) {
    return recipeRepository.findById(id).orElseThrow(() -> new RecipeNotFoundException(id));
  }

  private List<Ingredient> resolveRecipeIngredients(List<Long> ingredientIds) {
    Set<Long> uniqueIds = new HashSet<>(ingredientIds);
    if (uniqueIds.size() != ingredientIds.size()) {
      throw new InvalidRequestException("Ингредиенты рецепта не должны повторяться");
    }
    List<Ingredient> ingredients = ingredientRepository.findAllById(uniqueIds);
    if (ingredients.size() != uniqueIds.size()) {
      throw new InvalidRequestException("Рецепт содержит неизвестные ингредиенты");
    }
    return ingredients;
  }

  private RecipeDto toDto(Recipe recipe) {
    List<IngredientDto> ingredients =
        recipe.getIngredients().stream()
            .sorted(
                Comparator.comparing(Ingredient::getName, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(Ingredient::getId))
            .map(ingredient -> new IngredientDto(ingredient.getId(), ingredient.getName()))
            .toList();
    return new RecipeDto(
        recipe.getId(),
        recipe.getTitle(),
        recipe.getInstructions(),
        recipe.getCookingMinutes(),
        ingredients);
  }
}
