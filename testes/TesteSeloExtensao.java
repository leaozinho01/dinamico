import br.lucas.navegadordinamico.Json;
import br.lucas.navegadordinamico.SeloExtensao;

import java.util.Arrays;
import java.util.Map;

/**
 * Testes do selo de compatibilidade de extensões (SeloExtensao),
 * rodando na JVM com o mesmo código que vai dentro do APK.
 * Uso: java TesteSeloExtensao
 */
public class TesteSeloExtensao {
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

    @SuppressWarnings("unchecked")
    private static Map<String, Object> manifesto(String json) {
        return (Map<String, Object>) Json.analisar(json);
    }

    private static SeloExtensao.Resultado selo(String json) {
        return SeloExtensao.analisar(manifesto(json));
    }

    private static void mostrar(String rotulo, SeloExtensao.Resultado r) {
        System.out.println("  [" + rotulo + "] " + r.textoSelo);
        for (String motivo : r.motivos) {
            System.out.println("      motivo: " + motivo);
        }
        for (String observacao : r.observacoes) {
            System.out.println("      observação: " + observacao);
        }
    }

    private static boolean motivosContem(SeloExtensao.Resultado r,
                                         String trecho) {
        for (String motivo : r.motivos) {
            if (motivo.contains(trecho)) return true;
        }
        return false;
    }

