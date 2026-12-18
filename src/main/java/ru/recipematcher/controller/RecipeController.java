package ru.recipematcher.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.recipematcher.dto.IngredientDto;
import ru.recipematcher.dto.MatchDto;
import ru.recipematcher.dto.RecipeDto;
import ru.recipematcher.dto.RecipeRequest;
import ru.recipematcher.dto.SearchRequest;
import ru.recipematcher.service.RecipeService;

@RestController
@RequestMapping("/api")
@Validated
public class RecipeController {
  private final RecipeService recipeService;

  public RecipeController(RecipeService recipeService) {
    this.recipeService = recipeService;
  }

  @GetMapping("/ingredients")
  public List<IngredientDto> ingredients() {
    return recipeService.listIngredients();
  }

  @GetMapping("/recipes")
  public List<RecipeDto> recipes() {
    return recipeService.listRecipes();
  }

  @GetMapping("/recipes/{id}")
  public RecipeDto recipe(@PathVariable @Positive long id) {
    return recipeService.getRecipe(id);
  }

  @PostMapping("/recipes")
  public ResponseEntity<RecipeDto> create(@Valid @RequestBody RecipeRequest request) {
    RecipeDto created = recipeService.createRecipe(request);
    return ResponseEntity.created(URI.create("/api/recipes/" + created.id())).body(created);
  }

  @PutMapping("/recipes/{id}")
  public RecipeDto update(
      @PathVariable @Positive long id, @Valid @RequestBody RecipeRequest request) {
    return recipeService.updateRecipe(id, request);
  }

  @DeleteMapping("/recipes/{id}")
  public ResponseEntity<Void> delete(@PathVariable @Positive long id) {
    recipeService.deleteRecipe(id);
    return ResponseEntity.noContent().build();
  }

  @PostMapping("/search")
  public List<MatchDto> search(@Valid @RequestBody SearchRequest request) {
    return recipeService.search(request);
  }
}
