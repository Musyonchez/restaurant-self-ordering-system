package school.swe2040.restaurant.models;

import java.io.Serializable;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * A customer's order: which table placed it, what's in it, and where it
 * currently sits in the lifecycle defined by {@link OrderStatus}.
 *
 * <p>Order is immutable. Advancing its status does not mutate an existing
 * instance, it produces a new one via {@link #withStatus(OrderStatus)}. This
 * keeps the server's order store simple under concurrent access: a status
 * change is just one map entry being replaced, never a field being written
 * while another thread might be reading it.
 */
public final class Order implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String id;
    private final int tableNumber;
    private final List<OrderItem> items;
    private final OrderStatus status;
    private final Instant placedAt;
    private final Integer ratingStars;
    private final String feedbackComment;

    public Order(String id, int tableNumber, List<OrderItem> items, OrderStatus status, Instant placedAt) {
        this(id, tableNumber, items, status, placedAt, null, null);
    }

    private Order(String id, int tableNumber, List<OrderItem> items, OrderStatus status, Instant placedAt,
                  Integer ratingStars, String feedbackComment) {
        this.id = Objects.requireNonNull(id, "id");
        this.tableNumber = tableNumber;
        this.items = Collections.unmodifiableList(Objects.requireNonNull(items, "items"));
        this.status = Objects.requireNonNull(status, "status");
        this.placedAt = Objects.requireNonNull(placedAt, "placedAt");
        this.ratingStars = ratingStars;
        this.feedbackComment = feedbackComment;
    }

    /** Convenience factory for a brand-new order: always starts at {@code PLACED}. */
    public static Order newOrder(String id, int tableNumber, List<OrderItem> items) {
        return new Order(id, tableNumber, items, OrderStatus.PLACED, Instant.now());
    }

    /** Returns a copy of this order with its status changed to {@code newStatus}. */
    public Order withStatus(OrderStatus newStatus) {
        return new Order(id, tableNumber, items, newStatus, placedAt, ratingStars, feedbackComment);
    }

    /** Returns a copy of this order with its line items replaced by {@code newItems}. */
    public Order withItems(List<OrderItem> newItems) {
        return new Order(id, tableNumber, newItems, status, placedAt, ratingStars, feedbackComment);
    }

    /** Returns a copy of this order with a customer rating/feedback attached. */
    public Order withFeedback(int ratingStars, String feedbackComment) {
        return new Order(id, tableNumber, items, status, placedAt, ratingStars, feedbackComment);
    }

    public String getId() {
        return id;
    }

    public int getTableNumber() {
        return tableNumber;
    }

    public List<OrderItem> getItems() {
        return items;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public Instant getPlacedAt() {
        return placedAt;
    }

    /** The customer's star rating (1-5), or {@code null} if no feedback has been submitted yet. */
    public Integer getRatingStars() {
        return ratingStars;
    }

    /** The customer's free-text feedback, or {@code null} if none was given. */
    public String getFeedbackComment() {
        return feedbackComment;
    }

    public boolean hasFeedback() {
        return ratingStars != null;
    }

    public double getTotal() {
        double total = 0.0;
        for (OrderItem item : items) {
            total += item.getLineTotal();
        }
        return total;
    }

    @Override
    public String toString() {
        return "Order{id=" + id + ", table=" + tableNumber + ", status=" + status + '}';
    }
}
