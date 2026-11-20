package com.gestaofacil.controller;

import com.gestaofacil.model.AnexoManutencao;
import com.gestaofacil.model.Empresa;
import com.gestaofacil.model.Manutencao;
import com.gestaofacil.model.Perfil;
import com.gestaofacil.model.StatusManutencao;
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
import com.gestaofacil.service.RegrasDeAnexo;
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
import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Card #008-RN006: anexos da manutencao.
 *
 * Mesmo desenho do AnexoUsuarioTests: o arquivo e de mentira, mas a gravacao
 * no disco e de verdade, na pasta temporaria dos testes - por isso o
 * @AfterEach apaga a pasta.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AnexoManutencaoTests {

    private static final byte[] CONTEUDO_PDF = "%PDF-1.4 nota fiscal de teste".getBytes();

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
    private Usuario adminBeta;
    private Usuario motoristaAlfa;
    private Manutencao manutencaoAlfa;
    private Manutencao outraManutencaoAlfa;

    @BeforeEach
    void prepararDados() {
        alfa = empresaRepository.save(new Empresa("Alfa", "alfa-manutencao", "Obra", "Obras"));
        beta = empresaRepository.save(new Empresa("Beta", "beta-manutencao", "Obra", "Obras"));

        adminAlfa = criar(alfa, "chefe", Perfil.ADMINISTRADOR);
        adminBeta = criar(beta, "chefe.beta", Perfil.ADMINISTRADOR);
        motoristaAlfa = criar(alfa, "motorista", Perfil.MOTORISTA);

        Veiculo caminhao = veiculoRepository.save(new Veiculo(alfa, "Caminhão da Alfa", 2020,
                "00123456789", "ABC1D23", TipoCombustivel.DIESEL_S10));

        manutencaoAlfa = manutencaoRepository.save(new Manutencao(alfa, caminhao,
                TipoManutencao.CORRETIVA, LocalDate.now(), null, StatusManutencao.AGENDADA,
                null));
        outraManutencaoAlfa = manutencaoRepository.save(new Manutencao(alfa, caminhao,
                TipoManutencao.PREVENTIVA, LocalDate.now(), null, StatusManutencao.AGENDADA,
                null));
    }

    @AfterEach
    void apagarArquivosGravados() throws IOException {
        FileSystemUtils.deleteRecursively(armazenamento.getDiretorioBase());
    }

    @Test
    @DisplayName("#008-RN006: Administrador anexa um PDF e ele aparece na lista")
    void anexaPdf() throws Exception {
        mockMvc.perform(envio(manutencaoAlfa, arquivo("Nota fiscal.pdf", CONTEUDO_PDF))
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl(telaDeAnexos(manutencaoAlfa)))
                .andExpect(flash().attributeExists("mensagem"));

        List<AnexoManutencao> anexos = anexosDe(manutencaoAlfa);
        assertEquals(1, anexos.size());

        AnexoManutencao anexo = anexos.get(0);
        assertEquals("Nota fiscal.pdf", anexo.getNomeOriginal());
        assertEquals("application/pdf", anexo.getTipoConteudo());
        assertEquals(alfa.getId(), anexo.getEmpresa().getId());

        // Regra 5: o nome no disco e sorteado, nunca o enviado.
        assertNotEquals("Nota fiscal.pdf", anexo.getNomeArmazenado());
        assertTrue(Files.exists(armazenamento.caminhoDe(alfa.getId(), anexo.getNomeArmazenado())));

        mockMvc.perform(get(telaDeAnexos(manutencaoAlfa)).with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Nota fiscal.pdf")));
    }

    @Test
    @DisplayName("#008-RN006: manutencao CONCLUIDA tambem recebe anexo")
    void concluidaRecebeAnexo() throws Exception {
        manutencaoAlfa.concluir(LocalDate.now(), null);
        manutencaoRepository.save(manutencaoAlfa);

        mockMvc.perform(envio(manutencaoAlfa, arquivo("foto.JPG", new byte[]{1, 2, 3}))
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(flash().attributeExists("mensagem"));

        assertEquals("image/jpeg", anexosDe(manutencaoAlfa).get(0).getTipoConteudo());
    }

    @Test
    @DisplayName("#008-RN006: recusa anexo fora de PDF, JPG e PNG, com a mensagem do #003")
    void recusaTipoNaoAceito() throws Exception {
        mockMvc.perform(envio(manutencaoAlfa, arquivo("orcamento.xlsx", new byte[]{1, 2, 3}))
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl(telaDeAnexos(manutencaoAlfa)))
                .andExpect(flash().attribute("erro",
                        "Só é possível anexar arquivos PDF, JPG ou PNG."));

        assertTrue(anexosDe(manutencaoAlfa).isEmpty());
    }

    @Test
    @DisplayName("#008-RN006: recusa anexo acima de 5 MB")
    void recusaArquivoGrande() throws Exception {
        byte[] grande = new byte[(int) RegrasDeAnexo.TAMANHO_MAXIMO_EM_BYTES + 1];

        mockMvc.perform(envio(manutencaoAlfa, arquivo("scan.pdf", grande))
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(flash().attribute("erro", containsString("5 MB")));

        assertTrue(anexosDe(manutencaoAlfa).isEmpty());
    }

    @Test
    @DisplayName("#008-RN006: o download devolve o arquivo com o nome e o tipo originais")
    void baixaOArquivo() throws Exception {
        AnexoManutencao anexo = anexar(manutencaoAlfa, "Orçamento.pdf");

        byte[] recebido = mockMvc.perform(get(download(manutencaoAlfa, anexo))
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andReturn().getResponse().getContentAsByteArray();

        assertArrayEquals(CONTEUDO_PDF, recebido);
    }

    @Test
    @DisplayName("Regra 5: anexo nao e acessivel por link direto sem login")
    void downloadSemLoginVaiParaOLogin() throws Exception {
        AnexoManutencao anexo = anexar(manutencaoAlfa, "nota.pdf");

        mockMvc.perform(get(download(manutencaoAlfa, anexo)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    @DisplayName("Regra 1: Administrador de outra empresa nao ve, nao envia e nao baixa (404)")
    void outraEmpresaNaoAlcanca() throws Exception {
        AnexoManutencao anexo = anexar(manutencaoAlfa, "nota.pdf");
        RequestPostProcessor comoAdminBeta = comoUsuario(adminBeta, beta);

        mockMvc.perform(get(telaDeAnexos(manutencaoAlfa)).with(comoAdminBeta))
                .andExpect(status().isNotFound());

        mockMvc.perform(envio(manutencaoAlfa, arquivo("intruso.pdf", CONTEUDO_PDF))
                        .with(comoAdminBeta))
                .andExpect(status().isNotFound());

        mockMvc.perform(get(download(manutencaoAlfa, anexo)).with(comoAdminBeta))
                .andExpect(status().isNotFound());

        assertEquals(1, anexosDe(manutencaoAlfa).size());
    }

    @Test
    @DisplayName("O endereco de uma manutencao nao abre o anexo de outra")
    void anexoDeOutraManutencaoNaoAbre() throws Exception {
        AnexoManutencao anexo = anexar(manutencaoAlfa, "nota.pdf");

        mockMvc.perform(get(download(outraManutencaoAlfa, anexo))
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("#008-RN005: Motorista nao abre nem envia anexos de manutencao")
    void motoristaNaoAcessa() throws Exception {
        AnexoManutencao anexo = anexar(manutencaoAlfa, "nota.pdf");
        RequestPostProcessor comoMotorista = comoUsuario(motoristaAlfa, alfa);

        mockMvc.perform(get(telaDeAnexos(manutencaoAlfa)).with(comoMotorista))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(download(manutencaoAlfa, anexo)).with(comoMotorista))
                .andExpect(status().isForbidden());
        mockMvc.perform(envio(manutencaoAlfa, arquivo("nota2.pdf", CONTEUDO_PDF))
                        .with(comoMotorista))
                .andExpect(status().isForbidden());

        assertEquals(1, anexosDe(manutencaoAlfa).size());
    }

    @Test
    @DisplayName("#002-RN008: Operador leva 403 nos anexos de manutencao")
    void operadorNaoAcessa() throws Exception {
        Empresa equipe = empresaRepository.save(new Empresa("Equipe Gestão Fácil",
                Empresa.IDENTIFICADOR_DA_EQUIPE, "Centro de custo", "Centros de custo"));
        Usuario operador = criar(equipe, "jose.lopes", Perfil.OPERADOR);

        mockMvc.perform(get(telaDeAnexos(manutencaoAlfa)).with(comoUsuario(operador, equipe)))
                .andExpect(status().isForbidden());
    }

    /* ==================================================================
       Auxiliares
       ================================================================== */

    private AnexoManutencao anexar(Manutencao manutencao, String nome) throws Exception {
        mockMvc.perform(envio(manutencao, arquivo(nome, CONTEUDO_PDF))
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(flash().attributeExists("mensagem"));
        return anexosDe(manutencao).get(0);
    }

    private MockMultipartFile arquivo(String nome, byte[] conteudo) {
        return new MockMultipartFile("arquivo", nome, "application/octet-stream", conteudo);
    }

    private MockHttpServletRequestBuilder envio(Manutencao manutencao, MockMultipartFile arquivo) {
        return multipart(telaDeAnexos(manutencao)).file(arquivo).with(csrf());
    }

    private String telaDeAnexos(Manutencao manutencao) {
        return "/manutencoes/" + manutencao.getId() + "/anexos";
    }

    private String download(Manutencao manutencao, AnexoManutencao anexo) {
        return telaDeAnexos(manutencao) + "/" + anexo.getId();
    }

    private List<AnexoManutencao> anexosDe(Manutencao manutencao) {
        return anexoRepository.findByEmpresaIdAndManutencaoIdOrderByDataRegistroDesc(
                manutencao.getEmpresa().getId(), manutencao.getId());
    }

    private RequestPostProcessor comoUsuario(Usuario usuario, Empresa empresa) {
        return user(new UsuarioAutenticado(usuario, empresa));
    }

    private Usuario criar(Empresa empresa, String login, Perfil perfil) {
        return usuarioRepository.save(new Usuario(empresa, "Funcionário " + login, login,
                passwordEncoder.encode("senha-qualquer-123"), perfil));
    }
}
