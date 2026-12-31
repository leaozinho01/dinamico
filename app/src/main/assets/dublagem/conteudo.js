// Dublagem do Dinâmico — parte que roda na página.
// Lê a legenda do vídeo (faixa de texto ou legenda do YouTube),
// abaixa o som original e manda cada fala para o aplicativo traduzir
// e falar em português. Sem legenda, se o aplicativo tiver o
// reconhecedor baixado, captura o som do próprio vídeo e manda o
// áudio para reconhecer no aparelho. Nada disso acontece sem a
// pessoa ligar a dublagem no botão do navegador.
(function () {
  "use strict";
  // Página de login sensível: nenhuma injeção nossa, nem para dublar.
  var host = (location.hostname || "").toLowerCase();
  var sensiveis = ["accounts.google.com", "accounts.youtube.com",
    "login.microsoftonline.com", "login.live.com",
    "appleid.apple.com", "idmsa.apple.com"];
  for (var i = 0; i < sensiveis.length; i++) {
    if (host === sensiveis[i] || host.endsWith("." + sensiveis[i])) return;
  }
  var ligado = false;
  var volumeOriginal = 0.15;
  var reconhecerAudio = false;
  var capturaAtiva = false;
  var videoAtual = null;
  var volumeGuardado = null;
  var ultimaLegenda = "";
  var porta = null;
  var avisouSemLegenda = false;
  var ultimoEstadoVideo = "";
  var ultimoPreparado = null;
  var ccClicadoPara = null;

  function enviar(msg) {
    try {
      if (porta) porta.postMessage(msg);
      else browser.runtime.sendNativeMessage("navegadordinamico", msg);
    } catch (e) { /* página sem permissão: ignora */ }
  }

  try {
    porta = browser.runtime.connectNative("navegadordinamico");
    porta.onMessage.addListener(function (cmd) {
      if (!cmd) return;
      if (typeof cmd.volumeOriginal === "number") volumeOriginal = cmd.volumeOriginal;
      reconhecerAudio = !!cmd.reconhecerAudio;
      capturaAtiva = !!cmd.capturaAtiva;
      if (cmd.comando === "ligar") ligar();
      else if (cmd.comando === "desligar") desligar();
      else if (cmd.comando === "abaixarOriginal") abaixarOriginal();
      else if (cmd.comando === "restaurarOriginal") restaurarOriginal();
      else if (cmd.comando === "pausarPortugues") {
        // Vídeo já em português: som original de volta, sem dublar.
        restaurarVolume();
      }
    });
  } catch (e) { porta = null; }

  function maiorVideo() {
    var videos = document.querySelectorAll("video");
    var melhor = null, melhorArea = 0;
    for (var i = 0; i < videos.length; i++) {
      var r = videos[i].getBoundingClientRect();
      var area = r.width * r.height * (videos[i].paused ? 1 : 4);
      if (area > melhorArea) { melhorArea = area; melhor = videos[i]; }
    }
    return melhor;
  }

  function avisarVideo() {
    var v = maiorVideo();
    var estado = (!!v) + "|" + !!(v && !v.paused);
    if (estado === ultimoEstadoVideo) return;
    ultimoEstadoVideo = estado;
    enviar({ tipo: "video", temVideo: !!v, tocando: !!(v && !v.paused) });
  }
  // 2.0.35: leve de propósito. Antes avisava a cada 3 s em todos
  // os quadros de todos os sites e repreparava sem parar; agora só
  // avisa quando muda e só reprepara se o vídeo trocar.
  setInterval(function () {
    avisarVideo();
    if (ligado && maiorVideo() !== ultimoPreparado) preparar();
  }, 5000);
  document.addEventListener("play", function () { avisarVideo(); if (ligado) preparar(); }, true);
  document.addEventListener("pause", function (ev) {
    // Só a pausa do vídeo principal para a dublagem; pausa de
    // anúncio ou de outro quadro não corta a fala.
    if (!videoAtual || ev.target === videoAtual) enviar({ tipo: "pausou" });
  }, true);

  function ligar() {
    ligado = true;
    ultimaLegenda = "";
    avisouSemLegenda = false;
    ultimoPreparado = null;
    // 2.0.38: reavisa o vídeo tocando. Sem isto, vídeo que já
    // estava tocando antes de ligar não gerava aviso novo (o
    // estado era igual ao anterior) e a escuta nunca começava.
    ultimoEstadoVideo = "";
    avisarVideo();
    preparar();
  }
  function desligar() {
    ligado = false;
    restaurarOriginal();
    restaurarVolume();
  }

  function preparar() {
    var v = maiorVideo();
    if (!v) return;
    videoAtual = v;
    var temLegenda = prepararLegendas(v);
    enviar({ tipo: "legenda", temLegenda: temLegenda });
    // Só abaixa o som original quando a fonte é a legenda. Quando
    // quem ouve é a captura do som, abaixar antes deixava a fala
    // fraca demais para reconhecer (era o defeito principal); o
    // abaixar durante a fala dublada é feito pelo Android.
    if (temLegenda) {
      if (volumeGuardado === null) volumeGuardado = v.volume;
      v.volume = Math.max(0, Math.min(1, volumeGuardado * volumeOriginal));
    } else {
      restaurarVolume();
    }
    ultimoPreparado = v;
    if (!temLegenda && !capturaAtiva && !avisouSemLegenda) {
      avisouSemLegenda = true;
      enviar({ tipo: "semLegenda" });
    }
  }
  // 2.0.39: ducking de verdade enquanto a voz dublada fala, mesmo
  // sem legenda. Antes só o foco de áudio do Android tentava
  // abaixar e o motor ignorava: o original ficava alto e a
  // dublagem sumia no meio (reclamação do Lucas 30/12 21:25).
  var volumeAntesDuck = null;
  function abaixarOriginal() {
    var v = maiorVideo() || videoAtual;
    if (!v) return;
    if (volumeAntesDuck === null) volumeAntesDuck = v.volume;
    v.volume = Math.max(0, Math.min(1,
      volumeAntesDuck * volumeOriginal));
  }
  function restaurarOriginal() {
    var v = maiorVideo() || videoAtual;
    if (v && volumeAntesDuck !== null) v.volume = volumeAntesDuck;
    volumeAntesDuck = null;
  }
  function restaurarVolume() {
    if (videoAtual && volumeGuardado !== null) videoAtual.volume = volumeGuardado;
    volumeGuardado = null;
  }

  function prepararLegendas(v) {
    var achou = false;
    try {
      var faixas = v.textTracks;
      for (var i = 0; i < faixas.length; i++) {
        var faixa = faixas[i];
        if (faixa.kind !== "subtitles" && faixa.kind !== "captions") continue;
        achou = true;
        if (faixa.mode === "disabled") faixa.mode = "hidden";
        if (faixa.__dinamicoDublagem) continue;
        faixa.__dinamicoDublagem = true;
        (function (f) {
          f.addEventListener("cuechange", function () {
            if (!ligado || !f.activeCues || f.activeCues.length === 0) return;
            var texto = "";
            for (var j = 0; j < f.activeCues.length; j++)
              texto += " " + (f.activeCues[j].text || "");
            mandarFala(texto, f.language || "en");
          });
        })(faixa);
      }
    } catch (e) { /* sem faixa de texto */ }
    // YouTube: a legenda aparece desenhada na tela. Só conta como
    // legenda se o botão CC existe, está disponível e ligado;
    // vídeo sem legenda nenhuma não pode fingir que tem.
    if (location.hostname.indexOf("youtube.") >= 0) {
      try {
        var botaoCc = document.querySelector(".ytp-subtitles-button");
        if (botaoCc && !botaoCc.disabled
            && botaoCc.getAttribute("aria-disabled") !== "true") {
          if (botaoCc.getAttribute("aria-pressed") === "false"
              && ccClicadoPara !== v) {
            ccClicadoPara = v;
            botaoCc.click();
          }
          achou = botaoCc.getAttribute("aria-pressed") === "true"
            || document.querySelectorAll(".ytp-caption-segment").length > 0;
        }
      } catch (e) { /* sem botao de legenda */ }
      observarLegendaYoutube();
    }
    return achou;
  }

  var observadorYt = null;
  function observarLegendaYoutube() {
    if (observadorYt) return;
    observadorYt = new MutationObserver(function () {
      if (!ligado) return;
      var partes = document.querySelectorAll(".ytp-caption-segment");
      if (!partes.length) return;
      var texto = "";
      for (var i = 0; i < partes.length; i++) texto += " " + partes[i].textContent;
      mandarFala(texto, "en");
    });
    var alvo = document.querySelector(".ytp-caption-window-container")
      || document.body;
    observadorYt.observe(alvo, { childList: true, subtree: true, characterData: true });
  }

  var falaPendente = "";
  var idiomaPendente = "en";
  var relogioFala = null;
  function mandarFala(texto, idioma) {
    texto = (texto || "").replace(/\s+/g, " ").trim();
    if (!texto || texto === ultimaLegenda) return;
    // A legenda do YouTube cresce palavra por palavra: espera ela
    // firmar (650 ms) para mandar a frase inteira, em vez de
    // picotar a dublagem a cada palavra nova.
    falaPendente = texto;
    idiomaPendente = idioma || "en";
    if (relogioFala) clearTimeout(relogioFala);
    relogioFala = setTimeout(function () {
      relogioFala = null;
      if (!ligado || !falaPendente || falaPendente === ultimaLegenda) return;
      ultimaLegenda = falaPendente;
      enviar({ tipo: "fala", texto: falaPendente, idioma: idiomaPendente });
      falaPendente = "";
    }, 650);
  }

})();
// 2.0.41: o XVideos borra título/etiquetas por conta própria
// (print do Lucas 30/12 22:20, resto do texto nítido). Não é
// filtro nosso; aqui a gente desfaz o blur do site só nele.
(function () {
  try {
    if (location.hostname.indexOf("xvideos.") < 0) return;
    var estilo = document.createElement("style");
    estilo.textContent = "*{filter:none!important;-webkit-filter:none!important}"
      + ".blur,.blurred,[class*=blur]{filter:none!important;text-shadow:none!important}";
    (document.head || document.documentElement).appendChild(estilo);
  } catch (e) { /* sem estilo: página como o site mandou */ }
})();
