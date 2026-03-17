package server.model;
import java.math.BigDecimal;
import java.time.LocalDate;

public class Faktura {
    private Integer id;
    private String numer;
    private LocalDate data;
    private String kontrahent;
    private BigDecimal kwotaNetto;
    private BigDecimal vat;         // procent, np. 23.00
    private BigDecimal kwotaBrutto;

    public Faktura(Integer id, String numer, LocalDate data, String kontrahent,
                   BigDecimal kwotaNetto, BigDecimal vat, BigDecimal kwotaBrutto) {
        this.id = id;
        this.numer = numer;
        this.data = data;
        this.kontrahent = kontrahent;
        this.kwotaNetto = kwotaNetto;
        this.vat = vat;
        this.kwotaBrutto = kwotaBrutto;
    }

    public Faktura(String numer, LocalDate data, String kontrahent,
                   BigDecimal kwotaNetto, BigDecimal vat, BigDecimal kwotaBrutto) {
        this(null, numer, data, kontrahent, kwotaNetto, vat, kwotaBrutto);
    }

    public Integer getId() { return id; }
    public String getNumer() { return numer; }
    public LocalDate getData() { return data; }
    public String getKontrahent() { return kontrahent; }
    public BigDecimal getKwotaNetto() { return kwotaNetto; }
    public BigDecimal getVat() { return vat; }
    public BigDecimal getKwotaBrutto() { return kwotaBrutto; }

    public void setId(Integer id) { this.id = id; }
    public void setNumer(String numer) { this.numer = numer; }
    public void setData(LocalDate data) { this.data = data; }
    public void setKontrahent(String kontrahent) { this.kontrahent = kontrahent; }
    public void setKwotaNetto(BigDecimal kwotaNetto) { this.kwotaNetto = kwotaNetto; }
    public void setVat(BigDecimal vat) { this.vat = vat; }
    public void setKwotaBrutto(BigDecimal kwotaBrutto) { this.kwotaBrutto = kwotaBrutto; }
}
