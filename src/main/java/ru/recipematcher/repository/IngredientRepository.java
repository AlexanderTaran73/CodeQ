package ru.recipematcher.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.recipematcher.model.Ingredient;

public interface IngredientRepository extends JpaRepository<Ingredient, Long> {}
