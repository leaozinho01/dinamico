#!/usr/bin/env python3
"""Auditoria da 2.0.11: página visível não morre por falta de memória.

Print do Lucas 28/12/2026 22:18: comando da Angel abriu o WhatsApp no
mini aplicativo e a página fechou sozinha de novo. Causas no código:
mini aplicativo nunca desativado ao fechar o painel, aba de trás com
PRIORITY_HIGH e WhatsApp visível com prioridade comum, todas as abas
restauradas carregando juntas, recuperação imediata sem aliviar a
memória (segunda queda em menos de um minuto = diálogo).
"""
import re, sys
main = open('app/src/main/java/br/lucas/navegadordinamico/MainActivity.java').read()
checks = []
def ok(nome, cond): checks.append((nome, bool(cond)))

ok("gerenciador de prioridades existe", "private void aplicarPrioridades()" in main)
ok("visível é o mini aplicativo com painel aberto",
   re.search(r"painelLateral\.getVisibility\(\) == View\.VISIBLE\s*\n?\s*&& abaMiniAppAberto != null\) \? abaMiniAppAberto : abaAtual", main))
ok("só visível ativo e prioridade máxima",
   "a.sessao.setActive(visivel || midia)" in main
   and "GeckoSession.PRIORITY_HIGH" in main
   and "GeckoSession.PRIORITY_DEFAULT" in main)
ok("fechar painel desativa mini aplicativo",
   re.search(r"private void fecharPainelLateral\(\).*?aplicarPrioridades\(\);\s*\n    \}", main, re.S))
ok("abrir mini aplicativo aplica prioridades",
   re.search(r"miniAppAberto = nome;\s*\n        aplicarPrioridades\(\);", main))
ok("selecionar aba aplica prioridades", main.count("aplicarPrioridades();") >= 5)
ok("teto de mini aplicativos vivos", "sessoesLateral.size() >= 2" in main)
ok("abas restauradas de trás não carregam juntas",
   "novaAba(url, !alguma, false, alguma)" in main
   and "carregamentoPendente = true" in main)
ok("aba pendente carrega ao selecionar",
   re.search(r"if \(aba\.carregamentoPendente\) \{\s*\n\s*aba\.carregamentoPendente = false;\s*\n\s*carregarNaAba\(aba, aba\.url\);", main))
ok("onKill e onCrash separados, sessão marcada morta",
   "paginaMorreu(aba, true)" in main and "paginaMorreu(aba, false)" in main
   and "aba.morta = true" in main)
ok("página de trás morta não recarrega na hora",
   "if (!abaVisivel(aba)) return;" in main)
ok("primeira queda alivia memória e espera antes de recriar",
   re.search(r"aliviarMemoria\(aba\);.*?postDelayed.*?recuperarAba\(aba\)", main, re.S))
ok("aliviar fecha mini aplicativos de trás",
   "private void aliviarMemoria(Aba preservar)" in main)
ok("onTrimMemory protege a visível",
   "onTrimMemory" in main and "TRIM_MEMORY_RUNNING_LOW" in main)
ok("mini aplicativo morto recria ao abrir, nunca reutiliza",
   "abaExistente.morta" in main and "recuperarAba(abaExistente)" in main)
ok("aba morta recria ao selecionar",
   "if (aba.morta) { recuperarAba(aba); }" in main)
ok("contador de quedas zera após carregar de verdade",
   "if (sucesso) { aba.crashesSeguidos = 0; aba.morta = false; }" in main)
ok("diálogo explica memória e botão recria aliviando",
   "ficou sem memória" in main
   and re.search(r"Tentar de novo.*?aliviarMemoria\(aba\);\s*\n\s*recuperarAba\(aba\);", main, re.S))
ok("comando da Angel colar continua abrindo mini aplicativo",
   'abrirMiniAppPorNomeOuUrl(comando.nome, comando.url)' in main
   and "Texto pronto" in main)
falhas = [n for n, c in checks if not c]
for n, c in checks: print(("  OK   " if c else "  FALHOU ") + n)
print(f"{len(checks)-len(falhas)}/{len(checks)}")
sys.exit(1 if falhas else 0)
