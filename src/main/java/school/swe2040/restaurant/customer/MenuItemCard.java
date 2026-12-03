package school.swe2040.restaurant.customer;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.geometry.Rectangle2D;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import school.swe2040.restaurant.models.MenuItem;
import school.swe2040.restaurant.models.Money;
import school.swe2040.restaurant.models.OrderItem;

import java.util.function.Consumer;

/**
 * A large, touch-friendly tile for one menu item on the browsing screen.
 * Shows the item's name, a short description, small "hint chips" for
 * whichever customizations it actually supports (size, spice, add-ons),
 * and its price, so a customer can judge an item at a glance before
 * tapping in. Tapping the add button opens {@link CustomizeDialog}; if
 * the customer confirms, the resulting {@link OrderItem} is handed to the
 * supplied callback so the ordering screen can add it to the cart.
 */
public final class MenuItemCard extends VBox {

    private static final double IMAGE_HEIGHT = 150;

    public MenuItemCard(MenuItem menuItem, Consumer<OrderItem> onAddToCart) {
        setSpacing(0);
        // At the app's fixed 1280-wide window, the menu area works out to
        // roughly 830-845px, so 250px cards fit three per row.
        setPrefWidth(250);
        setMinHeight(330);
        setMaxWidth(250);
        getStyleClass().add("menu-item-card");

        Label nameLabel = new Label(menuItem.getName());
        nameLabel.getStyleClass().add("menu-item-name");
        nameLabel.setWrapText(true);

        Label descriptionLabel = new Label(menuItem.getDescription());
        descriptionLabel.getStyleClass().add("menu-item-description");
        descriptionLabel.setWrapText(true);

        HBox hintsRow = new HBox(6);
        hintsRow.getStyleClass().add("menu-item-hints");
        if (menuItem.isSizeCustomizable()) {
            hintsRow.getChildren().add(hintChip("Size"));
        }
        if (menuItem.isSpiceCustomizable()) {
            hintsRow.getChildren().add(hintChip("Spice"));
        }
        if (!menuItem.getAvailableAddOns().isEmpty()) {
            hintsRow.getChildren().add(hintChip("Add-ons"));
        }

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        Label priceLabel = new Label(Money.format(menuItem.getBasePrice()));
        priceLabel.getStyleClass().add("menu-item-price");

        Button addButton = new Button("Add to Order");
        addButton.getStyleClass().addAll("primary-button", "touch-button");
        addButton.setMaxWidth(Double.MAX_VALUE);
        addButton.setOnAction(event -> {
            CustomizeDialog dialog = new CustomizeDialog(menuItem, getScene() == null ? null : getScene().getWindow());
            dialog.promptForOrderItem().ifPresent(onAddToCart);
        });

        VBox body = new VBox(8, nameLabel, descriptionLabel);
        if (!menuItem.getAllergens().isEmpty()) {
            Label allergensLabel = new Label("Contains: " + String.join(", ", menuItem.getAllergens()));
            allergensLabel.getStyleClass().add("menu-item-allergens");
            allergensLabel.setWrapText(true);
            body.getChildren().add(allergensLabel);
        }
        body.getChildren().addAll(hintsRow, spacer, priceLabel, addButton);
        body.setPadding(new Insets(14, 16, 16, 16));
        VBox.setVgrow(body, Priority.ALWAYS);

        getChildren().addAll(buildPhoto(menuItem), body);
    }

    /**
     * The dish photograph. Looks for src/main/resources/customer/images/&lt;item id&gt;.jpg
     * (for example starter-samosa.jpg). The file is cropped from the centre to
     * a fixed shape so every card has the same image size. If no photograph
     * has been added yet, a plain palette-coloured block is shown instead, so
     * the menu still lays out correctly and nothing crashes.
     */
    private static StackPane buildPhoto(MenuItem menuItem) {
        StackPane frame = new StackPane();
        frame.setMinHeight(IMAGE_HEIGHT);
        frame.setPrefHeight(IMAGE_HEIGHT);
        frame.setMaxHeight(IMAGE_HEIGHT);
        frame.getStyleClass().add("menu-item-photo");

        java.net.URL url = MenuItemCard.class.getResource("/customer/images/" + menuItem.getId() + ".jpg");
        if (url != null) {
            Image image = new Image(url.toExternalForm(), 500, 0, true, true);
            double targetRatio = 250.0 / IMAGE_HEIGHT;
            double w = image.getWidth();
            double h = image.getHeight();
            ImageView view = new ImageView(image);
            if (w > 0 && h > 0) {
                double cropW = Math.min(w, h * targetRatio);
                double cropH = cropW / targetRatio;
                view.setViewport(new Rectangle2D((w - cropW) / 2, (h - cropH) / 2, cropW, cropH));
            }
            view.setFitWidth(250);
            view.setFitHeight(IMAGE_HEIGHT);
            view.setPreserveRatio(false);
            frame.getChildren().add(view);
        } else {
            Label placeholder = new Label(OrderItemFormatter.categoryName(menuItem.getCategory()).toUpperCase());
            placeholder.getStyleClass().add("menu-item-photo-placeholder");
            frame.getChildren().add(placeholder);
        }
        return frame;
    }

    private static Label hintChip(String text) {
        Label chip = new Label(text);
        chip.getStyleClass().add("hint-chip");
        return chip;
    }
}
