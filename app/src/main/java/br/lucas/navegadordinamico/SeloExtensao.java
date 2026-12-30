package br.lucas.navegadordinamico;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Selo de compatibilidade de extensão com o celular, em Java puro.
 *
 * O selo nasce da análise real do manifesto da extensão (versão do
 * manifesto, permissões pedidas e chaves como side_panel, devtools_page,
 * background etc.) comparada ao que o novo motor (GeckoView, o motor do
 * Firefox no Android, com WebExtensions) realmente suporta:
 *
 *   ✅ Funciona no celular — tudo que ela pede é suportado aqui.
 *   ⚠️ Funciona em parte — alguma função não roda ou roda limitada no
 *      celular; os motivos dizem quais, em português simples.
 *   💻 Só no computador — ela depende de recurso que não existe no
 *      celular (painel lateral do Chrome como coração da extensão,
 *      DevTools, debugger, conversar com programas instalados, capturar
 *      aba/tela, informações do sistema...).
 *
 * Sem certeza (permissão desconhecida, manifesto quebrado/incompleto),
 * o selo é ⚠️ explicando a dúvida — nunca um ✅ no chute, e nunca o
 * mesmo selo para todas: cada manifesto é analisado item a item.
 *
 * Permissões opcionais (optional_permissions) nunca derrubam a extensão
 * para 💻 sozinhas: por definição ela funciona sem elas, então viram
 * no máximo um ⚠️ dizendo que aquela função opcional não roda aqui.
 *
 * Como integrar (quem mostra na tela é outro código):
 *   SeloExtensao.Resultado selo = SeloExtensao.analisar(ext.manifest);
 *   texto do selo:  selo.textoSelo        (ex.: "✅ Funciona no celular")
 *   cor do texto:   selo.corArgb          (int ARGB)
 *   cor de fundo:   selo.corFundoArgb     (int ARGB, tom clarinho)
 *   motivos:        selo.motivos          (lista em português simples)
 *   explicação:     selo.explicacao()     (texto pronto p/ detalhe)
 *   legenda da tela: SeloExtensao.LEGENDA (ou SeloExtensao.legenda())
 */
public final class SeloExtensao {
    private SeloExtensao() { }

    // ---------------- níveis do selo ----------------

    public enum Nivel {
        FUNCIONA_NO_CELULAR("✅", "Funciona no celular",
                0xFF1B7A43, 0xFFE6F4EA),
        FUNCIONA_EM_PARTE("⚠️", "Funciona em parte",
                0xFF9A6200, 0xFFFEF7E0),
        SO_NO_COMPUTADOR("💻", "Só no computador",
                0xFF455A64, 0xFFECEFF1);

        public final String simbolo;
        public final String texto;
        /** Cor sugerida do texto do selo (ARGB). */
        public final int corArgb;
        /** Cor sugerida de fundo do selo (ARGB, tom clarinho). */
        public final int corFundoArgb;

        Nivel(String simbolo, String texto, int corArgb, int corFundoArgb) {
            this.simbolo = simbolo;
            this.texto = texto;
            this.corArgb = corArgb;
            this.corFundoArgb = corFundoArgb;
        }

        /** Texto completo do selo, com símbolo: "✅ Funciona no celular". */
        public String textoSelo() {
            return simbolo + " " + texto;
        }
    }

    public static final String TEXTO_FUNCIONA_NO_CELULAR =
            Nivel.FUNCIONA_NO_CELULAR.textoSelo();
    public static final String TEXTO_FUNCIONA_EM_PARTE =
            Nivel.FUNCIONA_EM_PARTE.textoSelo();
    public static final String TEXTO_SO_NO_COMPUTADOR =
            Nivel.SO_NO_COMPUTADOR.textoSelo();

    /** Legenda curta para mostrar na tela de extensões. */
    public static final String LEGENDA =
            "✅ Funciona no celular: tudo que a extensão pede roda aqui.\n"
            + "⚠️ Funciona em parte: ela abre, mas alguma função não roda "
            + "no celular (toque nela para ver quais).\n"
            + "💻 Só no computador: ela depende de recurso que só existe "
            + "no computador.";

    public static String legenda() {
        return LEGENDA;
    }

    // ---------------- resultado ----------------

    public static final class Resultado {
        public final Nivel nivel;
        /** Texto do selo com símbolo, pronto para mostrar. */
        public final String textoSelo;
        public final String simbolo;
        /** Cor sugerida do texto do selo (int ARGB). */
        public final int corArgb;
        /** Cor sugerida de fundo do selo (int ARGB). */
        public final int corFundoArgb;
        /**
         * Motivos do selo em português simples (vazio quando ✅).
         * Primeiro os que prendem no computador, depois os parciais
         * e as dúvidas.
         */
        public final List<String> motivos;
        /**
         * Observações que não mudam o selo: sinais bons (ajustes para
         * o Firefox) e marcas de loja do Chrome que o Firefox ignora.
         */
        public final List<String> observacoes;

        Resultado(Nivel nivel, List<String> motivos, List<String> observacoes) {
            this.nivel = nivel;
            this.textoSelo = nivel.textoSelo();
            this.simbolo = nivel.simbolo;
            this.corArgb = nivel.corArgb;
            this.corFundoArgb = nivel.corFundoArgb;
            this.motivos = Collections.unmodifiableList(
                    new ArrayList<>(motivos));
            this.observacoes = Collections.unmodifiableList(
                    new ArrayList<>(observacoes));
        }

