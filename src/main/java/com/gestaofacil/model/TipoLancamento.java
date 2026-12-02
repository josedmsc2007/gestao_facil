package com.gestaofacil.model;

import java.util.List;

/**
 * Os tres tipos de lancamento que o relatorio cruza (#009-RN007).
 *
 * Nao e gravado em tabela nenhuma: existe so para as caixas de selecao do
 * filtro do relatorio dizerem quais listas mostrar.
 */
public enum TipoLancamento {

    SAIDAS("Saídas"),
    ABASTECIMENTOS("Abastecimentos"),
    MANUTENCOES("Manutenções");

    /** Como o tipo aparece nas telas. */
    private final String rotulo;

    TipoLancamento(String rotulo) {
        this.rotulo = rotulo;
    }

    public String getRotulo() {
        return rotulo;
    }

    /** As caixas da tela, na ordem em que aparecem. */
    public static List<TipoLancamento> paraSelecao() {
        return List.of(values());
    }
}
