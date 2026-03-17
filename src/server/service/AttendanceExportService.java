package server.service;

import server.dao.UzytkownikDAO;
import server.dao.ZmianaPracyExportDAO;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.Normalizer;
import java.time.YearMonth;
import java.util.Map;

public class AttendanceExportService {

    private final Path exportDir = Paths.get("exports");
    private final UzytkownikDAO uzytkownikDAO = new UzytkownikDAO();
    private final ZmianaPracyExportDAO zmianaDAO = new ZmianaPracyExportDAO();

    public record ExportPaths(String csvPath, String htmlPath) {}

    /** Generuje CSV (UTF-8 BOM) + HTML (drukowalne) dla jednego pracownika */
    public ExportPaths exportAttendance(int userId, int year, int month) {
        ensureDir();

        String[] imieNazwisko = uzytkownikDAO.findImieNazwiskoById(userId);
        String imie = imieNazwisko.length > 0 ? imieNazwisko[0] : "";
        String nazwisko = imieNazwisko.length > 1 ? imieNazwisko[1] : "";

        String baseName = String.format(
                "Lista_Obecnosci_%04d-%02d_%s_%s_user%d",
                year, month, safePart(imie), safePart(nazwisko), userId
        );

        Path csv = exportDir.resolve(baseName + ".csv");
        Path html = exportDir.resolve(baseName + ".html");

        Map<Integer, Integer> minutesByDay = zmianaDAO.sumMinutesByDay(userId, year, month);
        YearMonth ym = YearMonth.of(year, month);
        int daysInMonth = ym.lengthOfMonth();

        // ===== CSV (Excel/Windows) =====
        String csvText = buildCsv(imie, nazwisko, year, month, daysInMonth, minutesByDay);
        writeUtf8Bom(csv, csvText);

        // ===== HTML (druk) =====
        String htmlText = buildHtml(imie, nazwisko, year, month, daysInMonth, minutesByDay);
        writeUtf8(html, htmlText);

        return new ExportPaths(csv.toAbsolutePath().toString(), html.toAbsolutePath().toString());
    }

    /** Generuje dla wszystkich (aktywni rola 2/3) – zapis do podfolderu i zwraca ścieżkę folderu */
    public ExportAllResult exportAttendanceForAll(int year, int month) {
        ensureDir();

        String folderName = String.format("lista_obecnosci_%04d-%02d", year, month);
        Path dir = exportDir.resolve(folderName);

        try {
            if (!Files.exists(dir)) Files.createDirectories(dir);
        } catch (IOException e) {
            e.printStackTrace();
            return new ExportAllResult(false, 0, null);
        }

        int count = 0;
        for (UzytkownikDAO.UserBasic u : uzytkownikDAO.listActiveUsersBasic()) {
            ExportPaths p = exportAttendanceIntoDir(dir, u.id(), year, month, u.imie(), u.nazwisko());
            if (p != null) count++;
        }

        return new ExportAllResult(true, count, dir.toAbsolutePath().toString());
    }

    public record ExportAllResult(boolean ok, int count, String dirPath) {}

    // ====================== internals ======================

