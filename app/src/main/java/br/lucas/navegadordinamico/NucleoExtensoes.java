package br.lucas.navegadordinamico;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Núcleo do motor de extensões do Dinâmico, em Java puro.
 *
 * O que ele faz de verdade: lê pacotes .zip/.crx, interpreta manifest.json
 * (V2 e V3), casa padrões de URL do Chrome, gera a injeção de content
 * scripts (JS/CSS) com uma ponte chrome.* básica e avalia regras
 * declarativeNetRequest simples de bloqueio/redirecionamento.
 *
 * Desde a 1.2.1 ele também executa o background/service worker numa WebView
 * oculta própria por extensão e implementa muitas APIs chrome.* (scripting,
 * alarms, notifications, downloads, cookies, tabs, storage.onChanged,
 * action/badge, contextMenus, regras dinâmicas, webNavigation básico...).
 *
 * O que ele NÃO faz (limite do WebView, sem fingir): não é o Chrome completo.
 * Não tem painel lateral, chrome.debugger, nativeMessaging, proxy/VPN,
 * webRequestBlocking de verdade nem mundo isolado de content script; o
 * service worker roda como página oculta (sem o ciclo de vida real do MV3).
 * Extensões que dependem disso (como a da Muse para Chrome de computador)
 * não funcionam aqui.
 */
public final class NucleoExtensoes {
    private NucleoExtensoes() { }

    public static final String HOST_EXTENSOES = "extensao.dinamico";
    public static final long LIMITE_PACOTE_BYTES = 30L * 1024 * 1024;
    public static final long LIMITE_TOTAL_BYTES = 60L * 1024 * 1024;
    public static final int LIMITE_ARQUIVOS = 2000;

    // ---------------- modelo ----------------

    public static final class ScriptConteudo {
        public final List<String> matches = new ArrayList<>();
        public final List<String> excludeMatches = new ArrayList<>();
        public final List<String> js = new ArrayList<>();
        public final List<String> css = new ArrayList<>();
        public String runAt = "document_idle";
        public boolean allFrames = false;
    }

    public static final class RegraBloqueio {
        public int id;
        public int prioridade = 1;
        public String acao = "block"; // block | redirect | allow
        public String urlFiltro;
        public String regexFiltro;
        public String urlRedirecionamento;
        public String regexSubstituicao;
        public final List<String> dominios = new ArrayList<>();
        public final List<String> dominiosExcluidos = new ArrayList<>();
        public final List<String> tiposRecurso = new ArrayList<>();
        public String conjuntoId; // id do ruleset estático (null = dinâmica)
    }

    public static final class Extensao {
        public String id;
        public String nome = "Extensão sem nome";
        public String versao = "";
        public String descricao = "";
        public String icone;
        public String popup;
        public String opcoes;
        public int manifestVersion = 2;
        public boolean ligada = true;
        public Map<String, Object> manifest;
        public String manifestTexto = "";
        public final List<String> permissoes = new ArrayList<>();
        public final List<String> permissoesHost = new ArrayList<>();
        public final List<ScriptConteudo> scripts = new ArrayList<>();
        public final List<RegraBloqueio> regras = new ArrayList<>();
        /** background: scripts (MV2), página (MV2) ou service worker (MV3) */
        public final List<String> backgroundScripts = new ArrayList<>();
        public String backgroundPagina;
        public String serviceWorker;
        public boolean backgroundModulo = false;
        /** APIs/permissões pedidas que este navegador ainda não suporta */
        public final List<String> apisNaoSuportadas = new ArrayList<>();
        /** mensagens i18n já resolvidas: chave -> texto */
        public final Map<String, String> mensagens = new LinkedHashMap<>();
        /** mensagens i18n brutas: chave -> {message, placeholders} */
        public final Map<String, Object> mensagensBrutas = new LinkedHashMap<>();

        public boolean temBackground() {
            return serviceWorker != null || backgroundPagina != null
                    || !backgroundScripts.isEmpty();
        }

        public String urlBase() {
            return "https://" + HOST_EXTENSOES + "/" + id + "/";
        }
    }

    public static final class Analise {
        public Extensao extensao;
        /** caminho relativo (sem a pasta raiz do zip) -> conteúdo */
        public final Map<String, byte[]> arquivos = new LinkedHashMap<>();
        public String erro;
    }

    // ---------------- leitura do pacote .zip / .crx ----------------

    public static Analise analisarPacote(byte[] dados) {
        Analise analise = new Analise();
        try {
            if (dados == null || dados.length == 0) {
                analise.erro = "O arquivo está vazio.";
                return analise;
            }
            if (dados.length > LIMITE_PACOTE_BYTES) {
                analise.erro = "O arquivo é grande demais (limite de 30 MB).";
                return analise;
            }
            int inicioZip = encontrarInicioZip(dados);
            if (inicioZip < 0) {
                analise.erro = "Este arquivo não é um .zip nem um .crx válido.";
                return analise;
            }
            Map<String, byte[]> brutos = new LinkedHashMap<>();
            long total = 0;
            ZipInputStream zip = new ZipInputStream(
                    new ByteArrayInputStream(dados, inicioZip, dados.length - inicioZip));
            ZipEntry entrada;
            byte[] buffer = new byte[8192];
            while ((entrada = zip.getNextEntry()) != null) {
                String nome = entrada.getName().replace('\\', '/');
                if (entrada.isDirectory() || nome.endsWith("/")) continue;
                if (brutos.size() >= LIMITE_ARQUIVOS) {
                    analise.erro = "A extensão tem arquivos demais.";
                    return analise;
                }
                if (!caminhoSeguro(nome)) {
                    analise.erro = "A extensão contém um caminho de arquivo perigoso: " + nome;
                    return analise;
                }
                ByteArrayOutputStream saida = new ByteArrayOutputStream();
                int lidos;
                while ((lidos = zip.read(buffer)) > 0) {
                    total += lidos;
                    if (total > LIMITE_TOTAL_BYTES) {
                        analise.erro = "A extensão descompactada é grande demais.";
                        return analise;
                    }
                    saida.write(buffer, 0, lidos);
                }
                brutos.put(nome, saida.toByteArray());
            }
            zip.close();

            String prefixo = encontrarPrefixoManifest(brutos);
            if (prefixo == null) {
                analise.erro = "Não encontrei o manifest.json dentro do arquivo. "
                        + "Isso não parece uma extensão do Chrome.";
                return analise;
            }
            for (Map.Entry<String, byte[]> e : brutos.entrySet()) {
                if (e.getKey().startsWith(prefixo)) {
                    analise.arquivos.put(e.getKey().substring(prefixo.length()), e.getValue());
                }
            }
            String manifestTexto = new String(
                    analise.arquivos.get("manifest.json"), StandardCharsets.UTF_8);
            Extensao ext = interpretarManifest(manifestTexto, analise.arquivos);
            if (ext == null) {
                analise.erro = "O manifest.json desta extensão não pôde ser lido.";
                return analise;
            }
            analise.extensao = ext;
            return analise;
        } catch (Exception e) {
            analise.erro = "Não foi possível ler o arquivo: " + e.getMessage();
            return analise;
        }
    }

    /** .crx é um cabeçalho (Cr24...) seguido do zip; .zip começa direto no PK. */
    static int encontrarInicioZip(byte[] dados) {
        for (int i = 0; i + 3 < dados.length && i < 1024 * 1024; i++) {
            if (dados[i] == 'P' && dados[i + 1] == 'K' && dados[i + 2] == 3 && dados[i + 3] == 4) {
                return i;
            }
        }
        return -1;
    }

    static boolean caminhoSeguro(String nome) {
        if (nome == null || nome.isEmpty()) return false;
        if (nome.startsWith("/") || nome.contains(":")) return false;
        for (String parte : nome.split("/")) {
            if (parte.equals("..")) return false;
        }
        return true;
    }

    private static String encontrarPrefixoManifest(Map<String, byte[]> arquivos) {
        if (arquivos.containsKey("manifest.json")) return "";
        String melhor = null;
        for (String nome : arquivos.keySet()) {
            if (nome.endsWith("/manifest.json")) {
                String prefixo = nome.substring(0, nome.length() - "manifest.json".length());
                // Só aceita uma pasta raiz única (ex.: "minha-extensao/manifest.json")
                if (prefixo.indexOf('/') == prefixo.length() - 1) {
                    if (melhor == null || prefixo.length() < melhor.length()) melhor = prefixo;
                }
            }
        }
        return melhor;
    }

    // ---------------- manifest.json ----------------

