package server.service;

import server.dao.FakturaDAO;
import server.security.AuthzService;
import server.security.Role;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public class FinanceController {

    private final FakturaDAO dao = new FakturaDAO();
    private final AuthzService authz = new AuthzService();

    public record AddResult(boolean ok, String code, Integer id) {}
    public record SumResult(boolean ok, String code, BigDecimal suma) {}
    public record OpResult(boolean ok, String code) {}

    public AddResult addInvoice(String token, FakturaDAO.InvoiceData data) {
        var ctx = authz.require(token, Role.MENADZER); // MENADZER+ (i admin też)
        if (ctx == null) return new AddResult(false, "INVALID_TOKEN", null);
        if (ctx.forbidden()) return new AddResult(false, "FORBIDDEN", null);

        String v = validateInvoice(data);
        if (v != null) return new AddResult(false, v, null);

        try {
            Integer id = dao.create(data);
            return (id != null) ? new AddResult(true, "OK", id) : new AddResult(false, "ADD_FAIL", null);
        } catch (SQLException e) {
            e.printStackTrace();
            return new AddResult(false, "DB_ERROR", null);
        }
    }

    public List<FakturaDAO.ListRow> list(String token, LocalDate from, LocalDate to) {
        var ctx = authz.require(token, Role.MENADZER);
        if (ctx == null || ctx.forbidden()) return List.of();

        if (from == null || to == null || from.isAfter(to)) return List.of();

        try {
            return dao.list(from, to);
        } catch (SQLException e) {
            e.printStackTrace();
            return List.of();
        }
    }

    /** SUMA kosztów = brutto */
    public SumResult getCostSummary(String token, LocalDate from, LocalDate to) {
        var ctx = authz.require(token, Role.MENADZER);
        if (ctx == null) return new SumResult(false, "INVALID_TOKEN", null);
        if (ctx.forbidden()) return new SumResult(false, "FORBIDDEN", null);

        if (from == null || to == null || from.isAfter(to)) return new SumResult(false, "BAD_RANGE", null);

        try {
            BigDecimal suma = dao.sumBrutto(from, to);
            return new SumResult(true, "OK", suma == null ? BigDecimal.ZERO : suma);
        } catch (SQLException e) {
            e.printStackTrace();
            return new SumResult(false, "DB_ERROR", null);
        }
    }

    public OpResult updateInvoice(String token, int id, FakturaDAO.InvoiceData data) {
        var ctx = authz.require(token, Role.MENADZER);
        if (ctx == null) return new OpResult(false, "INVALID_TOKEN");
        if (ctx.forbidden()) return new OpResult(false, "FORBIDDEN");

        if (id <= 0) return new OpResult(false, "BAD_ID");

        String v = validateInvoice(data);
        if (v != null) return new OpResult(false, v);

        try {
            boolean ok = dao.update(id, data);
            return ok ? new OpResult(true, "OK") : new OpResult(false, "NOT_FOUND");
        } catch (SQLException e) {
            e.printStackTrace();
            return new OpResult(false, "DB_ERROR");
        }
    }

    public OpResult delete(String token, int id) {
        var ctx = authz.require(token, Role.MENADZER);
        if (ctx == null) return new OpResult(false, "INVALID_TOKEN");
        if (ctx.forbidden()) return new OpResult(false, "FORBIDDEN");

        if (id <= 0) return new OpResult(false, "BAD_ID");

        try {
            boolean ok = dao.delete(id);
            return ok ? new OpResult(true, "OK") : new OpResult(false, "NOT_FOUND");
        } catch (SQLException e) {
            e.printStackTrace();
            return new OpResult(false, "DB_ERROR");
        }
    }

    /** Sumy miesięczne netto/brutto (do analizy) */
    public record MonthSumRow(String ym, BigDecimal netto, BigDecimal brutto) {}
    public record MonthSumResult(boolean ok, String code, List<MonthSumRow> rows) {}

    public MonthSumResult sumByMonth(String token, int year) {
        var ctx = authz.require(token, Role.MENADZER);
        if (ctx == null) return new MonthSumResult(false, "INVALID_TOKEN", List.of());
        if (ctx.forbidden()) return new MonthSumResult(false, "FORBIDDEN", List.of());

        if (year < 0) year = 0;

        try {
            return new MonthSumResult(true, "OK", dao.sumByMonth(year));
        } catch (SQLException e) {
            e.printStackTrace();
            return new MonthSumResult(false, "DB_ERROR", List.of());
        }
    }

    private static String validateInvoice(FakturaDAO.InvoiceData data) {
        if (data == null) return "BAD_DATA";
        if (data.numer() == null || data.numer().isBlank()) return "NUMER_REQUIRED";
        if (data.data() == null) return "DATE_REQUIRED";
        if (data.kontrahent() == null || data.kontrahent().isBlank()) return "KONTRAHENT_REQUIRED";

        if (data.kwotaNetto() == null || data.kwotaNetto().compareTo(BigDecimal.ZERO) < 0) return "BAD_NETTO";
        if (data.vat() == null || data.vat().compareTo(BigDecimal.ZERO) < 0) return "BAD_VAT";
        if (data.kwotaBrutto() == null || data.kwotaBrutto().compareTo(BigDecimal.ZERO) < 0) return "BAD_BRUTTO";

        return null;
    }
}
