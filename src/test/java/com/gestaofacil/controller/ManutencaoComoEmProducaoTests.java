package com.gestaofacil.controller;

import com.gestaofacil.model.Empresa;
import com.gestaofacil.model.Manutencao;
import com.gestaofacil.model.Perfil;
import com.gestaofacil.model.StatusVeiculo;
import com.gestaofacil.model.TipoCombustivel;
import com.gestaofacil.model.Usuario;
import com.gestaofacil.model.Veiculo;
import com.gestaofacil.repository.AnexoManutencaoRepository;
import com.gestaofacil.repository.EmpresaRepository;
import com.gestaofacil.repository.ManutencaoRepository;
import com.gestaofacil.repository.UsuarioRepository;
import com.gestaofacil.repository.VeiculoRepository;
import com.gestaofacil.security.UsuarioAutenticado;
import com.gestaofacil.service.ArmazenamentoDeAnexos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import org.springframework.util.FileSystemUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * O caminho inteiro do card #008 com o banco se comportando COMO EM
 * PRODUCAO: sem transacao aberta e com open-in-view=false.
 *
 * O motivo e o mesmo do UsoVeiculoComoEmProducaoTests: as telas mostram o
 * nome do veiculo de cada manutencao, um dado LAZY. Dentro da transacao dos
 * outros testes ele sempre carrega; aqui, sem o @EntityGraph, quebraria.
 *
 * Banco proprio, porque nada e desfeito no fim. O anexo gravado no disco e
 * apagado pelo @AfterEach, como no AnexoManutencaoTests.
 */
