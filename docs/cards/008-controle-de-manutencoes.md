# Gestão Fácil - #008 - CONTROLE DE MANUTENÇÕES

Atende ao **RF08** do documento de requisitos (versão 1.3).

## Descrição

- Analista de Requisitos (PO): Leonardo Almeida Silva
- Desenvolvedor: José A. Damasceno Lopes
- Desenvolvedor: Victor Ruan
- Scrum Master: José A. Damasceno Lopes
- Analista de Qualidade (QA): Leonardo Almeida Silva

## Descrição da funcionalidade atual

Atualmente não existe registro de manutenções dos veículos. Essa
funcionalidade permitirá registrar manutenções realizadas ou agendadas,
com anexos de comprovantes.

## Requisitos funcionais

**#008-RF01 – Registro de manutenção**
O sistema deverá permitir registrar veículo, tipo de manutenção
(preventiva/corretiva), data prevista, custo, status e anexos.

**#008-RF02 – Conclusão da manutenção**
Ao concluir uma manutenção, o sistema deverá registrar a data de
conclusão.

**#008-RF03 – Cancelamento e exclusão de manutenção**
O sistema deverá permitir cancelar uma manutenção que não foi concluída, e
excluir uma manutenção cadastrada por engano ou cancelada.

## Regras de negócio

- **RN001** – Veículo, tipo, data prevista e status são obrigatórios.
- **RN002** – Status deve ser um entre: `AGENDADA`, `EM_ANDAMENTO`,
  `CONCLUIDA`, `CANCELADA`.
- **RN003** – Ao registrar manutenção com status `EM_ANDAMENTO`, o status
  do veículo muda automaticamente para `EM_MANUTENCAO` (regra 2).
- **RN004** – Ao concluir a manutenção, o status do veículo volta
  automaticamente para `DISPONIVEL` (regra 2).
- **RN005** – Apenas o perfil Administrador registra e edita manutenções,
  e somente de veículos da própria empresa (regra 1).
- **RN006** – Os anexos seguem o mesmo padrão do card #003: PDF, JPG ou
  PNG, no máximo 5 MB por arquivo, armazenados fora da pasta pública com
  nome gerado pelo sistema, e só acessíveis a usuário autenticado da mesma
  empresa (regra 5).
- **RN007** – A data prevista pode ser retroativa, para registrar
  manutenções já realizadas; o sistema grava também a `data_registro`,
  preenchida automaticamente e não editável (regra 4).
- **RN008** – O custo é opcional. Quando informado, não pode ser negativo
  (zero é aceito, para serviço em garantia).
- **RN009** – Só recebe manutenção nova o veículo ativo (que não está
  `INATIVO`).
- **RN010** – Uma manutenção só fica `EM_ANDAMENTO` se o veículo estiver
  `DISPONIVEL`. Veículo `EM_USO` (é preciso aguardar a devolução) ou já
  `EM_MANUTENCAO` é recusado, com mensagem que explica o motivo. Vale para
  o cadastro e para a ação Iniciar.
- **RN011** – Não pode haver duas manutenções `EM_ANDAMENTO` para o mesmo
  veículo.
- **RN012** – A data de conclusão só existe em manutenção `CONCLUIDA`: é
  obrigatória nesse status, recusada nos outros e não pode estar no
  futuro.
- **RN013** – Manutenção `CONCLUIDA` não é editada. A edição muda só tipo,
  data prevista e custo; o veículo e o status não mudam por ela. Anexos
  podem ser enviados em qualquer status, inclusive `CONCLUIDA`.
- **RN014** – O status só avança: `AGENDADA` passa a `EM_ANDAMENTO` pela
  ação Iniciar, `AGENDADA` ou `EM_ANDAMENTO` passam a `CONCLUIDA` pela ação
  Concluir, e `AGENDADA` ou `EM_ANDAMENTO` passam a `CANCELADA` pela ação
  Cancelar. Nenhum status volta. Concluir uma manutenção `AGENDADA`
  não muda o status do veículo.
- **RN015** – Ao concluir, o sistema pede também o custo, opcional e já
  preenchido com o custo cadastrado, se houver. Valem as regras da RN008, e
  o custo informado é gravado junto com a data de conclusão.
