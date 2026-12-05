package br.com.sol.api.excursao;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Excursão como fica guardada no banco. Tem campos públicos (o que o cliente vê)
 * e campos internos da agência, que nunca saem da API pública.
 */
@Entity
@Table(name = "excursoes")
public class Excursao {

    // ---- públicos ----
    @Id
    @Column(length = 40)
    private String id;                       // código: "fatima", "warner"...

    @Column(length = 20, nullable = false)
    private String tipo;                     // bate-e-volta | fim-de-semana | internacional

    @Column(length = 120, nullable = false)
    private String titulo;

    @Column(columnDefinition = "text")
    private String subtitulo;

    @Column(columnDefinition = "text")
    private String epoca;

    @Column(columnDefinition = "text")
    private String duracao;

    @Column(precision = 10, scale = 2)
    private BigDecimal preco;                // por adulto, em euros; null = sob consulta

    private Integer criancaPct;              // desconto da criança, em %

    @Column(columnDefinition = "text")
    private String criancaLabel;

    private Integer sinalPct;                // sinal pedido na reserva, em %

    @Column(columnDefinition = "text")
    private String selo;

    @Column(columnDefinition = "text")
    private String foto;

    @Column(columnDefinition = "text")
    private String fotoAlt;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(columnDefinition = "text[]", nullable = false)
    private List<String> inclui = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(columnDefinition = "text[]", nullable = false)
    private List<String> embarques = new ArrayList<>();

    @Column(columnDefinition = "text")
    private String nota;

    private int ordem;

    private boolean ativa = true;            // inativa = some do site

    @OneToMany(mappedBy = "excursao", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("ordem")
    private List<EtapaRoteiro> roteiro = new ArrayList<>();

    // ---- internos (só a Solange vê, pela área protegida) ----
    @Column(precision = 10, scale = 2)
    private BigDecimal custoPorPessoa;

    @Column(columnDefinition = "text")
    private String fornecedor;

    @Column(columnDefinition = "text")
    private String contatoFornecedor;

    private Integer vagasTotais;

    private int vagasReservadas;

    @Column(columnDefinition = "text")
    private String observacoesInternas;

    private Instant atualizadaEm = Instant.now();

    protected Excursao() {
        // exigido pelo JPA
    }

    public Excursao(String id, String tipo, String titulo) {
        this.id = id;
        this.tipo = tipo;
        this.titulo = titulo;
    }

    /** Situação pública calculada a partir das vagas, sem revelar os números. */
    public String situacao() {
        if (vagasTotais == null || vagasTotais <= 0) return null;
        int restantes = vagasTotais - vagasReservadas;
        if (restantes <= 0) return "esgotada";
        if (restantes <= 5) return "ultimos-lugares";
        return null;
    }

    public void adicionarEtapa(String quando, String descricao) {
        roteiro.add(new EtapaRoteiro(this, roteiro.size(), quando, descricao));
    }

    public String getId() { return id; }
    public String getTipo() { return tipo; }
    public String getTitulo() { return titulo; }
    public String getSubtitulo() { return subtitulo; }
    public void setSubtitulo(String subtitulo) { this.subtitulo = subtitulo; }
    public String getEpoca() { return epoca; }
    public void setEpoca(String epoca) { this.epoca = epoca; }
    public String getDuracao() { return duracao; }
    public void setDuracao(String duracao) { this.duracao = duracao; }
    public BigDecimal getPreco() { return preco; }
    public void setPreco(BigDecimal preco) { this.preco = preco; }
    public Integer getCriancaPct() { return criancaPct; }
    public void setCriancaPct(Integer criancaPct) { this.criancaPct = criancaPct; }
    public String getCriancaLabel() { return criancaLabel; }
    public void setCriancaLabel(String criancaLabel) { this.criancaLabel = criancaLabel; }
    public Integer getSinalPct() { return sinalPct; }
    public void setSinalPct(Integer sinalPct) { this.sinalPct = sinalPct; }
    public String getSelo() { return selo; }
    public void setSelo(String selo) { this.selo = selo; }
    public String getFoto() { return foto; }
    public void setFoto(String foto) { this.foto = foto; }
    public String getFotoAlt() { return fotoAlt; }
    public void setFotoAlt(String fotoAlt) { this.fotoAlt = fotoAlt; }
    public List<String> getInclui() { return inclui; }
    public void setInclui(List<String> inclui) { this.inclui = new ArrayList<>(inclui); }
    public List<String> getEmbarques() { return embarques; }
    public void setEmbarques(List<String> embarques) { this.embarques = new ArrayList<>(embarques); }
    public String getNota() { return nota; }
    public void setNota(String nota) { this.nota = nota; }
    public int getOrdem() { return ordem; }
    public void setOrdem(int ordem) { this.ordem = ordem; }
    public boolean isAtiva() { return ativa; }
    public void setAtiva(boolean ativa) { this.ativa = ativa; }
    public List<EtapaRoteiro> getRoteiro() { return roteiro; }
    public BigDecimal getCustoPorPessoa() { return custoPorPessoa; }
    public void setCustoPorPessoa(BigDecimal custoPorPessoa) { this.custoPorPessoa = custoPorPessoa; }
    public String getFornecedor() { return fornecedor; }
    public void setFornecedor(String fornecedor) { this.fornecedor = fornecedor; }
    public String getContatoFornecedor() { return contatoFornecedor; }
    public void setContatoFornecedor(String contatoFornecedor) { this.contatoFornecedor = contatoFornecedor; }
    public Integer getVagasTotais() { return vagasTotais; }
    public void setVagasTotais(Integer vagasTotais) { this.vagasTotais = vagasTotais; }
    public int getVagasReservadas() { return vagasReservadas; }
    public void setVagasReservadas(int vagasReservadas) { this.vagasReservadas = vagasReservadas; }
    public String getObservacoesInternas() { return observacoesInternas; }
    public void setObservacoesInternas(String observacoesInternas) { this.observacoesInternas = observacoesInternas; }
    public Instant getAtualizadaEm() { return atualizadaEm; }
    public void setAtualizadaEm(Instant atualizadaEm) { this.atualizadaEm = atualizadaEm; }
}
