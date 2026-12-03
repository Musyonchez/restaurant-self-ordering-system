package school.swe2040.restaurant.customer;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import school.swe2040.restaurant.client.ServerConnection;
import school.swe2040.restaurant.models.MenuCatalog;
import school.swe2040.restaurant.models.MenuCategory;
import school.swe2040.restaurant.models.MenuItem;
import school.swe2040.restaurant.models.Money;
import school.swe2040.restaurant.models.Order;
import school.swe2040.restaurant.models.OrderItem;
import school.swe2040.restaurant.models.OrderStatus;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The main ordering screen: browse the menu, build a cart, place an order,
 * and watch every order this table has placed update its status live. This
 * class is pure UI, it only ever acts through {@link ServerConnection} and
 * only ever reacts to events the connection hands it, never touching the
 * socket itself.
 */
public final class OrderingPane extends BorderPane {

    private final ServerConnection connection;
    private final int tableNumber;
    private final Runnable onLeaveTable;
    private final ObservableList<OrderItem> cartItems = FXCollections.observableArrayList();
    private final Map<String, OrderStatusCard> statusCardsByOrderId = new LinkedHashMap<>();
    private final HBox myOrdersBox = new HBox(12);
    private final Label emptyOrdersHint = new Label("Your placed orders will appear here once submitted.");
    private final Label totalLabel = new Label(Money.format(0));
    private final Label cartCountBadge = new Label("0");
    private final Button placeOrderButton = new Button("Place Order");

    /** Non-null while editing an already-placed order instead of starting a new one. */
    private String editingOrderId;

    public OrderingPane(ServerConnection connection, int tableNumber, Runnable onLeaveTable) {
        this.connection = connection;
        this.tableNumber = tableNumber;
        this.onLeaveTable = onLeaveTable;
        getStyleClass().add("ordering-pane");

        setTop(buildHeader());
        setCenter(withAccent(buildMainArea()));
        setBottom(buildMyOrdersArea());

        connection.setOnStatusChanged(this::onOrderStatusChanged);
        connection.setOnOrderCancelled(this::onOrderCancelled);
        connection.setOnDisconnected(this::onDisconnected);
    }

    private HBox buildHeader() {
        HBox header = new HBox(16);
        header.setPadding(new Insets(16, 24, 16, 24));
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("header-bar");

        Label brandName = new Label("MIALE HOUSE");
        brandName.getStyleClass().add("brand-name");

        Label tableLabel = new Label("Table " + tableNumber);
        tableLabel.getStyleClass().add("header-title");

        HBox tableBadge = new HBox(18, brandName, tableLabel);
        tableBadge.setAlignment(Pos.CENTER_LEFT);
        tableBadge.getStyleClass().add("table-badge");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label hint = new Label("Select a dish to customise it and add it to your order");
        hint.getStyleClass().add("header-hint");

        Button callWaitressButton = new Button("Call Waitress");
        callWaitressButton.getStyleClass().add("secondary-button");
        callWaitressButton.setOnAction(event -> connection.callWaitress(tableNumber));

        Button leaveTableButton = new Button("Leave Table");
        leaveTableButton.getStyleClass().add("secondary-button");
        leaveTableButton.setOnAction(event -> confirmLeaveTable());

        header.getChildren().addAll(tableBadge, spacer, hint, callWaitressButton, leaveTableButton);
        return header;
    }

    private void confirmLeaveTable() {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Leave Table");
        alert.setHeaderText("Leave table " + tableNumber + "?");
        alert.setContentText("This ends your session here. Start a new table number to order again.");
        alert.getDialogPane().getStylesheets().add(
                getClass().getResource("/customer/customer.css").toExternalForm());
        if (getScene() != null) {
            alert.initOwner(getScene().getWindow());
        }
        alert.showAndWait().filter(button -> button == ButtonType.OK).ifPresent(button -> onLeaveTable.run());
    }

    private HBox buildMainArea() {
        HBox mainArea = new HBox(16);
        mainArea.setPadding(new Insets(0, 24, 0, 24));

        TabPane menuTabs = buildMenuTabs();
        HBox.setHgrow(menuTabs, Priority.ALWAYS);

        VBox cartPanel = buildCartPanel();
        cartPanel.setPrefWidth(340);
        cartPanel.setMinWidth(300);

        mainArea.getChildren().addAll(menuTabs, cartPanel);
        return mainArea;
    }