- **RN016** – Só se cancela manutenção `AGENDADA` ou `EM_ANDAMENTO`, por uma
  tela de confirmação. Cancelar uma `EM_ANDAMENTO` devolve o veículo de
  `EM_MANUTENCAO` para `DISPONIVEL` (regra 2); cancelar uma `AGENDADA` não
  muda o status do veículo.
- **RN017** – Manutenção `CANCELADA` não é editada, iniciada nem concluída, e
  continua podendo receber anexos, como a `CONCLUIDA`.
- **RN018** – Só se exclui manutenção `AGENDADA` ou `CANCELADA`, por uma tela
  de confirmação. A exclusão apaga a manutenção e os anexos dela (registro e
  arquivo). Manutenção `EM_ANDAMENTO` precisa ser cancelada antes, e
  manutenção `CONCLUIDA` nunca é excluída, para não perder o histórico e os
  custos dos relatórios. Esta é a única exceção à regra de que nada é
  apagado (regra 3): uma manutenção que não foi realizada não faz parte do
  histórico do veículo.

## Critérios de aceitação

- [ ] Administrador consegue registrar uma manutenção com os campos
      obrigatórios
- [ ] Sistema impede envio sem os campos obrigatórios
- [ ] Status do veículo é atualizado automaticamente conforme o status da
      manutenção
- [ ] É possível anexar arquivos (notas fiscais, orçamentos, fotos)
- [ ] Sistema recusa anexo fora de PDF, JPG e PNG
- [ ] Sistema recusa anexo acima de 5 MB
- [ ] Administrador não vê nem altera manutenções de veículos de outra
      empresa
- [ ] Sistema recusa custo negativo e aceita manutenção sem custo
- [ ] Sistema recusa manutenção em veículo inativo
- [ ] Sistema recusa manutenção em andamento para veículo em uso ou já em
      manutenção, explicando o motivo
- [ ] Sistema recusa uma segunda manutenção em andamento no mesmo veículo
- [ ] Ao concluir, o sistema pede a data de conclusão e recusa data no
      futuro
- [ ] Ao concluir, é possível informar ou corrigir o custo, que já vem
      preenchido, e o sistema recusa custo negativo
- [ ] Concluir uma manutenção agendada não muda o status do veículo
- [ ] Manutenção concluída não pode ser editada, iniciada nem concluída de
      novo, mas ainda recebe anexos
- [ ] O lançamento grava a data de registro separadamente da data
      prevista
- [ ] Motorista e Operador não acessam as telas de manutenção
- [ ] É possível cancelar uma manutenção agendada ou em andamento, com tela
      de confirmação
- [ ] Cancelar uma manutenção em andamento devolve o veículo para disponível
- [ ] Cancelar uma manutenção agendada não muda o status do veículo
- [ ] Manutenção cancelada não pode ser editada, iniciada nem concluída, mas
      ainda recebe anexos
- [ ] É possível excluir uma manutenção agendada ou cancelada, com tela de
      confirmação, e os anexos dela também são apagados
- [ ] Sistema não permite excluir manutenção em andamento nem concluída
- [ ] Administrador não cancela nem exclui manutenção de outra empresa

## Impacto no modelo de dados

As tabelas `manutencao` e `anexo_manutencao` já existem no modelo de
dados.

Campos de `manutencao`: `empresa_id`, `veiculo_id`, `tipo` (`PREVENTIVA`
ou `CORRETIVA`), `data_prevista`, `data_conclusao` (nula até concluir),
`custo` (opcional, 2 casas decimais), `status` (`AGENDADA`,
`EM_ANDAMENTO`, `CONCLUIDA` ou `CANCELADA`) e `data_registro`.

Campos de `anexo_manutencao`, no mesmo molde de `anexo_usuario`:
`empresa_id`, `manutencao_id`, `nome_original`, `nome_armazenado` (UUID),
`tipo_conteudo`, `tamanho` e `data_registro`.

A exclusão (RN018) remove as linhas de `manutencao` e de `anexo_manutencao`
da manutenção excluída, e os arquivos dos anexos.
