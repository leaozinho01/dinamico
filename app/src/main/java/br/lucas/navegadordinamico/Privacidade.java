package br.lucas.navegadordinamico;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Privacidade (LGPD) e assistentes de IA do Dinâmico.
 * Java puro para poder ser testado fora do aparelho com o mesmo código do APK.
 *
 * Regra de ouro: os dados da pessoa ficam só no aparelho dela. O navegador
 * não envia histórico, favoritos, cookies, senhas nem configurações para
 * nenhum servidor nosso, não tem rastreador nosso e não mostra propaganda
 * nossa. Sites visitados, extensões instaladas pela pessoa e o assistente
 * de IA escolhido podem receber dados conforme as regras deles — e só
 * quando a pessoa usa esses serviços.
 */
public final class Privacidade {
    private Privacidade() { }

    public static final String DATA_POLITICA = "28 de dezembro de 2026";
    public static final String ASSISTENTE_PADRAO = "muse";

    /**
     * Assistentes de IA: id, nome mostrado, site oficial, símbolo e arquivo
     * do ícone original embutido (vazio quando o site não deixou baixar o
     * ícone; aí mostramos o símbolo, sem fingir logo oficial).
     * O padrão de fábrica é a Muse (Meta), como o Lucas pediu.
     */
    public static final String[][] ASSISTENTES = {
            {"muse", "Muse (Meta)", "https://muse.ai", "✨", "muse"},
            {"metaai", "Meta AI", "https://meta.ai", "♾️", ""},
            {"chatgpt", "ChatGPT (OpenAI)", "https://chatgpt.com", "💬", "chatgpt"},
            {"gemini", "Gemini (Google)", "https://gemini.google.com", "♊", ""},
            {"copilot", "Microsoft Copilot", "https://copilot.microsoft.com",
                    "🪟", "copilot"},
            {"claude", "Claude (Anthropic)", "https://claude.ai", "🧡", "claude"},
            {"perplexity", "Perplexity", "https://www.perplexity.ai", "🔍",
                    "perplexity"},
            {"grok", "Grok (xAI)", "https://grok.com", "𝕏", "grok"},
            {"deepseek", "DeepSeek", "https://chat.deepseek.com", "🐳", ""},
            {"mistral", "Le Chat (Mistral)", "https://chat.mistral.ai", "🐱", ""},
    };

    /** Devolve a linha do assistente pelo id; id desconhecido volta ao padrão. */
    public static String[] assistente(String id) {
        if (id != null) {
            for (String[] a : ASSISTENTES) {
                if (a[0].equals(id)) return a;
            }
        }
        return ASSISTENTES[0];
    }

    public static boolean assistenteValido(String id) {
        if (id == null) return false;
        for (String[] a : ASSISTENTES) {
            if (a[0].equals(id)) return true;
        }
        return false;
    }

    /** Texto que a pessoa pode colar no assistente, só após ela confirmar. */
    public static String textoPerguntaPagina(String titulo, String url) {
        String t = titulo != null ? titulo.trim() : "";
        String u = url != null ? url.trim() : "";
        StringBuilder sb = new StringBuilder();
        sb.append("Pode me explicar esta página?\n");
        if (!t.isEmpty()) sb.append("Título: ").append(t).append("\n");
        if (!u.isEmpty()) sb.append("Endereço: ").append(u);
        return sb.toString().trim();
    }

    /** Domínio de um endereço, ou "" se não der para saber. */
    public static String dominioDe(String url) {
        if (url == null) return "";
        String u = url.trim().toLowerCase();
        int inicio = u.indexOf("://");
        if (inicio >= 0) u = u.substring(inicio + 3);
        int fim = u.length();
        for (char c : new char[]{'/', '?', '#'}) {
            int p = u.indexOf(c);
            if (p >= 0 && p < fim) fim = p;
        }
        String host = u.substring(0, fim);
        // "https://google.com@evil.com" é evil.com: tira o usuário da frente.
        int arroba = host.lastIndexOf('@');
        if (arroba >= 0) host = host.substring(arroba + 1);
        int porta = host.indexOf(':');
        if (porta >= 0) host = host.substring(0, porta);
        if (host.startsWith("www.")) host = host.substring(4);
        return host;
    }

