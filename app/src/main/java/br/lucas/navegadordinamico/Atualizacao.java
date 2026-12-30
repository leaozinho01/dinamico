package br.lucas.navegadordinamico;

/**
 * Lógica pura de atualização do navegador: comparar versões, conferir
 * o arquivo APK (pacote e assinatura) e a mensagem de "atualizado"
 * que aparece uma vez por versão na página inicial.
 */
public final class Atualizacao {
    private Atualizacao() { }

    public static boolean temNovaVersao(int codigoAtual, int codigoNovo) {
        return codigoNovo > codigoAtual;
    }

    /**
     * Devolve null se o APK pode ser instalado por cima; senão, o motivo
     * da recusa em português simples.
     */
    public static String conferirApk(String pacoteAtual, String pacoteNovo,
                                     String assinaturaAtual, String assinaturaNova) {
        if (pacoteNovo == null || !pacoteNovo.equals(pacoteAtual)) {
            return "Esse arquivo é de outro aplicativo (" + pacoteNovo
                    + "), não do Dinâmico. Por segurança, não vou instalar.";
        }
        if (assinaturaAtual == null || assinaturaAtual.isEmpty()
                || assinaturaNova == null || assinaturaNova.isEmpty()
                || !assinaturaAtual.equals(assinaturaNova)) {
            return "Esse arquivo tem assinatura diferente da do navegador instalado. "
                    + "Pode ser uma cópia adulterada, então recusei a instalação.";
        }
        return null;
    }

    /** Mensagem na página inicial: uma vez por versão, nunca na primeira instalação. */
    public static boolean mostrarMensagemAtualizado(String ultimaVersaoVista,
                                                     String versaoAtual) {
        if (ultimaVersaoVista == null || ultimaVersaoVista.isEmpty()) return false;
        if (versaoAtual == null || versaoAtual.isEmpty()) return false;
        return !ultimaVersaoVista.equals(versaoAtual);
    }

    /** Quem já usava o navegador e atualizou vê a mensagem, mesmo se a
     *  versão antiga nunca gravou a última versão vista. */
    public static boolean mostrarMensagemAtualizado(String ultimaVersaoVista,
                                                     String versaoAtual,
                                                     boolean jaUsavaONavegador) {
        if (versaoAtual == null || versaoAtual.isEmpty()) return false;
        if (ultimaVersaoVista == null || ultimaVersaoVista.isEmpty())
            return jaUsavaONavegador;
        return !ultimaVersaoVista.equals(versaoAtual);
    }

