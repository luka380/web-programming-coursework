# Meal Ordering

A weekly lunch order form. Each visitor picks one meal for every working day and can order once per session. An administrator sees how many of each meal were ordered and can reset all orders. Orders are kept in memory.

| Order form | Order summary |
| --- | --- |
| ![Order form with a meal chosen for every working day](docs/order.png) | ![Number of orders for each meal, with buttons to reset and log out](docs/summary.png) |

The application runs in an embedded Tomcat server. All requests go through one servlet, `Router`, which uses reflection to find the `MealController` method marked with a matching `@GetMapping` or `@PostMapping`. Both annotations are defined in this project.

## Run

```bash
cp .env.example .env      # then fill in the password
set -a; source .env; set +a
mvn -q compile exec:java
```

- Order form: <http://localhost:8077/>
- Order summary: <http://localhost:8077/admin>, after logging in with the administrator password

Run the tests with `mvn test`. They start the server on a free port and use it like several separate visitors.

## Settings

| Variable | Required | Meaning |
| --- | --- | --- |
| `MEAL_ADMIN_PASSWORD` | Yes | Opens the order summary. The application does not start without it. |

The menu for each day is in `src/main/resources/menu`, one meal per line.

## Limits

- The server accepts connections only from this computer. It uses plain HTTP and does not limit login attempts, so do not open it to a network as it is.
- A session ends when the browser is closed or after 30 minutes without use. The same person can then order again.