    public static void main(String[] args) {
        System.out.println("== ✅ Bloqueador simples (content_scripts + storage) ==");
        SeloExtensao.Resultado bloqueador = selo(
                "{\"manifest_version\":2,\"name\":\"Bloqueador Simples\","
                + "\"version\":\"1.0\","
                + "\"permissions\":[\"storage\",\"webRequest\","
                + "\"webRequestBlocking\",\"<all_urls>\"],"
                + "\"background\":{\"scripts\":[\"fundo.js\"],"
                + "\"persistent\":true},"
                + "\"browser_action\":{\"default_popup\":\"popup.html\"},"
                + "\"content_scripts\":[{\"matches\":[\"<all_urls>\"],"
                + "\"js\":[\"conteudo.js\"],\"run_at\":\"document_start\"}]}");
        mostrar("bloqueador V2", bloqueador);
        verificar("bloqueador simples funciona no celular",
                bloqueador.nivel
                        == SeloExtensao.Nivel.FUNCIONA_NO_CELULAR);
        verificar("texto do selo verde",
                bloqueador.textoSelo.equals("✅ Funciona no celular"));
        verificar("sem motivos quando funciona",
                bloqueador.motivos.isEmpty());
        verificar("padrão de site não vira permissão desconhecida",
                !motivosContem(bloqueador, "all_urls"));

        System.out.println("== ✅ Extensão feita para o Firefox ==");
        SeloExtensao.Resultado firefox = selo(
                "{\"manifest_version\":2,\"name\":\"Feita pro Firefox\","
                + "\"version\":\"2.0\","
                + "\"browser_specific_settings\":{\"gecko\":"
                + "{\"id\":\"exemplo@lucas\"}},"
                + "\"permissions\":[\"storage\",\"tabs\",\"cookies\","
                + "\"alarms\",\"notifications\",\"contextMenus\","
                + "\"history\",\"bookmarks\",\"downloads\"],"
                + "\"browser_action\":{\"default_popup\":\"popup.html\"},"
                + "\"content_scripts\":[{\"matches\":[\"https://*/*\"],"
                + "\"js\":[\"a.js\"]}]}");
        mostrar("firefox", firefox);
        verificar("extensão do Firefox funciona no celular",
                firefox.funcionaNoCelular());
        verificar("sinal bom do Firefox vira observação",
                firefox.observacoes.toString().contains("Firefox"));

        System.out.println("== ✅ Marcas do Chrome sozinhas não rebaixam ==");
        SeloExtensao.Resultado marcasChrome = selo(
                "{\"manifest_version\":3,\"name\":\"Com Marcas\","
                + "\"version\":\"1.0\",\"minimum_chrome_version\":\"120\","
                + "\"key\":\"MIIBIjANBg==\","
                + "\"update_url\":\"https://clients2.google.com/service/"
                + "update2/crx\","
                + "\"permissions\":[\"storage\",\"activeTab\",\"scripting\"],"
                + "\"host_permissions\":[\"https://*/*\"],"
                + "\"action\":{\"default_popup\":\"popup.html\"},"
                + "\"content_scripts\":[{\"matches\":[\"https://*/*\"],"
                + "\"js\":[\"a.js\"]}]}");
        mostrar("marcas do Chrome", marcasChrome);
        verificar("minimum_chrome_version/key/update_url não rebaixam",
                marcasChrome.funcionaNoCelular());
        verificar("marcas do Chrome viram observação",
                marcasChrome.observacoes.size() >= 2);

        System.out.println("== 💻 Extensão da Muse (painel lateral) ==");
        SeloExtensao.Resultado muse = selo(
                "{\"manifest_version\":3,\"name\":\"Muse\","
                + "\"version\":\"1.0\",\"minimum_chrome_version\":\"116\","
                + "\"permissions\":[\"sidePanel\",\"storage\",\"activeTab\","
                + "\"scripting\"],"
                + "\"host_permissions\":[\"<all_urls>\"],"
                + "\"background\":{\"service_worker\":\"fundo.js\"},"
                + "\"action\":{\"default_title\":\"Muse\"},"
                + "\"side_panel\":{\"default_path\":\"painel.html\"}}");
        mostrar("Muse", muse);
        verificar("extensão de painel lateral é só no computador",
                muse.nivel == SeloExtensao.Nivel.SO_NO_COMPUTADOR);
        verificar("texto do selo de computador",
                muse.textoSelo.equals("💻 Só no computador"));
        verificar("motivo explica o painel lateral",
                motivosContem(muse, "painel lateral"));

        System.out.println("== ⚠️ Painel lateral com popup de reserva ==");
        SeloExtensao.Resultado painelComPopup = selo(
                "{\"manifest_version\":3,\"name\":\"Painel e Popup\","
                + "\"version\":\"1.0\","
                + "\"permissions\":[\"sidePanel\",\"storage\"],"
                + "\"action\":{\"default_popup\":\"popup.html\"},"
                + "\"side_panel\":{\"default_path\":\"painel.html\"},"
                + "\"content_scripts\":[{\"matches\":[\"https://*/*\"],"
                + "\"js\":[\"a.js\"]}]}");
        mostrar("painel+popup", painelComPopup);
        verificar("painel com popup funciona em parte (não é 💻)",
                painelComPopup.nivel
                        == SeloExtensao.Nivel.FUNCIONA_EM_PARTE);
        verificar("motivo diz que o painel fica de fora",
                motivosContem(painelComPopup, "painel lateral"));

        System.out.println("== ⚠️ MV3 service_worker + declarativeNetRequest ==");
        SeloExtensao.Resultado mv3 = selo(
                "{\"manifest_version\":3,\"name\":\"Bloqueador MV3\","
                + "\"version\":\"3.0\","
                + "\"permissions\":[\"storage\",\"declarativeNetRequest\","
                + "\"alarms\"],"
                + "\"host_permissions\":[\"<all_urls>\"],"
                + "\"background\":{\"service_worker\":\"fundo.js\"},"
                + "\"action\":{\"default_popup\":\"popup.html\"},"
                + "\"declarative_net_request\":{\"rule_resources\":"
                + "[{\"id\":\"regras\",\"enabled\":true,"
                + "\"path\":\"regras.json\"}]}}");
        mostrar("MV3 DNR", mv3);
        verificar("MV3 com service worker funciona em parte",
                mv3.nivel == SeloExtensao.Nivel.FUNCIONA_EM_PARTE);
        verificar("texto do selo amarelo",
                mv3.textoSelo.equals("⚠️ Funciona em parte"));
        verificar("motivo cita o service worker",
                motivosContem(mv3, "service worker"));
        verificar("motivo cita as regras de bloqueio",
                motivosContem(mv3, "declarativeNetRequest"));
        verificar("regra de bloqueio não duplica o motivo",
                mv3.motivos.size() == 2);

        System.out.println("== 💻 Recursos essenciais ausentes ==");
        String[][] essenciais = {
                {"nativeMessaging", "programa instalado"},
                {"debugger", "debugger"},
                {"tabCapture", "gravar a aba"},
                {"desktopCapture", "gravar a tela"},
                {"system.cpu", "informações do aparelho"},
        };
        for (String[] caso : essenciais) {
            SeloExtensao.Resultado r = selo(
                    "{\"manifest_version\":2,\"name\":\"Essencial\","
                    + "\"version\":\"1.0\",\"permissions\":[\"storage\",\""
                    + caso[0] + "\"],"
                    + "\"background\":{\"scripts\":[\"fundo.js\"]}}");
            mostrar(caso[0], r);
            verificar(caso[0] + " é só no computador",
                    r.soNoComputador()
                            && motivosContem(r, caso[1]));
        }
        SeloExtensao.Resultado devtools = selo(
                "{\"manifest_version\":2,\"name\":\"DevTools\","
                + "\"version\":\"1.0\",\"devtools_page\":\"devtools.html\"}");
        mostrar("devtools_page", devtools);
        verificar("devtools_page é só no computador",
                devtools.soNoComputador()
                        && motivosContem(devtools, "DevTools"));

        System.out.println("== ⚠️ Funções secundárias ausentes/parciais ==");
        SeloExtensao.Resultado secundarias = selo(
                "{\"manifest_version\":2,\"name\":\"Secundárias\","
                + "\"version\":\"1.0\","
                + "\"permissions\":[\"storage\",\"gcm\",\"tts\","
                + "\"fontSettings\",\"proxy\",\"management\",\"identity\","
                + "\"windows\",\"sessions\",\"contentSettings\","
                + "\"declarativeContent\",\"offscreen\"]}");
        mostrar("secundárias", secundarias);
        verificar("secundárias ausentes/parciais = funciona em parte",
                secundarias.nivel
                        == SeloExtensao.Nivel.FUNCIONA_EM_PARTE);
        verificar("motivos listam gcm, tts e fontes",
                motivosContem(secundarias, "GCM")
                        && motivosContem(secundarias, "voz que lê")
                        && motivosContem(secundarias, "fontes"));
        verificar("motivos listam proxy e identity",
                motivosContem(secundarias, "proxy")
                        && motivosContem(secundarias, "identity"));

        System.out.println("== ⚠️ Chaves parciais do manifesto ==");
        String[][] chaves = {
                {"\"chrome_url_overrides\":{\"newtab\":\"nova.html\"}",
                        "páginas internas"},
                {"\"omnibox\":{\"keyword\":\"busca\"}", "omnibox"},
                {"\"sandbox\":{\"pages\":[\"caixa.html\"]}", "sandbox"},
                {"\"oauth2\":{\"client_id\":\"x\"}", "oauth2"},
                {"\"externally_connectable\":{\"matches\":"
                        + "[\"https://exemplo.com/*\"]}", "de fora"},
                {"\"commands\":{\"atalho\":{\"suggested_key\":"
                        + "{\"default\":\"Ctrl+Shift+Y\"}}}",
                        "Atalhos de teclado"},
                {"\"sidebar_action\":{\"default_panel\":\"barra.html\"}",
                        "Barra lateral"},
        };
        for (String[] caso : chaves) {
            SeloExtensao.Resultado r = selo(
                    "{\"manifest_version\":2,\"name\":\"Chave\","
                    + "\"version\":\"1.0\",\"permissions\":[\"storage\"],"
                    + caso[0] + "}");
            verificar("chave parcial gera ⚠️ (" + caso[1] + ")",
                    r.nivel == SeloExtensao.Nivel.FUNCIONA_EM_PARTE
                            && motivosContem(r, caso[1]));
        }
        SeloExtensao.Resultado soExecute = selo(
                "{\"manifest_version\":2,\"name\":\"Só Atalho\","
                + "\"version\":\"1.0\",\"permissions\":[\"storage\"],"
                + "\"commands\":{\"_execute_browser_action\":"
                + "{\"suggested_key\":{\"default\":\"Ctrl+Shift+K\"}}},"
                + "\"browser_action\":{\"default_popup\":\"popup.html\"}}");
        verificar("atalho só de abrir o popup não rebaixa",
                soExecute.funcionaNoCelular());

        System.out.println("== ⚠️ Permissão desconhecida = dúvida ==");
        SeloExtensao.Resultado desconhecida = selo(
                "{\"manifest_version\":2,\"name\":\"Misteriosa\","
                + "\"version\":\"1.0\","
                + "\"permissions\":[\"storage\",\"teletransporte\"]}");
        mostrar("desconhecida", desconhecida);
        verificar("permissão desconhecida funciona em parte",
                desconhecida.nivel
                        == SeloExtensao.Nivel.FUNCIONA_EM_PARTE);
        verificar("motivo mostra a dúvida com o nome da permissão",
                motivosContem(desconhecida, "teletransporte")
                        && motivosContem(desconhecida, "não tenho certeza"));

        System.out.println("== ⚠️ Opcional ausente não prende no computador ==");
        SeloExtensao.Resultado opcional = selo(
                "{\"manifest_version\":2,\"name\":\"Opcional\","
                + "\"version\":\"1.0\",\"permissions\":[\"storage\"],"
                + "\"optional_permissions\":[\"nativeMessaging\","
                + "\"tabs\"]}");
        mostrar("opcional", opcional);
        verificar("nativeMessaging opcional é ⚠️, não 💻",
                opcional.nivel == SeloExtensao.Nivel.FUNCIONA_EM_PARTE
                        && motivosContem(opcional, "opcional"));

        System.out.println("== Manifesto vazio/quebrado não quebra ==");
        verificar("manifesto vazio é ⚠️",
                SeloExtensao.analisar(manifesto("{}")).nivel
                        == SeloExtensao.Nivel.FUNCIONA_EM_PARTE);
        verificar("manifesto nulo é ⚠️",
                SeloExtensao.analisar(null).nivel
                        == SeloExtensao.Nivel.FUNCIONA_EM_PARTE);
        verificar("texto quebrado é ⚠️",
                SeloExtensao.analisarTexto("{quebrado").nivel
                        == SeloExtensao.Nivel.FUNCIONA_EM_PARTE);
        verificar("texto que não é objeto é ⚠️",
                SeloExtensao.analisarTexto("[1,2,3]").nivel
                        == SeloExtensao.Nivel.FUNCIONA_EM_PARTE);
        verificar("texto nulo é ⚠️",
                SeloExtensao.analisarTexto(null).nivel
                        == SeloExtensao.Nivel.FUNCIONA_EM_PARTE);
        SeloExtensao.Resultado tiposErrados = selo(
                "{\"manifest_version\":\"três\",\"permissions\":\"storage\","
                + "\"background\":\"fundo.js\",\"side_panel\":\"painel\"}");
        mostrar("tipos errados", tiposErrados);
        verificar("tipos errados não quebram e geram ⚠️ ou 💻",
                tiposErrados.nivel != SeloExtensao.Nivel.FUNCIONA_NO_CELULAR);
        verificar("sem nome/versão gera dúvida",
                motivosContem(selo("{\"manifest_version\":2,"
                        + "\"permissions\":[\"storage\"]}"), "incompleto"));

        System.out.println("== Permissões extras ==");
        Map<String, Object> base = manifesto(
                "{\"manifest_version\":2,\"name\":\"Base\","
                + "\"version\":\"1.0\",\"permissions\":[\"storage\"],"
                + "\"optional_permissions\":[\"nativeMessaging\"]}");
        verificar("extra obrigatória essencial vira 💻",
                SeloExtensao.analisar(base,
                        Arrays.asList("debugger")).soNoComputador());
        verificar("extra que é opcional no manifesto não é promovida",
                SeloExtensao.analisar(base,
                        Arrays.asList("nativeMessaging")).nivel
                        == SeloExtensao.Nivel.FUNCIONA_EM_PARTE);

        System.out.println("== Cores, legenda e explicação ==");
        verificar("cores diferentes por nível",
                bloqueador.corArgb != mv3.corArgb
                        && mv3.corArgb != muse.corArgb
                        && bloqueador.corArgb != muse.corArgb);
        verificar("cores têm alfa cheio (ARGB)",
                (bloqueador.corArgb >>> 24) == 0xFF
                        && (mv3.corFundoArgb >>> 24) == 0xFF);
        verificar("legenda explica os três selos",
                SeloExtensao.LEGENDA.contains("✅ Funciona no celular")
                        && SeloExtensao.LEGENDA.contains("⚠️ Funciona em parte")
                        && SeloExtensao.LEGENDA.contains("💻 Só no computador")
                        && SeloExtensao.legenda().equals(SeloExtensao.LEGENDA));
        verificar("explicação do ✅ é frase completa",
                bloqueador.explicacao().contains("funciona no motor"));
        verificar("explicação do 💻 lista o motivo",
                muse.explicacao().contains("painel lateral"));
        verificar("motivosTexto junta com marcador",
                mv3.motivosTexto().contains("• "));

        System.out.println();
        System.out.println("Resultado: " + passaram + " passaram, "
                + falharam + " falharam.");
        if (falharam > 0) System.exit(1);
    }
}
