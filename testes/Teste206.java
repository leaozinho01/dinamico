import br.lucas.navegadordinamico.ProtecaoGolpes;

/**
 * Testes da 2.0.6: falso positivo no domínio oficial do Google
 * (print do Lucas: accounts.google.com.br/accounts/SetSID com
 * parâmetros gigantes acusado de golpe) e diálogo com endereço curto.
 */
public class Teste206 {
    private static int passaram = 0, falharam = 0;
    private static void verificar(String nome, boolean condicao) {
        if (condicao) { passaram++; System.out.println("  OK   " + nome); }
        else { falharam++; System.out.println("  FALHOU " + nome); }
    }
    private static boolean alerta(String url) {
        return ProtecaoGolpes.analisar(url).suspeito();
    }
    public static void main(String[] args) {
        String sid = "ALWU2cs7VYDQBpCO2YyaQVLnqV3m6WwB0gcz4V97pzFa3Icp"
                + "xC1xtDVuBNC8EjsBbkoNduO16z8GafGRMTcWwIm0UIVOnhH8jv6x9ZwL"
                + "cMbWv81FiUZ nC7D6ufGbh...".replace(" ", "");
        // O caso exato do print: oficial, não alerta
        verificar("accounts.google.com.br/SetSID longo NÃO alerta",
                !alerta("https://accounts.google.com.br/accounts/SetSID?ssdc=1&sidt=" + sid));
        verificar("accounts.google.com NÃO alerta",
                !alerta("https://accounts.google.com/v3/signin?continue=" + sid));
        verificar("youtube.com NÃO alerta",
                !alerta("https://www.youtube.com/watch?v=abc&list=" + sid));
        verificar("m.youtube.com NÃO alerta",
                !alerta("https://m.youtube.com/"));
        verificar("gmail.com NÃO alerta",
                !alerta("https://mail.google.com/mail/u/0/#inbox"));
        verificar("google.com.br NÃO alerta",
                !alerta("https://www.google.com.br/search?q=tempo"));
        verificar("google.co.uk NÃO alerta",
                !alerta("https://www.google.co.uk/"));
        verificar("facebook.com.br NÃO alerta",
                !alerta("https://www.facebook.com.br/login"));
        verificar("instagram.com NÃO alerta",
                !alerta("https://www.instagram.com/accounts/login/"));
        verificar("login.microsoftonline.com NÃO alerta",
                !alerta("https://login.microsoftonline.com/common/oauth2/authorize?client_id=" + sid));
        verificar("appleid.apple.com NÃO alerta",
                !alerta("https://appleid.apple.com/auth/authorize?client_id=" + sid));
        verificar("nubank.com.br NÃO alerta",
                !alerta("https://nubank.com.br/"));
        verificar("gov.br NÃO alerta",
                !alerta("https://www.gov.br/inss/pt-br"));
        verificar("endereço longo qualquer em site comum não alerta só pelo tamanho",
                !alerta("https://exemplo.com.br/pagina?token=" + sid + sid));

        // Golpe de verdade continua alertando
        verificar("g00gle.com alerta", alerta("https://g00gle.com/login"));
        verificar("faceb00k.com alerta", alerta("https://faceb00k.com/login"));
        verificar("google.com@evil.com alerta",
                alerta("https://google.com@evil.com/login"));
        verificar("google.com.golpe.xyz alerta",
                alerta("https://google.com.golpe.xyz/login"));
        verificar("google.golpe.com alerta",
                alerta("https://google.golpe.com/login"));
        verificar("google-login.com alerta",
                alerta("https://google-login.com/"));
        verificar("google.xyz NÃO é oficial e alerta",
                alerta("https://google.xyz/login"));
        verificar("nubank-premio.com alerta",
                alerta("https://nubank-premio.com/resgate"));
        verificar("xn-- disfarçado alerta",
                alerta("https://xn--gogle-jva.com/login"));
        verificar("sem https pedindo senha alerta",
                alerta("http://exemplo.com/login-senha"));

        // Endereço curto para diálogo
        String longo = "https://accounts.google.com.br/accounts/SetSID?ssdc=1&sidt=" + sid;
        String curto = ProtecaoGolpes.enderecoCurto(longo);
        verificar("endereço curto sem parâmetros de sessão",
                curto.equals("accounts.google.com.br/accounts/SetSID"));
        verificar("endereço curto tem no máximo 71 caracteres",
                ProtecaoGolpes.enderecoCurto(
                        "https://exemplo.com/" + sid + sid).length() <= 71);
        verificar("domínio principal do SetSID é google.com.br",
                ProtecaoGolpes.dominioPrincipal(longo).equals("google.com.br"));
        verificar("domínio principal de g00gle.com é g00gle.com",
                ProtecaoGolpes.dominioPrincipal("https://g00gle.com/login")
                        .equals("g00gle.com"));

        System.out.println(passaram + "/" + (passaram + falharam) + " testes passaram");
        if (falharam > 0) System.exit(1);
    }
}
