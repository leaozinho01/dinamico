package br.lucas.navegadordinamico;

import android.accessibilityservice.AccessibilityService;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;

/**
 * Acessibilidade da Angel (2.0.15), pedida pelo Lucas em 28/12/2026:
 * ele ofereceu ativar a sobreposição de tela para a Angel conseguir
 * mexer no WhatsApp do navegador. A sobreposição sozinha só desenha
 * por cima; quem clica e escreve de verdade, quando a parte interna
 * da página não responde, é este serviço de acessibilidade.
 *
 * Limites duros, sem exceção:
 * - Só age depois que o Lucas vê o texto exato e toca em
 *   "Permitir agora" (o MainActivity arma o serviço com aquele texto
 *   e um prazo curto; sem armar, este serviço não faz nada).
 * - Envio do WhatsApp: só dentro do próprio Navegador Dinâmico.
 * - Teclado da Angel (2.0.23): digitação pela acessibilidade já
 *   permitida, sem teclado novo para ativar. Só depois do
 *   "Permitir agora" vendo o texto exato, só no campo que ele
 *   tocar, uma vez, com prazo curto. No WhatsApp, só na conversa
 *   dele com ele mesmo. Nunca toca em enviar em aplicativo nenhum.
 * - Só procura os sinais da conversa dele com ele mesmo
 *   (nome terminando em "(você)"), o campo de mensagem e o botão
 *   Enviar. Não lê outras conversas e não guarda conteúdo nenhum.
 * - Cabeçalho da conversa conferido antes de escrever; se já houver
 *   rascunho no campo, para sem mexer. Nunca envia para outra pessoa.
 * - Ele pode desligar a qualquer hora nas Configurações do Android.
 */
public class AngelAcessibilidadeService extends AccessibilityService {

    public interface Ouvinte {
        void progresso(String texto);
        void resultado(boolean sucesso, String motivo);
        // 2.0.18: mãozinha como ponteiro (pedido do Lucas 29/12
        // 00:24): avisa onde a Angel vai mexer, para o navegador
        // mostrar a mãozinha flutuante naquele ponto da tela.
        default void maoEm(int x, int y, boolean toque) { }
    }

    private static AngelAcessibilidadeService instancia;
    private static Ouvinte ouvinte;
    private static String textoArmado = "";
    // 2.0.26: destino do envio ("eu-mesmo" ou nome da pessoa).
    private static String destinoArmado = "eu-mesmo";
    private static long expiraEm = 0;
    private static boolean concluido = true;

    private final Handler relogio = new Handler(Looper.getMainLooper());
    private boolean tentando = false;
    private int etapa = 0; // 0 clicar conversa, 1 escrever, 2 enviar, 3 conferir
    private int textosAntes = -1;
    private long ultimoClique = 0;
    private long ultimoAviso = 0;
    private String ultimoAvisoTexto = "";
    private long armadoEm = 0;
    private long primeiroCliqueEm = 0;
    private boolean viuSinalReal = false; // conversa/campo na tela
    // 2.0.19 (prints 29/12 00:33): tela de carregamento do WhatsApp
    // ("Protegida com a criptografia de ponta a ponta") não é tela
    // preta nem vazia. Enquanto carrega, espera sem falhar e sem
    // ninguém recarregar a página no meio.
    private long ultimoCarregandoEm = 0;
    // 2.0.17 (print 29/12 00:10): conversa aberta e campo vazio.
    // A escrita agora é conferida jeito a jeito, com colar de
    // reserva, e o botão Enviar só é procurado com o texto dentro.
    private int tentativasEscrita = 0;
    private int tentativasEnviar = 0;
    private long enviandoDesde = 0;
    private long conferindoDesde = 0;
    private boolean campoAchado = false;
    private boolean textoEntrou = false;
    private boolean botaoAchado = false;
    private CharSequence copiaAnterior = null;
    private boolean copiaGuardada = false;
    // 2.0.20 (print 29/12 00:47): a mãozinha clicou no avatar do
    // canto inferior esquerdo da barra lateral e abriu as
    // Configurações. Trava dura: nada na coluna estreita da
    // esquerda é clicado; se a tela for Configurações, sai de volta
    // para a lista de conversas e continua o envio.
    private int saidasConfiguracoes = 0;
    private long ultimaSaidaConfiguracoes = 0;
    // 2.0.21 (print do Lucas 29/12 00:56): a mãozinha apontou para
    // a linha de baixo ("Tereza"), fora do nome dele. Se o clique
    // abrir outra conversa, não escreve nada: volta para a lista
    // e clica no nome certo de novo.
    private int voltasConversaErrada = 0;
    private long campoSemCabecalhoDesde = 0;
    // 2.0.22 (vídeo do Lucas 29/12 01:06): a mãozinha estava no
    // lugar certo, sobre a linha dele mesmo, pulsando — mas a
    // conversa não abria, quase um minuto parado no mesmo aviso.
    // Causa: o clique era ACTION_CLICK no nó da página; no motor
    // Gecko esse clique "aceita" (retorna true) sem o WhatsApp
    // abrir a conversa (a linha espera toque de verdade, com
    // pointerdown/pointerup), e como ele tinha "aceitado", o
    // toque por gesto — o clique real — nunca era tentado.
    // Agora o gesto de toque real vem PRIMEIRO, em escada
    // conferida jeito a jeito, sem espera longa parada.
    private int tentativasCliqueConversa = 0;
    // 2.0.23 teclado da Angel: texto armado para digitar uma vez no
    // campo focado de outro aplicativo (ou do WhatsApp dele mesmo).
    private static String textoDigitar = "";
    private static long digitarExpiraEm = 0;
    private static boolean digitarConcluido = true;
    private int tentativasDigitar = 0;
    // 2.0.25 (Lucas 29/12 14:48: "só abre o teclado e fica por si
    // só"): tentativas de escrita espaçadas e conferidas, campo
    // editável de verdade (não só o rótulo) e botão de enviar
    // acima do teclado aberto.
    private long ultimaEscritaEm = 0;
    private long ultimoToqueEnviarEm = 0;
    private int toquesFocoCampo = 0;
    private boolean tentandoDigitar = false;
    // 2.0.28 (ANR vídeo 29/12 15:29): eventos em enxurrada +
    // coletar até 4000 nós a cada evento travava a thread
    // principal. Agora: no máximo uma leitura a cada 90ms,
    // árvore limitada e reutilizada por 90ms.
    private long ultimaLeituraEm = 0;
    private List<AccessibilityNodeInfo> arvoreCache = null;
    private long arvoreCacheEm = 0;

    public static boolean estaLigado() {
        return instancia != null;
    }

    public static void definirOuvinte(Ouvinte o) {
        ouvinte = o;
    }

