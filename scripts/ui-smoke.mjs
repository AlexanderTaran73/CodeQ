import assert from "node:assert/strict";
import fs from "node:fs/promises";
import path from "node:path";
import { spawn } from "node:child_process";

const root = path.resolve(import.meta.dirname, "..");
const baseUrl = (process.argv[2] || "http://127.0.0.1:8080").replace(/\/$/, "");
const outputDirectory = path.resolve(
  root,
  process.env.UI_REPORT_DIR || "reports/final",
);
const profileRoot = path.resolve(root, ".local");
const evidence = {
  baseUrl,
  startedAt: new Date().toISOString(),
  status: "running",
  checks: [],
  browserErrors: [],
};
let browser;
let cdp;
let createdRecipeId;
let browserDiagnostics = "";
let profile;

const pause = (milliseconds) =>
  new Promise((resolve) => setTimeout(resolve, milliseconds));

async function findBrowser() {
  const candidates = [
    process.env.BROWSER_PATH,
    "C:/Program Files/Google/Chrome/Application/chrome.exe",
    "C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe",
    "/usr/bin/google-chrome",
    "/usr/bin/chromium",
    "/usr/bin/chromium-browser",
  ].filter(Boolean);
  for (const candidate of candidates) {
    try {
      await fs.access(candidate);
      return candidate;
    } catch {
      /* Try the next installed browser. */
    }
  }
  throw new Error(
    "Chrome/Edge was not found; set BROWSER_PATH to the browser executable.",
  );
}

class DevTools {
  constructor(socket) {
    this.socket = socket;
    this.nextId = 0;
    this.pending = new Map();
    this.events = new Map();
    socket.addEventListener("message", (event) => {
      const message = JSON.parse(event.data);
      if (message.id) {
        const request = this.pending.get(message.id);
        if (!request) return;
        clearTimeout(request.timer);
        this.pending.delete(message.id);
        if (message.error)
          request.reject(new Error(JSON.stringify(message.error)));
        else request.resolve(message.result);
      } else {
        this.events.get(message.method)?.(message.params);
      }
    });
  }

  static async connect(url) {
    const socket = new WebSocket(url);
    await new Promise((resolve, reject) => {
      const timer = setTimeout(
        () => reject(new Error("DevTools connection timed out")),
        5000,
      );
      socket.addEventListener(
        "open",
        () => {
          clearTimeout(timer);
          resolve();
        },
        { once: true },
      );
      socket.addEventListener(
        "error",
        (error) => {
          clearTimeout(timer);
          reject(error);
        },
        { once: true },
      );
    });
    return new DevTools(socket);
  }

  send(method, params = {}) {
    return new Promise((resolve, reject) => {
      const id = ++this.nextId;
      const timer = setTimeout(() => {
        this.pending.delete(id);
        reject(new Error(`DevTools timeout: ${method}`));
      }, 10000);
      this.pending.set(id, { resolve, reject, timer });
      this.socket.send(JSON.stringify({ id, method, params }));
    });
  }

  async evaluate(expression) {
    const result = await this.send("Runtime.evaluate", {
      expression,
      returnByValue: true,
      awaitPromise: true,
    });
    if (result.exceptionDetails)
      throw new Error(JSON.stringify(result.exceptionDetails));
    return result.result.value;
  }

  async until(expression, timeout = 12000) {
    const deadline = Date.now() + timeout;
    while (Date.now() < deadline) {
      if (await this.evaluate(expression)) return;
      await pause(100);
    }
    throw new Error(`UI condition was not met: ${expression}`);
  }

  close() {
    for (const request of this.pending.values()) clearTimeout(request.timer);
    this.pending.clear();
    this.socket.close();
  }
}

async function check(name, action) {
  const started = Date.now();
  const details = await action();
  evidence.checks.push({
    name,
    status: "passed",
    durationMs: Date.now() - started,
    ...details,
  });
  console.log(`PASS ${name}`);
}

async function api(url, options = {}) {
  const response = await fetch(`${baseUrl}${url}`, {
    ...options,
    signal: AbortSignal.timeout(5000),
  });
  if (!response.ok)
    throw new Error(
      `${options.method || "GET"} ${url}: HTTP ${response.status}`,
    );
  return response.status === 204 ? null : response.json();
}

