package com.gestaofacil.repository;

import com.gestaofacil.model.AnexoManutencao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Repositorio da tabela "anexo_manutencao", no molde do
 * AnexoUsuarioRepository: a empresa entra em toda consulta (regra 1).
 */
public interface AnexoManutencaoRepository extends JpaRepository<AnexoManutencao, Long> {

    /** Os anexos de uma manutencao, do mais recente para o mais antigo. */
    List<AnexoManutencao> findByEmpresaIdAndManutencaoIdOrderByDataRegistroDesc(
            Long empresaId, Long manutencaoId);

    /**
     * Um anexo, conferindo a empresa E a manutencao. Pelo mesmo motivo do
     * anexo do funcionario: o endereco /manutencoes/1/anexos/99 nao pode
     * abrir o anexo 99 se ele for de outra manutencao.
     */
    Optional<AnexoManutencao> findByIdAndEmpresaIdAndManutencaoId(Long id, Long empresaId,
                                                                  Long manutencaoId);
}
