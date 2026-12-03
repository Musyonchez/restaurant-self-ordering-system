package school.swe2040.restaurant.server;

import school.swe2040.restaurant.models.Order;
import school.swe2040.restaurant.models.OrderItem;
import school.swe2040.restaurant.models.OrderStatus;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The server's live, in-memory order queue. Backed by a {@link ConcurrentHashMap}
 * so a table placing a new order and the kitchen advancing another order's
 * status can both happen at the same time, on different threads, without
 * corrupting the board or blocking each other.
 *
 * <p>This class holds only domain logic, no networking and no UI. It is
 * exercised directly by unit tests with no socket or JavaFX involved.
 */
public final class OrderManager {

    private final Map<String, Order> orders = new ConcurrentHashMap<>();
    private final Set<Integer> activeWaitressCalls = ConcurrentHashMap.newKeySet();

    /**
     * Creates and stores a new order for {@code tableNumber}, starting in
     * status {@link OrderStatus#PLACED}. The manager assigns the order id.
     *
     * <p>The customer UI already disables its own "Place Order" button
     * while the cart is empty and never lets a table number below 1 be
     * entered, but the server is the one place that cannot assume every
     * client obeys those rules, so it rejects the same conditions here
     * too: an empty item list (nothing to tell the kitchen to make) or a
     * non-positive table number (nowhere to route the result to).
     *
     * @return the stored order, or empty if {@code tableNumber} or
     *         {@code items} is invalid, in which case nothing is stored
     */
    public Optional<Order> placeOrder(int tableNumber, List<OrderItem> items) {
        if (tableNumber <= 0 || items.isEmpty()) {
            return Optional.empty();
        }
        String id = UUID.randomUUID().toString();
        Order order = Order.newOrder(id, tableNumber, items);
        orders.put(id, order);
        return Optional.of(order);
    }

    /**
     * Attempts to move the order identified by {@code orderId} to
     * {@code requestedStatus}. Succeeds only if {@code requestedStatus} is
     * exactly the next step in the lifecycle from the order's current
     * status, matching {@link OrderStatus#canAdvanceTo(OrderStatus)}; this
     * is what stops a request from skipping a step or moving backwards.
     *
     * @return the updated order if the transition was applied, otherwise
     *         empty (unknown order id, or an invalid transition)
     */
    public Optional<Order> advanceStatus(String orderId, OrderStatus requestedStatus) {
        // `applied` is local to this call (each thread's invocation gets its own array), so it
        // records whether THIS call performed the transition, not merely whether the order
        // currently happens to be in the requested status. ConcurrentHashMap.computeIfPresent
        // runs its remapping function atomically per key, so under concurrent calls for the same
        // order exactly one of them observes canAdvanceTo(...) == true and sets applied[0] = true.
        boolean[] applied = {false};
        Order result = orders.computeIfPresent(orderId, (id, existing) -> {
            if (existing.getStatus().canAdvanceTo(requestedStatus)) {
                applied[0] = true;
                return existing.withStatus(requestedStatus);
            }
            return existing;
        });
        if (applied[0]) {
            return Optional.of(result);
        }
        return Optional.empty();
    }

    public Optional<Order> findById(String orderId) {
        return Optional.ofNullable(orders.get(orderId));
    }

    /** A snapshot of every order currently held, oldest first. */
    public List<Order> getAllOrders() {
        List<Order> snapshot = new ArrayList<>(orders.values());
        snapshot.sort(Comparator.comparing(Order::getPlacedAt));
        return snapshot;
    }

    /**
     * Replaces the items on {@code orderId} with {@code newItems}, but only
     * while the order is still {@code PLACED}: once the kitchen has started
     * on it, the order is locked. Mirrors {@link #advanceStatus} in using
     * {@code computeIfPresent} so the check-and-replace is atomic under
     * concurrent access.
     *
     * @return the updated order if the edit was applied, otherwise empty
     *         (unknown order id, empty item list, or the order is no
     *         longer {@code PLACED})
     */
    public Optional<Order> editOrder(String orderId, List<OrderItem> newItems) {
        if (newItems.isEmpty()) {
            return Optional.empty();
        }
        boolean[] applied = {false};
        Order result = orders.computeIfPresent(orderId, (id, existing) -> {
            if (existing.getStatus() == OrderStatus.PLACED) {
                applied[0] = true;
                return existing.withItems(newItems);
            }
            return existing;
        });
        if (applied[0]) {
            return Optional.of(result);
        }
        return Optional.empty();
    }

    /**
     * Records a star rating and optional comment for {@code orderId}, but
     * only once it has reached the terminal {@code SERVED} status, and only
     * the first time (a second attempt does not overwrite the first).
     *
     * @return the updated order if the feedback was recorded, otherwise
     *         empty (unknown order id, not yet served, or feedback was
     *         already recorded for it)
     */
    public Optional<Order> submitFeedback(String orderId, int stars, String comment) {
        boolean[] applied = {false};
        Order result = orders.computeIfPresent(orderId, (id, existing) -> {
            if (existing.getStatus() == OrderStatus.SERVED && !existing.hasFeedback()) {
                applied[0] = true;
                return existing.withFeedback(stars, comment);
            }
            return existing;
        });
        if (applied[0]) {
            return Optional.of(result);
        }
        return Optional.empty();
    }

    /**
     * Removes {@code orderId} entirely, but only while it is still
     * {@code PLACED}: once the kitchen has started on it, it can no longer
     * be cancelled, only followed through to {@code SERVED}. Uses
     * {@code computeIfPresent} returning {@code null} to remove the mapping
     * atomically, the same check-and-act guarantee as {@link #editOrder}
     * and {@link #advanceStatus}.
     *
     * @return the removed order if cancellation was applied, otherwise
     *         empty (unknown order id, or no longer {@code PLACED})
     */
    public Optional<Order> cancelOrder(String orderId) {
        Order[] removed = {null};
        orders.computeIfPresent(orderId, (id, existing) -> {
            if (existing.getStatus() == OrderStatus.PLACED) {
                removed[0] = existing;
                return null;
            }
            return existing;
        });
        return Optional.ofNullable(removed[0]);
    }

    /**
     * Activates a standing "call waitress" request for {@code tableNumber}.
     *
     * @return whether this call actually activated it (false if it was
     *         already active, so the caller knows not to re-broadcast)
     */
    public boolean callWaitress(int tableNumber) {
        return activeWaitressCalls.add(tableNumber);
    }

    /**
     * Clears the standing "call waitress" request for {@code tableNumber},
     * if any.
     *
     * @return whether a request was actually active and is now cleared
     */
    public boolean clearWaitressCall(int tableNumber) {
        return activeWaitressCalls.remove(tableNumber);
    }
}
