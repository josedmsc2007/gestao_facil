package com.gestaofacil.controller;

import com.gestaofacil.model.CentroCusto;
import com.gestaofacil.model.Empresa;
import com.gestaofacil.model.Perfil;
import com.gestaofacil.model.Usuario;
import com.gestaofacil.repository.CentroCustoRepository;
import com.gestaofacil.repository.EmpresaRepository;
import com.gestaofacil.repository.UsuarioRepository;
import com.gestaofacil.security.UsuarioAutenticado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Card #010: estado e cidade pela lista de municipios (RF01, RF02, RN001 a
 * RN006) e codigo opcional (RF08, RN028 e RN029) no centro de custo.
 *
 * A empresa Beta usa o rotulo "Rota": se algum texto novo escrevesse o rotulo
 * da Alfa fixo, a tela da Beta o mostraria (regra 6).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CentroCustoCidadeECodigoTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EmpresaRepository empresaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private CentroCustoRepository centroCustoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Empresa alfa;
    private Empresa beta;
    private Usuario adminAlfa;
    private Usuario adminBeta;
    private Empresa equipe;
    private Usuario operador;

    @BeforeEach
    void prepararDados() {
        alfa = empresaRepository.save(new Empresa("Construtora Alfa", "construtora-alfa",
                "Obra", "Obras"));
        beta = empresaRepository.save(new Empresa("Transportadora Beta", "transportadora-beta",
                "Rota", "Rotas"));
        equipe = empresaRepository.findByIdentificador(Empresa.IDENTIFICADOR_DA_EQUIPE)
                .orElseGet(() -> empresaRepository.save(new Empresa("Equipe",
                        Empresa.IDENTIFICADOR_DA_EQUIPE, "Centro de custo", "Centros de custo")));

        adminAlfa = criarUsuario(alfa, "chefe.alfa", "Chefe da Alfa", Perfil.ADMINISTRADOR);
        adminBeta = criarUsuario(beta, "chefe.beta", "Chefe da Beta", Perfil.ADMINISTRADOR);
        operador = criarUsuario(equipe, "operador.teste", "Operador", Perfil.OPERADOR);
    }

    /* ==================================================================
       #010-RF02 e RN002: a cidade precisa ser do estado escolhido
       ================================================================== */

    @Test
    @DisplayName("#010-RN002: cidade do estado escolhido e aceita")
    void cidadeDoEstadoEAceita() throws Exception {

        mockMvc.perform(cadastro("Residencial Norte", "Cotriguaçu", "MT")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/centros-de-custo"));

        CentroCusto criado = buscar(alfa, "Residencial Norte").orElseThrow();
        assertEquals("Cotriguaçu", criado.getCidade());
        assertEquals("MT", criado.getEstado());
    }

    @Test
    @DisplayName("#010-RN003 e RN004: sem acento e em minusculas, grava o nome oficial")
    void semAcentoGravaONomeOficial() throws Exception {

        mockMvc.perform(cadastro("Residencial Sul", "  cotriguacu ", "mt")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/centros-de-custo"));

        assertEquals("Cotriguaçu", buscar(alfa, "Residencial Sul").orElseThrow().getCidade());
    }

    @Test
    @DisplayName("#010-RN004: em maiusculas e sem acento, tambem grava o nome oficial")
    void emMaiusculasGravaONomeOficial() throws Exception {

        mockMvc.perform(cadastro("Sede", "SAO JOSE DOS CAMPOS", "SP")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/centros-de-custo"));

        assertEquals("São José dos Campos", buscar(alfa, "Sede").orElseThrow().getCidade());
    }

    @Test
    @DisplayName("#010-RN002: cidade de outro estado e recusada")
    void cidadeDeOutroEstadoERecusada() throws Exception {

        // Campinas existe, mas e de SP.
        mockMvc.perform(cadastro("Obra Errada", "Campinas", "MT")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrorCode(
                        "centroCustoForm", "cidade", "cidade.foraDaLista"))
                .andExpect(content().string(containsString(
                        "Escolha uma cidade da lista de municípios do estado.")));

        assertTrue(buscar(alfa, "Obra Errada").isEmpty());
    }

    @Test
    @DisplayName("#010-RN002: cidade que nao existe e recusada, mesmo enviada fora da tela")
    void cidadeInventadaERecusada() throws Exception {

        mockMvc.perform(cadastro("Obra Inventada", "dbdfgdfgdf", "SP")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrorCode(
                        "centroCustoForm", "cidade", "cidade.foraDaLista"));

        assertTrue(buscar(alfa, "Obra Inventada").isEmpty());
    }

    @Test
    @DisplayName("#010-RN002: a cidade tambem e conferida na edicao")
    void cidadeConferidaNaEdicao() throws Exception {

        CentroCusto existente = criarCentroCusto(alfa, "Obra Leste", "Campinas", "SP");

        mockMvc.perform(edicao(existente, "Obra Leste", "Cuiabá", "SP")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrorCode(
                        "centroCustoForm", "cidade", "cidade.foraDaLista"));

        assertEquals("Campinas", centroCustoRepository.findById(existente.getId())
                .orElseThrow().getCidade());
    }

    /* ==================================================================
       #010-RN005: cadastro antigo com cidade fora da lista
       ================================================================== */

    @Test
    @DisplayName("#010-RN005: cidade antiga fora da lista continua aparecendo na listagem")
    void cidadeAntigaApareceNaLista() throws Exception {

        criarCentroCusto(alfa, "Obra Antiga", "Campinass", "SP");

        mockMvc.perform(get("/centros-de-custo").with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(">Campinass/SP</td>")));
    }

    @Test
    @DisplayName("#010-RN005: a edicao avisa da cidade antiga e so salva escolhendo da lista")
    void cidadeAntigaSoSalvaEscolhendoDaLista() throws Exception {

        CentroCusto antigo = criarCentroCusto(alfa, "Obra Antiga", "Campinass", "SP");

        // A tela abre com o aviso, e a caixa traz os municipios de SP.
        mockMvc.perform(get("/centros-de-custo/{id}/editar", antigo.getId())
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(model().attribute("cidadeForaDaLista", "Campinass"))
                .andExpect(content().string(containsString("não está na lista de municípios")))
                .andExpect(content().string(containsString("<option value=\"Campinas\">")));

        // Reenviar a cidade antiga nao salva.
        mockMvc.perform(edicao(antigo, "Obra Antiga", "Campinass", "SP")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrorCode(
                        "centroCustoForm", "cidade", "cidade.foraDaLista"));
        assertEquals("Campinass", centroCustoRepository.findById(antigo.getId())
                .orElseThrow().getCidade());

        // Escolhendo da lista, salva.
        mockMvc.perform(edicao(antigo, "Obra Antiga", "Campinas", "SP")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/centros-de-custo"));
        assertEquals("Campinas", centroCustoRepository.findById(antigo.getId())
                .orElseThrow().getCidade());
    }

    @Test
    @DisplayName("#010-RN001: no cadastro a cidade nasce desabilitada e vem depois do estado")
    void cidadeDesabilitadaSemEstado() throws Exception {

        String pagina = mockMvc.perform(get("/centros-de-custo/novo")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Escolha o estado primeiro")))
                .andExpect(content().string(containsString("js/cidade-por-estado.js")))
                .andReturn().getResponse().getContentAsString();

        assertTrue(pagina.indexOf("id=\"estado\"") < pagina.indexOf("id=\"cidade\""),
                "o estado precisa vir antes da cidade");
        assertTrue(pagina.matches("(?s).*<select id=\"cidade\"[^>]*disabled.*"),
                "a cidade precisa nascer desabilitada");
    }

    /* ==================================================================
       Municipios por estado (endpoint usado pela tela)
       ================================================================== */

    @Test
    @DisplayName("#010-RF02: o endpoint devolve so os municipios do estado")
    void endpointDevolveMunicipiosDoEstado() throws Exception {

        mockMvc.perform(get("/centros-de-custo/municipios").param("estado", "MT")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasItem("Cotriguaçu")))
                .andExpect(jsonPath("$", not(hasItem("Campinas"))))
                .andExpect(jsonPath("$.length()").value(142));

        mockMvc.perform(get("/centros-de-custo/municipios").param("estado", "XX")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("#010-RF02: o endpoint de municipios e so do Administrador")
    void endpointSoDoAdministrador() throws Exception {

        Usuario motorista = criarUsuario(alfa, "motorista.alfa", "Motorista", Perfil.MOTORISTA);

        mockMvc.perform(get("/centros-de-custo/municipios").param("estado", "SP")
                        .with(comoUsuario(motorista, alfa)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/centros-de-custo/municipios").param("estado", "SP")
                        .with(comoUsuario(operador, equipe)))
                .andExpect(status().isForbidden());
    }

    /* ==================================================================
       #010-RF08: codigo opcional
       ================================================================== */

    @Test
    @DisplayName("#010-RF08: o codigo e gravado e aparece na listagem")
    void codigoGravadoEApareceNaLista() throws Exception {

        mockMvc.perform(cadastro("Rota Serra", "Curitiba", "PR")
                        .param("codigo", "  CT-2026/01  ")
                        .with(comoUsuario(adminBeta, beta)))
                .andExpect(redirectedUrl("/centros-de-custo"));

        assertEquals("CT-2026/01", buscar(beta, "Rota Serra").orElseThrow().getCodigo());

        mockMvc.perform(get("/centros-de-custo").with(comoUsuario(adminBeta, beta)))
                .andExpect(content().string(containsString(">Código</th>")))
                .andExpect(content().string(containsString(">CT-2026/01</span>")))
                .andExpect(content().string(not(containsString("Obra"))));
    }

    @Test
    @DisplayName("#010-RN028: sem codigo, o cadastro salva e o codigo fica nulo")
    void codigoEmBrancoViraNulo() throws Exception {

        mockMvc.perform(cadastro("Obra Sem Codigo", "Campinas", "SP")
                        .param("codigo", "   ")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/centros-de-custo"));

        assertNull(buscar(alfa, "Obra Sem Codigo").orElseThrow().getCodigo());
    }

    @Test
    @DisplayName("#010-RN028: codigo com mais de 20 caracteres e recusado")
    void codigoLongoERecusado() throws Exception {

        mockMvc.perform(cadastro("Obra Codigo Longo", "Campinas", "SP")
                        .param("codigo", "123456789012345678901")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("centroCustoForm", "codigo"))
                .andExpect(content().string(containsString("O código tem no máximo 20 caracteres.")));

        assertTrue(buscar(alfa, "Obra Codigo Longo").isEmpty());
    }

    @Test
    @DisplayName("#010-RN028: o codigo nao precisa ser unico")
    void codigoRepetidoEAceito() throws Exception {

        mockMvc.perform(cadastro("Obra Um", "Campinas", "SP").param("codigo", "CC-1")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/centros-de-custo"));
        mockMvc.perform(cadastro("Obra Dois", "Campinas", "SP").param("codigo", "CC-1")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/centros-de-custo"));

        assertEquals("CC-1", buscar(alfa, "Obra Dois").orElseThrow().getCodigo());
    }

    @Test
    @DisplayName("#010-RN029: cadastro antigo, sem codigo, aparece e e editado normalmente")
    void cadastroAntigoSemCodigo() throws Exception {

        CentroCusto antigo = criarCentroCusto(alfa, "Obra Velha", "Campinas", "SP");

        mockMvc.perform(get("/centros-de-custo").with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(">Obra Velha</td>")));

        mockMvc.perform(edicao(antigo, "Obra Velha", "Campinas", "SP")
                        .param("codigo", "OV-9")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/centros-de-custo"));

        assertEquals("OV-9", centroCustoRepository.findById(antigo.getId())
                .orElseThrow().getCodigo());
    }

    @Test
    @DisplayName("#010-RF03: a lista de centros de custo tem a barra de pesquisa e o codigo na linha")
    void listaTemBarraECodigoNaLinha() throws Exception {

        CentroCusto comCodigo = criarCentroCusto(alfa, "Obra Codificada", "Campinas", "SP");
        comCodigo.setCodigo("ZX-77");
        centroCustoRepository.save(comCodigo);

        mockMvc.perform(get("/centros-de-custo").with(comoUsuario(adminAlfa, alfa)))
                .andExpect(content().string(containsString(
                        "data-pesquisa-alvo=\"linhas-centros-de-custo\"")))
                .andExpect(content().string(containsString("<tbody id=\"linhas-centros-de-custo\">")))
                .andExpect(content().string(containsString(">ZX-77</span>")));
    }

    /* ==================================================================
       Auxiliares
       ================================================================== */

    private RequestPostProcessor comoUsuario(Usuario usuario, Empresa empresa) {
        return user(new UsuarioAutenticado(usuario, empresa));
    }

    private MockHttpServletRequestBuilder cadastro(String nome, String cidade, String estado) {
        return post("/centros-de-custo")
                .param("nome", nome)
                .param("cidade", cidade)
                .param("estado", estado)
                .with(csrf());
    }

    private MockHttpServletRequestBuilder edicao(CentroCusto centroCusto, String nome,
                                                 String cidade, String estado) {
        return post("/centros-de-custo/{id}", centroCusto.getId())
                .param("nome", nome)
                .param("cidade", cidade)
                .param("estado", estado)
                .with(csrf());
    }

    private Optional<CentroCusto> buscar(Empresa empresa, String nome) {
        return centroCustoRepository.findByEmpresaIdOrderByNome(empresa.getId()).stream()
                .filter(centroCusto -> centroCusto.getNome().equals(nome))
                .findFirst();
    }

    private Usuario criarUsuario(Empresa empresa, String login, String nome, Perfil perfil) {
        return usuarioRepository.save(new Usuario(empresa, nome, login,
                passwordEncoder.encode("senha-de-teste-123"), perfil));
    }

    /** Grava direto no banco, sem passar pela tela: e o "cadastro antigo". */
    private CentroCusto criarCentroCusto(Empresa empresa, String nome,
                                         String cidade, String estado) {
        return centroCustoRepository.save(new CentroCusto(empresa, nome, cidade, estado, null));
    }
}
