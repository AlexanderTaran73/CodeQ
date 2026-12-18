package ru.recipematcher.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.recipematcher.dto.IngredientDto;
import ru.recipematcher.mapper.RecipeMapper;
import ru.recipematcher.repository.IngredientRepository;

@Service
@Transactional(readOnly = true)
public class IngredientService {
  private final IngredientRepository ingredientRepository;
  private final RecipeMapper recipeMapper;

  public IngredientService(IngredientRepository ingredientRepository, RecipeMapper recipeMapper) {
    this.ingredientRepository = ingredientRepository;
    this.recipeMapper = recipeMapper;
  }

  public List<IngredientDto> listIngredients() {
    return recipeMapper.toIngredientDtos(ingredientRepository.findAll());
  }
}
