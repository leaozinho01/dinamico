package br.lucas.navegadordinamico;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.IBinder;

/**
 * Serviço em primeiro plano de reprodução de mídia.
 *
 * Mantém o vídeo/áudio da aba tocando em segundo plano (YouTube ou qualquer
 * site) e mostra a notificação de mídia com botão tocar/pausar sempre
 * visível (play quando pausado, pause quando tocando), voltar/avançar
 * 10 segundos, anterior/próximo e fechar. Os comandos vão para a
 * MainActivity, que controla o elemento de mídia da página.
 */
public class ServicoMidia extends Service {

    public interface Controlador {
        void comandoMidia(String comando);
    }

    /** Ligado pela MainActivity enquanto ela vive. */
    public static volatile Controlador controlador;
    /** Capa do vídeo (Media Session), quando o site fornece. */
    public static volatile Bitmap capaAtual;

    public static final String ACAO_ATUALIZAR = "br.lucas.navegadordinamico.MIDIA_ATUALIZAR";
    public static final String ACAO_PARAR = "br.lucas.navegadordinamico.MIDIA_PARAR";
    public static final String ACAO_COMANDO = "br.lucas.navegadordinamico.MIDIA_COMANDO";
    public static final String EXTRA_COMANDO = "comando";
    public static final String EXTRA_TITULO = "titulo";
    public static final String EXTRA_SITE = "site";
    public static final String EXTRA_TOCANDO = "tocando";
    public static final String EXTRA_ANONIMA = "anonima";
    public static final String EXTRA_POSICAO_MS = "posicao_ms";
    public static final String EXTRA_DURACAO_MS = "duracao_ms";

    private static final String CANAL = "reproducao_segundo_plano";
    private static final int ID_NOTIFICACAO = 4711;

    private MediaSession sessao;
    private String titulo = "Reproduzindo";
    private String site = "";
    private boolean tocando = false;
    private boolean anonima = false;
    private long posicaoMs = 0;
    private long duracaoMs = 0;

