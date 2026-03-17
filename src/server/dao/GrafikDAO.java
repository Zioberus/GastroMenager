package server.dao;

import java.sql.*;

public class GrafikDAO {

    /** zwraca grafik.id dla (rok,miesiac) albo null */
    public Integer findId(int rok, int miesiac) {
        String sql = "SELECT id FROM grafik WHERE rok=? AND miesiac=? LIMIT 1";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, rok);
            ps.setInt(2, miesiac);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getInt(1);
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    /** tworzy grafik jeśli nie istnieje; zwraca id */
    public Integer ensure(int rok, int miesiac, int utworzylId) {
        Integer id = findId(rok, miesiac);
        if (id != null) return id;

        String sql = """
            INSERT INTO grafik (rok, miesiac, utworzony_at, utworzyl_id)
            VALUES (?, ?, NOW(), ?)
        """;
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setInt(1, rok);
            ps.setInt(2, miesiac);
            ps.setInt(3, utworzylId);

            int n = ps.executeUpdate();
            if (n != 1) return null;

            ResultSet keys = ps.getGeneratedKeys();
            if (keys.next()) return keys.getInt(1);

        } catch (SQLException e) {
            // jeśli ktoś równolegle stworzył — spróbuj jeszcze raz odczytać
            e.printStackTrace();
            return findId(rok, miesiac);
        }
        return null;
    }
}
