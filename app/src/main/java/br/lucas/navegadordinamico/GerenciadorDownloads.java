package br.lucas.navegadordinamico;

/**
 * Lógica pura da escolha do gerenciador de downloads.
 * A pessoa pode usar o do navegador (padrão), ser perguntada sempre
 * ou mandar direto para qualquer aplicativo instalado que ela escolher.
 */
public final class GerenciadorDownloads {
    private GerenciadorDownloads() { }

    public static final String MODO_NAVEGADOR = "navegador";
    public static final String MODO_PERGUNTAR = "perguntar";
    public static final String MODO_APLICATIVO = "aplicativo";

    public static final int NAVEGADOR = 0;
    public static final int PERGUNTAR = 1;
    public static final int APLICATIVO = 2;
    /** Arquivo gerado pela página (blob/data): só o navegador consegue. */
    public static final int NAVEGADOR_OBRIGATORIO = 3;
    /** Precisa de login/cookies: avisar antes de mandar para outro app. */
    public static final int AVISAR_LOGIN = 4;

    public static int decidir(String modo, String url, boolean precisaLogin) {
        if (url == null) return NAVEGADOR;
        String u = url.trim().toLowerCase();
        if (u.startsWith("blob:") || u.startsWith("data:")) return NAVEGADOR_OBRIGATORIO;
        if (modo == null || MODO_NAVEGADOR.equals(modo)) return NAVEGADOR;
        if (precisaLogin) return AVISAR_LOGIN;
        if (MODO_PERGUNTAR.equals(modo)) return PERGUNTAR;
        if (MODO_APLICATIVO.equals(modo)) return APLICATIVO;
        return NAVEGADOR;
    }

    public static boolean modoValido(String modo) {
        return MODO_NAVEGADOR.equals(modo) || MODO_PERGUNTAR.equals(modo)
                || MODO_APLICATIVO.equals(modo);
    }
}
