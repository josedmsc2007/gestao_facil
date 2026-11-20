package com.gestaofacil.controller.form;

import com.gestaofacil.model.StatusManutencao;
import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * O formulario de CADASTRO de manutencao (#008-RF01).
 *
 * Herda tipo, data prevista e custo do ManutencaoEdicaoForm e acrescenta o
 * que so existe na criacao: o veiculo, o status inicial e a data de
 * conclusao (so para manutencao ja realizada).
 *
 * Nao tem empresa nem data de registro: as duas sao preenchidas pelo
 * servidor (regras 1 e 4).
 *
 * "Data de conclusao so quando o status for CONCLUIDA" depende de DOIS
 * campos, entao nao cabe numa anotacao: fica no ManutencaoService.
 */
public class ManutencaoForm extends ManutencaoEdicaoForm {

    /** #008-RN001 e RN005. */
    @NotNull(message = "Escolha o veículo.")
    private Long veiculoId;

    /** #008-RN001 e RN002. */
    @NotNull(message = "Escolha o status da manutenção.")
    private StatusManutencao status;

    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataConclusao;

    public Long getVeiculoId() {
        return veiculoId;
    }

    public void setVeiculoId(Long veiculoId) {
        this.veiculoId = veiculoId;
    }

    public StatusManutencao getStatus() {
        return status;
    }

    public void setStatus(StatusManutencao status) {
        this.status = status;
    }

    public LocalDate getDataConclusao() {
        return dataConclusao;
    }

    public void setDataConclusao(LocalDate dataConclusao) {
        this.dataConclusao = dataConclusao;
    }
}
