package com.gestaofacil.controller;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Monta a resposta do download de um anexo. Usada pelos dois controllers de
 * anexo: o do funcionario (#003) e o da manutencao (#008).
 *
 * Ela NAO confere login nem empresa: quem chama ja buscou a ficha do anexo
 * com a empresa de quem esta logado (regra 5). Aqui so se transforma o
 * arquivo em resposta.
 */
final class RespostaDeDownload {

    private RespostaDeDownload() {
    }

    /**
     * O QUE VAI NA RESPOSTA
     * - Content-Type: o tipo gravado no banco no momento do envio (um dos tres
     *   aceitos pelo RegrasDeAnexo), e nao um tipo adivinhado agora;
     * - Content-Disposition "attachment": manda o navegador BAIXAR o arquivo
     *   com o nome original, em vez de tentar abri-lo dentro do sistema.
     *   O StandardCharsets.UTF_8 preserva acentos no nome ("Habilitação.pdf").
     */
    static ResponseEntity<Resource> doArquivo(Path caminho, String nomeOriginal,
                                              String tipoConteudo) {

        // A ficha existe mas o arquivo sumiu da pasta (apagado a mao, backup
        // restaurado pela metade). Para quem clicou, e o mesmo que nao existir.
        if (!Files.exists(caminho)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Arquivo não encontrado.");
        }

        ContentDisposition disposicao = ContentDisposition.attachment()
                .filename(nomeOriginal, StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(tipoConteudo))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposicao.toString())
                .body(new FileSystemResource(caminho));
    }
}
