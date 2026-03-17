package server.dao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class RuchMagazynowyDAO {

    public record MoveRow(String data, int userId, String typ, double ilosc, String opis) {}

    public boolean insertMove(int produktId, String typ, double ilosc, int userId, String opis) {
        String sql = """
            INSERT INTO ruch_magazynowy (typ, ilosc, opis, produkt_id, uzytkownik_id)
            VALUES (?, ?, ?, ?, ?)
        """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, typ);
            ps.setDouble(2, ilosc);
            ps.setString(3, opis);
            ps.setInt(4, produktId);
            ps.setInt(5, userId);

            return ps.executeUpdate() == 1;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public List<MoveRow> history(int produktId, int limit) {
        String sql = """
            SELECT data, uzytkownik_id, typ, ilosc, opis
            FROM ruch_magazynowy
            WHERE produkt_id = ?
            ORDER BY data DESC
            LIMIT ?
        """;

        List<MoveRow> out = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, produktId);
            ps.setInt(2, limit);

            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Timestamp t = rs.getTimestamp("data");
                out.add(new MoveRow(
                        t == null ? "" : t.toString(),
                        rs.getInt("uzytkownik_id"),
                        rs.getString("typ"),
                        rs.getDouble("ilosc"),
                        rs.getString("opis")
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return out;
    }
}
