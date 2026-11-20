package com.gestaofacil.controller;

import com.gestaofacil.model.AnexoManutencao;
import com.gestaofacil.model.Manutencao;
import com.gestaofacil.repository.ManutencaoRepository;
import com.gestaofacil.security.UsuarioAutenticado;
import com.gestaofacil.service.AnexoInvalidoException;
import com.gestaofacil.service.AnexoManutencaoService;
import com.gestaofacil.service.ArmazenamentoDeAnexos;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.file.Path;

/**
 * Anexos da manutencao (#008-RN006): listar, enviar e baixar.
 *
 * O mesmo desenho do AnexoUsuarioController. Os enderecos ficam debaixo de
 * /manutencoes/{id}, entao a linha /manutencoes/** do SecurityConfig ja os
 * protege (so Administrador).
 *
 * AS DUAS CONFERENCIAS DE CADA METODO
 * 1. a manutencao da URL e da empresa de quem esta logado (buscarManutencao);
 * 2. o anexo da URL e daquela manutencao, naquela empresa (buscarAnexo).
 * Qualquer uma que falhe responde 404.
 */
@Controller
@RequestMapping("/manutencoes/{manutencaoId}/anexos")
public class AnexoManutencaoController {

    private final ManutencaoRepository manutencaoRepository;
    private final AnexoManutencaoService anexoService;
    private final ArmazenamentoDeAnexos armazenamento;

    public AnexoManutencaoController(ManutencaoRepository manutencaoRepository,
                                     AnexoManutencaoService anexoService,
                                     ArmazenamentoDeAnexos armazenamento) {
        this.manutencaoRepository = manutencaoRepository;
        this.anexoService = anexoService;
        this.armazenamento = armazenamento;
    }

    /** A tela com os comprovantes da manutencao e o formulario de envio. */
    @GetMapping
    public String listar(@PathVariable Long manutencaoId,
                         @AuthenticationPrincipal UsuarioAutenticado logado,
                         Model model) {

        Manutencao manutencao = buscarManutencao(manutencaoId, logado);

        model.addAttribute("logado", logado);
        model.addAttribute("manutencao", manutencao);
        model.addAttribute("anexos", anexoService.listar(logado.getEmpresaId(), manutencaoId));
        return "manutencoes/anexos";
    }

    /**
     * Recebe o arquivo enviado. required = false pelo mesmo motivo do anexo
     * do funcionario: quem recusa o envio vazio e o service, com mensagem.
     */
    @PostMapping
    public String enviar(@PathVariable Long manutencaoId,
                         @RequestParam(name = "arquivo", required = false) MultipartFile arquivo,
                         @AuthenticationPrincipal UsuarioAutenticado logado,
                         RedirectAttributes atributos) {

        buscarManutencao(manutencaoId, logado);

        try {
            AnexoManutencao anexo = anexoService.anexar(arquivo, manutencaoId,
                    logado.getEmpresaId());
            atributos.addFlashAttribute("mensagem",
                    "Arquivo " + anexo.getNomeOriginal() + " anexado.");

        } catch (AnexoInvalidoException recusa) {
            atributos.addFlashAttribute("erro", recusa.getMessage());
        }

        return "redirect:/manutencoes/" + manutencaoId + "/anexos";
    }

    /**
     * Devolve o arquivo para o navegador (regra 5). E o unico caminho ate
     * ele: so chega aqui quem passou pelo login e pelo perfil, e a ficha e
     * buscada com a empresa antes de ler qualquer byte.
     */
    @GetMapping("/{anexoId}")
    public ResponseEntity<Resource> baixar(@PathVariable Long manutencaoId,
                                           @PathVariable Long anexoId,
                                           @AuthenticationPrincipal UsuarioAutenticado logado) {

        AnexoManutencao anexo = buscarAnexo(anexoId, manutencaoId, logado);

        Path caminho = armazenamento.caminhoDe(logado.getEmpresaId(), anexo.getNomeArmazenado());

        return RespostaDeDownload.doArquivo(caminho, anexo.getNomeOriginal(),
                anexo.getTipoConteudo());
    }

    /* ==================================================================
       Auxiliares - as duas conferencias, sempre com a empresa do logado
       ================================================================== */

    private Manutencao buscarManutencao(Long manutencaoId, UsuarioAutenticado logado) {
        return manutencaoRepository.findByIdAndEmpresaId(manutencaoId, logado.getEmpresaId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Manutenção não encontrada."));
    }

    private AnexoManutencao buscarAnexo(Long anexoId, Long manutencaoId,
                                        UsuarioAutenticado logado) {
        return anexoService.buscarNaEmpresa(anexoId, manutencaoId, logado.getEmpresaId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Anexo não encontrado."));
    }
}
