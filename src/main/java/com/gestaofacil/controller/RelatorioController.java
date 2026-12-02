package com.gestaofacil.controller;

import com.gestaofacil.controller.form.RelatorioFiltroForm;
import com.gestaofacil.model.CentroCusto;
import com.gestaofacil.model.Perfil;
import com.gestaofacil.model.SituacaoSaida;
import com.gestaofacil.model.StatusManutencao;
import com.gestaofacil.model.TipoCombustivel;
import com.gestaofacil.model.TipoLancamento;
import com.gestaofacil.model.TipoManutencao;
import com.gestaofacil.model.Usuario;
import com.gestaofacil.model.Veiculo;
import com.gestaofacil.repository.CentroCustoRepository;
import com.gestaofacil.repository.UsuarioRepository;
import com.gestaofacil.repository.VeiculoRepository;
import com.gestaofacil.security.UsuarioAutenticado;
import com.gestaofacil.service.LancamentoRecusadoException;
import com.gestaofacil.service.RelatorioService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Relatorios de uso da frota, tela do Administrador (#009).
 *
 * QUEM PODE ENTRAR AQUI
 * So o Administrador (#009-RN003): o SecurityConfig exige
 * ROLE_ADMINISTRADOR para /relatorios/**.
 *
 * UMA ROTA SO, POR GET
 *   GET /relatorios   filtros em cima, relatorio embaixo
 * O relatorio so le, entao nao ha POST nem CSRF: os filtros vao na barra de
 * endereco. Por isso a RN014 importa aqui - qualquer um pode trocar o
 * veiculoId na URL, e um id de outra empresa responde 404.
 *
 * Na primeira visita, sem filtro nenhum, a tela ja mostra o relatorio do
 * mes atual com os tres tipos marcados.
 */
@Controller
@RequestMapping("/relatorios")
public class RelatorioController {

    private static final DateTimeFormatter DIA_MES_ANO = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final RelatorioService relatorioService;
    private final VeiculoRepository veiculoRepository;
    private final CentroCustoRepository centroCustoRepository;
    private final UsuarioRepository usuarioRepository;

    public RelatorioController(RelatorioService relatorioService,
                               VeiculoRepository veiculoRepository,
                               CentroCustoRepository centroCustoRepository,
                               UsuarioRepository usuarioRepository) {
        this.relatorioService = relatorioService;
        this.veiculoRepository = veiculoRepository;
        this.centroCustoRepository = centroCustoRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @GetMapping
    public String gerar(@AuthenticationPrincipal UsuarioAutenticado logado,
                        @Valid @ModelAttribute("filtro") RelatorioFiltroForm filtro,
                        BindingResult resultado,
                        Model model) {

        Long empresaId = logado.getEmpresaId();

        // #009-RN014: id de outra empresa (ou que nao existe) responde 404,
        // antes de qualquer outra coisa. Como no #006 ao #008.
        Veiculo veiculo = filtro.getVeiculoId() == null ? null
                : veiculoRepository.findByIdAndEmpresaId(filtro.getVeiculoId(), empresaId)
                        .orElseThrow(() -> naoEncontrado("Veículo não encontrado."));
        CentroCusto centroCusto = filtro.getCentroCustoId() == null ? null
                : centroCustoRepository.findByIdAndEmpresaId(filtro.getCentroCustoId(), empresaId)
                        .orElseThrow(() -> naoEncontrado("Cadastro não encontrado."));
        Usuario motorista = filtro.getMotoristaId() == null ? null
                : usuarioRepository.findByIdAndEmpresaId(filtro.getMotoristaId(), empresaId)
                        .orElseThrow(() -> naoEncontrado("Motorista não encontrado."));

        // #009-RN004: sem periodo, o mes atual. Fica no formulario, para a
        // tela mostrar as datas usadas.
        filtro.completarPeriodo(LocalDate.now());

        prepararTela(model, logado);

        if (resultado.hasErrors()) {
            return "relatorios/relatorio";
        }

        try {
            model.addAttribute("relatorio",
                    relatorioService.gerar(filtro, empresaId, logado.getRotuloCcSingular()));
            model.addAttribute("filtrosUsados",
                    descreverFiltros(filtro, veiculo, centroCusto, motorista, logado));

        } catch (LancamentoRecusadoException recusa) {
            model.addAttribute("erro", recusa.getMessage());
        }

        return "relatorios/relatorio";
    }

    /* ==================================================================
       Auxiliares
       ================================================================== */

    /**
     * As caixas de selecao. #009-RN006: veiculos, centros de custo e
     * motoristas vem TODOS, inclusive os desativados, para o historico
     * poder ser consultado. A tela marca os desativados com "(inativo)".
     */
    private void prepararTela(Model model, UsuarioAutenticado logado) {
        Long empresaId = logado.getEmpresaId();
        model.addAttribute("logado", logado);
        model.addAttribute("veiculos", veiculoRepository.findByEmpresaIdOrderByNome(empresaId));
        model.addAttribute("centrosDeCusto",
                centroCustoRepository.findByEmpresaIdOrderByNome(empresaId));
        model.addAttribute("motoristas",
                usuarioRepository.findByEmpresaIdAndPerfilOrderByNome(empresaId, Perfil.MOTORISTA));
        model.addAttribute("combustiveis", TipoCombustivel.paraSelecao());
        model.addAttribute("tiposDeLancamento", TipoLancamento.paraSelecao());
        model.addAttribute("situacoesDeSaida", SituacaoSaida.values());
        model.addAttribute("tiposDeManutencao", TipoManutencao.values());
        model.addAttribute("statusDeManutencao", StatusManutencao.values());
    }

    /**
     * Os filtros escolhidos, em texto, para o topo do relatorio. E o que
     * sobra dos filtros na versao impressa (#009-RF03), ja que o formulario
     * some na impressao.
     */
    private List<String> descreverFiltros(RelatorioFiltroForm filtro, Veiculo veiculo,
                                          CentroCusto centroCusto, Usuario motorista,
                                          UsuarioAutenticado logado) {
        List<String> filtros = new ArrayList<>();

        filtros.add("Período: " + filtro.getDataInicial().format(DIA_MES_ANO) + " a "
                + filtro.getDataFinal().format(DIA_MES_ANO));

        List<String> tipos = new ArrayList<>();
        for (TipoLancamento tipo : TipoLancamento.paraSelecao()) {
            if (filtro.incluiTipo(tipo)) {
                tipos.add(tipo.getRotulo());
            }
        }
        filtros.add("Lançamentos: " + String.join(", ", tipos));

        if (veiculo != null) {
            filtros.add("Veículo: " + veiculo.getNome() + " (" + veiculo.getPlacaFormatada() + ")");
        }
        if (filtro.getCombustivel() != null) {
            filtros.add("Combustível: " + filtro.getCombustivel().getRotulo());
        }
        if (motorista != null) {
            filtros.add("Motorista: " + motorista.getNome());
        }
        if (centroCusto != null) {
            filtros.add(logado.getRotuloCcSingular() + ": " + centroCusto.getNome());
        }
        if (filtro.getSituacaoSaida() != null) {
            filtros.add("Situação da saída: " + filtro.getSituacaoSaida().getRotulo());
        }
        if (filtro.getPosto() != null) {
            filtros.add("Posto: " + filtro.getPosto());
        }
        if (filtro.getTipoManutencao() != null) {
            filtros.add("Tipo de manutenção: " + filtro.getTipoManutencao().getRotulo());
        }
        if (filtro.getStatusManutencao() != null) {
            filtros.add("Status de manutenção: " + filtro.getStatusManutencao().getRotulo());
        }
        return filtros;
    }

    private static ResponseStatusException naoEncontrado(String mensagem) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, mensagem);
    }
}
