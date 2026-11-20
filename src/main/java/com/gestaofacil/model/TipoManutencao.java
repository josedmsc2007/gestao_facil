package com.gestaofacil.model;

/**
 * Tipo da manutencao (#008-RF01). Gravado como texto, como o StatusVeiculo.
 */
public enum TipoManutencao {

    /** Feita antes de quebrar: revisao, troca de oleo, pneus. */
    PREVENTIVA("Preventiva"),

    /** Feita depois de quebrar: conserto. */
    CORRETIVA("Corretiva");

    /** Como o tipo aparece nas telas. */
    private final String rotulo;

    TipoManutencao(String rotulo) {
        this.rotulo = rotulo;
    }

    public String getRotulo() {
        return rotulo;
    }
}
