package br.lucas.navegadordinamico;

import java.util.ArrayList;
import java.util.List;

/**
 * Lógica pura de detecção de fraude, golpes e spam.
 *
 * Avisa antes de abrir site suspeito, explicando o motivo em
 * português simples: endereço parecido com banco/loja/governo mas
 * diferente, sem cadeado pedindo senha/pagamento, promessa de
 * prêmio/dinheiro fácil, pedido de código, download perigoso.
 * Não envia dado pessoal nenhum: a conferência é no aparelho.
 */
public final class ProtecaoGolpes {
    private ProtecaoGolpes() { }

    public static final class Resultado {
        public final List<String> motivos = new ArrayList<>();
        public boolean suspeito() { return !motivos.isEmpty(); }
        public String motivosTexto() {
            StringBuilder sb = new StringBuilder();
            for (String m : motivos) sb.append("• ").append(m).append("\n");
            return sb.toString().trim();
        }
    }

    /** Marcas conhecidas: nome -> domínio verdadeiro. */
    private static final String[][] MARCAS = {
            {"google", "google.com"}, {"youtube", "youtube.com"},
            {"gmail", "gmail.com"}, {"facebook", "facebook.com"},
            {"instagram", "instagram.com"}, {"whatsapp", "whatsapp.com"},
            {"mercadolivre", "mercadolivre.com.br"},
            {"mercadopago", "mercadopago.com.br"},
            {"shopee", "shopee.com.br"}, {"amazon", "amazon.com.br"},
            {"nubank", "nubank.com.br"}, {"itau", "itau.com.br"},
            {"bradesco", "bradesco.com.br"}, {"santander", "santander.com.br"},
            {"caixa", "caixa.gov.br"}, {"bancodobrasil", "bb.com.br"},
            {"bb", "bb.com.br"}, {"pix", "bcb.gov.br"},
            {"gov", "gov.br"}, {"inss", "inss.gov.br"},
            {"correios", "correios.com.br"}, {"netflix", "netflix.com"},
            {"spotify", "spotify.com"}, {"microsoft", "microsoft.com"},
            {"apple", "apple.com"}, {"paypal", "paypal.com"},
            {"picpay", "picpay.com"}, {"inter", "bancointer.com.br"},
            {"c6bank", "c6bank.com.br"}, {"pagbank", "pagbank.com.br"},
            {"recargapay", "recargapay.com.br"}, {"claro", "claro.com.br"},
            {"vivo", "vivo.com.br"}, {"tim", "tim.com.br"},
            {"oi", "oi.com.br"}, {"magazineluiza", "magazineluiza.com.br"},
            {"americanas", "americanas.com.br"}, {"casasbahia", "casasbahia.com.br"},
            {"steam", "steampowered.com"}, {"epicgames", "epicgames.com"},
            {"roblox", "roblox.com"}, {"tiktok", "tiktok.com"},
            {"telegram", "telegram.org"}, {"binance", "binance.com"},
    };

    /**
     * Outros domínios oficiais das mesmas empresas (serviços e finais
     * de país). Sem isto, accounts.google.com.br era acusado de golpe
     * só porque a lista só tinha google.com (print do Lucas, 2.0.5).
     */
    private static final String[] DOMINIOS_OFICIAIS = {
            "google.com.br", "google.co.uk", "google.com.ar",
            "google.com.mx", "google.com.co", "google.com.pe",
            "google.com.cl", "google.de", "google.fr", "google.es",
            "google.it", "google.ca", "google.com.au", "google.co.jp",
            "googlemail.com", "googleusercontent.com", "gstatic.com",
            "googleapis.com", "youtube.com.br", "youtu.be", "ytimg.com",
            "facebook.com.br", "fb.com", "fbcdn.net",
            "instagram.com.br", "cdninstagram.com", "whatsapp.net",
            "microsoft.com.br", "live.com", "outlook.com", "office.com",
            "microsoftonline.com", "windows.net", "apple.com.br",
            "icloud.com", "amazon.com", "amazon.com.mx",
            "netflix.com.br", "spotify.com.br", "paypal.com.br",
            "mercadolivre.com", "mercadolibre.com.br",
            "mercadolibre.com.ar", "mercadolibre.com.mx",
            "mercadopago.com", "shopee.com", "steamcommunity.com",
            "steamstatic.com", "tiktok.com.br", "telegram.me",
            "binance.com.br", "nubank.com", "itau.com",
            "santander.com", "bradesco.com", "correios.com",
            "gov.br", "bcb.gov.br", "bb.com.br", "caixa.gov.br"
    };