try {
  await fs.mkdir(outputDirectory, { recursive: true });
  await fs.mkdir(profileRoot, { recursive: true });
  profile = await fs.mkdtemp(path.join(profileRoot, "browser-ui-"));
  const browserPath = await findBrowser();
  evidence.browserExecutable = browserPath;
  const initialRecipes = await api("/api/recipes");
  const ingredients = await api("/api/ingredients");
  assert(initialRecipes.length > 0, "The demo needs at least one recipe");
  assert(ingredients.length > 0, "The demo needs ingredients");
  browser = spawn(
    browserPath,
    [
      "--headless=new",
      "--disable-gpu",
      "--no-first-run",
      "--no-default-browser-check",
      "--disable-background-networking",
      "--remote-debugging-port=0",
      `--user-data-dir=${profile}`,
      "about:blank",
    ],
    { windowsHide: true, detached: false, stdio: ["ignore", "ignore", "pipe"] },
  );
  browser.stderr.on("data", (chunk) => {
    browserDiagnostics = (browserDiagnostics + chunk.toString()).slice(-8000);
  });
  let spawnError;
  browser.on("error", (error) => {
    spawnError = error;
  });
  let port;
  for (let attempt = 0; attempt < 60; attempt += 1) {
    if (spawnError) throw spawnError;
    try {
      port = Number(
        (
          await fs.readFile(path.join(profile, "DevToolsActivePort"), "utf8")
        ).split("\n")[0],
      );
      if (port) break;
    } catch {
      /* Chrome writes the port after its isolated profile starts. */
    }
    if (browser.exitCode !== null)
      throw new Error(
        `Browser exited (${browser.exitCode}): ${browserDiagnostics}`,
      );
    await pause(150);
  }
  assert(port, `Browser did not expose DevTools: ${browserDiagnostics}`);
  const targets = await fetch(`http://127.0.0.1:${port}/json`, {
    signal: AbortSignal.timeout(5000),
  }).then((response) => response.json());
  const page = targets.find((target) => target.type === "page");
  assert(page, "No browser page was created");
  cdp = await DevTools.connect(page.webSocketDebuggerUrl);
  cdp.events.set("Runtime.exceptionThrown", ({ exceptionDetails }) => {
    evidence.browserErrors.push(
      exceptionDetails.exception?.description || exceptionDetails.text,
    );
  });
  cdp.events.set("Runtime.consoleAPICalled", ({ type, args }) => {
    if (type === "error")
      evidence.browserErrors.push(
        args.map((arg) => arg.value || arg.description).join(" "),
      );
  });
  cdp.events.set("Page.javascriptDialogOpening", () => {
    cdp
      .send("Page.handleJavaScriptDialog", { accept: true })
      .catch((error) => evidence.browserErrors.push(error.message));
  });
  await cdp.send("Runtime.enable");
  await cdp.send("Page.enable");
  await cdp.send("Emulation.setDeviceMetricsOverride", {
    width: 1365,
    height: 1000,
    deviceScaleFactor: 1,
    mobile: false,
  });
  await cdp.send("Page.navigate", { url: baseUrl });

  await check("initial catalog and empty search", async () => {
    await cdp.until(
      `document.querySelectorAll('#ingredient-list input').length === ${ingredients.length}`,
    );
    assert.equal(
      await cdp.evaluate("document.getElementById('find-button').disabled"),
      true,
    );
    assert.equal(
      await cdp.evaluate("document.getElementById('search-results').hidden"),
      true,
    );
    assert.equal(
      await cdp.evaluate(
        "document.querySelectorAll('#catalog-list .recipe-card').length",
      ),
      initialRecipes.length,
    );
    assert.equal(
      await cdp.evaluate("document.getElementById('global-error').hidden"),
      true,
    );
    return {
      ingredientCount: ingredients.length,
      recipeCount: initialRecipes.length,
    };
  });

  await check("ingredient filter and search", async () => {
    const ingredient = initialRecipes[0].ingredients[0];
    await cdp.evaluate(
      `document.getElementById('ingredient-filter').value = ${JSON.stringify(ingredient.name)}; document.getElementById('ingredient-filter').dispatchEvent(new Event('input', { bubbles: true }));`,
    );
    assert(
      (await cdp.evaluate(
        "document.querySelectorAll('#ingredient-list input').length",
      )) > 0,
    );
    await cdp.evaluate(
      `document.querySelector('#ingredient-list input[value="${ingredient.id}"]').click(); document.getElementById('find-button').click();`,
    );
    await cdp.until(
      "!document.getElementById('search-results').hidden && document.querySelectorAll('#search-results .recipe-card').length > 0",
    );
    const count = await cdp.evaluate(
      "document.querySelectorAll('#search-results .recipe-card').length",
    );
    assert(
      (
        await cdp.evaluate(
          "document.getElementById('search-results').textContent",
        )
      ).includes("%"),
    );
    await cdp.evaluate(
      "document.querySelector('#search-results [data-action=details]').click()",
    );
    await cdp.until("document.getElementById('recipe-dialog').open");
    assert(
      (await cdp.evaluate(
        "document.getElementById('detail-instructions').textContent.length",
      )) > 0,
    );
    await cdp.evaluate("document.getElementById('recipe-dialog').close()");
    const image = await cdp.send("Page.captureScreenshot", {
      format: "png",
      captureBeyondViewport: true,
    });
    await fs.writeFile(
      path.join(outputDirectory, "ui-desktop.png"),
      Buffer.from(image.data, "base64"),
    );
    return {
      selectedIngredient: ingredient.name,
      matchCount: count,
      screenshot: "ui-desktop.png",
    };
  });

  const uniqueTitle = `UI smoke <b>recipe</b> ${Date.now()}`;
  const updatedTitle = `${uniqueTitle} updated`;
  const instructions =
    "First step.\nSecond step: <script>window.unexpected = true</script>";
  await check(
    "search opens a recipe absent from the cached catalog",
    async () => {
      const ingredient = initialRecipes[0].ingredients[0];
      const title = "Fresh recipe from another request";
      const created = await api("/api/recipes", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          title,
          instructions: "Fresh details",
          cookingMinutes: 5,
          ingredientIds: [ingredient.id],
        }),
      });
      createdRecipeId = created.id;
      await cdp.evaluate(
        "document.getElementById('search-tab').click(); document.getElementById('find-button').click()",
      );
      const selector = `#search-results [data-action=details][data-recipe-id="${createdRecipeId}"]`;
      await cdp.until(
        `document.querySelector(${JSON.stringify(selector)}) !== null`,
      );
      await cdp.evaluate(
        `document.querySelector(${JSON.stringify(selector)}).click()`,
      );
      await cdp.until("document.getElementById('recipe-dialog').open");
      assert.equal(
        await cdp.evaluate(
          "document.getElementById('detail-title').textContent",
        ),
        title,
      );
      await cdp.evaluate("document.getElementById('recipe-dialog').close()");
      await api(`/api/recipes/${createdRecipeId}`, { method: "DELETE" });
      createdRecipeId = undefined;
      await cdp.evaluate("document.getElementById('catalog-tab').click()");
      return { freshDetails: true };
    },
  );

  await check("create and read recipe with safe text rendering", async () => {
    await cdp.evaluate(
      "document.getElementById('catalog-tab').click(); document.getElementById('add-recipe-button').click();",
    );
    await cdp.evaluate(
      `document.getElementById('recipe-title').value = ${JSON.stringify(uniqueTitle)}; document.getElementById('recipe-minutes').value = '17'; document.getElementById('recipe-instructions').value = ${JSON.stringify(instructions)}; document.querySelector('#editor-ingredients input').click(); document.getElementById('recipe-form').requestSubmit();`,
    );
    await cdp.until(
      `document.querySelectorAll('#catalog-list .recipe-card').length === ${initialRecipes.length + 1}`,
    );
    const recipes = await api("/api/recipes");
    const created = recipes.find((recipe) => recipe.title === uniqueTitle);
    assert(created, "The created recipe was not persisted");
    createdRecipeId = created.id;
    const read = await api(`/api/recipes/${createdRecipeId}`);
    assert.equal(read.instructions, instructions);
    assert.equal(read.cookingMinutes, 17);
    assert.equal(
      await cdp.evaluate("document.querySelectorAll('#catalog-list b').length"),
      0,
    );
    await cdp.evaluate(
      `document.querySelector('#catalog-list [data-action=details][data-recipe-id="${createdRecipeId}"]').click()`,
    );
    await cdp.until("document.getElementById('recipe-dialog').open");
    assert.equal(
      await cdp.evaluate(
        "document.getElementById('detail-instructions').textContent",
      ),
      instructions,
    );
    assert.equal(
      await cdp.evaluate(
        "document.querySelectorAll('#detail-instructions script').length",
      ),
      0,
    );
    assert.equal(await cdp.evaluate("window.unexpected === true"), false);
    await cdp.evaluate("document.getElementById('recipe-dialog').close()");
    return { createdRecipeId, persistedRead: true, escapedHtml: true };
  });

  await check("edit recipe", async () => {
    await cdp.evaluate(
      `document.querySelector('#catalog-list [data-action=edit][data-recipe-id="${createdRecipeId}"]').click(); document.getElementById('recipe-title').value = ${JSON.stringify(updatedTitle)}; document.getElementById('recipe-minutes').value = '23'; document.getElementById('recipe-form').requestSubmit();`,
    );
    await cdp.until(
      `document.getElementById('catalog-list').textContent.includes(${JSON.stringify(updatedTitle)})`,
    );
    const updated = await api(`/api/recipes/${createdRecipeId}`);
    assert.equal(updated.title, updatedTitle);
    assert.equal(updated.cookingMinutes, 23);
    return { persistedUpdate: true };
  });

  await check("delete recipe and confirm", async () => {
    await cdp.evaluate(
      `document.querySelector('#catalog-list [data-action=delete][data-recipe-id="${createdRecipeId}"]').click()`,
    );
    await cdp.until(
      `document.querySelectorAll('#catalog-list .recipe-card').length === ${initialRecipes.length}`,
    );
    assert(
      !(await api("/api/recipes")).some(
        (recipe) => recipe.id === createdRecipeId,
      ),
    );
    createdRecipeId = undefined;
    return { originalCatalogCountRestored: true };
  });

  await check("mobile layout and selection reset", async () => {
    await cdp.send("Emulation.setDeviceMetricsOverride", {
      width: 390,
      height: 844,
      deviceScaleFactor: 1,
      mobile: true,
    });
    await cdp.evaluate(
      "document.getElementById('search-tab').click(); document.getElementById('reset-button').click()",
    );
    assert.equal(
      await cdp.evaluate("document.getElementById('find-button').disabled"),
      true,
    );
    assert.equal(
      await cdp.evaluate(
        "document.querySelectorAll('#ingredient-list input:checked').length",
      ),
      0,
    );
    assert.equal(
      await cdp.evaluate(
        "document.documentElement.scrollWidth <= window.innerWidth",
      ),
      true,
    );
    const image = await cdp.send("Page.captureScreenshot", {
      format: "png",
      captureBeyondViewport: true,
    });
    await fs.writeFile(
      path.join(outputDirectory, "ui-mobile.png"),
      Buffer.from(image.data, "base64"),
    );
    return {
      width: 390,
      screenshot: "ui-mobile.png",
      horizontalOverflow: false,
    };
  });

  assert.deepEqual(
    evidence.browserErrors,
    [],
    "The browser reported JavaScript errors",
  );
  evidence.status = "passed";
} catch (error) {
  evidence.status = "failed";
  evidence.error = error.stack || String(error);
  evidence.browserDiagnostics = browserDiagnostics;
  console.error(error);
  process.exitCode = 1;
} finally {
  if (createdRecipeId !== undefined) {
    try {
      await api(`/api/recipes/${createdRecipeId}`, { method: "DELETE" });
      evidence.testRecipeCleanup = "deleted";
    } catch (error) {
      evidence.testRecipeCleanup = error.message;
    }
  }
  if (cdp) {
    try {
      await cdp.send("Browser.close");
    } catch {
      /* The browser may already have stopped. */
    }
    cdp.close();
  }
  if (browser && browser.exitCode === null) browser.kill();
  evidence.finishedAt = new Date().toISOString();
  evidence.profileDirectory = profile
    ? path.relative(root, profile).replaceAll("\\", "/")
    : null;
  await fs.mkdir(outputDirectory, { recursive: true });
  await fs.writeFile(
    path.join(outputDirectory, "ui-smoke.json"),
    `${JSON.stringify(evidence, null, 2)}\n`,
  );
  console.log(
    `UI smoke: ${evidence.status}. Evidence: ${path.relative(root, outputDirectory)}/ui-smoke.json`,
  );
}
