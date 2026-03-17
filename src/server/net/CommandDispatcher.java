package server.net;
import shared.protocol.Protocol;
import server.service.AuthService;
import server.service.ShiftService;
import server.service.CloseDayService;
import server.report.ReportService;
import java.math.BigDecimal;
import java.time.LocalDate;
import server.report.TimeReportService;
import server.dao.TimeReportDAO;
import server.security.AuthzService;
import server.security.Role;
import java.util.Collections;
import java.util.List;

import server.service.AttendanceExportService;
import server.dao.UzytkownikDAO;
import server.dao.ProduktDAO;
import server.dao.RuchMagazynowyDAO;
import server.service.MagazynService;

import server.dao.SesjaLogowaniaDAO;
import server.service.FinanceController;
import server.dao.FakturaDAO;


public class CommandDispatcher {
    private final AuthService authService = new AuthService();
    private final ShiftService shiftService = new ShiftService();
    private final CloseDayService closeDayService = new CloseDayService();
    private final ReportService reportService = new ReportService();
    private final TimeReportService timeReportService = new TimeReportService();
    private final AuthzService authz = new AuthzService();
    private final AttendanceExportService attendanceExportService = new AttendanceExportService();
    private final UzytkownikDAO uzytkownikDAO = new UzytkownikDAO();
    private final MagazynService magazynService = new MagazynService();
    private final server.service.UrlopService urlopService = new server.service.UrlopService();
    private final server.service.GrafikService grafikService = new server.service.GrafikService();
    private final FinanceController financeController = new FinanceController();


