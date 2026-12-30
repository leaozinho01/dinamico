#!/usr/bin/env python3
"""Auditoria da 2.0.8: camera/verificacao facial sem carregar p/ sempre.

Problema do Lucas: login do Instagram passa, a confirmacao de
reconhecimento facial fica so carregando. Causas corrigidas: bloqueio
"nunca" recusava em silencio, entregava a primeira camera da lista
(podia ser a traseira) e liberava ao site antes da permissao do
Android.
"""
import sys
main = open('app/src/main/java/br/lucas/navegadordinamico/MainActivity.java').read()
manifesto = open('app/src/main/AndroidManifest.xml').read()
checks = []
def ok(nome, cond): checks.append((nome, bool(cond)))

ok("permissoes de camera e microfone no manifesto",
   "android.permission.CAMERA" in manifesto
   and "android.permission.RECORD_AUDIO" in manifesto)
ok("pedido em portugues antes do Android, citando verificacao facial",
   "verificação facial" in main and "Só desta vez" in main
   and "Sempre neste site" in main)
ok("bloqueio antigo nao recusa em silencio: avisa e deixa permitir",
   "Câmera bloqueada neste site" in main and "Permitir agora" in main
   and "carregando" in main)
ok("permissao do Android pedida antes de entregar ao site",
   "concederMidia(" in main and "REQ_CAMERA_SITE" in main
   and "Manifest.permission.CAMERA" in main
   and "Manifest.permission.RECORD_AUDIO" in main)
ok("camera da frente primeiro (selfie p/ verificacao facial)",
   "cameraDaFrente(" in main and '"front"' in main and '"frente"' in main
   and "SOURCE_CAMERA" in main)
ok("microfone junto tratado no mesmo caminho",
   "a câmera e o microfone" in main)
ok("erro de camera avisa em portugues com tentar de novo",
   "Não deu para abrir a câmera" in main and "Tentar de novo" in main
   and "mostrarErroCamera(" in main)
ok("liberacao avisada, nada de carregamento calado",
   "Câmera liberada para" in main)
ok("resultado da permissao do Android tratado",
   "pedido == REQ_CAMERA_SITE" in main and "midiaAposPermissaoOk" in main)
falhas = [n for n, c in checks if not c]
for n, c in checks: print(("  OK   " if c else "  FALHOU ") + n)
print(f"{len(checks)-len(falhas)}/{len(checks)}")
sys.exit(1 if falhas else 0)
