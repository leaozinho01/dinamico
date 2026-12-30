#!/usr/bin/env python3
"""Auditoria da 2.0.10: link de fora sem fechar a pagina e comandos
da Angel com permissao do Lucas.

Print do Lucas (28/12/2026 21:28): a Angel abriu
https://web.whatsapp.com no Navegador Dinamico pelo celular, abriu a
aba "WhatsApp" e a pagina fechou sozinha ("A pagina fechou sozinha").
Causa: link de fora sempre criava aba/sessao nova do mesmo site
pesado que ja estava aberto como mini aplicativo logado, e o motor
matava a pagina nova; o "Tentar de novo" recarregava a sessao morta.
Correcao: reaproveitar aba/mini aplicativo do mesmo site e recuperar
pagina caida com sessao nova automaticamente uma vez.

Pedido do Lucas: dar um jeito de a Angel usar o navegador. A extensao
oficial Muse e so de computador (selo) e o botao Muse e atalho: o
caminho de verdade e o link navegadordinamico://angel/... que so
anda com a permissao dele ativada e o toque de confirmacao na tela,
com registro em "O que a Angel fez aqui". Enviar e sempre o toque
dele; o comando nao le conversa nenhuma.
"""
import re, sys
main = open('app/src/main/java/br/lucas/navegadordinamico/MainActivity.java').read()
comando = open('app/src/main/java/br/lucas/navegadordinamico/ComandoAngel.java').read()
manifesto = open('app/src/main/AndroidManifest.xml').read()
checks = []
def ok(nome, cond): checks.append((nome, bool(cond)))

# link de fora reaproveita, nao duplica sessao pesada
ok("link de fora passa por abrirLinkDeFora (onCreate e onNewIntent)",
   main.count("abrirLinkDeFora(urlInicial)") == 1
   and "else abrirLinkDeFora(url);" in main)
ok("mesmo site no mini aplicativo: mostra o painel, sem sessao nova",
   re.search(r"abasLateral\.entrySet\(\).*?abrirMiniApp\(e\.getValue\(\)\.titulo", main, re.S))
ok("mesmo site numa aba: traz a aba e carrega nela",
   re.search(r"host\.equals\(hostDe\(aba\.url\)\).*?selecionarAba\(aba\)", main, re.S))
ok("abas salvas restauradas antes do link de fora",
   "boolean restaurou = restaurarAbasSalvas();" in main)
ok("onNewIntent guarda o intent novo", "setIntent(intent);" in main)

# pagina que fechou sozinha se recupera
ok("crash recupera sozinho uma vez com sessao nova",
   "aba.crashesSeguidos <= 1" in main and "recuperarAba(aba);" in main)
ok("recuperar troca a sessao morta e carrega o mesmo endereco",
   re.search(r"private void recuperarAba.*?aba\.sessao = novaSessao\(aba\);.*?carregarNaAba\(aba, url\)", main, re.S))
ok("recuperar vale para mini aplicativo (mapa e vista lateral)",
   "sessoesLateral.entrySet()" in main and "vistaLateral.setSession(aba.sessao)" in main)
ok("tentar de novo nao recarrega sessao morta",
   "aliviarMemoria(aba);" in main and "recuperarAba(aba);" in main)
ok("dialogo so se cair de novo em seguida",
   "agora - aba.ultimoCrash < 120000" in main)

# comandos da Angel: permissao, confirmacao, registro, limites
ok("manifesto declara o link especial da Angel",
   'android:scheme="navegadordinamico" android:host="angel"' in manifesto)
ok("comando so anda com permissao ativada ou ativando na hora",
   'prefs.getBoolean("angel_pode_usar", false)' in main
   and '"Ativar e permitir"' in main and '"Permitir agora"' in main)
ok("pedido aparece na tela antes de acontecer",
   '"🤖 Pedido da Angel"' in main and "comando.descricao()" in main)
