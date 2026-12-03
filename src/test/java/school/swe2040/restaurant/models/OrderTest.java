package school.swe2040.restaurant.models;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Unit tests for Order's immutable with-style updates: status, items and feedback. */
class OrderTest {

    private List<OrderItem> onePilau() {
        MenuItem pilau = MenuCatalog.findById("main-pilau").orElseThrow();
        return Collections.singletonList(new OrderItem(pilau, 1, null, null, Collections.emptyList(), ""));
    }

    @Test
    void newOrderHasNoFeedbackYet() {
        Order order = Order.newOrder("o1", 1, onePilau());

        assertFalse(order.hasFeedback());
        assertNull(order.getRatingStars());
        assertNull(order.getFeedbackComment());
    }

    @Test
    void withItemsReplacesItemsWithoutChangingIdentityOrStatus() {
        Order order = Order.newOrder("o2", 2, onePilau());
        MenuItem samosa = MenuCatalog.findById("starter-samosa").orElseThrow();
        List<OrderItem> newItems = Collections.singletonList(
                new OrderItem(samosa, 3, null, null, Collections.emptyList(), ""));

        Order edited = order.withItems(newItems);

        assertEquals(order.getId(), edited.getId());
        assertEquals(order.getStatus(), edited.getStatus());
        assertEquals(1, edited.getItems().size());
        assertEquals("starter-samosa", edited.getItems().get(0).getMenuItem().getId());
        // The original instance is untouched: Order is immutable.
        assertEquals("main-pilau", order.getItems().get(0).getMenuItem().getId());
    }

    @Test
    void withFeedbackAttachesRatingAndComment() {
        Order order = Order.newOrder("o3", 3, onePilau()).withStatus(OrderStatus.SERVED);

        Order rated = order.withFeedback(4, "Pretty good");

        assertTrue(rated.hasFeedback());
        assertEquals(4, rated.getRatingStars());
        assertEquals("Pretty good", rated.getFeedbackComment());
        assertFalse(order.hasFeedback());
    }

    @Test
    void withStatusPreservesItemsAndFeedback() {
        Order order = Order.newOrder("o4", 4, onePilau());
        Order served = order.withStatus(OrderStatus.SERVED).withFeedback(5, "Loved it");

        Order stillServed = served.withStatus(OrderStatus.SERVED);

        assertEquals(5, stillServed.getRatingStars());
        assertEquals("Loved it", stillServed.getFeedbackComment());
        assertEquals(1, stillServed.getItems().size());
    }
}
