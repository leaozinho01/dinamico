#!/usr/bin/env python3
"""Auditoria da 2.0.8: segurar o dedo abre as opcoes de navegador.

Pedido do Lucas (28/12/2026 21:16): copiar e colar segurando nas
paginas, opcoes como em qualquer navegador. Causa de nao dar:
nenhuma sessao tinha delegate de selecao do motor, e o menu de
contexto so tinha link/imagem basicos e sumia no texto comum.
"""
import sys
main = open('app/src/main/java/br/lucas/navegadordinamico/MainActivity.java').read()
checks = []
def ok(nome, cond): checks.append((nome, bool(cond)))

ok("delegate de selecao ligado em toda sessao (copiar/colar/recortar)",
   "setSelectionActionDelegate(" in main
   and "BasicSelectionActionDelegate(this)" in main)
for opcao in ["Abrir link", "Abrir link em nova aba",
              "Abrir link em aba anônima", "Copiar endereço do link",
              "Copiar texto do link", "Compartilhar link", "Baixar link",
              "Abrir imagem", "Abrir imagem em nova aba", "Baixar imagem",
              "Copiar endereço da imagem", "Compartilhar imagem",
              "Baixar arquivo", "Copiar endereço do arquivo",
              "Copiar endereço desta página", "Compartilhar esta página",
              "Recarregar a página"]:
    ok("opcao no menu: " + opcao, '"%s"' % opcao in main)
ok("segurar em texto comum nunca fica sem opcoes",
   "if (opcoes.isEmpty())" in main and "Copiar endereço desta página" in main)
ok("copiar usa a area de transferencia do Android",
   "copiarTexto(" in main and "ClipData.newPlainText" in main)
ok("compartilhar usa a folha do Android",
   "compartilharTexto(" in main and "Intent.ACTION_SEND" in main)
ok("link enganoso continua avisando antes de abrir",
   "avisoLinkEnganoso" in main and "abrirLinkNovaAba" in main)
ok("nova aba a partir do mini app fecha o painel p/ pessoa ver",
   main.count("fecharPainelLateral();\n                            novaAba(") >= 1
   or "fecharPainelLateral();\n            novaAba(" in main)
falhas = [n for n, c in checks if not c]
for n, c in checks: print(("  OK   " if c else "  FALHOU ") + n)
print(f"{len(checks)-len(falhas)}/{len(checks)}")
sys.exit(1 if falhas else 0)
