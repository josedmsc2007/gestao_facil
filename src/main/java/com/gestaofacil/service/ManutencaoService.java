package com.gestaofacil.service;

import com.gestaofacil.controller.form.ConclusaoManutencaoForm;
import com.gestaofacil.controller.form.ManutencaoEdicaoForm;
import com.gestaofacil.controller.form.ManutencaoForm;
import com.gestaofacil.model.Empresa;
import com.gestaofacil.model.Manutencao;
import com.gestaofacil.model.StatusManutencao;
import com.gestaofacil.model.StatusVeiculo;
import com.gestaofacil.model.Veiculo;
import com.gestaofacil.repository.EmpresaRepository;
import com.gestaofacil.repository.ManutencaoRepository;
import com.gestaofacil.repository.VeiculoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Regras de negocio da manutencao (card #008).
 *
 * Os mesmos dois padroes do UsoVeiculoService e do AbastecimentoService:
 *
 * 1) A empresa chega por PARAMETRO, tirada da sessao pelo controller, e toda
 *    busca a leva junto (regra 1 e #008-RN005).
 *
 * 2) CONFERE TUDO PRIMEIRO, GRAVA DEPOIS. Quando a manutencao mexe no
 *    veiculo, a mudanca de status e a ultima conferencia e a primeira
 *    gravacao, como na saida do #006. Uma recusa nunca deixa um veiculo
 *    EM_MANUTENCAO sem manutencao em andamento.
 *
 * O CAMINHO DO STATUS
 *   cadastro AGENDADA       -> o veiculo nao muda
 *   cadastro EM_ANDAMENTO   -> o veiculo vira EM_MANUTENCAO (RN003)
 *   cadastro CONCLUIDA      -> o veiculo nao muda (ja voltou da oficina)
 *   Iniciar (AGENDADA)      -> o veiculo vira EM_MANUTENCAO
 *   Concluir (EM_ANDAMENTO) -> o veiculo volta a DISPONIVEL (RN004)
 *   Concluir (AGENDADA)     -> o veiculo nao muda
 * Quem muda o status do veiculo e sempre o VeiculoService (regra 2).
 */
@Service
public class ManutencaoService {

    /** A recusa de toda acao sobre uma manutencao ja concluida. */
    public static final String MENSAGEM_JA_CONCLUIDA =
            "Esta manutenção já foi concluída e não pode mais ser alterada."
                    + " Ainda é possível enviar anexos.";

    private final ManutencaoRepository manutencaoRepository;
    private final VeiculoRepository veiculoRepository;
    private final EmpresaRepository empresaRepository;
    private final VeiculoService veiculoService;

    public ManutencaoService(ManutencaoRepository manutencaoRepository,
                             VeiculoRepository veiculoRepository,
                             EmpresaRepository empresaRepository,
                             VeiculoService veiculoService) {
        this.manutencaoRepository = manutencaoRepository;
        this.veiculoRepository = veiculoRepository;
        this.empresaRepository = empresaRepository;
        this.veiculoService = veiculoService;
    }

