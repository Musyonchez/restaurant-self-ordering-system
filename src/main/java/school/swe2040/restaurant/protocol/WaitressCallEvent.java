package school.swe2040.restaurant.protocol;

/**
 * Sent by the server to every connected kitchen display whenever a table's
 * "call waitress" request becomes active or is cleared. {@code active}
 * {@code true} means staff should attend to the table; {@code false} means
 * the request has been cleared (either by staff, or because the table's
 * connection dropped).
 */
public final class WaitressCallEvent implements Message {

    private static final long serialVersionUID = 1L;

    private final int tableNumber;
    private final boolean active;

    public WaitressCallEvent(int tableNumber, boolean active) {
        this.tableNumber = tableNumber;
        this.active = active;
    }

    public int getTableNumber() {
        return tableNumber;
    }

    public boolean isActive() {
        return active;
    }
}
