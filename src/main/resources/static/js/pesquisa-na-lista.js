/*
 * Barra de pesquisa das listagens (#010-RF03, RN008 a RN010).
 *
 * Quem coloca a barra na tela e o fragmento fragmentos/pesquisa.html. Este
 * arquivo procura todo campo com data-pesquisa-alvo, acha o <tbody> com
 * aquele id e, a cada letra digitada, esconde as linhas que nao combinam.
 *
 * COMO UMA LINHA "COMBINA"
 * Junta o texto de todas as celulas da linha (menos as marcadas com
 * data-pesquisa-ignorar, que sao os botoes), tira acentos e maiusculas, e
 * confere se o texto digitado - tambem sem acentos e maiusculas - esta la
 * dentro. Assim "obra norte", "OBRA NORTE" e "Óbra Norte" dao o mesmo
 * resultado (RN008).
 *
 * Nada vai ao servidor e nada e gravado: so muda o que aparece (RN010).
 */
(function () {
    'use strict';

    /* "São José" -> "sao jose". NFD separa a letra do acento; o replace
       apaga o acento solto. */
    function simplificar(texto) {
        return texto.normalize('NFD').replace(/[̀-ͯ]/g, '')
            .toLowerCase().replace(/\s+/g, ' ').trim();
    }

    function textoDaLinha(linha) {
        var partes = [];
        for (var i = 0; i < linha.cells.length; i++) {
            var celula = linha.cells[i];
            if (!celula.hasAttribute('data-pesquisa-ignorar')) {
                partes.push(celula.textContent);
            }
        }
        return simplificar(partes.join(' '));
    }

    document.querySelectorAll('[data-pesquisa-alvo]').forEach(function (campo) {
        var corpo = document.getElementById(campo.getAttribute('data-pesquisa-alvo'));
        var aviso = campo.parentElement.querySelector('[data-pesquisa-vazia]');
        if (!corpo) {
            return;
        }

        // O texto de cada linha e calculado uma vez so, quando a tela abre.
        var linhas = Array.prototype.map.call(corpo.rows, function (linha) {
            return { elemento: linha, texto: textoDaLinha(linha) };
        });

        function filtrar() {
            var termo = simplificar(campo.value);
            var visiveis = 0;

            linhas.forEach(function (linha) {
                var combina = termo === '' || linha.texto.indexOf(termo) !== -1;
                linha.elemento.hidden = !combina;
                if (combina) {
                    visiveis++;
                }
            });

            if (aviso) {
                aviso.hidden = visiveis > 0;
            }
        }

        // "input" dispara a cada letra, ao colar e ao tocar no "x" do campo.
        campo.addEventListener('input', filtrar);

        // Ao voltar para a tela pelo botao Voltar, o navegador pode devolver
        // o texto que estava no campo: a lista ja abre filtrada por ele.
        filtrar();
    });
})();
