package school.swe2040.restaurant.models;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Unit tests for the estimated-preparation-time heuristic. */
class PrepTimeEstimatorTest {

    private OrderItem onePilau(int quantity) {
        MenuItem pilau = MenuCatalog.findById("main-pilau").orElseThrow();
        return new OrderItem(pilau, quantity, null, null, Collections.emptyList(), "");
    }

    @Test
    void moreItemsMeanALongerEstimate() {
        Order smallOrder = Order.newOrder("o1", 1, List.of(onePilau(1)));
        Order biggerOrder = Order.newOrder("o2", 1, List.of(onePilau(1), onePilau(2)));

        assertTrue(PrepTimeEstimator.estimatedTotalMinutes(biggerOrder)
                > PrepTimeEstimator.estimatedTotalMinutes(smallOrder));
    }

    @Test
    void remainingMinutesNeverGoesNegative() {
        Order order = new Order("o3", 1, List.of(onePilau(1)), OrderStatus.PLACED,
                Instant.now().minusSeconds(60 * 60));

        assertEquals(0, PrepTimeEstimator.remainingMinutes(order));
    }

    @Test
    void remainingMinutesStartsAtTheFullEstimateForAFreshOrder() {
        Order order = Order.newOrder("o4", 1, List.of(onePilau(1)));

        assertEquals(PrepTimeEstimator.estimatedTotalMinutes(order), PrepTimeEstimator.remainingMinutes(order));
    }
}
