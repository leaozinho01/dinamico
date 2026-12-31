package br.lucas.navegadordinamico;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioPlaybackCaptureConfiguration;
import android.media.AudioRecord;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.IBinder;

/**
 * Captura real do som que o próprio Dinâmico está tocando (2.0.33),
 * para a dublagem reconhecer a fala de qualquer site, com ou sem
 * legenda, inclusive vídeo de outra origem e em quadro (iframe).
 *
 * Usa a captura de reprodução do Android (MediaProjection), que só
 * começa depois do "Permitir" da pessoa na tela do sistema, a cada
 * vez que a dublagem liga. Captura só o som deste aplicativo
 * (mesmo UID), nunca o microfone e nunca outros aplicativos.
 * Vídeo com proteção forte (DRM) pode vir mudo por decisão do
 * Android/site; nesse caso nada é reconhecido e a dublagem avisa.
 */
public class ServicoCapturaDublagem extends Service {

    public interface Ouvinte {
        void audioCapturado(byte[] pcm, int bytes);
        void capturaParou(String motivo);
    }

    /** Ligado pela MainActivity enquanto a dublagem está ligada. */
    public static volatile Ouvinte ouvinte;
    public static volatile boolean capturando = false;
    /** Diagnóstico: bytes de som já entregues nesta escuta. */
    public static volatile long bytesCapturados = 0;
    public static volatile String ultimoErroCaptura = "";

    public static final String ACAO_INICIAR = "br.lucas.navegadordinamico.CAPTURA_INICIAR";
    public static final String ACAO_PARAR = "br.lucas.navegadordinamico.CAPTURA_PARAR";
    public static final String EXTRA_RESULTADO = "resultado";
    public static final String EXTRA_DADOS = "dados";

    private static final String CANAL = "dublagem_captura";
    private static final int ID_NOTIFICACAO = 4712;
    public static final int TAXA = 16000;

