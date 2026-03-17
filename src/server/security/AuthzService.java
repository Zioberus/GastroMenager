package server.security;

import server.dao.SesjaLogowaniaDAO;
import server.dao.UzytkownikDAO;

public class AuthzService {

    private final SesjaLogowaniaDAO sesjaDAO = new SesjaLogowaniaDAO();
    private final UzytkownikDAO userDAO = new UzytkownikDAO();

    public UserContext require(String token, Role minRole) {
        if (token == null || token.isBlank()) return null;

        Integer userId = sesjaDAO.findUserIdByToken(token.trim());
        if (userId == null) return null;

        Integer rolaId = userDAO.findRoleIdByUserId(userId);
        if (rolaId == null) return null;

        Role role = Role.fromRolaId(rolaId);

        if (!role.atLeast(minRole)) {
            return UserContext.forbidden(userId, rolaId);
        }
        return UserContext.ok(userId, rolaId);
    }

    public record UserContext(boolean ok, boolean forbidden, int userId, int rolaId) {
        public static UserContext ok(int userId, int rolaId) {
            return new UserContext(true, false, userId, rolaId);
        }
        public static UserContext forbidden(int userId, int rolaId) {
            return new UserContext(false, true, userId, rolaId);
        }
    }
}
