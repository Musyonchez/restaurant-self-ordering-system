package school.swe2040.restaurant.protocol;

import java.util.Objects;

/**
 * Sent by a customer client to cancel an order they already placed. Same
 * cutoff as {@link EditOrderMessage}: the server only allows this while the
 * order is still {@code PLACED}.
 */
public final class CancelOrderMessage implements Message {

    private static final long serialVersionUID = 1L;

    private final String orderId;

    public CancelOrderMessage(String orderId) {
        this.orderId = Objects.requireNonNull(orderId, "orderId");
    }

    public String getOrderId() {
        return orderId;
    }
}
