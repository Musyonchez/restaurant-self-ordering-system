package school.swe2040.restaurant.integration;

import javafx.application.Platform;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import school.swe2040.restaurant.client.ServerConnection;
import school.swe2040.restaurant.models.MenuCatalog;
import school.swe2040.restaurant.models.MenuItem;
import school.swe2040.restaurant.models.Order;
import school.swe2040.restaurant.models.OrderItem;
import school.swe2040.restaurant.models.OrderStatus;
import school.swe2040.restaurant.server.RestaurantServer;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Drives the real server and client networking classes over an actual TCP
 * socket, the same code path a running RestaurantServer plus CustomerApp
 * and KitchenApp use, just without the JavaFX windows on top. This is the
 * one thing the unit tests elsewhere in this suite can't catch: that the
 * customer -> server -> kitchen -> server -> customer round trip still
 * works after any refactor to ServerConnection, ClientHandler,
 * ConnectionRegistry or the protocol classes.
 */
class EndToEndOrderFlowTest {

    // Distinct from NetworkConfig.DEFAULT_PORT so this suite never collides
    // with a RestaurantServer a developer happens to already have running.
    private static final int TEST_PORT = 5099;
    private static final String HOST = "localhost";

    private RestaurantServer server;
    private Thread serverThread;

    @BeforeAll
    static void initJavaFxToolkit() {
        // ServerConnection dispatches every incoming event through
        // Platform.runLater, so the toolkit must be live even though no
        // Stage or Scene is ever created in this test.
        try {
            Platform.startup(() -> {
            });
        } catch (IllegalStateException alreadyStarted) {
            // Fine: another test class in the same JVM already started it.
        }
    }

