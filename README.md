# Dinâmico

Navegador Android simples, prático, fluido e fácil de usar, todo em português
brasileiro, baseado no motor **GeckoView** (o motor do Firefox, da Mozilla).
Feito para quem quer navegar sem complicação: barra de baixo perto do polegar,
atalhos na página inicial, mini aplicativos e privacidade de verdade.

**Versão 2.0.32** (30/12/2026) · Android 8.0 ou mais novo · pacote
`br.lucas.navegadordinamico`

## Para que serve

É um navegador de celular completo, pensado para o uso do dia a dia: pesquisar,
abrir sites, assistir a vídeos, fazer login (inclusive login do Google dentro
do próprio navegador), guardar senhas com segurança e usar extensões.

## Recursos

- **Navegação**: abas, aba anônima, favoritos, histórico, downloads com
  notificação, compartilhar, links de outros aplicativos, modo desktop,
  bloqueio de anúncios e pop-ups, modo leitura e economia de dados.
- **Busca**: vários motores (Startpage é o padrão de fábrica, também na aba
  anônima), além de Google, Bing, DuckDuckGo, Brave Search, Yahoo, Ecosia e
  Mojeek, com padrão separado para normal e anônimo.
- **Página inicial**: atalhos rápidos com imagens originais das plataformas,
  mostrar/esconder atalhos e imagem de fundo da galeria com escurecimento.
- **Mini aplicativos**: fileira com WhatsApp, YouTube Music, Spotify, Telegram,
  Instagram, Facebook, Gmail e Muse, e dá para adicionar os seus.
- **Extensões**: suporte a WebExtensions pelo motor Gecko, com selo de
  compatibilidade (funciona no celular / em parte / só no computador).
- **Senhas**: cofre próprio criptografado (AES-256-GCM, chave no Android
  Keystore), protegido por digital/PIN, adicionar senha na mão, criar senha
  forte e preenchimento automático do Android (Bitwarden e outros gerenciadores
  aparecem no campo de login, como em qualquer navegador). Na aba anônima o
  preenchimento fica desligado.
- **Aparência**: temas claros e escuros, preto AMOLED de verdade, cor dinâmica
  do aparelho, cor personalizada e modo escuro de página legível.
- **Vídeo**: reprodução em segundo plano com play/pausa na notificação e
  dublagem opcional de vídeos de outro idioma para português (nunca fala por
  cima de vídeo já em português).
- **Privacidade (LGPD)**: dados só no aparelho, sem rastreador nem propaganda
  nossa; ver, exportar e apagar histórico, cookies, favoritos, senhas e
  downloads; cópia de segurança completa protegida por senha ou simples, sem
  cookies e sem senhas. Permissões só quando precisa, com explicação antes.
- **Proteção**: aviso contra sites de golpe, phishing e malware, com opção de
  continuar ou sair.
- **Assistentes de IA à escolha**, com Muse (Meta) como padrão.

## Como compilar

Requer JDK 17, Android SDK (platform 37 e build-tools) e Gradle 8.14 ou mais
novo. O motor GeckoView vem do repositório Maven da Mozilla, declarado no
`settings.gradle`.

```bash
gradle :app:assembleRelease
```

O APK sai em `app/build/outputs/apk/release/`. **Nenhuma chave de assinatura
fica neste repositório**: quem compila assina com a própria chave. Para
instalar por cima de uma versão já instalada, a assinatura precisa ser a
mesma da versão instalada.

## Testes

Em `testes/` ficam os testes em Java e as auditorias em Python usados no
desenvolvimento (extensões, cópia de segurança, temas, preenchimento
automático, página em branco e conferência de classes do APK).

## F-Droid

O Dinâmico ainda **não** está no F-Droid. Os bloqueios atuais e o que falta
corrigir estão explicados em [docs/F-DROID.md](docs/F-DROID.md), sem promessa
de aprovação nem de prazo.

## Licença

Copyright (C) 2026 Lucas dos Santos Soares.

GNU General Public License v3.0 ou posterior (GPL-3.0-or-later) — veja
[LICENSE](LICENSE). Quem usar ou modificar o código precisa manter o código
aberto sob a mesma licença. O motor GeckoView é da Mozilla (MPL-2.0) e as
demais bibliotecas mantêm as licenças dos seus autores. Ícones de plataformas
de terceiros nos atalhos pertencem aos respectivos donos e servem só para
identificar o site.
