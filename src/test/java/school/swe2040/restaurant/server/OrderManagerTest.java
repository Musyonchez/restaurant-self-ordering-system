package school.swe2040.restaurant.server;

import org.junit.jupiter.api.Test;
import school.swe2040.restaurant.models.MenuCatalog;
import school.swe2040.restaurant.models.MenuItem;
import school.swe2040.restaurant.models.Order;
import school.swe2040.restaurant.models.OrderItem;
import school.swe2040.restaurant.models.OrderStatus;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for the server's order manager: no sockets, no JavaFX, just the
 * state machine and thread-safety guarantees described in
 * 03-architecture-and-protocol.md.
 */
class OrderManagerTest {

    private List<OrderItem> onePilau() {
        MenuItem pilau = MenuCatalog.findById("main-pilau").orElseThrow();
        return Collections.singletonList(new OrderItem(pilau, 1, null, null, Collections.emptyList(), ""));
    }

    @Test
    void placingAnOrderStartsItAtPlacedStatus() {
        OrderManager manager = new OrderManager();
        Order order = manager.placeOrder(4, onePilau()).orElseThrow();

        assertEquals(OrderStatus.PLACED, order.getStatus());
        assertEquals(4, order.getTableNumber());
        assertTrue(manager.findById(order.getId()).isPresent());
    }

    @Test
    void placingAnOrderWithNoItemsIsRejected() {
        OrderManager manager = new OrderManager();

        Optional<Order> result = manager.placeOrder(4, Collections.emptyList());

        assertFalse(result.isPresent());
        assertTrue(manager.getAllOrders().isEmpty());
    }

    @Test
    void placingAnOrderWithANonPositiveTableNumberIsRejected() {
        OrderManager manager = new OrderManager();

        assertFalse(manager.placeOrder(0, onePilau()).isPresent());
        assertFalse(manager.placeOrder(-1, onePilau()).isPresent());
        assertTrue(manager.getAllOrders().isEmpty());
    }

    @Test
    void validTransitionsAdvanceOneStepAtATime() {
        OrderManager manager = new OrderManager();
        Order order = manager.placeOrder(1, onePilau()).orElseThrow();

        Optional<Order> afterPreparing = manager.advanceStatus(order.getId(), OrderStatus.PREPARING);
        assertTrue(afterPreparing.isPresent());
        assertEquals(OrderStatus.PREPARING, afterPreparing.get().getStatus());

        Optional<Order> afterReady = manager.advanceStatus(order.getId(), OrderStatus.READY);
        assertTrue(afterReady.isPresent());
        assertEquals(OrderStatus.READY, afterReady.get().getStatus());

        Optional<Order> afterServed = manager.advanceStatus(order.getId(), OrderStatus.SERVED);
        assertTrue(afterServed.isPresent());
        assertEquals(OrderStatus.SERVED, afterServed.get().getStatus());
    }

    @Test
    void skippingAStepIsRejected() {
        OrderManager manager = new OrderManager();
        Order order = manager.placeOrder(2, onePilau()).orElseThrow();

        Optional<Order> result = manager.advanceStatus(order.getId(), OrderStatus.READY);

        assertFalse(result.isPresent());
        assertEquals(OrderStatus.PLACED, manager.findById(order.getId()).orElseThrow().getStatus());
    }

    @Test
    void movingBackwardsIsRejected() {
        OrderManager manager = new OrderManager();
        Order order = manager.placeOrder(3, onePilau()).orElseThrow();
        manager.advanceStatus(order.getId(), OrderStatus.PREPARING);

        Optional<Order> result = manager.advanceStatus(order.getId(), OrderStatus.PLACED);

        assertFalse(result.isPresent());
        assertEquals(OrderStatus.PREPARING, manager.findById(order.getId()).orElseThrow().getStatus());
    }

    @Test
    void unknownOrderIdIsRejected() {
        OrderManager manager = new OrderManager();
        Optional<Order> result = manager.advanceStatus("no-such-order", OrderStatus.PREPARING);
        assertFalse(result.isPresent());
    }

