package server.service;

import server.dao.SesjaLogowaniaDAO;
import server.dao.UzytkownikDAO;
import server.model.Uzytkownik;

public class AuthController {

    private final UzytkownikDAO uzytkownikDAO = new UzytkownikDAO();
    private final SesjaLogowaniaDAO sesjaLogowaniaDAO = new SesjaLogowaniaDAO();

    public AuthResult login(String login, String haslo) {
        if (login == null || login.isBlank() || haslo == null || haslo.isBlank()) {
            return AuthResult.error("Brak loginu lub hasła");
        }

        Uzytkownik u = uzytkownikDAO.findByLoginAndPassword(login.trim(), haslo);
        if (u == null) {
            return AuthResult.error("Błędny login lub hasło");
        }

        String token = sesjaLogowaniaDAO.startSession(u.getId());
        if (token == null) {
            return AuthResult.error("Nie udało się utworzyć sesji");
        }

        return AuthResult.success(token, u);
    }

    public AuthResult logout(String token) {
        if (token == null || token.isBlank()) {
            return AuthResult.error("Brak tokenu");
        }

        sesjaLogowaniaDAO.endSessionByToken(token.trim());
        return AuthResult.ok("BYE");
    }

    public Integer getUserIdFromToken(String token) {
        if (token == null || token.isBlank()) return null;
        return sesjaLogowaniaDAO.findUserIdByToken(token.trim());
    }

    // =========================
    // Wynik operacji auth
    // =========================
    public static class AuthResult {
        public final boolean success;
        public final String message;

        public final String token;      // tylko dla LOGIN
        public final Integer userId;    // tylko dla LOGIN
        public final Integer rolaId;    // tylko dla LOGIN
        public final String imie;       // tylko dla LOGIN
        public final String nazwisko;   // tylko dla LOGIN

        private AuthResult(
                boolean success,
                String message,
                String token,
                Integer userId,
                Integer rolaId,
                String imie,
                String nazwisko
        ) {
            this.success = success;
            this.message = message;
            this.token = token;
            this.userId = userId;
            this.rolaId = rolaId;
            this.imie = imie;
            this.nazwisko = nazwisko;
        }

        public static AuthResult success(String token, Uzytkownik u) {
            return new AuthResult(
                    true,
                    "OK",
                    token,
                    u.getId(),
                    u.getRolaId(),
                    u.getImie(),
                    u.getNaziwsko()
            );
        }

        public static AuthResult error(String msg) {
            return new AuthResult(false, msg, null, null, null, null, null);
        }

        public static AuthResult ok(String msg) {
            return new AuthResult(true, msg, null, null, null, null, null);
        }
    }
}
