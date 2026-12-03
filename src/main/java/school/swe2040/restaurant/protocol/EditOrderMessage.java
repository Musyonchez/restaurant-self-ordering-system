package school.swe2040.restaurant.protocol;

import school.swe2040.restaurant.models.OrderItem;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Sent by a customer client to replace the items on an order they already
 * placed. The server is the sole authority on whether this is still
 * allowed: only while the order is still {@code PLACED}, i.e. the kitchen
 * has not yet started on it.
 */
public final class EditOrderMessage implements Message {

    private static final long serialVersionUID = 1L;

    private final String orderId;
    private final List<OrderItem> newItems;

    public EditOrderMessage(String orderId, List<OrderItem> newItems) {
        this.orderId = Objects.requireNonNull(orderId, "orderId");
        this.newItems = Collections.unmodifiableList(Objects.requireNonNull(newItems, "newItems"));
    }

    public String getOrderId() {
        return orderId;
    }

    public List<OrderItem> getNewItems() {
        return newItems;
    }
}