    public String handle(String line) {
        System.out.println("[DISPATCH] got: " + line);

        try {
            String[] p = Protocol.split(line);
            if (p.length == 0) return Protocol.err("empty command");

            String cmd = p[0]
                    .replace("\uFEFF", "")
                    .replace("\u200B", "")
                    .trim()
                    .toUpperCase();
            System.out.println("[RAW CMD] '" + p[0] + "'");


            return switch (cmd) {
                case "PING" -> Protocol.ok("PONG");

                case "LOGIN" -> {
                    if (p.length < 3) yield Protocol.err("usage: LOGIN|login|haslo");

                    String login = p[1];
                    String haslo = p[2];

                    var res = authService.login(login, haslo);
                    if (res == null) yield Protocol.err("bad credentials");

                    yield Protocol.ok(
                            res.token(),
                            String.valueOf(res.userId()),
                            res.rola(),
                            res.imie(),
                            res.nazwisko()
                    );
                }

                case "LOGOUT" -> {
                    if (p.length < 2) yield Protocol.err("usage: LOGOUT|token");
                    authService.logout(p[1]);
                    yield Protocol.ok("BYE");
                }
                case "SHIFT_START" -> {
                    if (p.length < 2) yield Protocol.err("usage: SHIFT_START|token");

                    String token = p[1].trim();
                    if (token.isBlank()) yield Protocol.err("missing token");

                    String res = shiftService.start(token);
                    if (res == null) yield Protocol.err("invalid session token");

                    yield Protocol.ok(res);
                }
                case "SHIFT_STATUS" -> {
                    if (p.length < 2) yield Protocol.err("usage: SHIFT_STATUS|token");

                    String token = p[1].trim();
                    String res = shiftService.status(token);

                    if (res == null) yield Protocol.err("invalid session token");

                    // res: "CLOSED" albo "OPEN|startMs"
                    if (res.equals("CLOSED")) yield Protocol.ok("SHIFT_CLOSED");
                    String startMs = res.split("\\|", 2)[1];
                    yield Protocol.ok("SHIFT_OPEN", startMs);
                }

                case "SHIFT_END" -> {
                    if (p.length < 2) yield Protocol.err("usage: SHIFT_END|token");

                    String token = p[1].trim();
                    if (token.isBlank()) yield Protocol.err("missing token");

                    String res = shiftService.end(token);
                    if (res == null) yield Protocol.err("invalid session token");

                    yield Protocol.ok(res);
                }
                case "CLOSE_DAY" -> {
                    // CLOSE_DAY|token|YYYY-MM-DD|cash|terminal|obrot|uwagi
                    if (p.length < 6) yield Protocol.err("usage: CLOSE_DAY|token|YYYY-MM-DD|cash|terminal|obrot|uwagi");

                    String token = p[1].trim();
                    String dateStr = p[2].trim();
                    String cashStr = p[3].trim();
                    String termStr = p[4].trim();
                    String obrotStr = p[5].trim();
                    String uwagi = (p.length >= 7) ? p[6] : "";

                    LocalDate date = LocalDate.parse(dateStr);

                    BigDecimal cash = new BigDecimal(cashStr);
                    BigDecimal terminal = new BigDecimal(termStr);
                    BigDecimal obrot = new BigDecimal(obrotStr);

                    CloseDayService.CloseDayResult res = closeDayService.closeDay(token, date, cash, terminal, obrot, uwagi);
                    if (res == null) yield Protocol.err("invalid session token");

                    String reportPath = reportService.appendCloseDayReport(
                            res.userId(),
                            dateStr,
                            cashStr,
                            termStr,
                            obrotStr,
                            res.roznica().toPlainString(),
                            uwagi,
                            res.code()
                    );

                    yield Protocol.ok(res.code(),
                            "roznica=" + res.roznica().toPlainString(),
                            "report=" + (reportPath == null ? "NONE" : reportPath));
                }
                case "MY_SHIFTS" -> {
                    if (p.length < 2) yield Protocol.err("usage: MY_SHIFTS|token|limit");
                    String token = p[1].trim();
                    int limit = (p.length >= 3) ? Integer.parseInt(p[2].trim()) : 20;

                    var rows = timeReportService.myShifts(token, limit);
                    if (rows == null) yield Protocol.err("invalid session token");

                    // OK|COUNT|start;koniec;min;status|start;koniec;min;status|...
                    StringBuilder sb = new StringBuilder("OK|COUNT|").append(rows.size());
                    for (TimeReportDAO.ShiftRow r : rows) {
                        sb.append("|")
                                .append(r.start().replace("|"," "))
                                .append(";")
                                .append(r.koniec().replace("|"," "))
                                .append(";")
                                .append(r.czasMin() == null ? "" : r.czasMin())
                                .append(";")
                                .append(r.status() == null ? "" : r.status());
                    }
                    yield sb.toString();
                }
                case "MY_MONTH" -> {
                    if (p.length < 4) yield Protocol.err("usage: MY_MONTH|token|year|month");
                    String token = p[1].trim();
                    int year = Integer.parseInt(p[2].trim());
                    int month = Integer.parseInt(p[3].trim());

                    Integer mins = timeReportService.myMonthMinutes(token, year, month);
                    if (mins == null) yield Protocol.err("invalid session token");

                    yield Protocol.ok("MINUTES", String.valueOf(mins));
                }
                case "USERS_MONTH" -> {
                    if (p.length < 4) yield Protocol.err("usage: USERS_MONTH|token|year|month|limit");
                    String token = p[1].trim();
                    int year = Integer.parseInt(p[2].trim());
                    int month = Integer.parseInt(p[3].trim());
                    int limit = (p.length >= 5) ? Integer.parseInt(p[4].trim()) : 50;

                    // BEZPIECZEŃSTWO (wymagaj roli min MENADZER)

                    var ctx = authz.require(token, Role.MENADZER);
                    if (ctx == null) yield Protocol.err("invalid session token");
                    if (ctx.forbidden()) yield Protocol.err("FORBIDDEN");

                    var rows = timeReportService.usersMonth(year, month, limit);

                    StringBuilder sb = new StringBuilder("OK|COUNT|").append(rows.size());
                    for (TimeReportDAO.UserMonthRow r : rows) {
                        sb.append("|")
                                .append(r.userId())
                                .append(";")
                                .append(r.login() == null ? "" : r.login().replace("|"," "))
                                .append(";")
                                .append(r.imie() == null ? "" : r.imie().replace("|"," "))
                                .append(";")
                                .append(r.nazwisko() == null ? "" : r.nazwisko().replace("|"," "))
                                .append(";")
                                .append(r.mins());
                    }
                    yield sb.toString();
                }
                case "MY_SHIFTS_MONTH" -> {
                    if (p.length < 4) yield Protocol.err("usage: MY_SHIFTS_MONTH|token|year|month");

                    String token = p[1].trim();
                    int year = Integer.parseInt(p[2].trim());
                    int month = Integer.parseInt(p[3].trim());

                    var rows = timeReportService.myShiftsMonth(token, year, month);
                    if (rows == null) yield Protocol.err("invalid session token");

                    StringBuilder sb = new StringBuilder("OK|COUNT|").append(rows.size());
                    for (TimeReportDAO.ShiftRow r : rows) {
                        sb.append("|")
                                .append((r.start() == null ? "" : r.start()).replace("|", " "))
                                .append(";")
                                .append((r.koniec() == null ? "" : r.koniec()).replace("|", " "))
                                .append(";")
                                .append(r.czasMin() == null ? "" : r.czasMin())
                                .append(";")
                                .append((r.status() == null ? "" : r.status()).replace("|", " "));
                    }
                    yield sb.toString();
                }
                case "EXPORT_ATTENDANCE" -> {
                    // EXPORT_ATTENDANCE|token|userId|year|month
                    if (p.length < 5) yield Protocol.err("usage: EXPORT_ATTENDANCE|token|userId|year|month");

                    String token = p[1].trim();
                    int targetUserId = Integer.parseInt(p[2].trim());
                    int year = Integer.parseInt(p[3].trim());
                    int month = Integer.parseInt(p[4].trim());

                    var ctx = authz.require(token, Role.MENADZER);
                    if (ctx == null) yield Protocol.err("invalid session token");
                    if (ctx.forbidden()) yield Protocol.err("FORBIDDEN");
                    var paths = attendanceExportService.exportAttendance(targetUserId, year, month);

                    if (paths == null) yield Protocol.err("export failed");
                    yield Protocol.ok("EXPORT", "path=" + paths);

                }
                case "EXPORT_ATTENDANCE_ALL" -> {
                    // EXPORT_ATTENDANCE_ALL|token|year|month
                    if (p.length < 4) yield Protocol.err("usage: EXPORT_ATTENDANCE_ALL|token|year|month");

                    String token = p[1].trim();
                    int year = Integer.parseInt(p[2].trim());
                    int month = Integer.parseInt(p[3].trim());

                    var ctx = authz.require(token, Role.MENADZER);
                    if (ctx == null) yield Protocol.err("invalid session token");
                    if (ctx.forbidden()) yield Protocol.err("FORBIDDEN");

                    var res = attendanceExportService.exportAttendanceForAll(year, month);
                    if (!res.ok() || res.dirPath() == null) yield Protocol.err("export failed");

                    yield Protocol.ok("EXPORT_ALL",
                            "count=" + res.count(),
                            "dir=" + res.dirPath());
                }


                case "PRODUCTS_LIST" -> {
                    if (p.length < 2) yield Protocol.err("usage: PRODUCTS_LIST|token");
                    String token = p[1].trim();

                    var ctx = authz.require(token, Role.PRACOWNIK);
                    if (ctx == null) yield Protocol.err("invalid session token");
                    if (ctx.forbidden()) yield Protocol.err("FORBIDDEN");

                    var list = magazynService.produktDAO().listAllWithStock();

                    StringBuilder sb = new StringBuilder("OK|COUNT|").append(list.size());
                    for (var pr : list) {
                        sb.append("|")
                                .append(pr.getId()).append(";")
                                .append(pr.getNazwa().replace("|"," ")).append(";")
                                .append(pr.getJednostka().replace("|"," ")).append(";")
                                .append(pr.getStanAktualny()).append(";")
                                .append(pr.getStanMin()).append(";")
                                .append(pr.getCenaJedn());
                    }
                    yield sb.toString();
                }

                case "STOCK_MOVE" -> {
                    if (p.length < 5) yield Protocol.err("usage: STOCK_MOVE|token|produktId|typ|ilosc|opis");
                    String token = p[1].trim();
                    int produktId = Integer.parseInt(p[2].trim());
                    String typ = p[3].trim().toUpperCase();
                    double ilosc = Double.parseDouble(p[4].trim());
                    String opis = (p.length >= 6) ? p[5] : "";

                    Role required = "ADJ".equals(typ) ? Role.MENADZER : Role.PRACOWNIK;

                    var ctx = authz.require(token, required);
                    if (ctx == null) yield Protocol.err("invalid session token");
                    if (ctx.forbidden()) yield Protocol.err("FORBIDDEN");

                    MagazynService.MoveType t;
                    try { t = MagazynService.MoveType.valueOf(typ); }
                    catch (Exception e) { yield Protocol.err("BAD_TYPE"); }

                    var res = magazynService.moveStock(produktId, t, ilosc, ctx.userId(), opis);
                    if (!res.ok()) yield Protocol.err(res.code());

                    yield Protocol.ok("STOCK", "new=" + res.newStock());
                }

                case "PRODUCT_ADD" -> {
                    if (p.length < 7) yield Protocol.err("usage: PRODUCT_ADD|token|nazwa|jednostka|stawka|stan_min|cena_jedn");
                    String token = p[1].trim();
                    String nazwa = p[2].trim();
                    String jednostka = p[3].trim();
                    double stawka = Double.parseDouble(p[4].trim());
                    double stanMin = Double.parseDouble(p[5].trim());
                    double cenaJedn = Double.parseDouble(p[6].trim());

                    var ctx = authz.require(token, Role.MENADZER);
                    if (ctx == null) yield Protocol.err("invalid session token");
                    if (ctx.forbidden()) yield Protocol.err("FORBIDDEN");

                    Integer newId = magazynService.produktDAO().addProduct(nazwa, jednostka, stawka, stanMin, cenaJedn);
                    if (newId == null) yield Protocol.err("ADD_FAIL");

                    yield Protocol.ok("PRODUCT_ADDED", "id=" + newId);
                }

                case "STOCK_HISTORY" -> {
                    if (p.length < 3) yield Protocol.err("usage: STOCK_HISTORY|token|produktId|limit");
                    String token = p[1].trim();
                    int produktId = Integer.parseInt(p[2].trim());
                    int limit = (p.length >= 4) ? Integer.parseInt(p[3].trim()) : 50;

                    var ctx = authz.require(token, Role.MENADZER);
                    if (ctx == null) yield Protocol.err("invalid session token");
                    if (ctx.forbidden()) yield Protocol.err("FORBIDDEN");

                    var rows = magazynService.ruchDAO().history(produktId, limit);

                    StringBuilder sb = new StringBuilder("OK|COUNT|").append(rows.size());
                    for (var r : rows) {
                        sb.append("|")
                                .append(r.data().replace("|"," ")).append(";")
                                .append(r.userId()).append(";")
                                .append(r.typ()).append(";")
                                .append(r.ilosc()).append(";")
                                .append((r.opis()==null?"":r.opis()).replace("|"," "));
                    }
                    yield sb.toString();
                }
                case "LEAVE_REQUEST" -> {
                    if (p.length < 5) yield Protocol.err("usage: LEAVE_REQUEST|token|od|do|typ");

                    String token = p[1].trim();
                    var ctx = authz.require(token, Role.PRACOWNIK);
                    if (ctx == null) yield Protocol.err("invalid session token");
                    if (ctx.forbidden()) yield Protocol.err("FORBIDDEN");

                    java.time.LocalDate od = java.time.LocalDate.parse(p[2].trim());
                    java.time.LocalDate to = java.time.LocalDate.parse(p[3].trim());
                    String typ = p[4].trim();

                    var res = urlopService.request(ctx.userId(), od, to, typ);
                    if (!res.ok()) yield Protocol.err(res.code());

                    yield Protocol.ok("REQUESTED", "id=" + res.id());
                }
                case "LEAVE_MY" -> {
                    if (p.length < 4) yield Protocol.err("usage: LEAVE_MY|token|year|month");

                    String token = p[1].trim();
                    var ctx = authz.require(token, Role.PRACOWNIK);
                    if (ctx == null) yield Protocol.err("invalid session token");
                    if (ctx.forbidden()) yield Protocol.err("FORBIDDEN");

                    int year = Integer.parseInt(p[2].trim());
                    int month = Integer.parseInt(p[3].trim());

                    var rows = urlopService.myMonth(ctx.userId(), year, month);

                    StringBuilder sb = new StringBuilder("OK|COUNT|").append(rows.size());
                    for (var r : rows) {
                        sb.append("|")
                                .append(r.id()).append(";")
                                .append(r.od()).append(";")
                                .append(r.to()).append(";")
                                .append(r.typ()).append(";")
                                .append(r.status()).append(";")
                                .append(r.rozpatrzonyAt() == null ? "" : r.rozpatrzonyAt().toString()).append(";")
                                .append(r.powodOdrzucenia() == null ? "" : r.powodOdrzucenia().replace("|"," "));
                    }
                    yield sb.toString();
                }
                case "LEAVE_PENDING" -> {
                    if (p.length < 6) yield Protocol.err("usage: LEAVE_PENDING|token|year|month|typ|pracownikId");

                    String token = p[1].trim();
                    var ctx = authz.require(token, Role.MENADZER);
                    if (ctx == null) yield Protocol.err("invalid session token");
                    if (ctx.forbidden()) yield Protocol.err("FORBIDDEN");

                    int year = Integer.parseInt(p[2].trim());
                    int month = Integer.parseInt(p[3].trim());
                    String typ = p[4].trim();
                    int pracownikId = Integer.parseInt(p[5].trim());

                    var rows = urlopService.pendingMonth(year, month, typ, pracownikId);

                    StringBuilder sb = new StringBuilder("OK|COUNT|").append(rows.size());
                    for (var r : rows) {
                        sb.append("|")
                                .append(r.id()).append(";")
                                .append(r.pracownikId()).append(";")
                                .append(r.od()).append(";")
                                .append(r.to()).append(";")
                                .append(r.typ()).append(";")
                                .append(r.status()).append(";")
                                .append(r.utworzonyAt() == null ? "" : r.utworzonyAt().toString());
                    }
                    yield sb.toString();
                }
                case "LEAVE_DECIDE" -> {
                    if (p.length < 5) yield Protocol.err("usage: LEAVE_DECIDE|token|wniosekId|status|powod");

                    String token = p[1].trim();
                    var ctx = authz.require(token, Role.MENADZER);
                    if (ctx == null) yield Protocol.err("invalid session token");
                    if (ctx.forbidden()) yield Protocol.err("FORBIDDEN");

                    int wniosekId = Integer.parseInt(p[2].trim());
                    String status = p[3].trim();
                    String powod = p[4]; // może być puste

                    var res = urlopService.decide(ctx.userId(), wniosekId, status, powod);
                    if (!res.ok()) yield Protocol.err(res.code());

                    yield Protocol.ok("DECIDED", "id=" + wniosekId, "status=" + status.toUpperCase());
                }
                case "SCHEDULE_MY" -> {
                    if (p.length < 4) yield Protocol.err("usage: SCHEDULE_MY|token|rok|miesiac");

                    String token = p[1].trim();
                    var ctx = authz.require(token, Role.PRACOWNIK);
                    if (ctx == null) yield Protocol.err("invalid session token");
                    if (ctx.forbidden()) yield Protocol.err("FORBIDDEN");

                    int rok = Integer.parseInt(p[2].trim());
                    int miesiac = Integer.parseInt(p[3].trim());

                    var rows = grafikService.listUser(rok, miesiac, ctx.userId());

                    StringBuilder sb = new StringBuilder("OK|COUNT|").append(rows.size());
                    for (var r : rows) {
                        sb.append("|")
                                .append(r.dzien()).append(";")
                                .append(r.start() == null ? "" : r.start().toString()).append(";")
                                .append(r.end() == null ? "" : r.end().toString()).append(";")
                                .append(r.uwagi() == null ? "" : r.uwagi().replace("|"," "));
                    }
                    yield sb.toString();
                }
                case "SCHEDULE_USER" -> {
                    if (p.length < 5) yield Protocol.err("usage: SCHEDULE_USER|token|userId|rok|miesiac");

                    String token = p[1].trim();



                    int userId = Integer.parseInt(p[2].trim());
                    int rok = Integer.parseInt(p[3].trim());
                    int miesiac = Integer.parseInt(p[4].trim());

                    var rows = grafikService.listUser(rok, miesiac, userId);

                    StringBuilder sb = new StringBuilder("OK|COUNT|").append(rows.size());
                    for (var r : rows) {
                        sb.append("|")
                                .append(r.dzien()).append(";")
                                .append(r.start() == null ? "" : r.start().toString()).append(";")
                                .append(r.end() == null ? "" : r.end().toString()).append(";")
                                .append(r.uwagi() == null ? "" : r.uwagi().replace("|"," "));
                    }
                    yield sb.toString();
                }
                case "SCHEDULE_SET" -> {
                    if (p.length < 9) yield Protocol.err("usage: SCHEDULE_SET|token|userId|rok|miesiac|dzien|start|end|uwagi");

                    String token = p[1].trim();
                    var ctx = authz.require(token, Role.MENADZER);
                    if (ctx == null) yield Protocol.err("invalid session token");
                    if (ctx.forbidden()) yield Protocol.err("FORBIDDEN");

                    int userId = Integer.parseInt(p[2].trim());
                    int rok = Integer.parseInt(p[3].trim());
                    int miesiac = Integer.parseInt(p[4].trim());
                    int dzien = Integer.parseInt(p[5].trim());
                    String start = p[6].trim();
                    String end = p[7].trim();
                    String uwagi = p[8];

                    var res = grafikService.setDay(rok, miesiac, ctx.userId(), userId, dzien, start, end, uwagi);
                    if (!res.ok()) yield Protocol.err(res.code());

                    yield Protocol.ok("SAVED", "grafikId=" + res.grafikId(), "day=" + dzien);
                }
                case "SCHEDULE_CLEAR" -> {
                    if (p.length < 6) yield Protocol.err("usage: SCHEDULE_CLEAR|token|userId|rok|miesiac|dzien");

                    String token = p[1].trim();
                    var ctx = authz.require(token, Role.MENADZER);
                    if (ctx == null) yield Protocol.err("invalid session token");
                    if (ctx.forbidden()) yield Protocol.err("FORBIDDEN");

                    int userId = Integer.parseInt(p[2].trim());
                    int rok = Integer.parseInt(p[3].trim());
                    int miesiac = Integer.parseInt(p[4].trim());
                    int dzien = Integer.parseInt(p[5].trim());

                    var res = grafikService.clearDay(rok, miesiac, ctx.userId(), userId, dzien);
                    if (!res.ok()) yield Protocol.err(res.code());

                    yield Protocol.ok("CLEARED", "grafikId=" + res.grafikId(), "day=" + dzien);
                }

                case "USERS_LIST" -> {
                    if (p.length < 2) yield Protocol.err("usage: USERS_LIST|token");
                    String token = p[1].trim();

                    var ctx = authz.require(token, Role.MENADZER);
                    if (ctx == null) yield Protocol.err("invalid session token");
                    if (ctx.forbidden()) yield Protocol.err("FORBIDDEN");

                    var users = uzytkownikDAO.listActiveUsersBasic();

                    StringBuilder sb = new StringBuilder("OK|COUNT|").append(users.size());
                    for (var u : users) {
                        sb.append("|")
                                .append(u.id()).append(";")
                                .append((u.rola() == null ? "" : u.rola()).replace("|"," ")).append(";")
                                .append((u.imie() == null ? "" : u.imie()).replace("|"," ")).append(";")
                                .append((u.nazwisko() == null ? "" : u.nazwisko()).replace("|"," "));
                    }
                    yield sb.toString();
                }
                case "SCHEDULE_CREATE" -> {
                    // SCHEDULE_CREATE|token|rok|miesiac
                    if (p.length < 4) yield Protocol.err("usage: SCHEDULE_CREATE|token|rok|miesiac");

                    String token = p[1].trim();
                    int rok = Integer.parseInt(p[2].trim());
                    int miesiac = Integer.parseInt(p[3].trim());

                    var ctx = authz.require(token, Role.MENADZER);
                    if (ctx == null) yield Protocol.err("invalid session token");
                    if (ctx.forbidden()) yield Protocol.err("FORBIDDEN");

                    Integer grafikId = grafikService.ensureGrafik(rok, miesiac, ctx.userId());
                    if (grafikId == null) yield Protocol.err("CREATE_FAIL");

                    yield Protocol.ok("CREATED", "grafikId=" + grafikId);
                }

                case "SCHEDULE_MONTH" -> {
                    // SCHEDULE_MONTH|token|rok|miesiac
                    if (p.length < 4) yield Protocol.err("usage: SCHEDULE_MONTH|token|rok|miesiac");

                    String token = p[1].trim();
                    int rok = Integer.parseInt(p[2].trim());
                    int miesiac = Integer.parseInt(p[3].trim());

                    var ctx = authz.require(token, Role.MENADZER);
                    if (ctx == null) yield Protocol.err("invalid session token");
                    if (ctx.forbidden()) yield Protocol.err("FORBIDDEN");

                    var rows = grafikService.listMonthAll(rok, miesiac, ctx.userId());
                    if (rows == null) yield Protocol.err("LOAD_FAIL");

                    StringBuilder sb = new StringBuilder("OK|COUNT|").append(rows.size());
                    for (var r : rows) {
                        sb.append("|")
                                .append(r.userId()).append(";")
                                .append(r.dzien()).append(";")
                                .append(r.start() == null ? "" : r.start().toString()).append(";")
                                .append(r.end() == null ? "" : r.end().toString()).append(";")
                                .append(r.uwagi() == null ? "" : r.uwagi().replace("|"," "));
                    }
                    yield sb.toString();
                }




                // =========================
                //  FAKTURY / KOSZTY
                // =========================
                case "INVOICE_ADD" -> {
                    // INVOICE_ADD|token|numer|YYYY-MM-DD|kontrahent|netto|vat|brutto
                    if (p.length < 8) yield Protocol.err("usage: INVOICE_ADD|token|numer|YYYY-MM-DD|kontrahent|netto|vat|brutto");

                    String token = p[1].trim();
                    String numer = p[2].trim();
                    LocalDate data = LocalDate.parse(p[3].trim());
                    String kontrahent = p[4].trim();
                    BigDecimal netto = new BigDecimal(p[5].trim());
                    BigDecimal vat = new BigDecimal(p[6].trim());
                    BigDecimal brutto = new BigDecimal(p[7].trim());

                    FakturaDAO.InvoiceData invoiceData = new FakturaDAO.InvoiceData(numer, data, kontrahent, netto, vat, brutto);

                    var res = financeController.addInvoice(token, invoiceData);
                    if (!res.ok()) yield Protocol.err(res.code());
                    yield Protocol.ok("INVOICE_ADDED", "id=" + res.id());
                }

                case "INVOICE_SUM" -> {
                    if (p.length < 4) yield Protocol.err("usage: INVOICE_SUM|token|from|to");

                    String token = p[1].trim();
                    LocalDate from = LocalDate.parse(p[2].trim());
                    LocalDate to = LocalDate.parse(p[3].trim());

                    var res = financeController.getCostSummary(token, from, to);
                    if (!res.ok()) yield Protocol.err(res.code());

                    yield Protocol.ok("SUMA", res.suma().toPlainString());
                }

                case "INVOICE_LIST" -> {
                    if (p.length < 2) yield Protocol.err("usage: INVOICE_LIST|token|[from]|[to]");

                    String token = p[1].trim();

                    // domyślnie: ostatnie 365 dni
                    LocalDate to = LocalDate.now();
                    LocalDate from = to.minusDays(365);

                    if (p.length >= 4) {
                        // jeśli podano, to użyj
                        String fromS = p[2].trim();
                        String toS = p[3].trim();
                        if (!fromS.isEmpty() && !toS.isEmpty()) {
                            from = LocalDate.parse(fromS);
                            to = LocalDate.parse(toS);
                        }
                    }

                    var rows = financeController.list(token, from, to);


                    if (rows == null) rows = List.of();

                    // Format: OK|COUNT|n|id;numer;data;kontrahent;netto;vat;brutto|...
                    StringBuilder sb = new StringBuilder();
                    sb.append("OK|COUNT|").append(rows.size());

                    for (var r : rows) {
                        sb.append("|")
                                .append(r.id()).append(";")
                                .append(safe(r.numer())).append(";")
                                .append(r.data()).append(";")
                                .append(safe(r.kontrahent())).append(";")
                                .append(r.kwotaNetto()).append(";")
                                .append(r.vat()).append(";")
                                .append(r.kwotaBrutto());
                    }

                    yield sb.toString();
                }


                case "INVOICE_DELETE" -> {
                    if (p.length < 3) yield Protocol.err("usage: INVOICE_DELETE|token|id");

                    String token = p[1].trim();
                    int id = Integer.parseInt(p[2].trim());

                    var res = financeController.delete(token, id);
                    if (!res.ok()) yield Protocol.err(res.code());   // np. FORBIDDEN / NOT_FOUND / DB_ERROR

                    yield Protocol.ok("DELETED", "id=" + id);
                }


                default -> Protocol.err("unknown command: " + cmd);
            };


        } catch (Exception e) {
            return Protocol.err(e.getMessage());
        }
    }


    private static String safe(String s) {
        if (s == null) return "";
        return s.replace("|", " " ).replace(";", " " );
    }

}