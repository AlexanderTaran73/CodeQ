package ru.recipematcher.dto;

import java.util.List;

public record RecipeDto(
    long id,
    String title,
    String instructions,
    int cookingMinutes,
    List<IngredientDto> ingredients) {}
