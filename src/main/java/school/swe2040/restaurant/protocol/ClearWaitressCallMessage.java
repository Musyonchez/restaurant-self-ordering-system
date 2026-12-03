package school.swe2040.restaurant.protocol;

/**
 * Sent by a kitchen display when staff acknowledge and clear a standing
 * "call waitress" request for a table.
 */
public final class ClearWaitressCallMessage implements Message {

    private static final long serialVersionUID = 1L;

    private final int tableNumber;

    public ClearWaitressCallMessage(int tableNumber) {
        this.tableNumber = tableNumber;
    }

    public int getTableNumber() {
        return tableNumber;
    }
}
