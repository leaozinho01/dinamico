package br.lucas.navegadordinamico;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.app.KeyguardManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.InputType;
import android.util.Base64;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.URLUtil;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;
import org.mozilla.geckoview.AllowOrDeny;
import org.mozilla.geckoview.Autocomplete;
import org.mozilla.geckoview.GeckoPreferenceController;
import org.mozilla.geckoview.GeckoResult;
import org.mozilla.geckoview.GeckoRuntime;
import org.mozilla.geckoview.GeckoRuntimeSettings;
import org.mozilla.geckoview.GeckoSession;
import org.mozilla.geckoview.GeckoSessionSettings;
import org.mozilla.geckoview.GeckoView;
import org.mozilla.geckoview.MediaSession;
import org.mozilla.geckoview.StorageController;
import org.mozilla.geckoview.WebExtension;
import org.mozilla.geckoview.WebExtensionController;
import org.mozilla.geckoview.WebResponse;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Navegador Dinâmico 2.0.2 — motor GeckoView (o motor do Firefox).
 *
 * Troca de motor pedida e aprovada pelo Lucas: o Google só aceita login em
 * navegador completo e seguro, não em WebView embutida (política de
 * navegadores seguros, desde 2021). Com o Gecko, o login da conta Google
 * acontece dentro do próprio navegador, sem outro aplicativo, e as
 * extensões rodam pelo suporte nativo a WebExtensions, com selo de
 * compatibilidade (✅ funciona no celular, ⚠️ funciona em parte,
 * 💻 só no computador) calculado do manifesto de cada uma.
 *
 * Mantém: Startpage padrão, Muse (Meta) padrão e outros assistentes,
 * LGPD, modo escuro do próprio motor, vídeo em segundo plano com play na
 * notificação, cookies/logins lembrados pelo perfil do Gecko, cofre de
 * senhas, cópia de segurança, temas e página inicial com ícones originais.
 * Mesmo pacote e mesma assinatura: instala por cima da 1.2.x sem perder
 * configurações, favoritos, histórico e senhas. Android 8.0+ (exigência
 * do GeckoView atual).
 */
public class MainActivity extends Activity {

    private static final int AZUL = 0xFF1B4FBC;
    private static final int LARANJA = 0xFFFF8A00;
    private static final String HOME = "about:inicio";
    private static final int FUNDO_ANONIMO = 0xFF191926;
    private static final int MAX_ABAS = 12;
    private static final int REQ_NOTIFICACAO = 101;
    private static final int REQ_ARQUIVO = 102;
    private static final int REQ_EXTENSAO = 106;
    private static final int REQ_EXPORTAR = 107;
    private static final int REQ_IMPORTAR = 108;
    private static final int REQ_DESBLOQUEIO = 109;
    private static final int REQ_IMAGEM_FUNDO = 110;
    private static final int REQ_PERMISSAO_WEB = 111;
    private static final int REQ_CHAVE_ACESSO = 112;
    private static final int REQ_CAMERA_SITE = 113;
    private Runnable midiaAposPermissaoOk;
    private Runnable midiaAposPermissaoNegado;

    private static final String[][] ATALHOS_PADRAO = {
            {"✨", "Muse", "https://muse.ai"},
            {"🔎", "Google", "https://www.google.com"},
            {"▶️", "YouTube", "https://www.youtube.com"},
            {"📚", "Wikipédia", "https://pt.wikipedia.org"},
            {"📰", "G1 Notícias", "https://g1.globo.com"},
            {"🌦️", "Tempo", "https://www.google.com/search?q=previsao+do+tempo"},
            {"🗺️", "Mapas", "https://maps.google.com"},
            {"✉️", "Gmail", "https://mail.google.com"},
            {"📘", "Facebook", "https://www.facebook.com"},
            {"📷", "Instagram", "https://www.instagram.com"},
    };

    private static final String[][] MOTORES_BUSCA = {
            {"google", "Google", "https://www.google.com/search?q="},
            {"bing", "Bing (Microsoft)", "https://www.bing.com/search?q="},
            {"duckduckgo", "DuckDuckGo (privado)", "https://duckduckgo.com/?q="},
            {"brave", "Brave Search (privado)", "https://search.brave.com/search?q="},
            {"yahoo", "Yahoo", "https://br.search.yahoo.com/search?p="},
            {"ecosia", "Ecosia (planta árvores)", "https://www.ecosia.org/search?q="},
            {"startpage", "Startpage (privado)", "https://www.startpage.com/sp/search?query="},
            {"mojeek", "Mojeek (privado)", "https://www.mojeek.com/search?q="},
    };

    private static GeckoRuntime runtime;
    private static java.lang.ref.WeakReference<MainActivity> telaAtual;
    private static GeckoResult<Intent> resultadoChaveAcesso;
    private static final long SESSAO_ATUAL = System.currentTimeMillis();

    private SharedPreferences prefs;
    // 2.0.24: comando da Angel aguardando a tela ficar em primeiro
    // plano. Na 2.0.23 o link abria o navegador na tela inicial e a
    // confirmação não aparecia: o diálogo era pedido logo no
    // onCreate/onNewIntent, antes de a janela estar pronta, e a
    // falha sumia sem mostrar nada. Agora o comando fica guardado e
    // a confirmação só é mostrada no onResume/com foco na janela;
    // se mostrar falhar, ele volta para a fila e tenta de novo.
    // 2.0.26 (pedido do Lucas 29/12 15:01): fila sequencial
    // estrita — um comando da Angel de cada vez, esperando 5ms
    // entre um comando e o próximo, sem atropelar comandos nem
    // sobrepor página e acessibilidade. Esperas de carregamento
    // do WhatsApp continuam as necessárias.
    private final java.util.ArrayDeque<String> filaComandosAngel =
            new java.util.ArrayDeque<>();
    private boolean executandoComandoAngel = false;
    private boolean telaEmPrimeiroPlano;
    private CofreSenhas cofre;
    private FrameLayout raiz;
    private LinearLayout colunaPrincipal;
    private LinearLayout topo;
    private FrameLayout areaWeb;
    private GeckoView geckoView;
    private ScrollView telaInicio;
    private LinearLayout barraAbas;
    private HorizontalScrollView rolagemAbas;
    private EditText campoEndereco;
    private ProgressBar progresso;
    private TextView btnVoltar, btnAvancar, btnRecarregar, btnEstrela;
    private TextView btnAssistente;
    private LinearLayout barraInferior;
    private LinearLayout caixaEndereco;
    private TextView iconeEndereco;
    private TextView btnLimparEndereco;
    private TextView btnAbasContador;
    private Button btnDublar;
    private TextView legendaDublagem;
    private final List<TextView> botoesTopo = new ArrayList<>();

    private static class Aba {
        int id;
        GeckoSession sessao;
        LinearLayout chip;
        TextView chipTitulo;
        String titulo = "Nova aba";
        String url = HOME;
        boolean anonima = false;
        boolean desktop = false;
        boolean miniApp = false; // painel lateral: cara de aplicativo
        boolean podeVoltar = false;
        boolean podeAvancar = false;
        boolean mostrandoInicio = true;
        String urlEsperada = null; // página pedida e ainda carregando
        boolean temVideo = false;
        long ultimoCrash = 0; // página que fechou sozinha (2.0.9)
        int crashesSeguidos = 0;
        boolean morta = false; // motor matou a página: nunca reusar (2.0.11)
        boolean carregamentoPendente = false; // aba restaurada sem carregar ainda
        boolean paginaPintada = false; // motor desenhou a página na tela (2.0.16)
        long paginaPintadaEm = 0;
        // Vigia da página em branco (2.0.32): geração de cada carga,
        // tentativas de recuperação e se o motor terminou de carregar.
        int geracaoCarga = 0;
        int vigiaTentativas = 0;
        boolean cargaTerminou = false;
        boolean recuperandoBranca = false; // reload do próprio vigia
    }

    private final List<Aba> abas = new ArrayList<>();
    private Aba abaAtual;
    private int proximoIdAba = 1;

    // Mídia em segundo plano
    private Aba abaMidia;
    private MediaSession sessaoMidia;
    private boolean midiaTocando = false;
    private boolean servicoMidiaLigado = false;
    private String midiaTitulo = "";
    private String midiaSite = "";

    private Runnable aposDesbloqueio;
    private AlertDialog dialogoMotores;
    private GeckoResult<GeckoSession.PromptDelegate.PromptResponse> resultadoArquivo;
    private GeckoSession.PromptDelegate.FilePrompt promptArquivo;
    private String[] permissoesPendentes;
    private GeckoSession.PermissionDelegate.Callback retornoPermissaoAndroid;

    /** Completa um GeckoResult sem nunca derrubar o aplicativo se ele já
     *  tiver sido completado (corrida entre toque da pessoa e o motor). */
    private static <T> void completarSeguro(GeckoResult<T> resultado, T valor) {
        try { if (resultado != null) resultado.complete(valor); }
        catch (Throwable ignorado) { }
    }

    /**
     * Tudo que os delegates mandam para a tela passa por aqui: se a tela
     * já fechou, não mostra diálogo em janela morta; se algo der errado,
     * registra em vez de fechar o aplicativo calado.
     */
    private void uiSeguro(final Runnable acao) {
        if (isFinishing() || isDestroyed()) return;
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            try { acao.run(); }
            catch (Throwable erro) { RegistroErro.gravar(this, erro); }
        });
    }

    // ---------- ciclo de vida ----------

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        RegistroErro.instalar(this);
        RegistroErro.protegerLacoPrincipal(this);
        RegistroErro.aoSegurarErroDoMotor = () -> uiSeguro(() -> {
            if (isFinishing()) return;
            new AlertDialog.Builder(MainActivity.this)
                    .setTitle("A página tropeçou 😕")
                    .setMessage("O motor do navegador deu um erro, mas o "
                            + "navegador continua aberto e suas coisas estão "
                            + "guardadas. Toque em \"Tentar de novo\" para "
                            + "recarregar a página.")
                    .setPositiveButton("Tentar de novo", (d, w) -> {
                        if (abaAtual != null) carregarNaAba(abaAtual, abaAtual.url);
                    })
                    .setNegativeButton("Fechar", null)
                    .show();
        });
        telaAtual = new java.lang.ref.WeakReference<>(this);
        try {
            iniciarNavegador(savedInstanceState);
        } catch (Throwable erro) {
            mostrarErroDeAbertura(erro);
        }
    }

    /** Tela simples se algo falhar na abertura: nunca fecha calado. */
    private void mostrarErroDeAbertura(Throwable erro) {
        try {
            LinearLayout caixa = new LinearLayout(this);
            caixa.setOrientation(LinearLayout.VERTICAL);
            int margem = (int) (24 * getResources().getDisplayMetrics().density);
            caixa.setPadding(margem, margem, margem, margem);
            TextView titulo = new TextView(this);
            titulo.setText("Ops, o navegador tropeçou ao abrir 😕");
            titulo.setTextSize(20);
            caixa.addView(titulo);
            TextView texto = new TextView(this);
            texto.setText("\nAlguma coisa deu errado na abertura, mas suas coisas "
                    + "continuam guardadas neste aparelho: favoritos, histórico "
                    + "e senhas não foram apagados.\n\n"
                    + "Toque em \"Tentar de novo\". Se continuar, toque em "
                    + "\"Voltar às configurações de fábrica\": só as "
                    + "configurações voltam ao padrão (Startpage e Muse), "
                    + "sem apagar seus dados.");
            texto.setTextSize(16);
            caixa.addView(texto);
            Button tentar = new Button(this);
            tentar.setText("Tentar de novo");
            tentar.setOnClickListener(v -> recreate());
            caixa.addView(tentar);
            Button fabrica = new Button(this);
            fabrica.setText("Voltar às configurações de fábrica");
            fabrica.setOnClickListener(v -> {
                try {
                    SharedPreferences p = getSharedPreferences(
                            "navegador_dinamico", MODE_PRIVATE);
                    String[] guardar = {"favoritos", "historico", "downloads",
                            "atalhos_inicio", "mini_apps", "boas_vindas_vistas",
                            "ultima_versao_vista"};
                    SharedPreferences.Editor e = p.edit();
                    java.util.Map<String, ?> tudo = p.getAll();
                    for (String chave : tudo.keySet()) {
                        boolean manter = false;
                        for (String g : guardar) if (g.equals(chave)) manter = true;
                        if (!manter) e.remove(chave);
                    }
                    e.apply();
                } catch (Throwable ignorado) { }
                recreate();
            });
            caixa.addView(fabrica);
            setContentView(caixa);
        } catch (Throwable ignorado) {
            // Último recurso: pelo menos uma tela vazia, sem fechar sozinho.
            try { setContentView(new LinearLayout(this)); } catch (Throwable i2) { }
        }
    }

    private void iniciarNavegador(Bundle savedInstanceState) {
        prefs = getSharedPreferences("navegador_dinamico", MODE_PRIVATE);
        migrarStartpagePadrao();
        cofre = new CofreSenhas(this);
        ServicoMidia.controlador = new ServicoMidia.Controlador() {
            @Override public void comandoMidia(final String comando) {
                uiSeguro(new Runnable() {
                    @Override public void run() { executarComandoMidia(comando); }
                });
            }
        };
        montarTela();
        aplicarTema();
        String urlInicial = uriDoIntent(getIntent());
        // Link vindo de fora (2.0.9): restaura as abas salvas primeiro e
        // reaproveita a aba/mini aplicativo do mesmo site, em vez de
        // abrir outra sessão pesada do mesmo site (foi o que fez a
        // página do WhatsApp fechar sozinha no print de 21:28).
        boolean restaurou = restaurarAbasSalvas();
        if (urlInicial != null && ComandoAngel.ehComandoAngel(urlInicial)) {
            if (!restaurou) novaAba(HOME, true);
            enfileirarComandoAngel(urlInicial);
        } else if (urlInicial != null) {
            abrirLinkDeFora(urlInicial);
        } else if (!restaurou) {
            novaAba(HOME, true);
        }
        // Com comando da Angel esperando confirmação, nenhum outro
        // aviso compete pela tela nesta abertura: boas-vindas, pedido
        // de notificação e aviso de erro anterior ficam para a
        // próxima abertura normal (nada é apagado nem marcado visto).
        if (filaComandosAngel.isEmpty() && !executandoComandoAngel) {
            if (!prefs.getBoolean("boas_vindas_vistas", false)) {
                mostrarBoasVindas();
            } else {
                pedirNotificacoesSePreciso();
            }
            mostrarUltimoErroSeHouver();
        }
        if (prefs.getBoolean("atualizacao_automatica", true)) procurarAtualizacao(false);
        if (prefs.getBoolean("dublagem_lembrar", false)
                && prefs.getBoolean("dublagem_traducao_consentida", false)) {
            dublagemLigada = true;
        }
    }

    /** Aviso do erro da vez ANTERIOR (não é um erro novo): mostra uma vez
     *  só, com a data e a hora do registro, e apaga o registro ao mostrar
     *  para nunca confundir de novo na abertura seguinte. */
    private void mostrarUltimoErroSeHouver() {
        final String resumo = RegistroErro.resumo(this);
        if (resumo == null || resumo.isEmpty()) return;
        RegistroErro.apagar(this);
        new AlertDialog.Builder(this)
                .setTitle("Aviso do erro da vez anterior 😕")
                .setMessage("Isto NÃO é um erro novo: é o registro do erro da "
                        + "vez anterior em que o navegador fechou (a data e a "
                        + "hora estão no registro abaixo). Suas coisas continuam "
                        + "guardadas. Este aviso aparece uma vez só. Se o "
                        + "navegador fechar de novo, copie o registro novo e "
                        + "mande para a Angel.\n\n" + resumo)
                .setPositiveButton("Entendi", (d, w) -> RegistroErro.apagar(this))
                .setNeutralButton("Copiar registro", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager)
                            getSystemService(CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(
                            ClipData.newPlainText("erro", resumo));
                    RegistroErro.apagar(this);
                    Toast.makeText(this, "Registro copiado.", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String url = uriDoIntent(intent);
        if (url != null) {
            if (ComandoAngel.ehComandoAngel(url)) enfileirarComandoAngel(url);
            else abrirLinkDeFora(url);
        }
    }

    /**
     * Endereço trazido pelo intent, frio ou com o aplicativo já
     * aberto. Aceita o link da Angel mesmo se o outro aplicativo
     * mandar ação diferente de VIEW (o que vale é o endereço ser
     * navegadordinamico://angel/...; a análise valida o resto).
     */
    private static String uriDoIntent(Intent intent) {
        if (intent == null || intent.getData() == null) return null;
        String url = intent.getData().toString();
        if (ComandoAngel.ehComandoAngel(url)) return url;
        return Intent.ACTION_VIEW.equals(intent.getAction()) ? url : null;
    }

    /** Guarda o comando na fila: um de cada vez, 5ms entre eles. */
    private void enfileirarComandoAngel(String uri) {
        filaComandosAngel.add(uri);
        mostrarComandoAngelPendente();
    }

    /** Terminou o comando atual: espera 5ms e pega o próximo. */
    private void concluirComandoAngelDaFila() {
        executandoComandoAngel = false;
        new android.os.Handler(android.os.Looper.getMainLooper())
                .postDelayed(this::mostrarComandoAngelPendente, 5);
    }

    /**
     * Mostra a confirmação do comando guardado, só com a tela em
     * primeiro plano. Se mostrar o diálogo falhar (janela ainda não
     * pronta), o comando volta para a fila e o próximo onResume ou
     * ganho de foco tenta de novo — nunca some calado (2.0.24).
     */
    private void mostrarComandoAngelPendente() {
        if (executandoComandoAngel || filaComandosAngel.isEmpty()
                || !telaEmPrimeiroPlano
                || isFinishing() || isDestroyed()) return;
        final String uri = filaComandosAngel.poll();
        executandoComandoAngel = true;
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
            if (isFinishing() || isDestroyed()) {
                executandoComandoAngel = false;
                filaComandosAngel.addFirst(uri);
                return;
            }
            try {
                tratarComandoAngel(uri);
            } catch (Throwable erro) {
                RegistroErro.gravar(this, erro);
                concluirComandoAngelDaFila();
            }
        });
    }

    @Override
    public void onWindowFocusChanged(boolean temFoco) {
        super.onWindowFocusChanged(temFoco);
        if (temFoco) mostrarComandoAngelPendente();
    }

    /**
     * Link vindo de fora do navegador (outro aplicativo, a Angel pelo
     * celular): reaproveita o que já está aberto do mesmo site. Abrir
     * uma segunda sessão pesada do WhatsApp Web (aba nova + mini
     * aplicativo já logado) fazia o motor matar a página nova e
     * aparecer "A página fechou sozinha" (print do Lucas, 21:28).
     */
    private void abrirLinkDeFora(String url) {
        if (url == null || url.isEmpty()) return;
        String host = hostDe(url);
        // Mesmo site já aberto como mini aplicativo: mostra o painel,
        // com o login guardado, sem abrir sessão nova.
        for (Map.Entry<String, Aba> e : abasLateral.entrySet()) {
            if (host != null && host.equals(hostDe(e.getKey()))) {
                abrirMiniApp(e.getValue().titulo, e.getKey());
                return;
            }
        }
        // Mesmo site já aberto numa aba: traz a aba para a frente e
        // carrega o endereço pedido nela.
        for (Aba aba : abas) {
            if (!aba.anonima && host != null && host.equals(hostDe(aba.url))) {
                selecionarAba(aba);
                if (!url.equals(aba.url)) carregarNaAba(aba, url);
                return;
            }
        }
        novaAba(url, true);
    }

    private static String hostDe(String url) {
        if (url == null) return null;
        try {
            String host = Uri.parse(url).getHost();
            return host == null ? null : host.toLowerCase();
        } catch (Throwable ignorado) { return null; }
    }

    // ---------- comandos da Angel (com permissão do Lucas) ----------
    // A extensão oficial Muse é só de computador e o botão ✨ Muse é
    // atalho: nenhum dos dois controla este navegador. O caminho de
    // verdade é o link especial navegadordinamico://angel/... que só
    // anda com a permissão dele ativada e com o toque de confirmação
    // na tela. No "enviar", esse toque autoriza aquela mensagem exata
    // para a conversa dele com ele mesmo, e o navegador guia e envia.
    // Publicar/comprar/apagar continua sendo sempre o toque dele.

    // 2.0.18: fonte da Angel um pouquinho maior (pedido do Lucas
    // 29/12 00:27). Padrão 17, ajustável no menu ⋮.
    private float fonteAngelSp() {
        return prefs.getFloat("angel_fonte_sp", 17f);
    }

    private AlertDialog aplicarFonteAngel(AlertDialog dialogo) {
        try {
            TextView mensagem = dialogo.findViewById(
                    android.R.id.message);
            if (mensagem != null) mensagem.setTextSize(fonteAngelSp());
            int[] botoes = {DialogInterface.BUTTON_POSITIVE,
                    DialogInterface.BUTTON_NEGATIVE,
                    DialogInterface.BUTTON_NEUTRAL};
            for (int qual : botoes) {
                android.widget.Button b = dialogo.getButton(qual);
                if (b != null) b.setTextSize(fonteAngelSp() - 1f);
            }
        } catch (Throwable ignorado) { }
        return dialogo;
    }

    private void mostrarFonteAngel() {
        final String[] nomes = {"Normal (15)", "Um pouquinho maior (17)",
                "Maior (19)", "Bem maior (21)"};
        final float[] tamanhos = {15f, 17f, 19f, 21f};
        int atual = 1;
        for (int i = 0; i < tamanhos.length; i++)
            if (tamanhos[i] == fonteAngelSp()) atual = i;
        AlertDialog dialogo = new AlertDialog.Builder(this)
                .setTitle("🔠 Tamanho da fonte da Angel")
                .setSingleChoiceItems(nomes, atual, (d, qual) -> {
                    prefs.edit().putFloat("angel_fonte_sp",
                            tamanhos[qual]).apply();
                    d.dismiss();
                    mostrarFonteAngel();
                })
                .setNegativeButton("Fechar", null).show();
        aplicarFonteAngel(dialogo);
    }

    private void tratarComandoAngel(String uri) {
        final ComandoAngel comando = ComandoAngel.analisar(uri);
        if (!comando.valido) {
            AlertDialog recusado = new AlertDialog.Builder(this)
                    .setTitle("🤖 Pedido da Angel")
                    .setMessage(comando.motivo)
                    .setPositiveButton("Entendi", null).show();
            recusado.setOnDismissListener(
                    d -> concluirComandoAngelDaFila());
            registrarAngel("Pedido recusado: " + comando.motivo);
            return;
        }
        // 2.0.26 modo automático (pedido do Lucas 29/12 15:01):
        // ativado UMA vez por ele no menu ⋮, o envio acontece
        // sozinho, sem ele clicar em nada — inclusive para outra
        // pessoa nomeada no comando. Desligado, a confirmação
        // "Permitir agora" continua igual. A conversa certa é
        // conferida no cabeçalho antes de escrever/enviar.
        if (comando.acao.equals("enviar")
                && prefs.getBoolean("angel_pode_usar", false)
                && prefs.getBoolean("angel_modo_automatico", false)) {
            passoEnvioAngel("⚡ modo automático: enviando para "
                    + (comando.para.equals("eu-mesmo")
                        ? "você mesmo" : comando.para) + "…");
            executarComandoAngel(comando);
            return;
        }
        boolean permitido = prefs.getBoolean("angel_pode_usar", false);
        String mensagem = "A Angel pediu para usar o seu navegador:\n\n"
                + comando.descricao() + "\n\n"
                + (permitido
                    ? "Você ativou \"Angel pode usar este navegador\". "
                      + "Mesmo assim, só acontece com o seu toque aqui."
                    : "Isso só funciona com a sua permissão. Ao tocar em "
                      + "\"Ativar e permitir\", você ativa \"Angel pode "
                      + "usar este navegador\" (dá para desligar no menu "
                      + "⋮ a qualquer hora) e este pedido acontece.");
        boolean permissoesAngelOk = sobreposicaoAtivada()
                && acessibilidadeAtivada();
        if (comando.acao.equals("enviar") && !permissoesAngelOk) {
            // Só mostra estado/botão de permissões se faltar alguma.
            // Com as duas ativadas (ele já deu, 29/12/2026), nenhum
            // diálogo pede permissão de novo: Permissões já ativadas,
            // não vou pedir de novo. Só o "Permitir agora" do texto.
            mensagem += "\n\n" + estadoPermissoesAngel();
        }
        AlertDialog.Builder construtor = new AlertDialog.Builder(this)
                .setTitle("🤖 Pedido da Angel")
                .setMessage(mensagem)
                .setPositiveButton(permitido ? "Permitir agora" : "Ativar e permitir",
                        (d, w) -> {
                            prefs.edit().putBoolean("angel_pode_usar", true).apply();
                            // Envio é assíncrono: a fila só anda
                            // quando ele concluir (5ms depois).
                            if (!executarComandoAngel(comando))
                                concluirComandoAngelDaFila();
                        })
                .setNegativeButton("Não", (d, w) -> {
                    registrarAngel("Você recusou: " + comando.descricao());
                    concluirComandoAngelDaFila();
                });
        if (comando.acao.equals("enviar") && !permissoesAngelOk) {
            construtor.setNeutralButton("⚙️ Permissões da Angel", null);
        }
        AlertDialog dialogo = aplicarFonteAngel(construtor.show());
        if (comando.acao.equals("enviar") && !permissoesAngelOk) {
            // Abre as permissões por cima sem fechar este pedido:
            // ele ativa e volta para tocar em "Permitir agora".
            dialogo.getButton(DialogInterface.BUTTON_NEUTRAL)
                    .setOnClickListener(v -> mostrarPermissoesAngel());
        }
    }

    /** Retorna true se é assíncrono (envio): fila espera concluir. */
    private boolean executarComandoAngel(ComandoAngel comando) {
        registrarAngel(comando.descricao());
        if (!comando.acao.equals("enviar")) {
            mostrarMaozinhaAngel(-1, -1, true);
            new android.os.Handler(android.os.Looper.getMainLooper())
                    .postDelayed(this::esconderMaozinhaAngel, 1800);
        }
        if (comando.acao.equals("abrir")) {
            abrirLinkDeFora(comando.url);
        } else if (comando.acao.equals("miniapp")) {
            abrirMiniAppPorNomeOuUrl(comando.nome, comando.url);
        } else if (comando.acao.equals("digitar")) {
            digitarPelaAngel(comando.texto);
        } else if (comando.acao.equals("enviar")) {
            tentativasAutomaticasEnvio = 0;
            enviarPelaAngel(comando);
            return true;
        } else if (comando.acao.equals("colar")) {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(
                    ClipData.newPlainText("texto da Angel", comando.texto));
            if (!comando.nome.isEmpty() || comando.url.isEmpty()) {
                abrirMiniAppPorNomeOuUrl(comando.nome, comando.url);
            } else {
                abrirLinkDeFora(comando.url);
            }
            new AlertDialog.Builder(this)
                    .setTitle("📋 Texto pronto")
                    .setMessage("O texto da Angel já está copiado:\n\n\""
                            + comando.texto + "\"\n\nAbra a conversa, "
                            + "toque no campo de mensagem, segure o dedo "
                            + "e toque em Colar. Quem envia é você, com o "
                            + "seu toque.")
                    .setPositiveButton("Entendi", null).show();
        }
        return false;
    }


    // Envio guiado da Angel (2.0.12, reconhecimento corrigido na 2.0.13): depois do "Permitir agora" dele,
    // o navegador abre o WhatsApp logado e a parte interna
    // (assets/angel-envio) guia dentro da página: conversa com ele
    // mesmo, texto exato, botão de enviar e conferência na tela.
    private WebExtension.Port portaEnvioAngel;
    private WebExtension extensaoEnvioAngel;
    private String erroExtensaoEnvioAngel = "";
    private final java.util.List<String> diagnosticoEnvioAngel =
            new ArrayList<>();
    private ComandoAngel envioAngelPendente;
    private String envioAngelId = "";
    private long envioAngelExpira = 0;
    private boolean paginaRespondeuEnvio = false;
    private boolean acessibilidadeTentada = false;
    private boolean avisoPermissoesMostrado = false;
    private int recuperacoesEnvioAngel = 0; // tela preta: escada de recuperação (2.0.16)
    private String ultimoProgressoPaginaEnvio = "";
    private long tempoUltimoProgressoPaginaEnvio = 0;
    // 2.0.19: WhatsApp na tela de carregamento não é tela preta.
    // Enquanto o progresso diz "carregando", nada de recuperação
    // recarregando a página no meio nem de cancelar a parte interna
    // que está esperando o carregamento terminar.
    private long ultimoCarregandoEnvioEm = 0;
    // 2.0.28: recuperação automática uma vez, sem diálogo longo;
    // progresso/mão com throttle (ANR vídeo 29/12 15:29).
    private int tentativasAutomaticasEnvio = 0;
    private long ultimoOverlayEm = 0;
    private String ultimoOverlayTexto = "";
    private long ultimaMaoEm = 0;

    private boolean whatsAppCarregandoEnvio() {
        return System.currentTimeMillis() - ultimoCarregandoEnvioEm
                < 10000;
    }
    private TextView progressoFlutuanteAngel;
    // 2.0.18: mãozinha como ponteiro (pedido do Lucas 29/12 00:24):
    // enquanto a Angel mexe no navegador dele, uma mãozinha flutuante
    // se move até onde ela vai clicar/escrever, com toque visual no
    // clique, e some ao terminar. Só faixa azul em cima + mãozinha,
    // nenhum avisinho embaixo.
    private ImageView maozinhaAngel;
    private WindowManager.LayoutParams maozinhaParams;
    private android.animation.ValueAnimator maozinhaAnim;

    // 2.0.27: geração da faixa azul. Depois de concluir, progresso
    // tardio (página/acessibilidade atrasados) NÃO reacende a
    // faixa nem a mãozinha — era o print de 29/12 15:16, com
    // "esperando o WhatsApp abrir…" parado depois do oi enviado.
    private boolean faixaAngelEncerrada = false;

    private void passoEnvioAngel(String texto) {
        if (faixaAngelEncerrada) return;
        if (texto != null && texto.contains("carregando"))
            ultimoCarregandoEnvioEm = System.currentTimeMillis();
        // Pedido do Lucas (29/12/2026 00:13): chega dos avisinhos
        // embaixo da tela piscando durante o envio. Só o progresso
        // principal flutuante em cima, na faixa azul. Nenhum Toast
        // em nenhum passo do envio; o passo a passo continua no
        // diagnóstico e em "📜 O que a Angel fez aqui".
        // Passo repetido igual não entra de novo no diagnóstico
        // (vídeo dele: mesmo aviso cinco vezes seguidas).
        if (!diagnosticoEnvioAngel.isEmpty()
                && diagnosticoEnvioAngel.get(
                        diagnosticoEnvioAngel.size() - 1).equals(texto))
            return;
        if (diagnosticoEnvioAngel.size() < 80)
            diagnosticoEnvioAngel.add(texto);
        long agoraOv = System.currentTimeMillis();
        if (texto.equals(ultimoOverlayTexto)
                || agoraOv - ultimoOverlayEm < 150) return;
        ultimoOverlayEm = agoraOv;
        ultimoOverlayTexto = texto;
        uiSeguro(() -> mostrarProgressoFlutuanteAngel(texto));
    }

    // ---------- permissões da Angel: sobreposição + acessibilidade ----------
    // Pedido do Lucas (28/12/2026 23:18): "é só tu pedir essa parte aí
    // eu colocar essa função" — ele ativa a sobreposição de tela para
    // a Angel conseguir acessar e fazer as coisas no WhatsApp.
    // Honestidade técnica: a sobreposição ("Aparecer sobre outros
    // aplicativos") só desenha o progresso flutuante por cima; quem
    // clica e escreve de verdade, se a parte interna da página não
    // responder, é a acessibilidade. As duas só são usadas depois do
    // "Permitir agora" dele vendo o texto exato, e ele desliga quando
    // quiser nas Configurações do Android.

    private boolean sobreposicaoAtivada() {
        return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this);
    }

    private boolean acessibilidadeAtivada() {
        return AngelAcessibilidadeService.estaLigado();
    }

    private String estadoPermissoesAngel() {
        if (sobreposicaoAtivada() && acessibilidadeAtivada()) {
            // Ele já deu as duas: não pedir de novo em diálogo nenhum.
            return "Sobreposição e acessibilidade já ativadas ✅.";
        }
        return "Permissões para a Angel mexer de verdade:\n"
                + "• Sobreposição de tela (\"Aparecer sobre outros "
                + "aplicativos\"): "
                + (sobreposicaoAtivada() ? "ATIVADA ✅" : "desativada")
                + " — mostra o progresso da Angel flutuando na tela "
                + "enquanto ela guia.\n"
                + "• Acessibilidade (\"Angel no Dinâmico\"): "
                + (acessibilidadeAtivada() ? "ATIVADA ✅" : "desativada")
                + " — é o que clica na conversa com você mesmo, "
                + "escreve o texto exato e toca em Enviar, se a página "
                + "não responder sozinha.\n"
                + "As duas só são usadas depois do seu toque em "
                + "\"Permitir agora\" vendo o texto exato, só na conversa "
                + "com você mesmo, e você desliga quando quiser.";
    }

    private void mostrarPermissoesAngel() {
        aplicarFonteAngel(new AlertDialog.Builder(this)
                .setTitle("⚙️ Permissões da Angel")
                .setMessage(estadoPermissoesAngel() + "\n\n"
                        + "No seu Xiaomi: toque em \"Sobreposição\", "
                        + "ache o Dinâmico e ligue \"Permitir "
                        + "exibição sobre outros aplicativos\". Depois "
                        + "toque em \"Acessibilidade\", ache \"Angel no "
                        + "Dinâmico\" e ligue. Se aparecer "
                        + "\"configuração restrita\", toque nos três "
                        + "pontinhos ⋮ e em \"Permitir configurações "
                        + "restritas\", e tente de novo.\n\n"
                        + "A Angel não lê suas outras conversas. "
                        + "Em outro aplicativo ela só digita, com o "
                        + "Teclado da Angel, o texto exato que você "
                        + "aprovou, no campo que você tocar, e nunca "
                        + "toca em enviar.")
                .setPositiveButton("Sobreposição",
                        (d, w) -> abrirConfigSobreposicao())
                .setNeutralButton("Acessibilidade",
                        (d, w) -> abrirConfigAcessibilidade())
                .setNegativeButton("Fechar", null)
                .show());
    }

    private void abrirConfigSobreposicao() {
        try {
            Intent intent = new Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Throwable erro) {
            try {
                startActivity(new Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION));
            } catch (Throwable ignorado) {
                Toast.makeText(this, "Não consegui abrir as "
                        + "configurações de sobreposição.",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    private void abrirConfigAcessibilidade() {
        try {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        } catch (Throwable erro) {
            Toast.makeText(this, "Não consegui abrir as configurações "
                    + "de acessibilidade.", Toast.LENGTH_LONG).show();
        }
    }

    /** Progresso flutuante por cima da tela (sobreposição ativada). */
    private void mostrarProgressoFlutuanteAngel(String texto) {
        if (!sobreposicaoAtivada()) return;
        try {
            WindowManager wm =
                    (WindowManager) getSystemService(WINDOW_SERVICE);
            if (wm == null) return;
            if (progressoFlutuanteAngel == null) {
                TextView tv = new TextView(this);
                tv.setTextColor(0xFFFFFFFF);
                tv.setTextSize(fonteAngelSp());
                tv.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.92));
                tv.setPadding(dp(16), dp(10), dp(16), dp(10));
                GradientDrawable fundo = new GradientDrawable();
                fundo.setColor(0xE6123B8F);
                fundo.setCornerRadius(dp(24));
                tv.setBackground(fundo);
                WindowManager.LayoutParams params =
                        new WindowManager.LayoutParams(
                                WindowManager.LayoutParams.WRAP_CONTENT,
                                WindowManager.LayoutParams.WRAP_CONTENT,
                                Build.VERSION.SDK_INT >= 26
                                        ? WindowManager.LayoutParams
                                                .TYPE_APPLICATION_OVERLAY
                                        : WindowManager.LayoutParams.TYPE_PHONE,
                                // 2.0.22: faixa azul e mãozinha são
                                // só desenho: FLAG_NOT_TOUCHABLE de
                                // verdade, nunca interceptam o
                                // toque/gesto da Angel nem o dedo
                                // dele — o clique atravessa até a
                                // página do WhatsApp.
                                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                        | WindowManager.LayoutParams
                                                .FLAG_NOT_TOUCHABLE
                                        | WindowManager.LayoutParams
                                                .FLAG_LAYOUT_IN_SCREEN,
                                android.graphics.PixelFormat.TRANSLUCENT);
                params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
                params.y = dp(48);
                wm.addView(tv, params);
                progressoFlutuanteAngel = tv;
            }
            progressoFlutuanteAngel.setTextSize(fonteAngelSp());
            progressoFlutuanteAngel.setText(texto);
        } catch (Throwable ignorado) {
            // Sem sobreposição, sem avisinho embaixo: o passo fica
            // no diagnóstico e no registro, como ele pediu.
        }
    }

    private void esconderProgressoFlutuanteAngel() {
        uiSeguro(() -> {
            if (progressoFlutuanteAngel == null) return;
            try {
                WindowManager wm =
                        (WindowManager) getSystemService(WINDOW_SERVICE);
                if (wm != null) wm.removeViewImmediate(progressoFlutuanteAngel);
            } catch (Throwable ignorado) { }
            progressoFlutuanteAngel = null;
        });
    }

    /** Mostra/move a mãozinha até o ponto da tela (px da tela). */
    private void mostrarMaozinhaAngel(int x, int y, boolean toque) {
        if (!sobreposicaoAtivada()) return;
        long agoraMao = System.currentTimeMillis();
        if (!toque && agoraMao - ultimaMaoEm < 120) return;
        ultimaMaoEm = agoraMao;
        uiSeguro(() -> {
            try {
                WindowManager wm =
                        (WindowManager) getSystemService(WINDOW_SERVICE);
                if (wm == null) return;
                int largura = getResources().getDisplayMetrics().widthPixels;
                int altura = getResources().getDisplayMetrics().heightPixels;
                if (maozinhaAngel == null) {
                    // 2.0.19 (pedido do Lucas 29/12 00:36): mão
                    // transparente em PNG, sem círculo azul sólido
                    // atrás, tamanho médio (40dp, menor que antes).
                    ImageView tv = new ImageView(this);
                    tv.setImageResource(R.drawable.maozinha_angel);
                    tv.setBackgroundColor(0x00000000);
                    tv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    maozinhaParams = new WindowManager.LayoutParams(
                            dp(40), dp(49),
                            Build.VERSION.SDK_INT >= 26
                                    ? WindowManager.LayoutParams
                                            .TYPE_APPLICATION_OVERLAY
                                    : WindowManager.LayoutParams.TYPE_PHONE,
                            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                    | WindowManager.LayoutParams
                                            .FLAG_NOT_TOUCHABLE
                                    // 2.0.21 (print do Lucas 29/12
                                    // 00:56): sem isto, o Android
                                    // posiciona a sobreposição abaixo
                                    // da barra de status e soma a
                                    // altura dela ao Y: a mãozinha
                                    // aparecia deslocada para baixo,
                                    // apontando para a linha de baixo
                                    // ("Tereza") em vez do nome dele.
                                    // Com a bandeira, x/y são da tela
                                    // inteira, iguais aos limites que
                                    // a acessibilidade e a página
                                    // informam.
                                    | WindowManager.LayoutParams
                                            .FLAG_LAYOUT_IN_SCREEN,
                            android.graphics.PixelFormat.TRANSLUCENT);
                    maozinhaParams.gravity = Gravity.TOP | Gravity.LEFT;
                    maozinhaParams.x = largura / 2;
                    maozinhaParams.y = altura / 3;
                    wm.addView(tv, maozinhaParams);
                    maozinhaAngel = tv;
                }
                // Ponta do dedo indicador exatamente no alvo: no
                // PNG ela fica no topo da imagem, a cerca de 42% da
                // largura (17dp dos 40dp). Nada de folga para baixo:
                // a ponta tem que cair sobre o nome dele.
                int destinoX = x < 0 ? largura / 2
                        : Math.max(0, Math.min(x - dp(17), largura - dp(40)));
                int destinoY = y < 0 ? altura / 3
                        : Math.max(0, Math.min(y, altura - dp(49)));
                // Pulso do toque ancorado na ponta do dedo, para ela
                // não escorregar para a linha de baixo ao pulsar.
                maozinhaAngel.setPivotX(dp(17));
                maozinhaAngel.setPivotY(0);
                if (maozinhaAnim != null) maozinhaAnim.cancel();
                final int deX = maozinhaParams.x;
                final int deY = maozinhaParams.y;
                maozinhaAnim = android.animation.ValueAnimator
                        .ofFloat(0f, 1f);
                maozinhaAnim.setDuration(90);
                maozinhaAnim.addUpdateListener(anim -> {
                    float f = (Float) anim.getAnimatedValue();
                    maozinhaParams.x = (int) (deX + (destinoX - deX) * f);
                    maozinhaParams.y = (int) (deY + (destinoY - deY) * f);
                    try {
                        if (maozinhaAngel != null)
                            wm.updateViewLayout(maozinhaAngel, maozinhaParams);
                    } catch (Throwable ignorado) { }
                });
                maozinhaAnim.start();
                if (toque) {
                    // Toque visual: a mãozinha pulsa onde clicou.
                    maozinhaAngel.setScaleX(1f);
                    maozinhaAngel.setScaleY(1f);
                    maozinhaAngel.animate().scaleX(0.72f).scaleY(0.72f)
                            .setDuration(60)
                            .withEndAction(() -> {
                                if (maozinhaAngel != null)
                                    maozinhaAngel.animate()
                                            .scaleX(1f).scaleY(1f)
                                            .setDuration(80).start();
                            }).start();
                }
            } catch (Throwable ignorado) { }
        });
    }

    private void esconderMaozinhaAngel() {
        uiSeguro(() -> {
            if (maozinhaAnim != null) maozinhaAnim.cancel();
            if (maozinhaAngel == null) return;
            try {
                WindowManager wm =
                        (WindowManager) getSystemService(WINDOW_SERVICE);
                if (wm != null) wm.removeViewImmediate(maozinhaAngel);
            } catch (Throwable ignorado) { }
            maozinhaAngel = null;
            maozinhaParams = null;
        });
    }

    /**
     * Caminho da acessibilidade: se a parte interna da página não
     * respondeu, a Angel guia clicando e escrevendo de verdade.
     * Só arma depois do "Permitir agora", com o texto exato e prazo.
     */
    private void tentarAcessibilidadeAngel(String id) {
        if (!id.equals(envioAngelId) || envioAngelPendente == null) return;
        if (acessibilidadeTentada) return;
        if (!acessibilidadeAtivada()) {
            if (!avisoPermissoesMostrado) {
                avisoPermissoesMostrado = true;
                passoEnvioAngel("⚠️ A página não respondeu e a "
                        + "acessibilidade da Angel está desativada.");
                uiSeguro(() -> aplicarFonteAngel(new AlertDialog.Builder(this)
                        .setTitle("⚙️ Ativar para a Angel mexer")
                        .setMessage("A Angel ainda não conseguiu mexer "
                                + "no WhatsApp porque a acessibilidade "
                                + "dela está desativada.\n\n"
                                + estadoPermissoesAngel() + "\n\n"
                                + "Ative e volte: o pedido continua "
                                + "valendo por 2 minutos e a Angel guia "
                                + "sozinha. Nada é enviado sem a sua "
                                + "permissão.")
                        .setPositiveButton("Acessibilidade",
                                (d, w) -> abrirConfigAcessibilidade())
                        .setNeutralButton("Sobreposição",
                                (d, w) -> abrirConfigSobreposicao())
                        .setNegativeButton("Continuar assim", null)
                        .show()));
            }
            return;
        }
        acessibilidadeTentada = true;
        cancelarEnvioNaPagina();
        AngelAcessibilidadeService.definirOuvinte(
                new AngelAcessibilidadeService.Ouvinte() {
                    @Override public void progresso(String texto) {
                        if (id.equals(envioAngelId))
                            passoEnvioAngel("🤖 Angel: " + texto);
                    }
                    @Override public void maoEm(int x, int y,
                            boolean toque) {
                        if (id.equals(envioAngelId))
                            mostrarMaozinhaAngel(x, y, toque);
                    }
                    @Override public void resultado(boolean sucesso,
                            String motivo) {
                        if (!id.equals(envioAngelId)) return;
                        if (!sucesso && motivo != null
                                && motivo.contains("preta")
                                && !motivo.contains("carregando")
                                && !whatsAppCarregandoEnvio()
                                && recuperacoesEnvioAngel < 3
                                && envioAngelPendente != null) {
                            // Tela preta/vazia: não desiste nem clica
                            // no nada. Recupera a página do WhatsApp
                            // (login guardado) e tenta guiar de novo.
                            passoEnvioAngel("⚠️ " + motivo);
                            acessibilidadeTentada = false;
                            paginaRespondeuEnvio = false;
                            recuperarWhatsAppEnvioAngel(
                                    recuperacoesEnvioAngel + 1);
                            return;
                        }
                        concluirEnvioAngel(sucesso, motivo);
                    }
                });
        boolean armou = AngelAcessibilidadeService.armar(
                envioAngelPendente.texto, envioAngelPendente.para,
                120000);
        passoEnvioAngel(armou
                ? "🤖 Angel: guiando, clicando e escrevendo de "
                        + "verdade…"
                : "⚠️ Não consegui começar a guiar agora.");
        if (!armou) acessibilidadeTentada = false;
    }

    /** Impede a página de enviar depois, se a acessibilidade assumiu. */
    private void cancelarEnvioNaPagina() {
        if (portaEnvioAngel == null) return;
        try {
            JSONObject cmd = new JSONObject();
            cmd.put("comando", "cancelarEnvio");
            cmd.put("id", envioAngelId);
            portaEnvioAngel.postMessage(cmd);
        } catch (Exception ignorado) { }
    }

    private void concluirEnvioAngel(boolean sucesso, String motivo) {
        final ComandoAngel comando = envioAngelPendente;
        // 2.0.28: recuperação automática uma vez nos erros de
        // conexão/cabeçalho/layout, sem diálogo longo e sem ele
        // clicar. Nunca quando há rascunho ou risco de pessoa
        // errada, e nunca reenvia confirmação de sucesso.
        if (!sucesso && comando != null
                && tentativasAutomaticasEnvio < 1
                && motivo != null
                && (motivo.contains("nunca conectou")
                    || motivo.contains("cabeçalho")
                    || motivo.contains("não abriu")
                    || motivo.contains("preta")
                    || motivo.contains("vazia"))
                && !motivo.contains("rascunho")) {
            tentativasAutomaticasEnvio++;
            envioAngelPendente = null;
            envioAngelId = "";
            AngelAcessibilidadeService.desarmar();
            passoEnvioAngel("🤖 Angel: tropecei, recuperando e "
                    + "tentando de novo sozinha…");
            new android.os.Handler(android.os.Looper.getMainLooper())
                    .postDelayed(() -> enviarPelaAngel(comando), 400);
            return;
        }
        envioAngelPendente = null;
        envioAngelId = ""; // progresso tardio não reacende a faixa
        AngelAcessibilidadeService.desarmar();
        uiSeguro(() -> {
            if (sucesso) {
                passoEnvioAngel("✅ enviada");
                passoEnvioAngel("✅ Mensagem enviada pela Angel");
                registrarAngel("✅ Mensagem enviada pela Angel no "
                        + "WhatsApp, para "
                        + (comando != null
                            && !"eu-mesmo".equals(comando.para)
                            ? comando.para
                            : "a conversa com você mesmo")
                        + ":\n\""
                        + (comando != null ? comando.texto : "") + "\"\n"
                        + diagnosticoTexto());

            } else {
                registrarAngel("Envio da Angel falhou: " + motivo
                        + "\n" + diagnosticoTexto());
                mostrarFalhaEnvioAngel(comando, motivo);
            }
            // 2.0.27: faixa e mãozinha somem logo ao concluir
            // (900ms para ele ler o "enviada"), e a geração é
            // encerrada para nenhum aviso tardio reacender.
            new android.os.Handler(android.os.Looper.getMainLooper())
                    .postDelayed(() -> {
                        faixaAngelEncerrada = true;
                        esconderProgressoFlutuanteAngel();
                        esconderMaozinhaAngel();
                    }, sucesso ? 500 : 400);
            // Sucesso conclui a fila; falha espera o diálogo
            // (TENTAR DE NOVO continua o mesmo comando).
            if (sucesso) concluirComandoAngelDaFila();
        });
    }

    /**
     * Teclado da Angel (2.0.23): digitação pela acessibilidade já
     * permitida, sem teclado novo para ativar e sem pedir permissão
     * de novo. Só depois do "Permitir agora" vendo o texto exato:
     * ele abre o aplicativo, toca no campo e a Angel escreve o
     * texto e para aí. Nunca toca em enviar. No WhatsApp, só na
     * conversa dele com ele mesmo (conferido no serviço).
     */
    private void digitarPelaAngel(String texto) {
        faixaAngelEncerrada = false;
        if (!acessibilidadeAtivada()) {
            // Só fala de permissão se ela estiver desligada; com ela
            // ativada (ele já deu), nenhum diálogo pede de novo.
            aplicarFonteAngel(new AlertDialog.Builder(this)
                    .setTitle("⌨️ Teclado da Angel")
                    .setMessage("Para a Angel digitar em outros "
                            + "aplicativos, a acessibilidade dela "
                            + "precisa estar ativada.\n\n"
                            + estadoPermissoesAngel())
                    .setPositiveButton("Acessibilidade",
                            (d, w) -> abrirConfigAcessibilidade())
                    .setNegativeButton("Fechar", null).show());
            return;
        }
        AngelAcessibilidadeService.definirOuvinte(
                new AngelAcessibilidadeService.Ouvinte() {
                    @Override public void progresso(String passo) {
                        passoEnvioAngel("⌨️ Angel: " + passo);
                    }
                    @Override public void maoEm(int x, int y,
                            boolean toque) {
                        mostrarMaozinhaAngel(x, y, toque);
                    }
                    @Override public void resultado(boolean sucesso,
                            String motivo) {
                        uiSeguro(() -> {
                            if (sucesso) {
                                passoEnvioAngel("✅ texto digitado; "
                                        + "quem envia é você");
                                registrarAngel("✅ Angel digitou "
                                        + "o texto aprovado no campo "
                                        + "que você tocou, sem "
                                        + "enviar nada:\n\"" + texto
                                        + "\"");
                            } else {
                                passoEnvioAngel("⚠️ " + motivo);
                                registrarAngel("Digitação da Angel "
                                        + "não aconteceu: " + motivo);
                            }
                            new android.os.Handler(
                                    android.os.Looper.getMainLooper())
                                    .postDelayed(() -> {
                                        esconderProgressoFlutuanteAngel();
                                        esconderMaozinhaAngel();
                                    }, sucesso ? 2500 : 4000);
                        });
                    }
                });
        boolean armou = AngelAcessibilidadeService.armarDigitar(
                texto, 120000);
        if (!armou) {
            passoEnvioAngel("⚠️ Não consegui preparar a digitação "
                    + "agora.");
            return;
        }
        registrarAngel("⌨️ Angel pronta para digitar o texto "
                + "aprovado:\n\"" + texto + "\"");
        passoEnvioAngel("⌨️ abra o aplicativo e toque no campo; "
                + "eu digito e paro, sem enviar");
        mostrarMaozinhaAngel(-1, -1, false);
    }

    /** Tela manual do teclado da Angel (menu ⋮), para testar. */
    private void mostrarTecladoAngel() {
        final android.widget.EditText campo =
                new android.widget.EditText(this);
        campo.setHint("Texto que a Angel vai digitar");
        campo.setMinLines(2);
        aplicarFonteAngel(new AlertDialog.Builder(this)
                .setTitle("⌨️ Teclado da Angel")
                .setMessage("Escreva o texto, toque em \"Deixar "
                        + "pronto\", abra o WhatsApp (só na conversa "
                        + "com você mesmo) ou outro aplicativo e "
                        + "toque no campo: a Angel digita o texto e "
                        + "para aí, sem tocar em enviar. Quem envia "
                        + "é você. Vale por 2 minutos e usa a "
                        + "acessibilidade que você já ativou, sem "
                        + "pedir permissão de novo.")
                .setView(campo)
                .setPositiveButton("Deixar pronto", (d, w) -> {
                    String texto = campo.getText().toString();
                    if (texto.trim().isEmpty()) {
                        Toast.makeText(this, "Escreva um texto "
                                + "primeiro.", Toast.LENGTH_SHORT)
                                .show();
                        return;
                    }
                    digitarPelaAngel(texto);
                })
                .setNegativeButton("Fechar", null).show());
    }

    private void enviarPelaAngel(ComandoAngel comando) {
        faixaAngelEncerrada = false;
        envioAngelPendente = comando;
        envioAngelId = String.valueOf(System.currentTimeMillis());
        envioAngelExpira = System.currentTimeMillis() + 120000;
        paginaRespondeuEnvio = false;
        acessibilidadeTentada = false;
        avisoPermissoesMostrado = false;
        recuperacoesEnvioAngel = 0;
        ultimoProgressoPaginaEnvio = "";
        tempoUltimoProgressoPaginaEnvio = System.currentTimeMillis();
        diagnosticoEnvioAngel.clear();
        passoEnvioAngel("🤖 Angel: abrindo o WhatsApp…");
        mostrarMaozinhaAngel(-1, -1, false);
        if (sobreposicaoAtivada() && acessibilidadeAtivada()) {
            // Ele já ativou as duas (29/12/2026): silêncio sobre
            // permissão, direto ao envio. Não vou pedir de novo.
        } else {
            passoEnvioAngel("⚙️ Permissões: sobreposição "
                    + (sobreposicaoAtivada() ? "ativada" : "desativada")
                    + ", acessibilidade "
                    + (acessibilidadeAtivada() ? "ativada" : "desativada")
                    + ". Se a página não responder, eu peço para ativar.");
        }
        if (!erroExtensaoEnvioAngel.isEmpty()) {
            passoEnvioAngel("⚠️ A parte interna do envio falhou ao "
                    + "registrar: " + erroExtensaoEnvioAngel);
        }
        abrirMiniAppPorNomeOuUrl("WhatsApp", "");
        mandarEnvioParaPagina();
        // Reenvia com paciência até a página conectar: a sessão do
        // painel pode ainda estar carregando quando ele toca em
        // "Permitir agora". O roteiro ignora comando repetido.
        final String id = envioAngelId;
        android.os.Handler relogio =
                new android.os.Handler(android.os.Looper.getMainLooper());
        // 2.0.23 velocidade: vigia com ticks curtos no começo
        // (300ms, 600ms, 1s, 1,5s, 2s...) em vez de esperar 1s por
        // rodada; a acessibilidade assume já aos 600ms se a página
        // pintou e não respondeu. Direto ao clique ao carregar.
        final long[] ticksMs = new long[120];
        long[] primeiros = {100, 250, 500, 800, 1200, 1700, 2300,
                3000, 4000, 5000, 6000};
        for (int i = 0; i < ticksMs.length; i++) {
            ticksMs[i] = i < primeiros.length ? primeiros[i]
                    : 6000 + (i - primeiros.length + 1) * 1000L;
        }
        for (int vez = 1; vez <= 110; vez++) {
            final int rodada = vez;
            final long tickMs = ticksMs[vez - 1];
            relogio.postDelayed(() -> {
                if (!id.equals(envioAngelId) || envioAngelPendente == null)
                    return;
                if (!acessibilidadeTentada && !paginaRespondeuEnvio) mandarEnvioParaPagina();
                // Vigia da tela preta (print do Lucas 23:54): painel
                // aberto, sobreposição mostrando progresso, mas a
                // página do WhatsApp toda preta sem pintar e sem
                // responder. A sessão reaproveitada de painel fechado
                // voltava sem nova superfície e inativa: a árvore de
                // acessibilidade existia, mas nada desenhava nem a
                // página processava o clique. Escada de recuperação
                // com progresso na tela, sem clicar no nada:
                // 6s reanexa a superfície e reativa; 15s recarrega;
                // 24s recria a sessão com o login guardado.
                boolean pintou = whatsAppPintado();
                // 2.0.28: parte interna nunca conectou (vídeo
                // 15:28): recarrega a sessão uma vez aos 4s em
                // vez de esperar o timeout inteiro.
                if (tickMs == 4000 && portaEnvioAngel == null
                        && !paginaRespondeuEnvio
                        && !acessibilidadeTentada)
                    recuperarWhatsAppEnvioAngel(2);
                if (!pintou && !paginaRespondeuEnvio
                        && !acessibilidadeTentada
                        && !whatsAppCarregandoEnvio()) {
                    if (tickMs == 6000) recuperarWhatsAppEnvioAngel(1);
                    else if (tickMs == 15000) recuperarWhatsAppEnvioAngel(2);
                    else if (tickMs == 24000) recuperarWhatsAppEnvioAngel(3);
                }
                // Rápido (2.0.18/2.0.22, "demora mil anos", "já
                // terminou de carregar já vai direto"): se em 2
                // segundos a página não respondeu, a acessibilidade
                // assume e guia clicando de verdade. Só clica com a
                // página pintada/respondendo, ou depois da escada de
                // recuperação da tela preta: nunca em tela vazia.
                // 2.0.25 (Lucas 29/12 14:48: "só abre o teclado e
                // fica"): armar a acessibilidade aos 600ms fazia os
                // dois caminhos mexerem ao mesmo tempo — a página
                // focava o campo (teclado abria) e a acessibilidade
                // clicava por cima, um atrapalhando o outro, até
                // pedir TENTAR DE NOVO. Agora a página tem a vez
                // primeiro: a acessibilidade só assume se a página
                // ficar muda por 4s (sem nenhum progresso) ou se o
                // progresso parar (vigia do campo vazio abaixo).
                boolean paginaMuda = !paginaRespondeuEnvio
                        && tickMs >= 2500;
                if (paginaMuda && !whatsAppCarregandoEnvio()
                        && (pintou || tickMs >= 27000))
                    tentarAcessibilidadeAngel(id);
                // Vigia do campo vazio (print 29/12 00:10): a página
                // respondeu e abriu a conversa, mas parou antes de
                // escrever/enviar. Se o progresso da página ficar
                // 12s sem avançar e ela não estiver enviando, a
                // acessibilidade assume (permissões já ativadas por
                // ele, sem pedir de novo) e a página é cancelada
                // para não duplicar.
                if (paginaRespondeuEnvio && !acessibilidadeTentada
                        && acessibilidadeAtivada()
                        && System.currentTimeMillis()
                                - tempoUltimoProgressoPaginaEnvio > 6000
                        && !ultimoProgressoPaginaEnvio.contains("carregando")) {
                    passoEnvioAngel("🤖 Angel: a conversa abriu, "
                            + "mas o texto não entrou; vou direto "
                            + "ao campo de mensagem…");
                    tentarAcessibilidadeAngel(id);
                }
            }, tickMs);
        }
        // Se a página não responder, falha explicada, nunca calada.
        relogio.postDelayed(() -> {
            if (id.equals(envioAngelId) && envioAngelPendente != null) {
                final ComandoAngel pendenteTimeout = envioAngelPendente;
                envioAngelPendente = null;
                String onde = portaEnvioAngel == null
                        ? "a parte interna do envio nunca conectou nesta "
                          + "sessão do WhatsApp (registro por sessão)"
                        : "a parte interna conectou, mas não confirmou "
                          + "o resultado";
                AngelAcessibilidadeService.desarmar();
                registrarAngel("Envio da Angel falhou: " + onde + ".\n"
                        + diagnosticoTexto());
                esconderMaozinhaAngel();
                if (tentativasAutomaticasEnvio < 1) {
                    tentativasAutomaticasEnvio++;
                    passoEnvioAngel("🤖 Angel: demorou demais; "
                            + "recuperando e tentando de novo "
                            + "sozinha, sem você clicar…");
                    enviarPelaAngel(pendenteTimeout);
                    return;
                }
                mostrarFalhaEnvioAngel(pendenteTimeout,
                        "não consegui confirmar o envio (" + onde
                                + "). Confira a conversa com você "
                                + "mesmo antes de tentar de novo, "
                                + "para não duplicar a mensagem");
                relogio.postDelayed(this::esconderProgressoFlutuanteAngel,
                        4000);
            }
        }, 45000);
    }

    /** WhatsApp do painel desenhou de verdade na tela? */
    private boolean whatsAppPintado() {
        return painelLateral != null
                && painelLateral.getVisibility() == View.VISIBLE
                && abaMiniAppAberto != null
                && !abaMiniAppAberto.morta
                && abaMiniAppAberto.sessao != null
                && abaMiniAppAberto.sessao.isOpen()
                && abaMiniAppAberto.paginaPintada;
    }

    /**
     * Recuperação da tela preta durante o envio (2.0.16), em escada:
     * 1) reanexa a sessão na vista do painel (nova superfície do
     *    motor) e reativa com prioridade máxima;
     * 2) alivia a memória e recarrega a página, login guardado;
     * 3) recria a sessão do zero no WhatsApp, login guardado.
     * Cada passo aparece na tela e no diagnóstico. O comando é
     * reenviado quando a parte interna reconectar.
     */
    private void recuperarWhatsAppEnvioAngel(int nivel) {
        if (envioAngelPendente == null) return;
        recuperacoesEnvioAngel = Math.max(recuperacoesEnvioAngel, nivel);
        Aba aba = abaMiniAppAberto;
        if (aba == null || painelLateral == null
                || painelLateral.getVisibility() != View.VISIBLE) {
            passoEnvioAngel("🤖 Angel: o painel do WhatsApp não estava "
                    + "visível; abrindo de novo com o login guardado…");
            abrirMiniAppPorNomeOuUrl("WhatsApp", "");
            return;
        }
        aba.paginaPintada = false;
        if (nivel <= 1) {
            passoEnvioAngel("🤖 Angel: a tela do WhatsApp ficou preta "
                    + "sem desenhar; reanexando a página e reativando…");
            reanexarVistaLateral(aba);
        } else if (nivel == 2) {
            passoEnvioAngel("🤖 Angel: a tela continua preta; aliviando "
                    + "a memória e recarregando o WhatsApp com o login "
                    + "guardado…");
            aliviarMemoria(aba);
            reanexarVistaLateral(aba);
            try {
                if (aba.sessao != null && aba.sessao.isOpen())
                    aba.sessao.reload();
            } catch (Throwable ignorado) { }
        } else {
            passoEnvioAngel("🤖 Angel: a tela continua preta; recriando "
                    + "a sessão do WhatsApp com o login guardado…");
            aliviarMemoria(aba);
            if (aba.url == null || !aba.url.contains("web.whatsapp.com"))
                aba.url = "https://web.whatsapp.com";
            aba.morta = false;
            recuperarAba(aba);
        }
        aplicarPrioridades();
        final String id = envioAngelId;
        new android.os.Handler(android.os.Looper.getMainLooper())
                .postDelayed(() -> {
                    if (id.equals(envioAngelId)
                            && envioAngelPendente != null
                            && !acessibilidadeTentada)
                        mandarEnvioParaPagina();
                }, 2500);
    }

    /** Força nova superfície do motor na vista do painel. */
    private void reanexarVistaLateral(Aba aba) {
        if (vistaLateral == null || aba == null || aba.sessao == null)
            return;
        uiSeguro(() -> {
            try {
                if (vistaLateral.getSession() == aba.sessao)
                    vistaLateral.releaseSession();
                vistaLateral.setSession(aba.sessao);
            } catch (Throwable erro) {
                RegistroErro.gravar(this, erro);
            }
            vistaLateral.post(() -> {
                aplicarPrioridades();
                try {
                    if (aba.sessao != null && aba.sessao.isOpen()) {
                        aba.sessao.setActive(true);
                        aba.sessao.setPriorityHint(
                                GeckoSession.PRIORITY_HIGH);
                    }
                    vistaLateral.requestNewSurface();
                } catch (Throwable ignorado) { }
            });
        });
    }

    /**
     * Motivo curto para o diálogo (2.0.19): o Lucas leu o diálogo
     * branco longo como pedido de permissão de novo, sendo que ele
     * já deu as permissões. Agora é uma frase direta; o passo a
     * passo completo fica só em "📜 O que a Angel fez aqui".
     */
    private String motivoCurtoEnvio(String motivo) {
        String m = motivo == null ? "" : motivo.trim();
        m = m.replaceFirst("^acessibilidade:\\s*", "");
        m = m.replaceFirst("^passo \\d+ falhou:\\s*", "");
        int ponto = m.indexOf(". ");
        if (ponto > 40) m = m.substring(0, ponto);
        if (m.length() > 200) m = m.substring(0, 200).trim() + "…";
        if (m.isEmpty()) m = "não consegui confirmar a mensagem";
        return Character.toUpperCase(m.charAt(0)) + m.substring(1);
    }

    private void mostrarFalhaEnvioAngel(ComandoAngel comando,
            String motivo) {
        AlertDialog.Builder erro = new AlertDialog.Builder(this)
                .setTitle("🤖 Envio da Angel")
                .setMessage("Não consegui enviar desta vez. "
                        + motivoCurtoEnvio(motivo) + ".\n\n"
                        + "O detalhe ficou em \"📜 O que a Angel "
                        + "fez aqui\", no menu ⋮.")
                .setPositiveButton("Entendi", null);
        final boolean[] tentouDeNovo = {false};
        if (comando != null) {
            // Tentar de novo retoma o envio já autorizado, sem
            // pedir nada de novo além do toque dele.
            erro.setNeutralButton("TENTAR DE NOVO", (d, w) -> {
                tentouDeNovo[0] = true;
                enviarPelaAngel(comando);
            });
        }
        AlertDialog dialogoErro = aplicarFonteAngel(erro.show());
        dialogoErro.setOnDismissListener(d -> {
            if (!tentouDeNovo[0]) concluirComandoAngelDaFila();
        });
    }

    private String diagnosticoTexto() {
        StringBuilder b = new StringBuilder("Passo a passo da Angel:");
        for (String passo : diagnosticoEnvioAngel)
            b.append("\n• ").append(passo);
        return b.toString();
    }

    private void mandarEnvioParaPagina() {
        if (portaEnvioAngel == null || envioAngelPendente == null) return;
        if (System.currentTimeMillis() > envioAngelExpira) return;
        try {
            JSONObject cmd = new JSONObject();
            cmd.put("comando", "enviarWhatsApp");
            cmd.put("id", envioAngelId);
            cmd.put("texto", envioAngelPendente.texto);
            cmd.put("para", envioAngelPendente.para);
            portaEnvioAngel.postMessage(cmd);
            if (diagnosticoEnvioAngel.stream().noneMatch(
                    t -> t.contains("comando entregue"))) {
                passoEnvioAngel("🤖 Angel: comando entregue ao "
                        + "WhatsApp, guiando na página…");
            }
        } catch (Exception e) {
            passoEnvioAngel("⚠️ Falha ao entregar o comando: " + e);
        }
    }

    private WebExtension.MessageDelegate delegadoEnvioAngel() {
        return new WebExtension.MessageDelegate() {
            @Override
            public GeckoResult<Object> onMessage(String aplicativo, Object mensagem,
                    WebExtension.MessageSender remetente) {
                if (mensagem instanceof JSONObject)
                    tratarResultadoEnvioAngel((JSONObject) mensagem);
                return GeckoResult.fromValue(null);
            }
            @Override
            public void onConnect(WebExtension.Port porta) {
                portaEnvioAngel = porta;
                porta.setDelegate(new WebExtension.PortDelegate() {
                    @Override public void onPortMessage(Object mensagem, WebExtension.Port p) {
                        if (mensagem instanceof JSONObject)
                            tratarResultadoEnvioAngel((JSONObject) mensagem);
                    }
                    @Override public void onDisconnect(WebExtension.Port p) {
                        if (portaEnvioAngel == p) portaEnvioAngel = null;
                    }
                });
                // Página do WhatsApp acabou de carregar: se há envio
                // confirmado esperando, manda agora.
                mandarEnvioParaPagina();
            }
        };
    }

    private void tratarResultadoEnvioAngel(JSONObject msg) {
        if ("angelEnvioMao".equals(msg.optString("tipo"))) {
            if (!envioAngelId.equals(msg.optString("id"))) return;
            // Coordenadas da página -> tela do celular, pela posição
            // e tamanho da vista do painel do WhatsApp.
            try {
                double larguraJanela = msg.optDouble("larguraJanela", 0);
                double alturaJanela = msg.optDouble("alturaJanela", 0);
                if (vistaLateral != null && larguraJanela > 0
                        && alturaJanela > 0) {
                    int[] pos = new int[2];
                    vistaLateral.getLocationOnScreen(pos);
                    int x = pos[0] + (int) (msg.optDouble("x", 0)
                            * vistaLateral.getWidth() / larguraJanela);
                    int y = pos[1] + (int) (msg.optDouble("y", 0)
                            * vistaLateral.getHeight() / alturaJanela);
                    mostrarMaozinhaAngel(x, y, msg.optBoolean("toque"));
                }
            } catch (Throwable ignorado) { }
            return;
        }
        if ("angelEnvioProgresso".equals(msg.optString("tipo"))) {
            if (envioAngelId.equals(msg.optString("id"))) {
                paginaRespondeuEnvio = true;
                ultimoProgressoPaginaEnvio = msg.optString("texto");
                tempoUltimoProgressoPaginaEnvio =
                        System.currentTimeMillis();
                passoEnvioAngel("🤖 Angel: " + msg.optString("texto"));
            }
            return;
        }
        if (!"angelEnvioResultado".equals(msg.optString("tipo"))) return;
        if (!envioAngelId.equals(msg.optString("id"))) return;
        if (envioAngelPendente == null) return;
        paginaRespondeuEnvio = true;
        final boolean sucesso = msg.optBoolean("sucesso");
        final String motivo = msg.optString("motivo");
        if (!sucesso && acessibilidadeTentada) {
            // 2.0.25: a acessibilidade já assumiu e vai reportar o
            // resultado dela. A falha/cancelamento da página não
            // pode encerrar o envio no meio (era o TENTAR DE NOVO
            // aparecendo com o teclado aberto e nada digitado).
            diagnosticoEnvioAngel.add("⚠️ A página parou: " + motivo
                    + " (a acessibilidade continua guiando)");
            return;
        }
        if (!sucesso && !acessibilidadeTentada) {
            // A página tentou e falhou: a acessibilidade guia de
            // verdade antes de declarar falha (ou pede para ativar).
            diagnosticoEnvioAngel.add("⚠️ A página não conseguiu: "
                    + motivo);
            passoEnvioAngel("⚠️ " + motivoCurtoEnvio(motivo));
            tentarAcessibilidadeAngel(envioAngelId);
            if (acessibilidadeTentada || avisoPermissoesMostrado) return;
        }
        concluirEnvioAngel(sucesso, motivo);
    }

    private void abrirMiniAppPorNomeOuUrl(String nome, String url) {
        for (Map<String, Object> app : miniApps()) {
            String nomeApp = Json.texto(app, "nome", "");
            String urlApp = Json.texto(app, "url", "");
            if ((!nome.isEmpty() && nomeApp.equalsIgnoreCase(nome))
                    || (!url.isEmpty() && urlApp.equals(url))) {
                abrirMiniApp(nomeApp, urlApp);
                return;
            }
        }
        if (!url.isEmpty()) abrirLinkDeFora(url);
        else Toast.makeText(this, "Mini aplicativo não encontrado: " + nome,
                Toast.LENGTH_LONG).show();
    }

    /** Registro simples do que a Angel fez aqui, para ele conferir. */
    private void registrarAngel(String descricao) {
        // 2.0.28: JSON+disco fora da thread principal (ANR).
        new Thread(() -> registrarAngelEmSegundoPlano(descricao),
                "registro-angel").start();
    }
    private synchronized void registrarAngelEmSegundoPlano(
            String descricao) {
        try {
            JSONArray arr = new JSONArray(prefs.getString("angel_registro", "[]"));
            JSONObject item = new JSONObject();
            item.put("quando", System.currentTimeMillis());
            item.put("o_que", descricao);
            JSONArray novo = new JSONArray();
            novo.put(item);
            for (int i = 0; i < arr.length() && novo.length() < 50; i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) novo.put(o);
            }
            prefs.edit().putString("angel_registro", novo.toString()).apply();
        } catch (Exception ignorado) { }
    }

    private void mostrarAngelPodeUsar() {
        boolean ligado = prefs.getBoolean("angel_pode_usar", false);
        aplicarFonteAngel(new AlertDialog.Builder(this)
                .setTitle("🤖 Angel pode usar este navegador")
                .setMessage("Com isto ativado, a Angel pode pedir para abrir "
                        + "um endereço, abrir um mini aplicativo (como o "
                        + "WhatsApp), deixar um texto pronto para você "
                        + "colar e enviar uma mensagem para a conversa "
                        + "com você mesmo no WhatsApp.\n\nNada acontece "
                        + "escondido: cada pedido aparece na tela com o "
                        + "texto exato e só anda com o seu toque de "
                        + "confirmação. Esse toque autoriza aquela "
                        + "mensagem exata, e aí a Angel guia e envia ela "
                        + "mesma. Publicar, comprar ou apagar continua "
                        + "sendo sempre o seu toque. A Angel não lê suas "
                        + "outras conversas por aqui.\n\n"
                        + estadoPermissoesAngel() + "\n\n"
                        + "Agora está: " + (ligado ? "ATIVADO" : "DESATIVADO"))
                .setPositiveButton(ligado ? "Desativar" : "Ativar", (d, w) -> {
                    prefs.edit().putBoolean("angel_pode_usar", !ligado).apply();
                    Toast.makeText(this, !ligado
                            ? "Angel pode usar este navegador: ativado."
                            : "Angel pode usar este navegador: desativado.",
                            Toast.LENGTH_LONG).show();
                })
                .setNeutralButton("⚙️ Permissões da Angel",
                        (d, w) -> mostrarPermissoesAngel())
                .setNegativeButton("Fechar", null).show());
    }

    /**
     * Modo automático da Angel (2.0.26, pedido do Lucas 29/12
     * 15:01): ele ativa UMA vez aqui e, quando pedir para a Angel
     * enviar uma mensagem no WhatsApp para alguém, ela envia
     * sozinha, sem ele precisar clicar em nada. Pode desligar a
     * qualquer hora neste mesmo lugar. Desligado, cada envio
     * continua pedindo o "Permitir agora" com o texto exato.
     */
    private void mostrarModoAutomaticoAngel() {
        boolean ligado = prefs.getBoolean("angel_modo_automatico", false);
        aplicarFonteAngel(new AlertDialog.Builder(this)
                .setTitle("⚡ Modo automático da Angel")
                .setMessage("Com isto ativado, quando você pedir "
                        + "para a Angel enviar uma mensagem no "
                        + "WhatsApp para alguém, ela envia sozinha, "
                        + "automaticamente, sem você precisar clicar "
                        + "em nada.\n\nEla confere o nome no "
                        + "cabeçalho da conversa antes de escrever e "
                        + "enviar: se a conversa aberta não for a da "
                        + "pessoa certa, ela não escreve nada. Nunca "
                        + "abre configurações nem avatar. O progresso "
                        + "aparece na faixa azul de cima, com a "
                        + "mãozinha, e tudo fica registrado em \"📜 O "
                        + "que a Angel fez aqui\".\n\nVocê ativa uma "
                        + "vez só e pode desligar aqui quando quiser. "
                        + "Desligado, cada envio volta a pedir o seu "
                        + "toque em \"Permitir agora\" vendo o texto "
                        + "exato.\n\nAgora está: "
                        + (ligado ? "ATIVADO ⚡" : "DESATIVADO"))
                .setPositiveButton(ligado ? "Desligar" : "Ativar", (d, w) -> {
                    SharedPreferences.Editor e = prefs.edit()
                            .putBoolean("angel_modo_automatico", !ligado);
                    if (!ligado) e.putBoolean("angel_pode_usar", true);
                    e.apply();
                    Toast.makeText(this, !ligado
                            ? "Modo automático da Angel: ativado. "
                              + "Ela envia sozinha quando você pedir."
                            : "Modo automático da Angel: desligado. "
                              + "Cada envio pede o seu toque de novo.",
                            Toast.LENGTH_LONG).show();
                    registrarAngel(!ligado
                            ? "⚡ Você ativou o modo automático da Angel."
                            : "⚡ Você desligou o modo automático da Angel.");
                })
                .setNegativeButton("Fechar", null).show());
    }

    private void mostrarRegistroAngel() {
        StringBuilder texto = new StringBuilder();
        try {
            JSONArray arr = new JSONArray(prefs.getString("angel_registro", "[]"));
            java.text.SimpleDateFormat formato = new java.text.SimpleDateFormat(
                    "dd/MM/yyyy HH:mm", java.util.Locale.forLanguageTag("pt-BR"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                texto.append(formato.format(new java.util.Date(
                        o.optLong("quando")))).append("\n")
                        .append(o.optString("o_que")).append("\n\n");
            }
        } catch (Exception ignorado) { }
        if (texto.length() == 0) {
            texto.append("A Angel ainda não fez nada neste navegador.");
        }
        ScrollView rolagem = new ScrollView(this);
        TextView tv = rotulo(texto.toString(), (int) fonteAngelSp(), 0xFF17233B, false);
        tv.setPadding(dp(20), dp(12), dp(20), dp(12));
        rolagem.addView(tv);
        new AlertDialog.Builder(this)
                .setTitle("📜 O que a Angel fez aqui")
                .setView(rolagem)
                .setPositiveButton("Fechar", null)
                .setNeutralButton("Apagar registro", (d, w) ->
                        prefs.edit().remove("angel_registro").apply())
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        telaEmPrimeiroPlano = true;
        // 2.0.32: voltar ao navegador pede superfície nova para a
        // página visível desenhar de novo (sem recarregar nada).
        if (geckoView != null && abaAtual != null
                && !abaAtual.mostrandoInicio && !abaAtual.miniApp
                && (painelLateral == null
                    || painelLateral.getVisibility() != View.VISIBLE)) {
            final Aba visivel = abaAtual;
            geckoView.post(() -> {
                if (visivel != abaAtual) return;
                if (painelLateral != null
                        && painelLateral.getVisibility() == View.VISIBLE)
                    return;
                aplicarPrioridades();
                try { geckoView.requestNewSurface(); }
                catch (Throwable ignorado) { }
            });
            if (!abaAtual.paginaPintada && abaAtual.url != null
                    && abaAtual.url.startsWith("http")) {
                abaAtual.vigiaTentativas = 0;
                agendarVigiaPaginaBranca(abaAtual, abaAtual.url,
                        abaAtual.geracaoCarga);
            }
        }
        mostrarComandoAngelPendente();
        if (apkAtualizacaoPendente != null
                && (Build.VERSION.SDK_INT < 26
                    || getPackageManager().canRequestPackageInstalls())) {
            File apk = apkAtualizacaoPendente;
            apkAtualizacaoPendente = null;
            abrirInstalador(apk);
        }
    }

    @Override
    protected void onPause() {
        telaEmPrimeiroPlano = false;
        super.onPause();
        salvarAbas();
    }

    @Override
    protected void onDestroy() {
        if (servicoMidiaLigado) pararServicoMidia();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (painelLateral != null && painelLateral.getVisibility() == View.VISIBLE) {
            Aba lateral = abaMiniAppAberto;
            if (lateral != null && lateral.podeVoltar && lateral.sessao != null
                    && lateral.sessao.isOpen()) {
                // Dentro do mini aplicativo, voltar sai da conversa e
                // volta para a lista, como num aplicativo de verdade.
                lateral.sessao.goBack();
            } else {
                fecharPainelLateral();
            }
        } else if (abaAtual != null && !abaAtual.mostrandoInicio && abaAtual.podeVoltar) {
            abaAtual.sessao.goBack();
        } else if (abaAtual != null && !abaAtual.mostrandoInicio) {
            carregarNaAba(abaAtual, HOME);
        } else {
            super.onBackPressed();
        }
    }

    private void pedirNotificacoesSePreciso() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQ_NOTIFICACAO);
        }
    }

    /** Startpage padrão de fábrica (normal e anônimo), uma migração só. */
    private void migrarStartpagePadrao() {
        if (!prefs.getBoolean("migracao_startpage_121", false)) {
            prefs.edit()
                    .putString("motor_busca", "startpage")
                    .putString("motor_busca_anonimo", "startpage")
                    .putBoolean("migracao_startpage_121", true)
                    .apply();
        }
    }

    // Chave de acesso (passkey/WebAuthn) DESLIGADA de propósito na 2.0.5:
    // a consulta automática que a página de login do Google dispara
    // derrubava o navegador no celular do Lucas (NoClassDefFoundError
    // dentro do Play Services/FIDO), mesmo com a classe presente no APK
    // e com a guarda do laço principal. Sem delegate registrado e com a
    // preferência do motor desligada (ver runtime()), a página nem
    // dispara essa consulta: o login segue por e-mail, senha e
    // verificação em duas etapas. Só religar quando funcionar de verdade.

    // ---------- motor Gecko ----------

    private GeckoRuntime runtime() {
        if (runtime == null) {
            boolean escuro = prefs.getBoolean("ext_tema_escuro", false);
            String arquivoConfigMotor = escreverConfigMotorSemChaveAcesso();
            GeckoRuntimeSettings.Builder construtorAjustes =
                    new GeckoRuntimeSettings.Builder();
            construtorAjustes.locales(new String[]{"pt-BR"})
                    .preferredColorScheme(escuro
                            ? GeckoRuntimeSettings.COLOR_SCHEME_DARK
                            : GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM)
                    .loginAutofillEnabled(false)
                    .extensionsWebAPIEnabled(true)
                    .extensionsProcessEnabled(true)
                    .globalPrivacyControlEnabled(true)
                    .contentBlocking(new org.mozilla.geckoview.ContentBlocking.Settings.Builder()
                            .safeBrowsing(org.mozilla.geckoview.ContentBlocking.SafeBrowsing.DEFAULT)
                            .antiTracking(org.mozilla.geckoview.ContentBlocking.AntiTracking.DEFAULT)
                            .build())
                    .forceUserScalableEnabled(true)
                    .doubleTapZoomingEnabled(true)
                    .automaticFontSizeAdjustment(true);
            if (arquivoConfigMotor != null) {
                construtorAjustes.configFilePath(arquivoConfigMotor);
            }
            GeckoRuntimeSettings ajustes = construtorAjustes.build();
            runtime = GeckoRuntime.create(this, ajustes);
            desligarChaveAcessoNoMotor();
            aplicarCookiesMotor();
            configurarExtensoes(runtime);
            configurarAutofill(runtime);
        }
        return runtime;
    }

    /**
     * Arquivo de configuração do motor aplicado já na criação, antes de
     * qualquer página: desliga o WebAuthn/chave de acesso no Gecko para a
     * página de login do Google nem disparar a consulta automática que
     * derrubava o navegador. Login por senha continua normal.
     */
    private String escreverConfigMotorSemChaveAcesso() {
        try {
            java.io.File arquivo = new java.io.File(getFilesDir(),
                    "motor-sem-chave-acesso.yaml");
            String conteudo = "prefs:\n"
                    + "  security.webauth.webauthn: false\n"
                    + "  security.webauth.webauthn_enable_softtoken: false\n"
                    + "  security.webauth.webauthn_enable_usbtoken: false\n"
                    + "  security.webauth.u2f: false\n";
            java.io.FileOutputStream saida = new java.io.FileOutputStream(arquivo);
            saida.write(conteudo.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            saida.close();
            return arquivo.getAbsolutePath();
        } catch (Throwable erro) {
            return null;
        }
    }

    /** Cinto e suspensório: grava as mesmas preferências no perfil. */
    private void desligarChaveAcessoNoMotor() {
        String[] preferencias = {
                "security.webauth.webauthn",
                "security.webauth.webauthn_enable_softtoken",
                "security.webauth.webauthn_enable_usbtoken",
                "security.webauth.u2f"};
        for (String nome : preferencias) {
            try {
                org.mozilla.geckoview.GeckoPreferenceController.setGeckoPref(
                        nome, Boolean.FALSE,
                        org.mozilla.geckoview.GeckoPreferenceController.PREF_BRANCH_USER);
            } catch (Throwable ignorado) { }
        }
    }

    private void aplicarModoEscuroMotor() {
        if (runtime == null) return;
        boolean escuro = prefs.getBoolean("ext_tema_escuro", false);
        runtime.getSettings().setPreferredColorScheme(escuro
                ? GeckoRuntimeSettings.COLOR_SCHEME_DARK
                : GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM);
    }

    /** Páginas vazias internas do motor: nunca são conteúdo para a pessoa. */
    static boolean ehPaginaVaziaDoMotor(String url) {
        if (url == null) return false;
        String u = url.trim().toLowerCase();
        return u.equals("about:blank") || u.equals("about:home")
                || u.equals("about:newtab") || u.equals(HOME);
    }

    /** WhatsApp Web só deixa entrar com identidade de computador. */
    static boolean precisaModoDesktop(String url) {
        return url != null && url.toLowerCase().contains("web.whatsapp.com");
    }

    /**
     * Causa da 2.0.12/2.0.13 não mexer no WhatsApp (relato do Lucas
     * 28/12/2026 22:58): o delegado de mensagens estava registrado só
     * na extensão, que é o canal do script de fundo. Script de
     * CONTEÚDO (o que roda dentro da página do WhatsApp) só conecta
     * com o delegado registrado POR SESSÃO, em
     * sessao.getWebExtensionController().setMessageDelegate(...).
     * Sem isso, connectNative nunca conectava, a porta ficava nula e
     * o comando era descartado calado. Agora toda sessão nova registra
     * as partes internas, e quando elas terminam de instalar o
     * registro é refeito nas sessões que já existem.
     */
    private void registrarPartesInternas(GeckoSession sessao) {
        try {
            if (extensaoEnvioAngel != null) {
                sessao.getWebExtensionController().setMessageDelegate(
                        extensaoEnvioAngel, delegadoEnvioAngel(),
                        "navegadordinamico");
            }
            if (extensaoDublagem != null) {
                sessao.getWebExtensionController().setMessageDelegate(
                        extensaoDublagem, delegadoDublagem(),
                        "navegadordinamico");
            }
        } catch (Throwable erro) {
            RegistroErro.gravar(this, erro);
        }
    }

    private void registrarPartesInternasEmTodas() {
        for (Aba a : abas)
            if (a.sessao != null) registrarPartesInternas(a.sessao);
        for (GeckoSession sessao : sessoesLateral.values())
            registrarPartesInternas(sessao);
    }

    private GeckoSession novaSessao(final Aba aba) { return novaSessao(aba, true); }

    /**
     * Cria a sessão da aba. Quando o motor pede uma sessão nova
     * (onNewSession/onNewTab: janela nova, target=_blank, popup), a
     * sessão entregue tem que estar FECHADA — quem abre é o motor.
     * Entregar sessão já aberta gera AssertionError "Must use an
     * unopened GeckoSession instance" e derruba o navegador (erro do
     * Lucas ao tentar entrar no WhatsApp Web, 28/12/2026 20:57).
     */
    private GeckoSession novaSessao(final Aba aba, boolean abrir) {
        // Encaixe de aplicativo (2.0.8): o WhatsApp Web precisa de
        // identidade de computador para deixar entrar, mas a LARGURA tem
        // que ser a do celular, senão a página vem em layout largo de
        // computador espremido e cortado na esquerda (print do Lucas,
        // 28/12/2026 21:11). Mini aplicativo sempre com largura de
        // celular e modo "standalone" (cara de aplicativo instalado).
        boolean whatsapp = precisaModoDesktop(aba.url);
        boolean identidadeDesktop = whatsapp || (!aba.miniApp
                && (aba.desktop || prefs.getBoolean("ext_modo_desktop", false)));
        boolean larguraDesktop = identidadeDesktop && !whatsapp && !aba.miniApp;
        GeckoSessionSettings ajustes = new GeckoSessionSettings.Builder()
                .usePrivateMode(aba.anonima)
                .useTrackingProtection(
                        prefs.getBoolean("ext_bloqueio_anuncios", true))
                .userAgentMode(identidadeDesktop
                        ? GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                        : GeckoSessionSettings.USER_AGENT_MODE_MOBILE)
                .viewportMode(larguraDesktop
                        ? GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
                        : GeckoSessionSettings.VIEWPORT_MODE_MOBILE)
                .displayMode(aba.miniApp
                        ? GeckoSessionSettings.DISPLAY_MODE_STANDALONE
                        : GeckoSessionSettings.DISPLAY_MODE_BROWSER)
                .suspendMediaWhenInactive(
                        !prefs.getBoolean("reproducao_segundo_plano", true))
                .allowJavascript(true)
                .build();
        GeckoSession sessao = new GeckoSession(ajustes);
        registrarPartesInternas(sessao);
        sessao.setNavigationDelegate(new GeckoSession.NavigationDelegate() {
            @Override
            public void onLocationChange(GeckoSession s, String url,
                    List<GeckoSession.PermissionDelegate.ContentPermission> perms,
                    Boolean hasUserGesture) {
                if (url == null) return;
                // O Gecko avisa "about:blank" ao abrir a sessão. Isso NÃO é
                // uma página: a página inicial é a tela nativa do aplicativo.
                // Sem este cuidado, a tela inicial sumia e ficava só a
                // página vazia do motor (branca ou preta) — bug da 2.0.1.
                if (ehPaginaVaziaDoMotor(url)) {
                    // Aviso inicial da sessão enquanto um site pedido ainda
                    // carrega: ignora, senão escondia o site que está vindo.
                    if (aba.urlEsperada != null) return;
                    // 2.0.32: about:blank tardio (popup, redirecionamento)
                    // depois de uma página já desenhada não joga a aba
                    // de volta para a página inicial escondendo o site.
                    if (aba.paginaPintada && aba.url != null
                            && aba.url.startsWith("http")
                            && !Boolean.TRUE.equals(hasUserGesture))
                        return;
                    aba.url = HOME;
                    aba.mostrandoInicio = true;
                    aba.titulo = "Nova aba";
                    aba.chipTitulo.setText(aba.anonima ? "🕵️ Nova aba" : "Nova aba");
                    if (aba == abaAtual) {
                        atualizarBarraEndereco();
                        atualizarTelaInicio();
                        atualizarEstrela();
                    }
                    return;
                }
                aba.url = url;
                aba.urlEsperada = null;
                aba.mostrandoInicio = false;
                if (aba == abaAtual) {
                    atualizarBarraEndereco();
                    atualizarTelaInicio();
                    atualizarEstrela();
                }
            }

            @Override
            public void onCanGoBack(GeckoSession s, boolean pode) {
                aba.podeVoltar = pode;
                if (aba == abaAtual) atualizarBotoesNav();
            }

            @Override
            public void onCanGoForward(GeckoSession s, boolean pode) {
                aba.podeAvancar = pode;
                if (aba == abaAtual) atualizarBotoesNav();
            }

            @Override
            public GeckoResult<AllowOrDeny> onLoadRequest(
                    GeckoSession s,
                    GeckoSession.NavigationDelegate.LoadRequest pedido) {
                String url = pedido.uri;
                if (url == null) return GeckoResult.deny();
                if (HOME.equals(url) || ehPaginaVaziaDoMotor(url)) {
                    uiSeguro(() -> carregarNaAba(aba, HOME));
                    return GeckoResult.deny();
                }
                String minuscula = url.toLowerCase();
                // 2.0.32: se a conferência de idade/golpe tropeçar,
                // a página abre mesmo assim (registrando o erro) —
                // erro nosso nunca vira página branca calada.
                try {
                    if ((minuscula.startsWith("http://") || minuscula.startsWith("https://"))
                            && !VerificacaoIdade.podeAbrir(url,
                                    prefs.getBoolean("maior_idade_verificado", false),
                                    prefs.getLong("maior_idade_verificado_em", 0),
                                    prefs.getInt("idade_validade_dias", 0),
                                    System.currentTimeMillis(),
                                    prefs.getLong("idade_sessao", 0) == SESSAO_ATUAL)) {
                        uiSeguro(() -> mostrarBloqueioIdade(url));
                        return GeckoResult.deny();
                    }
                } catch (Throwable erro) {
                    RegistroErro.gravar(MainActivity.this, erro);
                }
                try {
                    if ((minuscula.startsWith("http://") || minuscula.startsWith("https://"))
                            && prefs.getBoolean("protecao_golpes", true)
                            && !hostsLiberadosGolpe.contains(LoginGoogle.hostDe(url))) {
                        ProtecaoGolpes.Resultado analise = ProtecaoGolpes.analisar(url);
                        if (analise.suspeito()) {
                            uiSeguro(() -> mostrarAlertaGolpe(aba, url, analise));
                            return GeckoResult.deny();
                        }
                    }
                } catch (Throwable erro) {
                    RegistroErro.gravar(MainActivity.this, erro);
                }
                if (minuscula.startsWith("http://")
                        || minuscula.startsWith("https://")
                        || minuscula.startsWith("about:")
                        || minuscula.startsWith("data:")
                        || minuscula.startsWith("blob:")
                        || minuscula.startsWith("moz-extension:")) {
                    return GeckoResult.allow();
                }
                // Mini aplicativo e site abrem DIRETO aqui dentro, já na
                // tela de login: link profundo de aplicativo (whatsapp://,
                // intent://, tg://...) nunca vira compartilhar nem manda
                // para outro aplicativo. Só telefone/e-mail/SMS perguntam.
                if (minuscula.startsWith("tel:") || minuscula.startsWith("mailto:")
                        || minuscula.startsWith("sms:")) {
                    abrirLinkExterno(url);
                    return GeckoResult.deny();
                }
                if (minuscula.contains("whatsapp")) {
                    uiSeguro(() -> {
                        try { s.loadUri("https://web.whatsapp.com"); }
                        catch (Throwable ignorado) { }
                    });
                }
                return GeckoResult.deny();
            }

            @Override
            public GeckoResult<GeckoSession> onNewSession(
                    GeckoSession s, String uri) {
                // Sessão FECHADA: o motor abre e carrega o endereço.
                Aba nova = novaAbaParaMotor(uri, aba.anonima);
                return GeckoResult.fromValue(nova != null ? nova.sessao : null);
            }

            @Override
            public GeckoResult<String> onLoadError(GeckoSession s, String uri,
                                                   org.mozilla.geckoview.WebRequestError erro) {
                String html = "<!DOCTYPE html><html lang=\"pt-BR\"><head>"
                        + "<meta charset=\"utf-8\"><meta name=\"viewport\" "
                        + "content=\"width=device-width, initial-scale=1\">"
                        + "<style>body{font-family:sans-serif;padding:40px 28px;"
                        + "text-align:center;color:#17233B;background:#F2F4F8}"
                        + "h1{font-size:22px}p{line-height:1.6}</style></head>"
                        + "<body><div style=\"font-size:48px\">📡</div>"
                        + "<h1>Não foi possível carregar a página</h1>"
                        + "<p>Verifique sua internet e tente de novo.</p>"
                        + "<p style=\"word-break:break-all\">"
                        + escaparHtml(ProtecaoGolpes.enderecoCurto(uri != null ? uri : "")) + "</p>"
                        + "<p><a href=\"" + escaparHtml(uri != null ? uri : HOME)
                        + "\" style=\"display:inline-block;background:#1B4FBC;"
                        + "color:#fff;padding:14px 26px;border-radius:24px;"
                        + "text-decoration:none;font-weight:bold\">Tentar de novo</a></p>"
                        + "<p><a href=\"" + HOME + "\" style=\"color:#1B4FBC;"
                        + "font-weight:bold\">Ir para a página inicial</a></p>"
                        + "</body></html>";
                return GeckoResult.fromValue(
                        "data:text/html;charset=utf-8," + Uri.encode(html));
            }
        });
        sessao.setProgressDelegate(new GeckoSession.ProgressDelegate() {
            @Override
            public void onPageStart(GeckoSession s, String url) {
                if (ehPaginaVaziaDoMotor(url)) return;
                // Carga nova: até o motor desenhar, a tela pode estar
                // branca; o vigia (2.0.32) usa isto para recuperar.
                aba.paginaPintada = false;
                aba.cargaTerminou = false;
                if (aba == abaAtual) progresso.setVisibility(View.VISIBLE);
                // 2.0.32: vigia em TODA navegação da aba principal
                // (link clicado, voltar/avançar, recarregar), não só
                // no atalho/endereço digitado. Mini app fora.
                if (aba == abaAtual && !aba.miniApp) {
                    aba.geracaoCarga++;
                    // Reload do próprio vigia não zera as tentativas,
                    // senão ele recarregaria para sempre sem avisar.
                    if (!aba.recuperandoBranca) aba.vigiaTentativas = 0;
                    aba.recuperandoBranca = false;
                    agendarVigiaPaginaBranca(aba, url, aba.geracaoCarga);
                }
            }

            @Override
            public void onPageStop(GeckoSession s, boolean sucesso) {
                aba.cargaTerminou = true;
                if (aba == abaAtual) {
                    progresso.setVisibility(View.GONE);
                    atualizarBotoesNav();
                    // Terminou de carregar mas nada foi desenhado:
                    // pede uma superfície nova ao motor na hora, em
                    // vez de deixar a página branca (2.0.32).
                    if (!aba.paginaPintada && !aba.mostrandoInicio
                            && !aba.miniApp) {
                        geckoView.post(() -> {
                            try { geckoView.requestNewSurface(); }
                            catch (Throwable ignorado) { }
                        });
                    }
                }
                if (sucesso) { aba.crashesSeguidos = 0; aba.morta = false; }
                if (sucesso && !aba.anonima && aba.url != null
                        && aba.url.startsWith("http")) {
                    registrarHistorico(aba.titulo, aba.url);
                }
            }

            @Override
            public void onProgressChange(GeckoSession s, int valor) {
                if (aba == abaAtual) {
                    progresso.setProgress(valor);
                    progresso.setVisibility(valor >= 100
                            ? View.GONE : View.VISIBLE);
                }
            }
        });
        sessao.setContentDelegate(new GeckoSession.ContentDelegate() {
            @Override
            public void onTitleChange(GeckoSession s, String titulo) {
                if (titulo != null && !titulo.trim().isEmpty()
                        && !HOME.equals(aba.url)) {
                    aba.titulo = titulo;
                    aba.chipTitulo.setText((aba.anonima ? "🕵️ " : "") + titulo);
                }
            }

            @Override
            public void onExternalResponse(GeckoSession s, WebResponse resposta) {
                baixarResposta(aba, resposta);
            }

            @Override
            public void onCloseRequest(GeckoSession s) {
                fecharAba(aba);
            }

            @Override
            public void onFullScreen(GeckoSession s, boolean telaCheia) {
                topo.setVisibility(telaCheia ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onContextMenu(GeckoSession s, int x, int y,
                    GeckoSession.ContentDelegate.ContextElement elemento) {
                mostrarMenuContexto(aba, elemento);
            }

            @Override
            public void onFirstComposite(GeckoSession s) {
                aba.paginaPintada = true;
                aba.paginaPintadaEm = System.currentTimeMillis();
            }

            @Override
            public void onFirstContentfulPaint(GeckoSession s) {
                aba.paginaPintada = true;
                aba.paginaPintadaEm = System.currentTimeMillis();
            }

            @Override
            public void onPaintStatusReset(GeckoSession s) {
                // Motor vai redesenhar: até pintar de novo, a tela
                // pode estar preta (vigia do envio usa isto).
                aba.paginaPintada = false;
            }

            @Override
            public void onKill(GeckoSession s) { paginaMorreu(aba, true); }

            @Override
            public void onCrash(GeckoSession s) { paginaMorreu(aba, false); }
        });
        // Segurar o dedo no texto/campo: selecionar, copiar, colar,
        // recortar e selecionar tudo, como em qualquer navegador.
        // Sem este delegate o motor não mostrava opção nenhuma
        // (pedido do Lucas, 28/12/2026 21:16). Vale para aba normal,
        // anônima e mini aplicativo, pois toda sessão passa por aqui.
        sessao.setSelectionActionDelegate(
                new org.mozilla.geckoview.BasicSelectionActionDelegate(this));
        sessao.setPromptDelegate(criarPromptDelegate(aba));
        sessao.setPermissionDelegate(criarPermissionDelegate(aba));
        sessao.setMediaSessionDelegate(criarMediaDelegate(aba));
        if (abrir) sessao.open(runtime());
        return sessao;
    }

    // ---------- tela ----------
    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }
    private TextView rotulo(String t, float tam, int cor, boolean negrito) {
        TextView tv = new TextView(this); tv.setText(t); tv.setTextSize(tam); tv.setTextColor(cor);
        if (negrito) tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(dp(4), dp(3), dp(4), dp(3)); return tv;
    }
    private Button botao(String t, View.OnClickListener l) {
        Button b = new Button(this); b.setText(t); b.setAllCaps(false); b.setTextSize(15);
        b.setOnClickListener(l); return b;
    }
    private TextView botaoTopo(String t, String descricao, View.OnClickListener l) {
        TextView b = new TextView(this); b.setText(t); b.setTextSize(19);
        b.setGravity(Gravity.CENTER); b.setContentDescription(descricao);
        b.setPadding(dp(7), dp(6), dp(7), dp(6)); b.setMinWidth(dp(42));
        b.setOnClickListener(l); botoesTopo.add(b); return b;
    }
    /** Botão da barra de baixo (2.0.29): ícone grande + nome pequeno,
     *  fácil de alcançar com o polegar, como nos navegadores de celular. */
    private LinearLayout botaoInferior(String icone, String nome, String descricao,
                                       View.OnClickListener l) {
        LinearLayout caixa = new LinearLayout(this);
        caixa.setOrientation(LinearLayout.VERTICAL);
        caixa.setGravity(Gravity.CENTER);
        caixa.setPadding(dp(4), dp(8), dp(4), dp(8));
        caixa.setMinimumHeight(dp(62));
        caixa.setContentDescription(descricao);
        TextView simbolo = new TextView(this);
        simbolo.setText(icone); simbolo.setTextSize(25);
        simbolo.setGravity(Gravity.CENTER);
        simbolo.setContentDescription(descricao);
        TextView rotuloBtn = new TextView(this);
        rotuloBtn.setText(nome); rotuloBtn.setTextSize(11);
        rotuloBtn.setGravity(Gravity.CENTER); rotuloBtn.setSingleLine(true);
        caixa.addView(simbolo); caixa.addView(rotuloBtn);
        caixa.setOnClickListener(l);
        botoesInferiores.add(caixa);
        return caixa;
    }
    private final List<LinearLayout> botoesInferiores = new ArrayList<>();
    private GradientDrawable fundoArredondado(int cor, int raioDp) {
        GradientDrawable g = new GradientDrawable(); g.setColor(cor);
        g.setCornerRadius(dp(raioDp)); return g;
    }

    private void montarTela() {
        raiz = new FrameLayout(this);
        colunaPrincipal = new LinearLayout(this); colunaPrincipal.setOrientation(LinearLayout.VERTICAL);
        topo = new LinearLayout(this); topo.setOrientation(LinearLayout.VERTICAL);
        rolagemAbas = new HorizontalScrollView(this); rolagemAbas.setHorizontalScrollBarEnabled(false);
        barraAbas = new LinearLayout(this); barraAbas.setOrientation(LinearLayout.HORIZONTAL);
        barraAbas.setPadding(dp(6), dp(5), dp(6), dp(2));
        rolagemAbas.addView(barraAbas);
        // 2.0.29 (pedido do Lucas 30/12): visual de navegador de
        // celular de verdade. Em cima só as abas e a barra de
        // endereço em cápsula (cadeado/lupa + endereço + limpar);
        // voltar, avançar, recarregar, início, favorito, assistente,
        // mini aplicativos e menu foram para a barra de baixo,
        // perto do polegar.
        LinearLayout linha = new LinearLayout(this); linha.setOrientation(LinearLayout.HORIZONTAL);
        linha.setGravity(Gravity.CENTER_VERTICAL); linha.setPadding(dp(10), dp(6), dp(10), dp(8));
        caixaEndereco = new LinearLayout(this);
        caixaEndereco.setOrientation(LinearLayout.HORIZONTAL);
        caixaEndereco.setGravity(Gravity.CENTER_VERTICAL);
        caixaEndereco.setPadding(dp(14), dp(2), dp(6), dp(2));
        iconeEndereco = new TextView(this);
        iconeEndereco.setText("🔍"); iconeEndereco.setTextSize(15);
        iconeEndereco.setContentDescription("Pesquisar ou endereço seguro");
        campoEndereco = new EditText(this);
        campoEndereco.setHint("Pesquise ou digite um endereço");
        campoEndereco.setSingleLine(true); campoEndereco.setTextSize(15);
        campoEndereco.setImeOptions(EditorInfo.IME_ACTION_GO);
        campoEndereco.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        campoEndereco.setSelectAllOnFocus(true);
        campoEndereco.setEllipsize(android.text.TextUtils.TruncateAt.END);
        campoEndereco.setMinHeight(dp(46));
        campoEndereco.setPadding(dp(10), dp(8), dp(4), dp(8));
        campoEndereco.setBackgroundColor(Color.TRANSPARENT);
        campoEndereco.setOnEditorActionListener((v, actionId, ev) -> {
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE
                    || (ev != null && ev.getKeyCode() == KeyEvent.KEYCODE_ENTER)) { irParaDigitado(); return true; }
            return false;
        });
        campoEndereco.setOnFocusChangeListener((v, foco) -> {
            if (btnLimparEndereco != null)
                btnLimparEndereco.setVisibility(foco ? View.VISIBLE : View.GONE);
            if (!foco) atualizarBarraEndereco();
        });
        btnLimparEndereco = new TextView(this);
        btnLimparEndereco.setText("✕"); btnLimparEndereco.setTextSize(16);
        btnLimparEndereco.setGravity(Gravity.CENTER);
        btnLimparEndereco.setMinWidth(dp(38)); btnLimparEndereco.setMinHeight(dp(38));
        btnLimparEndereco.setContentDescription("Limpar endereço");
        btnLimparEndereco.setVisibility(View.GONE);
        btnLimparEndereco.setOnClickListener(v -> campoEndereco.setText(""));
        caixaEndereco.addView(iconeEndereco);
        caixaEndereco.addView(campoEndereco,
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        caixaEndereco.addView(btnLimparEndereco);
        linha.addView(caixaEndereco,
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        progresso = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progresso.setMax(100); progresso.setVisibility(View.GONE);
        topo.addView(rolagemAbas); topo.addView(linha); topo.addView(progresso);
        // Barra inferior de navegação
        barraInferior = new LinearLayout(this);
        barraInferior.setOrientation(LinearLayout.HORIZONTAL);
        barraInferior.setGravity(Gravity.CENTER);
        barraInferior.setPadding(dp(6), dp(4), dp(6), dp(6));
        LinearLayout.LayoutParams lpInf =
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        LinearLayout cxVoltar = botaoInferior("←", "Voltar", "Voltar",
                v -> { if (abaAtual != null && abaAtual.podeVoltar) abaAtual.sessao.goBack(); });
        btnVoltar = (TextView) cxVoltar.getChildAt(0);
        LinearLayout cxAvancar = botaoInferior("→", "Avançar", "Avançar",
                v -> { if (abaAtual != null && abaAtual.podeAvancar) abaAtual.sessao.goForward(); });
        btnAvancar = (TextView) cxAvancar.getChildAt(0);
        LinearLayout cxInicio = botaoInferior("⌂", "Início", "Página inicial",
                v -> { if (abaAtual != null) carregarNaAba(abaAtual, HOME); });
        LinearLayout cxLateral = botaoInferior("▦", "Aplicativos", "Mini aplicativos",
                v -> mostrarBarraLateral());
        LinearLayout cxMenu = botaoInferior("⋮", "Menu", "Menu",
                v -> mostrarMenu());
        barraInferior.addView(cxVoltar, lpInf);
        barraInferior.addView(cxAvancar, lpInf);
        barraInferior.addView(cxInicio, lpInf);
        barraInferior.addView(cxLateral, lpInf);
        barraInferior.addView(cxMenu, lpInf);
        areaWeb = new FrameLayout(this);
        geckoView = new GeckoView(this);
        // Preenchimento automático do Android LIGADO (2.0.31, print do
        // Lucas): ao tocar num campo de login/senha da página, o
        // gerenciador escolhido no aparelho (Bitwarden e outros) é
        // chamado pelo sistema para desbloquear e preencher, igual a
        // qualquer navegador. O cofre próprio continua existindo.
        aplicarAutofillAndroid();
        areaWeb.addView(geckoView, new FrameLayout.LayoutParams(-1, -1));
        telaInicio = new ScrollView(this);
        telaInicio.setFillViewport(true);
        areaWeb.addView(telaInicio, new FrameLayout.LayoutParams(-1, -1));
        legendaDublagem = rotulo("", 17, Color.WHITE, true);
        legendaDublagem.setBackgroundColor(0xCC000000); legendaDublagem.setGravity(Gravity.CENTER);
        legendaDublagem.setVisibility(View.GONE);
        FrameLayout.LayoutParams lpLeg = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        lpLeg.setMargins(dp(12), 0, dp(12), dp(76));
        areaWeb.addView(legendaDublagem, lpLeg);
        btnDublar = botao("🎙️ Dublar em português", v -> mostrarDublagem());
        btnDublar.setVisibility(View.GONE);
        FrameLayout.LayoutParams lpDub = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.END);
        lpDub.setMargins(0, 0, dp(12), dp(16));
        areaWeb.addView(btnDublar, lpDub);
        colunaPrincipal.addView(topo);
        colunaPrincipal.addView(areaWeb, new LinearLayout.LayoutParams(-1, 0, 1f));
        colunaPrincipal.addView(barraInferior);
        raiz.addView(colunaPrincipal, new FrameLayout.LayoutParams(-1, -1));
        setContentView(raiz);
        // 2.0.30 (print do Lucas): nada embaixo da barra de status
        // (relógio, alarme, sinal, Wi-Fi, bateria) nem da barra de
        // navegação do aparelho. O Android novo desenha o app de
        // ponta a ponta; aqui a gente reserva esse espaço com
        // respiro, para botão nenhum ficar escondido lá em cima.
        raiz.setOnApplyWindowInsetsListener((v, insets) -> {
            int topoInset, baixoInset, esqInset, dirInset;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets barras = insets.getInsets(
                        android.view.WindowInsets.Type.systemBars()
                                | android.view.WindowInsets.Type.displayCutout());
                topoInset = barras.top; baixoInset = barras.bottom;
                esqInset = barras.left; dirInset = barras.right;
            } else {
                topoInset = insets.getSystemWindowInsetTop();
                baixoInset = insets.getSystemWindowInsetBottom();
                esqInset = insets.getSystemWindowInsetLeft();
                dirInset = insets.getSystemWindowInsetRight();
            }
            v.setPadding(esqInset, topoInset, dirInset, baixoInset);
            return insets;
        });
        raiz.requestApplyInsets();
    }

    private Tema temaAtual() {
        String id = prefs.getString("tema_id", "azul");
        if ("personalizada".equals(id)) return Tema.personalizado(prefs.getInt("cor_personalizada", AZUL));
        if ("dinamica".equals(id) && Build.VERSION.SDK_INT >= 31) {
            try {
                int cor = getColor(android.R.color.system_accent1_600);
                return Tema.personalizado(cor);
            } catch (Exception ignored) {}
        }
        return Tema.porId(id);
    }
    private void aplicarTema() {
        Tema tema = temaAtual();
        int corTexto = Tema.corTextoSobre(tema.corBarra);
        topo.setBackgroundColor(tema.corBarra);
        try {
            getWindow().setStatusBarColor(tema.corBarra);
            getWindow().setNavigationBarColor(tema.corBarra);
        } catch (Exception ignored) {}
        if (barraInferior != null) barraInferior.setBackgroundColor(tema.corBarra);
        for (TextView b : botoesTopo) b.setTextColor(corTexto);
        for (LinearLayout caixa : botoesInferiores) {
            ((TextView) caixa.getChildAt(0)).setTextColor(corTexto);
            ((TextView) caixa.getChildAt(1)).setTextColor(corTexto);
        }
        campoEndereco.setTextColor(Tema.corTextoSobre(tema.corFundo));
        campoEndereco.setHintTextColor(Tema.corTextoSobre(tema.corFundo));
        campoEndereco.setBackgroundColor(Color.TRANSPARENT);
        if (caixaEndereco != null) {
            GradientDrawable capsula = fundoArredondado(tema.corFundo, 28);
            capsula.setStroke(dp(1), tema.escuro ? 0xFF3A4358 : 0xFFD5DBE8);
            caixaEndereco.setBackground(capsula);
        }
        if (btnLimparEndereco != null)
            btnLimparEndereco.setTextColor(Tema.corTextoSobre(tema.corFundo));
        areaWeb.setBackgroundColor(tema.corFundo);
        atualizarChips(); atualizarEstrela(); atualizarBotaoAssistente();
        if (abaAtual != null && abaAtual.mostrandoInicio) construirInicio();
    }
    private void atualizarBotaoAssistente() {
        if (btnAssistente != null)
            btnAssistente.setContentDescription("Assistente de IA: " + Privacidade.assistente(prefs.getString("assistente_ia", Privacidade.ASSISTENTE_PADRAO))[1]);
    }

    // ---------- abas ----------
    private Aba novaAba(String url, boolean selecionar) { return novaAba(url, selecionar, false); }
    private Aba novaAba(String url, boolean selecionar, boolean anonima) {
        return novaAba(url, selecionar, anonima, false);
    }
    private Aba novaAba(String url, boolean selecionar, boolean anonima,
                        boolean adiarCarregamento) {
        if (abas.size() >= MAX_ABAS) {
            Toast.makeText(this, "Limite de " + MAX_ABAS + " abas. Feche uma para abrir outra.", Toast.LENGTH_LONG).show();
            return null;
        }
        Aba aba = new Aba(); aba.id = proximoIdAba++; aba.anonima = anonima;
        aba.desktop = prefs.getBoolean("ext_modo_desktop", false);
        aba.url = url;
        criarChip(aba);
        aba.morta = false;
        aba.carregamentoPendente = false;
        aba.sessao = novaSessao(aba);
        abas.add(aba);
        if (adiarCarregamento && !selecionar) {
            // Aba restaurada de trás: não carrega página pesada até o
            // Lucas abrir nela (antes todas carregavam juntas e o
            // motor matava página por falta de memória).
            aba.carregamentoPendente = true;
            aba.mostrandoInicio = false;
            aba.titulo = url;
            aba.chipTitulo.setText(url);
            try { aba.sessao.setActive(false); } catch (Throwable ignorado) { }
        } else {
            if (selecionar) selecionarAba(aba);
            carregarNaAba(aba, (url == null || url.isEmpty()) ? HOME : url);
        }
        return aba;
    }
    /**
     * Aba pedida pelo motor (janela nova/popup/extensão): a sessão vai
     * FECHADA para o motor abrir e carregar o endereço. A aba só é
     * mostrada quando a sessão estiver aberta, sem reusar instância
     * aberta nem entregar sessão fechada para a vista.
     */
    private Aba novaAbaParaMotor(String url, boolean anonima) {
        if (abas.size() >= MAX_ABAS) {
            Toast.makeText(this, "Limite de " + MAX_ABAS + " abas. Feche uma para abrir outra.", Toast.LENGTH_LONG).show();
            return null;
        }
        Aba aba = new Aba(); aba.id = proximoIdAba++; aba.anonima = anonima;
        aba.desktop = prefs.getBoolean("ext_modo_desktop", false);
        aba.url = url; aba.urlEsperada = url; aba.mostrandoInicio = false;
        criarChip(aba);
        aba.sessao = novaSessao(aba, false);
        abas.add(aba);
        selecionarQuandoAbrir(aba, 0);
        return aba;
    }
    private void selecionarQuandoAbrir(final Aba aba, final int tentativa) {
        if (isFinishing() || isDestroyed() || !abas.contains(aba)) return;
        if (aba.sessao != null && aba.sessao.isOpen()) { selecionarAba(aba); return; }
        if (tentativa >= 50) return; // motor não abriu: aba fica na lista
        new android.os.Handler(android.os.Looper.getMainLooper())
                .postDelayed(() -> selecionarQuandoAbrir(aba, tentativa + 1), 100);
    }
    private void criarChip(final Aba aba) {
        aba.chip = new LinearLayout(this); aba.chip.setOrientation(LinearLayout.HORIZONTAL);
        aba.chip.setGravity(Gravity.CENTER_VERTICAL);
        aba.chip.setPadding(dp(10), dp(5), dp(4), dp(5));
        aba.chipTitulo = rotulo(aba.anonima ? "🕵️ Nova aba" : "Nova aba", 13, Color.WHITE, false);
        aba.chipTitulo.setSingleLine(true); aba.chipTitulo.setMaxWidth(dp(130));
        aba.chipTitulo.setEllipsize(android.text.TextUtils.TruncateAt.END);
        TextView fechar = rotulo("✕", 13, Color.WHITE, true);
        fechar.setContentDescription("Fechar aba");
        fechar.setPadding(dp(8), dp(4), dp(8), dp(4));
        fechar.setOnClickListener(v -> fecharAba(aba));
        aba.chip.addView(aba.chipTitulo); aba.chip.addView(fechar);
        aba.chip.setOnClickListener(v -> selecionarAba(aba));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(0, 0, dp(6), 0);
        barraAbas.addView(aba.chip, lp);
    }
    /**
     * Quem está na tela manda (2.0.11): só a página visível fica ativa
     * e com prioridade máxima. Antes, mini aplicativo aberto ficava
     * ativo para sempre (fechar o painel não desativava), a aba de
     * trás ficava com PRIORITY_HIGH e o WhatsApp visível com
     * prioridade comum: na pressão de memória o motor matava justamente
     * a página que o Lucas estava vendo (prints 21:28 e 22:18).
     */
    private void aplicarPrioridades() {
        Aba visivel = (painelLateral != null
                && painelLateral.getVisibility() == View.VISIBLE
                && abaMiniAppAberto != null) ? abaMiniAppAberto : abaAtual;
        for (Aba a : abas) ajustarSessao(a, a == visivel);
        for (Aba a : abasLateral.values()) ajustarSessao(a, a == visivel);
    }
    private void ajustarSessao(Aba a, boolean visivel) {
        if (a == null || a.sessao == null || !a.sessao.isOpen()) return;
        boolean midia = a == abaMidia && midiaTocando;
        try {
            a.sessao.setActive(visivel || midia);
            a.sessao.setPriorityHint(visivel
                    ? GeckoSession.PRIORITY_HIGH
                    : GeckoSession.PRIORITY_DEFAULT);
        } catch (Throwable ignorado) { }
    }
    /** Alivia a memória antes de recuperar: fecha mini aplicativos de
     *  trás (login continua no perfil) e desativa o resto. */
    private void aliviarMemoria(Aba preservar) {
        List<String> fechar = new ArrayList<>();
        for (Map.Entry<String, Aba> e : abasLateral.entrySet()) {
            if (e.getValue() != preservar && e.getValue() != abaMidia)
                fechar.add(e.getKey());
        }
        for (String url : fechar) {
            Aba a = abasLateral.remove(url);
            GeckoSession sessao = sessoesLateral.remove(url);
            try { if (sessao != null && sessao.isOpen()) sessao.close(); }
            catch (Throwable ignorado) { }
            if (a != null) a.sessao = null;
        }
        aplicarPrioridades();
    }
    private boolean abaVisivel(Aba aba) {
        if (painelLateral != null
                && painelLateral.getVisibility() == View.VISIBLE)
            return aba == abaMiniAppAberto;
        return aba == abaAtual;
    }
    /**
     * Página morta pelo motor (onKill = falta de memória, onCrash =
     * processo da página caiu). Sessão morta nunca é reutilizada nem
     * recarregada. Página de trás não recarrega na hora (só pesava de
     * novo): fica marcada e renasce quando o Lucas abrir. Página
     * visível: alivia a memória, espera um respiro e recria a sessão
     * no mesmo endereço, sem diálogo na primeira queda.
     */
    private void paginaMorreu(final Aba aba, boolean faltaMemoria) {
        uiSeguro(() -> {
            if (isFinishing() || aba == null) return;
            aba.morta = true;
            long agora = System.currentTimeMillis();
            if (agora - aba.ultimoCrash < 120000) aba.crashesSeguidos++;
            else aba.crashesSeguidos = 1;
            aba.ultimoCrash = agora;
            if (!abaVisivel(aba)) return; // renasce ao abrir, sem pesar agora
            if (aba.crashesSeguidos <= 1) {
                aliviarMemoria(aba);
                new android.os.Handler(android.os.Looper.getMainLooper())
                        .postDelayed(() -> {
                            if (!isFinishing() && aba.morta) recuperarAba(aba);
                        }, 900);
                Toast.makeText(MainActivity.this,
                        "A página tropeçou e está sendo recarregada. "
                        + "Suas coisas continuam guardadas.",
                        Toast.LENGTH_LONG).show();
                return;
            }
            new AlertDialog.Builder(MainActivity.this)
                    .setTitle("A página fechou sozinha 😕")
                    .setMessage("O telefone ficou sem memória para manter "
                            + "essa página aberta junto com as outras. "
                            + "Suas coisas e seu login continuam guardados. "
                            + "Toque em \"Tentar de novo\" que eu fecho o que "
                            + "está pesando atrás e abro a página de novo, "
                            + "ou volte para a página inicial.")
                    .setPositiveButton("Tentar de novo", (d, w) -> {
                        aba.crashesSeguidos = 0;
                        aliviarMemoria(aba);
                        recuperarAba(aba);
                    })
                    .setNegativeButton("Página inicial",
                            (d, w) -> carregarNaAba(aba, HOME))
                    .show();
        });
    }
    @Override
    public void onTrimMemory(int nivel) {
        super.onTrimMemory(nivel);
        if (nivel >= TRIM_MEMORY_RUNNING_LOW) {
            // Telefone pedindo memória: fecha mini aplicativos de trás
            // antes que o motor mate a página visível.
            aliviarMemoria(abaMiniAppAberto);
        }
    }
    private void selecionarAba(Aba aba) {
        if (aba == null) return;
        if (aba.sessao == null || !aba.sessao.isOpen()) {
            // Sessão ainda sendo aberta pelo motor: espera, sem travar.
            selecionarQuandoAbrir(aba, 0);
            return;
        }
        abaAtual = aba;
        if (aba.morta) { recuperarAba(aba); }
        if (geckoView.getSession() != aba.sessao) {
            try { geckoView.setSession(aba.sessao); }
            catch (Throwable erro) { RegistroErro.gravar(this, erro); return; }
        }
        // Autofill DEPOIS de trocar a sessão (a troca pode resetar).
        aplicarAutofillAndroid();
        aplicarPrioridades();
        if (aba.carregamentoPendente) {
            aba.carregamentoPendente = false;
            carregarNaAba(aba, aba.url);
        }
        atualizarChips(); atualizarBarraEndereco(); atualizarTelaInicio();
        atualizarBotoesNav(); atualizarEstrela();
        btnDublar.setVisibility(aba.temVideo ? View.VISIBLE : View.GONE);
        // 2.0.32: trocar de aba pede superfície nova, para a página
        // que volta à tela desenhar de novo em vez de ficar branca.
        // Se ela nunca pintou (carregou atrás, sem vista), o vigia
        // confere e recupera em vez de branco calado.
        if (!aba.mostrandoInicio && !aba.miniApp) {
            final Aba escolhida = aba;
            geckoView.post(() -> {
                if (escolhida != abaAtual) return;
                if (painelLateral != null
                        && painelLateral.getVisibility() == View.VISIBLE)
                    return;
                try { geckoView.requestNewSurface(); }
                catch (Throwable ignorado) { }
            });
            if (!aba.paginaPintada && aba.url != null
                    && aba.url.startsWith("http")) {
                aba.vigiaTentativas = 0;
                agendarVigiaPaginaBranca(aba, aba.url, aba.geracaoCarga);
            }
        }
    }
    private void fecharAba(Aba aba) {
        int idx = abas.indexOf(aba); if (idx < 0) return;
        abas.remove(aba); barraAbas.removeView(aba.chip);
        try { if (aba.sessao != null && aba.sessao.isOpen()) aba.sessao.close(); } catch (Throwable ignored) {}
        if (aba == abaMidia) { abaMidia = null; sessaoMidia = null; pararServicoMidia(); }
        if (abas.isEmpty()) { novaAba(HOME, true, aba.anonima); return; }
        if (abaAtual == aba) selecionarAba(abas.get(Math.min(idx, abas.size() - 1)));
        else atualizarChips();
    }
    /**
     * Página que fechou sozinha (crash/morte do processo da página):
     * troca a sessão morta por uma nova e carrega o mesmo endereço,
     * reaproveitando o login guardado no perfil do motor. Vale para
     * aba normal e para mini aplicativo do painel lateral.
     */
    private void recuperarAba(Aba aba) {
        if (aba == null) return;
        String url = aba.url != null && aba.url.startsWith("http")
                ? aba.url : HOME;
        GeckoSession morta = aba.sessao;
        try { if (morta != null && morta.isOpen()) morta.close(); }
        catch (Throwable ignorado) { }
        aba.sessao = novaSessao(aba);
        if (aba.miniApp) {
            for (Map.Entry<String, GeckoSession> e : sessoesLateral.entrySet()) {
                if (e.getValue() == morta) e.setValue(aba.sessao);
            }
            aba.paginaPintada = false;
            if (vistaLateral != null && aba == abaMiniAppAberto) {
                try { vistaLateral.setSession(aba.sessao); }
                catch (Throwable ignorado) { }
                reanexarVistaLateral(aba);
            }
            aplicarPrioridades();
            aba.sessao.loadUri(url);
        } else {
            if (aba == abaAtual) {
                try { geckoView.setSession(aba.sessao); }
                catch (Throwable ignorado) { }
                aplicarPrioridades();
                carregarNaAba(aba, url);
            } else {
                // Aba de trás renasce só quando o Lucas abrir nela.
                aba.carregamentoPendente = true;
                aba.url = url;
                aplicarPrioridades();
            }
        }
    }
    private void atualizarChips() {
        Tema tema = temaAtual();
        for (Aba a : abas) {
            boolean ativa = a == abaAtual;
            int cor = a.anonima ? (ativa ? 0xFF3A3A5E : FUNDO_ANONIMO)
                    : (ativa ? tema.corFundo : tema.corChipInativo);
            a.chip.setBackground(fundoArredondado(cor, 14));
            int corTexto = Tema.corTextoSobre(cor);
            a.chipTitulo.setTextColor(corTexto);
            ((TextView) a.chip.getChildAt(1)).setTextColor(corTexto);
        }
    }
    private void carregarNaAba(Aba aba, String url) {
        if (aba == null || url == null) return;
        aba.url = url;
        aba.mostrandoInicio = HOME.equals(url);
        aba.geracaoCarga++;
        aba.vigiaTentativas = 0;
        aba.cargaTerminou = false;
        if (HOME.equals(url)) {
            aba.urlEsperada = null;
            aba.titulo = "Nova aba";
            aba.chipTitulo.setText(aba.anonima ? "🕵️ Nova aba" : "Nova aba");
            try { aba.sessao.stop(); } catch (Exception ignored) {}
        } else {
            aba.urlEsperada = url;
            aba.paginaPintada = false;
            if (precisaModoDesktop(url)) {
                try {
                    aba.sessao.getSettings().setUserAgentMode(
                            GeckoSessionSettings.USER_AGENT_MODE_DESKTOP);
                    aba.sessao.getSettings().setViewportMode(
                            GeckoSessionSettings.VIEWPORT_MODE_MOBILE);
                } catch (Throwable ignored) { }
            }
            // 2.0.32: a vista do motor aparece e a sessão fica ativa
            // ANTES de pedir a página. Antes o loadUri saía com a
            // vista escondida atrás da página inicial e a página
            // carregava sem desenhar (tela branca do print).
            if (aba == abaAtual && !aba.miniApp) {
                atualizarTelaInicio();
                aplicarPrioridades();
                try {
                    if (aba.sessao != null && aba.sessao.isOpen())
                        aba.sessao.setActive(true);
                } catch (Throwable ignored) { }
            }
            try {
                aba.sessao.loadUri(url);
            } catch (Throwable erro) {
                RegistroErro.gravar(this, erro);
                if (aba == abaAtual) {
                    Toast.makeText(this, "Não deu para abrir esse "
                            + "endereço agora. Toque de novo para tentar.",
                            Toast.LENGTH_LONG).show();
                }
                return;
            }
            if (aba == abaAtual && !aba.miniApp)
                agendarVigiaPaginaBranca(aba, url, aba.geracaoCarga);
        }
        if (aba == abaAtual) { atualizarBarraEndereco(); atualizarTelaInicio(); atualizarEstrela(); }
    }
    private void atualizarTelaInicio() {
        if (abaAtual == null) return;
        // 2.0.32 (print do Lucas, página branca com o coraçãozinho da
        // imagem de fundo vazando): a vista do motor NUNCA fica
        // invisível. Esconder a GeckoView na página inicial destruía
        // a superfície de desenho; ao abrir um atalho ou digitar o
        // endereço, a página carregava mas o motor não desenhava
        // nada — tela branca com a barra de rolagem. Agora a página
        // inicial nativa fica POR CIMA da vista do motor (que segue
        // visível atrás), e ao navegar ela some e a página aparece.
        geckoView.setVisibility(View.VISIBLE);
        if (abaAtual.mostrandoInicio) {
            construirInicio();
            telaInicio.setVisibility(View.VISIBLE);
            telaInicio.bringToFront();
            // Página atrás da inicial não aparece para acessibilidade
            // nem chama o gerenciador de senhas por cima dela.
            geckoView.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            if (Build.VERSION.SDK_INT >= 26)
                geckoView.setImportantForAutofill(
                        View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        } else {
            telaInicio.setVisibility(View.GONE);
            geckoView.bringToFront();
            geckoView.setImportantForAccessibility(
                    View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            aplicarAutofillAndroid();
            // legenda/botão de dublagem ficam por cima da página
            legendaDublagem.bringToFront();
            btnDublar.bringToFront();
        }
    }

    /** Força nova superfície de desenho na vista principal, igual ao
     *  que já salvava o painel lateral da tela preta. Só a vista
     *  principal; mini aplicativo/WhatsApp não são tocados. */
    private void reanexarVistaPrincipal() {
        if (geckoView == null || abaAtual == null
                || abaAtual.sessao == null || !abaAtual.sessao.isOpen())
            return;
        final Aba aba = abaAtual;
        try {
            if (geckoView.getSession() == aba.sessao)
                geckoView.releaseSession();
            geckoView.setSession(aba.sessao);
            // Trocar a sessão pode resetar o autofill da vista:
            // reaplica para o Bitwarden continuar aparecendo.
            aplicarAutofillAndroid();
        } catch (Throwable erro) {
            RegistroErro.gravar(this, erro);
        }
        geckoView.post(() -> {
            // Reconferir: painel do WhatsApp pode ter aberto no meio.
            if (aba != abaAtual) return;
            if (painelLateral != null
                    && painelLateral.getVisibility() == View.VISIBLE)
                return;
            aplicarPrioridades();
            try {
                if (aba.sessao != null && aba.sessao.isOpen()) {
                    aba.sessao.setActive(true);
                    aba.sessao.setPriorityHint(GeckoSession.PRIORITY_HIGH);
                }
                geckoView.requestNewSurface();
            } catch (Throwable ignorado) { }
        });
    }

    /**
     * Vigia da página em branco (2.0.32): se a página pedida não for
     * desenhada na tela em 15 segundos, recupera sozinho — primeiro
     * reanexa a superfície e recarrega uma vez; se continuar branca,
     * avisa em português com tentar de novo/página inicial, em vez
     * de deixar o Lucas olhando para uma tela branca calada.
     */
    private void agendarVigiaPaginaBranca(final Aba aba, final String url,
                                          final int geracao) {
        new android.os.Handler(android.os.Looper.getMainLooper())
                .postDelayed(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (aba != abaAtual || aba.miniApp || aba.mostrandoInicio)
                        return;
                    if (aba.geracaoCarga != geracao || aba.paginaPintada)
                        return;
                    // Sem conferir a URL: site que redireciona
                    // (youtube.com -> www.youtube.com) troca aba.url
                    // e o vigia desistia calado justo no caso do print.
                    // Quem manda é a geração da carga + página pintada.
                    if (aba.url == null || !aba.url.startsWith("http"))
                        return;
                    if (painelLateral != null
                            && painelLateral.getVisibility() == View.VISIBLE)
                        return; // mini aplicativo na frente: não mexe
                    if (!telaEmPrimeiroPlano || !aba.cargaTerminou) {
                        // App atrás ou página ainda carregando (rede
                        // lenta): espera mais um pouco, sem recarregar
                        // por cima nem abrir diálogo escondido.
                        agendarVigiaPaginaBranca(aba, url, geracao);
                        return;
                    }
                    aba.vigiaTentativas++;
                    if (aba.vigiaTentativas == 1) {
                        reanexarVistaPrincipal();
                        aba.recuperandoBranca = true;
                        try {
                            if (aba.sessao != null && aba.sessao.isOpen())
                                aba.sessao.reload();
                        } catch (Throwable ignorado) { }
                        // O onPageStart do reload arma o vigia de novo
                        // (geração nova, tentativas mantidas).
                        return;
                    }
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("A página não desenhou na tela 😕")
                            .setMessage("O site carregou, mas não apareceu "
                                    + "nada na tela. Suas coisas continuam "
                                    + "guardadas. Toque em \"Tentar de novo\" "
                                    + "que eu abro a página outra vez, ou "
                                    + "volte para a página inicial.")
                            .setPositiveButton("Tentar de novo", (d, w) -> {
                                aba.vigiaTentativas = 0;
                                aba.crashesSeguidos = 0;
                                recuperarAba(aba);
                            })
                            .setNegativeButton("Página inicial",
                                    (d, w) -> carregarNaAba(aba, HOME))
                            .setNeutralButton("Fechar", null)
                            .show();
                }, 15000);
    }
    private void atualizarBarraEndereco() {
        if (abaAtual == null || campoEndereco.hasFocus()) return;
        if (abaAtual.mostrandoInicio) {
            campoEndereco.setText("");
            if (iconeEndereco != null) iconeEndereco.setText("🔍");
            return;
        }
        if (iconeEndereco != null)
            iconeEndereco.setText(abaAtual.url != null
                    && abaAtual.url.startsWith("https://") ? "🔒" : "⚠️");
        String url = abaAtual.url;
        String principal = ProtecaoGolpes.dominioPrincipal(url);
        android.text.SpannableString texto = new android.text.SpannableString(url);
        int inicio = principal.isEmpty() ? -1 : url.toLowerCase().indexOf(principal);
        if (inicio >= 0) {
            texto.setSpan(new android.text.style.StyleSpan(Typeface.BOLD),
                    inicio, inicio + principal.length(),
                    android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            texto.setSpan(new android.text.style.RelativeSizeSpan(1.12f),
                    inicio, inicio + principal.length(),
                    android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        campoEndereco.setText(texto);
    }
    private void atualizarBotoesNav() {
        if (abaAtual == null) return;
        btnVoltar.setAlpha(abaAtual.podeVoltar ? 1f : 0.35f);
        btnAvancar.setAlpha(abaAtual.podeAvancar ? 1f : 0.35f);
    }
    private void irParaDigitado() {
        String texto = campoEndereco.getText().toString().trim();
        if (texto.isEmpty() || abaAtual == null) return;
        esconderTeclado();
        carregarNaAba(abaAtual, urlOuBusca(texto, abaAtual.anonima));
    }
    private String urlOuBusca(String texto, boolean anonima) {
        String t = texto.trim();
        if (t.startsWith("http://") || t.startsWith("https://") || t.startsWith("about:") || t.startsWith("data:")) return t;
        boolean pareceDominio = !t.contains(" ") && t.contains(".") && !t.startsWith(".") && !t.endsWith(".");
        if (pareceDominio) return "https://" + t;
        return urlBusca(motorBusca(anonima), t);
    }
    private String motorBusca(boolean anonima) {
        if (anonima) {
            String salvo = prefs.getString("motor_busca_anonimo", "startpage");
            if ("mesmo".equals(salvo)) return prefs.getString("motor_busca", "startpage");
            return salvo;
        }
        return prefs.getString("motor_busca", "startpage");
    }
    private String urlBusca(String motorId, String termo) {
        String q = Uri.encode(termo);
        String segura = VerificacaoIdade.buscaSeguraLigada(
                prefs.getBoolean("maior_idade_verificado", false),
                prefs.getLong("maior_idade_verificado_em", 0),
                prefs.getInt("idade_validade_dias", 0),
                System.currentTimeMillis(),
                prefs.getLong("idade_sessao", 0) == SESSAO_ATUAL)
                ? VerificacaoIdade.parametroBuscaSegura(motorId) : "";
        for (String[] m : MOTORES_BUSCA) if (m[0].equals(motorId)) return m[2] + q + segura;
        return "https://www.startpage.com/sp/search?query=" + q + segura;
    }
    private void esconderTeclado() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(campoEndereco.getWindowToken(), 0);
        campoEndereco.clearFocus();
    }
    private void registrarHistorico(String titulo, String url) {
        try {
            JSONArray h = new JSONArray(prefs.getString("historico", "[]"));
            JSONArray novo = new JSONArray();
            JSONObject item = new JSONObject();
            item.put("url", url); item.put("titulo", titulo == null ? url : titulo);
            item.put("quando", System.currentTimeMillis()); novo.put(item);
            for (int i = 0; i < h.length() && novo.length() < 300; i++) {
                JSONObject o = h.optJSONObject(i);
                if (o != null && !url.equals(o.optString("url"))) novo.put(o);
            }
            prefs.edit().putString("historico", novo.toString()).apply();
        } catch (Exception ignored) {}
    }
    private boolean restaurarAbasSalvas() {
        try {
            JSONArray arr = new JSONArray(prefs.getString("abas_salvas", "[]"));
            boolean alguma = false;
            for (int i = 0; i < arr.length() && abas.size() < MAX_ABAS; i++) {
                JSONObject o = arr.optJSONObject(i);
                String url = o == null ? "" : o.optString("url");
                if (url.startsWith("http")) {
                    novaAba(url, !alguma, false, alguma);
                    alguma = true;
                }
            }
            return alguma;
        } catch (Exception e) { return false; }
    }
    private void salvarAbas() {
        try {
            JSONArray arr = new JSONArray();
            for (Aba a : abas) if (!a.anonima && a.url != null && a.url.startsWith("http")) {
                JSONObject o = new JSONObject(); o.put("url", a.url); o.put("titulo", a.titulo); arr.put(o);
            }
            prefs.edit().putString("abas_salvas", arr.toString()).apply();
        } catch (Exception ignored) {}
    }

    // ---------- página inicial ----------
    private List<Map<String, Object>> atalhosInicio() {
        try {
            List<Object> lista = Json.lista(Json.analisar(prefs.getString("atalhos_inicio", "")));
            if (lista != null && !lista.isEmpty()) {
                List<Map<String, Object>> r = new ArrayList<>();
                for (Object o : lista) { Map<String, Object> m = Json.objeto(o); if (m != null) r.add(m); }
                if (!r.isEmpty()) return r;
            }
        } catch (Exception ignored) {}
        List<Map<String, Object>> padrao = new ArrayList<>();
        for (String[] a : ATALHOS_PADRAO) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("emoji", a[0]); item.put("nome", a[1]); item.put("url", a[2]);
            padrao.add(item);
        }
        return padrao;
    }
    private Bitmap iconeAtalho(String url) {
        String host = Uri.parse(url).getHost(); if (host == null) return null;
        String embutido = null;
        if (host.endsWith("muse.ai")) embutido = "muse";
        else if (host.equals("www.google.com") && url.contains("previsao")) embutido = "tempo";
        else if (host.startsWith("maps")) embutido = "mapas";
        else if (host.startsWith("mail.google")) embutido = "gmail";
        else if (host.endsWith("google.com")) embutido = "google";
        else if (host.endsWith("youtube.com")) embutido = "youtube";
        else if (host.endsWith("wikipedia.org")) embutido = "wikipedia";
        else if (host.endsWith("globo.com")) embutido = "g1";
        else if (host.endsWith("facebook.com")) embutido = "facebook";
        else if (host.endsWith("instagram.com")) embutido = "instagram";
        try {
            if (embutido != null) {
                InputStream in = getAssets().open("atalhos/" + embutido + ".png");
                Bitmap b = BitmapFactory.decodeStream(in); in.close(); return b;
            }
            File cache = new File(new File(getFilesDir(), "icones-atalhos"),
                    host.replaceAll("[^a-zA-Z0-9.-]", "_") + ".png");
            if (cache.exists()) return BitmapFactory.decodeFile(cache.getAbsolutePath());
        } catch (Exception ignored) {}
        return null;
    }
    private final Set<String> buscandoIcone = new HashSet<>();
    private void buscarIconeAtalho(final String url) {
        final String host = Uri.parse(url).getHost();
        if (host == null || buscandoIcone.contains(host)) return;
        buscandoIcone.add(host);
        new Thread(() -> {
            String[] fontes = {"https://" + host + "/apple-touch-icon.png", "https://" + host + "/favicon.ico"};
            for (String fonte : fontes) {
                try {
                    java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(fonte).openConnection();
                    c.setConnectTimeout(8000); c.setReadTimeout(8000);
                    c.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) NavegadorDinamico");
                    if (c.getResponseCode() != 200) continue;
                    InputStream in = c.getInputStream();
                    Bitmap icone = BitmapFactory.decodeStream(in); in.close();
                    if (icone == null || icone.getWidth() < 16) continue;
                    File pasta = new File(getFilesDir(), "icones-atalhos"); pasta.mkdirs();
                    File destino = new File(pasta, host.replaceAll("[^a-zA-Z0-9.-]", "_") + ".png");
                    FileOutputStream out = new FileOutputStream(destino);
                    icone.compress(Bitmap.CompressFormat.PNG, 100, out); out.close();
                    uiSeguro(() -> { buscandoIcone.remove(host);
                        if (abaAtual != null && abaAtual.mostrandoInicio) construirInicio(); });
                    return;
                } catch (Exception ignored) {}
            }
            uiSeguro(() -> buscandoIcone.remove(host));
        }).start();
    }
    private void construirInicio() {
        boolean anonima = abaAtual != null && abaAtual.anonima;
        Tema tema = temaAtual();
        int fundo = anonima ? FUNDO_ANONIMO : tema.corFundo;
        int corTexto = Tema.corTextoSobre(fundo);
        LinearLayout pagina = new LinearLayout(this); pagina.setOrientation(LinearLayout.VERTICAL);
        pagina.setPadding(dp(20), dp(22), dp(20), dp(28));
        pagina.setBackgroundColor(fundo);
        if (!anonima && prefs.getBoolean("fundo_imagem", false)) {
            Bitmap img = imagemFundo();
            if (img != null) {
                android.graphics.drawable.BitmapDrawable bd =
                        new android.graphics.drawable.BitmapDrawable(getResources(), img);
                bd.setGravity(Gravity.FILL);
                int escurecer = prefs.getInt("fundo_escurecer", 45);
                android.graphics.drawable.ColorDrawable sombra =
                        new android.graphics.drawable.ColorDrawable(Color.argb(escurecer * 255 / 100, 0, 0, 0));
                pagina.setBackground(new android.graphics.drawable.LayerDrawable(
                        new android.graphics.drawable.Drawable[]{bd, sombra}));
                corTexto = Color.WHITE;
            }
        }
        // Mensagem de atualização (uma vez por versão)
        if (!anonima && Atualizacao.mostrarMensagemAtualizado(
                prefs.getString("ultima_versao_vista", ""), versaoAtual(),
                prefs.getBoolean("boas_vindas_vistas", false))) {
            LinearLayout aviso = new LinearLayout(this); aviso.setOrientation(LinearLayout.VERTICAL);
            aviso.setBackground(fundoArredondado(0xFF1B7A43, 16));
            aviso.setPadding(dp(16), dp(12), dp(16), dp(12));
            aviso.addView(rotulo("✅ Navegador atualizado para a versão " + versaoAtual(), 17, Color.WHITE, true));
            aviso.addView(rotulo(Atualizacao.novidadesDaVersao(versaoAtual()), 14, Color.WHITE, false));
            Button fechar = botao("Entendi", v -> {
                prefs.edit().putString("ultima_versao_vista", versaoAtual()).apply();
                construirInicio();
            });
            aviso.addView(fechar);
            LinearLayout.LayoutParams lpA = new LinearLayout.LayoutParams(-1, -2);
            lpA.setMargins(0, 0, 0, dp(16)); pagina.addView(aviso, lpA);
        }
        pagina.addView(rotulo(anonima ? "🕵️ Aba anônima" : "Dinâmico", 26, corTexto, true));
        pagina.addView(rotulo(anonima
                ? "Você está navegando anonimamente: esta aba não guarda histórico, não salva favoritos e apaga cookies e dados dos sites ao fechar. Mas atenção: o modo anônimo não esconde você do seu provedor de internet nem dos sites que você visita."
                : "Simples, rápido e fácil de usar. Pesquise na barra de cima ou toque num atalho.",
                15, corTexto, false));
        if (!anonima) {
            // Ações rápidas (2.0.29): mini aplicativos, senhas,
            // favoritos e histórico a um toque da página inicial.
            LinearLayout acoes = new LinearLayout(this);
            acoes.setOrientation(LinearLayout.HORIZONTAL);
            acoes.setPadding(0, dp(16), 0, 0);
            String[][] rapidas = {
                    {"▦", "Aplicativos"}, {"🔑", "Senhas"},
                    {"⭐", "Favoritos"}, {"🕘", "Histórico"}};
            for (String[] acao : rapidas) {
                LinearLayout cartaoAcao = new LinearLayout(this);
                cartaoAcao.setOrientation(LinearLayout.VERTICAL);
                cartaoAcao.setGravity(Gravity.CENTER);
                cartaoAcao.setBackground(fundoArredondado(
                        tema.escuro ? 0xFF262C3A : Color.WHITE, 18));
                cartaoAcao.setPadding(dp(4), dp(12), dp(4), dp(10));
                cartaoAcao.addView(rotulo(acao[0], 22, corTexto, false));
                TextView nomeAcao = rotulo(acao[1], 12,
                        tema.escuro ? Color.WHITE : 0xFF17233B, true);
                nomeAcao.setGravity(Gravity.CENTER);
                cartaoAcao.addView(nomeAcao);
                final String qual = acao[1];
                cartaoAcao.setContentDescription(qual);
                cartaoAcao.setOnClickListener(v -> {
                    if ("Aplicativos".equals(qual)) mostrarBarraLateral();
                    else if ("Senhas".equals(qual)) mostrarSenhas();
                    else if ("Favoritos".equals(qual))
                        mostrarLista("⭐ Favoritos", favoritos(), true);
                    else mostrarHistorico();
                });
                LinearLayout.LayoutParams lpAcao =
                        new LinearLayout.LayoutParams(0, -2, 1f);
                lpAcao.setMargins(dp(4), 0, dp(4), 0);
                acoes.addView(cartaoAcao, lpAcao);
            }
            pagina.addView(acoes);
            pagina.addView(rotulo("Mini aplicativos", 17, corTexto, true));
            HorizontalScrollView rolagemMini = new HorizontalScrollView(this);
            rolagemMini.setHorizontalScrollBarEnabled(false);
            LinearLayout fileiraMini = new LinearLayout(this);
            fileiraMini.setOrientation(LinearLayout.HORIZONTAL);
            for (Map<String, Object> app : miniApps()) {
                final String nomeApp = Json.texto(app, "nome", "Aplicativo");
                final String urlApp = Json.texto(app, "url", "");
                LinearLayout cartaoMini = new LinearLayout(this);
                cartaoMini.setOrientation(LinearLayout.VERTICAL);
                cartaoMini.setGravity(Gravity.CENTER);
                cartaoMini.setBackground(fundoArredondado(
                        tema.escuro ? 0xFF262C3A : Color.WHITE, 18));
                cartaoMini.setPadding(dp(10), dp(12), dp(10), dp(10));
                Bitmap iconeMini = iconeAtalho(urlApp);
                if (iconeMini != null) {
                    ImageView ivMini = new ImageView(this);
                    ivMini.setImageBitmap(iconeMini);
                    cartaoMini.addView(ivMini,
                            new LinearLayout.LayoutParams(dp(40), dp(40)));
                } else {
                    cartaoMini.addView(rotulo(
                            Json.texto(app, "emoji", "▦"), 26, corTexto, false));
                    buscarIconeAtalho(urlApp);
                }
                TextView nomeMini = rotulo(nomeApp, 12,
                        tema.escuro ? Color.WHITE : 0xFF17233B, true);
                nomeMini.setGravity(Gravity.CENTER);
                nomeMini.setSingleLine(true);
                nomeMini.setEllipsize(android.text.TextUtils.TruncateAt.END);
                nomeMini.setMaxWidth(dp(84));
                cartaoMini.addView(nomeMini);
                cartaoMini.setContentDescription("Abrir " + nomeApp);
                cartaoMini.setOnClickListener(v -> abrirMiniApp(nomeApp, urlApp));
                LinearLayout.LayoutParams lpMini =
                        new LinearLayout.LayoutParams(-2, -2);
                lpMini.setMargins(dp(4), dp(4), dp(4), dp(8));
                fileiraMini.addView(cartaoMini, lpMini);
            }
            rolagemMini.addView(fileiraMini);
            pagina.addView(rolagemMini);
        }
        boolean mostrarAtalhos = prefs.getBoolean("mostrar_atalhos", true);
        LinearLayout cabAtalhos = new LinearLayout(this);
        cabAtalhos.setOrientation(LinearLayout.HORIZONTAL);
        cabAtalhos.setGravity(Gravity.CENTER_VERTICAL);
        cabAtalhos.addView(rotulo("Atalhos", 17, corTexto, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        Button btnAtalhos = botao(mostrarAtalhos ? "🙈 Esconder" : "👀 Mostrar", v -> {
            prefs.edit().putBoolean("mostrar_atalhos", !mostrarAtalhos).apply();
            construirInicio();
        });
        btnAtalhos.setContentDescription(mostrarAtalhos
                ? "Esconder atalhos da página inicial"
                : "Mostrar atalhos da página inicial");
        cabAtalhos.addView(btnAtalhos);
        pagina.addView(cabAtalhos);
        LinearLayout grade = new LinearLayout(this); grade.setOrientation(LinearLayout.VERTICAL);
        grade.setPadding(0, dp(18), 0, 0);
        List<Map<String, Object>> atalhos = atalhosInicio();
        for (int i = 0; i < atalhos.size(); i += 3) {
            LinearLayout linhaGrade = new LinearLayout(this); linhaGrade.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = i; j < Math.min(i + 3, atalhos.size()); j++) {
                Map<String, Object> atalho = atalhos.get(j);
                final String url = Json.texto(atalho, "url", "");
                if (!url.startsWith("http")) continue;
                LinearLayout cartao = new LinearLayout(this); cartao.setOrientation(LinearLayout.VERTICAL);
                cartao.setGravity(Gravity.CENTER);
                cartao.setBackground(fundoArredondado(anonima ? 0xFF26263A : (tema.escuro ? 0xFF262C3A : Color.WHITE), 20));
                cartao.setPadding(dp(6), dp(14), dp(6), dp(12));
                Bitmap icone = iconeAtalho(url);
                if (icone != null) {
                    ImageView iv = new ImageView(this); iv.setImageBitmap(icone);
                    cartao.addView(iv, new LinearLayout.LayoutParams(dp(48), dp(48)));
                } else {
                    cartao.addView(rotulo(Json.texto(atalho, "emoji", "🔗"), 30, corTexto, false));
                    if (!anonima) buscarIconeAtalho(url);
                }
                TextView nome = rotulo(Json.texto(atalho, "nome", "Atalho"), 13,
                        anonima || tema.escuro ? Color.WHITE : 0xFF17233B, true);
                nome.setGravity(Gravity.CENTER); nome.setSingleLine(true);
                nome.setEllipsize(android.text.TextUtils.TruncateAt.END);
                cartao.addView(nome);
                cartao.setOnClickListener(v -> { if (abaAtual != null) carregarNaAba(abaAtual, url); });
                cartao.setOnLongClickListener(v -> { mostrarOpcoesAtalho(atalho); return true; });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                lp.setMargins(dp(5), dp(5), dp(5), dp(5));
                linhaGrade.addView(cartao, lp);
            }
            grade.addView(linhaGrade);
        }
        if (mostrarAtalhos) {
            pagina.addView(grade);
            Button adicionar = botao("＋ Adicionar atalho", v -> mostrarAdicionarAtalho());
            LinearLayout.LayoutParams lpAdd = new LinearLayout.LayoutParams(-1, -2);
            lpAdd.setMargins(0, dp(14), 0, 0); pagina.addView(adicionar, lpAdd);
        }
        if (!anonima) {
            boolean temFundo = prefs.getBoolean("fundo_imagem", false);
            Button btnFundo = botao(temFundo
                    ? "🖼️ Trocar imagem de fundo" : "🖼️ Imagem de fundo", v -> escolherImagemFundo());
            LinearLayout.LayoutParams lpFundo = new LinearLayout.LayoutParams(-1, -2);
            lpFundo.setMargins(0, dp(14), 0, 0); pagina.addView(btnFundo, lpFundo);
            if (temFundo) {
                Button btnSemFundo = botao("Remover imagem de fundo",
                        v -> removerImagemFundo());
                pagina.addView(btnSemFundo);
            }
        }
        telaInicio.setBackgroundColor(fundo);
        telaInicio.removeAllViews();
        telaInicio.addView(pagina, new ScrollView.LayoutParams(-1, -2));
    }
    private void escolherImagemFundo() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("image/*"); i.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i, REQ_IMAGEM_FUNDO);
    }
    private void removerImagemFundo() {
        prefs.edit().putBoolean("fundo_imagem", false).apply();
        new File(getFilesDir(), "fundo-inicio.jpg").delete();
        if (abaAtual != null && abaAtual.mostrandoInicio) construirInicio();
    }
    private Bitmap imagemFundoGuardada;
    private long imagemFundoGuardadaEm = -1;

    private Bitmap imagemFundo() {
        try {
            File f = new File(getFilesDir(), "fundo-inicio.jpg");
            if (!f.exists()) {
                imagemFundoGuardada = null;
                imagemFundoGuardadaEm = -1;
                return null;
            }
            // 2.0.32: imagem de fundo reduzida para a largura da tela
            // e guardada em memória. Antes a foto da galeria era
            // decodificada inteira (podia ser enorme) toda vez que a
            // página inicial era montada, pesando na memória do motor.
            long modificada = f.lastModified();
            if (imagemFundoGuardada != null
                    && imagemFundoGuardadaEm == modificada)
                return imagemFundoGuardada;
            BitmapFactory.Options limites = new BitmapFactory.Options();
            limites.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), limites);
            int larguraTela = Math.max(720,
                    getResources().getDisplayMetrics().widthPixels);
            int amostra = 1;
            while (limites.outWidth / (amostra * 2) >= larguraTela)
                amostra *= 2;
            BitmapFactory.Options opcoes = new BitmapFactory.Options();
            opcoes.inSampleSize = amostra;
            Bitmap img = BitmapFactory.decodeFile(
                    f.getAbsolutePath(), opcoes);
            imagemFundoGuardada = img;
            imagemFundoGuardadaEm = modificada;
            return img;
        } catch (Exception ignored) {}
        return null;
    }
    private void salvarAtalhos(List<Map<String, Object>> atalhos) {
        prefs.edit().putString("atalhos_inicio", Json.gerar(new ArrayList<Object>(atalhos))).apply();
        construirInicio();
    }
    private void mostrarAdicionarAtalho() {
        LinearLayout caixa = new LinearLayout(this); caixa.setOrientation(LinearLayout.VERTICAL);
        caixa.setPadding(dp(20), dp(8), dp(20), 0);
        EditText nome = new EditText(this); nome.setHint("Nome (ex.: Notícias)");
        EditText endereco = new EditText(this); endereco.setHint("Endereço (ex.: www.exemplo.com)");
        caixa.addView(nome); caixa.addView(endereco);
        new AlertDialog.Builder(this).setTitle("Adicionar atalho").setView(caixa)
                .setPositiveButton("Adicionar", (d, w) -> {
                    String url = endereco.getText().toString().trim();
                    if (url.isEmpty()) return;
                    if (!url.startsWith("http")) url = "https://" + url;
                    List<Map<String, Object>> atalhos = atalhosInicio();
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("emoji", "🔗");
                    item.put("nome", nome.getText().toString().trim().isEmpty() ? url : nome.getText().toString().trim());
                    item.put("url", url); atalhos.add(item); salvarAtalhos(atalhos);
                })
                .setNegativeButton("Cancelar", null).show();
    }
    private void mostrarOpcoesAtalho(Map<String, Object> atalho) {
        String nome = Json.texto(atalho, "nome", "Atalho");
        new AlertDialog.Builder(this).setTitle(nome)
                .setItems(new String[]{"Abrir", "Remover atalho"}, (d, qual) -> {
                    if (qual == 0) { if (abaAtual != null) carregarNaAba(abaAtual, Json.texto(atalho, "url", "")); }
                    else {
                        List<Map<String, Object>> atalhos = atalhosInicio();
                        atalhos.removeIf(a -> Json.texto(a, "url", "").equals(Json.texto(atalho, "url", ""))
                                && Json.texto(a, "nome", "").equals(nome));
                        salvarAtalhos(atalhos);
                    }
                }).show();
    }

    // ---------- favoritos ----------
    private List<JSONObject> favoritos() {
        List<JSONObject> r = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs.getString("favoritos", "[]"));
            for (int i = 0; i < arr.length(); i++) { JSONObject o = arr.optJSONObject(i); if (o != null) r.add(o); }
        } catch (Exception ignored) {}
        return r;
    }
    private boolean ehFavorito(String url) {
        for (JSONObject o : favoritos()) if (url.equals(o.optString("url"))) return true;
        return false;
    }
    private void atualizarEstrela() {
        if (btnEstrela == null) return;
        boolean fav = abaAtual != null && !abaAtual.mostrandoInicio && ehFavorito(abaAtual.url);
        btnEstrela.setText(fav ? "★" : "☆");
    }
    private void alternarFavorito() {
        if (abaAtual == null || abaAtual.mostrandoInicio || abaAtual.anonima) {
            Toast.makeText(this, "Abra um site numa aba normal para favoritar.", Toast.LENGTH_SHORT).show(); return;
        }
        List<JSONObject> favs = favoritos();
        boolean removido = favs.removeIf(o -> abaAtual.url.equals(o.optString("url")));
        if (!removido) {
            try {
                JSONObject o = new JSONObject();
                o.put("url", abaAtual.url); o.put("titulo", abaAtual.titulo); favs.add(0, o);
            } catch (Exception ignored) {}
        }
        JSONArray arr = new JSONArray(); for (JSONObject o : favs) arr.put(o);
        prefs.edit().putString("favoritos", arr.toString()).apply();
        atualizarEstrela();
        Toast.makeText(this, removido ? "Removido dos favoritos." : "⭐ Guardado nos favoritos.", Toast.LENGTH_SHORT).show();
    }

    // ---------- menu ----------
    private void mostrarMenu() {
        List<String> itens = new ArrayList<>();
        itens.add("⟳ Recarregar página");
        itens.add("☆ Favoritar esta página");
        itens.add(prefs.getBoolean("mostrar_atalhos", true)
                ? "🙈 Esconder atalhos da página inicial"
                : "👀 Mostrar atalhos da página inicial");
        itens.add(prefs.getBoolean("fundo_imagem", false)
                ? "🖼️ Trocar imagem de fundo da página inicial"
                : "🖼️ Imagem de fundo da página inicial");
        if (prefs.getBoolean("fundo_imagem", false))
            itens.add("🖼️ Remover imagem de fundo");
        itens.add("＋ Nova aba");
        itens.add("🕵️ Nova aba anônima");
        itens.add("🔐 Conta Google");
        itens.add("🎙️ Dublar em português");
        itens.add("⭐ Favoritos");
        itens.add("🕘 Histórico");
        itens.add("⬇️ Downloads");
        itens.add("🧩 Extensões");
        itens.add("🤖 Assistente de IA");
        itens.add("🤖 Angel pode usar este navegador");
        itens.add("⚡ Modo automático da Angel (enviar sem clicar)");
        itens.add("⚙️ Permissões da Angel (sobreposição e acessibilidade)");
        itens.add("⌨️ Teclado da Angel (digitar em outros aplicativos)");
        itens.add("📜 O que a Angel fez aqui");
        itens.add("🔠 Tamanho da fonte da Angel");
        itens.add("🔎 Motor de busca");
        itens.add("🎨 Aparência");
        itens.add("⚙️ Recursos do navegador");
        itens.add("⬇️ Gerenciador de downloads");
        itens.add("▦ Mini aplicativos");
        itens.add("🔑 Gerenciador de senhas");
        itens.add("💾 Cópia de segurança");
        itens.add("🛡️ Privacidade e seus dados (LGPD)");
        itens.add("🔞 Verificação de idade e busca segura");
        itens.add("🛡️ Proteção contra golpes");
        itens.add("🔐 Permissões por site");
        itens.add("↗️ Compartilhar página");
        itens.add("🧹 Limpar dados de navegação…");
        itens.add("ℹ️ Sobre o navegador");
        new AlertDialog.Builder(this).setTitle("Dinâmico")
                .setItems(itens.toArray(new String[0]), (d, qual) -> {
                    switch (itens.get(qual)) {
                        case "⟳ Recarregar página":
                            if (abaAtual != null && !abaAtual.mostrandoInicio)
                                abaAtual.sessao.reload();
                            break;
                        case "☆ Favoritar esta página": alternarFavorito(); break;
                        case "🙈 Esconder atalhos da página inicial":
                        case "👀 Mostrar atalhos da página inicial":
                            prefs.edit().putBoolean("mostrar_atalhos",
                                    !prefs.getBoolean("mostrar_atalhos", true)).apply();
                            if (abaAtual != null && abaAtual.mostrandoInicio)
                                construirInicio();
                            break;
                        case "🖼️ Trocar imagem de fundo da página inicial":
                        case "🖼️ Imagem de fundo da página inicial":
                            escolherImagemFundo(); break;
                        case "🖼️ Remover imagem de fundo":
                            removerImagemFundo(); break;
                        case "＋ Nova aba": novaAba(HOME, true); break;
                        case "🕵️ Nova aba anônima": novaAba(HOME, true, true); break;
                        case "🔐 Conta Google": mostrarContaGoogle(); break;
                        case "🎙️ Dublar em português": mostrarDublagem(); break;
                        case "⭐ Favoritos": mostrarLista("⭐ Favoritos", favoritos(), true); break;
                        case "🕘 Histórico": mostrarHistorico(); break;
                        case "⬇️ Downloads": mostrarDownloads(); break;
                        case "🧩 Extensões": mostrarExtensoes(); break;
                        case "🤖 Assistente de IA": mostrarEscolherAssistente(); break;
                        case "🤖 Angel pode usar este navegador": mostrarAngelPodeUsar(); break;
                        case "⚡ Modo automático da Angel (enviar sem clicar)": mostrarModoAutomaticoAngel(); break;
                        case "⚙️ Permissões da Angel (sobreposição e acessibilidade)": mostrarPermissoesAngel(); break;
                        case "⌨️ Teclado da Angel (digitar em outros aplicativos)": mostrarTecladoAngel(); break;
                        case "📜 O que a Angel fez aqui": mostrarRegistroAngel(); break;
                        case "🔠 Tamanho da fonte da Angel": mostrarFonteAngel(); break;
                        case "🔎 Motor de busca": mostrarMotoresBusca(); break;
                        case "🎨 Aparência": mostrarAparencia(); break;
                        case "⚙️ Recursos do navegador": mostrarRecursos(); break;
                        case "⬇️ Gerenciador de downloads": mostrarGerenciadorDownloads(); break;
                        case "▦ Mini aplicativos": mostrarBarraLateral(); break;
                        case "🔑 Gerenciador de senhas": mostrarSenhas(); break;
                        case "💾 Cópia de segurança": mostrarCopiaSeguranca(); break;
                        case "🛡️ Privacidade e seus dados (LGPD)": mostrarPrivacidade(); break;
                        case "🔞 Verificação de idade e busca segura": mostrarVerificacaoIdade(); break;
                        case "🛡️ Proteção contra golpes": mostrarProtecaoGolpes(); break;
                        case "🔐 Permissões por site": mostrarPermissoes(); break;
                        case "↗️ Compartilhar página": compartilharPagina(); break;
                        case "🧹 Limpar dados de navegação…": mostrarLimparDados(); break;
                        case "ℹ️ Sobre o navegador": mostrarSobre(); break;
                    }
                }).show();
    }
    private void mostrarContaGoogle() {
        new AlertDialog.Builder(this).setTitle("🔐 Conta Google")
                .setMessage("Agora o login da conta Google acontece aqui dentro do Dinâmico, sem precisar de outro navegador.\n\n"
                        + "Toque em \"Entrar na conta Google\" e faça o login na página oficial do Google. Sua senha só é digitada lá, nunca aqui.\n\n"
                        + "Depois de entrar, feche e reabra o navegador: você continua conectado, porque o login fica lembrado neste aparelho.")
                .setPositiveButton("Entrar na conta Google", (d, w) ->
                        novaAba("https://accounts.google.com/", true))
                .setNeutralButton("Abrir Gmail", (d, w) ->
                        novaAba("https://mail.google.com/", true))
                .setNegativeButton("Fechar", null).show();
    }
    private void compartilharPagina() {
        if (abaAtual == null || abaAtual.mostrandoInicio) {
            Toast.makeText(this, "Abra um site para compartilhar.", Toast.LENGTH_SHORT).show(); return;
        }
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, abaAtual.titulo);
        i.putExtra(Intent.EXTRA_TEXT, abaAtual.titulo + "\n" + abaAtual.url);
        try { startActivity(Intent.createChooser(i, "Compartilhar página")); }
        catch (Exception e) { Toast.makeText(this, "Nenhum aplicativo para compartilhar.", Toast.LENGTH_SHORT).show(); }
    }
    private void mostrarLista(String titulo, List<JSONObject> itens, boolean favoritos) {
        if (itens.isEmpty()) {
            new AlertDialog.Builder(this).setTitle(titulo)
                    .setMessage(favoritos ? "Nenhum favorito ainda. Toque na ☆ na barra de cima para guardar um site."
                            : "Nada por aqui ainda.")
                    .setPositiveButton("Fechar", null).show(); return;
        }
        String[] nomes = new String[itens.size()];
        for (int i = 0; i < itens.size(); i++)
            nomes[i] = itens.get(i).optString("titulo", itens.get(i).optString("url")) + "\n" + itens.get(i).optString("url");
        new AlertDialog.Builder(this).setTitle(titulo).setItems(nomes, (d, qual) -> {
            String url = itens.get(qual).optString("url");
            if (abaAtual != null && !url.isEmpty()) carregarNaAba(abaAtual, url);
        }).setNegativeButton("Fechar", null).show();
    }
    private void mostrarHistorico() {
        List<JSONObject> itens = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs.getString("historico", "[]"));
            for (int i = 0; i < arr.length(); i++) { JSONObject o = arr.optJSONObject(i); if (o != null) itens.add(o); }
        } catch (Exception ignored) {}
        mostrarLista("🕘 Histórico", itens, false);
    }
    private void mostrarMotoresBusca() {
        LinearLayout caixa = new LinearLayout(this); caixa.setOrientation(LinearLayout.VERTICAL);
        caixa.setPadding(dp(16), dp(8), dp(16), dp(8));
        caixa.addView(rotulo("Busca normal (de fábrica: Startpage)", 15, 0xFF17233B, true));
        String atual = motorBusca(false);
        for (String[] m : MOTORES_BUSCA) {
            final String id = m[0];
            Button b = botao((id.equals(atual) ? "● " : "○ ") + m[1], v -> {
                prefs.edit().putString("motor_busca", id).apply();
                if (dialogoMotores != null) dialogoMotores.dismiss();
                Toast.makeText(this, "Motor de busca: " + m[1], Toast.LENGTH_SHORT).show();
            });
            caixa.addView(b);
        }
        caixa.addView(rotulo("Busca na aba anônima", 15, 0xFF17233B, true));
        String atualAnon = prefs.getString("motor_busca_anonimo", "startpage");
        Button mesmo = botao(("mesmo".equals(atualAnon) ? "● " : "○ ") + "Usar o mesmo da busca normal", v -> {
            prefs.edit().putString("motor_busca_anonimo", "mesmo").apply();
            if (dialogoMotores != null) dialogoMotores.dismiss();
        });
        caixa.addView(mesmo);
        for (String[] m : MOTORES_BUSCA) {
            final String id = m[0];
            Button b = botao((id.equals(atualAnon) ? "● " : "○ ") + m[1], v -> {
                prefs.edit().putString("motor_busca_anonimo", id).apply();
                if (dialogoMotores != null) dialogoMotores.dismiss();
            });
            caixa.addView(b);
        }
        ScrollView rolagem = new ScrollView(this); rolagem.addView(caixa);
        dialogoMotores = new AlertDialog.Builder(this).setTitle("🔎 Motor de busca")
                .setView(rolagem).setNegativeButton("Fechar", null).show();
    }
    private void mostrarRecursos() {
        LinearLayout caixa = new LinearLayout(this); caixa.setOrientation(LinearLayout.VERTICAL);
        caixa.setPadding(dp(18), dp(8), dp(18), dp(8));
        caixa.addView(interruptor("🛡️ Bloquear rastreadores", "ext_bloqueio_anuncios", true, ligado -> {
            for (Aba a : abas) a.sessao.getSettings().setUseTrackingProtection(ligado);
        }));
        caixa.addView(interruptor("🌙 Modo escuro nos sites", "ext_tema_escuro", false, ligado -> aplicarModoEscuroMotor()));
        caixa.addView(rotulo("O modo escuro usa o tema escuro do próprio site, sem inverter as cores: títulos e legendas continuam legíveis. Site que não tem tema escuro continua claro.", 13, 0xFF44506A, false));
        caixa.addView(interruptor("▶️ Vídeo e áudio em segundo plano", "reproducao_segundo_plano", true, ligado -> {
            for (Aba a : abas) a.sessao.getSettings().setSuspendMediaWhenInactive(!ligado);
        }));
        caixa.addView(rotulo("O vídeo continua tocando com a tela apagada ou em outro aplicativo, com botão de pausar e tocar na notificação.", 13, 0xFF44506A, false));
        caixa.addView(interruptor("🍪 Aceitar cookies", "aceitar_cookies", true, ligado -> aplicarCookiesMotor()));
        caixa.addView(interruptor("🍪 Aceitar cookies de terceiros", "aceitar_cookies_terceiros", true, ligado -> aplicarCookiesMotor()));
        caixa.addView(interruptor("🔐 Lembrar logins e configurações dos sites", "lembrar_logins_sites", true, ligado -> {
            if (!ligado && runtime != null) runtime.getStorageController()
                    .clearData(StorageController.ClearFlags.AUTH_SESSIONS);
        }));
        caixa.addView(interruptor("🔑 Preenchimento automático do Android (Bitwarden e outros)",
                "autofill_android", true, ligado -> aplicarAutofillAndroid()));
        caixa.addView(rotulo("Ao tocar num campo de login ou senha de um site, o Android chama o gerenciador de senhas escolhido no aparelho (por exemplo o Bitwarden) para desbloquear e preencher, igual a qualquer navegador. Na aba anônima fica desligado. O cofre de senhas do próprio Dinâmico continua funcionando.", 13, 0xFF44506A, false));
        caixa.addView(botao("⚙️ Escolher gerenciador de senhas do Android",
                v -> abrirAjustesAutofillAndroid()));
        caixa.addView(interruptor("🖥️ Modo computador (desktop)", "ext_modo_desktop", false, ligado -> {
            for (Aba a : abas) {
                a.desktop = ligado;
                a.sessao.getSettings().setUserAgentMode(ligado
                        ? GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                        : GeckoSessionSettings.USER_AGENT_MODE_MOBILE);
                a.sessao.getSettings().setViewportMode(
                        ligado && !precisaModoDesktop(a.url)
                                ? GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
                                : GeckoSessionSettings.VIEWPORT_MODE_MOBILE);
                if (!a.mostrandoInicio) a.sessao.reload();
            }
        }));
        caixa.addView(interruptor("🎙️ Lembrar escolha de dublagem", "dublagem_lembrar", false, null));
        caixa.addView(interruptor("🔄 Procurar atualização ao abrir", "atualizacao_automatica", true, null));
        ScrollView rolagem = new ScrollView(this); rolagem.addView(caixa);
        new AlertDialog.Builder(this).setTitle("⚙️ Recursos do navegador")
                .setView(rolagem).setPositiveButton("Pronto", null).show();
    }
    private interface AoAlternar { void mudou(boolean ligado); }
    private View interruptor(String rotuloTexto, final String chave, boolean padrao, final AoAlternar aoAlternar) {
        LinearLayout linha = new LinearLayout(this); linha.setOrientation(LinearLayout.HORIZONTAL);
        linha.setGravity(Gravity.CENTER_VERTICAL); linha.setPadding(0, dp(7), 0, dp(7));
        TextView t = rotulo(rotuloTexto, 15, 0xFF17233B, false);
        linha.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        Switch sw = new Switch(this);
        sw.setChecked(prefs.getBoolean(chave, padrao));
        sw.setOnCheckedChangeListener((v, ligado) -> {
            prefs.edit().putBoolean(chave, ligado).apply();
            if (aoAlternar != null) aoAlternar.mudou(ligado);
        });
        linha.addView(sw);
        return linha;
    }
    private void aplicarCookiesMotor() {
        if (runtime == null) return;
        try {
            org.mozilla.geckoview.ContentBlocking.Settings cb = runtime.getSettings().getContentBlocking();
            if (!prefs.getBoolean("aceitar_cookies", true))
                cb.setCookieBehavior(org.mozilla.geckoview.ContentBlocking.CookieBehavior.ACCEPT_NONE);
            else if (!prefs.getBoolean("aceitar_cookies_terceiros", true))
                cb.setCookieBehavior(org.mozilla.geckoview.ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY);
            else
                cb.setCookieBehavior(org.mozilla.geckoview.ContentBlocking.CookieBehavior.ACCEPT_ALL);
        } catch (Exception ignored) {}
    }
    private void mostrarLimparDados() {
        String[] opcoes = {"Histórico", "Cookies e dados dos sites", "Cache", "Tudo (voltar ao começo)"};
        boolean[] marcados = {true, false, true, false};
        new AlertDialog.Builder(this).setTitle("🧹 Limpar dados de navegação")
                .setMultiChoiceItems(opcoes, marcados, (d, qual, ligado) -> marcados[qual] = ligado)
                .setPositiveButton("Limpar", (d, w) -> {
                    if (marcados[3]) { confirmarApagarTudo(); return; }
                    if (marcados[0]) prefs.edit().remove("historico").apply();
                    long flags = 0;
                    if (marcados[1]) flags |= StorageController.ClearFlags.COOKIES
                            | StorageController.ClearFlags.DOM_STORAGES
                            | StorageController.ClearFlags.AUTH_SESSIONS;
                    if (marcados[2]) flags |= StorageController.ClearFlags.ALL_CACHES;
                    if (flags != 0 && runtime != null) runtime.getStorageController().clearData(flags);
                    Toast.makeText(this, "Dados limpos.", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancelar", null).show();
    }
    private void confirmarApagarTudo() {
        new AlertDialog.Builder(this).setTitle("Apagar tudo?")
                .setMessage("Isso apaga histórico, favoritos, cookies, logins, senhas guardadas, extensões e configurações, e volta o navegador ao começo (Startpage e Muse de fábrica). Não dá para desfazer.")
                .setPositiveButton("Apagar tudo", (d, w) -> apagarTudo())
                .setNegativeButton("Cancelar", null).show();
    }
    private void apagarTudo() {
        if (runtime != null) {
            runtime.getStorageController().clearData(StorageController.ClearFlags.ALL);
            runtime.getWebExtensionController().list().accept(lista -> {
                for (WebExtension ext : lista) if (!ext.isBuiltIn)
                    runtime.getWebExtensionController().uninstall(ext)
                            .accept(x -> { }, erro -> { });
            }, erro -> { });
        }
        cofre.apagarTodas();
        hostsLiberadosGolpe.clear();
        new File(getFilesDir(), "fundo-inicio.jpg").delete();
        apagarPasta(new File(getFilesDir(), "icones-atalhos"));
        for (GeckoSession sessao : sessoesLateral.values()) {
            try { sessao.close(); } catch (Exception ignored) {}
        }
        sessoesLateral.clear();
        abasLateral.clear();
        fecharPainelLateral();
        prefs.edit().clear()
                .putBoolean("boas_vindas_vistas", true)
                .putBoolean("migracao_startpage_121", true)
                .putString("motor_busca", "startpage")
                .putString("motor_busca_anonimo", "startpage")
                .putString("assistente_ia", Privacidade.ASSISTENTE_PADRAO)
                .putString("ultima_versao_vista", versaoAtual())
                .apply();
        aplicarTema(); aplicarModoEscuroMotor();
        if (abaAtual != null) carregarNaAba(abaAtual, HOME);
        Toast.makeText(this, "Navegador voltou ao começo.", Toast.LENGTH_LONG).show();
    }

    private void apagarPasta(File pasta) {
        File[] filhos = pasta.listFiles();
        if (filhos != null) for (File f : filhos) {
            if (f.isDirectory()) apagarPasta(f); else f.delete();
        }
        pasta.delete();
    }

    // ---------- assistente de IA ----------
    private void mostrarAssistente() {
        String[] a = Privacidade.assistente(prefs.getString("assistente_ia", Privacidade.ASSISTENTE_PADRAO));
        boolean temPagina = abaAtual != null && !abaAtual.mostrandoInicio && abaAtual.url.startsWith("http");
        List<String> opcoes = new ArrayList<>();
        opcoes.add("✨ Abrir " + a[1]);
        if (temPagina) opcoes.add("💬 Perguntar sobre esta página");
        if (temPagina) opcoes.add("↗️ Compartilhar esta página");
        opcoes.add("🤖 Trocar de assistente");
        new AlertDialog.Builder(this).setTitle(a[3] + " " + a[1])
                .setItems(opcoes.toArray(new String[0]), (d, qual) -> {
                    String escolha = opcoes.get(qual);
                    if (escolha.startsWith("✨")) { novaAba(a[2], true); }
                    else if (escolha.startsWith("💬")) confirmarPerguntarPagina(a);
                    else if (escolha.startsWith("↗️")) compartilharPagina();
                    else mostrarEscolherAssistente();
                }).show();
    }
    private void confirmarPerguntarPagina(String[] assistente) {
        String texto = Privacidade.textoPerguntaPagina(abaAtual.titulo, abaAtual.url);
        new AlertDialog.Builder(this).setTitle("Perguntar ao " + assistente[1] + "?")
                .setMessage("Vamos abrir o assistente e copiar este texto para você colar lá. Só vai o título e o endereço da página, nada mais:\n\n" + texto)
                .setPositiveButton("Abrir e copiar", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("pergunta", texto));
                    Toast.makeText(this, "Texto copiado. Cole na conversa do assistente.", Toast.LENGTH_LONG).show();
                    novaAba(assistente[2], true);
                })
                .setNegativeButton("Cancelar", null).show();
    }
    private void mostrarEscolherAssistente() {
        LinearLayout caixa = new LinearLayout(this); caixa.setOrientation(LinearLayout.VERTICAL);
        caixa.setPadding(dp(16), dp(8), dp(16), dp(8));
        caixa.addView(rotulo("De fábrica, o assistente é a Muse (Meta). Você pode trocar quando quiser; a escolha fica salva e entra na cópia de segurança.", 14, 0xFF44506A, false));
        String atual = prefs.getString("assistente_ia", Privacidade.ASSISTENTE_PADRAO);
        final AlertDialog[] dialogo = new AlertDialog[1];
        for (String[] a : Privacidade.ASSISTENTES) {
            LinearLayout linha = new LinearLayout(this); linha.setOrientation(LinearLayout.HORIZONTAL);
            linha.setGravity(Gravity.CENTER_VERTICAL); linha.setPadding(0, dp(6), 0, dp(6));
            Bitmap icone = null;
            if (!a[4].isEmpty()) {
                try {
                    InputStream in = getAssets().open("assistentes/" + a[4] + ".png");
                    icone = BitmapFactory.decodeStream(in); in.close();
                } catch (Exception ignored) {}
            }
            if (icone != null) {
                ImageView iv = new ImageView(this); iv.setImageBitmap(icone);
                linha.addView(iv, new LinearLayout.LayoutParams(dp(36), dp(36)));
            } else {
                TextView simbolo = rotulo(a[3], 22, 0xFF17233B, false);
                simbolo.setGravity(Gravity.CENTER);
                linha.addView(simbolo, new LinearLayout.LayoutParams(dp(36), dp(36)));
            }
            Button b = botao((a[0].equals(atual) ? "● " : "○ ") + a[1], v -> {
                prefs.edit().putString("assistente_ia", a[0]).apply();
                atualizarBotaoAssistente();
                if (dialogo[0] != null) dialogo[0].dismiss();
                Toast.makeText(this, "Assistente: " + a[1], Toast.LENGTH_SHORT).show();
            });
            linha.addView(b, new LinearLayout.LayoutParams(0, -2, 1f));
            caixa.addView(linha);
        }
        ScrollView rolagem = new ScrollView(this); rolagem.addView(caixa);
        dialogo[0] = new AlertDialog.Builder(this).setTitle("🤖 Assistente de IA")
                .setView(rolagem).setNegativeButton("Fechar", null).show();
    }

    // ---------- aparência ----------
    private void mostrarAparencia() {
        LinearLayout caixa = new LinearLayout(this); caixa.setOrientation(LinearLayout.VERTICAL);
        caixa.setPadding(dp(16), dp(8), dp(16), dp(8));
        String atual = prefs.getString("tema_id", "azul");
        final AlertDialog[] dialogo = new AlertDialog[1];
        for (Tema t : Tema.TEMAS) {
            LinearLayout linha = new LinearLayout(this); linha.setOrientation(LinearLayout.HORIZONTAL);
            linha.setGravity(Gravity.CENTER_VERTICAL);
            View amostra = new View(this);
            amostra.setBackground(fundoArredondado(t.corBarra, 8));
            LinearLayout.LayoutParams lpA = new LinearLayout.LayoutParams(dp(34), dp(34));
            lpA.setMargins(0, dp(4), dp(10), dp(4)); linha.addView(amostra, lpA);
            Button b = botao((t.id.equals(atual) ? "● " : "○ ") + t.nome, v -> {
                prefs.edit().putString("tema_id", t.id).apply();
                aplicarTema();
                if (dialogo[0] != null) dialogo[0].dismiss();
            });
            linha.addView(b, new LinearLayout.LayoutParams(0, -2, 1f));
            caixa.addView(linha);
        }
        if (Build.VERSION.SDK_INT >= 31) {
            caixa.addView(botao(("dinamica".equals(atual) ? "● " : "○ ") + "Cor dinâmica do aparelho", v -> {
                prefs.edit().putString("tema_id", "dinamica").apply(); aplicarTema();
                if (dialogo[0] != null) dialogo[0].dismiss();
            }));
        }
        caixa.addView(botao("🎨 Escolher minha cor…", v -> mostrarEscolherCor()));
        caixa.addView(rotulo("Imagem na página inicial", 15, 0xFF17233B, true));
        boolean temImagem = prefs.getBoolean("fundo_imagem", false);
        caixa.addView(botao(temImagem ? "🖼️ Trocar imagem de fundo" : "🖼️ Escolher imagem de fundo",
                v -> escolherImagemFundo()));
        if (temImagem) {
            caixa.addView(rotulo("Escurecer a imagem: " + prefs.getInt("fundo_escurecer", 45) + "%", 14, 0xFF17233B, false));
            android.widget.SeekBar barra = new android.widget.SeekBar(this);
            barra.setMax(85); barra.setProgress(prefs.getInt("fundo_escurecer", 45));
            barra.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(android.widget.SeekBar s, int p, boolean u) {
                    prefs.edit().putInt("fundo_escurecer", p).apply();
                    if (abaAtual != null && abaAtual.mostrandoInicio) construirInicio();
                }
                public void onStartTrackingTouch(android.widget.SeekBar s) {}
                public void onStopTrackingTouch(android.widget.SeekBar s) {}
            });
            caixa.addView(barra);
            caixa.addView(botao("Remover imagem de fundo", v -> {
                prefs.edit().putBoolean("fundo_imagem", false).apply();
                new File(getFilesDir(), "fundo-inicio.jpg").delete();
                if (abaAtual != null && abaAtual.mostrandoInicio) construirInicio();
                if (dialogo[0] != null) dialogo[0].dismiss();
            }));
        }
        ScrollView rolagem = new ScrollView(this); rolagem.addView(caixa);
        dialogo[0] = new AlertDialog.Builder(this).setTitle("🎨 Aparência")
                .setView(rolagem).setNegativeButton("Fechar", null).show();
    }
    private void mostrarEscolherCor() {
        LinearLayout caixa = new LinearLayout(this); caixa.setOrientation(LinearLayout.VERTICAL);
        caixa.setPadding(dp(20), dp(8), dp(20), 0);
        int corAtual = prefs.getInt("cor_personalizada", AZUL);
        int[] rgb = {Color.red(corAtual), Color.green(corAtual), Color.blue(corAtual)};
        View previa = new View(this);
        previa.setBackground(fundoArredondado(corAtual, 12));
        caixa.addView(previa, new LinearLayout.LayoutParams(-1, dp(54)));
        String[] nomes = {"Vermelho", "Verde", "Azul"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            caixa.addView(rotulo(nomes[i], 14, 0xFF17233B, false));
            android.widget.SeekBar barra = new android.widget.SeekBar(this);
            barra.setMax(255); barra.setProgress(rgb[i]);
            barra.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(android.widget.SeekBar s, int p, boolean u) {
                    rgb[idx] = p;
                    previa.setBackground(fundoArredondado(Color.rgb(rgb[0], rgb[1], rgb[2]), 12));
                }
                public void onStartTrackingTouch(android.widget.SeekBar s) {}
                public void onStopTrackingTouch(android.widget.SeekBar s) {}
            });
            caixa.addView(barra);
        }
        new AlertDialog.Builder(this).setTitle("🎨 Minha cor").setView(caixa)
                .setPositiveButton("Usar esta cor", (d, w) -> {
                    prefs.edit().putInt("cor_personalizada", Color.rgb(rgb[0], rgb[1], rgb[2]))
                            .putString("tema_id", "personalizada").apply();
                    aplicarTema();
                })
                .setNegativeButton("Cancelar", null).show();
    }

    // ---------- boas-vindas ----------
    private void mostrarBoasVindas() {
        new AlertDialog.Builder(this).setTitle("Bem-vindo ao Dinâmico! 👋")
                .setMessage("Um navegador simples, rápido e fácil de usar, em português.\n\n"
                        + "🔎 A busca de fábrica é o Startpage, que respeita sua privacidade. Dá para trocar no menu ⋮ → Motor de busca.\n\n"
                        + "🔐 O login da conta Google funciona aqui dentro, sem outro navegador.\n\n"
                        + "🧩 Dá para instalar extensões, com selo dizendo se funcionam no celular.\n\n"
                        + "🎙️ Vídeo em outro idioma? Toque em \"Dublar em português\".\n\n"
                        + "✨ O assistente de fábrica é a Muse (Meta), no botão ✨.\n\n"
                        + "⬇️ Voltar, início, favorito, aplicativos e menu ficam na barra de baixo, perto do polegar. No botão Aplicativos ficam WhatsApp, YouTube Music, Spotify e outros mini aplicativos; em 🔑 Senhas, o gerenciador de senhas.\n\n"
                        + "Suas coisas ficam só neste aparelho. Na próxima tela, o Android pode pedir permissão para avisos (downloads e vídeo em segundo plano).")
                .setPositiveButton("Começar", (d, w) -> {
                    prefs.edit().putBoolean("boas_vindas_vistas", true)
                            .putString("ultima_versao_vista", versaoAtual()).apply();
                    pedirNotificacoesSePreciso();
                })
                .setCancelable(false).show();
    }
    private String versaoAtual() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) { return "2.0.29"; }
    }
    private int codigoVersaoAtual() {
        try {
            android.content.pm.PackageInfo info =
                    getPackageManager().getPackageInfo(getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28
                    ? (int) info.getLongVersionCode() : info.versionCode;
        } catch (Throwable e) { return 36; }
    }

    // ---------- downloads ----------
    private void baixarResposta(Aba aba, WebResponse resposta) {
        String url = resposta.uri;
        String nome = nomeArquivoDownload(url, resposta.headers);
        boolean precisaLogin = aba != null && !aba.anonima
                && LoginGoogle.paginaDeLoginSensivel(url);
        iniciarDownload(url, nome, precisaLogin, resposta);
    }
    private String nomeArquivoDownload(String url, Map<String, String> cabecalhos) {
        if (cabecalhos != null) {
            for (Map.Entry<String, String> e : cabecalhos.entrySet()) {
                if (e.getKey() != null && e.getKey().equalsIgnoreCase("Content-Disposition") && e.getValue() != null) {
                    String v = e.getValue();
                    int i = v.toLowerCase().indexOf("filename=");
                    if (i >= 0) {
                        String nome = v.substring(i + 9).trim().replaceAll("^\"|\"$", "");
                        if (!nome.isEmpty()) return nome;
                    }
                }
            }
        }
        String nome = URLUtil.guessFileName(url, null, null);
        return nome == null || nome.isEmpty() ? "arquivo" : nome;
    }
    private void iniciarDownload(String url, String nome, boolean precisaLogin, WebResponse resposta) {
        String avisoPerigo = ProtecaoGolpes.riscoArquivo(nome, url);
        if (avisoPerigo != null && prefs.getBoolean("protecao_golpes", true)) {
            new AlertDialog.Builder(this).setTitle("⚠️ Download perigoso")
                    .setMessage(textoCurto(nome, 80) + "\n\n" + avisoPerigo)
                    .setPositiveButton("🛡️ Não baixar", null)
                    .setNegativeButton("Baixar mesmo assim", (d, w) ->
                            iniciarDownloadConferido(url, nome, precisaLogin, resposta))
                    .show();
            return;
        }
        String siteDownload = Privacidade.dominioDe(url);
        boolean lembrarSite = prefs.getBoolean("download_lembrar_" + siteDownload, false);
        boolean semprePerguntar = prefs.getBoolean("download_sempre_perguntar", true);
        if (semprePerguntar && !lembrarSite) {
            LinearLayout caixa = new LinearLayout(this); caixa.setOrientation(LinearLayout.VERTICAL);
            caixa.setPadding(dp(18), dp(8), dp(18), dp(8));
            caixa.addView(rotulo("Arquivo: " + textoCurto(nome, 80), 15, 0xFF17233B, true));
            caixa.addView(rotulo("Vem do site: " + siteDownload, 14, 0xFF44506A, false));
            caixa.addView(rotulo("Vai salvar em: pasta Downloads do telefone", 14, 0xFF44506A, false));
            caixa.addView(rotulo("Para baixar, o navegador usa a pasta de arquivos do telefone só para guardar este arquivo. Nada começa sozinho nem calado.", 13, 0xFF44506A, false));
            android.widget.CheckBox lembrar = new android.widget.CheckBox(this);
            lembrar.setText("Lembrar neste site (não perguntar de novo aqui)");
            caixa.addView(lembrar);
            new AlertDialog.Builder(this).setTitle("⬇️ Baixar arquivo?")
                    .setView(caixa)
                    .setPositiveButton("Baixar", (d, w) -> {
                        if (lembrar.isChecked())
                            prefs.edit().putBoolean("download_lembrar_" + siteDownload, true).apply();
                        iniciarDownloadConferido(url, nome, precisaLogin, resposta);
                    })
                    .setNegativeButton("Cancelar", null).show();
            return;
        }
        iniciarDownloadConferido(url, nome, precisaLogin, resposta);
    }
    private void iniciarDownloadConferido(String url, String nome, boolean precisaLogin, WebResponse resposta) {
        String modo = prefs.getString("gerenciador_downloads_modo", GerenciadorDownloads.MODO_NAVEGADOR);
        int decisao = GerenciadorDownloads.decidir(modo, url, precisaLogin);
        if (decisao == GerenciadorDownloads.NAVEGADOR_OBRIGATORIO) {
            Toast.makeText(this, "Este arquivo foi gerado pela própria página, então ele baixa pelo navegador mesmo.", Toast.LENGTH_LONG).show();
            baixarPeloNavegador(url, nome, resposta); return;
        }
        if (decisao == GerenciadorDownloads.AVISAR_LOGIN) {
            new AlertDialog.Builder(this).setTitle("⬇️ Baixar arquivo")
                    .setMessage("Este arquivo parece precisar do seu login neste site. Outro aplicativo pode não conseguir baixar, porque ele não tem seus cookies.\n\nQuer baixar pelo navegador (recomendado) ou tentar no outro aplicativo mesmo assim?")
                    .setPositiveButton("Baixar pelo navegador", (d, w) -> baixarPeloNavegador(url, nome, resposta))
                    .setNeutralButton("Tentar no outro aplicativo", (d, w) -> enviarParaGerenciador(url, nome, modo))
                    .setNegativeButton("Cancelar", null).show();
            return;
        }
        if (decisao == GerenciadorDownloads.PERGUNTAR || decisao == GerenciadorDownloads.APLICATIVO) {
            enviarParaGerenciador(url, nome, modo); return;
        }
        baixarPeloNavegador(url, nome, resposta);
    }
    private void baixarPeloNavegador(String url, String nome, WebResponse resposta) {
        registrarDownload(nome, url, "Baixando pelo navegador…");
        new Thread(() -> {
            try {
                InputStream entrada;
                if (resposta != null && resposta.body != null) entrada = resposta.body;
                else {
                    java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
                    c.setConnectTimeout(20000); c.setReadTimeout(60000);
                    c.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) NavegadorDinamico");
                    entrada = c.getInputStream();
                }
                byte[] buffer = new byte[16384]; int lidos; long total = 0;
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues valores = new ContentValues();
                    valores.put(MediaStore.Downloads.DISPLAY_NAME, nome);
                    valores.put(MediaStore.Downloads.IS_PENDING, 1);
                    Uri destino = getContentResolver().insert(
                            MediaStore.Downloads.EXTERNAL_CONTENT_URI, valores);
                    if (destino == null) throw new Exception("sem destino");
                    OutputStream saida = getContentResolver().openOutputStream(destino);
                    while ((lidos = entrada.read(buffer)) > 0) {
                        saida.write(buffer, 0, lidos); total += lidos;
                    }
                    saida.close(); entrada.close();
                    valores.clear(); valores.put(MediaStore.Downloads.IS_PENDING, 0);
                    getContentResolver().update(destino, valores, null, null);
                } else {
                    // Android 8/9: pasta pública de Downloads
                    File pasta = android.os.Environment.getExternalStoragePublicDirectory(
                            android.os.Environment.DIRECTORY_DOWNLOADS);
                    pasta.mkdirs();
                    OutputStream saida = new FileOutputStream(new File(pasta, nome));
                    while ((lidos = entrada.read(buffer)) > 0) {
                        saida.write(buffer, 0, lidos); total += lidos;
                    }
                    saida.close(); entrada.close();
                }
                final long tamanho = total;
                uiSeguro(() -> {
                    atualizarDownload(nome, "Concluído (" + tamanhoLegivel(tamanho) + ") — pasta Downloads");
                    Toast.makeText(this, "✅ Download concluído: " + nome, Toast.LENGTH_LONG).show();
                });
            } catch (Throwable e) {
                uiSeguro(() -> {
                    atualizarDownload(nome, "Não deu para baixar. Tente de novo.");
                    Toast.makeText(this, "Não deu para baixar " + nome + ". Verifique a internet e tente de novo.", Toast.LENGTH_LONG).show();
                });
            }
        }).start();
        Toast.makeText(this, "⬇️ Baixando " + nome + "…", Toast.LENGTH_SHORT).show();
    }
    private String tamanhoLegivel(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return (bytes / 1024) + " KB";
        return String.format(java.util.Locale.US, "%.1f MB", bytes / 1048576.0);
    }
    private void registrarDownload(String nome, String url, String estado) {
        if (abaAtual != null && abaAtual.anonima) return; // anônimo não deixa registro
        try {
            JSONArray arr = new JSONArray(prefs.getString("downloads", "[]"));
            JSONArray novo = new JSONArray();
            JSONObject o = new JSONObject();
            o.put("nome", nome); o.put("url", url); o.put("estado", estado);
            o.put("quando", System.currentTimeMillis()); novo.put(o);
            for (int i = 0; i < arr.length() && novo.length() < 100; i++) novo.put(arr.optJSONObject(i));
            prefs.edit().putString("downloads", novo.toString()).apply();
        } catch (Exception ignored) {}
    }
    private void atualizarDownload(String nome, String estado) {
        if (abaAtual != null && abaAtual.anonima) return;
        try {
            JSONArray arr = new JSONArray(prefs.getString("downloads", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && nome.equals(o.optString("nome"))) { o.put("estado", estado); break; }
            }
            prefs.edit().putString("downloads", arr.toString()).apply();
        } catch (Exception ignored) {}
    }
    private void mostrarDownloads() {
        List<JSONObject> itens = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs.getString("downloads", "[]"));
            for (int i = 0; i < arr.length(); i++) { JSONObject o = arr.optJSONObject(i); if (o != null) itens.add(o); }
        } catch (Exception ignored) {}
        if (itens.isEmpty()) {
            new AlertDialog.Builder(this).setTitle("⬇️ Downloads")
                    .setMessage("Nenhum download ainda. Os arquivos baixados ficam na pasta Downloads do telefone.")
                    .setPositiveButton("Fechar", null).show(); return;
        }
        String[] nomes = new String[itens.size()];
        for (int i = 0; i < itens.size(); i++)
            nomes[i] = itens.get(i).optString("nome") + "\n" + itens.get(i).optString("estado");
        new AlertDialog.Builder(this).setTitle("⬇️ Downloads").setItems(nomes, null)
                .setNegativeButton("Fechar", null).show();
    }
    /** Todos os aplicativos instalados que aceitam receber um arquivo/endereço para baixar. */
    private List<android.content.pm.ResolveInfo> gerenciadoresInstalados() {
        Intent sonda = new Intent(Intent.ACTION_VIEW);
        sonda.setDataAndType(Uri.parse("https://exemplo.com/arquivo.zip"), "application/zip");
        List<android.content.pm.ResolveInfo> lista = getPackageManager()
                .queryIntentActivities(sonda, PackageManager.MATCH_ALL);
        List<android.content.pm.ResolveInfo> r = new ArrayList<>();
        Set<String> vistos = new HashSet<>();
        for (android.content.pm.ResolveInfo info : lista) {
            String pacote = info.activityInfo.packageName;
            if (pacote.equals(getPackageName()) || vistos.contains(pacote)) continue;
            vistos.add(pacote); r.add(info);
        }
        r.sort((a, b) -> String.valueOf(a.loadLabel(getPackageManager()))
                .compareToIgnoreCase(String.valueOf(b.loadLabel(getPackageManager()))));
        return r;
    }
    private Intent intencaoDownloadExterno(String url, String nome) {
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(Uri.parse(url), tipoMimeDe(nome));
        i.putExtra("filename", nome);
        i.putExtra(Intent.EXTRA_TITLE, nome);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return i;
    }
    private String tipoMimeDe(String nome) {
        String ext = "";
        int ponto = nome.lastIndexOf('.');
        if (ponto >= 0) ext = nome.substring(ponto + 1).toLowerCase();
        String mime = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
        return mime == null ? "application/octet-stream" : mime;
    }
    private void enviarParaGerenciador(String url, String nome, String modo) {
        Intent i = intencaoDownloadExterno(url, nome);
        try {
            if (GerenciadorDownloads.MODO_APLICATIVO.equals(modo)) {
                String pacote = prefs.getString("gerenciador_downloads_pacote", "");
                if (!pacote.isEmpty()) {
                    i.setPackage(pacote);
                    startActivity(i);
                    registrarDownload(nome, url, "Enviado para " + prefs.getString("gerenciador_downloads_nome", "outro aplicativo"));
                    return;
                }
            }
            startActivity(Intent.createChooser(i, "Baixar com qual aplicativo?"));
            registrarDownload(nome, url, "Enviado para outro aplicativo");
        } catch (Exception e) {
            new AlertDialog.Builder(this).setTitle("⬇️ Baixar arquivo")
                    .setMessage("Não encontrei o aplicativo escolhido neste telefone. Quer baixar pelo navegador mesmo?")
                    .setPositiveButton("Baixar pelo navegador", (d, w) -> baixarPeloNavegador(url, nome, null))
                    .setNegativeButton("Cancelar", null).show();
        }
    }
    private void mostrarGerenciadorDownloads() {
        String modo = prefs.getString("gerenciador_downloads_modo", GerenciadorDownloads.MODO_NAVEGADOR);
        String nomeApp = prefs.getString("gerenciador_downloads_nome", "");
        LinearLayout caixa = new LinearLayout(this); caixa.setOrientation(LinearLayout.VERTICAL);
        caixa.setPadding(dp(16), dp(8), dp(16), dp(8));
        caixa.addView(rotulo("Quem baixa os arquivos para você? Vale para downloads de sites e de extensões. A escolha fica salva e entra na cópia de segurança.", 14, 0xFF44506A, false));
        final AlertDialog[] dialogo = new AlertDialog[1];
        caixa.addView(botao((GerenciadorDownloads.MODO_NAVEGADOR.equals(modo) ? "● " : "○ ")
                + "Do navegador (padrão)", v -> {
            prefs.edit().putString("gerenciador_downloads_modo", GerenciadorDownloads.MODO_NAVEGADOR).apply();
            if (dialogo[0] != null) dialogo[0].dismiss();
            Toast.makeText(this, "Downloads pelo navegador.", Toast.LENGTH_SHORT).show();
        }));
        caixa.addView(rotulo("Baixa aqui dentro, com lista de downloads e aviso quando termina.", 13, 0xFF44506A, false));
        caixa.addView(botao((GerenciadorDownloads.MODO_PERGUNTAR.equals(modo) ? "● " : "○ ")
                + "Perguntar sempre", v -> {
            prefs.edit().putString("gerenciador_downloads_modo", GerenciadorDownloads.MODO_PERGUNTAR).apply();
            if (dialogo[0] != null) dialogo[0].dismiss();
            Toast.makeText(this, "A cada download, você escolhe o aplicativo.", Toast.LENGTH_SHORT).show();
        }));
        caixa.addView(rotulo("A cada download abre a lista de aplicativos do telefone para você escolher.", 13, 0xFF44506A, false));
        caixa.addView(rotulo("Aplicativo escolhido" + (nomeApp.isEmpty() ? "" : ": " + nomeApp), 15, 0xFF17233B, true));
        List<android.content.pm.ResolveInfo> apps = gerenciadoresInstalados();
        if (apps.isEmpty()) {
            caixa.addView(rotulo("Não há outro gerenciador de downloads instalado neste telefone. Sem problema: o do navegador continua funcionando normalmente. Se um dia você instalar um, ele aparece aqui para escolher.", 14, 0xFF44506A, false));
        } else {
            caixa.addView(rotulo("Toque em qualquer aplicativo instalado para ele baixar direto, sem perguntar. Dá para trocar quando quiser:", 13, 0xFF44506A, false));
            for (android.content.pm.ResolveInfo info : apps) {
                final String pacote = info.activityInfo.packageName;
                final String rotuloApp = String.valueOf(info.loadLabel(getPackageManager()));
                LinearLayout linha = new LinearLayout(this); linha.setOrientation(LinearLayout.HORIZONTAL);
                linha.setGravity(Gravity.CENTER_VERTICAL); linha.setPadding(0, dp(4), 0, dp(4));
                ImageView icone = new ImageView(this);
                try { icone.setImageDrawable(info.loadIcon(getPackageManager())); } catch (Exception ignored) {}
                linha.addView(icone, new LinearLayout.LayoutParams(dp(36), dp(36)));
                boolean escolhido = GerenciadorDownloads.MODO_APLICATIVO.equals(modo)
                        && pacote.equals(prefs.getString("gerenciador_downloads_pacote", ""));
                Button b = botao((escolhido ? "● " : "○ ") + rotuloApp, v -> {
                    prefs.edit().putString("gerenciador_downloads_modo", GerenciadorDownloads.MODO_APLICATIVO)
                            .putString("gerenciador_downloads_pacote", pacote)
                            .putString("gerenciador_downloads_nome", rotuloApp).apply();
                    if (dialogo[0] != null) dialogo[0].dismiss();
                    Toast.makeText(this, "Downloads vão para " + rotuloApp + ".", Toast.LENGTH_SHORT).show();
                });
                linha.addView(b, new LinearLayout.LayoutParams(0, -2, 1f));
                caixa.addView(linha);
            }
        }
        ScrollView rolagem = new ScrollView(this); rolagem.addView(caixa);
        dialogo[0] = new AlertDialog.Builder(this).setTitle("⬇️ Gerenciador de downloads")
                .setView(rolagem).setNegativeButton("Fechar", null).show();
    }

    // ---------- extensões (WebExtensions do Gecko) ----------
    private WebExtension extensaoDublagem;
    private void configurarExtensoes(GeckoRuntime rt) {
        restaurarAssinaturaExtensoes();
        WebExtensionController controle = rt.getWebExtensionController();
        controle.setPromptDelegate(new WebExtensionController.PromptDelegate() {
            @Override
            public GeckoResult<WebExtension.PermissionPromptResponse> onInstallPromptRequest(
                    WebExtension ext, String[] permissoes, String[] origens, String[] dados) {
                // A confirmação com selo já foi mostrada no nosso instalador;
                // para instalação vinda de site, perguntamos aqui.
                if (instalacaoConfirmada
                        && System.currentTimeMillis() - instalacaoConfirmadaEm < 60000
                        && ext.metaData != null
                        && instalacaoNomeEsperado != null
                        && instalacaoNomeEsperado.equals(ext.metaData.name)) {
                    instalacaoConfirmada = false;
                    instalacaoNomeEsperado = null;
                    return GeckoResult.fromValue(new WebExtension.PermissionPromptResponse(true, false, false));
                }
                GeckoResult<WebExtension.PermissionPromptResponse> resultado = new GeckoResult<>();
                uiSeguro(() -> {
                    Map<String, Object> manifesto = manifestoDePermissoes(permissoes);
                    SeloExtensao.Resultado selo = SeloExtensao.analisar(manifesto);
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("Instalar extensão?")
                            .setMessage(ext.metaData.name + " " + ext.metaData.version + "\n"
                                    + selo.textoSelo + "\n" + selo.explicacao()
                                    + "\n\nPermissões pedidas: " + juntar(permissoes)
                                    + "\nSites: " + juntar(origens))
                            .setPositiveButton("Instalar", (d, w) -> completarSeguro(resultado, 
                                    new WebExtension.PermissionPromptResponse(true, false, false)))
                            .setNegativeButton("Não instalar", (d, w) -> completarSeguro(resultado, 
                                    new WebExtension.PermissionPromptResponse(false, false, false)))
                            .setOnCancelListener(d -> completarSeguro(resultado, 
                                    new WebExtension.PermissionPromptResponse(false, false, false)))
                            .show();
                });
                return resultado;
            }
            @Override
            public GeckoResult<AllowOrDeny> onUpdatePrompt(WebExtension ext, String[] p, String[] o, String[] d) {
                // Atualização sem permissão nova: pode. Com permissão nova,
                // pergunta — nunca ganha acesso calada.
                boolean semNovidade = (p == null || p.length == 0)
                        && (o == null || o.length == 0);
                if (semNovidade) return GeckoResult.allow();
                GeckoResult<AllowOrDeny> resultado = new GeckoResult<>();
                uiSeguro(() -> {
                    if (isFinishing() || isDestroyed()) {
                        completarSeguro(resultado, AllowOrDeny.DENY); return;
                    }
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("Atualizar extensão?")
                            .setMessage((ext.metaData != null ? ext.metaData.name : "Extensão")
                                    + " quer atualizar e pede permissões novas: "
                                    + juntar(p) + "\nSites: " + juntar(o))
                            .setPositiveButton("Atualizar", (dd, w) ->
                                    completarSeguro(resultado, AllowOrDeny.ALLOW))
                            .setNegativeButton("Não atualizar", (dd, w) ->
                                    completarSeguro(resultado, AllowOrDeny.DENY))
                            .setOnCancelListener(dd ->
                                    completarSeguro(resultado, AllowOrDeny.DENY))
                            .show();
                });
                return resultado;
            }
            @Override
            public GeckoResult<AllowOrDeny> onOptionalPrompt(WebExtension ext, String[] p, String[] o, String[] d) {
                return GeckoResult.deny();
            }
        });
        controle.setAddonManagerDelegate(new WebExtensionController.AddonManagerDelegate() {
            @Override public void onInstalled(WebExtension ext) { prepararExtensao(ext); }
            @Override public void onReady(WebExtension ext) { prepararExtensao(ext); }
        });
        // Extensão interna de dublagem (vem dentro do aplicativo)
        controle.ensureBuiltIn("resource://android/assets/dublagem/", "dublagem@navegadordinamico")
                .accept(ext -> {
                    extensaoDublagem = ext;
                    ext.setMessageDelegate(delegadoDublagem(), "navegadordinamico");
                    registrarPartesInternasEmTodas();
                }, erro -> RegistroErro.gravar(this,
                        new RuntimeException("dublagem interna: " + erro)));
        // Extensão interna do envio guiado da Angel (só WhatsApp Web,
        // só depois da confirmação dele na tela).
        controle.ensureBuiltIn("resource://android/assets/angel-envio/", "angel-envio@navegadordinamico")
                .accept(ext -> {
                    extensaoEnvioAngel = ext;
                    ext.setMessageDelegate(delegadoEnvioAngel(), "navegadordinamico");
                    registrarPartesInternasEmTodas();
                }, erro -> {
                    erroExtensaoEnvioAngel = String.valueOf(erro);
                    RegistroErro.gravar(this, new RuntimeException(
                            "envio da Angel interno: " + erro));
                });
        controle.list().accept(lista -> { for (WebExtension ext : lista) prepararExtensao(ext); }, erro -> { });
    }
    private boolean instalacaoConfirmada = false;
    private long instalacaoConfirmadaEm = 0;
    private String instalacaoNomeEsperado = null;
    private final Set<String> hostsLiberadosGolpe = new HashSet<>();
    private void prepararExtensao(WebExtension ext) {
        if (ext.isBuiltIn) return;
        ext.setDownloadDelegate(new WebExtension.DownloadDelegate() {
            @Override
            public GeckoResult<WebExtension.DownloadInitData> onDownload(
                    WebExtension extensao, WebExtension.DownloadRequest pedido) {
            String url = pedido.request.uri;
            String nome = pedido.filename != null ? pedido.filename : nomeArquivoDownload(url, null);
            uiSeguro(() -> iniciarDownload(url, nome, false, null));
            WebExtension.Download download = runtime.getWebExtensionController()
                    .createDownload((int) (System.currentTimeMillis() % 100000));
            WebExtension.Download.Info info = new WebExtension.Download.Info() {
                @Override public int state() { return WebExtension.Download.STATE_IN_PROGRESS; }
                @Override public String filename() { return nome; }
            };
            return GeckoResult.fromValue(new WebExtension.DownloadInitData(download, info));
            }
        });
        ext.setTabDelegate(new WebExtension.TabDelegate() {
            @Override
            public GeckoResult<GeckoSession> onNewTab(WebExtension e, WebExtension.CreateTabDetails detalhes) {
                // Sessão FECHADA: o motor abre e carrega o endereço.
                Aba nova = novaAbaParaMotor(detalhes.url, false);
                return GeckoResult.fromValue(nova != null ? nova.sessao : null);
            }
            @Override public void onOpenOptionsPage(WebExtension e) {
                if (e.metaData.optionsPageUrl != null && abaAtual != null)
                    carregarNaAba(abaAtual, e.metaData.optionsPageUrl);
            }
        });
    }
    private Map<String, Object> manifestoDePermissoes(String[] permissoes) {
        Map<String, Object> manifesto = new LinkedHashMap<>();
        List<Object> lista = new ArrayList<>();
        if (permissoes != null) for (String p : permissoes) lista.add(p);
        manifesto.put("permissions", lista);
        manifesto.put("manifest_version", 2);
        return manifesto;
    }
    private String juntar(String[] itens) {
        if (itens == null || itens.length == 0) return "nenhuma";
        StringBuilder sb = new StringBuilder();
        for (String s : itens) { if (sb.length() > 0) sb.append(", "); sb.append(s); }
        return sb.toString();
    }
    private TextView seloView(SeloExtensao.Resultado selo) {
        TextView tv = rotulo(selo.textoSelo, 13, selo.corArgb, true);
        tv.setBackground(fundoArredondado(selo.corFundoArgb, 10));
        tv.setPadding(dp(8), dp(3), dp(8), dp(3));
        return tv;
    }
    private void mostrarExtensoes() {
        LinearLayout caixa = new LinearLayout(this); caixa.setOrientation(LinearLayout.VERTICAL);
        caixa.setPadding(dp(16), dp(8), dp(16), dp(8));
        caixa.addView(rotulo(SeloExtensao.legenda(), 13, 0xFF44506A, false));
        Button lojaFirefox = botao("🦊 Loja de extensões do Firefox", v -> {
            if (abaAtual != null) carregarNaAba(abaAtual, "https://addons.mozilla.org/pt-BR/android/");
        });
        caixa.addView(lojaFirefox);
        Button lojaGoogle = botao("🛒 Loja de extensões do Google", v -> {
            if (abaAtual != null) carregarNaAba(abaAtual, "https://chromewebstore.google.com/category/extensions");
        });
        caixa.addView(lojaGoogle);
        caixa.addView(rotulo("Na loja do Google, baixe o arquivo da extensão (.crx ou .zip) e instale pelo botão abaixo. Extensões do Chrome são em grande parte compatíveis, mas nem toda extensão de computador roda no celular — o selo ao lado de cada uma diz a verdade antes de instalar.", 13, 0xFF44506A, false));
        caixa.addView(botao("📦 Instalar extensão de arquivo (.crx, .zip ou .xpi)", v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.setType("*/*"); i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(i, REQ_EXTENSAO);
        }));
        LinearLayout listaView = new LinearLayout(this); listaView.setOrientation(LinearLayout.VERTICAL);
        caixa.addView(rotulo("Instaladas", 16, 0xFF17233B, true));
        caixa.addView(listaView);
        ScrollView rolagem = new ScrollView(this); rolagem.addView(caixa);
        AlertDialog dialogo = new AlertDialog.Builder(this).setTitle("🧩 Extensões")
                .setView(rolagem).setNegativeButton("Fechar", null).show();
        if (runtime == null) return;
        runtime.getWebExtensionController().list().accept(lista -> uiSeguro(() -> {
            listaView.removeAllViews();
            boolean alguma = false;
            for (WebExtension ext : lista) {
                if (ext.isBuiltIn) continue;
                alguma = true;
                listaView.addView(cartaoExtensao(ext, dialogo));
            }
            if (!alguma) listaView.addView(rotulo("Nenhuma extensão instalada ainda.", 14, 0xFF44506A, false));
        }), erro -> uiSeguro(() -> Toast.makeText(this, "Não deu para listar as extensões agora.", Toast.LENGTH_LONG).show()));
    }
    private View cartaoExtensao(WebExtension ext, AlertDialog dialogo) {
        LinearLayout cartao = new LinearLayout(this); cartao.setOrientation(LinearLayout.VERTICAL);
        cartao.setBackground(fundoArredondado(0xFFF2F4F8, 14));
        cartao.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(5), 0, dp(5)); cartao.setLayoutParams(lp);
        LinearLayout linhaNome = new LinearLayout(this); linhaNome.setOrientation(LinearLayout.HORIZONTAL);
        linhaNome.setGravity(Gravity.CENTER_VERTICAL);
        TextView nome = rotulo(ext.metaData.name + " " + ext.metaData.version, 15, 0xFF17233B, true);
        linhaNome.addView(nome, new LinearLayout.LayoutParams(0, -2, 1f));
        SeloExtensao.Resultado selo = SeloExtensao.analisar(manifestoDePermissoes(ext.metaData.requiredPermissions));
        linhaNome.addView(seloView(selo));
        cartao.addView(linhaNome);
        if (ext.metaData.description != null && !ext.metaData.description.isEmpty())
            cartao.addView(rotulo(ext.metaData.description, 13, 0xFF44506A, false));
        if (!selo.motivos.isEmpty())
            cartao.addView(rotulo(selo.motivosTexto(), 13, 0xFF44506A, false));
        LinearLayout botoes = new LinearLayout(this); botoes.setOrientation(LinearLayout.HORIZONTAL);
        boolean ligada = ext.metaData.enabled;
        botoes.addView(botao(ligada ? "Desligar" : "Ligar", v -> {
            WebExtensionController c = runtime.getWebExtensionController();
            GeckoResult<WebExtension> r = ligada
                    ? c.disable(ext, WebExtensionController.EnableSource.USER)
                    : c.enable(ext, WebExtensionController.EnableSource.USER);
            r.accept(e -> uiSeguro(() -> { dialogo.dismiss(); mostrarExtensoes(); }), erro -> uiSeguro(() -> Toast.makeText(this, "Não deu para mudar essa extensão agora.", Toast.LENGTH_LONG).show()));
        }));
        if (ext.metaData.optionsPageUrl != null)
            botoes.addView(botao("Opções", v -> {
                dialogo.dismiss();
                if (abaAtual != null) carregarNaAba(abaAtual, ext.metaData.optionsPageUrl);
            }));
        botoes.addView(botao("Remover", v -> new AlertDialog.Builder(this)
                .setTitle("Remover " + ext.metaData.name + "?")
                .setMessage("A extensão e os dados dela serão apagados deste aparelho.")
                .setPositiveButton("Remover", (d, w) -> runtime.getWebExtensionController()
                        .uninstall(ext).accept(x -> uiSeguro(() -> { dialogo.dismiss(); mostrarExtensoes(); }), erro -> uiSeguro(() -> Toast.makeText(this, "Não deu para remover essa extensão agora.", Toast.LENGTH_LONG).show())))
                .setNegativeButton("Cancelar", null).show()));
        cartao.addView(botoes);
        return cartao;
    }
    /** Lê o arquivo escolhido, analisa o manifesto, mostra o selo e só instala com confirmação. */
    private void analisarArquivoExtensao(Uri uri) {
        new Thread(() -> {
            try {
                File pacote = copiarParaCache(uri, "extensao-pacote.zip");
                Map<String, Object> manifesto = lerManifestoPacote(pacote);
                if (manifesto == null) throw new Exception("sem manifesto");
                SeloExtensao.Resultado selo = SeloExtensao.analisar(manifesto);
                String nome = nomeExtensao(manifesto);
                String versao = Json.texto(manifesto, "version", "");
                String descricao = Json.texto(manifesto, "description", "");
                List<Object> permissoes = Json.lista(manifesto.get("permissions"));
                uiSeguro(() -> confirmarInstalacaoExtensao(pacote, manifesto, selo, nome, versao, descricao, permissoes));
            } catch (Exception e) {
                uiSeguro(() -> Toast.makeText(this,
                        "Não consegui ler essa extensão. Confira se é um arquivo .crx, .zip ou .xpi de extensão válido.",
                        Toast.LENGTH_LONG).show());
            }
        }).start();
    }
    private void confirmarInstalacaoExtensao(File pacote, Map<String, Object> manifesto,
            SeloExtensao.Resultado selo, String nome, String versao, String descricao, List<Object> permissoes) {
        LinearLayout caixa = new LinearLayout(this); caixa.setOrientation(LinearLayout.VERTICAL);
        caixa.setPadding(dp(18), dp(8), dp(18), dp(8));
        LinearLayout linhaNome = new LinearLayout(this); linhaNome.setOrientation(LinearLayout.HORIZONTAL);
        linhaNome.setGravity(Gravity.CENTER_VERTICAL);
        linhaNome.addView(rotulo(nome + " " + versao, 16, 0xFF17233B, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        linhaNome.addView(seloView(selo));
        caixa.addView(linhaNome);
        if (!descricao.isEmpty()) caixa.addView(rotulo(descricao, 14, 0xFF44506A, false));
        caixa.addView(rotulo(selo.explicacao(), 14, 0xFF17233B, false));
        StringBuilder perms = new StringBuilder();
        if (permissoes != null) for (Object p : permissoes) {
            if (perms.length() > 0) perms.append(", ");
            perms.append(String.valueOf(p));
        }
        caixa.addView(rotulo("Permissões pedidas: " + (perms.length() == 0 ? "nenhuma" : perms.toString()), 13, 0xFF44506A, false));
        caixa.addView(rotulo("⚠️ Extensão instalada de arquivo não passou pela loja do Firefox. Instale só se você confia em quem fez. Ela pode ver as páginas que você visita, conforme as permissões acima.", 13, 0xFF8A5A00, false));
        new AlertDialog.Builder(this).setTitle("Instalar extensão?")
                .setView(caixa)
                .setPositiveButton("Instalar", (d, w) -> instalarPacoteExtensao(pacote, manifesto, nome))
                .setNegativeButton("Não instalar", null).show();
    }
    private void instalarPacoteExtensao(File pacote, Map<String, Object> manifesto, String nome) {
        new Thread(() -> {
            try {
                File xpi = prepararXpi(pacote, manifesto);
                instalacaoConfirmada = true;
                instalacaoConfirmadaEm = System.currentTimeMillis();
                instalacaoNomeEsperado = nome;
                // Permite, só nesta instalação confirmada pela pessoa, extensão
                // sem assinatura da Mozilla; restaura logo depois.
                GeckoPreferenceController.setGeckoPref("xpinstall.signatures.required", false,
                        GeckoPreferenceController.PREF_BRANCH_USER);
                runtime.getWebExtensionController()
                        .install("file://" + xpi.getAbsolutePath(),
                                WebExtensionController.INSTALLATION_METHOD_FROM_FILE)
                        .accept(ext -> uiSeguro(() -> {
                            restaurarAssinaturaExtensoes();
                            prepararExtensao(ext);
                            Toast.makeText(this, "✅ Extensão instalada: " + nome, Toast.LENGTH_LONG).show();
                            mostrarExtensoes();
                        }), erro -> uiSeguro(() -> {
                            instalacaoConfirmada = false;
                            restaurarAssinaturaExtensoes();
                            Toast.makeText(this, "Não deu para instalar essa extensão neste celular. Veja o selo dela: pode ser só de computador, ou o arquivo pode estar incompleto.", Toast.LENGTH_LONG).show();
                        }));
            } catch (Exception e) {
                instalacaoConfirmada = false;
                restaurarAssinaturaExtensoes();
                uiSeguro(() -> Toast.makeText(this, "Não deu para preparar essa extensão para instalar.", Toast.LENGTH_LONG).show());
            }
        }).start();
    }
    private void restaurarAssinaturaExtensoes() {
        try {
            GeckoPreferenceController.setGeckoPref("xpinstall.signatures.required", true,
                    GeckoPreferenceController.PREF_BRANCH_USER);
        } catch (Exception ignored) {}
    }
    private File copiarParaCache(Uri uri, String nome) throws Exception {
        File destino = new File(getCacheDir(), nome);
        InputStream in = getContentResolver().openInputStream(uri);
        FileOutputStream out = new FileOutputStream(destino);
        byte[] buffer = new byte[16384]; int lidos; long total = 0;
        while ((lidos = in.read(buffer)) > 0) {
            total += lidos;
            if (total > NucleoExtensoes.LIMITE_PACOTE_BYTES) { in.close(); out.close(); throw new Exception("grande demais"); }
            out.write(buffer, 0, lidos);
        }
        in.close(); out.close();
        return destino;
    }
    /** Aceita .zip/.xpi e .crx (pula o cabeçalho CRX2/CRX3 até o ZIP). */
    private java.util.zip.ZipInputStream abrirZipPacote(File pacote) throws Exception {
        byte[] dados = java.nio.file.Files.readAllBytes(pacote.toPath());
        int inicio = 0;
        if (dados.length > 4 && dados[0] == 'C' && dados[1] == 'r' && dados[2] == '2' && dados[3] == '4') {
            int versao = dados[4] & 0xFF;
            if (versao == 3) {
                int tamCabecalho = (dados[8] & 0xFF) | ((dados[9] & 0xFF) << 8)
                        | ((dados[10] & 0xFF) << 16) | ((dados[11] & 0xFF) << 24);
                inicio = 12 + tamCabecalho;
            } else {
                int tamChave = (dados[8] & 0xFF) | ((dados[9] & 0xFF) << 8)
                        | ((dados[10] & 0xFF) << 16) | ((dados[11] & 0xFF) << 24);
                int tamAssinatura = (dados[12] & 0xFF) | ((dados[13] & 0xFF) << 8)
                        | ((dados[14] & 0xFF) << 16) | ((dados[15] & 0xFF) << 24);
                inicio = 16 + tamChave + tamAssinatura;
            }
        }
        return new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(dados, inicio, dados.length - inicio));
    }
    private Map<String, Object> lerManifestoPacote(File pacote) throws Exception {
        java.util.zip.ZipInputStream zip = abrirZipPacote(pacote);
        java.util.zip.ZipEntry entrada;
        String prefixo = null;
        Map<String, byte[]> arquivos = new LinkedHashMap<>();
        while ((entrada = zip.getNextEntry()) != null) {
            if (entrada.isDirectory()) continue;
            ByteArrayOutputStream saida = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192]; int lidos;
            while ((lidos = zip.read(buffer)) > 0) saida.write(buffer, 0, lidos);
            arquivos.put(entrada.getName(), saida.toByteArray());
        }
        zip.close();
        for (String nome : arquivos.keySet())
            if (nome.equals("manifest.json") || nome.endsWith("/manifest.json")) {
                prefixo = nome.substring(0, nome.length() - "manifest.json".length());
                break;
            }
        if (prefixo == null) return null;
        arquivosPacoteAtual = arquivos;
        prefixoPacoteAtual = prefixo;
        Object manifesto = Json.analisar(new String(arquivos.get(prefixo + "manifest.json"), StandardCharsets.UTF_8));
        return Json.objeto(manifesto);
    }
    private Map<String, byte[]> arquivosPacoteAtual;
    private String prefixoPacoteAtual = "";
    private String nomeExtensao(Map<String, Object> manifesto) {
        String nome = Json.texto(manifesto, "name", "Extensão sem nome");
        if (nome.startsWith("__MSG_")) {
            String chave = nome.substring(6, nome.length() - 2);
            String[] idiomas = {"pt_BR", "pt", "en", "en_US"};
            for (String idioma : idiomas) {
                byte[] dados = arquivosPacoteAtual == null ? null
                        : arquivosPacoteAtual.get(prefixoPacoteAtual + "_locales/" + idioma + "/messages.json");
                if (dados == null) continue;
                try {
                    Map<String, Object> mensagens = Json.objeto(Json.analisar(new String(dados, StandardCharsets.UTF_8)));
                    Map<String, Object> item = mensagens == null ? null : Json.objeto(mensagens.get(chave));
                    if (item != null) return Json.texto(item, "message", nome);
                } catch (Exception ignored) {}
            }
            return chave;
        }
        return nome;
    }
    /** Converte o pacote para .xpi que o Gecko aceita, sem mudar o que a extensão faz. */
    private File prepararXpi(File pacote, Map<String, Object> manifesto) throws Exception {
        Map<String, Object> novo = new LinkedHashMap<>(manifesto);
        novo.remove("key"); novo.remove("update_url");
        Map<String, Object> gecko = Json.objeto(Json.objeto(novo.get("browser_specific_settings")) == null
                ? null : Json.objeto(novo.get("browser_specific_settings")).get("gecko"));
        if (gecko == null || Json.texto(gecko, "id", "").isEmpty()) {
            Map<String, Object> bss = Json.objeto(novo.get("browser_specific_settings"));
            if (bss == null) bss = new LinkedHashMap<>();
            Map<String, Object> g = new LinkedHashMap<>();
            g.put("id", "ext-" + Math.abs((nomeExtensao(manifesto) + Json.texto(manifesto, "version", "")).hashCode())
                    + "@navegadordinamico");
            bss.put("gecko", g);
            novo.put("browser_specific_settings", bss);
        }
        // MV3 do Chrome usa service_worker; o Firefox usa scripts de fundo.
        Map<String, Object> fundo = Json.objeto(novo.get("background"));
        if (fundo != null && fundo.containsKey("service_worker")) {
            Map<String, Object> novoFundo = new LinkedHashMap<>();
            List<Object> scripts = new ArrayList<>();
            scripts.add(String.valueOf(fundo.get("service_worker")));
            novoFundo.put("scripts", scripts);
            novo.put("background", novoFundo);
        }
        File xpi = new File(getFilesDir(), "extensao-instalando.xpi");
        ZipOutputStream saida = new ZipOutputStream(new FileOutputStream(xpi));
        for (Map.Entry<String, byte[]> e : arquivosPacoteAtual.entrySet()) {
            String nome = e.getKey();
            if (!nome.startsWith(prefixoPacoteAtual)) continue;
            String relativo = nome.substring(prefixoPacoteAtual.length());
            if (relativo.isEmpty() || relativo.startsWith("META-INF/")) continue;
            saida.putNextEntry(new ZipEntry(relativo));
            if (relativo.equals("manifest.json"))
                saida.write(Json.gerar(novo).getBytes(StandardCharsets.UTF_8));
            else saida.write(e.getValue());
            saida.closeEntry();
        }
        saida.close();
        return xpi;
    }

    // ---------- senhas (cofre + preenchimento do motor) ----------

    /**
     * Preenchimento automático do Android (Autofill Framework) nas
     * páginas: é isto que faz o Bitwarden (e qualquer gerenciador
     * escolhido no aparelho) aparecer sobre o campo de login/senha,
     * como nos outros navegadores. Estava desligado nas versões
     * anteriores; o Lucas mostrou no print que no Dinâmico não
     * aparecia gerenciador nenhum. Desligado só na aba anônima ou se
     * ele desligar em Recursos. Não mexe na chave de acesso
     * (passkey/WebAuthn continua desligada de propósito).
     */
    private void aplicarAutofillAndroid() {
        boolean ligado = prefs == null
                || prefs.getBoolean("autofill_android", true);
        boolean anonima = abaAtual != null && abaAtual.anonima;
        try {
            if (geckoView != null) {
                geckoView.setAutofillEnabled(ligado && !anonima);
                if (Build.VERSION.SDK_INT >= 26)
                    geckoView.setImportantForAutofill(
                            View.IMPORTANT_FOR_AUTOFILL_YES);
            }
            if (vistaLateral != null) {
                vistaLateral.setAutofillEnabled(ligado && !anonima);
                if (Build.VERSION.SDK_INT >= 26)
                    vistaLateral.setImportantForAutofill(
                            View.IMPORTANT_FOR_AUTOFILL_YES);
            }
        } catch (Throwable ignorado) { }
    }

    /** Abre os ajustes do Android para escolher o gerenciador de
     *  senhas do preenchimento automático (Bitwarden etc.). */
    private void abrirAjustesAutofillAndroid() {
        try {
            Intent i = new Intent(Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE);
            startActivity(i);
            return;
        } catch (Throwable ignorado) { }
        try {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
            Toast.makeText(this, "Nos ajustes do Android, procure por "
                    + "\"Senhas e preenchimento automático\" e escolha "
                    + "o Bitwarden.", Toast.LENGTH_LONG).show();
        } catch (Throwable ignorado) {
            Toast.makeText(this, "Não consegui abrir os ajustes do "
                    + "Android aqui.", Toast.LENGTH_LONG).show();
        }
    }

    private void configurarAutofill(GeckoRuntime rt) {
        rt.setAutocompleteStorageDelegate(new Autocomplete.StorageDelegate() {
            @Override
            public GeckoResult<Autocomplete.LoginEntry[]> onLoginFetch(String dominio) {
                // Nunca deixar exceção escapar daqui: o motor chama isto ao
                // abrir página de login, e erro aqui fechava o aplicativo.
                try {
                    List<Autocomplete.LoginEntry> r = new ArrayList<>();
                    if (dominio == null || dominio.isEmpty()
                            || (abaAtual != null && abaAtual.anonima)
                            || !prefs.getBoolean("lembrar_logins_sites", true))
                        return GeckoResult.fromValue(new Autocomplete.LoginEntry[0]);
                    for (Map<String, Object> item : cofre.listar()) {
                        String site = Json.texto(item, "site", "");
                        String usuario = Json.texto(item, "usuario", "");
                        String senha = Json.texto(item, "senha", "");
                        if (site.isEmpty() || usuario.isEmpty() || senha.isEmpty())
                            continue;
                        if (Privacidade.pertenceAoDominio("https://" + dominio + "/", site)
                                || site.equals(dominio)) {
                            try {
                                r.add(new Autocomplete.LoginEntry.Builder()
                                        .origin("https://" + site)
                                        .username(usuario)
                                        .password(senha)
                                        .build());
                            } catch (Throwable ignorado) { }
                        }
                    }
                    return GeckoResult.fromValue(r.toArray(new Autocomplete.LoginEntry[0]));
                } catch (Throwable erro) {
                    return GeckoResult.fromValue(new Autocomplete.LoginEntry[0]);
                }
            }
            @Override
            public GeckoResult<Autocomplete.LoginEntry[]> onLoginFetch() {
                return GeckoResult.fromValue(new Autocomplete.LoginEntry[0]);
            }
            @Override
            public GeckoResult<Autocomplete.CreditCard[]> onCreditCardFetch() {
                return GeckoResult.fromValue(new Autocomplete.CreditCard[0]);
            }
            @Override
            public GeckoResult<Autocomplete.Address[]> onAddressFetch() {
                return GeckoResult.fromValue(new Autocomplete.Address[0]);
            }
            @Override public void onLoginSave(Autocomplete.LoginEntry entrada) { }
            @Override public void onCreditCardSave(Autocomplete.CreditCard cartao) { }
            @Override public void onAddressSave(Autocomplete.Address endereco) { }
            @Override public void onLoginUsed(Autocomplete.LoginEntry entrada, int uso) { }
        });
    }
    private void pedirDesbloqueio(Runnable depois) {
        pedirDesbloqueio("Senhas guardadas",
                "Confirme com sua biometria (facial ou digital) ou PIN/senha.", depois);
    }
    private void pedirDesbloqueio(String titulo, String explicacao, Runnable depois) {
        KeyguardManager km = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
        if (km != null && km.isDeviceSecure()) {
            aposDesbloqueio = depois;
            Intent i = km.createConfirmDeviceCredentialIntent(titulo, explicacao);
            if (i != null) { startActivityForResult(i, REQ_DESBLOQUEIO); return; }
        }
        depois.run();
    }
    private void mostrarSenhas() {
        pedirDesbloqueio(() -> {
            List<Map<String, Object>> senhas = cofre.listar();
            LinearLayout caixa = new LinearLayout(this); caixa.setOrientation(LinearLayout.VERTICAL);
            caixa.setPadding(dp(16), dp(8), dp(16), dp(8));
            caixa.addView(rotulo("As senhas ficam guardadas só neste aparelho, protegidas pela chave do Android. Ao entrar num site, o navegador pergunta se quer guardar; nada é guardado sem você aceitar. Na aba anônima, nunca guardamos nem preenchemos senha.", 13, 0xFF44506A, false));
            caixa.addView(botao("＋ Adicionar senha", v -> mostrarAdicionarSenha()));
            caixa.addView(botao("🎲 Criar senha forte", v -> mostrarCriarSenhaForte()));
            caixa.addView(rotulo("Também funciona com o gerenciador de senhas do Android (Bitwarden e outros): toque no campo de login ou senha do site e ele aparece para desbloquear e preencher. Se não aparecer, confira aqui qual gerenciador está escolhido no aparelho.", 13, 0xFF44506A, false));
            caixa.addView(botao("⚙️ Escolher gerenciador de senhas do Android",
                    v -> abrirAjustesAutofillAndroid()));
            if (senhas.isEmpty()) caixa.addView(rotulo("Nenhuma senha guardada ainda.", 15, 0xFF17233B, false));
            for (Map<String, Object> item : senhas) {
                final String site = Json.texto(item, "site", "");
                final String usuario = Json.texto(item, "usuario", "");
                final String senha = Json.texto(item, "senha", "");
                LinearLayout cartao = new LinearLayout(this); cartao.setOrientation(LinearLayout.VERTICAL);
                cartao.setBackground(fundoArredondado(0xFFF2F4F8, 14));
                cartao.setPadding(dp(12), dp(10), dp(12), dp(10));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.setMargins(0, dp(5), 0, dp(5)); cartao.setLayoutParams(lp);
                cartao.addView(rotulo(site, 15, 0xFF17233B, true));
                cartao.addView(rotulo("Usuário: " + usuario, 14, 0xFF44506A, false));
                final TextView campoSenha = rotulo("Senha: ••••••••", 14, 0xFF44506A, false);
                cartao.addView(campoSenha);
                LinearLayout botoes = new LinearLayout(this); botoes.setOrientation(LinearLayout.HORIZONTAL);
                botoes.addView(botao("Mostrar", v -> campoSenha.setText("Senha: " + senha)));
                botoes.addView(botao("Copiar", v -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("senha", senha));
                    Toast.makeText(this, "Senha copiada.", Toast.LENGTH_SHORT).show();
                }));
                botoes.addView(botao("Apagar", v -> new AlertDialog.Builder(this)
                        .setTitle("Apagar senha de " + site + "?")
                        .setPositiveButton("Apagar", (d, w) -> { cofre.apagar(site, usuario); mostrarSenhas(); })
                        .setNegativeButton("Cancelar", null).show()));
                cartao.addView(botoes);
                caixa.addView(cartao);
            }
            ScrollView rolagem = new ScrollView(this); rolagem.addView(caixa);
            new AlertDialog.Builder(this).setTitle("🔑 Gerenciador de senhas")
                    .setView(rolagem).setNegativeButton("Fechar", null).show();
        });
    }

    /** Adicionar senha na mão (2.0.29), dentro do desbloqueio. */
    private void mostrarAdicionarSenha() {
        LinearLayout caixa = new LinearLayout(this);
        caixa.setOrientation(LinearLayout.VERTICAL);
        caixa.setPadding(dp(20), dp(8), dp(20), 0);
        EditText site = new EditText(this);
        site.setHint("Site (ex.: exemplo.com)");
        EditText usuario = new EditText(this);
        usuario.setHint("Usuário ou e-mail");
        EditText senha = new EditText(this);
        senha.setHint("Senha");
        senha.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        caixa.addView(site); caixa.addView(usuario); caixa.addView(senha);
        caixa.addView(botao("🎲 Gerar senha forte", v ->
                senha.setText(gerarSenhaForte())));
        new AlertDialog.Builder(this).setTitle("Adicionar senha")
                .setView(caixa)
                .setPositiveButton("Guardar", (d, w) -> {
                    String s = site.getText().toString().trim()
                            .replaceFirst("^https?://", "")
                            .replaceFirst("/.*$", "");
                    String u = usuario.getText().toString().trim();
                    String p = senha.getText().toString();
                    if (s.isEmpty() || p.isEmpty()) {
                        Toast.makeText(this,
                                "Preencha o site e a senha.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    cofre.guardar(s, u, p);
                    Toast.makeText(this, "🔑 Senha guardada.",
                            Toast.LENGTH_SHORT).show();
                    mostrarSenhas();
                })
                .setNegativeButton("Cancelar", null).show();
    }
    private String gerarSenhaForte() {
        String letras = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz";
        String numeros = "23456789";
        String simbolos = "!@#$%&*+-=?";
        java.security.SecureRandom aleatorio =
                new java.security.SecureRandom();
        StringBuilder senha = new StringBuilder();
        senha.append(letras.charAt(aleatorio.nextInt(26)));
        senha.append(letras.charAt(26 + aleatorio.nextInt(23)));
        senha.append(numeros.charAt(aleatorio.nextInt(numeros.length())));
        senha.append(simbolos.charAt(aleatorio.nextInt(simbolos.length())));
        String tudo = letras + numeros + simbolos;
        while (senha.length() < 16)
            senha.append(tudo.charAt(aleatorio.nextInt(tudo.length())));
        // embaralha para não ficar sempre na mesma ordem
        char[] chars = senha.toString().toCharArray();
        for (int i = chars.length - 1; i > 0; i--) {
            int j = aleatorio.nextInt(i + 1);
            char tmp = chars[i]; chars[i] = chars[j]; chars[j] = tmp;
        }
        return new String(chars);
    }
    private void mostrarCriarSenhaForte() {
        final String senha = gerarSenhaForte();
        new AlertDialog.Builder(this).setTitle("🎲 Senha forte criada")
                .setMessage(senha + "\n\nCopie e use onde quiser. "
                        + "Depois guarde no gerenciador com "
                        + "\"Adicionar senha\".")
                .setPositiveButton("Copiar", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager)
                            getSystemService(CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(
                            ClipData.newPlainText("senha", senha));
                    Toast.makeText(this, "Senha copiada.",
                            Toast.LENGTH_SHORT).show();
                })
                .setNeutralButton("Outra", (d, w) -> mostrarCriarSenhaForte())
                .setNegativeButton("Fechar", null).show();
    }

    // ---------- privacidade (LGPD) ----------
    private void mostrarPrivacidade() {
        LinearLayout caixa = new LinearLayout(this); caixa.setOrientation(LinearLayout.VERTICAL);
        caixa.setPadding(dp(16), dp(8), dp(16), dp(8));
        caixa.addView(rotulo(Privacidade.explicacaoPrivacidade(), 14, 0xFF17233B, false));
        caixa.addView(botao("👀 Ver meus dados", v -> mostrarMeusDados()));
        caixa.addView(botao("💾 Exportar meus dados", v -> mostrarCopiaSeguranca()));
        caixa.addView(botao("🧹 Apagar dados por parte", v -> mostrarLimparDados()));
        caixa.addView(botao("📜 Política de privacidade", v -> new AlertDialog.Builder(this)
                .setTitle("Política de privacidade")
                .setMessage(Privacidade.politicaPrivacidade())
                .setPositiveButton("Fechar", null).show()));
        ScrollView rolagem = new ScrollView(this); rolagem.addView(caixa);
        new AlertDialog.Builder(this).setTitle("🛡️ Privacidade e seus dados (LGPD)")
                .setView(rolagem).setNegativeButton("Fechar", null).show();
    }
    private void mostrarMeusDados() {
        int historico = 0;
        try { historico = new JSONArray(prefs.getString("historico", "[]")).length(); } catch (Exception ignored) {}
        String texto = "Guardado só neste aparelho:\n\n"
                + "• Histórico: " + historico + " páginas\n"
                + "• Favoritos: " + favoritos().size() + "\n"
                + "• Senhas guardadas: " + cofre.contar() + "\n"
                + "• Downloads registrados: " + contarDownloads() + "\n"
                + "• Atalhos da página inicial: " + atalhosInicio().size() + "\n\n"
                + "Cookies e logins dos sites ficam no perfil do motor do navegador, também só neste aparelho. Nada disso é enviado para servidor nosso, porque não temos servidor. Os sites que você visita, as extensões que você instala e o assistente de IA escolhido podem coletar dados pelas regras deles.";
        new AlertDialog.Builder(this).setTitle("👀 Meus dados")
                .setMessage(texto).setPositiveButton("Fechar", null).show();
    }
    private int contarDownloads() {
        try { return new JSONArray(prefs.getString("downloads", "[]")).length(); }
        catch (Exception e) { return 0; }
    }

    // ---------- cópia de segurança ----------
    private void mostrarCopiaSeguranca() {
        new AlertDialog.Builder(this).setTitle("💾 Cópia de segurança")
                .setMessage("Guarde suas configurações, favoritos, histórico, atalhos, downloads, temas, assistente, gerenciador de downloads e senhas num arquivo, para restaurar depois de desinstalar ou trocar de telefone.\n\n"
                        + "Cópia completa: protegida por senha e inclui as senhas guardadas.\n"
                        + "Cópia simples: sem senhas.\n\n"
                        + "Honestidade: os cookies e logins dos sites ficam dentro do motor do navegador e não dá para exportar com segurança; ao restaurar, pode ser preciso entrar de novo em alguns sites. As extensões instaladas também precisam ser instaladas de novo, mas a lista delas vai na cópia para você saber quais eram.")
                .setPositiveButton("Exportar cópia completa", (d, w) -> pedirSenhaCopia(true))
                .setNeutralButton("Exportar cópia simples", (d, w) -> exportarCopia(null))
                .setNegativeButton("Importar cópia", (d, w) -> {
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    i.setType("*/*"); i.addCategory(Intent.CATEGORY_OPENABLE);
                    startActivityForResult(i, REQ_IMPORTAR);
                }).show();
    }
    private void pedirSenhaCopia(boolean exportando) {
        EditText campo = new EditText(this);
        campo.setHint("Senha da cópia");
        campo.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new AlertDialog.Builder(this).setTitle("Senha da cópia completa")
                .setMessage("Escolha uma senha e guarde bem: sem ela, ninguém abre a cópia, nem a gente.")
                .setView(campo)
                .setPositiveButton("Continuar", (d, w) -> {
                    String senha = campo.getText().toString();
                    if (senha.length() < 4) {
                        Toast.makeText(this, "Use uma senha com pelo menos 4 letras ou números.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    exportarCopia(senha.toCharArray());
                })
                .setNegativeButton("Cancelar", null).show();
    }
    private Map<String, Object> montarDadosCopia(boolean completa) {
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("formato", CopiaSeguranca.FORMATO);
        dados.put("versao_formato", CopiaSeguranca.VERSAO_FORMATO);
        dados.put("versao", CopiaSeguranca.VERSAO_FORMATO);
        Map<String, Object> ajustes = new LinkedHashMap<>();
        for (String chave : CopiaSeguranca.AJUSTES_PERMITIDOS) {
            Object valor = prefs.getAll().get(chave);
            if (valor != null) ajustes.put(chave, valor);
        }
        dados.put("ajustes", ajustes);
        dados.put("favoritos", Json.analisar(prefs.getString("favoritos", "[]")));
        dados.put("historico", Json.analisar(prefs.getString("historico", "[]")));
        dados.put("downloads", Json.analisar(prefs.getString("downloads", "[]")));
        dados.put("atalhos_inicio", Json.analisar(prefs.getString("atalhos_inicio", "[]")));
        if (completa) dados.put("senhas", cofre.exportar());
        return dados;
    }
    private String copiaPendenteTexto;
    private void exportarCopia(char[] senha) {
        try {
            String texto = Json.gerar(montarDadosCopia(senha != null));
            copiaPendenteTexto = senha != null ? CriptografiaCopia.proteger(texto, senha) : texto;
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.setType("application/json");
            i.putExtra(Intent.EXTRA_TITLE, CopiaSeguranca.NOME_ARQUIVO);
            startActivityForResult(i, REQ_EXPORTAR);
        } catch (Exception e) {
            Toast.makeText(this, "Não deu para preparar a cópia.", Toast.LENGTH_LONG).show();
        }
    }
    private void importarCopia(Uri uri) {
        new Thread(() -> {
            try {
                InputStream in = getContentResolver().openInputStream(uri);
                ByteArrayOutputStream saida = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192]; int lidos;
                while ((lidos = in.read(buffer)) > 0) saida.write(buffer, 0, lidos);
                in.close();
                String texto = saida.toString("UTF-8");
                if (CriptografiaCopia.ehProtegido(texto)) {
                    uiSeguro(() -> pedirSenhaImportacao(texto));
                } else {
                    uiSeguro(() -> confirmarImportacao(texto));
                }
            } catch (Exception e) {
                uiSeguro(() -> Toast.makeText(this, "Não consegui ler esse arquivo de cópia.", Toast.LENGTH_LONG).show());
            }
        }).start();
    }
    private void pedirSenhaImportacao(String textoProtegido) {
        EditText campo = new EditText(this);
        campo.setHint("Senha da cópia");
        campo.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new AlertDialog.Builder(this).setTitle("Cópia protegida por senha")
                .setView(campo)
                .setPositiveButton("Abrir", (d, w) -> {
                    try {
                        String texto = CriptografiaCopia.abrir(textoProtegido, campo.getText().toString().toCharArray());
                        confirmarImportacao(texto);
                    } catch (Exception e) {
                        Toast.makeText(this, "Senha errada ou arquivo danificado.", Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Cancelar", null).show();
    }
    private void confirmarImportacao(String texto) {
        CopiaSeguranca.Resultado resultado = CopiaSeguranca.validar(texto);
        if (resultado.erro != null) {
            Toast.makeText(this, resultado.erro, Toast.LENGTH_LONG).show(); return;
        }
        new AlertDialog.Builder(this).setTitle("Importar cópia?")
                .setMessage(CopiaSeguranca.resumir(resultado.dados)
                        + "\n\n\"Substituir tudo\" troca o que está aqui pelo da cópia. \"Juntar\" mistura os dois, sem apagar o atual.")
                .setPositiveButton("Substituir tudo", (d, w) -> aplicarImportacao(resultado.dados, true))
                .setNeutralButton("Juntar com o atual", (d, w) -> aplicarImportacao(resultado.dados, false))
                .setNegativeButton("Cancelar", null).show();
    }
    private void aplicarImportacao(Map<String, Object> dados, boolean substituir) {
        Map<String, Object> ajustes = CopiaSeguranca.filtrarAjustes(Json.objeto(dados.get("ajustes")));
        SharedPreferences.Editor editor = prefs.edit();
        if (ajustes != null) for (Map.Entry<String, Object> e : ajustes.entrySet()) {
            // Tipo errado no arquivo não entra: senão o navegador tropeça
            // em toda abertura ao ler a configuração.
            Object atual = prefs.getAll().get(e.getKey());
            if (atual != null && !atual.getClass().equals(e.getValue().getClass())
                    && !(atual instanceof Number && e.getValue() instanceof Number))
                continue;
            if (e.getValue() instanceof Boolean) editor.putBoolean(e.getKey(), (Boolean) e.getValue());
            else if (e.getValue() instanceof Number) editor.putInt(e.getKey(), ((Number) e.getValue()).intValue());
            else editor.putString(e.getKey(), String.valueOf(e.getValue()));
        }
        String[] listas = {"favoritos", "historico", "downloads", "atalhos_inicio"};
        for (String chave : listas) {
            List<Object> importada = Json.lista(dados.get(chave));
            if (importada == null) continue;
            if (substituir) editor.putString(chave, Json.gerar(importada));
            else {
                List<Object> atual = Json.lista(Json.analisar(prefs.getString(chave, "[]")));
                editor.putString(chave, Json.gerar(CopiaSeguranca.mesclarPorUrl(atual, importada, 300)));
            }
        }
        editor.apply();
        List<Object> senhas = Json.lista(dados.get("senhas"));
        if (senhas != null) cofre.importar(senhas, substituir);
        aplicarTema(); aplicarModoEscuroMotor(); aplicarCookiesMotor();
        if (abaAtual != null && abaAtual.mostrandoInicio) construirInicio();
        Toast.makeText(this, "✅ Cópia importada.", Toast.LENGTH_LONG).show();
    }

    // ---------- avisos dos sites, permissões e mídia ----------
    private GeckoSession.PromptDelegate criarPromptDelegate(final Aba aba) {
        return new GeckoSession.PromptDelegate() {
            @Override
            public GeckoResult<PromptResponse> onAlertPrompt(GeckoSession s, AlertPrompt prompt) {
                GeckoResult<PromptResponse> r = new GeckoResult<>();
                uiSeguro(() -> new AlertDialog.Builder(MainActivity.this)
                        .setTitle(aba.titulo).setMessage(prompt.message)
                        .setPositiveButton("OK", (d, w) -> completarSeguro(r, prompt.dismiss()))
                        .setOnCancelListener(d -> completarSeguro(r, prompt.dismiss())).show());
                return r;
            }
            @Override
            public GeckoResult<PromptResponse> onButtonPrompt(GeckoSession s, ButtonPrompt prompt) {
                GeckoResult<PromptResponse> r = new GeckoResult<>();
                uiSeguro(() -> new AlertDialog.Builder(MainActivity.this)
                        .setTitle(prompt.title).setMessage(prompt.message)
                        .setPositiveButton("Sim", (d, w) -> completarSeguro(r, prompt.confirm(ButtonPrompt.Type.POSITIVE)))
                        .setNegativeButton("Não", (d, w) -> completarSeguro(r, prompt.confirm(ButtonPrompt.Type.NEGATIVE)))
                        .setOnCancelListener(d -> completarSeguro(r, prompt.dismiss())).show());
                return r;
            }
            @Override
            public GeckoResult<PromptResponse> onTextPrompt(GeckoSession s, TextPrompt prompt) {
                GeckoResult<PromptResponse> r = new GeckoResult<>();
                uiSeguro(() -> {
                    EditText campo = new EditText(MainActivity.this);
                    campo.setText(prompt.defaultValue);
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle(prompt.title).setMessage(prompt.message).setView(campo)
                            .setPositiveButton("OK", (d, w) -> completarSeguro(r, prompt.confirm(campo.getText().toString())))
                            .setNegativeButton("Cancelar", (d, w) -> completarSeguro(r, prompt.dismiss()))
                            .setOnCancelListener(d -> completarSeguro(r, prompt.dismiss())).show();
                });
                return r;
            }
            @Override
            public GeckoResult<PromptResponse> onAuthPrompt(GeckoSession s, AuthPrompt prompt) {
                GeckoResult<PromptResponse> r = new GeckoResult<>();
                if (ProtecaoGolpes.analisar(aba.url).suspeito()) {
                    uiSeguro(() -> new AlertDialog.Builder(MainActivity.this)
                            .setTitle("⚠️ Não digite sua senha aqui")
                            .setMessage("O site " + ProtecaoGolpes.dominioPrincipal(aba.url) + " é suspeito de phishing: página falsa de login feita para roubar sua conta. Se você digitar senha, código ou cartão aqui, o golpista fica com tudo.")
                            .setPositiveButton("🛡️ Voltar com segurança", (d, w) -> completarSeguro(r, prompt.dismiss()))
                            .setNegativeButton("Continuar mesmo assim", (d, w) -> pedirCredenciaisAuth(prompt, r))
                            .setCancelable(false).show());
                    return r;
                }
                pedirCredenciaisAuth(prompt, r);
                return r;
            }
            @Override
            public GeckoResult<PromptResponse> onChoicePrompt(GeckoSession s, ChoicePrompt prompt) {
                GeckoResult<PromptResponse> r = new GeckoResult<>();
                if (prompt.choices == null || prompt.choices.length == 0) {
                    completarSeguro(r, prompt.dismiss()); return r;
                }
                uiSeguro(() -> {
                    String[] rotulos = new String[prompt.choices.length];
                    for (int i = 0; i < rotulos.length; i++)
                        rotulos[i] = prompt.choices[i] != null
                                && prompt.choices[i].label != null
                                ? prompt.choices[i].label : "";
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle(prompt.title)
                            .setItems(rotulos, (d, qual) -> completarSeguro(r, prompt.confirm(prompt.choices[qual].id)))
                            .setOnCancelListener(d -> completarSeguro(r, prompt.dismiss())).show();
                });
                return r;
            }
            @Override
            public GeckoResult<PromptResponse> onFilePrompt(GeckoSession s, FilePrompt prompt) {
                resultadoArquivo = new GeckoResult<>();
                promptArquivo = prompt;
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType(prompt.mimeTypes != null && prompt.mimeTypes.length == 1 ? prompt.mimeTypes[0] : "*/*");
                if (prompt.type == FilePrompt.Type.MULTIPLE) i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                try {
                    startActivityForResult(i, REQ_ARQUIVO);
                } catch (Throwable erro) {
                    completarSeguro(resultadoArquivo, prompt.dismiss());
                }
                return resultadoArquivo;
            }
            @Override
            public GeckoResult<PromptResponse> onPopupPrompt(GeckoSession s, PopupPrompt prompt) {
                // Janelas de login/pagamento abrem em aba nova, sem bloquear.
                return GeckoResult.fromValue(prompt.confirm(AllowOrDeny.ALLOW));
            }
            @Override
            public GeckoResult<PromptResponse> onRedirectPrompt(GeckoSession s, RedirectPrompt prompt) {
                return GeckoResult.fromValue(prompt.confirm(AllowOrDeny.ALLOW));
            }
            @Override
            public GeckoResult<PromptResponse> onBeforeUnloadPrompt(GeckoSession s, BeforeUnloadPrompt prompt) {
                return GeckoResult.fromValue(prompt.confirm(AllowOrDeny.ALLOW));
            }
            @Override
            public GeckoResult<PromptResponse> onRepostConfirmPrompt(GeckoSession s, RepostConfirmPrompt prompt) {
                GeckoResult<PromptResponse> r = new GeckoResult<>();
                uiSeguro(() -> new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Enviar de novo?")
                        .setMessage("Esta página quer enviar as informações outra vez.")
                        .setPositiveButton("Enviar", (d, w) -> completarSeguro(r, prompt.confirm(AllowOrDeny.ALLOW)))
                        .setNegativeButton("Não", (d, w) -> completarSeguro(r, prompt.confirm(AllowOrDeny.DENY)))
                        .setOnCancelListener(d -> completarSeguro(r, prompt.dismiss()))
                        .show());
                return r;
            }
            @Override
            public GeckoResult<PromptResponse> onLoginSave(GeckoSession s,
                    AutocompleteRequest<Autocomplete.LoginSaveOption> pedido) {
                GeckoResult<PromptResponse> r = new GeckoResult<>();
                if (aba.anonima || pedido.options == null || pedido.options.length == 0
                        || pedido.options[0] == null || pedido.options[0].value == null) {
                    completarSeguro(r, pedido.dismiss()); return r;
                }
                Autocomplete.LoginEntry entrada = pedido.options[0].value;
                String site = Privacidade.dominioDe(entrada.origin);
                if (prefs.getBoolean("senhas_nunca_" + site, false)) { completarSeguro(r, pedido.dismiss()); return r; }
                uiSeguro(() -> new AlertDialog.Builder(MainActivity.this)
                        .setTitle("🔑 Guardar senha?")
                        .setMessage("Guardar o login de " + site + " (" + entrada.username
                                + ") neste aparelho, protegido? Da próxima vez, o navegador preenche para você.")
                        .setPositiveButton("Guardar", (d, w) -> {
                            cofre.guardar(site, entrada.username, entrada.password);
                            completarSeguro(r, pedido.confirm(pedido.options[0]));
                        })
                        .setNeutralButton("Agora não", (d, w) -> completarSeguro(r, pedido.dismiss()))
                        .setNegativeButton("Nunca neste site", (d, w) -> {
                            prefs.edit().putBoolean("senhas_nunca_" + site, true).apply();
                            completarSeguro(r, pedido.dismiss());
                        })
                        .setOnCancelListener(d -> completarSeguro(r, pedido.dismiss())).show());
                return r;
            }
            @Override
            public GeckoResult<PromptResponse> onLoginSelect(GeckoSession s,
                    AutocompleteRequest<Autocomplete.LoginSelectOption> pedido) {
                GeckoResult<PromptResponse> r = new GeckoResult<>();
                if (aba.anonima || pedido.options == null || pedido.options.length == 0) {
                    completarSeguro(r, pedido.dismiss()); return r;
                }
                uiSeguro(() -> {
                    String[] rotulos = new String[pedido.options.length];
                    for (int i = 0; i < rotulos.length; i++)
                        rotulos[i] = pedido.options[i] != null
                                && pedido.options[i].value != null
                                && pedido.options[i].value.username != null
                                ? pedido.options[i].value.username : "login guardado";
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("🔑 Entrar com qual login?")
                            .setItems(rotulos, (d, qual) -> completarSeguro(r, pedido.confirm(pedido.options[qual])))
                            .setOnCancelListener(d -> completarSeguro(r, pedido.dismiss())).show();
                });
                return r;
            }
        };
    }
    private void pedirCredenciaisAuth(
            GeckoSession.PromptDelegate.AuthPrompt prompt,
            GeckoResult<GeckoSession.PromptDelegate.PromptResponse> r) {
        uiSeguro(() -> {
            LinearLayout caixa = new LinearLayout(this);
            caixa.setOrientation(LinearLayout.VERTICAL);
            caixa.setPadding(dp(20), dp(8), dp(20), 0);
            EditText usuario = new EditText(this); usuario.setHint("Usuário");
            EditText senha = new EditText(this); senha.setHint("Senha");
            senha.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            caixa.addView(usuario); caixa.addView(senha);
            new AlertDialog.Builder(this)
                    .setTitle("Entrar no site").setMessage(prompt.message).setView(caixa)
                    .setPositiveButton("Entrar", (d, w) -> completarSeguro(r, prompt.confirm(
                            usuario.getText().toString(), senha.getText().toString())))
                    .setNegativeButton("Cancelar", (d, w) -> completarSeguro(r, prompt.dismiss()))
                    .setOnCancelListener(d -> completarSeguro(r, prompt.dismiss())).show();
        });
    }
    private GeckoSession.PermissionDelegate criarPermissionDelegate(final Aba aba) {
        return new GeckoSession.PermissionDelegate() {
            @Override
            public void onAndroidPermissionsRequest(GeckoSession s, String[] permissoes, Callback retorno) {
                if (retornoPermissaoAndroid != null) {
                    try { retornoPermissaoAndroid.reject(); }
                    catch (Throwable ignorado) { }
                }
                permissoesPendentes = permissoes;
                retornoPermissaoAndroid = retorno;
                requestPermissions(permissoes, REQ_PERMISSAO_WEB);
            }
            @Override
            public GeckoResult<Integer> onContentPermissionRequest(GeckoSession s, ContentPermission permissao) {
                String site = Privacidade.dominioDe(permissao.uri);
                String oQue;
                switch (permissao.permission) {
                    case PERMISSION_GEOLOCATION: oQue = "sua localização"; break;
                    case PERMISSION_DESKTOP_NOTIFICATION:
                        if (ProtecaoGolpes.analisar(permissao.uri).suspeito()) {
                            uiSeguro(() -> Toast.makeText(MainActivity.this,
                                    "Bloqueei um pedido de avisos de um site suspeito (truque de vírus/prêmio falso).",
                                    Toast.LENGTH_LONG).show());
                            return GeckoResult.fromValue(ContentPermission.VALUE_DENY);
                        }
                        oQue = "enviar avisos para você"; break;
                    case PERMISSION_PERSISTENT_STORAGE: oQue = "guardar dados neste aparelho"; break;
                    case PERMISSION_AUTOPLAY_AUDIBLE: return GeckoResult.fromValue(ContentPermission.VALUE_ALLOW);
                    case PERMISSION_AUTOPLAY_INAUDIBLE: return GeckoResult.fromValue(ContentPermission.VALUE_ALLOW);
                    default: return GeckoResult.fromValue(ContentPermission.VALUE_PROMPT);
                }
                String chavePerm = "permissao_" + site + "_" + permissao.permission;
                String guardada = aba.anonima ? "" : prefs.getString(chavePerm, "");
                if (guardada.equals("sempre"))
                    return GeckoResult.fromValue(ContentPermission.VALUE_ALLOW);
                if (guardada.equals("nunca"))
                    return GeckoResult.fromValue(ContentPermission.VALUE_DENY);
                GeckoResult<Integer> r = new GeckoResult<>();
                uiSeguro(() -> new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Permissão do site")
                        .setMessage("O site " + site + " quer usar " + oQue + ".\n\nVocê escolhe: só desta vez, sempre neste site ou nunca. Se negar, o navegador respeita e não fica pedindo sem parar.")
                        .setPositiveButton("Só desta vez", (d, w) -> completarSeguro(r, ContentPermission.VALUE_ALLOW))
                        .setNeutralButton("Sempre neste site", (d, w) -> {
                            if (!aba.anonima) prefs.edit().putString(chavePerm, "sempre").apply();
                            completarSeguro(r, ContentPermission.VALUE_ALLOW);
                        })
                        .setNegativeButton("Nunca", (d, w) -> {
                            if (!aba.anonima) prefs.edit().putString(chavePerm, "nunca").apply();
                            completarSeguro(r, ContentPermission.VALUE_DENY);
                        })
                        .setOnCancelListener(d -> completarSeguro(r, ContentPermission.VALUE_DENY)).show());
                return r;
            }
            @Override
            public void onMediaPermissionRequest(GeckoSession s, String uri,
                    MediaSource[] video, MediaSource[] audio, MediaCallback retorno) {
                String site = Privacidade.dominioDe(uri);
                boolean camera = video != null && video.length > 0;
                boolean microfone = audio != null && audio.length > 0;
                String oQue = camera && microfone ? "a câmera e o microfone"
                        : camera ? "a câmera" : "o microfone";
                String chaveMidia = "permissao_" + site + "_midia_"
                        + (camera ? "camera" : "") + (microfone ? "microfone" : "");
                String guardadaMidia = aba.anonima ? "" : prefs.getString(chaveMidia, "");
                if (guardadaMidia.equals("sempre")) {
                    concederMidia(site, video, audio, retorno, camera, microfone);
                    return;
                }
                // Nunca recusar em silêncio: se estava bloqueado como
                // "nunca", o site (ex.: verificação facial do Instagram)
                // ficava carregando para sempre sem explicar nada.
                // Agora avisa em português e deixa a pessoa permitir.
                boolean estavaBloqueado = guardadaMidia.equals("nunca");
                uiSeguro(() -> new AlertDialog.Builder(MainActivity.this)
                        .setTitle(estavaBloqueado ? "📷 Câmera bloqueada neste site"
                                : "Permissão do site")
                        .setMessage(estavaBloqueado
                                ? "O site " + site + " quer usar " + oQue
                                        + ", mas estava bloqueado aqui no navegador. "
                                        + "Sem liberar, a verificação fica carregando "
                                        + "sem ir para frente.\n\nQuer permitir agora?"
                                : "O site " + site + " quer usar " + oQue
                                        + ", por exemplo para verificação facial, "
                                        + "chamada de vídeo ou gravar áudio.\n\n"
                                        + "Você escolhe: só desta vez, sempre neste "
                                        + "site ou nunca.")
                        .setPositiveButton(estavaBloqueado ? "Permitir agora" : "Só desta vez",
                                (d, w) -> {
                                    if (estavaBloqueado && !aba.anonima)
                                        prefs.edit().remove(chaveMidia).apply();
                                    concederMidia(site, video, audio, retorno,
                                            camera, microfone);
                                })
                        .setNeutralButton("Sempre neste site", (d, w) -> {
                            if (!aba.anonima) prefs.edit().putString(chaveMidia, "sempre").apply();
                            concederMidia(site, video, audio, retorno, camera, microfone);
                        })
                        .setNegativeButton(estavaBloqueado ? "Continuar bloqueado" : "Nunca",
                                (d, w) -> {
                                    if (!aba.anonima) prefs.edit().putString(chaveMidia, "nunca").apply();
                                    retorno.reject();
                                    Toast.makeText(MainActivity.this,
                                            "Sem a câmera, a verificação do site não continua. "
                                                    + "É só pedir de novo na página para permitir.",
                                            Toast.LENGTH_LONG).show();
                                })
                        .setOnCancelListener(d -> retorno.reject()).show());
            }
        };
    }
    /**
     * Libera câmera/microfone para o site do jeito certo: primeiro a
     * permissão do Android (com explicação em português se negar e
     * botão de tentar de novo), só depois entrega a câmera ao site.
     * Câmera da frente primeiro: verificação facial e chamada de
     * vídeo esperam a câmera de selfie, não a traseira.
     */
    private void concederMidia(String site,
            GeckoSession.PermissionDelegate.MediaSource[] video,
            GeckoSession.PermissionDelegate.MediaSource[] audio,
            GeckoSession.PermissionDelegate.MediaCallback retorno,
            boolean camera, boolean microfone) {
        List<String> faltando = new ArrayList<>();
        if (camera && checkSelfPermission(Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED)
            faltando.add(Manifest.permission.CAMERA);
        if (microfone && checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED)
            faltando.add(Manifest.permission.RECORD_AUDIO);
        Runnable entregar = () -> {
            try {
                retorno.grant(camera ? cameraDaFrente(video) : null,
                        microfone ? audio[0] : null);
                Toast.makeText(this, "📷 Câmera liberada para " + site
                        + ". Se a página ficar carregando, toque em tentar "
                        + "de novo nela.", Toast.LENGTH_LONG).show();
            } catch (Throwable erro) {
                RegistroErro.gravar(this, erro);
                mostrarErroCamera(site, () -> concederMidia(site, video, audio,
                        retorno, camera, microfone), retorno);
            }
        };
        if (faltando.isEmpty()) { entregar.run(); return; }
        midiaAposPermissaoOk = entregar;
        midiaAposPermissaoNegado = () -> mostrarErroCamera(site,
                () -> concederMidia(site, video, audio, retorno, camera, microfone),
                retorno);
        requestPermissions(faltando.toArray(new String[0]), REQ_CAMERA_SITE);
    }
    private GeckoSession.PermissionDelegate.MediaSource cameraDaFrente(
            GeckoSession.PermissionDelegate.MediaSource[] video) {
        GeckoSession.PermissionDelegate.MediaSource primeiraCamera = null;
        for (GeckoSession.PermissionDelegate.MediaSource fonte : video) {
            if (fonte.source != GeckoSession.PermissionDelegate.MediaSource.SOURCE_CAMERA)
                continue;
            if (primeiraCamera == null) primeiraCamera = fonte;
            String nome = fonte.name != null ? fonte.name.toLowerCase() : "";
            if (nome.contains("front") || nome.contains("frente")
                    || nome.contains("selfie") || nome.contains("user"))
                return fonte;
        }
        return primeiraCamera != null ? primeiraCamera : video[0];
    }
    /** Nada de carregamento infinito calado quando a câmera não abre. */
    private void mostrarErroCamera(String site, Runnable tentarDeNovo,
            GeckoSession.PermissionDelegate.MediaCallback retorno) {
        uiSeguro(() -> new AlertDialog.Builder(this)
                .setTitle("📷 Não deu para abrir a câmera")
                .setMessage("O site " + site + " pediu a câmera, mas o Android "
                        + "não liberou ou a câmera não abriu. Sem ela, a "
                        + "verificação não continua.\n\nToque em Tentar de novo "
                        + "e permita a câmera quando o Android perguntar.")
                .setPositiveButton("Tentar de novo", (d, w) -> tentarDeNovo.run())
                .setNegativeButton("Agora não", (d, w) -> {
                    try { retorno.reject(); } catch (Throwable ignorado) { }
                })
                .setOnCancelListener(d -> {
                    try { retorno.reject(); } catch (Throwable ignorado) { }
                }).show());
    }
    private MediaSession.Delegate criarMediaDelegate(final Aba aba) {
        return new MediaSession.Delegate() {
            @Override public void onActivated(GeckoSession s, MediaSession sessao) {
                abaMidia = aba; sessaoMidia = sessao; aba.temVideo = true;
                if (aba == abaAtual) btnDublar.setVisibility(View.VISIBLE);
            }
            @Override public void onDeactivated(GeckoSession s, MediaSession sessao) {
                if (sessaoMidia == sessao) { sessaoMidia = null; midiaTocando = false; pararServicoMidia(); }
            }
            @Override public void onMetadata(GeckoSession s, MediaSession sessao, MediaSession.Metadata dados) {
                if (dados.title != null && !dados.title.isEmpty()) midiaTitulo = dados.title;
                midiaSite = Privacidade.dominioDe(aba.url);
                if (aba.anonima) midiaTitulo = "Reproduzindo em aba anônima";
                atualizarServicoMidia();
            }
            @Override public void onPlay(GeckoSession s, MediaSession sessao) {
                abaMidia = aba; sessaoMidia = sessao; midiaTocando = true; aba.temVideo = true;
                if (aba == abaAtual) btnDublar.setVisibility(View.VISIBLE);
                atualizarServicoMidia();
                dublagemVideoTocando(true);
            }
            @Override public void onPause(GeckoSession s, MediaSession sessao) {
                midiaTocando = false; atualizarServicoMidia();
                dublagemVideoTocando(false);
            }
            @Override public void onStop(GeckoSession s, MediaSession sessao) {
                midiaTocando = false; pararServicoMidia();
                dublagemVideoTocando(false);
            }
        };
    }
    private void atualizarServicoMidia() {
        if (!prefs.getBoolean("reproducao_segundo_plano", true)) return;
        Intent i = new Intent(this, ServicoMidia.class);
        i.setAction(ServicoMidia.ACAO_ATUALIZAR);
        i.putExtra(ServicoMidia.EXTRA_TITULO, midiaTitulo.isEmpty() ? "Vídeo ou áudio" : midiaTitulo);
        i.putExtra(ServicoMidia.EXTRA_SITE, midiaSite);
        i.putExtra(ServicoMidia.EXTRA_TOCANDO, midiaTocando);
        i.putExtra(ServicoMidia.EXTRA_ANONIMA, abaMidia != null && abaMidia.anonima);
        try {
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
            servicoMidiaLigado = true;
        } catch (Exception ignored) {}
    }
    private void pararServicoMidia() {
        try { stopService(new Intent(this, ServicoMidia.class)); } catch (Exception ignored) {}
        servicoMidiaLigado = false;
    }
    private void executarComandoMidia(String comando) {
        if (sessaoMidia == null) return;
        if (comando.startsWith("buscar:")) {
            try { sessaoMidia.seekTo(Long.parseLong(comando.substring(7)) / 1000.0, false); }
            catch (Exception ignored) {}
            return;
        }
        switch (comando) {
            case "play": sessaoMidia.play(); break;
            case "pause": sessaoMidia.pause(); break;
            case "avancar": sessaoMidia.seekForward(); break;
            case "voltar": sessaoMidia.seekBackward(); break;
            case "proximo": sessaoMidia.nextTrack(); break;
            case "anterior": sessaoMidia.previousTrack(); break;
            case "fechar": sessaoMidia.pause(); pararServicoMidia(); break;
            case "abrir":
                if (abaMidia != null) selecionarAba(abaMidia);
                break;
        }
    }
    /**
     * Menu de segurar o dedo, como em qualquer navegador: link, imagem,
     * vídeo/áudio e página, em português simples. Funciona nas páginas
     * normais e dentro dos mini aplicativos (toda sessão tem o mesmo
     * delegate). Selecionar/copiar/colar texto é do delegate de seleção
     * ligado em novaSessao().
     */
    private void mostrarMenuContexto(Aba aba, GeckoSession.ContentDelegate.ContextElement elemento) {
        List<String> opcoes = new ArrayList<>();
        boolean imagem = elemento.type == GeckoSession.ContentDelegate.ContextElement.TYPE_IMAGE;
        boolean midia = elemento.type == GeckoSession.ContentDelegate.ContextElement.TYPE_VIDEO
                || elemento.type == GeckoSession.ContentDelegate.ContextElement.TYPE_AUDIO;
        if (elemento.linkUri != null) {
            opcoes.add("Abrir link");
            opcoes.add("Abrir link em nova aba");
            opcoes.add("Abrir link em aba anônima");
            opcoes.add("Copiar endereço do link");
            if (elemento.linkText != null && !elemento.linkText.trim().isEmpty())
                opcoes.add("Copiar texto do link");
            opcoes.add("Compartilhar link");
            opcoes.add("Baixar link");
        }
        if (elemento.srcUri != null && imagem) {
            opcoes.add("Abrir imagem");
            opcoes.add("Abrir imagem em nova aba");
            opcoes.add("Baixar imagem");
            opcoes.add("Copiar endereço da imagem");
            opcoes.add("Compartilhar imagem");
        } else if (elemento.srcUri != null && midia) {
            opcoes.add("Abrir em nova aba");
            opcoes.add("Baixar arquivo");
            opcoes.add("Copiar endereço do arquivo");
            opcoes.add("Compartilhar arquivo");
        } else if (elemento.srcUri != null) {
            opcoes.add("Baixar arquivo");
            opcoes.add("Copiar endereço do arquivo");
        }
        if (opcoes.isEmpty()) {
            // Segurar numa parte comum da página também dá opções,
            // nunca fica sem nada.
            opcoes.add("Copiar endereço desta página");
            opcoes.add("Compartilhar esta página");
            opcoes.add("Recarregar a página");
        }
        String titulo = elemento.linkText != null && !elemento.linkText.trim().isEmpty()
                ? elemento.linkText
                : (elemento.altText != null && !elemento.altText.trim().isEmpty()
                        ? elemento.altText : aba.titulo);
        new AlertDialog.Builder(this).setTitle(textoCurto(titulo, 80))
                .setItems(opcoes.toArray(new String[0]), (d, qual) -> {
                    String escolha = opcoes.get(qual);
                    switch (escolha) {
                        case "Abrir link":
                            carregarNaAba(aba, elemento.linkUri);
                            break;
                        case "Abrir link em nova aba":
                            abrirLinkNovaAba(aba, elemento, false);
                            break;
                        case "Abrir link em aba anônima":
                            abrirLinkNovaAba(aba, elemento, true);
                            break;
                        case "Copiar endereço do link":
                            copiarTexto("link", elemento.linkUri, "Endereço copiado.");
                            break;
                        case "Copiar texto do link":
                            copiarTexto("texto", elemento.linkText, "Texto copiado.");
                            break;
                        case "Compartilhar link":
                            compartilharTexto(elemento.linkText, elemento.linkUri);
                            break;
                        case "Baixar link":
                            iniciarDownload(elemento.linkUri,
                                    nomeArquivoDownload(elemento.linkUri, null), false, null);
                            break;
                        case "Abrir imagem":
                            carregarNaAba(aba, elemento.srcUri);
                            break;
                        case "Abrir imagem em nova aba":
                        case "Abrir em nova aba":
                            fecharPainelLateral();
                            novaAba(elemento.srcUri, true, aba.anonima);
                            break;
                        case "Baixar imagem":
                        case "Baixar arquivo":
                            iniciarDownload(elemento.srcUri,
                                    nomeArquivoDownload(elemento.srcUri, null), false, null);
                            break;
                        case "Copiar endereço da imagem":
                        case "Copiar endereço do arquivo":
                            copiarTexto("endereço", elemento.srcUri, "Endereço copiado.");
                            break;
                        case "Compartilhar imagem":
                        case "Compartilhar arquivo":
                            compartilharTexto(titulo, elemento.srcUri);
                            break;
                        case "Copiar endereço desta página":
                            copiarTexto("endereço", aba.url, "Endereço copiado.");
                            break;
                        case "Compartilhar esta página":
                            compartilharTexto(aba.titulo, aba.url);
                            break;
                        case "Recarregar a página":
                            try { aba.sessao.reload(); } catch (Throwable ignorado) { }
                            break;
                    }
                }).show();
    }
    private void abrirLinkNovaAba(Aba aba, GeckoSession.ContentDelegate.ContextElement elemento,
                                  boolean anonima) {
        String avisoLink = ProtecaoGolpes.avisoLinkEnganoso(elemento.linkText, elemento.linkUri);
        if (avisoLink != null) {
            new AlertDialog.Builder(this).setTitle("⚠️ Link enganoso")
                    .setMessage(avisoLink)
                    .setPositiveButton("🛡️ Voltar com segurança", null)
                    .setNegativeButton("Abrir mesmo assim", (d2, w2) -> {
                        fecharPainelLateral();
                        novaAba(elemento.linkUri, true, anonima || aba.anonima);
                    })
                    .show();
        } else {
            fecharPainelLateral();
            novaAba(elemento.linkUri, true, anonima || aba.anonima);
        }
    }
    private void copiarTexto(String rotulo, String texto, String aviso) {
        if (texto == null) return;
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText(rotulo, texto));
        Toast.makeText(this, aviso, Toast.LENGTH_SHORT).show();
    }
    private void compartilharTexto(String titulo, String endereco) {
        if (endereco == null) return;
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        if (titulo != null && !titulo.trim().isEmpty()) {
            i.putExtra(Intent.EXTRA_SUBJECT, titulo);
            i.putExtra(Intent.EXTRA_TEXT, titulo + "\n" + endereco);
        } else {
            i.putExtra(Intent.EXTRA_TEXT, endereco);
        }
        try { startActivity(Intent.createChooser(i, "Compartilhar")); }
        catch (Exception e) {
            Toast.makeText(this, "Nenhum aplicativo para compartilhar.", Toast.LENGTH_SHORT).show();
        }
    }
    private void abrirLinkExterno(String url) {
        new AlertDialog.Builder(this).setTitle("Abrir outro aplicativo?")
                .setMessage("Este link quer abrir outro aplicativo do telefone:\n" + ProtecaoGolpes.enderecoCurto(url))
                .setPositiveButton("Abrir", (d, w) -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                    } catch (Exception e) {
                        Toast.makeText(this, "Não há aplicativo neste telefone para abrir esse link.", Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Não abrir", null).show();
    }
    /** Texto cortado para diálogo: nunca ocupa a tela toda. */
    private String textoCurto(String texto, int maximo) {
        if (texto == null) return "";
        String limpo = texto.trim();
        return limpo.length() > maximo
                ? limpo.substring(0, maximo) + "…" : limpo;
    }
    private String escaparHtml(String texto) {
        return texto.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    // ---------- dublagem em português ----------
    private android.speech.tts.TextToSpeech tts;
    private boolean ttsPronto = false;
    private boolean dublagemLigada = false;
    private WebExtension.Port portaDublagem;
    private final Map<String, String> cacheTraducoes = new LinkedHashMap<>();
    private String ultimaFalaDublada = "";
    private org.vosk.Model modeloVosk;
    private org.vosk.Recognizer reconhecedorVosk;
    private String idiomaReconhecimento = "en";

    private WebExtension.MessageDelegate delegadoDublagem() {
        return new WebExtension.MessageDelegate() {
            @Override
            public GeckoResult<Object> onMessage(String aplicativo, Object mensagem,
                    WebExtension.MessageSender remetente) {
                if (mensagem instanceof JSONObject) tratarMensagemDublagem((JSONObject) mensagem);
                return GeckoResult.fromValue(null);
            }
            @Override
            public void onConnect(WebExtension.Port porta) {
                portaDublagem = porta;
                porta.setDelegate(new WebExtension.PortDelegate() {
                    @Override public void onPortMessage(Object mensagem, WebExtension.Port p) {
                        if (mensagem instanceof JSONObject) tratarMensagemDublagem((JSONObject) mensagem);
                    }
                    @Override public void onDisconnect(WebExtension.Port p) {
                        if (portaDublagem == p) portaDublagem = null;
                    }
                });
                enviarComandoDublagem();
            }
        };
    }
    private void tratarMensagemDublagem(JSONObject msg) {
        String tipo = msg.optString("tipo");
        uiSeguro(() -> {
            if (tipo.equals("video")) {
                if (abaAtual != null) {
                    abaAtual.temVideo = msg.optBoolean("temVideo");
                    btnDublar.setVisibility(abaAtual.temVideo ? View.VISIBLE : View.GONE);
                }
            } else if (tipo.equals("fala")) {
                if (dublagemLigada) dublarFala(msg.optString("texto"), msg.optString("idioma", "en"));
            } else if (tipo.equals("audio")) {
                if (dublagemLigada) reconhecerAudio(msg.optString("pcm"));
            } else if (tipo.equals("semLegenda")) {
                if (dublagemLigada) oferecerReconhecimentoVoz();
            } else if (tipo.equals("audioProtegido")) {
                if (dublagemLigada) Toast.makeText(this,
                        "Este site protege o som do vídeo, então não dá para ouvir e dublar aqui. Se o vídeo tiver legenda, ative a legenda do site que a dublagem usa ela.",
                        Toast.LENGTH_LONG).show();
            } else if (tipo.equals("pausou")) {
                if (tts != null) tts.stop();
            }
        });
    }
    private void enviarComandoDublagem() {
        if (portaDublagem == null) return;
        try {
            JSONObject cmd = new JSONObject();
            cmd.put("comando", !dublagemLigada ? "desligar"
                    : dublagemPausadaPortugues ? "pausarPortugues" : "ligar");
            cmd.put("volumeOriginal", prefs.getInt("dublagem_volume_original", 15) / 100.0);
            cmd.put("reconhecerAudio", dublagemLigada && modeloVosk != null);
            portaDublagem.postMessage(cmd);
        } catch (Exception ignored) {}
    }
    private void dublagemVideoTocando(boolean tocando) {
        if (!tocando && tts != null && dublagemLigada) tts.stop();
    }
    private void garantirTts() {
        if (tts != null) return;
        tts = new android.speech.tts.TextToSpeech(this, estado -> {
            if (estado == android.speech.tts.TextToSpeech.SUCCESS) {
                ttsPronto = true;
                aplicarVozDublagem();
            }
        });
    }
    private List<android.speech.tts.Voice> vozesPortugues() {
        List<android.speech.tts.Voice> r = new ArrayList<>();
        if (tts == null) return r;
        try {
            for (android.speech.tts.Voice v : tts.getVoices())
                if (v.getLocale() != null && "pt".equals(v.getLocale().getLanguage())) r.add(v);
        } catch (Exception ignored) {}
        r.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        return r;
    }
    private void aplicarVozDublagem() {
        if (tts == null || !ttsPronto) return;
        String escolhida = prefs.getString("dublagem_voz", "");
        boolean aplicada = false;
        for (android.speech.tts.Voice v : vozesPortugues())
            if (v.getName().equals(escolhida)) { tts.setVoice(v); aplicada = true; break; }
        if (!aplicada) tts.setLanguage(new java.util.Locale("pt", "BR"));
        tts.setSpeechRate(prefs.getInt("dublagem_velocidade", 100) / 100f);
    }
    private void falarDublagem(String texto) {
        garantirTts();
        if (tts == null) return;
        aplicarVozDublagem();
        tts.speak(texto, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "dublagem");
        if (prefs.getBoolean("dublagem_legenda_tela", true)) {
            legendaDublagem.setText(texto);
            legendaDublagem.setVisibility(View.VISIBLE);
        }
    }
    private boolean dublagemPausadaPortugues = false;
    private void dublarFala(String texto, String idioma) {
        String limpo = Dublagem.limparFala(texto);
        if (limpo.isEmpty() || limpo.equals(ultimaFalaDublada)) return;
        ultimaFalaDublada = limpo;
        // Vídeo já em português: dublagem em pausa, sem falar por cima,
        // sem abaixar o som original e sem legenda traduzida.
        if (Dublagem.decidir(idioma, limpo) == Dublagem.PAUSAR_JA_PORTUGUES) {
            if (!dublagemPausadaPortugues) {
                dublagemPausadaPortugues = true;
                if (tts != null) tts.stop();
                legendaDublagem.setVisibility(View.GONE);
                enviarComandoDublagem();
                Toast.makeText(this, "Vídeo já em português, dublagem em pausa",
                        Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (dublagemPausadaPortugues) {
            // O idioma mudou no meio do vídeo: volta a dublar.
            dublagemPausadaPortugues = false;
            enviarComandoDublagem();
        }
        String chave = idioma + "|" + limpo;
        String guardada = cacheTraducoes.get(chave);
        if (guardada != null) { falarDublagem(guardada); return; }
        if (!prefs.getBoolean("dublagem_traducao_consentida", false)) return;
        new Thread(() -> {
            String traduzida = traduzirTexto(limpo, idioma);
            if (traduzida != null && !traduzida.isEmpty()) {
                cacheTraducoes.put(chave, traduzida);
                uiSeguro(() -> { if (dublagemLigada) falarDublagem(traduzida); });
            }
        }).start();
    }
    /** Tradução gratuita: só o texto da legenda vai, com consentimento (LGPD). */
    private String traduzirTexto(String texto, String idioma) {
        try {
            String par = Dublagem.parIdiomas(idioma);
            String url = "https://api.mymemory.translated.net/get?q="
                    + URLEncoder.encode(texto, "UTF-8") + "&langpair=" + par;
            java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            c.setConnectTimeout(8000); c.setReadTimeout(8000);
            InputStream in = c.getInputStream();
            ByteArrayOutputStream saida = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096]; int lidos;
            while ((lidos = in.read(buffer)) > 0) saida.write(buffer, 0, lidos);
            in.close();
            JSONObject resposta = new JSONObject(saida.toString("UTF-8"));
            JSONObject dados = resposta.optJSONObject("responseData");
            return dados == null ? null : dados.optString("translatedText");
        } catch (Exception e) { return null; }
    }
    private void mostrarDublagem() {
        garantirTts();
        LinearLayout caixa = new LinearLayout(this); caixa.setOrientation(LinearLayout.VERTICAL);
        caixa.setPadding(dp(16), dp(8), dp(16), dp(8));
        caixa.addView(rotulo("Duble vídeos de qualquer site para português: o navegador lê a legenda do vídeo, traduz e fala por cima com voz natural, abaixando o som original. Sem legenda, ele pode reconhecer a fala do próprio vídeo no aparelho, se você aceitar baixar o reconhecedor. A dublagem só liga quando você manda.", 14, 0xFF44506A, false));
        final AlertDialog[] dialogo = new AlertDialog[1];
        caixa.addView(botao(dublagemLigada ? "⏹️ Desligar dublagem" : "🎙️ Ligar dublagem neste vídeo", v -> {
            if (dublagemLigada) desligarDublagem();
            else ligarDublagem();
            if (dialogo[0] != null) dialogo[0].dismiss();
        }));
        caixa.addView(interruptor("Lembrar minha escolha", "dublagem_lembrar", false, null));
        caixa.addView(interruptor("Mostrar legenda traduzida na tela", "dublagem_legenda_tela", true, ligado -> {
            if (!ligado) legendaDublagem.setVisibility(View.GONE);
        }));
        caixa.addView(rotulo("Voz da dublagem (português)", 15, 0xFF17233B, true));
        List<android.speech.tts.Voice> vozes = vozesPortugues();
        if (vozes.isEmpty()) {
            caixa.addView(rotulo("Este aparelho ainda não tem voz em português instalada. Instale em Ajustes do Android → Acessibilidade → Saída de texto para voz → instalar dados de voz em português. Depois volte aqui.", 14, 0xFF8A5A00, false));
            caixa.addView(botao("Abrir ajustes de voz do Android", v -> {
                try { startActivity(new Intent("com.android.settings.TTS_SETTINGS")); }
                catch (Exception e) { Toast.makeText(this, "Abra os Ajustes do Android e procure \"texto para voz\".", Toast.LENGTH_LONG).show(); }
            }));
        } else {
            if (vozes.size() == 1)
                caixa.addView(rotulo("Neste aparelho há só uma voz em português. Para ter voz masculina e feminina, instale mais vozes em Ajustes do Android → Acessibilidade → Saída de texto para voz.", 13, 0xFF44506A, false));
            String escolhida = prefs.getString("dublagem_voz", "");
            for (android.speech.tts.Voice voz : vozes) {
                LinearLayout linha = new LinearLayout(this); linha.setOrientation(LinearLayout.HORIZONTAL);
                linha.setGravity(Gravity.CENTER_VERTICAL);
                Button escolher = botao((voz.getName().equals(escolhida) ? "● " : "○ ")
                        + Dublagem.nomeVozAmigavel(voz.getName()), v -> {
                    prefs.edit().putString("dublagem_voz", voz.getName()).apply();
                    aplicarVozDublagem();
                    Toast.makeText(this, "Voz escolhida.", Toast.LENGTH_SHORT).show();
                });
                linha.addView(escolher, new LinearLayout.LayoutParams(0, -2, 1f));
                linha.addView(botao("▶ Ouvir", v -> {
                    garantirTts();
                    if (tts != null) {
                        tts.setVoice(voz);
                        tts.speak("Olá! Eu sou a voz da dublagem em português do Dinâmico.",
                                android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "amostra");
                    }
                }));
                caixa.addView(linha);
            }
        }
        caixa.addView(rotulo("Velocidade da voz", 15, 0xFF17233B, true));
        android.widget.SeekBar velocidade = new android.widget.SeekBar(this);
        velocidade.setMax(100); velocidade.setProgress(prefs.getInt("dublagem_velocidade", 100) - 50);
        velocidade.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(android.widget.SeekBar s, int p, boolean u) {
                prefs.edit().putInt("dublagem_velocidade", p + 50).apply(); aplicarVozDublagem();
            }
            public void onStartTrackingTouch(android.widget.SeekBar s) {}
            public void onStopTrackingTouch(android.widget.SeekBar s) {}
        });
        caixa.addView(velocidade);
        caixa.addView(rotulo("Som original ao fundo", 15, 0xFF17233B, true));
        android.widget.SeekBar volume = new android.widget.SeekBar(this);
        volume.setMax(60); volume.setProgress(prefs.getInt("dublagem_volume_original", 15));
        volume.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(android.widget.SeekBar s, int p, boolean u) {
                prefs.edit().putInt("dublagem_volume_original", p).apply(); enviarComandoDublagem();
            }
            public void onStartTrackingTouch(android.widget.SeekBar s) {}
            public void onStopTrackingTouch(android.widget.SeekBar s) {}
        });
        caixa.addView(volume);
        caixa.addView(botao("🗣️ Reconhecer fala sem legenda (baixar reconhecedor)", v -> oferecerReconhecimentoVoz()));
        ScrollView rolagem = new ScrollView(this); rolagem.addView(caixa);
        dialogo[0] = new AlertDialog.Builder(this).setTitle("🎙️ Dublar em português")
                .setView(rolagem).setNegativeButton("Fechar", null).show();
    }
    private void ligarDublagem() {
        if (!prefs.getBoolean("dublagem_traducao_consentida", false)) {
            new AlertDialog.Builder(this).setTitle("🎙️ Dublar em português")
                    .setMessage("Para traduzir, só o texto das legendas (nunca o vídeo, nunca seu nome) é enviado a um serviço gratuito de tradução. O reconhecimento de fala sem legenda acontece só neste aparelho, sem enviar áudio para servidor.\n\nVocê aceita?")
                    .setPositiveButton("Aceito, ligar dublagem", (d, w) -> {
                        prefs.edit().putBoolean("dublagem_traducao_consentida", true).apply();
                        ligarDublagemDeVerdade();
                    })
                    .setNegativeButton("Agora não", null).show();
            return;
        }
        ligarDublagemDeVerdade();
    }
    private void ligarDublagemDeVerdade() {
        dublagemLigada = true;
        ultimaFalaDublada = "";
        garantirTts();
        carregarModeloVoskSeExistir();
        enviarComandoDublagem();
        Toast.makeText(this, "🎙️ Dublagem ligada. Toque no vídeo para tocar.", Toast.LENGTH_LONG).show();
    }
    private void desligarDublagem() {
        dublagemLigada = false;
        dublagemPausadaPortugues = false;
        if (tts != null) tts.stop();
        legendaDublagem.setVisibility(View.GONE);
        enviarComandoDublagem();
        Toast.makeText(this, "Dublagem desligada.", Toast.LENGTH_SHORT).show();
    }
    // Reconhecimento de fala no aparelho (Vosk), modelo baixado só com aceite.
    private File pastaModeloVosk(String idioma) {
        return new File(getFilesDir(), "vosk-modelo-" + idioma);
    }
    private void carregarModeloVoskSeExistir() {
        if (modeloVosk != null) return;
        File pasta = pastaModeloVosk(idiomaReconhecimento);
        if (!pasta.exists()) return;
        new Thread(() -> {
            try {
                modeloVosk = new org.vosk.Model(pasta.getAbsolutePath());
                reconhecedorVosk = new org.vosk.Recognizer(modeloVosk, 16000.0f);
                uiSeguro(this::enviarComandoDublagem);
            } catch (Exception ignored) {}
        }).start();
    }
    private void oferecerReconhecimentoVoz() {
        if (modeloVosk != null) {
            Toast.makeText(this, "Reconhecimento de fala já está pronto neste aparelho.", Toast.LENGTH_SHORT).show();
            return;
        }
        String[][] modelos = {
                {"en", "Inglês", "vosk-model-small-en-us-0.15", "cerca de 40 MB"},
                {"es", "Espanhol", "vosk-model-small-es-0.42", "cerca de 39 MB"},
                {"fr", "Francês", "vosk-model-small-fr-0.22", "cerca de 41 MB"},
                {"de", "Alemão", "vosk-model-small-de-0.15", "cerca de 45 MB"},
        };
        String[] nomes = new String[modelos.length];
        for (int i = 0; i < modelos.length; i++) nomes[i] = modelos[i][1] + " (" + modelos[i][3] + ")";
        new AlertDialog.Builder(this).setTitle("🗣️ Dublar sem legenda")
                .setMessage("Este vídeo não tem legenda. Para dublar mesmo assim, o navegador reconhece a fala do próprio vídeo aqui no aparelho, sem enviar áudio para servidor.\n\nPara isso, baixe uma vez o reconhecedor do idioma do vídeo (gratuito, fica só neste telefone). Qual é o idioma do vídeo?")
                .setItems(nomes, (d, qual) -> baixarModeloVosk(modelos[qual]))
                .setNegativeButton("Agora não", null).show();
    }
    private void baixarModeloVosk(String[] modelo) {
        idiomaReconhecimento = modelo[0];
        Toast.makeText(this, "Baixando reconhecedor de " + modelo[1] + " (" + modelo[3] + ")…", Toast.LENGTH_LONG).show();
        new Thread(() -> {
            try {
                String url = "https://alphacephei.com/vosk/models/" + modelo[2] + ".zip";
                java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
                c.setConnectTimeout(20000); c.setReadTimeout(120000);
                InputStream in = c.getInputStream();
                java.util.zip.ZipInputStream zip = new java.util.zip.ZipInputStream(in);
                File destino = pastaModeloVosk(modelo[0]);
                java.util.zip.ZipEntry entrada;
                byte[] buffer = new byte[16384];
                while ((entrada = zip.getNextEntry()) != null) {
                    String nome = entrada.getName();
                    int barra = nome.indexOf('/');
                    if (barra >= 0) nome = nome.substring(barra + 1);
                    if (nome.isEmpty() || nome.contains("..")) continue;
                    File arquivo = new File(destino, nome);
                    if (entrada.isDirectory()) { arquivo.mkdirs(); continue; }
                    arquivo.getParentFile().mkdirs();
                    FileOutputStream out = new FileOutputStream(arquivo);
                    int lidos;
                    while ((lidos = zip.read(buffer)) > 0) out.write(buffer, 0, lidos);
                    out.close();
                }
                zip.close(); in.close();
                uiSeguro(() -> {
                    Toast.makeText(this, "✅ Reconhecedor pronto. A dublagem sem legenda já pode funcionar.", Toast.LENGTH_LONG).show();
                    carregarModeloVoskSeExistir();
                });
            } catch (Exception e) {
                uiSeguro(() -> Toast.makeText(this, "Não deu para baixar o reconhecedor. Verifique a internet e tente de novo.", Toast.LENGTH_LONG).show());
            }
        }).start();
    }
    private void reconhecerAudio(String pcmBase64) {
        if (reconhecedorVosk == null || pcmBase64 == null || pcmBase64.isEmpty()) return;
        new Thread(() -> {
            try {
                byte[] pcm = Base64.decode(pcmBase64, Base64.DEFAULT);
                if (reconhecedorVosk.acceptWaveForm(pcm, pcm.length)) {
                    JSONObject resultado = new JSONObject(reconhecedorVosk.getResult());
                    String texto = resultado.optString("text");
                    if (!texto.trim().isEmpty())
                        uiSeguro(() -> dublarFala(texto, idiomaReconhecimento));
                }
            } catch (Exception ignored) {}
        }).start();
    }



    // ---------- proteção contra golpes ----------
    private void mostrarAlertaGolpe(Aba aba, String url, ProtecaoGolpes.Resultado analise) {
        LinearLayout caixa = new LinearLayout(this); caixa.setOrientation(LinearLayout.VERTICAL);
        caixa.setPadding(dp(18), dp(8), dp(18), dp(8));
        caixa.addView(rotulo("⚠️ Este site parece golpe", 19, 0xFFB00020, true));
        // Só o nome principal do site em destaque e o começo do
        // endereço cortado: o endereço inteiro (centenas de caracteres
        // de sessão) ocupava a tela toda e escondia os botões.
        String principal = ProtecaoGolpes.dominioPrincipal(url);
        caixa.addView(rotulo(principal.isEmpty()
                ? ProtecaoGolpes.enderecoCurto(url) : principal,
                17, 0xFF17233B, true));
        caixa.addView(rotulo(ProtecaoGolpes.enderecoCurto(url),
                13, 0xFF44506A, false));
        // Motivos numa área que rola com altura máxima: os botões
        // abaixo ficam sempre visíveis, sem precisar rolar a tela.
        LinearLayout textos = new LinearLayout(this);
        textos.setOrientation(LinearLayout.VERTICAL);
        textos.addView(rotulo(analise.motivosTexto(), 15, 0xFF17233B, false));
        textos.addView(rotulo("Não digite senha, código de verificação, Pix ou cartão aqui. Banco, loja e governo de verdade nunca pedem código por link.", 14, 0xFFB00020, true));
        ScrollView rolagem = new ScrollView(this) {
            @Override protected void onMeasure(int largura, int altura) {
                int maxima = MeasureSpec.makeMeasureSpec(dp(220),
                        MeasureSpec.AT_MOST);
                super.onMeasure(largura, maxima);
            }
        };
        rolagem.addView(textos);
        caixa.addView(rolagem);
        Button voltar = botao("🛡️ Voltar com segurança", null);
        caixa.addView(voltar);
        Button continuar = botao("Continuar mesmo assim", null);
        continuar.setTextSize(13);
        caixa.addView(continuar);
        // Cancelável de propósito: o botão voltar do telefone também
        // sai da página suspeita. O aviso nunca pode travar a tela —
        // a pessoa sempre escolhe continuar ou sair (regra do Lucas).
        AlertDialog dialogo = new AlertDialog.Builder(this)
                .setView(caixa).setCancelable(true)
                .setOnCancelListener(d -> {
                    if (url.equals(aba.url)) carregarNaAba(aba, HOME);
                }).show();
        voltar.setOnClickListener(v -> {
            dialogo.dismiss();
            if (url.equals(aba.url)) carregarNaAba(aba, HOME);
        });
        continuar.setOnClickListener(v -> {
            dialogo.dismiss();
            hostsLiberadosGolpe.add(LoginGoogle.hostDe(url));
            carregarNaAba(aba, url);
        });
    }
    private void mostrarProtecaoGolpes() {
        LinearLayout caixa = new LinearLayout(this); caixa.setOrientation(LinearLayout.VERTICAL);
        caixa.setPadding(dp(18), dp(8), dp(18), dp(8));
        boolean ligada = prefs.getBoolean("protecao_golpes", true);
        caixa.addView(rotulo(ligada ? "🛡️ Proteção ligada" : "⚠️ Proteção desligada",
                16, 0xFF17233B, true));
        caixa.addView(rotulo("O navegador confere cada endereço aqui no aparelho, sem enviar dado pessoal seu (LGPD), e avisa antes de abrir site suspeito:\n"
                + "• endereço parecido com banco, loja ou governo, mas diferente (troca de letra, número no lugar de letra, marca no endereço de outro dono);\n"
                + "• site sem cadeado pedindo senha, Pix ou cartão;\n"
                + "• promessa de prêmio, dinheiro fácil, conta bloqueada ou pedido de código de verificação;\n"
                + "• download perigoso ou aplicativo de fora da loja oficial, inclusive nome enganoso (foto.jpg.apk);\n"
                + "• pedido de avisos de site suspeito (vírus/prêmio falso) é bloqueado.\n\n"
                + "Além disso, a proteção do próprio motor (Safe Browsing) bloqueia sites de golpe e vírus conhecidos. A lista de marcas e sinais é atualizada junto das atualizações do navegador.",
                14, 0xFF44506A, false));
        final AlertDialog[] dialogo = new AlertDialog[1];
        if (ligada) {
            caixa.addView(botao("Desligar proteção (pede biometria/PIN)", v -> {
                if (dialogo[0] != null) dialogo[0].dismiss();
                pedirDesbloqueio("Proteção contra golpes",
                        "Desligar o aviso de golpe conhecido é perigoso. Confirme com biometria ou PIN/senha.",
                        () -> {
                            prefs.edit().putBoolean("protecao_golpes", false).apply();
                            Toast.makeText(this, "Proteção desligada. Cuidado redobrado com links.", Toast.LENGTH_LONG).show();
                        });
            }));
        } else {
            caixa.addView(botao("🛡️ Ligar proteção de novo", v -> {
                prefs.edit().putBoolean("protecao_golpes", true).apply();
                if (dialogo[0] != null) dialogo[0].dismiss();
                Toast.makeText(this, "🛡️ Proteção ligada.", Toast.LENGTH_SHORT).show();
            }));
        }
        ScrollView rolagem = new ScrollView(this); rolagem.addView(caixa);
        dialogo[0] = new AlertDialog.Builder(this).setTitle("🛡️ Proteção contra golpes")
                .setView(rolagem).setNegativeButton("Fechar", null).show();
    }

    // ---------- verificação de idade e busca segura ----------
    private boolean idadeLiberada() {
        return VerificacaoIdade.liberado(
                prefs.getBoolean("maior_idade_verificado", false),
                prefs.getLong("maior_idade_verificado_em", 0),
                prefs.getInt("idade_validade_dias", 0),
                System.currentTimeMillis(),
                prefs.getLong("idade_sessao", 0) == SESSAO_ATUAL);
    }
    private void mostrarBloqueioIdade(String url) {
        new AlertDialog.Builder(this).setTitle("🔞 Conteúdo para maiores de 18 anos")
                .setMessage("Este site é de conteúdo adulto e está bloqueado porque a maioridade ainda não foi verificada neste aparelho. A busca segura também continua ligada.\n\nSe você é maior de idade, toque em \"Verificar minha idade\". A verificação usa a biometria do próprio telefone (reconhecimento facial ou digital, o que o aparelho tiver, com PIN/senha como alternativa) e a sua data de nascimento conferida aqui no aparelho.")
                .setPositiveButton("Verificar minha idade", (d, w) -> mostrarVerificacaoIdade())
                .setNegativeButton("Voltar", (d, w) -> {
                    if (abaAtual != null && url.equals(abaAtual.url))
                        carregarNaAba(abaAtual, HOME);
                })
                // Cancelar tocando fora não deixa página branca travada.
                .setOnCancelListener(d -> {
                    if (abaAtual != null && url.equals(abaAtual.url))
                        carregarNaAba(abaAtual, HOME);
                }).show();
    }
    private void mostrarVerificacaoIdade() {
        LinearLayout caixa = new LinearLayout(this); caixa.setOrientation(LinearLayout.VERTICAL);
        caixa.setPadding(dp(18), dp(8), dp(18), dp(8));
        boolean liberado = idadeLiberada();
        caixa.addView(rotulo(liberado
                ? "✅ Maioridade verificada neste aparelho. A busca segura pode ficar desligada e conteúdo adulto pode abrir."
                : "🛡️ Busca segura ligada e conteúdo adulto bloqueado, até a maioridade ser verificada.",
                15, 0xFF17233B, true));
        caixa.addView(rotulo("Verificação em camadas, como pede a ANPD:\n"
                + "1ª camada — sua data de nascimento, conferida só neste aparelho e nunca guardada.\n"
                + "2ª camada — a biometria do Android (facial ou digital, ou PIN/senha), provando que é a pessoa deste aparelho. Quem confere é o Android; o navegador não vê nem guarda seu rosto.\n"
                + "3ª camada — o caminho oficial do governo: o botão abaixo abre o gov.br aqui no navegador para você confirmar sua identidade na sua conta oficial. O navegador não lê sua senha, seu CPF nem documento nenhum dessa tela, e não guarda nada dela.\n"
                + "Por que não pedimos CPF ou RG? Pela regra da ANPD, CPF ou RG só digitado equivale a autodeclaração: o número não prova que quem digitou é o titular. E imagem de documento, quando há conferência, tem que ser eliminada de modo imediato e irreversível depois da captura. Por isso este navegador nunca pede nem guarda CPF, RG, foto de documento, selfie ou cartão.\n"
                + "Sinal oficial de idade do sistema ou da loja de aplicativos: esse sinal ainda não está disponível neste aparelho, então não fingimos que ele existe. Quando o Android oferecer, ele entra como mais uma camada.\n"
                + "Os caminhos pelo nome, do Brasil e de fora:\n"
                + "• Guia Orientativo sobre Mecanismos de Aferição de Idade, da ANPD (9 de dezembro de 2026): verificação com documento oficial ou credencial digital verificável é alta confiabilidade; estimativa e inferência são camadas complementares; autodeclaração é baixa e não basta para conteúdo proibido a menores. Lojas de aplicativos e sistemas operacionais devem emitir sinal de idade; adaptação até 17 de março de 2027 e fiscalização a partir de 18 de março de 2027.\n"
                + "• Decreto nº 12.880/2026, que regulamenta o ECA Digital: imagem de documento tem que ser eliminada de modo imediato e irreversível (art. 24, §3º), e sinal de idade não pode enviar data de nascimento exata, identidade civil nem perfilamento (art. 25, §1º).\n"
                + "• Conta gov.br Prata e Ouro, pelo caminho oficial: Prata por reconhecimento facial com base da CNH ou banco credenciado; Ouro por reconhecimento facial com base da Justiça Eleitoral, QR Code da Carteira de Identidade Nacional (CIN) ou certificado ICP-Brasil. A prova de vida digital do gov.br usa reconhecimento facial validado nas bases da Justiça Eleitoral ou do Denatran/Senatran. A CIN usa o CPF como número único e tem QR Code de autenticidade. Aqui, isso é caminho assistido: o botão abre o gov.br oficial e o navegador não lê nem guarda CPF, documento, selfie ou senha do gov.br. Não existe API oficial aberta do gov.br para este navegador conferir idade sozinho, e não fingimos que existe.\n"
                + "• Google Play Age Signals: devolve só a faixa etária, sem data de nascimento, e começou a responder no Brasil em 17 de março de 2026 — mas só para aplicativo instalado pela Play. Este navegador foi instalado por arquivo, então esse sinal não está disponível para ele neste aparelho. No iPhone, o caminho parecido é o Apple Declared Age Range.\n"
                + "• Europa: a solução europeia de verificação de idade e a carteira de identidade digital europeia provam maior de 18 sem revelar outros dados, com prova de conhecimento zero como caminho preferencial. Credencial verificável com divulgação seletiva prova só o atributo maior de 18 — é o desenho preferencial da ANPD quando existir, e é o desenho que este navegador guarda: só o resultado, o método e a data.\n"
                + "• Sites de fora também usam estimativa facial por selfie e conferência documental com descarte da imagem, e em alguns países a operadora de celular responde só sim ou não de maioridade. Este navegador não pede selfie nem documento: aqui, biometria do aparelho e caminho oficial do gov.br.\n\n"
                + "Como funciona, cuidando dos seus dados (LGPD):\n"
                + "• Quem confere sua biometria é o Android, pelo reconhecimento facial ou pela digital do próprio telefone (com PIN/senha como alternativa).\n"
                + "• O Dinâmico nunca captura, guarda nem envia foto do seu rosto nem modelo facial.\n"
                + "• Sua data de nascimento é conferida só aqui no aparelho e não fica guardada.\n"
                + "• Guardamos só o resultado \"maior de idade verificado\" com a data. Nunca selfie, nunca cartão, nunca documento — isso é dado sensível demais e perigoso para você.\n"
                + "• Se um site adulto pedir a verificação dele (selfie, cartão, documento), o navegador não contorna nem finge: você decide se faz lá no site oficial, com muito cuidado com os seus dados.\n\n"
                + "Por que verificar assim, pelas leis do Brasil:\n"
                + "• A Lei Felca, apelido do ECA Digital (Estatuto Digital da Criança e do Adolescente, Lei nº 15.211/2025, em vigor desde 17 de março de 2026), protege crianças e adolescentes na internet e exige verificação de idade confiável para conteúdo proibido a menores de 18 anos. Só clicar \"tenho 18 anos\" não basta. Os dados usados para conferir a idade não podem servir para outra coisa, como publicidade.\n"
                + "• A LGPD (Lei Geral de Proteção de Dados Pessoais, Lei nº 13.709/2018) protege sua liberdade e sua privacidade: dado pessoal só deve ser coletado, usado, guardado e compartilhado com finalidade, necessidade, transparência, segurança e prevenção. Biometria é dado sensível, com proteção ainda maior. Você tem direitos como saber, acessar, corrigir e apagar seus dados.\n"
                + "• Quem regulamenta e fiscaliza essas leis é a ANPD, a Agência Nacional de Proteção de Dados, autarquia de natureza especial vinculada ao Ministério da Justiça e Segurança Pública.\n"
                + "• Aqui, tudo fica no seu aparelho, sem servidor nosso, sem rastreador nosso e sem anúncios nossos. Sites visitados, extensões instaladas e o assistente escolhido têm as próprias regras deles.",
                14, 0xFF44506A, false));
        final AlertDialog[] dialogo = new AlertDialog[1];
        caixa.addView(botao("🇧🇷 Confirmar identidade no gov.br (site oficial)", v -> {
            if (dialogo[0] != null) dialogo[0].dismiss();
            Toast.makeText(this, "Abrindo o gov.br oficial. Entre na sua conta lá; o navegador não lê nem guarda sua senha, CPF ou documento.", Toast.LENGTH_LONG).show();
            abrirLinkDeFora("https://www.gov.br/");
        }));
        if (!liberado) {
            caixa.addView(botao("🔞 Verificar minha idade", v -> {
                if (dialogo[0] != null) dialogo[0].dismiss();
                pedirDataNascimento();
            }));
        } else {
            caixa.addView(botao("🔒 Voltar a bloquear agora", v -> {
                if (dialogo[0] != null) dialogo[0].dismiss();
                pedirDesbloqueio(() -> {
                    prefs.edit().putBoolean("maior_idade_verificado", false)
                            .remove("maior_idade_verificado_em").apply();
                    Toast.makeText(this, "Busca segura ligada e conteúdo adulto bloqueado de novo.", Toast.LENGTH_LONG).show();
                });
            }));
        }
        if (liberado && prefs.getInt("idade_validade_dias", 0) < 0) {
            java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat(
                    "dd/MM/yyyy", java.util.Locale.forLanguageTag("pt-BR"));
            caixa.addView(rotulo("♾️ Permanente ligado desde "
                    + fmt.format(new java.util.Date(
                            prefs.getLong("maior_idade_verificado_em", 0)))
                    + ", pelo método: "
                    + prefs.getString("maior_idade_metodo",
                            "data conferida no aparelho + biometria do Android")
                    + ". Vale sem vencer, até você desligar no botão "
                    + "Voltar a bloquear, com biometria ou PIN. Guardamos "
                    + "só o resultado, o método e a data — nunca data de "
                    + "nascimento, CPF, documento ou selfie.",
                    14, 0xFF17233B, true));
        }
        caixa.addView(rotulo("A liberação vale só neste aparelho. Por quanto tempo? O Permanente só passa a valer depois da verificação completa com biometria, e você desliga quando quiser, com biometria ou PIN.", 15, 0xFF17233B, true));
        int validade = prefs.getInt("idade_validade_dias", 0);
        String[][] opcoes = {{"0", "Até fechar o navegador"}, {"1", "Por 1 dia"},
                {"7", "Por 7 dias"}, {"30", "Por 30 dias"},
                {"-1", "Permanente (até você desligar)"}};
        for (String[] opcao : opcoes) {
            final int dias = Integer.parseInt(opcao[0]);
            caixa.addView(botao((validade == dias ? "● " : "○ ") + opcao[1], v -> {
                prefs.edit().putInt("idade_validade_dias", dias).apply();
                if (dialogo[0] != null) dialogo[0].dismiss();
                mostrarVerificacaoIdade();
            }));
        }
        ScrollView rolagem = new ScrollView(this); rolagem.addView(caixa);
        dialogo[0] = new AlertDialog.Builder(this).setTitle("🔞 Verificação de idade e busca segura")
                .setView(rolagem).setNegativeButton("Fechar", null).show();
    }
    private EditText campoNumero(String dica, int maximo) {
        EditText campo = new EditText(this);
        campo.setHint(dica);
        campo.setInputType(InputType.TYPE_CLASS_NUMBER);
        campo.setFilters(new android.text.InputFilter[]{
                new android.text.InputFilter.LengthFilter(maximo)});
        campo.setGravity(Gravity.CENTER);
        return campo;
    }
    private void pedirDataNascimento() {
        LinearLayout caixa = new LinearLayout(this); caixa.setOrientation(LinearLayout.VERTICAL);
        caixa.setPadding(dp(20), dp(8), dp(20), 0);
        caixa.addView(rotulo("Digite sua data de nascimento, um campo para cada parte. Exemplo: quem nasceu em 18 de janeiro de 1997 digita dia 18, mês 01 e ano 1997. Ela é conferida só neste aparelho e não fica guardada. Depois, o Android pede sua biometria (facial ou digital) ou PIN/senha.", 14, 0xFF44506A, false));
        LinearLayout linhaData = new LinearLayout(this);
        linhaData.setOrientation(LinearLayout.HORIZONTAL);
        EditText campoDia = campoNumero("Dia", 2);
        EditText campoMes = campoNumero("Mês", 2);
        EditText campoAno = campoNumero("Ano", 4);
        linhaData.addView(campoDia, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        linhaData.addView(campoMes, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        linhaData.addView(campoAno, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1.6f));
        caixa.addView(linhaData);
        new AlertDialog.Builder(this).setTitle("🔞 Verificar minha idade")
                .setView(caixa)
                .setPositiveButton("Continuar", (d, w) -> {
                    int resultado;
                    try {
                        resultado = VerificacaoIdade.conferirData(
                                Integer.parseInt(campoDia.getText().toString().trim()),
                                Integer.parseInt(campoMes.getText().toString().trim()),
                                Integer.parseInt(campoAno.getText().toString().trim()),
                                java.util.Calendar.getInstance());
                    } catch (Exception e) {
                        resultado = VerificacaoIdade.DATA_INVALIDA;
                    }
                    if (resultado != VerificacaoIdade.DATA_MAIOR) {
                        String motivo;
                        if (resultado == VerificacaoIdade.DATA_FUTURA)
                            motivo = "Essa data ainda não chegou: data de nascimento não pode ser no futuro. Confira o dia, o mês e o ano e tente de novo.";
                        else if (resultado == VerificacaoIdade.DATA_MENOR)
                            motivo = "Pela data informada, você ainda não completou 18 anos. A busca segura continua ligada e o conteúdo adulto continua bloqueado.";
                        else
                            motivo = "Essa data não existe ou ficou faltando alguma parte. Digite o dia, o mês e o ano separados, como no exemplo: dia 18, mês 01, ano 1997.";
                        new AlertDialog.Builder(this).setTitle("Não foi possível liberar")
                                .setMessage(motivo)
                                .setPositiveButton("Corrigir a data", (d2, w2) -> pedirDataNascimento())
                                .setNegativeButton("Entendi", null).show();
                        return;
                    }
                    // Biometria do Android (facial/digital) ou PIN/senha.
                    pedirDesbloqueio("Verificação de idade",
                            "Confirme com o reconhecimento facial ou a digital do telefone, ou com PIN/senha. Quem confere é o Android; o navegador não vê nem guarda seu rosto.",
                            () -> {
                        prefs.edit().putBoolean("maior_idade_verificado", true)
                                .putString("maior_idade_metodo",
                                        "data conferida no aparelho + biometria do Android")
                                .putLong("maior_idade_verificado_em", System.currentTimeMillis())
                                .putLong("idade_sessao", SESSAO_ATUAL).apply();
                        Toast.makeText(this, "✅ Maioridade verificada neste aparelho.", Toast.LENGTH_LONG).show();
                    });
                })
                .setNegativeButton("Cancelar", null).show();
    }


    // ---------- barra lateral de mini aplicativos ----------
    private static final String[][] MINI_APPS_PADRAO = {
            {"💬", "WhatsApp", "https://web.whatsapp.com"},
            {"🎵", "YouTube Music", "https://music.youtube.com"},
            {"🎧", "Spotify", "https://open.spotify.com"},
            {"✈️", "Telegram", "https://web.telegram.org"},
            {"📷", "Instagram", "https://www.instagram.com"},
            {"📘", "Facebook", "https://www.facebook.com"},
            {"✉️", "Gmail", "https://mail.google.com"},
            {"✨", "Muse", "https://muse.ai"},
    };
    private FrameLayout painelLateral;
    private GeckoView vistaLateral;
    private final Map<String, GeckoSession> sessoesLateral = new LinkedHashMap<>();
    private String miniAppAberto = "";
    private Aba abaMiniAppAberto;
    private final Map<String, Aba> abasLateral = new LinkedHashMap<>();
    private TextView tituloPainelLateral;

    private List<Map<String, Object>> miniApps() {
        try {
            List<Object> lista = Json.lista(Json.analisar(prefs.getString("mini_apps", "")));
            if (lista != null && !lista.isEmpty()) {
                List<Map<String, Object>> r = new ArrayList<>();
                for (Object o : lista) { Map<String, Object> m = Json.objeto(o); if (m != null) r.add(m); }
                if (!r.isEmpty()) return r;
            }
        } catch (Exception ignored) {}
        List<Map<String, Object>> padrao = new ArrayList<>();
        for (String[] a : MINI_APPS_PADRAO) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("emoji", a[0]); item.put("nome", a[1]); item.put("url", a[2]);
            padrao.add(item);
        }
        return padrao;
    }
    private void salvarMiniApps(List<Map<String, Object>> apps) {
        prefs.edit().putString("mini_apps", Json.gerar(new ArrayList<Object>(apps))).apply();
    }
    private void mostrarBarraLateral() {
        LinearLayout caixa = new LinearLayout(this); caixa.setOrientation(LinearLayout.VERTICAL);
        caixa.setPadding(dp(16), dp(8), dp(16), dp(8));
        caixa.addView(rotulo("Mini aplicativos abrem num painel ao lado, com login lembrado como nas abas normais. Música continua tocando com o painel fechado.", 13, 0xFF44506A, false));
        final AlertDialog[] dialogo = new AlertDialog[1];
        List<Map<String, Object>> apps = miniApps();
        for (int i = 0; i < apps.size(); i++) {
            final int idx = i;
            Map<String, Object> app = apps.get(i);
            final String nome = Json.texto(app, "nome", "Mini aplicativo");
            final String url = Json.texto(app, "url", "");
            LinearLayout linha = new LinearLayout(this); linha.setOrientation(LinearLayout.HORIZONTAL);
            linha.setGravity(Gravity.CENTER_VERTICAL);
            Bitmap icone = iconeAtalho(url);
            if (icone != null) {
                ImageView iv = new ImageView(this); iv.setImageBitmap(icone);
                linha.addView(iv, new LinearLayout.LayoutParams(dp(36), dp(36)));
            } else {
                TextView simbolo = rotulo(Json.texto(app, "emoji", "▦"), 22, 0xFF17233B, false);
                simbolo.setGravity(Gravity.CENTER);
                linha.addView(simbolo, new LinearLayout.LayoutParams(dp(36), dp(36)));
                buscarIconeAtalho(url);
            }
            linha.addView(botao(nome, v -> {
                if (dialogo[0] != null) dialogo[0].dismiss();
                abrirMiniApp(nome, url);
            }), new LinearLayout.LayoutParams(0, -2, 1f));
            linha.addView(botao("↑", v -> {
                if (idx > 0) {
                    List<Map<String, Object>> lista = miniApps();
                    Map<String, Object> item = lista.remove(idx);
                    lista.add(idx - 1, item); salvarMiniApps(lista);
                    if (dialogo[0] != null) dialogo[0].dismiss();
                    mostrarBarraLateral();
                }
            }));
            linha.addView(botao("✕", v -> {
                List<Map<String, Object>> lista = miniApps();
                lista.remove(idx); salvarMiniApps(lista);
                if (dialogo[0] != null) dialogo[0].dismiss();
                mostrarBarraLateral();
            }));
            caixa.addView(linha);
        }
        caixa.addView(botao("＋ Adicionar site como mini aplicativo", v -> {
            if (dialogo[0] != null) dialogo[0].dismiss();
            mostrarAdicionarMiniApp();
        }));
        boolean esquerda = prefs.getBoolean("barra_lateral_esquerda", false);
        caixa.addView(botao(esquerda ? "Painel do lado: esquerdo (tocar para mudar)"
                : "Painel do lado: direito (tocar para mudar)", v -> {
            prefs.edit().putBoolean("barra_lateral_esquerda", !esquerda).apply();
            if (dialogo[0] != null) dialogo[0].dismiss();
            mostrarBarraLateral();
        }));
        ScrollView rolagem = new ScrollView(this); rolagem.addView(caixa);
        dialogo[0] = new AlertDialog.Builder(this).setTitle("▦ Barra lateral")
                .setView(rolagem).setNegativeButton("Fechar", null).show();
    }
    private void mostrarAdicionarMiniApp() {
        LinearLayout caixa = new LinearLayout(this); caixa.setOrientation(LinearLayout.VERTICAL);
        caixa.setPadding(dp(20), dp(8), dp(20), 0);
        EditText nome = new EditText(this); nome.setHint("Nome (ex.: Notícias)");
        EditText endereco = new EditText(this); endereco.setHint("Endereço (ex.: www.exemplo.com)");
        caixa.addView(nome); caixa.addView(endereco);
        new AlertDialog.Builder(this).setTitle("Adicionar mini aplicativo").setView(caixa)
                .setPositiveButton("Adicionar", (d, w) -> {
                    String url = endereco.getText().toString().trim();
                    if (url.isEmpty()) return;
                    if (!url.startsWith("http")) url = "https://" + url;
                    List<Map<String, Object>> apps = miniApps();
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("emoji", "▦");
                    item.put("nome", nome.getText().toString().trim().isEmpty()
                            ? url : nome.getText().toString().trim());
                    item.put("url", url); apps.add(item); salvarMiniApps(apps);
                    mostrarBarraLateral();
                })
                .setNegativeButton("Cancelar", null).show();
    }
    private void abrirMiniApp(String nome, String url) {
        if (abaAtual != null && abaAtual.anonima) {
            Toast.makeText(this, "Na aba anônima o mini aplicativo não guarda login. Abra numa aba normal para entrar e ficar conectado.", Toast.LENGTH_LONG).show();
        }
        if (painelLateral == null) {
            // Cara de aplicativo (2.0.8): o painel ocupa a tela inteira,
            // sem faixa da página de trás aparecendo e sem conteúdo
            // cortado nas bordas. Antes eram 88% da largura e o WhatsApp
            // ficava espremido/cortado (print do Lucas 21:11). O lado
            // escolhido continua valendo: o painel entra deslizando
            // daquele lado.
            painelLateral = new FrameLayout(this);
            painelLateral.setBackgroundColor(temaAtual().corFundo);
            vistaLateral = new GeckoView(this);
            aplicarAutofillAndroid();
            LinearLayout coluna = new LinearLayout(this); coluna.setOrientation(LinearLayout.VERTICAL);
            LinearLayout topoPainel = new LinearLayout(this); topoPainel.setOrientation(LinearLayout.HORIZONTAL);
            topoPainel.setGravity(Gravity.CENTER_VERTICAL);
            topoPainel.setPadding(dp(16), dp(10), dp(10), dp(10));
            topoPainel.setBackgroundColor(temaAtual().corBarra);
            final TextView tituloPainel = rotulo(nome, 18,
                    Tema.corTextoSobre(temaAtual().corBarra), true);
            tituloPainelLateral = tituloPainel;
            topoPainel.addView(tituloPainel, new LinearLayout.LayoutParams(0, -2, 1f));
            Button fechar = botao("✕ Fechar", v -> fecharPainelLateral());
            topoPainel.addView(fechar);
            coluna.addView(topoPainel);
            coluna.addView(vistaLateral, new LinearLayout.LayoutParams(-1, 0, 1f));
            painelLateral.addView(coluna, new FrameLayout.LayoutParams(-1, -1));
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -1);
            raiz.addView(painelLateral, lp);
        }
        if (tituloPainelLateral != null) tituloPainelLateral.setText(nome);
        painelLateral.setBackgroundColor(temaAtual().corFundo);
        boolean jaVisivel = painelLateral.getVisibility() == View.VISIBLE;
        painelLateral.setVisibility(View.VISIBLE);
        painelLateral.bringToFront();
        if (!jaVisivel) {
            // Entra deslizando do lado escolhido na barra lateral.
            int larguraTela = getResources().getDisplayMetrics().widthPixels;
            painelLateral.setTranslationX(
                    prefs.getBoolean("barra_lateral_esquerda", false)
                            ? -larguraTela : larguraTela);
            painelLateral.animate().translationX(0f).setDuration(220).start();
        }
        // Teto de mini aplicativos vivos: os de trás fecham (login fica
        // no perfil) para o visível não morrer por falta de memória.
        if (!sessoesLateral.containsKey(url)) {
            while (sessoesLateral.size() >= 2) {
                String maisAntiga = null;
                for (String chave : sessoesLateral.keySet()) {
                    if (!chave.equals(url)
                            && abasLateral.get(chave) != abaMidia) {
                        maisAntiga = chave; break;
                    }
                }
                if (maisAntiga == null) break;
                Aba antiga = abasLateral.remove(maisAntiga);
                GeckoSession sAntiga = sessoesLateral.remove(maisAntiga);
                try { if (sAntiga != null && sAntiga.isOpen()) sAntiga.close(); }
                catch (Throwable ignorado) { }
                if (antiga != null) antiga.sessao = null;
            }
        }
        GeckoSession sessao = sessoesLateral.get(url);
        Aba abaExistente = abasLateral.get(url);
        if (sessao != null && abaExistente != null && abaExistente.morta) {
            // Sessão morta pelo motor nunca é reutilizada: recria já,
            // no mesmo endereço, com o login guardado.
            abaMiniAppAberto = abaExistente;
            recuperarAba(abaExistente);
            sessao = abaExistente.sessao;
        }
        if (sessao != null && !sessao.isOpen()) {
            // Sessão fechada nunca é reutilizada: cria outra, o login
            // continua guardado no perfil do motor.
            sessoesLateral.remove(url);
            abasLateral.remove(url);
            sessao = null;
        }
        if (sessao == null) {
            Aba abaLateral = new Aba();
            abaLateral.anonima = abaAtual != null && abaAtual.anonima;
            abaLateral.chipTitulo = new TextView(this);
            abaLateral.chip = new LinearLayout(this);
            abaLateral.url = url; abaLateral.titulo = nome;
            abaLateral.miniApp = true;
            sessao = novaSessao(abaLateral);
            abaLateral.sessao = sessao;
            sessoesLateral.put(url, sessao);
            abasLateral.put(url, abaLateral);
            sessao.loadUri(url);
        } else {
            // Sessão que já existia (de antes da 2.0.8): aplica o encaixe
            // de aplicativo e recarrega uma vez só, sem perder o login.
            try {
                sessao.getSettings().setViewportMode(
                        GeckoSessionSettings.VIEWPORT_MODE_MOBILE);
                sessao.getSettings().setDisplayMode(
                        GeckoSessionSettings.DISPLAY_MODE_STANDALONE);
                sessao.getSettings().setUserAgentMode(precisaModoDesktop(url)
                        ? GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                        : GeckoSessionSettings.USER_AGENT_MODE_MOBILE);
            } catch (Throwable ignorado) { }
            String chaveEncaixe = "mini_encaixe_208_" + url.hashCode();
            if (!prefs.getBoolean(chaveEncaixe, false)) {
                prefs.edit().putBoolean(chaveEncaixe, true).apply();
                try { sessao.reload(); } catch (Throwable ignorado) { }
            }
        }
        abaMiniAppAberto = abasLateral.get(url);
        if (vistaLateral.getSession() != sessao) {
            try { vistaLateral.setSession(sessao); }
            catch (Throwable erro) {
                RegistroErro.gravar(this, erro);
                Toast.makeText(this, "Não deu para abrir esse mini aplicativo agora. Tente de novo.", Toast.LENGTH_LONG).show();
                return;
            }
        } else if (!jaVisivel && abaMiniAppAberto != null) {
            // Painel estava fechado (vista sem superfície, sessão
            // inativa) e a mesma sessão já estava anexada: sem
            // reanexar, o motor não desenhava e a tela ficava toda
            // preta (print do Lucas 28/12/2026 23:54, WhatsApp).
            abaMiniAppAberto.paginaPintada = false;
            reanexarVistaLateral(abaMiniAppAberto);
        }
        miniAppAberto = nome;
        aplicarPrioridades();
        if (abaMiniAppAberto != null) {
            final Aba aberta = abaMiniAppAberto;
            vistaLateral.post(() -> {
                aplicarPrioridades();
                try {
                    if (aberta.sessao != null && aberta.sessao.isOpen())
                        aberta.sessao.setActive(true);
                } catch (Throwable ignorado) { }
            });
        }
    }
    private void fecharPainelLateral() {
        // Fecha o painel, mas a sessão continua viva: música segue tocando
        // e o login do mini aplicativo continua guardado.
        if (painelLateral != null) {
            painelLateral.animate().cancel();
            painelLateral.setTranslationX(0f);
            painelLateral.setVisibility(View.GONE);
        }
        miniAppAberto = "";
        if (abaMiniAppAberto != null)
            abaMiniAppAberto.paginaPintada = false;
        abaMiniAppAberto = null;
        // Painel fechado: mini aplicativo sai de cena de verdade
        // (inativo, prioridade comum) e a aba volta a mandar. Antes
        // ele ficava ativo para sempre pesando na memória.
        aplicarPrioridades();
        // 2.0.32: o painel cobria a vista principal; ao fechar, ela
        // pede superfície nova para a página desenhar de novo.
        if (geckoView != null && abaAtual != null
                && !abaAtual.mostrandoInicio) {
            final Aba visivel = abaAtual;
            geckoView.post(() -> {
                if (visivel != abaAtual) return;
                if (painelLateral != null
                        && painelLateral.getVisibility() == View.VISIBLE)
                    return;
                try { geckoView.requestNewSurface(); }
                catch (Throwable ignorado) { }
            });
            if (!abaAtual.paginaPintada && abaAtual.url != null
                    && abaAtual.url.startsWith("http")) {
                abaAtual.vigiaTentativas = 0;
                agendarVigiaPaginaBranca(abaAtual, abaAtual.url,
                        abaAtual.geracaoCarga);
            }
        }
    }


    // ---------- permissões por site ----------
    private void mostrarPermissoes() {
        LinearLayout caixa = new LinearLayout(this); caixa.setOrientation(LinearLayout.VERTICAL);
        caixa.setPadding(dp(16), dp(8), dp(16), dp(8));
        caixa.addView(rotulo("O navegador só pede permissão na hora certa, para aquela ação: baixar usa a pasta de arquivos, enviar arquivo abre a escolha de arquivos, câmera/microfone/localização/avisos são pedidos quando o site precisa. Nada de pedir tudo de uma vez na abertura.", 14, 0xFF44506A, false));
        caixa.addView(interruptor("Perguntar antes de baixar arquivo", "download_sempre_perguntar", true, null));
        caixa.addView(rotulo("Escolhas guardadas por site (toque para apagar e voltar a perguntar):", 15, 0xFF17233B, true));
        boolean alguma = false;
        for (Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
            String chave = e.getKey();
            if (!chave.startsWith("permissao_") && !chave.startsWith("download_lembrar_")) continue;
            alguma = true;
            final String chaveFinal = chave;
            String rotuloEscolha = chave.startsWith("download_lembrar_")
                    ? "Download sem perguntar: " + chave.substring("download_lembrar_".length())
                    : chave.substring("permissao_".length()) + " = " + e.getValue();
            caixa.addView(botao("🗑️ " + rotuloEscolha, v -> {
                prefs.edit().remove(chaveFinal).apply();
                Toast.makeText(this, "Escolha apagada. O navegador volta a perguntar.", Toast.LENGTH_SHORT).show();
            }));
        }
        if (!alguma) caixa.addView(rotulo("Nenhuma escolha guardada ainda.", 14, 0xFF44506A, false));
        ScrollView rolagem = new ScrollView(this); rolagem.addView(caixa);
        new AlertDialog.Builder(this).setTitle("🔐 Permissões por site")
                .setView(rolagem).setNegativeButton("Fechar", null).show();
    }

    // ---------- sobre e atualização ----------
    private void mostrarSobre() {
        LinearLayout caixa = new LinearLayout(this); caixa.setOrientation(LinearLayout.VERTICAL);
        caixa.setPadding(dp(18), dp(8), dp(18), dp(8));
        caixa.addView(rotulo("Dinâmico", 20, 0xFF17233B, true));
        caixa.addView(rotulo("Versão " + versaoAtual(), 15, 0xFF44506A, false));
        caixa.addView(rotulo(Atualizacao.novidadesDaVersao(versaoAtual()), 14, 0xFF17233B, false));
        caixa.addView(botao("🔄 Procurar atualização", v -> procurarAtualizacao(true)));
        caixa.addView(interruptor("Procurar atualização automaticamente ao abrir", "atualizacao_automatica", true, null));
        caixa.addView(rotulo("A verificação não envia nenhum dado pessoal: só lê o endereço de atualização configurado.", 13, 0xFF44506A, false));
        caixa.addView(botao("📦 Instalar atualização de arquivo APK", v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.setType("application/vnd.android.package-archive");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(i, REQ_ATUALIZACAO_APK);
        }));
        caixa.addView(botao("⚙️ Endereço de verificação de atualização", v -> configurarFonteAtualizacao()));
        ScrollView rolagem = new ScrollView(this); rolagem.addView(caixa);
        new AlertDialog.Builder(this).setTitle("ℹ️ Sobre o navegador")
                .setView(rolagem).setNegativeButton("Fechar", null).show();
    }
    private void configurarFonteAtualizacao() {
        EditText campo = new EditText(this);
        campo.setHint("https://…/atualizacao.json");
        campo.setText(prefs.getString("atualizacao_url", ""));
        new AlertDialog.Builder(this).setTitle("Endereço de verificação")
                .setMessage("Quando você publicar o navegador, coloque aqui o endereço do arquivo de atualização (um JSON com versão, endereço do APK, tamanho e novidades). Enquanto estiver vazio, o botão de procurar atualização explica isso e oferece instalar de um arquivo APK já baixado.")
                .setView(campo)
                .setPositiveButton("Salvar", (d, w) -> {
                    prefs.edit().putString("atualizacao_url", campo.getText().toString().trim()).apply();
                    Toast.makeText(this, "Endereço salvo.", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancelar", null).show();
    }
    private void procurarAtualizacao(boolean avisarSeAtualizado) {
        String url = prefs.getString("atualizacao_url", "");
        if (url.isEmpty()) {
            if (!avisarSeAtualizado) return;
            new AlertDialog.Builder(this).setTitle("🔄 Procurar atualização")
                    .setMessage("Você está na versão " + versaoAtual() + ".\n\nAinda não há endereço de verificação configurado, porque o navegador ainda não foi publicado. Quando publicar, preencha o endereço em Sobre → Endereço de verificação e este botão passa a avisar quando houver versão nova.\n\nSe você já baixou o arquivo APK da nova versão, dá para instalar por cima agora, com conferência de pacote e assinatura.")
                    .setPositiveButton("Escolher arquivo APK", (d, w) -> {
                        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                        i.setType("application/vnd.android.package-archive");
                        i.addCategory(Intent.CATEGORY_OPENABLE);
                        startActivityForResult(i, REQ_ATUALIZACAO_APK);
                    })
                    .setNegativeButton("Fechar", null).show();
            return;
        }
        new Thread(() -> {
            try {
                java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
                c.setConnectTimeout(10000); c.setReadTimeout(10000);
                InputStream in = c.getInputStream();
                ByteArrayOutputStream saida = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096]; int lidos;
                while ((lidos = in.read(buffer)) > 0) saida.write(buffer, 0, lidos);
                in.close();
                Map<String, Object> dados = Json.objeto(Json.analisar(saida.toString("UTF-8")));
                uiSeguro(() -> mostrarResultadoAtualizacao(dados, avisarSeAtualizado));
            } catch (Exception e) {
                if (avisarSeAtualizado) uiSeguro(() -> Toast.makeText(this,
                        "Não deu para verificar agora. Confira a internet e tente de novo.", Toast.LENGTH_LONG).show());
            }
        }).start();
    }
    private void mostrarResultadoAtualizacao(Map<String, Object> dados, boolean avisarSeAtualizado) {
        if (dados == null) {
            if (avisarSeAtualizado) Toast.makeText(this, "O endereço de atualização respondeu algo que não entendi.", Toast.LENGTH_LONG).show();
            return;
        }
        String versaoNova = Json.texto(dados, "versao", "");
        int codigoNovo = dados.get("codigo") instanceof Number ? ((Number) dados.get("codigo")).intValue() : 0;
        String enderecoApk = Json.texto(dados, "apk", "");
        String tamanho = Json.texto(dados, "tamanho", "");
        String novidades = Json.texto(dados, "novidades", "");
        if (!Atualizacao.temNovaVersao(codigoVersaoAtual(), codigoNovo)) {
            if (avisarSeAtualizado)
                new AlertDialog.Builder(this).setTitle("🔄 Atualização")
                        .setMessage("✅ Você já está na versão mais nova (" + versaoAtual() + ").")
                        .setPositiveButton("Ótimo", null).show();
            return;
        }
        new AlertDialog.Builder(this).setTitle("🔄 Nova versão " + versaoNova + " disponível")
                .setMessage((novidades.isEmpty() ? "" : novidades + "\n\n")
                        + (tamanho.isEmpty() ? "" : "Tamanho: " + tamanho + "\n")
                        + "Nada é baixado nem instalado sem você tocar e confirmar.")
                .setPositiveButton("Baixar e atualizar", (d, w) -> baixarAtualizacao(enderecoApk, versaoNova))
                .setNegativeButton("Agora não", null).show();
    }
    private void baixarAtualizacao(String enderecoApk, String versaoNova) {
        if (enderecoApk.isEmpty()) {
            Toast.makeText(this, "O endereço de atualização não trouxe o arquivo da nova versão.", Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, "Baixando a versão " + versaoNova + "…", Toast.LENGTH_LONG).show();
        new Thread(() -> {
            try {
                java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(enderecoApk).openConnection();
                c.setConnectTimeout(20000); c.setReadTimeout(120000);
                InputStream in = c.getInputStream();
                File destino = new File(getCacheDir(), "atualizacao.apk");
                FileOutputStream out = new FileOutputStream(destino);
                byte[] buffer = new byte[16384]; int lidos;
                while ((lidos = in.read(buffer)) > 0) out.write(buffer, 0, lidos);
                out.close(); in.close();
                uiSeguro(() -> conferirEInstalarApk(destino));
            } catch (Exception e) {
                uiSeguro(() -> Toast.makeText(this, "Não deu para baixar a atualização.", Toast.LENGTH_LONG).show());
            }
        }).start();
    }
    /** Confere pacote e assinatura antes de abrir a instalação. */
    private void conferirEInstalarApk(File apk) {
        try {
            android.content.pm.PackageInfo novo = getPackageManager()
                    .getPackageArchiveInfo(apk.getAbsolutePath(),
                            Build.VERSION.SDK_INT >= 28
                                    ? PackageManager.GET_SIGNING_CERTIFICATES
                                    : PackageManager.GET_SIGNATURES);
            if (novo == null) throw new Exception("ilegível");
            String erro = Atualizacao.conferirApk(getPackageName(), novo.packageName,
                    assinaturaAtual(), assinaturaDe(novo));
            if (erro == null && (Build.VERSION.SDK_INT >= 28
                    ? novo.getLongVersionCode() : novo.versionCode) <= codigoVersaoAtual()) {
                erro = "Esse arquivo é da mesma versão ou de uma versão mais "
                        + "antiga que a instalada. Por segurança, não vou instalar.";
            }
            if (erro != null) {
                new AlertDialog.Builder(this).setTitle("Atualização recusada")
                        .setMessage(erro).setPositiveButton("Entendi", null).show();
                return;
            }
            if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
                new AlertDialog.Builder(this).setTitle("Permitir instalação")
                        .setMessage("Para atualizar, o Android pede sua permissão para este navegador instalar aplicativos. Toque em Permitir, ligue a chave e volte aqui para tocar de novo em instalar.")
                        .setPositiveButton("Permitir", (d, w) -> {
                            Intent i = new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:" + getPackageName()));
                            startActivity(i);
                        })
                        .setNegativeButton("Cancelar", null).show();
                apkAtualizacaoPendente = apk;
                return;
            }
            abrirInstalador(apk);
        } catch (Exception e) {
            Toast.makeText(this, "Não consegui ler esse arquivo APK.", Toast.LENGTH_LONG).show();
        }
    }
    private File apkAtualizacaoPendente;
    private String assinaturaAtual() {
        try {
            android.content.pm.PackageInfo atual = getPackageManager()
                    .getPackageInfo(getPackageName(),
                            Build.VERSION.SDK_INT >= 28
                                    ? PackageManager.GET_SIGNING_CERTIFICATES
                                    : PackageManager.GET_SIGNATURES);
            return assinaturaDe(atual);
        } catch (Throwable e) { return ""; }
    }
    private String assinaturaDe(android.content.pm.PackageInfo info) {
        try {
            android.content.pm.Signature[] assinaturas =
                    Build.VERSION.SDK_INT >= 28 && info.signingInfo != null
                            ? info.signingInfo.getApkContentsSigners()
                            : info.signatures;
            if (assinaturas == null) return "";
            if (assinaturas.length == 0) return "";
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] resumo = md.digest(assinaturas[0].toByteArray());
            StringBuilder sb = new StringBuilder();
            for (byte b : resumo) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Throwable e) { return ""; }
    }
    private void abrirInstalador(File apk) {
        Uri uri = androidx.core.content.FileProvider.getUriForFile(this,
                getPackageName() + ".arquivos", apk);
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(uri, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
    }

    // ---------- resultados do Android ----------
    private static final int REQ_ATUALIZACAO_APK = 112;
    @Override
    protected void onActivityResult(int pedido, int resultado, Intent dados) {
        super.onActivityResult(pedido, resultado, dados);
        if (pedido == REQ_CHAVE_ACESSO) {
            GeckoResult<Intent> pendente = resultadoChaveAcesso;
            resultadoChaveAcesso = null;
            if (pendente != null) {
                try {
                    if (resultado == RESULT_OK) pendente.complete(dados);
                    else pendente.completeExceptionally(
                            new IllegalStateException("chave de acesso cancelada"));
                } catch (Throwable ignorado) { }
            }
            return;
        }
        if (pedido == REQ_DESBLOQUEIO) {
            if (resultado == RESULT_OK && aposDesbloqueio != null) aposDesbloqueio.run();
            aposDesbloqueio = null;
            return;
        }
        if (resultado != RESULT_OK || dados == null) {
            if (pedido == REQ_ARQUIVO && resultadoArquivo != null && promptArquivo != null) {
                completarSeguro(resultadoArquivo, promptArquivo.dismiss());
                resultadoArquivo = null; promptArquivo = null;
            }
            return;
        }
        Uri uri = dados.getData();
        switch (pedido) {
            case REQ_ARQUIVO:
                if (resultadoArquivo != null && promptArquivo != null) {
                    java.util.List<Uri> uris = new ArrayList<>();
                    if (dados.getClipData() != null)
                        for (int i = 0; i < dados.getClipData().getItemCount(); i++)
                            uris.add(dados.getClipData().getItemAt(i).getUri());
                    if (uris.isEmpty() && uri != null) uris.add(uri);
                    if (uris.isEmpty()) completarSeguro(resultadoArquivo, promptArquivo.dismiss());
                    else completarSeguro(resultadoArquivo, promptArquivo.confirm(
                            this, uris.toArray(new Uri[0])));
                }
                resultadoArquivo = null; promptArquivo = null;
                break;
            case REQ_EXTENSAO:
                if (uri != null) analisarArquivoExtensao(uri);
                break;
            case REQ_EXPORTAR:
                if (uri != null && copiaPendenteTexto != null) {
                    final String texto = copiaPendenteTexto;
                    new Thread(() -> {
                        try {
                            OutputStream out = getContentResolver().openOutputStream(uri);
                            out.write(texto.getBytes(StandardCharsets.UTF_8));
                            out.close();
                            uiSeguro(() -> Toast.makeText(this, "✅ Cópia guardada onde você escolheu.", Toast.LENGTH_LONG).show());
                        } catch (Exception e) {
                            uiSeguro(() -> Toast.makeText(this, "Não deu para guardar a cópia aí.", Toast.LENGTH_LONG).show());
                        }
                    }).start();
                }
                break;
            case REQ_IMPORTAR:
                if (uri != null) importarCopia(uri);
                break;
            case REQ_IMAGEM_FUNDO:
                if (uri != null) guardarImagemFundo(uri);
                break;
            case REQ_ATUALIZACAO_APK:
                if (uri != null) {
                    new Thread(() -> {
                        try {
                            File apk = copiarParaCache(uri, "atualizacao-escolhida.apk");
                            uiSeguro(() -> conferirEInstalarApk(apk));
                        } catch (Exception e) {
                            uiSeguro(() -> Toast.makeText(this, "Não consegui ler esse arquivo.", Toast.LENGTH_LONG).show());
                        }
                    }).start();
                }
                break;
        }
    }
    private void guardarImagemFundo(Uri uri) {
        new Thread(() -> {
            try {
                // 2.0.32: mede e reduz já na leitura, sem decodificar
                // a foto da galeria em tamanho total na memória.
                BitmapFactory.Options limites = new BitmapFactory.Options();
                limites.inJustDecodeBounds = true;
                InputStream inLimites = getContentResolver()
                        .openInputStream(uri);
                BitmapFactory.decodeStream(inLimites, null, limites);
                inLimites.close();
                int amostra = 1;
                while (Math.max(limites.outWidth, limites.outHeight)
                        / (amostra * 2) >= 1600)
                    amostra *= 2;
                BitmapFactory.Options opcoes = new BitmapFactory.Options();
                opcoes.inSampleSize = amostra;
                InputStream in = getContentResolver().openInputStream(uri);
                Bitmap original = BitmapFactory.decodeStream(in, null, opcoes);
                in.close();
                if (original == null) throw new Exception("sem imagem");
                int maior = Math.max(original.getWidth(), original.getHeight());
                Bitmap imagem = original;
                if (maior > 1600) {
                    float escala = 1600f / maior;
                    imagem = Bitmap.createScaledBitmap(original,
                            (int) (original.getWidth() * escala), (int) (original.getHeight() * escala), true);
                }
                File destino = new File(getFilesDir(), "fundo-inicio.jpg");
                FileOutputStream out = new FileOutputStream(destino);
                imagem.compress(Bitmap.CompressFormat.JPEG, 88, out); out.close();
                uiSeguro(() -> {
                    prefs.edit().putBoolean("fundo_imagem", true).apply();
                    if (abaAtual != null && abaAtual.mostrandoInicio) construirInicio();
                    Toast.makeText(this, "🖼️ Imagem de fundo aplicada.", Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                uiSeguro(() -> Toast.makeText(this, "Não consegui usar essa imagem.", Toast.LENGTH_LONG).show());
            }
        }).start();
    }
    @Override
    public void onRequestPermissionsResult(int pedido, String[] permissoes, int[] resultados) {
        super.onRequestPermissionsResult(pedido, permissoes, resultados);
        if (pedido == REQ_PERMISSAO_WEB && retornoPermissaoAndroid != null) {
            boolean tudo = resultados.length > 0;
            for (int r : resultados) if (r != PackageManager.PERMISSION_GRANTED) tudo = false;
            if (tudo) retornoPermissaoAndroid.grant(); else retornoPermissaoAndroid.reject();
            retornoPermissaoAndroid = null;
        }
        if (pedido == REQ_CAMERA_SITE) {
            boolean tudo = resultados.length > 0;
            for (int r : resultados) if (r != PackageManager.PERMISSION_GRANTED) tudo = false;
            Runnable ok = midiaAposPermissaoOk;
            Runnable negado = midiaAposPermissaoNegado;
            midiaAposPermissaoOk = null;
            midiaAposPermissaoNegado = null;
            if (tudo) { if (ok != null) ok.run(); }
            else if (negado != null) negado.run();
        }
    }
}
