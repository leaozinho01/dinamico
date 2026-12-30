chrome.storage.local.get({ visitas: 0 }, function (dados) {
  document.getElementById('visitas').textContent =
    'Páginas visitadas com esta extensão: ' + (dados.visitas || 0);
});

function mudarCor(cor) {
  chrome.tabs.query({ active: true, currentWindow: true }, function () {
    chrome.tabs.sendMessage(1, { tipo: 'mudar-cor', cor: cor }, function (resposta) {
      document.getElementById('resultado').textContent = resposta && resposta.ok
        ? 'Pronto! O aviso da página mudou de cor.'
        : 'Não consegui falar com a página. Abra um site primeiro e tente de novo.';
    });
  });
}

document.getElementById('azul').addEventListener('click', function () { mudarCor('#1B4FBC'); });
document.getElementById('laranja').addEventListener('click', function () { mudarCor('#FF8A00'); });
document.getElementById('verde').addEventListener('click', function () { mudarCor('#1E9E50'); });
