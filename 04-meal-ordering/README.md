# Meal Ordering

A weekly lunch order form. Each visitor picks one meal for every working day and can order once per session. An administrator sees how many of each meal were ordered and can reset all orders. Orders are kept in memory.

The application runs in an embedded Tomcat server. All requests go through one servlet, `Router`, which uses reflection to find the `MealController` method marked with a matching `@GetMapping` or `@PostMapping`. Both annotations are defined in this project.

## Run

```bash
cp .env.example .env      # then fill in the password
set -a; source .env; set +a
mvn -q compile exec:java
```

- Order form: <http://localhost:8077/>
- Order summary: `http://localhost:8077/odabrana-jela?lozinka=<password>`

The assignment passes the administrator password in the address. Addresses are saved in browser history and logs, so do not reuse a real password here.

## Settings

| Variable | Required | Meaning |
| --- | --- | --- |
| `MEAL_ADMIN_PASSWORD` | Yes | Opens the order summary. The application does not start without it. |

The menu for each day is in `src/main/resources/menu`.
