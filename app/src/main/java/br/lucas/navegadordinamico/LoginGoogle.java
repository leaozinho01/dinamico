package br.lucas.navegadordinamico;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Identidade coerente do navegador e cuidado com páginas de login sensíveis
 * (v1.2.3). Lógica pura, sem Android, para poder testar fora do aparelho.
 *
 * O que estava acontecendo: o Google recusa login dentro de WebView embutida
 * ("Esse navegador ou app pode não ser seguro"). Ele reconhece a WebView por
 * vários sinais juntos: marca "; wv" e "Version/4.0" no User-Agent, versão de
 * Chrome velha ou misturada, Client Hints (Sec-CH-UA) dizendo "Android
 * WebView", cabeçalho X-Requested-With com o nome do aplicativo e páginas de
 * login alteradas por injeções do próprio navegador (tema escuro, scripts de
 * extensões, pontes JavaScript expostas, bloqueio de anúncios).
 *
 * O que dá para corrigir legitimamente aqui: User-Agent de Chrome Android
 * coerente com o motor instalado e com o aparelho, Client Hints coerentes
 * nos pedidos que o próprio navegador faz, e nenhuma injeção/alteração nas
 * páginas de login. O que o Android não deixa mudar numa WebView embutida
 * (X-Requested-With e os Client Hints que o motor manda sozinho) continua
 * existindo; se o Google bloquear mesmo assim, o navegador oferece abrir o
 * login numa aba personalizada do Chrome, sem pedir senha fora da página
 * oficial do Google.
 */
public final class LoginGoogle {

    private LoginGoogle() { }

    /** Endereços de entrada que nunca devem ser alterados pelo navegador. */
    private static final String[] HOSTS_LOGIN_SENSIVEL = {
            "accounts.google.com",
            "accounts.youtube.com",
            "login.microsoftonline.com",
            "login.live.com",
            "appleid.apple.com",
            "idmsa.apple.com",
    };

    private static final Pattern PADRAO_CHROME =
            Pattern.compile("Chrome/(\\d+)\\.(\\d+)\\.(\\d+)\\.(\\d+)");
    private static final Pattern PADRAO_ANDROID =
            Pattern.compile("Android\\s+([0-9]+(?:\\.[0-9]+)*)");

    /** Extrai o host (minúsculo, sem porta) de um endereço, ou "". */
    public static String hostDe(String url) {
        if (url == null) return "";
        String u = url.trim();
        int i = u.indexOf("://");
        if (i < 0) return "";
        u = u.substring(i + 3);
        int fim = u.length();
        for (int k = 0; k < u.length(); k++) {
            char c = u.charAt(k);
            if (c == '/' || c == '?' || c == '#') { fim = k; break; }
        }
        u = u.substring(0, fim);
        int arroba = u.lastIndexOf('@');
        if (arroba >= 0) u = u.substring(arroba + 1);
        int doisPontos = u.indexOf(':');
        if (doisPontos >= 0) u = u.substring(0, doisPontos);
        return u.toLowerCase();
    }

    /** Verdadeiro para páginas de login que não podem receber injeção alguma. */
    public static boolean paginaDeLoginSensivel(String url) {
        String host = hostDe(url);
        if (host.isEmpty()) return false;
        for (String sensivel : HOSTS_LOGIN_SENSIVEL) {
            if (host.equals(sensivel) || host.endsWith("." + sensivel)) {
                return true;
            }
        }
        return false;
    }

    /** Verdadeiro se o pedido é para um endereço de login sensível. */
    public static boolean pedidoParaLoginSensivel(String urlPedido,
                                                  String urlPagina) {
        return paginaDeLoginSensivel(urlPedido)
                || paginaDeLoginSensivel(urlPagina);
    }

    /**
     * Monta o User-Agent de Chrome Android coerente: mesma versão de Chrome
     * do motor WebView instalado (lida do UA padrão do aparelho), mesma
     * versão de Android e modelo real do aparelho, sem "; wv" e sem
     * "Version/4.0". Se não der para ler o padrão, só limpa as marcas.
     */
    public static String userAgentChromeAndroid(String uaPadraoMotor,
                                                String versaoAndroid,
                                                String modeloAparelho) {
        String versaoChrome = versaoChromeDe(uaPadraoMotor);
        if (versaoChrome == null) {
            if (uaPadraoMotor == null) return null;
            return uaPadraoMotor.replace("; wv", "")
                    .replace("Version/4.0 ", "");
        }
        String android = versaoAndroid;
        if (android == null || android.trim().isEmpty()) {
            android = versaoAndroidDe(uaPadraoMotor);
        }
        if (android == null || android.trim().isEmpty()) android = "10";
        String modelo = modeloAparelho == null ? "" : modeloAparelho.trim();
        // Modelo com parênteses/ponto e vírgula quebraria o formato do UA.
        modelo = modelo.replace("(", " ").replace(")", " ")
                .replace(";", " ").replaceAll("\\s+", " ").trim();
        StringBuilder ua = new StringBuilder();
        ua.append("Mozilla/5.0 (Linux; Android ").append(android.trim());
        if (!modelo.isEmpty()) ua.append("; ").append(modelo);
        ua.append(") AppleWebKit/537.36 (KHTML, like Gecko) Chrome/")
                .append(versaoChrome).append(" Mobile Safari/537.36");
        return ua.toString();
    }

