import br.lucas.navegadordinamico.LoginGoogle;

import java.util.Map;

/** Testes da v1.2.3: login do Google, identidade coerente e zero injeção. */
public class Teste123 {
    private static int passaram = 0;
    private static int falharam = 0;

    private static void verificar(String nome, boolean condicao) {
        if (condicao) {
            passaram++;
            System.out.println("  OK   " + nome);
        } else {
            falharam++;
            System.out.println("  FALHOU " + nome);
        }
    }

    public static void main(String[] args) {
        System.out.println("== Identidade coerente ==");
        String uaMotor = "Mozilla/5.0 (Linux; Android 15; 23129RA5FL "
                + "Build/AP3A.240905.015.A2; wv) AppleWebKit/537.36 "
                + "(KHTML, like Gecko) Version/4.0 Chrome/131.0.6778.200 "
                + "Mobile Safari/537.36";
        String ua = LoginGoogle.userAgentChromeAndroid(uaMotor, "15",
                "23129RA5FL");
        verificar("UA sem marca de WebView",
                ua != null && !ua.contains("; wv")
                        && !ua.contains("Version/4.0"));
        verificar("UA com a versão de Chrome do motor instalado",
                ua.contains("Chrome/131.0.6778.200"));
        verificar("UA com Android e modelo reais do aparelho",
                ua.contains("Android 15; 23129RA5FL")
                        && ua.endsWith("Mobile Safari/537.36"));
        String uaNovo = LoginGoogle.userAgentChromeAndroid(
                uaMotor.replace("Chrome/131.0.6778.200",
                        "Chrome/140.0.7339.51"), "15", "23129RA5FL");
        verificar("UA acompanha motor mais novo, sem versão velha fixa",
                uaNovo.contains("Chrome/140.0.7339.51")
                        && !uaNovo.contains("131"));
        verificar("UA de computador com a mesma versão do motor",
                LoginGoogle.userAgentDesktop(uaMotor)
                        .contains("Chrome/131.0.6778.200")
                        && !LoginGoogle.userAgentDesktop(uaMotor)
                                .contains("Mobile"));
        verificar("modelo estranho não quebra o UA",
                !LoginGoogle.userAgentChromeAndroid(uaMotor, "15",
                        "Modelo (X); Y").contains("(X);"));
        verificar("sem UA do motor não inventa identidade",
                LoginGoogle.userAgentChromeAndroid(null, "15", "X") == null);

        Map<String, String> hints = LoginGoogle.clientHints(ua, true);
        verificar("Client Hints coerentes com o UA (celular)",
                "\"Chromium\";v=\"131\"".equals(
                        hints.get("Sec-CH-UA").split(",")[0])
                        && hints.get("Sec-CH-UA").contains(
                                "\"Google Chrome\";v=\"131\"")
                        && "?1".equals(hints.get("Sec-CH-UA-Mobile"))
                        && "\"Android\"".equals(
                                hints.get("Sec-CH-UA-Platform")));
        Map<String, String> hintsPc = LoginGoogle.clientHints(
                LoginGoogle.userAgentDesktop(uaMotor), false);
        verificar("Client Hints coerentes com o UA (computador)",
                "?0".equals(hintsPc.get("Sec-CH-UA-Mobile"))
                        && "\"Linux\"".equals(
                                hintsPc.get("Sec-CH-UA-Platform")));
        verificar("Client Hints nunca dizem Android WebView",
                !hints.toString().contains("WebView")
                        && !hintsPc.toString().contains("WebView"));

        System.out.println("== Zero injeção no login sensível ==");
        verificar("accounts.google.com é login sensível",
                LoginGoogle.paginaDeLoginSensivel(
                        "https://accounts.google.com/signin/v2/identifier"));
        verificar("accounts.youtube.com é login sensível",
                LoginGoogle.paginaDeLoginSensivel(
                        "https://accounts.youtube.com/accounts/SetSID"));
        verificar("outros logins sensíveis protegidos",
                LoginGoogle.paginaDeLoginSensivel(
                        "https://login.microsoftonline.com/common/oauth2")
                        && LoginGoogle.paginaDeLoginSensivel(
                                "https://appleid.apple.com/auth/authorize")
                        && LoginGoogle.paginaDeLoginSensivel(
                                "https://login.live.com/oauth20_authorize.srf"));
        verificar("site comum não é login sensível",
                !LoginGoogle.paginaDeLoginSensivel(
                        "https://www.youtube.com/watch?v=abc")
                        && !LoginGoogle.paginaDeLoginSensivel(
                                "https://mail.google.com/mail/u/0/")
                        && !LoginGoogle.paginaDeLoginSensivel(
                                "https://chromewebstore.google.com/"));
        verificar("endereço parecido não engana",
                !LoginGoogle.paginaDeLoginSensivel(
                        "https://accounts.google.com.evil.com/")
                        && !LoginGoogle.paginaDeLoginSensivel(
                                "https://evil.com/accounts.google.com"));
        verificar("pedido dentro da página de login também intacto",
                LoginGoogle.pedidoParaLoginSensivel(
                        "https://www.gstatic.com/accounts/abc.js",
                        "https://accounts.google.com/signin")
                        && LoginGoogle.pedidoParaLoginSensivel(
                                "https://accounts.google.com/favicon.ico",
                                "https://www.google.com/"));
        verificar("host lido sem porta nem usuário",
                "accounts.google.com".equals(LoginGoogle.hostDe(
                        "https://user@accounts.google.com:443/signin?x=1")));

        System.out.println("== Bloqueio do Google e ajuda ==");
        verificar("detecta bloqueio pelo endereço",
                LoginGoogle.paginaDeBloqueioDoGoogle(
                        "https://accounts.google.com/signin/rejected?x=1",
                        "Entrar")
                        && LoginGoogle.paginaDeBloqueioDoGoogle(
                                "https://accounts.google.com/deniedsigninrejected",
                                ""));
        verificar("detecta bloqueio pelo título do print do Lucas",
                LoginGoogle.paginaDeBloqueioDoGoogle(
                        "https://accounts.google.com/v3/signin/identifier",
                        "Não foi possível fazer o login"));
        verificar("página normal de login não é bloqueio",
                !LoginGoogle.paginaDeBloqueioDoGoogle(
                        "https://accounts.google.com/v3/signin/identifier",
                        "Fazer login – Contas do Google"));
        verificar("título igual fora do Google não dispara",
                !LoginGoogle.paginaDeBloqueioDoGoogle(
                        "https://exemplo.com/login",
                        "Não foi possível fazer o login"));
        verificar("endereço seguro só aceita Google oficial",
                "https://accounts.google.com/".equals(
                        LoginGoogle.enderecoSeguroLoginGoogle(
                                "https://evil.com/phishing"))
                        && "https://accounts.google.com/".equals(
                                LoginGoogle.enderecoSeguroLoginGoogle(
                                        "http://accounts.google.com/"))
                        && LoginGoogle.enderecoSeguroLoginGoogle(
                                "https://accounts.google.com/signin")
                                .endsWith("/signin"));
        verificar("aviso honesto sobre sessão do Chrome",
                LoginGoogle.textoAvisoBloqueio().contains(
                        "não traz a sessão")
                        && LoginGoogle.textoAvisoBloqueio().contains(
                                "Nunca digite sua senha fora da página "
                                        + "oficial do Google"));

        System.out.println("Resultado: " + passaram + " passaram, "
                + falharam + " falharam");
        if (falharam > 0) System.exit(1);
    }
}
