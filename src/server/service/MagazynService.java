package server.service;

import server.dao.ProduktDAO;
import server.dao.RuchMagazynowyDAO;

public class MagazynService {

    private final ProduktDAO produktDAO = new ProduktDAO();
    private final RuchMagazynowyDAO ruchDAO = new RuchMagazynowyDAO();

    public ProduktDAO produktDAO() { return produktDAO; }
    public RuchMagazynowyDAO ruchDAO() { return ruchDAO; }

    public enum MoveType { IN, OUT, ADJ }

    public record MoveResult(boolean ok, String code, double newStock) {}

    public MoveResult moveStock(int produktId, MoveType typ, double ilosc, int actorUserId, String opis) {
        // IN/OUT muszą być dodatnie; ADJ może być +/-
        if (typ == MoveType.ADJ) {
            if (ilosc == 0) return new MoveResult(false, "BAD_AMOUNT", -1);
        } else {
            if (ilosc <= 0) return new MoveResult(false, "BAD_AMOUNT", -1);
        }

        Double current = produktDAO.getStock(produktId);
        if (current == null) return new MoveResult(false, "NO_PRODUCT", -1);

        double delta = switch (typ) {
            case IN -> ilosc;
            case OUT -> -ilosc;
            case ADJ -> ilosc; // +/- korekta
        };

        double newStock = current + delta;
        if (newStock < 0) return new MoveResult(false, "NOT_ENOUGH_STOCK", current);

        boolean inserted = ruchDAO.insertMove(produktId, typ.name(), delta == 0 ? 0 : (typ == MoveType.OUT ? ilosc : ilosc), actorUserId, opis);

        if (!inserted) return new MoveResult(false, "MOVE_LOG_FAIL", current);

        // policz ponownie po zapisie
        Double after = produktDAO.getStock(produktId);
        return new MoveResult(true, "OK", after == null ? newStock : after);
    }
}
