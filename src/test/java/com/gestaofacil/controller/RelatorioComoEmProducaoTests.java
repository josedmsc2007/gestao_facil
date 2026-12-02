package com.gestaofacil.controller;

import com.gestaofacil.model.Abastecimento;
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
import com.gestaofacil.repository.AbastecimentoRepository;
import com.gestaofacil.repository.CentroCustoRepository;
import com.gestaofacil.repository.EmpresaRepository;
import com.gestaofacil.repository.ManutencaoRepository;
import com.gestaofacil.repository.UsoVeiculoRepository;
import com.gestaofacil.repository.UsuarioRepository;
import com.gestaofacil.repository.VeiculoRepository;
import com.gestaofacil.security.UsuarioAutenticado;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * O relatorio do #009 com o banco se comportando COMO EM PRODUCAO: sem
 * transacao aberta e com open-in-view=false.
 *
 * As tres listas mostram dados de relacionamentos LAZY (nome do veiculo, do
 * motorista e do centro de custo). Nos outros testes, a transacao aberta
 * esconderia a falta do JOIN FETCH; aqui ela quebraria a tela.
 *
 * Banco proprio, porque nada e desfeito no fim.
 */
@SpringBootTest(properties = {
        "spring.jpa.open-in-view=false",
        "spring.datasource.url=jdbc:h2:mem:relatorio-producao;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
class RelatorioComoEmProducaoTests {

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

    @Test
    @DisplayName("#009: as tres listas abrem sem transacao aberta")
    void relatorioSemTransacaoAberta() throws Exception {

        Empresa empresa = empresaRepository.save(
                new Empresa("Construtora Zeta", "construtora-zeta", "Obra", "Obras"));
        Usuario administrador = usuarioRepository.save(new Usuario(empresa, "Chefe da Zeta",
                "chefe.zeta", passwordEncoder.encode("senha-de-teste-123"),
                Perfil.ADMINISTRADOR));
        Usuario motorista = usuarioRepository.save(new Usuario(empresa, "Motorista da Zeta",
                "motorista.zeta", passwordEncoder.encode("senha-de-teste-123"),
                Perfil.MOTORISTA));
        Veiculo veiculo = veiculoRepository.save(new Veiculo(empresa, "Caminhão da Zeta", 2020,
                "00123456789", "ZET1A23", TipoCombustivel.DIESEL_S10));
        CentroCusto obra = centroCustoRepository.save(
                new CentroCusto(empresa, "Obra da Zeta", "Natal", "RN", null));

        usoVeiculoRepository.save(new UsoVeiculo(empresa, veiculo, obra, motorista,
                LocalDateTime.of(2026, 3, 5, 7, 0), null));
        abastecimentoRepository.save(new Abastecimento(empresa, veiculo, motorista,
                LocalDate.of(2026, 3, 6), 1000, new BigDecimal("50.000"),
                new BigDecimal("300.00"), "Posto da Zeta"));
        manutencaoRepository.save(new Manutencao(empresa, veiculo, TipoManutencao.CORRETIVA,
                LocalDate.of(2026, 3, 7), new BigDecimal("120.00"),
                StatusManutencao.CONCLUIDA, LocalDate.of(2026, 3, 8)));

        mockMvc.perform(get("/relatorios")
                        .param("dataInicial", "2026-03-01")
                        .param("dataFinal", "2026-03-31")
                        .with(user(new UsuarioAutenticado(administrador, empresa))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"lista-saidas\"")))
                .andExpect(content().string(containsString("id=\"lista-abastecimentos\"")))
                .andExpect(content().string(containsString("id=\"lista-manutencoes\"")))
                .andExpect(content().string(containsString(">Motorista da Zeta</td>")))
                .andExpect(content().string(containsString(">Obra da Zeta</td>")))
                .andExpect(content().string(containsString(
                        ">Caminhão da Zeta (ZET-1A23)</td>")))
                .andExpect(content().string(containsString(
                        "id=\"resumo-custo-total\">R$ 420,00</span>")));
    }
}
