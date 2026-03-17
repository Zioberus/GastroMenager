package server.service;

import server.dao.RozliczenieDniaDAO;
import server.dao.SesjaLogowaniaDAO;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

public class CloseDayService {

    private final SesjaLogowaniaDAO sesjaDAO = new SesjaLogowaniaDAO();
    private final RozliczenieDniaDAO rozDAO = new RozliczenieDniaDAO();

    public record CloseDayResult(String code, int userId, BigDecimal roznica) { }

    public CloseDayResult closeDay(String token,
                                   LocalDate date,
                                   BigDecimal cashEnd,
                                   BigDecimal terminal,
                                   BigDecimal obrot,
                                   String uwagi) {

        Integer userId = sesjaDAO.findUserIdByToken(token);
        if (userId == null) return null;

        BigDecimal cash2 = cashEnd.setScale(2, RoundingMode.HALF_UP);
        BigDecimal term2 = terminal.setScale(2, RoundingMode.HALF_UP);
        BigDecimal obrot2 = obrot.setScale(2, RoundingMode.HALF_UP);
        BigDecimal roznica = cash2.add(term2).subtract(obrot2).setScale(2, RoundingMode.HALF_UP);

        boolean inserted = rozDAO.insertCloseDay(userId, date, cash2, term2, obrot2, roznica, uwagi);

        if (!inserted) {
            return new CloseDayResult("DAY_ALREADY_CLOSED", userId, roznica);
        }

        //– tylko info
        if (roznica.abs().compareTo(new BigDecimal("0.01")) > 0) {
            return new CloseDayResult("DAY_CLOSED_WARN", userId, roznica);
        }
        return new CloseDayResult("DAY_CLOSED", userId, roznica);
    }
}
