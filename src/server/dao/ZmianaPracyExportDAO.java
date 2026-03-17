package server.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

public class ZmianaPracyExportDAO {

    /**
     * Zwraca mapę: dzień miesiąca (1..31) -> suma minut (czas_trwania_min)
     * liczone po dacie startu zmiany.
     */
    public Map<Integer, Integer> sumMinutesByDay(int userId, int year, int month) {
        String sql = """
            SELECT DAY(start) AS d, COALESCE(SUM(czas_trwania_min), 0) AS mins
            FROM zmiana_pracy
            WHERE uzytkownik_id = ?
              AND koniec IS NOT NULL
              AND YEAR(start) = ?
              AND MONTH(start) = ?
            GROUP BY DAY(start)
            ORDER BY d
        """;

        Map<Integer, Integer> out = new HashMap<>();

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, userId);
            ps.setInt(2, year);
            ps.setInt(3, month);

            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                int day = rs.getInt("d");
                int mins = rs.getInt("mins");
                out.put(day, mins);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return out;
    }
}
