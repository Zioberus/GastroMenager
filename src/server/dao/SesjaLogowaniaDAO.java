package server.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

public class SesjaLogowaniaDAO {

    public String startSession(int userId) {
        String token = UUID.randomUUID().toString();

        String sql = """
            INSERT INTO sesja_logowania (uzytkownik_id, token, login_at)
            VALUES (?, ?, NOW())
        """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, userId);
            ps.setString(2, token);
            ps.executeUpdate();
            return token;

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public void endSessionByToken(String token) {
        String sql = """
            UPDATE sesja_logowania
            SET logout_at = NOW()
            WHERE token = ? AND logout_at IS NULL
        """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, token);
            ps.executeUpdate();

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public Integer findUserIdByToken(String token) {
        String sql = """
            SELECT uzytkownik_id
            FROM sesja_logowania
            WHERE token = ? AND logout_at IS NULL
            LIMIT 1
        """;

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, token);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return rs.getInt("uzytkownik_id");
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }
}
