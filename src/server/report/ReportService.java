package server.report;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;

public class ReportService {

    private final Path dir = Paths.get("reports");

    public String appendCloseDayReport(int userId,
                                       String date,
                                       String cash,
                                       String terminal,
                                       String obrot,
                                       String roznica,
                                       String uwagi,
                                       String resultCode) {
        try {
            if (!Files.exists(dir)) Files.createDirectories(dir);

            String fileName = "close_day_" + date + "_user" + userId + ".txt";
            Path file = dir.resolve(fileName);

            String safeUwagi = (uwagi == null ? "" : uwagi.replace("\n", " ").replace("\r", " "));

            String line = String.format(
                    "[%s] userId=%d date=%s cash=%s terminal=%s obrot=%s roznica=%s uwagi=%s result=%s%n",
                    LocalDateTime.now(), userId, date, cash, terminal, obrot, roznica, safeUwagi, resultCode
            );

            Files.writeString(file, line, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);

            return file.toAbsolutePath().toString();

        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }
}
