package school.swe2040.restaurant.models;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Miale House's fixed menu (Kenyan cuisine alongside international dishes). This is the single source of truth for menu
 * items: both the customer client and the server use this class, so an item
 * id always means the same name, price and customization options on both
 * ends of the socket connection.
 */
public final class MenuCatalog {

    private static final List<MenuItem> ITEMS = Collections.unmodifiableList(buildMenu());

    private MenuCatalog() {
    }

    public static List<MenuItem> getAllItems() {
        return ITEMS;
    }

    public static List<MenuItem> getItemsByCategory(MenuCategory category) {
        List<MenuItem> result = new ArrayList<>();
        for (MenuItem item : ITEMS) {
            if (item.getCategory() == category) {
                result.add(item);
            }
        }
        return result;
    }

    public static Optional<MenuItem> findById(String id) {
        return ITEMS.stream().filter(item -> item.getId().equals(id)).findFirst();
    }

    /** Shorthand so each menu line below stays on a readable two or three lines. */
    private static void add(List<MenuItem> items, String id, String name, String description,
                            MenuCategory category, double priceKsh, boolean size, boolean spice,
                            List<String> addOns) {
        items.add(new MenuItem(id, name, description, category, priceKsh, size, spice, addOns));
    }

    private static List<MenuItem> buildMenu() {
        List<MenuItem> items = new ArrayList<>();

        // ---------------- Starters ----------------
        add(items, "starter-samosa", "Beef Samosas",
                "Hand-folded pastry filled with spiced minced beef, coriander and green chilli, served with tamarind chutney",
                MenuCategory.STARTER, 950, false, true, Arrays.asList("Extra tamarind chutney", "Kachumbari"));
        add(items, "starter-bhajia", "Mombasa Bhajia",
                "Thin-sliced potato in a spiced chickpea batter, fried crisp, with mint chutney and a tamarind glaze",
                MenuCategory.STARTER, 850, false, true, Collections.singletonList("Extra mint chutney"));
        add(items, "starter-mishkaki", "Mishkaki Skewers",
                "Beef fillet marinated in garlic, ginger and lemon, grilled over charcoal, with kachumbari",
                MenuCategory.STARTER, 1250, false, true, Arrays.asList("Extra skewer", "Pili pili sauce"));
        add(items, "starter-onionsoup", "French Onion Soup",
                "Slow-caramelised onions in a rich beef broth, topped with a toasted baguette and melted Gruyère",
                MenuCategory.STARTER, 1200, true, false, Collections.singletonList("Extra Gruyère"));
        add(items, "starter-burrata", "Burrata with Heirloom Tomato",
                "Creamy burrata, ripe tomatoes, basil oil and aged balsamic, with grilled sourdough",
                MenuCategory.STARTER, 1450, false, false, Collections.singletonList("Extra sourdough"));

        // ---------------- Main courses ----------------
        add(items, "main-fishcurry", "Swahili Coconut Fish Curry",
                "Line-caught white fish simmered in coconut milk with turmeric, tamarind and coastal spices, served with fragrant rice",
                MenuCategory.MAIN, 2400, true, true, Arrays.asList("Extra coconut sauce", "Coconut rice"));
        add(items, "main-kukupaka", "Kuku Paka",
                "Chargrilled chicken in a creamy coconut and tamarind sauce, Mombasa style, served with chapati",
                MenuCategory.MAIN, 2200, true, true, Arrays.asList("Extra chapati", "Extra sauce"));
        add(items, "main-pilau", "Swahili Beef Pilau",
                "Tender beef slow-cooked with rice in pilau masala, cardamom, cloves and cinnamon, finished with fried onions and kachumbari",
                MenuCategory.MAIN, 1900, true, true, Arrays.asList("Extra kachumbari", "Fried egg"));
        add(items, "main-nyamachoma", "Nyama Choma Platter",
                "Slow-grilled goat and beef ribs over charcoal, served with ugali, kachumbari and sukuma wiki",
                MenuCategory.MAIN, 3200, true, true, Arrays.asList("Extra ugali", "Pili pili sauce"));
        add(items, "main-maharagwe", "Chapati with Coconut Bean Stew",
                "Soft layered chapati with maharagwe ya nazi: red kidney beans in a gentle coconut and tomato sauce",
                MenuCategory.MAIN, 1500, false, true, Arrays.asList("Extra chapati", "Avocado"));
        add(items, "main-tilapia", "Whole Fried Tilapia",
                "Lake Victoria tilapia, seasoned and fried crisp, served with ugali and kachumbari",
                MenuCategory.MAIN, 2300, false, true, Arrays.asList("Extra ugali", "Pili pili sauce"));
        add(items, "main-risotto", "Truffle Mushroom Risotto",
                "Arborio rice with wild mushrooms, parmesan and black truffle",
                MenuCategory.MAIN, 2100, true, false, Collections.singletonList("Extra shaved truffle"));
        add(items, "main-salmon", "Herb-Crusted Salmon",
                "Atlantic salmon with a parsley and dill crust, lemon butter sauce, seasonal vegetables",
                MenuCategory.MAIN, 2900, true, false, Arrays.asList("Extra lemon butter sauce", "Asparagus"));
        add(items, "main-tenderloin", "Beef Tenderloin with Red Wine Jus",
                "Grilled beef tenderloin with a red wine reduction, potato gratin and glazed carrots",
                MenuCategory.MAIN, 3800, true, false, Arrays.asList("Extra red wine jus", "Grilled mushrooms"));
        add(items, "main-ravioli", "Handmade Ravioli",
                "Fresh pasta filled with ricotta and spinach, in a sage and brown butter sauce with parmesan",
                MenuCategory.MAIN, 2200, true, false, Arrays.asList("Extra parmesan", "Toasted pine nuts"));
        add(items, "main-lamb", "Rosemary Lamb Rack",
                "Roasted lamb rack with a rosemary crust, minted pea purée and roasted garlic jus",
                MenuCategory.MAIN, 3600, true, false, Collections.singletonList("Extra garlic jus"));

        // ---------------- Sides and accompaniments ----------------
        add(items, "side-ugali", "Ugali", "Firm white maize meal, the traditional accompaniment",
                MenuCategory.SIDE, 350, false, false, Collections.emptyList());
        add(items, "side-sukuma", "Sukuma Wiki", "Collard greens sautéed with onion and tomato",
                MenuCategory.SIDE, 400, false, false, Collections.emptyList());
        add(items, "side-kachumbari", "Kachumbari", "Fresh tomato, red onion, coriander and lime, lightly chilled",
                MenuCategory.SIDE, 350, false, true, Collections.emptyList());
        add(items, "side-coconutrice", "Coconut Rice", "Basmati rice cooked in coconut milk with cardamom",
                MenuCategory.SIDE, 500, false, false, Collections.emptyList());
        add(items, "side-chapati", "Chapati (2 pieces)", "Soft layered flatbread, cooked fresh on the griddle",
                MenuCategory.SIDE, 400, false, false, Collections.emptyList());
        add(items, "side-trufflefries", "Truffle Parmesan Fries", "Thin-cut fries, truffle oil and grated parmesan",
                MenuCategory.SIDE, 650, false, false, Collections.emptyList());

        // ---------------- Desserts ----------------
        add(items, "dessert-mahamri", "Mahamri with Passion Fruit Cream",
                "Cardamom-scented coastal doughnuts with whipped passion fruit cream",
                MenuCategory.DESSERT, 850, false, false, Collections.singletonList("Extra passion fruit cream"));
        add(items, "dessert-pannacotta", "Kenyan Coffee Panna Cotta",
                "Silky panna cotta infused with Kenyan AA coffee, topped with a dark chocolate shard",
                MenuCategory.DESSERT, 900, false, false, Collections.emptyList());
        add(items, "dessert-fondant", "Chocolate Fondant",
                "Warm dark chocolate cake with a molten centre, vanilla bean ice cream",
                MenuCategory.DESSERT, 1000, false, false, Collections.singletonList("Extra scoop of ice cream"));
        add(items, "dessert-brulee", "Crème Brûlée",
                "Classic vanilla custard beneath a caramelised sugar crust",
                MenuCategory.DESSERT, 950, false, false, Collections.emptyList());
        add(items, "dessert-tiramisu", "Tiramisu",
                "Mascarpone cream layered with espresso-soaked sponge and cocoa",
                MenuCategory.DESSERT, 950, false, false, Collections.emptyList());

        // ---------------- Drinks ----------------
        add(items, "drink-chai", "Chai ya Tangawizi",
                "Kenyan milk tea brewed with fresh ginger and a hint of cardamom",
                MenuCategory.DRINK, 450, false, false, Collections.emptyList());
        add(items, "drink-coffee", "Kenyan AA Coffee",
                "Single-origin Kenyan coffee, brewed to order",
                MenuCategory.DRINK, 500, false, false, Arrays.asList("Extra shot", "Oat milk"));
        add(items, "drink-passion", "Fresh Passion Juice",
                "Pressed passion fruit, lightly sweetened, served chilled",
                MenuCategory.DRINK, 600, false, false, Collections.emptyList());
        add(items, "drink-mango", "Fresh Mango Juice",
                "Ripe Kenyan mango, blended smooth and served chilled",
                MenuCategory.DRINK, 600, false, false, Collections.emptyList());
        add(items, "drink-tamarind", "Tamarind and Ginger Cooler",
                "Tamarind, fresh ginger and lime over ice",
                MenuCategory.DRINK, 650, false, false, Collections.emptyList());
        add(items, "drink-sparkling", "Sparkling Water (750ml)", "Bottled sparkling mineral water",
                MenuCategory.DRINK, 500, false, false, Collections.emptyList());
        add(items, "drink-still", "Still Water (750ml)", "Bottled still mineral water",
                MenuCategory.DRINK, 350, false, false, Collections.emptyList());

        return items;
    }
}