        public boolean funcionaNoCelular() {
            return nivel == Nivel.FUNCIONA_NO_CELULAR;
        }

        public boolean soNoComputador() {
            return nivel == Nivel.SO_NO_COMPUTADOR;
        }

        /** Motivos um por linha, com marcador, para mostrar no detalhe. */
        public String motivosTexto() {
            StringBuilder sb = new StringBuilder();
            for (String motivo : motivos) {
                if (sb.length() > 0) sb.append('\n');
                sb.append("• ").append(motivo);
            }
            return sb.toString();
        }

        /** Explicação completa e simples do selo, pronta para a tela. */
        public String explicacao() {
            StringBuilder sb = new StringBuilder();
            switch (nivel) {
                case FUNCIONA_NO_CELULAR:
                    sb.append("Tudo que ela pede funciona no motor do "
                            + "Firefox neste celular.");
                    break;
                case FUNCIONA_EM_PARTE:
                    sb.append("Ela pode abrir no celular, mas estas "
                            + "partes não funcionam ou funcionam só em "
                            + "parte:");
                    break;
                default:
                    sb.append("Ela depende de recurso que só existe no "
                            + "computador:");
                    break;
            }
            if (!motivos.isEmpty()) {
                sb.append('\n').append(motivosTexto());
            }
            for (String observacao : observacoes) {
                sb.append('\n').append("• ").append(observacao);
            }
            return sb.toString();
        }
    }

    // ---------------- entrada pública ----------------

    /**
     * Analisa o manifesto já lido (formato do Json.java: objetos Map,
     * listas List, textos String, números Double). Lê as permissões de
     * permissions, host_permissions, optional_permissions e
     * optional_host_permissions do próprio manifesto.
     * Manifesto nulo, vazio ou com tipos estranhos não quebra: volta
     * ⚠️ explicando a dúvida.
     */
    public static Resultado analisar(Map<String, Object> manifesto) {
        return analisar(manifesto, null);
    }

    /**
     * Igual a {@link #analisar(Map)}, somando permissões extras pedidas
     * (tratadas como obrigatórias). Permissão extra que no manifesto é
     * apenas opcional não é promovida a obrigatória. Na dúvida, passe
     * só o manifesto: ele já traz as permissões separadas certinhas.
     */
    public static Resultado analisar(Map<String, Object> manifesto,
                                     Collection<String> permissoesExtras) {
        Coletor coletor = new Coletor();
        try {
            analisarInterno(manifesto, permissoesExtras, coletor);
        } catch (Exception e) {
            // Manifesto muito estranho nunca pode derrubar a tela.
            coletor.duvidas.add("Não consegui analisar o manifesto dela "
                    + "direito; sem isso, não dá para garantir que "
                    + "funciona no celular.");
        }
        return coletor.resultado();
    }

    /**
     * Analisa direto do texto do manifest.json. Texto quebrado ou que
     * não é um objeto volta ⚠️ explicando, sem lançar exceção.
     */
    public static Resultado analisarTexto(String manifestoJson) {
        Map<String, Object> manifesto = null;
        try {
            manifesto = Json.objeto(Json.analisar(manifestoJson));
        } catch (Exception e) {
            manifesto = null;
        }
        if (manifesto == null) {
            Coletor coletor = new Coletor();
            coletor.duvidas.add("Não consegui ler o manifesto dela; sem "
                    + "isso, não dá para garantir que funciona no "
                    + "celular.");
            return coletor.resultado();
        }
        return analisar(manifesto);
    }

    // ---------------- análise ----------------

    private static void analisarInterno(Map<String, Object> manifesto,
                                        Collection<String> permissoesExtras,
                                        Coletor coletor) {
        if (manifesto == null || manifesto.isEmpty()) {
            coletor.duvidas.add("O manifesto dela está vazio; não dá "
                    + "para saber se funciona no celular.");
            return;
        }

        // Permissões: obrigatórias, opcionais e de sites (host).
        Set<String> obrigatorias = new LinkedHashSet<>();
        Set<String> opcionais = new LinkedHashSet<>();
        List<String> padroesSites = new ArrayList<>();
        coletarPermissoes(manifesto, "permissions", obrigatorias,
                padroesSites, coletor);
        coletarPermissoes(manifesto, "host_permissions", null,
                padroesSites, coletor);
        coletarPermissoes(manifesto, "optional_permissions", opcionais,
                null, coletor);
        // optional_host_permissions: acesso opcional a sites, sem efeito
        // no selo (ela funciona sem, e o motor sabe pedir depois).
        if (permissoesExtras != null) {
            for (String extra : permissoesExtras) {
                if (extra == null) continue;
                String permissao = extra.trim();
                if (permissao.isEmpty()) continue;
                if (ehPadraoDeSite(permissao)) {
                    padroesSites.add(permissao);
                } else if (!opcionais.contains(permissao)
                        || obrigatorias.contains(permissao)) {
                    // Não promove opcional a obrigatória.
                    obrigatorias.add(permissao);
                }
            }
        }

        analisarVersaoENome(manifesto, coletor);
        analisarPainelLateral(manifesto, obrigatorias, coletor);
        analisarDevTools(manifesto, obrigatorias, coletor);
        analisarPermissoesObrigatorias(obrigatorias, coletor);
        analisarPermissoesOpcionais(manifesto, opcionais, coletor);
        analisarPadroesDeSite(padroesSites, coletor);
        analisarFundo(manifesto, coletor);
        analisarScriptsDeConteudo(manifesto, coletor);
        analisarChaves(manifesto, coletor);
        analisarSinais(manifesto, coletor);
    }

