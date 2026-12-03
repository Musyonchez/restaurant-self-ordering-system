package school.swe2040.restaurant.models;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Unit tests for order line pricing, including size and add-on adjustments. */
class OrderItemPricingTest {

    private final MenuItem pilau = new MenuItem("main-pilau", "Swahili Beef Pilau", "desc",
            MenuCategory.MAIN, 1900, false, true, Arrays.asList("Extra kachumbari", "Fried egg"));

    @Test
    void basePriceWithNoCustomizationsOrQuantityOne() {
        OrderItem item = new OrderItem(pilau, 1, null, null, Collections.emptyList(), "");
        assertEquals(1900, item.getUnitPrice(), 0.001);
        assertEquals(1900, item.getLineTotal(), 0.001);
    }

    @Test
    void addOnsAddAFlatFeeEach() {
        OrderItem item = new OrderItem(pilau, 1, null, null,
                Arrays.asList("Extra kachumbari", "Fried egg"), "");
        assertEquals(1900 + 2 * MenuItem.ADD_ON_PRICE, item.getUnitPrice(), 0.001);
    }

    @Test
    void quantityMultipliesTheUnitPrice() {
        OrderItem item = new OrderItem(pilau, 3, null, null, Collections.emptyList(), "");
        assertEquals(1900 * 3, item.getLineTotal(), 0.001);
    }

    @Test
    void sizeAdjustsPricePerUnit() {
        MenuItem soup = new MenuItem("starter-onionsoup", "Onion Soup", "desc", MenuCategory.STARTER,
                1200, true, false, Collections.emptyList());
        OrderItem small = new OrderItem(soup, 1, Size.SMALL, null, Collections.emptyList(), "");
        OrderItem large = new OrderItem(soup, 1, Size.LARGE, null, Collections.emptyList(), "");
        assertEquals(1200 + Size.SMALL.getPriceDelta(), small.getUnitPrice(), 0.001);
        assertEquals(1200 + Size.LARGE.getPriceDelta(), large.getUnitPrice(), 0.001);
    }
}

class MoneyFormatTest {
    @org.junit.jupiter.api.Test
    void formatsWholeShillingsWithGrouping() {
        assertEquals("KSh 1,850", Money.format(1850));
        assertEquals("KSh 350", Money.format(350));
        assertEquals("KSh 0", Money.format(0));
    }
}