    /** Verdadeiro se o endereço pertence ao domínio (ou subdomínio dele). */
    public static boolean pertenceAoDominio(String url, String dominio) {
        if (dominio == null || dominio.isEmpty()) return false;
        String host = dominioDe(url);
        return host.equals(dominio) || host.endsWith("." + dominio);
    }

    /**
     * Devolve uma cópia da lista (itens com "url") sem os itens do domínio.
     * Usado para apagar histórico/favoritos de um site específico.
     */
    public static List<Object> semDominio(List<Object> lista, String dominio) {
        List<Object> resultado = new ArrayList<>();
        if (lista == null) return resultado;
        for (Object item : lista) {
            Map<String, Object> mapa = Json.objeto(item);
            String url = mapa != null ? Json.texto(mapa, "url", "") : "";
            if (!pertenceAoDominio(url, dominio)) resultado.add(item);
        }
        return resultado;
    }

    /** Domínios conhecidos a partir de listas com "url" e da lista de domínios. */
    public static List<String> dominiosConhecidos(List<Object> historico,
                                                  List<Object> favoritos,
                                                  List<Object> dominiosVisitados) {
        Map<String, Boolean> vistos = new LinkedHashMap<>();
        adicionarDominios(vistos, historico);
        adicionarDominios(vistos, favoritos);
        if (dominiosVisitados != null) {
            for (Object item : dominiosVisitados) {
                if (item instanceof String) {
                    String d = dominioDe((String) item);
                    if (!d.isEmpty()) vistos.put(d, Boolean.TRUE);
                }
            }
        }
        return new ArrayList<>(vistos.keySet());
    }

    private static void adicionarDominios(Map<String, Boolean> vistos,
                                          List<Object> lista) {
        if (lista == null) return;
        for (Object item : lista) {
            Map<String, Object> mapa = Json.objeto(item);
            if (mapa == null) continue;
            String d = dominioDe(Json.texto(mapa, "url", ""));
            if (!d.isEmpty()) vistos.put(d, Boolean.TRUE);
        }
    }

    /** Política de privacidade curta, em português simples, mostrada no app. */
    public static String politicaPrivacidade() {
        return "Política de privacidade do Dinâmico\n"
                + "Atualizada em " + DATA_POLITICA + ".\n\n"
                + "1. Seus dados ficam no seu aparelho\n"
                + "Histórico, favoritos, cookies, configurações, lista de "
                + "downloads e senhas do cofre ficam guardados só neste "
                + "aparelho. O navegador não envia esses dados para nenhum "
                + "servidor nosso, não tem rastreador nosso e não mostra "
                + "propaganda nossa.\n\n"
                + "2. O que os sites recebem\n"
                + "Ao visitar um site, ele recebe o que qualquer navegador "
                + "mostra para a página abrir (endereço da página, tipo de "
                + "aparelho e os cookies daquele site). Cada site tem a "
                + "própria política de privacidade. Cookies de terceiros "
                + "podem ser desligados em Privacidade e seus dados.\n\n"
                + "3. Extensões e assistente de IA\n"
                + "Extensões que você instala e o assistente de IA que você "
                + "escolhe podem coletar dados conforme as regras deles. O "
                + "navegador mostra as permissões da extensão antes de "
                + "instalar e só compartilha a página com o assistente "
                + "quando você toca e confirma.\n\n"
                + "4. Permissões do aparelho\n"
                + "Notificações, câmera, microfone, localização e arquivos "
                + "só são pedidos quando algo precisa deles, com explicação "
                + "antes, e você decide. Dá para mudar depois nos ajustes "
                + "do Android.\n\n"
                + "5. As leis que protegem você\n"
                + explicacaoLeis() + "\n\n"
                + "6. Seus direitos (LGPD)\n"
                + "Você pode saber, acessar, corrigir e apagar seus dados "
                + "a qualquer hora em Privacidade e seus dados (LGPD), no "
                + "menu do navegador: tudo de uma vez ou por parte, "
                + "inclusive os dados de um site específico. A aba "
                + "anônima não guarda histórico nem dados dos sites.\n\n"
                + "7. Segurança\n"
                + "As senhas do cofre ficam criptografadas no aparelho. A "
                + "cópia de segurança completa só existe protegida por uma "
                + "senha que você escolhe. Nada é compartilhado sem você "
                + "tocar em compartilhar.\n\n"
                + "8. Contato\n"
                + "Responsável pelo aplicativo e contato para assuntos de "
                + "privacidade: [preencher nome e e-mail de contato].\n\n"
                + "Se esta política mudar, a data acima muda junto e a "
                + "versão nova aparece aqui no aplicativo.";
    }

