package br.lucas.navegadordinamico;

import java.util.Calendar;

/**
 * Lógica pura da verificação de idade e da busca segura.
 *
 * Proteção de verdade, cuidando da LGPD: a data de nascimento é
 * conferida só no aparelho e NÃO fica guardada; guardamos apenas o
 * resultado "maior de idade verificado" com a data da verificação.
 * Nunca selfie, nunca foto do rosto, nunca cartão, nunca documento:
 * quem confere a biometria (facial ou digital) é o próprio Android.
 */
public final class VerificacaoIdade {
    private VerificacaoIdade() { }

    public static final long DIA_MS = 24L * 60 * 60 * 1000;

    /** Idade completa em anos na data de referência. -1 se inválida. */
    public static int idadeEm(int dia, int mes, int ano, Calendar hoje) {
        if (ano < 1900 || ano > hoje.get(Calendar.YEAR)) return -1;
        if (mes < 1 || mes > 12 || dia < 1 || dia > 31) return -1;
        Calendar nascimento = Calendar.getInstance();
        nascimento.setLenient(false);
        try {
            nascimento.set(ano, mes - 1, dia, 0, 0, 0);
            nascimento.getTimeInMillis();
        } catch (Exception e) {
            return -1;
        }
        int idade = hoje.get(Calendar.YEAR) - ano;
        int mesHoje = hoje.get(Calendar.MONTH) + 1;
        int diaHoje = hoje.get(Calendar.DAY_OF_MONTH);
        if (mesHoje < mes || (mesHoje == mes && diaHoje < dia)) idade--;
        return idade;
    }

    public static boolean maiorDeIdade(int dia, int mes, int ano, Calendar hoje) {
        return idadeEm(dia, mes, ano, hoje) >= 18;
    }

    // Resultados da conferência da data, para a tela explicar direito
    // em vez de recusar tudo com a mesma mensagem.
    public static final int DATA_MAIOR = 0;
    public static final int DATA_MENOR = 1;
    public static final int DATA_FUTURA = 2;
    public static final int DATA_INVALIDA = 3;

    /**
     * Confere dia/mês/ano separados (como a tela pede, um campo para
     * cada parte, sem depender de barra, traço ou ponto). Data
     * impossível (31 de fevereiro) e data futura são recusadas com
     * motivo próprio; menor de 18 continua bloqueado.
     */
    public static int conferirData(int dia, int mes, int ano, Calendar hoje) {
        if (ano < 1900 || mes < 1 || mes > 12 || dia < 1 || dia > 31)
            return DATA_INVALIDA;
        Calendar nascimento = Calendar.getInstance();
        nascimento.clear();
        nascimento.setLenient(false);
        try {
            nascimento.set(ano, mes - 1, dia, 0, 0, 0);
            nascimento.getTimeInMillis();
        } catch (Exception e) {
            return DATA_INVALIDA;
        }
        int anoHoje = hoje.get(Calendar.YEAR);
        int mesHoje = hoje.get(Calendar.MONTH) + 1;
        int diaHoje = hoje.get(Calendar.DAY_OF_MONTH);
        if (ano > anoHoje || (ano == anoHoje && (mes > mesHoje
                || (mes == mesHoje && dia > diaHoje))))
            return DATA_FUTURA;
        return idadeEm(dia, mes, ano, hoje) >= 18 ? DATA_MAIOR : DATA_MENOR;
    }

    /**
     * A liberação vale? Precisa ter verificado, não ter expirado e,
     * se a pessoa escolheu "ao fechar", a sessão atual precisa ser a
     * mesma da verificação. Vale igual na aba anônima: sem brecha.
     */
    public static boolean liberado(boolean verificado, long verificadoEm,
                                   int validadeDias, long agora,
                                   boolean mesmaSessao) {
        if (!verificado || verificadoEm <= 0) return false;
        // Permanente (validade -1): vale sem vencer, até a pessoa
        // desligar com biometria/PIN na tela. Só existe depois da
        // verificação completa, pois exige verificado=true.
        if (validadeDias < 0) return true;
        if (validadeDias == 0) return mesmaSessao;
        return agora - verificadoEm < validadeDias * DIA_MS;
    }

    /** Busca segura ligada enquanto não houver maioridade verificada. */
    public static boolean buscaSeguraLigada(boolean verificado, long verificadoEm,
                                            int validadeDias, long agora,
                                            boolean mesmaSessao) {
        return !liberado(verificado, verificadoEm, validadeDias, agora, mesmaSessao);
    }

    /** Parâmetro de busca segura de cada motor. */
    public static String parametroBuscaSegura(String motorId) {
        if (motorId == null) return "";
        switch (motorId) {
            case "google": return "&safe=active";
            case "bing": return "&adlt=strict";
            case "duckduckgo": return "&kp=1";
            case "brave": return "&safesearch=strict";
            case "yahoo": return "&vm=r";
            case "ecosia": return "&safesearch=strict";
            case "startpage": return "&familyfilter=1";
            case "mojeek": return "&safe=1";
            default: return "";
        }
    }

    private static final String[] DOMINIOS_ADULTOS = {
            "pornhub.", "xvideos.", "xnxx.", "redtube.", "youporn.",
            "xhamster.", "onlyfans.", "chaturbate.", "spankbang.",
            "xvideos2.", "porntrex.", "eporner.", "tube8.", "beeg.",
            "motherless.", "fapello.", "coomer.", "kemono.", "rule34.",
            "e621.", "gelbooru.", "danbooru.", "nhentai.", "hanime.",
            "brazzers.", "bangbros.", "realitykings.", "naughtyamerica.",
            "mofos.", "digitalplayground.", "twistys.", "babes.",
            "playboy.", "penthouse.", "hustler.", "adultfriendfinder.",
            "ashleymadison.", "camsoda.", "myfreecams.", "livejasmin.",
            "stripchat.", "bongacams.", "flirt4free.", "imlive.",
            "streamate.", "xlovecam.", "sex.com", "porn.com",
            "xxx.", "adult.", "cam4.", "camster.", "jerkmate.",
            "fansly.", "manyvids.", "clips4sale.", "iwantclips."
    };

    /** O endereço é de site adulto conhecido? */
    public static boolean siteAdulto(String url) {
        if (url == null) return false;
        String host = LoginGoogle.hostDe(url);
        if (host == null) return false;
        host = host.toLowerCase();
        for (String dominio : DOMINIOS_ADULTOS) {
            if (host.startsWith(dominio) || host.contains("." + dominio)) return true;
        }
        return false;
    }

    /** Pode abrir? Adulto só com maioridade verificada e válida. */
    public static boolean podeAbrir(String url, boolean verificado,
                                    long verificadoEm, int validadeDias,
                                    long agora, boolean mesmaSessao) {
        if (!siteAdulto(url)) return true;
        return liberado(verificado, verificadoEm, validadeDias, agora, mesmaSessao);
    }
}