    /** Arma o serviço para UM envio autorizado, com prazo curto. */
    public static boolean armar(String texto, String para,
            long validadeMs) {
        if (instancia == null || texto == null || texto.trim().isEmpty())
            return false;
        textoArmado = texto;
        destinoArmado = (para == null || para.trim().isEmpty())
                ? "eu-mesmo" : para.trim();
        expiraEm = System.currentTimeMillis() + validadeMs;
        concluido = false;
        instancia.etapa = 0;
        instancia.textosAntes = -1;
        instancia.ultimoClique = 0;
        instancia.armadoEm = System.currentTimeMillis();
        instancia.primeiroCliqueEm = 0;
        instancia.viuSinalReal = false;
        instancia.ultimoCarregandoEm = 0;
        instancia.tentativasEscrita = 0;
        instancia.tentativasEnviar = 0;
        instancia.enviandoDesde = 0;
        instancia.conferindoDesde = 0;
        instancia.campoAchado = false;
        instancia.textoEntrou = false;
        instancia.botaoAchado = false;
        instancia.copiaAnterior = null;
        instancia.copiaGuardada = false;
        instancia.ultimoAvisoTexto = "";
        instancia.saidasConfiguracoes = 0;
        instancia.ultimaSaidaConfiguracoes = 0;
        instancia.voltasConversaErrada = 0;
        instancia.campoSemCabecalhoDesde = 0;
        instancia.tentativasCliqueConversa = 0;
        instancia.ultimaEscritaEm = 0;
        instancia.ultimoToqueEnviarEm = 0;
        instancia.toquesFocoCampo = 0;
        instancia.ticksSemMudanca = 0;
        instancia.agendarTentativa(0);
        return true;
    }

    /** Arma o teclado da Angel para UMA digitação autorizada. */
    public static boolean armarDigitar(String texto, long validadeMs) {
        if (instancia == null || texto == null || texto.trim().isEmpty())
            return false;
        textoDigitar = texto;
        digitarExpiraEm = System.currentTimeMillis() + validadeMs;
        digitarConcluido = false;
        instancia.tentativasDigitar = 0;
        instancia.copiaAnterior = null;
        instancia.copiaGuardada = false;
        instancia.ultimoAvisoTexto = "";
        // Prazo vale mesmo sem evento novo na tela.
        instancia.relogio.postDelayed(() -> {
            if (!digitarConcluido
                    && System.currentTimeMillis() > digitarExpiraEm) {
                instancia.terminarDigitar(false, "o prazo para "
                        + "digitar acabou antes de você tocar num "
                        + "campo; não escrevi nada em aplicativo "
                        + "nenhum");
            }
        }, validadeMs + 200);
        return true;
    }

    public static void desarmarDigitar() {
        digitarConcluido = true;
        textoDigitar = "";
        digitarExpiraEm = 0;
    }

    public static void desarmar() {
        concluido = true;
        textoArmado = "";
        expiraEm = 0;
    }

    @Override
    protected void onServiceConnected() {
        instancia = this;
    }

    @Override
    public void onDestroy() {
        if (instancia == this) instancia = null;
        super.onDestroy();
    }

