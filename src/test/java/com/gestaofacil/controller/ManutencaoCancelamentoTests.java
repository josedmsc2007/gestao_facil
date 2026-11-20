package com.gestaofacil.controller;

import com.gestaofacil.model.AnexoManutencao;
import com.gestaofacil.model.Empresa;
import com.gestaofacil.model.Manutencao;
import com.gestaofacil.model.Perfil;
import com.gestaofacil.model.StatusManutencao;
import com.gestaofacil.model.StatusVeiculo;
import com.gestaofacil.model.TipoCombustivel;
import com.gestaofacil.model.TipoManutencao;
import com.gestaofacil.model.Usuario;
import com.gestaofacil.model.Veiculo;
import com.gestaofacil.repository.AnexoManutencaoRepository;
import com.gestaofacil.repository.EmpresaRepository;
import com.gestaofacil.repository.ManutencaoRepository;
import com.gestaofacil.repository.UsuarioRepository;
import com.gestaofacil.repository.VeiculoRepository;
import com.gestaofacil.security.UsuarioAutenticado;
import com.gestaofacil.service.ArmazenamentoDeAnexos;
import com.gestaofacil.service.ManutencaoService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.FileSystemUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Card #008-RF03: cancelar e excluir manutencao.
 *
 * Mesmo desenho do ManutencaoTests (duas empresas, para a regra 1). Os
 * anexos sao gravados de verdade na pasta temporaria dos testes, porque a
 * exclusao precisa provar que o ARQUIVO sumiu, e nao so a linha do banco.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ManutencaoCancelamentoTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EmpresaRepository empresaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private VeiculoRepository veiculoRepository;

    @Autowired
    private ManutencaoRepository manutencaoRepository;

    @Autowired
    private AnexoManutencaoRepository anexoRepository;

    @Autowired
    private ArmazenamentoDeAnexos armazenamento;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Empresa alfa;
    private Empresa beta;

    private Usuario adminAlfa;
    private Usuario motoristaAlfa;
    private Usuario adminBeta;

    private Veiculo caminhaoDaAlfa;

    @BeforeEach
    void prepararDados() {
        alfa = empresaRepository.save(
                new Empresa("Construtora Alfa", "construtora-alfa", "Obra", "Obras"));
        beta = empresaRepository.save(
                new Empresa("Transportadora Beta", "transportadora-beta", "Rota", "Rotas"));

        adminAlfa = criarUsuario(alfa, "chefe.alfa", Perfil.ADMINISTRADOR);
        motoristaAlfa = criarUsuario(alfa, "motorista.alfa", Perfil.MOTORISTA);
        adminBeta = criarUsuario(beta, "chefe.beta", Perfil.ADMINISTRADOR);

        caminhaoDaAlfa = veiculoRepository.save(new Veiculo(alfa, "Caminhão da Alfa", 2020,
                "00123456789", "ABC1D23", TipoCombustivel.DIESEL_S10));
    }

    @AfterEach
    void apagarArquivosGravados() throws IOException {
        FileSystemUtils.deleteRecursively(armazenamento.getDiretorioBase());
    }

    /* ==================================================================
       Cancelar (#008-RN016 e RN017)
       ================================================================== */

    @Test
    @DisplayName("#008-RN016: cancelar AGENDADA grava CANCELADA e nao muda o veiculo")
    void cancelaAgendada() throws Exception {

        // O veiculo esta na rua: cancelar uma manutencao que nem comecou nao
        // pode devolve-lo para DISPONIVEL.
        mudarStatus(caminhaoDaAlfa, StatusVeiculo.EM_USO);
        Manutencao manutencao = criarManutencao(StatusManutencao.AGENDADA);

        mockMvc.perform(get(rota(manutencao, "cancelar")).with(comoAdminAlfa()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Caminhão da Alfa")))
                .andExpect(content().string(containsString("ainda não foi iniciada")));

        mockMvc.perform(post(rota(manutencao, "cancelar")).with(csrf()).with(comoAdminAlfa()))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attribute("mensagem",
                        "Manutenção cancelada: Caminhão da Alfa."));

        assertEquals(StatusManutencao.CANCELADA, statusDe(manutencao));
        assertEquals(StatusVeiculo.EM_USO, statusDe(caminhaoDaAlfa));
    }

    @Test
    @DisplayName("#008-RN016: cancelar EM_ANDAMENTO devolve o veiculo para DISPONIVEL")
    void cancelaEmAndamento() throws Exception {

        mudarStatus(caminhaoDaAlfa, StatusVeiculo.EM_MANUTENCAO);
        Manutencao manutencao = criarManutencao(StatusManutencao.EM_ANDAMENTO);

        mockMvc.perform(get(rota(manutencao, "cancelar")).with(comoAdminAlfa()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("volta a ficar")));

        mockMvc.perform(post(rota(manutencao, "cancelar")).with(csrf()).with(comoAdminAlfa()))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attribute("mensagem",
                        "Manutenção cancelada: Caminhão da Alfa está disponível de novo."));

        Manutencao depois = manutencaoRepository.findById(manutencao.getId()).orElseThrow();
        assertEquals(StatusManutencao.CANCELADA, depois.getStatus());
        assertEquals(null, depois.getDataConclusao());
        assertEquals(StatusVeiculo.DISPONIVEL, statusDe(caminhaoDaAlfa));
    }

    @Test
    @DisplayName("#008-RN016: cancelar CONCLUIDA e recusado, na tela e no POST")
    void naoCancelaConcluida() throws Exception {

        Manutencao concluida = criarConcluida();

        mockMvc.perform(get(rota(concluida, "cancelar")).with(comoAdminAlfa()))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attribute("erro", ManutencaoService.MENSAGEM_JA_CONCLUIDA));

        mockMvc.perform(post(rota(concluida, "cancelar")).with(csrf()).with(comoAdminAlfa()))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attribute("erro", ManutencaoService.MENSAGEM_JA_CONCLUIDA));

        assertEquals(StatusManutencao.CONCLUIDA, statusDe(concluida));
    }

    @Test
    @DisplayName("#008-RN017: CANCELADA nao e editada, iniciada, concluida nem cancelada de novo")
    void canceladaNaoMudaMais() throws Exception {

        Manutencao cancelada = criarManutencao(StatusManutencao.CANCELADA);
        String recusa = ManutencaoService.MENSAGEM_JA_CANCELADA;

        mockMvc.perform(get(rota(cancelada, "editar")).with(comoAdminAlfa()))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attribute("erro", recusa));
        mockMvc.perform(post(rota(cancelada, "editar"))
                        .param("tipo", "CORRETIVA")
                        .param("dataPrevista", LocalDate.now().toString())
                        .with(csrf()).with(comoAdminAlfa()))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attribute("erro", recusa));
        mockMvc.perform(post(rota(cancelada, "iniciar")).with(csrf()).with(comoAdminAlfa()))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attribute("erro", recusa));
        mockMvc.perform(get(rota(cancelada, "concluir")).with(comoAdminAlfa()))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attribute("erro", recusa));
        mockMvc.perform(post(rota(cancelada, "concluir"))
                        .param("dataConclusao", LocalDate.now().toString())
                        .with(csrf()).with(comoAdminAlfa()))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attribute("erro", recusa));
        mockMvc.perform(post(rota(cancelada, "cancelar")).with(csrf()).with(comoAdminAlfa()))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attribute("erro", recusa));

        Manutencao depois = manutencaoRepository.findById(cancelada.getId()).orElseThrow();
        assertEquals(StatusManutencao.CANCELADA, depois.getStatus());
        assertEquals(TipoManutencao.PREVENTIVA, depois.getTipo());
        assertEquals(null, depois.getDataConclusao());
        assertEquals(StatusVeiculo.DISPONIVEL, statusDe(caminhaoDaAlfa));
    }

    @Test
    @DisplayName("#008-RN017: CANCELADA ainda recebe anexo")
    void canceladaRecebeAnexo() throws Exception {

        Manutencao cancelada = criarManutencao(StatusManutencao.CANCELADA);

        mockMvc.perform(envioDeAnexo(cancelada, "orcamento.pdf"))
                .andExpect(redirectedUrl(rota(cancelada, "anexos")))
                .andExpect(flash().attributeExists("mensagem"));

        assertEquals(1, anexosDe(cancelada).size());
    }

    @Test
    @DisplayName("#008-RN014: o cadastro nao oferece nem aceita o status CANCELADA")
    void cadastroNaoAceitaCancelada() throws Exception {

        mockMvc.perform(get("/manutencoes/nova").with(comoAdminAlfa()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"AGENDADA\"")))
                .andExpect(content().string(not(containsString("value=\"CANCELADA\""))));

        mockMvc.perform(post("/manutencoes")
                        .param("veiculoId", caminhaoDaAlfa.getId().toString())
                        .param("tipo", "PREVENTIVA")
                        .param("dataPrevista", LocalDate.now().toString())
                        .param("status", "CANCELADA")
                        .param("custo", "")
                        .with(csrf()).with(comoAdminAlfa()))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("erro"));

        assertEquals(0, manutencaoRepository.count());
    }

    /* ==================================================================
       Excluir (#008-RN018)
       ================================================================== */

    @Test
    @DisplayName("#008-RN018: excluir AGENDADA apaga a manutencao, os anexos e os arquivos")
    void excluiAgendadaComAnexos() throws Exception {

        Manutencao agendada = criarManutencao(StatusManutencao.AGENDADA);
        mockMvc.perform(envioDeAnexo(agendada, "orcamento.pdf"));
        mockMvc.perform(envioDeAnexo(agendada, "foto.png"));
        List<Path> arquivos = arquivosDe(agendada);
        assertEquals(2, arquivos.size());
        arquivos.forEach(arquivo -> assertTrue(Files.exists(arquivo)));

        // A tela avisa que os anexos vao junto.
        mockMvc.perform(get(rota(agendada, "excluir")).with(comoAdminAlfa()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Caminhão da Alfa")))
                .andExpect(content().string(containsString("Os 2 anexos")));

        mockMvc.perform(post(rota(agendada, "excluir")).with(csrf()).with(comoAdminAlfa()))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attribute("mensagem",
                        "Manutenção excluída: Caminhão da Alfa."));

        assertFalse(manutencaoRepository.existsById(agendada.getId()));
        assertEquals(0, anexoRepository.count());
        arquivos.forEach(arquivo -> assertFalse(Files.exists(arquivo)));
        assertEquals(StatusVeiculo.DISPONIVEL, statusDe(caminhaoDaAlfa));
    }

    @Test
    @DisplayName("#008-RN018: excluir CANCELADA apaga a manutencao e o anexo")
    void excluiCancelada() throws Exception {

        Manutencao cancelada = criarManutencao(StatusManutencao.CANCELADA);
        mockMvc.perform(envioDeAnexo(cancelada, "orcamento.pdf"));
        Path arquivo = arquivosDe(cancelada).get(0);

        mockMvc.perform(post(rota(cancelada, "excluir")).with(csrf()).with(comoAdminAlfa()))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attributeExists("mensagem"));

        assertFalse(manutencaoRepository.existsById(cancelada.getId()));
        assertEquals(0, anexoRepository.count());
        assertFalse(Files.exists(arquivo));
    }

    @Test
    @DisplayName("#008-RN018: excluir EM_ANDAMENTO e recusado, pedindo para cancelar antes")
    void naoExcluiEmAndamento() throws Exception {

        mudarStatus(caminhaoDaAlfa, StatusVeiculo.EM_MANUTENCAO);
        Manutencao emAndamento = criarManutencao(StatusManutencao.EM_ANDAMENTO);
        mockMvc.perform(envioDeAnexo(emAndamento, "orcamento.pdf"));
        Path arquivo = arquivosDe(emAndamento).get(0);

        String recusa = ManutencaoService.mensagemDeNaoExcluir(emAndamento);
        assertTrue(recusa.contains("Cancele"));

        mockMvc.perform(get(rota(emAndamento, "excluir")).with(comoAdminAlfa()))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attribute("erro", recusa));
        mockMvc.perform(post(rota(emAndamento, "excluir")).with(csrf()).with(comoAdminAlfa()))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attribute("erro", recusa));

        assertEquals(StatusManutencao.EM_ANDAMENTO, statusDe(emAndamento));
        assertEquals(1, anexoRepository.count());
        assertTrue(Files.exists(arquivo));
        assertEquals(StatusVeiculo.EM_MANUTENCAO, statusDe(caminhaoDaAlfa));
    }

    @Test
    @DisplayName("#008-RN018: excluir CONCLUIDA e recusado, porque faz parte do historico")
    void naoExcluiConcluida() throws Exception {

        Manutencao concluida = criarConcluida();
        mockMvc.perform(envioDeAnexo(concluida, "nota.pdf"));
        Path arquivo = arquivosDe(concluida).get(0);

        String recusa = ManutencaoService.mensagemDeNaoExcluir(concluida);
        assertTrue(recusa.contains("histórico"));

        mockMvc.perform(get(rota(concluida, "excluir")).with(comoAdminAlfa()))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attribute("erro", recusa));
        mockMvc.perform(post(rota(concluida, "excluir")).with(csrf()).with(comoAdminAlfa()))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attribute("erro", recusa));

        assertTrue(manutencaoRepository.existsById(concluida.getId()));
        assertEquals(1, anexoRepository.count());
        assertTrue(Files.exists(arquivo));
    }

    /* ==================================================================
       Quem alcanca as acoes (regra 1, #008-RN005 e #002-RN008)
       ================================================================== */

    @Test
    @DisplayName("Regra 1: Administrador de outra empresa nao cancela nem exclui (404)")
    void outraEmpresaNaoAlcanca() throws Exception {

        mudarStatus(caminhaoDaAlfa, StatusVeiculo.EM_MANUTENCAO);
        Manutencao emAndamento = criarManutencao(StatusManutencao.EM_ANDAMENTO);
        Manutencao agendada = criarManutencao(StatusManutencao.AGENDADA);
        RequestPostProcessor comoAdminBeta = user(new UsuarioAutenticado(adminBeta, beta));

        mockMvc.perform(get(rota(emAndamento, "cancelar")).with(comoAdminBeta))
                .andExpect(status().isNotFound());
        mockMvc.perform(post(rota(emAndamento, "cancelar")).with(csrf()).with(comoAdminBeta))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(rota(agendada, "excluir")).with(comoAdminBeta))
                .andExpect(status().isNotFound());
        mockMvc.perform(post(rota(agendada, "excluir")).with(csrf()).with(comoAdminBeta))
                .andExpect(status().isNotFound());

        assertEquals(StatusManutencao.EM_ANDAMENTO, statusDe(emAndamento));
        assertEquals(StatusVeiculo.EM_MANUTENCAO, statusDe(caminhaoDaAlfa));
        assertTrue(manutencaoRepository.existsById(agendada.getId()));
    }

    @Test
    @DisplayName("#008-RN005: Motorista nao cancela nem exclui")
    void motoristaNaoAcessa() throws Exception {
        conferirQueLeva403(user(new UsuarioAutenticado(motoristaAlfa, alfa)));
    }

    @Test
    @DisplayName("#002-RN008: Operador nao cancela nem exclui")
    void operadorNaoAcessa() throws Exception {

        Empresa equipe = empresaRepository.save(new Empresa("Equipe Gestão Fácil",
                Empresa.IDENTIFICADOR_DA_EQUIPE, "Centro de custo", "Centros de custo"));
        Usuario operador = criarUsuario(equipe, "jose.lopes", Perfil.OPERADOR);

        conferirQueLeva403(user(new UsuarioAutenticado(operador, equipe)));
    }

    /* ==================================================================
       Telas
       ================================================================== */

    @Test
    @DisplayName("#008-RF03: a lista mostra Cancelar e Excluir conforme o status")
    void listaMostraBotoes() throws Exception {

        Manutencao agendada = criarManutencao(StatusManutencao.AGENDADA);
        Manutencao emAndamento = criarManutencao(StatusManutencao.EM_ANDAMENTO);
        Manutencao concluida = criarConcluida();
        Manutencao cancelada = criarManutencao(StatusManutencao.CANCELADA);

        mockMvc.perform(get("/manutencoes").with(comoAdminAlfa()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(">Cancelada</span>")))
                // AGENDADA: os dois
                .andExpect(content().string(containsString(rota(agendada, "cancelar"))))
                .andExpect(content().string(containsString(rota(agendada, "excluir"))))
                // EM_ANDAMENTO: so cancelar
                .andExpect(content().string(containsString(rota(emAndamento, "cancelar"))))
                .andExpect(content().string(not(containsString(rota(emAndamento, "excluir")))))
                // CONCLUIDA: nenhum dos dois
                .andExpect(content().string(not(containsString(rota(concluida, "cancelar")))))
                .andExpect(content().string(not(containsString(rota(concluida, "excluir")))))
                // CANCELADA: so excluir e anexos
                .andExpect(content().string(containsString(rota(cancelada, "excluir"))))
                .andExpect(content().string(containsString(rota(cancelada, "anexos"))))
                .andExpect(content().string(not(containsString(rota(cancelada, "cancelar")))))
                .andExpect(content().string(not(containsString(rota(cancelada, "editar")))))
                .andExpect(content().string(not(containsString(rota(cancelada, "iniciar")))))
                .andExpect(content().string(not(containsString(rota(cancelada, "concluir")))));
    }

    @Test
    @DisplayName("Regra 6: as telas de confirmacao trazem o aviso de conexao e nao tem rotulo fixo")
    void telasDeConfirmacao() throws Exception {

        Veiculo daBeta = veiculoRepository.save(new Veiculo(beta, "Caminhão da Beta", 2020,
                "99988877766", "XYZ9876", TipoCombustivel.DIESEL_S10));
        Manutencao manutencao = manutencaoRepository.save(new Manutencao(beta, daBeta,
                TipoManutencao.PREVENTIVA, LocalDate.now(), null, StatusManutencao.AGENDADA,
                null));
        RequestPostProcessor comoAdminBeta = user(new UsuarioAutenticado(adminBeta, beta));

        for (String acao : List.of("cancelar", "excluir")) {
            mockMvc.perform(get(rota(manutencao, acao)).with(comoAdminBeta))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("id=\"aviso-sem-conexao\"")))
                    .andExpect(content().string(containsString("data-exige-conexao")))
                    .andExpect(content().string(containsString("/js/aviso-sem-conexao.js")))
                    .andExpect(content().string(not(containsString("Obra"))));
        }
    }

    /* ==================================================================
       Auxiliares
       ================================================================== */

    private void conferirQueLeva403(RequestPostProcessor quem) throws Exception {

        Manutencao agendada = criarManutencao(StatusManutencao.AGENDADA);

        for (String acao : List.of("cancelar", "excluir")) {
            mockMvc.perform(get(rota(agendada, acao)).with(quem))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post(rota(agendada, acao)).with(csrf()).with(quem))
                    .andExpect(status().isForbidden());
        }

        assertEquals(StatusManutencao.AGENDADA, statusDe(agendada));
    }

    private RequestPostProcessor comoAdminAlfa() {
        return user(new UsuarioAutenticado(adminAlfa, alfa));
    }

    private String rota(Manutencao manutencao, String acao) {
        return "/manutencoes/" + manutencao.getId() + "/" + acao;
    }

    /** Envia o anexo pela tela, como o Administrador faria. */
    private MockHttpServletRequestBuilder envioDeAnexo(Manutencao manutencao, String nome) {
        return multipart(rota(manutencao, "anexos"))
                .file(new MockMultipartFile("arquivo", nome, "application/octet-stream",
                        "conteudo de teste".getBytes()))
                .with(csrf())
                .with(comoAdminAlfa());
    }

    private List<AnexoManutencao> anexosDe(Manutencao manutencao) {
        return anexoRepository.findByEmpresaIdAndManutencaoIdOrderByDataRegistroDesc(
                manutencao.getEmpresa().getId(), manutencao.getId());
    }

    /** Onde estao, no disco, os arquivos dos anexos da manutencao. */
    private List<Path> arquivosDe(Manutencao manutencao) {
        return anexosDe(manutencao).stream()
                .map(anexo -> armazenamento.caminhoDe(alfa.getId(), anexo.getNomeArmazenado()))
                .toList();
    }

    /** Grava direto no banco, sem passar pelas regras: o veiculo nao muda. */
    private Manutencao criarManutencao(StatusManutencao status) {
        return manutencaoRepository.save(new Manutencao(alfa, caminhaoDaAlfa,
                TipoManutencao.PREVENTIVA, LocalDate.now(), null, status, null));
    }

    private Manutencao criarConcluida() {
        return manutencaoRepository.save(new Manutencao(alfa, caminhaoDaAlfa,
                TipoManutencao.PREVENTIVA, LocalDate.now().minusDays(5), null,
                StatusManutencao.CONCLUIDA, LocalDate.now().minusDays(1)));
    }

    private void mudarStatus(Veiculo veiculo, StatusVeiculo status) {
        veiculo.setStatus(status);
        veiculoRepository.save(veiculo);
    }

    private StatusVeiculo statusDe(Veiculo veiculo) {
        return veiculoRepository.findById(veiculo.getId()).orElseThrow().getStatus();
    }

    private StatusManutencao statusDe(Manutencao manutencao) {
        return manutencaoRepository.findById(manutencao.getId()).orElseThrow().getStatus();
    }

    private Usuario criarUsuario(Empresa empresa, String login, Perfil perfil) {
        return usuarioRepository.save(new Usuario(empresa, "Funcionário " + login, login,
                passwordEncoder.encode("senha-de-teste-123"), perfil));
    }
}
