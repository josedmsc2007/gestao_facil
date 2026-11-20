package com.gestaofacil.model;

import java.util.List;

/**
 * A situacao de uma manutencao (#008-RN002).
 *
 * O STATUS SO ANDA PARA A FRENTE (#008-RN014)
 *
 *   AGENDADA  --Iniciar-->  EM_ANDAMENTO  --Concluir-->  CONCLUIDA
 *       \___________________Concluir___________________/
 *
 *   AGENDADA ou EM_ANDAMENTO  --Cancelar-->  CANCELADA
 *
 * Nao existe caminho de volta: uma manutencao EM_ANDAMENTO nao volta a ser
 * AGENDADA, e uma CONCLUIDA ou CANCELADA nao muda mais. Quem garante isso
 * sao os metodos iniciar(), concluir() e cancelar() da Manutencao,
 * conferidos pelo ManutencaoService.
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
    CONCLUIDA("Concluída"),

    /**
     * Nao vai acontecer (#008-RF03). So se chega aqui pelo botao Cancelar:
     * nao faz sentido cadastrar uma manutencao que ja nasce cancelada.
     */
    CANCELADA("Cancelada");

    /** Como o status aparece nas telas. */
    private final String rotulo;

    StatusManutencao(String rotulo) {
        this.rotulo = rotulo;
    }

    public String getRotulo() {
        return rotulo;
    }

    /**
     * Os status que a caixa do cadastro oferece. CANCELADA fica de fora: ela
     * so existe pela acao Cancelar. Mesma ideia do
     * Perfil.atribuiveisPelaEmpresa(): a tela nunca usa values() direto.
     */
    public static List<StatusManutencao> escolhiveisNoCadastro() {
        return List.of(AGENDADA, EM_ANDAMENTO, CONCLUIDA);
    }
}
