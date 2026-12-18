package ru.recipematcher.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import ru.recipematcher.exception.InvalidRequestException;

@Entity
@Table(name = "recipe")
public class Recipe {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 120)
  private String title;

  @Column(nullable = false, length = 5000)
  private String instructions;

  @Column(name = "cooking_minutes", nullable = false)
  private int cookingMinutes;

  @ManyToMany
  @JoinTable(
      name = "recipe_ingredient",
      joinColumns = @JoinColumn(name = "recipe_id"),
      inverseJoinColumns = @JoinColumn(name = "ingredient_id"))
  private List<Ingredient> ingredients = new ArrayList<>();

  protected Recipe() {}

  public Recipe(
      String title, String instructions, int cookingMinutes, List<Ingredient> ingredients) {
    update(title, instructions, cookingMinutes, ingredients);
  }

  public void update(
      String title, String instructions, int cookingMinutes, List<Ingredient> ingredients) {
    String nextTitle = normalizeText(title, 120, "Название");
    String nextInstructions = normalizeText(instructions, 5000, "Инструкция");
    if (cookingMinutes < 1 || cookingMinutes > 1440) {
      throw new InvalidRequestException("Время приготовления должно составлять от 1 до 1440 минут");
    }
    List<Ingredient> nextIngredients = validateIngredients(ingredients);
    this.title = nextTitle;
    this.instructions = nextInstructions;
    this.cookingMinutes = cookingMinutes;
    this.ingredients.clear();
    this.ingredients.addAll(nextIngredients);
  }

  private static String normalizeText(String value, int maxLength, String field) {
    if (value == null || value.isBlank()) {
      throw new InvalidRequestException(field + " не может быть пустым");
    }
    String normalized = value.strip();
    if (normalized.length() > maxLength) {
      throw new InvalidRequestException(field + " превышает допустимую длину");
    }
    return normalized;
  }

  private static List<Ingredient> validateIngredients(List<Ingredient> ingredients) {
    if (ingredients == null || ingredients.isEmpty() || ingredients.size() > 30) {
      throw new InvalidRequestException("Рецепт должен содержать от 1 до 30 ингредиентов");
    }
    Set<Object> uniqueIngredients = new HashSet<>();
    for (Ingredient ingredient : ingredients) {
      if (ingredient == null) {
        throw new InvalidRequestException("Ингредиент не может быть пустым");
      }
      Object identity = ingredient.getId() == null ? ingredient : ingredient.getId();
      if (!uniqueIngredients.add(identity)) {
        throw new InvalidRequestException("Ингредиенты рецепта не должны повторяться");
      }
    }
    return List.copyOf(ingredients);
  }

  public Long getId() {
    return id;
  }

  public String getTitle() {
    return title;
  }

  public String getInstructions() {
    return instructions;
  }

  public int getCookingMinutes() {
    return cookingMinutes;
  }

  public List<Ingredient> getIngredients() {
    return Collections.unmodifiableList(ingredients);
  }
}
