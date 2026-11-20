package com.gestaofacil.repository;

import com.gestaofacil.model.Manutencao;
import com.gestaofacil.model.StatusManutencao;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Repositorio da tabela "manutencao".
 *
 * Regra 1, como em todo repositorio do projeto: TODO metodo leva o id da
 * empresa.
 *
 * O @EntityGraph traz o veiculo junto nas consultas que vao para a tela, pelo
 * mesmo motivo do UsoVeiculoRepository: com open-in-view=false, o nome do
 * veiculo pedido pela tela depois da consulta quebraria com
 * LazyInitializationException.
 */
public interface ManutencaoRepository extends JpaRepository<Manutencao, Long> {

    /** A lista da tela: as mais recentes (pela data prevista) primeiro. */
    @EntityGraph(attributePaths = {"veiculo"})
    List<Manutencao> findByEmpresaIdOrderByDataPrevistaDescIdDesc(Long empresaId);

    /**
     * Uma manutencao CONFERINDO A EMPRESA. E a busca de toda rota com
     * {id}: se nao for da empresa de quem esta logado, volta vazio e o
     * controller responde 404.
     */
    @EntityGraph(attributePaths = {"veiculo"})
    Optional<Manutencao> findByIdAndEmpresaId(Long id, Long empresaId);

    /**
     * Ja existe uma manutencao neste status para o veiculo? O service usa
     * com EM_ANDAMENTO: nao pode haver duas ao mesmo tempo.
     */
    boolean existsByVeiculoIdAndEmpresaIdAndStatus(Long veiculoId, Long empresaId,
                                                   StatusManutencao status);
}
