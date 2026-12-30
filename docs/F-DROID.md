# Dinâmico no F-Droid — estado e bloqueios

Verificado em 30/12/2026 contra a política de inclusão do F-Droid
(https://f-droid.org/docs/Inclusion_Policy/). **O pedido ainda não foi
enviado**, porque hoje ele seria recusado. Sem promessa de aprovação nem de
prazo: a revisão é feita por voluntários.

## O que já está conforme

- Código-fonte público neste repositório, licença livre (GPL-3.0-or-later).
- Sem propaganda, sem rastreador nosso, dados só no aparelho.
- Descrições e changelogs em `fastlane/metadata/android/` (pt-BR e en-US).

## Bloqueios reais hoje

1. **GeckoView pré-compilado.** O motor vem pronto do Maven da Mozilla
   (`maven.mozilla.org`), que não está na lista de repositórios confiáveis do
   F-Droid para binários pré-compilados; o scanner do F-Droid recusa. É por
   isso que o Fennec F-Droid compila o Gecko inteiro a partir do código-fonte
   numa receita de horas. Para o Dinâmico entrar, seria preciso uma receita
   parecida, compilando o GeckoView da fonte — trabalho grande.
2. **Google Play Services.** O GeckoView declara dependência do
   `play-services-fido` (chaves de acesso), que traz `play-services-base`,
   `play-services-basement` e `play-services-tasks`. A política do F-Droid
   proíbe Play Services/Firebase. Fennec e IronFox substituem isso pelo
   cliente livre do microG com patch próprio.
3. **Safe Browsing do Google** ligado por padrão no motor (consulta serviço
   do Google) — precisaria desligar ou trocar na versão F-Droid.
4. **Vosk** (reconhecimento de fala da dublagem) traz bibliotecas nativas
   pré-compiladas; precisaria compilar da fonte ou virar recurso opcional
   fora da versão F-Droid.
5. **Ícones de plataformas de terceiros** nos atalhos e assistentes: marcas
   dos respectivos donos. No F-Droid isso entra como anti-recurso
   "Non-Free Assets" ou precisa ser trocado por ícones genéricos.
6. **Compilação reproduzível**: falta o Gradle Wrapper no repositório e a
   receita de build do F-Droid (metadata em fdroiddata) só faz sentido depois
   de resolver os itens 1–4.

## Caminho possível

- Curto prazo: publicar no GitHub com releases (APK assinado) para quem
  quiser baixar direto, e/ou lojas que aceitam APK pronto assinado pelo
  autor (ex.: IzzyOnDroid), sempre com o sim do Lucas.
- Longo prazo: variante "livre" do Dinâmico sem Play Services, com Gecko
  compilado da fonte ou motor alternativo livre, e só então abrir o pedido
  RFP no GitLab do F-Droid, no mesmo padrão do Leitor de Notícias (#5058).

## Rascunho do pedido (NÃO enviado)

- Nome: Dinâmico
- Pacote: br.lucas.navegadordinamico
- Licença: GPL-3.0-or-later
- Código: https://github.com/leaozinho01/dinamico
- Descrição: navegador Android em português brasileiro baseado em
  GeckoView, com mini aplicativos, cofre de senhas criptografado,
  preenchimento automático do Android, temas e privacidade (LGPD).
- Anti-recursos prováveis: Non-Free Assets (ícones de terceiros),
  Non-Free Network Services (assistentes de IA e buscadores são serviços
  de terceiros, à escolha da pessoa).
