package server.dao;

import java.sql.*;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public class GrafikPozycjaDAO {

    public record Row(
            int dzien,
            LocalTime start,
            LocalTime end,
            String uwagi
    ) {}

    public List<Row> listForUser(int grafikId, int userId) {
        String sql = """
            SELECT dzien, start_time, end_time, uwagi
            FROM grafik_pozycja
            WHERE grafik_id=? AND uzytkownik_id=?
            ORDER BY dzien ASC
        """;

        List<Row> out = new ArrayList<>();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setInt(1, grafikId);
            ps.setInt(2, userId);

            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Time st = rs.getTime("start_time");
                Time en = rs.getTime("end_time");

                out.add(new Row(
                        rs.getInt("dzien"),
                        st == null ? null : st.toLocalTime(),
                        en == null ? null : en.toLocalTime(),
                        rs.getString("uwagi")
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return out;
    }

    /** insert/update jednej pozycji dnia */
    public boolean upsert(int grafikId, int userId, int dzien, LocalTime start, LocalTime end, String uwagi) {
        String sql = """
            INSERT INTO grafik_pozycja (grafik_id, uzytkownik_id, dzien, start_time, end_time, uwagi)
            VALUES (?, ?, ?, ?, ?, ?)
            ON DUPLICATE KEY UPDATE
              start_time=VALUES(start_time),
              end_time=VALUES(end_time),
              uwagi=VALUES(uwagi)
        """;

        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setInt(1, grafikId);
            ps.setInt(2, userId);
            ps.setInt(3, dzien);

            if (start == null) ps.setNull(4, Types.TIME); else ps.setTime(4, Time.valueOf(start));
            if (end == null) ps.setNull(5, Types.TIME); else ps.setTime(5, Time.valueOf(end));

            ps.setString(6, uwagi);

            return ps.executeUpdate() >= 1;

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    public boolean clear(int grafikId, int userId, int dzien) {
        String sql = "DELETE FROM grafik_pozycja WHERE grafik_id=? AND uzytkownik_id=? AND dzien=?";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setInt(1, grafikId);
            ps.setInt(2, userId);
            ps.setInt(3, dzien);

            ps.executeUpdate();
            return true;

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }
    // w server.dao.GrafikPozycjaDAO
    public record MonthRow(int userId, int dzien, LocalTime start, LocalTime end, String uwagi) {}

    public List<MonthRow> listMonthAll(int grafikId) {
        String sql = """
        SELECT uzytkownik_id, dzien, start_time, end_time, uwagi
        FROM grafik_pozycja
        WHERE grafik_id=?
        ORDER BY uzytkownik_id ASC, dzien ASC
    """;

        List<MonthRow> out = new ArrayList<>();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setInt(1, grafikId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Time st = rs.getTime("start_time");
                Time en = rs.getTime("end_time");

                out.add(new MonthRow(
                        rs.getInt("uzytkownik_id"),
                        rs.getInt("dzien"),
                        st == null ? null : st.toLocalTime(),
                        en == null ? null : en.toLocalTime(),
                        rs.getString("uwagi")
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return out;
    }

}
