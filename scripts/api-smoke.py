"""Check a running application through HTTP; all created recipes are removed."""

import argparse
import json
import time
import urllib.error
import urllib.request
from datetime import datetime, timezone
from pathlib import Path


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base", default="http://127.0.0.1:8080")
    parser.add_argument("--output", required=True)
    args = parser.parse_args()
    checks = []
    created = []

    def request(method, path, body=None):
        data = None if body is None else json.dumps(body).encode("utf-8")
        req = urllib.request.Request(args.base + path, data=data, method=method,
                                     headers={"Content-Type": "application/json"})
        try:
            with urllib.request.urlopen(req, timeout=5) as response:
                return response.status, json.loads(response.read() or b"null")
        except urllib.error.HTTPError as error:
            return error.code, json.loads(error.read())

    def check(name, condition):
        checks.append({"name": name, "passed": bool(condition)})
        if not condition:
            raise AssertionError(name)

    failure = None
    cleanup_failures = []
    try:
        for attempt in range(60):
            try:
                status, health = request("GET", "/actuator/health")
                if status == 200 and health.get("status") == "UP":
                    break
            except (OSError, ValueError):
                pass
            time.sleep(1)
        else:
            raise RuntimeError("Application did not become healthy")
        check("health", True)
        status, catalog = request("GET", "/api/ingredients")
        check("ingredient migrations and seed", status == 200 and len(catalog) >= 2)
        first, second = catalog[0]["id"], catalog[1]["id"]
        status, recipes = request("GET", "/api/recipes")
        check("recipe migrations and seed", status == 200 and len(recipes) >= 1)

        for title, ids in (("Smoke ZZ full", [first]), ("Smoke AA partial", [first, second])):
            status, recipe = request("POST", "/api/recipes", {
                "title": title, "instructions": "Проверка API.",
                "cookingMinutes": 7, "ingredientIds": ids,
            })
            check(f"create {title}", status == 201 and recipe.get("id") is not None)
            created.append(recipe["id"])
        status, results = request("POST", "/api/search", {"ingredientIds": [first, first]})
        own = [match for match in results if match["recipe"]["id"] in created]
        check("exact ranking and duplicate pantry ids", status == 200 and
              [value["recipe"]["id"] for value in own] == created and
              [value["matchPercentage"] for value in own] == [100.0, 50.0])
        check("missing ingredients", own[1]["missingIngredients"] == [catalog[1]])
        status, result = request("POST", "/api/search", {"ingredientIds": []})
        check("empty search", status == 200 and result == [])
        status, _ = request("POST", "/api/search", {"ingredientIds": [999999999]})
        check("unknown ingredient rejected", status == 400)
        status, _ = request("POST", "/api/search", {"ingredientIds": [first + 0.9]})
        check("fractional ingredient rejected", status == 400)
        status, _ = request("POST", "/api/search", {"ingredientIds": [str(first)]})
        check("string ingredient rejected", status == 400)
        status, _ = request("GET", "/api/recipes/not-a-number")
        check("invalid path id rejected", status == 400)
        status, recipe = request("PUT", f"/api/recipes/{created[0]}", {
            "title": "Smoke updated", "instructions": "Сохранено в БД.",
            "cookingMinutes": 11, "ingredientIds": [second],
        })
        check("update", status == 200 and recipe["cookingMinutes"] == 11)
        status, recipe = request("GET", f"/api/recipes/{created[0]}")
        check("read persisted change", status == 200 and recipe["title"] == "Smoke updated")
        status, _ = request("PUT", f"/api/recipes/{created[0]}", {
            "title": "Invalid change", "instructions": "Invalid", "cookingMinutes": 20,
            "ingredientIds": [999999999],
        })
        check("invalid update rejected", status == 400)
        status, recipe = request("GET", f"/api/recipes/{created[0]}")
        check("committed recipe unchanged after rejection", status == 200 and
              recipe["title"] == "Smoke updated" and recipe["cookingMinutes"] == 11 and
              [item["id"] for item in recipe["ingredients"]] == [second])
    except Exception as error:
        failure = f"{type(error).__name__}: {error}"
    finally:
        for recipe_id in created:
            try:
                status, _ = request("DELETE", f"/api/recipes/{recipe_id}")
                if status != 204:
                    cleanup_failures.append({"id": recipe_id, "status": status})
            except Exception as error:
                cleanup_failures.append({"id": recipe_id, "error": str(error)})
    checks.append({"name": "cleanup created recipes", "passed": not cleanup_failures})
    evidence = {"base_url": args.base, "checked_at_utc": datetime.now(timezone.utc).isoformat(),
                "passed": failure is None and not cleanup_failures, "checks": checks,
                "failure": failure, "cleanup_failures": cleanup_failures}
    output = Path(args.output)
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(evidence, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(json.dumps({"passed": evidence["passed"], "checks": len(checks), "failure": failure}))
    if not evidence["passed"]:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
