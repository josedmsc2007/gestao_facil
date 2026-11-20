package com.gestaofacil.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Comprovante anexado a uma manutencao: nota fiscal, orcamento, foto
 * (#008-RN006).
 *
 * E o mesmo molde do AnexoUsuario, trocando o funcionario pela manutencao.
 * Esta tabela guarda so a FICHA do arquivo; o conteudo fica na pasta de
 * anexos, fora do projeto, cuidada pelo ArmazenamentoDeAnexos (regra 5). As
 * explicacoes de cada coluna estao no AnexoUsuario.
 */
@Entity
@Table(name = "anexo_manutencao")
public class AnexoManutencao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Empresa dona do anexo (regra 1), para o download filtrar direto por ela. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "empresa_id", nullable = false)
    private Empresa empresa;

    /** A manutencao a que o comprovante pertence. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "manutencao_id", nullable = false)
    private Manutencao manutencao;

    /** O nome que o arquivo tinha no computador de quem enviou. So para exibir. */
    @Column(name = "nome_original", nullable = false, length = 255)
    private String nomeOriginal;

    /** UUID mais a extensao: o nome com que o arquivo foi gravado na pasta. */
    @Column(name = "nome_armazenado", nullable = false, length = 80)
    private String nomeArmazenado;

    /** application/pdf, image/jpeg ou image/png, vindo do RegrasDeAnexo. */
    @Column(name = "tipo_conteudo", nullable = false, length = 100)
    private String tipoConteudo;

    /** Tamanho em bytes. */
    @Column(nullable = false)
    private long tamanho;

    /** Quando o anexo entrou no sistema (regra 4). Preenchido pelo construtor. */
    @Column(name = "data_registro", nullable = false, updatable = false)
    private LocalDateTime dataRegistro;

    /** Construtor vazio exigido pelo JPA. */
    public AnexoManutencao() {
    }

    public AnexoManutencao(Empresa empresa, Manutencao manutencao, String nomeOriginal,
                           String nomeArmazenado, String tipoConteudo, long tamanho) {
        this.empresa = empresa;
        this.manutencao = manutencao;
        this.nomeOriginal = nomeOriginal;
        this.nomeArmazenado = nomeArmazenado;
        this.tipoConteudo = tipoConteudo;
        this.tamanho = tamanho;
        this.dataRegistro = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Empresa getEmpresa() {
        return empresa;
    }

    public Manutencao getManutencao() {
        return manutencao;
    }

    public String getNomeOriginal() {
        return nomeOriginal;
    }

    public String getNomeArmazenado() {
        return nomeArmazenado;
    }

    public String getTipoConteudo() {
        return tipoConteudo;
    }

    public long getTamanho() {
        return tamanho;
    }

    public LocalDateTime getDataRegistro() {
        return dataRegistro;
    }
}
