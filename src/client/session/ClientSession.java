package client.session;

public class ClientSession {
    private String token;
    private int userId;
    private int rolaId;
    private String imie;
    private String nazwisko;

    public boolean isLoggedIn() {
        return token != null && !token.isBlank();
    }

    public void clear() {
        token = null;
        userId = 0;
        rolaId = 0;
        imie = null;
        nazwisko = null;
    }

    public String getToken() { return token; }
    public int getUserId() { return userId; }
    public int getRolaId() { return rolaId; }
    public String getImie() { return imie; }
    public String getNazwisko() { return nazwisko; }

    public void setFromLoginResponse(String token, int userId, int rolaId, String imie, String nazwisko) {
        this.token = token;
        this.userId = userId;
        this.rolaId = rolaId;
        this.imie = imie;
        this.nazwisko = nazwisko;
    }
}
