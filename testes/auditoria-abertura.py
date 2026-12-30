#!/usr/bin/env python3
"""Auditoria de abertura: todo componente do manifesto tem que existir
nos dex do APK, e nenhuma classe referenciada pode faltar (fora do
Android/Java). Foi a falta disso que fez a 2.0.0 fechar ao abrir:
o manifesto declarava androidx.startup.InitializationProvider, mas a
classe não estava no APK."""
import glob, struct, sys, xml.etree.ElementTree as ET

build = sys.argv[1] if len(sys.argv) > 1 else "build-201"
defined, types_all = set(), set()
for path in sorted(glob.glob(build + "/dex/*.dex")):
    data = open(path, "rb").read()
    def u32(o): return struct.unpack_from("<I", data, o)[0]
    soff, toff, coff = u32(60), u32(68), u32(100)
    tids, cdefs = u32(64), u32(96)
    def string(i):
        o = u32(soff + 4 * i); p = o
        while data[p] & 0x80: p += 1
        p += 1; e = data.index(b"\0", p)
        return data[p:e].decode("utf-8", "replace")
    types = [string(u32(toff + 4 * i)) for i in range(tids)]
    types_all.update(types)
    for i in range(cdefs):
        defined.add(types[u32(coff + 32 * i)])

NS = "{http://schemas.android.com/apk/res/android}"
root = ET.parse(build + "/AndroidManifest.xml").getroot()
app = root.find("application")
falhas = []
for c in app:
    if c.tag == "meta-data":
        continue
    name = c.get(NS + "name")
    if not name:
        continue
    full = "br.lucas.navegadordinamico" + name if name.startswith(".") else name
    if "L" + full.replace(".", "/") + ";" not in defined:
        falhas.append(f"componente sem classe no APK: {c.tag} {full}")
    if c.tag == "provider" and "${" in (c.get(NS + "authorities") or ""):
        falhas.append(f"autoridade nao substituida: {full} {c.get(NS + 'authorities')}")

# classes referenciadas que faltam (fora framework/Android/Java)
framework = ("Landroid/", "Ljava/", "Ljavax/", "Lorg/json/", "Ldalvik/",
             "Lsun/", "Ljdk/", "Lorg/xml/", "Lorg/w3c/", "Llibcore/",
             "Lorg/xmlpull/",  # org.xmlpull vem no Android
             "Lkotlin/annotations/")  # anotacoes so de compilacao
faltando = sorted(t for t in types_all if t.startswith("L")
                  and t not in defined and not t.startswith(framework))
for t in faltando:
    falhas.append(f"classe referenciada ausente: {t}")

print(f"classes definidas: {len(defined)}")
if falhas:
    print("FALHOU auditoria de abertura:")
    for f in falhas:
        print(" -", f)
    sys.exit(1)
print("OK auditoria de abertura: todos os componentes e classes presentes")
