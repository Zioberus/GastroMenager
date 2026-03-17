package server.dao;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class UrlopWniosekDAO {

    public record Row(
            int id,
            LocalDate od,
            LocalDate to,
            String typ,
            String status,
            Timestamp utworzonyAt,
            Timestamp rozpatrzonyAt,
            int pracownikId,
            Integer rozpatrujacyId,
            String powodOdrzucenia
    ) {}

    public Integer createRequest(int pracownikId, LocalDate od, LocalDate to, String typ) {
        String sql = """
            INSERT INTO urlop_wniosek (od, `do`, typ, status, pracownik_id, utworzony_at)
            VALUES (?, ?, ?, 'PENDING', ?, NOW())
        """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setDate(1, Date.valueOf(od));
            ps.setDate(2, Date.valueOf(to));
            ps.setString(3, typ);
            ps.setInt(4, pracownikId);

            int n = ps.executeUpdate();
            if (n != 1) return null;

            ResultSet keys = ps.getGeneratedKeys();
            if (keys.next()) return keys.getInt(1);

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    /** Moje wnioski w zakresie dat (dla filtrowania miesiąca) */
    public List<Row> listMy(int pracownikId, LocalDate rangeStart, LocalDate rangeEnd) {
        String sql = """
            SELECT id, od, `do`, typ, status, utworzony_at, rozpatrzony_at, pracownik_id, rozpatrujacy_id, powod_odrzucenia
            FROM urlop_wniosek
            WHERE pracownik_id = ?
              AND NOT (`do` < ? OR od > ?)   -- zachodzi na zakres
            ORDER BY utworzony_at DESC
        """;

        List<Row> out = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, pracownikId);
            ps.setDate(2, Date.valueOf(rangeStart));
            ps.setDate(3, Date.valueOf(rangeEnd));

            ResultSet rs = ps.executeQuery();
            while (rs.next()) out.add(map(rs));

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return out;
    }

    /** Lista PENDING w zakresie + filtry */
    public List<Row> listPending(LocalDate rangeStart, LocalDate rangeEnd, String typOrNull, Integer pracownikIdOrNull) {
        StringBuilder sql = new StringBuilder("""
            SELECT id, od, `do`, typ, status, utworzony_at, rozpatrzony_at, pracownik_id, rozpatrujacy_id, powod_odrzucenia
            FROM urlop_wniosek
            WHERE status = 'PENDING'
              AND NOT (`do` < ? OR od > ?)
        """);

        if (typOrNull != null && !typOrNull.isBlank() && !"ALL".equalsIgnoreCase(typOrNull)) {
            sql.append(" AND typ = ?");
        }
        if (pracownikIdOrNull != null && pracownikIdOrNull != 0) {
            sql.append(" AND pracownik_id = ?");
        }
        sql.append(" ORDER BY utworzony_at ASC");

        List<Row> out = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            int idx = 1;
            ps.setDate(idx++, Date.valueOf(rangeStart));
            ps.setDate(idx++, Date.valueOf(rangeEnd));

            if (typOrNull != null && !typOrNull.isBlank() && !"ALL".equalsIgnoreCase(typOrNull)) {
                ps.setString(idx++, typOrNull);
            }
            if (pracownikIdOrNull != null && pracownikIdOrNull != 0) {
                ps.setInt(idx++, pracownikIdOrNull);
            }

            ResultSet rs = ps.executeQuery();
            while (rs.next()) out.add(map(rs));

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return out;
    }

    /** APPROVED / REJECTED */
    public boolean decide(int wniosekId, String newStatus, int rozpatrujacyId, String powodOdrzuceniaOrNull) {
        String sql = """
            UPDATE urlop_wniosek
            SET status = ?,
                rozpatrzony_at = NOW(),
                rozpatrujacy_id = ?,
                powod_odrzucenia = ?
            WHERE id = ?
        """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, newStatus);
            ps.setInt(2, rozpatrujacyId);
            ps.setString(3, powodOdrzuceniaOrNull);
            ps.setInt(4, wniosekId);

            return ps.executeUpdate() == 1;

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    private Row map(ResultSet rs) throws SQLException {
        Date d1 = rs.getDate("od");
        Date d2 = rs.getDate("do");

        int pracownikId = rs.getInt("pracownik_id");
        int rozId = rs.getInt("rozpatrujacy_id");
        Integer rozpatrujacyId = rs.wasNull() ? null : rozId;

        return new Row(
                rs.getInt("id"),
                d1 == null ? null : d1.toLocalDate(),
                d2 == null ? null : d2.toLocalDate(),
                rs.getString("typ"),
                rs.getString("status"),
                rs.getTimestamp("utworzony_at"),
                rs.getTimestamp("rozpatrzony_at"),
                pracownikId,
                rozpatrujacyId,
                rs.getString("powod_odrzucenia")
        );
    }
}
