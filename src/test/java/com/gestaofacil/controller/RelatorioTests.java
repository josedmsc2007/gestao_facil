package com.gestaofacil.controller;

import com.gestaofacil.controller.form.RelatorioFiltroForm;
import com.gestaofacil.model.Abastecimento;
import com.gestaofacil.model.CentroCusto;
import com.gestaofacil.model.Empresa;
import com.gestaofacil.model.Manutencao;
import com.gestaofacil.model.Perfil;
import com.gestaofacil.model.StatusManutencao;
import com.gestaofacil.model.StatusVeiculo;
import com.gestaofacil.model.TipoCombustivel;
import com.gestaofacil.model.TipoManutencao;
import com.gestaofacil.model.UsoVeiculo;
import com.gestaofacil.model.Usuario;
import com.gestaofacil.model.Veiculo;
import com.gestaofacil.repository.AbastecimentoRepository;
import com.gestaofacil.repository.CentroCustoRepository;
import com.gestaofacil.repository.EmpresaRepository;
import com.gestaofacil.repository.ManutencaoRepository;
import com.gestaofacil.repository.UsoVeiculoRepository;
import com.gestaofacil.repository.UsuarioRepository;
import com.gestaofacil.repository.VeiculoRepository;
import com.gestaofacil.security.UsuarioAutenticado;
import com.gestaofacil.service.Relatorio;
import com.gestaofacil.service.RelatorioService;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Card #009: relatorio de uso da frota.
 *
 * OS DADOS DE MARCO DE 2026
 * Quase todo teste gera o relatorio de 01/03/2026 a 31/03/2026, sobre os
 * lancamentos abaixo, gravados direto no banco (sem passar pelas regras de
 * #006 a #008, que nao sao o assunto aqui). Os que estao "fora" existem para
 * provar que o periodo corta certo nas duas pontas.
 *
 *   Saidas
 *     s1  caminhao  joao   Obra Norte  05/03 07:00, devolvida 05/03 18:00
 *     s2  carro     maria  Obra Sul    31/03 23:30, em uso
 *     --  caminhao  joao   Obra Norte  28/02 23:59        (fora)
 *     --  caminhao  joao   Obra Norte  01/04 00:00        (fora)
 *   Abastecimentos
 *     a1  caminhao  joao   01/03  100,500 L  R$ 600,00  "Posto Shell Centro"
 *     a2  carro     maria  31/03   40,250 L  R$ 250,10  "Auto Posto Ipiranga"
 *     --  caminhao  joao   01/04                          (fora)
 *   Manutencoes
 *     m1  caminhao PREVENTIVA CONCLUIDA    prev 20/02, concl 10/03, R$ 350
 *     m3  caminhao PREVENTIVA AGENDADA     prev 20/03, R$ 200 (nao soma)
 *     m4  carro    CORRETIVA  EM_ANDAMENTO prev 21/03, R$ 300 (nao soma)
 *     m5  caminhao PREVENTIVA CANCELADA    prev 22/03, R$ 400 (nao soma)
 *     m6  carro    CORRETIVA  CONCLUIDA    prev 01/03, concl 25/03, sem custo
 *     --  caminhao CORRETIVA  CONCLUIDA    prev 15/03, concl 02/04 (fora:
 *         a concluida vale pela data de conclusao)
 *
 * Totais de marco: 2 saidas, 2 abastecimentos, 140,750 L, R$ 850,10 de
 * abastecimento, R$ 350,00 de manutencao, R$ 1.200,10 no total.
 *
 * A Beta tem lancamentos em marco tambem, com valores bem diferentes, para
 * que qualquer vazamento entre empresas apareca nas somas.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RelatorioTests {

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
    private AbastecimentoRepository abastecimentoRepository;

    @Autowired
    private ManutencaoRepository manutencaoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Empresa alfa;
    private Empresa beta;

    private Usuario adminAlfa;
    private Usuario joao;
    private Usuario maria;
    private Usuario adminBeta;
    private Usuario motoristaBeta;

    private Veiculo caminhao;
    private Veiculo carro;
    private Veiculo velho;
    private Veiculo caminhaoDaBeta;

    private CentroCusto obraNorte;
    private CentroCusto obraSul;
    private CentroCusto rotaDaBeta;

    private UsoVeiculo s1;
    private UsoVeiculo s2;
    private Abastecimento a1;
    private Abastecimento a2;
    private Manutencao m1;
    private Manutencao m3;
    private Manutencao m4;
    private Manutencao m5;
    private Manutencao m6;

    @BeforeEach
    void prepararDados() {
        alfa = empresaRepository.save(
                new Empresa("Construtora Alfa", "construtora-alfa", "Obra", "Obras"));
        beta = empresaRepository.save(
                new Empresa("Transportadora Beta", "transportadora-beta", "Rota", "Rotas"));

        adminAlfa = criarUsuario(alfa, "chefe.alfa", "Chefe da Alfa", Perfil.ADMINISTRADOR);
        joao = criarUsuario(alfa, "joao", "João Motorista", Perfil.MOTORISTA);
        maria = criarUsuario(alfa, "maria", "Maria Motorista", Perfil.MOTORISTA);
        adminBeta = criarUsuario(beta, "chefe.beta", "Chefe da Beta", Perfil.ADMINISTRADOR);
        motoristaBeta = criarUsuario(beta, "pedro", "Pedro da Beta", Perfil.MOTORISTA);

        caminhao = criarVeiculo(alfa, "Caminhão da Alfa", "ABC1D23", "00123456789",
                TipoCombustivel.DIESEL_S10);
        carro = criarVeiculo(alfa, "Carro da Alfa", "DEF2G34", "00987654321",
                TipoCombustivel.FLEX);
        velho = criarVeiculo(alfa, "Velho da Alfa", "GHI3J45", "00555555555",
                TipoCombustivel.GASOLINA);
        caminhaoDaBeta = criarVeiculo(beta, "Caminhão da Beta", "XYZ9876", "99988877766",
                TipoCombustivel.DIESEL_S10);

        obraNorte = centroCustoRepository.save(
                new CentroCusto(alfa, "Obra Norte", "Belém", "PA", null));
        obraSul = centroCustoRepository.save(
                new CentroCusto(alfa, "Obra Sul", "Porto Alegre", "RS", null));
        rotaDaBeta = centroCustoRepository.save(
                new CentroCusto(beta, "Rota da Beta", "Recife", "PE", null));

        // --- Saidas -----------------------------------------------------
        s1 = criarSaida(caminhao, joao, obraNorte, LocalDateTime.of(2026, 3, 5, 7, 0));
        s1.registrarDevolucao(LocalDateTime.of(2026, 3, 5, 18, 0), joao);
        usoVeiculoRepository.save(s1);
        s2 = criarSaida(carro, maria, obraSul, LocalDateTime.of(2026, 3, 31, 23, 30));
        criarSaida(caminhao, joao, obraNorte, LocalDateTime.of(2026, 2, 28, 23, 59));
        criarSaida(caminhao, joao, obraNorte, LocalDateTime.of(2026, 4, 1, 0, 0));

        // --- Abastecimentos ---------------------------------------------
        a1 = criarAbastecimento(caminhao, joao, LocalDate.of(2026, 3, 1), "100.500", "600.00",
                "Posto Shell Centro");
        a2 = criarAbastecimento(carro, maria, LocalDate.of(2026, 3, 31), "40.250", "250.10",
                "Auto Posto Ipiranga");
        criarAbastecimento(caminhao, joao, LocalDate.of(2026, 4, 1), "10.000", "99.00", "Shell");

        // --- Manutencoes ------------------------------------------------
        m1 = criarManutencao(caminhao, TipoManutencao.PREVENTIVA, LocalDate.of(2026, 2, 20),
                "350.00", StatusManutencao.CONCLUIDA, LocalDate.of(2026, 3, 10));
        m3 = criarManutencao(caminhao, TipoManutencao.PREVENTIVA, LocalDate.of(2026, 3, 20),
                "200.00", StatusManutencao.AGENDADA, null);
        m4 = criarManutencao(carro, TipoManutencao.CORRETIVA, LocalDate.of(2026, 3, 21),
                "300.00", StatusManutencao.EM_ANDAMENTO, null);
        m5 = criarManutencao(caminhao, TipoManutencao.PREVENTIVA, LocalDate.of(2026, 3, 22),
                "400.00", StatusManutencao.CANCELADA, null);
        m6 = criarManutencao(carro, TipoManutencao.CORRETIVA, LocalDate.of(2026, 3, 1),
                null, StatusManutencao.CONCLUIDA, LocalDate.of(2026, 3, 25));
        criarManutencao(caminhao, TipoManutencao.CORRETIVA, LocalDate.of(2026, 3, 15),
                "1000.00", StatusManutencao.CONCLUIDA, LocalDate.of(2026, 4, 2));

        // --- Beta, em marco ---------------------------------------------
        criarSaida(caminhaoDaBeta, motoristaBeta, rotaDaBeta, LocalDateTime.of(2026, 3, 10, 8, 0));
        criarAbastecimento(caminhaoDaBeta, motoristaBeta, LocalDate.of(2026, 3, 10), "999.000",
                "9999.00", "Posto da Beta");
        criarManutencao(caminhaoDaBeta, TipoManutencao.CORRETIVA, LocalDate.of(2026, 3, 1),
                "7777.00", StatusManutencao.CONCLUIDA, LocalDate.of(2026, 3, 11));

        // --- Desativados (#009-RN006) -----------------------------------
        velho.setStatus(StatusVeiculo.INATIVO);
        veiculoRepository.save(velho);
        maria.setAtivo(false);
        usuarioRepository.save(maria);
        obraSul.setAtivo(false);
        centroCustoRepository.save(obraSul);
    }

    /* ==================================================================
       Periodo (#009-RN004 e RN005) e resumo (RF02 e RN010)
       ================================================================== */

    @Test
    @DisplayName("#009-RF02: o periodo sem outros filtros traz as tres listas e o resumo certo")
    void periodoSemOutrosFiltros() throws Exception {

        MvcResult resposta = mockMvc.perform(deMarco())
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "id=\"resumo-saidas\">2</span>")))
                .andExpect(content().string(containsString(
                        "id=\"resumo-abastecimentos\">2</span>")))
                .andExpect(content().string(containsString(
                        "id=\"resumo-litros\">140,750</span>")))
                .andExpect(content().string(containsString(
                        "id=\"resumo-gasto-abastecimento\">R$ 850,10</span>")))
                .andExpect(content().string(containsString(
                        "id=\"resumo-gasto-manutencao\">R$ 350,00</span>")))
                .andExpect(content().string(containsString(
                        "id=\"resumo-custo-total\">R$ 1.200,10</span>")))
                .andReturn();

        Relatorio relatorio = relatorioDe(resposta);
        assertEquals(List.of(s1.getId(), s2.getId()), idsDasSaidas(relatorio));
        assertEquals(List.of(a1.getId(), a2.getId()), idsDosAbastecimentos(relatorio));
        assertEquals(List.of(m1.getId(), m3.getId(), m4.getId(), m5.getId(), m6.getId()),
                idsDasManutencoes(relatorio));
        assertTrue(relatorio.getAvisos().isEmpty());
    }

    @Test
    @DisplayName("#009-RN011: datas, horas, litros, reais e saida em aberto formatados")
    void formatacao() throws Exception {

        mockMvc.perform(deMarco())
                .andExpect(content().string(containsString(">05/03/2026 07:00<")))
                .andExpect(content().string(containsString(">05/03/2026 18:00<")))
                .andExpect(content().string(containsString(">Em uso</span>")))
                .andExpect(content().string(containsString(">01/03/2026<")))
                .andExpect(content().string(containsString(">100,500<")))
                .andExpect(content().string(containsString(">R$ 600,00<")))
                .andExpect(content().string(containsString(">R$ 250,10<")))
                .andExpect(content().string(containsString(">10/03/2026<")));
    }

    @Test
    @DisplayName("#009-RN010: so a CONCLUIDA soma; as outras aparecem com o status")
    void soConcluidaSoma() throws Exception {

        MvcResult resposta = mockMvc.perform(deMarco().param("tipos", "MANUTENCOES"))
                .andExpect(content().string(containsString(">Agendada</td>")))
                .andExpect(content().string(containsString(">Em andamento</td>")))
                .andExpect(content().string(containsString(">Cancelada</td>")))
                .andExpect(content().string(containsString(">Concluída</td>")))
                .andReturn();

        Relatorio relatorio = relatorioDe(resposta);
        assertEquals(5, relatorio.getManutencoes().size());
        // m1 (350) + m6 (sem custo = 0). Agendada, em andamento e cancelada nao.
        assertValor("350.00", relatorio.getGastoComManutencao());
        assertValor("350.00", relatorio.getCustoTotal());
    }

    @Test
    @DisplayName("#009-RN004: sem periodo, o relatorio usa o mes atual com os tres tipos")
    void semPeriodoUsaOMesAtual() throws Exception {

        LocalDate hoje = LocalDate.now();

        MvcResult resposta = mockMvc.perform(get("/relatorios").with(comoAdminAlfa()))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("relatorio"))
                .andReturn();

        RelatorioFiltroForm filtro = (RelatorioFiltroForm)
                resposta.getModelAndView().getModel().get("filtro");
        assertEquals(hoje.withDayOfMonth(1), filtro.getDataInicial());
        assertEquals(hoje.withDayOfMonth(hoje.lengthOfMonth()), filtro.getDataFinal());
        assertEquals(3, filtro.getTipos().size());
    }

    @Test
    @DisplayName("#009-RN004: data final antes da inicial e recusada, e os filtros ficam")
    void periodoInvertidoERecusado() throws Exception {

        mockMvc.perform(get("/relatorios")
                        .param("dataInicial", "2026-03-31")
                        .param("dataFinal", "2026-03-01")
                        .param("posto", "shell")
                        .with(comoAdminAlfa()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("erro", RelatorioService.MENSAGEM_PERIODO_INVERTIDO))
                .andExpect(model().attributeDoesNotExist("relatorio"))
                .andExpect(content().string(containsString("value=\"2026-03-31\"")))
                .andExpect(content().string(containsString("value=\"shell\"")));
    }

    @Test
    @DisplayName("#009-RN004: data invalida no endereco vira erro do campo, sem relatorio")
    void dataInvalidaVolta() throws Exception {

        mockMvc.perform(get("/relatorios")
                        .param("dataInicial", "ontem")
                        .with(comoAdminAlfa()))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("filtro", "dataInicial"))
                .andExpect(model().attributeDoesNotExist("relatorio"))
                .andExpect(content().string(containsString("Informe uma data válida.")));
    }

    @Test
    @DisplayName("#009-RN005: a ponta final do periodo entra inteira, ate 23:59 do ultimo dia")
    void periodoDeUmDia() throws Exception {

        Relatorio relatorio = relatorioDe(mockMvc.perform(get("/relatorios")
                        .param("dataInicial", "2026-03-31")
                        .param("dataFinal", "2026-03-31")
                        .with(comoAdminAlfa()))
                .andReturn());

        assertEquals(List.of(s2.getId()), idsDasSaidas(relatorio));
        assertEquals(List.of(a2.getId()), idsDosAbastecimentos(relatorio));
        assertTrue(relatorio.getManutencoes().isEmpty());
    }

    /* ==================================================================
       Tipos de lancamento
       ================================================================== */

    @Test
    @DisplayName("#009: desmarcar saidas tira a lista e o numero do resumo")
    void semSaidas() throws Exception {

        MvcResult resposta = mockMvc.perform(deMarco()
                        .param("tipos", "ABASTECIMENTOS", "MANUTENCOES")
                        .param("_tipos", "on"))
                .andExpect(content().string(containsString("id=\"resumo-saidas\">—</span>")))
                .andExpect(content().string(not(containsString("id=\"lista-saidas\""))))
                .andReturn();

        Relatorio relatorio = relatorioDe(resposta);
        assertFalse(relatorio.isMostrarSaidas());
        assertEquals(0, relatorio.getQuantidadeDeSaidas());
        assertTrue(relatorio.getAvisos().isEmpty());
        assertValor("1200.10", relatorio.getCustoTotal());
    }

    @Test
    @DisplayName("#009: desmarcar abastecimentos tira a lista e os valores dela do resumo")
    void semAbastecimentos() throws Exception {

        Relatorio relatorio = relatorioDe(mockMvc.perform(deMarco()
                        .param("tipos", "SAIDAS", "MANUTENCOES")
                        .param("_tipos", "on"))
                .andExpect(content().string(not(containsString("id=\"lista-abastecimentos\""))))
                .andReturn());

        assertFalse(relatorio.isMostrarAbastecimentos());
        assertEquals(0, relatorio.getQuantidadeDeAbastecimentos());
        assertValor("0", relatorio.getTotalLitros());
        assertValor("0", relatorio.getGastoComAbastecimento());
        assertValor("350.00", relatorio.getCustoTotal());
        assertEquals(2, relatorio.getQuantidadeDeSaidas());
    }

    @Test
    @DisplayName("#009: desmarcar manutencoes tira a lista e o gasto dela do resumo")
    void semManutencoes() throws Exception {

        Relatorio relatorio = relatorioDe(mockMvc.perform(deMarco()
                        .param("tipos", "SAIDAS", "ABASTECIMENTOS")
                        .param("_tipos", "on"))
                .andExpect(content().string(containsString(
                        "id=\"resumo-gasto-manutencao\">—</span>")))
                .andExpect(content().string(not(containsString("id=\"lista-manutencoes\""))))
                .andReturn());

        assertFalse(relatorio.isMostrarManutencoes());
        assertValor("0", relatorio.getGastoComManutencao());
        assertValor("850.10", relatorio.getCustoTotal());
    }

    @Test
    @DisplayName("#009: desmarcar os tres tipos e recusado com mensagem")
    void nenhumTipoERecusado() throws Exception {

        // So o campo escondido "_tipos", como o navegador envia quando todas
        // as caixas estao desmarcadas.
        mockMvc.perform(deMarco().param("_tipos", "on"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("erro", RelatorioService.MENSAGEM_SEM_TIPO))
                .andExpect(model().attributeDoesNotExist("relatorio"));
    }

    /* ==================================================================
       Filtros (#009-RN007 e RN008), cada um sozinho
       ================================================================== */

    @Test
    @DisplayName("#009-RN008: filtro de veiculo vale para as tres listas")
    void filtroDeVeiculo() throws Exception {

        Relatorio relatorio = gerar(deMarco().param("veiculoId", carro.getId().toString()));

        assertEquals(List.of(s2.getId()), idsDasSaidas(relatorio));
        assertEquals(List.of(a2.getId()), idsDosAbastecimentos(relatorio));
        assertEquals(List.of(m4.getId(), m6.getId()), idsDasManutencoes(relatorio));
        assertValor("0", relatorio.getGastoComManutencao());
        assertValor("250.10", relatorio.getCustoTotal());
    }

    @Test
    @DisplayName("#009-RN008: filtro de combustivel usa o combustivel do veiculo")
    void filtroDeCombustivel() throws Exception {

        Relatorio diesel = gerar(deMarco().param("combustivel", "DIESEL_S10"));
        assertEquals(List.of(s1.getId()), idsDasSaidas(diesel));
        assertEquals(List.of(a1.getId()), idsDosAbastecimentos(diesel));
        assertEquals(List.of(m1.getId(), m3.getId(), m5.getId()), idsDasManutencoes(diesel));

        Relatorio gnv = gerar(deMarco().param("combustivel", "GNV"));
        assertTrue(gnv.isVazio());
    }

    @Test
    @DisplayName("#009-RN009: filtro de motorista esconde as manutencoes e explica")
    void filtroDeMotorista() throws Exception {

        MvcResult resposta = mockMvc.perform(deMarco()
                        .param("motoristaId", joao.getId().toString()))
                .andExpect(content().string(containsString(
                        "Manutenções não têm motorista, por isso não aparecem com esse filtro.")))
                .andReturn();

        Relatorio relatorio = relatorioDe(resposta);
        assertEquals(List.of(s1.getId()), idsDasSaidas(relatorio));
        assertEquals(List.of(a1.getId()), idsDosAbastecimentos(relatorio));
        assertFalse(relatorio.isMostrarManutencoes());
        assertValor("0", relatorio.getGastoComManutencao());
        assertValor("600.00", relatorio.getCustoTotal());
    }

    @Test
    @DisplayName("#009-RN009: centro de custo so vale para saidas, e o aviso usa o rotulo")
    void filtroDeCentroDeCusto() throws Exception {

        MvcResult resposta = mockMvc.perform(deMarco()
                        .param("centroCustoId", obraNorte.getId().toString()))
                .andExpect(content().string(containsString(
                        "Abastecimentos não têm obra, por isso não aparecem com esse filtro.")))
                .andExpect(content().string(containsString(
                        "Manutenções não têm obra, por isso não aparecem com esse filtro.")))
                .andReturn();

        Relatorio relatorio = relatorioDe(resposta);
        assertEquals(List.of(s1.getId()), idsDasSaidas(relatorio));
        assertFalse(relatorio.isMostrarAbastecimentos());
        assertFalse(relatorio.isMostrarManutencoes());
        assertValor("0", relatorio.getCustoTotal());
    }

    @Test
    @DisplayName("#009-RN008: situacao EM_USO e DEVOLVIDA")
    void filtroDeSituacao() throws Exception {

        MvcResult emUso = mockMvc.perform(deMarco().param("situacaoSaida", "EM_USO"))
                .andExpect(content().string(containsString(
                        "Abastecimentos não têm situação da saída, por isso não aparecem com"
                                + " esse filtro.")))
                .andReturn();
        assertEquals(List.of(s2.getId()), idsDasSaidas(relatorioDe(emUso)));

        Relatorio devolvidas = gerar(deMarco().param("situacaoSaida", "DEVOLVIDA"));
        assertEquals(List.of(s1.getId()), idsDasSaidas(devolvidas));
        assertFalse(devolvidas.isMostrarAbastecimentos());
        assertFalse(devolvidas.isMostrarManutencoes());
    }

    @Test
    @DisplayName("#009-RN008: posto busca parte do nome, sem diferenciar maiusculas")
    void filtroDePosto() throws Exception {

        MvcResult shell = mockMvc.perform(deMarco().param("posto", "shell"))
                .andExpect(content().string(containsString(
                        "Saídas não têm posto, por isso não aparecem com esse filtro.")))
                .andExpect(content().string(containsString(
                        "Manutenções não têm posto, por isso não aparecem com esse filtro.")))
                .andReturn();
        assertEquals(List.of(a1.getId()), idsDosAbastecimentos(relatorioDe(shell)));

        assertEquals(List.of(a2.getId()),
                idsDosAbastecimentos(gerar(deMarco().param("posto", "IPIRANGA"))));
        assertEquals(List.of(a1.getId(), a2.getId()),
                idsDosAbastecimentos(gerar(deMarco().param("posto", "  PoStO  "))));
        assertTrue(gerar(deMarco().param("posto", "Petrobras")).isVazio());
    }

    @Test
    @DisplayName("#009-RN008: tipo de manutencao")
    void filtroDeTipoDeManutencao() throws Exception {

        MvcResult resposta = mockMvc.perform(deMarco().param("tipoManutencao", "CORRETIVA"))
                .andExpect(content().string(containsString(
                        "Saídas não têm tipo de manutenção, por isso não aparecem com esse"
                                + " filtro.")))
                .andReturn();

        Relatorio relatorio = relatorioDe(resposta);
        assertEquals(List.of(m4.getId(), m6.getId()), idsDasManutencoes(relatorio));
        assertFalse(relatorio.isMostrarSaidas());
        assertFalse(relatorio.isMostrarAbastecimentos());
    }

    @Test
    @DisplayName("#009-RN008: status de manutencao")
    void filtroDeStatusDeManutencao() throws Exception {

        Relatorio concluidas = gerar(deMarco().param("statusManutencao", "CONCLUIDA"));
        assertEquals(List.of(m1.getId(), m6.getId()), idsDasManutencoes(concluidas));
        assertValor("350.00", concluidas.getGastoComManutencao());

        Relatorio canceladas = gerar(deMarco().param("statusManutencao", "CANCELADA"));
        assertEquals(List.of(m5.getId()), idsDasManutencoes(canceladas));
        assertValor("0", canceladas.getCustoTotal());

        Relatorio agendadas = gerar(deMarco().param("statusManutencao", "AGENDADA"));
        assertEquals(List.of(m3.getId()), idsDasManutencoes(agendadas));
    }

    /* ==================================================================
       Filtros combinados (#009-RN001)
       ================================================================== */

    @Test
    @DisplayName("#009-RN001: motorista e centro de custo juntos, com aviso no plural")
    void motoristaECentroDeCusto() throws Exception {

        MvcResult resposta = mockMvc.perform(deMarco()
                        .param("motoristaId", joao.getId().toString())
                        .param("centroCustoId", obraNorte.getId().toString()))
                .andExpect(content().string(containsString(
                        "Manutenções não têm motorista nem obra, por isso não aparecem com"
                                + " esses filtros.")))
                .andReturn();

        Relatorio relatorio = relatorioDe(resposta);
        assertEquals(List.of(s1.getId()), idsDasSaidas(relatorio));
        assertEquals(2, relatorio.getAvisos().size());
    }

    @Test
    @DisplayName("#009-RN001: veiculo, motorista e situacao juntos")
    void veiculoMotoristaESituacao() throws Exception {

        Relatorio comResultado = gerar(deMarco()
                .param("veiculoId", caminhao.getId().toString())
                .param("motoristaId", joao.getId().toString())
                .param("situacaoSaida", "DEVOLVIDA"));
        assertEquals(List.of(s1.getId()), idsDasSaidas(comResultado));

        // O carro foi com a Maria: com o Joao, nada.
        Relatorio semResultado = gerar(deMarco()
                .param("veiculoId", carro.getId().toString())
                .param("motoristaId", joao.getId().toString()));
        assertTrue(semResultado.isVazio());
    }

    @Test
    @DisplayName("#009-RN001: veiculo, tipo e status de manutencao juntos")
    void veiculoTipoEStatus() throws Exception {

        Relatorio relatorio = gerar(deMarco()
                .param("veiculoId", caminhao.getId().toString())
                .param("tipoManutencao", "PREVENTIVA")
                .param("statusManutencao", "CONCLUIDA"));

        assertEquals(List.of(m1.getId()), idsDasManutencoes(relatorio));
        assertValor("350.00", relatorio.getCustoTotal());
    }

    @Test
    @DisplayName("#009-RN001: combustivel e posto juntos")
    void combustivelEPosto() throws Exception {

        assertEquals(List.of(a2.getId()), idsDosAbastecimentos(gerar(deMarco()
                .param("combustivel", "FLEX")
                .param("posto", "posto"))));
        assertTrue(gerar(deMarco()
                .param("combustivel", "FLEX")
                .param("posto", "shell")).isVazio());
    }

    @Test
    @DisplayName("#009-RN009: se nenhuma lista sobra, so os avisos e a mensagem de vazio")
    void nenhumaListaSobra() throws Exception {

        // Posto so vale para abastecimentos, e abastecimentos esta desmarcado.
        mockMvc.perform(deMarco()
                        .param("tipos", "SAIDAS", "MANUTENCOES")
                        .param("_tipos", "on")
                        .param("posto", "shell"))
                .andExpect(content().string(containsString(
                        "Nenhum lançamento encontrado para os filtros escolhidos.")))
                .andExpect(content().string(containsString("Saídas não têm posto")))
                .andExpect(content().string(containsString("Manutenções não têm posto")));
    }

    /* ==================================================================
       Sem resultado (#009-RN012) e filtros preenchidos (RN013)
       ================================================================== */

    @Test
    @DisplayName("#009-RN012: sem lancamentos, mensagem amigavel e sem erro")
    void semResultados() throws Exception {

        mockMvc.perform(get("/relatorios")
                        .param("dataInicial", "2025-01-01")
                        .param("dataFinal", "2025-01-31")
                        .with(comoAdminAlfa()))
                .andExpect(status().isOk())
                .andExpect(model().attributeDoesNotExist("erro"))
                .andExpect(content().string(containsString(
                        "Nenhum lançamento encontrado para os filtros escolhidos.")))
                .andExpect(content().string(containsString(
                        "id=\"resumo-custo-total\">R$ 0,00</span>")));
    }

    @Test
    @DisplayName("#009-RN013: os filtros continuam preenchidos depois de gerar")
    void filtrosContinuamPreenchidos() throws Exception {

        mockMvc.perform(deMarco()
                        .param("veiculoId", caminhao.getId().toString())
                        .param("combustivel", "DIESEL_S10")
                        .param("posto", "Shell")
                        .param("tipos", "ABASTECIMENTOS")
                        .param("_tipos", "on"))
                .andExpect(content().string(containsString("value=\"2026-03-01\"")))
                .andExpect(content().string(containsString("value=\"2026-03-31\"")))
                .andExpect(content().string(containsString("value=\"Shell\"")))
                .andExpect(content().string(containsString(
                        "value=\"" + caminhao.getId() + "\" selected=\"selected\"")))
                .andExpect(content().string(containsString(
                        "value=\"DIESEL_S10\" selected=\"selected\"")))
                .andExpect(content().string(containsString(
                        "value=\"ABASTECIMENTOS\" id=\"tipos2\" name=\"tipos\" checked=\"checked\"")))
                .andExpect(content().string(not(containsString(
                        "value=\"SAIDAS\" id=\"tipos1\" name=\"tipos\" checked"))))
                // Os filtros usados, em texto, para a impressao.
                .andExpect(content().string(containsString("Período: 01/03/2026 a 31/03/2026")))
                .andExpect(content().string(containsString("Posto: Shell")));
    }

    /* ==================================================================
       Caixas de selecao (#009-RN006)
       ================================================================== */

    @Test
    @DisplayName("#009-RN006: veiculo, motorista e centro de custo desativados aparecem")
    void desativadosNasCaixas() throws Exception {

        mockMvc.perform(deMarco())
                .andExpect(content().string(containsString("Velho da Alfa (GHI-3J45) (inativo)")))
                .andExpect(content().string(containsString("Maria Motorista (inativo)")))
                .andExpect(content().string(containsString("Obra Sul (inativo)")))
                .andExpect(content().string(containsString(">João Motorista</option>")))
                // O Administrador nao e motorista: fica fora da caixa.
                .andExpect(content().string(not(containsString(">Chefe da Alfa</option>"))));
    }

    @Test
    @DisplayName("#009-RN006: veiculo desativado ainda pode ser filtrado")
    void filtraVeiculoDesativado() throws Exception {

        // A Maria esta desativada e continua no historico.
        Relatorio relatorio = gerar(deMarco().param("motoristaId", maria.getId().toString()));
        assertEquals(List.of(s2.getId()), idsDasSaidas(relatorio));
        assertEquals(List.of(a2.getId()), idsDosAbastecimentos(relatorio));
    }

    /* ==================================================================
       Regra 1 e #009-RN014
       ================================================================== */

    @Test
    @DisplayName("#009-RN002: dados da outra empresa nunca aparecem")
    void outraEmpresaNaoAparece() throws Exception {

        mockMvc.perform(deMarco())
                .andExpect(content().string(not(containsString("Caminhão da Beta"))))
                .andExpect(content().string(not(containsString("Pedro da Beta"))))
                .andExpect(content().string(not(containsString("Rota da Beta"))))
                .andExpect(content().string(not(containsString("Posto da Beta"))));

        // E a Beta ve so os dela.
        MvcResult daBeta = mockMvc.perform(get("/relatorios")
                        .param("dataInicial", "2026-03-01")
                        .param("dataFinal", "2026-03-31")
                        .with(user(new UsuarioAutenticado(adminBeta, beta))))
                .andExpect(content().string(not(containsString("Caminhão da Alfa"))))
                .andExpect(content().string(not(containsString("Obra Norte"))))
                .andReturn();
        Relatorio relatorio = relatorioDe(daBeta);
        assertEquals(1, relatorio.getQuantidadeDeSaidas());
        assertValor("17776.00", relatorio.getCustoTotal());
    }

    @Test
    @DisplayName("#009-RN014: veiculo, centro de custo ou motorista de outra empresa: 404")
    void idDeOutraEmpresaResponde404() throws Exception {

        mockMvc.perform(deMarco().param("veiculoId", caminhaoDaBeta.getId().toString()))
                .andExpect(status().isNotFound());
        mockMvc.perform(deMarco().param("centroCustoId", rotaDaBeta.getId().toString()))
                .andExpect(status().isNotFound());
        mockMvc.perform(deMarco().param("motoristaId", motoristaBeta.getId().toString()))
                .andExpect(status().isNotFound());
        // Um id que nao existe em lugar nenhum tambem.
        mockMvc.perform(deMarco().param("veiculoId", "999999"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("#009-RN003: Motorista nao acessa os relatorios")
    void motoristaNaoAcessa() throws Exception {
        mockMvc.perform(get("/relatorios").with(user(new UsuarioAutenticado(joao, alfa))))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("#002-RN008: Operador leva 403 nos relatorios")
    void operadorNaoAcessa() throws Exception {

        Empresa equipe = empresaRepository.save(new Empresa("Equipe Gestão Fácil",
                Empresa.IDENTIFICADOR_DA_EQUIPE, "Centro de custo", "Centros de custo"));
        Usuario operador = criarUsuario(equipe, "jose.lopes", "José Lopes", Perfil.OPERADOR);

        mockMvc.perform(get("/relatorios").with(user(new UsuarioAutenticado(operador, equipe))))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Quem nao esta logado vai para o login")
    void visitanteVaiParaOLogin() throws Exception {
        mockMvc.perform(get("/relatorios"))
                .andExpect(status().is3xxRedirection());
    }

    /* ==================================================================
       Telas
       ================================================================== */

    @Test
    @DisplayName("#009-RF03: botao Imprimir e o que some no papel")
    void imprimir() throws Exception {

        mockMvc.perform(deMarco())
                .andExpect(content().string(containsString("onclick=\"window.print()\"")))
                .andExpect(content().string(containsString(
                        "<form class=\"card card-body mb-4 nao-imprimir\"")))
                .andExpect(content().string(containsString("<div class=\"nao-imprimir\">")))
                .andExpect(content().string(containsString("id=\"filtros-usados\"")));
    }

    @Test
    @DisplayName("#009: o painel do Administrador leva aos relatorios")
    void painelTemOBotao() throws Exception {
        mockMvc.perform(get("/painel").with(comoAdminAlfa()))
                .andExpect(content().string(containsString("href=\"/relatorios\"")));
    }

    @Test
    @DisplayName("Regra 6: o relatorio usa o rotulo da empresa e nunca 'Obra' fixo")
    void rotuloDaEmpresa() throws Exception {

        mockMvc.perform(get("/relatorios")
                        .param("dataInicial", "2026-03-01")
                        .param("dataFinal", "2026-03-31")
                        .param("centroCustoId", rotaDaBeta.getId().toString())
                        .with(user(new UsuarioAutenticado(adminBeta, beta))))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Obra"))))
                .andExpect(content().string(containsString(">Rota</label>")))
                .andExpect(content().string(containsString("Rota: Rota da Beta")))
                .andExpect(content().string(containsString(
                        "Abastecimentos não têm rota, por isso")));
    }

    /* ==================================================================
       Auxiliares
       ================================================================== */

    private RequestPostProcessor comoAdminAlfa() {
        return user(new UsuarioAutenticado(adminAlfa, alfa));
    }

    /**
     * O relatorio de marco, como Administrador da Alfa.
     *
     * ATENCAO a armadilha do .param repetido: o periodo ja vai aqui. Teste
     * que precisa de outro periodo monta o GET inteiro.
     */
    private MockHttpServletRequestBuilder deMarco() {
        return get("/relatorios")
                .param("dataInicial", "2026-03-01")
                .param("dataFinal", "2026-03-31")
                .with(comoAdminAlfa());
    }

    private Relatorio gerar(MockHttpServletRequestBuilder requisicao) throws Exception {
        return relatorioDe(mockMvc.perform(requisicao)
                .andExpect(status().isOk())
                .andReturn());
    }

    private Relatorio relatorioDe(MvcResult resposta) {
        return (Relatorio) resposta.getModelAndView().getModel().get("relatorio");
    }

    private List<Long> idsDasSaidas(Relatorio relatorio) {
        return relatorio.getSaidas().stream().map(UsoVeiculo::getId).toList();
    }

    private List<Long> idsDosAbastecimentos(Relatorio relatorio) {
        return relatorio.getAbastecimentos().stream().map(Abastecimento::getId).toList();
    }

    private List<Long> idsDasManutencoes(Relatorio relatorio) {
        return relatorio.getManutencoes().stream().map(Manutencao::getId).toList();
    }

    /** BigDecimal compara com compareTo: 350.00 e 350 sao o mesmo valor. */
    private void assertValor(String esperado, BigDecimal atual) {
        assertEquals(0, new BigDecimal(esperado).compareTo(atual),
                "esperado " + esperado + ", veio " + atual);
    }

    private UsoVeiculo criarSaida(Veiculo veiculo, Usuario motorista, CentroCusto centroCusto,
                                  LocalDateTime dataSaida) {
        return usoVeiculoRepository.save(new UsoVeiculo(veiculo.getEmpresa(), veiculo,
                centroCusto, motorista, dataSaida, null));
    }

    private Abastecimento criarAbastecimento(Veiculo veiculo, Usuario motorista, LocalDate data,
                                             String litros, String valor, String posto) {
        return abastecimentoRepository.save(new Abastecimento(veiculo.getEmpresa(), veiculo,
                motorista, data, 10000, new BigDecimal(litros), new BigDecimal(valor), posto));
    }

    private Manutencao criarManutencao(Veiculo veiculo, TipoManutencao tipo,
                                       LocalDate dataPrevista, String custo,
                                       StatusManutencao status, LocalDate dataConclusao) {
        return manutencaoRepository.save(new Manutencao(veiculo.getEmpresa(), veiculo, tipo,
                dataPrevista, custo == null ? null : new BigDecimal(custo), status,
                dataConclusao));
    }

    private Usuario criarUsuario(Empresa empresa, String login, String nome, Perfil perfil) {
        return usuarioRepository.save(new Usuario(empresa, nome, login,
                passwordEncoder.encode("senha-de-teste-123"), perfil));
    }

    private Veiculo criarVeiculo(Empresa empresa, String nome, String placa, String renavam,
                                 TipoCombustivel combustivel) {
        return veiculoRepository.save(new Veiculo(empresa, nome, 2020, renavam, placa,
                combustivel));
    }
}
