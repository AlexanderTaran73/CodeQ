package ru.recipematcher.dto;

import java.math.BigDecimal;
import java.util.List;

public record MatchDto(
    RecipeDto recipe,
    int matchedCount,
    int totalCount,
    BigDecimal matchPercentage,
    List<IngredientDto> missingIngredients) {}
