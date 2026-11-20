package com.gestaofacil.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Uma manutencao de veiculo (RF08 / card #008).
 *
 * O MESMO DESENHO DO UsoVeiculo
 * Uma linha so acompanha a manutencao do agendamento ate a conclusao: o
 * status muda e a data de conclusao e preenchida, mas a linha e a mesma.
 *
 * SEM SETTER DE STATUS
 * O status muda por tres metodos, iniciar(), concluir() e cancelar(), e nunca por um
 * setStatus solto. Assim nao ha como gravar CONCLUIDA sem a data de
 * conclusao, nem fazer o status andar para tras. Quem confere SE pode mudar
 * e o ManutencaoService; aqui so fica o "como".
 *
 * O QUE ESTA CLASSE NAO FAZ, DE PROPOSITO
 * Nao mexe no status do veiculo. Isso e do VeiculoService (regra 2), chamado
 * pelo ManutencaoService.
 */
@Entity
@Table(name = "manutencao")
public class Manutencao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Empresa dona do lancamento (regra 1). Mesmo motivo do UsoVeiculo. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "empresa_id", nullable = false)
    private Empresa empresa;

    /**
     * O veiculo da manutencao (#008-RN005). Nao muda depois do cadastro: a
     * edicao nao tem campo de veiculo.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "veiculo_id", nullable = false)
    private Veiculo veiculo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoManutencao tipo;

    /**
     * Quando a manutencao esta (ou estava) marcada. Pode ser passada ou
     * futura (#008-RN007): serve tanto para agendar quanto para registrar o
     * que ja aconteceu.
     */
    @Column(name = "data_prevista", nullable = false)
    private LocalDate dataPrevista;

    /** Nula ate a manutencao ser concluida (#008-RF02). */
    @Column(name = "data_conclusao")
    private LocalDate dataConclusao;

    /**
     * Opcional: no agendamento o custo ainda nao e conhecido. BigDecimal com
     * 2 casas, pelo mesmo motivo do valor do Abastecimento.
     */
    @Column(precision = 10, scale = 2)
    private BigDecimal custo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusManutencao status;

    /**
     * Quando o lancamento ENTROU NO SISTEMA (regra 4 e #008-RN007).
     *
     * Igual ao Abastecimento: quem preenche e o construtor, nao existe
     * setDataRegistro, e updatable = false deixa a coluna de fora de todo
     * UPDATE - inclusive dos que a edicao, o Iniciar e o Concluir fazem.
     */
    @Column(name = "data_registro", nullable = false, updatable = false)
    private LocalDateTime dataRegistro;

    /** Construtor vazio exigido pelo JPA. */
    public Manutencao() {
    }

    /**
     * Registra uma manutencao.
     *
     * Recebe o status ja escolhido no cadastro e, quando ele e CONCLUIDA, a
     * data de conclusao. Repare no que NAO recebe: a data de registro, que e
     * a hora de agora.
     */
    public Manutencao(Empresa empresa, Veiculo veiculo, TipoManutencao tipo,
                      LocalDate dataPrevista, BigDecimal custo, StatusManutencao status,
                      LocalDate dataConclusao) {
        this.empresa = empresa;
        this.veiculo = veiculo;
        this.tipo = tipo;
        this.dataPrevista = dataPrevista;
        this.custo = custo;
        this.status = status;
        this.dataConclusao = dataConclusao;
        this.dataRegistro = LocalDateTime.now();
    }

    /**
     * A edicao (tipo, data prevista e custo). O veiculo e o status ficam de
     * fora: o veiculo nao muda, e o status tem acoes proprias.
     */
    public void alterarDados(TipoManutencao tipo, LocalDate dataPrevista, BigDecimal custo) {
        this.tipo = tipo;
        this.dataPrevista = dataPrevista;
        this.custo = custo;
    }

    /** O botao Iniciar: AGENDADA vira EM_ANDAMENTO. */
    public void iniciar() {
        this.status = StatusManutencao.EM_ANDAMENTO;
    }

    /**
     * O botao Concluir (#008-RF02): o status, a data de conclusao e o custo
     * final mudam JUNTOS, no mesmo metodo.
     */
    public void concluir(LocalDate dataConclusao, BigDecimal custo) {
        this.status = StatusManutencao.CONCLUIDA;
        this.dataConclusao = dataConclusao;
        this.custo = custo;
    }

    /**
     * O botao Cancelar (#008-RF03): a manutencao nao vai acontecer. A data de
     * conclusao continua nula, porque nada foi concluido.
     */
    public void cancelar() {
        this.status = StatusManutencao.CANCELADA;
    }

    /** Atalho para a tela e para as regras. */
    public boolean isConcluida() {
        return status == StatusManutencao.CONCLUIDA;
    }

    public boolean isCancelada() {
        return status == StatusManutencao.CANCELADA;
    }

    /**
     * Concluida ou cancelada: a manutencao nao muda mais (#008-RN013 e
     * RN017). Nao e editada, iniciada, concluida nem cancelada; so recebe
     * anexos.
     */
    public boolean isEncerrada() {
        return isConcluida() || isCancelada();
    }

    /** #008-RN016: so cancela o que ainda nao terminou. */
    public boolean podeSerCancelada() {
        return status == StatusManutencao.AGENDADA || status == StatusManutencao.EM_ANDAMENTO;
    }

    /**
     * #008-RN018: so exclui o que nunca chegou a acontecer. A EM_ANDAMENTO
     * precisa ser cancelada antes, e a CONCLUIDA faz parte do historico.
     */
    public boolean podeSerExcluida() {
        return status == StatusManutencao.AGENDADA || status == StatusManutencao.CANCELADA;
    }

    public Long getId() {
        return id;
    }

    public Empresa getEmpresa() {
        return empresa;
    }

    public Veiculo getVeiculo() {
        return veiculo;
    }

    public TipoManutencao getTipo() {
        return tipo;
    }

    public LocalDate getDataPrevista() {
        return dataPrevista;
    }

    public LocalDate getDataConclusao() {
        return dataConclusao;
    }

    public BigDecimal getCusto() {
        return custo;
    }

    public StatusManutencao getStatus() {
        return status;
    }

    public LocalDateTime getDataRegistro() {
        return dataRegistro;
    }
}
