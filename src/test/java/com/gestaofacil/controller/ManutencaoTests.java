package com.gestaofacil.controller;

import com.gestaofacil.model.Empresa;
import com.gestaofacil.model.Manutencao;
import com.gestaofacil.model.Perfil;
import com.gestaofacil.model.StatusManutencao;
import com.gestaofacil.model.StatusVeiculo;
import com.gestaofacil.model.TipoCombustivel;
import com.gestaofacil.model.TipoManutencao;
import com.gestaofacil.model.Usuario;
import com.gestaofacil.model.Veiculo;
import com.gestaofacil.repository.EmpresaRepository;
import com.gestaofacil.repository.ManutencaoRepository;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Card #008: controle de manutencoes.
 *
 * Duas empresas, como no AbastecimentoTests, para provar a regra 1: o
 * Administrador da Alfa nao alcanca manutencao nem veiculo da Beta.
 *
 * Os anexos ficam no AnexoManutencaoTests.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ManutencaoTests {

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

    private Empresa alfa;
    private Empresa beta;

    private Usuario adminAlfa;
    private Usuario motoristaAlfa;
    private Usuario adminBeta;

    private Veiculo caminhaoDaAlfa;
    private Veiculo caminhaoDaBeta;

    @BeforeEach
    void prepararDados() {
        alfa = empresaRepository.save(
                new Empresa("Construtora Alfa", "construtora-alfa", "Obra", "Obras"));
        beta = empresaRepository.save(
                new Empresa("Transportadora Beta", "transportadora-beta", "Rota", "Rotas"));

        adminAlfa = criarUsuario(alfa, "chefe.alfa", "Chefe da Alfa", Perfil.ADMINISTRADOR);
        motoristaAlfa = criarUsuario(alfa, "motorista.alfa", "Motorista da Alfa",
                Perfil.MOTORISTA);
        adminBeta = criarUsuario(beta, "chefe.beta", "Chefe da Beta", Perfil.ADMINISTRADOR);

        caminhaoDaAlfa = criarVeiculo(alfa, "Caminhão da Alfa", "ABC1D23", "00123456789");
        caminhaoDaBeta = criarVeiculo(beta, "Caminhão da Beta", "XYZ9876", "99988877766");
    }

    /* ==================================================================
       #008-RF01 - cadastro nos tres status
       ================================================================== */

    @Test
    @DisplayName("#008-RF01: cadastro AGENDADA grava e nao muda o status do veiculo")
    void cadastroAgendada() throws Exception {

        LocalDate semanaQueVem = LocalDate.now().plusDays(7);

        mockMvc.perform(cadastro(caminhaoDaAlfa, "PREVENTIVA", semanaQueVem, "AGENDADA", "350,90")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attributeExists("mensagem"));

        Manutencao manutencao = unicaManutencao();
        assertEquals(caminhaoDaAlfa.getId(), manutencao.getVeiculo().getId());
        assertEquals(alfa.getId(), manutencao.getEmpresa().getId());
        assertEquals(TipoManutencao.PREVENTIVA, manutencao.getTipo());
        assertEquals(semanaQueVem, manutencao.getDataPrevista());
        assertEquals(StatusManutencao.AGENDADA, manutencao.getStatus());
        assertEquals(0, new BigDecimal("350.90").compareTo(manutencao.getCusto()));
        assertNull(manutencao.getDataConclusao());

        assertEquals(StatusVeiculo.DISPONIVEL, statusDe(caminhaoDaAlfa));
    }

    @Test
    @DisplayName("#008-RN003: cadastro EM_ANDAMENTO deixa o veiculo EM_MANUTENCAO")
    void cadastroEmAndamento() throws Exception {

        mockMvc.perform(cadastro(caminhaoDaAlfa, "CORRETIVA", LocalDate.now(), "EM_ANDAMENTO", "")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/manutencoes"));

        Manutencao manutencao = unicaManutencao();
        assertEquals(StatusManutencao.EM_ANDAMENTO, manutencao.getStatus());
        assertNull(manutencao.getCusto(), "custo em branco fica nulo");

        assertEquals(StatusVeiculo.EM_MANUTENCAO, statusDe(caminhaoDaAlfa));
    }

    @Test
    @DisplayName("#008-RF01: cadastro CONCLUIDA grava a data de conclusao e nao muda o veiculo")
    void cadastroConcluida() throws Exception {

        LocalDate mesPassado = LocalDate.now().minusMonths(1);
        LocalDate ontem = LocalDate.now().minusDays(1);

        mockMvc.perform(cadastro(caminhaoDaAlfa, "CORRETIVA", mesPassado, "CONCLUIDA", "1.200,00")
                        .param("dataConclusao", ontem.toString())
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/manutencoes"));

        Manutencao manutencao = unicaManutencao();
        assertEquals(StatusManutencao.CONCLUIDA, manutencao.getStatus());
        assertEquals(ontem, manutencao.getDataConclusao());
        assertEquals(mesPassado, manutencao.getDataPrevista(), "data prevista retroativa e aceita");
        assertEquals(0, new BigDecimal("1200.00").compareTo(manutencao.getCusto()));

        assertEquals(StatusVeiculo.DISPONIVEL, statusDe(caminhaoDaAlfa));
    }

    @Test
    @DisplayName("#008: custo zero e aceito, e o ponto tambem serve de separador")
    void custoZeroEPonto() throws Exception {

        mockMvc.perform(cadastro(caminhaoDaAlfa, "PREVENTIVA", LocalDate.now(), "AGENDADA", "0")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/manutencoes"));

        Veiculo picape = criarVeiculo(alfa, "Picape da Alfa", "DEF2G34", "00987654321");
        mockMvc.perform(cadastro(picape, "PREVENTIVA", LocalDate.now(), "AGENDADA", "99.50")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/manutencoes"));

        assertEquals(2, manutencaoRepository.count());
    }

    /* ==================================================================
       #008-RN001 e as conferencias do cadastro
       ================================================================== */

    @Test
    @DisplayName("#008-RN001: sem os campos obrigatorios a manutencao nao passa")
    void semObrigatoriosVolta() throws Exception {

        mockMvc.perform(post("/manutencoes")
                        .with(csrf())
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("manutencaoForm",
                        "veiculoId", "tipo", "dataPrevista", "status"));

        assertEquals(0, manutencaoRepository.count());
    }

    @Test
    @DisplayName("#008: custo negativo e recusado")
    void custoNegativoERecusado() throws Exception {

        mockMvc.perform(cadastro(caminhaoDaAlfa, "PREVENTIVA", LocalDate.now(), "EM_ANDAMENTO",
                        "-10,00")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(model().attribute("erro", containsString("negativo")));

        assertEquals(0, manutencaoRepository.count());
        assertEquals(StatusVeiculo.DISPONIVEL, statusDe(caminhaoDaAlfa),
                "a recusa nao pode deixar o veiculo em manutencao");
    }

    @Test
    @DisplayName("#008: cadastro CONCLUIDA sem data de conclusao e recusado")
    void concluidaSemDataERecusada() throws Exception {

        mockMvc.perform(cadastro(caminhaoDaAlfa, "CORRETIVA", LocalDate.now(), "CONCLUIDA", "")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(model().attribute("erro", containsString("data de conclusão")));

        assertEquals(0, manutencaoRepository.count());
    }

    @Test
    @DisplayName("#008: cadastro CONCLUIDA com data de conclusao no futuro e recusado")
    void concluidaComDataFuturaERecusada() throws Exception {

        mockMvc.perform(cadastro(caminhaoDaAlfa, "CORRETIVA", LocalDate.now(), "CONCLUIDA", "")
                        .param("dataConclusao", LocalDate.now().plusDays(1).toString())
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(model().attribute("erro", containsString("futuro")));

        assertEquals(0, manutencaoRepository.count());
    }

    @Test
    @DisplayName("#008: data de conclusao so pode vir com status CONCLUIDA")
    void dataDeConclusaoSemConcluidaERecusada() throws Exception {

        mockMvc.perform(cadastro(caminhaoDaAlfa, "PREVENTIVA", LocalDate.now(), "EM_ANDAMENTO", "")
                        .param("dataConclusao", LocalDate.now().toString())
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("erro"));

        assertEquals(0, manutencaoRepository.count());
        assertEquals(StatusVeiculo.DISPONIVEL, statusDe(caminhaoDaAlfa));
    }

    /* ==================================================================
       Situacao do veiculo (#008-RN003 e RN005)
       ================================================================== */

    @Test
    @DisplayName("#008: veiculo EM_USO nao entra em manutencao EM_ANDAMENTO")
    void veiculoEmUsoERecusado() throws Exception {

        caminhaoDaAlfa.setStatus(StatusVeiculo.EM_USO);
        veiculoRepository.save(caminhaoDaAlfa);

        mockMvc.perform(cadastro(caminhaoDaAlfa, "CORRETIVA", LocalDate.now(), "EM_ANDAMENTO", "")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(model().attribute("erro", containsString("Aguarde a devolução")));

        assertEquals(0, manutencaoRepository.count());
        assertEquals(StatusVeiculo.EM_USO, statusDe(caminhaoDaAlfa));
    }

    @Test
    @DisplayName("#008: veiculo EM_USO pode receber manutencao AGENDADA")
    void veiculoEmUsoAceitaAgendada() throws Exception {

        caminhaoDaAlfa.setStatus(StatusVeiculo.EM_USO);
        veiculoRepository.save(caminhaoDaAlfa);

        mockMvc.perform(cadastro(caminhaoDaAlfa, "PREVENTIVA", LocalDate.now(), "AGENDADA", "")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/manutencoes"));

        assertEquals(StatusVeiculo.EM_USO, statusDe(caminhaoDaAlfa));
    }

    @Test
    @DisplayName("#008: veiculo ja EM_MANUTENCAO nao recebe outra manutencao EM_ANDAMENTO")
    void veiculoJaEmManutencaoERecusado() throws Exception {

        caminhaoDaAlfa.setStatus(StatusVeiculo.EM_MANUTENCAO);
        veiculoRepository.save(caminhaoDaAlfa);

        mockMvc.perform(cadastro(caminhaoDaAlfa, "CORRETIVA", LocalDate.now(), "EM_ANDAMENTO", "")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(model().attribute("erro", containsString("já está em manutenção")));

        assertEquals(0, manutencaoRepository.count());
    }

    @Test
    @DisplayName("#008: nao pode haver duas manutencoes EM_ANDAMENTO no mesmo veiculo")
    void segundaEmAndamentoERecusada() throws Exception {

        mockMvc.perform(cadastro(caminhaoDaAlfa, "CORRETIVA", LocalDate.now(), "EM_ANDAMENTO", "")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/manutencoes"));

        mockMvc.perform(cadastro(caminhaoDaAlfa, "PREVENTIVA", LocalDate.now(), "EM_ANDAMENTO", "")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(model().attribute("erro",
                        containsString("já tem uma manutenção em andamento")));

        assertEquals(1, manutencaoRepository.count());
    }

    @Test
    @DisplayName("#008-RN005: veiculo INATIVO nao recebe manutencao")
    void veiculoInativoERecusado() throws Exception {

        caminhaoDaAlfa.setStatus(StatusVeiculo.INATIVO);
        veiculoRepository.save(caminhaoDaAlfa);

        mockMvc.perform(cadastro(caminhaoDaAlfa, "PREVENTIVA", LocalDate.now(), "AGENDADA", "")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(model().attribute("erro", containsString("desativado")));

        assertEquals(0, manutencaoRepository.count());
        assertEquals(StatusVeiculo.INATIVO, statusDe(caminhaoDaAlfa));
    }

    @Test
    @DisplayName("#008-RN005: a tela de cadastro oferece so os veiculos ativos da empresa")
    void telaOfereceSoVeiculosAtivos() throws Exception {

        Veiculo vendido = criarVeiculo(alfa, "Furgão Vendido", "GHI3J45", "00111222333");
        vendido.setStatus(StatusVeiculo.INATIVO);
        veiculoRepository.save(vendido);

        mockMvc.perform(get("/manutencoes/nova").with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Caminhão da Alfa")))
                .andExpect(content().string(not(containsString("Furgão Vendido"))))
                .andExpect(content().string(not(containsString("Caminhão da Beta"))))
                .andExpect(content().string(
                        containsString("value=\"" + LocalDate.now() + "\"")));
    }

    /* ==================================================================
       Iniciar e Concluir (#008-RF02 e RN004)
       ================================================================== */

    @Test
    @DisplayName("#008: Iniciar uma AGENDADA deixa o veiculo EM_MANUTENCAO")
    void iniciarAgendada() throws Exception {

        Manutencao manutencao = criarManutencao(caminhaoDaAlfa, StatusManutencao.AGENDADA);

        mockMvc.perform(post("/manutencoes/" + manutencao.getId() + "/iniciar")
                        .with(csrf())
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attributeExists("mensagem"));

        assertEquals(StatusManutencao.EM_ANDAMENTO, statusDe(manutencao));
        assertEquals(StatusVeiculo.EM_MANUTENCAO, statusDe(caminhaoDaAlfa));
    }

    @Test
    @DisplayName("#008: Iniciar com o veiculo EM_USO e recusado e nada muda")
    void iniciarComVeiculoEmUsoERecusado() throws Exception {

        Manutencao manutencao = criarManutencao(caminhaoDaAlfa, StatusManutencao.AGENDADA);
        caminhaoDaAlfa.setStatus(StatusVeiculo.EM_USO);
        veiculoRepository.save(caminhaoDaAlfa);

        mockMvc.perform(post("/manutencoes/" + manutencao.getId() + "/iniciar")
                        .with(csrf())
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attribute("erro", containsString("Aguarde a devolução")));

        assertEquals(StatusManutencao.AGENDADA, statusDe(manutencao));
        assertEquals(StatusVeiculo.EM_USO, statusDe(caminhaoDaAlfa));
    }

    @Test
    @DisplayName("#008: Iniciar uma segunda manutencao no veiculo ja em manutencao e recusado")
    void iniciarSegundaERecusado() throws Exception {

        criarManutencaoEmAndamento(caminhaoDaAlfa);
        Manutencao agendada = criarManutencao(caminhaoDaAlfa, StatusManutencao.AGENDADA);

        mockMvc.perform(post("/manutencoes/" + agendada.getId() + "/iniciar")
                        .with(csrf())
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(flash().attribute("erro",
                        containsString("já tem uma manutenção em andamento")));

        assertEquals(StatusManutencao.AGENDADA, statusDe(agendada));
    }

    @Test
    @DisplayName("#008: Iniciar uma EM_ANDAMENTO de novo e recusado")
    void iniciarEmAndamentoERecusado() throws Exception {

        Manutencao manutencao = criarManutencaoEmAndamento(caminhaoDaAlfa);

        mockMvc.perform(post("/manutencoes/" + manutencao.getId() + "/iniciar")
                        .with(csrf())
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(flash().attribute("erro", containsString("já está em andamento")));

        assertEquals(StatusVeiculo.EM_MANUTENCAO, statusDe(caminhaoDaAlfa));
    }

    @Test
    @DisplayName("#008-RN004: Concluir uma EM_ANDAMENTO devolve o veiculo para DISPONIVEL")
    void concluirEmAndamento() throws Exception {

        Manutencao manutencao = criarManutencaoEmAndamento(caminhaoDaAlfa);
        LocalDate hoje = LocalDate.now();

        mockMvc.perform(get("/manutencoes/" + manutencao.getId() + "/concluir")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Caminhão da Alfa")))
                .andExpect(content().string(containsString("value=\"" + hoje + "\"")));

        mockMvc.perform(conclusao(manutencao, hoje).with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attribute("mensagem", containsString("disponível")));

        Manutencao concluida = manutencaoRepository.findById(manutencao.getId()).orElseThrow();
        assertEquals(StatusManutencao.CONCLUIDA, concluida.getStatus());
        assertEquals(hoje, concluida.getDataConclusao());
        assertEquals(StatusVeiculo.DISPONIVEL, statusDe(caminhaoDaAlfa));
    }

    @Test
    @DisplayName("#008: a tela de concluir traz o custo cadastrado, e a conclusao grava o novo")
    void conclusaoGravaOCusto() throws Exception {

        Manutencao manutencao = criarManutencaoEmAndamento(caminhaoDaAlfa);
        manutencao.alterarDados(manutencao.getTipo(), manutencao.getDataPrevista(),
                new BigDecimal("300.00"));
        manutencaoRepository.save(manutencao);

        mockMvc.perform(get("/manutencoes/" + manutencao.getId() + "/concluir")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"300,00\"")));

        mockMvc.perform(conclusao(manutencao, LocalDate.now())
                        .param("custo", "1.450,75")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/manutencoes"));

        Manutencao concluida = manutencaoRepository.findById(manutencao.getId()).orElseThrow();
        assertEquals(StatusManutencao.CONCLUIDA, concluida.getStatus());
        assertEquals(0, new BigDecimal("1450.75").compareTo(concluida.getCusto()));
    }

    @Test
    @DisplayName("#008: a conclusao aceita custo com ponto e custo zero")
    void conclusaoAceitaPontoEZero() throws Exception {

        Manutencao comPonto = criarManutencao(caminhaoDaAlfa, StatusManutencao.AGENDADA);
        mockMvc.perform(conclusao(comPonto, LocalDate.now())
                        .param("custo", "99.50")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/manutencoes"));
        assertEquals(0, new BigDecimal("99.50").compareTo(
                manutencaoRepository.findById(comPonto.getId()).orElseThrow().getCusto()));

        Manutencao comZero = criarManutencao(caminhaoDaAlfa, StatusManutencao.AGENDADA);
        mockMvc.perform(conclusao(comZero, LocalDate.now())
                        .param("custo", "0")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/manutencoes"));
        assertEquals(0, BigDecimal.ZERO.compareTo(
                manutencaoRepository.findById(comZero.getId()).orElseThrow().getCusto()));
    }

    @Test
    @DisplayName("#008: custo negativo na conclusao e recusado e nada muda")
    void conclusaoComCustoNegativoERecusada() throws Exception {

        Manutencao manutencao = criarManutencaoEmAndamento(caminhaoDaAlfa);

        mockMvc.perform(conclusao(manutencao, LocalDate.now())
                        .param("custo", "-1,00")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(model().attribute("erro", containsString("negativo")));

        Manutencao depois = manutencaoRepository.findById(manutencao.getId()).orElseThrow();
        assertEquals(StatusManutencao.EM_ANDAMENTO, depois.getStatus());
        assertNull(depois.getCusto());
        assertNull(depois.getDataConclusao());
        assertEquals(StatusVeiculo.EM_MANUTENCAO, statusDe(caminhaoDaAlfa));
    }

    @Test
    @DisplayName("#008: Concluir uma AGENDADA nao mexe no status do veiculo")
    void concluirAgendadaNaoMexeNoVeiculo() throws Exception {

        Manutencao manutencao = criarManutencao(caminhaoDaAlfa, StatusManutencao.AGENDADA);
        caminhaoDaAlfa.setStatus(StatusVeiculo.EM_USO);
        veiculoRepository.save(caminhaoDaAlfa);

        mockMvc.perform(conclusao(manutencao, LocalDate.now().minusDays(2))
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/manutencoes"));

        assertEquals(StatusManutencao.CONCLUIDA, statusDe(manutencao));
        assertEquals(StatusVeiculo.EM_USO, statusDe(caminhaoDaAlfa),
                "concluir nao pode devolver um veiculo que esta com o motorista");
    }

    @Test
    @DisplayName("#008: concluir nao traz de volta a frota um veiculo INATIVO")
    void concluirNaoReativaVeiculoInativo() throws Exception {

        Manutencao manutencao = criarManutencao(caminhaoDaAlfa, StatusManutencao.AGENDADA);
        caminhaoDaAlfa.setStatus(StatusVeiculo.INATIVO);
        veiculoRepository.save(caminhaoDaAlfa);

        mockMvc.perform(conclusao(manutencao, LocalDate.now()).with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/manutencoes"));

        assertEquals(StatusVeiculo.INATIVO, statusDe(caminhaoDaAlfa));
    }

    @Test
    @DisplayName("#008-RF02: data de conclusao no futuro e recusada")
    void conclusaoNoFuturoERecusada() throws Exception {

        Manutencao manutencao = criarManutencaoEmAndamento(caminhaoDaAlfa);

        mockMvc.perform(conclusao(manutencao, LocalDate.now().plusDays(1))
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(model().attribute("erro", containsString("futuro")))
                .andExpect(content().string(containsString("Caminhão da Alfa")));

        assertEquals(StatusManutencao.EM_ANDAMENTO, statusDe(manutencao));
        assertEquals(StatusVeiculo.EM_MANUTENCAO, statusDe(caminhaoDaAlfa));
    }

    @Test
    @DisplayName("#008-RF02: concluir sem data volta com erro no campo")
    void conclusaoSemDataVolta() throws Exception {

        Manutencao manutencao = criarManutencaoEmAndamento(caminhaoDaAlfa);

        mockMvc.perform(post("/manutencoes/" + manutencao.getId() + "/concluir")
                        .with(csrf())
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("conclusaoForm", "dataConclusao"));

        assertEquals(StatusManutencao.EM_ANDAMENTO, statusDe(manutencao));
    }

    @Test
    @DisplayName("#008: manutencao CONCLUIDA nao e iniciada nem concluida de novo")
    void concluidaNaoAndaMais() throws Exception {

        Manutencao manutencao = criarManutencaoConcluida(caminhaoDaAlfa);

        mockMvc.perform(post("/manutencoes/" + manutencao.getId() + "/iniciar")
                        .with(csrf())
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attribute("erro", containsString("já foi concluída")));

        mockMvc.perform(get("/manutencoes/" + manutencao.getId() + "/concluir")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attributeExists("erro"));

        mockMvc.perform(conclusao(manutencao, LocalDate.now()).with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attributeExists("erro"));

        assertEquals(StatusManutencao.CONCLUIDA, statusDe(manutencao));
        assertEquals(StatusVeiculo.DISPONIVEL, statusDe(caminhaoDaAlfa));
    }

    /* ==================================================================
       Edicao
       ================================================================== */

    @Test
    @DisplayName("#008: a edicao muda tipo, data prevista e custo, mas nao veiculo nem status")
    void edicaoMudaSoOsTresCampos() throws Exception {

        Manutencao manutencao = criarManutencao(caminhaoDaAlfa, StatusManutencao.AGENDADA);
        Veiculo picape = criarVeiculo(alfa, "Picape da Alfa", "DEF2G34", "00987654321");
        LocalDate novaData = LocalDate.now().plusDays(10);

        mockMvc.perform(get("/manutencoes/" + manutencao.getId() + "/editar")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Caminhão da Alfa")));

        // veiculoId e status enviados a mao: o formulario de edicao nao tem
        // esses campos, entao os valores se perdem.
        mockMvc.perform(post("/manutencoes/" + manutencao.getId() + "/editar")
                        .param("tipo", "CORRETIVA")
                        .param("dataPrevista", novaData.toString())
                        .param("custo", "480,00")
                        .param("veiculoId", picape.getId().toString())
                        .param("status", "CONCLUIDA")
                        .with(csrf())
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attributeExists("mensagem"));

        Manutencao editada = manutencaoRepository.findById(manutencao.getId()).orElseThrow();
        assertEquals(TipoManutencao.CORRETIVA, editada.getTipo());
        assertEquals(novaData, editada.getDataPrevista());
        assertEquals(0, new BigDecimal("480.00").compareTo(editada.getCusto()));
        assertEquals(caminhaoDaAlfa.getId(), editada.getVeiculo().getId());
        assertEquals(StatusManutencao.AGENDADA, editada.getStatus());
    }

    @Test
    @DisplayName("#008: a edicao tambem recusa custo negativo")
    void edicaoRecusaCustoNegativo() throws Exception {

        Manutencao manutencao = criarManutencao(caminhaoDaAlfa, StatusManutencao.AGENDADA);

        mockMvc.perform(post("/manutencoes/" + manutencao.getId() + "/editar")
                        .param("tipo", "PREVENTIVA")
                        .param("dataPrevista", LocalDate.now().toString())
                        .param("custo", "-1")
                        .with(csrf())
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(model().attribute("erro", containsString("negativo")));

        assertNull(manutencaoRepository.findById(manutencao.getId()).orElseThrow().getCusto());
    }

    @Test
    @DisplayName("#008: manutencao CONCLUIDA nao pode ser editada")
    void concluidaNaoEEditada() throws Exception {

        Manutencao manutencao = criarManutencaoConcluida(caminhaoDaAlfa);

        mockMvc.perform(get("/manutencoes/" + manutencao.getId() + "/editar")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attribute("erro", containsString("já foi concluída")));

        mockMvc.perform(post("/manutencoes/" + manutencao.getId() + "/editar")
                        .param("tipo", "CORRETIVA")
                        .param("dataPrevista", LocalDate.now().toString())
                        .param("custo", "999,00")
                        .with(csrf())
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/manutencoes"))
                .andExpect(flash().attributeExists("erro"));

        Manutencao depois = manutencaoRepository.findById(manutencao.getId()).orElseThrow();
        assertEquals(TipoManutencao.PREVENTIVA, depois.getTipo());
        assertNull(depois.getCusto());
    }

    /* ==================================================================
       Regra 4 - data de registro
       ================================================================== */

    @Test
    @DisplayName("#008-RN007: a data de registro e preenchida pelo sistema")
    void dataDeRegistroPeloSistema() throws Exception {

        LocalDateTime antesDoEnvio = LocalDateTime.now();
        LocalDate anoPassado = LocalDate.now().minusYears(1);

        // "dataRegistro" enviado a mao: o ManutencaoForm nao tem esse campo.
        mockMvc.perform(cadastro(caminhaoDaAlfa, "PREVENTIVA", anoPassado, "AGENDADA", "")
                        .param("dataRegistro", "2000-01-01T00:00")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(redirectedUrl("/manutencoes"));

        Manutencao manutencao = unicaManutencao();
        assertEquals(anoPassado, manutencao.getDataPrevista());
        assertNotNull(manutencao.getDataRegistro());
        assertFalse(manutencao.getDataRegistro().isBefore(antesDoEnvio));
        assertFalse(manutencao.getDataRegistro().isAfter(LocalDateTime.now()));
    }

    /* ==================================================================
       Regra 1 - isolamento por empresa
       ================================================================== */

    @Test
    @DisplayName("Regra 1: nao registra manutencao em veiculo de outra empresa (404)")
    void naoRegistraEmVeiculoDeOutraEmpresa() throws Exception {

        mockMvc.perform(cadastro(caminhaoDaBeta, "PREVENTIVA", LocalDate.now(), "EM_ANDAMENTO", "")
                        .with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isNotFound());

        assertEquals(0, manutencaoRepository.count());
        assertEquals(StatusVeiculo.DISPONIVEL, statusDe(caminhaoDaBeta));
    }

    @Test
    @DisplayName("Regra 1: Administrador de outra empresa nao ve nem altera a manutencao (404)")
    void outraEmpresaNaoAlcancaAManutencao() throws Exception {

        Manutencao manutencao = criarManutencao(caminhaoDaAlfa, StatusManutencao.AGENDADA);
        RequestPostProcessor comoAdminBeta = comoUsuario(adminBeta, beta);
        String base = "/manutencoes/" + manutencao.getId();

        mockMvc.perform(get(base + "/editar").with(comoAdminBeta))
                .andExpect(status().isNotFound());
        mockMvc.perform(post(base + "/editar")
                        .param("tipo", "CORRETIVA")
                        .param("dataPrevista", LocalDate.now().toString())
                        .with(csrf()).with(comoAdminBeta))
                .andExpect(status().isNotFound());
        mockMvc.perform(post(base + "/iniciar").with(csrf()).with(comoAdminBeta))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(base + "/concluir").with(comoAdminBeta))
                .andExpect(status().isNotFound());
        mockMvc.perform(conclusao(manutencao, LocalDate.now()).with(comoAdminBeta))
                .andExpect(status().isNotFound());

        // E a lista da Beta nao mostra a manutencao da Alfa.
        mockMvc.perform(get("/manutencoes").with(comoAdminBeta))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Caminhão da Alfa"))));

        assertEquals(StatusManutencao.AGENDADA, statusDe(manutencao));
        assertEquals(TipoManutencao.PREVENTIVA,
                manutencaoRepository.findById(manutencao.getId()).orElseThrow().getTipo());
    }

    /* ==================================================================
       Quem entra nas telas (#008-RN005 e #002-RN008)
       ================================================================== */

    @Test
    @DisplayName("#008-RN005: Motorista nao acessa as manutencoes")
    void motoristaNaoAcessa() throws Exception {

        Manutencao manutencao = criarManutencao(caminhaoDaAlfa, StatusManutencao.AGENDADA);
        RequestPostProcessor comoMotorista = comoUsuario(motoristaAlfa, alfa);

        mockMvc.perform(get("/manutencoes").with(comoMotorista))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/manutencoes/nova").with(comoMotorista))
                .andExpect(status().isForbidden());
        mockMvc.perform(cadastro(caminhaoDaAlfa, "PREVENTIVA", LocalDate.now(), "AGENDADA", "")
                        .with(comoMotorista))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/manutencoes/" + manutencao.getId() + "/iniciar")
                        .with(csrf()).with(comoMotorista))
                .andExpect(status().isForbidden());

        assertEquals(1, manutencaoRepository.count());
        assertEquals(StatusManutencao.AGENDADA, statusDe(manutencao));
    }

    @Test
    @DisplayName("#002-RN008: Operador leva 403 nas rotas de manutencao")
    void operadorNaoAcessa() throws Exception {

        Empresa equipe = empresaRepository.save(new Empresa("Equipe Gestão Fácil",
                Empresa.IDENTIFICADOR_DA_EQUIPE, "Centro de custo", "Centros de custo"));
        Usuario operador = criarUsuario(equipe, "jose.lopes", "José Lopes", Perfil.OPERADOR);
        RequestPostProcessor comoOperador = comoUsuario(operador, equipe);

        mockMvc.perform(get("/manutencoes").with(comoOperador))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/manutencoes/nova").with(comoOperador))
                .andExpect(status().isForbidden());
        mockMvc.perform(cadastro(caminhaoDaAlfa, "PREVENTIVA", LocalDate.now(), "AGENDADA", "")
                        .with(comoOperador))
                .andExpect(status().isForbidden());

        assertEquals(0, manutencaoRepository.count());
    }

    @Test
    @DisplayName("Quem nao esta logado nao registra manutencao")
    void visitanteNaoRegistra() throws Exception {

        mockMvc.perform(cadastro(caminhaoDaAlfa, "PREVENTIVA", LocalDate.now(), "AGENDADA", ""))
                .andExpect(status().is3xxRedirection());

        assertEquals(0, manutencaoRepository.count());
    }

    /* ==================================================================
       Telas
       ================================================================== */

    @Test
    @DisplayName("#008: a lista mostra os botoes conforme o status")
    void listaMostraBotoesPorStatus() throws Exception {

        Veiculo picape = criarVeiculo(alfa, "Picape da Alfa", "DEF2G34", "00987654321");
        Manutencao agendada = criarManutencao(caminhaoDaAlfa, StatusManutencao.AGENDADA);
        Manutencao concluida = criarManutencaoConcluida(picape);

        mockMvc.perform(get("/manutencoes").with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Caminhão da Alfa")))
                .andExpect(content().string(containsString("Picape da Alfa")))
                .andExpect(content().string(
                        containsString("/manutencoes/" + agendada.getId() + "/iniciar")))
                .andExpect(content().string(
                        containsString("/manutencoes/" + agendada.getId() + "/editar")))
                .andExpect(content().string(
                        not(containsString("/manutencoes/" + concluida.getId() + "/editar"))))
                .andExpect(content().string(
                        not(containsString("/manutencoes/" + concluida.getId() + "/concluir"))))
                .andExpect(content().string(
                        containsString("/manutencoes/" + concluida.getId() + "/anexos")));
    }

    @Test
    @DisplayName("#008: o painel do Administrador leva as manutencoes")
    void painelTemOBotao() throws Exception {

        mockMvc.perform(get("/painel").with(comoUsuario(adminAlfa, alfa)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/manutencoes\"")))
                .andExpect(content().string(not(containsString("em construção"))));
    }

    @Test
    @DisplayName("#008: os formularios trazem o aviso de sem conexao")
    void formulariosTrazemOAviso() throws Exception {

        Manutencao manutencao = criarManutencao(caminhaoDaAlfa, StatusManutencao.AGENDADA);

        for (String tela : List.of("/manutencoes/nova",
                "/manutencoes/" + manutencao.getId() + "/editar",
                "/manutencoes/" + manutencao.getId() + "/concluir")) {
            mockMvc.perform(get(tela).with(comoUsuario(adminAlfa, alfa)))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("id=\"aviso-sem-conexao\"")))
                    .andExpect(content().string(containsString("data-exige-conexao")))
                    .andExpect(content().string(containsString("/js/aviso-sem-conexao.js")));
        }
    }

    @Test
    @DisplayName("Regra 6: as telas de manutencao nao tem rotulo fixo de centro de custo")
    void telasNaoTemRotuloFixo() throws Exception {

        Manutencao daBeta = criarManutencao(caminhaoDaBeta, StatusManutencao.AGENDADA);
        RequestPostProcessor comoAdminBeta = comoUsuario(adminBeta, beta);

        for (String tela : List.of("/manutencoes", "/manutencoes/nova",
                "/manutencoes/" + daBeta.getId() + "/editar",
                "/manutencoes/" + daBeta.getId() + "/concluir",
                "/manutencoes/" + daBeta.getId() + "/anexos")) {
            mockMvc.perform(get(tela).with(comoAdminBeta))
                    .andExpect(status().isOk())
                    .andExpect(content().string(not(containsString("Obra"))));
        }
    }

    /* ==================================================================
       Auxiliares
       ================================================================== */

    private RequestPostProcessor comoUsuario(Usuario usuario, Empresa empresa) {
        return user(new UsuarioAutenticado(usuario, empresa));
    }

    /**
     * O POST de cadastro com os campos que todo teste envia, como texto.
     *
     * ATENCAO a armadilha do .param repetido: para variar um destes campos,
     * passe outro valor AQUI. A data de conclusao fica de fora, para cada
     * teste acrescentar a sua.
     */
    private MockHttpServletRequestBuilder cadastro(Veiculo veiculo, String tipo,
                                                   LocalDate dataPrevista, String status,
                                                   String custo) {
        return post("/manutencoes")
                .param("veiculoId", veiculo.getId().toString())
                .param("tipo", tipo)
                .param("dataPrevista", dataPrevista.toString())
                .param("status", status)
                .param("custo", custo)
                .with(csrf());
    }

    /** Sem custo: o teste que precisar acrescenta o seu .param("custo", ...). */
    private MockHttpServletRequestBuilder conclusao(Manutencao manutencao, LocalDate data) {
        return post("/manutencoes/" + manutencao.getId() + "/concluir")
                .param("dataConclusao", data.toString())
                .with(csrf());
    }

    /** Grava direto no banco, sem passar pelas regras: o veiculo nao muda. */
    private Manutencao criarManutencao(Veiculo veiculo, StatusManutencao status) {
        return manutencaoRepository.save(new Manutencao(veiculo.getEmpresa(), veiculo,
                TipoManutencao.PREVENTIVA, LocalDate.now(), null, status, null));
    }

    /** Uma manutencao em andamento COM o veiculo em manutencao, como a tela deixaria. */
    private Manutencao criarManutencaoEmAndamento(Veiculo veiculo) {
        veiculo.setStatus(StatusVeiculo.EM_MANUTENCAO);
        veiculoRepository.save(veiculo);
        return criarManutencao(veiculo, StatusManutencao.EM_ANDAMENTO);
    }

    private Manutencao criarManutencaoConcluida(Veiculo veiculo) {
        return manutencaoRepository.save(new Manutencao(veiculo.getEmpresa(), veiculo,
                TipoManutencao.PREVENTIVA, LocalDate.now().minusDays(5), null,
                StatusManutencao.CONCLUIDA, LocalDate.now().minusDays(1)));
    }

    private Manutencao unicaManutencao() {
        List<Manutencao> manutencoes = manutencaoRepository.findAll();
        assertEquals(1, manutencoes.size());
        return manutencoes.get(0);
    }

    private StatusVeiculo statusDe(Veiculo veiculo) {
        return veiculoRepository.findById(veiculo.getId()).orElseThrow().getStatus();
    }

    private StatusManutencao statusDe(Manutencao manutencao) {
        return manutencaoRepository.findById(manutencao.getId()).orElseThrow().getStatus();
    }

    private Usuario criarUsuario(Empresa empresa, String login, String nome, Perfil perfil) {
        return usuarioRepository.save(new Usuario(empresa, nome, login,
                passwordEncoder.encode("senha-de-teste-123"), perfil));
    }

    private Veiculo criarVeiculo(Empresa empresa, String nome, String placa, String renavam) {
        return veiculoRepository.save(new Veiculo(empresa, nome, 2020, renavam, placa,
                TipoCombustivel.DIESEL_S10));
    }
}
