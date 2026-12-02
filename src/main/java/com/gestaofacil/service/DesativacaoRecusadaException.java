package com.gestaofacil.service;

/**
 * Uma desativacao foi recusada por uma regra de negocio (#010-RF05).
 *
 * Mesma ideia do LancamentoRecusadoException: o problema nao e de um campo
 * de formulario, e da situacao - o funcionario esta com um veiculo na rua. O
 * service recusa lancando esta excecao, com a mensagem ja pronta para o
 * Administrador ler (o motivo E o que fazer), e o controller so a transforma
 * em aviso na tela.
 */
public class DesativacaoRecusadaException extends RuntimeException {

    public DesativacaoRecusadaException(String mensagem) {
        super(mensagem);
    }
}
