package com.gestaofacil.service;

import com.gestaofacil.controller.form.RelatorioFiltroForm;
import com.gestaofacil.model.Abastecimento;
import com.gestaofacil.model.Manutencao;
import com.gestaofacil.model.SituacaoSaida;
import com.gestaofacil.model.StatusManutencao;
import com.gestaofacil.model.TipoLancamento;
import com.gestaofacil.model.UsoVeiculo;
import com.gestaofacil.repository.AbastecimentoRepository;
import com.gestaofacil.repository.ManutencaoRepository;
import com.gestaofacil.repository.UsoVeiculoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * O relatorio de uso da frota (card #009).
 *
 * SO LE, NUNCA GRAVA
 * @Transactional(readOnly = true) na classe inteira: o relatorio e uma
 * consulta. O readOnly avisa o Hibernate de que nada vai mudar, e ele deixa
 * de conferir as entidades carregadas a procura de alteracoes.
 *
 * A EMPRESA VEM POR PARAMETRO, como em todo service (regra 1 e
 * #009-RN002). Cada consulta a leva junto: um id de outra empresa nos
 * filtros simplesmente nao encontra nada. O 404 para esse id (RN014) e do
 * controller, antes de chegar aqui.
 *
 * O QUE CADA FILTRO ALCANCA (#009-RN008)
 *                      saidas   abastecimentos   manutencoes
 *   veiculo              x            x               x
 *   combustivel          x            x               x
 *   motorista            x            x
 *   centro de custo      x
 *   situacao da saida    x
 *   posto                             x
 *   tipo/status manut.                                x
 * Uma lista so aparece quando o tipo dela esta marcado E todos os filtros
 * preenchidos tem um "x" na coluna dela (RN009). Senao, ela sai do
 * relatorio e entra um aviso dizendo por que.
 */
@Service
@Transactional(readOnly = true)
public class RelatorioService {

    public static final String MENSAGEM_PERIODO_OBRIGATORIO =
            "Informe a data inicial e a data final do período.";

    public static final String MENSAGEM_PERIODO_INVERTIDO =
            "A data final não pode ser anterior à data inicial. Confira o período.";

    public static final String MENSAGEM_SEM_TIPO =
            "Marque pelo menos um tipo de lançamento: saídas, abastecimentos ou manutenções.";

    private final UsoVeiculoRepository usoVeiculoRepository;
    private final AbastecimentoRepository abastecimentoRepository;
    private final ManutencaoRepository manutencaoRepository;

    public RelatorioService(UsoVeiculoRepository usoVeiculoRepository,
                            AbastecimentoRepository abastecimentoRepository,
                            ManutencaoRepository manutencaoRepository) {
        this.usoVeiculoRepository = usoVeiculoRepository;
        this.abastecimentoRepository = abastecimentoRepository;
        this.manutencaoRepository = manutencaoRepository;
    }

    /**
     * Monta o relatorio.
     *
     * @param rotuloCcSingular o nome que a empresa da ao centro de custo,
     *                         usado no aviso de lista escondida (regra 6)
     * @throws LancamentoRecusadoException quando o periodo ou os tipos nao
     *                                     permitem gerar o relatorio
     */
    public Relatorio gerar(RelatorioFiltroForm filtro, Long empresaId, String rotuloCcSingular) {

        conferirFiltro(filtro);

        List<String> avisos = new ArrayList<>();

        // --- Saidas ---------------------------------------------------------
        List<String> faltamNasSaidas = new ArrayList<>();
        if (filtro.getPosto() != null) {
            faltamNasSaidas.add("posto");
        }
        acrescentarFiltrosDeManutencao(filtro, faltamNasSaidas);

        boolean mostrarSaidas = decidir(filtro, TipoLancamento.SAIDAS, faltamNasSaidas, avisos);
        List<UsoVeiculo> saidas = mostrarSaidas ? buscarSaidas(filtro, empresaId) : List.of();

        // --- Abastecimentos -------------------------------------------------
        List<String> faltamNosAbastecimentos = new ArrayList<>();
        acrescentarFiltrosSoDeSaida(filtro, rotuloCcSingular, faltamNosAbastecimentos);
        acrescentarFiltrosDeManutencao(filtro, faltamNosAbastecimentos);

        boolean mostrarAbastecimentos = decidir(filtro, TipoLancamento.ABASTECIMENTOS,
                faltamNosAbastecimentos, avisos);
        List<Abastecimento> abastecimentos = mostrarAbastecimentos
                ? buscarAbastecimentos(filtro, empresaId) : List.of();

        // --- Manutencoes ----------------------------------------------------
        List<String> faltamNasManutencoes = new ArrayList<>();
        if (filtro.getMotoristaId() != null) {
            faltamNasManutencoes.add("motorista");
        }
        acrescentarFiltrosSoDeSaida(filtro, rotuloCcSingular, faltamNasManutencoes);
        if (filtro.getPosto() != null) {
            faltamNasManutencoes.add("posto");
        }

        boolean mostrarManutencoes = decidir(filtro, TipoLancamento.MANUTENCOES,
                faltamNasManutencoes, avisos);
        List<Manutencao> manutencoes = mostrarManutencoes
                ? buscarManutencoes(filtro, empresaId) : List.of();

        // --- Resumo (#009-RF02 e RN010) -------------------------------------
        // As somas sao feitas aqui, sobre as mesmas listas que a tela mostra.
        // Assim o resumo nunca diverge do que esta embaixo dele.
        BigDecimal totalLitros = BigDecimal.ZERO;
        BigDecimal gastoComAbastecimento = BigDecimal.ZERO;
        for (Abastecimento abastecimento : abastecimentos) {
            totalLitros = totalLitros.add(abastecimento.getLitros());
            gastoComAbastecimento = gastoComAbastecimento.add(abastecimento.getValor());
        }

        BigDecimal gastoComManutencao = BigDecimal.ZERO;
        for (Manutencao manutencao : manutencoes) {
            // #009-RN010: so a concluida soma; sem custo informado, soma zero.
            if (manutencao.isConcluida() && manutencao.getCusto() != null) {
                gastoComManutencao = gastoComManutencao.add(manutencao.getCusto());
            }
        }

        return new Relatorio(mostrarSaidas, saidas, mostrarAbastecimentos, abastecimentos,
                mostrarManutencoes, manutencoes, avisos,
                totalLitros, gastoComAbastecimento, gastoComManutencao);
    }

    /* ==================================================================
       Conferencias
       ================================================================== */

    /** #009-RN004 e as caixas de tipo de lancamento. */
    private void conferirFiltro(RelatorioFiltroForm filtro) {

        // O controller ja completa o periodo com o mes atual. Isto cobre quem
        // chamar o service sem passar por ele.
        if (filtro.getDataInicial() == null || filtro.getDataFinal() == null) {
            throw new LancamentoRecusadoException(MENSAGEM_PERIODO_OBRIGATORIO);
        }
        if (filtro.getDataFinal().isBefore(filtro.getDataInicial())) {
            throw new LancamentoRecusadoException(MENSAGEM_PERIODO_INVERTIDO);
        }

        // Escolha deste card: desmarcar as tres caixas e recusado, e nao
        // tratado como "todas". Mostrar tudo quando o usuario pediu nada
        // seria um relatorio diferente do que ele marcou.
        if (filtro.getTipos() == null || filtro.getTipos().isEmpty()) {
            throw new LancamentoRecusadoException(MENSAGEM_SEM_TIPO);
        }
    }

    /**
     * A lista aparece? So se o tipo esta marcado e nenhum filtro preenchido
     * ficou de fora dela. Quando um filtro a esconde, guarda o aviso. Tipo
     * desmarcado nao gera aviso: foi o proprio usuario que tirou a lista.
     */
    private boolean decidir(RelatorioFiltroForm filtro, TipoLancamento tipo,
                            List<String> filtrosQueNaoSeAplicam, List<String> avisos) {

        if (!filtro.incluiTipo(tipo)) {
            return false;
        }
        if (filtrosQueNaoSeAplicam.isEmpty()) {
            return true;
        }

        avisos.add(tipo.getRotulo() + " não têm " + juntarComNem(filtrosQueNaoSeAplicam)
                + ", por isso não aparecem com "
                + (filtrosQueNaoSeAplicam.size() == 1 ? "esse filtro." : "esses filtros."));
        return false;
    }

    /** Centro de custo e situacao: filtros que so as saidas tem. */
    private void acrescentarFiltrosSoDeSaida(RelatorioFiltroForm filtro, String rotuloCcSingular,
                                             List<String> faltam) {
        if (filtro.getCentroCustoId() != null) {
            faltam.add(emMinusculas(rotuloCcSingular));
        }
        if (filtro.getSituacaoSaida() != null) {
            faltam.add("situação da saída");
        }
    }

    /** Tipo e status: filtros que so as manutencoes tem. */
    private void acrescentarFiltrosDeManutencao(RelatorioFiltroForm filtro, List<String> faltam) {
        if (filtro.getTipoManutencao() != null) {
            faltam.add("tipo de manutenção");
        }
        if (filtro.getStatusManutencao() != null) {
            faltam.add("status de manutenção");
        }
    }

    /* ==================================================================
       Consultas
       ================================================================== */

    private List<UsoVeiculo> buscarSaidas(RelatorioFiltroForm filtro, Long empresaId) {

        // #009-RN005: do comeco do dia inicial ate o fim do dia final. Ver o
        // comentario da consulta no UsoVeiculoRepository.
        LocalDateTime inicio = filtro.getDataInicial().atStartOfDay();
        LocalDateTime fimExclusivo = filtro.getDataFinal().plusDays(1).atStartOfDay();

        return usoVeiculoRepository.buscarParaRelatorio(empresaId, inicio, fimExclusivo,
                filtro.getVeiculoId(), filtro.getCombustivel(), filtro.getMotoristaId(),
                filtro.getCentroCustoId(),
                filtro.getSituacaoSaida() == SituacaoSaida.EM_USO,
                filtro.getSituacaoSaida() == SituacaoSaida.DEVOLVIDA);
    }

    private List<Abastecimento> buscarAbastecimentos(RelatorioFiltroForm filtro,
                                                     Long empresaId) {

        // "Shell" vira "%shell%": contem, sem diferenciar maiusculas.
        String posto = filtro.getPosto() == null
                ? null : "%" + filtro.getPosto().toLowerCase() + "%";

        return abastecimentoRepository.buscarParaRelatorio(empresaId,
                filtro.getDataInicial(), filtro.getDataFinal(),
                filtro.getVeiculoId(), filtro.getCombustivel(), filtro.getMotoristaId(), posto);
    }

    private List<Manutencao> buscarManutencoes(RelatorioFiltroForm filtro, Long empresaId) {
        return manutencaoRepository.buscarParaRelatorio(empresaId,
                filtro.getDataInicial(), filtro.getDataFinal(), StatusManutencao.CONCLUIDA,
                filtro.getVeiculoId(), filtro.getCombustivel(),
                filtro.getTipoManutencao(), filtro.getStatusManutencao());
    }

    /* ==================================================================
       Texto dos avisos
       ================================================================== */

    /** ["motorista", "obra"] vira "motorista nem obra"; tres viram "a, b nem c". */
    private static String juntarComNem(List<String> itens) {
        if (itens.size() == 1) {
            return itens.get(0);
        }
        String todosMenosOUltimo = String.join(", ", itens.subList(0, itens.size() - 1));
        return todosMenosOUltimo + " nem " + itens.get(itens.size() - 1);
    }

    /**
     * O rotulo vai no meio da frase, entao vem com a primeira letra minuscula
     * ("Obra" vira "obra"). Sigla toda em maiusculas fica como esta, para
     * nao virar algo como "cC".
     */
    private static String emMinusculas(String rotulo) {
        if (rotulo.equals(rotulo.toUpperCase())) {
            return rotulo;
        }
        return Character.toLowerCase(rotulo.charAt(0)) + rotulo.substring(1);
    }
}
