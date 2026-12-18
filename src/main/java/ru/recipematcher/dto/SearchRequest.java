package ru.recipematcher.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

public record SearchRequest(
    @NotNull(message = "Укажите список ингредиентов")
        @Size(max = 100, message = "Не более 100 идентификаторов")
        List<
                @NotNull(message = "Укажите идентификатор ингредиента")
                @Positive(message = "Идентификатор должен быть положительным") Long>
            ingredientIds) {}