    private ExportPaths exportAttendanceIntoDir(Path dir, int userId, int year, int month, String imie, String nazwisko) {
        Map<Integer, Integer> minutesByDay = zmianaDAO.sumMinutesByDay(userId, year, month);
        YearMonth ym = YearMonth.of(year, month);
        int daysInMonth = ym.lengthOfMonth();

        String baseName = String.format(
                "Lista_Obecnosci_%04d-%02d_%s_%s_user%d",
                year, month, safePart(imie), safePart(nazwisko), userId
        );

        Path csv = dir.resolve(baseName + ".csv");
        Path html = dir.resolve(baseName + ".html");

        String csvText = buildCsv(imie, nazwisko, year, month, daysInMonth, minutesByDay);
        String htmlText = buildHtml(imie, nazwisko, year, month, daysInMonth, minutesByDay);

        try {
            writeUtf8Bom(csv, csvText);
            writeUtf8(html, htmlText);
            return new ExportPaths(csv.toAbsolutePath().toString(), html.toAbsolutePath().toString());
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    private String buildCsv(String imie, String nazwisko, int year, int month, int daysInMonth, Map<Integer, Integer> minutesByDay) {
        StringBuilder sb = new StringBuilder();


        sb.append("Lista Obecności").append("\n");
        sb.append("Pracownik: ").append(nullToEmpty(imie)).append(" ").append(nullToEmpty(nazwisko))
                .append("; Miesiąc: ").append(String.format("%04d-%02d", year, month)).append("\n");
        sb.append("\n");

        // Kolumny
        sb.append("Dzień miesiąca;Ilość godzin;Podpis zleceniobiorcy;Podpis zleceniodawcy\n");

        for (int day = 1; day <= daysInMonth; day++) {
            int mins = minutesByDay.getOrDefault(day, 0);
            sb.append(day).append(";")
                    .append(formatHours(mins)).append(";")
                    .append(";")  // podpis zleceniobiorcy
                    .append("")   // podpis zleceniodawcy
                    .append("\n");
        }
        return sb.toString();
    }

    private String buildHtml(String imie, String nazwisko, int year, int month, int daysInMonth, Map<Integer, Integer> minutesByDay) {
        String title = "Lista Obecności";
        String who = nullToEmpty(imie) + " " + nullToEmpty(nazwisko);
        String ym = String.format("%04d-%02d", year, month);

        StringBuilder sb = new StringBuilder();
        sb.append("""
            <!doctype html>
            <html lang="pl">
            <head>
              <meta charset="UTF-8">
              <meta name="viewport" content="width=device-width, initial-scale=1.0">
              <title>Lista Obecności</title>
              <style>
                body { font-family: Arial, sans-serif; padding: 24px; }
                h1 { margin: 0 0 6px 0; font-size: 20px; }
                .meta { margin-bottom: 14px; font-size: 13px; }
                table { width: 100%; border-collapse: collapse; }
                th, td { border: 1px solid #333; padding: 8px; font-size: 12px; }
                th { background: #f2f2f2; text-align: left; }
                td.num { width: 120px; }
                td.hours { width: 140px; }
                td.sign { height: 28px; }
                @media print {
                  body { padding: 0; }
                }
              </style>
            </head>
            <body>
            """);

        sb.append("<h1>").append(title).append("</h1>\n");
        sb.append("<div class=\"meta\">Pracownik: <b>").append(escapeHtml(who))
                .append("</b> &nbsp; | &nbsp; Miesiąc: <b>").append(ym).append("</b></div>\n");

        sb.append("<table>\n");
        sb.append("<thead><tr>")
                .append("<th>Dzień miesiąca</th>")
                .append("<th>Ilość godzin</th>")
                .append("<th>Podpis zleceniobiorcy</th>")
                .append("<th>Podpis zleceniodawcy</th>")
                .append("</tr></thead>\n");
        sb.append("<tbody>\n");

        for (int day = 1; day <= daysInMonth; day++) {
            int mins = minutesByDay.getOrDefault(day, 0);
            sb.append("<tr>")
                    .append("<td class=\"num\">").append(day).append("</td>")
                    .append("<td class=\"hours\">").append(formatHours(mins)).append("</td>")
                    .append("<td class=\"sign\"></td>")
                    .append("<td class=\"sign\"></td>")
                    .append("</tr>\n");
        }

        sb.append("</tbody>\n</table>\n");
        sb.append("</body></html>\n");
        return sb.toString();
    }

    private void writeUtf8(java.nio.file.Path file, String text) {
        try {
            java.nio.file.Files.writeString(
                    file,
                    text,
                    java.nio.charset.StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE,
                    java.nio.file.StandardOpenOption.TRUNCATE_EXISTING
            );
        } catch (java.io.IOException e) {
            e.printStackTrace();
            throw new RuntimeException(e);
        }
    }

    /** UTF-8 z BOM – Excel na Windows przestaje robić krzaki */
    private void writeUtf8Bom(java.nio.file.Path file, String text) {
        try {
            byte[] bom = new byte[] {(byte)0xEF, (byte)0xBB, (byte)0xBF};
            byte[] content = text.getBytes(java.nio.charset.StandardCharsets.UTF_8);

            byte[] out = new byte[bom.length + content.length];
            System.arraycopy(bom, 0, out, 0, bom.length);
            System.arraycopy(content, 0, out, bom.length, content.length);

            java.nio.file.Files.write(
                    file,
                    out,
                    java.nio.file.StandardOpenOption.CREATE,
                    java.nio.file.StandardOpenOption.TRUNCATE_EXISTING
            );
        } catch (java.io.IOException e) {
            e.printStackTrace();
            throw new RuntimeException(e);
        }
    }


    private void ensureDir() {
        try {
            if (!Files.exists(exportDir)) Files.createDirectories(exportDir);
        } catch (IOException e) {
            throw new RuntimeException("Nie mogę utworzyć folderu exports/", e);
        }
    }

    private String formatHours(int minutes) {
        double h = minutes / 60.0;
        // kropka jako separator w CSV/HTML
        return String.format(java.util.Locale.US, "%.2f", h);
    }

    private String nullToEmpty(String s) { return s == null ? "" : s; }

    private String safePart(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        n = n.replaceAll("[^a-zA-Z0-9_-]+", "_");
        n = n.replaceAll("_+", "_");
        return n.replaceAll("^_|_$", "");
    }

    private String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
