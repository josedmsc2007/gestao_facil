package com.gestaofacil.service;

import org.springframework.web.multipart.MultipartFile;

import java.util.Locale;
import java.util.Map;

/**
 * As regras de arquivo que valem para TODO anexo do sistema: o do
 * funcionario (#003-RN012) e o da manutencao (#008-RN006).
 *
 * Nasceu dentro do AnexoUsuarioService e foi tirada de la no card #008, para
 * as duas telas de anexo aceitarem e recusarem exatamente os mesmos arquivos,
 * com as mesmas mensagens. E uma classe de metodos estaticos, como o
 * ValidadorDeCpf: nao guarda estado nem fala com o banco.
 *
 * Quem grava o arquivo continua sendo o ArmazenamentoDeAnexos; aqui so se
 * decide o que pode entrar.
 */
public final class RegrasDeAnexo {

    /** 5 MB por arquivo, em bytes. */
    public static final long TAMANHO_MAXIMO_EM_BYTES = 5L * 1024 * 1024;

    /**
     * Os unicos tipos aceitos, ligando a extensao ao tipo que sera gravado na
     * ficha do anexo.
     *
     * O TIPO VEM DESTA TABELA, NAO DO NAVEGADOR
     * O navegador manda junto um "content type", mas ele e apenas uma
     * informacao do lado de fora: da para altera-la com qualquer ferramenta, e
     * navegadores diferentes mandam valores diferentes para o mesmo .jpg. Por
     * isso a conferencia olha a EXTENSAO e o tipo gravado sai daqui. Assim o
     * campo tipo_conteudo so pode conter um destes tres valores, e o download
     * nunca devolve um arquivo dizendo ser outra coisa.
     */
    private static final Map<String, String> TIPOS_ACEITOS = Map.of(
            ".pdf", "application/pdf",
            ".jpg", "image/jpeg",
            ".jpeg", "image/jpeg",
            ".png", "image/png");

    private static final String MENSAGEM_TIPO =
            "Só é possível anexar arquivos PDF, JPG ou PNG.";

    /** Ninguem cria objeto desta classe: os metodos sao estaticos. */
    private RegrasDeAnexo() {
    }

    /**
     * Confere tipo e tamanho.
     *
     * @return a extensao aceita (com o ponto), que o chamador usa para gravar
     *         o arquivo e para descobrir o tipo de conteudo
     * @throws AnexoInvalidoException quando o arquivo nao passa
     */
    public static String conferirArquivo(MultipartFile arquivo) {

        if (arquivo == null || arquivo.isEmpty()) {
            throw new AnexoInvalidoException("Escolha um arquivo para anexar.");
        }

        if (arquivo.getSize() > TAMANHO_MAXIMO_EM_BYTES) {
            throw new AnexoInvalidoException(
                    "O arquivo tem mais de 5 MB. Envie um arquivo menor "
                            + "ou tire uma foto com qualidade mais baixa.");
        }

        String nome = arquivo.getOriginalFilename();
        if (nome == null || !nome.contains(".")) {
            throw new AnexoInvalidoException(MENSAGEM_TIPO);
        }

        // toLowerCase com Locale.ROOT: sem isso, num computador configurado em
        // turco, "I".toLowerCase() vira outra letra e ".JPG" deixaria de bater.
        String extensao = nome.substring(nome.lastIndexOf('.')).toLowerCase(Locale.ROOT);

        if (!TIPOS_ACEITOS.containsKey(extensao)) {
            throw new AnexoInvalidoException(MENSAGEM_TIPO);
        }

        return extensao;
    }

    /** O tipo de conteudo gravado na ficha, para uma extensao ja conferida. */
    public static String tipoDeConteudo(String extensao) {
        return TIPOS_ACEITOS.get(extensao);
    }

    /**
     * O nome original, limpo para caber na coluna nome_original.
     *
     * Alguns navegadores antigos mandam o caminho inteiro
     * ("C:\Users\joao\Documentos\cnh.pdf") em vez de so o nome, e um nome
     * enorme estouraria os 255 caracteres da coluna. Este nome so e usado para
     * exibir e para sugerir o nome no download - nunca para gravar no disco.
     */
    public static String nomeParaExibir(String nomeEnviado) {
        String nome = nomeEnviado.substring(
                Math.max(nomeEnviado.lastIndexOf('/'), nomeEnviado.lastIndexOf('\\')) + 1);
        return nome.length() > 255 ? nome.substring(nome.length() - 255) : nome;
    }
}
