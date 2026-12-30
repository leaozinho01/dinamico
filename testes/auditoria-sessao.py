#!/usr/bin/env python3
"""Auditoria da 2.0.7: sessão do motor nunca reutilizada aberta.

Erro do Lucas (28/12/2026 20:57, WhatsApp Web): AssertionError
"Must use an unopened GeckoSession instance". Causa: novaSessao()
abria a sessão na criação e onNewSession/onNewTab entregavam essa
sessão já aberta para o motor, que exige sessão fechada.
"""
import re, sys
main = open('app/src/main/java/br/lucas/navegadordinamico/MainActivity.java').read()
erro = open('app/src/main/java/br/lucas/navegadordinamico/RegistroErro.java').read()
checks = []
def ok(nome, cond): checks.append((nome, bool(cond)))

ok("novaSessao aceita abrir/fechada", "novaSessao(final Aba aba, boolean abrir)" in main)
ok("sessão só abre quando pedido", "if (abrir) sessao.open(runtime());" in main)
ok("onNewSession entrega aba do motor (fechada)",
   re.search(r"onNewSession.*?novaAbaParaMotor\(uri, aba\.anonima\)", main, re.S))
ok("onNewTab de extensão entrega aba do motor (fechada)",
   re.search(r"onNewTab.*?novaAbaParaMotor\(detalhes\.url, false\)", main, re.S))
ok("novaAbaParaMotor cria sessão fechada", "aba.sessao = novaSessao(aba, false);" in main)
ok("nenhum retorno de sessão aberta ao motor",
   "novaAba(uri, true" not in main and "novaAba(detalhes.url" not in main)
ok("selecionarAba espera sessão abrir", "selecionarQuandoAbrir(aba, 0);" in main)
ok("vista principal não recebe mesma sessão de novo",
   "geckoView.getSession() != aba.sessao" in main)
ok("barra lateral não recebe mesma sessão de novo",
   "vistaLateral.getSession() != sessao" in main)
ok("sessão lateral fechada é recriada, nunca reutilizada",
   "sessao != null && !sessao.isOpen()" in main)
ok("fecharAba só fecha sessão aberta",
   "aba.sessao != null && aba.sessao.isOpen()) aba.sessao.close()" in main)
ok("WhatsApp Web com identidade de computador",
   'contains("web.whatsapp.com")' in main and "precisaModoDesktop(aba.url)" in main)
ok("WhatsApp digitado na aba atual também vira desktop",
   "precisaModoDesktop(url)" in main)
ok("erro do motor reconhecido", "erroDoMotor" in erro and "org.mozilla.geckoview" in erro)
ok("guarda segura erro do motor sem fechar",
   re.search(r"if \(erroDoMotor\(erro\)\).*?continue;", erro, re.S))
ok("aviso em português com tentar de novo",
   "A página tropeçou" in main and "Tentar de novo" in main)
aceites = re.findall(r"\.accept\(", main)
ok("todo GeckoResult.accept tem tratamento de erro (%d pontos)" % len(aceites),
   main.count("erro ->") >= len(aceites))
ok("mini app abre direto, sem compartilhar nem outro aplicativo",
   "whatsapp://" in main and "web.whatsapp.com" in main
   and 'minuscula.startsWith("tel:")' in main)
ok("compartilhar só no menu, nunca caminho principal do mini app",
   main.count("compartilharPagina()") <= 3)
falhas = [n for n, c in checks if not c]
for n, c in checks: print(("  OK   " if c else "  FALHOU ") + n)
print(f"{len(checks)-len(falhas)}/{len(checks)}")
sys.exit(1 if falhas else 0)
