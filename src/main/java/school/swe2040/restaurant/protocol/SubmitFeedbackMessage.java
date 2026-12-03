package school.swe2040.restaurant.protocol;

import java.util.Objects;

/**
 * Sent by a customer client to rate and leave feedback on an order once it
 * has been served. {@code stars} is 1-5; {@code comment} may be empty but
 * never null.
 */
public final class SubmitFeedbackMessage implements Message {

    private static final long serialVersionUID = 1L;

    private final String orderId;
    private final int stars;
    private final String comment;

    public SubmitFeedbackMessage(String orderId, int stars, String comment) {
        this.orderId = Objects.requireNonNull(orderId, "orderId");
        this.stars = stars;
        this.comment = comment == null ? "" : comment;
    }

    public String getOrderId() {
        return orderId;
    }

    public int getStars() {
        return stars;
    }

    public String getComment() {
        return comment;
    }
}
