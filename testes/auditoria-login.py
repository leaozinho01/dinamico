#!/usr/bin/env python3
"""Auditoria do caminho do vídeo do Lucas (2.0.2 -> 2.0.3):
YouTube -> Você -> Fazer login -> accounts.google.com carregava e o
aplicativo fechava sozinho ~2 segundos depois, sem toque.

Confere, no código e nos manifestos, que todos os gatilhos automáticos
desse momento foram removidos ou protegidos.
"""
import json
import os
import sys

PROJ = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
falhas = []
total = 0


def confere(nome, condicao):
    global total
    total += 1
    print(("ok  " if condicao else "FALHA ") + nome)
    if not condicao:
        falhas.append(nome)


def le(rel):
    with open(os.path.join(PROJ, rel), encoding="utf-8") as f:
        return f.read()


manifesto = le("app/src/main/AndroidManifest.xml")
confere("SEM permissão CREDENTIAL_MANAGER_SET_ORIGIN (chave de acesso desligada)",
        "android.permission.CREDENTIAL_MANAGER_SET_ORIGIN" not in manifesto)
confere("SEM permissão CREDENTIAL_MANAGER_QUERY_CANDIDATE_CREDENTIALS",
        "android.permission.CREDENTIAL_MANAGER_QUERY_CANDIDATE_CREDENTIALS" not in manifesto)
confere("tela de erro declarada (ErroActivity)", ".ErroActivity" in manifesto)

main = le("app/src/main/java/br/lucas/navegadordinamico/MainActivity.java")
confere("SEM ActivityDelegate da chave de acesso (nada dispara o FIDO)",
        "setActivityDelegate" not in main)
confere("WebAuthn desligado no motor antes de qualquer página (config YAML)",
        "security.webauth.webauthn: false" in main
        and "configFilePath" in main
        and "escreverConfigMotorSemChaveAcesso" in main)
confere("preferências do WebAuthn gravadas também no perfil",
        "desligarChaveAcessoNoMotor" in main and "setGeckoPref" in main)
confere("autofill de login do motor desligado",
        "loginAutofillEnabled(false)" in main)
confere("aviso de erro antigo claro e uma vez só",
        "Aviso do erro da vez anterior" in main
        and "NÃO é um erro novo" in main)
confere("autofill do Android desligado na vista principal e lateral",
        main.count("setAutofillEnabled(false)") >= 2)
confere("cofre protegido: onLoginFetch com try/catch e validação",
        "Nunca deixar exceção escapar daqui" in main)
confere("prompts de login com guarda de nulo",
        "pedido.options == null" in main)
confere("GeckoResult completado com segurança (sem fechar por corrida)",
        "completarSeguro" in main and ".complete(" not in main.replace(
            "resultado.complete(valor)", "").replace(
            "pendente.complete(dados)", ""))
confere("onKill tratado igual ao onCrash (página morta não some calada)",
        "public void onKill" in main)
confere("rede de segurança instalada na abertura",
        "RegistroErro.instalar(this)" in main)
confere("versão de reserva 2.0.22/código 29",
        'return "2.0.22"' in main and "return 29" in main)
registro = le("app/src/main/java/br/lucas/navegadordinamico/RegistroErro.java")
confere("guarda do laço principal contra erro do Play Services/FIDO",
        "protegerLacoPrincipal" in main and "erroDeBibliotecaTerceiros" in registro
        and "LinkageError" in registro and "Looper.loop()" in registro)

dub = json.loads(le("app/src/main/assets/dublagem/manifest.json"))
script = dub["content_scripts"][0]
excluidos = " ".join(script.get("exclude_matches", []))
for host in ["accounts.google.com", "accounts.youtube.com",
             "login.microsoftonline.com", "login.live.com",
             "appleid.apple.com", "idmsa.apple.com"]:
    confere("dublagem fora de " + host, host in excluidos)
confere("dublagem só no quadro principal", script.get("all_frames") is False)

conteudo = le("app/src/main/assets/dublagem/conteudo.js")
confere("conteudo.js sai cedo em página de login sensível",
        "accounts.google.com" in conteudo and "return;" in conteudo.split(
            "connectNative")[0])

atualizacao = le("app/src/main/java/br/lucas/navegadordinamico/Atualizacao.java")
confere("novidades da 2.0.10 escritas", '"2.0.10".equals(versao)' in atualizacao)

protecao = le("app/src/main/java/br/lucas/navegadordinamico/ProtecaoGolpes.java")
confere("domínio oficial com final de país reconhecido (google.com.br)",
        "ehDominioOficial" in protecao and "google.com.br" in protecao
        and "MARCAS_COM_PAIS" in protecao)
confere("parâmetros de sessão fora da conferência de golpe",
        "semParametros" in protecao)
confere("diálogo de golpe mostra endereço curto, não o inteiro",
        "enderecoCurto(url)" in main and "rotulo(url," not in main)
confere("outros diálogos com endereço curto",
        main.count("enderecoCurto(") >= 3)

mesclado = os.path.join(PROJ, "build-2022", "AndroidManifest.xml")
if os.path.exists(mesclado):
    texto = open(mesclado, encoding="utf-8").read()
    confere("manifesto mesclado sem marcador ${...} sobrando", "${" not in texto)
    confere("manifesto mesclado SEM permissões da chave de acesso",
            "CREDENTIAL_MANAGER_SET_ORIGIN" not in texto
            and "CREDENTIAL_MANAGER_QUERY_CANDIDATE_CREDENTIALS" not in texto)
    confere("manifesto mesclado versão 2.0.22 código 29",
            'android:versionName="2.0.22"' in texto and 'android:versionCode="29"' in texto)
else:
    print("--  manifesto mesclado ainda não gerado (rode build-2022.sh)")

print("\n%d/%d conferências passaram" % (total - len(falhas), total))
sys.exit(1 if falhas else 0)
