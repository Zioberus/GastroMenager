package server.dao;

import server.model.Produkt;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class ProduktDAO {

    public List<Produkt> listAllWithStock() {
        String sql = """
            SELECT p.id, p.nazwa, p.jednostka, p.stawka, p.stan_min, p.cena_jedn,
                   COALESCE(m.stan, 0) AS stan
            FROM produkt p
            LEFT JOIN (
                SELECT produkt_id,
                       SUM(CASE
                           WHEN typ='IN'  THEN ilosc
                           WHEN typ='OUT' THEN -ilosc
                           WHEN typ='ADJ' THEN ilosc
                           ELSE 0
                       END) AS stan
                FROM ruch_magazynowy
                GROUP BY produkt_id
            ) m ON m.produkt_id = p.id
            ORDER BY p.nazwa
        """;

        List<Produkt> out = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Produkt p = new Produkt();
                p.setId(rs.getInt("id"));
                p.setNazwa(rs.getString("nazwa"));
                p.setJednostka(rs.getString("jednostka"));
                p.setStawka(rs.getDouble("stawka"));
                p.setStanMin(rs.getDouble("stan_min"));
                p.setCenaJedn(rs.getDouble("cena_jedn"));
                p.setStanAktualny(rs.getDouble("stan"));
                out.add(p);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return out;
    }

    public Double getStock(int produktId) {
        String sql = """
            SELECT COALESCE(SUM(CASE
                WHEN typ='IN'  THEN ilosc
                WHEN typ='OUT' THEN -ilosc
                WHEN typ='ADJ' THEN ilosc
                ELSE 0
            END), 0) AS stan
            FROM ruch_magazynowy
            WHERE produkt_id = ?
        """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, produktId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getDouble("stan");
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    /** Zwraca ID nowego produktu. */
    public Integer addProduct(String nazwa, String jednostka, double stawka, double stanMin, double cenaJedn) {
        String sql = """
            INSERT INTO produkt (nazwa, jednostka, stawka, stan_min, cena_jedn)
            VALUES (?, ?, ?, ?, ?)
        """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, nazwa);
            ps.setString(2, jednostka);
            ps.setDouble(3, stawka);
            ps.setDouble(4, stanMin);
            ps.setDouble(5, cenaJedn);

            int n = ps.executeUpdate();
            if (n != 1) return null;

            ResultSet keys = ps.getGeneratedKeys();
            if (keys.next()) return keys.getInt(1);

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }
}