ok("menu tem ativar/desativar e o registro",
   '"🤖 Angel pode usar este navegador"' in main
   and '"📜 O que a Angel fez aqui"' in main)
ok("tudo registrado (feito, recusado e negado)",
   main.count("registrarAngel(") >= 4 and '"angel_registro"' in main)
ok("colar deixa texto pronto e envio e o toque dele",
   '"📋 Texto pronto"' in main and "Quem envia é você" in main)
ok("comando nao le pagina nem conversa",
   "loadUri" not in comando and "descricao()" in comando)
ok("so abrir/miniapp/colar/enviar e so http/https",
   '"abrir"' in comando and '"miniapp"' in comando and '"colar"' in comando
   and '"enviar"' in comando and "enderecoSeguro" in comando)
ok("honestidade: extensao Muse nao da controle",
   "extensão oficial Muse é só de computador" in comando)
ok("enviar exige eu-mesmo e WhatsApp, sem outro destino",
   '"eu-mesmo"' in comando and "só envia para a" in comando
   and "web.whatsapp.com" in comando)
ok("descricao do enviar mostra texto exato e quem guia",
   "Angel guia e envia ela mesma" in comando
   and "Sem o seu toque, nada é enviado" in comando)
envio_js = open('app/src/main/assets/angel-envio/conteudo.js').read()
envio_manifest = open('app/src/main/assets/angel-envio/manifest.json').read()
ok("parte interna so roda no WhatsApp Web",
   "web.whatsapp.com" in envio_manifest and "<all_urls>" not in envio_manifest)
ok("guia: conversa eu mesmo, escreve, envia e confere",
   "acharConversaEuMesmo" in envio_js and "cabecalhoEuMesmo" in envio_js
   and "botaoEnviar" in envio_js and "contarTextoNaConversa" in envio_js)
ok("sem certeza nao envia para ninguem",
   "não cliquei em ninguém nem enviei" in envio_js and "destino não permitido" in envio_js)
ok("sucesso e falha avisados e registrados",
   "✅ Mensagem enviada pela Angel" in main
   and "Envio da Angel falhou" in main and "angelEnvioResultado" in main)
ok("reconhece nome terminando em (voce), formato do print",
   "nomeEhEuMesmo" in envio_js and "@usuario (você)" in envio_js
   and "procurarComPaciencia" in envio_js)
ok("falha diz o passo exato e o que foi procurado",
   "passo 2 falhou" in envio_js and "passo 4 falhou" in envio_js
   and "passo 7 falhou" in envio_js)
ok("versao 2.0.22 no codigo de reserva",
   'return "2.0.22";' in main and "return 29;" in main)

# --- 2.0.15: cadeia do envio (registro por sessao, progresso, diagnostico) ---
ok("registro por sessao do envio",
   "sessao.getWebExtensionController().setMessageDelegate(" in main
   and "extensaoEnvioAngel, delegadoEnvioAngel()" in main)
ok("registro refeito nas sessoes existentes",
   "registrarPartesInternasEmTodas()" in main
   and "for (GeckoSession sessao : sessoesLateral.values())" in main)
ok("nova sessao registra partes internas",
   "registrarPartesInternas(sessao);" in main)
ok("erro do ensureBuiltIn nao e calado",
   "erroExtensaoEnvioAngel = String.valueOf(erro);" in main)
ok("progresso na tela a cada passo",
   "passoEnvioAngel(" in main and "angelEnvioProgresso" in main)
ok("diagnostico passo a passo registrado",
   "diagnosticoTexto()" in main and "Passo a passo da Angel:" in main)
ok("reenvio paciente ate a pagina conectar",
   "vez <= 110" in main and "mandarEnvioParaPagina();" in main)

# --- 2.0.15: sobreposição + acessibilidade (pedido do Lucas 23:18) ---
acess = open('app/src/main/java/br/lucas/navegadordinamico/AngelAcessibilidadeService.java').read()
xml_acess = open('app/src/main/res/xml/acessibilidade_angel.xml').read()
ok("manifesto pede sobreposição e declara acessibilidade",
   'android.permission.SYSTEM_ALERT_WINDOW' in manifesto
   and '.AngelAcessibilidadeService' in manifesto
   and 'BIND_ACCESSIBILITY_SERVICE' in manifesto)
