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
import java.util.List;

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
    List<Ingredient> nextIngredients = List.copyOf(ingredients);
    this.title = title;
    this.instructions = instructions;
    this.cookingMinutes = cookingMinutes;
    this.ingredients.clear();
    this.ingredients.addAll(nextIngredients);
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
