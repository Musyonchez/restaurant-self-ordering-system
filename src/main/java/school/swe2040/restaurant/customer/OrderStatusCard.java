package school.swe2040.restaurant.customer;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import school.swe2040.restaurant.models.Money;
import school.swe2040.restaurant.models.Order;
import school.swe2040.restaurant.models.OrderItem;
import school.swe2040.restaurant.models.OrderStatus;
import school.swe2040.restaurant.models.PrepTimeEstimator;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * A small live-updating card showing one of this table's orders and its
 * current progress through PLACED -> PREPARING -> READY -> SERVED as a
 * real step-by-step progress stepper (connected circles, not just colored
 * text). The ordering screen creates one of these per order id and calls
 * {@link #updateStatus(Order)} whenever a new status event arrives for it.
 *
 * <p>Two extra actions live here, each gated to the one status where it
 * makes sense: an Edit button while the order is still {@code PLACED} (the
 * server is the final authority on this cutoff; this is only the matching
 * UI gate), and a star rating + comment once the order is {@code SERVED}.
 * Like {@link school.swe2040.restaurant.kitchen.OrderCard}, this class only
 * ever acts through the narrow callbacks it's given, never touching the
 * socket itself.
 */
public final class OrderStatusCard extends VBox {

    private final Consumer<Order> onEditRequested;
    private final Consumer<String> onCancelRequested;
    private final BiConsumer<Integer, String> onFeedbackSubmit;

    private final Label statusBadge;
    private final Label etaLabel;
    private final VBox itemsBox = new VBox(3);
    private final Label totalLabel = new Label();
    private final Button editButton = new Button("Edit Order");
    private final Button cancelButton = new Button("Cancel Order");
    private final HBox placedActionsRow = new HBox(8);
    private final VBox feedbackBox = new VBox(8);
    private final VBox feedbackForm = new VBox(8);
    private final List<ToggleButton> starButtons = new ArrayList<>();
    private final TextArea feedbackArea = new TextArea();
    private final Label feedbackThanksLabel = new Label("Thanks for your feedback!");
    private final List<Label> stepCircles = new ArrayList<>();
    private final List<Label> stepLabels = new ArrayList<>();
    private final List<Region> connectors = new ArrayList<>();

    private Order order;
    private int selectedStars = 0;

    public OrderStatusCard(Order order, Consumer<Order> onEditRequested, Consumer<String> onCancelRequested,
                           BiConsumer<Integer, String> onFeedbackSubmit) {
        this.order = order;
        this.onEditRequested = onEditRequested;
        this.onCancelRequested = onCancelRequested;
        this.onFeedbackSubmit = onFeedbackSubmit;

        setSpacing(10);
        setPadding(new Insets(16));
        setPrefWidth(238);
        getStyleClass().add("order-status-card");

        String shortId = order.getId().length() > 6
                ? order.getId().substring(0, 6).toUpperCase()
                : order.getId().toUpperCase();
        Label idLabel = new Label("Order #" + shortId);
        idLabel.getStyleClass().add("order-status-id");

        statusBadge = new Label();
        statusBadge.getStyleClass().add("order-status-badge");

        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);
        HBox headerRow = new HBox(8, idLabel, headerSpacer, statusBadge);
        headerRow.setAlignment(Pos.CENTER_LEFT);

        itemsBox.getStyleClass().add("order-status-items");

        totalLabel.getStyleClass().add("order-status-total");

        etaLabel = new Label();
        etaLabel.getStyleClass().add("order-status-eta");

        editButton.getStyleClass().add("edit-order-button");
        HBox.setHgrow(editButton, Priority.ALWAYS);
        editButton.setMaxWidth(Double.MAX_VALUE);
        editButton.setOnAction(event -> onEditRequested.accept(this.order));

        cancelButton.getStyleClass().add("cancel-order-button");
        HBox.setHgrow(cancelButton, Priority.ALWAYS);
        cancelButton.setMaxWidth(Double.MAX_VALUE);
        cancelButton.setOnAction(event -> confirmCancel());

        placedActionsRow.getChildren().addAll(editButton, cancelButton);

        HBox stepperRow = buildStepperRow();
        VBox feedbackSection = buildFeedbackSection();

        getChildren().addAll(headerRow, itemsBox, totalLabel, etaLabel, stepperRow, placedActionsRow, feedbackSection);
        updateStatus(order);
    }

    private void confirmCancel() {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Cancel Order");
        alert.setHeaderText("Cancel this order?");
        alert.setContentText("This removes it from the kitchen entirely. This cannot be undone.");
        alert.getDialogPane().getStylesheets().add(
                getClass().getResource("/customer/customer.css").toExternalForm());
        if (getScene() != null) {
            alert.initOwner(getScene().getWindow());
        }
        alert.showAndWait().filter(button -> button == ButtonType.OK)
                .ifPresent(button -> onCancelRequested.accept(order.getId()));
    }

    private HBox buildStepperRow() {
        HBox row = new HBox();
        row.getStyleClass().add("stepper-row");
        row.setAlignment(Pos.TOP_CENTER);

        OrderStatus[] steps = OrderStatus.values();
        for (int i = 0; i < steps.length; i++) {
            Label circle = new Label(String.valueOf(i + 1));
            circle.getStyleClass().add("step-circle");

            Label label = new Label(shortStepLabel(steps[i]));
            label.getStyleClass().add("step-label");

            VBox stepCell = new VBox(4, circle, label);
            stepCell.setAlignment(Pos.TOP_CENTER);

            stepCircles.add(circle);
            stepLabels.add(label);
            row.getChildren().add(stepCell);

            if (i < steps.length - 1) {
                Region connector = new Region();
                connector.getStyleClass().add("step-connector");
                HBox.setHgrow(connector, Priority.ALWAYS);
                HBox.setMargin(connector, new Insets(13, -6, 0, -6));
                connectors.add(connector);
                row.getChildren().add(connector);
            }
        }
        return row;
    }

    private VBox buildFeedbackSection() {
        Label prompt = new Label("How was it? Rate your meal:");
        prompt.getStyleClass().add("feedback-prompt");

        HBox starsRow = new HBox(4);
        for (int i = 1; i <= 5; i++) {
            ToggleButton star = new ToggleButton("★");
            star.getStyleClass().add("star-toggle");
            int starValue = i;
            star.setOnAction(event -> selectStars(starValue));
            starButtons.add(star);
            starsRow.getChildren().add(star);
        }

        feedbackArea.setPromptText("Anything you'd like to tell us? (optional)");
        feedbackArea.setPrefRowCount(2);
        feedbackArea.setWrapText(true);

        Button submitButton = new Button("Submit Feedback");
        submitButton.getStyleClass().addAll("primary-button");
        submitButton.setMaxWidth(Double.MAX_VALUE);
        submitButton.setOnAction(event -> {
            if (selectedStars > 0) {
                onFeedbackSubmit.accept(selectedStars, feedbackArea.getText());
            }
        });

        feedbackThanksLabel.getStyleClass().add("feedback-thanks");

        feedbackForm.getChildren().addAll(prompt, starsRow, feedbackArea, submitButton);

        feedbackBox.getStyleClass().add("feedback-section");
        feedbackBox.getChildren().addAll(feedbackForm, feedbackThanksLabel);
        return feedbackBox;
    }

    private void selectStars(int stars) {
        selectedStars = stars;
        for (int i = 0; i < starButtons.size(); i++) {
            starButtons.get(i).setSelected(i < stars);
        }
    }

    /** Refreshes this card to reflect {@code order}'s current status, items and total. */
    public void updateStatus(Order order) {
        this.order = order;

        getStyleClass().removeIf(styleClass -> styleClass.startsWith("status-"));
        getStyleClass().add("status-" + order.getStatus().name().toLowerCase());

        statusBadge.getStyleClass().removeIf(styleClass -> styleClass.startsWith("badge-"));
        statusBadge.getStyleClass().add("badge-" + order.getStatus().name().toLowerCase());
        statusBadge.setText(order.getStatus().displayLabel());

        refreshItems(order);
        totalLabel.setText("Total: " + Money.format(order.getTotal()));
        refreshEta(order);

        int current = order.getStatus().ordinal();
        for (int i = 0; i < stepCircles.size(); i++) {
            Label circle = stepCircles.get(i);
            Label label = stepLabels.get(i);
            circle.getStyleClass().removeAll("step-circle-done", "step-circle-current", "step-circle-upcoming");
            label.getStyleClass().removeAll("step-label-done", "step-label-current", "step-label-upcoming");
            if (i < current) {
                circle.setText("✓");
                circle.getStyleClass().add("step-circle-done");
                label.getStyleClass().add("step-label-done");
            } else if (i == current) {
                circle.setText(String.valueOf(i + 1));
                circle.getStyleClass().add("step-circle-current");
                label.getStyleClass().add("step-label-current");
            } else {
                circle.setText(String.valueOf(i + 1));
                circle.getStyleClass().add("step-circle-upcoming");
                label.getStyleClass().add("step-label-upcoming");
            }
        }
        for (int i = 0; i < connectors.size(); i++) {
            Region connector = connectors.get(i);
            connector.getStyleClass().removeAll("step-connector-done", "step-connector-upcoming");
            connector.getStyleClass().add(i < current ? "step-connector-done" : "step-connector-upcoming");
        }

        boolean isPlaced = order.getStatus() == OrderStatus.PLACED;
        placedActionsRow.setVisible(isPlaced);
        placedActionsRow.setManaged(isPlaced);

        boolean isServed = order.getStatus() == OrderStatus.SERVED;
        boolean showFeedbackForm = isServed && !order.hasFeedback();
        boolean showThanks = isServed && order.hasFeedback();
        feedbackBox.setVisible(isServed);
        feedbackBox.setManaged(isServed);
        feedbackForm.setVisible(showFeedbackForm);
        feedbackForm.setManaged(showFeedbackForm);
        feedbackThanksLabel.setVisible(showThanks);
        feedbackThanksLabel.setManaged(showThanks);
    }

    /** Refreshes the item lines from {@code order}'s current items (changes after an edit). */
    private void refreshItems(Order order) {
        itemsBox.getChildren().clear();
        for (OrderItem item : order.getItems()) {
            Label itemLine = new Label(item.getQuantity() + "x " + item.getMenuItem().getName());
            itemLine.getStyleClass().add("order-status-item-line");
            itemsBox.getChildren().add(itemLine);

            String summary = OrderItemFormatter.customizationSummary(item);
            if (!summary.isEmpty()) {
                Label summaryLine = new Label(summary);
                summaryLine.getStyleClass().add("order-status-item-summary");
                summaryLine.setWrapText(true);
                itemsBox.getChildren().add(summaryLine);
            }
        }
    }

    private void refreshEta(Order order) {
        if (order.getStatus() == OrderStatus.SERVED) {
            etaLabel.setText("Served");
            return;
        }
        long remaining = PrepTimeEstimator.remainingMinutes(order);
        etaLabel.setText(remaining <= 0 ? "Almost ready" : "Est. " + remaining + " min");
    }

    private static String shortStepLabel(OrderStatus status) {
        switch (status) {
            case PLACED:
                return "Placed";
            case PREPARING:
                return "Preparing";
            case READY:
                return "Ready";
            case SERVED:
                return "Served";
            default:
                return status.name();
        }
    }
}
