package com.gestaofacil.service;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Os estados brasileiros, para o campo "estado" do centro de custo
 * (#005-RN001 e #010-RF01).
 *
 * POR QUE UMA LISTA FECHADA, E NAO UM CAMPO DE TEXTO DE DUAS LETRAS
 * Pelo mesmo motivo do TipoCombustivel do card #004: com texto livre, um
 * "SP", um "sp" e um "XX" digitado por engano convivem na mesma tabela, e o
 * dia em que alguem quiser somar os custos por estado a conta nao fecha.
 * Com a lista, a tela vira uma caixa de selecao e o servidor recusa o que
 * nao estiver aqui.
 *
 * O BANCO GUARDA SO A SIGLA. O nome por extenso existe para a tela: a busca
 * do #010-RF01 encontra o estado pelo nome ("parana") ou pela sigla ("pr").
 *
 * Igual ao ValidadorDeCpf e ao FormatoDeVeiculo, e uma classe de metodos
 * estaticos: nao vai ao banco e nao guarda nada.
 */
public final class UnidadesFederativas {

    /**
     * As 26 unidades federativas mais o Distrito Federal, sigla -> nome.
     * LinkedHashMap para a caixa de selecao mostrar nesta ordem.
     */
    private static final Map<String, String> NOMES = new LinkedHashMap<>();

    static {
        NOMES.put("AC", "Acre");
        NOMES.put("AL", "Alagoas");
        NOMES.put("AP", "Amapá");
        NOMES.put("AM", "Amazonas");
        NOMES.put("BA", "Bahia");
        NOMES.put("CE", "Ceará");
        NOMES.put("DF", "Distrito Federal");
        NOMES.put("ES", "Espírito Santo");
        NOMES.put("GO", "Goiás");
        NOMES.put("MA", "Maranhão");
        NOMES.put("MT", "Mato Grosso");
        NOMES.put("MS", "Mato Grosso do Sul");
        NOMES.put("MG", "Minas Gerais");
        NOMES.put("PA", "Pará");
        NOMES.put("PB", "Paraíba");
        NOMES.put("PR", "Paraná");
        NOMES.put("PE", "Pernambuco");
        NOMES.put("PI", "Piauí");
        NOMES.put("RJ", "Rio de Janeiro");
        NOMES.put("RN", "Rio Grande do Norte");
        NOMES.put("RS", "Rio Grande do Sul");
        NOMES.put("RO", "Rondônia");
        NOMES.put("RR", "Roraima");
        NOMES.put("SC", "Santa Catarina");
        NOMES.put("SP", "São Paulo");
        NOMES.put("SE", "Sergipe");
        NOMES.put("TO", "Tocantins");
    }

    private UnidadesFederativas() {
    }

    /** So as siglas, na ordem da caixa de selecao. */
    public static List<String> todas() {
        return List.copyOf(NOMES.keySet());
    }

    /** Sigla -> nome, que a caixa de selecao mostra como "PR - Paraná". */
    public static Map<String, String> comNomes() {
        return Collections.unmodifiableMap(NOMES);
    }

    /**
     * Deixa a sigla do jeito que o banco guarda: sem espacos e em maiusculas.
     * "sp " vira "SP".
     */
    public static String normalizada(String estado) {
        if (estado == null) {
            return "";
        }
        return estado.trim().toUpperCase();
    }

    /**
     * A sigla informada existe?
     *
     * ISTO E CONFERIDO NO SERVIDOR DE PROPOSITO. Nao basta a tela oferecer
     * so as 27 siglas na caixa de selecao: o que chega no POST e texto vindo
     * do navegador, e qualquer pessoa consegue alterar isso - e o mesmo
     * raciocinio da lista de perfis do card #003.
     */
    public static boolean valida(String estado) {
        return NOMES.containsKey(normalizada(estado));
    }
}
