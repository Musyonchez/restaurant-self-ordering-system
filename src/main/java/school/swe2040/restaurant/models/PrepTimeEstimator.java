package school.swe2040.restaurant.models;

import java.time.Duration;
import java.time.Instant;

/**
 * A rough estimated-preparation-time heuristic, derived purely from an
 * order's contents and when it was placed. No server/protocol support is
 * needed: every client already receives the {@link Order} this reads, via
 * the existing order-created/status-changed events.
 */
public final class PrepTimeEstimator {

    private static final int BASE_MINUTES = 8;
    private static final int MINUTES_PER_ITEM = 3;

    private PrepTimeEstimator() {
    }

    /** Total estimated minutes to prepare {@code order}, from the moment it was placed. */
    public static int estimatedTotalMinutes(Order order) {
        int itemCount = order.getItems().stream().mapToInt(OrderItem::getQuantity).sum();
        return BASE_MINUTES + itemCount * MINUTES_PER_ITEM;
    }

    /**
     * Minutes left until {@code order} is expected to be ready, counting
     * down from {@link #estimatedTotalMinutes(Order)} as time passes since
     * it was placed. Never negative: an order running late shows 0, not a
     * negative number.
     */
    public static long remainingMinutes(Order order) {
        long elapsedMinutes = Duration.between(order.getPlacedAt(), Instant.now()).toMinutes();
        return Math.max(0, estimatedTotalMinutes(order) - elapsedMinutes);
    }
}
