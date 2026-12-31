// Envio guiado da Angel — parte que roda só no WhatsApp Web.
// Nada acontece sozinho: o aplicativo só manda o comando depois que o
// Lucas vê o texto exato na tela e toca em "Permitir agora". Aí este
// roteiro abre a conversa dele com ele mesmo, escreve o texto exato,
// toca no botão de enviar da página e confere que a mensagem apareceu.
// Se a conversa com ele mesmo não for identificada com certeza, para
// sem enviar — nunca envia para outra pessoa. Não lê outras conversas
// e não guarda conteúdo de conversa nenhum.
(function () {
  "use strict";
  if ((location.hostname || "").toLowerCase() !== "web.whatsapp.com") return;

  var porta = null;
  var idsFeitos = {};
  var idsCancelados = {};

  var idAtual = "";
  var filaEnvios = Promise.resolve();
  var ultimoProgresso = "";
  function progresso(texto) {
    if (texto === ultimoProgresso) return;
    ultimoProgresso = texto;
    try {
      var msg = { tipo: "angelEnvioProgresso", id: idAtual, texto: texto };
      if (porta) porta.postMessage(msg);
      else browser.runtime.sendNativeMessage("navegadordinamico", msg);
    } catch (e) { }
  }

  // 2.0.18: mãozinha como ponteiro (pedido do Lucas 29/12 00:24):
  // avisa o aplicativo onde a Angel vai mexer, para ele desenhar a
  // mãozinha flutuante naquele ponto. Coordenadas da página + tamanho
  // da janela, para o aplicativo converter para a tela do celular.
  function maoPonto(x, y, toque) {
    try {
      var msg = { tipo: "angelEnvioMao", id: idAtual,
        x: x, y: y,
        larguraJanela: window.innerWidth || 0,
        alturaJanela: window.innerHeight || 0, toque: !!toque };
      if (porta) porta.postMessage(msg);
      else browser.runtime.sendNativeMessage("navegadordinamico", msg);
    } catch (e) { }
  }
  function mao(el, toque) {
    try {
      if (!el || !el.getBoundingClientRect) return;
      var r = el.getBoundingClientRect();
      if (!r.width && !r.height) return;
      maoPonto(r.left + r.width / 2, r.top + r.height / 2, toque);
    } catch (e) { }
  }
  // 2.0.21 (print do Lucas 29/12 00:56): a mãozinha apontou para a
  // linha de baixo ("Tereza"), fora do nome dele. Antes de clicar,
  // o ponto tem que estar dentro dos limites da linha dele mesmo;
  // se o ponto convertido cair fora, ele é corrigido para dentro
  // da linha em vez de clicar errado.
  function pontoDentroDoRetangulo(r, x, y) {
    return !!r && x >= r.left && x <= r.left + r.width
      && y >= r.top && y <= r.top + r.height;
  }
  function pontoDentroDaLinha(r, x, y) {
    var margemX = Math.min(8, r.width / 4);
    var margemY = Math.min(6, r.height / 4);
    return {
      x: Math.max(r.left + margemX,
          Math.min(x, r.left + r.width - margemX)),
      y: Math.max(r.top + margemY,
          Math.min(y, r.top + r.height - margemY))
    };
  }

  function responder(id, sucesso, motivo) {
    try {
      var msg = { tipo: "angelEnvioResultado", id: id, sucesso: !!sucesso, motivo: motivo || "" };
      if (porta) porta.postMessage(msg);
      else browser.runtime.sendNativeMessage("navegadordinamico", msg);
    } catch (e) { /* aplicativo fechou: nada a fazer */ }
  }

  try {
    porta = browser.runtime.connectNative("navegadordinamico");
    porta.onMessage.addListener(function (cmd) {
      if (!cmd) return;
      if (cmd.comando === "cancelarEnvio") {
        // A acessibilidade assumiu o envio: esta página para onde
        // estiver (2.0.25: antes o envio já em andamento ignorava
        // o cancelamento e os dois caminhos mexiam juntos, com o
        // teclado aberto e nada digitado) e não envia depois,
        // para não duplicar a mensagem.
        if (cmd.id) {
          idsFeitos[String(cmd.id)] = true;
          idsCancelados[String(cmd.id)] = true;
        }
        return;
      }
      if (cmd.comando !== "enviarWhatsApp") return;
      var id = String(cmd.id || "");
      if (!id || idsFeitos[id]) return;
      idsFeitos[id] = true;
      idAtual = id;
      // 2.0.26 (pedido do Lucas 29/12 15:01): fila sequencial
      // estrita — um comando de cada vez, esperando 5ms entre
      // um comando e o próximo, sem atropelar.
      filaEnvios = filaEnvios.then(function () {
        idAtual = id;
        progresso("recebi o pedido, abrindo a conversa…");
        return enviar(String(cmd.texto || ""), String(cmd.para || "eu-mesmo"));
      }).then(function () { responder(id, true, ""); })
        .catch(function (erro) {
          responder(id, false, (erro && erro.message) || "passo desconhecido");
        }).then(function () { return esperar(5); });
    });
  } catch (e) { porta = null; }

  function esperar(ms) { return new Promise(function (r) { setTimeout(r, ms); }); }

  // 2.0.27 (pesquisa 29/12): esperar por EVENTO, não por relógio.
  // MutationObserver avisa no instante em que a página muda (o
  // WhatsApp desenha a lista/campo/botão), sem o atraso médio de
  // metade do intervalo de polling (80ms -> ~40ms perdidos por
  // espera, várias esperas por envio). Reserva: conferência curta
  // de 30ms só para mudanças que o observador não vê (atributo
  // fora da árvore observada), e o limite total continua igual.
  function esperarCondicao(condicao, limiteMs) {
    return new Promise(function (resolve) {
      var fim = Date.now() + limiteMs;
      var pronto = false;
      var observador = null;
      var relogio = null;
      function terminar(valor) {
        if (pronto) return;
        pronto = true;
        if (observador) { try { observador.disconnect(); } catch (e) { } }
        if (relogio) clearInterval(relogio);
        resolve(valor);
      }
      var ultimaConferencia = 0;
      function conferir() {
        if (idsCancelados[idAtual]) { terminar(null); return true; }
        var agoraMs = Date.now();
        if (agoraMs - ultimaConferencia < 40 && agoraMs < fim)
          return false;
        ultimaConferencia = agoraMs;
        var achado = null;
        try { achado = condicao(); } catch (e) { achado = null; }
        if (achado) { terminar(achado); return true; }
        if (Date.now() > fim) { terminar(null); return true; }
        return false;
      }
      if (conferir()) return;
      try {
        observador = new MutationObserver(function () { conferir(); });
        // 2.0.28: sem attributes class/style — o WhatsApp muda
        // classe o tempo todo e cada mudança disparava uma
        // busca pesada na página (ANR do vídeo 29/12 15:29).
        observador.observe(document.documentElement || document.body, {
          childList: true, subtree: true, characterData: true
        });
      } catch (e) { observador = null; }
      relogio = setInterval(conferir, 60);
    });
  }
  function esperarElemento(buscar, limiteMs) {
    return esperarCondicao(buscar, limiteMs).then(function (el) {
      if (!el) throw new Error("tempo esgotado");
      return el;
    });
  }

  function textoDe(el) {
    return ((el && (el.innerText || el.textContent)) || "").replace(/\s+/g, " ").trim();
  }
  function tituloDe(el) {
    if (!el) return "";
    var t = el.getAttribute && (el.getAttribute("title") || el.getAttribute("aria-label"));
    return (t || textoDe(el)).replace(/\s+/g, " ").trim();
  }

  // Sinais da conversa com ele mesmo no WhatsApp Web em português/inglês.
  // Formato real visto no celular do Lucas (28/12/2026 22:49): a conversa
  // fixada aparece como "@lucasdssoa... (você)" — nome truncado com
  // reticências e "(você)" no fim. A 2.0.12 só aceitava "Você" sozinho,
  // por isso não clicou. Agora o "(você)" no fim do nome é o sinal.
  function normalizar(texto) {
    return String(texto || "").toLowerCase()
      .normalize("NFD").replace(/[\u0300-\u036f]/g, "")
      .replace(/\s+/g, " ").trim();
  }
  var SINAIS_EU_MESMO = [
    "mensagem para voce mesmo", "mensagens para voce mesmo",
    "envie mensagem para voce mesmo", "message yourself",
    "mensagem para si mesmo", "conversa com voce mesmo",
    "mensagem para voce mesma", "conversa com voce mesma",
    // Subtítulo real do cabeçalho no print de 29/12/2026 00:10:
    // "@lucasdss... (você)" / "Mensagens para mim".
    "mensagens para mim", "mensagem para mim", "messages to myself"
  ];

  // Um nome é dele mesmo quando é "Você"/"You" sozinho ou termina em
  // "(você)"/"(you)", com ou sem reticências antes: "@lucasdssoa... (você)".
  function nomeEhEuMesmo(nome) {
    var n = normalizar(nome);
    if (!n || n.length > 200) return false;
    if (n === "voce" || n === "you" || n === "(voce)" || n === "(you)") return true;
    if (/(^|\s)\((voce|you)\)$/.test(n)) return true;
    // Rótulo juntado com data/prévia: "@lucasdsssoa... (você)
    // quinta-feira https://..." — (você) no meio, rótulo curto.
    if (n.length <= 200 && /\s\((voce|you)\)(\s|$)/.test(n)) return true;
    for (var i = 0; i < SINAIS_EU_MESMO.length; i++) {
      if (n.indexOf(SINAIS_EU_MESMO[i]) >= 0) return true;
    }
    return false;
  }

  // 2.0.26: destino pode ser outra pessoa nomeada. O nome
  // principal (título) tem que conferir: igual, começando pelo
  // nome pedido, ou truncado com reticências sendo começo dele.
  function nomeConfere(destino, nome) {
    if (!destino || destino === "eu-mesmo") return nomeEhEuMesmo(nome);
    var alvo = normalizar(destino);
    var n = normalizar(nome);
    if (!alvo || !n || n.length > 200) return false;
    if (n === alvo || n.indexOf(alvo + " ") === 0
        || n.indexOf(alvo + "...") === 0) return true;
    var semReticencias = n.replace(/\.\.\./g, "").trim();
    return semReticencias.length >= 4
      && alvo.indexOf(semReticencias) === 0;
  }
  function ehDestino(el, destino) {
    if (!destino || destino === "eu-mesmo") return ehEuMesmo(el);
    if (!el || !el.querySelectorAll) return false;
    var comTitulo = el.querySelectorAll("span[title], [title]");
    for (var j = 0; j < comTitulo.length; j++) {
      if (nomeConfere(destino, tituloDe(comTitulo[j]))) return true;
    }
    var spans = el.querySelectorAll("span");
    for (var k = 0; k < spans.length; k++) {
      var t = textoDe(spans[k]);
      if (t.length <= 90 && nomeConfere(destino, t)) return true;
    }
    return false;
  }

  function ehEuMesmo(el) {
    if (!el || !el.querySelectorAll) return false;
    var texto = normalizar(textoDe(el));
    for (var i = 0; i < SINAIS_EU_MESMO.length; i++) {
      if (texto.indexOf(SINAIS_EU_MESMO[i]) >= 0) return true;
    }
    // Título completo do nome (o visível pode estar truncado).
    var comTitulo = el.querySelectorAll("span[title], [title], [aria-label]");
    for (var j = 0; j < comTitulo.length; j++) {
      if (nomeEhEuMesmo(tituloDe(comTitulo[j]))) return true;
    }
    // Nome visível curto terminando em "(você)": "@lucasdssoa... (você)".
    var spans = el.querySelectorAll("span");
    for (var k = 0; k < spans.length; k++) {
      var t = textoDe(spans[k]);
      if (t.length <= 90 && nomeEhEuMesmo(t)) return true;
    }
    return false;
  }

  // 2.0.19 (prints do Lucas 29/12 00:33): a tela de carregamento do
  // WhatsApp Web ("WhatsApp / Protegida com a criptografia de ponta
  // a ponta", barra de progresso) NÃO é tela preta nem vazia: a
  // página está desenhada e carregando. Antes, ela era tratada como
  // falha, a recuperação recarregava no meio e o carregamento
  // recomeçava em loop, sem o oi sair. Agora: reconhecer
  // "carregando" e esperar a lista/conversa aparecer de verdade.
  function textoCarregando(texto) {
    var t = normalizar(texto);
    if (!t) return false;
    return t.indexOf("criptografia de ponta a ponta") >= 0
      || t.indexOf("end-to-end encrypted") >= 0
      || t.indexOf("carregando suas conversas") >= 0
      || t.indexOf("loading your chats") >= 0
      || t.indexOf("conectando ao whatsapp") >= 0
      || t.indexOf("connecting to whatsapp") >= 0;
  }
  function whatsAppCarregando() {
    // Já tem lista de conversas ou campo de mensagem: carregou.
    if (linhasDeConversa().length || campoMensagem()) return false;
    var corpo = document.body ? textoDe(document.body) : "";
    if (textoCarregando(corpo)) return true;
    var barra = document.querySelector('[role="progressbar"]');
    if (barra) {
      var r = barra.getBoundingClientRect();
      if (r.width > 0 && r.height > 0) return true;
    }
    return false;
  }

  // 2.0.20 (print do Lucas 29/12 00:47): a mãozinha clicou no
  // avatar de perfil do canto inferior esquerdo da barra lateral
  // e abriu as CONFIGURAÇÕES. Trava dura: a conversa dele mesmo é
  // uma LINHA da lista de conversas, larga e à direita da barra
  // lateral de ícones; alvo na coluna estreita da esquerda nunca
  // é clicado. Se a tela for Configurações, sair de volta para a
  // lista de conversas e continuar o envio, sem pedir nada.
  function naBarraLateral(centroX, larguraJanela) {
    return larguraJanela > 0 && centroX < larguraJanela * 0.18;
  }
  function retanguloSeguro(el) {
    if (!el || !el.getBoundingClientRect) return null;
    var r = el.getBoundingClientRect();
    if (!r.width || !r.height) return null;
    if (naBarraLateral(r.left + r.width / 2, window.innerWidth || 0))
      return null;
    return r;
  }
  function textoConfiguracoes(texto) {
    var t = normalizar(texto);
    var achados = 0;
    ["perfil", "conta", "privacidade"].forEach(function (palavra) {
      if (new RegExp("(^| )" + palavra + "( |$)").test(t)) achados++;
    });
    if (achados < 3) {
      achados = 0;
      ["profile", "account", "privacy"].forEach(function (palavra) {
        if (new RegExp("(^| )" + palavra + "( |$)").test(t)) achados++;
      });
    }
    return achados >= 3;
  }
  function telaConfiguracoes() {
    if (campoMensagem()) return false;
    var corpo = document.body ? textoDe(document.body) : "";
    return textoConfiguracoes(corpo);
  }
  function sairDasConfiguracoes() {
    // Único clique permitido na barra lateral: o ícone de
    // conversas, para sair das configurações. Nunca o avatar.
    var candidatos = document.querySelectorAll(
      'button[aria-label="Conversas"], button[aria-label="Chats"], ' +
      '[aria-label="Conversas"], [aria-label="Chats"]');
    for (var i = 0; i < candidatos.length; i++) {
      var r = candidatos[i].getBoundingClientRect();
      if (r.width > 0 && r.width < (window.innerWidth || 0) * 0.25
          && naBarraLateral(r.left + r.width / 2,
              window.innerWidth || 0)
          && r.top < (window.innerHeight || 0) * 0.35) {
        mao(candidatos[i], true);
        try { candidatos[i].click(); } catch (e) { }
        return true;
      }
    }
    try { history.back(); } catch (e) { }
    return false;
  }

  function linhasDeConversa() {
    var seletores = [
      '[data-testid="cell-frame-container"]',
      '#pane-side [role="listitem"]',
      '#pane-side [role="row"]',
      '[aria-label="Lista de conversas"] [role="listitem"]'
    ];
    for (var i = 0; i < seletores.length; i++) {
      var achadas = document.querySelectorAll(seletores[i]);
      var seguras = [];
      for (var j = 0; j < achadas.length; j++) {
        var r = retanguloSeguro(achadas[j]);
        // Linha da lista é larga; avatar/ícone é pequeno e fica
        // na coluna estreita da esquerda.
        if (r && r.width >= (window.innerWidth || 0) * 0.15)
          seguras.push(achadas[j]);
      }
      if (seguras.length) return seguras;
    }
    return [];
  }

  function acharConversaEuMesmo(destino) {
    var linhas = linhasDeConversa();
    for (var i = 0; i < linhas.length; i++) {
      if (ehDestino(linhas[i], destino)) return linhas[i];
    }
    return null;
  }

  function campoBusca() {
    return document.querySelector(
      '#side div[contenteditable="true"], [data-testid="chat-list-search"] div[contenteditable="true"], div[contenteditable="true"][data-tab="3"]');
  }

  function textoNormalizadoCampo(campo) {
    return textoDe(campo).replace(/\s+/g, " ").trim();
  }
  function textoEntrou(campo, texto) {
    return textoNormalizadoCampo(campo).indexOf(
      texto.replace(/\s+/g, " ").trim()) >= 0;
  }
  function focarCampo(campo) {
    // 2.0.25: sem rolar para o centro — com o teclado abrindo, a
    // rolagem deslocava o campo e o foco se perdia antes de
    // escrever ("só abre o teclado e fica").
    try { campo.focus({ preventScroll: true }); }
    catch (e) { try { campo.focus(); } catch (e2) { } }
    try {
      var sel = window.getSelection();
      var faixa = document.createRange();
      faixa.selectNodeContents(campo);
      faixa.collapse(false);
      sel.removeAllRanges();
      sel.addRange(faixa);
    } catch (e) { }
  }

  // Escrita em escada, conferindo depois de cada jeito (2.0.17).
  // Print de 29/12/2026 00:10: a conversa com ele mesmo abriu, o
  // campo "Digite uma mensagem" ficou vazio com o cursor dentro e
  // nada foi enviado. O editor do WhatsApp (Lexical) pode ignorar
  // um insertText isolado; por isso tentamos vários jeitos que ele
  // reconhece, um de cada vez, e só seguimos quando o texto exato
  // está de verdade no campo. Se entrar texto parcial/diferente,
  // paramos sem duplicar nem apagar rascunho dele.
  async function escreverComVerificacao(campo, texto) {
    var metodos = [];
    async function conferir(nome) {
      metodos.push(nome);
      // 2.0.27: confere por evento (MutationObserver) com teto
      // curto de 160ms — antes eram 250ms fixos por jeito, mesmo
      // quando o texto entrava no primeiro instante.
      await esperarCondicao(function () {
        var c = campoMensagem() || campo;
        return textoEntrou(c, texto) ? true : null;
      }, 160);
      var c = campoMensagem() || campo;
      if (textoEntrou(c, texto)) return true;
      var atual = textoNormalizadoCampo(c);
      if (atual) {
        throw new Error("entrou texto diferente do autorizado no campo ("
          + atual.length + " caracteres), então parei sem duplicar");
      }
      return false;
    }
    // 1) Toque de verdade no campo (foco real, como o dedo dele)
    //    e insertText do navegador com o campo focado.
    clicar(campo, 2, true);
    await esperar(40);
    focarCampo(campoMensagem() || campo);
    try { document.execCommand("insertText", false, texto); } catch (e) { }
    if (await conferir("insertText")) return metodos;
    // 2) beforeinput insertText, que o editor do WhatsApp escuta.
    focarCampo(campoMensagem() || campo);
    try {
      (campoMensagem() || campo).dispatchEvent(new InputEvent("beforeinput", {
        bubbles: true, cancelable: true, inputType: "insertText", data: texto
      }));
    } catch (e) { }
    if (await conferir("beforeinput")) return metodos;
    // 3) Colar (paste) com o texto exato, como colar de verdade.
    focarCampo(campoMensagem() || campo);
    try {
      var dt = new DataTransfer();
      dt.setData("text/plain", texto);
      (campoMensagem() || campo).dispatchEvent(new ClipboardEvent("paste", {
        bubbles: true, cancelable: true, clipboardData: dt
      }));
    } catch (e) { }
    if (await conferir("colar")) return metodos;
    // 4) Último jeito: texto direto no campo + aviso de entrada.
    var c4 = campoMensagem() || campo;
    focarCampo(c4);
    try {
      c4.textContent = texto;
      c4.dispatchEvent(new InputEvent("input", {
        bubbles: true, inputType: "insertText", data: texto
      }));
    } catch (e) { }
    if (await conferir("texto direto")) return metodos;
    var erro = new Error("nenhum jeito de escrever fez o texto entrar");
    erro.metodos = metodos;
    throw erro;
  }

  function escreverNoCampo(campo, texto) {
    // Só para o campo de busca da lista (não é mensagem).
    campo.focus();
    document.execCommand("selectAll", false, null);
    document.execCommand("insertText", false, texto);
    campo.dispatchEvent(new InputEvent("input", { bubbles: true, inputType: "insertText", data: texto }));
  }

  function campoMensagem() {
    var candidatos = document.querySelectorAll(
      'footer div[contenteditable="true"], [data-testid="conversation-compose-box-input"], div[contenteditable="true"][aria-label*="mensagem" i], div[contenteditable="true"][aria-label*="message" i]');
    for (var i = 0; i < candidatos.length; i++) {
      var r = candidatos[i].getBoundingClientRect();
      if (r.width > 0 && r.height > 0) return candidatos[i];
    }
    return null;
  }

  function botaoEnviar() {
    var botoes = document.querySelectorAll(
      'button[aria-label*="Enviar" i], button[aria-label*="Send" i], ' +
      '[data-testid="compose-btn-send"], [data-testid="send"], ' +
      'footer button span[data-icon*="send" i], footer span[data-icon*="send" i]');
    for (var i = 0; i < botoes.length; i++) {
      var el = botoes[i].tagName === "BUTTON" ? botoes[i]
        : (botoes[i].closest && botoes[i].closest("button"));
      if (!el) continue;
      var r = el.getBoundingClientRect();
      if (r.width > 0 && r.height > 0) return el;
    }
    return null;
  }

  // Reserva do envio: Enter no campo (o WhatsApp Web envia com Enter),
  // só com o texto exato já dentro do campo e cabeçalho confirmado.
  function enviarComEnter(campo) {
    focarCampo(campo);
    ["keydown", "keypress", "keyup"].forEach(function (tipo) {
      try {
        campo.dispatchEvent(new KeyboardEvent(tipo, {
          bubbles: true, cancelable: true, key: "Enter", code: "Enter",
          keyCode: 13, which: 13
        }));
      } catch (e) { }
    });
  }

  // 2.0.28 (vídeo 29/12 15:27): layout dividido lista+conversa
  // — o cabeçalho da conversa aberta fica numa faixa estreita à
  // direita e o nome pode não ser exposto. Linha do destino
  // SELECIONADA na lista + campo de mensagem presente = aquela
  // conversa está aberta. Nunca outra pessoa: a linha selecionada
  // tem que conferir com o destino.
  function conversaSelecionada(destino) {
    if (!campoMensagem()) return false;
    var linhas = linhasDeConversa();
    for (var i = 0; i < linhas.length; i++) {
      var sel = linhas[i].getAttribute
        && (linhas[i].getAttribute("aria-selected") === "true"
          || linhas[i].getAttribute("aria-checked") === "true");
      if (sel && ehDestino(linhas[i], destino)) return true;
    }
    return false;
  }
  function cabecalhoEuMesmo(destino) {
    if (conversaSelecionada(destino)) return true;
    var candidatos = document.querySelectorAll(
      '#main header, [data-testid="conversation-header"], header');
    for (var i = 0; i < candidatos.length; i++) {
      var r = candidatos[i].getBoundingClientRect();
      // Cabeçalho da conversa fica no topo e à direita da lista.
      if (r.width > 0 && r.top < window.innerHeight * 0.4
          && ehDestino(candidatos[i], destino)) return true;
    }
    // Faixa do topo à direita da lista (layout dividido): nome
    // ou subtítulo ali, mesmo sem elemento header.
    var spansTopo = document.querySelectorAll("span[title], span");
    for (var j = 0; j < spansTopo.length; j++) {
      var rs = spansTopo[j].getBoundingClientRect();
      if (rs.width > 0 && rs.top >= 0
          && rs.top < window.innerHeight * 0.25
          && rs.left > window.innerWidth * 0.35) {
        var tt = tituloDe(spansTopo[j]);
        if (tt.length <= 120 && nomeConfere(destino, tt)) return true;
      }
    }
    return false;
  }

  // Cabeçalho de conversa aberta presente na tela (certo ou errado)?
  function cabecalhoConversa() {
    var candidatos = document.querySelectorAll(
      '#main header, [data-testid="conversation-header"]');
    if (!candidatos.length && campoMensagem())
      candidatos = document.querySelectorAll("header");
    for (var i = 0; i < candidatos.length; i++) {
      var r = candidatos[i].getBoundingClientRect();
      if (r.width > 0 && r.height > 0
          && r.top < window.innerHeight * 0.4
          && textoDe(candidatos[i])) return candidatos[i];
    }
    return null;
  }
  // Outra conversa aberta (ex.: Tereza): campo presente, cabeçalho
  // presente e NÃO é o dele mesmo. Nesse caso nunca escrever:
  // voltar para a lista e clicar no nome certo (2.0.21).
  function conversaErradaAberta(destino) {
    if (!campoMensagem() || cabecalhoEuMesmo(destino)) return false;
    return !!cabecalhoConversa();
  }
  function voltarParaLista() {
    var botoes = document.querySelectorAll(
      'button[aria-label*="Voltar" i], button[aria-label*="Back" i], ' +
      '[aria-label="Voltar"], [aria-label="Back"]');
    for (var i = 0; i < botoes.length; i++) {
      var r = botoes[i].getBoundingClientRect();
      if (r.width > 0 && r.height > 0
          && r.top < window.innerHeight * 0.35) {
        try { botoes[i].click(); } catch (e) { }
        return true;
      }
    }
    try { history.back(); } catch (e) { }
    return false;
  }

  // Sensação de clique de verdade (2.0.22, vídeo do Lucas 29/12
  // 01:06): a mãozinha estava no lugar certo, mas a conversa não
  // abria. Evento de mouse disfarçado de pointerdown não conta
  // para a linha do WhatsApp: ela espera a sequência real de
  // toque — pointerdown/pointerup de verdade (PointerEvent, com
  // pointerId e isPrimary), mousedown/mouseup e click, no
  // elemento que está de fato sob o ponto (elementFromPoint).
  function sequenciaDeToque(alvo, ponto) {
    if (!alvo) return;
    var base = {
      bubbles: true, cancelable: true, view: window,
      clientX: ponto.x, clientY: ponto.y,
      screenX: ponto.x, screenY: ponto.y, detail: 1
    };
    function disparar(tipo, botoes) {
      var opcoes = {};
      for (var k in base) opcoes[k] = base[k];
      opcoes.buttons = botoes;
      opcoes.button = 0;
      try {
        if (tipo.indexOf("pointer") === 0
            && typeof PointerEvent !== "undefined") {
          opcoes.pointerId = 1;
          opcoes.pointerType = "touch";
          opcoes.isPrimary = true;
          opcoes.width = 1;
          opcoes.height = 1;
          opcoes.pressure = botoes ? 0.5 : 0;
          alvo.dispatchEvent(new PointerEvent(tipo, opcoes));
        } else {
          alvo.dispatchEvent(new MouseEvent(tipo, opcoes));
        }
      } catch (e) { }
    }
    disparar("pointerover", 0);
    disparar("pointerenter", 0);
    disparar("pointerdown", 1);
    disparar("mousedown", 1);
    disparar("pointerup", 0);
    disparar("mouseup", 0);
    disparar("click", 0);
  }

  // Clique do jeito que a página reconhece, em escada conferida:
  // jeito 1 = sequência de toque no elemento sob o ponto;
  // jeito 2 = sequência na linha + click() dela;
  // jeito 3 = sequência no nome dentro da linha + click() dele.
  function clicar(el, jeito, semRolar) {
    if (!el) return false;
    // Trava dura: alvo na barra lateral de ícones/avatar nunca é
    // clicado, nem o nome dentro dele se estiver lá.
    if (!retanguloSeguro(el)) return false;
    // Rola primeiro e só depois mede: avisar a mãozinha antes da
    // rolagem deixava o alvo na posição antiga, deslocado da linha
    // (print 29/12 00:56, mãozinha na linha de baixo).
    if (!semRolar) {
      try { el.scrollIntoView({ block: "center" }); } catch (e) { }
    }
    var r = el.getBoundingClientRect();
    if (!r.width || !r.height) return false;
    var nome = el.querySelector && el.querySelector("span[title]");
    var rn = nome && retanguloSeguro(nome)
      ? nome.getBoundingClientRect() : null;
    // Alvo: centro do nome dele, se o nome estiver dentro da
    // linha; senão, centro da linha. Conferido dentro dos limites
    // da linha antes de clicar — fora dela, corrige para dentro.
    var ponto = rn && pontoDentroDoRetangulo(r,
          rn.left + rn.width / 2, rn.top + rn.height / 2)
      ? { x: rn.left + rn.width / 2, y: rn.top + rn.height / 2 }
      : { x: r.left + r.width / 2, y: r.top + r.height / 2 };
    if (!pontoDentroDoRetangulo(r, ponto.x, ponto.y))
      ponto = pontoDentroDaLinha(r, ponto.x, ponto.y);
    maoPonto(ponto.x, ponto.y, true);
    if (jeito === 3 && nome && rn) {
      sequenciaDeToque(nome, ponto);
      try { nome.click(); } catch (e) { }
      return true;
    }
    if (jeito === 2) {
      sequenciaDeToque(el, ponto);
      try { el.click(); } catch (e) { }
      return true;
    }
    // Jeito 1: o elemento de verdade sob o ponto conferido, como
    // o dedo dele atingiria. Se ele estiver fora da linha (algo
    // por cima), volta para a própria linha.
    var atingido = null;
    try { atingido = document.elementFromPoint(ponto.x, ponto.y); }
    catch (e) { atingido = null; }
    if (!atingido || (atingido !== el
        && !(el.contains && el.contains(atingido))))
      atingido = el;
    sequenciaDeToque(atingido, ponto);
    return true;
  }

  // Procura com paciência, por evento (2.0.27): acorda no
  // instante em que o WhatsApp desenha, sem polling de 80ms.
  async function procurarComPaciencia(buscar, limiteMs) {
    return esperarCondicao(buscar, limiteMs);
  }

  function contarTextoNaConversa(texto) {
    var main = document.querySelector("#main");
    if (!main) return 0;
    var alvo = texto.replace(/\s+/g, " ").trim();
    var bolhas = main.querySelectorAll(
      '[data-testid="msg-container"], .message-out, .message-in, div[class*="message-out"]');
    var conta = 0;
    for (var i = 0; i < bolhas.length; i++) {
      if (textoDe(bolhas[i]).indexOf(alvo) >= 0) conta++;
    }
    return conta;
  }

  function checarCancelado() {
    if (idsCancelados[idAtual])
      throw new Error("cancelado: a acessibilidade assumiu o envio");
  }

  async function enviar(texto, para) {
    if (!para || para.length > 80)
      throw new Error("passo recusado: destino estranho, não enviei");
    if (!texto.trim()) throw new Error("passo recusado: texto vazio");
    var destino = para;
    var rotuloDestino = destino === "eu-mesmo" ? "você mesmo" : destino;
    await esperar(5); // um comando de cada vez, 5ms de pausa

    // Se a conversa com ele mesmo já estiver aberta e confirmada, usa
    // ela direto: nada de clicar em configurações, menu ou voltar.
    var jaAberta = cabecalhoEuMesmo(destino) && campoMensagem();
    if (jaAberta) progresso("conversa aberta, escrevendo…");
    if (!jaAberta) {
      // 1) a 4) em até três tentativas: espera a lista, acha a
      //    linha dele mesmo, clica no centro dela (ponto conferido
      //    dentro da linha) e confere o cabeçalho. Se abrir outra
      //    conversa, NÃO escreve nada: volta para a lista e clica
      //    no nome certo de novo (2.0.21, print 29/12 00:56).
      var cabConfirmado = false;
      for (var tentativa = 1; tentativa <= 3 && !cabConfirmado;
          tentativa++) {
        if (telaConfiguracoes()) {
          progresso("isso é configurações, voltando para as conversas…");
          sairDasConfiguracoes();
          await esperar(350);
        }
        if (conversaErradaAberta(destino) && !linhasDeConversa().length) {
          progresso("abriu outra conversa; não escrevi nada, "
            + "voltando para clicar no seu nome…");
          voltarParaLista();
          await esperar(350);
        }
        if (whatsAppCarregando())
          progresso("WhatsApp carregando, esperando terminar…");
        var listaOk = await procurarComPaciencia(function () {
          return linhasDeConversa().length ? true : null;
        }, 25000);
        if (!listaOk) {
          if (whatsAppCarregando()) {
            throw new Error("o WhatsApp ficou carregando e não terminou de abrir; não cliquei em ninguém nem enviei");
          }
          throw new Error("a lista de conversas do WhatsApp não abriu (talvez precise entrar de novo); não cliquei em ninguém nem enviei");
        }

        // Carregou as conversas: direto, sem esperar confirmação
        // nenhuma (pedido do Lucas 29/12 01:10: "já terminou de
        // carregar as conversas já vai direto").
        progresso("conversas carregadas, indo direto para a sua…");
        // 2) Acha a conversa com ele mesmo, inclusive
        //    no formato "@lucasdssoa... (você)"; se não estiver na
        //    lista visível, procura na busca e confere o sinal.
        var linha = await procurarComPaciencia(function () { return acharConversaEuMesmo(destino); }, 3000);
        if (!linha) {
          var termos = destino === "eu-mesmo"
            ? ["Você", "(você)"]
            : [destino, destino.split(" ")[0]];
          for (var t = 0; t < termos.length && !linha; t++) {
            var busca = campoBusca();
            if (!busca) break;
            escreverNoCampo(busca, termos[t]);
            linha = await procurarComPaciencia(function () { return acharConversaEuMesmo(destino); }, 2000);
          }
        }
        if (!linha) {
          throw new Error("passo 2 falhou: não encontrei na lista nem na busca a conversa com " + rotuloDestino + ", então não cliquei em ninguém nem enviei");
        }

        // 3) Toca na conversa dele mesmo em escada conferida
        //    (2.0.22): cada jeito espera só 3s pelo campo; se não
        //    abrir, próximo jeito logo, sem ficar parado no mesmo
        //    aviso (vídeo 29/12 01:06, quase um minuto ali).
        progresso("achei a conversa com " + rotuloDestino + ", tocando nela…");
        clicar(linha, 1);
        var campoAbriu = await procurarComPaciencia(function () { return cabecalhoEuMesmo(destino) && campoMensagem() ? true : null; }, 1200);
        if (!campoAbriu && telaConfiguracoes()) {
          progresso("isso é configurações, voltando para as conversas…");
          sairDasConfiguracoes();
          await esperar(350);
          continue;
        }
        if (!campoAbriu) {
          progresso("a conversa não abriu; tocando de novo, "
            + "de outro jeito, no seu nome…");
          linha = await procurarComPaciencia(function () { return acharConversaEuMesmo(destino); }, 2000)
            || linha;
          clicar(linha, 2);
          campoAbriu = await procurarComPaciencia(function () { return cabecalhoEuMesmo(destino) && campoMensagem() ? true : null; }, 1200);
        }
        if (!campoAbriu) {
          progresso("a conversa não abriu; clicando direto "
            + "no seu nome…");
          linha = await procurarComPaciencia(function () { return acharConversaEuMesmo(destino); }, 2000)
            || linha;
          clicar(linha, 3);
          campoAbriu = await procurarComPaciencia(function () { return cabecalhoEuMesmo(destino) && campoMensagem() ? true : null; }, 1500);
        }
        if (!campoAbriu) {
          throw new Error("passo 3 falhou: cliquei na conversa com você mesmo, mas o campo de mensagem não apareceu");
        }

        // 4) Confere o cabeçalho antes de escrever. Cabeçalho de
        //    outra pessoa: volta sem escrever e tenta o nome certo.
        var cabOk = await procurarComPaciencia(function () {
          return cabecalhoEuMesmo(destino) ? true : null;
        }, 3000);
        if (!cabOk && !cabecalhoConversa()) {
          cabOk = await procurarComPaciencia(function () {
            return cabecalhoEuMesmo(destino) ? true : null;
          }, 3000);
        }
        if (cabOk) { cabConfirmado = true; break; }
        if (conversaErradaAberta(destino)) {
          progresso("abriu outra conversa; não escrevi nada, "
            + "voltando para clicar no seu nome…");
          voltarParaLista();
          await esperar(350);
          continue;
        }
        break;
      }
      if (!cabConfirmado) {
        throw new Error("passo 4 falhou: o cabeçalho da conversa aberta não mostrou " + rotuloDestino + ", então não escrevi nem enviei para não mandar para a pessoa errada");
      }
    }

    // 5) Escreve o texto exato, em escada e conferindo. Se já houver
    //    rascunho dele, para sem mexer.
    var campo = campoMensagem();
    if (!campo) {
      throw new Error("passo 5 falhou: campo de mensagem achado? não; "
        + "cabeçalho da conversa certa confirmado? sim; "
        + "texto entrou? não tentei, porque o campo sumiu");
    }
    if (textoDe(campo)) {
      throw new Error("passo 5 falhou: já havia um texto escrito no campo da conversa, então não mexi no seu rascunho nem enviei");
    }
    var antes = contarTextoNaConversa(texto);
    checarCancelado();
    progresso("conversa aberta, escrevendo…");
    mao(campo, false);
    try {
      await escreverComVerificacao(campo, texto);
    } catch (erroEscrita) {
      var metodos = (erroEscrita && erroEscrita.metodos)
        ? erroEscrita.metodos.join(", ")
        : "insertText, beforeinput, colar, texto direto";
      throw new Error("passo 5 falhou: campo de mensagem achado? sim; "
        + "cabeçalho confirmado? sim; texto entrou? não; jeitos "
        + "tentados: " + metodos + "; botão de enviar achado? "
        + (botaoEnviar() ? "sim" : "não (com o campo vazio ele não aparece)")
        + ". Detalhe: " + ((erroEscrita && erroEscrita.message) || erroEscrita));
    }

    // 6) Envia: botão de enviar da página; se ele não aparecer com o
    //    texto já no campo, Enter no campo, conferindo depois.
    checarCancelado();
    progresso("enviando…");
    var botao = await procurarComPaciencia(botaoEnviar, 1500);
    if (botao) mao(botao, true);
    if (botao) {
      clicar(botao, 2, true);
      // 2.0.28: se em 2s o texto continua no campo (teclado
      // aberto travando o toque), fecha o teclado (blur) e
      // envia com Enter; depois clica no botão de novo. Sem
      // ficar 50s em "enviando…" (vídeo 29/12 15:28).
      var saiu1 = await esperarCondicao(function () {
        var c = campoMensagem();
        return (!c || !textoEntrou(c, texto)) ? true : null;
      }, 2000);
      if (!saiu1) {
        var cEnter = campoMensagem();
        if (cEnter) {
          enviarComEnter(cEnter);
          var saiu2 = await esperarCondicao(function () {
            var c2 = campoMensagem();
            return (!c2 || !textoEntrou(c2, texto)) ? true : null;
          }, 2000);
          if (!saiu2) {
            try { cEnter.blur(); } catch (e) { }
            await esperar(250);
            var botao2 = botaoEnviar();
            if (botao2) clicar(botao2, 2, true);
          }
        }
      }
    } else {
      var campoEnter = campoMensagem();
      if (!campoEnter || !textoEntrou(campoEnter, texto)) {
        throw new Error("passo 6 falhou: campo achado? "
          + (campoEnter ? "sim" : "não") + "; texto entrou? não; "
          + "botão de enviar achado? não; não enviei");
      }
      progresso("botão de enviar não apareceu; enviando com Enter…");
      enviarComEnter(campoEnter);
    }

    // 7) Confere na tela por evento (2.0.27): campo vazio e a
    // mensagem na conversa. Pedido dele envia sempre (29/12
    // 00:47): mesmo já havendo mensagem igual, este envio novo
    // conta; a proteção contra duplicar vale só neste pedido.
    var confirmado = await esperarCondicao(function () {
      var campoAgora = campoMensagem();
      var vazio = !campoAgora || !textoDe(campoAgora);
      if (vazio && contarTextoNaConversa(texto) > antes) return true;
      if (vazio && contarTextoNaConversa(texto) >= 1) return true;
      return null;
    }, 9000);
    if (confirmado) return;
    var campoFim = campoMensagem();
    throw new Error("passo 7 falhou: campo achado? "
      + (campoFim ? "sim" : "não") + "; texto ainda no campo? "
      + (campoFim && textoEntrou(campoFim, texto) ? "sim" : "não")
      + "; botão de enviar achado? " + (botaoEnviar() ? "sim" : "não")
      + "; não confirmei a mensagem nova na conversa com você mesmo");
  }

  // Só para o teste automatizado fora do navegador; na página não faz nada.
  try {
    if (typeof module !== "undefined" && module.exports) {
      module.exports = { nomeEhEuMesmo: nomeEhEuMesmo, nomeConfere: nomeConfere, normalizar: normalizar, textoCarregando: textoCarregando, naBarraLateral: naBarraLateral, textoConfiguracoes: textoConfiguracoes, pontoDentroDoRetangulo: pontoDentroDoRetangulo, pontoDentroDaLinha: pontoDentroDaLinha };
    }
  } catch (e) { }
})();
