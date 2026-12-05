package br.com.sol.api.excursao;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Uma linha do roteiro: "Sáb 05h30" + "Saída de Braga...". */
@Entity
@Table(name = "etapas_roteiro")
public class EtapaRoteiro {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "excursao_id")
    private Excursao excursao;

    private int ordem;

    @Column(length = 40, nullable = false)
    private String quando;

    @Column(length = 300, nullable = false)
    private String descricao;

    protected EtapaRoteiro() {
        // exigido pelo JPA
    }

    EtapaRoteiro(Excursao excursao, int ordem, String quando, String descricao) {
        this.excursao = excursao;
        this.ordem = ordem;
        this.quando = quando;
        this.descricao = descricao;
    }

    public int getOrdem() { return ordem; }
    public String getQuando() { return quando; }
    public String getDescricao() { return descricao; }
}
