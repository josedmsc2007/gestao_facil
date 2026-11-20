package com.gestaofacil.controller.form;

import com.gestaofacil.model.TipoManutencao;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Os campos da EDICAO de manutencao: tipo, data prevista e custo.
 *
 * O QUE ESTA CLASSE NAO TEM, DE PROPOSITO
 * O veiculo e o status. Na edicao eles nao mudam, e a forma de garantir isso
 * e eles nao existirem aqui (mesmo raciocinio do EmpresaEdicaoForm). O status
 * muda pelos botoes Iniciar e Concluir.
 *
 * O cadastro usa o ManutencaoForm, que herda estes campos e acrescenta os
 * que so existem na criacao.
 */
public class ManutencaoEdicaoForm {

    /** #008-RN001. */
    @NotNull(message = "Escolha o tipo da manutenção.")
    private TipoManutencao tipo;

    /**
     * #008-RN001 e RN007: obrigatoria, e pode ser passada ou futura.
     * O campo da tela e um <input type="date">.
     */
    @NotNull(message = "Informe a data prevista.")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate dataPrevista;

    /**
     * Opcional. "Nao pode ser negativo" fica no ManutencaoService, como o
     * "maior que zero" do abastecimento. Aceita virgula pelo
     * DecimalComVirgulaEditor, ligado no ManutencaoController.
     */
    @Digits(integer = 8, fraction = 2,
            message = "Informe o custo com no máximo 2 casas depois da vírgula.")
    private BigDecimal custo;

    public TipoManutencao getTipo() {
        return tipo;
    }

    public void setTipo(TipoManutencao tipo) {
        this.tipo = tipo;
    }

    public LocalDate getDataPrevista() {
        return dataPrevista;
    }

    public void setDataPrevista(LocalDate dataPrevista) {
        this.dataPrevista = dataPrevista;
    }

    public BigDecimal getCusto() {
        return custo;
    }

    public void setCusto(BigDecimal custo) {
        this.custo = custo;
    }
}
