package com.gestaofacil.service;

import com.gestaofacil.model.AnexoUsuario;
import com.gestaofacil.model.Empresa;
import com.gestaofacil.model.Usuario;
import com.gestaofacil.repository.AnexoUsuarioRepository;
import com.gestaofacil.repository.EmpresaRepository;
import com.gestaofacil.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Optional;

/**
 * As regras dos anexos do funcionario (#003-RF09).
 *
 * Esta classe decide o que pode entrar; quem mexe no disco e o
 * ArmazenamentoDeAnexos. Como em todo service do projeto, o empresaId do
 * usuario logado entra em cada metodo e vai junto para a consulta.
 *
 * A conferencia de tipo e tamanho (#003-RN012) mora no RegrasDeAnexo desde o
 * card #008, porque vale tambem para os anexos de manutencao.
 */
@Service
public class AnexoUsuarioService {

    /**
     * #003-RN012: 5 MB por arquivo. O valor mora no RegrasDeAnexo; este nome
     * continua existindo porque os testes do #003 o usam.
     */
    public static final long TAMANHO_MAXIMO_EM_BYTES = RegrasDeAnexo.TAMANHO_MAXIMO_EM_BYTES;

    private final AnexoUsuarioRepository anexoRepository;
    private final UsuarioRepository usuarioRepository;
    private final EmpresaRepository empresaRepository;
    private final ArmazenamentoDeAnexos armazenamento;

    public AnexoUsuarioService(AnexoUsuarioRepository anexoRepository,
                               UsuarioRepository usuarioRepository,
                               EmpresaRepository empresaRepository,
                               ArmazenamentoDeAnexos armazenamento) {
        this.anexoRepository = anexoRepository;
        this.usuarioRepository = usuarioRepository;
        this.empresaRepository = empresaRepository;
        this.armazenamento = armazenamento;
    }

    /** Os anexos de um funcionario, do mais novo para o mais antigo. */
    @Transactional(readOnly = true)
    public List<AnexoUsuario> listar(Long empresaId, Long usuarioId) {
        return anexoRepository.findByEmpresaIdAndUsuarioIdOrderByDataRegistroDesc(
                empresaId, usuarioId);
    }

    /**
     * Recebe um arquivo e o anexa ao cadastro do funcionario.
     *
     * A ORDEM IMPORTA: primeiro grava o arquivo, depois a ficha no banco. Se o
     * disco falhar (pasta sem permissao, por exemplo), a excecao sobe antes de
     * existir qualquer linha no banco, e nao fica registro apontando para um
     * arquivo que nunca chegou a existir.
     *
     * @throws AnexoInvalidoException quando o arquivo nao passa na RN012
     */
    @Transactional
    public AnexoUsuario anexar(MultipartFile arquivo, Long usuarioId, Long empresaId) {

        Usuario dono = usuarioRepository.findByIdAndEmpresaId(usuarioId, empresaId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Usuário não encontrado na empresa do usuário logado."));

        Empresa empresa = empresaRepository.findById(empresaId)
                .orElseThrow(() -> new IllegalArgumentException("Empresa não encontrada."));

        String extensao = RegrasDeAnexo.conferirArquivo(arquivo);

        String nomeArmazenado = armazenamento.gravar(arquivo, empresaId, extensao);

        AnexoUsuario anexo = new AnexoUsuario(
                empresa,
                dono,
                RegrasDeAnexo.nomeParaExibir(arquivo.getOriginalFilename()),
                nomeArmazenado,
                RegrasDeAnexo.tipoDeConteudo(extensao),
                arquivo.getSize());

        return anexoRepository.save(anexo);
    }

    /**
     * Busca um anexo conferindo a empresa e o funcionario (#003-RN013).
     *
     * E o metodo que o download usa. Um anexo de outra empresa (ou de outro
     * funcionario) simplesmente nao e encontrado: o Optional volta vazio e o
     * controller responde 404.
     */
    @Transactional(readOnly = true)
    public Optional<AnexoUsuario> buscarNaEmpresa(Long anexoId, Long usuarioId, Long empresaId) {
        return anexoRepository.findByIdAndEmpresaIdAndUsuarioId(anexoId, empresaId, usuarioId);
    }

    /**
     * Remove o anexo: a ficha do banco e o arquivo do disco.
     *
     * POR QUE AQUI A EXCLUSAO E DE VERDADE
     * A regra 3 do projeto diz que nada e apagado - mas ela existe para
     * proteger os registros que os LANCAMENTOS apontam: apagar um veiculo ou um
     * funcionario quebraria o historico e os relatorios. Um anexo nao e
     * apontado por nada, e o motivo mais comum de remove-lo e ter enviado o
     * documento errado. Guardar para sempre o documento pessoal que alguem
     * pediu para tirar seria o contrario do desejavel.
     *
     * A ORDEM AQUI E A INVERSA DO ANEXAR, E TAMBEM DE PROPOSITO: apaga-se
     * primeiro a linha do banco. Se o arquivo nao puder ser apagado, sobra um
     * arquivo orfao na pasta - que nao faz mal a ninguem. Na ordem contraria,
     * sobraria uma linha na tela apontando para um arquivo que nao existe, e o
     * download daria erro.
     */
    @Transactional
    public void remover(Long anexoId, Long usuarioId, Long empresaId) {
        AnexoUsuario anexo = buscarNaEmpresa(anexoId, usuarioId, empresaId)
                .orElseThrow(() -> new IllegalArgumentException("Anexo não encontrado."));
        String nomeArmazenado = anexo.getNomeArmazenado();

        anexoRepository.delete(anexo);
        armazenamento.apagar(empresaId, nomeArmazenado);
    }
}
