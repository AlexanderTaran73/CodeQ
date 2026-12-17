"""Exercise the trim-before-length regression against a running real HTTP server."""

import argparse
import json
import urllib.error
import urllib.request
from pathlib import Path


def request(base, path, body=None, method=None):
    data = json.dumps(body, ensure_ascii=False).encode("utf-8") if body is not None else None
    req = urllib.request.Request(base + path, data=data, method=method,
                                 headers={"Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(req, timeout=15) as response:
            return response.status, json.loads(response.read() or b"null")
    except urllib.error.HTTPError as error:
        return error.code, json.loads(error.read())


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base", default="http://127.0.0.1:8080")
    parser.add_argument("--expected", type=int, required=True)
    parser.add_argument("--output", required=True)
    args = parser.parse_args()
    status, ingredients = request(args.base, "/api/ingredients")
    if status != 200 or not ingredients:
        raise SystemExit("Ingredient catalog unavailable")
    status, response = request(args.base, "/api/recipes", {
        "title": "  " + "А" * 120 + "  ",
        "instructions": "  " + "Б" * 5000 + "  ",
        "cookingMinutes": 1,
        "ingredientIds": [ingredients[0]["id"]],
    })
    cleanup_status = None
    if status == 201:
        assert response["title"] == "А" * 120
        assert response["instructions"] == "Б" * 5000
        cleanup_status, _ = request(args.base, f"/api/recipes/{response['id']}", method="DELETE")
        assert cleanup_status == 204
    evidence = {"scenario": "length_validation_after_strip", "http_status": status,
                "expected_status_for_this_version": args.expected,
                "specification_expected_status": 201,
                "passed": status == args.expected, "cleanup_status": cleanup_status}
    output = Path(args.output)
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(evidence, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(evidence))
    if not evidence["passed"]:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
