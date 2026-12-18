"use strict";

(() => {
  const state = {
    ingredients: [],
    recipes: [],
    selected: new Set(),
    editingId: null,
    searchController: null,
    searchRevision: 0,
    toastTimer: null,
    saving: false,
  };

  const byId = (id) => document.getElementById(id);
  const ui = {
    ingredientList: byId("ingredient-list"),
    ingredientFilter: byId("ingredient-filter"),
    findButton: byId("find-button"),
    resetButton: byId("reset-button"),
    searchResults: byId("search-results"),
    searchStatus: byId("search-status"),
    resultsTitle: byId("results-title"),
    resultsDescription: byId("results-description"),
    resultsCount: byId("results-count"),
    catalogList: byId("catalog-list"),
    recipeDialog: byId("recipe-dialog"),
    editorDialog: byId("editor-dialog"),
    form: byId("recipe-form"),
  };

  function element(tag, className, content) {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (content !== undefined) node.textContent = content;
    return node;
  }

  async function request(url, options = {}) {
    let response;
    try {
      response = await fetch(url, {
        ...options,
        headers: { "Content-Type": "application/json", ...options.headers },
      });
    } catch (error) {
      if (error.name === "AbortError") throw error;
      throw new Error(
        "Не удалось связаться с приложением. Проверьте соединение и попробуйте ещё раз.",
        { cause: error },
      );
    }
    if (!response.ok) {
      let payload;
      try {
        payload = await response.json();
      } catch {
        payload = null;
      }
      const details =
        payload?.errors && typeof payload.errors === "object"
          ? Object.values(payload.errors)
              .filter((value) => typeof value === "string")
              .join(". ")
          : "";
      throw new Error(
        details ||
          payload?.message ||
          "Не удалось выполнить действие. Попробуйте ещё раз.",
      );
    }
    return response.status === 204 ? null : response.json();
  }

  function showToast(message) {
    clearTimeout(state.toastTimer);
    const toast = byId("toast");
    toast.textContent = message;
    toast.hidden = false;
    state.toastTimer = setTimeout(() => {
      toast.hidden = true;
    }, 4500);
  }

  function showGlobalError(message) {
    byId("global-error-text").textContent = message;
    byId("global-error").hidden = false;
  }

  function showStatus(title, description, symbol = "✦") {
    ui.searchStatus.replaceChildren(
      element("div", "empty-symbol", symbol),
      element("h3", "", title),
      element("p", "", description),
    );
    ui.searchStatus.firstElementChild.setAttribute("aria-hidden", "true");
    ui.searchStatus.hidden = false;
    ui.searchResults.hidden = true;
    ui.resultsCount.hidden = true;
  }

  function ingredientChoice(ingredient, checked, editor = false) {
    const label = element("label", "ingredient-choice");
    const input = document.createElement("input");
    input.type = "checkbox";
    input.value = String(ingredient.id);
    input.checked = checked;
    input.name = editor ? "editorIngredient" : "pantryIngredient";
    label.append(input, element("span", "", ingredient.name));
    if (!editor) {
      input.addEventListener("change", () => {
        if (input.checked) state.selected.add(ingredient.id);
        else state.selected.delete(ingredient.id);
        updateSelection();
      });
    }
    return label;
  }

  function renderIngredients() {
    const query = ui.ingredientFilter.value.trim().toLocaleLowerCase("ru");
    const visible = state.ingredients.filter((item) =>
      item.name.toLocaleLowerCase("ru").includes(query),
    );
    ui.ingredientList.replaceChildren(
      ...visible.map((item) =>
        ingredientChoice(item, state.selected.has(item.id)),
      ),
    );
    byId("filter-empty").hidden = visible.length > 0;
  }

  function invalidateSearch() {
    state.searchRevision += 1;
    state.searchController?.abort();
    document.querySelector(".results-panel").setAttribute("aria-busy", "false");
    const hasSelection = state.selected.size > 0;
    ui.findButton.disabled = !hasSelection;
    ui.findButton.textContent = "Найти рецепты →";
    ui.resultsTitle.textContent = hasSelection
      ? "Продукты выбраны"
      : "С чего начнём?";
    ui.resultsDescription.textContent = hasSelection
      ? "Покажем сначала рецепты с наибольшим совпадением продуктов."
      : "Сначала отметьте продукты слева.";
    showStatus(
      hasSelection ? "Всё готово для поиска" : "Загляните в холодильник",
      hasSelection
        ? "Нажмите «Найти рецепты», чтобы увидеть подходящие блюда."
        : "Даже пара продуктов может стать началом хорошего блюда.",
    );
    ui.searchResults.replaceChildren();
  }

  function updateSelection() {
    byId("selection-count").textContent = String(state.selected.size);
    ui.findButton.disabled = state.selected.size === 0;
    ui.resetButton.disabled = state.selected.size === 0;
    ui.findButton.textContent = "Найти рецепты →";
    invalidateSearch();
  }

  function actionButton(label, action, recipeId, className) {
    const button = element("button", className, label);
    button.type = "button";
    button.dataset.action = action;
    button.dataset.recipeId = String(recipeId);
    return button;
  }

  function recipeCard(recipe, match = null) {
    const card = element("article", "recipe-card");
    const top = element("div", "card-top");
    const marker = element("span", "recipe-marker", "✧");
    marker.setAttribute("aria-hidden", "true");
    top.append(
      marker,
      element("span", "cooking-time", `${recipe.cookingMinutes} мин`),
    );
    card.append(top, element("h3", "", recipe.title));
    card.append(
      element(
        "p",
        "ingredient-summary",
        recipe.ingredients.map((item) => item.name).join(" · "),
      ),
    );

    if (match) {
      const percentage = Number(match.matchPercentage);
      const percentageLabel = `${percentage.toLocaleString("ru-RU", { maximumFractionDigits: 1 })}%`;
      const row = element("div", "match-row");
      row.append(
        element(
          "span",
          "",
          `Есть ${match.matchedCount} из ${match.totalCount} продуктов`,
        ),
        element("span", "match-value", percentageLabel),
      );
      const track = element("div", "progress-track");
      track.setAttribute("role", "progressbar");
      track.setAttribute(
        "aria-label",
        `Совпадение продуктов для «${recipe.title}»`,
      );
      track.setAttribute("aria-valuemin", "0");
      track.setAttribute("aria-valuemax", "100");
      track.setAttribute("aria-valuenow", String(percentage));
      const fill = element("div", "progress-fill");
      fill.style.width = `${Math.max(0, Math.min(100, percentage))}%`;
      track.append(fill);
      card.append(row, track);
      if (match.missingIngredients.length > 0) {
        const missing = element("div", "missing-list");
        missing.append(
          ...match.missingIngredients.map((item) =>
            element("span", "missing-tag", item.name),
          ),
        );
        card.append(
          element("p", "missing-label", "Осталось добавить:"),
          missing,
        );
      } else {
        card.append(element("p", "all-present", "✓ Все продукты уже есть"));
      }
    }

    const actions = element("div", "card-actions");
    actions.append(
      actionButton("Как приготовить →", "details", recipe.id, "recipe-link"),
    );
    if (!match) {
      const management = element("div", "management-actions");
      const edit = actionButton(
        "Изменить",
        "edit",
        recipe.id,
        "management-button",
      );
      edit.setAttribute("aria-label", `Изменить рецепт «${recipe.title}»`);
      const remove = actionButton(
        "Удалить",
        "delete",
        recipe.id,
        "management-button delete-button",
      );
      remove.setAttribute("aria-label", `Удалить рецепт «${recipe.title}»`);
      management.append(edit, remove);
      actions.append(management);
    }
    card.append(actions);
    return card;
  }

  function renderCatalog() {
    ui.catalogList.replaceChildren(
      ...state.recipes.map((recipe) => recipeCard(recipe)),
    );
    byId("catalog-count").textContent =
      state.recipes.length > 0
        ? `Рецептов в коллекции: ${state.recipes.length}`
        : "В коллекции пока нет рецептов. Добавьте первый!";
  }

  async function findRecipes() {
    if (state.selected.size === 0) return;
    state.searchController?.abort();
    const controller = new AbortController();
    state.searchController = controller;
    const revision = ++state.searchRevision;
    ui.findButton.disabled = true;
    ui.findButton.textContent = "Ищем рецепты…";
    document.querySelector(".results-panel").setAttribute("aria-busy", "true");
    showStatus(
      "Подбираем блюда…",
      "Проверяем, какие продукты уже есть у вас.",
      "◌",
    );
    try {
      const matches = await request("/api/search", {
        method: "POST",
        body: JSON.stringify({ ingredientIds: [...state.selected] }),
        signal: controller.signal,
      });
      if (revision !== state.searchRevision) return;
      ui.resultsTitle.textContent = "Вот что можно приготовить";
      ui.resultsDescription.textContent =
        "Рецепты отсортированы по доле имеющихся ингредиентов.";
      if (matches.length === 0) {
        showStatus(
          "Пока нет совпадений",
          "Попробуйте выбрать другие продукты или добавить свой рецепт в коллекцию.",
        );
      } else {
        ui.searchResults.replaceChildren(
          ...matches.map((match) => recipeCard(match.recipe, match)),
        );
        ui.searchResults.hidden = false;
        ui.searchStatus.hidden = true;
        ui.resultsCount.textContent = `Найдено: ${matches.length}`;
        ui.resultsCount.hidden = false;
      }
    } catch (error) {
      if (error.name !== "AbortError" && revision === state.searchRevision) {
        showStatus("Не удалось найти рецепты", error.message, "!");
      }
    } finally {
      if (revision === state.searchRevision) {
        ui.findButton.disabled = state.selected.size === 0;
        ui.findButton.textContent = "Найти рецепты →";
        document
          .querySelector(".results-panel")
          .setAttribute("aria-busy", "false");
      }
    }
  }

  function showRecipe(recipe) {
    byId("detail-title").textContent = recipe.title;
    byId("detail-time").textContent =
      `Время приготовления: ${recipe.cookingMinutes} мин`;
    byId("detail-ingredients").replaceChildren(
      ...recipe.ingredients.map((item) => {
        const available = state.selected.has(item.id);
        return element(
          "li",
          available ? "available" : "",
          `${available ? "✓ " : ""}${item.name}`,
        );
      }),
    );
    byId("detail-instructions").textContent = recipe.instructions;
    ui.recipeDialog.showModal();
  }

  function openEditor(recipe = null) {
    if (state.saving) return;
    state.editingId = recipe?.id ?? null;
    byId("editor-title").textContent = recipe
      ? "Изменить рецепт"
      : "Добавить рецепт";
    ui.form.reset();
    byId("recipe-title").value = recipe?.title ?? "";
    byId("recipe-minutes").value = recipe?.cookingMinutes ?? 20;
    byId("recipe-instructions").value = recipe?.instructions ?? "";
    const selected = new Set(recipe?.ingredients.map((item) => item.id) ?? []);
    byId("editor-ingredients").replaceChildren(
      ...state.ingredients.map((item) =>
        ingredientChoice(item, selected.has(item.id), true),
      ),
    );
    byId("form-error").hidden = true;
    byId("save-recipe-button").disabled = false;
    ui.editorDialog.showModal();
  }

  async function refreshRecipes() {
    state.recipes = await request("/api/recipes");
    renderCatalog();
    invalidateSearch();
  }

  async function saveRecipe(event) {
    event.preventDefault();
    const ingredientIds = [
      ...ui.form.querySelectorAll('input[name="editorIngredient"]:checked'),
    ].map((input) => Number(input.value));
    const formError = byId("form-error");
    const title = byId("recipe-title").value.trim();
    const instructions = byId("recipe-instructions").value.trim();
    if (
      !title ||
      !instructions ||
      ingredientIds.length === 0 ||
      ingredientIds.length > 30
    ) {
      formError.textContent =
        !title || !instructions
          ? "Укажите название блюда и шаги приготовления."
          : "Выберите от 1 до 30 ингредиентов.";
      formError.hidden = false;
      return;
    }
    if (title.length > 120 || instructions.length > 5000) {
      formError.textContent =
        "Название должно содержать до 120 символов, инструкция — до 5000.";
      formError.hidden = false;
      return;
    }
    const saveButton = byId("save-recipe-button");
    state.saving = true;
    ui.editorDialog
      .querySelectorAll("[data-close-dialog]")
      .forEach((button) => {
        button.disabled = true;
      });
    saveButton.disabled = true;
    saveButton.textContent = "Сохраняем…";
    formError.hidden = true;
    const editingId = state.editingId;
    try {
      await request(
        editingId === null ? "/api/recipes" : `/api/recipes/${editingId}`,
        {
          method: editingId === null ? "POST" : "PUT",
          body: JSON.stringify({
            title,
            instructions,
            cookingMinutes: Number(byId("recipe-minutes").value),
            ingredientIds,
          }),
        },
      );
      ui.editorDialog.close();
      showToast(
        editingId === null
          ? "Рецепт добавлен в коллекцию"
          : "Изменения сохранены",
      );
      await refreshRecipes();
    } catch (error) {
      if (ui.editorDialog.open) {
        formError.textContent = error.message;
        formError.hidden = false;
      } else {
        showGlobalError(
          "Рецепт сохранён, но обновить коллекцию не удалось. Нажмите «Повторить».",
        );
      }
    } finally {
      state.saving = false;
      ui.editorDialog
        .querySelectorAll("[data-close-dialog]")
        .forEach((button) => {
          button.disabled = false;
        });
      saveButton.disabled = false;
      saveButton.textContent = "Сохранить рецепт";
    }
  }

  async function handleRecipeAction(event) {
    const button = event.target.closest("button[data-action]");
    if (!button) return;
    const recipeId = Number(button.dataset.recipeId);
    if (button.dataset.action === "details") {
      button.disabled = true;
      try {
        const recipe = await request(`/api/recipes/${recipeId}`);
        if (!ui.recipeDialog.open) showRecipe(recipe);
      } catch (error) {
        showGlobalError(error.message);
      } finally {
        button.disabled = false;
      }
      return;
    }
    const recipe = state.recipes.find((item) => item.id === recipeId);
    if (!recipe) return;
    if (button.dataset.action === "edit") openEditor(recipe);
    if (button.dataset.action === "delete") {
      if (!confirm(`Удалить рецепт «${recipe.title}» из коллекции?`)) return;
      button.disabled = true;
      try {
        await request(`/api/recipes/${recipe.id}`, { method: "DELETE" });
        showToast("Рецепт удалён");
        await refreshRecipes();
      } catch (error) {
        showGlobalError(error.message);
        button.disabled = false;
      }
    }
  }

  function activateTab(tabId, focus = false) {
    for (const id of ["search-tab", "catalog-tab"]) {
      const tab = byId(id);
      const active = id === tabId;
      tab.classList.toggle("active", active);
      tab.setAttribute("aria-selected", String(active));
      tab.tabIndex = active ? 0 : -1;
      byId(tab.getAttribute("aria-controls")).hidden = !active;
      if (active && focus) tab.focus();
    }
  }

  async function load() {
    byId("global-error").hidden = true;
    byId("reload-button").disabled = true;
    try {
      const [ingredients, recipes] = await Promise.all([
        request("/api/ingredients"),
        request("/api/recipes"),
      ]);
      state.ingredients = ingredients;
      state.recipes = recipes;
      state.selected = new Set(
        [...state.selected].filter((id) =>
          ingredients.some((item) => item.id === id),
        ),
      );
      renderIngredients();
      renderCatalog();
      updateSelection();
      byId("add-recipe-button").disabled = false;
    } catch (error) {
      showGlobalError(error.message);
      ui.ingredientList.replaceChildren(
        element("p", "muted", "Не удалось загрузить продукты."),
      );
      byId("catalog-count").textContent = "Не удалось загрузить коллекцию.";
    } finally {
      byId("reload-button").disabled = false;
    }
  }

  ui.ingredientFilter.addEventListener("input", renderIngredients);
  ui.findButton.addEventListener("click", findRecipes);
  ui.resetButton.addEventListener("click", () => {
    state.selected.clear();
    ui.ingredientFilter.value = "";
    renderIngredients();
    updateSelection();
  });
  ui.searchResults.addEventListener("click", handleRecipeAction);
  ui.catalogList.addEventListener("click", handleRecipeAction);
  ui.form.addEventListener("submit", saveRecipe);
  ui.editorDialog.addEventListener("cancel", (event) => {
    if (state.saving) event.preventDefault();
  });
  byId("add-recipe-button").addEventListener("click", () => openEditor());
  byId("reload-button").addEventListener("click", load);

  for (const id of ["search-tab", "catalog-tab"]) {
    byId(id).addEventListener("click", () => activateTab(id));
    byId(id).addEventListener("keydown", (event) => {
      if (["ArrowLeft", "ArrowRight", "Home", "End"].includes(event.key)) {
        event.preventDefault();
        const nextId =
          event.key === "Home"
            ? "search-tab"
            : event.key === "End"
              ? "catalog-tab"
              : id === "search-tab"
                ? "catalog-tab"
                : "search-tab";
        activateTab(nextId, true);
      }
    });
  }
  document.querySelectorAll("[data-close-dialog]").forEach((button) => {
    button.addEventListener("click", () =>
      byId(button.dataset.closeDialog).close(),
    );
  });

  load();
})();
