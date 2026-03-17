package server.dao;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class FakturaDAO {

    public record InvoiceData(String numer, LocalDate data, String kontrahent,
                              BigDecimal kwotaNetto, BigDecimal vat, BigDecimal kwotaBrutto) {}

    public record ListRow(int id, String numer, LocalDate data, String kontrahent,
                          BigDecimal kwotaNetto, BigDecimal vat, BigDecimal kwotaBrutto) {}


    private Connection getConnection() throws SQLException {
        // return DB.getConnection();
        return DriverManager.getConnection("jdbc:mysql://localhost:3306/gastromanager", "root", "");
    }

    public Integer create(InvoiceData d) throws SQLException {
        String sql = "INSERT INTO faktura(numer, data, kontrahent, kwota_netto, vat, kwota_brutto) VALUES(?,?,?,?,?,?)";
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, d.numer());
            ps.setDate(2, Date.valueOf(d.data()));
            ps.setString(3, d.kontrahent());
            ps.setBigDecimal(4, d.kwotaNetto());
            ps.setBigDecimal(5, d.vat());
            ps.setBigDecimal(6, d.kwotaBrutto());

            int rows = ps.executeUpdate();
            if (rows <= 0) return null;

            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) return rs.getInt(1);
            }
            return null;
        }
    }

    public boolean update(int id, InvoiceData d) throws SQLException {
        String sql = "UPDATE faktura SET numer=?, data=?, kontrahent=?, kwota_netto=?, vat=?, kwota_brutto=? WHERE id=?";
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setString(1, d.numer());
            ps.setDate(2, Date.valueOf(d.data()));
            ps.setString(3, d.kontrahent());
            ps.setBigDecimal(4, d.kwotaNetto());
            ps.setBigDecimal(5, d.vat());
            ps.setBigDecimal(6, d.kwotaBrutto());
            ps.setInt(7, id);

            return ps.executeUpdate() > 0;
        }
    }

    public boolean delete(int id) throws SQLException {
        String sql = "DELETE FROM faktura WHERE id=?";
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    public List<ListRow> list(LocalDate from, LocalDate to) throws SQLException {
        String sql = """
            SELECT id, numer, data, kontrahent, kwota_netto, vat, kwota_brutto
            FROM faktura
            WHERE data BETWEEN ? AND ?
            ORDER BY data DESC, id DESC
        """;

        List<ListRow> out = new ArrayList<>();
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setDate(1, Date.valueOf(from));
            ps.setDate(2, Date.valueOf(to));

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(new ListRow(
                            rs.getInt("id"),
                            rs.getString("numer"),
                            rs.getDate("data").toLocalDate(),
                            rs.getString("kontrahent"),
                            rs.getBigDecimal("kwota_netto"),
                            rs.getBigDecimal("vat"),
                            rs.getBigDecimal("kwota_brutto")
                    ));
                }
            }
        }
        return out;
    }

    public BigDecimal sumBrutto(LocalDate from, LocalDate to) throws SQLException {
        String sql = "SELECT COALESCE(SUM(kwota_brutto), 0) suma FROM faktura WHERE data BETWEEN ? AND ?";
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setDate(1, Date.valueOf(from));
            ps.setDate(2, Date.valueOf(to));

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getBigDecimal("suma");
                return BigDecimal.ZERO;
            }
        }
    }


    public List<server.service.FinanceController.MonthSumRow> sumByMonth(int year) throws SQLException {
        String sqlAll = """
            SELECT DATE_FORMAT(data, '%Y-%m') ym,
                   COALESCE(SUM(kwota_netto), 0) netto,
                   COALESCE(SUM(kwota_brutto), 0) brutto
            FROM faktura
            GROUP BY ym
            ORDER BY ym DESC
        """;

        String sqlYear = """
            SELECT DATE_FORMAT(data, '%Y-%m') ym,
                   COALESCE(SUM(kwota_netto), 0) netto,
                   COALESCE(SUM(kwota_brutto), 0) brutto
            FROM faktura
            WHERE YEAR(data)=?
            GROUP BY ym
            ORDER BY ym DESC
        """;

        List<server.service.FinanceController.MonthSumRow> out = new ArrayList<>();

        try (Connection c = getConnection();
             PreparedStatement ps = (year <= 0 ? c.prepareStatement(sqlAll) : c.prepareStatement(sqlYear))) {

            if (year > 0) ps.setInt(1, year);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(new server.service.FinanceController.MonthSumRow(
                            rs.getString("ym"),
                            rs.getBigDecimal("netto"),
                            rs.getBigDecimal("brutto")
                    ));
                }
            }
        }

        return out;
    }
}
