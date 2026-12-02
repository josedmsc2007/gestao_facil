package com.gestaofacil.repository;

import com.gestaofacil.model.Manutencao;
import com.gestaofacil.model.StatusManutencao;
import com.gestaofacil.model.TipoCombustivel;
import com.gestaofacil.model.TipoManutencao;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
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

    /**
     * #009: as manutencoes do relatorio, da mais antiga para a mais nova.
     *
     * A DATA QUE VALE PARA O PERIODO (#009-RN005)
     * A concluida entra pela data de conclusao; as outras (agendada, em
     * andamento, cancelada), pela data prevista. "concluida" e um parametro,
     * e nao o nome do enum escrito na consulta, para o texto ficar simples.
     * A ordenacao usa a mesma data: coalesce pega a de conclusao quando ela
     * existe, e so a concluida a tem.
     *
     * Filtros opcionais no mesmo molde do UsoVeiculoRepository.
     */
    @Query("""
            select m from Manutencao m
              join fetch m.veiculo v
             where m.empresa.id = :empresaId
               and ((m.status = :concluida and m.dataConclusao between :inicio and :fim)
                 or (m.status <> :concluida and m.dataPrevista between :inicio and :fim))
               and (:veiculoId is null or v.id = :veiculoId)
               and (:combustivel is null or v.tipoCombustivel = :combustivel)
               and (:tipo is null or m.tipo = :tipo)
               and (:status is null or m.status = :status)
             order by coalesce(m.dataConclusao, m.dataPrevista), m.id
            """)
    List<Manutencao> buscarParaRelatorio(@Param("empresaId") Long empresaId,
                                         @Param("inicio") LocalDate inicio,
                                         @Param("fim") LocalDate fim,
                                         @Param("concluida") StatusManutencao concluida,
                                         @Param("veiculoId") Long veiculoId,
                                         @Param("combustivel") TipoCombustivel combustivel,
                                         @Param("tipo") TipoManutencao tipo,
                                         @Param("status") StatusManutencao status);
}
