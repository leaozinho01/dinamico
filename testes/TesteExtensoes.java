import br.lucas.navegadordinamico.Json;
import br.lucas.navegadordinamico.NucleoExtensoes;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Teste automatizado do motor de extensões, rodando na JVM com o mesmo
 * código (Json + NucleoExtensoes) que vai dentro do APK.
 * Uso: java TesteExtensoes <extensao-exemplo.zip> <extensao-exemplo.crx>
 */
public class TesteExtensoes {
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

    public static void main(String[] args) throws Exception {
        byte[] zip = Files.readAllBytes(Paths.get(args[0]));
        byte[] crx = Files.readAllBytes(Paths.get(args[1]));

        System.out.println("== Instalador lê o .zip de exemplo ==");
        NucleoExtensoes.Analise analise = NucleoExtensoes.analisarPacote(zip);
        conferir("sem erro", analise.erro == null);
        conferir("extensão reconhecida", analise.extensao != null);
        NucleoExtensoes.Extensao ext = analise.extensao;
        conferir("nome lido do manifest",
                ext != null && ext.nome.contains("Exemplo do Lucas"));
        conferir("versão lida", ext != null && ext.versao.equals("1.0.0"));
        conferir("manifest V3", ext != null && ext.manifestVersion == 3);
        conferir("popup detectado", ext != null && "popup.html".equals(ext.popup));
        conferir("página de opções detectada",
                ext != null && "opcoes.html".equals(ext.opcoes));
        conferir("ícone detectado", ext != null && "icone.png".equals(ext.icone));
        conferir("permissão storage lida",
                ext != null && ext.permissoes.contains("storage"));
        conferir("1 content script", ext != null && ext.scripts.size() == 1);
        conferir("arquivos extraídos", analise.arquivos.containsKey("conteudo.js")
                && analise.arquivos.containsKey("popup.html"));
        conferir("id no formato do Chrome (32 letras a-p)",
                ext != null && ext.id.matches("[a-p]{32}"));

        System.out.println("== Instalador lê o .crx de exemplo ==");
        NucleoExtensoes.Analise analiseCrx = NucleoExtensoes.analisarPacote(crx);
        conferir("crx sem erro", analiseCrx.erro == null);
        conferir("mesma extensão do zip",
                analiseCrx.extensao != null && analiseCrx.extensao.id.equals(ext.id));

        System.out.println("== Padrões de URL do Chrome ==");
        NucleoExtensoes.ScriptConteudo script = ext.scripts.get(0);
        conferir("casa https://www.google.com/",
                NucleoExtensoes.scriptCasaUrl(script, "https://www.google.com/"));
        conferir("casa http://exemplo.com/pagina",
                NucleoExtensoes.scriptCasaUrl(script, "http://exemplo.com/pagina"));
        conferir("não casa about:inicio",
                !NucleoExtensoes.scriptCasaUrl(script, "about:inicio"));
        conferir("*.dominio casa subdomínio",
                NucleoExtensoes.casaPadraoUrl("https://*.exemplo.com/*",
                        "https://loja.exemplo.com/produto"));
        conferir("*.dominio casa o próprio domínio",
                NucleoExtensoes.casaPadraoUrl("https://*.exemplo.com/*",
                        "https://exemplo.com/"));
        conferir("*.dominio não casa outro domínio",
                !NucleoExtensoes.casaPadraoUrl("https://*.exemplo.com/*",
                        "https://outro.com/"));
        conferir("* não casa file://",
                !NucleoExtensoes.casaPadraoUrl("*://*/*", "file:///sdcard/x.html"));
        conferir("<all_urls> casa https",
                NucleoExtensoes.casaPadraoUrl("<all_urls>", "https://exemplo.com/"));

        System.out.println("== Injeção gerada para a página ==");
        Map<String, String> conteudos = new LinkedHashMap<>();
        conteudos.put("conteudo.js", new String(
                analise.arquivos.get("conteudo.js"), StandardCharsets.UTF_8));
        conteudos.put("conteudo.css", new String(
                analise.arquivos.get("conteudo.css"), StandardCharsets.UTF_8));
        String injecao = NucleoExtensoes.gerarInjecao(
                ext, script, "document_idle", "token-teste", conteudos);
        conferir("contém a ponte chrome.storage",
                injecao.contains("chrome.storage") || injecao.contains("__chrome.storage"));
        conferir("contém chrome.runtime.onMessage",
                injecao.contains("onMessage"));
        conferir("contém o código do content script",
                injecao.contains("aviso-extensao-exemplo"));
        conferir("contém o CSS da extensão",
                injecao.contains("#aviso-extensao-exemplo"));
        conferir("contém o token de segurança", injecao.contains("token-teste"));
        conferir("guarda contra injeção dupla", injecao.contains("extDinamico_"));

        System.out.println("== Ponte do popup ==");
        String pontePopup = NucleoExtensoes.gerarPonteChrome(ext, "token-popup", "popup");
        conferir("popup tem chrome.tabs.sendMessage",
                pontePopup.contains("tabs.sendMessage") || pontePopup.contains("__chrome.tabs"));
        conferir("popup tem chrome.storage.local", pontePopup.contains("storage.local")
                || pontePopup.contains("__chrome.storage"));
        conferir("popup tem getURL da extensão",
                pontePopup.contains("extensao.dinamico/" + ext.id));

        System.out.println("== Regras declarativeNetRequest ==");
        conferir("regra de exemplo carregada", ext.regras.size() == 1);
        conferir("bloqueia o domínio da regra",
                "block".equals(NucleoExtensoes.avaliarRegras(ext.regras,
                        "https://anuncios-exemplo.invalid/banner.js", "script")));
        conferir("não bloqueia site comum",
                NucleoExtensoes.avaliarRegras(ext.regras,
                        "https://www.google.com/", "script") == null);
        conferir("respeita o tipo de recurso",
                NucleoExtensoes.avaliarRegras(ext.regras,
                        "https://anuncios-exemplo.invalid/pagina", "main_frame") == null);
        java.util.List<NucleoExtensoes.RegraBloqueio> regrasRedir =
                NucleoExtensoes.interpretarRegras(
                        "[{\"id\":1,\"priority\":1,\"action\":{\"type\":\"redirect\","
                        + "\"redirect\":{\"url\":\"https://exemplo.com/novo\"}},"
                        + "\"condition\":{\"urlFilter\":\"||velho.exemplo.com^\"}}]");
        conferir("redirecionamento funciona",
                "https://exemplo.com/novo".equals(NucleoExtensoes.avaliarRegras(
                        regrasRedir, "https://velho.exemplo.com/pagina", "main_frame")));

        System.out.println("== Segurança do instalador ==");
        byte[] zipPerigoso = criarZip(new String[][]{
                {"manifest.json", "{\"manifest_version\":3,\"name\":\"X\",\"version\":\"1\"}"},
                {"../fora.txt", "perigoso"}});
        NucleoExtensoes.Analise perigosa = NucleoExtensoes.analisarPacote(zipPerigoso);
        conferir("zip slip é recusado", perigosa.erro != null);
        byte[] zipSemManifest = criarZip(new String[][]{{"leia-me.txt", "oi"}});
        conferir("sem manifest.json é recusado",
                NucleoExtensoes.analisarPacote(zipSemManifest).erro != null);
        conferir("arquivo qualquer é recusado",
                NucleoExtensoes.analisarPacote("não é zip".getBytes(
                        StandardCharsets.UTF_8)).erro != null);
        byte[] zipPasta = criarZip(new String[][]{
                {"minha-extensao/manifest.json",
                        "{\"manifest_version\":2,\"name\":\"Na Pasta\",\"version\":\"2.0\","
                        + "\"browser_action\":{\"default_popup\":\"pop.html\"},"
                        + "\"content_scripts\":[{\"matches\":[\"https://*/*\"],"
                        + "\"js\":[\"a.js\"],\"run_at\":\"document_start\"}]}"},
                {"minha-extensao/a.js", "console.log('oi');"},
                {"minha-extensao/pop.html", "<html></html>"}});
        NucleoExtensoes.Analise naPasta = NucleoExtensoes.analisarPacote(zipPasta);
        conferir("manifest dentro de pasta raiz é aceito (V2)",
                naPasta.erro == null && naPasta.extensao.manifestVersion == 2
                        && "pop.html".equals(naPasta.extensao.popup)
                        && naPasta.extensao.scripts.size() == 1
                        && "document_start".equals(naPasta.extensao.scripts.get(0).runAt));

        System.out.println("== i18n __MSG__ ==");
        byte[] zipI18n = criarZip(new String[][]{
                {"manifest.json", "{\"manifest_version\":3,\"name\":\"__MSG_nome__\","
                        + "\"version\":\"1\",\"default_locale\":\"en\"}"},
                {"_locales/pt_BR/messages.json",
                        "{\"nome\":{\"message\":\"Nome em Português\"}}"},
                {"_locales/en/messages.json",
                        "{\"nome\":{\"message\":\"English Name\"}}"}});
        NucleoExtensoes.Analise i18n = NucleoExtensoes.analisarPacote(zipI18n);
        conferir("nome resolvido em pt_BR",
                i18n.erro == null && i18n.extensao.nome.equals("Nome em Português"));

        System.out.println("== JSON ==");
        Object valor = Json.analisar("{\"a\":[1,2.5,\"três\",true,null],\"b\":{\"c\":\"d\"}}");
        conferir("analisa e regera JSON",
                Json.gerar(valor).contains("\"três\""));

        System.out.println();
        System.out.println("Resultado: " + passaram + " passaram, " + falharam + " falharam.");
        if (falharam > 0) System.exit(1);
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
}
