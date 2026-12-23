package coursework.meals;

import java.util.Map;

/** What the application remembers about one browser session. */
class Visitor {
    private volatile Map<String, String> order = Map.of();
    private volatile boolean admin;

    /** The chosen meal for each day, or an empty map if nothing has been ordered yet. */
    Map<String, String> order() {
        return order;
    }

    boolean hasOrdered() {
        return !order.isEmpty();
    }

    void placeOrder(Map<String, String> order) {
        this.order = Map.copyOf(order);
    }

    void clearOrder() {
        order = Map.of();
    }

    boolean isAdmin() {
        return admin;
    }

    void grantAdmin() {
        admin = true;
    }
}
