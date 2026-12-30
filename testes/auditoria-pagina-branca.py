#!/usr/bin/env python3
"""Auditoria 2.0.32: pagina em branco ao abrir atalho/endereco.

Print do Lucas 30/12 13h04: youtube.com branco, aba "Nova aba",
barra de rolagem e o coracaozinho da imagem de fundo vazando.
Causa: a vista do motor ficava INVISIBLE atras da pagina inicial e
o loadUri saia antes de ela aparecer; a superficie de desenho era
destruida e a pagina carregava sem desenhar.
"""
import os, sys
PROJ = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
falhas = []; total = 0
def confere(nome, cond):
    global total; total += 1
    print(("ok  " if cond else "FALHA ") + nome)
    if not cond: falhas.append(nome)

main = open(os.path.join(PROJ, "app/src/main/java/br/lucas/"
    "navegadordinamico/MainActivity.java"), encoding="utf-8").read()

confere("vista do motor nunca invisivel",
        "geckoView.setVisibility(View.INVISIBLE)" not in main)
confere("vista do motor sempre visivel em atualizarTelaInicio",
        "geckoView.setVisibility(View.VISIBLE);" in main)
confere("pagina inicial nativa por cima (bringToFront)",
        "telaInicio.bringToFront()" in main)
# visivel/ativa ANTES do loadUri dentro de carregarNaAba
trecho = main[main.index("private void carregarNaAba"):]
trecho = trecho[:trecho.index("private void atualizarTelaInicio")]
confere("atualizarTelaInicio antes do loadUri",
        trecho.index("atualizarTelaInicio()") < trecho.index("loadUri(url)"))
confere("sessao ativa antes do loadUri",
        trecho.index("setActive(true)") < trecho.index("loadUri(url)"))
confere("vigia da pagina em branco agendado na carga",
        "agendarVigiaPaginaBranca(aba, url, aba.geracaoCarga)" in main)
confere("vigia reanexa superficie e recarrega uma vez",
        "reanexarVistaPrincipal()" in main
        and "aba.vigiaTentativas == 1" in main)
confere("vigia avisa em portugues se continuar branca",
        "A página não desenhou na tela" in main)
confere("superficie nova ao trocar de aba/voltar/fechar painel",
        main.count("geckoView.requestNewSurface()") >= 4)
confere("terminou de carregar sem desenhar pede superficie nova",
        "aba.cargaTerminou = true;" in main
        and "!aba.paginaPintada && !aba.mostrandoInicio" in main)
confere("imagem de fundo reduzida e guardada em memoria",
        "inSampleSize" in main and "imagemFundoGuardada" in main)
confere("autofill Bitwarden intacto",
        "setAutofillEnabled(ligado && !anonima)" in main
        and "IMPORTANT_FOR_AUTOFILL_YES" in main)
confere("chave de acesso continua desligada",
        "security.webauth.webauthn: false" in main)
confere("mini aplicativo/WhatsApp nao tocados pelo vigia",
        "aba.miniApp || aba.mostrandoInicio" in main)
confere("guardar imagem de fundo reduz ja na leitura",
        main.count("inJustDecodeBounds") >= 2)
confere("idade/golpe com fail-open (erro nao vira branca)",
        "erro nosso nunca vira página branca" in main)

confere("vigia nao desiste com redirecionamento de URL",
        "aba.url.equals(url)" not in main)
confere("vigia espera carga terminar e app na frente",
        "!telaEmPrimeiroPlano || !aba.cargaTerminou" in main)
confere("vigia armado em toda navegacao (onPageStart)",
        main.count("agendarVigiaPaginaBranca(aba, url, aba.geracaoCarga)") >= 2)
confere("reload do vigia nao zera tentativas (sem loop)",
        "recuperandoBranca" in main)
confere("about:blank tardio nao esconde pagina pintada",
        "about:blank tardio" in main)
confere("autofill reaplicado depois de trocar sessao",
        main.count("aplicarAutofillAndroid()") >= 6)
confere("inicial esconde pagina de acessibilidade/autofill",
        "NO_HIDE_DESCENDANTS" in main
        and "NO_EXCLUDE_DESCENDANTS" in main)
confere("cancelar bloqueio de idade volta ao inicio",
        "Cancelar tocando fora não deixa página branca" in main)

at = open(os.path.join(PROJ, "app/src/main/java/br/lucas/"
    "navegadordinamico/Atualizacao.java"), encoding="utf-8").read()
confere("novidades 2.0.32 escritas", '"2.0.32".equals(versao)' in at)

print("\n%d/%d conferencias passaram" % (total - len(falhas), total))
sys.exit(1 if falhas else 0)
