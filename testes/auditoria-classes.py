#!/usr/bin/env python3
"""Auditoria de classes presentes no APK final (registro do Lucas, 2.0.3).

Na 2.0.3 o Lucas copiou da tela de erro:
  java.lang.NoClassDefFoundError: com.google.android.gms.fido.zza
  at com.google.android.gms.internal.fido.zzo.getApiFeatures(...)

Conferência feita no APK da 2.0.3: a classe ESTAVA no classes.dex e todas
as 1.032 classes do play-services-fido estavam presentes; nenhuma
referência a classe de biblioteca (gms/androidx/mozilla/br.lucas) faltava.
Ou seja, o erro foi de ligação em tempo de execução dentro do Play
Services, não de classe ausente do arquivo. Mesmo assim, esta auditoria
passa a rodar em toda build e FALHA se qualquer classe referenciada de
biblioteca incluída não estiver definida no APK, para nenhum caminho
automático (login, mídia, download, permissão, extensão, atualização)
poder cair em NoClassDefFoundError por classe faltante.

Uso: auditoria-classes.py <apk> [android.jar]
"""
import os
import struct
import sys
import zipfile

# Referências benignas conhecidas: anotações do Dalvik (existem no
# aparelho), classes de desktop citadas por bibliotecas com guarda de
# plataforma e anotações do Kotlin. Nenhuma é caminho automático.
PERMITIDAS = {
    "Ldalvik/annotation/AnnotationDefault;",
    "Ldalvik/annotation/EnclosingClass;",
    "Ldalvik/annotation/EnclosingMethod;",
    "Ldalvik/annotation/InnerClass;",
    "Ldalvik/annotation/MemberClasses;",
    "Ldalvik/annotation/MethodParameters;",
    "Ldalvik/annotation/Signature;",
    "Ldalvik/annotation/SourceDebugExtension;",
    "Ldalvik/annotation/Throws;",
    "Ldalvik/system/VMStack;",
    "Ljava/awt/Component;",
    "Ljava/awt/GraphicsEnvironment;",
    "Ljava/awt/HeadlessException;",
    "Ljava/awt/Window;",
    "Ljava/beans/BeanInfo;",
    "Ljava/beans/FeatureDescriptor;",
    "Ljava/beans/IntrospectionException;",
    "Ljava/beans/Introspector;",
    "Ljava/beans/PropertyDescriptor;",
    "Ljava/lang/instrument/ClassFileTransformer;",
    "Ljava/lang/instrument/Instrumentation;",
    "Lkotlin/annotations/jvm/MigrationStatus;",
    "Lkotlin/annotations/jvm/UnderMigration;",
    "Llibcore/io/Memory;",
    "Lsun/misc/Signal;",
    "Lsun/misc/SignalHandler;",
    "Lsun/misc/Unsafe;",
}

# Prefixos que nunca podem faltar: são as bibliotecas incluídas e o
# próprio aplicativo. Faltar qualquer uma reprova a build.
PREFIXOS_CRITICOS = (
    "Lcom/google/android/gms/",
    "Landroidx/",
    "Lorg/mozilla/",
    "Lbr/lucas/",
    "Lkotlin/",
    "Lkotlinx/",
    "Lcom/google/common/",
    "Lorg/vosk/",
    "Lcom/sun/jna/",
)


def analisar_dex(dados):
    assert dados[:4] == b"dex\n", "arquivo dex inválido"

    def u32(o):
        return struct.unpack_from("<I", dados, o)[0]

    qtd_strings, off_strings = u32(56), u32(60)
    qtd_tipos, off_tipos = u32(64), u32(68)
    qtd_classes, off_classes = u32(96), u32(100)
    textos = []
    for i in range(qtd_strings):
        p = u32(off_strings + 4 * i)
        while dados[p] & 0x80:
            p += 1
        p += 1
        fim = dados.index(b"\x00", p)
        textos.append(dados[p:fim].decode("utf-8", "replace"))
    tipos = [textos[u32(off_tipos + 4 * i)] for i in range(qtd_tipos)]
    definidas = {tipos[u32(off_classes + 32 * i)] for i in range(qtd_classes)}
    return set(tipos), definidas


def main():
    apk = sys.argv[1]
    android_jar = sys.argv[2] if len(sys.argv) > 2 else os.path.expanduser(
        "~/workspace/tools/sdk/platforms/android-37/android.jar")
    referencias = set()
    definidas = set()
    por_dex = {}
    with zipfile.ZipFile(apk) as z:
        for nome in sorted(z.namelist()):
            if nome.startswith("classes") and nome.endswith(".dex"):
                tipos, defs = analisar_dex(z.read(nome))
                referencias |= tipos
                definidas |= defs
                por_dex[nome] = defs
                print(f"{nome}: {len(defs)} classes definidas")
    android = set()
    with zipfile.ZipFile(android_jar) as z:
        for nome in z.namelist():
            if nome.endswith(".class"):
                android.add("L" + nome[:-6] + ";")

    falhas = []

    # O registro exato do Lucas: a classe tem que estar definida, e no
    # dex principal (classes.dex), junto de todo o FIDO/GMS.
    alvo = "Lcom/google/android/gms/fido/zza;"
    if alvo not in definidas:
        falhas.append(f"{alvo} NÃO está definida no APK")
    elif alvo not in por_dex.get("classes.dex", set()):
        falhas.append(f"{alvo} fora do dex principal")
    else:
        print(f"ok  {alvo} definida no dex principal")
    gms_fora = [c for c in definidas
                if c.startswith("Lcom/google/android/gms/")
                and c not in por_dex.get("classes.dex", set())]
    if gms_fora:
        falhas.append(f"{len(gms_fora)} classes do GMS fora do dex "
                      f"principal, ex.: {sorted(gms_fora)[:3]}")
    else:
        qtd = sum(1 for c in definidas
                  if c.startswith("Lcom/google/android/gms/"))
        print(f"ok  todas as {qtd} classes do GMS no dex principal")

    faltantes = sorted(
        r for r in referencias
        if r.startswith("L") and r not in definidas and r not in android)
    criticas = [r for r in faltantes
                if r.startswith(PREFIXOS_CRITICOS) and r not in PERMITIDAS]
    inesperadas = [r for r in faltantes if r not in PERMITIDAS]
    print(f"classes definidas: {len(definidas)}; "
          f"referências sem definição nem Android: {len(faltantes)} "
          f"(benignas conhecidas: {len(faltantes) - len(inesperadas)})")
    if criticas:
        falhas.append("referências de biblioteca faltando: "
                      + ", ".join(criticas[:20]))
    if inesperadas:
        falhas.append("referências faltantes inesperadas: "
                      + ", ".join(inesperadas[:20]))
    if not criticas and not inesperadas:
        print("ok  nenhuma referência de biblioteca faltando")

    if falhas:
        for f in falhas:
            print("FALHA " + f)
        sys.exit(1)
    print("auditoria de classes: aprovada")


if __name__ == "__main__":
    main()
