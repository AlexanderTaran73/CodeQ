package ru.recipematcher.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

public record RecipeRequest(
    @NotBlank(message = "Укажите название")
        @Size(max = 120, message = "Название не должно превышать 120 символов")
        String title,
    @NotBlank(message = "Укажите инструкцию")
        @Size(max = 5000, message = "Инструкция не должна превышать 5000 символов")
        String instructions,
    @NotNull(message = "Укажите время приготовления")
        @Min(value = 1, message = "Минимальное время — 1 минута")
        @Max(value = 1440, message = "Максимальное время — 1440 минут")
        Integer cookingMinutes,
    @NotEmpty(message = "Выберите ингредиенты")
        @Size(max = 30, message = "Не более 30 ингредиентов")
        List<
                @NotNull(message = "Укажите идентификатор ингредиента")
                @Positive(message = "Идентификатор должен быть положительным") Long>
            ingredientIds) {
  public RecipeRequest {
    title = title == null ? null : title.strip();
    instructions = instructions == null ? null : instructions.strip();
  }
}
