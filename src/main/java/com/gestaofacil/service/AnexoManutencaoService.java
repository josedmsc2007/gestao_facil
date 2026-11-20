package com.gestaofacil.service;

import com.gestaofacil.model.AnexoManutencao;
import com.gestaofacil.model.Empresa;
import com.gestaofacil.model.Manutencao;
import com.gestaofacil.repository.AnexoManutencaoRepository;
import com.gestaofacil.repository.EmpresaRepository;
import com.gestaofacil.repository.ManutencaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Optional;

/**
 * Os anexos da manutencao: notas fiscais, orcamentos, fotos (#008-RN006).
 *
 * E o AnexoUsuarioService trocando o funcionario pela manutencao. As regras
 * do arquivo sao as mesmas, e por isso moram no RegrasDeAnexo; o disco e o
 * mesmo ArmazenamentoDeAnexos.
 *
 * Aceita anexo em manutencao de qualquer status, inclusive CONCLUIDA: a nota
 * fiscal costuma chegar depois do servico.
 *
 * SEM REMOCAO DE UM ANEXO SO
 * O card nao pede, e o comprovante de manutencao e historico da empresa
 * (regra 3). Os anexos so somem junto com a manutencao, quando ela e
 * excluida (#008-RN018) - e quem faz isso e o ManutencaoService.excluir.
 */
@Service
public class AnexoManutencaoService {

    private final AnexoManutencaoRepository anexoRepository;
    private final ManutencaoRepository manutencaoRepository;
    private final EmpresaRepository empresaRepository;
    private final ArmazenamentoDeAnexos armazenamento;

    public AnexoManutencaoService(AnexoManutencaoRepository anexoRepository,
                                  ManutencaoRepository manutencaoRepository,
                                  EmpresaRepository empresaRepository,
                                  ArmazenamentoDeAnexos armazenamento) {
        this.anexoRepository = anexoRepository;
        this.manutencaoRepository = manutencaoRepository;
        this.empresaRepository = empresaRepository;
        this.armazenamento = armazenamento;
    }

    /** Os anexos de uma manutencao, do mais novo para o mais antigo. */
    @Transactional(readOnly = true)
    public List<AnexoManutencao> listar(Long empresaId, Long manutencaoId) {
        return anexoRepository.findByEmpresaIdAndManutencaoIdOrderByDataRegistroDesc(
                empresaId, manutencaoId);
    }

    /**
     * Recebe um arquivo e o anexa a manutencao. Mesma ordem do anexo do
     * funcionario: primeiro o disco, depois a ficha no banco.
     *
     * @throws AnexoInvalidoException quando o arquivo nao passa no tipo ou no
     *                                tamanho
     */
    @Transactional
    public AnexoManutencao anexar(MultipartFile arquivo, Long manutencaoId, Long empresaId) {

        Manutencao manutencao = manutencaoRepository.findByIdAndEmpresaId(manutencaoId, empresaId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Manutenção não encontrada na empresa do usuário logado."));

        Empresa empresa = empresaRepository.findById(empresaId)
                .orElseThrow(() -> new IllegalArgumentException("Empresa não encontrada."));

        String extensao = RegrasDeAnexo.conferirArquivo(arquivo);

        String nomeArmazenado = armazenamento.gravar(arquivo, empresaId, extensao);

        AnexoManutencao anexo = new AnexoManutencao(
                empresa,
                manutencao,
                RegrasDeAnexo.nomeParaExibir(arquivo.getOriginalFilename()),
                nomeArmazenado,
                RegrasDeAnexo.tipoDeConteudo(extensao),
                arquivo.getSize());

        return anexoRepository.save(anexo);
    }

    /**
     * Busca um anexo conferindo a empresa e a manutencao (regra 5). O
     * download usa este metodo; vazio vira 404 no controller.
     */
    @Transactional(readOnly = true)
    public Optional<AnexoManutencao> buscarNaEmpresa(Long anexoId, Long manutencaoId,
                                                     Long empresaId) {
        return anexoRepository.findByIdAndEmpresaIdAndManutencaoId(anexoId, empresaId,
                manutencaoId);
    }
}
