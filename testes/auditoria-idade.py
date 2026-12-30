#!/usr/bin/env python3
"""Auditoria da 2.0.10: verificacao de idade com dia, mes e ano
separados. O Lucas (18/01/1997) era recusado pela tela antiga, que
dependia de barra no formato DD/MM/AAAA num campo so."""
import os, sys

PROJ = os.path.expanduser("~/workspace/navegador-dinamico")
BASE = os.path.join(PROJ, "app/src/main/java/br/lucas/navegadordinamico")
main = open(os.path.join(BASE, "MainActivity.java"), encoding="utf-8").read()
idade = open(os.path.join(BASE, "VerificacaoIdade.java"), encoding="utf-8").read()

passaram = falharam = 0
def ok(nome, condicao):
    global passaram, falharam
    if condicao:
        passaram += 1; print("  OK  ", nome)
    else:
        falharam += 1; print("  FALHOU", nome)

ok("tres campos separados dia/mes/ano",
   'campoNumero("Dia", 2)' in main and 'campoNumero("Mês", 2)' in main
   and 'campoNumero("Ano", 4)' in main)
ok("exemplo claro na tela", "dia 18, mês 01 e ano 1997" in main)
ok("sem depender de barra no formato", 'split("/")' not in main)
ok("conferencia com motivos proprios",
   "conferirData" in idade and "DATA_FUTURA" in idade
   and "DATA_MENOR" in idade and "DATA_INVALIDA" in idade)
ok("mensagem de data futura clara", "não pode ser no futuro" in main)
ok("mensagem de menor clara", "ainda não completou 18 anos" in main)
ok("botao corrigir a data", "Corrigir a data" in main)
ok("data de nascimento nao guardada",
   "não fica guardada" in main and "nascimento" not in
   "".join(l for l in main.splitlines() if "put" in l and "prefs" in l))
ok("so resultado verificado com data guardado",
   'putBoolean("maior_idade_verificado", true)' in main
   and 'putLong("maior_idade_verificado_em"' in main)
ok("biometria do Android depois da data", "pedirDesbloqueio" in main)
ok("validade de 30 dias oferecida", '{"30", "Por 30 dias"}' in main)
ok("versao 2.0.22 no codigo de reserva",
   'return "2.0.22";' in main and "return 29;" in main)

priv = open(os.path.join(BASE, "Privacidade.java"), encoding="utf-8").read()
ok("LGPD com numero na privacidade", "13.709/2018" in priv)
ok("Lei Felca/ECA Digital com numero e vigencia",
   "15.211/2025" in priv and "17 de março de 2026" in priv)
ok("ANPD nome certo e papel", "Agência Nacional de" in priv and "fiscaliza" in priv)
ok("sem autodeclaracao", "autodeclaração" in priv)
ok("leis tambem na tela de idade",
   "Lei Felca" in main and "13.709/2018" in main and "ANPD" in main)
ok("sem prometer conformidade total",
   "conformidade" not in priv.lower() or "sem prometer" in priv)

ok("verificacao em camadas ANPD",
   "Verificação em camadas, como pede a ANPD" in main
   and "1ª camada" in main and "2ª camada" in main and "3ª camada" in main)
ok("CPF/RG digitado equivale a autodeclaracao",
   "equivale a autodeclaração" in main
   and "não prova que quem digitou é o titular" in main)
ok("documento eliminado imediato e irreversivel citado",
   "eliminada de modo imediato e irreversível" in main)
ok("nunca pede CPF RG documento selfie cartao",
   "nunca pede nem guarda CPF, RG, foto de documento, selfie ou cartão" in main)
ok("botao oficial gov.br sem ler senha CPF documento",
   'abrirLinkDeFora("https://www.gov.br/")' in main
   and "não lê sua senha, seu CPF nem documento" in main)
ok("sinal oficial de idade honesto indisponivel",
   "ainda não está disponível neste aparelho" in main)

ok("guia ANPD afericao citado com datas",
   "Guia Orientativo sobre Mecanismos de Aferição de Idade" in main
   and "17 de março de 2027" in main and "18 de março de 2027" in main)
ok("decreto 12880 artigos citados",
   "Decreto nº 12.880/2026" in main and "art. 24, §3º" in main
   and "art. 25, §1º" in main)
ok("gov.br prata ouro CIN pelo nome",
   "Conta gov.br Prata e Ouro" in main and "Carteira de Identidade Nacional (CIN)" in main
   and "Justiça Eleitoral" in main and "ICP-Brasil" in main)
ok("sem API oficial inventada do gov.br",
   "Não existe API oficial aberta do gov.br" in main)
ok("Play Age Signals honesto fora da loja",
   "Google Play Age Signals" in main and "instalado por arquivo" in main)
ok("credencial verificavel desenho preferencial",
   "Credencial verificável com divulgação seletiva" in main
   and "prova de conhecimento zero" in main)
ok("opcao permanente oferecida",
   '{"-1", "Permanente (até você desligar)"}' in main)
ok("permanente so depois de verificacao completa",
   "O Permanente só passa a valer depois da verificação completa" in main)
ok("permanente mostra desde quando e metodo",
   "Permanente ligado desde" in main and "maior_idade_metodo" in main)
ok("revogar com biometria na mesma tela",
   "Voltar a bloquear agora" in main and "pedirDesbloqueio" in main)

print(f"{passaram}/{passaram + falharam}")
sys.exit(1 if falharam else 0)
