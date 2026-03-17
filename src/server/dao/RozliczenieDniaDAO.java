package server.dao;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;

public class RozliczenieDniaDAO {

    public boolean existsForDate(LocalDate date) {
        String sql = "SELECT 1 FROM rozliczenie_dnia WHERE data = ? LIMIT 1";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setDate(1, Date.valueOf(date));
            return ps.executeQuery().next();

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean insertCloseDay(int userId,
                                  LocalDate date,
                                  BigDecimal cashEnd,
                                  BigDecimal terminal,
                                  BigDecimal obrot,
                                  BigDecimal roznica,
                                  String uwagi) {

        if (existsForDate(date)) return false;

        String sql = """
            INSERT INTO rozliczenie_dnia
            (data, gotowka_koniec, terminal_raport, obrot, roznica, uwagi, zamkniete_at, uzytkownik_id)
            VALUES (?, ?, ?, ?, ?, ?, NOW(), ?)
        """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setDate(1, Date.valueOf(date));
            ps.setBigDecimal(2, cashEnd);
            ps.setBigDecimal(3, terminal);
            ps.setBigDecimal(4, obrot);
            ps.setBigDecimal(5, roznica);
            ps.setString(6, uwagi);
            ps.setInt(7, userId);

            ps.executeUpdate();
            return true;

        } catch (SQLException e) {
            // dodać UNIQUE(data) w przyszłości
            if (e.getErrorCode() == 1062) return false;
            e.printStackTrace();
            return false;
        }
    }
}
