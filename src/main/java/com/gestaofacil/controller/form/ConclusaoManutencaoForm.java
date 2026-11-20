package com.gestaofacil.controller.form;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Os campos da tela de conclusao (#008-RF02): quando a manutencao terminou e
 * quanto custou.
 *
 * Mesmo desenho do DevolucaoForm: um formulario por finalidade. O id da
 * manutencao vem da URL e e conferido com a empresa pelo controller; o
 * resto da manutencao nao muda na conclusao, entao nao existe aqui.
 *
 * O custo esta aqui porque muitas vezes so e conhecido no fim do servico.
 * A tela ja o traz preenchido com o que estava cadastrado.
 */
public class ConclusaoManutencaoForm {

    @NotNull(message = "Informe a data de conclusão.")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataConclusao;

    /**
     * Opcional, com as mesmas regras do cadastro: "nao pode ser negativo"
     * fica no ManutencaoService, e a virgula e lida pelo
     * DecimalComVirgulaEditor do ManutencaoController.
     */
    @Digits(integer = 8, fraction = 2,
            message = "Informe o custo com no máximo 2 casas depois da vírgula.")
    private BigDecimal custo;

    public LocalDate getDataConclusao() {
        return dataConclusao;
    }

    public void setDataConclusao(LocalDate dataConclusao) {
        this.dataConclusao = dataConclusao;
    }

    public BigDecimal getCusto() {
        return custo;
    }

    public void setCusto(BigDecimal custo) {
        this.custo = custo;
    }
}