    @Override
    public void onCreate() {
        super.onCreate();
        criarCanal();
        sessao = new MediaSession(this, "NavegadorDinamicoMidia");
        sessao.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { enviarComando("play"); }
            @Override public void onPause() { enviarComando("pause"); }
            @Override public void onStop() { enviarComando("fechar"); }
            @Override public void onSkipToNext() { enviarComando("proximo"); }
            @Override public void onSkipToPrevious() { enviarComando("anterior"); }
            @Override public void onFastForward() { enviarComando("avancar"); }
            @Override public void onRewind() { enviarComando("voltar"); }
            @Override public void onSeekTo(long pos) {
                enviarComando("buscar:" + pos);
            }
        });
        sessao.setActive(true);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String acao = intent.getAction();
            if (ACAO_PARAR.equals(acao)) {
                pararTudo();
                return START_NOT_STICKY;
            }
            if (ACAO_COMANDO.equals(acao)) {
                String comando = intent.getStringExtra(EXTRA_COMANDO);
                if ("fechar".equals(comando)) {
                    enviarComando("fechar");
                    pararTudo();
                    return START_NOT_STICKY;
                }
                // Atualiza já o ícone play/pause para responder na hora.
                if ("play".equals(comando)) tocando = true;
                if ("pause".equals(comando)) tocando = false;
                enviarComando(comando);
                mostrarNotificacao();
                return START_STICKY;
            }
            // Atualização de estado vinda da aba de mídia.
            String novoTitulo = intent.getStringExtra(EXTRA_TITULO);
            if (novoTitulo != null && !novoTitulo.isEmpty()) titulo = novoTitulo;
            String novoSite = intent.getStringExtra(EXTRA_SITE);
            if (novoSite != null) site = novoSite;
            tocando = intent.getBooleanExtra(EXTRA_TOCANDO, tocando);
            anonima = intent.getBooleanExtra(EXTRA_ANONIMA, false);
            posicaoMs = intent.getLongExtra(EXTRA_POSICAO_MS, posicaoMs);
            duracaoMs = intent.getLongExtra(EXTRA_DURACAO_MS, duracaoMs);
        }
        mostrarNotificacao();
        return START_STICKY;
    }

    private void enviarComando(String comando) {
        Controlador c = controlador;
        if (c != null && comando != null) c.comandoMidia(comando);
    }

    private void pararTudo() {
        if (sessao != null) {
            sessao.setActive(false);
            sessao.release();
            sessao = null;
        }
        stopForeground(true);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        if (sessao != null) {
            sessao.setActive(false);
            sessao.release();
            sessao = null;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void criarCanal() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager gerente =
                (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (gerente == null) return;
        NotificationChannel canal = new NotificationChannel(CANAL,
                "Reprodução em segundo plano", NotificationManager.IMPORTANCE_LOW);
        canal.setDescription("Controles do vídeo/áudio tocando em segundo plano");
        canal.setShowBadge(false);
        gerente.createNotificationChannel(canal);
    }

    private PendingIntent intencaoComando(String comando, int codigo) {
        Intent intent = new Intent(this, ServicoMidia.class);
        intent.setAction(ACAO_COMANDO);
        intent.putExtra(EXTRA_COMANDO, comando);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return PendingIntent.getService(this, codigo, intent, flags);
    }

    private void mostrarNotificacao() {
        String tituloMostrado = anonima ? "Reproduzindo em aba anônima" : titulo;
        String textoMostrado = anonima ? "Dinâmico"
                : (site == null || site.isEmpty() ? "Dinâmico" : site);

        if (sessao != null) {
            MediaMetadata.Builder meta = new MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, tituloMostrado)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, textoMostrado)
                    .putString(MediaMetadata.METADATA_KEY_ALBUM, "Dinâmico");
            if (duracaoMs > 0) {
                meta.putLong(MediaMetadata.METADATA_KEY_DURATION, duracaoMs);
            }
            if (!anonima && capaAtual != null) {
                meta.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, capaAtual);
            }
            sessao.setMetadata(meta.build());
            long acoes = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE
                    | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_STOP
                    | PlaybackState.ACTION_SKIP_TO_NEXT
                    | PlaybackState.ACTION_SKIP_TO_PREVIOUS
                    | PlaybackState.ACTION_FAST_FORWARD
                    | PlaybackState.ACTION_REWIND | PlaybackState.ACTION_SEEK_TO;
            sessao.setPlaybackState(new PlaybackState.Builder()
                    .setActions(acoes)
                    .setState(tocando ? PlaybackState.STATE_PLAYING
                                    : PlaybackState.STATE_PAUSED,
                            posicaoMs, tocando ? 1f : 0f)
                    .build());
        }

        Intent abrirApp = new Intent(this, MainActivity.class);
        abrirApp.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP
                | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flagsAbrir = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flagsAbrir |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent aoTocar = PendingIntent.getActivity(this, 0, abrirApp, flagsAbrir);

        Notification.Builder construtor;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            construtor = new Notification.Builder(this, CANAL);
        } else {
            construtor = new Notification.Builder(this);
        }
        construtor.setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(tituloMostrado)
                .setContentText(textoMostrado)
                .setContentIntent(aoTocar)
                .setOngoing(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setCategory(Notification.CATEGORY_TRANSPORT)
                .setOnlyAlertOnce(true);
        if (!anonima && capaAtual != null) {
            construtor.setLargeIcon(capaAtual);
        }
        // Botões: anterior, voltar 10s, PLAY/PAUSE (sempre visível),
        // avançar 10s, próximo, fechar.
        construtor.addAction(new Notification.Action.Builder(
                android.R.drawable.ic_media_previous, "Anterior",
                intencaoComando("anterior", 1)).build());
        construtor.addAction(new Notification.Action.Builder(
                android.R.drawable.ic_media_rew, "Voltar 10 segundos",
                intencaoComando("voltar", 2)).build());
        construtor.addAction(new Notification.Action.Builder(
                tocando ? android.R.drawable.ic_media_pause
                        : android.R.drawable.ic_media_play,
                tocando ? "Pausar" : "Tocar",
                intencaoComando(tocando ? "pause" : "play", 3)).build());
        construtor.addAction(new Notification.Action.Builder(
                android.R.drawable.ic_media_ff, "Avançar 10 segundos",
                intencaoComando("avancar", 4)).build());
        construtor.addAction(new Notification.Action.Builder(
                android.R.drawable.ic_media_next, "Próximo",
                intencaoComando("proximo", 5)).build());
        construtor.addAction(new Notification.Action.Builder(
                android.R.drawable.ic_menu_close_clear_cancel, "Fechar",
                intencaoComando("fechar", 6)).build());
        Notification.MediaStyle estilo = new Notification.MediaStyle()
                .setShowActionsInCompactView(1, 2, 3);
        if (sessao != null) estilo.setMediaSession(sessao.getSessionToken());
        construtor.setStyle(estilo);

        Notification notificacao = construtor.build();
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(ID_NOTIFICACAO, notificacao,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                startForeground(ID_NOTIFICACAO, notificacao);
            }
        } catch (Exception e) {
            // Sem permissão de serviço de mídia: mostra só a notificação.
            NotificationManager gerente = (NotificationManager)
                    getSystemService(Context.NOTIFICATION_SERVICE);
            if (gerente != null) gerente.notify(ID_NOTIFICACAO, notificacao);
        }
    }
}
