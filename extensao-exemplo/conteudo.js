// Content script da extensão de exemplo: roda dentro das páginas.
(function () {
  if (document.getElementById('aviso-extensao-exemplo')) return;
  var aviso = document.createElement('div');
  aviso.id = 'aviso-extensao-exemplo';
  aviso.textContent = '🧩 Extensão de exemplo funcionando nesta página!';
  document.body.appendChild(aviso);

  // Conta quantas páginas foram visitadas com a extensão ligada.
  chrome.storage.local.get({ visitas: 0, cor: '#1B4FBC' }, function (dados) {
    var visitas = (dados.visitas || 0) + 1;
    chrome.storage.local.set({ visitas: visitas });
    aviso.style.background = dados.cor || '#1B4FBC';
    aviso.textContent = '🧩 Extensão de exemplo funcionando! Páginas visitadas: ' + visitas;
  });

  // Recebe ordens da janelinha (popup): trocar a cor do aviso.
  chrome.runtime.onMessage.addListener(function (mensagem, remetente, responder) {
    if (mensagem && mensagem.tipo === 'mudar-cor') {
      aviso.style.background = mensagem.cor;
      chrome.storage.local.set({ cor: mensagem.cor });
      responder({ ok: true, cor: mensagem.cor });
      return true;
    }
    if (mensagem && mensagem.tipo === 'onde-estou') {
      responder({ titulo: document.title, endereco: location.href });
      return true;
    }
  });
})();
