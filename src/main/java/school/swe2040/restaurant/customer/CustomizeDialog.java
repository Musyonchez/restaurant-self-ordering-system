package school.swe2040.restaurant.customer;

import javafx.geometry.Insets;
import javafx.stage.Modality;
import javafx.stage.Window;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;
import javafx.util.Callback;
import school.swe2040.restaurant.models.MenuItem;
import school.swe2040.restaurant.models.Money;
import school.swe2040.restaurant.models.OrderItem;
import school.swe2040.restaurant.models.Size;
import school.swe2040.restaurant.models.SpiceLevel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Modal dialog for customizing one menu item before it's added to the cart,
 * or for re-customizing one already in the cart. Only shows the fields that
 * actually apply to the item (size, spice level, add-ons), quantity and a
 * free-text note are always available. Size and spice options show a
 * friendlier label (and a chili-pepper icon per spice level) instead of the
 * raw enum name.
 */
public final class CustomizeDialog extends Dialog<OrderItem> {

    /** Opens blank, for adding a new line to the cart. */
    public CustomizeDialog(MenuItem menuItem, Window owner) {
        this(menuItem, owner, null);
    }

    /** Opens pre-filled with {@code existing}'s choices, for changing a line already in the cart. */
    public CustomizeDialog(OrderItem existing, Window owner) {
        this(existing.getMenuItem(), owner, existing);
    }

    private CustomizeDialog(MenuItem menuItem, Window owner, OrderItem existing) {
        // Tie this pop-up to the customer window: it opens centred on it,
        // stays above it only, and blocks only it, instead of floating over
        // whatever other program happens to be on screen.
        if (owner != null) {
            initOwner(owner);
            initModality(Modality.WINDOW_MODAL);
        }
        setTitle("Customise " + menuItem.getName());
        setHeaderText(menuItem.getName() + "  ·  " + Money.format(menuItem.getBasePrice()));

        VBox content = new VBox(14);
        content.setPadding(new Insets(22));
        content.setPrefWidth(420);
        content.getStyleClass().add("customize-dialog");

        Label description = new Label(menuItem.getDescription());
        description.setWrapText(true);
        content.getChildren().add(description);

        if (!menuItem.getIngredients().isEmpty()) {
            Label ingredientsLine = new Label("Ingredients: " + String.join(", ", menuItem.getIngredients()));
            ingredientsLine.getStyleClass().add("ingredients-line");
            ingredientsLine.setWrapText(true);
            content.getChildren().add(ingredientsLine);
        }

        if (!menuItem.getAllergens().isEmpty()) {
            Label allergensLine = new Label("Allergens: " + String.join(", ", menuItem.getAllergens()));
            allergensLine.getStyleClass().add("allergens-line");
            allergensLine.setWrapText(true);
            content.getChildren().add(allergensLine);
        }

        ComboBox<Size> sizeBox = new ComboBox<>();
        if (menuItem.isSizeCustomizable()) {
            sizeBox.getItems().addAll(Size.values());
            sizeBox.setValue(existing != null && existing.getSize() != null ? existing.getSize() : Size.REGULAR);
            sizeBox.setMaxWidth(Double.MAX_VALUE);
            applySizeCellFactory(sizeBox);
            content.getChildren().addAll(fieldLabel("Size"), sizeBox);
        }

        ComboBox<SpiceLevel> spiceBox = new ComboBox<>();
        if (menuItem.isSpiceCustomizable()) {
            spiceBox.getItems().addAll(SpiceLevel.values());
            spiceBox.setValue(existing != null && existing.getSpiceLevel() != null
                    ? existing.getSpiceLevel() : SpiceLevel.MEDIUM);
            spiceBox.setMaxWidth(Double.MAX_VALUE);
            applySpiceCellFactory(spiceBox);
            content.getChildren().addAll(fieldLabel("Spice Level"), spiceBox);
        }

        List<CheckBox> addOnChecks = new ArrayList<>();
        if (!menuItem.getAvailableAddOns().isEmpty()) {
            content.getChildren().add(fieldLabel("Add-ons  (+"
                    + Money.format(MenuItem.ADD_ON_PRICE) + " each)"));
            VBox addOnsBox = new VBox(8);
            List<String> existingAddOns = existing != null ? existing.getSelectedAddOns() : Collections.emptyList();
            for (String addOn : menuItem.getAvailableAddOns()) {
                CheckBox checkBox = new CheckBox(addOn);
                checkBox.setSelected(existingAddOns.contains(addOn));
                addOnChecks.add(checkBox);
                addOnsBox.getChildren().add(checkBox);
            }
            content.getChildren().add(addOnsBox);
        }

        Spinner<Integer> quantitySpinner = new Spinner<>();
        quantitySpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(
                1, 20, existing != null ? existing.getQuantity() : 1));
        quantitySpinner.setEditable(true);
        quantitySpinner.setMaxWidth(140);
        content.getChildren().addAll(fieldLabel("Quantity"), quantitySpinner);

        TextArea noteArea = new TextArea(existing != null ? existing.getNote() : "");
        noteArea.setPromptText("Special instructions (optional)");
        noteArea.setPrefRowCount(2);
        noteArea.setWrapText(true);
        content.getChildren().addAll(fieldLabel("Note"), noteArea);

        getDialogPane().setContent(content);
        getDialogPane().getStylesheets().add(getClass().getResource("/customer/customer.css").toExternalForm());
        getDialogPane().getStyleClass().add("customize-dialog-pane");
        getDialogPane().setPrefWidth(460);

        ButtonType addButtonType = new ButtonType(existing != null ? "Save Changes" : "Add to Order",
                ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(addButtonType, ButtonType.CANCEL);

        setResultConverter(buttonType -> {
            if (buttonType != addButtonType) {
                return null;
            }
            Size size = menuItem.isSizeCustomizable() ? sizeBox.getValue() : null;
            SpiceLevel spiceLevel = menuItem.isSpiceCustomizable() ? spiceBox.getValue() : null;
            List<String> selectedAddOns = new ArrayList<>();
            for (CheckBox checkBox : addOnChecks) {
                if (checkBox.isSelected()) {
                    selectedAddOns.add(checkBox.getText());
                }
            }
            int quantity = quantitySpinner.getValue();
            return new OrderItem(menuItem, quantity, size, spiceLevel, selectedAddOns, noteArea.getText());
        });
    }

    private static Label fieldLabel(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("field-label");
        return label;
    }

    private static void applySizeCellFactory(ComboBox<Size> sizeBox) {
        Callback<ListView<Size>, ListCell<Size>> factory = listView -> new ListCell<Size>() {
            @Override
            protected void updateItem(Size item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : OrderItemFormatter.sizeLabel(item));
            }
        };
        sizeBox.setCellFactory(factory);
        sizeBox.setButtonCell(factory.call(null));
    }

    private static void applySpiceCellFactory(ComboBox<SpiceLevel> spiceBox) {
        Callback<ListView<SpiceLevel>, ListCell<SpiceLevel>> factory = listView -> new ListCell<SpiceLevel>() {
            @Override
            protected void updateItem(SpiceLevel item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null
                        : OrderItemFormatter.spiceIcon(item) + " " + OrderItemFormatter.spiceLabel(item));
            }
        };
        spiceBox.setCellFactory(factory);
        spiceBox.setButtonCell(factory.call(null));
    }

    /** Convenience wrapper over {@link #showAndWait()} for call sites that just want the result. */
    public Optional<OrderItem> promptForOrderItem() {
        return showAndWait();
    }
}
