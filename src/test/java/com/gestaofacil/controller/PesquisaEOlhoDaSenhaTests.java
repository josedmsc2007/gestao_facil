package com.gestaofacil.controller;

import com.gestaofacil.model.CentroCusto;
import com.gestaofacil.model.Empresa;
import com.gestaofacil.model.Manutencao;
import com.gestaofacil.model.Perfil;
import com.gestaofacil.model.StatusManutencao;
import com.gestaofacil.model.TipoCombustivel;
import com.gestaofacil.model.TipoManutencao;
import com.gestaofacil.model.UsoVeiculo;
import com.gestaofacil.model.Usuario;
import com.gestaofacil.model.Veiculo;
import com.gestaofacil.repository.CentroCustoRepository;
import com.gestaofacil.repository.EmpresaRepository;
import com.gestaofacil.repository.ManutencaoRepository;
import com.gestaofacil.repository.UsoVeiculoRepository;
import com.gestaofacil.repository.UsuarioRepository;
import com.gestaofacil.repository.VeiculoRepository;
import com.gestaofacil.security.UsuarioAutenticado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Card #010: barra de pesquisa nas listagens (RF03) e olho da senha (RF04).
 *
 * O filtro em si roda no navegador (js/pesquisa-na-lista.js e
 * js/mostrar-senha.js), e o MockMvc nao executa JavaScript. O que da para
 * provar no servidor e que cada tela traz as pecas: o campo de pesquisa
 * ligado ao <tbody> certo, a mensagem de "nada encontrado", o botao do olho
 * com o texto alternativo e o script. E, para a RN010, que a lista continua
 * so com registros da propria empresa - a pesquisa so filtra o que ja esta
 * nela.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PesquisaEOlhoDaSenhaTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EmpresaRepository empresaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private VeiculoRepository veiculoRepository;

    @Autowired
    private CentroCustoRepository centroCustoRepository;

    @Autowired
    private UsoVeiculoRepository usoVeiculoRepository;

    @Autowired
    private ManutencaoRepository manutencaoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Empresa alfa;
    private Empresa beta;
    private Usuario adminAlfa;

    @BeforeEach
    void prepararDados() {
        alfa = empresaRepository.save(new Empresa("Construtora Alfa", "construtora-alfa",
                "Obra", "Obras"));
        beta = empresaRepository.save(new Empresa("Transportadora Beta", "transportadora-beta",
                "Rota", "Rotas"));
        adminAlfa = criarUsuario(alfa, "chefe.alfa", "Chefe da Alfa", Perfil.ADMINISTRADOR);
    }

    /* ==================================================================
       #010-RF03 e RN007: a barra nas seis listagens
       ================================================================== */

    @Test
    @DisplayName("#010-RN007: a lista de usuarios tem a barra de pesquisa e a mensagem")
    void usuariosTemBarra() throws Exception {
        criarUsuario(beta, "chefe.beta", "Chefe Estrangeiro", Perfil.ADMINISTRADOR);

        mockMvc.perform(get("/usuarios").with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(barraLigadaA("linhas-usuarios"))
                .andExpect(content().string(containsString("Nenhum registro encontrado.")))
                .andExpect(content().string(containsString("js/pesquisa-na-lista.js")))
                .andExpect(content().string(containsString("data-pesquisa-ignorar")))
                // RN010: a lista que a pesquisa filtra nao tem ninguem da Beta.
                .andExpect(content().string(not(containsString("Chefe Estrangeiro"))));
    }

    @Test
    @DisplayName("#010-RN007 e RN008: a lista de veiculos tem a barra, e placa e RENAVAM na linha")
    void veiculosTemBarra() throws Exception {
        veiculoRepository.save(new Veiculo(alfa, "Caminhão Azul", 2020, "00123456789",
                "ABC1D23", TipoCombustivel.DIESEL_S10));
        veiculoRepository.save(new Veiculo(beta, "Caminhão da Beta", 2020, "99988877766",
                "XYZ9876", TipoCombustivel.DIESEL_S10));

        mockMvc.perform(get("/veiculos").with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(barraLigadaA("linhas-veiculos"))
                .andExpect(content().string(containsString(">ABC-1D23</td>")))
                .andExpect(content().string(containsString(">00123456789</td>")))
                .andExpect(content().string(not(containsString("XYZ-9876"))));
    }

    @Test
    @DisplayName("#010-RN007: a lista de centros de custo tem a barra de pesquisa")
    void centrosDeCustoTemBarra() throws Exception {
        centroCustoRepository.save(new CentroCusto(alfa, "Obra Norte", "Campinas", "SP", null));

        mockMvc.perform(get("/centros-de-custo").with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(barraLigadaA("linhas-centros-de-custo"));
    }

    @Test
    @DisplayName("#010-RN007: a lista de veiculos em uso tem a barra de pesquisa")
    void veiculosEmUsoTemBarra() throws Exception {
        Usuario motorista = criarUsuario(alfa, "motorista.alfa", "Motorista", Perfil.MOTORISTA);
        Veiculo veiculo = veiculoRepository.save(new Veiculo(alfa, "Caminhão Azul", 2020,
                "00123456789", "ABC1D23", TipoCombustivel.DIESEL_S10));
        CentroCusto obra = centroCustoRepository.save(
                new CentroCusto(alfa, "Obra Norte", "Campinas", "SP", null));
        usoVeiculoRepository.save(new UsoVeiculo(alfa, veiculo, obra, motorista,
                LocalDateTime.now().minusHours(1), null));

        mockMvc.perform(get("/veiculos-em-uso").with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(barraLigadaA("linhas-veiculos-em-uso"));
    }

    @Test
    @DisplayName("#010-RN007: a lista de manutencoes tem a barra de pesquisa")
    void manutencoesTemBarra() throws Exception {
        Veiculo veiculo = veiculoRepository.save(new Veiculo(alfa, "Caminhão Azul", 2020,
                "00123456789", "ABC1D23", TipoCombustivel.DIESEL_S10));
        manutencaoRepository.save(new Manutencao(alfa, veiculo, TipoManutencao.PREVENTIVA,
                LocalDate.now().plusDays(3), null, StatusManutencao.AGENDADA, null));

        mockMvc.perform(get("/manutencoes").with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(barraLigadaA("linhas-manutencoes"));
    }

    @Test
    @DisplayName("#010-RN007: a lista de empresas do Operador tem a barra de pesquisa")
    void empresasTemBarra() throws Exception {
        Empresa equipe = empresaRepository.findByIdentificador(Empresa.IDENTIFICADOR_DA_EQUIPE)
                .orElseGet(() -> empresaRepository.save(new Empresa("Equipe",
                        Empresa.IDENTIFICADOR_DA_EQUIPE, "Centro de custo", "Centros de custo")));
        Usuario operador = criarUsuario(equipe, "operador.teste", "Operador", Perfil.OPERADOR);

        mockMvc.perform(get("/empresas").with(comoUsuario(operador, equipe)))
                .andExpect(status().isOk())
                .andExpect(barraLigadaA("linhas-empresas"));
    }

    @Test
    @DisplayName("#010-RN009: lista vazia mostra o aviso de sempre, sem a barra")
    void listaVaziaSemBarra() throws Exception {
        mockMvc.perform(get("/veiculos").with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("data-pesquisa-alvo"))));
    }

    /* ==================================================================
       #010-RF04: olho da senha
       ================================================================== */

    @Test
    @DisplayName("#010-RN011 e RN013: a tela de login tem o olho com texto alternativo")
    void loginTemOlho() throws Exception {
        String pagina = mockMvc.perform(get("/construtora-alfa/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("js/mostrar-senha.js")))
                .andReturn().getResponse().getContentAsString();

        assertQuantidade(pagina, "aria-label=\"Mostrar senha\"", 1);
        assertQuantidade(pagina, "data-alternar-senha", 1);
        // RN012: a senha comeca oculta.
        assertQuantidade(pagina, "type=\"password\"", 1);
        // O botao nao envia o formulario.
        assertQuantidade(pagina, "<button type=\"button\" class=\"botao-olho\"", 1);
    }

    @Test
    @DisplayName("#010-RN011: a troca de senha tem o olho na nova senha e na confirmacao")
    void trocaDeSenhaTemDoisOlhos() throws Exception {
        Usuario novato = criarUsuario(alfa, "novato.alfa", "Novato", Perfil.MOTORISTA);
        novato.setSenhaTemporaria(true);
        usuarioRepository.save(novato);

        String pagina = mockMvc.perform(get("/trocar-senha").with(comoUsuario(novato, alfa)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("js/mostrar-senha.js")))
                .andReturn().getResponse().getContentAsString();

        assertQuantidade(pagina, "aria-label=\"Mostrar senha\"", 2);
        assertQuantidade(pagina, "type=\"password\"", 2);
    }

    /* ==================================================================
       Auxiliares
       ================================================================== */

    /** O campo de pesquisa aponta para o <tbody> que tem aquele id. */
    private ResultMatcher barraLigadaA(String idDoCorpo) {
        return result -> {
            String pagina = result.getResponse().getContentAsString();
            assertQuantidade(pagina, "data-pesquisa-alvo=\"" + idDoCorpo + "\"", 1);
            assertQuantidade(pagina, "<tbody id=\"" + idDoCorpo + "\">", 1);
        };
    }

    private static void assertQuantidade(String pagina, String trecho, int esperado) {
        int encontrados = pagina.split(Pattern.quote(trecho), -1).length - 1;
        assertEquals(esperado, encontrados,
                "quantas vezes aparece: " + trecho);
    }

    private RequestPostProcessor comoUsuario(Usuario usuario, Empresa empresa) {
        return user(new UsuarioAutenticado(usuario, empresa));
    }

    private Usuario criarUsuario(Empresa empresa, String login, String nome, Perfil perfil) {
        return usuarioRepository.save(new Usuario(empresa, nome, login,
                passwordEncoder.encode("senha-de-teste-123"), perfil));
    }
}