    /** Marcas cujo domínio oficial também existe com final de país. */
    private static final String[] MARCAS_COM_PAIS = {
            "google", "youtube", "facebook", "instagram", "whatsapp",
            "mercadolivre", "mercadopago", "shopee", "amazon", "nubank",
            "itau", "bradesco", "santander", "correios", "netflix",
            "spotify", "microsoft", "apple", "paypal", "picpay",
            "c6bank", "pagbank", "recargapay", "claro", "vivo",
            "magazineluiza", "americanas", "casasbahia", "epicgames",
            "roblox", "tiktok", "telegram", "binance"
    };

    private static final String[] FINAIS_ESTRANHOS = {
            ".xyz", ".top", ".click", ".link", ".online", ".site",
            ".fun", ".buzz", ".work", ".live", ".shop", ".store",
            ".vip", ".cc", ".tk", ".ml", ".ga", ".cf", ".gq"
    };

    private static final String[] PALAVRAS_GOLPE = {
            "premio", "prêmio", "ganhou", "vencedor", "sorteio-gratis",
            "dinheiro-facil", "dinheirofacil", "renda-extra-garantida",
            "pix-gratis", "pixgratis", "bonus-gratis", "resgate-agora",
            "verifique-seu-codigo", "codigo-de-verificacao",
            "conta-bloqueada", "conta-suspensa", "atualize-seu-cadastro",
            "confirmar-pix", "liberar-pix", "saque-disponivel",
            "iphone-gratis", "celular-gratis", "presente-gratis"
    };

