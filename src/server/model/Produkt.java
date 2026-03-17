package server.model;

public class Produkt {
    private int id;
    private String nazwa;
    private String jednostka;
    private double stawka;
    private double stanMin;
    private double cenaJedn;

    // wyliczane z ruchów:
    private double stanAktualny;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getNazwa() { return nazwa; }
    public void setNazwa(String nazwa) { this.nazwa = nazwa; }

    public String getJednostka() { return jednostka; }
    public void setJednostka(String jednostka) { this.jednostka = jednostka; }

    public double getStawka() { return stawka; }
    public void setStawka(double stawka) { this.stawka = stawka; }

    public double getStanMin() { return stanMin; }
    public void setStanMin(double stanMin) { this.stanMin = stanMin; }

    public double getCenaJedn() { return cenaJedn; }
    public void setCenaJedn(double cenaJedn) { this.cenaJedn = cenaJedn; }

    public double getStanAktualny() { return stanAktualny; }
    public void setStanAktualny(double stanAktualny) { this.stanAktualny = stanAktualny; }
}
