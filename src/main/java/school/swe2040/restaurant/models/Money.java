package school.swe2040.restaurant.models;

import java.text.NumberFormat;
import java.util.Locale;

/**
 * Single place where a price becomes text. Every screen (menu cards, cart,
 * dialogs, order status cards and the kitchen board) calls {@link #format}
 * so the currency symbol and number style can never drift between screens.
 * Prices are whole Kenyan shillings, so no decimals are shown.
 */
public final class Money {

    private Money() {
    }

    /** e.g. 1850 becomes "KSh 1,850". */
    public static String format(double amount) {
        NumberFormat grouping = NumberFormat.getIntegerInstance(Locale.US);
        return "KSh " + grouping.format(Math.round(amount));
    }
}