    /**
     * As leis em português simples, só com fatos certos, sem prometer
     * conformidade jurídica total: o navegador cuida dos dados no
     * aparelho e explica o papel de cada lei e de quem fiscaliza.
     */
    public static String explicacaoLeis() {
        return "• LGPD — Lei Geral de Proteção de Dados Pessoais, "
                + "Lei nº 13.709/2018. Ela protege a sua liberdade e a "
                + "sua privacidade e diz como os dados pessoais podem "
                + "ser coletados, usados, guardados e compartilhados. "
                + "Dado pessoal é a informação que identifica ou pode "
                + "identificar uma pessoa; dado sensível, como a "
                + "biometria, tem proteção ainda maior. Os princípios "
                + "incluem finalidade, necessidade, transparência, "
                + "segurança e prevenção: usar só o necessário, para "
                + "um motivo claro, contando para você e cuidando bem. "
                + "Você tem direitos como saber, acessar, corrigir e "
                + "apagar os seus dados.\n"
                + "• Quem fiscaliza é a ANPD — Agência Nacional de "
                + "Proteção de Dados, autarquia de natureza especial "
                + "vinculada ao Ministério da Justiça e Segurança "
                + "Pública. É ela que regulamenta e fiscaliza a LGPD "
                + "no Brasil.\n"
                + "• Lei Felca é o apelido do ECA Digital — Estatuto "
                + "Digital da Criança e do Adolescente, Lei "
                + "nº 15.211/2025, em vigor desde 17 de março de 2026. "
                + "Ela protege crianças e adolescentes na internet, "
                + "exige verificação de idade confiável para conteúdo "
                + "proibido a menores de 18 anos e não aceita a "
                + "simples autodeclaração (\"tenho 18 anos\" num "
                + "clique). A ANPD também fiscaliza essa lei. Os dados "
                + "usados para conferir a idade não podem servir para "
                + "outra coisa, como publicidade.\n"
                + "• Como este navegador cuida disso: tudo fica "
                + "guardado no seu aparelho, sem servidor nosso, sem "
                + "rastreador nosso e sem anúncios nossos. Na "
                + "verificação de idade, a data de nascimento é "
                + "conferida no aparelho e não fica guardada — só o "
                + "resultado de maior de idade verificado, com a data. "
                + "A biometria é feita pelo Android; o navegador não "
                + "guarda foto do rosto nem modelo facial. Os sites "
                + "visitados, as extensões instaladas e o assistente "
                + "escolhido têm as próprias regras deles.";
    }

    /** Explicação curta da tela de privacidade, sem juridiquês. */
    public static String explicacaoPrivacidade() {
        return "Seus dados ficam só neste aparelho: histórico, favoritos, "
                + "cookies, senhas do cofre, configurações e lista de "
                + "downloads.\n\n"
                + "O Dinâmico não envia esses dados para nenhum "
                + "servidor nosso, não tem rastreador nosso e não mostra "
                + "propaganda nossa.\n\n"
                + "Atenção: os sites que você visita, as extensões que você "
                + "instala e o assistente de IA que você escolhe podem "
                + "coletar dados conforme as regras deles. Por isso o "
                + "navegador pede sua permissão antes de câmera, microfone, "
                + "localização e arquivos, mostra as permissões de cada "
                + "extensão antes de instalar e só compartilha uma página "
                + "com o assistente quando você toca e confirma.\n\n"
                + "Pela LGPD, você pode saber, acessar, corrigir e apagar "
                + "seus dados quando quiser, aqui nesta tela.\n\n"
                + "As leis que protegem você:\n" + explicacaoLeis();
    }
}
