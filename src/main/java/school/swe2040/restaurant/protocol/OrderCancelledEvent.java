package school.swe2040.restaurant.protocol;

import java.util.Objects;

/**
 * Sent by the server whenever an order is cancelled: to every kitchen
 * display, so it drops that order off the board entirely, and to the
 * owning table's customer client, so it removes its own status card for it.
 */
public final class OrderCancelledEvent implements Message {

    private static final long serialVersionUID = 1L;

    private final String orderId;
    private final int tableNumber;

    public OrderCancelledEvent(String orderId, int tableNumber) {
        this.orderId = Objects.requireNonNull(orderId, "orderId");
        this.tableNumber = tableNumber;
    }

    public String getOrderId() {
        return orderId;
    }

    public int getTableNumber() {
        return tableNumber;
    }
}