    private static void analisarVersaoENome(Map<String, Object> manifesto,
                                            Coletor coletor) {
        Integer versao = numeroInteiro(manifesto.get("manifest_version"));
        if (versao == null) {
            coletor.duvidas.add("O manifesto não diz a versão "
                    + "(manifest_version); não tenho certeza de como "
                    + "ela se comporta aqui.");
        } else if (versao != 2 && versao != 3) {
            coletor.duvidas.add("Versão de manifesto diferente do comum "
                    + "(manifest_version " + versao + "); ela pode não "
                    + "instalar ou funcionar só em parte.");
        }
        String nome = Json.texto(manifesto, "name");
        String versaoExtensao = Json.texto(manifesto, "version");
        if (nome == null || nome.trim().isEmpty()
                || versaoExtensao == null || versaoExtensao.trim().isEmpty()) {
            coletor.duvidas.add("O manifesto está incompleto (sem nome "
                    + "ou sem versão); ela pode nem instalar direito.");
        }
    }

    /**
     * Painel lateral do Chrome (side_panel / permissão sidePanel): não
     * existe no Firefox do celular. Se ele é o coração da extensão
     * (sem janelinha popup para usar no lugar), é 💻 — é o caso da
     * extensão da Muse. Se ela também tem popup, o resto pode
     * funcionar: ⚠️. Se ela traz a barra lateral do Firefox
     * (sidebar_action), o painel do Chrome é só ignorado: ⚠️ pelo
     * uso limitado da barra no celular.
     */
    private static void analisarPainelLateral(Map<String, Object> manifesto,
                                              Set<String> obrigatorias,
                                              Coletor coletor) {
        boolean temChave = manifesto.containsKey("side_panel");
        boolean pedePermissao = obrigatorias.contains("sidePanel");
        if (!temChave && !pedePermissao) return;
        if (manifesto.containsKey("sidebar_action")) {
            coletor.parciais.add(MOTIVO_BARRA_LATERAL);
            coletor.observacoes.add("O painel lateral do Chrome é "
                    + "ignorado aqui, mas ela também tem a barra "
                    + "lateral do Firefox.");
        } else if (temPopup(manifesto)) {
            coletor.parciais.add("O painel lateral do Chrome (aquela "
                    + "coluna que abre do lado da página) não abre no "
                    + "celular; a janelinha (popup) dela pode funcionar, "
                    + "mas a parte do painel fica de fora.");
        } else {
            coletor.essenciais.add("Ela funciona num painel lateral do "
                    + "Chrome (aquela coluna que abre do lado da "
                    + "página), e esse painel não existe no celular; "
                    + "sem ele, ela não funciona aqui.");
        }
    }

    private static void analisarDevTools(Map<String, Object> manifesto,
                                         Set<String> obrigatorias,
                                         Coletor coletor) {
        if (manifesto.containsKey("devtools_page")
                || obrigatorias.contains("devtools")) {
            coletor.essenciais.add("Ela é feita para as ferramentas de "
                    + "desenvolvedor (DevTools), que só existem no "
                    + "computador; no celular não há onde ela aparecer.");
        }
    }

    private static void analisarPermissoesObrigatorias(
            Set<String> obrigatorias, Coletor coletor) {
        for (String permissao : obrigatorias) {
            // sidePanel e devtools já foram julgados com contexto.
            if (permissao.equals("sidePanel")
                    || permissao.equals("devtools")) {
                continue;
            }
            String base = baseDaPermissao(permissao);
            if (ESSENCIAIS.contains(base)) {
                coletor.essenciais.add("Só existe no computador: "
                        + nomeAmigavel(permissao, base)
                        + ". Sem isso, ela não funciona no celular.");
            } else if (SUPORTADAS.contains(permissao)
                    || SUPORTADAS.contains(base)) {
                // Suportada no Firefox do celular: nada a dizer.
            } else if (NEUTRAS.contains(permissao)
                    || NEUTRAS.contains(base)) {
                // Conhecida e inofensiva aqui (ex.: "background").
            } else if (PARCIAIS.contains(permissao)
                    || PARCIAIS.contains(base)) {
                coletor.parciais.add(motivoParcial(permissao, base));
            } else if (ehAusenteSecundaria(permissao, base)) {
                coletor.parciais.add("Não existe no motor do Firefox "
                        + "do celular: " + nomeAmigavel(permissao, base)
                        + "; essa parte não vai funcionar.");
            } else {
                coletor.duvidas.add("Pede a permissão “" + permissao
                        + "”, que não reconheço neste motor; não tenho "
                        + "certeza se essa parte funciona no celular.");
            }
        }
    }