ok("acessibilidade só dentro do próprio navegador",
   'android:packageNames="br.lucas.navegadordinamico"' in xml_acess
   and '"br.lucas.navegadordinamico".contentEquals' in acess)
ok("pedido da Angel mostra estado e botão de permissões",
   'estadoPermissoesAngel()' in main
   and '"⚙️ Permissões da Angel"' in main
   and 'mostrarPermissoesAngel()' in main)
ok("botões diretos para sobreposição e acessibilidade",
   'ACTION_MANAGE_OVERLAY_PERMISSION' in main
   and 'ACTION_ACCESSIBILITY_SETTINGS' in main
   and 'Settings.canDrawOverlays' in main)
ok("menu tem permissões da Angel",
   'Permissões da Angel (sobreposição e acessibilidade)' in main)
ok("progresso flutuante usa a sobreposição de verdade",
   'mostrarProgressoFlutuanteAngel' in main
   and 'TYPE_APPLICATION_OVERLAY' in main)
ok("acessibilidade só arma depois do Permitir agora, com prazo",
   'AngelAcessibilidadeService.armar(' in main
   and 'tentarAcessibilidadeAngel(id)' in main
   and 'expiraEm' in acess)
ok("acessibilidade clica, escreve exato, envia e confere",
   'nomeEhEuMesmo' in acess and 'ACTION_SET_TEXT' in acess
   and 'botaoEnviar' in acess and 'contarTexto' in acess)
ok("acessibilidade confere cabeçalho e não mexe em rascunho",
   'cabecalhoEuMesmo' in acess and 'não mexi no seu' in acess)
ok("permissão desligada avisa com botão, nunca calada",
   'Ativar para a Angel mexer' in main
   and 'avisoPermissoesMostrado' in main)
ok("página cancelada quando acessibilidade assume (sem duplicar)",
   'cancelarEnvio' in main and 'cancelarEnvio' in envio_js)


# --- 2.0.16: tela preta do WhatsApp durante o envio (print 23:54) ---
ok("pintura da pagina acompanhada pelo motor",
   "onFirstComposite" in main and "onFirstContentfulPaint" in main
   and "onPaintStatusReset" in main and "paginaPintada" in main)
ok("painel reaberto reanexa a sessao (nova superficie)",
   "releaseSession()" in main and "requestNewSurface()" in main
   and "reanexarVistaLateral" in main)
ok("vigia da tela preta com escada de recuperacao",
   "whatsAppPintado()" in main and "recuperarWhatsAppEnvioAngel(1)" in main
   and "recuperarWhatsAppEnvioAngel(2)" in main
   and "recuperarWhatsAppEnvioAngel(3)" in main
   and "tela do WhatsApp ficou preta" in main)
ok("acessibilidade so clica com pagina pintada ou apos recuperacao",
   "pintou || paginaRespondeuEnvio" in main and "rodada >= 27" in main)
ok("acessibilidade nao clica em tela vazia/preta",
   "viuSinalReal" in acess and "cliquei no nada" in acess
   and "vazia ou preta" in acess)
ok("clique sem conversa abrir falha curta e rapida, sem travar",
   "primeiroCliqueEm" in acess and "quatro jeitos" in acess
   and "não escrevi nem enviei nada" in acess)
ok("falha de tela preta recupera e tenta de novo, sem duplicar",
   'motivo.contains("preta")' in main and "recuperacoesEnvioAngel" in main
   and "cancelarEnvio" in main)
ok("prazo total com dialogo curto, nunca preto parado",
   "110000" in main and "diagnosticoTexto()" in main
   and "mostrarFalhaEnvioAngel" in main)



