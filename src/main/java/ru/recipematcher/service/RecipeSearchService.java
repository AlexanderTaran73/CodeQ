package ru.recipematcher.service;

import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.recipematcher.dto.MatchDto;
import ru.recipematcher.mapper.RecipeMapper;
import ru.recipematcher.repository.RecipeRepository;

@Service
@Transactional(readOnly = true)
public class RecipeSearchService {
  private final RecipeRepository recipeRepository;
  private final IngredientResolver ingredientResolver;
  private final RecipeMatcher recipeMatcher;
  private final RecipeMapper recipeMapper;

  public RecipeSearchService(
      RecipeRepository recipeRepository,
      IngredientResolver ingredientResolver,
      RecipeMatcher recipeMatcher,
      RecipeMapper recipeMapper) {
    this.recipeRepository = recipeRepository;
    this.ingredientResolver = ingredientResolver;
    this.recipeMatcher = recipeMatcher;
    this.recipeMapper = recipeMapper;
  }

  public List<MatchDto> search(List<Long> ingredientIds) {
    Set<Long> availableIds = ingredientResolver.resolveAvailableIds(ingredientIds);
    if (availableIds.isEmpty()) {
      return List.of();
    }
    return recipeMapper.toMatchDtos(recipeMatcher.match(recipeRepository.findAll(), availableIds));
  }
}
