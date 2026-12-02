package com.gestaofacil.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.text.Normalizer;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * A lista de municipios brasileiros, para a cidade do centro de custo
 * (#010-RF02).
 *
 * DE ONDE VEM A LISTA (#010-RN006)
 * Do arquivo src/main/resources/dados/municipios.json, que vai DENTRO do
 * sistema. Ele foi montado uma vez a partir da API de localidades do IBGE
 * (servicodados.ibge.gov.br/api/v1/localidades/municipios), guardando so a
 * sigla do estado e o nome de cada municipio. A tela nunca consulta o IBGE:
 * se o site deles sair do ar, o cadastro continua funcionando.
 *
 * Quando o IBGE criar um municipio novo, basta trocar o arquivo - o formato e
 * { "SP": ["Adamantina", ...], ... }.
 *
 * POR QUE UM @Component, E NAO UMA CLASSE DE METODOS ESTATICOS
 * As irmas UnidadesFederativas e FormatoDeVeiculo sao estaticas porque nao
 * guardam nada. Esta guarda 5.571 nomes lidos de um arquivo: o Spring cria
 * UMA instancia ao subir o sistema, le o arquivo uma vez so e a entrega a
 * quem pedir no construtor.
 */
@Component
public class MunicipiosDoBrasil {

    private static final String ARQUIVO = "dados/municipios.json";

    /** Sigla -> nomes oficiais, em ordem alfabetica. E o que a tela mostra. */
    private final Map<String, List<String>> nomesPorEstado;

    /**
     * Sigla -> (nome simplificado -> nome oficial). E o que a conferencia usa:
     * "cotriguacu" e "COTRIGUAÇU" levam os dois a "Cotriguaçu".
     */
    private final Map<String, Map<String, String>> oficialPorEstado = new HashMap<>();

    public MunicipiosDoBrasil() {
        try (InputStream entrada = new ClassPathResource(ARQUIVO).getInputStream()) {
            nomesPorEstado = Map.copyOf(new ObjectMapper().readValue(
                    entrada, new TypeReference<Map<String, List<String>>>() { }));
        } catch (IOException e) {
            // Sem a lista o cadastro de centro de custo nao funciona. Melhor o
            // sistema nem subir do que descobrir isso na mao do cliente.
            throw new UncheckedIOException("Não foi possível ler " + ARQUIVO, e);
        }

        nomesPorEstado.forEach((sigla, nomes) -> {
            Map<String, String> porChave = new HashMap<>();
            for (String nome : nomes) {
                porChave.put(simplificado(nome), nome);
            }
            oficialPorEstado.put(sigla, porChave);
        });
    }

    /**
     * Os municipios de um estado, para a caixa de selecao da cidade. Sigla
     * que nao existe (ou nula) devolve lista vazia, e nao erro: a tela so
     * mostra a caixa vazia.
     */
    public List<String> doEstado(String sigla) {
        return nomesPorEstado.getOrDefault(UnidadesFederativas.normalizada(sigla), List.of());
    }

    /**
     * #010-RN002 e RN004: a cidade e um municipio deste estado? Se for,
     * devolve o nome OFICIAL, que e o que se grava.
     *
     * A comparacao ignora acentos, maiusculas e espacos sobrando (RN003), entao
     * "sao jose  dos campos" encontra "São José dos Campos". Uma cidade que
     * existe, mas em outro estado, nao e encontrada: a busca e so dentro do
     * estado escolhido.
     *
     * @return vazio quando a cidade nao e daquele estado.
     */
    public Optional<String> nomeOficial(String sigla, String cidade) {
        if (cidade == null) {
            return Optional.empty();
        }
        Map<String, String> doEstado =
                oficialPorEstado.getOrDefault(UnidadesFederativas.normalizada(sigla), Map.of());
        return Optional.ofNullable(doEstado.get(simplificado(cidade)));
    }

    /**
     * Tira os acentos, passa para minusculas e junta os espacos repetidos.
     *
     * O Normalizer.Form.NFD separa a letra do acento ("ç" vira "c" + cedilha),
     * e o replaceAll apaga os acentos soltos (\p{M}). E a mesma ideia do
     * normalize("NFD") que o JavaScript das telas usa para a busca.
     */
    static String simplificado(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim()
                .replaceAll("\\s+", " ");
    }
}