# --- 2.0.17: conversa aberta, campo vazio (print 29/12 00:10) ---
ok("subtitulo Mensagens para mim reconhecido (pagina e acessibilidade)",
   "mensagens para mim" in envio_js and "mensagens para mim" in acess)
ok("escrita em escada conferida na pagina",
   "escreverComVerificacao" in envio_js and "beforeinput" in envio_js
   and "ClipboardEvent" in envio_js and "textoEntrou" in envio_js)
ok("conversa ja aberta vai direto ao campo, sem configuracoes",
   "conversa aberta, escrevendo" in envio_js
   and "nada de clicar em configurações" in envio_js)
ok("progresso escrevendo/enviando/enviada",
   "enviando…" in envio_js and "enviando…" in acess
   and "✅ enviada" in main)
ok("diagnostico diz campo/texto/botao",
   "campo de mensagem achado?" in envio_js
   and "botão de enviar achado?" in envio_js
   and "diagnosticoCampo" in acess)
ok("acessibilidade confere escrita e cola de reserva",
   "tentativasEscrita" in acess and "ACTION_PASTE" in acess
   and "restaurarCopia" in acess)
ok("campo vazio volta a escrever, nao procura botao inexistente",
   "volta para a escada de escrita" in acess)
ok("acessibilidade nao clica no cabecalho/configuracoes",
   "clicar no cabeçalho abriria as" in acess
   and "botaoCantoInferiorDireito" in acess
   and 'r.contains("configur")' in acess)
ok("vigia do campo vazio chama acessibilidade sem pedir permissao",
   "tempoUltimoProgressoPaginaEnvio" in main
   and "não vou pedir de novo" in main
   and "Permissões já ativadas" in main)
ok("enviar com Enter de reserva na pagina",
   "enviarComEnter" in envio_js)
ok("sem avisinho embaixo no envio, so faixa azul em cima",
   "chega dos avisinhos" in main
   and "Toast.makeText(this, texto" not in main
   and "Gravity.TOP" in main and "0xE6123B8F" in main)


# --- 2.0.18: sem pedir permissao ja dada, rapido, maozinha (video 00:21) ---
ok("com as duas ativadas, pedido nao mostra estado nem botao de permissoes",
   "permissoesAngelOk" in main
   and 'comando.acao.equals("enviar") && !permissoesAngelOk' in main)
ok("estado curto quando tudo ativado, sem pedir de novo",
   "já ativadas ✅" in main)
ok("erro oferece TENTAR DE NOVO, nao permissoes (2.0.19: centralizado)",
   main.count('"TENTAR DE NOVO"') >= 1
   and "mostrarFalhaEnvioAngel" in main)
ok("passo repetido igual nao entra no diagnostico",
   "Passo repetido igual" in main and "ultimoAvisoTexto" in acess)
ok("cabecalho/linha com (voce) no meio do rotulo juntado reconhecido",
   'n.contains(" (voce)")' in acess and "(voce|you)" in envio_js
   and "quinta-feira" in acess)
ok("campo aberto sem cabecalho: clica na linha dele mesmo, nao espera",
   "tocando na conversa com você mesmo" in acess
   and "conversa != null" in acess)
ok("linha nao e o cabecalho do topo (nunca configuracoes)",
   "limites.top <= altura * 0.12" in acess)
ok("rapido: acessibilidade aos 2s, ticks de 1s, esperas curtas",
   "rodada >= 2" in main and "vez * 1000L" in main
   and "agendarTentativa(50)" in acess)
ok("maozinha flutuante aparece, move, pulsa no clique e some",
   "mostrarMaozinhaAngel" in main and "esconderMaozinhaAngel" in main
   and "maozinha_angel" in main and "ValueAnimator" in main)
ok("maozinha segue acessibilidade e pagina",
   "maoEm" in acess and "angelEnvioMao" in main
   and "angelEnvioMao" in envio_js)
ok("sem avisinho embaixo: so faixa azul e maozinha",
   "Só faixa azul em cima + mãozinha" in main)