    @BeforeEach
    void startServer() throws InterruptedException {
        server = new RestaurantServer(TEST_PORT);
        serverThread = new Thread(() -> {
            try {
                server.start();
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }, "test-server");
        serverThread.setDaemon(true);
        serverThread.start();
        // No ready-callback on RestaurantServer; give the accept loop a
        // moment to actually bind before the first client tries to connect.
        Thread.sleep(200);
    }

    @AfterEach
    void stopServer() throws InterruptedException {
        server.stop();
        serverThread.join(2000);
    }

    @Test
    @Timeout(10)
    void placingAnOrderReachesTheKitchenAndStatusUpdatesReachTheCustomer() throws Exception {
        int tableNumber = 7;
        BlockingQueue<Order> kitchenOrderCreated = new LinkedBlockingQueue<>();
        BlockingQueue<Order> customerStatusUpdates = new LinkedBlockingQueue<>();

        ServerConnection kitchen = ServerConnection.connectAsKitchen(HOST, TEST_PORT);
        kitchen.setOnOrderCreated(kitchenOrderCreated::add);

        ServerConnection customer = ServerConnection.connectAsCustomer(HOST, TEST_PORT, tableNumber);
        customer.setOnStatusChanged(customerStatusUpdates::add);

        MenuItem menuItem = MenuCatalog.getAllItems().get(0);
        OrderItem orderItem = new OrderItem(menuItem, 2, null, null, List.of(), "");
        Order placedOrder = new Order(
                java.util.UUID.randomUUID().toString(), tableNumber, List.of(orderItem),
                OrderStatus.PLACED, java.time.Instant.now());

        customer.placeOrder(placedOrder);

        Order seenByKitchen = kitchenOrderCreated.poll(5, TimeUnit.SECONDS);
        assertNotNull(seenByKitchen, "kitchen never received the new order");
        assertEquals(tableNumber, seenByKitchen.getTableNumber());
        assertEquals(OrderStatus.PLACED, seenByKitchen.getStatus());
        assertEquals(1, seenByKitchen.getItems().size());
        assertTrue(!seenByKitchen.getId().isEmpty(), "server must assign a real order id");

        // The server also confirms the newly placed order back to the
        // customer (status still PLACED, but now carrying the server's
        // assigned id) before any status change happens. Drain that first.
        Order placeConfirmation = customerStatusUpdates.poll(5, TimeUnit.SECONDS);
        assertNotNull(placeConfirmation, "customer never received place-order confirmation");
        assertEquals(seenByKitchen.getId(), placeConfirmation.getId());
        assertEquals(OrderStatus.PLACED, placeConfirmation.getStatus());

        kitchen.advanceOrder(seenByKitchen.getId(), OrderStatus.PREPARING);

        Order seenByCustomer = customerStatusUpdates.poll(5, TimeUnit.SECONDS);
        assertNotNull(seenByCustomer, "customer never received the status update");
        assertEquals(seenByKitchen.getId(), seenByCustomer.getId());
        assertEquals(OrderStatus.PREPARING, seenByCustomer.getStatus());

        kitchen.close();
        customer.close();
    }

    @Test
    @Timeout(10)
    void kitchenConnectingLaterStillGetsAFullSnapshotOfExistingOrders() throws Exception {
        int tableNumber = 3;
        ServerConnection customer = ServerConnection.connectAsCustomer(HOST, TEST_PORT, tableNumber);

        MenuItem menuItem = MenuCatalog.getAllItems().get(0);
        OrderItem orderItem = new OrderItem(menuItem, 1, null, null, List.of(), "");
        Order placedOrder = new Order(
                java.util.UUID.randomUUID().toString(), tableNumber, List.of(orderItem),
                OrderStatus.PLACED, java.time.Instant.now());
        customer.placeOrder(placedOrder);
        // Give the server a moment to record the order before a kitchen
        // client connects and asks for the current snapshot.
        Thread.sleep(300);

        BlockingQueue<List<Order>> snapshots = new LinkedBlockingQueue<>();
        ServerConnection lateKitchen = ServerConnection.connectAsKitchen(HOST, TEST_PORT);
        lateKitchen.setOnSnapshot(snapshots::add);

        List<Order> snapshot = snapshots.poll(5, TimeUnit.SECONDS);
        assertNotNull(snapshot, "late-connecting kitchen never received an order snapshot");
        assertEquals(1, snapshot.size());
        assertEquals(tableNumber, snapshot.get(0).getTableNumber());

        lateKitchen.close();
        customer.close();
    }

    @Test
    @Timeout(10)
    void aSecondConnectionForATableAlreadyInUseIsRejectedWithoutDisturbingTheFirst() throws Exception {
        int tableNumber = 9;
        java.util.concurrent.CountDownLatch secondConnectionDisconnected = new java.util.concurrent.CountDownLatch(1);
        BlockingQueue<Order> kitchenOrderCreated = new LinkedBlockingQueue<>();
        BlockingQueue<Order> firstCustomerStatusUpdates = new LinkedBlockingQueue<>();

        ServerConnection kitchen = ServerConnection.connectAsKitchen(HOST, TEST_PORT);
        kitchen.setOnOrderCreated(kitchenOrderCreated::add);

        ServerConnection firstCustomer = ServerConnection.connectAsCustomer(HOST, TEST_PORT, tableNumber);
        firstCustomer.setOnStatusChanged(firstCustomerStatusUpdates::add);

        ServerConnection secondCustomer = ServerConnection.connectAsCustomer(HOST, TEST_PORT, tableNumber);
        secondCustomer.setOnDisconnected(secondConnectionDisconnected::countDown);

        assertTrue(secondConnectionDisconnected.await(5, TimeUnit.SECONDS),
                "a second connection claiming an already-connected table number should be rejected");

        // The first connection must still be the one registered for this
        // table: placing an order from it should still reach the kitchen
        // and the resulting confirmation should still come back to it,
        // proving the rejected duplicate never silently took its place.
        MenuItem menuItem = MenuCatalog.getAllItems().get(0);
        OrderItem orderItem = new OrderItem(menuItem, 1, null, null, List.of(), "");
        Order placedOrder = new Order(
                java.util.UUID.randomUUID().toString(), tableNumber, List.of(orderItem),
                OrderStatus.PLACED, java.time.Instant.now());
        firstCustomer.placeOrder(placedOrder);

        Order seenByKitchen = kitchenOrderCreated.poll(5, TimeUnit.SECONDS);
        assertNotNull(seenByKitchen, "kitchen never received the order from the surviving connection");
        assertEquals(tableNumber, seenByKitchen.getTableNumber());

        Order confirmation = firstCustomerStatusUpdates.poll(5, TimeUnit.SECONDS);
        assertNotNull(confirmation, "the first, legitimate connection never got its own order confirmation back");
        assertEquals(seenByKitchen.getId(), confirmation.getId());

        kitchen.close();
        firstCustomer.close();
        secondCustomer.close();
    }

    @Test
    @Timeout(10)
    void editingAPlacedOrderReachesTheKitchenButIsRejectedOnceItsPreparing() throws Exception {
        int tableNumber = 11;
        BlockingQueue<Order> kitchenEvents = new LinkedBlockingQueue<>();
        BlockingQueue<Order> customerEvents = new LinkedBlockingQueue<>();

        ServerConnection kitchen = ServerConnection.connectAsKitchen(HOST, TEST_PORT);
        kitchen.setOnOrderCreated(kitchenEvents::add);
        kitchen.setOnStatusChanged(kitchenEvents::add);

        ServerConnection customer = ServerConnection.connectAsCustomer(HOST, TEST_PORT, tableNumber);
        customer.setOnStatusChanged(customerEvents::add);

        MenuItem pilau = MenuCatalog.findById("main-pilau").orElseThrow();
        OrderItem original = new OrderItem(pilau, 1, null, null, List.of(), "");
        customer.placeOrder(new Order(java.util.UUID.randomUUID().toString(), tableNumber,
                List.of(original), OrderStatus.PLACED, java.time.Instant.now()));

        Order seenByKitchen = kitchenEvents.poll(5, TimeUnit.SECONDS);
        assertNotNull(seenByKitchen, "kitchen never received the new order");
        customerEvents.poll(5, TimeUnit.SECONDS); // drain the place-order confirmation

        MenuItem samosa = MenuCatalog.findById("starter-samosa").orElseThrow();
        OrderItem replacement = new OrderItem(samosa, 2, null, null, List.of(), "");
        customer.editOrder(seenByKitchen.getId(), List.of(replacement));

        Order editSeenByKitchen = kitchenEvents.poll(5, TimeUnit.SECONDS);
        assertNotNull(editSeenByKitchen, "kitchen never saw the edited order");
        assertEquals(1, editSeenByKitchen.getItems().size());
        assertEquals("starter-samosa", editSeenByKitchen.getItems().get(0).getMenuItem().getId());

        Order editSeenByCustomer = customerEvents.poll(5, TimeUnit.SECONDS);
        assertNotNull(editSeenByCustomer, "customer never got its own edit confirmed back");
        assertEquals("starter-samosa", editSeenByCustomer.getItems().get(0).getMenuItem().getId());

        kitchen.advanceOrder(seenByKitchen.getId(), OrderStatus.PREPARING);
        assertNotNull(kitchenEvents.poll(5, TimeUnit.SECONDS), "advance-to-preparing event never arrived");
        customerEvents.poll(5, TimeUnit.SECONDS); // drain the matching customer-side event

        customer.editOrder(seenByKitchen.getId(), List.of(original));
        assertEquals(null, kitchenEvents.poll(1, TimeUnit.SECONDS),
                "an edit once the kitchen has started preparing must be rejected, not broadcast");
        assertEquals(null, customerEvents.poll(1, TimeUnit.SECONDS));

        kitchen.close();
        customer.close();
    }

    @Test
    @Timeout(10)
    void feedbackIsOnlyDeliveredBackToTheCustomerOnceServed() throws Exception {
        int tableNumber = 12;
        BlockingQueue<Order> kitchenEvents = new LinkedBlockingQueue<>();
        BlockingQueue<Order> customerEvents = new LinkedBlockingQueue<>();

        ServerConnection kitchen = ServerConnection.connectAsKitchen(HOST, TEST_PORT);
        kitchen.setOnOrderCreated(kitchenEvents::add);
        kitchen.setOnStatusChanged(kitchenEvents::add);

        ServerConnection customer = ServerConnection.connectAsCustomer(HOST, TEST_PORT, tableNumber);
        customer.setOnStatusChanged(customerEvents::add);

        MenuItem pilau = MenuCatalog.findById("main-pilau").orElseThrow();
        OrderItem item = new OrderItem(pilau, 1, null, null, List.of(), "");
        customer.placeOrder(new Order(java.util.UUID.randomUUID().toString(), tableNumber,
                List.of(item), OrderStatus.PLACED, java.time.Instant.now()));

        Order order = kitchenEvents.poll(5, TimeUnit.SECONDS);
        assertNotNull(order);
        customerEvents.poll(5, TimeUnit.SECONDS);

        customer.submitFeedback(order.getId(), 5, "Too early");
        assertEquals(null, customerEvents.poll(1, TimeUnit.SECONDS),
                "feedback submitted before SERVED must not be accepted");

        kitchen.advanceOrder(order.getId(), OrderStatus.PREPARING);
        kitchenEvents.poll(5, TimeUnit.SECONDS);
        customerEvents.poll(5, TimeUnit.SECONDS);
        kitchen.advanceOrder(order.getId(), OrderStatus.READY);
        kitchenEvents.poll(5, TimeUnit.SECONDS);
        customerEvents.poll(5, TimeUnit.SECONDS);
        kitchen.advanceOrder(order.getId(), OrderStatus.SERVED);
        kitchenEvents.poll(5, TimeUnit.SECONDS);
        customerEvents.poll(5, TimeUnit.SECONDS);

        customer.submitFeedback(order.getId(), 5, "Loved it");
        Order withFeedback = customerEvents.poll(5, TimeUnit.SECONDS);
        assertNotNull(withFeedback, "the customer never got their own feedback confirmed back");
        assertTrue(withFeedback.hasFeedback());
        assertEquals(5, withFeedback.getRatingStars());
        assertEquals("Loved it", withFeedback.getFeedbackComment());

        kitchen.close();
        customer.close();
    }

    @Test
    @Timeout(10)
    void cancellingAPlacedOrderRemovesItFromBothTheKitchenAndTheCustomer() throws Exception {
        int tableNumber = 15;
        BlockingQueue<Order> kitchenEvents = new LinkedBlockingQueue<>();
        BlockingQueue<Order> customerEvents = new LinkedBlockingQueue<>();
        BlockingQueue<String> kitchenCancellations = new LinkedBlockingQueue<>();
        BlockingQueue<String> customerCancellations = new LinkedBlockingQueue<>();

        ServerConnection kitchen = ServerConnection.connectAsKitchen(HOST, TEST_PORT);
        kitchen.setOnOrderCreated(kitchenEvents::add);
        kitchen.setOnStatusChanged(kitchenEvents::add);
        kitchen.setOnOrderCancelled(kitchenCancellations::add);

        ServerConnection customer = ServerConnection.connectAsCustomer(HOST, TEST_PORT, tableNumber);
        customer.setOnStatusChanged(customerEvents::add);
        customer.setOnOrderCancelled(customerCancellations::add);

        MenuItem pilau = MenuCatalog.findById("main-pilau").orElseThrow();
        OrderItem item = new OrderItem(pilau, 1, null, null, List.of(), "");
        customer.placeOrder(new Order(java.util.UUID.randomUUID().toString(), tableNumber,
                List.of(item), OrderStatus.PLACED, java.time.Instant.now()));

        Order order = kitchenEvents.poll(5, TimeUnit.SECONDS);
        assertNotNull(order);
        customerEvents.poll(5, TimeUnit.SECONDS);

        customer.cancelOrder(order.getId());

        assertEquals(order.getId(), kitchenCancellations.poll(5, TimeUnit.SECONDS));
        assertEquals(order.getId(), customerCancellations.poll(5, TimeUnit.SECONDS));

        kitchen.close();
        customer.close();
    }

    @Test
    @Timeout(10)
    void cancellingAnOrderAlreadyBeingPreparedIsRejected() throws Exception {
        int tableNumber = 16;
        BlockingQueue<Order> kitchenEvents = new LinkedBlockingQueue<>();
        BlockingQueue<String> kitchenCancellations = new LinkedBlockingQueue<>();

        ServerConnection kitchen = ServerConnection.connectAsKitchen(HOST, TEST_PORT);
        kitchen.setOnOrderCreated(kitchenEvents::add);
        kitchen.setOnStatusChanged(kitchenEvents::add);
        kitchen.setOnOrderCancelled(kitchenCancellations::add);

        ServerConnection customer = ServerConnection.connectAsCustomer(HOST, TEST_PORT, tableNumber);

        MenuItem pilau = MenuCatalog.findById("main-pilau").orElseThrow();
        OrderItem item = new OrderItem(pilau, 1, null, null, List.of(), "");
        customer.placeOrder(new Order(java.util.UUID.randomUUID().toString(), tableNumber,
                List.of(item), OrderStatus.PLACED, java.time.Instant.now()));

        Order order = kitchenEvents.poll(5, TimeUnit.SECONDS);
        assertNotNull(order);

        kitchen.advanceOrder(order.getId(), OrderStatus.PREPARING);
        kitchenEvents.poll(5, TimeUnit.SECONDS);

        customer.cancelOrder(order.getId());
        assertEquals(null, kitchenCancellations.poll(1, TimeUnit.SECONDS),
                "an order already being prepared must not be cancellable");

        kitchen.close();
        customer.close();
    }

    @Test
    @Timeout(10)
    void callingAndClearingAWaitressReachesEveryKitchenDisplay() throws Exception {
        int tableNumber = 13;
        BlockingQueue<Boolean> waitressEvents = new LinkedBlockingQueue<>();

        ServerConnection kitchen = ServerConnection.connectAsKitchen(HOST, TEST_PORT);
        kitchen.setOnWaitressCall((table, active) -> {
            if (table == tableNumber) {
                waitressEvents.add(active);
            }
        });

        ServerConnection customer = ServerConnection.connectAsCustomer(HOST, TEST_PORT, tableNumber);
        customer.callWaitress(tableNumber);

        Boolean firstCall = waitressEvents.poll(5, TimeUnit.SECONDS);
        assertEquals(Boolean.TRUE, firstCall, "kitchen never saw the waitress call activate");

        kitchen.clearWaitressCall(tableNumber);
        Boolean cleared = waitressEvents.poll(5, TimeUnit.SECONDS);
        assertEquals(Boolean.FALSE, cleared, "kitchen never saw the waitress call cleared");

        kitchen.close();
        customer.close();
    }

    @Test
    @Timeout(10)
    void aDisconnectingTableAutomaticallyClearsItsWaitressCall() throws Exception {
        int tableNumber = 14;
        BlockingQueue<Boolean> waitressEvents = new LinkedBlockingQueue<>();

        ServerConnection kitchen = ServerConnection.connectAsKitchen(HOST, TEST_PORT);
        kitchen.setOnWaitressCall((table, active) -> {
            if (table == tableNumber) {
                waitressEvents.add(active);
            }
        });

        ServerConnection customer = ServerConnection.connectAsCustomer(HOST, TEST_PORT, tableNumber);
        customer.callWaitress(tableNumber);
        assertEquals(Boolean.TRUE, waitressEvents.poll(5, TimeUnit.SECONDS));

        customer.close();

        Boolean clearedOnDisconnect = waitressEvents.poll(5, TimeUnit.SECONDS);
        assertEquals(Boolean.FALSE, clearedOnDisconnect,
                "a table's standing waitress call must not outlive its connection");

        kitchen.close();
    }
}
