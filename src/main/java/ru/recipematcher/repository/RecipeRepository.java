package ru.recipematcher.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.recipematcher.model.Recipe;

public interface RecipeRepository extends JpaRepository<Recipe, Long> {
  @Override
  @EntityGraph(attributePaths = "ingredients")
  List<Recipe> findAll();

  @Override
  @EntityGraph(attributePaths = "ingredients")
  Optional<Recipe> findById(Long id);
}