ok("fonte da Angel um pouquinho maior, padrao 17, ajustavel no menu",
   "fonteAngelSp" in main and '"angel_fonte_sp", 17f' in main
   and "Tamanho da fonte da Angel" in main
   and "aplicarFonteAngel" in main
   and "setTextSize(fonteAngelSp())" in main)
# --- 2.0.19: carregamento nao e tela preta, dialogo curto, mao PNG ---
import os
ok("pagina reconhece tela de carregamento do WhatsApp",
   "whatsAppCarregando" in envio_js and "textoCarregando" in envio_js
   and "criptografia de ponta a ponta" in envio_js
   and "WhatsApp carregando, esperando terminar" in envio_js)
ok("pagina espera carregar 45s, sem falhar no meio",
   "}, 45000);" in envio_js
   and "ficou carregando e não terminou" in envio_js)
ok("acessibilidade reconhece carregando e espera, sem falhar",
   "rotuloCarregando" in acess and "whatsAppCarregando" in acess
   and "WhatsApp carregando, esperando" in acess
   and "ultimoCarregandoEm" in acess)
ok("falha de carregando nao dispara recuperacao de tela preta",
   '!motivo.contains("carregando")' in main
   and "whatsAppCarregandoEnvio()" in main)
ok("vigia nao recupera nem cancela a pagina carregando",
   main.count("!whatsAppCarregandoEnvio()") >= 3)
ok("dialogo de falha curto, sem passo a passo na tela",
   "motivoCurtoEnvio" in main and "mostrarFalhaEnvioAngel" in main
   and "Não consegui enviar desta vez" in main
   and '".\\n\\n" + diagnosticoTexto()' not in main)
ok("tentar de novo retoma o envio autorizado, sem pedir nada",
   "retoma o envio já autorizado" in main
   and main.count('"TENTAR DE NOVO"') >= 1)
ok("motivos e faixa sem linguagem de acessibilidade/permissao",
   '"acessibilidade:' not in acess
   and "guiando pela acessibilidade" not in main
   and "acessibilidade esperando" not in acess)
ok("maozinha PNG transparente, media, sem circulo azul",
   os.path.exists("app/src/main/res/drawable-nodpi/maozinha_angel.png")
   and "R.drawable.maozinha_angel" in main
   and "dp(40), dp(49)" in main
   and "0xCC123B8F" not in main)
ok("novidades da 2.0.19 explicam carregamento e maozinha",
   "2.0.19" in open("app/src/main/java/br/lucas/navegadordinamico/Atualizacao.java").read())

# --- 2.0.20: nunca avatar/barra lateral, sair das configuracoes ---
ok("guia: trava dura da barra lateral, sem reserva fora da lista",
   "naBarraLateral" in acess and "Sem reserva" in acess
   and "limites.width() < largura * 0.15" in acess)
ok("guia: clicar recusa alvo na barra lateral e pai gigante",
   "nunca é clicado" in acess and "pai" in acess
   and "largura * 0.95" in acess)
ok("pagina: linhas filtradas, avatar/icone fora, clicar com trava",
   "retanguloSeguro" in envio_js and "naBarraLateral" in envio_js
   and "nunca" in envio_js and "barra lateral" in envio_js)
ok("tela de configuracoes reconhecida (pagina e guia)",
   "textoConfiguracoes" in envio_js and "telaConfiguracoes" in acess
   and "rotuloConfiguracoes" in acess)
ok("sai das configuracoes para a lista e continua o envio",
   "sairDasConfiguracoes" in envio_js and "sairDasConfiguracoes" in acess
   and "voltando para as conversas" in envio_js
   and "voltando para as conversas" in acess)
ok("unico clique na barra lateral: icone de conversas, nunca avatar",
   "iconeConversas" in acess and "Nunca o avatar" in acess
   and "Nunca o avatar" in envio_js)