    public static Resultado analisar(String url) {
        Resultado r = new Resultado();
        if (url == null) return r;
        String host = LoginGoogle.hostDe(url);
        if (host == null || host.isEmpty()) return r;
        host = host.toLowerCase();
        // Só host e caminho entram na conferência: os parâmetros depois
        // do "?" são códigos de sessão/redirecionamento (o SetSID do
        // Google tem centenas de caracteres) e endereço longo de login
        // não é sinal de golpe por si só.
        String semParametros = url;
        int interrogacao = semParametros.indexOf('?');
        if (interrogacao >= 0) semParametros = semParametros.substring(0, interrogacao);
        int cerquilha = semParametros.indexOf('#');
        if (cerquilha >= 0) semParametros = semParametros.substring(0, cerquilha);
        String urlMinuscula = semParametros.toLowerCase();
        boolean https = url.toLowerCase().startsWith("https://");

        // Domínio oficial conhecido (inclusive com final de país, como
        // accounts.google.com.br): nunca acusar de golpe.
        if (ehDominioOficial(host)) return r;

        // Nome escondido antes do @: google.com@evil.com parece Google,
        // mas o site de verdade é o que vem depois do @.
        int esquema = url.indexOf("://");
        if (esquema >= 0) {
            String autoridade = url.substring(esquema + 3);
            int fimAutoridade = autoridade.length();
            for (int k = 0; k < autoridade.length(); k++) {
                char c = autoridade.charAt(k);
                if (c == '/' || c == '?' || c == '#') { fimAutoridade = k; break; }
            }
            autoridade = autoridade.substring(0, fimAutoridade);
            int arroba = autoridade.lastIndexOf('@');
            if (arroba > 0) {
                String antesDoArroba = autoridade.substring(0, arroba).toLowerCase();
                if (antesDoArroba.contains(".")) {
                    r.motivos.add("O endereço esconde o site de verdade (\""
                            + host + "\") atrás de um nome bonito antes do @. "
                            + "Isso é truque clássico de página falsa.");
                }
            }
        }

        String rotuloPrincipal = rotuloPrincipal(host);
        String dominioPrincipal = dominioPrincipalDeHost(host);
        // Rótulos antes do domínio principal: em google.com.golpe.xyz
        // são "google" e "com"; em accounts.google.com.br o domínio
        // principal é google.com.br e já voltou como oficial acima.
        String antesDoDominio = host.length() > dominioPrincipal.length()
                ? host.substring(0, host.length() - dominioPrincipal.length() - 1)
                : "";
        for (String[] marca : MARCAS) {
            String nome = marca[0];
            // Marca como subdomínio de outro dono: google.com.golpe.xyz,
            // google.golpe.com, facebook.login-falso.com
            boolean marcaAntes = false;
            if (!antesDoDominio.isEmpty()) {
                for (String rotulo : antesDoDominio.split("\\.")) {
                    if (rotulo.equals(nome)) { marcaAntes = true; break; }
                }
            }
            if (marcaAntes) {
                r.motivos.add("O endereço usa o nome \"" + nome
                        + "\", mas não é o site verdadeiro (" + marca[1] + ").");
                break;
            }
            // Marca grudada com hífen no domínio de outro dono:
            // google-login.com, login-facebook.com
            if (nome.length() >= 5
                    && (rotuloPrincipal.startsWith(nome + "-")
                    || rotuloPrincipal.endsWith("-" + nome))) {
                r.motivos.add("O endereço usa o nome \"" + nome
                        + "\", mas não é o site verdadeiro (" + marca[1] + ").");
                break;
            }
            // Nome exato da marca, mas final que não é o oficial:
            // google.xyz, facebook.top, nubank.click
            if (rotuloPrincipal.equals(nome) && nome.length() >= 5) {
                r.motivos.add("O endereço usa o nome \"" + nome
                        + "\", mas o final não é o do site verdadeiro ("
                        + marca[1] + ").");
                break;
            }
            // Nome parecido com troca de letra/número: g00gle, faceb00k
            String normalizado = rotuloPrincipal
                    .replace('0', 'o').replace('1', 'l').replace('3', 'e')
                    .replace('4', 'a').replace('5', 's').replace('7', 't');
            if (!rotuloPrincipal.equals(nome)
                    && (normalizado.equals(nome)
                    || distancia(rotuloPrincipal, nome) == 1 && nome.length() >= 5)) {
                r.motivos.add("O endereço \"" + host + "\" é parecido com \""
                        + marca[1] + "\", mas é diferente. Golpistas trocam uma letra ou usam número no lugar de letra.");
                break;
            }
            // Marca grudada com palavra de golpe: nubank-premio, pix-bonus
            if (rotuloPrincipal.contains(nome)
                    && (rotuloPrincipal.contains("premio")
                    || rotuloPrincipal.contains("bonus")
                    || rotuloPrincipal.contains("gratis")
                    || rotuloPrincipal.contains("resgate")
                    || rotuloPrincipal.contains("verificar")
                    || rotuloPrincipal.contains("atualizar"))) {
                r.motivos.add("O endereço mistura o nome \"" + nome
                        + "\" com promessa de prêmio/bônus. Banco e loja de verdade não fazem isso.");
                break;
            }
        }

        if (host.startsWith("xn--") || host.contains(".xn--")) {
            r.motivos.add("O endereço usa letras disfarçadas (código xn--), truque comum para imitar site conhecido.");
        }
        for (String fim : FINAIS_ESTRANHOS) {
            if (host.endsWith(fim) && !r.motivos.isEmpty()) {
                r.motivos.add("O final do endereço (" + fim + ") é muito usado em golpes.");
                break;
            }
        }
        for (String palavra : PALAVRAS_GOLPE) {
            if (urlMinuscula.contains(palavra)) {
                r.motivos.add("O endereço promete prêmio, dinheiro fácil ou pede código/Pix. Isso é sinal clássico de golpe.");
                break;
            }
        }
        if (!https && (urlMinuscula.contains("login") || urlMinuscula.contains("senha")
                || urlMinuscula.contains("pagamento") || urlMinuscula.contains("cartao")
                || urlMinuscula.contains("pix"))) {
            r.motivos.add("O site não tem cadeado de segurança (não é https) e parece pedir senha ou pagamento. Nunca digite senha ou cartão assim.");
        }
        // Endereço só com números (IP) pedindo algo
        if (host.matches("\\d+\\.\\d+\\.\\d+\\.\\d+")) {
            r.motivos.add("O endereço é só números, sem nome de site. Banco, loja e governo não usam endereço assim.");
        }
        return r;
    }

    private static String rotuloPrincipal(String host) {
        String[] partes = host.split("\\.");
        if (partes.length <= 2) return partes[0];
        // www.exemplo.com.br -> exemplo ; login.exemplo.com -> exemplo
        String penultimo = partes[partes.length - 2];
        if (penultimo.equals("com") || penultimo.equals("gov")
                || penultimo.equals("org") || penultimo.equals("net")
                || penultimo.equals("co")) {
            return partes[partes.length - 3];
        }
        return penultimo;
    }

