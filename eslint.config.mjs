import js from "@eslint/js";
import globals from "globals";

export default [
  js.configs.recommended,
  {
    files: ["src/main/resources/static/app.js"],
    languageOptions: { globals: globals.browser },
  },
  {
    files: ["scripts/ui-smoke.mjs"],
    languageOptions: { globals: globals.node },
  },
];
