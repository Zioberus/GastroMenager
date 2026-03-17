package server.service;

import server.dao.SesjaLogowaniaDAO;
import server.dao.UzytkownikDAO;
import server.model.Uzytkownik;

public class AuthService {

    private final UzytkownikDAO userDAO = new UzytkownikDAO();
    private final SesjaLogowaniaDAO sesjaDAO = new SesjaLogowaniaDAO();

    public LoginResponse login(String login, String haslo) {
        Uzytkownik u = userDAO.findByLoginAndPassword(login, haslo);
        if (u == null) return null;

        String token = sesjaDAO.startSession(u.getId());
        if (token == null) return null;

        return new LoginResponse(token, u.getId(), String.valueOf(u.getRolaId()), u.getImie(), u.getNaziwsko());
    }

    public void logout(String token) {
        sesjaDAO.endSessionByToken(token);
    }

    public record LoginResponse(String token, int userId, String rola, String imie, String nazwisko) {}
}