    public static Extensao interpretarManifest(String manifestTexto,
                                               Map<String, byte[]> arquivos) {
        Object raiz = Json.analisar(manifestTexto);
        Map<String, Object> manifest = Json.objeto(raiz);
        if (manifest == null) return null;
        Extensao ext = new Extensao();
        ext.manifest = manifest;
        ext.manifestTexto = manifestTexto;
        Object mv = manifest.get("manifest_version");
        ext.manifestVersion = (mv instanceof Number) ? ((Number) mv).intValue() : 2;

        carregarMensagens(ext, arquivos);
        ext.nome = resolverI18n(ext, Json.texto(manifest, "name", "Extensão sem nome"));
        ext.versao = Json.texto(manifest, "version", "");
        ext.descricao = resolverI18n(ext, Json.texto(manifest, "description", ""));

        Map<String, Object> icones = Json.objeto(manifest.get("icons"));
        if (icones != null) {
            String[] tamanhos = {"128", "64", "48", "32", "16"};
            for (String t : tamanhos) {
                if (icones.get(t) instanceof String) { ext.icone = (String) icones.get(t); break; }
            }
            if (ext.icone == null) {
                for (Object v : icones.values()) {
                    if (v instanceof String) { ext.icone = (String) v; break; }
                }
            }
        }

        for (String chaveAcao : new String[]{"action", "browser_action", "page_action"}) {
            Map<String, Object> acao = Json.objeto(manifest.get(chaveAcao));
            if (acao != null) {
                if (ext.popup == null) ext.popup = Json.texto(acao, "default_popup");
                if (ext.icone == null) {
                    Object ic = acao.get("default_icon");
                    if (ic instanceof String) ext.icone = (String) ic;
                    else if (ic instanceof Map) {
                        for (Object v : ((Map<?, ?>) ic).values()) {
                            if (v instanceof String) { ext.icone = (String) v; break; }
                        }
                    }
                }
            }
        }
        ext.opcoes = Json.texto(manifest, "options_page");
        if (ext.opcoes == null) {
            Map<String, Object> ui = Json.objeto(manifest.get("options_ui"));
            if (ui != null) ext.opcoes = Json.texto(ui, "page");
        }

        coletarPermissoes(ext, manifest.get("permissions"));
        coletarPermissoes(ext, manifest.get("host_permissions"));
        coletarPermissoes(ext, manifest.get("optional_permissions"));
        coletarPermissoes(ext, manifest.get("optional_host_permissions"));

        List<Object> scripts = Json.lista(manifest.get("content_scripts"));
        if (scripts != null) {
            for (Object item : scripts) {
                Map<String, Object> cs = Json.objeto(item);
                if (cs == null) continue;
                ScriptConteudo script = new ScriptConteudo();
                adicionarTextos(script.matches, cs.get("matches"));
                adicionarTextos(script.excludeMatches, cs.get("exclude_matches"));
                adicionarTextos(script.js, cs.get("js"));
                adicionarTextos(script.css, cs.get("css"));
                script.runAt = Json.texto(cs, "run_at", "document_idle");
                script.allFrames = Boolean.TRUE.equals(cs.get("all_frames"));
                if (!script.matches.isEmpty()
                        && (!script.js.isEmpty() || !script.css.isEmpty())) {
                    ext.scripts.add(script);
                }
            }
        }

        // background / service worker
        Map<String, Object> fundo = Json.objeto(manifest.get("background"));
        if (fundo != null) {
            ext.serviceWorker = Json.texto(fundo, "service_worker");
            ext.backgroundPagina = Json.texto(fundo, "page");
            ext.backgroundModulo = "module".equals(Json.texto(fundo, "type"));
            adicionarTextos(ext.backgroundScripts, fundo.get("scripts"));
        }
        detectarApisNaoSuportadas(ext, manifest);

        // declarativeNetRequest: conjuntos de regras estáticos
        Map<String, Object> dnr = Json.objeto(manifest.get("declarative_net_request"));
        if (dnr != null && arquivos != null) {
            List<Object> conjuntos = Json.lista(dnr.get("rule_resources"));
            if (conjuntos != null) {
                for (Object item : conjuntos) {
                    Map<String, Object> conjunto = Json.objeto(item);
                    if (conjunto == null) continue;
                    if (Boolean.FALSE.equals(conjunto.get("enabled"))) continue;
                    String caminho = Json.texto(conjunto, "path");
                    byte[] conteudo = caminho != null ? arquivos.get(caminho) : null;
                    if (conteudo != null) {
                        String conjuntoId = Json.texto(conjunto, "id", "regras");
                        for (RegraBloqueio regra : interpretarRegras(
                                new String(conteudo, StandardCharsets.UTF_8))) {
                            regra.conjuntoId = conjuntoId;
                            ext.regras.add(regra);
                        }
                    }
                }
            }
        }

        ext.id = gerarId(ext.nome, manifestTexto);
        return ext;
    }

    private static void coletarPermissoes(Extensao ext, Object valor) {
        List<Object> lista = Json.lista(valor);
        if (lista == null) return;
        for (Object item : lista) {
            if (!(item instanceof String)) continue;
            String p = (String) item;
            if (p.contains("://") || p.equals("<all_urls>") || p.startsWith("*://")) {
                if (!ext.permissoesHost.contains(p)) ext.permissoesHost.add(p);
            } else if (!ext.permissoes.contains(p)) {
                ext.permissoes.add(p);
            }
        }
    }

    private static void adicionarTextos(List<String> destino, Object valor) {
        List<Object> lista = Json.lista(valor);
        if (lista == null) return;
        for (Object item : lista) {
            if (item instanceof String) destino.add((String) item);
        }
    }

    private static void carregarMensagens(Extensao ext, Map<String, byte[]> arquivos) {
        if (arquivos == null) return;
        String padrao = Json.texto(ext.manifest, "default_locale", "en");
        String[] idiomas = {"pt_BR", "pt", padrao, "en"};
        for (String idioma : idiomas) {
            byte[] conteudo = arquivos.get("_locales/" + idioma + "/messages.json");
            if (conteudo == null) continue;
            try {
                Map<String, Object> mapa = Json.objeto(Json.analisar(
                        new String(conteudo, StandardCharsets.UTF_8)));
                if (mapa == null) continue;
                for (Map.Entry<String, Object> e : mapa.entrySet()) {
                    Map<String, Object> msg = Json.objeto(e.getValue());
                    String texto = msg != null ? Json.texto(msg, "message") : null;
                    if (texto != null && !ext.mensagens.containsKey(e.getKey())) {
                        ext.mensagens.put(e.getKey(), texto);
                        ext.mensagensBrutas.put(e.getKey(), msg);
                    }
                }
            } catch (Exception ignored) { }
        }
    }