    private static void analisarPermissoesOpcionais(
            Map<String, Object> manifesto, Set<String> opcionais,
            Coletor coletor) {
        for (String permissao : opcionais) {
            // Já julgada pela chave do manifesto (side_panel/devtools).
            if (permissao.equals("sidePanel")
                    && manifesto.containsKey("side_panel")) continue;
            if (permissao.equals("devtools")
                    && manifesto.containsKey("devtools_page")) continue;
            String base = baseDaPermissao(permissao);
            if (SUPORTADAS.contains(permissao) || SUPORTADAS.contains(base)
                    || NEUTRAS.contains(permissao)
                    || NEUTRAS.contains(base)) {
                continue;
            }
            if (ESSENCIAIS.contains(base)
                    || ehAusenteSecundaria(permissao, base)
                    || permissao.equals("sidePanel")
                    || permissao.equals("devtools")) {
                coletor.parciais.add("Função opcional que não roda no "
                        + "celular: " + nomeAmigavel(permissao, base)
                        + ". O resto dela pode funcionar.");
            } else if (PARCIAIS.contains(permissao)
                    || PARCIAIS.contains(base)) {
                coletor.parciais.add("Função opcional que funciona só "
                        + "em parte no celular: "
                        + nomeAmigavel(permissao, base)
                        + ". O resto dela pode funcionar.");
            } else {
                coletor.observacoes.add("Pede uma permissão opcional "
                        + "que não reconheço (“" + permissao + "”); como "
                        + "é opcional, ela deve funcionar sem essa "
                        + "parte.");
            }
        }
    }

    private static void analisarPadroesDeSite(List<String> padroesSites,
                                              Coletor coletor) {
        for (String padrao : padroesSites) {
            if (padrao.startsWith("file://")) {
                coletor.parciais.add(MOTIVO_ARQUIVOS_DO_APARELHO);
                return;
            }
        }
    }

    private static void analisarFundo(Map<String, Object> manifesto,
                                      Coletor coletor) {
        Object fundoBruto = manifesto.get("background");
        if (fundoBruto == null) return;
        Map<String, Object> fundo = Json.objeto(fundoBruto);
        if (fundo == null) {
            coletor.duvidas.add("A parte de fundo (background) do "
                    + "manifesto está estranha; não tenho certeza se "
                    + "ela roda direito no celular.");
            return;
        }
        String serviceWorker = Json.texto(fundo, "service_worker");
        boolean temServiceWorker = serviceWorker != null
                && !serviceWorker.trim().isEmpty();
        if (temServiceWorker) {
            // O Firefox aceita manifesto V3, mas o trabalhador em
            // segundo plano do Chrome roda com limitações aqui e pode
            // ser parado quando o celular economiza bateria.
            coletor.parciais.add("Usa o trabalhador em segundo plano do "
                    + "Chrome (service worker); no motor do Firefox ele "
                    + "roda com limitações e pode parar quando o "
                    + "celular economiza bateria.");
        }
        List<Object> scripts = Json.lista(fundo.get("scripts"));
        boolean temScripts = scripts != null && !scripts.isEmpty();
        if (temScripts && "module".equals(Json.texto(fundo, "type"))) {
            coletor.duvidas.add("Usa módulos JavaScript na parte de "
                    + "fundo; não tenho certeza se isso carrega igual "
                    + "no Firefox do celular.");
        }
        if (Boolean.TRUE.equals(fundo.get("persistent"))) {
            coletor.observacoes.add("Ela fica ligada em segundo plano "
                    + "o tempo todo; pode gastar um pouco mais de "
                    + "bateria.");
        }
    }

    private static void analisarScriptsDeConteudo(
            Map<String, Object> manifesto, Coletor coletor) {
        List<Object> scripts = Json.lista(manifesto.get("content_scripts"));
        if (scripts == null) return;
        for (Object item : scripts) {
            Map<String, Object> script = Json.objeto(item);
            if (script == null) continue;
            if ("MAIN".equals(Json.texto(script, "world"))) {
                coletor.duvidas.add("Ela injeta código direto no mundo "
                        + "da página (world MAIN); não tenho certeza se "
                        + "isso roda igual no celular.");
            }
            List<Object> matches = Json.lista(script.get("matches"));
            if (matches != null) {
                for (Object match : matches) {
                    if (match instanceof String
                            && ((String) match).startsWith("file://")) {
                        coletor.parciais.add(MOTIVO_ARQUIVOS_DO_APARELHO);
                    }
                }
            }
        }
    }

