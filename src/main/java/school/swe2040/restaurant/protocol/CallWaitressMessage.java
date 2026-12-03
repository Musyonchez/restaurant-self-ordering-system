package school.swe2040.restaurant.protocol;

/**
 * Sent by a customer client when the table taps "Call Waitress", asking for
 * staff assistance. The server tracks this as a standing request until a
 * kitchen display clears it with {@link ClearWaitressCallMessage}.
 */
public final class CallWaitressMessage implements Message {

    private static final long serialVersionUID = 1L;

    private final int tableNumber;

    public CallWaitressMessage(int tableNumber) {
        this.tableNumber = tableNumber;
    }

    public int getTableNumber() {
        return tableNumber;
    }
}
