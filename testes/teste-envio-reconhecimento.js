// Teste da 2.0.13: reconhecimento da conversa com ele mesmo.
// Print real do Lucas (28/12/2026 22:49): "@usuario (você)".
"use strict";
global.location = { hostname: "web.whatsapp.com" };
global.browser = { runtime: { connectNative: () => ({ onMessage: { addListener: () => {} }, postMessage: () => {} }) } };
const { nomeEhEuMesmo, nomeConfere, textoCarregando, naBarraLateral, textoConfiguracoes, pontoDentroDoRetangulo, pontoDentroDaLinha } = require("../app/src/main/assets/angel-envio/conteudo.js");

let passaram = 0, falharam = 0;
function verificar(nome, condicao) {
  if (condicao) { passaram++; console.log("  OK   " + nome); }
  else { falharam++; console.log("  FALHOU " + nome); }
}

// Formatos reais que têm que reconhecer.
verificar("print real: @usuario (você)", nomeEhEuMesmo("@usuario (você)"));
verificar("nome completo terminando em (você)", nomeEhEuMesmo("@usuarioresrs (você)"));
verificar("nome sem arroba terminando em (você)", nomeEhEuMesmo("Lucas dos Santos Soares (você)"));
verificar("Você sozinho", nomeEhEuMesmo("Você"));
verificar("(você) sozinho", nomeEhEuMesmo("(você)"));
verificar("Mensagem para você mesmo", nomeEhEuMesmo("Mensagem para você mesmo"));
verificar("sem acento: @lucas... (voce)", nomeEhEuMesmo("@lucas... (voce)"));
verificar("inglês: Lucas (you)", nomeEhEuMesmo("Lucas (you)"));
verificar("espaços a mais", nomeEhEuMesmo("  @usuario   (você)  "));
verificar("print 29/12: @usuario (você)", nomeEhEuMesmo("@usuario (você)"));
verificar("subtítulo do print: Mensagens para mim", nomeEhEuMesmo("Mensagens para mim"));
verificar("vídeo 29/12: rótulo juntado com data e prévia", nomeEhEuMesmo("@usuario (você) quinta-feira https://github.com/NikhilK..."));
verificar("cabeçalho juntado com subtítulo", nomeEhEuMesmo("@usuario (você) Mensagens para mim"));

// Quem não é ele mesmo nunca pode reconhecer.
verificar("Sonia Mas não reconhece", !nomeEhEuMesmo("Sonia Mas"));
verificar("Luan Soares não reconhece", !nomeEhEuMesmo("Luan Soares"));
verificar("Tereza não reconhece", !nomeEhEuMesmo("Tereza"));
verificar("(você) no meio não reconhece", !nomeEhEuMesmo("(você) viu a mensagem"));
verificar("vazio não reconhece", !nomeEhEuMesmo(""));
verificar("mensagem longa com (você) não reconhece", !nomeEhEuMesmo("oi ".repeat(80) + "(você)"));
verificar("nulo não reconhece", !nomeEhEuMesmo(null));

// 2.0.19: tela de carregamento do WhatsApp (print 29/12 00:33).
verificar("carregando: criptografia de ponta a ponta", textoCarregando("WhatsApp Protegida com a criptografia de ponta a ponta"));
verificar("carregando: ingles", textoCarregando("WhatsApp End-to-end encrypted"));
verificar("lista de conversas nao e carregando", !textoCarregando("Conversas @usuario (você) quinta-feira"));
verificar("vazio nao e carregando", !textoCarregando(""));

// 2.0.20: avatar/barra lateral nunca clicados (print 29/12 00:47).
verificar("avatar canto inferior esquerdo e barra lateral", naBarraLateral(40, 500));
verificar("icone da barra lateral e barra lateral", naBarraLateral(85, 500));
verificar("linha da lista nao e barra lateral", !naBarraLateral(250, 500));
verificar("campo de mensagem nao e barra lateral", !naBarraLateral(400, 500));
verificar("botao enviar nao e barra lateral", !naBarraLateral(470, 500));
// Tela de configuracoes reconhecida; conversa nao e configuracoes.
verificar("configuracoes: Perfil Conta Privacidade", textoConfiguracoes("Lucas Soares Perfil Nome, foto do perfil Conta Privacidade Conversas Notificações"));
verificar("configuracoes em ingles", textoConfiguracoes("Profile Account Privacy Chats Notifications"));
verificar("lista de conversas nao e configuracoes", !textoConfiguracoes("Conversas @usuario (você) quinta-feira Sonia Mas"));
verificar("conversa aberta nao e configuracoes", !textoConfiguracoes("@usuario (você) Mensagens para mim Digite uma mensagem"));

// 2.0.21: mao/clique dentro da linha dele, nunca na de baixo
// (print 29/12 00:56: linha dele y 1300-1450, Tereza y 1460-1610).
const linhaDele = { left: 160, top: 1300, width: 720, height: 150 };
verificar("centro da linha dele esta dentro dela", pontoDentroDoRetangulo(linhaDele, 520, 1375));
verificar("ponto na linha da Tereza esta fora da linha dele", !pontoDentroDoRetangulo(linhaDele, 520, 1535));
verificar("ponto deslocado para baixo e corrigido para dentro da linha dele", (() => { const p = pontoDentroDaLinha(linhaDele, 520, 1535); return pontoDentroDoRetangulo(linhaDele, p.x, p.y) && p.y < 1460; })());
verificar("ponto certo nao muda", (() => { const p = pontoDentroDaLinha(linhaDele, 520, 1375); return p.x === 520 && p.y === 1375; })());

console.log(passaram + "/" + (passaram + falharam));
if (falharam > 0) process.exit(1);

// 2.0.26: destino outra pessoa nomeada.
verificar("nome exato confere", nomeConfere("Tereza Leandro", "Tereza Leandro"));
verificar("sem acento confere", nomeConfere("Sônia", "Sonia"));
verificar("truncado confere", nomeConfere("Tereza Leandro", "Tereza Lea..."));
verificar("outra pessoa nao confere", !nomeConfere("Tereza Leandro", "Luan Soares"));
verificar("eu-mesmo continua", nomeConfere("eu-mesmo", "@lucas... (você)"));
verificar("eu-mesmo nao aceita Tereza", !nomeConfere("eu-mesmo", "Tereza"));
console.log(passaram + " passaram, " + falharam + " falharam (com 2.0.26)");
if (falharam > 0) process.exit(1);
