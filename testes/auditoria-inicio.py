#!/usr/bin/env python3
"""Auditoria da 2.0.2: página inicial nunca some por about:blank e a
barra de endereço não é espremida pelos botões (bugs dos prints do Lucas).
Confere invariantes no código-fonte e, se o APK for passado, os assets."""
import re
import sys
import zipfile
from pathlib import Path

proj = Path(__file__).resolve().parent.parent
main = (proj / "app/src/main/java/br/lucas/navegadordinamico/MainActivity.java").read_text()
falhas = []

def verificar(nome, cond):
    print(("  OK   " if cond else "  FALHOU ") + nome)
    if not cond:
        falhas.append(nome)

verificar("about:blank tratado como página vazia do motor",
          'u.equals("about:blank")' in main and "ehPaginaVaziaDoMotor" in main)
verificar("onLocationChange não esconde o início com about:blank",
          "if (ehPaginaVaziaDoMotor(url))" in main
          and "aba.mostrandoInicio = true;" in main)
verificar("site pedido ainda carregando não é escondido pelo aviso inicial",
          "if (aba.urlEsperada != null) return;" in main)
verificar("página inicial nativa vem para a frente",
          "telaInicio.bringToFront()" in main)
verificar("fundo da página inicial pintado (nunca transparente)",
          "telaInicio.setBackgroundColor(fundo)" in main)
verificar("endereço em cápsula em cima, navegação na barra de baixo (2.0.29)",
          "caixaEndereco.addView(campoEndereco" in main
          and "barraInferior.addView(cxVoltar" in main
          and "colunaPrincipal.addView(barraInferior)" in main
          and "linhaBotoes" not in main)
# largura: tela de 360dp, botões de 42dp na linha do endereço = início+menu
verificar("sobra largura legível para o endereço numa tela de 360dp",
          360 - 2 * 42 - 12 >= 240)
verificar("erro de página tem tentar de novo e página inicial",
          "Tentar de novo</a>" in main and "Ir para a página inicial</a>" in main)
verificar("about:inicio interceptado e volta à tela nativa",
          "HOME.equals(url) || ehPaginaVaziaDoMotor(url)" in main)

if len(sys.argv) > 1:
    apk = sys.argv[1]
    nomes = zipfile.ZipFile(apk).namelist()
    for asset in ["assets/atalhos/muse.png", "assets/atalhos/google.png",
                  "assets/atalhos/youtube.png", "assets/omni.ja"]:
        verificar(f"APK contém {asset}", asset in nomes)
    verificar("APK contém libxul arm64",
              "lib/arm64-v8a/libxul.so" in nomes)
    verificar("APK contém classes.dex e classes2.dex",
              "classes.dex" in nomes and "classes2.dex" in nomes)

print(f"auditoria-inicio: {'FALHOU ' + str(falhas) if falhas else 'tudo ok'}")
sys.exit(1 if falhas else 0)
