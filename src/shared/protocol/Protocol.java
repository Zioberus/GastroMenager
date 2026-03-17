package shared.protocol;

import java.util.Arrays;

public class Protocol {
    public static final String SEP = "\\|";
    public static final String OUT_SEP = "|";

    public static String[] split(String line) {
        if (line == null) return new String[0];
        return line.trim().split(SEP, -1);
    }

    public static String ok(String... parts) {
        return "OK" + (parts.length == 0 ? "" : OUT_SEP + join(parts));
    }

    public static String err(String message) {
        if (message == null) message = "unknown error";
        message = message.replace("\n", " ").replace("\r", " ");
        return "ERR" + OUT_SEP + message;
    }

    private static String join(String[] parts) {
        return String.join(OUT_SEP, Arrays.asList(parts));
    }
}
