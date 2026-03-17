package server.dao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class TimeReportDAO {

    public record ShiftRow(String start, String koniec, Integer czasMin, String status) {}
    public List<ShiftRow> listMyShiftsMonth(int userId, int year, int month) {
        String sql = """
        SELECT start, koniec, czas_trwania_min, status
        FROM zmiana_pracy
        WHERE uzytkownik_id = ?
          AND YEAR(start) = ?
          AND MONTH(start) = ?
        ORDER BY start DESC
    """;

        List<ShiftRow> out = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, userId);
            ps.setInt(2, year);
            ps.setInt(3, month);

            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Timestamp s = rs.getTimestamp("start");
                Timestamp k = rs.getTimestamp("koniec");
                Integer min = (Integer) rs.getObject("czas_trwania_min");
                String st = rs.getString("status");

                out.add(new ShiftRow(
                        s == null ? "" : s.toString(),
                        k == null ? "" : k.toString(),
                        min,
                        st == null ? "" : st
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return out;
    }

    public List<ShiftRow> listMyShifts(int userId, int limit) {
        String sql = """
            SELECT start, koniec, czas_trwania_min, status
            FROM zmiana_pracy
            WHERE uzytkownik_id = ?
            ORDER BY start DESC
            LIMIT ?
        """;
        List<ShiftRow> out = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, userId);
            ps.setInt(2, limit);

            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Timestamp s = rs.getTimestamp("start");
                Timestamp k = rs.getTimestamp("koniec");
                Integer min = (Integer) rs.getObject("czas_trwania_min");
                String st = rs.getString("status");
                out.add(new ShiftRow(
                        s == null ? "" : s.toString(),
                        k == null ? "" : k.toString(),
                        min,
                        st
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return out;
    }

    /** Suma minut w miesiącu dla userId */
    public Integer sumMinutesMyMonth(int userId, int year, int month) {
        String sql = """
            SELECT COALESCE(SUM(czas_trwania_min),0) AS mins
            FROM zmiana_pracy
            WHERE uzytkownik_id = ?
              AND koniec IS NOT NULL
              AND YEAR(start) = ?
              AND MONTH(start) = ?
        """;
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, userId);
            ps.setInt(2, year);
            ps.setInt(3, month);

            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getInt("mins");

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    public record UserMonthRow(int userId, String login, String imie, String nazwisko, int mins) {}

    /** Zestawienie minut wszystkich użytkowników za miesiąc (MENADŻER/ADMIN) */
    public List<UserMonthRow> listUsersMonth(int year, int month, int limit) {
        String sql = """
            SELECT u.id AS user_id, u.login, u.imie, u.naziwsko AS nazwisko,
                   COALESCE(SUM(z.czas_trwania_min),0) AS mins
            FROM uzytkownik u
            LEFT JOIN zmiana_pracy z
              ON z.uzytkownik_id = u.id
             AND z.koniec IS NOT NULL
             AND YEAR(z.start) = ?
             AND MONTH(z.start) = ?
            WHERE u.aktywny = 1
            GROUP BY u.id, u.login, u.imie, u.naziwsko
            ORDER BY mins DESC
            LIMIT ?
        """;

        List<UserMonthRow> out = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, year);
            ps.setInt(2, month);
            ps.setInt(3, limit);

            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                out.add(new UserMonthRow(
                        rs.getInt("user_id"),
                        rs.getString("login"),
                        rs.getString("imie"),
                        rs.getString("nazwisko"),
                        rs.getInt("mins")
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return out;
    }
}