    /** Chaves do manifesto além das permissões. */
    private static void analisarChaves(Map<String, Object> manifesto,
                                       Coletor coletor) {
        if (manifesto.containsKey("declarative_net_request")) {
            coletor.parciais.add(MOTIVO_REGRAS_DE_BLOQUEIO);
        }
        if (manifesto.containsKey("sidebar_action")) {
            coletor.parciais.add(MOTIVO_BARRA_LATERAL);
        }
        if (manifesto.containsKey("chrome_url_overrides")) {
            coletor.parciais.add("Ela troca páginas internas do "
                    + "navegador (nova aba, página inicial...); no "
                    + "celular isso funciona só em parte ou nem "
                    + "aparece.");
        }
        if (manifesto.containsKey("omnibox")) {
            coletor.parciais.add("Ela quer responder na barra de "
                    + "endereços (omnibox); no celular essa parte não "
                    + "funciona igual.");
        }
        if (manifesto.containsKey("sandbox")) {
            coletor.parciais.add("Páginas em caixa de areia (sandbox) "
                    + "do Chrome não rodam igual no Firefox; essa parte "
                    + "pode não abrir.");
        }
        if (manifesto.containsKey("externally_connectable")) {
            coletor.parciais.add("Conversar com sites e outras "
                    + "extensões de fora pode não funcionar igual no "
                    + "Firefox do celular.");
        }
        if (manifesto.containsKey("oauth2")) {
            coletor.parciais.add("Login com conta do Google pelo "
                    + "Chrome (oauth2): no celular pode pedir passos "
                    + "extras ou falhar.");
        }
        if (manifesto.containsKey("import")
                || manifesto.containsKey("export")) {
            coletor.duvidas.add("Usa módulos compartilhados entre "
                    + "extensões do Chrome; não tenho certeza se isso "
                    + "funciona no celular.");
        }
        if (manifesto.containsKey("experiment_apis")) {
            coletor.parciais.add("Usa APIs experimentais do Firefox, "
                    + "que não rodam na versão comum do navegador.");
        }
        // Chaves de recursos que só existem no computador/ChromeOS.
        for (Map.Entry<String, String> e : CHAVES_PARCIAIS.entrySet()) {
            if (manifesto.containsKey(e.getKey())) {
                coletor.parciais.add(e.getValue());
            }
        }
        // Coisas antigas que não rodam em navegador nenhum de celular.
        if (manifesto.containsKey("app")) {
            coletor.essenciais.add("Isso é um aplicativo antigo do "
                    + "Chrome, não uma extensão comum; ele só roda no "
                    + "computador.");
        }
        if (manifesto.containsKey("legacy")) {
            coletor.essenciais.add("É uma extensão antiga do Firefox "
                    + "(do tipo que foi aposentado); ela não roda no "
                    + "celular.");
        }
        if (manifesto.containsKey("nacl_modules")
                || pedePluginNpapi(manifesto)) {
            coletor.essenciais.add("Depende de plugin antigo "
                    + "(NPAPI/Native Client), que não existe no "
                    + "celular.");
        }
        analisarComandos(manifesto, coletor);
        analisarRecursosAcessiveis(manifesto, coletor);
    }

    private static void analisarComandos(Map<String, Object> manifesto,
                                         Coletor coletor) {
        Map<String, Object> comandos = Json.objeto(manifesto.get("commands"));
        if (comandos == null || comandos.isEmpty()) return;
        boolean temComandoProprio = false;
        for (String comando : comandos.keySet()) {
            if (!comando.startsWith("_execute_")) {
                temComandoProprio = true;
                break;
            }
        }
        if (temComandoProprio) {
            coletor.parciais.add("Atalhos de teclado: no celular, sem "
                    + "teclado físico, essa parte não tem uso.");
        } else {
            coletor.observacoes.add("Tem atalho de teclado; no celular "
                    + "ele simplesmente não é usado.");
        }
    }

    private static void analisarRecursosAcessiveis(
            Map<String, Object> manifesto, Coletor coletor) {
        List<Object> recursos =
                Json.lista(manifesto.get("web_accessible_resources"));
        if (recursos == null) return;
        for (Object item : recursos) {
            Map<String, Object> recurso = Json.objeto(item);
            if (recurso != null
                    && Boolean.TRUE.equals(recurso.get("use_dynamic_url"))) {
                coletor.duvidas.add("Usa endereços dinâmicos do Chrome "
                        + "para os arquivos dela; não tenho certeza se "
                        + "isso funciona igual no celular.");
                return;
            }
        }
    }

    /** Sinais bons e marcas de loja: viram observação, não mudam o selo. */
    private static void analisarSinais(Map<String, Object> manifesto,
                                       Coletor coletor) {
        Map<String, Object> ajustes = Json.objeto(
                manifesto.get("browser_specific_settings"));
        if (ajustes == null) {
            ajustes = Json.objeto(manifesto.get("applications"));
        }
        if (ajustes != null) {
            if (ajustes.containsKey("gecko_android")) {
                coletor.observacoes.add("Tem ajustes para o Firefox do "
                        + "Android, sinal de que foi feita também para "
                        + "o celular.");
            } else if (ajustes.containsKey("gecko")) {
                coletor.observacoes.add("Tem ajustes para o Firefox, "
                        + "sinal de que foi feita também para ele.");
            }
        }
        if (manifesto.containsKey("theme_experiment")) {
            coletor.observacoes.add("Usa tema do Firefox, sinal de que "
                    + "foi feita também para ele.");
        }
        String updateUrl = Json.texto(manifesto, "update_url");
        if (updateUrl != null) {
            String url = updateUrl.toLowerCase();
            if (url.contains("google.com")) {
                coletor.observacoes.add("As atualizações dela vêm da "
                        + "loja do Google; aqui ela não se atualiza "
                        + "sozinha por lá.");
            } else if (url.contains("mozilla.org")) {
                coletor.observacoes.add("As atualizações dela vêm da "
                        + "loja do Firefox (Mozilla).");
            }
        }
        if (manifesto.containsKey("minimum_chrome_version")) {
            coletor.observacoes.add("Foi feita pensando no Chrome "
                    + "(minimum_chrome_version); isso sozinho não "
                    + "impede de funcionar aqui.");
        }
        if (manifesto.containsKey("key")
                || manifesto.containsKey("differential_fingerprint")) {
            coletor.observacoes.add("Tem marcas da loja do Chrome "
                    + "(key/fingerprint); o Firefox simplesmente "
                    + "ignora isso.");
        }
        if ("not_allowed".equals(Json.texto(manifesto, "incognito"))) {
            coletor.observacoes.add("Ela não roda em janela privativa.");
        }
    }

