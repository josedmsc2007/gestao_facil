package com.gestaofacil.model;

/**
 * A situacao de uma saida, para o filtro do relatorio (#009-RN007).
 *
 * Nao e uma coluna: a tabela uso_veiculo nao tem campo de situacao. "Em uso"
 * e a saida com data_devolucao nula, e "devolvida" e a que tem a data
 * (ver o modelo de dados no CLAUDE.md).
 */
public enum SituacaoSaida {

    EM_USO("Em uso"),
    DEVOLVIDA("Devolvida");

    private final String rotulo;

    SituacaoSaida(String rotulo) {
        this.rotulo = rotulo;
    }

    public String getRotulo() {
        return rotulo;
    }
}
