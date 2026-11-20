package com.gestaofacil.service;

import com.gestaofacil.controller.form.ConclusaoManutencaoForm;
import com.gestaofacil.controller.form.ManutencaoEdicaoForm;
import com.gestaofacil.controller.form.ManutencaoForm;
import com.gestaofacil.model.AnexoManutencao;
import com.gestaofacil.model.Empresa;
import com.gestaofacil.model.Manutencao;
import com.gestaofacil.model.StatusManutencao;
import com.gestaofacil.model.StatusVeiculo;
import com.gestaofacil.model.Veiculo;
import com.gestaofacil.repository.AnexoManutencaoRepository;
import com.gestaofacil.repository.EmpresaRepository;
import com.gestaofacil.repository.ManutencaoRepository;
import com.gestaofacil.repository.VeiculoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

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
 *   Cancelar (EM_ANDAMENTO) -> o veiculo volta a DISPONIVEL (RN016)
 *   Cancelar (AGENDADA)     -> o veiculo nao muda
 *   Excluir                 -> o veiculo nao muda (so AGENDADA ou CANCELADA)
 * Quem muda o status do veiculo e sempre o VeiculoService (regra 2).
 */
@Service
public class ManutencaoService {

    /** A recusa de toda acao sobre uma manutencao ja concluida. */
    public static final String MENSAGEM_JA_CONCLUIDA =
            "Esta manutenção já foi concluída e não pode mais ser alterada."
                    + " Ainda é possível enviar anexos.";

    /** A recusa de toda acao sobre uma manutencao cancelada (#008-RN017). */
    public static final String MENSAGEM_JA_CANCELADA =
            "Esta manutenção foi cancelada e não pode mais ser alterada."
                    + " Ainda é possível enviar anexos.";

    private final ManutencaoRepository manutencaoRepository;
    private final VeiculoRepository veiculoRepository;
    private final EmpresaRepository empresaRepository;
    private final VeiculoService veiculoService;
    private final AnexoManutencaoRepository anexoRepository;
    private final ArmazenamentoDeAnexos armazenamento;

    public ManutencaoService(ManutencaoRepository manutencaoRepository,
                             VeiculoRepository veiculoRepository,
                             EmpresaRepository empresaRepository,
                             VeiculoService veiculoService,
                             AnexoManutencaoRepository anexoRepository,
                             ArmazenamentoDeAnexos armazenamento) {
        this.manutencaoRepository = manutencaoRepository;
        this.veiculoRepository = veiculoRepository;
        this.empresaRepository = empresaRepository;
        this.veiculoService = veiculoService;
        this.anexoRepository = anexoRepository;
        this.armazenamento = armazenamento;
    }

    /**
     * A mensagem de recusa para uma manutencao que nao muda mais. O
     * controller tambem usa, para responder ja no GET das telas.
     */
    public static String mensagemDeEncerrada(Manutencao manutencao) {
        return manutencao.isCancelada() ? MENSAGEM_JA_CANCELADA : MENSAGEM_JA_CONCLUIDA;
    }

