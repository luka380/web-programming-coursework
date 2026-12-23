package coursework.meals;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/** Keeps at most one order per visitor. An order holds the chosen meal for each day. */
class OrderBook {
    private final Map<String, Map<String, String>> orders = new HashMap<>();

    /** Saves the order. Returns false if this visitor has already ordered. */
    synchronized boolean place(String visitorId, Map<String, String> order) {
        return orders.putIfAbsent(visitorId, Collections.unmodifiableMap(new LinkedHashMap<>(order))) == null;
    }

    /** Returns the visitor's order, or an empty map if there is none. */
    synchronized Map<String, String> orderOf(String visitorId) {
        return orders.getOrDefault(visitorId, Map.of());
    }

    /** Counts how many times each meal was ordered. Every day is present, even without orders. */
    synchronized Map<String, Map<String, Integer>> countMeals(Collection<String> days) {
        Map<String, Map<String, Integer>> counts = new LinkedHashMap<>();
        days.forEach(day -> counts.put(day, new TreeMap<>()));
        orders.values().forEach(order ->
                order.forEach((day, meal) -> counts.get(day).merge(meal, 1, Integer::sum)));
        return counts;
    }

    synchronized void clear() {
        orders.clear();
    }
}