    // ---------------- apoio ----------------

    private static final String MOTIVO_REGRAS_DE_BLOQUEIO =
            "Regras de bloqueio de endereços (declarativeNetRequest): "
            + "no Firefox do celular elas têm limites menores, então "
            + "ela pode bloquear menos que no computador.";
    private static final String MOTIVO_BARRA_LATERAL =
            "Barra lateral do Firefox: no celular o uso dela é "
            + "limitado.";
    private static final String MOTIVO_ARQUIVOS_DO_APARELHO =
            "Pede acesso a arquivos guardados no aparelho (file://); "
            + "no celular esse acesso é bem limitado.";

    private static String motivoParcial(String permissao, String base) {
        if (base.startsWith("declarativeNetRequest")) {
            return MOTIVO_REGRAS_DE_BLOQUEIO;
        }
        if (permissao.equals("sidebarAction")) {
            return MOTIVO_BARRA_LATERAL;
        }
        String detalhe = DETALHES_PARCIAIS.get(permissao);
        if (detalhe == null) detalhe = DETALHES_PARCIAIS.get(base);
        if (detalhe != null) return detalhe;
        return nomeAmigavel(permissao, base)
                + " funciona só em parte no celular.";
    }

    private static boolean ehAusenteSecundaria(String permissao,
                                               String base) {
        return AUSENTES_SECUNDARIAS.contains(permissao)
                || AUSENTES_SECUNDARIAS.contains(base)
                // APIs privadas do Chrome (…Private) e de empresa
                // (enterprise…) não existem no Firefox do celular.
                || base.endsWith("Private")
                || base.startsWith("enterprise");
    }

    private static String nomeAmigavel(String permissao, String base) {
        String nome = NOMES_AMIGAVEIS.get(permissao);
        if (nome == null) nome = NOMES_AMIGAVEIS.get(base);
        if (nome != null) return nome;
        return "a função “" + permissao + "”";
    }

    private static boolean temPopup(Map<String, Object> manifesto) {
        for (String chave : new String[]{"action", "browser_action",
                "page_action"}) {
            Map<String, Object> acao = Json.objeto(manifesto.get(chave));
            if (acao != null) {
                String popup = Json.texto(acao, "default_popup");
                if (popup != null && !popup.trim().isEmpty()) return true;
            }
        }
        return false;
    }

    private static boolean pedePluginNpapi(Map<String, Object> manifesto) {
        Map<String, Object> requisitos =
                Json.objeto(manifesto.get("requirements"));
        if (requisitos == null) return false;
        Map<String, Object> plugins = Json.objeto(requisitos.get("plugins"));
        return plugins != null && Boolean.TRUE.equals(plugins.get("npapi"));
    }

    private static void coletarPermissoes(Map<String, Object> manifesto,
                                          String chave,
                                          Set<String> destino,
                                          List<String> padroesSites,
                                          Coletor coletor) {
        Object bruto = manifesto.get(chave);
        if (bruto == null) return;
        List<Object> lista = Json.lista(bruto);
        if (lista == null) {
            coletor.duvidas.add("A lista de permissões do manifesto "
                    + "está estranha; não tenho certeza do que ela "
                    + "pede.");
            return;
        }
        for (Object item : lista) {
            if (!(item instanceof String)) continue;
            String permissao = ((String) item).trim();
            if (permissao.isEmpty()) continue;
            if (ehPadraoDeSite(permissao)) {
                if (padroesSites != null) padroesSites.add(permissao);
            } else if (destino != null) {
                destino.add(permissao);
            }
        }
    }

    /** Padrão de site (host permission), não permissão de API. */
    private static boolean ehPadraoDeSite(String permissao) {
        return permissao.equals("<all_urls>")
                || permissao.contains("://");
    }

    /** "system.cpu" -> "system"; "identity.email" -> "identity". */
    private static String baseDaPermissao(String permissao) {
        int ponto = permissao.indexOf('.');
        return ponto > 0 ? permissao.substring(0, ponto) : permissao;
    }