    public static String novidadesDaVersao(String versao) {
        if ("2.0.32".equals(versao)) {
            return "Correção da página em branco do seu print: "
                    + "ao tocar num atalho ou digitar um endereço, "
                    + "a página agora desenha na tela em vez de "
                    + "ficar branca. A vista do motor não fica mais "
                    + "escondida atrás da página inicial, a página "
                    + "é pedida já com a tela visível e ativa, e "
                    + "um vigia recupera sozinho se algum site "
                    + "não desenhar. A imagem de fundo da página "
                    + "inicial ficou mais leve na memória. "
                    + "Bitwarden, mini aplicativos e o modo "
                    + "automático da Angel continuam iguais.";
        }
        if ("2.0.31".equals(versao)) {
            return "Agora o Dinâmico funciona com o gerenciador "
                    + "de senhas do Android, como o Bitwarden: "
                    + "ao tocar no campo de login ou senha de "
                    + "um site, ele aparece para desbloquear e "
                    + "preencher, igual a qualquer navegador. "
                    + "Em Recursos dá para desligar, e em "
                    + "Senhas tem o botão para escolher o "
                    + "gerenciador do aparelho. O cofre do "
                    + "próprio Dinâmico continua igual, e na "
                    + "aba anônima o preenchimento fica "
                    + "desligado.";
        }
        if ("2.0.30".equals(versao)) {
            return "Ajustes do seu print: nenhum botão fica mais "
                    + "em cima da barra do relógio, bateria e "
                    + "Wi-Fi. A barra de baixo ficou enxuta e "
                    + "maior, só com voltar, avançar, início, "
                    + "aplicativos e menu; recarregar e "
                    + "favoritar foram para o menu. Na página "
                    + "inicial dá para esconder e mostrar os "
                    + "atalhos e escolher uma imagem de fundo "
                    + "da galeria, como no Chrome, com opção "
                    + "de remover. Mini aplicativos, senhas e "
                    + "o modo automático da Angel continuam "
                    + "iguais.";
        }
        if ("2.0.29".equals(versao)) {
            return "Agora o nome é só Dinâmico. Visual novo, igual a navegador de celular: "
                    + "voltar, avançar, recarregar, início, "
                    + "favorito, assistente, aplicativos e menu "
                    + "agora ficam na barra de baixo, perto do "
                    + "polegar. A barra de endereço virou uma "
                    + "cápsula bonita com cadeado no site seguro "
                    + "e botão de limpar. Na página inicial "
                    + "chegaram atalhos rápidos e a fileira de "
                    + "mini aplicativos (WhatsApp, YouTube "
                    + "Music, Spotify e outros). E o "
                    + "gerenciador de senhas ganhou adicionar "
                    + "senha na mão e criar senha forte. O modo "
                    + "automático da Angel continua igual.";
        }
        if ("2.0.28".equals(versao)) {
            return "Correção completa do envio da Angel pelo "
                    + "vídeo do teste: a conversa abre com clique "
                    + "direto no botão certo, ela reconhece a "
                    + "conversa aberta mesmo na tela dividida "
                    + "(lista + conversa), o teclado aberto não "
                    + "trava mais o enviar, mensagem já enviada "
                    + "nunca é duplicada, se demorar ela se "
                    + "recupera e tenta de novo sozinha uma vez "
                    + "sem diálogo longo, e o aplicativo não "
                    + "fica mais sem responder. Faixa azul e "
                    + "mãozinha somem ao terminar.";
        }
        if ("2.0.27".equals(versao)) {
            return "Velocidade de verdade no envio da Angel, "
                    + "pesquisado antes de mexer: ela agora "
                    + "espera por evento (acorda no instante em "
                    + "que o WhatsApp desenha a conversa, o "
                    + "campo e o botão), em vez de ficar "
                    + "conferindo de tempos em tempos. Os "
                    + "comandos continuam um de cada vez, "
                    + "esperando 5 milissegundos entre um e o "
                    + "próximo, e o modo automático continua. "
                    + "E a faixa azul com a mãozinha agora "
                    + "somem logo que a mensagem é enviada, "
                    + "sem ficar paradas na tela.";
        }
        if ("2.0.26".equals(versao)) {
            return "Fila de comandos e modo automático da Angel, "
                    + "do jeitinho que você pediu: os comandos dela "
                    + "andam um de cada vez, esperando 5 "
                    + "milissegundos entre um e o próximo, sem "
                    + "atropelar. E no menu ⋮ chegou o \"⚡ Modo "
                    + "automático da Angel\": você ativa uma vez só "
                    + "e, quando pedir para ela enviar uma mensagem "
                    + "no WhatsApp para alguém, ela envia sozinha, "
                    + "sem você clicar em nada, conferindo o nome "
                    + "no cabeçalho da conversa antes de escrever. "
                    + "Desligado, cada envio pede o seu toque em "
                    + "\"Permitir agora\" de novo.";
        }
        if ("2.0.25".equals(versao)) {
            return "Correção do envio da Angel no WhatsApp: "
                    + "às vezes demorava, pedia para tentar de "
                    + "novo e, com o teclado aberto, ela não "
                    + "digitava nem enviava. Agora um caminho "
                    + "de cada vez (página primeiro, "
                    + "acessibilidade só se ela parar), a "
                    + "escrita espera o campo de verdade "
                    + "aparecer com o teclado aberto, digita o "
                    + "texto exato e toca em enviar na conversa "
                    + "com você mesmo. Sem pedir de novo as "
                    + "permissões que você já deu.";
        }
        if ("2.0.24".equals(versao)) {
            return "Correção do pedido da Angel: ao tocar no link "
                    + "do teste do oi, o navegador abria na tela "
                    + "inicial e a confirmação \"Permitir agora\" "
                    + "não aparecia. Agora o pedido fica guardado "
                    + "até a tela estar pronta e a confirmação com "
                    + "o texto exato aparece sempre, com o "
                    + "aplicativo fechado ou já aberto. Sem pedir "
                    + "de novo as permissões que você já deu.";
        }
        if ("2.0.23".equals(versao)) {
            return "Mais rápido e com teclado para a Angel: no "
                    + "oi do WhatsApp ela vai direto ao clique "
                    + "assim que a página carrega, sem esperas "
                    + "paradas. E chegou o Teclado da Angel no "
                    + "menu ⋮: você aprova o texto exato, abre o "
                    + "WhatsApp (só na conversa com você mesmo) "
                    + "ou outro aplicativo, toca no campo e ela "
                    + "digita o texto e para aí, sem tocar em "
                    + "enviar. Usa as permissões que você já "
                    + "ativou, sem pedir de novo.";
        }
        if ("2.0.22".equals(versao)) {
            return "O toque da Angel na conversa com você mesmo "
                    + "no WhatsApp agora é clique de verdade: a "
                    + "mãozinha já estava no lugar certo, sobre o "
                    + "seu nome, mas o clique antigo era aceito "
                    + "sem a conversa abrir. Agora ela toca como "
                    + "o seu dedo, confere se a conversa abriu e, "
                    + "se não abrir, tenta outro jeito logo em "
                    + "seguida, sem ficar parada no mesmo aviso. "
                    + "A faixa azul e a mãozinha nunca seguram o "
                    + "toque: são só desenho por cima da tela.";
        }
        if ("2.0.21".equals(versao)) {
            return "A mãozinha do oi da Angel pelo WhatsApp agora "
                    + "aponta exatamente para o seu nome na conversa "
                    + "com você mesmo, sem ficar deslocada para a "
                    + "linha de baixo. Antes de clicar, ela confere "
                    + "que o ponto está dentro da sua linha; e se "
                    + "abrir outra conversa, ela não escreve nada, "
                    + "volta para a lista e clica no seu nome de "
                    + "novo. Nunca envia para outra pessoa.";
        }
        if ("2.0.20".equals(versao)) {
            return "O oi da Angel pelo WhatsApp nunca mais clica "
                    + "no avatar nem na barra lateral de ícones, que "
                    + "abria as configurações: ela clica só na linha "
                    + "da conversa com você mesmo na lista. Se a tela "
                    + "estiver nas configurações, ela volta para as "
                    + "conversas e continua o envio. E cada pedido "
                    + "seu envia a mensagem de novo, mesmo já havendo "
                    + "uma igual na conversa.";
        }
        if ("2.0.19".equals(versao)) {
            return "O oi da Angel pelo WhatsApp agora espera o "
                    + "WhatsApp terminar de carregar, sem confundir "
                    + "a tela de carregamento com tela preta e sem "
                    + "recarregar a página no meio. Se algo falhar, "
                    + "o aviso ficou curto e direto, com o botão "
                    + "Tentar de novo retomando o envio já "
                    + "autorizado, sem pedir permissão outra vez. "
                    + "E a mãozinha que mostra onde a Angel está "
                    + "mexendo ficou transparente e de tamanho "
                    + "médio, sem o círculo azul atrás.";
        }
        if ("2.0.18".equals(versao)) {
            return "O oi da Angel pelo WhatsApp ficou rápido e sem "
                    + "pedir permissão de novo: suas permissões já "
                    + "ativadas valem direto, sem diálogo pedindo outra "
                    + "vez. Ela reconhece sua conversa pelo nome com "
                    + "(você), clica, escreve e envia em poucos "
                    + "segundos. E agora, enquanto ela mexe no seu "
                    + "navegador, uma mãozinha flutuante mostra onde "
                    + "ela está clicando e escrevendo, e some ao "
                    + "terminar.";
        }
        if ("2.0.17".equals(versao)) {
            return "O oi da Angel pelo WhatsApp agora escreve e "
                    + "envia com a conversa já aberta: ela vai direto "
                    + "ao campo de mensagem, sem clicar em "
                    + "configurações nem nos três pontinhos, escreve "
                    + "conferindo que o texto entrou (com colar de "
                    + "reserva), toca em enviar e mostra o progresso "
                    + "flutuando: conversa aberta escrevendo, "
                    + "enviando, enviada. Suas permissões de "
                    + "sobreposição e acessibilidade, já ativadas, "
                    + "continuam valendo sem pedir de novo.";
        }
        if ("2.0.16".equals(versao)) {
            return "Tela preta do WhatsApp durante o envio corrigida: "
                    + "o navegador agora confere se a página desenhou "
                    + "de verdade antes de a Angel guiar. Se ficar "
                    + "preta, ele reanexa a página, recarrega ou recria "
                    + "a sessão com o seu login guardado, mostrando o "
                    + "progresso a cada passo, e a acessibilidade não "
                    + "clica em tela vazia. Se mesmo assim não enviar, "
                    + "aparece o passo a passo do que aconteceu.";
        }
        if ("2.0.12".equals(versao)) {
            return "Agora a Angel guia e envia ela mesma: quando ela "
                    + "pedir para mandar uma mensagem no WhatsApp, a "
                    + "tela mostra o texto exato e para quem vai (a "
                    + "conversa com você mesmo). Com o seu toque em "
                    + "\"Permitir agora\", o navegador abre o WhatsApp "
                    + "já logado, entra na conversa, escreve, envia e "
                    + "confere na tela — você não precisa colar nem "
                    + "enviar. Sem o seu toque, nada é enviado, e tudo "
                    + "fica registrado em \"O que a Angel fez aqui\".";
        }
        if ("2.0.11".equals(versao)) {
            return "WhatsApp e mini aplicativos sem fechar sozinhos: "
                    + "só a página que você está vendo fica ativa e com "
                    + "prioridade máxima, mini aplicativo fechado sai de "
                    + "cena de verdade, abas guardadas só carregam quando "
                    + "você abre nelas e, se o telefone ficar sem "
                    + "memória, o navegador fecha o que está pesando "
                    + "atrás antes de recuperar a página, com seu login "
                    + "guardado.";
        }
        if ("2.0.10".equals(versao)) {
            return "Verificação de idade corrigida: a data de "
                    + "nascimento agora é digitada em três campos "
                    + "separados, dia, mês e ano, com exemplo na tela, "
                    + "sem depender de barra ou traço. Maior de idade "
                    + "de verdade confirma e segue para a biometria do "
                    + "telefone, com a validade escolhida (até fechar, "
                    + "1, 7 ou 30 dias) respeitada. Data que não "
                    + "existe, data no futuro e menor de idade são "
                    + "recusados com explicação clara. A data continua "
                    + "não sendo guardada. A tela de privacidade e a de "
                    + "verificação de idade agora explicam as leis em "
                    + "português simples: a LGPD (Lei nº 13.709/2018), "
                    + "a Lei Felca, o ECA Digital (Lei nº 15.211/2025), "
                    + "e o papel da ANPD, que fiscaliza as duas.";
        }
        if ("2.0.9".equals(versao)) {
            return "Link aberto de fora (como o WhatsApp Web que a "
                    + "Angel abriu) não fecha mais a página: o navegador "
                    + "reaproveita a aba ou o mini aplicativo do mesmo "
                    + "site, com o login guardado, e página que tropeça "
                    + "se recupera sozinha. Novo: \"Angel pode usar este "
                    + "navegador\" no menu ⋮ — com a sua permissão "
                    + "ativada, a Angel pode pedir para abrir um "
                    + "endereço, abrir um mini aplicativo e deixar um "
                    + "texto pronto para colar, sempre mostrando o "
                    + "pedido na tela para você confirmar com o seu "
                    + "toque. Enviar continua sendo você. Tudo fica "
                    + "registrado em \"O que a Angel fez aqui\".";
        }
        if ("2.0.8".equals(versao)) {
            return "Mini aplicativos com cara de aplicativo: o painel "
                    + "agora ocupa a tela inteira, sem faixa da página de "
                    + "trás e sem conteúdo cortado. O WhatsApp Web encaixa "
                    + "na largura do celular, com a lista de conversas "
                    + "inteira, e o botão voltar sai da conversa para a "
                    + "lista. Segurar o dedo numa página agora abre as "
                    + "opções de qualquer navegador: selecionar e copiar "
                    + "texto, colar em campo, copiar e compartilhar link, "
                    + "abrir em nova aba e baixar imagem. Seus logins "
                    + "continuam guardados. A câmera para verificação "
                    + "facial (como a do Instagram) agora abre com a "
                    + "câmera da frente, com permissão explicada em "
                    + "português e aviso se não der para abrir, sem "
                    + "ficar carregando para sempre.";
        }
        if ("2.0.7".equals(versao)) {
            return "Correção importante: ao tentar entrar no WhatsApp "
                    + "Web, o navegador mostrava um erro do motor e "
                    + "fechava. A janela nova agora abre do jeito certo, "
                    + "o WhatsApp Web entra com identidade de computador "
                    + "para deixar fazer login, e erro do motor vira "
                    + "aviso em português sem fechar o navegador. "
                    + "Seus logins continuam guardados.";
        }
        if ("2.0.6".equals(versao)) {
            return "Correção importante: depois do login, a proteção "
                    + "contra golpes acusou a página oficial do Google "
                    + "(accounts.google.com.br) e o aviso ocupou a tela "
                    + "toda sem botão visível. Agora domínio oficial com "
                    + "final de país nunca é acusado, e o aviso de golpe "
                    + "mostra só o nome do site, com os botões sempre "
                    + "visíveis. Seu login continua guardado.";
        }
        if ("2.0.5".equals(versao)) {
            return "Correção importante: a página de login do Google ainda "
                    + "fechava o navegador por causa da consulta automática "
                    + "de chave de acesso. Agora essa consulta está desligada "
                    + "no motor: a página fica aberta e o login continua por "
                    + "e-mail, senha e verificação em duas etapas.";
        }
        if ("2.0.4".equals(versao)) {
            return "Correção importante: na página de login do Google, a "
                    + "consulta automática de chave de acesso do Google Play "
                    + "Services ainda derrubava o navegador. Agora esse erro "
                    + "não fecha mais o aplicativo: a página fica aberta e o "
                    + "login continua por senha. Também conferimos classe por "
                    + "classe que nenhuma peça interna está faltando.";
        }
        if ("2.0.3".equals(versao)) {
            return "Correção importante: o navegador fechava sozinho logo depois "
                    + "que a página de login do Google carregava. Faltavam as "
                    + "permissões da chave de acesso (passkey) e a tela de login "
                    + "com chave; a dublagem também não entra mais em página de "
                    + "login. Agora o login do Google fica aberto aqui dentro.";
        }
        if ("2.0.2".equals(versao)) {
            return "Correção importante: a página inicial não aparecia (tela "
                    + "branca ou preta) e o endereço ficava cortado. Agora a "
                    + "página inicial abre com os atalhos e o endereço aparece "
                    + "inteiro e legível.";
        }
        if ("2.0.1".equals(versao)) {
            return "Correção importante: a versão 2.0.0 fechava sozinha ao abrir "
                    + "porque faltava uma peça interna do aplicativo. Agora abre "
                    + "normalmente, com o motor novo e o login do Google aqui dentro.";
        }
        if ("2.0.0".equals(versao)) {
            return "Novo motor (o do Firefox): login da conta Google aqui dentro, "
                    + "extensões com selo de compatibilidade, dublagem de vídeos em "
                    + "português, escolha do gerenciador de downloads e botão de "
                    + "atualização. Precisa de Android 8 ou mais novo.";
        }
        return "Melhorias e correções no Dinâmico.";
    }
}
