package server.model;

public class Uzytkownik {
    private int id;
    private String login;
    private String imie;
    private String naziwsko;
    private int rolaId;

    public int getId() {
        return id;
    }

    public String getLogin() {
        return login;
    }

    public String getImie() {
        return imie;
    }

    public String getNaziwsko() {
        return naziwsko;
    }

    public int getRolaId() {
        return rolaId;
    }

    public void setId(int id) {
        this.id = id;
    }

    public void setImie(String imie) {
        this.imie = imie;
    }

    public void setLogin(String login) {
        this.login = login;
    }

    public void setNaziwsko(String naziwsko) {
        this.naziwsko = naziwsko;
    }

    public void setRolaId(int rolaId) {
        this.rolaId = rolaId;
    }
}
