package server.security;

public enum Role {
    PRACOWNIK(1),
    MENADZER(2),
    ADMIN(3);

    private final int level;

    Role(int level) {
        this.level = level;
    }

    public int level() {
        return level;
    }

    // Twoja baza: 1=ADMIN, 2=MENADZER, 3=PRACOWNIK
    public static Role fromRolaId(int rolaId) {
        return switch (rolaId) {
            case 1 -> ADMIN;
            case 2 -> MENADZER;
            case 3 -> PRACOWNIK;
            default -> PRACOWNIK;
        };
    }

    public boolean atLeast(Role required) {
        return this.level >= required.level;
    }
}
