package server.service;

import server.dao.UrlopWniosekDAO;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

public class UrlopService {

    private final UrlopWniosekDAO dao = new UrlopWniosekDAO();

    public UrlopWniosekDAO dao() { return dao; }

    public record Result(boolean ok, String code, Integer id) {}

    public Result request(int pracownikId, LocalDate od, LocalDate to, String typ) {
        if (od == null || to == null) return new Result(false, "BAD_DATE", null);
        if (od.isAfter(to)) return new Result(false, "OD_AFTER_DO", null);

        String t = (typ == null ? "" : typ.trim().toUpperCase());
        if (!t.equals("URLOP") && !t.equals("NIEDOSTEPNOSC")) {
            return new Result(false, "BAD_TYPE", null);
        }

        Integer id = dao.createRequest(pracownikId, od, to, t);
        if (id == null) return new Result(false, "CREATE_FAIL", null);
        return new Result(true, "OK", id);
    }

    public List<UrlopWniosekDAO.Row> myMonth(int pracownikId, int year, int month) {
        YearMonth ym = YearMonth.of(year, month);
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();
        return dao.listMy(pracownikId, start, end);
    }

    public List<UrlopWniosekDAO.Row> pendingMonth(int year, int month, String typOrAll, Integer pracownikIdOr0) {
        YearMonth ym = YearMonth.of(year, month);
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();
        String t = (typOrAll == null ? "ALL" : typOrAll.trim().toUpperCase());
        return dao.listPending(start, end, t, pracownikIdOr0);
    }

    public Result decide(int managerId, int wniosekId, String status, String powod) {
        String s = (status == null ? "" : status.trim().toUpperCase());
        if (!s.equals("APPROVED") && !s.equals("REJECTED")) return new Result(false, "BAD_STATUS", null);

        String reason = null;
        if (s.equals("REJECTED")) {
            reason = (powod == null ? "" : powod.trim());
            if (reason.isBlank()) reason = "Brak";
        }

        boolean ok = dao.decide(wniosekId, s, managerId, reason);
        if (!ok) return new Result(false, "DECIDE_FAIL", null);

        return new Result(true, "OK", wniosekId);
    }
}
