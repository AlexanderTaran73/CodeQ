package ru.recipematcher.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ru.recipematcher.dto.RecipeRequest;
import ru.recipematcher.dto.SearchRequest;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Transactional
class RecipeApiTest {
  @Autowired private MockMvc mvc;
  @Autowired private ObjectMapper json;

  @Test
  void seedCatalogContainsUsableRecipesAndIngredients() throws Exception {
    mvc.perform(get("/api/ingredients"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].name").isString());
    mvc.perform(get("/api/recipes"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].ingredients[0].id").isNumber());
  }

  @Test
  void createReadUpdateSearchAndDeleteWorkAgainstDatabase() throws Exception {
    long ingredientId = firstIngredientId();
    RecipeRequest request =
        new RecipeRequest("Тестовое блюдо", "Приготовьте.", 7, List.of(ingredientId));
    String created =
        mvc.perform(
                post("/api/recipes")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andExpect(header().exists("Location"))
            .andReturn()
            .getResponse()
            .getContentAsString();
    long id = json.readTree(created).get("id").asLong();
    mvc.perform(get("/api/recipes/{id}", id))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.title").value("Тестовое блюдо"));
    RecipeRequest update =
        new RecipeRequest("Новое название", "Подайте.", 12, List.of(ingredientId));
    mvc.perform(
            put("/api/recipes/{id}", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(update)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.cookingMinutes").value(12));
    String search =
        mvc.perform(
                post("/api/search")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(new SearchRequest(List.of(ingredientId)))))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    boolean found = false;
    for (JsonNode match : json.readTree(search)) {
      if (match.get("recipe").get("id").asLong() == id) {
        found = true;
        assertThat(match.get("matchPercentage").decimalValue()).isEqualByComparingTo("100.0");
      }
    }
    assertThat(found).isTrue();
    mvc.perform(delete("/api/recipes/{id}", id)).andExpect(status().isNoContent());
    mvc.perform(get("/api/recipes/{id}", id))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.message").isString());
    mvc.perform(get("/api/ingredients"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").exists());
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "{}",
        "{\"title\":\" \",\"instructions\":\"Text\",\"cookingMinutes\":1,\"ingredientIds\":[1]}",
        "{\"title\":\"Name\",\"instructions\":\"Text\",\"cookingMinutes\":0,\"ingredientIds\":[1]}",
        "{\"title\":\"Name\",\"instructions\":\"Text\",\"cookingMinutes\":1.9,\"ingredientIds\":[1]}",
        "{\"title\":\"Name\",\"instructions\":\"Text\",\"cookingMinutes\":\"1\",\"ingredientIds\":[1]}",
        "{\"title\":\"Name\",\"instructions\":\"Text\",\"cookingMinutes\":1,\"ingredientIds\":[1.9]}",
        "{\"title\":\"Name\",\"instructions\":\"Text\",\"cookingMinutes\":1441,\"ingredientIds\":[1]}",
        "{\"title\":\"Name\",\"instructions\":\"Text\",\"cookingMinutes\":1,\"ingredientIds\":[]}",
        "{\"title\":\"Name\",\"instructions\":\"Text\",\"cookingMinutes\":1,\"ingredientIds\":[null]}",
        "{\"title\":\"Name\",\"instructions\":\"Text\",\"cookingMinutes\":1,\"ingredientIds\":[-1]}"
      })
  void invalidRecipeInputIsRejected(String body) throws Exception {
    mvc.perform(post("/api/recipes").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").isString());
  }

  @Test
  void duplicateAndUnknownIngredientsAreRejected() throws Exception {
    long id = firstIngredientId();
    for (List<Long> ids : List.of(List.of(id, id), List.of(999999L))) {
      mvc.perform(
              post("/api/recipes")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(json.writeValueAsString(new RecipeRequest("Name", "Text", 1, ids))))
          .andExpect(status().isBadRequest());
    }
  }

  @Test
  void emptySearchReturnsAnEmptyArray() throws Exception {
    mvc.perform(
            post("/api/search")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ingredientIds\":[]}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(0));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "{}",
        "{\"ingredientIds\":[null]}",
        "{\"ingredientIds\":[0]}",
        "{\"ingredientIds\":[999999]}",
        "{\"ingredientIds\":[1.9]}",
        "{\"ingredientIds\":[\"1\"]}",
        "{\"ingredientIds\":[1]} {\"ingredientIds\":[0]}",
        "{broken",
        "{\"ingredientIds\":[],\"extra\":true}"
      })
  void invalidSearchIsRejected(String body) throws Exception {
    mvc.perform(post("/api/search").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").isString());
  }

  @Test
  void missingUpdateAndDeleteReturnNotFound() throws Exception {
    mvc.perform(
            put("/api/recipes/999999")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        new RecipeRequest("Name", "Text", 1, List.of(firstIngredientId())))))
        .andExpect(status().isNotFound());
    mvc.perform(delete("/api/recipes/999999")).andExpect(status().isNotFound());
  }

  @Test
  void webInterfaceAndHealthAreServed() throws Exception {
    mvc.perform(get("/")).andExpect(status().isOk());
    mvc.perform(get("/actuator/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"));
  }

  @Test
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  void rejectedUpdateLeavesCommittedRecipeUnchanged() throws Exception {
    long ingredientId = firstIngredientId();
    RecipeRequest original = new RecipeRequest("Original", "Text", 7, List.of(ingredientId));
    String body =
        mvc.perform(
                post("/api/recipes")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(original)))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    long id = json.readTree(body).get("id").asLong();
    try {
      RecipeRequest invalid = new RecipeRequest("Changed", "New text", 20, List.of(999999L));
      mvc.perform(
              put("/api/recipes/{id}", id)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(json.writeValueAsString(invalid)))
          .andExpect(status().isBadRequest());
      mvc.perform(get("/api/recipes/{id}", id))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.title").value("Original"))
          .andExpect(jsonPath("$.instructions").value("Text"))
          .andExpect(jsonPath("$.cookingMinutes").value(7))
          .andExpect(jsonPath("$.ingredients[0].id").value(ingredientId));
    } finally {
      mvc.perform(delete("/api/recipes/{id}", id)).andExpect(status().isNoContent());
    }
  }

  @Test
  void unsupportedHttpRequestsUseApiErrorContract() throws Exception {
    mvc.perform(post("/api/search").contentType(MediaType.TEXT_PLAIN).content("{}"))
        .andExpect(status().isUnsupportedMediaType())
        .andExpect(jsonPath("$.message").isString())
        .andExpect(jsonPath("$.errors").isMap());
    mvc.perform(get("/api/search"))
        .andExpect(status().isMethodNotAllowed())
        .andExpect(header().exists("Allow"))
        .andExpect(jsonPath("$.message").isString())
        .andExpect(jsonPath("$.errors").isMap());
  }

  private long firstIngredientId() throws Exception {
    String body =
        mvc.perform(get("/api/ingredients")).andReturn().getResponse().getContentAsString();
    return json.readTree(body).get(0).get("id").asLong();
  }

  @Test
  void validatesLengthAfterRemovingOuterWhitespace() throws Exception {
    String body =
        json.writeValueAsString(
            Map.of(
                "title",
                "  " + "А".repeat(120) + "  ",
                "instructions",
                "  " + "Б".repeat(5000) + "  ",
                "cookingMinutes",
                1,
                "ingredientIds",
                List.of(firstIngredientId())));
    String response =
        mvc.perform(post("/api/recipes").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.title").value("А".repeat(120)))
            .andExpect(jsonPath("$.instructions").value("Б".repeat(5000)))
            .andReturn()
            .getResponse()
            .getContentAsString();
    long id = json.readTree(response).get("id").asLong();
    mvc.perform(put("/api/recipes/{id}", id).contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.title").value("А".repeat(120)));
  }

  @Test
  void overlongNormalizedTextIsRejected() throws Exception {
    for (RecipeRequest request :
        List.of(
            new RecipeRequest("А".repeat(121), "Text", 1, List.of(firstIngredientId())),
            new RecipeRequest("Name", "Б".repeat(5001), 1, List.of(firstIngredientId())))) {
      mvc.perform(
              post("/api/recipes")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(json.writeValueAsString(request)))
          .andExpect(status().isBadRequest());
    }
  }

  @Test
  void invalidPathVariableUsesTheApiErrorContract() throws Exception {
    mvc.perform(get("/api/recipes/not-a-number"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").isString())
        .andExpect(jsonPath("$.errors").isMap());
  }
}
