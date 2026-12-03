package school.swe2040.restaurant;

/**
 * Connection defaults shared by the server and both clients, so none of
 * them need to be told the port separately in normal use.
 */
public final class NetworkConfig {

    public static final int DEFAULT_PORT = 5050;
    public static final String DEFAULT_HOST = "localhost";

    private NetworkConfig() {
    }

    /**
     * The server host to connect to, so a client can run on a different
     * machine than the server. Defaults to {@link #DEFAULT_HOST} unless the
     * {@code server.host} system property is set (see the runCustomer /
     * runKitchen Gradle tasks, which accept it as {@code -Pserver.host=<ip>}).
     */
    public static String resolveHost() {
        return System.getProperty("server.host", DEFAULT_HOST);
    }
}
