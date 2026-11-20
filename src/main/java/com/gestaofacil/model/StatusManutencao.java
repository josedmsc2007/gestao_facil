package com.gestaofacil.model;

/**
 * A situacao de uma manutencao (#008-RN002).
 *
 * O STATUS SO ANDA PARA A FRENTE
 *
 *   AGENDADA  --Iniciar-->  EM_ANDAMENTO  --Concluir-->  CONCLUIDA
 *       \___________________Concluir___________________/
 *
 * Nao existe caminho de volta: uma manutencao EM_ANDAMENTO nao volta a ser
 * AGENDADA, e uma CONCLUIDA nao muda mais. Quem garante isso sao os metodos
 * iniciar() e concluir() da Manutencao, conferidos pelo ManutencaoService.
 *
 * Diferente do status do VEICULO, este aqui e escolhido pelo Administrador
 * no cadastro: e ele quem sabe se a manutencao ainda vai acontecer, ja
 * comecou ou ja terminou. O que e calculado e o efeito no veiculo
 * (EM_ANDAMENTO deixa o veiculo EM_MANUTENCAO - regra 2).
 */
public enum StatusManutencao {

    /** Marcada para uma data; o veiculo continua circulando. */
    AGENDADA("Agendada"),

    /** O veiculo esta na oficina. */
    EM_ANDAMENTO("Em andamento"),

    /** Terminou. Tem data de conclusao. */
    CONCLUIDA("Concluída");

    /** Como o status aparece nas telas. */
    private final String rotulo;

    StatusManutencao(String rotulo) {
        this.rotulo = rotulo;
    }

    public String getRotulo() {
        return rotulo;
    }
}
