package ru.recipematcher.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.recipematcher.dto.MatchDto;
import ru.recipematcher.dto.SearchRequest;
import ru.recipematcher.service.RecipeSearchService;

@RestController
@RequestMapping("/api/search")
public class RecipeSearchController {
  private final RecipeSearchService service;

  public RecipeSearchController(RecipeSearchService service) {
    this.service = service;
  }

  @PostMapping
  public List<MatchDto> search(@Valid @RequestBody SearchRequest request) {
    return service.search(request.ingredientIds());
  }
}