    /**
     * Por que esta manutencao nao pode ser excluida (#008-RN018). So faz
     * sentido quando podeSerExcluida() e falso; o controller tambem usa, no
     * GET da tela de confirmacao.
     */
    public static String mensagemDeNaoExcluir(Manutencao manutencao) {
        if (manutencao.getStatus() == StatusManutencao.EM_ANDAMENTO) {
            return "Esta manutenção está em andamento e não pode ser excluída. Cancele a"
                    + " manutenção antes de excluir.";
        }
        return "Manutenção concluída faz parte do histórico do veículo e não pode ser"
                + " excluída.";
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

        // #008-RN014: CANCELADA so existe pelo botao Cancelar. A tela nem
        // oferece a opcao; isto barra um POST montado a mao.
        if (form.getStatus() == StatusManutencao.CANCELADA) {
            throw new LancamentoRecusadoException(
                    "Uma manutenção não pode ser cadastrada como cancelada. Escolha outro"
                            + " status.");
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
     * pela edicao, e a manutencao concluida ou cancelada nao e editada.
     *
     * @throws LancamentoRecusadoException quando uma regra recusa a edicao
     */
    @Transactional
    public Manutencao editar(Long manutencaoId, ManutencaoEdicaoForm form, Long empresaId) {

        Manutencao manutencao = buscarNaEmpresa(manutencaoId, empresaId);

        recusarSeEncerrada(manutencao);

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
        recusarSeEncerrada(manutencao);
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

        recusarSeEncerrada(manutencao);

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

    /**
     * O botao Cancelar (#008-RF03 e RN016): a manutencao nao vai acontecer.
     *
     * Se ela estava em andamento, o veiculo sai da oficina sem o servico e
     * volta a DISPONIVEL pelo mesmo metodo da conclusao. Cancelar uma
     * AGENDADA nao mexe no veiculo, como concluir uma AGENDADA.
     *
     * @throws LancamentoRecusadoException quando a manutencao ja terminou
     */
    @Transactional
    public Manutencao cancelar(Long manutencaoId, Long empresaId) {

        Manutencao manutencao = buscarNaEmpresa(manutencaoId, empresaId);

        if (!manutencao.podeSerCancelada()) {
            throw new LancamentoRecusadoException(mensagemDeEncerrada(manutencao));
        }

        // Guardado ANTES de cancelar, pelo mesmo motivo do concluir.
        boolean estavaEmAndamento = manutencao.getStatus() == StatusManutencao.EM_ANDAMENTO;

        manutencao.cancelar();
        manutencaoRepository.save(manutencao);

        if (estavaEmAndamento) {
            veiculoService.marcarComoDisponivelAposManutencao(
                    manutencao.getVeiculo().getId(), empresaId);
        }

        return manutencao;
    }

    /**
     * O botao Excluir (#008-RF03 e RN018): apaga a manutencao e os anexos
     * dela, a ficha no banco e o arquivo no disco.
     *
     * A UNICA EXCECAO A REGRA 3
     * So se exclui manutencao que nao aconteceu: AGENDADA (cadastrada por
     * engano) ou CANCELADA. A CONCLUIDA tem custo e entra nos relatorios. A
     * EM_ANDAMENTO deixou o veiculo na oficina: apaga-la deixaria o veiculo
     * EM_MANUTENCAO sem motivo. Por isso ela precisa ser cancelada antes, e o
     * cancelamento devolve o veiculo.
     *
     * A ORDEM IMPORTA
     * 1) Confere tudo. Uma recusa aqui nao apagou nada.
     * 2) Apaga as linhas do banco (anexos primeiro, porque apontam para a
     *    manutencao) e chama flush(), que manda os DELETEs ao banco na hora.
     *    Se o banco recusar, a excecao sai aqui, a transacao volta atras e os
     *    arquivos continuam no disco.
     * 3) So entao apaga os arquivos. O disco nao participa da transacao: um
     *    arquivo apagado nao volta. Por isso ele e o ultimo passo.
     *
     * @return o nome do veiculo, para a mensagem da tela
     * @throws LancamentoRecusadoException quando o status nao permite excluir
     */
    @Transactional
    public String excluir(Long manutencaoId, Long empresaId) {

        Manutencao manutencao = buscarNaEmpresa(manutencaoId, empresaId);

        if (!manutencao.podeSerExcluida()) {
            throw new LancamentoRecusadoException(mensagemDeNaoExcluir(manutencao));
        }

        String nomeDoVeiculo = manutencao.getVeiculo().getNome();
        List<AnexoManutencao> anexos = anexoRepository
                .findByEmpresaIdAndManutencaoIdOrderByDataRegistroDesc(empresaId, manutencaoId);

        anexoRepository.deleteAll(anexos);
        manutencaoRepository.delete(manutencao);
        manutencaoRepository.flush();

        for (AnexoManutencao anexo : anexos) {
            armazenamento.apagar(empresaId, anexo.getNomeArmazenado());
        }

        return nomeDoVeiculo;
    }

    /* ==================================================================
       Auxiliares
       ================================================================== */

    /** Concluida ou cancelada nao muda mais (#008-RN013 e RN017). */
    private void recusarSeEncerrada(Manutencao manutencao) {
        if (manutencao.isEncerrada()) {
            throw new LancamentoRecusadoException(mensagemDeEncerrada(manutencao));
        }
    }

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