    private static Integer numeroInteiro(Object valor) {
        if (valor instanceof Number) {
            return ((Number) valor).intValue();
        }
        if (valor instanceof String) {
            try {
                return Integer.valueOf(((String) valor).trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    private static final class Coletor {
        final Set<String> essenciais = new LinkedHashSet<>();
        final Set<String> parciais = new LinkedHashSet<>();
        final Set<String> duvidas = new LinkedHashSet<>();
        final Set<String> observacoes = new LinkedHashSet<>();

        Resultado resultado() {
            List<String> motivos = new ArrayList<>();
            motivos.addAll(essenciais);
            for (String motivo : parciais) {
                if (!motivos.contains(motivo)) motivos.add(motivo);
            }
            for (String motivo : duvidas) {
                if (!motivos.contains(motivo)) motivos.add(motivo);
            }
            Nivel nivel;
            if (!essenciais.isEmpty()) {
                nivel = Nivel.SO_NO_COMPUTADOR;
            } else if (!parciais.isEmpty() || !duvidas.isEmpty()) {
                nivel = Nivel.FUNCIONA_EM_PARTE;
            } else {
                nivel = Nivel.FUNCIONA_NO_CELULAR;
            }
            return new Resultado(nivel, motivos,
                    new ArrayList<>(observacoes));
        }
    }

    // ---------------- tabelas de suporte (GeckoView/Firefox Android) ----------------

    private static Set<String> conjunto(String... itens) {
        return new HashSet<>(Arrays.asList(itens));
    }

    /** Permissões que o Firefox no Android suporta de verdade. */
    private static final Set<String> SUPORTADAS = conjunto(
            "activeTab", "alarms", "bookmarks", "browsingData",
            "clipboardRead", "clipboardWrite", "contextMenus", "cookies",
            "downloads", "geolocation", "history", "idle", "menus",
            "notifications", "privacy", "scripting", "search", "storage",
            "tabs", "theme", "topSites", "unlimitedStorage",
            "webNavigation", "webRequest",
            // No Firefox o bloqueio em tempo real continua existindo
            // (é assim que bloqueadores V2 funcionam no celular).
            "webRequestBlocking",
            // Não são permissões de verdade, mas aparecem em alguns
            // manifestos e o motor suporta:
            "action", "browserAction", "pageAction", "i18n", "runtime");

    /** Conhecidas e inofensivas aqui; não mudam o selo. */
    private static final Set<String> NEUTRAS = conjunto("background");

    /** Funcionam só em parte / com limites no celular: ⚠️. */
    private static final Set<String> PARCIAIS = conjunto(
            "declarativeNetRequest", "declarativeNetRequestWithHostAccess",
            "declarativeNetRequestFeedback", "proxy", "management",
            "identity", "contentSettings", "sessions", "windows",
            "sidebarAction", "contextualIdentities", "dns",
            "captivePortal");

    /**
     * Não existem no celular, mas são função secundária: ⚠️ listando.
     * (Se forem o coração da extensão, a pessoa vê pelo motivo.)
     */
    private static final Set<String> AUSENTES_SECUNDARIAS = conjunto(
            "accessibilityFeatures", "audio", "autofill", "bluetooth",
            "certificateProvider", "declarativeContent",
            "declarativeWebRequest", "documentScan", "experimental",
            "favicon", "fileBrowserHandler", "fileSystem",
            "fileSystemProvider", "fontSettings", "gcm", "hid", "input",
            "loginState", "mdns", "mediaGalleries", "networking",
            "offscreen", "os", "pageCapture", "pkcs11", "platformKeys",
            "power", "printerProvider", "printing", "processes",
            "readingList", "serial", "signedInDevices", "socket",
            "syncFileSystem", "systemPrivate", "tabGroups", "tts",
            "ttsEngine", "usb", "virtualKeyboard", "vpnProvider",
            "wallpaper", "webRequestAuthProvider", "webview");

    /**
     * Recurso essencial que só existe no computador: 💻.
     * sidePanel e devtools são julgados com contexto (ver acima);
     * aqui ficam os que, pedidos como obrigatórios, prendem a
     * extensão no computador.
     */
    private static final Set<String> ESSENCIAIS = conjunto(
            "debugger", "nativeMessaging", "tabCapture",
            "desktopCapture", "system");

    /** Nome simples em português de cada função, para os motivos. */
    private static final Map<String, String> NOMES_AMIGAVEIS =
            new HashMap<>();
    /** Motivo completo das permissões parciais mais comuns. */
    private static final Map<String, String> DETALHES_PARCIAIS =
            new HashMap<>();
    /** Chaves do manifesto de recurso só de computador: motivo ⚠️. */
    private static final Map<String, String> CHAVES_PARCIAIS =
            new HashMap<>();

    static {
        NOMES_AMIGAVEIS.put("sidePanel",
                "o painel lateral do Chrome (aquela coluna que abre do "
                        + "lado da página)");
        NOMES_AMIGAVEIS.put("devtools",
                "as ferramentas de desenvolvedor (DevTools)");
        NOMES_AMIGAVEIS.put("debugger",
                "o controle profundo do navegador (debugger)");
        NOMES_AMIGAVEIS.put("nativeMessaging",
                "conversar com um programa instalado no aparelho ou no "
                        + "computador");
        NOMES_AMIGAVEIS.put("tabCapture",
                "gravar a aba como vídeo");
        NOMES_AMIGAVEIS.put("desktopCapture",
                "gravar a tela inteira");
        NOMES_AMIGAVEIS.put("system",
                "ver informações do aparelho e do sistema (processador, "
                        + "memória...)");
        NOMES_AMIGAVEIS.put("gcm",
                "As mensagens push do Google (GCM)");
        NOMES_AMIGAVEIS.put("tts",
                "A voz que lê textos do Chrome");
        NOMES_AMIGAVEIS.put("ttsEngine",
                "Ser a voz que lê textos do Chrome");
        NOMES_AMIGAVEIS.put("fontSettings",
                "Mexer nas fontes do navegador");
        NOMES_AMIGAVEIS.put("offscreen",
                "Os documentos escondidos do Chrome (offscreen)");
        NOMES_AMIGAVEIS.put("declarativeContent",
                "As regras para mostrar o botão conforme a página "
                        + "(declarativeContent)");
        NOMES_AMIGAVEIS.put("favicon",
                "Os ícones dos sites do jeito do Chrome (favicon)");
        NOMES_AMIGAVEIS.put("tabGroups",
                "Os grupos de abas do Chrome");
        NOMES_AMIGAVEIS.put("readingList",
                "A lista de leitura do Chrome");
        NOMES_AMIGAVEIS.put("pageCapture",
                "Salvar a página inteira como arquivo (MHTML)");
        NOMES_AMIGAVEIS.put("power",
                "Impedir o aparelho de dormir");
        NOMES_AMIGAVEIS.put("proxy", "Trocar o proxy de rede");
        NOMES_AMIGAVEIS.put("management", "Gerenciar outras extensões");
        NOMES_AMIGAVEIS.put("identity", "O login com conta (identity)");
        NOMES_AMIGAVEIS.put("contentSettings",
                "As regras de conteúdo por site (cookies, JavaScript...)");
        NOMES_AMIGAVEIS.put("sessions",
                "As abas e janelas recentes de outros aparelhos");
        NOMES_AMIGAVEIS.put("windows", "Janelas separadas");
        NOMES_AMIGAVEIS.put("sidebarAction", "A barra lateral do Firefox");
        NOMES_AMIGAVEIS.put("contextualIdentities",
                "Os contêineres de abas");
        NOMES_AMIGAVEIS.put("dns", "Consultar DNS pelo navegador");
        NOMES_AMIGAVEIS.put("captivePortal",
                "Detectar Wi-Fi que pede login (portal cativo)");
        NOMES_AMIGAVEIS.put("vpnProvider", "Ser uma VPN do ChromeOS");
        NOMES_AMIGAVEIS.put("printing", "A impressão do Chrome");
        NOMES_AMIGAVEIS.put("usb", "Conversar com aparelhos USB");
        NOMES_AMIGAVEIS.put("serial", "Conversar com aparelhos seriais");
        NOMES_AMIGAVEIS.put("hid", "Conversar com aparelhos HID");
        NOMES_AMIGAVEIS.put("bluetooth",
                "Conversar com aparelhos Bluetooth");
        NOMES_AMIGAVEIS.put("experimental",
                "As APIs experimentais do Chrome");
        NOMES_AMIGAVEIS.put("pkcs11",
                "Os certificados de segurança do computador (PKCS#11)");

        DETALHES_PARCIAIS.put("proxy",
                "Trocar o proxy de rede: no celular isso funciona só "
                        + "em parte.");
        DETALHES_PARCIAIS.put("management",
                "Gerenciar outras extensões: no celular isso é "
                        + "limitado.");
        DETALHES_PARCIAIS.put("identity",
                "Login com conta (identity): no celular pode pedir "
                        + "passos extras ou falhar.");
        DETALHES_PARCIAIS.put("contentSettings",
                "Regras de conteúdo por site (cookies, JavaScript...): "
                        + "parte delas não existe no celular.");
        DETALHES_PARCIAIS.put("sessions",
                "Abas e janelas recentes de outros aparelhos: no "
                        + "celular isso é limitado.");
        DETALHES_PARCIAIS.put("windows",
                "Janelas separadas: no celular elas viram abas, então "
                        + "essa parte funciona só em parte.");
        DETALHES_PARCIAIS.put("contextualIdentities",
                "Contêineres de abas: no celular o uso é limitado.");
        DETALHES_PARCIAIS.put("dns",
                "Consultar DNS pelo navegador: não tenho certeza se "
                        + "isso roda no celular.");
        DETALHES_PARCIAIS.put("captivePortal",
                "Detectar Wi-Fi que pede login (portal cativo): não "
                        + "tenho certeza se isso roda no celular.");

        CHAVES_PARCIAIS.put("tts_engine",
                "Ser a voz que lê textos do Chrome não existe no motor "
                        + "do Firefox do celular; essa parte não vai "
                        + "funcionar.");
        CHAVES_PARCIAIS.put("input_components",
                "Métodos de entrada do ChromeOS não existem no celular; "
                        + "essa parte não vai funcionar.");
        CHAVES_PARCIAIS.put("file_browser_handlers",
                "Abrir arquivos pelo gerenciador do ChromeOS não existe "
                        + "no celular; essa parte não vai funcionar.");
        CHAVES_PARCIAIS.put("file_system_provider_capabilities",
                "Ser um disco virtual do ChromeOS não existe no "
                        + "celular; essa parte não vai funcionar.");
        CHAVES_PARCIAIS.put("sockets",
                "Conexões de rede diretas do Chrome antigo não existem "
                        + "no celular; essa parte não vai funcionar.");
        CHAVES_PARCIAIS.put("usb_printers",
                "Impressoras USB do ChromeOS não existem no celular; "
                        + "essa parte não vai funcionar.");
    }
}
