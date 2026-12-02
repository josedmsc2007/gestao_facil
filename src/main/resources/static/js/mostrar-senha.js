/*
 * Mostrar e ocultar a senha (#010-RF04, RN011 a RN014).
 *
 * Cada botao com data-alternar-senha (fragmentos/senha.html :: olho) cuida
 * do campo de senha que esta na mesma <div class="campo-senha">.
 *
 * O toque so troca o type do campo: "password" mostra bolinhas, "text"
 * mostra o que foi digitado. O VALOR do campo nao muda, entao o login e a
 * troca de senha recebem exatamente o que receberiam com a senha oculta
 * (RN014). O texto para leitor de tela (aria-label) e o icone acompanham.
 */
(function () {
    'use strict';

    function ajustar(botao, campo, mostrar) {
        campo.type = mostrar ? 'text' : 'password';
        botao.setAttribute('aria-label', mostrar ? 'Ocultar senha' : 'Mostrar senha');
        // toggleAttribute, e nao .hidden: SVG nao tem a propriedade hidden.
        botao.querySelector('.icone-mostrar').toggleAttribute('hidden', mostrar);
        botao.querySelector('.icone-ocultar').toggleAttribute('hidden', !mostrar);
    }

    document.querySelectorAll('[data-alternar-senha]').forEach(function (botao) {
        var campo = botao.parentElement.querySelector('input');
        if (!campo) {
            return;
        }

        // RN012: sempre comeca oculta, mesmo que o navegador tenha guardado
        // o estado da pagina ao voltar pelo botao Voltar.
        ajustar(botao, campo, false);

        botao.addEventListener('click', function () {
            ajustar(botao, campo, campo.type === 'password');
            // Devolve o cursor ao campo, para continuar digitando.
            campo.focus();
        });

        // Ao enviar, o campo volta a ser de senha. Assim o navegador nao
        // guarda a senha no historico de textos digitados, como faria com
        // um campo de texto comum.
        if (campo.form) {
            campo.form.addEventListener('submit', function () {
                ajustar(botao, campo, false);
            });
        }
    });
})();
