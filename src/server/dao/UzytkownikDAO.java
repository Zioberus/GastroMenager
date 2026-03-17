package server.dao;

import server.model.Uzytkownik;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class UzytkownikDAO {
    public Integer findRoleIdByUserId(int userId) {
        String sql = "SELECT rola_id FROM uzytkownik WHERE id = ? AND aktywny = 1";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, userId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getInt("rola_id");

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }
    public String[] findImieNazwiskoById(int userId) {
        String sql = "SELECT imie, naziwsko FROM uzytkownik WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, userId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return new String[] {
                        rs.getString("imie"),
                        rs.getString("naziwsko")
                };
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return new String[] {"", ""};
    }
    public record UserBasic(int id, String rola, String imie, String nazwisko) {}

    public java.util.List<UserBasic> listActiveUsersBasic() {
        // rola_id: 1=ADMIN, 2=MENADZER, 3=PRACOWNIK
        // lista dla menadżerów + pracowników (bez admina)
        String sql = """
        SELECT id, imie, naziwsko AS nazwisko, rola_id
        FROM uzytkownik
        WHERE aktywny = 1 AND rola_id IN (2,3)
        ORDER BY naziwsko, imie
    """;

        java.util.List<UserBasic> out = new java.util.ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                int rolaId = rs.getInt("rola_id");
                String rola = switch (rolaId) {
                    case 2 -> "manager";
                    case 3 -> "pracownik";
                    default -> "unknown";
                };

                out.add(new UserBasic(
                        rs.getInt("id"),
                        rola,
                        rs.getString("imie"),
                        rs.getString("nazwisko")
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return out;
    }


    public Uzytkownik findByLoginAndPassword(String login, String haslo) {
        String sql = """
            SELECT id, login, imie, naziwsko, rola_id, aktywny
            FROM uzytkownik
            WHERE login = ? AND haslo = ? AND aktywny = 1
        """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, login);
            ps.setString(2, haslo);

            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                Uzytkownik u = new Uzytkownik();
                u.setId(rs.getInt("id"));
                u.setLogin(rs.getString("login"));
                u.setImie(rs.getString("imie"));
                u.setNaziwsko(rs.getString("naziwsko"));
                u.setRolaId(rs.getInt("rola_id"));
                return u;
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }
}