@SpringBootTest(properties = {
        "spring.jpa.open-in-view=false",
        "spring.datasource.url=jdbc:h2:mem:manutencao-producao;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
class ManutencaoComoEmProducaoTests {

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
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ArmazenamentoDeAnexos armazenamento;

    @Autowired
    private AnexoManutencaoRepository anexoRepository;

    @AfterEach
    void apagarArquivosGravados() throws IOException {
        FileSystemUtils.deleteRecursively(armazenamento.getDiretorioBase());
    }

    @Test
    @DisplayName("#008: cadastro, telas, Iniciar, Concluir e anexo sem transacao aberta")
    void caminhoInteiroSemTransacaoAberta() throws Exception {

        Empresa empresa = empresaRepository.save(
                new Empresa("Construtora Delta", "construtora-delta", "Obra", "Obras"));
        Usuario administrador = usuarioRepository.save(new Usuario(empresa, "Chefe da Delta",
                "chefe.delta", passwordEncoder.encode("senha-de-teste-123"),
                Perfil.ADMINISTRADOR));
        Veiculo veiculo = veiculoRepository.save(new Veiculo(empresa, "Caminhão da Delta", 2020,
                "00123456789", "ABC1D23", TipoCombustivel.DIESEL_S10));

        RequestPostProcessor comoAdministrador =
                user(new UsuarioAutenticado(administrador, empresa));

        mockMvc.perform(post("/manutencoes")
                        .param("veiculoId", veiculo.getId().toString())
                        .param("tipo", "PREVENTIVA")
                        .param("dataPrevista", LocalDate.now().toString())
                        .param("status", "AGENDADA")
                        .param("custo", "")
                        .with(csrf())
                        .with(comoAdministrador))
                .andExpect(redirectedUrl("/manutencoes"));

        Manutencao manutencao = manutencaoRepository
                .findByEmpresaIdOrderByDataPrevistaDescIdDesc(empresa.getId()).get(0);
        String base = "/manutencoes/" + manutencao.getId();

        // As telas que mostram o veiculo da manutencao.
        mockMvc.perform(get("/manutencoes").with(comoAdministrador))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Caminhão da Delta")));
        mockMvc.perform(get(base + "/editar").with(comoAdministrador))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Caminhão da Delta")));

        // Uma edicao recusada redesenha a tela com os mesmos dados.
        mockMvc.perform(post(base + "/editar")
                        .param("tipo", "PREVENTIVA")
                        .param("dataPrevista", LocalDate.now().toString())
                        .param("custo", "-5")
                        .with(csrf())
                        .with(comoAdministrador))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Caminhão da Delta")));

        mockMvc.perform(post(base + "/iniciar").with(csrf()).with(comoAdministrador))
                .andExpect(redirectedUrl("/manutencoes"));
        assertEquals(StatusVeiculo.EM_MANUTENCAO,
                veiculoRepository.findById(veiculo.getId()).orElseThrow().getStatus());

        mockMvc.perform(get(base + "/concluir").with(comoAdministrador))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Caminhão da Delta")));

        // Uma conclusao recusada tambem redesenha a tela.
        mockMvc.perform(post(base + "/concluir")
                        .param("dataConclusao", LocalDate.now().plusDays(1).toString())
                        .with(csrf())
                        .with(comoAdministrador))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Caminhão da Delta")));

        mockMvc.perform(post(base + "/concluir")
                        .param("dataConclusao", LocalDate.now().toString())
                        .with(csrf())
                        .with(comoAdministrador))
                .andExpect(redirectedUrl("/manutencoes"));
        assertEquals(StatusVeiculo.DISPONIVEL,
                veiculoRepository.findById(veiculo.getId()).orElseThrow().getStatus());

        // A tela de anexos tambem mostra o veiculo.
        mockMvc.perform(multipart(base + "/anexos")
                        .file(new MockMultipartFile("arquivo", "nota.pdf",
                                "application/pdf", new byte[]{1, 2, 3}))
                        .with(csrf())
                        .with(comoAdministrador))
                .andExpect(redirectedUrl(base + "/anexos"));
        mockMvc.perform(get(base + "/anexos").with(comoAdministrador))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Caminhão da Delta")))
                .andExpect(content().string(containsString("nota.pdf")));
    }

    @Test
    @DisplayName("#008-RF03: cancelar e excluir sem transacao aberta, apagando o arquivo")
    void cancelarEExcluirSemTransacaoAberta() throws Exception {

        // Dados diferentes do outro teste: este banco nao e desfeito.
        Empresa empresa = empresaRepository.save(
                new Empresa("Construtora Épsilon", "construtora-epsilon", "Obra", "Obras"));
        Usuario administrador = usuarioRepository.save(new Usuario(empresa, "Chefe da Épsilon",
                "chefe.epsilon", passwordEncoder.encode("senha-de-teste-123"),
                Perfil.ADMINISTRADOR));
        Veiculo veiculo = veiculoRepository.save(new Veiculo(empresa, "Caminhão da Épsilon",
                2020, "00123456780", "EPS1L00", TipoCombustivel.DIESEL_S10));

        RequestPostProcessor comoAdministrador =
                user(new UsuarioAutenticado(administrador, empresa));

        mockMvc.perform(post("/manutencoes")
                        .param("veiculoId", veiculo.getId().toString())
                        .param("tipo", "CORRETIVA")
                        .param("dataPrevista", LocalDate.now().toString())
                        .param("status", "EM_ANDAMENTO")
                        .param("custo", "")
                        .with(csrf())
                        .with(comoAdministrador))
                .andExpect(redirectedUrl("/manutencoes"));

        Manutencao manutencao = manutencaoRepository
                .findByEmpresaIdOrderByDataPrevistaDescIdDesc(empresa.getId()).get(0);
        String base = "/manutencoes/" + manutencao.getId();

        mockMvc.perform(multipart(base + "/anexos")
                        .file(new MockMultipartFile("arquivo", "orcamento.pdf",
                                "application/pdf", new byte[]{1, 2, 3}))
                        .with(csrf())
                        .with(comoAdministrador))
                .andExpect(redirectedUrl(base + "/anexos"));
        Path arquivo = armazenamento.caminhoDe(empresa.getId(), anexoRepository
                .findByEmpresaIdAndManutencaoIdOrderByDataRegistroDesc(
                        empresa.getId(), manutencao.getId())
                .get(0).getNomeArmazenado());
        assertTrue(Files.exists(arquivo));

        // Cancelar: a tela mostra o veiculo, e o POST devolve o veiculo.
        mockMvc.perform(get(base + "/cancelar").with(comoAdministrador))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Caminhão da Épsilon")));
        mockMvc.perform(post(base + "/cancelar").with(csrf()).with(comoAdministrador))
                .andExpect(redirectedUrl("/manutencoes"));
        assertEquals(StatusVeiculo.DISPONIVEL,
                veiculoRepository.findById(veiculo.getId()).orElseThrow().getStatus());

        // Excluir: a tela mostra o veiculo, e o POST apaga tudo, ja com commit.
        mockMvc.perform(get(base + "/excluir").with(comoAdministrador))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Caminhão da Épsilon")));
        mockMvc.perform(post(base + "/excluir").with(csrf()).with(comoAdministrador))
                .andExpect(redirectedUrl("/manutencoes"));

        assertFalse(manutencaoRepository.existsById(manutencao.getId()));
        assertTrue(anexoRepository.findByEmpresaIdAndManutencaoIdOrderByDataRegistroDesc(
                empresa.getId(), manutencao.getId()).isEmpty());
        assertFalse(Files.exists(arquivo));
    }
}
