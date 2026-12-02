package com.gestaofacil.repository;

import com.gestaofacil.model.Abastecimento;
import com.gestaofacil.model.TipoCombustivel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * Repositorio da tabela "abastecimento".
 *
 * Pela regra 1, TODA consulta leva o id da empresa, como no
 * UsoVeiculoRepository.
 */
public interface AbastecimentoRepository extends JpaRepository<Abastecimento, Long> {

    /**
     * #009: os abastecimentos do relatorio, do mais antigo para o mais novo.
     *
     * Mesmo desenho do UsoVeiculoRepository.buscarParaRelatorio. Aqui a data
     * nao tem hora, entao o periodo e um "between" simples, com as duas
     * pontas incluidas (#009-RN004).
     *
     * O POSTO (#009-RN008)
     * Chega ja pronto do service: em minusculas e entre "%" ("%shell%"), ou
     * null quando nao ha filtro. lower() do lado da coluna faz "Posto SHELL"
     * e "posto shell" serem iguais para a busca.
     */
    @Query("""
            select a from Abastecimento a
              join fetch a.veiculo v
              join fetch a.usuario m
             where a.empresa.id = :empresaId
               and a.data between :inicio and :fim
               and (:veiculoId is null or v.id = :veiculoId)
               and (:combustivel is null or v.tipoCombustivel = :combustivel)
               and (:motoristaId is null or m.id = :motoristaId)
               and (:posto is null or lower(a.posto) like :posto)
             order by a.data, a.id
            """)
    List<Abastecimento> buscarParaRelatorio(@Param("empresaId") Long empresaId,
                                            @Param("inicio") LocalDate inicio,
                                            @Param("fim") LocalDate fim,
                                            @Param("veiculoId") Long veiculoId,
                                            @Param("combustivel") TipoCombustivel combustivel,
                                            @Param("motoristaId") Long motoristaId,
                                            @Param("posto") String posto);
}
