# Gestão Fácil - #009 - EMISSÃO DE RELATÓRIOS

Atende ao **RF09** do documento de requisitos (versão 1.3).

## Descrição

- Analista de Requisitos (PO): Leonardo Almeida Silva
- Desenvolvedor: José A. Damasceno Lopes
- Desenvolvedor: Victor Ruan
- Scrum Master: José A. Damasceno Lopes
- Analista de Qualidade (QA): Leonardo Almeida Silva

## Descrição da funcionalidade atual

Atualmente não existe geração de relatórios consolidados de uso da frota.
Essa funcionalidade permitirá gerar relatórios com filtros combináveis,
facilitando o acompanhamento e o controle de custos.

## Requisitos funcionais

**#009-RF01 – Emissão de relatórios**
O sistema deverá permitir gerar relatórios de uso da frota, com filtros
por período, veículo, combustível, motorista, centro de custo, tipo de
lançamento, posto, situação da saída, tipo de manutenção e status da
manutenção, cruzando dados de saídas, abastecimentos e manutenções.

**#009-RF02 – Resumo e detalhamento**
O relatório deve mostrar, no topo, um resumo do período e, abaixo, três
listas: saídas, abastecimentos e manutenções. O resumo traz o número de
saídas, o número de abastecimentos, o total de litros, o gasto com
abastecimento, o gasto com manutenção e o custo total (abastecimento mais
manutenção).

**#009-RF03 – Impressão**
A tela do relatório deve ter um botão Imprimir, que gera uma versão limpa
para impressão ou para salvar como PDF pelo próprio navegador (sem menus,
sem formulário de filtros).

## Regras de negócio

- **RN001** – Os filtros devem poder ser combinados entre si.
- **RN002** – O relatório deve exibir apenas dados da empresa do usuário
  logado (isolamento multi-tenant, regra 1).
- **RN003** – Apenas o perfil Administrador acessa a tela de relatórios.
- **RN004** – O período é obrigatório e tem data inicial e data final,
  ambas incluídas no relatório. A data final não pode ser anterior à
  inicial. Se o usuário não informar, a tela sugere o mês atual.
- **RN005** – O período vale para a data de cada tipo de lançamento: data
  da saída, data do abastecimento e, nas manutenções, a data de conclusão
  (quando concluída) ou a data prevista (quando ainda não concluída). É a
  data informada pelo usuário, não a data de registro (regra 4).
- **RN006** – Os filtros de veículo, centro de custo e motorista são
  opcionais e listam também itens desativados, para que o histórico possa
  ser consultado.
- **RN007** – Filtros disponíveis, todos opcionais além do período:
  veículo, combustível, motorista, centro de custo, tipo de lançamento
  (saídas, abastecimentos e manutenções, vindo todos marcados), posto,
  situação da saída (em uso ou devolvida), tipo de manutenção (preventiva
  ou corretiva) e status da manutenção (agendada, em andamento, concluída
  ou cancelada).
- **RN008** – Cada filtro vale para os lançamentos que têm aquele dado:
  - veículo e combustível (o do veículo): saídas, abastecimentos e
    manutenções;
  - motorista (quem fez a saída ou quem registrou o abastecimento):
    saídas e abastecimentos;
  - centro de custo e situação da saída: só saídas;
  - posto: só abastecimentos (busca por parte do nome, sem diferenciar
    maiúsculas de minúsculas);
  - tipo e status da manutenção: só manutenções.
- **RN009** – Uma lista só aparece quando o tipo de lançamento dela está
  marcado e todos os filtros preenchidos se aplicam a ela. Quando uma
  lista some por causa de um filtro, a tela avisa o motivo (por exemplo:
  "Manutenções não têm motorista nem centro de custo, por isso não aparecem
  com esse filtro."). O resumo soma apenas as listas exibidas.
- **RN010** – Só manutenções concluídas entram no gasto com manutenção.
  Manutenções agendadas, em andamento e canceladas aparecem na lista com o
  status, mas não somam custo. Manutenção concluída sem custo informado
  soma zero.
- **RN011** – Valores em reais com duas casas e vírgula; litros com três
  casas, e datas no formato dia/mês/ano. Saída ainda em aberto aparece com
  "Em uso" no lugar da data de devolução.
- **RN012** – Quando não houver nenhum lançamento para os filtros
  escolhidos, a tela mostra a mensagem "Nenhum lançamento encontrado para
  os filtros escolhidos.", sem erro.
- **RN013** – Os filtros escolhidos ficam preenchidos depois de gerar o
  relatório, para que o usuário ajuste e gere de novo.
- **RN014** – Um veículo, centro de custo ou motorista que pertença a outra
  empresa, informado pela barra de endereço, é tratado como não
  encontrado (404), nunca como acesso proibido (403).

## Critérios de aceitação

- [ ] Usuário consegue gerar relatório aplicando um ou mais filtros
      combinados
- [ ] Relatório exibe apenas os dados da empresa do usuário logado
- [ ] Relatório reflete corretamente os dados cadastrados no sistema
- [ ] Motorista não consegue acessar a tela de relatórios
- [ ] O período é obrigatório, e data final anterior à inicial é recusada
      com mensagem
- [ ] O resumo mostra os totais corretos (saídas, abastecimentos, litros,
      gasto com abastecimento, gasto com manutenção e custo total)
- [ ] Só manutenção concluída soma custo; agendada, em andamento e
      cancelada aparecem sem somar
- [ ] Filtros de combustível, posto, situação da saída, tipo e status da
      manutenção funcionam e podem ser combinados com os demais
- [ ] Desmarcar um tipo de lançamento remove a lista e o valor dele do
      resumo
- [ ] Ao usar um filtro que não se aplica a um tipo de lançamento, a lista
      desse tipo não aparece e a tela explica o motivo
- [ ] Filtros de veículo, centro de custo e motorista mostram também itens
      desativados
- [ ] Sem resultados, a tela mostra mensagem amigável
- [ ] Botão Imprimir gera versão limpa para impressão
- [ ] Item de outra empresa informado pelo endereço retorna 404

## Impacto no modelo de dados

Nenhuma tabela nova: o relatório é uma consulta agregada sobre `veiculo`,
`centro_custo`, `uso_veiculo`, `abastecimento` e `manutencao`.