    /** User-Agent de computador com a mesma versão de Chrome do motor. */
    public static String userAgentDesktop(String uaPadraoMotor) {
        String versaoChrome = versaoChromeDe(uaPadraoMotor);
        if (versaoChrome == null) versaoChrome = "131.0.0.0";
        return "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 "
                + "(KHTML, like Gecko) Chrome/" + versaoChrome
                + " Safari/537.36";
    }

    /** Versão completa do Chrome ("131.0.6778.200") lida de um UA, ou null. */
    public static String versaoChromeDe(String ua) {
        if (ua == null) return null;
        Matcher m = PADRAO_CHROME.matcher(ua);
        if (!m.find()) return null;
        return m.group(1) + "." + m.group(2) + "." + m.group(3) + "."
                + m.group(4);
    }

    /** Versão principal do Chrome (ex.: "131") lida de um UA, ou null. */
    public static String versaoPrincipalChromeDe(String ua) {
        if (ua == null) return null;
        Matcher m = PADRAO_CHROME.matcher(ua);
        return m.find() ? m.group(1) : null;
    }

    private static String versaoAndroidDe(String ua) {
        if (ua == null) return null;
        Matcher m = PADRAO_ANDROID.matcher(ua);
        return m.find() ? m.group(1) : null;
    }

    /**
     * Client Hints coerentes com o User-Agent, para os pedidos que o próprio
     * navegador faz (baixar arquivo, buscar ícone). Os pedidos da WebView em
     * si mandam os hints do motor, que o Android não deixa trocar sem
     * biblioteca externa; aqui pelo menos nada nosso contradiz o UA.
     */
    public static Map<String, String> clientHints(String ua,
                                                  boolean celular) {
        Map<String, String> hints = new LinkedHashMap<>();
        String principal = versaoPrincipalChromeDe(ua);
        if (principal == null) return hints;
        hints.put("Sec-CH-UA", "\"Chromium\";v=\"" + principal
                + "\", \"Google Chrome\";v=\"" + principal
                + "\", \"Not-A.Brand\";v=\"24\"");
        hints.put("Sec-CH-UA-Mobile", celular ? "?1" : "?0");
        hints.put("Sec-CH-UA-Platform",
                celular ? "\"Android\"" : "\"Linux\"");
        return hints;
    }

    /**
     * Detecta a página em que o Google recusa o login por ser WebView
     * embutida, pelo endereço (…/signin/rejected, deniedsigninrejected) ou
     * pelo título da página em português/inglês.
     */
    public static boolean paginaDeBloqueioDoGoogle(String url,
                                                   String titulo) {
        String host = hostDe(url);
        boolean hostGoogle = host.equals("accounts.google.com")
                || host.endsWith(".accounts.google.com")
                || host.equals("accounts.youtube.com");
        if (!hostGoogle) return false;
        String u = url == null ? "" : url.toLowerCase();
        if (u.contains("deniedsigninrejected")
                || u.contains("/signin/rejected")
                || u.contains("signinrejected")) {
            return true;
        }
        if (titulo == null) return false;
        String t = titulo.toLowerCase();
        return t.contains("não foi possível fazer o login")
                || t.contains("nao foi possivel fazer o login")
                || t.contains("couldn't sign you in")
                || t.contains("couldn’t sign you in")
                || t.contains("browser or app may not be secure")
                || t.contains("navegador ou app pode não ser seguro");
    }

    /**
     * Endereço seguro para abrir o login do Google fora da WebView: só
     * aceita https em accounts.google.com; qualquer outra coisa vira a
     * página oficial de entrada.
     */
    public static String enderecoSeguroLoginGoogle(String url) {
        String host = hostDe(url);
        if (url != null && url.toLowerCase().startsWith("https://")
                && (host.equals("accounts.google.com")
                || host.endsWith(".accounts.google.com"))) {
            return url;
        }
        return "https://accounts.google.com/";
    }

    /** Texto do aviso mostrado quando o Google bloqueia o login aqui. */
    public static String textoAvisoBloqueio() {
        return "O Google não deixou entrar na conta por dentro deste "
                + "navegador. Isso acontece porque ele reconhece que a "
                + "página está dentro de um aplicativo (WebView embutida) e, "
                + "por segurança, ele só aceita o login em navegador "
                + "completo, como o Chrome.\n\n"
                + "Toque no botão abaixo para entrar na sua conta Google "
                + "pelo Chrome, na página oficial do Google. Nunca digite "
                + "sua senha fora da página oficial do Google.\n\n"
                + "Aviso honesto: entrar pelo Chrome não traz a sessão "
                + "para dentro deste navegador automaticamente; são "
                + "navegadores separados. Os outros sites continuam "
                + "funcionando aqui normalmente.";
    }
}
