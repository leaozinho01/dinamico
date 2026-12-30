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
  var videoAtual = null;
  var volumeGuardado = null;
  var ultimaLegenda = "";
  var porta = null;
  var contextoAudio = null;
  var fonteAudio = null;
  var processador = null;
  var avisouSemLegenda = false;
  var avisouProtegido = false;
  var amostrasSilencio = 0;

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
      if (cmd.comando === "ligar") ligar();
      else if (cmd.comando === "desligar") desligar();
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
      var area = r.width * r.height;
      if (area > melhorArea) { melhorArea = area; melhor = videos[i]; }
    }
    return melhor;
  }

  function avisarVideo() {
    var v = maiorVideo();
    enviar({ tipo: "video", temVideo: !!v, tocando: !!(v && !v.paused) });
  }
  setInterval(avisarVideo, 3000);
  document.addEventListener("play", function () { avisarVideo(); if (ligado) preparar(); }, true);
  document.addEventListener("pause", function () {
    enviar({ tipo: "pausou" });
  }, true);

  function ligar() {
    ligado = true;
    ultimaLegenda = "";
    avisouSemLegenda = false;
    avisouProtegido = false;
    preparar();
  }
  function desligar() {
    ligado = false;
    restaurarVolume();
    pararCaptura();
  }

  function preparar() {
    var v = maiorVideo();
    if (!v) return;
    videoAtual = v;
    if (volumeGuardado === null) volumeGuardado = v.volume;
    v.volume = Math.max(0, Math.min(1, volumeGuardado * volumeOriginal));
    var temLegenda = prepararLegendas(v);
    if (!temLegenda) {
      if (reconhecerAudio) iniciarCaptura(v);
      else if (!avisouSemLegenda) {
        avisouSemLegenda = true;
        enviar({ tipo: "semLegenda" });
      }
    }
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
    // YouTube: a legenda aparece desenhada na tela.
    if (location.hostname.indexOf("youtube.") >= 0) {
      achou = true;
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
    observadorYt.observe(document.body, { childList: true, subtree: true, characterData: true });
  }

  function mandarFala(texto, idioma) {
    texto = (texto || "").replace(/\s+/g, " ").trim();
    if (!texto || texto === ultimaLegenda) return;
    ultimaLegenda = texto;
    enviar({ tipo: "fala", texto: texto, idioma: idioma || "en" });
  }

  // Sem legenda: captura o som do próprio vídeo para reconhecer no aparelho.
  function iniciarCaptura(v) {
    if (contextoAudio) return;
    try {
      contextoAudio = new (window.AudioContext || window.webkitAudioContext)();
      fonteAudio = contextoAudio.createMediaElementSource(v);
      processador = contextoAudio.createScriptProcessor(4096, 1, 1);
      var ganho = contextoAudio.createGain();
      ganho.gain.value = volumeOriginal;
      fonteAudio.connect(processador);
      fonteAudio.connect(ganho);
      ganho.connect(contextoAudio.destination);
      processador.connect(contextoAudio.destination);
      var taxa = contextoAudio.sampleRate;
      processador.onaudioprocess = function (ev) {
        if (!ligado || !videoAtual || videoAtual.paused) return;
        var entrada = ev.inputBuffer.getChannelData(0);
        var soma = 0;
        for (var i = 0; i < entrada.length; i++) soma += Math.abs(entrada[i]);
        var media = soma / entrada.length;
        if (media < 0.0005) {
          amostrasSilencio++;
          // Vídeo tocando mas som mudo na captura: site protege o áudio.
          if (amostrasSilencio > 60 && !avisouProtegido) {
            avisouProtegido = true;
            enviar({ tipo: "audioProtegido" });
          }
          return;
        }
        amostrasSilencio = 0;
        enviar({ tipo: "audio", pcm: paraPcm16k(entrada, taxa) });
      };
    } catch (e) {
      if (!avisouProtegido) {
        avisouProtegido = true;
        enviar({ tipo: "audioProtegido" });
      }
    }
  }
  function pararCaptura() {
    try { if (processador) processador.disconnect(); } catch (e) {}
    try { if (fonteAudio) fonteAudio.disconnect(); } catch (e) {}
    try { if (contextoAudio) contextoAudio.close(); } catch (e) {}
    processador = null; fonteAudio = null; contextoAudio = null;
  }
  function paraPcm16k(entrada, taxa) {
    var passo = taxa / 16000;
    var saida = new Int16Array(Math.floor(entrada.length / passo));
    for (var i = 0; i < saida.length; i++) {
      var amostra = entrada[Math.floor(i * passo)];
      amostra = Math.max(-1, Math.min(1, amostra));
      saida[i] = amostra * 32767;
    }
    var bytes = new Uint8Array(saida.buffer);
    var binario = "";
    for (var j = 0; j < bytes.length; j += 8192)
      binario += String.fromCharCode.apply(null, bytes.subarray(j, j + 8192));
    return btoa(binario);
  }
})();
