package br.lucas.navegadordinamico;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Voz em português EMBUTIDA no aplicativo (2.0.41).
 *
 * Antes a dublagem dependia da voz do Android: no aparelho do Lucas
 * a voz pt-BR estava instalada (8,9 MB em "Seus idiomas"), mas a
 * detecção dizia que não tinha e nada saía. Agora a voz Piper
 * pt-BR (Faber, leve) vai dentro do APK, junto do motor
 * sherpa-onnx: funciona sem instalar nada, sem internet e sem
 * depender do motor de voz do sistema. A voz do Android vira só
 * reserva, se esta falhar.
 *
 * O som sai com uso de "orientação" (não é mídia/jogo), então a
 * captura do som do vídeo não ouve a própria dublagem.
 */
public final class VozEmbutida {
    public interface Ouvinte {
        void comecou();
        void terminou(boolean ok, String erro);
    }

    private static final String ASSET = "voz/pt_BR-faber.zip";
    private static final String MARCA = ".pronta-2041";

    private final Context contexto;
    private final ExecutorService fio = Executors.newSingleThreadExecutor();
    private com.k2fsa.sherpa.onnx.OfflineTts motor;
    private volatile boolean preparando = false;
    private volatile boolean pronta = false;
    private volatile String erroPreparo = "";
    private volatile AudioTrack tocando;
    private volatile int geracao = 0;

    public VozEmbutida(Context contexto) {
        this.contexto = contexto.getApplicationContext();
    }

    public boolean pronta() { return pronta; }
    public String erroPreparo() { return erroPreparo; }

    private File pasta() {
        return new File(contexto.getFilesDir(), "voz-piper-ptbr");
    }

    /** Extrai a voz do APK (só na primeira vez) e abre o motor. */
    public void preparar(final Runnable aoPronta) {
        if (pronta) { if (aoPronta != null) aoPronta.run(); return; }
        if (preparando) return;
        preparando = true;
        fio.execute(() -> {
            try {
                File pasta = pasta();
                if (!new File(pasta, MARCA).isFile()) {
                    apagar(pasta);
                    pasta.mkdirs();
                    try (InputStream in = contexto.getAssets().open(ASSET);
                         ZipInputStream zip = new ZipInputStream(in)) {
                        ZipEntry e;
                        byte[] buf = new byte[65536];
                        while ((e = zip.getNextEntry()) != null) {
                            String nome = e.getName();
                            if (nome.contains("..")) continue;
                            File f = new File(pasta, nome);
                            if (e.isDirectory()) { f.mkdirs(); continue; }
                            f.getParentFile().mkdirs();
                            try (FileOutputStream out =
                                         new FileOutputStream(f)) {
                                int n;
                                while ((n = zip.read(buf)) > 0)
                                    out.write(buf, 0, n);
                            }
                        }
                    }
                    new FileOutputStream(new File(pasta, MARCA)).close();
                }
                com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig vits =
                        new com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig();
                vits.setModel(new File(pasta,
                        "pt_BR-faber-medium.onnx").getAbsolutePath());
                vits.setTokens(new File(pasta,
                        "tokens.txt").getAbsolutePath());
                vits.setDataDir(new File(pasta,
                        "espeak-ng-data").getAbsolutePath());
                com.k2fsa.sherpa.onnx.OfflineTtsModelConfig modelo =
                        new com.k2fsa.sherpa.onnx.OfflineTtsModelConfig();
                modelo.setVits(vits);
                modelo.setNumThreads(2);
                modelo.setDebug(false);
                modelo.setProvider("cpu");
                com.k2fsa.sherpa.onnx.OfflineTtsConfig cfg =
                        new com.k2fsa.sherpa.onnx.OfflineTtsConfig();
                cfg.setModel(modelo);
                cfg.setMaxNumSentences(2);
                motor = new com.k2fsa.sherpa.onnx.OfflineTts(null, cfg);
                pronta = true;
                erroPreparo = "";
            } catch (Throwable e) {
                pronta = false;
                erroPreparo = e.getMessage() == null
                        ? e.getClass().getSimpleName() : e.getMessage();
            } finally {
                preparando = false;
                if (aoPronta != null) aoPronta.run();
            }
        });
    }

    /** Fala o texto. velocidade 0,5–1,5; volume 0–1. */
    public void falar(final String texto, final float velocidade,
                      final float volume, final Ouvinte ouvinte) {
        final int minhaGeracao = ++geracao;
        preparar(() -> fio.execute(() -> {
            if (minhaGeracao != geracao) return;
            if (!pronta || motor == null) {
                if (ouvinte != null)
                    ouvinte.terminou(false, erroPreparo);
                return;
            }
            try {
                com.k2fsa.sherpa.onnx.GeneratedAudio audio =
                        motor.generate(texto, 0,
                                Math.max(0.5f, Math.min(1.5f, velocidade)));
                float[] amostras = audio.getSamples();
                int taxa = audio.getSampleRate();
                if (amostras == null || amostras.length == 0)
                    throw new Exception("voz não gerou som");
                if (minhaGeracao != geracao) return;
                AudioTrack trilha = new AudioTrack.Builder()
                        .setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes
                                        .USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                                .setContentType(
                                        AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build())
                        .setAudioFormat(new AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                                .setSampleRate(taxa)
                                .setChannelMask(
                                        AudioFormat.CHANNEL_OUT_MONO)
                                .build())
                        .setBufferSizeInBytes(Math.max(4096,
                                amostras.length * 4))
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build();
                tocando = trilha;
                trilha.setVolume(Math.max(0f, Math.min(1f, volume)));
                trilha.write(amostras, 0, amostras.length,
                        AudioTrack.WRITE_BLOCKING);
                if (ouvinte != null) ouvinte.comecou();
                trilha.play();
                long duracaoMs = amostras.length * 1000L / taxa;
                long fim = System.currentTimeMillis() + duracaoMs + 400;
                while (System.currentTimeMillis() < fim
                        && minhaGeracao == geracao) {
                    Thread.sleep(60);
                }
                try { trilha.stop(); } catch (Exception ignored) { }
                trilha.release();
                if (tocando == trilha) tocando = null;
                if (ouvinte != null)
                    ouvinte.terminou(minhaGeracao == geracao, "");
            } catch (Throwable e) {
                if (ouvinte != null)
                    ouvinte.terminou(false, e.getMessage() == null
                            ? e.getClass().getSimpleName()
                            : e.getMessage());
            }
        }));
    }

    public void parar() {
        geracao++;
        AudioTrack t = tocando;
        if (t != null) {
            try { t.pause(); t.flush(); t.stop(); }
            catch (Exception ignored) { }
        }
    }

    private static void apagar(File f) {
        if (f == null || !f.exists()) return;
        File[] filhos = f.listFiles();
        if (filhos != null) for (File c : filhos) apagar(c);
        f.delete();
    }
}