ok("pedido repetido envia de novo, mesmo com mensagem igual",
   "Pedido dele envia sempre" in envio_js
   and "Pedido dele envia sempre" in acess
   and "idsFeitos[id]" in envio_js)
ok("novidades da 2.0.20 explicam avatar/configuracoes/reenvio",
   "2.0.20" in open("app/src/main/java/br/lucas/navegadordinamico/Atualizacao.java").read())

# --- 2.0.21: maozinha/clique deslocado uma linha (print 00:56) ---
ok("maozinha em coordenadas da tela inteira, sem somar barra de status",
   "FLAG_LAYOUT_IN_SCREEN" in main and "barra de status" in main)
ok("ponta do dedo exatamente no alvo, pulso ancorado nela",
   "x - dp(17)" in main and "setPivotX(dp(17))" in main
   and "setPivotY(0)" in main)
ok("pagina: rola primeiro, mede depois, ponto dentro da linha",
   "Rola primeiro e só depois mede" in envio_js
   and "pontoDentroDoRetangulo" in envio_js
   and "pontoDentroDaLinha" in envio_js
   and "clientX: ponto.x" in envio_js)
ok("guia: ponto conferido dentro da linha, pai sem o ponto nao clica",
   "pontoDentroDosLimites" in acess
   and "dentro dos limites dela" in acess
   and "limites.height() > ponto[5] * 4" in acess)
ok("conversa errada: nao escreve, volta e clica no nome certo",
   "conversaErradaAberta" in envio_js and "voltarParaLista" in envio_js
   and "cabecalhoOutraConversa" in acess
   and "voltarDaConversaErrada" in acess
   and "não escrevi nada" in envio_js
   and "não escrevi nada" in acess)
ok("novidades da 2.0.21 explicam maozinha no nome e conversa errada",
   "2.0.21" in open("app/src/main/java/br/lucas/navegadordinamico/Atualizacao.java").read())

# --- 2.0.22: clique que conta + fluxo rapido (video 01:06, pedido 01:10) ---
ok("guia: gesto de toque real primeiro, ACTION_CLICK e reserva",
   "gestoToque" in acess and "dispatchGesture" in acess
   and "Toque de verdade primeiro" in acess
   and "cliqueAcao" in acess)
ok("guia: escada de clique conferida, sem espera longa parada",
   "tentarAbrirConversa" in acess
   and "tentativasCliqueConversa" in acess
   and "quatro jeitos" in acess
   and "ultimoClique < 900" in acess)
ok("guia: gesto recusado libera o proximo jeito logo",
   "GestureResultCallback" in acess and "onCancelled" in acess)
ok("sobreposicao nunca intercepta o toque (faixa e maozinha)",
   main.count("FLAG_NOT_TOUCHABLE") >= 2
   and "nunca interceptam o" in main)
ok("pagina: PointerEvent de verdade no elemento sob o ponto",
   "PointerEvent" in envio_js and "elementFromPoint" in envio_js
   and "sequenciaDeToque" in envio_js and "isPrimary" in envio_js)
ok("pagina: escada de clique 1/2/3 com espera curta por jeito",
   "clicar(linha, 1)" in envio_js and "clicar(linha, 2)" in envio_js
   and "clicar(linha, 3)" in envio_js
   and "campoMensagem, 3000" in envio_js
   and "campoMensagem, 8000" not in envio_js)
ok("fluxo rapido: carregou, clicou direto, sondagem curta",
   "conversas carregadas, indo direto" in envio_js
   and "esperar(80)" in envio_js and "rodada >= 2" in main)
ok("novidades da 2.0.22 explicam clique de verdade e velocidade",
   "2.0.22" in open("app/src/main/java/br/lucas/navegadordinamico/Atualizacao.java").read())

falhas = [n for n, c in checks if not c]
for n, c in checks[-10:]: print(("  OK   " if c else "  FALHOU ") + n)
print(f"total {len(checks)-len(falhas)}/{len(checks)}")
sys.exit(1 if falhas else 0)
