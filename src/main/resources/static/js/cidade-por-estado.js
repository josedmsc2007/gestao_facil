/*
 * Estado e cidade do centro de custo (#010-RF01, RF02 e RN001 a RN003).
 *
 * O QUE ESTE ARQUIVO FAZ
 * 1) Um campo de busca em cima de cada caixa de selecao (estado e cidade).
 *    Ao digitar, a caixa passa a mostrar so as opcoes que combinam, sem
 *    diferenca de maiusculas nem de acentos: "cotriguacu" acha "Cotriguaçu".
 * 2) Ao trocar o estado, a cidade escolhida e apagada e a caixa de cidade
 *    recebe os municipios do estado novo, pedidos ao proprio sistema em
 *    /centros-de-custo/municipios (nunca ao IBGE: #010-RN006).
 * 3) Sem estado, a cidade fica desabilitada.
 *
 * POR QUE APAGAR E RECRIAR AS OPCOES, EM VEZ DE ESCONDE-LAS
 * O iPhone ignora "hidden" e "display: none" em <option>: a lista nativa
 * continuaria mostrando tudo. Recriar so as que combinam funciona em todo
 * navegador. A lista completa fica guardada em memoria (a variavel "todas").
 *
 * O QUE ELE NAO FAZ
 * Decidir o que e valido. O servidor confere de novo o estado e a cidade
 * (#010-RN002): este arquivo so deixa a escolha mais facil.
 *
 * Os textos sao montados com textContent / new Option, nunca innerHTML.
 */
(function () {
    'use strict';

    var caixaEstado = document.getElementById('estado');
    var caixaCidade = document.getElementById('cidade');
    var buscaEstado = document.getElementById('buscaEstado');
    var buscaCidade = document.getElementById('buscaCidade');
    if (!caixaEstado || !caixaCidade || !buscaEstado || !buscaCidade) {
        return;
    }

    /* "São José" -> "sao jose": tira acentos (NFD separa a letra do acento,
       e o replace apaga o acento solto) e passa para minusculas. */
    function simplificar(texto) {
        return texto.normalize('NFD').replace(/[̀-ͯ]/g, '')
            .toLowerCase().replace(/\s+/g, ' ').trim();
    }

    /*
     * Liga um campo de busca a uma caixa de selecao. A primeira opcao (valor
     * vazio, "Escolha...") fica sempre; as outras sao filtradas.
     */
    function ligarBusca(campo, caixa) {
        var todas = [];

        function guardarOpcoes() {
            todas = [];
            for (var i = 0; i < caixa.options.length; i++) {
                var opcao = caixa.options[i];
                if (opcao.value !== '') {
                    todas.push({
                        valor: opcao.value,
                        texto: opcao.textContent,
                        chave: simplificar(opcao.textContent)
                    });
                }
            }
        }

        function filtrar() {
            var termo = simplificar(campo.value);
            var escolhido = caixa.value;

            while (caixa.options.length > 1) {
                caixa.remove(1);
            }
            todas.forEach(function (opcao) {
                // A opcao ja escolhida continua na caixa mesmo sem combinar:
                // filtrar nunca apaga uma escolha.
                if (termo === '' || opcao.chave.indexOf(termo) !== -1
                        || opcao.valor === escolhido) {
                    caixa.add(new Option(opcao.texto, opcao.valor));
                }
            });
            caixa.value = escolhido;
        }

        guardarOpcoes();
        campo.addEventListener('input', filtrar);

        return {
            /* Chamado depois que a caixa recebe uma lista nova. */
            recarregar: function () {
                campo.value = '';
                guardarOpcoes();
            }
        };
    }

    var filtroEstado = ligarBusca(buscaEstado, caixaEstado);
    var filtroCidade = ligarBusca(buscaCidade, caixaCidade);

    var enderecoMunicipios = caixaCidade.getAttribute('data-endereco-municipios');
    var pedidoAtual = 0;

    /* Deixa a caixa de cidade so com a primeira opcao, com o texto dado. */
    function esvaziarCidade(texto, desabilitar) {
        while (caixaCidade.options.length > 1) {
            caixaCidade.remove(1);
        }
        caixaCidade.options[0].textContent = texto;
        caixaCidade.value = '';
        caixaCidade.disabled = desabilitar;
        buscaCidade.disabled = desabilitar;
        filtroCidade.recarregar();
    }

    /* #010-RN001: trocar o estado limpa a cidade e carrega a lista nova. */
    caixaEstado.addEventListener('change', function () {
        var sigla = caixaEstado.value;
        var estePedido = ++pedidoAtual;

        if (sigla === '') {
            esvaziarCidade('Escolha o estado primeiro', true);
            return;
        }

        esvaziarCidade('Carregando as cidades...', true);

        fetch(enderecoMunicipios + '?estado=' + encodeURIComponent(sigla),
              { headers: { 'Accept': 'application/json' } })
            .then(function (resposta) {
                if (!resposta.ok) {
                    throw new Error('HTTP ' + resposta.status);
                }
                return resposta.json();
            })
            .then(function (nomes) {
                // Se o estado foi trocado de novo enquanto esta lista vinha,
                // ela ja nao serve.
                if (estePedido !== pedidoAtual) {
                    return;
                }
                esvaziarCidade('Escolha a cidade', false);
                nomes.forEach(function (nome) {
                    caixaCidade.add(new Option(nome, nome));
                });
                filtroCidade.recarregar();
            })
            .catch(function () {
                if (estePedido !== pedidoAtual) {
                    return;
                }
                esvaziarCidade('Não foi possível carregar as cidades. '
                    + 'Confira a conexão e escolha o estado de novo.', true);
            });
    });
})();