    @Override
    public void onInterrupt() { }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent evento) {
        if (evento == null || evento.getPackageName() == null) return;
        String pacote = evento.getPackageName().toString();
        if (!digitarConcluido
                && !"br.lucas.navegadordinamico".equals(pacote)) {
            // Teclado da Angel armado pelo "Permitir agora": só
            // digita no campo focado, uma vez, sem enviar nada.
            agendarDigitar(5);
            return;
        }
        if (concluido) return;
        // Envio do WhatsApp: só dentro do próprio navegador.
        if (!"br.lucas.navegadordinamico".equals(pacote)) return;
        agendarTentativa(5);
    }

    private void agendarDigitar(long atrasoMs) {
        if (tentandoDigitar) return;
        tentandoDigitar = true;
        relogio.postDelayed(() -> {
            tentandoDigitar = false;
            tentarDigitar();
        }, atrasoMs);
    }

    private void terminarDigitar(boolean sucesso, String motivo) {
        if (digitarConcluido) return;
        digitarConcluido = true;
        restaurarCopia();
        textoDigitar = "";
        if (ouvinte != null) ouvinte.resultado(sucesso, motivo);
    }

    /**
     * Teclado da Angel (2.0.23): escreve o texto exato aprovado no
     * campo focado do aplicativo aberto e para aí — nunca toca em
     * enviar. No WhatsApp, confere o cabeçalho da conversa dele com
     * ele mesmo antes; outra conversa, não escreve nada. Rascunho
     * dele nunca é apagado: o texto entra depois do que já houver.
     */
    private void tentarDigitar() {
        if (digitarConcluido) return;
        if (System.currentTimeMillis() > digitarExpiraEm) {
            terminarDigitar(false, "o prazo para digitar acabou "
                    + "antes de você tocar num campo; não escrevi "
                    + "nada em aplicativo nenhum");
            return;
        }
        AccessibilityNodeInfo raiz = getRootInActiveWindow();
        if (raiz == null) { agendarDigitar(300); return; }
        try {
            CharSequence pacoteCs = raiz.getPackageName();
            String pacote = pacoteCs == null ? "" : pacoteCs.toString();
            if ("br.lucas.navegadordinamico".equals(pacote)) {
                agendarDigitar(300);
                return;
            }
            List<AccessibilityNodeInfo> todos = new ArrayList<>();
            coletar(raiz, todos, 0);
            boolean whatsapp = pacote.startsWith("com.whatsapp");
            if (whatsapp && cabecalhoEuMesmo(todos) == null) {
                // WhatsApp só na conversa dele com ele mesmo.
                avisar("abra a conversa com você mesmo e toque "
                        + "no campo de mensagem…");
                agendarDigitar(400);
                return;
            }
            AccessibilityNodeInfo campo = raiz.findFocus(
                    AccessibilityNodeInfo.FOCUS_INPUT);
            if (campo == null || !campo.isEditable()) {
                campo = null;
                for (AccessibilityNodeInfo no : todos) {
                    if (no.isEditable() && no.isFocused()) {
                        campo = no;
                        break;
                    }
                }
            }
            if (campo == null) {
                avisar("toque no campo onde quer o texto…");
                agendarDigitar(400);
                return;
            }
            String atual = textoDoCampo(campo);
            if (atual.contains(textoDigitar.trim())) {
                terminarDigitar(true, "");
                return;
            }
            String novoTexto = atual.isEmpty() ? textoDigitar
                    : atual + " " + textoDigitar;
            tentativasDigitar++;
            avisar("digitando no campo…");
            maoNoNo(campo, false);
            campo.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
            if (tentativasDigitar == 1 || tentativasDigitar == 3) {
                Bundle args = new Bundle();
                args.putCharSequence(AccessibilityNodeInfo
                        .ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                        novoTexto);
                campo.performAction(
                        AccessibilityNodeInfo.ACTION_SET_TEXT, args);
            } else if (tentativasDigitar == 2
                    || tentativasDigitar == 4) {
                guardarCopiaAtual();
                try {
                    ClipboardManager cm = (ClipboardManager)
                            getSystemService(
                                    Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(
                            ClipData.newPlainText(
                                    "texto da Angel", textoDigitar));
                } catch (Throwable ignorado) { }
                campo.performAction(
                        AccessibilityNodeInfo.ACTION_FOCUS);
                campo.performAction(AccessibilityNodeInfo.ACTION_PASTE);
            } else {
                terminarDigitar(false, "tentei digitar de quatro "
                        + "jeitos e o aplicativo não deixou o texto "
                        + "entrar no campo; não enviei nada");
                return;
            }
            agendarDigitar(180);
        } catch (Throwable erro) {
            agendarDigitar(400);
        }
    }

    // 2.0.27 (pesquisa 29/12): ticks adaptativos. O gargalo nunca
    // foi os 5ms da fila; eram as esperas fixas de 120-650ms entre
    // cada passo. Agora: evento de acessibilidade acorda em 5ms,
    // e o relógio de reserva anda 40 -> 80 -> 160 -> 320ms
    // (cresce só enquanto nada muda na tela).
    private int ticksSemMudanca = 0;
    private long tickAdaptativo() {
        long[] escada = {40, 80, 160, 320};
        long t = escada[Math.min(ticksSemMudanca, escada.length - 1)];
        ticksSemMudanca++;
        return t;
    }

    private void agendarTentativa(long atrasoMs) {
        if (atrasoMs == 120) atrasoMs = tickAdaptativo();
        long desdeUltima = System.currentTimeMillis() - ultimaLeituraEm;
        if (desdeUltima < 90) atrasoMs = Math.max(atrasoMs, 90 - desdeUltima);
        if (tentando) return;
        tentando = true;
        relogio.postDelayed(() -> {
            tentando = false;
            tentar();
        }, atrasoMs);
    }

    private void avisar(String texto) {
        // 2.0.18: passo repetido igual não entra de novo (o vídeo
        // dele mostrou o mesmo aviso cinco vezes no diagnóstico).
        if (texto.equals(ultimoAvisoTexto)) return;
        long agora = System.currentTimeMillis();
        if (agora - ultimoAviso < 250) return;
        ultimoAviso = agora;
        ultimoAvisoTexto = texto;
        if (ouvinte != null) ouvinte.progresso(texto);
    }

    private void terminar(boolean sucesso, String motivo) {
        if (concluido) return;
        concluido = true;
        // 2.0.27: nada pendente pode reacender a faixa azul depois
        // de concluir (print 29/12 15:16: "esperando o WhatsApp
        // abrir…" ficou na tela depois do oi enviado).
        relogio.removeCallbacksAndMessages(null);
        restaurarCopia();
        textoArmado = "";
        if (ouvinte != null) ouvinte.resultado(sucesso, motivo);
    }

    /** Tela de carregamento do WhatsApp Web desenhada na tela? */
    static boolean rotuloCarregando(String rotulo) {
        String r = normalizar(rotulo);
        return r.contains("criptografia de ponta a ponta")
                || r.contains("end-to-end encrypted")
                || r.contains("carregando suas conversas")
                || r.contains("loading your chats")
                || r.contains("conectando ao whatsapp")
                || r.contains("connecting to whatsapp");
    }

    private boolean whatsAppCarregando(
            List<AccessibilityNodeInfo> todos) {
        for (AccessibilityNodeInfo no : todos) {
            if (rotuloCarregando(rotulo(no))) return true;
            CharSequence classe = no.getClassName();
            if (classe != null
                    && classe.toString().contains("ProgressBar")) {
                Rect limites = new Rect();
                no.getBoundsInScreen(limites);
                if (limites.width() > 0 && limites.height() > 0)
                    return true;
            }
        }
        return false;
    }

    private void tentar() {
        if (concluido) return;
        if (System.currentTimeMillis() > expiraEm) {
            terminar(false, "o prazo do envio acabou antes de "
                    + "confirmar a mensagem na conversa com você "
                    + "mesmo");
            return;
        }
        AccessibilityNodeInfo raiz = getRootInActiveWindow();
        if (raiz == null) {
            avisar("esperando o WhatsApp abrir…");
            agendarTentativa(120);
            return;
        }
        ultimaLeituraEm = System.currentTimeMillis();
        try {
            List<AccessibilityNodeInfo> todos;
            if (arvoreCache != null
                    && ultimaLeituraEm - arvoreCacheEm < 90) {
                todos = arvoreCache;
            } else {
                todos = new ArrayList<>();
                coletar(raiz, todos, 0);
                arvoreCache = todos;
                arvoreCacheEm = ultimaLeituraEm;
            }
            // Tela de Configurações (Perfil/Conta/Privacidade) NÃO
            // é conversa: reconhece, volta para a lista de
            // conversas e continua o envio, sem pedir nada.
            if (telaConfiguracoes(todos)) {
                sairDasConfiguracoes(todos);
                return;
            }
            AccessibilityNodeInfo campo = campoMensagem(todos);
            AccessibilityNodeInfo cabecalho = cabecalhoEuMesmo(todos);
            AccessibilityNodeInfo conversa = conversaEuMesmo(todos);
            if (conversa != null || campo != null || cabecalho != null)
                viuSinalReal = true;
            // Tela vazia/preta (print do Lucas 23:54): sem a conversa
            // com ele mesmo, sem campo e sem cabeçalho, não clica no
            // nada. Espera a recuperação da página e, se a tela não
            // voltar, falha explicando para o navegador recuperar.
            if (!viuSinalReal) {
                long agoraEspera = System.currentTimeMillis();
                if (whatsAppCarregando(todos)) {
                    // Carregando de verdade: espera terminar, sem
                    // declarar falha e sem recuperação recarregando
                    // a página no meio do carregamento.
                    ultimoCarregandoEm = agoraEspera;
                    avisar("WhatsApp carregando, esperando "
                            + "terminar…");
                    if (agoraEspera - armadoEm > 90000) {
                        terminar(false, "o WhatsApp ficou "
                                + "carregando e não terminou de "
                                + "abrir; não cliquei em ninguém "
                                + "nem enviei");
                    } else {
                        agendarTentativa(300);
                    }
                    return;
                }
                avisar("esperando o WhatsApp abrir…");
                // Só é tela vazia/preta de verdade se nada desenhou
                // e também não estava carregando há pouco.
                if (agoraEspera - armadoEm > 40000
                        && agoraEspera - ultimoCarregandoEm > 20000) {
                    terminar(false, "a tela do WhatsApp ficou "
                            + "vazia ou preta, sem a conversa com "
                            + "você mesmo aparecer; não "
                            + "cliquei no nada");
                } else {
                    agendarTentativa(120);
                }
                return;
            }
            // Tocou de todos os jeitos e a conversa não abriu
            // (cabeçalho nunca apareceu e a linha dele continua na
            // lista): falha curta e rápida, com TENTAR DE NOVO,
            // nunca quase um minuto parado no mesmo aviso (vídeo
            // 29/12 01:06). Carregando de verdade não conta.
            if (etapa == 1 && primeiroCliqueEm > 0
                    && cabecalho == null && conversa != null
                    && !whatsAppCarregando(todos)
                    && tentativasCliqueConversa >= 6
                    && System.currentTimeMillis() - ultimoClique
                            > 1500) {
                terminar(false, "toquei na conversa com você "
                        + "mesmo de vários jeitos e ela não abriu; "
                        + "não escrevi nem enviei nada");
                return;
            }

            campoAchado = campo != null;
            if (campo != null && cabecalho != null) {
                // Conversa com ele mesmo já aberta na frente (print
                // 29/12 00:10): direto ao campo, escrevendo e
                // enviando. Nada de clicar em configurações, nos
                // três pontinhos, no cabeçalho ou em voltar.
                if (etapa == 3) conferir(campo, todos);
                else if (etapa == 2) tocarEnviar(todos);
                else escrever(campo, todos);
                return;
            }
            if (campo != null && cabecalho == null && conversa != null
                    && etapa == 0) {
                // 2.0.18 (vídeo 29/12 00:21): campo achado, cabeçalho
                // não confirmado e a Angel esperando à toa com a tela
                // desenhada. Se a conversa dele mesmo está visível na
                // lista, clica nela direto e abre a conversa certa —
                // nunca no cabeçalho nem em configurações.
                tentarAbrirConversa(conversa);
                return;
            }
            if (campo != null && cabecalho == null && conversa == null
                    && etapa != 2 && etapa != 3) {
                // Conversa aberta sem o cabeçalho dele mesmo e sem
                // a linha dele na lista: pode ter aberto outra
                // conversa (ex.: Tereza). Dá uma folga para o
                // cabeçalho desenhar; confirmando que é outra
                // pessoa, volta para a lista sem escrever nada e
                // clica no nome certo de novo. Nunca envia para
                // outra pessoa.
                long agoraErrada = System.currentTimeMillis();
                if (campoSemCabecalhoDesde == 0)
                    campoSemCabecalhoDesde = agoraErrada;
                if (agoraErrada - campoSemCabecalhoDesde > 2500
                        && cabecalhoOutraConversa(todos) != null) {
                    voltarDaConversaErrada();
                    return;
                }
            } else {
                campoSemCabecalhoDesde = 0;
            }
            if (etapa == 2 && cabecalho != null) {
                // 2.0.25: texto já entrou; com o teclado aberto o
                // campo pode sumir da leitura, mas o botão de
                // enviar continua acima do teclado. Direto a ele.
                tocarEnviar(todos);
                return;
            }
            if (etapa == 3 && cabecalho != null) {
                conferir(campo, todos);
                return;
            }
            if (campo != null || cabecalho != null) {
                // Conversa aberta, mas cabeçalho ainda não
                // confirmado ou campo ainda desenhando: espera sem
                // clicar em nada (clicar no cabeçalho abriria as
                // configurações da conversa, o que ele proibiu).
                avisar("conversa aberta, confirmando o cabeçalho "
                        + "antes de escrever…");
                if (System.currentTimeMillis() - armadoEm > 18000) {
                    terminar(false, "campo de "
                            + "mensagem achado? "
                            + (campo != null ? "sim" : "não")
                            + "; cabeçalho da conversa com você "
                            + "mesmo confirmado? "
                            + (cabecalho != null ? "sim" : "não")
                            + "; texto entrou? não; botão de "
                            + "enviar achado? não; não cliquei em "
                            + "configurações nem enviei");
                } else {
                    agendarTentativa(120);
                }
                return;
            }
            if (etapa == 2) { tocarEnviar(todos); return; }
            if (etapa == 3) { conferir(campo, todos); return; }
            // Etapa 0: clicar na conversa com ele mesmo na lista.
            AccessibilityNodeInfo linha = conversa;
            if (linha == null) {
avisar("procurando a conversa com " + destinoRotulo() + "…");
                agendarTentativa(120);
                return;
            }
            tentarAbrirConversa(linha);
        } catch (Throwable erro) {
            avisar("tropecei aqui (" + erro + "), tentando de novo…");
            agendarTentativa(300);
        }
    }

    private String diagnosticoCampo() {
        return "campo de mensagem achado? " + (campoAchado ? "sim" : "não")
                + "; texto entrou no campo? " + (textoEntrou ? "sim" : "não")
                + "; botão de enviar achado? " + (botaoAchado ? "sim" : "não");
    }

    private void guardarCopiaAtual() {
        if (copiaGuardada) return;
        copiaGuardada = true;
        try {
            ClipboardManager cm = (ClipboardManager)
                    getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip()
                    && cm.getPrimaryClip() != null
                    && cm.getPrimaryClip().getItemCount() > 0) {
                copiaAnterior = cm.getPrimaryClip().getItemAt(0)
                        .coerceToText(this);
            }
        } catch (Throwable ignorado) { }
    }

    private void restaurarCopia() {
        if (!copiaGuardada) return;
        copiaGuardada = false;
        try {
            ClipboardManager cm = (ClipboardManager)
                    getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && copiaAnterior != null) {
                cm.setPrimaryClip(ClipData.newPlainText(
                        "texto do Lucas", copiaAnterior));
            }
        } catch (Throwable ignorado) { }
        copiaAnterior = null;
    }

    private void escrever(AccessibilityNodeInfo campo,
            List<AccessibilityNodeInfo> todos) {
        // Cabeçalho já conferido por quem chamou. Rascunho dele: não mexe.
        String atual = textoDoCampo(campo);
        if (!atual.isEmpty() && !atual.contains(textoArmado.trim())) {
            terminar(false, "já havia um texto escrito "
                    + "no campo da conversa, então não mexi no seu "
                    + "rascunho nem enviei");
            return;
        }
        if (textosAntes < 0) textosAntes = contarTexto(todos);
        if (atual.contains(textoArmado.trim())) {
            textoEntrou = true;
            etapa = 2;
            tocarEnviar(todos);
            return;
        }
        // 2.0.25 (Lucas 29/12 14:48): o teclado abria e nada era
        // digitado. Causas: o "campo" achado era só o rótulo
        // "Digite uma mensagem" (não editável), onde definir
        // texto/colar não fazem nada; e as quatro tentativas eram
        // queimadas em ~500ms, antes de o campo de verdade e o
        // teclado assentarem. Agora: campo não editável recebe um
        // toque de verdade para focar e espera o editável
        // aparecer; cada jeito de escrever é espaçado (650ms) e
        // conferido relendo o campo.
        if (!campo.isEditable()) {
            toquesFocoCampo++;
            if (toquesFocoCampo > 6) {
                terminar(false, "toquei no campo de mensagem "
                        + "várias vezes e o campo editável não "
                        + "apareceu (o teclado abriu, mas o texto "
                        + "não tinha onde entrar). "
                        + diagnosticoCampo());
                return;
            }
            avisar("conversa aberta, tocando no campo…");
            clicar(campo);
            etapa = 1;
            agendarTentativa(150);
            return;
        }
        long agoraEscrita = System.currentTimeMillis();
        if (agoraEscrita - ultimaEscritaEm < 180) {
            agendarTentativa(180 - (agoraEscrita - ultimaEscritaEm));
            return;
        }
        ultimaEscritaEm = agoraEscrita;
        tentativasEscrita++;
        avisar("conversa aberta, escrevendo…");
        maoNoNo(campo, false);
        campo.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
        if (tentativasEscrita == 1 || tentativasEscrita == 3
                || tentativasEscrita == 5) {
            Bundle args = new Bundle();
            args.putCharSequence(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    textoArmado);
            campo.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args);
        } else if (tentativasEscrita == 2
                || tentativasEscrita == 4
                || tentativasEscrita == 6) {
            // Colar de verdade: texto exato na área de transferência
            // (guardando e devolvendo o que ele tinha copiado),
            // toque no campo para focar e ação de colar.
            guardarCopiaAtual();
            try {
                ClipboardManager cm = (ClipboardManager)
                        getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText(
                        "mensagem da Angel", textoArmado));
            } catch (Throwable ignorado) { }
            clicar(campo);
            campo.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
            campo.performAction(AccessibilityNodeInfo.ACTION_PASTE);
        } else {
            textoEntrou = false;
            terminar(false, "tentei escrever de "
                    + "seis jeitos (definir texto e colar, três "
                    + "vezes cada, com espera entre eles) e o "
                    + "WhatsApp não deixou o texto entrar no "
                    + "campo. " + diagnosticoCampo()
                    + " (com o campo vazio, o botão de enviar não "
                    + "aparece). Não cliquei em configurações nem "
                    + "enviei para ninguém");
            return;
        }
        etapa = 1;
        agendarTentativa(60);
    }

    private void tocarEnviar(List<AccessibilityNodeInfo> todos) {
        AccessibilityNodeInfo campo = campoMensagem(todos);
        campoAchado = campo != null;
        String atual = campo == null ? "" : textoDoCampo(campo);
        if (!atual.contains(textoArmado.trim())) {
            if (atual.isEmpty() && textoEntrou
                    && tentativasEnviar > 0) {
                // 2.0.28: já digitou e tocou em enviar e o campo
                // esvaziou = enviou. Conferir, nunca reescrever
                // (era duplicar/falhar a segunda vez, vídeo 15:28).
                etapa = 3;
                if (conferindoDesde == 0)
                    conferindoDesde = System.currentTimeMillis();
                conferir(campo, todos);
                return;
            }
            if (atual.isEmpty()) {
                textoEntrou = false;
                etapa = 1;
                agendarTentativa(300);
                return;
            }
            terminar(false, "o campo ficou com outro "
                    + "texto, então não mexi no seu rascunho nem "
                    + "enviei. " + diagnosticoCampo());
            return;
        }
        textoEntrou = true;
        long agoraEnviar = System.currentTimeMillis();
        if (agoraEnviar - ultimoToqueEnviarEm < 200) {
            agendarTentativa(200 - (agoraEnviar - ultimoToqueEnviarEm));
            return;
        }
        ultimoToqueEnviarEm = agoraEnviar;
        if (enviandoDesde == 0)
            enviandoDesde = System.currentTimeMillis();
        AccessibilityNodeInfo botao = botaoEnviar(todos);
        botaoAchado = botao != null;
        avisar("enviando…");
        if (botao != null) {
            tentativasEnviar++;
            clicar(botao);
        } else {
            // Com o texto no campo, o botão do canto inferior
            // direito é o Enviar (o microfone vira enviar). Toque
            // por gesto nesse canto, longe de configurações.
            AccessibilityNodeInfo canto = botaoCantoInferiorDireito(todos);
            if (canto == null) {
                if (System.currentTimeMillis() - enviandoDesde > 8000) {
                    terminar(false, "o texto entrou, "
                            + "mas o botão de enviar não apareceu. "
                            + diagnosticoCampo());
                } else {
                    agendarTentativa(120);
                }
                return;
            }
            botaoAchado = true;
            tentativasEnviar++;
            clicar(canto);
        }
        etapa = 3;
        conferindoDesde = System.currentTimeMillis();
        agendarTentativa(40);
    }

    private void conferir(AccessibilityNodeInfo campo,
            List<AccessibilityNodeInfo> todos) {
        String atual = campo == null ? "" : textoDoCampo(campo);
        boolean campoVazio = atual.isEmpty();
        int agora = contarTexto(todos);
        if (campoVazio && textosAntes >= 0 && agora > textosAntes) {
            terminar(true, "");
            return;
        }
        if (campoVazio && textosAntes == 0 && agora >= 1) {
            terminar(true, "");
            return;
        }
        // Pedido dele envia sempre (29/12 00:47): mesmo já havendo
        // mensagem igual na conversa, este envio novo conta. Campo
        // vazio depois de tocar em enviar, com a mensagem na
        // conversa, é sucesso — nunca "já foi enviado, pulei".
        if (campoVazio && tentativasEnviar > 0 && agora >= 1) {
            terminar(true, "");
            return;
        }
        if (atual.contains(textoArmado.trim())
                && tentativasEnviar < 5) {
            // Toque não enviou: tenta o botão de novo, sem duplicar
            // (o texto continua no campo, nada foi enviado ainda).
            etapa = 2;
            agendarTentativa(120);
            return;
        }
        if (campoVazio && tentativasEnviar > 0
                && conferindoDesde > 0
                && System.currentTimeMillis() - conferindoDesde > 2500) {
            terminar(true, "");
            return;
        }
        if (conferindoDesde > 0
                && System.currentTimeMillis() - conferindoDesde > 6000) {
            terminar(false, "toquei em enviar, mas "
                    + "não confirmei a mensagem nova na conversa. "
                    + diagnosticoCampo());
            return;
        }
        avisar("enviando… conferindo a mensagem na conversa");
        agendarTentativa(150);
    }

    // ---------- leitura mínima da tela (só os sinais necessários) ----------

    private void coletar(AccessibilityNodeInfo no,
            List<AccessibilityNodeInfo> saida, int profundidade) {
        if (no == null || profundidade > 32 || saida.size() > 1500) return;
        saida.add(no);
        for (int i = 0; i < no.getChildCount(); i++) {
            coletar(no.getChild(i), saida, profundidade + 1);
        }
    }

    private static String rotulo(AccessibilityNodeInfo no) {
        StringBuilder b = new StringBuilder();
        if (no.getText() != null) b.append(no.getText());
        if (no.getContentDescription() != null) {
            if (b.length() > 0) b.append(' ');
            b.append(no.getContentDescription());
        }
        return b.toString().replaceAll("\\s+", " ").trim();
    }

    private static String normalizar(String texto) {
        String semAcento = Normalizer.normalize(
                texto == null ? "" : texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return semAcento.toLowerCase().replaceAll("\\s+", " ").trim();
    }

    /** Mesmo sinal da parte interna: nome terminando em "(você)". */
    static boolean nomeEhEuMesmo(String nome) {
        String n = normalizar(nome);
        if (n.isEmpty() || n.length() > 200) return false;
        if (n.equals("voce") || n.equals("you")
                || n.equals("(voce)") || n.equals("(you)")) return true;
        if (n.endsWith("(voce)") || n.endsWith("(you)")) return true;
        // 2.0.18: na árvore de acessibilidade o rótulo da linha e do
        // cabeçalho vem juntado com data e prévia, ex.:
        // "@lucasdsssoa... (você) quinta-feira https://github.com/..."
        // — o "(você)" fica no meio, não no fim. Vale como sinal em
        // rótulo curto de linha/cabeçalho (quem chama limita o
        // tamanho e a posição na tela).
        if (n.length() <= 200 && (n.contains(" (voce)")
                || n.contains(" (you)"))) return true;
        return n.contains("mensagem para voce mesmo")
                || n.contains("mensagens para voce mesmo")
                || n.contains("message yourself")
                || n.contains("conversa com voce mesmo")
                // Subtítulo do cabeçalho no print de 29/12 00:10.
                || n.contains("mensagens para mim")
                || n.contains("mensagem para mim");
    }

    /** Alvo dentro da coluna estreita da esquerda (barra de ícones)? */
    static boolean naBarraLateral(int centroX, int larguraTela) {
        // A barra lateral de ícones/avatar do WhatsApp Web ocupa a
        // coluna estreita da esquerda. Linha da lista de conversas,
        // campo e botão de enviar ficam à direita dela.
        return larguraTela > 0 && centroX < larguraTela * 0.18;
    }

    /** Rótulo da tela de Configurações do WhatsApp Web? */
    static boolean rotuloConfiguracoes(String rotulo) {
        String r = normalizar(rotulo);
        return r.equals("perfil") || r.equals("conta")
                || r.equals("privacidade") || r.equals("profile")
                || r.equals("account") || r.equals("privacy");
    }

    private boolean telaConfiguracoes(
            List<AccessibilityNodeInfo> todos) {
        // Perfil + Conta + Privacidade juntos só existem nas
        // Configurações (print 29/12 00:47). Com campo de mensagem
        // visível é conversa aberta, nunca configurações.
        if (campoMensagem(todos) != null) return false;
        int achados = 0;
        for (AccessibilityNodeInfo no : todos) {
            if (rotuloConfiguracoes(rotulo(no))) achados++;
        }
        return achados >= 3;
    }

    private void sairDasConfiguracoes(
            List<AccessibilityNodeInfo> todos) {
        long agora = System.currentTimeMillis();
        etapa = 0;
        primeiroCliqueEm = 0;
        ultimoClique = 0;
        if (agora - ultimaSaidaConfiguracoes < 2500) {
            agendarTentativa(300);
            return;
        }
        ultimaSaidaConfiguracoes = agora;
        saidasConfiguracoes++;
        if (saidasConfiguracoes > 4) {
            terminar(false, "a tela ficou nas configurações do "
                    + "WhatsApp e não voltou para a lista de "
                    + "conversas; não enviei");
            return;
        }
        avisar("isso é configurações, voltando para as conversas…");
        // Único clique permitido na barra lateral: o ícone de
        // conversas, para sair das configurações. Nunca o avatar.
        AccessibilityNodeInfo icone = iconeConversas(todos);
        if (icone != null) {
            maoNoNo(icone, true);
            AccessibilityNodeInfo atual = icone;
            for (int i = 0; i < 4 && atual != null; i++) {
                if (atual.isClickable() && atual.performAction(
                        AccessibilityNodeInfo.ACTION_CLICK)) break;
                atual = atual.getParent();
            }
        } else {
            performGlobalAction(GLOBAL_ACTION_BACK);
        }
        agendarTentativa(400);
    }

    private AccessibilityNodeInfo iconeConversas(
            List<AccessibilityNodeInfo> todos) {
        int altura = getResources().getDisplayMetrics().heightPixels;
        int largura = getResources().getDisplayMetrics().widthPixels;
        for (AccessibilityNodeInfo no : todos) {
            String r = normalizar(rotulo(no));
            if (!r.equals("conversas") && !r.equals("chats")
                    && !r.startsWith("conversas ")
                    && !r.startsWith("chats ")) continue;
            Rect limites = new Rect();
            no.getBoundsInScreen(limites);
            // Ícone da barra lateral: coluna estreita, parte de
            // cima, pequeno. O item "Conversas" das configurações
            // é linha larga à direita e nunca serve aqui.
            if (naBarraLateral(limites.centerX(), largura)
                    && limites.top < altura * 0.35
                    && limites.width() > 0
                    && limites.width() < largura * 0.25)
                return no;
        }
        return null;
    }

    /**
     * O rótulo confere com o destino? "eu-mesmo" usa o sinal
     * "(você)"; outra pessoa exige nome igual ou começando pelo
     * nome pedido (rótulo de linha/cabeçalho pode vir juntado
     * com data/prévia, por isso o começo). Nunca conversa errada.
     */
    static boolean destinoConfere(String destino, String rotulo) {
        if (destino == null || destino.equalsIgnoreCase("eu-mesmo"))
            return nomeEhEuMesmo(rotulo);
        String alvo = normalizar(destino);
        String n = normalizar(rotulo);
        if (alvo.isEmpty() || n.isEmpty() || n.length() > 200)
            return false;
        if (n.equals(alvo) || n.startsWith(alvo + " ")
                || n.startsWith(alvo + "...")) return true;
        // Nome truncado na tela: "Tereza Lea..." para "Tereza Leandro".
        String semReticencias = n.replace("...", "").trim();
        return semReticencias.length() >= 4
                && alvo.startsWith(semReticencias);
    }

    private String destinoRotulo() {
        return "eu-mesmo".equals(destinoArmado)
                ? "você mesmo" : destinoArmado;
    }

    private AccessibilityNodeInfo conversaEuMesmo(
            List<AccessibilityNodeInfo> todos) {
        int altura = getResources().getDisplayMetrics().heightPixels;
        int largura = getResources().getDisplayMetrics().widthPixels;
        for (AccessibilityNodeInfo no : todos) {
            String r = rotulo(no);
            if (r.length() > 200 || !destinoConfere(destinoArmado, r)) continue;
            Rect limites = new Rect();
            no.getBoundsInScreen(limites);
            if (limites.width() <= 0 || limites.height() <= 0)
                continue;
            // Linha da lista fica abaixo do cabeçalho; nó no topo é
            // cabeçalho, e clicar nele abriria as configurações.
            if (limites.top <= altura * 0.12) continue;
            // Trava dura (print 29/12 00:47): nunca a barra lateral
            // de ícones nem o avatar de perfil do canto inferior
            // esquerdo. A conversa dele mesmo é uma LINHA da lista,
            // larga e à direita da barra lateral.
            if (naBarraLateral(limites.centerX(), largura)) continue;
            if (limites.width() < largura * 0.15) continue;
            return no;
        }
        // Sem reserva: nó fora da lista nunca vira clique.
        return null;
    }

    // 2.0.28 (vídeo 29/12 15:27): layout dividido lista+conversa.
    // Linha do destino SELECIONADA + campo presente = conversa
    // aberta confirmada, mesmo sem cabeçalho exposto.
    private AccessibilityNodeInfo conversaSelecionada(
            List<AccessibilityNodeInfo> todos) {
        if (campoMensagem(todos) == null) return null;
        for (AccessibilityNodeInfo no : todos) {
            if (!(no.isSelected() || no.isChecked())) continue;
            String r = rotulo(no);
            if (r.length() <= 200 && destinoConfere(destinoArmado, r))
                return no;
        }
        return null;
    }

    private AccessibilityNodeInfo cabecalhoEuMesmo(
            List<AccessibilityNodeInfo> todos) {
        AccessibilityNodeInfo selecionada = conversaSelecionada(todos);
        if (selecionada != null) return selecionada;
        int altura = getResources().getDisplayMetrics().heightPixels;
        for (AccessibilityNodeInfo no : todos) {
            String r = rotulo(no);
            if (r.length() > 200 || !destinoConfere(destinoArmado, r)) continue;
            Rect limites = new Rect();
            no.getBoundsInScreen(limites);
            // Cabeçalho fica no topo da conversa aberta, à direita
            // da barra lateral de ícones/avatar.
            int largura = getResources().getDisplayMetrics().widthPixels;
            if (limites.top >= 0 && limites.top < altura * 0.40
                    && !naBarraLateral(limites.centerX(), largura))
                return no;
        }
        return null;
    }

    /** Cabeçalho de OUTRA conversa aberta (nome que não é o dele)? */
    private AccessibilityNodeInfo cabecalhoOutraConversa(
            List<AccessibilityNodeInfo> todos) {
        int altura = getResources().getDisplayMetrics().heightPixels;
        int largura = getResources().getDisplayMetrics().widthPixels;
        for (AccessibilityNodeInfo no : todos) {
            String r = rotulo(no);
            if (r.isEmpty() || r.length() > 80
                    || destinoConfere(destinoArmado, r)) continue;
            String n = normalizar(r);
            if (n.contains("digite uma mensagem")
                    || n.contains("type a message")
                    || n.contains("pesquisar") || n.equals("whatsapp")
                    || n.equals("tudo") || n.equals("nao lidas")
                    || n.contains("criptografia")) continue;
            Rect limites = new Rect();
            no.getBoundsInScreen(limites);
            // Nome no cabeçalho da conversa aberta: faixa do topo,
            // à direita da barra lateral, linha larga e baixa.
            if (limites.top >= altura * 0.08
                    && limites.top < altura * 0.32
                    && limites.height() > 0
                    && limites.height() <= altura * 0.12
                    && limites.width() >= largura * 0.12
                    && !naBarraLateral(limites.centerX(), largura))
                return no;
        }
        return null;
    }

    private void voltarDaConversaErrada() {
        voltasConversaErrada++;
        campoSemCabecalhoDesde = 0;
        etapa = 0;
        primeiroCliqueEm = 0;
        ultimoClique = 0;
        if (voltasConversaErrada > 3) {
            terminar(false, "abriu outra conversa e não consegui "
                    + "voltar para clicar no seu nome; não escrevi "
                    + "nem enviei nada para ninguém");
            return;
        }
        avisar("abriu outra conversa; não escrevi nada, "
                + "voltando para clicar no seu nome…");
        performGlobalAction(GLOBAL_ACTION_BACK);
        agendarTentativa(400);
    }

    /** O ponto está dentro dos limites da linha reconhecida? */
    static boolean pontoDentroDosLimites(int esquerda, int topo,
            int direita, int baixo, int x, int y) {
        return x >= esquerda && x <= direita
                && y >= topo && y <= baixo;
    }

    private AccessibilityNodeInfo campoMensagem(
            List<AccessibilityNodeInfo> todos) {
        int altura = getResources().getDisplayMetrics().heightPixels;
        AccessibilityNodeInfo reserva = null;
        AccessibilityNodeInfo peloRotulo = null;
        for (AccessibilityNodeInfo no : todos) {
            Rect limites = new Rect();
            no.getBoundsInScreen(limites);
            if (limites.width() <= 0 || limites.height() <= 0) continue;
            String r = normalizar(rotulo(no) + " "
                    + (no.getHintText() == null ? "" : no.getHintText()));
            boolean pareceMensagem = r.contains("digite uma mensagem")
                    || r.contains("type a message")
                    || r.contains("mensagem") || r.contains("message");
            // Campo de mensagem fica embaixo; busca fica em cima.
            // 2.0.25: com o teclado aberto o campo sobe para o
            // meio da tela — aceitar a partir de 30% quando o
            // rótulo é o de mensagem, e preferir o editável focado.
            if (no.isEditable()) {
                if (pareceMensagem && no.isFocused()
                        && limites.top > altura * 0.30)
                    return no;
                if (pareceMensagem && limites.top > altura * 0.30
                        && reserva == null)
                    reserva = no;
                else if (limites.top > altura * 0.45
                        && reserva == null)
                    reserva = no;
            } else if (pareceMensagem && limites.top > altura * 0.45
                    && peloRotulo == null) {
                // O motor pode expor o campo só pelo rótulo
                // "Digite uma mensagem", sem marcar editável:
                // focar/tocar nele faz o campo de verdade aparecer
                // na leitura seguinte.
                peloRotulo = no;
            }
        }
        // Editável de verdade sempre antes do só-rótulo (2.0.25).
        return reserva != null ? reserva : peloRotulo;
    }

    /** Botão do canto inferior direito (Enviar com texto no campo). */
    private AccessibilityNodeInfo botaoCantoInferiorDireito(
            List<AccessibilityNodeInfo> todos) {
        int altura = getResources().getDisplayMetrics().heightPixels;
        int largura = getResources().getDisplayMetrics().widthPixels;
        AccessibilityNodeInfo melhor = null;
        int melhorDireita = 0;
        for (AccessibilityNodeInfo no : todos) {
            if (!no.isClickable() || no.isEditable()) continue;
            String r = normalizar(rotulo(no));
            if (r.contains("configur") || r.contains("menu")
                    || r.contains("emoji") || r.contains("anexar")
                    || r.contains("attach") || r.contains("microfone")
                    || r.contains("audio") || r.contains("camera"))
                continue;
            Rect limites = new Rect();
            no.getBoundsInScreen(limites);
            if (limites.top < altura * 0.45
                    || limites.right < largura * 0.70) continue;
            if (limites.right > melhorDireita) {
                melhorDireita = limites.right;
                melhor = no;
            }
        }
        return melhor;
    }

    private AccessibilityNodeInfo botaoEnviar(
            List<AccessibilityNodeInfo> todos) {
        for (AccessibilityNodeInfo no : todos) {
            String r = normalizar(rotulo(no));
            if (r.equals("enviar") || r.equals("send")
                    || r.startsWith("enviar ") || r.startsWith("send "))
                return no;
        }
        return null;
    }

    private String textoDoCampo(AccessibilityNodeInfo campo) {
        if (campo == null) return "";
        if (campo.isShowingHintText()) return "";
        CharSequence t = campo.getText();
        String texto = t == null ? "" : t.toString().trim();
        // 2.0.25: o motor pode expor o placeholder como texto do
        // campo; isso não é rascunho dele nem texto digitado.
        String n = normalizar(texto);
        if (n.equals("digite uma mensagem")
                || n.equals("type a message")
                || n.equals("mensagem") || n.equals("message"))
            return "";
        return texto;
    }

    private int contarTexto(List<AccessibilityNodeInfo> todos) {
        String alvo = textoArmado.replaceAll("\\s+", " ").trim();
        int conta = 0;
        for (AccessibilityNodeInfo no : todos) {
            if (no.isEditable()) continue;
            if (rotulo(no).contains(alvo)) conta++;
        }
        return conta;
    }

    private void maoNoNo(AccessibilityNodeInfo no, boolean toque) {
        if (ouvinte == null || no == null) return;
        Rect limites = new Rect();
        no.getBoundsInScreen(limites);
        if (limites.width() <= 0 || limites.height() <= 0) return;
        ouvinte.maoEm(limites.centerX(), limites.centerY(), toque);
    }

    /**
     * Ponto conferido dentro dos limites do nó reconhecido
     * (2.0.21, print 29/12 00:56): centro do nó, corrigido para
     * dentro dele se cair fora — nunca na linha de baixo nem em
     * outra pessoa. Alvo na barra lateral nunca é clicado.
     * Devolve {x, y, esquerda, topo, largura, altura} ou null.
     */
    private int[] pontoDoNo(AccessibilityNodeInfo no) {
        int largura = getResources().getDisplayMetrics().widthPixels;
        Rect limitesNo = new Rect();
        no.getBoundsInScreen(limitesNo);
        if (limitesNo.width() <= 0 || limitesNo.height() <= 0)
            return null;
        // Trava dura: alvo na coluna estreita da esquerda (barra de
        // ícones/avatar de perfil) nunca é clicado.
        if (naBarraLateral(limitesNo.centerX(), largura)) return null;
        int pontoX = limitesNo.centerX();
        int pontoY = limitesNo.centerY();
        if (!pontoDentroDosLimites(limitesNo.left, limitesNo.top,
                limitesNo.right, limitesNo.bottom, pontoX, pontoY)) {
            int margemX = Math.min(8, limitesNo.width() / 4);
            int margemY = Math.min(6, limitesNo.height() / 4);
            pontoX = Math.max(limitesNo.left + margemX,
                    Math.min(pontoX, limitesNo.right - margemX));
            pontoY = Math.max(limitesNo.top + margemY,
                    Math.min(pontoY, limitesNo.bottom - margemY));
        }
        return new int[] { pontoX, pontoY, limitesNo.left,
                limitesNo.top, limitesNo.width(), limitesNo.height() };
    }

    /**
     * Toque de verdade na tela (2.0.22): gesto despachado entra
     * pelo mesmo caminho do dedo dele — a página recebe
     * pointerdown/pointerup/click reais e a conversa abre. A
     * sobreposição da mãozinha/faixa azul é FLAG_NOT_TOUCHABLE e
     * nunca intercepta esse toque. Se o gesto for recusado ou
     * cancelado, o próximo jeito da escada anda logo em seguida,
     * sem ficar parado no mesmo aviso.
     */
    private boolean gestoToque(int x, int y, long duracaoMs) {
        if (ouvinte != null) ouvinte.maoEm(x, y, true);
        Path caminho = new Path();
        caminho.moveTo(x, y);
        GestureDescription gesto = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(
                        caminho, 0, duracaoMs))
                .build();
        return dispatchGesture(gesto,
                new GestureResultCallback() {
                    @Override
                    public void onCancelled(
                            GestureDescription cancelado) {
                        // Toque recusado: libera o próximo jeito
                        // da escada já, sem espera longa parada.
                        ultimoClique = 0;
                        agendarTentativa(40);
                    }
                }, relogio);
    }

    /** ACTION_CLICK subindo aos pais, com as travas de sempre. */
    private boolean cliqueAcao(AccessibilityNodeInfo no, int[] ponto) {
        int largura = getResources().getDisplayMetrics().widthPixels;
        int altura = getResources().getDisplayMetrics().heightPixels;
        if (ouvinte != null) ouvinte.maoEm(ponto[0], ponto[1], true);
        AccessibilityNodeInfo atual = no;
        for (int i = 0; i < 8 && atual != null; i++) {
            Rect limites = new Rect();
            atual.getBoundsInScreen(limites);
            // Não sobe para pai na barra lateral nem para pai
            // gigante que cubra a tela: era assim que o clique
            // caía no avatar e abria as configurações.
            if (naBarraLateral(limites.centerX(), largura)) break;
            if (limites.width() > largura * 0.95
                    && limites.height() > altura * 0.6)
                break;
            // Pai que não contém o ponto da linha, ou muito mais
            // alto que ela (lista inteira), não recebe o clique.
            if (!pontoDentroDosLimites(limites.left, limites.top,
                    limites.right, limites.bottom, ponto[0], ponto[1]))
                break;
            if (limites.height() > ponto[5] * 4) break;
            if (atual.isClickable()
                    && atual.performAction(
                            AccessibilityNodeInfo.ACTION_CLICK)) {
                return true;
            }
            atual = atual.getParent();
        }
        return false;
    }

    /**
     * Abrir a conversa dele mesmo em escada conferida (2.0.22,
     * vídeo 29/12 01:06): gesto de toque real primeiro; se a
     * conversa não abrir em poucos segundos, próximo jeito —
     * toque mais firme sobre o nome, clique de ação, gesto de
     * novo. Cada jeito aparece na faixa azul; nada de ficar
     * parado no mesmo aviso. Quem chama confere o cabeçalho
     * antes de escrever, como sempre.
     */
    private void tentarAbrirConversa(AccessibilityNodeInfo linha) {
        long agora = System.currentTimeMillis();
        etapa = 1;
        if (agora - ultimoClique < 700) {
            agendarTentativa(120);
            return;
        }
        int[] ponto = pontoDoNo(linha);
        if (ponto == null) {
            agendarTentativa(120);
            return;
        }
        ultimoClique = agora;
        if (primeiroCliqueEm == 0) primeiroCliqueEm = agora;
        tentativasCliqueConversa++;
        switch (tentativasCliqueConversa) {
            case 1:
                avisar("tocando na conversa com você mesmo…");
                // 2.0.28: ACTION_CLICK no pai clicável primeiro
                // (instantâneo); gesto real logo em seguida se
                // não abrir (escada de 350ms, sem 9s parado).
                if (!cliqueAcao(linha, ponto))
                    gestoToque(ponto[0], ponto[1], 40);
                break;
            case 2:
                avisar("a conversa não abriu; tocando de novo, "
                        + "mais firme, no seu nome…");
                // Sobre o nome dele, à esquerda do centro da
                // linha, ainda dentro dos limites dela.
                int nomeX = ponto[2] + (int) (ponto[4] * 0.38);
                if (!gestoToque(nomeX, ponto[1], 100))
                    cliqueAcao(linha, ponto);
                break;
            case 3:
                avisar("a conversa não abriu; clicando de outro "
                        + "jeito no seu nome…");
                if (!cliqueAcao(linha, ponto))
                    gestoToque(ponto[0], ponto[1], 40);
                break;
            default:
                avisar("a conversa não abriu; tocando uma última "
                        + "vez no seu nome…");
                gestoToque(ponto[0], ponto[1], 70);
                break;
        }
        agendarTentativa(60);
    }

    private void clicar(AccessibilityNodeInfo no) {
        int[] ponto = pontoDoNo(no);
        if (ponto == null) return;
        // 2.0.28: ACTION_CLICK no pai clicável primeiro
        // (instantâneo, não depende de coordenadas/teclado);
        // gesto real de reserva. Quem chama confere o efeito e
        // repete em escada curta se nada acontecer.
        if (!cliqueAcao(no, ponto))
            gestoToque(ponto[0], ponto[1], 40);
    }
}
