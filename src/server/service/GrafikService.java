package server.service;

import server.dao.GrafikDAO;
import server.dao.GrafikPozycjaDAO;

import java.time.LocalTime;
import java.util.List;

public class GrafikService {

    private final GrafikDAO grafikDAO = new GrafikDAO();
    private final GrafikPozycjaDAO pozycjaDAO = new GrafikPozycjaDAO();

    public record Result(boolean ok, String code, Integer grafikId) {}

    public Integer ensureGrafik(int rok, int miesiac, int utworzylId) {
        return grafikDAO.ensure(rok, miesiac, utworzylId);
    }

    public List<GrafikPozycjaDAO.Row> listUser(int rok, int miesiac, int userId) {
        Integer grafikId = grafikDAO.findId(rok, miesiac);
        if (grafikId == null) return List.of();
        return pozycjaDAO.listForUser(grafikId, userId);
    }

    public Result setDay(int rok, int miesiac, int editorId, int userId, int dzien,
                         String startHHmm, String endHHmm, String uwagi) {

        if (dzien < 1 || dzien > 31) return new Result(false, "BAD_DAY", null);

        Integer grafikId = grafikDAO.ensure(rok, miesiac, editorId);
        if (grafikId == null) return new Result(false, "GRAFIK_CREATE_FAIL", null);

        LocalTime st = parseTimeOrNull(startHHmm);
        LocalTime en = parseTimeOrNull(endHHmm);

        // jeśli jedno jest null, to drugie też wymagamy null (żeby nie było połówek)
        if ((st == null) != (en == null)) return new Result(false, "TIME_BOTH_REQUIRED", grafikId);

        boolean ok = pozycjaDAO.upsert(grafikId, userId, dzien, st, en, uwagi);
        if (!ok) return new Result(false, "SET_FAIL", grafikId);

        return new Result(true, "OK", grafikId);
    }

    public Result clearDay(int rok, int miesiac, int editorId, int userId, int dzien) {
        Integer grafikId = grafikDAO.ensure(rok, miesiac, editorId);
        if (grafikId == null) return new Result(false, "GRAFIK_CREATE_FAIL", null);

        boolean ok = pozycjaDAO.clear(grafikId, userId, dzien);
        if (!ok) return new Result(false, "CLEAR_FAIL", grafikId);

        return new Result(true, "OK", grafikId);
    }

    private LocalTime parseTimeOrNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        if (t.isEmpty() || t.equalsIgnoreCase("NULL") || t.equalsIgnoreCase("-")) return null;
        // format HH:mm
        return LocalTime.parse(t);
    }
    public List<server.dao.GrafikPozycjaDAO.MonthRow> listMonthAll(int rok, int miesiac, int utworzylId) {
        Integer grafikId = grafikDAO.ensure(rok, miesiac, utworzylId);
        if (grafikId == null) return null;
        return pozycjaDAO.listMonthAll(grafikId);
    }
}
