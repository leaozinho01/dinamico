package br.lucas.navegadordinamico;

import android.content.Context;
import android.content.Intent;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;

/**
 * Rede de segurança contra fechamento calado.
 *
 * Se qualquer erro Java não tratado derrubar o navegador, gravamos o
 * registro no aparelho e abrimos uma tela simples em português, com
 * botão para tentar de novo — em vez de o aplicativo simplesmente
 * sumir da tela. O registro fica só no aparelho (LGPD) e a pessoa pode
 * mostrá-lo para a Angel corrigir a causa de verdade.
 */
public final class RegistroErro {
    private RegistroErro() { }

    public static final String ARQUIVO = "ultimo-erro.txt";
    private static boolean instalado = false;

    /**
     * Erro de ligação de biblioteca de terceiros (Google Play Services /
     * FIDO / chave de acesso) em caminho automático: na 2.0.3, a página de
     * login do Google disparou sozinha a consulta de chave de acesso e um
     * NoClassDefFoundError dentro do Play Services derrubou o navegador.
     * Esse tipo de erro nunca pode fechar o navegador: o login continua
     * por senha. Só vale para LinkageError vindo dessas bibliotecas.
     */
    public static boolean erroDeBibliotecaTerceiros(Throwable erro) {
        if (!(erro instanceof LinkageError)) return false;
        for (Throwable e = erro; e != null; e = e.getCause()) {
            for (StackTraceElement quadro : e.getStackTrace()) {
                String classe = quadro.getClassName();
                if (classe.startsWith("com.google.android.gms.")
                        || classe.startsWith("androidx.credentials.")
                        || classe.startsWith("com.google.android.libraries.identity.")) {
                    return true;
                }
            }
            if (e.getCause() == e) break;
        }
        return false;
    }

    /** Aviso para a tela quando um erro do motor é segurado sem fechar. */
    public static volatile Runnable aoSegurarErroDoMotor = null;

    /**
     * Erro interno do motor (GeckoResult com exceção não tratada, ex.:
     * AssertionError "Must use an unopened GeckoSession instance" ao
     * abrir janela nova do WhatsApp Web): nunca pode fechar o
     * navegador calado. Registra, avisa em português e continua.
     */
    public static boolean erroDoMotor(Throwable erro) {
        for (Throwable e = erro; e != null; e = e.getCause()) {
            if (e.getClass().getName().startsWith("org.mozilla.geckoview."))
                return true;
            for (StackTraceElement quadro : e.getStackTrace()) {
                if (quadro.getClassName().startsWith("org.mozilla.geckoview.GeckoResult"))
                    return true;
            }
            if (e.getCause() == e) break;
        }
        return false;
    }

    private static boolean guardaLooperInstalada = false;

    /**
     * Guarda do laço principal: tarefa automática de biblioteca de
     * terceiros (ex.: consulta de chave de acesso do Play Services na
     * página de login) roda no Handler da tela principal; se ela lançar
     * LinkageError, registramos e o laço continua — a página fica aberta
     * e o login segue por senha. Qualquer outro erro segue o caminho
     * normal da rede de segurança.
     */
    public static synchronized void protegerLacoPrincipal(final Context contexto) {
        if (guardaLooperInstalada) return;
        guardaLooperInstalada = true;
        final Context app = contexto.getApplicationContext();
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
            while (true) {
                try {
                    android.os.Looper.loop();
                    return;
                } catch (Throwable erro) {
                    if (erroDoMotor(erro)) {
                        try { gravar(app, erro); } catch (Throwable ignorado) { }
                        Runnable aviso = aoSegurarErroDoMotor;
                        if (aviso != null) {
                            try { aviso.run(); } catch (Throwable ignorado) { }
                        }
                        continue;
                    }
                    if (!erroDeBibliotecaTerceiros(erro)) {
                        // Erro de verdade: entrega para a rede de segurança.
                        Thread.UncaughtExceptionHandler tratador =
                                Thread.getDefaultUncaughtExceptionHandler();
                        if (tratador != null) {
                            tratador.uncaughtException(Thread.currentThread(), erro);
                        }
                        return;
                    }
                    try { gravar(app, erro); } catch (Throwable ignorado) { }
                    // Continua o laço: navegador aberto, login por senha.
                }
            }
        });
    }

    public static synchronized void instalar(final Context contexto) {
        if (instalado) return;
        instalado = true;
        final Context app = contexto.getApplicationContext();
        final Thread.UncaughtExceptionHandler anterior =
                Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, erro) -> {
            try {
                gravar(app, erro);
            } catch (Throwable ignorado) { }
            if (erroDeBibliotecaTerceiros(erro) || erroDoMotor(erro)) {
                // Biblioteca de terceiros ou motor em tarefa de fundo:
                // registra e não fecha o navegador.
                return;
            }
            // Só a tela principal ganha a tela de erro; erro em processo
            // filho do motor não deve abrir janela por cima de tudo.
            String processo = nomeProcesso();
            if (processo == null || processo.equals(app.getPackageName())) {
                try {
                    Intent i = new Intent(app, ErroActivity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    app.startActivity(i);
                } catch (Throwable ignorado) { }
            }
            if (anterior != null) {
                anterior.uncaughtException(thread, erro);
            } else {
                android.os.Process.killProcess(android.os.Process.myPid());
                System.exit(10);
            }
        });
    }

    private static String nomeProcesso() {
        try {
            java.lang.reflect.Method m = Class.forName("android.app.ActivityThread")
                    .getDeclaredMethod("currentProcessName");
            Object r = m.invoke(null);
            return r == null ? null : String.valueOf(r);
        } catch (Throwable e) {
            return null;
        }
    }

    public static void gravar(Context contexto, Throwable erro) {
        try {
            StringWriter sw = new StringWriter();
            erro.printStackTrace(new PrintWriter(sw));
            String texto = "Quando: " + new java.util.Date() + "\n"
                    + "Processo: " + nomeProcesso() + "\n\n" + sw;
            File f = new File(contexto.getFilesDir(), ARQUIVO);
            FileOutputStream out = new FileOutputStream(f);
            out.write(texto.getBytes(StandardCharsets.UTF_8));
            out.close();
        } catch (Throwable ignorado) { }
    }

    /** Resumo curto do último erro (primeiras linhas), ou null. */
    public static String resumo(Context contexto) {
        try {
            File f = new File(contexto.getFilesDir(), ARQUIVO);
            if (!f.exists()) return null;
            String texto = new String(GerenciadorExtensoes.lerArquivo(f),
                    StandardCharsets.UTF_8);
            String[] linhas = texto.split("\n");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < linhas.length && sb.length() < 600; i++) {
                if (linhas[i].trim().isEmpty()) continue;
                sb.append(linhas[i].trim()).append("\n");
            }
            return sb.toString().trim();
        } catch (Throwable e) {
            return null;
        }
    }

    public static void apagar(Context contexto) {
        try { new File(contexto.getFilesDir(), ARQUIVO).delete(); }
        catch (Throwable ignorado) { }
    }
}
