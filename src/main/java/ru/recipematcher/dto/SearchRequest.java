package ru.recipematcher.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

public record SearchRequest(
    @NotNull @Size(max = 100) List<@NotNull @Positive Long> ingredientIds) {}
