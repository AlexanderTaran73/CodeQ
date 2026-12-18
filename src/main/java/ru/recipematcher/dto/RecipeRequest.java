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
    @NotBlank @Size(max = 120) String title,
    @NotBlank @Size(max = 5000) String instructions,
    @NotNull @Min(1) @Max(1440) Integer cookingMinutes,
    @NotEmpty @Size(max = 30) List<@NotNull @Positive Long> ingredientIds) {
  public RecipeRequest {
    title = title == null ? null : title.strip();
    instructions = instructions == null ? null : instructions.strip();
  }
}