    static String resolverI18n(Extensao ext, String texto) {
        if (texto == null) return "";
        Matcher m = Pattern.compile("__MSG_([A-Za-z0-9_@]+)__").matcher(texto);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String valor = ext.mensagens.get(m.group(1));
            m.appendReplacement(sb, Matcher.quoteReplacement(valor != null ? valor : m.group(1)));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /** ID no formato do Chrome: 32 letras de a até p, derivado do conteúdo. */
    static String gerarId(String nome, String manifestTexto) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest((nome + "\n" + manifestTexto)
                    .getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 16; i++) {
                sb.append((char) ('a' + ((hash[i] >> 4) & 0xF)));
                sb.append((char) ('a' + (hash[i] & 0xF)));
            }
            return sb.toString();
        } catch (Exception e) {
            return "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
        }
    }

    // ---------------- padrões de URL do Chrome ----------------

    /** Casa um padrão de URL do Chrome ("https://*.exemplo.com/*", "<all_urls>"). */
    public static boolean casaPadraoUrl(String padrao, String url) {
        if (padrao == null || url == null) return false;
        if (padrao.equals("<all_urls>")) {
            return url.startsWith("http://") || url.startsWith("https://")
                    || url.startsWith("file://") || url.startsWith("ftp://");
        }
        int sep = padrao.indexOf("://");
        if (sep < 0) return false;
        String esquemaPadrao = padrao.substring(0, sep);
        String resto = padrao.substring(sep + 3);
        int barra = resto.indexOf('/');
        String hostPadrao = barra >= 0 ? resto.substring(0, barra) : resto;
        String caminhoPadrao = barra >= 0 ? resto.substring(barra) : "/*";

        int sepUrl = url.indexOf("://");
        if (sepUrl < 0) return false;
        String esquema = url.substring(0, sepUrl);
        String restoUrl = url.substring(sepUrl + 3);
        int barraUrl = restoUrl.indexOf('/');
        String host = barraUrl >= 0 ? restoUrl.substring(0, barraUrl) : restoUrl;
        String caminho = barraUrl >= 0 ? restoUrl.substring(barraUrl) : "/";
        int doisPontos = host.indexOf(':');
        if (doisPontos >= 0) host = host.substring(0, doisPontos);
        host = host.toLowerCase();
        hostPadrao = hostPadrao.toLowerCase();

        if (esquemaPadrao.equals("*")) {
            if (!esquema.equals("http") && !esquema.equals("https")) return false;
        } else if (!esquemaPadrao.equals(esquema)) {
            return false;
        }
        if (hostPadrao.equals("*")) {
            // qualquer host
        } else if (hostPadrao.startsWith("*.")) {
            String dominio = hostPadrao.substring(2);
            if (!host.equals(dominio) && !host.endsWith("." + dominio)) return false;
        } else if (!hostPadrao.equals(host)) {
            return false;
        }
        return casaGlob(caminhoPadrao, caminho);
    }

    static boolean casaGlob(String padrao, String texto) {
        StringBuilder regex = new StringBuilder("^");
        for (int i = 0; i < padrao.length(); i++) {
            char c = padrao.charAt(i);
            if (c == '*') regex.append(".*");
            else regex.append(Pattern.quote(String.valueOf(c)));
        }
        regex.append("$");
        return Pattern.compile(regex.toString(), Pattern.DOTALL).matcher(texto).matches();
    }

    public static boolean scriptCasaUrl(ScriptConteudo script, String url) {
        boolean casa = false;
        for (String padrao : script.matches) {
            if (casaPadraoUrl(padrao, url)) { casa = true; break; }
        }
        if (!casa) return false;
        for (String padrao : script.excludeMatches) {
            if (casaPadraoUrl(padrao, url)) return false;
        }
        return true;
    }

    // ---------------- declarativeNetRequest ----------------

    public static List<RegraBloqueio> interpretarRegras(String textoJson) {
        List<RegraBloqueio> regras = new ArrayList<>();
        try {
            List<Object> lista = Json.lista(Json.analisar(textoJson));
            if (lista == null) return regras;
            for (Object item : lista) {
                Map<String, Object> r = Json.objeto(item);
                if (r == null) continue;
                Map<String, Object> acao = Json.objeto(r.get("action"));
                Map<String, Object> condicao = Json.objeto(r.get("condition"));
                if (acao == null || condicao == null) continue;
                RegraBloqueio regra = new RegraBloqueio();
                Object id = r.get("id");
                regra.id = (id instanceof Number) ? ((Number) id).intValue() : regras.size() + 1;
                Object prioridade = r.get("priority");
                regra.prioridade = (prioridade instanceof Number)
                        ? ((Number) prioridade).intValue() : 1;
                regra.acao = Json.texto(acao, "type", "block");
                Map<String, Object> redir = Json.objeto(acao.get("redirect"));
                if (redir != null) {
                    regra.urlRedirecionamento = Json.texto(redir, "url");
                    regra.regexSubstituicao = Json.texto(redir, "regexSubstitution");
                }
                regra.urlFiltro = Json.texto(condicao, "urlFilter");
                regra.regexFiltro = Json.texto(condicao, "regexFilter");
                adicionarTextos(regra.dominios, condicao.get("requestDomains"));
                adicionarTextos(regra.dominios, condicao.get("domains"));
                adicionarTextos(regra.dominiosExcluidos, condicao.get("excludedRequestDomains"));
                adicionarTextos(regra.dominiosExcluidos, condicao.get("excludedDomains"));
                adicionarTextos(regra.tiposRecurso, condicao.get("resourceTypes"));
                regras.add(regra);
            }
        } catch (Exception ignored) { }
        return regras;
    }

    /**
     * Avalia as regras para uma requisição.
     * Retorna null (deixar passar), "block" ou a URL de redirecionamento.
     */
    public static String avaliarRegras(List<RegraBloqueio> regras, String url,
                                       String tipoRecurso) {
        if (regras == null || url == null) return null;
        String host = extrairHost(url);
        RegraBloqueio melhor = null;
        Matcher melhorMatcher = null;
        for (RegraBloqueio regra : regras) {
            if (!regra.tiposRecurso.isEmpty() && tipoRecurso != null
                    && !regra.tiposRecurso.contains(tipoRecurso)) continue;
            if (!regra.dominios.isEmpty() && !hostCasaAlgum(host, regra.dominios)) continue;
            if (hostCasaAlgum(host, regra.dominiosExcluidos)) continue;
            Matcher m = null;
            boolean casa;
            if (regra.regexFiltro != null) {
                try {
                    m = Pattern.compile(regra.regexFiltro).matcher(url);
                    casa = m.find();
                } catch (Exception e) {
                    casa = false;
                }
            } else if (regra.urlFiltro != null) {
                casa = casaUrlFiltro(regra.urlFiltro, url);
            } else {
                casa = true;
            }
            if (!casa) continue;
            if (melhor == null || regra.prioridade > melhor.prioridade) {
                melhor = regra;
                melhorMatcher = m;
            }
        }
        if (melhor == null) return null;
        if (melhor.acao.equals("allow") || melhor.acao.equals("allowAllRequests")) return null;
        if (melhor.acao.equals("redirect")) {
            if (melhor.urlRedirecionamento != null) return melhor.urlRedirecionamento;
            if (melhor.regexSubstituicao != null && melhorMatcher != null) {
                String resultado = melhor.regexSubstituicao;
                for (int i = melhorMatcher.groupCount(); i >= 1; i--) {
                    String grupo = melhorMatcher.group(i);
                    resultado = resultado.replace("\\" + i, grupo != null ? grupo : "");
                }
                return resultado;
            }
            return "block";
        }
        if (melhor.acao.equals("block")) return "block";
        return null;
    }

    static boolean casaUrlFiltro(String filtro, String url) {
        String f = filtro;
        boolean ancoraInicio = false;
        boolean ancoraDominio = false;
        boolean ancoraFim = false;
        if (f.startsWith("||")) { ancoraDominio = true; f = f.substring(2); }
        else if (f.startsWith("|")) { ancoraInicio = true; f = f.substring(1); }
        if (f.endsWith("|") && f.length() > 1) { ancoraFim = true; f = f.substring(0, f.length() - 1); }
        StringBuilder regex = new StringBuilder();
        if (ancoraDominio) regex.append("^[a-zA-Z][a-zA-Z0-9+.-]*://([^/]*\\.)?");
        else if (ancoraInicio) regex.append("^");
        for (int i = 0; i < f.length(); i++) {
            char c = f.charAt(i);
            if (c == '*') regex.append(".*");
            else if (c == '^') regex.append("([^a-zA-Z0-9_\\-.%]|$)");
            else regex.append(Pattern.quote(String.valueOf(c)));
        }
        if (ancoraFim) regex.append("$");
        try {
            return Pattern.compile(regex.toString()).matcher(url).find();
        } catch (Exception e) {
            return url.contains(filtro);
        }
    }

    static String extrairHost(String url) {
        int sep = url.indexOf("://");
        if (sep < 0) return "";
        String resto = url.substring(sep + 3);
        int fim = resto.length();
        for (char c : new char[]{'/', '?', '#', ':'}) {
            int i = resto.indexOf(c);
            if (i >= 0 && i < fim) fim = i;
        }
        return resto.substring(0, fim).toLowerCase();
    }

    private static boolean hostCasaAlgum(String host, List<String> dominios) {
        for (String d : dominios) {
            String dominio = d.toLowerCase();
            if (host.equals(dominio) || host.endsWith("." + dominio)) return true;
        }
        return false;
    }


    // ---------------- APIs suportadas / não suportadas ----------------

    /** Permissões/APIs que este navegador implementa de verdade (ao menos o básico). */
    public static final java.util.Set<String> APIS_SUPORTADAS = new java.util.HashSet<>(
            java.util.Arrays.asList(
                    "storage", "unlimitedStorage", "tabs", "activeTab", "scripting",
                    "alarms", "notifications", "downloads", "cookies", "contextMenus",
                    "declarativeNetRequest", "declarativeNetRequestWithHostAccess",
                    "declarativeNetRequestFeedback", "webNavigation", "webRequest",
                    "history", "bookmarks", "clipboardRead", "clipboardWrite",
                    "geolocation", "offscreen", "management", "idle", "power",
                    "sessions", "topSites", "favicon", "search", "tts", "fontSettings",
                    "contentSettings", "browsingData", "pageCapture", "tabGroups",
                    "windows", "action", "sidePanel" /* só stub: ver não suportadas */));

    /** APIs profundas do Chrome de computador que o WebView não tem. */
    public static final java.util.Set<String> APIS_NAO_SUPORTADAS = new java.util.HashSet<>(
            java.util.Arrays.asList(
                    "debugger", "nativeMessaging", "proxy", "vpnProvider",
                    "webRequestBlocking", "sidePanel", "devtools", "enterprise",
                    "platformKeys", "certificateProvider", "documentScan",
                    "fileBrowserHandler", "fileSystemProvider", "gcm", "hid",
                    "serial", "usb", "bluetooth", "socket", "system", "virtualKeyboard",
                    "wallpaper", "loginState", "os", "input", "accessibilityFeatures",
                    "autofillPrivate", "brailleDisplayPrivate", "commandLinePrivate",
                    "developerPrivate", "enterpriseDeviceAttributes", "metricsPrivate",
                    "networkingPrivate", "passwordsPrivate", "printing", "printerProvider",
                    "processes", "readingList", "runtimePrivate", "settingsPrivate",
                    "signedInDevices", "systemPrivate", "terminalPrivate", "usersPrivate",
                    "webstorePrivate", "webrtcAudioPrivate", "webrtcDesktopCapturePrivate",
                    "webRequestAuthProvider", "identity" /* conta Google do Chrome */));

    static void detectarApisNaoSuportadas(Extensao ext, Map<String, Object> manifest) {
        java.util.Set<String> pedidas = new java.util.LinkedHashSet<>(ext.permissoes);
        if (manifest.containsKey("side_panel")) pedidas.add("sidePanel");
        if (manifest.containsKey("devtools_page")) pedidas.add("devtools");
        if (manifest.containsKey("chrome_url_overrides")) pedidas.add("chrome_url_overrides");
        if (manifest.containsKey("sandbox")) pedidas.add("sandbox");
        for (String permissao : pedidas) {
            String base = permissao.split("\\.")[0];
            if (APIS_NAO_SUPORTADAS.contains(base)
                    || permissao.equals("chrome_url_overrides")
                    || permissao.equals("sandbox")) {
                if (!ext.apisNaoSuportadas.contains(permissao)) {
                    ext.apisNaoSuportadas.add(permissao);
                }
            }
        }
    }

    public static String apiNaoSuportadaEmPortugues(String api) {
        switch (api) {
            case "sidePanel": return "painel lateral do Chrome";
            case "debugger": return "controle profundo do navegador (debugger)";
            case "nativeMessaging": return "conversar com programas instalados";
            case "proxy": return "alterar o proxy de rede";
            case "vpnProvider": return "VPN própria";
            case "webRequestBlocking": return "bloqueio de rede em tempo real (webRequestBlocking)";
            case "devtools": return "ferramentas de desenvolvedor (DevTools)";
            case "identity": return "login com a conta Google do Chrome";
            case "chrome_url_overrides": return "substituir páginas internas do Chrome";
            case "sandbox": return "páginas em caixa de areia (sandbox)";
            case "printing": return "impressão do Chrome";
            case "readingList": return "lista de leitura do Chrome";
            default: return api;
        }
    }

    // ---------------- regras dinâmicas (declarativeNetRequest) ----------------

    /**
     * Aplica chrome.declarativeNetRequest.updateDynamicRules sobre a lista
     * atual: remove os ids pedidos e adiciona/substitui as regras novas.
     * Retorna a nova lista (não altera a original).
     */
    public static List<RegraBloqueio> aplicarAtualizacaoRegras(
            List<RegraBloqueio> atuais, List<Object> removerIds, List<Object> adicionar) {
        List<RegraBloqueio> resultado = new ArrayList<>();
        java.util.Set<Integer> remover = new java.util.HashSet<>();
        if (removerIds != null) {
            for (Object id : removerIds) {
                if (id instanceof Number) remover.add(((Number) id).intValue());
            }
        }
        java.util.Set<Integer> idsNovos = new java.util.HashSet<>();
        List<RegraBloqueio> novas = new ArrayList<>();
        if (adicionar != null && !adicionar.isEmpty()) {
            novas = interpretarRegras(Json.gerar(adicionar));
            for (RegraBloqueio r : novas) idsNovos.add(r.id);
        }
        if (atuais != null) {
            for (RegraBloqueio r : atuais) {
                if (!remover.contains(r.id) && !idsNovos.contains(r.id)) resultado.add(r);
            }
        }
        resultado.addAll(novas);
        return resultado;
    }

    /** Serializa regras de volta para JSON (formato do Chrome, simplificado). */
    public static List<Object> regrasParaJson(List<RegraBloqueio> regras) {
        List<Object> lista = new ArrayList<>();
        if (regras == null) return lista;
        for (RegraBloqueio r : regras) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", r.id);
            item.put("priority", r.prioridade);
            Map<String, Object> acao = new LinkedHashMap<>();
            acao.put("type", r.acao);
            if (r.urlRedirecionamento != null || r.regexSubstituicao != null) {
                Map<String, Object> redir = new LinkedHashMap<>();
                if (r.urlRedirecionamento != null) redir.put("url", r.urlRedirecionamento);
                if (r.regexSubstituicao != null) {
                    redir.put("regexSubstitution", r.regexSubstituicao);
                }
                acao.put("redirect", redir);
            }
            item.put("action", acao);
            Map<String, Object> condicao = new LinkedHashMap<>();
            if (r.urlFiltro != null) condicao.put("urlFilter", r.urlFiltro);
            if (r.regexFiltro != null) condicao.put("regexFilter", r.regexFiltro);
            if (!r.dominios.isEmpty()) condicao.put("requestDomains", new ArrayList<>(r.dominios));
            if (!r.dominiosExcluidos.isEmpty()) {
                condicao.put("excludedRequestDomains", new ArrayList<>(r.dominiosExcluidos));
            }
            if (!r.tiposRecurso.isEmpty()) {
                condicao.put("resourceTypes", new ArrayList<>(r.tiposRecurso));
            }
            item.put("condition", condicao);
            lista.add(item);
        }
        return lista;
    }

    // ---------------- cookies (limite do CookieManager) ----------------

    /** Quebra "a=1; b=2" em objetos no formato chrome.cookies para um domínio. */
    public static List<Object> cookiesParaJson(String dominio, String cabecalho) {
        List<Object> lista = new ArrayList<>();
        if (cabecalho == null || cabecalho.isEmpty()) return lista;
        for (String parte : cabecalho.split(";")) {
            String item = parte.trim();
            int igual = item.indexOf('=');
            if (igual <= 0) continue;
            Map<String, Object> cookie = new LinkedHashMap<>();
            cookie.put("name", item.substring(0, igual).trim());
            cookie.put("value", item.substring(igual + 1).trim());
            cookie.put("domain", dominio);
            cookie.put("hostOnly", true);
            cookie.put("path", "/");
            cookie.put("secure", false);
            cookie.put("httpOnly", false);
            cookie.put("session", true);
            cookie.put("sameSite", "unspecified");
            cookie.put("storeId", "0");
            lista.add(cookie);
        }
        return lista;
    }

    /** Monta o valor de Set-Cookie a partir de chrome.cookies.set. */
    public static String montarCookie(Map<String, Object> detalhes) {
        if (detalhes == null) return null;
        String nome = Json.texto(detalhes, "name");
        String valor = Json.texto(detalhes, "value", "");
        if (nome == null || nome.isEmpty()) return null;
        StringBuilder sb = new StringBuilder();
        sb.append(nome).append('=').append(valor);
        String caminho = Json.texto(detalhes, "path", "/");
        sb.append("; Path=").append(caminho == null || caminho.isEmpty() ? "/" : caminho);
        String dominio = Json.texto(detalhes, "domain");
        if (dominio != null && !dominio.isEmpty()) sb.append("; Domain=").append(dominio);
        Object expira = detalhes.get("expirationDate");
        if (expira instanceof Number) {
            long segundos = ((Number) expira).longValue()
                    - System.currentTimeMillis() / 1000;
            sb.append("; Max-Age=").append(Math.max(0, segundos));
        }
        if (Boolean.TRUE.equals(detalhes.get("secure"))) sb.append("; Secure");
        if (Boolean.TRUE.equals(detalhes.get("httpOnly"))) sb.append("; HttpOnly");
        String sameSite = Json.texto(detalhes, "sameSite");
        if ("strict".equals(sameSite)) sb.append("; SameSite=Strict");
        else if ("lax".equals(sameSite)) sb.append("; SameSite=Lax");
        else if ("no_restriction".equals(sameSite)) sb.append("; SameSite=None; Secure");
        return sb.toString();
    }

    // ---------------- alarmes ----------------

    /** Próximo disparo de um alarme criado agora (ms desde epoch), ou -1. */
    public static long proximoDisparoAlarme(Map<String, Object> detalhes, long agoraMs) {
        if (detalhes == null) return -1;
        Object quando = detalhes.get("when");
        if (quando instanceof Number) return ((Number) quando).longValue();
        Object atraso = detalhes.get("delayInMinutes");
        if (atraso instanceof Number) {
            return agoraMs + (long) (((Number) atraso).doubleValue() * 60000);
        }
        Object periodo = detalhes.get("periodInMinutes");
        if (periodo instanceof Number) {
            return agoraMs + (long) (((Number) periodo).doubleValue() * 60000);
        }
        return agoraMs;
    }

    // ---------------- i18n com placeholders ----------------

    /** chrome.i18n.getMessage com placeholders nomeados e $1, $2... */
    public static String formatarMensagemI18n(Extensao ext, String chave,
                                              List<Object> substituicoes) {
        Object bruta = ext.mensagensBrutas.get(chave);
        Map<String, Object> msg = Json.objeto(bruta);
        String texto = msg != null ? Json.texto(msg, "message")
                : ext.mensagens.get(chave);
        if (texto == null) return "";
        if (msg != null) {
            Map<String, Object> placeholders = Json.objeto(msg.get("placeholders"));
            if (placeholders != null) {
                for (Map.Entry<String, Object> e : placeholders.entrySet()) {
                    Map<String, Object> ph = Json.objeto(e.getValue());
                    String conteudo = ph != null ? Json.texto(ph, "content", "") : "";
                    texto = texto.replace("$" + e.getKey().toUpperCase() + "$", conteudo)
                            .replace("$" + e.getKey() + "$", conteudo);
                }
            }
        }
        if (substituicoes != null) {
            for (int i = 0; i < substituicoes.size(); i++) {
                texto = texto.replace("$" + (i + 1),
                        String.valueOf(substituicoes.get(i)));
            }
        }
        return texto.replace("$$", "$");
    }

    // ---------------- permissões em português ----------------

    public static String permissaoEmPortugues(String permissao) {
        switch (permissao) {
            case "storage": return "Guardar dados no aparelho";
            case "tabs": return "Ver as abas abertas (endereço e título)";
            case "activeTab": return "Acessar a aba que você está usando";
            case "scripting": return "Executar código nas páginas";
            case "webRequest": return "Observar as requisições de rede";
            case "webRequestBlocking": return "Bloquear requisições de rede";
            case "declarativeNetRequest":
            case "declarativeNetRequestWithHostAccess":
                return "Bloquear ou redirecionar endereços por regras";
            case "cookies": return "Ler e alterar cookies dos sites";
            case "history": return "Ver e alterar o histórico";
            case "bookmarks": return "Ver e alterar os favoritos";
            case "downloads": return "Gerenciar downloads";
            case "notifications": return "Mostrar notificações";
            case "contextMenus": return "Adicionar itens ao menu de toque longo";
            case "alarms": return "Agendar tarefas em segundo plano";
            case "geolocation": return "Usar sua localização";
            case "clipboardRead": return "Ler a área de transferência";
            case "clipboardWrite": return "Escrever na área de transferência";
            case "sidePanel": return "Abrir painel lateral (não funciona neste navegador)";
            case "debugger": return "Controlar o navegador profundamente (não funciona aqui)";
            case "nativeMessaging": return "Conversar com programas do aparelho (não funciona aqui)";
            case "management": return "Gerenciar outras extensões";
            case "privacy": return "Alterar ajustes de privacidade";
            case "proxy": return "Alterar o proxy de rede";
            case "identity": return "Usar sua identidade de conta";
            case "offscreen": return "Criar documentos escondidos";
            case "unlimitedStorage": return "Guardar muitos dados no aparelho";
            default: return "Permissão: " + permissao;
        }
    }

    // ---------------- injeção de content scripts ----------------

    /**
     * Gera o JavaScript que roda na página: ponte chrome.* + CSS + arquivos JS
     * da extensão, na fase pedida (document_start/end/idle). Os conteúdos dos
     * arquivos vêm em {@code conteudos} (caminho -> texto).
     */
    public static String gerarInjecao(Extensao ext, ScriptConteudo script, String fase,
                                      String token, Map<String, String> conteudos) {
        StringBuilder js = new StringBuilder();
        js.append("(function(){\n");
        js.append("var __chave=").append(Json.gerar(
                "extDinamico_" + ext.id + "_" + fase)).append(";\n");
        js.append("if(window[__chave]===location.href)return;window[__chave]=location.href;\n");
        js.append(gerarPonteChrome(ext, token, "conteudo"));
        StringBuilder corpo = new StringBuilder();
        for (String caminhoCss : script.css) {
            String css = conteudos.get(caminhoCss);
            if (css == null) continue;
            corpo.append("(function(){var st=document.createElement('style');")
                    .append("st.setAttribute('data-extensao-dinamico',")
                    .append(Json.gerar(ext.id)).append(");")
                    .append("st.textContent=").append(Json.gerar(css)).append(";")
                    .append("(document.head||document.documentElement).appendChild(st);})();\n");
        }
        for (String caminhoJs : script.js) {
            String codigo = conteudos.get(caminhoJs);
            if (codigo == null) continue;
            corpo.append("try{\n").append(codigo)
                    .append("\n}catch(e){console.error('[Extensão ")
                    .append(ext.nome.replace("'", ""))
                    .append("]',e);}\n");
        }
        if (script.allFrames) {
            // Quadros do mesmo site: injeta ponte + código dentro de cada um.
            // Quadros de outro site o Android não deixa alcançar (limite real).
            String interno = gerarPonteChrome(ext, token, "conteudo") + corpo;
            corpo.append("(function(){var __interno=").append(Json.gerar(interno))
                    .append(";function __nosQuadros(){try{for(var i=0;i<window.frames.length;i++){")
                    .append("try{window.frames[i].eval(__interno);}catch(e){}}}catch(e){}}")
                    .append("__nosQuadros();window.addEventListener('load',__nosQuadros);")
                    .append("setTimeout(__nosQuadros,1500);})();\n");
        }
        if (fase.equals("document_start")) {
            js.append(corpo);
        } else if (fase.equals("document_end")) {
            js.append("if(document.readyState==='loading'){")
                    .append("document.addEventListener('DOMContentLoaded',function(){")
                    .append(corpo).append("});}else{").append(corpo).append("}\n");
        } else { // document_idle
            js.append("var __rodar=function(){").append(corpo).append("};")
                    .append("if(document.readyState==='complete'){setTimeout(__rodar,0);}")
                    .append("else{window.addEventListener('load',function(){setTimeout(__rodar,0);});")
                    .append("setTimeout(__rodar,3000);}\n");
        }
        js.append("})();");
        return js.toString();
    }

    /**
     * Ponte chrome.* básica. {@code contexto} é "conteudo" (página) ou
     * "popup" (janela da extensão). O token impede sites comuns de usarem a
     * ponte: ele só existe dentro do código injetado.
     */
    public static String gerarPonteChrome(Extensao ext, String token, String contexto) {
        Map<String, Object> mensagens = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : ext.mensagens.entrySet()) {
            mensagens.put(e.getKey(), e.getValue());
        }
        StringBuilder js = new StringBuilder();
        js.append("(function(){\n");
        js.append("var __token=").append(Json.gerar(token)).append(";\n");
        js.append("var __extId=").append(Json.gerar(ext.id)).append(";\n");
        js.append("var __contexto=").append(Json.gerar(contexto)).append(";\n");
        js.append("var __base=").append(Json.gerar(ext.urlBase())).append(";\n");
        js.append("var __manifest=").append(
                ext.manifestTexto.isEmpty() ? "{}" : ext.manifestTexto).append(";\n");
        js.append("var __mensagens=").append(Json.gerar(ext.mensagensBrutas)).append(";\n");
        js.append(PONTE_JS);
        js.append("})();\n");
        return js.toString();
    }

    private static final String PONTE_JS =
            "var __ponte=window.__PonteExtDinamico;\n"
            + "window.__extDinamico=window.__extDinamico||{};\n"
            + "var __reg=window.__extDinamico[__extId]=window.__extDinamico[__extId]||{ouvintes:[],ouvintesPorta:[],eventos:{},callbacks:{},contador:0,portas:{}};\n"
            + "function __evento(nome){\n"
            + "  if(!__reg.eventos[nome])__reg.eventos[nome]=[];\n"
            + "  var lista=__reg.eventos[nome];\n"
            + "  return {addListener:function(f){if(lista.indexOf(f)<0)lista.push(f);},\n"
            + "    removeListener:function(f){var i=lista.indexOf(f);if(i>=0)lista.splice(i,1);},\n"
            + "    hasListener:function(f){return lista.indexOf(f)>=0;},\n"
            + "    hasListeners:function(){return lista.length>0;}};\n"
            + "}\n"
            + "__reg.dispararEvento=function(nome,argsJson){\n"
            + "  var args;try{args=JSON.parse(argsJson);}catch(e){args=[];}\n"
            + "  if(!Array.isArray(args))args=[args];\n"
            + "  var lista=(__reg.eventos[nome]||[]).slice();\n"
            + "  for(var i=0;i<lista.length;i++){try{lista[i].apply(null,args);}catch(e){console.error(e);}}\n"
            + "};\n"
            + "__reg.receber=function(msgJson,callbackId,remetenteJson){\n"
            + "  var msg;try{msg=JSON.parse(msgJson);}catch(e){msg=msgJson;}\n"
            + "  var remetente={id:__extId};try{if(remetenteJson)remetente=JSON.parse(remetenteJson);}catch(e){}\n"
            + "  var respondeu=false;\n"
            + "  var sendResponse=function(resp){if(respondeu)return;respondeu=true;\n"
            + "    if(callbackId&&__ponte)__ponte.responderMensagem(__token,callbackId,JSON.stringify(resp===undefined?null:resp));};\n"
            + "  var manterAberto=false;\n"
            + "  for(var i=0;i<__reg.ouvintes.length;i++){\n"
            + "    try{var r=__reg.ouvintes[i](msg,remetente,sendResponse);if(r===true)manterAberto=true;}\n"
            + "    catch(e){console.error(e);}}\n"
            + "  if(!manterAberto&&!respondeu)sendResponse(null);\n"
            + "};\n"
            + "__reg.responderCallback=function(callbackId,respJson){\n"
            + "  var cb=__reg.callbacks[callbackId];delete __reg.callbacks[callbackId];\n"
            + "  if(cb){var resp;try{resp=JSON.parse(respJson);}catch(e){resp=null;}cb(resp);}\n"
            + "};\n"
            + "__reg.receberPorta=function(portId,msgJson){\n"
            + "  var porta=__reg.portas[portId];if(!porta)return;\n"
            + "  var msg;try{msg=JSON.parse(msgJson);}catch(e){msg=msgJson;}\n"
            + "  var lista=porta._ouvintes.slice();\n"
            + "  for(var i=0;i<lista.length;i++){try{lista[i](msg);}catch(e){console.error(e);}}\n"
            + "};\n"
            + "__reg.portaConectada=function(portId,nome,remetenteJson){\n"
            + "  var remetente={id:__extId};try{if(remetenteJson)remetente=JSON.parse(remetenteJson);}catch(e){}\n"
            + "  var porta=__criarPorta(portId,nome,remetente);\n"
            + "  __reg.portas[portId]=porta;\n"
            + "  var lista=__reg.ouvintesPorta.slice();\n"
            + "  for(var i=0;i<lista.length;i++){try{lista[i](porta);}catch(e){console.error(e);}}\n"
            + "};\n"
            + "__reg.portaDesconectada=function(portId){\n"
            + "  var porta=__reg.portas[portId];delete __reg.portas[portId];\n"
            + "  if(porta){var lista=porta._ouvintesDesconexao.slice();\n"
            + "    for(var i=0;i<lista.length;i++){try{lista[i](porta);}catch(e){}}}\n"
            + "};\n"
            + "function __criarPorta(portId,nome,remetente){\n"
            + "  var porta={name:nome||'',sender:remetente,_ouvintes:[],_ouvintesDesconexao:[],\n"
            + "    onMessage:{addListener:function(f){porta._ouvintes.push(f);},\n"
            + "      removeListener:function(f){var i=porta._ouvintes.indexOf(f);if(i>=0)porta._ouvintes.splice(i,1);}},\n"
            + "    onDisconnect:{addListener:function(f){porta._ouvintesDesconexao.push(f);},\n"
            + "      removeListener:function(f){var i=porta._ouvintesDesconexao.indexOf(f);if(i>=0)porta._ouvintesDesconexao.splice(i,1);}},\n"
            + "    postMessage:function(msg){if(__ponte){try{__ponte.postarPorta(__token,__extId,portId,JSON.stringify(msg===undefined?null:msg));}catch(e){}}},\n"
            + "    disconnect:function(){if(__ponte){try{__ponte.desconectarPorta(__token,__extId,portId);}catch(e){}}\n"
            + "      delete __reg.portas[portId];}};\n"
            + "  return porta;\n"
            + "}\n"
            + "function __novoCallback(cb){\n"
            + "  if(!cb)return '';\n"
            + "  var id='cb'+(++__reg.contador)+'_'+Date.now()+'_'+Math.floor(Math.random()*1e9);\n"
            + "  __reg.callbacks[id]=cb;return id;\n"
            + "}\n"
            + "function __comCallback(cb,fn){\n"
            + "  var promessa=null;\n"
            + "  if(!cb){promessa=new Promise(function(res){cb=function(r){res(r);};});}\n"
            + "  fn(cb);\n"
            + "  return promessa;\n"
            + "}\n"
            + "function __chamar(metodo,args,cb){\n"
            + "  return __comCallback(cb,function(callback){\n"
            + "    var callbackId=__novoCallback(callback);\n"
            + "    var ok=false;\n"
            + "    if(__ponte){try{ok=__ponte.chamar(__token,__extId,metodo,JSON.stringify(args||[]),callbackId);}catch(e){}}\n"
            + "    if(!ok){var cb2=__reg.callbacks[callbackId];delete __reg.callbacks[callbackId];\n"
            + "      if(cb2)setTimeout(function(){cb2(null);},0);}\n"
            + "  });\n"
            + "}\n"
            + "function __enviar(msg,cb,destino){\n"
            + "  return __comCallback(cb,function(callback){\n"
            + "    var callbackId=__novoCallback(callback);\n"
            + "    var ok=false;\n"
            + "    if(__ponte){try{ok=__ponte.enviarMensagem(__token,__extId,JSON.stringify(msg===undefined?null:msg),callbackId,destino);}catch(e){}}\n"
            + "    if(!ok){var cb2=__reg.callbacks[callbackId];delete __reg.callbacks[callbackId];\n"
            + "      if(cb2)setTimeout(function(){cb2(null);},0);}\n"
            + "  });\n"
            + "}\n"
            + "var __chrome=window.chrome=window.chrome||{};\n"
            + "__chrome.runtime=__chrome.runtime||{};\n"
            + "__chrome.runtime.id=__extId;\n"
            + "__chrome.runtime.lastError=undefined;\n"
            + "__chrome.runtime.getURL=function(caminho){return __base+String(caminho||'').replace(/^\\//,'');};\n"
            + "__chrome.runtime.getManifest=function(){return __manifest;};\n"
            + "__chrome.runtime.sendMessage=function(){\n"
            + "  var args=Array.prototype.slice.call(arguments);\n"
            + "  var cb=null;\n"
            + "  if(typeof args[args.length-1]==='function')cb=args.pop();\n"
            + "  var msg=args.length>1?args[1]:args[0];\n"
            + "  return __enviar(msg,cb,__contexto==='background'?'popup':'background');\n"
            + "};\n"
            + "__chrome.runtime.onMessage={addListener:function(f){__reg.ouvintes.push(f);},\n"
            + "  removeListener:function(f){var i=__reg.ouvintes.indexOf(f);if(i>=0)__reg.ouvintes.splice(i,1);},\n"
            + "  hasListener:function(f){return __reg.ouvintes.indexOf(f)>=0;}};\n"
            + "__chrome.runtime.onConnect={addListener:function(f){__reg.ouvintesPorta.push(f);},\n"
            + "  removeListener:function(f){var i=__reg.ouvintesPorta.indexOf(f);if(i>=0)__reg.ouvintesPorta.splice(i,1);}};\n"
            + "__chrome.runtime.connect=function(opcoes){\n"
            + "  var nome=(opcoes&&opcoes.name)||'';\n"
            + "  var portId='porta'+(++__reg.contador)+'_'+Date.now()+'_'+Math.floor(Math.random()*1e9);\n"
            + "  var porta=__criarPorta(portId,nome,{id:__extId});\n"
            + "  __reg.portas[portId]=porta;\n"
            + "  if(__ponte){try{__ponte.conectarPorta(__token,__extId,portId,nome,__contexto);}catch(e){}}\n"
            + "  return porta;\n"
            + "};\n"
            + "__chrome.runtime.onInstalled=__evento('runtime.onInstalled');\n"
            + "__chrome.runtime.onStartup=__evento('runtime.onStartup');\n"
            + "__chrome.runtime.onSuspend=__evento('runtime.onSuspend');\n"
            + "__chrome.runtime.openOptionsPage=function(cb){return __chamar('runtime.openOptionsPage',[],cb);};\n"
            + "__chrome.runtime.reload=function(){__chamar('runtime.reload',[],function(){});};\n"
            + "__chrome.runtime.getPlatformInfo=function(cb){return __chamar('runtime.getPlatformInfo',[],cb);};\n"
            + "__chrome.runtime.getBackgroundPage=function(cb){return __chamar('runtime.getBackgroundPage',[],cb);};\n"
            + "__chrome.runtime.setUninstallURL=function(url,cb){return __chamar('runtime.setUninstallURL',[url],cb);};\n"
            + "__chrome.extension=__chrome.extension||{};\n"
            + "__chrome.extension.getURL=__chrome.runtime.getURL;\n"
            + "__chrome.extension.getViews=function(){return [];};\n"
            + "__chrome.extension.getBackgroundPage=function(){return null;};\n"
            + "function __areaStorage(area){\n"
            + "  return {\n"
            + "    get:function(chaves,cb){if(typeof chaves==='function'){cb=chaves;chaves=null;}\n"
            + "      return __chamar('storage.get',[area,chaves===undefined?null:chaves],cb);},\n"
            + "    set:function(itens,cb){return __chamar('storage.set',[area,itens||{}],cb);},\n"
            + "    remove:function(chaves,cb){return __chamar('storage.remove',[area,chaves],cb);},\n"
            + "    clear:function(cb){return __chamar('storage.clear',[area],cb);},\n"
            + "    getBytesInUse:function(chaves,cb){if(typeof chaves==='function'){cb=chaves;chaves=null;}\n"
            + "      return __chamar('storage.getBytesInUse',[area,chaves],cb);},\n"
            + "    onChanged:__evento('storage.onChanged.'+area)\n"
            + "  };\n"
            + "}\n"
            + "__chrome.storage={local:__areaStorage('local'),sync:__areaStorage('sync'),\n"
            + "  session:__areaStorage('session'),managed:__areaStorage('local'),\n"
            + "  onChanged:__evento('storage.onChanged')};\n"
            + "__chrome.i18n={\n"
            + "  getMessage:function(nome,substituicoes){\n"
            + "    var entrada=__mensagens[nome];\n"
            + "    if(!entrada)return '';\n"
            + "    var texto=typeof entrada==='string'?entrada:(entrada.message||'');\n"
            + "    var placeholders=(typeof entrada==='object'&&entrada.placeholders)||{};\n"
            + "    for(var chave in placeholders){\n"
            + "      var conteudo=(placeholders[chave]&&placeholders[chave].content)||'';\n"
            + "      texto=texto.split('$'+chave.toUpperCase()+'$').join(conteudo)\n"
            + "                 .split('$'+chave+'$').join(conteudo);\n"
            + "    }\n"
            + "    if(substituicoes){\n"
            + "      var lista=Array.isArray(substituicoes)?substituicoes:[substituicoes];\n"
            + "      for(var i=0;i<lista.length;i++)texto=texto.split('$'+(i+1)).join(String(lista[i]));\n"
            + "    }\n"
            + "    return texto.split('$$').join('$');\n"
            + "  },\n"
            + "  getUILanguage:function(){return 'pt-BR';},\n"
            + "  getAcceptLanguages:function(cb){return __comCallback(cb,function(c){setTimeout(function(){c(['pt-BR','pt','en']);},0);});},\n"
            + "  detectLanguage:function(texto,cb){return __comCallback(cb,function(c){setTimeout(function(){c({isReliable:false,languages:[{language:'pt',percentage:100}]});},0);});}\n"
            + "};\n"
            + "__chrome.tabs={\n"
            + "  query:function(consulta,cb){if(typeof consulta==='function'){cb=consulta;consulta={};}\n"
            + "    return __chamar('tabs.query',[consulta||{}],cb);},\n"
            + "  get:function(id,cb){return __chamar('tabs.get',[id],cb);},\n"
            + "  getCurrent:function(cb){return __chamar('tabs.getCurrent',[],cb);},\n"
            + "  create:function(props,cb){return __chamar('tabs.create',[props||{}],cb);},\n"
            + "  update:function(id,props,cb){\n"
            + "    if(typeof id==='object'){cb=props;props=id;id=null;}\n"
            + "    return __chamar('tabs.update',[id,props||{}],cb);},\n"
            + "  remove:function(ids,cb){return __chamar('tabs.remove',[ids],cb);},\n"
            + "  reload:function(id,props,cb){\n"
            + "    if(typeof id==='function'){cb=id;id=null;props={};}\n"
            + "    else if(typeof props==='function'){cb=props;props={};}\n"
            + "    return __chamar('tabs.reload',[id,props||{}],cb);},\n"
            + "  sendMessage:function(id,msg,opcoes,cb){\n"
            + "    if(typeof opcoes==='function'){cb=opcoes;}\n"
            + "    return __enviar(msg,cb,'conteudo:'+id);},\n"
            + "  executeScript:function(id,detalhes,cb){\n"
            + "    if(typeof id==='object'){cb=detalhes;detalhes=id;id=null;}\n"
            + "    return __chamar('scripting.executeScript',[{target:{tabId:id},\n"
            + "      files:detalhes&&detalhes.file?[detalhes.file]:undefined,\n"
            + "      code:detalhes&&detalhes.code}],cb);},\n"
            + "  insertCSS:function(id,detalhes,cb){\n"
            + "    if(typeof id==='object'){cb=detalhes;detalhes=id;id=null;}\n"
            + "    return __chamar('scripting.insertCSS',[{target:{tabId:id},\n"
            + "      files:detalhes&&detalhes.file?[detalhes.file]:undefined,\n"
            + "      css:detalhes&&detalhes.code}],cb);},\n"
            + "  captureVisibleTab:function(janela,opcoes,cb){\n"
            + "    if(typeof janela==='function'){cb=janela;}\n"
            + "    else if(typeof opcoes==='function'){cb=opcoes;}\n"
            + "    return __comCallback(cb,function(c){setTimeout(function(){c('');},0);});},\n"
            + "  onCreated:__evento('tabs.onCreated'),onUpdated:__evento('tabs.onUpdated'),\n"
            + "  onRemoved:__evento('tabs.onRemoved'),onActivated:__evento('tabs.onActivated'),\n"
            + "  onMoved:__evento('tabs.onMoved'),onAttached:__evento('tabs.onAttached'),\n"
            + "  onDetached:__evento('tabs.onDetached'),onReplaced:__evento('tabs.onReplaced'),\n"
            + "  onHighlighted:__evento('tabs.onHighlighted'),onZoomChange:__evento('tabs.onZoomChange')\n"
            + "};\n"
            + "__chrome.windows={\n"
            + "  getCurrent:function(opcoes,cb){if(typeof opcoes==='function'){cb=opcoes;}\n"
            + "    return __chamar('windows.getCurrent',[],cb);},\n"
            + "  get:function(id,opcoes,cb){if(typeof opcoes==='function'){cb=opcoes;}\n"
            + "    return __chamar('windows.getCurrent',[],cb);},\n"
            + "  getAll:function(opcoes,cb){if(typeof opcoes==='function'){cb=opcoes;}\n"
            + "    return __chamar('windows.getAll',[],cb);},\n"
            + "  create:function(props,cb){return __chamar('tabs.create',[{url:props&&props.url}],cb);},\n"
            + "  update:function(id,props,cb){return __comCallback(cb,function(c){setTimeout(function(){c({id:1});},0);});},\n"
            + "  remove:function(id,cb){return __comCallback(cb,function(c){setTimeout(c,0);});},\n"
            + "  onCreated:__evento('windows.onCreated'),onRemoved:__evento('windows.onRemoved'),\n"
            + "  onFocusChanged:__evento('windows.onFocusChanged')\n"
            + "};\n"
            + "__chrome.scripting={\n"
            + "  executeScript:function(opcoes,cb){\n"
            + "    var copia={target:opcoes&&opcoes.target,files:opcoes&&opcoes.files,\n"
            + "      args:opcoes&&opcoes.args,world:opcoes&&opcoes.world};\n"
            + "    if(opcoes&&opcoes.func)copia.funcTexto=String(opcoes.func);\n"
            + "    return __chamar('scripting.executeScript',[copia],cb);},\n"
            + "  insertCSS:function(opcoes,cb){return __chamar('scripting.insertCSS',[opcoes||{}],cb);},\n"
            + "  removeCSS:function(opcoes,cb){return __chamar('scripting.removeCSS',[opcoes||{}],cb);},\n"
            + "  registerContentScripts:function(scripts,cb){return __chamar('scripting.registerContentScripts',[scripts||[]],cb);},\n"
            + "  unregisterContentScripts:function(filtro,cb){\n"
            + "    if(typeof filtro==='function'){cb=filtro;filtro=null;}\n"
            + "    return __chamar('scripting.unregisterContentScripts',[filtro],cb);},\n"
            + "  getRegisteredContentScripts:function(filtro,cb){\n"
            + "    if(typeof filtro==='function'){cb=filtro;filtro=null;}\n"
            + "    return __chamar('scripting.getRegisteredContentScripts',[filtro],cb);}\n"
            + "};\n"
            + "__chrome.alarms={\n"
            + "  create:function(nome,detalhes){\n"
            + "    if(typeof nome==='object'){detalhes=nome;nome='';}\n"
            + "    __chamar('alarms.create',[nome||'',detalhes||{}],function(){});},\n"
            + "  get:function(nome,cb){if(typeof nome==='function'){cb=nome;nome='';}\n"
            + "    return __chamar('alarms.get',[nome||''],cb);},\n"
            + "  getAll:function(cb){return __chamar('alarms.getAll',[],cb);},\n"
            + "  clear:function(nome,cb){if(typeof nome==='function'){cb=nome;nome='';}\n"
            + "    return __chamar('alarms.clear',[nome||''],cb);},\n"
            + "  clearAll:function(cb){return __chamar('alarms.clearAll',[],cb);},\n"
            + "  onAlarm:__evento('alarms.onAlarm')\n"
            + "};\n"
            + "__chrome.notifications={\n"
            + "  create:function(id,opcoes,cb){\n"
            + "    if(typeof id==='object'){cb=opcoes;opcoes=id;id='';}\n"
            + "    return __chamar('notifications.create',[id||'',opcoes||{}],cb);},\n"
            + "  update:function(id,opcoes,cb){return __chamar('notifications.create',[id,opcoes||{}],cb);},\n"
            + "  clear:function(id,cb){return __chamar('notifications.clear',[id],cb);},\n"
            + "  getAll:function(cb){return __chamar('notifications.getAll',[],cb);},\n"
            + "  getPermissionLevel:function(cb){return __comCallback(cb,function(c){setTimeout(function(){c('granted');},0);});},\n"
            + "  onClicked:__evento('notifications.onClicked'),\n"
            + "  onClosed:__evento('notifications.onClosed'),\n"
            + "  onButtonClicked:__evento('notifications.onButtonClicked')\n"
            + "};\n"
            + "__chrome.downloads={\n"
            + "  download:function(opcoes,cb){return __chamar('downloads.download',[opcoes||{}],cb);},\n"
            + "  search:function(consulta,cb){return __chamar('downloads.search',[consulta||{}],cb);},\n"
            + "  pause:function(id,cb){return __comCallback(cb,function(c){setTimeout(c,0);});},\n"
            + "  resume:function(id,cb){return __comCallback(cb,function(c){setTimeout(c,0);});},\n"
            + "  cancel:function(id,cb){return __comCallback(cb,function(c){setTimeout(c,0);});},\n"
            + "  erase:function(consulta,cb){return __comCallback(cb,function(c){setTimeout(function(){c([]);},0);});},\n"
            + "  onCreated:__evento('downloads.onCreated'),onChanged:__evento('downloads.onChanged'),\n"
            + "  onErased:__evento('downloads.onErased')\n"
            + "};\n"
            + "__chrome.cookies={\n"
            + "  get:function(detalhes,cb){return __chamar('cookies.get',[detalhes||{}],cb);},\n"
            + "  getAll:function(detalhes,cb){return __chamar('cookies.getAll',[detalhes||{}],cb);},\n"
            + "  set:function(detalhes,cb){return __chamar('cookies.set',[detalhes||{}],cb);},\n"
            + "  remove:function(detalhes,cb){return __chamar('cookies.remove',[detalhes||{}],cb);},\n"
            + "  getAllCookieStores:function(cb){return __comCallback(cb,function(c){setTimeout(function(){c([{id:'0',tabIds:[]}]);},0);});},\n"
            + "  onChanged:__evento('cookies.onChanged')\n"
            + "};\n"
            + "function __acao(){\n"
            + "  return {\n"
            + "    setBadgeText:function(p,cb){return __chamar('action.setBadgeText',[p||{}],cb);},\n"
            + "    getBadgeText:function(p,cb){if(typeof p==='function'){cb=p;p={};}\n"
            + "      return __chamar('action.getBadgeText',[p||{}],cb);},\n"
            + "    setBadgeBackgroundColor:function(p,cb){return __chamar('action.setBadgeBackgroundColor',[p||{}],cb);},\n"
            + "    getBadgeBackgroundColor:function(p,cb){if(typeof p==='function'){cb=p;p={};}\n"
            + "      return __comCallback(cb,function(c){setTimeout(function(){c([27,79,188,255]);},0);});},\n"
            + "    setTitle:function(p,cb){return __chamar('action.setTitle',[p||{}],cb);},\n"
            + "    getTitle:function(p,cb){if(typeof p==='function'){cb=p;p={};}\n"
            + "      return __chamar('action.getTitle',[p||{}],cb);},\n"
            + "    setPopup:function(p,cb){return __chamar('action.setPopup',[p||{}],cb);},\n"
            + "    getPopup:function(p,cb){if(typeof p==='function'){cb=p;p={};}\n"
            + "      return __chamar('action.getPopup',[p||{}],cb);},\n"
            + "    setIcon:function(p,cb){return __comCallback(cb,function(c){setTimeout(c,0);});},\n"
            + "    enable:function(id,cb){if(typeof id==='function'){cb=id;}\n"
            + "      return __comCallback(cb,function(c){setTimeout(c,0);});},\n"
            + "    disable:function(id,cb){if(typeof id==='function'){cb=id;}\n"
            + "      return __comCallback(cb,function(c){setTimeout(c,0);});},\n"
            + "    onClicked:__evento('action.onClicked')\n"
            + "  };\n"
            + "}\n"
            + "__chrome.action=__acao();\n"
            + "__chrome.browserAction=__acao();\n"
            + "__chrome.pageAction=__acao();\n"
            + "__chrome.contextMenus={\n"
            + "  create:function(props,cb){return __chamar('contextMenus.create',[props||{}],cb);},\n"
            + "  update:function(id,props,cb){return __chamar('contextMenus.update',[id,props||{}],cb);},\n"
            + "  remove:function(id,cb){return __chamar('contextMenus.remove',[id],cb);},\n"
            + "  removeAll:function(cb){return __chamar('contextMenus.removeAll',[],cb);},\n"
            + "  onClicked:__evento('contextMenus.onClicked')\n"
            + "};\n"
            + "__chrome.declarativeNetRequest={\n"
            + "  getDynamicRules:function(cb){return __chamar('dnr.getDynamicRules',[],cb);},\n"
            + "  updateDynamicRules:function(opcoes,cb){return __chamar('dnr.updateDynamicRules',[opcoes||{}],cb);},\n"
            + "  getSessionRules:function(cb){return __chamar('dnr.getDynamicRules',[],cb);},\n"
            + "  updateSessionRules:function(opcoes,cb){return __chamar('dnr.updateDynamicRules',[opcoes||{}],cb);},\n"
            + "  getEnabledRulesets:function(cb){return __chamar('dnr.getEnabledRulesets',[],cb);},\n"
            + "  updateEnabledRulesets:function(opcoes,cb){return __chamar('dnr.updateEnabledRulesets',[opcoes||{}],cb);},\n"
            + "  getAvailableStaticRuleCount:function(cb){return __comCallback(cb,function(c){setTimeout(function(){c(30000);},0);});},\n"
            + "  isRegexSupported:function(opcoes,cb){return __comCallback(cb,function(c){setTimeout(function(){c({isSupported:true});},0);});},\n"
            + "  onRuleMatchedDebug:__evento('dnr.onRuleMatchedDebug')\n"
            + "};\n"
            + "__chrome.webNavigation={\n"
            + "  getAllFrames:function(detalhes,cb){return __chamar('webNavigation.getAllFrames',[detalhes||{}],cb);},\n"
            + "  getFrame:function(detalhes,cb){return __chamar('webNavigation.getFrame',[detalhes||{}],cb);},\n"
            + "  onBeforeNavigate:__evento('webNavigation.onBeforeNavigate'),\n"
            + "  onCommitted:__evento('webNavigation.onCommitted'),\n"
            + "  onDOMContentLoaded:__evento('webNavigation.onDOMContentLoaded'),\n"
            + "  onCompleted:__evento('webNavigation.onCompleted'),\n"
            + "  onErrorOccurred:__evento('webNavigation.onErrorOccurred'),\n"
            + "  onHistoryStateUpdated:__evento('webNavigation.onHistoryStateUpdated'),\n"
            + "  onReferenceFragmentUpdated:__evento('webNavigation.onReferenceFragmentUpdated')\n"
            + "};\n"
            + "__chrome.webRequest={\n"
            + "  onBeforeRequest:__evento('webRequest.onBeforeRequest'),\n"
            + "  onBeforeSendHeaders:__evento('webRequest.onBeforeSendHeaders'),\n"
            + "  onSendHeaders:__evento('webRequest.onSendHeaders'),\n"
            + "  onHeadersReceived:__evento('webRequest.onHeadersReceived'),\n"
            + "  onCompleted:__evento('webRequest.onCompleted'),\n"
            + "  onErrorOccurred:__evento('webRequest.onErrorOccurred'),\n"
            + "  onAuthRequired:__evento('webRequest.onAuthRequired'),\n"
            + "  handlerBehaviorChanged:function(cb){return __comCallback(cb,function(c){setTimeout(c,0);});}\n"
            + "};\n"
            + "__chrome.history={\n"
            + "  search:function(consulta,cb){return __chamar('history.search',[consulta||{}],cb);},\n"
            + "  addUrl:function(detalhes,cb){return __chamar('history.addUrl',[detalhes||{}],cb);},\n"
            + "  deleteUrl:function(detalhes,cb){return __chamar('history.deleteUrl',[detalhes||{}],cb);},\n"
            + "  deleteAll:function(cb){return __chamar('history.deleteAll',[],cb);},\n"
            + "  getVisits:function(detalhes,cb){return __comCallback(cb,function(c){setTimeout(function(){c([]);},0);});},\n"
            + "  onVisited:__evento('history.onVisited'),onVisitRemoved:__evento('history.onVisitRemoved')\n"
            + "};\n"
            + "__chrome.bookmarks={\n"
            + "  getTree:function(cb){return __chamar('bookmarks.getTree',[],cb);},\n"
            + "  search:function(consulta,cb){return __chamar('bookmarks.search',[consulta],cb);},\n"
            + "  create:function(marcador,cb){return __chamar('bookmarks.create',[marcador||{}],cb);},\n"
            + "  remove:function(id,cb){return __chamar('bookmarks.remove',[id],cb);},\n"
            + "  get:function(ids,cb){return __chamar('bookmarks.getTree',[],cb);},\n"
            + "  onCreated:__evento('bookmarks.onCreated'),onRemoved:__evento('bookmarks.onRemoved'),\n"
            + "  onChanged:__evento('bookmarks.onChanged')\n"
            + "};\n"
            + "__chrome.offscreen={\n"
            + "  createDocument:function(opcoes,cb){return __chamar('offscreen.createDocument',[opcoes||{}],cb);},\n"
            + "  closeDocument:function(cb){return __chamar('offscreen.closeDocument',[],cb);},\n"
            + "  hasDocument:function(cb){return __chamar('offscreen.hasDocument',[],cb);}\n"
            + "};\n"
            + "__chrome.management={\n"
            + "  getSelf:function(cb){return __chamar('management.getSelf',[],cb);},\n"
            + "  getAll:function(cb){return __chamar('management.getAll',[],cb);},\n"
            + "  onInstalled:__evento('management.onInstalled'),\n"
            + "  onUninstalled:__evento('management.onUninstalled')\n"
            + "};\n"
            + "__chrome.permissions={\n"
            + "  contains:function(p,cb){return __chamar('permissions.contains',[p||{}],cb);},\n"
            + "  request:function(p,cb){return __chamar('permissions.contains',[p||{}],cb);},\n"
            + "  remove:function(p,cb){return __comCallback(cb,function(c){setTimeout(function(){c(false);},0);});},\n"
            + "  getAll:function(cb){return __chamar('permissions.getAll',[],cb);},\n"
            + "  onAdded:__evento('permissions.onAdded'),onRemoved:__evento('permissions.onRemoved')\n"
            + "};\n"
            + "__chrome.idle={\n"
            + "  queryState:function(segundos,cb){return __comCallback(cb,function(c){setTimeout(function(){c('active');},0);});},\n"
            + "  setDetectionInterval:function(){},\n"
            + "  onStateChanged:__evento('idle.onStateChanged')\n"
            + "};\n"
            + "__chrome.power={requestKeepAwake:function(){},releaseKeepAwake:function(){}};\n"
            + "__chrome.sessions={\n"
            + "  getRecentlyClosed:function(filtro,cb){if(typeof filtro==='function'){cb=filtro;}\n"
            + "    return __comCallback(cb,function(c){setTimeout(function(){c([]);},0);});},\n"
            + "  restore:function(id,cb){return __comCallback(cb,function(c){setTimeout(function(){c(null);},0);});},\n"
            + "  onChanged:__evento('sessions.onChanged')\n"
            + "};\n"
            + "__chrome.topSites={get:function(cb){return __chamar('topSites.get',[],cb);}};\n"
            + "__chrome.search={query:function(opcoes,cb){return __chamar('search.query',[opcoes||{}],cb);}};\n"
            + "__chrome.sidePanel={\n"
            + "  open:function(){return Promise.resolve();},\n"
            + "  setOptions:function(){return Promise.resolve();},\n"
            + "  setPanelBehavior:function(){return Promise.resolve();},\n"
            + "  getOptions:function(opcoes,cb){return __comCallback(cb,function(c){setTimeout(function(){c({enabled:false});},0);});}\n"
            + "};\n"
            + "if(__contexto==='background'){\n"
            + "  window.importScripts=function(){\n"
            + "    for(var i=0;i<arguments.length;i++){\n"
            + "      var url=String(arguments[i]);\n"
            + "      if(url.indexOf('://')<0)url=__base+url.replace(/^\\//,'');\n"
            + "      var xhr=new XMLHttpRequest();\n"
            + "      xhr.open('GET',url,false);\n"
            + "      xhr.send();\n"
            + "      if(xhr.status===200||xhr.status===0){(0,eval)(xhr.responseText);}\n"
            + "    }\n"
            + "  };\n"
            + "  var __ouvintesSW={};\n"
            + "  window.addEventListener=window.addEventListener||function(){};\n"
            + "  var __addOriginal=window.addEventListener.bind(window);\n"
            + "  window.addEventListener=function(tipo,fn){\n"
            + "    if(tipo==='install'||tipo==='activate'||tipo==='fetch'||tipo==='message'||tipo==='push'||tipo==='sync'){\n"
            + "      (__ouvintesSW[tipo]=__ouvintesSW[tipo]||[]).push(fn);\n"
            + "      if(tipo==='install'||tipo==='activate'){\n"
            + "        setTimeout(function(){try{fn({type:tipo,waitUntil:function(){}});}catch(e){console.error(e);}},0);\n"
            + "      }\n"
            + "      return;\n"
            + "    }\n"
            + "    return __addOriginal(tipo,fn);\n"
            + "  };\n"
            + "  window.skipWaiting=function(){return Promise.resolve();};\n"
            + "  window.clients={claim:function(){return Promise.resolve();},\n"
            + "    matchAll:function(){return Promise.resolve([]);},\n"
            + "    openWindow:function(url){return __chamar('tabs.create',[{url:url}],null).then(function(){return null;});}};\n"
            + "  window.registration={scope:__base,showNotification:function(titulo,opcoes){\n"
            + "    return __chamar('notifications.create',['',Object.assign({title:titulo},opcoes||{})],null);}};\n"
            + "}\n"
            + "";
}
