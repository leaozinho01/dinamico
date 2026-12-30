#!/usr/bin/env python3
"""Auditoria 2.0.31: preenchimento automatico do Android (Bitwarden)."""
import os, sys
PROJ = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
falhas=[]; total=0
def confere(nome, cond):
    global total; total+=1
    print(("ok  " if cond else "FALHA ")+nome)
    if not cond: falhas.append(nome)
main=open(os.path.join(PROJ,"app/src/main/java/br/lucas/navegadordinamico/MainActivity.java"),encoding="utf-8").read()
confere("sem setAutofillEnabled(false) fixo", "setAutofillEnabled(false)" not in main)
confere("autofill ligado por padrao (pref autofill_android)", 'getBoolean("autofill_android", true)' in main)
confere("vista principal e lateral recebem autofill", main.count("setAutofillEnabled(ligado")>=2)
confere("importantForAutofill YES", main.count("IMPORTANT_FOR_AUTOFILL_YES")>=2)
confere("aba anonima desliga autofill", "ligado && !anonima" in main)
confere("trocar de aba reaplica autofill", main.count("aplicarAutofillAndroid()")>=4)
confere("botao escolher gerenciador do Android", "ACTION_REQUEST_SET_AUTOFILL_SERVICE" in main)
confere("interruptor em Recursos", "Preenchimento automático do Android (Bitwarden" in main)
confere("cofre proprio mantido", "configurarAutofill(runtime)" in main and "mostrarSenhas()" in main)
confere("chave de acesso continua desligada", "security.webauth.webauthn: false" in main and "loginAutofillEnabled(false)" in main)
at=open(os.path.join(PROJ,"app/src/main/java/br/lucas/navegadordinamico/Atualizacao.java"),encoding="utf-8").read()
confere("novidades 2.0.31 escritas", '"2.0.31".equals(versao)' in at)
print("\n%d/%d conferencias passaram"%(total-len(falhas),total))
sys.exit(1 if falhas else 0)
