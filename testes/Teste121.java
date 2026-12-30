import br.lucas.navegadordinamico.Json;
import br.lucas.navegadordinamico.NucleoExtensoes;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Testes da 1.2.1: background, APIs novas, mídia, Startpage, cookies. */
public class Teste121 {
    private static int passaram = 0;
    private static int falharam = 0;

    private static void conferir(String nome, boolean condicao) {
        if (condicao) {
            passaram++;
            System.out.println("  OK   " + nome);
        } else {
            falharam++;
            System.out.println("  FALHOU " + nome);
        }
    }

    private static byte[] criarZip(String[][] arquivos) throws Exception {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        ZipOutputStream zip = new ZipOutputStream(saida);
        for (String[] arquivo : arquivos) {
            zip.putNextEntry(new ZipEntry(arquivo[0]));
            zip.write(arquivo[1].getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        zip.close();
        return saida.toByteArray();
    }

    public static void main(String[] args) throws Exception {
        System.out.println("== Background / service worker ==");
        byte[] zipSw = criarZip(new String[][]{
                {"manifest.json", "{\"manifest_version\":3,\"name\":\"SW\","
                        + "\"version\":\"1\",\"background\":{\"service_worker\":\"sw.js\"},"
                        + "\"permissions\":[\"alarms\",\"scripting\",\"sidePanel\",\"debugger\"]}"},
                {"sw.js", "chrome.runtime.onInstalled.addListener(function(){});"}});
        NucleoExtensoes.Analise sw = NucleoExtensoes.analisarPacote(zipSw);
        conferir("service worker detectado", sw.erro == null
                && "sw.js".equals(sw.extensao.serviceWorker)
                && sw.extensao.temBackground());
        conferir("APIs não suportadas avisadas (sidePanel/debugger)",
                sw.extensao.apisNaoSuportadas.contains("sidePanel")
                        && sw.extensao.apisNaoSuportadas.contains("debugger"));
        conferir("APIs suportadas não avisadas (alarms/scripting)",
                !sw.extensao.apisNaoSuportadas.contains("alarms")
                        && !sw.extensao.apisNaoSuportadas.contains("scripting"));
        conferir("aviso em português do painel lateral",
                NucleoExtensoes.apiNaoSuportadaEmPortugues("sidePanel")
                        .contains("painel lateral"));

        byte[] zipBg = criarZip(new String[][]{
                {"manifest.json", "{\"manifest_version\":2,\"name\":\"BG\","
                        + "\"version\":\"1\",\"background\":{\"scripts\":[\"a.js\",\"b.js\"],"
                        + "\"persistent\":true}}"},
                {"a.js", ""}, {"b.js", ""}});
        NucleoExtensoes.Analise bg = NucleoExtensoes.analisarPacote(zipBg);
        conferir("background scripts V2 detectados", bg.erro == null
                && bg.extensao.backgroundScripts.size() == 2
                && bg.extensao.temBackground());

        System.out.println("== CRX3 (cabeçalho + zip) ==");
        byte[] zipPuro = criarZip(new String[][]{
                {"manifest.json", "{\"manifest_version\":3,\"name\":\"CRX\","
                        + "\"version\":\"2\"}"}});
        ByteArrayOutputStream crx3 = new ByteArrayOutputStream();
        crx3.write("Cr24".getBytes(StandardCharsets.UTF_8));
        crx3.write(new byte[]{3, 0, 0, 0, 10, 0, 0, 0});
        crx3.write(new byte[10]);
        crx3.write(zipPuro);
        NucleoExtensoes.Analise crx = NucleoExtensoes.analisarPacote(crx3.toByteArray());
        conferir("CRX3 lido", crx.erro == null && "CRX".equals(crx.extensao.nome));

        System.out.println("== Ponte chrome.* completa ==");
        String ponte = NucleoExtensoes.gerarPonteChrome(sw.extensao, "token", "background");
        String[] apis = {"scripting", "alarms", "notifications", "downloads",
                "cookies", "contextMenus", "declarativeNetRequest", "webNavigation",
                "offscreen", "action", "storage", "tabs", "runtime", "i18n"};
        for (String api : apis) {
            conferir("ponte tem chrome." + api, ponte.contains(api));
        }
        conferir("ponte tem connect/onConnect (portas)",
                ponte.contains("connect") && ponte.contains("onConnect"));
        conferir("ponte tem storage.onChanged", ponte.contains("onChanged"));

        System.out.println("== Regras dinâmicas (declarativeNetRequest) ==");
        List<Object> adicionar = Json.lista(Json.analisar(
                "[{\"id\":7,\"priority\":1,\"action\":{\"type\":\"block\"},"
                        + "\"condition\":{\"urlFilter\":\"anuncio.exemplo\"}}]"));
        List<NucleoExtensoes.RegraBloqueio> regras =
                NucleoExtensoes.aplicarAtualizacaoRegras(
                        new ArrayList<NucleoExtensoes.RegraBloqueio>(), null, adicionar);
        conferir("regra dinâmica adicionada", regras.size() == 1
                && regras.get(0).id == 7);
        conferir("regra dinâmica bloqueia",
                "block".equals(NucleoExtensoes.avaliarRegras(
                        regras, "https://anuncio.exemplo/x.js", "script")));
        List<Object> remover = Json.lista(Json.analisar("[7]"));
        regras = NucleoExtensoes.aplicarAtualizacaoRegras(regras, remover, null);
        conferir("regra dinâmica removida", regras.isEmpty());
        conferir("regrasParaJson gera lista",
                NucleoExtensoes.regrasParaJson(regras).isEmpty());

        System.out.println("== Alarmes ==");
        Map<String, Object> detalhes = new LinkedHashMap<>();
        detalhes.put("delayInMinutes", 5);
        long agora = 1_000_000L;
        conferir("alarme em 5 minutos",
                NucleoExtensoes.proximoDisparoAlarme(detalhes, agora)
                        == agora + 5 * 60000L);
        Map<String, Object> quando = new LinkedHashMap<>();
        quando.put("when", agora + 12345);
        conferir("alarme com hora marcada",
                NucleoExtensoes.proximoDisparoAlarme(quando, agora) == agora + 12345);

        System.out.println("== Cookies (chrome.cookies) ==");
        List<Object> cookies = NucleoExtensoes.cookiesParaJson(
                "exemplo.com", "sessao=abc; tema=escuro");
        conferir("cookies lidos do cabeçalho", cookies.size() == 2);
        Map<String, Object> novo = new LinkedHashMap<>();
        novo.put("name", "login");
        novo.put("value", "sim");
        novo.put("path", "/");
        String montado = NucleoExtensoes.montarCookie(novo);
        conferir("cookie montado para gravar",
                montado != null && montado.startsWith("login=sim"));

        System.out.println("== i18n com placeholders ==");
        byte[] zipI18n = criarZip(new String[][]{
                {"manifest.json", "{\"manifest_version\":3,\"name\":\"I18N\","
                        + "\"version\":\"1\",\"default_locale\":\"pt_BR\"}"},
                {"_locales/pt_BR/messages.json",
                        "{\"ola\":{\"message\":\"Olá, $1!\","
                                + "\"placeholders\":{\"nome\":{\"content\":\"$1\"}}}}"}});
        NucleoExtensoes.Analise i18n = NucleoExtensoes.analisarPacote(zipI18n);
        List<Object> subs = Json.lista(Json.analisar("[\"Lucas\"]"));
        conferir("mensagem i18n com substituição",
                "Olá, Lucas!".equals(NucleoExtensoes.formatarMensagemI18n(
                        i18n.extensao, "ola", subs)));

        System.out.println("== Auditoria do código 1.2.1 ==");
        String main = new String(Files.readAllBytes(Paths.get(
                "app/src/main/java/br/lucas/navegadordinamico/MainActivity.java")),
                StandardCharsets.UTF_8);
        String servico = new String(Files.readAllBytes(Paths.get(
                "app/src/main/java/br/lucas/navegadordinamico/ServicoMidia.java")),
                StandardCharsets.UTF_8);
        String manifesto = new String(Files.readAllBytes(Paths.get(
                "app/src/main/AndroidManifest.xml")), StandardCharsets.UTF_8);

        conferir("botão da loja do Google",
                main.contains("Loja de extensões do Google")
                        && main.contains("chromewebstore.google.com/category/extensions"));
        conferir("Startpage forçado uma vez (migração)",
                main.contains("migracao_startpage_121")
                        && main.contains("putString(\"motor_busca\", \"startpage\")")
                        && main.contains("putString(\"motor_busca_anonimo\", \"startpage\")"));
        conferir("reprodução em segundo plano ligada por padrão",
                main.contains("getBoolean(\"reproducao_segundo_plano\", true)"));
        conferir("mídia não é suspensa em segundo plano (Gecko)",
                main.contains("setSuspendMediaWhenInactive"));
        conferir("sessão de mídia do motor ligada à notificação",
                main.contains("setMediaSessionDelegate")
                        && main.contains("atualizarServicoMidia"));
        conferir("play/pausa da notificação comanda o motor",
                main.contains("sessaoMidia.play()") && main.contains("sessaoMidia.pause()"));
        conferir("notificação sempre com play/pausa visível",
                servico.contains("setShowActionsInCompactView(1, 2, 3)")
                        && servico.contains("ic_media_play")
                        && servico.contains("ic_media_pause"));
        conferir("notificação com voltar/avançar/fechar",
                servico.contains("Voltar 10 segundos")
                        && servico.contains("Avançar 10 segundos")
                        && servico.contains("\"Fechar\""));
        conferir("serviço de mídia declarado",
                manifesto.contains("ServicoMidia")
                        && manifesto.contains("FOREGROUND_SERVICE_MEDIA_PLAYBACK")
                        && manifesto.contains("mediaPlayback"));
        conferir("cookies ligados por padrão com opções",
                main.contains("Aceitar cookies")
                        && main.contains("Aceitar cookies de terceiros")
                        && main.contains("Lembrar logins e configurações dos sites")
                        && main.contains("getBoolean(\"aceitar_cookies\", true)"));
        conferir("cookies/logins no perfil do motor",
                main.contains("aplicarCookiesMotor") && main.contains("ACCEPT_ALL"));
        conferir("limpar dados só com confirmação",
                main.contains("mostrarLimparDados") && main.contains("confirmarApagarTudo"));
        conferir("ícones originais dos atalhos embutidos",
                main.contains("iconeAtalho")
                        && Files.exists(Paths.get(
                                "app/src/main/assets/atalhos/youtube.png"))
                        && Files.exists(Paths.get(
                                "app/src/main/assets/atalhos/muse.png"))
                        && Files.exists(Paths.get(
                                "app/src/main/assets/atalhos/instagram.png")));
        conferir("atalho novo busca ícone e guarda em cache",
                main.contains("buscarIconeAtalho")
                        && main.contains("icones-atalhos"));

        System.out.println();
        System.out.println("Resultado: " + passaram + " passaram, "
                + falharam + " falharam.");
        if (falharam > 0) System.exit(1);
    }
}
