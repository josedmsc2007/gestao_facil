package com.gestaofacil.controller;

import com.gestaofacil.model.CentroCusto;
import com.gestaofacil.model.Empresa;
import com.gestaofacil.model.Perfil;
import com.gestaofacil.model.StatusVeiculo;
import com.gestaofacil.model.TipoCombustivel;
import com.gestaofacil.model.UsoVeiculo;
import com.gestaofacil.model.Usuario;
import com.gestaofacil.model.Veiculo;
import com.gestaofacil.repository.CentroCustoRepository;
import com.gestaofacil.repository.EmpresaRepository;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Card #010-RF05 (RN015 a RN017): Motorista com saida de veiculo em aberto
 * nao e desativado.
 *
 * A saida e registrada pela propria tela do motorista (POST /saidas), e nao
 * gravada direto no banco: assim o veiculo fica EM_USO de verdade, como em
 * producao, e da para provar que a recusa nao mexe nele.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class DesativacaoComSaidaEmAbertoTests {

    private static final DateTimeFormatter FORMATO_DO_CAMPO =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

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
    private PasswordEncoder passwordEncoder;

    private Empresa alfa;
    private Empresa beta;
    private Usuario adminAlfa;
    private Usuario motoristaAlfa;
    private Usuario motoristaBeta;
    private Veiculo caminhaoDaAlfa;
    private CentroCusto obraDaAlfa;

    @BeforeEach
    void prepararDados() {
        alfa = empresaRepository.save(new Empresa("Construtora Alfa", "construtora-alfa",
                "Obra", "Obras"));
        beta = empresaRepository.save(new Empresa("Transportadora Beta", "transportadora-beta",
                "Rota", "Rotas"));

        adminAlfa = criarUsuario(alfa, "chefe.alfa", "Chefe da Alfa", Perfil.ADMINISTRADOR);
        motoristaAlfa = criarUsuario(alfa, "motorista.alfa", "Motorista da Alfa",
                Perfil.MOTORISTA);
        motoristaBeta = criarUsuario(beta, "motorista.beta", "Motorista da Beta",
                Perfil.MOTORISTA);

        caminhaoDaAlfa = veiculoRepository.save(new Veiculo(alfa, "Caminhão da Alfa", 2020,
                "00123456789", "ABC1D23", TipoCombustivel.DIESEL_S10));
        obraDaAlfa = centroCustoRepository.save(
                new CentroCusto(alfa, "Obra Centro", "Campinas", "SP", null));
    }

    @Test
    @DisplayName("#010-RF05: Motorista com saida em aberto nao e desativado, e nada muda")
    void recusaComSaidaEmAberto() throws Exception {

        registrarSaida();

        mockMvc.perform(desativar(motoristaAlfa).with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/usuarios"))
                .andExpect(flash().attribute("erro",
                        "Não é possível desativar Motorista da Alfa: há uma saída de veículo"
                                + " em aberto (Caminhão da Alfa, placa ABC-1D23), sem devolução"
                                + " registrada. Encerre essa saída em \"Veículos em uso\" e"
                                + " depois desative o funcionário."));

        assertTrue(recarregar(motoristaAlfa).isAtivo(), "o motorista continua ativo");
        assertEquals(StatusVeiculo.EM_USO, recarregarVeiculo().getStatus());
        assertTrue(usoVeiculoRepository.existsByUsuarioIdAndEmpresaIdAndDataDevolucaoIsNull(
                motoristaAlfa.getId(), alfa.getId()), "a saida continua em aberto");
    }

    @Test
    @DisplayName("#010-RN015: a mensagem aparece na lista de usuarios")
    void mensagemApareceNaLista() throws Exception {

        registrarSaida();

        MvcResult resultado = mockMvc.perform(desativar(motoristaAlfa)
                        .with(comoUsuario(adminAlfa, alfa)))
                .andReturn();

        mockMvc.perform(get("/usuarios")
                        .flashAttrs(resultado.getFlashMap())
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Encerre essa saída em")));
    }

    @Test
    @DisplayName("#010-RN016: Motorista sem saida em aberto e desativado normalmente")
    void desativaSemSaidaEmAberto() throws Exception {

        mockMvc.perform(desativar(motoristaAlfa).with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/usuarios"))
                .andExpect(flash().attributeExists("mensagem"));

        assertFalse(recarregar(motoristaAlfa).isAtivo());
    }

    @Test
    @DisplayName("#010-RN016: depois da devolucao do motorista, a desativacao funciona")
    void desativaDepoisDaDevolucao() throws Exception {

        registrarSaida();

        mockMvc.perform(post("/saidas/devolucao")
                        .param("dataDevolucao",
                                LocalDateTime.now().minusMinutes(5).format(FORMATO_DO_CAMPO))
                        .with(csrf())
                        .with(comoUsuario(motoristaAlfa, alfa)))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(desativar(motoristaAlfa).with(comoUsuario(adminAlfa, alfa)))
                .andExpect(flash().attributeExists("mensagem"));

        assertFalse(recarregar(motoristaAlfa).isAtivo());
        assertEquals(StatusVeiculo.DISPONIVEL, recarregarVeiculo().getStatus());
    }

    @Test
    @DisplayName("#010-RN016: depois do encerramento pelo Administrador, a desativacao funciona")
    void desativaDepoisDoEncerramento() throws Exception {

        registrarSaida();
        UsoVeiculo uso = usoVeiculoRepository
                .findByUsuarioIdAndEmpresaIdAndDataDevolucaoIsNull(motoristaAlfa.getId(),
                        alfa.getId())
                .orElseThrow();

        mockMvc.perform(post("/veiculos-em-uso/{id}/encerrar", uso.getId())
                        .param("dataDevolucao",
                                LocalDateTime.now().minusMinutes(5).format(FORMATO_DO_CAMPO))
                        .with(csrf())
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(desativar(motoristaAlfa).with(comoUsuario(adminAlfa, alfa)))
                .andExpect(flash().attributeExists("mensagem"));

        assertFalse(recarregar(motoristaAlfa).isAtivo());
    }

    @Test
    @DisplayName("#010-RN016: Administrador continua sendo desativado normalmente")
    void administradorDesativadoNormalmente() throws Exception {

        // Tres administradores, para a regra dos dois ativos (#003-RN015) nao
        // atrapalhar.
        Usuario segundo = criarUsuario(alfa, "chefe2.alfa", "Segundo Chefe", Perfil.ADMINISTRADOR);
        criarUsuario(alfa, "chefe3.alfa", "Terceiro Chefe", Perfil.ADMINISTRADOR);

        mockMvc.perform(desativar(segundo).with(comoUsuario(adminAlfa, alfa)))
                .andExpect(flash().attributeExists("mensagem"));

        assertFalse(recarregar(segundo).isAtivo());
    }

    @Test
    @DisplayName("Regra 1: Motorista de outra empresa responde 404 e nao e desativado")
    void motoristaDeOutraEmpresaResponde404() throws Exception {

        mockMvc.perform(desativar(motoristaBeta).with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isNotFound());

        assertTrue(recarregar(motoristaBeta).isAtivo());
    }

    /* ==================================================================
       Auxiliares
       ================================================================== */

    /** A saida pela tela do motorista: o veiculo fica EM_USO de verdade. */
    private void registrarSaida() throws Exception {
        mockMvc.perform(post("/saidas")
                        .param("veiculoId", caminhaoDaAlfa.getId().toString())
                        .param("centroCustoId", obraDaAlfa.getId().toString())
                        .param("dataSaida",
                                LocalDateTime.now().minusHours(1).format(FORMATO_DO_CAMPO))
                        .with(csrf())
                        .with(comoUsuario(motoristaAlfa, alfa)))
                .andExpect(status().is3xxRedirection());

        assertEquals(StatusVeiculo.EM_USO, recarregarVeiculo().getStatus());
    }

    private MockHttpServletRequestBuilder desativar(Usuario usuario) {
        return post("/usuarios/{id}/desativar", usuario.getId()).with(csrf());
    }

    private Usuario recarregar(Usuario usuario) {
        return usuarioRepository.findById(usuario.getId()).orElseThrow();
    }

    private Veiculo recarregarVeiculo() {
        return veiculoRepository.findById(caminhaoDaAlfa.getId()).orElseThrow();
    }

    private RequestPostProcessor comoUsuario(Usuario usuario, Empresa empresa) {
        return user(new UsuarioAutenticado(usuario, empresa));
    }

    private Usuario criarUsuario(Empresa empresa, String login, String nome, Perfil perfil) {
        return usuarioRepository.save(new Usuario(empresa, nome, login,
                passwordEncoder.encode("senha-de-teste-123"), perfil));
    }
}