    private static int distancia(String a, String b) {
        int[][] d = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) d[i][0] = i;
        for (int j = 0; j <= b.length(); j++) d[0][j] = j;
        for (int i = 1; i <= a.length(); i++) {
            for (int j = 1; j <= b.length(); j++) {
                int custo = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                d[i][j] = Math.min(Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1),
                        d[i - 1][j - 1] + custo);
            }
        }
        return d[a.length()][b.length()];
    }

    private static final String[] EXTENSOES_PERIGOSAS = {
            ".apk", ".exe", ".msi", ".bat", ".cmd", ".scr", ".com",
            ".pif", ".vbs", ".js", ".jse", ".wsf", ".ps1", ".jar",
            ".dmg", ".pkg", ".deb", ".rpm", ".sh", ".hta", ".lnk"
    };

    /** Aviso para download perigoso; null se parece normal. */
    public static String avisoDownload(String nomeArquivo) {
        if (nomeArquivo == null) return null;
        String nome = nomeArquivo.toLowerCase().trim();
        // Nome enganoso com duas extensões: foto.jpg.apk
        String[] partes = nome.split("\\.");
        if (partes.length >= 3) {
            String penultima = "." + partes[partes.length - 2];
            String ultima = "." + partes[partes.length - 1];
            boolean disfarce = penultima.equals(".jpg") || penultima.equals(".png")
                    || penultima.equals(".pdf") || penultima.equals(".mp4")
                    || penultima.equals(".mp3") || penultima.equals(".doc");
            if (disfarce && ehPerigosa(ultima)) {
                return "O nome do arquivo é enganoso: parece " + penultima
                        + ", mas de verdade é " + ultima + ", que pode instalar programa no telefone.";
            }
        }
        for (String ext : EXTENSOES_PERIGOSAS) {
            if (nome.endsWith(ext)) {
                if (ext.equals(".apk")) {
                    return "Este é um aplicativo de fora da loja oficial (arquivo .apk). Aplicativo assim pode ser golpe, roubar dados ou prender o telefone. Só instale se você confia totalmente em quem mandou.";
                }
                return "Este arquivo (" + ext + ") pode instalar programa ou executar comando no aparelho. Só baixe se você confia totalmente na origem.";
            }
        }
        return null;
    }

    /** Verdadeiro para domínio oficial de marca/empresa conhecida. */
    public static boolean ehDominioOficial(String host) {
        if (host == null || host.isEmpty()) return false;
        host = host.toLowerCase();
        for (String[] marca : MARCAS) {
            if (host.equals(marca[1]) || host.endsWith("." + marca[1]))
                return true;
        }
        for (String oficial : DOMINIOS_OFICIAIS) {
            if (host.equals(oficial) || host.endsWith("." + oficial))
                return true;
        }
        // Marca com final de país: google.com.br, youtube.com.br,
        // facebook.co.uk, netflix.de... O nome principal tem que ser
        // exatamente a marca e o final tem que ser final de país ou
        // comercial conhecido — google.xyz e google.click NÃO entram.
        String dominio = dominioPrincipalDeHost(host);
        String rotulo = rotuloPrincipal(host);
        String sufixo = dominio.length() > rotulo.length()
                ? dominio.substring(rotulo.length() + 1) : "";
        if (!sufixoOficial(sufixo)) return false;
        for (String marca : MARCAS_COM_PAIS) {
            if (rotulo.equals(marca)) return true;
        }
        return false;
    }

    private static boolean sufixoOficial(String sufixo) {
        if (sufixo.equals("com") || sufixo.equals("net")
                || sufixo.equals("org")) return true;
        // com.br, co.uk, com.ar, net.br, org.br, gov.br...
        if (sufixo.matches("(com|co|net|org|gov)\\.[a-z]{2}")) return true;
        // Final de país sozinho: google.de, netflix.fr, apple.co.jp
        // (co.jp cai na regra acima). Finais de golpe (.xyz, .top,
        // .click, .online...) ficam de fora de propósito.
        String[] paises = {"br", "ar", "mx", "co", "pe", "cl", "py",
                "uy", "ve", "de", "fr", "es", "it", "pt", "nl", "ca",
                "au", "jp", "kr", "in", "id", "ph", "vn", "th", "my",
                "sg", "hk", "tw", "nz", "za", "ng", "ke", "eg", "tr",
                "pl", "se", "no", "dk", "fi", "ie", "be", "ch", "at",
                "cz", "hu", "gr", "il", "ae", "sa", "pk", "bd", "lk"};
        for (String pais : paises) if (sufixo.equals(pais)) return true;
        return false;
    }

    private static String dominioPrincipalDeHost(String host) {
        String[] partes = host.split("\\.");
        if (partes.length <= 2) return host;
        String penultimo = partes[partes.length - 2];
        if (penultimo.equals("com") || penultimo.equals("gov")
                || penultimo.equals("org") || penultimo.equals("net")
                || penultimo.equals("co")) {
            return partes[partes.length - 3] + "." + penultimo + "."
                    + partes[partes.length - 1];
        }
        return penultimo + "." + partes[partes.length - 1];
    }

    /** Nome principal do site, para destacar na barra de endereço. */
    public static String dominioPrincipal(String url) {
        String host = LoginGoogle.hostDe(url);
        if (host == null || host.isEmpty()) return "";
        return dominioPrincipalDeHost(host.toLowerCase());
    }

    /**
     * Endereço curto para diálogo: só o começo (site e início do
     * caminho), nunca os parâmetros gigantes de sessão. Diálogo com o
     * endereço inteiro ocupava a tela toda e escondia os botões
     * (print do Lucas na 2.0.5).
     */
    public static String enderecoCurto(String url) {
        if (url == null) return "";
        String host = LoginGoogle.hostDe(url);
        if (host == null || host.isEmpty()) {
            String texto = url.trim();
            return texto.length() > 70 ? texto.substring(0, 70) + "…" : texto;
        }
        String caminho = "";
        int esquema = url.indexOf("://");
        int barra = esquema >= 0 ? url.indexOf('/', esquema + 3) : -1;
        if (barra >= 0) {
            caminho = url.substring(barra);
            int corte = caminho.length();
            int q = caminho.indexOf('?');
            if (q >= 0) corte = Math.min(corte, q);
            int h = caminho.indexOf('#');
            if (h >= 0) corte = Math.min(corte, h);
            caminho = caminho.substring(0, corte);
            if (caminho.equals("/")) caminho = "";
        }
        String curto = host + caminho;
        return curto.length() > 70 ? curto.substring(0, 70) + "…" : curto;
    }

    /**
     * Link com texto bonito escondendo endereço diferente:
     * texto diz "nubank.com.br" mas leva para outro lugar.
     */
    public static String avisoLinkEnganoso(String textoLink, String urlDestino) {
        if (textoLink == null || urlDestino == null) return null;
        String texto = textoLink.trim().toLowerCase()
                .replace("https://", "").replace("http://", "")
                .replace("www.", "");
        int barra = texto.indexOf('/');
        if (barra > 0) texto = texto.substring(0, barra);
        if (!texto.contains(".") || texto.contains(" ")) return null;
        String destino = dominioPrincipal(urlDestino);
        if (destino.isEmpty() || texto.equals(destino)
                || texto.endsWith("." + destino)) return null;
        return "O link diz \"" + texto + "\", mas leva para \"" + destino
                + "\". Endereço escondido atrás de texto bonito é truque de phishing (página falsa para roubar senha).";
    }

    /**
     * Qual é o risco deste arquivo, em português simples: vírus,
     * cavalo de Troia, espião, sequestrador, minerador ou aplicativo
     * falso. Não é antivírus completo: é a conferência do navegador
     * antes de baixar, pelo tipo e pelo nome do arquivo.
     */
    public static String riscoArquivo(String nomeArquivo, String urlOrigem) {
        String aviso = avisoDownload(nomeArquivo);
        String nome = nomeArquivo == null ? "" : nomeArquivo.toLowerCase();
        String risco = null;
        if (nome.contains("keygen") || nome.contains("crack")
                || nome.contains("ativador") || nome.contains("patch")) {
            risco = "risco de cavalo de Troia: programa que finge ser útil, mas abre a porta do aparelho para o golpista.";
        } else if (nome.contains("spy") || nome.contains("espi")
                || nome.contains("keylogger") || nome.contains("monitor")) {
            risco = "risco de programa espião: pode gravar o que você digita, incluindo senhas.";
        } else if (nome.contains("miner") || nome.contains("minerador")
                || nome.contains("bitcoin") || nome.contains("crypto")) {
            risco = "risco de minerador escondido: usa seu telefone sem você saber, gastando bateria e deixando tudo lento.";
        } else if (nome.endsWith(".apk")) {
            risco = "risco de aplicativo falso: pode imitar banco ou loja para roubar senha, Pix e cartão, ou sequestrar seus arquivos pedindo dinheiro.";
        } else if (aviso != null) {
            risco = "risco de vírus ou cavalo de Troia: arquivo que executa programa pode infectar o aparelho, roubar dados ou sequestrar arquivos.";
        }
        if (urlOrigem != null && analisar(urlOrigem).suspeito()) {
            String origem = "Ele vem de um site suspeito de golpe.";
            risco = risco == null ? origem : risco + " " + origem;
            if (aviso == null) aviso = "Download vindo de site suspeito.";
        }
        if (aviso == null && risco == null) return null;
        return (aviso == null ? "" : aviso + "\n\n")
                + (risco == null ? "" : "Em português simples: " + risco);
    }

    private static boolean ehPerigosa(String ext) {
        for (String e : EXTENSOES_PERIGOSAS) if (e.equals(ext)) return true;
        return false;
    }
}
