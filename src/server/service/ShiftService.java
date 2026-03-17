package server.service;

import server.dao.SesjaLogowaniaDAO;
import server.dao.ZmianaPracyDAO;

public class ShiftService {

    private final SesjaLogowaniaDAO sesjaDAO = new SesjaLogowaniaDAO();
    private final ZmianaPracyDAO zmianaDAO = new ZmianaPracyDAO();

    public String start(String token) {
        Integer userId = sesjaDAO.findUserIdByToken(token);
        if (userId == null) return null;

        boolean started = zmianaDAO.startShiftIfNotOpen(userId);
        return started ? "SHIFT_STARTED" : "SHIFT_ALREADY_OPEN";
    }

    public String end(String token) {
        Integer userId = sesjaDAO.findUserIdByToken(token);
        if (userId == null) return null;

        boolean ended = zmianaDAO.endShift(userId);
        return ended ? "SHIFT_ENDED" : "NO_OPEN_SHIFT";
    }

    /** Zwraca: "OPEN|startMs" albo "CLOSED" */
    public String status(String token) {
        Integer userId = sesjaDAO.findUserIdByToken(token);
        if (userId == null) return null;

        Long startMs = zmianaDAO.findOpenShiftStartMs(userId);
        if (startMs == null) return "CLOSED";
        return "OPEN|" + startMs;
    }
}