    private MediaProjection projecao;
    private AudioRecord gravador;
    private Thread fio;
    private volatile boolean rodando = false;
    private volatile boolean encerrado = false;
    private volatile boolean jaAvisouParou = false;

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) { stopSelf(); return START_NOT_STICKY; }
        if (ACAO_PARAR.equals(intent.getAction())) {
            parar("desligada");
            stopSelf();
            return START_NOT_STICKY;
        }
        // Ligar de novo sem desligar antes vazava o gravador antigo.
        if (rodando) parar(null);
        encerrado = false;
        jaAvisouParou = false;
        try {
            criarCanal();
            // Android 14/15: o serviço em primeiro plano do tipo
            // projeção precisa estar de pé antes de usar a permissão.
            // Se o sistema recusar (SecurityException no HyperOS),
            // avisa e para: nunca derruba o navegador (2.0.35).
            Notification n = notificacao();
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(ID_NOTIFICACAO, n,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            } else {
                startForeground(ID_NOTIFICACAO, n);
            }
        } catch (Throwable e) {
            avisarParou("o Android recusou a escuta do som");
            stopSelf();
            return START_NOT_STICKY;
        }
        int resultado = intent.getIntExtra(EXTRA_RESULTADO, 0);
        Intent dados = intent.getParcelableExtra(EXTRA_DADOS);
        if (dados == null || Build.VERSION.SDK_INT < 29) {
            avisarParou("sem permissão de captura");
            stopSelf();
            return START_NOT_STICKY;
        }
        try {
            MediaProjectionManager gerente = (MediaProjectionManager)
                    getSystemService(Context.MEDIA_PROJECTION_SERVICE);
            projecao = gerente.getMediaProjection(resultado, dados);
            projecao.registerCallback(new MediaProjection.Callback() {
                @Override public void onStop() {
                    parar("permissão de captura encerrada pelo Android");
                    stopSelf();
                }
            }, null);
            AudioPlaybackCaptureConfiguration config =
                    new AudioPlaybackCaptureConfiguration.Builder(projecao)
                            // 2.0.38: SEM filtro de UID. O som do vídeo
                            // sai do processo de aba do Gecko, que roda
                            // isolado com OUTRO UID; filtrar pelo UID do
                            // aplicativo capturava silêncio mesmo com o
                            // Permitir concedido. O filtro fica só no
                            // tipo de uso (mídia/jogo), e a captura só
                            // existe com a dublagem ligada + Permitir.
                            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                            .addMatchingUsage(AudioAttributes.USAGE_GAME)
                            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                            .build();
            int minimo = AudioRecord.getMinBufferSize(TAXA,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            gravador = new AudioRecord.Builder()
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(TAXA)
                            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                            .build())
                    .setBufferSizeInBytes(Math.max(minimo * 2, TAXA))
                    .setAudioPlaybackCaptureConfig(config)
                    .build();
            if (gravador.getState() != AudioRecord.STATE_INITIALIZED)
                throw new IllegalStateException("captura não inicializou");
            gravador.startRecording();
            rodando = true;
            capturando = true;
            bytesCapturados = 0;
            ultimoErroCaptura = "";
            fio = new Thread(this::lerAudio, "captura-dublagem");
            fio.start();
        } catch (Throwable e) {
            avisarParou("não deu para capturar o som: " + e.getMessage());
            parar(null);
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private void lerAudio() {
        byte[] buffer = new byte[TAXA / 5]; // 100 ms de PCM 16 bits
        while (rodando && gravador != null) {
            int lidos;
            try {
                lidos = gravador.read(buffer, 0, buffer.length);
            } catch (Throwable e) {
                break;
            }
            if (lidos > 0) {
                bytesCapturados += lidos;
                Ouvinte o = ouvinte;
                if (o != null) {
                    byte[] copia = new byte[lidos];
                    System.arraycopy(buffer, 0, copia, 0, lidos);
                    try { o.audioCapturado(copia, lidos); } catch (Throwable ignored) { }
                }
            } else if (lidos < 0) {
                if (rodando) avisarParou("a captura do som parou (erro "
                        + lidos + ")");
                break;
            } else {
                // Leitura vazia: espera um pouco em vez de girar à toa.
                try { Thread.sleep(20); } catch (InterruptedException e) { break; }
            }
        }
    }

    private synchronized void parar(String motivo) {
        if (encerrado && motivo == null) return;
        encerrado = true;
        rodando = false;
        capturando = false;
        try { if (gravador != null) { gravador.stop(); gravador.release(); } }
        catch (Throwable ignored) { }
        gravador = null;
        try { if (projecao != null) projecao.stop(); } catch (Throwable ignored) { }
        projecao = null;
        if (motivo != null) avisarParou(motivo);
    }

    private void avisarParou(String motivo) {
        capturando = false;
        ultimoErroCaptura = motivo;
        if (jaAvisouParou) return; // onStop do Android pode repetir
        jaAvisouParou = true;
        Ouvinte o = ouvinte;
        if (o != null) { try { o.capturaParou(motivo); } catch (Throwable ignored) { } }
    }

    @Override
    public void onDestroy() {
        parar(null);
        super.onDestroy();
    }

    private void criarCanal() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager)
                getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm.getNotificationChannel(CANAL) == null) {
            NotificationChannel canal = new NotificationChannel(CANAL,
                    "Dublagem em português", NotificationManager.IMPORTANCE_LOW);
            canal.setDescription("Mostra quando o Dinâmico está ouvindo o som do vídeo para dublar.");
            nm.createNotificationChannel(canal);
        }
    }

    private Notification notificacao() {
        Intent parar = new Intent(this, ServicoCapturaDublagem.class)
                .setAction(ACAO_PARAR);
        PendingIntent pararPendente = PendingIntent.getService(this, 0, parar,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CANAL)
                : new Notification.Builder(this);
        return b.setContentTitle("🎙️ Dublagem ligada")
                .setContentText("Ouvindo o som do vídeo para traduzir e falar em português.")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setOngoing(true)
                .addAction(android.R.drawable.ic_media_pause, "Parar dublagem", pararPendente)
                .build();
    }
}
