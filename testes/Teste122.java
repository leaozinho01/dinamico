import br.lucas.navegadordinamico.CopiaSeguranca;
import br.lucas.navegadordinamico.Json;
import br.lucas.navegadordinamico.Privacidade;
import br.lucas.navegadordinamico.TemaEscuroPagina;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Testes da v1.2.2: privacidade LGPD e assistentes de IA. */
public class Teste122 {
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

    private static Map<String, Object> item(String titulo, String url) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("titulo", titulo);
        m.put("url", url);
        return m;
    }

    public static void main(String[] args) {
        System.out.println("== Assistentes de IA ==");
        verificar("padrão de fábrica é Muse (Meta)",
                "muse".equals(Privacidade.ASSISTENTE_PADRAO)
                        && Privacidade.assistente(null)[1].contains("Muse")
                        && Privacidade.assistente("desconhecido")[0].equals("muse"));
        verificar("lista tem os assistentes pedidos",
                Privacidade.ASSISTENTES.length >= 10
                        && Privacidade.assistenteValido("metaai")
                        && Privacidade.assistenteValido("chatgpt")
                        && Privacidade.assistenteValido("gemini")
                        && Privacidade.assistenteValido("copilot")
                        && Privacidade.assistenteValido("claude")
                        && Privacidade.assistenteValido("perplexity")
                        && Privacidade.assistenteValido("grok")
                        && Privacidade.assistenteValido("deepseek"));
        boolean urlsOk = true;
        for (String[] a : Privacidade.ASSISTENTES) {
            if (!a[2].startsWith("https://")) urlsOk = false;
        }
        verificar("todos os assistentes em endereço https oficial", urlsOk);
        verificar("endereços oficiais conferidos",
                Privacidade.assistente("muse")[2].equals("https://muse.ai")
                        && Privacidade.assistente("metaai")[2]
                                .equals("https://meta.ai")
                        && Privacidade.assistente("chatgpt")[2]
                                .equals("https://chatgpt.com")
                        && Privacidade.assistente("gemini")[2]
                                .equals("https://gemini.google.com")
                        && Privacidade.assistente("copilot")[2]
                                .equals("https://copilot.microsoft.com")
                        && Privacidade.assistente("claude")[2]
                                .equals("https://claude.ai")
                        && Privacidade.assistente("perplexity")[2]
                                .equals("https://www.perplexity.ai")
                        && Privacidade.assistente("grok")[2]
                                .equals("https://grok.com")
                        && Privacidade.assistente("deepseek")[2]
                                .equals("https://chat.deepseek.com"));

        String pergunta = Privacidade.textoPerguntaPagina("Notícia boa",
                "https://exemplo.com/noticia");
        verificar("pergunta sobre a página leva título e endereço",
                pergunta.contains("Notícia boa")
                        && pergunta.contains("https://exemplo.com/noticia"));
        verificar("pergunta sem título não quebra",
                Privacidade.textoPerguntaPagina("", "https://exemplo.com")
                        .contains("https://exemplo.com"));

        System.out.println("== Apagar dados de um site ==");
        verificar("domínio extraído sem www",
                Privacidade.dominioDe("https://www.exemplo.com/pagina?x=1")
                        .equals("exemplo.com"));
        verificar("subdomínio pertence ao domínio",
                Privacidade.pertenceAoDominio("https://mail.exemplo.com/",
                        "exemplo.com")
                        && !Privacidade.pertenceAoDominio(
                                "https://exemplo.com.evil.com/", "exemplo.com")
                        && !Privacidade.pertenceAoDominio(
                                "https://outroexemplo.com/", "exemplo.com"));
        List<Object> historico = new ArrayList<>();
        historico.add(item("A", "https://exemplo.com/a"));
        historico.add(item("B", "https://outro.com/b"));
        historico.add(item("C", "https://sub.exemplo.com/c"));
        List<Object> limpo = Privacidade.semDominio(historico, "exemplo.com");
        verificar("histórico sem o site apagado, resto fica",
                limpo.size() == 1
                        && Json.texto(Json.objeto(limpo.get(0)), "url", "")
                                .contains("outro.com"));
        verificar("lista nula não quebra",
                Privacidade.semDominio(null, "exemplo.com").isEmpty());
        List<Object> dominios = new ArrayList<>();
        dominios.add("exemplo.com");
        List<String> conhecidos = Privacidade.dominiosConhecidos(
                historico, null, dominios);
        verificar("domínios conhecidos sem repetir",
                conhecidos.size() == 3 && conhecidos.contains("exemplo.com")
                        && conhecidos.contains("outro.com"));

        System.out.println("== Política e explicação LGPD ==");
        String politica = Privacidade.politicaPrivacidade();
        verificar("política tem data, LGPD e direitos",
                politica.contains(Privacidade.DATA_POLITICA)
                        && politica.contains("LGPD")
                        && politica.contains("ver, exportar e apagar"));
        verificar("política diz que dados ficam no aparelho, sem rastreador",
                politica.contains("só neste aparelho")
                        && politica.contains("não tem rastreador"));
        verificar("política não inventa empresa, CNPJ nem e-mail",
                politica.contains("[preencher nome e e-mail de contato]")
                        && !politica.contains("@")
                        && !politica.toLowerCase().contains("cnpj"));
        verificar("explicação avisa de sites, extensões e assistente",
                Privacidade.explicacaoPrivacidade().contains("extensões")
                        && Privacidade.explicacaoPrivacidade()
                                .contains("assistente de IA")
                        && Privacidade.explicacaoPrivacidade()
                                .contains("só neste aparelho"));

        System.out.println("== Backup leva privacidade e assistente ==");
        Map<String, Object> ajustes = new LinkedHashMap<>();
        ajustes.put("assistente_ia", "claude");
        ajustes.put("aceitar_cookies_terceiros", false);
        ajustes.put("lembrar_logins_sites", true);
        ajustes.put("reproducao_segundo_plano", false);
        ajustes.put("chave_inventada", "não entra");
        Map<String, Object> filtrados = CopiaSeguranca.filtrarAjustes(ajustes);
        verificar("ajustes de privacidade e assistente entram no backup",
                "claude".equals(filtrados.get("assistente_ia"))
                        && Boolean.FALSE.equals(
                                filtrados.get("aceitar_cookies_terceiros"))
                        && Boolean.TRUE.equals(
                                filtrados.get("lembrar_logins_sites"))
                        && !filtrados.containsKey("chave_inventada"));
        Map<String, Object> copia = new LinkedHashMap<>();
        copia.put("ajustes", ajustes);
        verificar("resumo da cópia mostra o assistente pelo nome",
                CopiaSeguranca.resumir(copia).contains("Claude"));

        System.out.println("== Modo escuro de página ==");
        verificar("página já escura é detectada e não mexida",
                TemaEscuroPagina.jaEstaEscura(18, 18, 18)
                        && !TemaEscuroPagina.jaEstaEscura(255, 255, 255));
        int[] fundoLoja = TemaEscuroPagina.escurecer(255, 255, 255);
        int[] textoClaro = {232, 232, 232};
        verificar("fundo branco da loja vira escuro com texto legível",
                TemaEscuroPagina.fundoPrecisaEscurecer(255, 255, 255)
                        && TemaEscuroPagina.contraste(fundoLoja, textoClaro) >= 7);
        int[] fundoAzulClaro = TemaEscuroPagina.escurecer(210, 228, 255);
        verificar("fundo colorido claro escurece mantendo o tom",
                fundoAzulClaro[2] > fundoAzulClaro[0]
                        && TemaEscuroPagina.contraste(fundoAzulClaro,
                                textoClaro) >= 7);
        verificar("texto escuro da loja precisa clarear; azul de botão fica",
                TemaEscuroPagina.textoPrecisaClarear(32, 33, 36)
                        && !TemaEscuroPagina.fundoPrecisaEscurecer(26, 115, 232));
        verificar("JS sem inversão da página inteira",
                !TemaEscuroPagina.JS.contains("invert")
                        && TemaEscuroPagina.JS.contains("color-scheme:dark")
                        && TemaEscuroPagina.JS.contains("MutationObserver"));

        System.out.println("Resultado: " + passaram + " passaram, "
                + falharam + " falharam.");
        if (falharam > 0) System.exit(1);
    }
}
