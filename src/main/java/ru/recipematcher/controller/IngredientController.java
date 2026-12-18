package ru.recipematcher.controller;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.recipematcher.dto.IngredientDto;
import ru.recipematcher.service.IngredientService;

@RestController
@RequestMapping("/api/ingredients")
public class IngredientController {
  private final IngredientService service;

  public IngredientController(IngredientService service) {
    this.service = service;
  }

  @GetMapping
  public List<IngredientDto> ingredients() {
    return service.listIngredients();
  }
}