    /** Lays a faint line-art sprig over the bottom corner of the menu area, beside the cart. */
    private StackPane withAccent(HBox mainArea) {
        Pane sprig = Accents.sprig(0.9, 0.45);
        StackPane.setAlignment(sprig, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(sprig, new Insets(0, 380, 8, 0));
        return new StackPane(mainArea, sprig);
    }

    private TabPane buildMenuTabs() {
        TabPane tabPane = new TabPane();
        tabPane.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabPane.getStyleClass().add("menu-tabs");
        for (MenuCategory category : MenuCategory.values()) {
            Tab tab = new Tab(categoryLabel(category));
            tab.setContent(buildCategoryGrid(category));
            tabPane.getTabs().add(tab);
        }
        return tabPane;
    }

    private ScrollPane buildCategoryGrid(MenuCategory category) {
        VBox categoryContent = new VBox(16);
        categoryContent.setPadding(new Insets(20, 16, 20, 16));
        categoryContent.getStyleClass().add("category-content");

        Label heading = new Label(categoryLabel(category));
        heading.getStyleClass().add("category-heading");

        FlowPane grid = new FlowPane();
        grid.setHgap(18);
        grid.setVgap(18);
        for (MenuItem item : MenuCatalog.getItemsByCategory(category)) {
            grid.getChildren().add(new MenuItemCard(item, this::addToCart));
        }

        Region rule = new Region();
        rule.getStyleClass().add("dotted-rule");
        rule.setMinHeight(1);

        categoryContent.getChildren().addAll(heading, rule, grid);

        ScrollPane scrollPane = new ScrollPane(categoryContent);
        scrollPane.setFitToWidth(true);
        scrollPane.getStyleClass().add("menu-scroll");
        return scrollPane;
    }

    private VBox buildCartPanel() {
        VBox panel = new VBox(14);
        panel.setPadding(new Insets(20));
        panel.getStyleClass().add("cart-panel");

        Label cartTitle = new Label("Your Order");
        cartTitle.getStyleClass().add("cart-title");
        Region titleSpacer = new Region();
        HBox.setHgrow(titleSpacer, Priority.ALWAYS);
        cartCountBadge.getStyleClass().add("cart-count-badge");
        HBox titleRow = new HBox(8, cartTitle, titleSpacer, cartCountBadge);
        titleRow.setAlignment(Pos.CENTER_LEFT);

        ListView<OrderItem> cartList = new ListView<>(cartItems);
        cartList.setCellFactory(listView -> new CartItemCell());
        cartList.getStyleClass().add("cart-list");
        cartList.setFocusTraversable(false);
        Label emptyCartLabel = new Label("Your order is empty.\nSelect a dish to add it.");
        emptyCartLabel.setWrapText(true);
        cartList.setPlaceholder(emptyCartLabel);
        VBox.setVgrow(cartList, Priority.ALWAYS);

        cartItems.addListener((javafx.collections.ListChangeListener<OrderItem>) change -> {
            updateTotal();
            cartCountBadge.setText(String.valueOf(cartItems.size()));
        });

        Label totalCaption = new Label("Total");
        totalCaption.getStyleClass().add("cart-total-caption");
        Region totalSpacer = new Region();
        HBox.setHgrow(totalSpacer, Priority.ALWAYS);
        totalLabel.getStyleClass().add("cart-total");
        HBox totalRow = new HBox(totalCaption, totalSpacer, totalLabel);
        totalRow.setAlignment(Pos.CENTER_LEFT);

        placeOrderButton.getStyleClass().addAll("primary-button", "touch-button");
        placeOrderButton.setMaxWidth(Double.MAX_VALUE);
        placeOrderButton.setMinHeight(64);
        placeOrderButton.disableProperty().bind(javafx.beans.binding.Bindings.isEmpty(cartItems));
        placeOrderButton.setOnAction(event -> placeOrder());

        VBox footer = new VBox(12, totalRow, placeOrderButton);
        footer.getStyleClass().add("cart-footer");

        panel.getChildren().addAll(titleRow, cartList, footer);
        return panel;
    }

    private VBox buildMyOrdersArea() {
        VBox area = new VBox(10);
        area.setPadding(new Insets(14, 24, 20, 24));
        area.getStyleClass().add("my-orders-area");

        Label title = new Label("My Orders");
        title.getStyleClass().add("my-orders-title");

        emptyOrdersHint.getStyleClass().add("my-orders-empty-hint");
        myOrdersBox.getChildren().add(emptyOrdersHint);
        myOrdersBox.setPadding(new Insets(4));
        myOrdersBox.setAlignment(Pos.CENTER_LEFT);

        ScrollPane scrollPane = new ScrollPane(myOrdersBox);
        scrollPane.setFitToHeight(true);
        scrollPane.setPrefHeight(220);
        scrollPane.getStyleClass().add("my-orders-scroll");

        area.getChildren().addAll(title, scrollPane);
        return area;
    }

    private void addToCart(OrderItem item) {
        cartItems.add(item);
    }

    private void updateTotal() {
        double total = cartItems.stream().mapToDouble(OrderItem::getLineTotal).sum();
        totalLabel.setText(Money.format(total));
    }

    private void placeOrder() {
        boolean sent = editingOrderId != null
                ? connection.editOrder(editingOrderId, new ArrayList<>(cartItems))
                : connection.placeOrder(new Order(UUID.randomUUID().toString(), tableNumber,
                        new ArrayList<>(cartItems), OrderStatus.PLACED, Instant.now()));
        if (sent) {
            cartItems.clear();
            stopEditing();
        } else {
            // Deliberately not clearing the cart: the order never reached
            // the server, so losing it here would mean the customer thinks
            // they ordered while the kitchen never heard about it at all.
            showPlaceOrderError();
        }
    }

    /**
     * Called when the customer taps "Edit Order" on one of their placed
     * orders (only shown while it's still editable; see
     * {@link OrderStatusCard}). Loads that order's items into the cart so
     * they can be changed, and switches the cart footer into "editing"
     * mode: the same Place Order button now saves changes to this order
     * instead of starting a new one.
     */
    private void startEditing(Order order) {
        editingOrderId = order.getId();
        cartItems.setAll(order.getItems());
        placeOrderButton.setText("Save Changes");
    }

    private void stopEditing() {
        editingOrderId = null;
        placeOrderButton.setText("Place Order");
    }

    private void showPlaceOrderError() {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Order Not Sent");
        alert.setHeaderText("Could not send your order to the kitchen");
        alert.setContentText("Your cart has been kept so nothing is lost. Check the connection and press "
                + "Place Order again once it's restored.");
        alert.getDialogPane().getStylesheets().add(
                getClass().getResource("/customer/customer.css").toExternalForm());
        if (getScene() != null) {
            alert.initOwner(getScene().getWindow());
        }
        alert.showAndWait();
    }

    private void onOrderStatusChanged(Order order) {
        if (order.getTableNumber() != tableNumber) {
            return;
        }
        myOrdersBox.getChildren().remove(emptyOrdersHint);
        OrderStatusCard card = statusCardsByOrderId.get(order.getId());
        if (card == null) {
            String orderId = order.getId();
            card = new OrderStatusCard(order, this::startEditing, connection::cancelOrder,
                    (stars, comment) -> connection.submitFeedback(orderId, stars, comment));
            statusCardsByOrderId.put(order.getId(), card);
            myOrdersBox.getChildren().add(0, card);
        } else {
            card.updateStatus(order);
        }
    }

    private void onOrderCancelled(String orderId) {
        OrderStatusCard card = statusCardsByOrderId.remove(orderId);
        if (card != null) {
            myOrdersBox.getChildren().remove(card);
        }
        if (statusCardsByOrderId.isEmpty() && !myOrdersBox.getChildren().contains(emptyOrdersHint)) {
            myOrdersBox.getChildren().add(emptyOrdersHint);
        }
        // An order being edited when it gets cancelled (e.g. the kitchen
        // raced ahead and this card's Cancel was already stale) should not
        // leave the cart stuck in "Save Changes" mode for a now-gone order.
        if (orderId.equals(editingOrderId)) {
            cartItems.clear();
            stopEditing();
        }
    }

    private void onDisconnected() {
        Label lostLabel = new Label("Connection to the kitchen was lost.");
        lostLabel.getStyleClass().add("connection-lost-label");
        myOrdersBox.getChildren().add(0, lostLabel);
    }

    private static String categoryLabel(MenuCategory category) {
        return OrderItemFormatter.categoryName(category);
    }

    /** Cell renderer for one cart line: quantity, name, customization summary, price and a remove button. */
    private final class CartItemCell extends ListCell<OrderItem> {
        @Override
        protected void updateItem(OrderItem item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setGraphic(null);
                setText(null);
                return;
            }
            Label qtyBadge = new Label(item.getQuantity() + "x");
            qtyBadge.getStyleClass().add("cart-item-qty");

            Label nameLabel = new Label(item.getMenuItem().getName());
            nameLabel.getStyleClass().add("cart-item-name");
            nameLabel.setWrapText(true);
            VBox labels = new VBox(2, nameLabel);

            String summary = OrderItemFormatter.customizationSummary(item);
            if (!summary.isEmpty()) {
                Label summaryLabel = new Label(summary);
                summaryLabel.getStyleClass().add("cart-item-summary");
                summaryLabel.setWrapText(true);
                labels.getChildren().add(summaryLabel);
            }
            HBox.setHgrow(labels, Priority.ALWAYS);

            Label priceLabel = new Label(Money.format(item.getLineTotal()));
            priceLabel.getStyleClass().add("cart-item-price");

            Button editButton = new Button("✎");
            editButton.getStyleClass().add("edit-cart-item-button");
            Tooltip.install(editButton, new Tooltip("Change quantity or customisations"));
            editButton.setOnAction(event -> {
                CustomizeDialog dialog = new CustomizeDialog(item, getScene() == null ? null : getScene().getWindow());
                dialog.promptForOrderItem().ifPresent(updated -> {
                    int index = cartItems.indexOf(item);
                    if (index >= 0) {
                        cartItems.set(index, updated);
                    }
                });
            });

            Button removeButton = new Button("×");
            removeButton.getStyleClass().add("remove-button");
            Tooltip.install(removeButton, new Tooltip("Remove"));
            removeButton.setOnAction(event -> cartItems.remove(item));

            HBox editAndRemoveRow = new HBox(4, editButton, removeButton);
            editAndRemoveRow.setAlignment(Pos.CENTER_RIGHT);

            VBox priceAndRemove = new VBox(6, priceLabel, editAndRemoveRow);
            priceAndRemove.setAlignment(Pos.CENTER_RIGHT);

            HBox row = new HBox(10, qtyBadge, labels, priceAndRemove);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("cart-item-row");

            setText(null);
            setGraphic(row);
        }
    }
}
