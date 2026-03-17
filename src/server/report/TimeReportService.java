package server.report;

import server.dao.SesjaLogowaniaDAO;
import server.dao.TimeReportDAO;

import java.util.List;

public class TimeReportService {

    private final SesjaLogowaniaDAO sesjaDAO = new SesjaLogowaniaDAO();
    private final TimeReportDAO dao = new TimeReportDAO();
    public List<TimeReportDAO.ShiftRow> myShiftsMonth(String token, int year, int month) {
        Integer userId = sesjaDAO.findUserIdByToken(token);
        if (userId == null) return null;
        return dao.listMyShiftsMonth(userId, year, month);
    }

    public List<TimeReportDAO.ShiftRow> myShifts(String token, int limit) {
        Integer userId = sesjaDAO.findUserIdByToken(token);
        if (userId == null) return null;
        return dao.listMyShifts(userId, limit);
    }

    public Integer myMonthMinutes(String token, int year, int month) {
        Integer userId = sesjaDAO.findUserIdByToken(token);
        if (userId == null) return null;
        return dao.sumMinutesMyMonth(userId, year, month);
    }

    public List<TimeReportDAO.UserMonthRow> usersMonth(int year, int month, int limit) {
        return dao.listUsersMonth(year, month, limit);
    }
}
