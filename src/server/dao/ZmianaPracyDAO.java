package server.dao;

import java.sql.*;

public class ZmianaPracyDAO {

    public Long findOpenShiftStartMs(int userId) {
        String sql = """
            SELECT (UNIX_TIMESTAMP(start) * 1000) AS start_ms
            FROM zmiana_pracy
            WHERE uzytkownik_id = ? AND koniec IS NULL AND status = 'OTWARTA'
            ORDER BY start DESC
            LIMIT 1
        """;
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return rs.getLong("start_ms");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    /** Start tylko jeśli NIE MA otwartej zmiany. Zwraca true jeśli wystartował. */
    public boolean startShiftIfNotOpen(int userId) {
        String sql = """
            INSERT INTO zmiana_pracy (uzytkownik_id, start, status)
            SELECT ?, NOW(), 'OTWARTA'
            FROM DUAL
            WHERE NOT EXISTS (
                SELECT 1
                FROM zmiana_pracy
                WHERE uzytkownik_id = ? AND koniec IS NULL AND status = 'OTWARTA'
            )
        """;
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, userId);
            ps.setInt(2, userId);

            int inserted = ps.executeUpdate();
            return inserted > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /** Kończy otwartą zmianę. Zwraca true jeśli faktycznie zamknął. */
    public boolean endShift(int userId) {
        String sql = """
            UPDATE zmiana_pracy
            SET koniec = NOW(),
                status = 'ZAMKNIETA',
                czas_trwania_min = TIMESTAMPDIFF(MINUTE, start, NOW())
            WHERE uzytkownik_id = ? AND koniec IS NULL AND status = 'OTWARTA'
        """;
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, userId);
            int updated = ps.executeUpdate();
            return updated > 0;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
}
