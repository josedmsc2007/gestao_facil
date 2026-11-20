package com.gestaofacil.controller;

import com.gestaofacil.controller.form.ConclusaoManutencaoForm;
import com.gestaofacil.controller.form.DecimalComVirgulaEditor;
import com.gestaofacil.controller.form.ManutencaoEdicaoForm;
import com.gestaofacil.controller.form.ManutencaoForm;
import com.gestaofacil.model.Manutencao;
import com.gestaofacil.model.StatusManutencao;
import com.gestaofacil.model.StatusVeiculo;
import com.gestaofacil.model.TipoManutencao;
import com.gestaofacil.model.Veiculo;
import com.gestaofacil.repository.ManutencaoRepository;
import com.gestaofacil.repository.VeiculoRepository;
import com.gestaofacil.security.UsuarioAutenticado;
import com.gestaofacil.service.AnexoManutencaoService;
import com.gestaofacil.service.LancamentoRecusadoException;
import com.gestaofacil.service.ManutencaoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Controle de manutencoes, tela do Administrador (#008).
 *
 * QUEM PODE ENTRAR AQUI
 * So o Administrador (#008-RN005): o SecurityConfig exige
 * ROLE_ADMINISTRADOR para /manutencoes/**. Os anexos, em
 * /manutencoes/{id}/anexos, ficam no AnexoManutencaoController e ja estao
 * cobertos pela mesma linha.
 *
 * DE ONDE VEM A EMPRESA
 * Sempre de "logado". Toda rota com {id} comeca por buscarNaEmpresa, com 404
 * para o que nao for da empresa (regra 1), como no VeiculoEmUsoController.
 *
 * AS ROTAS
 *   GET  /manutencoes                lista
 *   GET  /manutencoes/nova           formulario de cadastro
 *   POST /manutencoes                grava o cadastro
 *   GET  /manutencoes/{id}/editar    formulario de edicao
 *   POST /manutencoes/{id}/editar    grava a edicao
 *   POST /manutencoes/{id}/iniciar   AGENDADA vira EM_ANDAMENTO
 *   GET  /manutencoes/{id}/concluir  tela de confirmacao, com a data
 *   POST /manutencoes/{id}/concluir  grava a conclusao
 *   GET  /manutencoes/{id}/cancelar  tela de confirmacao do cancelamento
 *   POST /manutencoes/{id}/cancelar  AGENDADA ou EM_ANDAMENTO vira CANCELADA
 *   GET  /manutencoes/{id}/excluir   tela de confirmacao da exclusao
 *   POST /manutencoes/{id}/excluir   apaga a manutencao e os anexos dela
 */
@Controller
@RequestMapping("/manutencoes")
public class ManutencaoController {

    private final ManutencaoRepository manutencaoRepository;
    private final VeiculoRepository veiculoRepository;
    private final ManutencaoService manutencaoService;
    private final AnexoManutencaoService anexoService;

    public ManutencaoController(ManutencaoRepository manutencaoRepository,
                                VeiculoRepository veiculoRepository,
                                ManutencaoService manutencaoService,
                                AnexoManutencaoService anexoService) {
        this.manutencaoRepository = manutencaoRepository;
        this.veiculoRepository = veiculoRepository;
        this.manutencaoService = manutencaoService;
        this.anexoService = anexoService;
    }

    /** Faz o custo aceitar virgula, como os campos do abastecimento (#007). */
    @InitBinder
    public void aceitarVirgula(WebDataBinder binder) {
        binder.registerCustomEditor(BigDecimal.class, new DecimalComVirgulaEditor());
    }

    /** As manutencoes da empresa de quem esta logado. */
    @GetMapping
    public String listar(@AuthenticationPrincipal UsuarioAutenticado logado, Model model) {
        model.addAttribute("logado", logado);
        model.addAttribute("manutencoes", manutencaoRepository
                .findByEmpresaIdOrderByDataPrevistaDescIdDesc(logado.getEmpresaId()));
        return "manutencoes/lista";
    }

    /* ==================================================================
       Cadastro (#008-RF01)
       ================================================================== */

    /** O formulario, com a data prevista de hoje como sugestao. */
    @GetMapping("/nova")
    public String nova(@AuthenticationPrincipal UsuarioAutenticado logado, Model model) {

        ManutencaoForm manutencaoForm = new ManutencaoForm();
        manutencaoForm.setDataPrevista(LocalDate.now());

        model.addAttribute("manutencaoForm", manutencaoForm);
        return prepararCadastro(model, logado);
    }

    /**
     * Recebe o cadastro. @Valid confere os obrigatorios (#008-RN001); as
     * demais regras sao do ManutencaoService.
     */
    @PostMapping
    public String cadastrar(@AuthenticationPrincipal UsuarioAutenticado logado,
                            @Valid @ModelAttribute ManutencaoForm manutencaoForm,
                            BindingResult resultado,
                            Model model,
                            RedirectAttributes atributos) {

        if (resultado.hasErrors()) {
            return prepararCadastro(model, logado);
        }

        // Regra 1: veiculo de outra empresa (ou que nao existe) responde 404,
        // como no #006 e no #007.
        Veiculo veiculo = veiculoRepository
                .findByIdAndEmpresaId(manutencaoForm.getVeiculoId(), logado.getEmpresaId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Veículo não encontrado."));

        try {
            manutencaoService.cadastrar(manutencaoForm, logado.getEmpresaId());

        } catch (LancamentoRecusadoException recusa) {
            model.addAttribute("erro", recusa.getMessage());
            return prepararCadastro(model, logado);
        }

        atributos.addFlashAttribute("mensagem",
                "Manutenção registrada: " + veiculo.getNome() + " ("
                        + veiculo.getPlacaFormatada() + ").");
        return "redirect:/manutencoes";
    }

    /* ==================================================================
       Edicao
       ================================================================== */

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id,
                         @AuthenticationPrincipal UsuarioAutenticado logado,
                         Model model,
                         RedirectAttributes atributos) {

        Manutencao manutencao = buscarNaEmpresa(id, logado);

        if (manutencao.isEncerrada()) {
            atributos.addFlashAttribute("erro", ManutencaoService.mensagemDeEncerrada(manutencao));
            return "redirect:/manutencoes";
        }

        ManutencaoEdicaoForm manutencaoForm = new ManutencaoEdicaoForm();
        manutencaoForm.setTipo(manutencao.getTipo());
        manutencaoForm.setDataPrevista(manutencao.getDataPrevista());
        manutencaoForm.setCusto(manutencao.getCusto());

        model.addAttribute("manutencaoForm", manutencaoForm);
        return prepararEdicao(model, logado, manutencao);
    }

    /**
     * Recebe a edicao. O formulario e o ManutencaoEdicaoForm, que nao tem
     * veiculo nem status: mesmo que alguem os envie, nao ha onde caiam.
     */
    @PostMapping("/{id}/editar")
    public String salvarEdicao(@PathVariable Long id,
                               @AuthenticationPrincipal UsuarioAutenticado logado,
                               @Valid @ModelAttribute("manutencaoForm")
                               ManutencaoEdicaoForm manutencaoForm,
                               BindingResult resultado,
                               Model model,
                               RedirectAttributes atributos) {

        Manutencao manutencao = buscarNaEmpresa(id, logado);

        if (manutencao.isEncerrada()) {
            atributos.addFlashAttribute("erro", ManutencaoService.mensagemDeEncerrada(manutencao));
            return "redirect:/manutencoes";
        }

        if (resultado.hasErrors()) {
            return prepararEdicao(model, logado, manutencao);
        }

        try {
            manutencaoService.editar(id, manutencaoForm, logado.getEmpresaId());

        } catch (LancamentoRecusadoException recusa) {
            model.addAttribute("erro", recusa.getMessage());
            return prepararEdicao(model, logado, manutencao);
        }

        atributos.addFlashAttribute("mensagem", "Manutenção atualizada: "
                + manutencao.getVeiculo().getNome() + ".");
        return "redirect:/manutencoes";
    }

    /* ==================================================================
       Iniciar e concluir
       ================================================================== */

    /**
     * O botao Iniciar. E POST, como toda acao que altera dados. A recusa
     * (veiculo em uso, por exemplo) volta para a lista como aviso vermelho.
     */
    @PostMapping("/{id}/iniciar")
    public String iniciar(@PathVariable Long id,
                          @AuthenticationPrincipal UsuarioAutenticado logado,
                          RedirectAttributes atributos) {

        Manutencao manutencao = buscarNaEmpresa(id, logado);

        try {
            manutencaoService.iniciar(id, logado.getEmpresaId());

        } catch (LancamentoRecusadoException recusa) {
            atributos.addFlashAttribute("erro", recusa.getMessage());
            return "redirect:/manutencoes";
        }

        atributos.addFlashAttribute("mensagem", "Manutenção iniciada: "
                + manutencao.getVeiculo().getNome() + " está em manutenção.");
        return "redirect:/manutencoes";
    }

    /**
     * #008-RF02: a tela de confirmacao, no molde do encerramento de saida do
     * #006. Um clique na lista so abre esta tela; quem grava e o POST.
     */
    @GetMapping("/{id}/concluir")
    public String confirmarConclusao(@PathVariable Long id,
                                     @AuthenticationPrincipal UsuarioAutenticado logado,
                                     Model model,
                                     RedirectAttributes atributos) {

        Manutencao manutencao = buscarNaEmpresa(id, logado);

        if (manutencao.isEncerrada()) {
            atributos.addFlashAttribute("erro", ManutencaoService.mensagemDeEncerrada(manutencao));
            return "redirect:/manutencoes";
        }

        // Sugestoes editaveis: a data de hoje e o custo ja cadastrado.
        ConclusaoManutencaoForm conclusaoForm = new ConclusaoManutencaoForm();
        conclusaoForm.setDataConclusao(LocalDate.now());
        conclusaoForm.setCusto(manutencao.getCusto());

        model.addAttribute("conclusaoForm", conclusaoForm);
        return prepararConclusao(model, logado, manutencao);
    }

    @PostMapping("/{id}/concluir")
    public String concluir(@PathVariable Long id,
                           @AuthenticationPrincipal UsuarioAutenticado logado,
                           @Valid @ModelAttribute("conclusaoForm")
                           ConclusaoManutencaoForm conclusaoForm,
                           BindingResult resultado,
                           Model model,
                           RedirectAttributes atributos) {

        Manutencao manutencao = buscarNaEmpresa(id, logado);

        if (manutencao.isEncerrada()) {
            atributos.addFlashAttribute("erro", ManutencaoService.mensagemDeEncerrada(manutencao));
            return "redirect:/manutencoes";
        }

        if (resultado.hasErrors()) {
            return prepararConclusao(model, logado, manutencao);
        }

        // Guardado antes: depois de concluir, o status ja e CONCLUIDA.
        boolean estavaEmAndamento = manutencao.getStatus() == StatusManutencao.EM_ANDAMENTO;

        try {
            manutencaoService.concluir(id, conclusaoForm, logado.getEmpresaId());

        } catch (LancamentoRecusadoException recusa) {
            model.addAttribute("erro", recusa.getMessage());
            return prepararConclusao(model, logado, manutencao);
        }

        String nomeDoVeiculo = manutencao.getVeiculo().getNome();
        atributos.addFlashAttribute("mensagem", estavaEmAndamento
                ? "Manutenção concluída: " + nomeDoVeiculo + " está disponível de novo."
                : "Manutenção concluída: " + nomeDoVeiculo + ".");
        return "redirect:/manutencoes";
    }

    /* ==================================================================
       Cancelar e excluir (#008-RF03)

       Os dois no molde do Concluir: o botao da lista e um link que so abre
       a tela de confirmacao, e quem grava e o POST dela. A tela nao tem
       campo nenhum, entao uma recusa volta para a lista, como no Iniciar.
       ================================================================== */

    /** #008-RN016: a tela de confirmacao do cancelamento. */
    @GetMapping("/{id}/cancelar")
    public String confirmarCancelamento(@PathVariable Long id,
                                        @AuthenticationPrincipal UsuarioAutenticado logado,
                                        Model model,
                                        RedirectAttributes atributos) {

        Manutencao manutencao = buscarNaEmpresa(id, logado);

        if (!manutencao.podeSerCancelada()) {
            atributos.addFlashAttribute("erro", ManutencaoService.mensagemDeEncerrada(manutencao));
            return "redirect:/manutencoes";
        }

        model.addAttribute("logado", logado);
        model.addAttribute("manutencao", manutencao);
        return "manutencoes/cancelar";
    }

    @PostMapping("/{id}/cancelar")
    public String cancelar(@PathVariable Long id,
                           @AuthenticationPrincipal UsuarioAutenticado logado,
                           RedirectAttributes atributos) {

        Manutencao manutencao = buscarNaEmpresa(id, logado);

        // Guardado antes: depois de cancelar, o status ja e CANCELADA.
        boolean estavaEmAndamento = manutencao.getStatus() == StatusManutencao.EM_ANDAMENTO;

        try {
            manutencaoService.cancelar(id, logado.getEmpresaId());

        } catch (LancamentoRecusadoException recusa) {
            atributos.addFlashAttribute("erro", recusa.getMessage());
            return "redirect:/manutencoes";
        }

        String nomeDoVeiculo = manutencao.getVeiculo().getNome();
        atributos.addFlashAttribute("mensagem", estavaEmAndamento
                ? "Manutenção cancelada: " + nomeDoVeiculo + " está disponível de novo."
                : "Manutenção cancelada: " + nomeDoVeiculo + ".");
        return "redirect:/manutencoes";
    }

    /**
     * #008-RN018: a tela de confirmacao da exclusao. Mostra quantos anexos
     * vao junto, porque eles tambem serao apagados.
     */
    @GetMapping("/{id}/excluir")
    public String confirmarExclusao(@PathVariable Long id,
                                    @AuthenticationPrincipal UsuarioAutenticado logado,
                                    Model model,
                                    RedirectAttributes atributos) {

        Manutencao manutencao = buscarNaEmpresa(id, logado);

        if (!manutencao.podeSerExcluida()) {
            atributos.addFlashAttribute("erro",
                    ManutencaoService.mensagemDeNaoExcluir(manutencao));
            return "redirect:/manutencoes";
        }

        model.addAttribute("logado", logado);
        model.addAttribute("manutencao", manutencao);
        model.addAttribute("quantidadeDeAnexos",
                anexoService.listar(logado.getEmpresaId(), id).size());
        return "manutencoes/excluir";
    }

    @PostMapping("/{id}/excluir")
    public String excluir(@PathVariable Long id,
                          @AuthenticationPrincipal UsuarioAutenticado logado,
                          RedirectAttributes atributos) {

        // A busca vem antes do service so para responder 404 a outra empresa.
        buscarNaEmpresa(id, logado);

        try {
            String nomeDoVeiculo = manutencaoService.excluir(id, logado.getEmpresaId());
            atributos.addFlashAttribute("mensagem",
                    "Manutenção excluída: " + nomeDoVeiculo + ".");

        } catch (LancamentoRecusadoException recusa) {
            atributos.addFlashAttribute("erro", recusa.getMessage());
        }

        return "redirect:/manutencoes";
    }

    /* ==================================================================
       Auxiliares
       ================================================================== */

    /**
     * Busca a manutencao CONFERINDO A EMPRESA (regra 1) e responde 404
     * quando ela nao existe para esta empresa.
     */
    private Manutencao buscarNaEmpresa(Long id, UsuarioAutenticado logado) {
        return manutencaoRepository.findByIdAndEmpresaId(id, logado.getEmpresaId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Manutenção não encontrada."));
    }

    /**
     * O cadastro oferece so os veiculos ativos (#008-RN005). Os EM_USO e
     * EM_MANUTENCAO entram, porque podem receber uma manutencao AGENDADA.
     */
    private String prepararCadastro(Model model, UsuarioAutenticado logado) {
        model.addAttribute("veiculos", veiculoRepository.findByEmpresaIdAndStatusNotOrderByNome(
                logado.getEmpresaId(), StatusVeiculo.INATIVO));
        // Sem CANCELADA: ela so existe pelo botao Cancelar.
        model.addAttribute("statusPossiveis", StatusManutencao.escolhiveisNoCadastro());
        return prepararFormulario(model, logado, "Nova manutenção");
    }

    /** Na edicao o veiculo e o status so aparecem; por isso vai a manutencao. */
    private String prepararEdicao(Model model, UsuarioAutenticado logado,
                                  Manutencao manutencao) {
        model.addAttribute("manutencao", manutencao);
        return prepararFormulario(model, logado, "Editar manutenção");
    }

    private String prepararFormulario(Model model, UsuarioAutenticado logado, String titulo) {
        model.addAttribute("logado", logado);
        model.addAttribute("tituloDaTela", titulo);
        model.addAttribute("tipos", TipoManutencao.values());
        return "manutencoes/formulario";
    }

    private String prepararConclusao(Model model, UsuarioAutenticado logado,
                                     Manutencao manutencao) {
        model.addAttribute("logado", logado);
        model.addAttribute("manutencao", manutencao);
        return "manutencoes/concluir";
    }
}
