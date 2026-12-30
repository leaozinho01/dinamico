#!/usr/bin/env python3
"""Auditoria da 2.0.8: mini aplicativo com cara de aplicativo.

Print do Lucas (28/12/2026 21:11): painel do WhatsApp com 88% da
largura, faixa da pagina inicial aparecendo atras, conteudo cortado
na esquerda e layout largo de computador espremido. Correcao: painel
em tela cheia deslizando do lado escolhido, largura de celular
(viewport mobile) em todo mini aplicativo e no WhatsApp Web (que
mantem identidade de computador so para o login), modo standalone e
botao voltar saindo da conversa para a lista.
"""
import re, sys
main = open('app/src/main/java/br/lucas/navegadordinamico/MainActivity.java').read()
checks = []
def ok(nome, cond): checks.append((nome, bool(cond)))

ok("painel ocupa a tela inteira (sem faixa atras)",
   "new FrameLayout.LayoutParams(-1, -1);\n            raiz.addView(painelLateral, lp);" in main)
ok("nada de painel com 88% da largura", "0.88" not in main)
ok("painel desliza do lado escolhido",
   "barra_lateral_esquerda" in main and "setTranslationX(" in main
   and "animate().translationX(0f)" in main)
ok("titulo e Fechar bem visiveis no topo",
   'rotulo(nome, 18,' in main and '"✕ Fechar"' in main
   and "topoPainel.setPadding(dp(16), dp(10), dp(10), dp(10))" in main)
ok("mini aplicativo marcado como miniApp", "abaLateral.miniApp = true;" in main)
ok("mini aplicativo com largura de celular",
   re.search(r"larguraDesktop = identidadeDesktop && !whatsapp && !aba\.miniApp", main))
ok("WhatsApp identidade de computador, largura de celular",
   "boolean whatsapp = precisaModoDesktop(aba.url);" in main
   and "VIEWPORT_MODE_MOBILE" in main)
ok("mini aplicativo em modo standalone (cara de aplicativo)",
   "DISPLAY_MODE_STANDALONE" in main and "aba.miniApp" in main)
ok("WhatsApp digitado na aba tambem encaixa",
   re.search(r"precisaModoDesktop\(url\).*?VIEWPORT_MODE_MOBILE", main, re.S))
ok("sessao lateral antiga recebe encaixe e recarrega uma vez",
   "mini_encaixe_208_" in main and "sessao.reload()" in main)
ok("voltar dentro do mini app sai da conversa p/ lista",
   re.search(r"abaMiniAppAberto.*?lateral\.podeVoltar.*?lateral\.sessao\.goBack\(\)", main, re.S))
ok("fechar painel mantem sessao e login",
   "miniAppAberto = \"\";" in main and "sessao.close()" not in main.split("fecharPainelLateral")[1].split("}")[0])
ok("versao 2.0.22 no codigo de reserva", 'return "2.0.22";' in main and "return 29;" in main)
falhas = [n for n, c in checks if not c]
for n, c in checks: print(("  OK   " if c else "  FALHOU ") + n)
print(f"{len(checks)-len(falhas)}/{len(checks)}")
sys.exit(1 if falhas else 0)