    @Test
    void concurrentAdvanceAttemptsOnTheSameOrderOnlySucceedOnce() throws InterruptedException {
        OrderManager manager = new OrderManager();
        Order order = manager.placeOrder(5, onePilau()).orElseThrow();

        int threadCount = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger(0);

        for (int i = 0; i < threadCount; i++) {
            pool.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
                if (manager.advanceStatus(order.getId(), OrderStatus.PREPARING).isPresent()) {
                    successCount.incrementAndGet();
                }
            });
        }

        readyLatch.await();
        startLatch.countDown();
        pool.shutdown();
        assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));

        assertEquals(1, successCount.get());
        assertEquals(OrderStatus.PREPARING, manager.findById(order.getId()).orElseThrow().getStatus());
    }

    @Test
    void getAllOrdersReturnsEveryStoredOrder() {
        OrderManager manager = new OrderManager();
        manager.placeOrder(1, onePilau());
        manager.placeOrder(2, onePilau());

        List<Order> all = manager.getAllOrders();

        assertEquals(2, all.size());
    }

    @Test
    void editingAPlacedOrderReplacesItsItems() {
        OrderManager manager = new OrderManager();
        Order order = manager.placeOrder(6, onePilau()).orElseThrow();
        MenuItem samosa = MenuCatalog.findById("starter-samosa").orElseThrow();
        List<OrderItem> newItems = Collections.singletonList(
                new OrderItem(samosa, 2, null, null, Collections.emptyList(), ""));

        Optional<Order> edited = manager.editOrder(order.getId(), newItems);

        assertTrue(edited.isPresent());
        assertEquals(1, edited.get().getItems().size());
        assertEquals("starter-samosa", edited.get().getItems().get(0).getMenuItem().getId());
    }

    @Test
    void editingAnOrderThatIsNoLongerPlacedIsRejected() {
        OrderManager manager = new OrderManager();
        Order order = manager.placeOrder(7, onePilau()).orElseThrow();
        manager.advanceStatus(order.getId(), OrderStatus.PREPARING);

        Optional<Order> edited = manager.editOrder(order.getId(), onePilau());

        assertFalse(edited.isPresent());
    }

    @Test
    void editingWithNoItemsIsRejected() {
        OrderManager manager = new OrderManager();
        Order order = manager.placeOrder(8, onePilau()).orElseThrow();

        Optional<Order> edited = manager.editOrder(order.getId(), Collections.emptyList());

        assertFalse(edited.isPresent());
        assertEquals(1, manager.findById(order.getId()).orElseThrow().getItems().size());
    }

    @Test
    void feedbackIsOnlyAcceptedOnceAnOrderIsServed() {
        OrderManager manager = new OrderManager();
        Order order = manager.placeOrder(9, onePilau()).orElseThrow();

        assertFalse(manager.submitFeedback(order.getId(), 5, "Great!").isPresent());

        manager.advanceStatus(order.getId(), OrderStatus.PREPARING);
        manager.advanceStatus(order.getId(), OrderStatus.READY);
        manager.advanceStatus(order.getId(), OrderStatus.SERVED);

        Optional<Order> fedBack = manager.submitFeedback(order.getId(), 5, "Great!");
        assertTrue(fedBack.isPresent());
        assertEquals(5, fedBack.get().getRatingStars());
        assertEquals("Great!", fedBack.get().getFeedbackComment());
    }

    @Test
    void feedbackCannotBeSubmittedTwice() {
        OrderManager manager = new OrderManager();
        Order order = manager.placeOrder(10, onePilau()).orElseThrow();
        manager.advanceStatus(order.getId(), OrderStatus.PREPARING);
        manager.advanceStatus(order.getId(), OrderStatus.READY);
        manager.advanceStatus(order.getId(), OrderStatus.SERVED);
        manager.submitFeedback(order.getId(), 5, "Great!");

        Optional<Order> second = manager.submitFeedback(order.getId(), 1, "Changed my mind");

        assertFalse(second.isPresent());
        assertEquals(5, manager.findById(order.getId()).orElseThrow().getRatingStars());
    }

    @Test
    void cancellingAPlacedOrderRemovesItEntirely() {
        OrderManager manager = new OrderManager();
        Order order = manager.placeOrder(11, onePilau()).orElseThrow();

        Optional<Order> cancelled = manager.cancelOrder(order.getId());

        assertTrue(cancelled.isPresent());
        assertEquals(order.getId(), cancelled.get().getId());
        assertFalse(manager.findById(order.getId()).isPresent());
    }

    @Test
    void cancellingAnOrderThatIsNoLongerPlacedIsRejected() {
        OrderManager manager = new OrderManager();
        Order order = manager.placeOrder(12, onePilau()).orElseThrow();
        manager.advanceStatus(order.getId(), OrderStatus.PREPARING);

        Optional<Order> cancelled = manager.cancelOrder(order.getId());

        assertFalse(cancelled.isPresent());
        assertTrue(manager.findById(order.getId()).isPresent());
    }

    @Test
    void cancellingAnUnknownOrderIsRejected() {
        OrderManager manager = new OrderManager();
        assertFalse(manager.cancelOrder("no-such-order").isPresent());
    }

    @Test
    void waitressCallActivatesOnlyOnceUntilCleared() {
        OrderManager manager = new OrderManager();

        assertTrue(manager.callWaitress(4));
        assertFalse(manager.callWaitress(4));
        assertTrue(manager.clearWaitressCall(4));
        assertFalse(manager.clearWaitressCall(4));
        assertTrue(manager.callWaitress(4));
    }
}
