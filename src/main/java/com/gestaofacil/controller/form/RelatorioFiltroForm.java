package com.gestaofacil.controller.form;

import com.gestaofacil.model.SituacaoSaida;
import com.gestaofacil.model.StatusManutencao;
import com.gestaofacil.model.TipoCombustivel;
import com.gestaofacil.model.TipoLancamento;
import com.gestaofacil.model.TipoManutencao;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;

/**
 * Os filtros do relatorio (#009-RF01 e RN007).
 *
 * E um formulario de CONSULTA: chega por GET, com os campos na barra de
 * endereco, e nao grava nada. Por isso o relatorio pode ser guardado nos
 * favoritos ou enviado por link, e o navegador lembra os filtros ao voltar.
 *
 * Tudo e opcional, menos o periodo. Campo vazio quer dizer "sem filtro":
 * o Spring transforma o "" das caixas de selecao em null.
 *
 * Nao tem empresa: ela vem da sessao, como em toda tela (regra 1).
 */
public class RelatorioFiltroForm {

    /** #009-RN004: se vier vazio, o controller poe o primeiro dia do mes. */
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataInicial;

    /** #009-RN004: se vier vazio, o controller poe o ultimo dia do mes. */
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataFinal;

    private Long veiculoId;

    /** O combustivel do VEICULO (o abastecimento nao guarda combustivel). */
    private TipoCombustivel combustivel;

    private Long motoristaId;

    private Long centroCustoId;

    /**
     * Quais listas mostrar. Nasce com as tres, que e o que a tela mostra na
     * primeira visita (#009-RN007: "vindo todos marcados").
     *
     * COMO O SPRING SABE QUE O USUARIO DESMARCOU TUDO
     * Caixa desmarcada nao e enviada pelo navegador. Sem cuidado, "desmarcou
     * as tres" e "abriu a tela agora" chegariam iguais: nada. O th:field do
     * Thymeleaf resolve isso sozinho: ele acrescenta um campo escondido
     * "_tipos" ao lado das caixas. Quando o Spring ve "_tipos" sem nenhum
     * "tipos", entende que o formulario foi enviado com tudo desmarcado e
     * deixa o conjunto VAZIO, em vez de manter as tres daqui.
     */
    private Set<TipoLancamento> tipos = EnumSet.allOf(TipoLancamento.class);

    /** Parte do nome do posto. So abastecimentos. */
    @Size(max = 120, message = "O posto tem no máximo 120 caracteres.")
    private String posto;

    private SituacaoSaida situacaoSaida;

    private TipoManutencao tipoManutencao;

    private StatusManutencao statusManutencao;

    /**
     * #009-RN004: sem periodo informado, a tela sugere o mes de "hoje".
     * Cada data e completada sozinha: quem informa so a inicial fica com o
     * fim do mes atual como final.
     */
    public void completarPeriodo(LocalDate hoje) {
        if (dataInicial == null) {
            dataInicial = hoje.withDayOfMonth(1);
        }
        if (dataFinal == null) {
            dataFinal = hoje.withDayOfMonth(hoje.lengthOfMonth());
        }
    }

    public boolean incluiTipo(TipoLancamento tipo) {
        return tipos != null && tipos.contains(tipo);
    }

    public LocalDate getDataInicial() {
        return dataInicial;
    }

    public void setDataInicial(LocalDate dataInicial) {
        this.dataInicial = dataInicial;
    }

    public LocalDate getDataFinal() {
        return dataFinal;
    }

    public void setDataFinal(LocalDate dataFinal) {
        this.dataFinal = dataFinal;
    }

    public Long getVeiculoId() {
        return veiculoId;
    }

    public void setVeiculoId(Long veiculoId) {
        this.veiculoId = veiculoId;
    }

    public TipoCombustivel getCombustivel() {
        return combustivel;
    }

    public void setCombustivel(TipoCombustivel combustivel) {
        this.combustivel = combustivel;
    }

    public Long getMotoristaId() {
        return motoristaId;
    }

    public void setMotoristaId(Long motoristaId) {
        this.motoristaId = motoristaId;
    }

    public Long getCentroCustoId() {
        return centroCustoId;
    }

    public void setCentroCustoId(Long centroCustoId) {
        this.centroCustoId = centroCustoId;
    }

    public Set<TipoLancamento> getTipos() {
        return tipos;
    }

    public void setTipos(Set<TipoLancamento> tipos) {
        this.tipos = tipos;
    }

    public String getPosto() {
        return posto;
    }

    /** Espacos nas pontas saem; so espacos vira "sem filtro". */
    public void setPosto(String posto) {
        this.posto = (posto == null || posto.isBlank()) ? null : posto.trim();
    }

    public SituacaoSaida getSituacaoSaida() {
        return situacaoSaida;
    }

    public void setSituacaoSaida(SituacaoSaida situacaoSaida) {
        this.situacaoSaida = situacaoSaida;
    }

    public TipoManutencao getTipoManutencao() {
        return tipoManutencao;
    }

    public void setTipoManutencao(TipoManutencao tipoManutencao) {
        this.tipoManutencao = tipoManutencao;
    }

    public StatusManutencao getStatusManutencao() {
        return statusManutencao;
    }

    public void setStatusManutencao(StatusManutencao statusManutencao) {
        this.statusManutencao = statusManutencao;
    }
}
