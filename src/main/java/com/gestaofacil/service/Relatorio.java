package com.gestaofacil.service;

import com.gestaofacil.model.Abastecimento;
import com.gestaofacil.model.Manutencao;
import com.gestaofacil.model.UsoVeiculo;

import java.math.BigDecimal;
import java.util.List;

/**
 * O relatorio pronto, do jeito que a tela mostra (#009-RF02).
 *
 * Nao e entidade: nao vai para o banco. E so a "caixa" que o
 * RelatorioService enche e o controller entrega a tela.
 *
 * LISTA EXIBIDA x LISTA VAZIA
 * Sao coisas diferentes. "mostrarSaidas = false" quer dizer que a lista nem
 * aparece (tipo desmarcado, ou um filtro que nao se aplica a saidas). "Lista
 * vazia" quer dizer que ela aparece, mas nenhuma saida bateu com os filtros.
 * Lista que nao aparece fica vazia aqui e soma zero no resumo (#009-RN009).
 */
public class Relatorio {

    private final boolean mostrarSaidas;
    private final boolean mostrarAbastecimentos;
    private final boolean mostrarManutencoes;

    private final List<UsoVeiculo> saidas;
    private final List<Abastecimento> abastecimentos;
    private final List<Manutencao> manutencoes;

    /** Por que uma lista nao aparece (#009-RN009). */
    private final List<String> avisos;

    private final BigDecimal totalLitros;
    private final BigDecimal gastoComAbastecimento;
    private final BigDecimal gastoComManutencao;

    public Relatorio(boolean mostrarSaidas, List<UsoVeiculo> saidas,
                     boolean mostrarAbastecimentos, List<Abastecimento> abastecimentos,
                     boolean mostrarManutencoes, List<Manutencao> manutencoes,
                     List<String> avisos,
                     BigDecimal totalLitros, BigDecimal gastoComAbastecimento,
                     BigDecimal gastoComManutencao) {
        this.mostrarSaidas = mostrarSaidas;
        this.saidas = saidas;
        this.mostrarAbastecimentos = mostrarAbastecimentos;
        this.abastecimentos = abastecimentos;
        this.mostrarManutencoes = mostrarManutencoes;
        this.manutencoes = manutencoes;
        this.avisos = avisos;
        this.totalLitros = totalLitros;
        this.gastoComAbastecimento = gastoComAbastecimento;
        this.gastoComManutencao = gastoComManutencao;
    }

    /**
     * #009-RN012: nenhum lancamento nas listas exibidas. Vale tambem quando
     * nenhuma lista e exibida.
     */
    public boolean isVazio() {
        return saidas.isEmpty() && abastecimentos.isEmpty() && manutencoes.isEmpty();
    }

    public int getQuantidadeDeSaidas() {
        return saidas.size();
    }

    public int getQuantidadeDeAbastecimentos() {
        return abastecimentos.size();
    }

    /** #009-RF02: abastecimento mais manutencao, so das listas exibidas. */
    public BigDecimal getCustoTotal() {
        return gastoComAbastecimento.add(gastoComManutencao);
    }

    public boolean isMostrarSaidas() {
        return mostrarSaidas;
    }

    public boolean isMostrarAbastecimentos() {
        return mostrarAbastecimentos;
    }

    public boolean isMostrarManutencoes() {
        return mostrarManutencoes;
    }

    public List<UsoVeiculo> getSaidas() {
        return saidas;
    }

    public List<Abastecimento> getAbastecimentos() {
        return abastecimentos;
    }

    public List<Manutencao> getManutencoes() {
        return manutencoes;
    }

    public List<String> getAvisos() {
        return avisos;
    }

    public BigDecimal getTotalLitros() {
        return totalLitros;
    }

    public BigDecimal getGastoComAbastecimento() {
        return gastoComAbastecimento;
    }

    public BigDecimal getGastoComManutencao() {
        return gastoComManutencao;
    }
}
