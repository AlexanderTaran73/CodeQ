package ru.recipematcher.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.recipematcher.dto.RecipeDto;
import ru.recipematcher.dto.RecipeRequest;
import ru.recipematcher.exception.RecipeNotFoundException;
import ru.recipematcher.mapper.RecipeMapper;
import ru.recipematcher.model.Ingredient;
import ru.recipematcher.model.Recipe;
import ru.recipematcher.repository.RecipeRepository;

@Service
@Transactional(readOnly = true)
public class RecipeService {
  private final RecipeRepository recipeRepository;
  private final IngredientResolver ingredientResolver;
  private final RecipeMapper recipeMapper;

  public RecipeService(
      RecipeRepository recipeRepository,
      IngredientResolver ingredientResolver,
      RecipeMapper recipeMapper) {
    this.recipeRepository = recipeRepository;
    this.ingredientResolver = ingredientResolver;
    this.recipeMapper = recipeMapper;
  }

  public List<RecipeDto> listRecipes() {
    return recipeMapper.toRecipeDtos(recipeRepository.findAll());
  }

  public RecipeDto getRecipe(long id) {
    return recipeMapper.toDto(findRecipe(id));
  }

  @Transactional
  public RecipeDto createRecipe(RecipeRequest request) {
    List<Ingredient> ingredients =
        ingredientResolver.resolveRecipeIngredients(request.ingredientIds());
    Recipe recipe =
        new Recipe(request.title(), request.instructions(), request.cookingMinutes(), ingredients);
    return recipeMapper.toDto(recipeRepository.save(recipe));
  }

  @Transactional
  public RecipeDto updateRecipe(long id, RecipeRequest request) {
    Recipe recipe = findRecipe(id);
    List<Ingredient> ingredients =
        ingredientResolver.resolveRecipeIngredients(request.ingredientIds());
    recipe.update(request.title(), request.instructions(), request.cookingMinutes(), ingredients);
    return recipeMapper.toDto(recipeRepository.save(recipe));
  }

  @Transactional
  public void deleteRecipe(long id) {
    recipeRepository.delete(findRecipe(id));
  }

  private Recipe findRecipe(long id) {
    return recipeRepository.findById(id).orElseThrow(() -> new RecipeNotFoundException(id));
  }
}