    /**
     * Registra uma manutencao (#008-RF01).
     *
     * @Transactional: a manutencao gravada e o status do veiculo mudam JUNTOS
     * ou nao mudam.
     *
     * @throws LancamentoRecusadoException quando uma regra recusa o cadastro
     */
    @Transactional
    public Manutencao cadastrar(ManutencaoForm form, Long empresaId) {

        Empresa empresa = empresaRepository.findById(empresaId)
                .orElseThrow(() -> new IllegalArgumentException("Empresa não encontrada."));

        // Regra 1: o veiculo precisa ser da empresa. O controller ja respondeu
        // 404 para id de outra empresa; isto e a mesma conferencia, para o
        // service nao depender dele.
        Veiculo veiculo = veiculoRepository.findByIdAndEmpresaId(form.getVeiculoId(), empresaId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Veículo não encontrado na empresa do usuário logado."));

        // #008-RN001: o @Valid do controller ja conferiu. Repetido aqui pelo
        // mesmo motivo do AbastecimentoService.
        if (form.getTipo() == null || form.getDataPrevista() == null
                || form.getStatus() == null) {
            throw new LancamentoRecusadoException(
                    "Informe o tipo, a data prevista e o status da manutenção.");
        }

        // #008-RN005: veiculo fora da frota nao recebe lancamento novo. A tela
        // so oferece os ativos; isto cobre o caso de ele ser desativado com a
        // tela ja aberta.
        if (veiculo.getStatus() == StatusVeiculo.INATIVO) {
            throw new LancamentoRecusadoException(
                    "O veículo " + veiculo.getNome() + " foi desativado e não recebe"
                            + " novos lançamentos. Escolha outro veículo.");
        }

        conferirCusto(form.getCusto());

        // A data de conclusao so existe em manutencao concluida.
        if (form.getStatus() == StatusManutencao.CONCLUIDA) {
            conferirDataDeConclusao(form.getDataConclusao());
        } else if (form.getDataConclusao() != null) {
            throw new LancamentoRecusadoException(
                    "A data de conclusão só pode ser informada quando o status for"
                            + " Concluída. Apague a data ou troque o status.");
        }

        // #008-RN003: a ULTIMA conferencia e a primeira gravacao.
        if (form.getStatus() == StatusManutencao.EM_ANDAMENTO) {
            colocarNaOficina(veiculo, empresaId);
        }

        // A data de registro nao aparece aqui: quem a preenche e o construtor.
        Manutencao manutencao = new Manutencao(
                empresa,
                veiculo,
                form.getTipo(),
                form.getDataPrevista(),
                form.getCusto(),
                form.getStatus(),
                form.getDataConclusao());

        return manutencaoRepository.save(manutencao);
    }

    /**
     * Altera tipo, data prevista e custo. O veiculo e o status nao mudam
     * pela edicao, e a manutencao concluida nao e editada.
     *
     * @throws LancamentoRecusadoException quando uma regra recusa a edicao
     */
    @Transactional
    public Manutencao editar(Long manutencaoId, ManutencaoEdicaoForm form, Long empresaId) {

        Manutencao manutencao = buscarNaEmpresa(manutencaoId, empresaId);

        if (manutencao.isConcluida()) {
            throw new LancamentoRecusadoException(MENSAGEM_JA_CONCLUIDA);
        }

        if (form.getTipo() == null || form.getDataPrevista() == null) {
            throw new LancamentoRecusadoException(
                    "Informe o tipo e a data prevista da manutenção.");
        }

        conferirCusto(form.getCusto());

        manutencao.alterarDados(form.getTipo(), form.getDataPrevista(), form.getCusto());
        return manutencaoRepository.save(manutencao);
    }

    /**
     * O botao Iniciar: AGENDADA vira EM_ANDAMENTO, e o veiculo vai para a
     * oficina. A regra e a mesma do cadastro EM_ANDAMENTO.
     *
     * @throws LancamentoRecusadoException quando uma regra recusa
     */
    @Transactional
    public Manutencao iniciar(Long manutencaoId, Long empresaId) {

        Manutencao manutencao = buscarNaEmpresa(manutencaoId, empresaId);

        // O status so anda para a frente.
        if (manutencao.isConcluida()) {
            throw new LancamentoRecusadoException(MENSAGEM_JA_CONCLUIDA);
        }
        if (manutencao.getStatus() == StatusManutencao.EM_ANDAMENTO) {
            throw new LancamentoRecusadoException("Esta manutenção já está em andamento.");
        }

        colocarNaOficina(manutencao.getVeiculo(), empresaId);

        manutencao.iniciar();
        return manutencaoRepository.save(manutencao);
    }

    /**
     * O botao Concluir (#008-RF02): grava a data de conclusao e o custo
     * informado (o mesmo "zero ou maior" do cadastro) e, se a
     * manutencao estava em andamento, devolve o veiculo para DISPONIVEL
     * (#008-RN004). Concluir uma AGENDADA nao mexe no veiculo: ele nunca
     * chegou a ir para a oficina por causa dela.
     *
     * @throws LancamentoRecusadoException quando uma regra recusa
     */
    @Transactional
    public Manutencao concluir(Long manutencaoId, ConclusaoManutencaoForm form, Long empresaId) {

        Manutencao manutencao = buscarNaEmpresa(manutencaoId, empresaId);

        if (manutencao.isConcluida()) {
            throw new LancamentoRecusadoException(MENSAGEM_JA_CONCLUIDA);
        }

        conferirDataDeConclusao(form.getDataConclusao());
        conferirCusto(form.getCusto());

        // Guardado ANTES de concluir, porque concluir() muda o status.
        boolean estavaEmAndamento = manutencao.getStatus() == StatusManutencao.EM_ANDAMENTO;

        manutencao.concluir(form.getDataConclusao(), form.getCusto());
        manutencaoRepository.save(manutencao);

        if (estavaEmAndamento) {
            veiculoService.marcarComoDisponivelAposManutencao(
                    manutencao.getVeiculo().getId(), empresaId);
        }

        return manutencao;
    }

    /* ==================================================================
       Auxiliares
       ================================================================== */

    /**
     * O que o cadastro EM_ANDAMENTO e o Iniciar tem em comum: nao pode haver
     * outra manutencao em andamento para o veiculo, e o veiculo precisa estar
     * DISPONIVEL. Quem confere o status do veiculo, e o muda para
     * EM_MANUTENCAO, e o VeiculoService.
     */
    private void colocarNaOficina(Veiculo veiculo, Long empresaId) {

        if (manutencaoRepository.existsByVeiculoIdAndEmpresaIdAndStatus(
                veiculo.getId(), empresaId, StatusManutencao.EM_ANDAMENTO)) {
            throw new LancamentoRecusadoException(
                    "O veículo " + veiculo.getNome() + " já tem uma manutenção em andamento."
                            + " Conclua essa manutenção antes de iniciar outra.");
        }

        veiculoService.marcarComoEmManutencao(veiculo.getId(), empresaId);
    }

    /** Custo e opcional; se vier, nao pode ser negativo. Zero e aceito (garantia). */
    private void conferirCusto(BigDecimal custo) {
        // compareTo, e nao equals: ver AbastecimentoService.exigirMaiorQueZero.
        if (custo != null && custo.compareTo(BigDecimal.ZERO) < 0) {
            throw new LancamentoRecusadoException("O custo não pode ser negativo.");
        }
    }

    /** A data de conclusao e obrigatoria e nao pode estar no futuro. */
    private void conferirDataDeConclusao(LocalDate dataConclusao) {
        if (dataConclusao == null) {
            throw new LancamentoRecusadoException(
                    "Informe a data de conclusão da manutenção.");
        }
        if (dataConclusao.isAfter(LocalDate.now())) {
            throw new LancamentoRecusadoException(
                    "A data de conclusão não pode estar no futuro. Confira o que foi"
                            + " informado.");
        }
    }

    /** A busca de todo metodo com id (regra 1). */
    private Manutencao buscarNaEmpresa(Long manutencaoId, Long empresaId) {
        return manutencaoRepository.findByIdAndEmpresaId(manutencaoId, empresaId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Manutenção não encontrada na empresa do usuário logado."));
    }
}
