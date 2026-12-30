import br.lucas.navegadordinamico.CopiaSeguranca;
import br.lucas.navegadordinamico.Json;
import br.lucas.navegadordinamico.CriptografiaCopia;
import br.lucas.navegadordinamico.NucleoExtensoes;
import br.lucas.navegadordinamico.Tema;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Teste de ida e volta da cópia de segurança: monta uma cópia de exemplo,
 * valida, "importa" num estado limpo e confere que tudo volta igual.
 * Uso: java TesteCopiaSeguranca <extensao-exemplo.zip>
 */
public class TesteCopiaSeguranca {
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
        // ---- estado de origem (como o navegador do Lucas) ----
        Map<String, Object> ajustesOrigem = new LinkedHashMap<>();
        ajustesOrigem.put("motor_busca", "startpage");
        ajustesOrigem.put("motor_busca_anonimo", "duckduckgo");
        ajustesOrigem.put("ext_bloqueio_anuncios", true);
        ajustesOrigem.put("ext_tema_escuro", false);
        ajustesOrigem.put("senha_secreta", "NAO-PODE-EXPORTAR");

        List<Object> favoritosOrigem = new ArrayList<>();
        favoritosOrigem.add(item("YouTube", "https://www.youtube.com"));
        favoritosOrigem.add(item("G1", "https://g1.globo.com"));
        List<Object> historicoOrigem = new ArrayList<>();
        historicoOrigem.add(item("Exemplo", "https://exemplo.com/"));
        List<Object> atalhosOrigem = new ArrayList<>();
        Map<String, Object> atalho = new LinkedHashMap<>();
        atalho.put("emoji", "✨");
        atalho.put("nome", "Muse");
        atalho.put("url", "https://muse.ai");
        atalhosOrigem.add(atalho);

        // extensão de exemplo com arquivos e storage
        byte[] zip = Files.readAllBytes(Paths.get(args[0]));
        NucleoExtensoes.Analise analise = NucleoExtensoes.analisarPacote(zip);
        Map<String, Object> arquivosCodificados = new LinkedHashMap<>();
        for (Map.Entry<String, byte[]> arquivo : analise.arquivos.entrySet()) {
            arquivosCodificados.put(arquivo.getKey(),
                    Base64.getEncoder().encodeToString(arquivo.getValue()));
        }
        Map<String, Object> storageOrigem = new LinkedHashMap<>();
        storageOrigem.put("visitas", 7.0);
        storageOrigem.put("cor", "#FF8A00");
        Map<String, Object> extensaoCopia = new LinkedHashMap<>();
        extensaoCopia.put("id", analise.extensao.id);
        extensaoCopia.put("nome", analise.extensao.nome);
        extensaoCopia.put("versao", analise.extensao.versao);
        extensaoCopia.put("ligada", false);
        extensaoCopia.put("storage", storageOrigem);
        extensaoCopia.put("arquivos", arquivosCodificados);
        List<Object> extensoesOrigem = new ArrayList<>();
        extensoesOrigem.add(extensaoCopia);

        Map<String, Object> copia = new LinkedHashMap<>();
        copia.put("formato", CopiaSeguranca.FORMATO);
        copia.put("versao", CopiaSeguranca.VERSAO_FORMATO);
        copia.put("exportadoEm", "28/12/2026 às 16:30");
        copia.put("ajustes", CopiaSeguranca.filtrarAjustes(ajustesOrigem));
        copia.put("favoritos", favoritosOrigem);
        copia.put("historico", historicoOrigem);
        copia.put("atalhos", atalhosOrigem);
        copia.put("extensoes", extensoesOrigem);
        String textoArquivo = Json.gerar(copia);

        System.out.println("== Exportação ==");
        conferir("senha fora da lista permitida não é exportada",
                !textoArquivo.contains("NAO-PODE-EXPORTAR"));
        conferir("arquivo tem formato e versão",
                textoArquivo.contains(CopiaSeguranca.FORMATO));

        System.out.println("== Validação na importação ==");
        CopiaSeguranca.Resultado resultado = CopiaSeguranca.validar(textoArquivo);
        conferir("cópia válida é aceita", resultado.erro == null);
        conferir("arquivo de outro aplicativo é recusado",
                CopiaSeguranca.validar("{\"formato\":\"outro-app\",\"versao\":1}").erro != null);
        conferir("arquivo quebrado é recusado",
                CopiaSeguranca.validar("isso não é json {{{").erro != null);
        conferir("versão futura é recusada com aviso",
                CopiaSeguranca.validar("{\"formato\":\"" + CopiaSeguranca.FORMATO
                        + "\",\"versao\":99}").erro != null);
        conferir("resumo menciona favoritos e extensões",
                CopiaSeguranca.resumir(resultado.dados).contains("Favoritos: 2")
                        && CopiaSeguranca.resumir(resultado.dados).contains("Extensões: 1"));

        System.out.println("== Importação num estado limpo (substituir) ==");
        Map<String, Object> dados = resultado.dados;
        Map<String, Object> ajustesLimpos = CopiaSeguranca.filtrarAjustes(
                Json.objeto(dados.get("ajustes")));
        conferir("buscador normal volta Startpage",
                "startpage".equals(ajustesLimpos.get("motor_busca")));
        conferir("buscador anônimo volta DuckDuckGo",
                "duckduckgo".equals(ajustesLimpos.get("motor_busca_anonimo")));
        conferir("recurso interno volta igual",
                Boolean.TRUE.equals(ajustesLimpos.get("ext_bloqueio_anuncios"))
                        && Boolean.FALSE.equals(ajustesLimpos.get("ext_tema_escuro")));
        conferir("favoritos voltam iguais",
                Json.gerar(Json.lista(dados.get("favoritos")))
                        .equals(Json.gerar(favoritosOrigem)));
        conferir("histórico volta igual",
                Json.gerar(Json.lista(dados.get("historico")))
                        .equals(Json.gerar(historicoOrigem)));
        conferir("atalhos voltam iguais",
                Json.gerar(Json.lista(dados.get("atalhos")))
                        .equals(Json.gerar(atalhosOrigem)));

        Map<String, Object> extensaoImportada = Json.objeto(
                Json.lista(dados.get("extensoes")).get(0));
        conferir("extensão volta desligada como estava",
                Boolean.FALSE.equals(extensaoImportada.get("ligada")));
        conferir("storage da extensão volta igual",
                Json.gerar(Json.objeto(extensaoImportada.get("storage")))
                        .equals(Json.gerar(storageOrigem)));
        // reconstrói os arquivos e relê o manifest, como o instalador faz
        Map<String, byte[]> arquivosVoltaram = new LinkedHashMap<>();
        for (Map.Entry<String, Object> arquivo
                : Json.objeto(extensaoImportada.get("arquivos")).entrySet()) {
            arquivosVoltaram.put(arquivo.getKey(),
                    Base64.getDecoder().decode((String) arquivo.getValue()));
        }
        NucleoExtensoes.Extensao extVoltou = NucleoExtensoes.interpretarManifest(
                new String(arquivosVoltaram.get("manifest.json"), StandardCharsets.UTF_8),
                arquivosVoltaram);
        conferir("extensão restaurada é a mesma (id, nome, popup, script)",
                extVoltou != null && extVoltou.id.equals(analise.extensao.id)
                        && extVoltou.nome.equals(analise.extensao.nome)
                        && "popup.html".equals(extVoltou.popup)
                        && extVoltou.scripts.size() == 1);

        System.out.println("== Importação juntando com o atual ==");
        List<Object> favoritosAtuais = new ArrayList<>();
        favoritosAtuais.add(item("YouTube", "https://www.youtube.com"));
        favoritosAtuais.add(item("Novo", "https://novo.exemplo.com"));
        List<Object> juntados = CopiaSeguranca.mesclarPorUrl(
                favoritosAtuais, Json.lista(dados.get("favoritos")), 500);
        conferir("juntar não repete endereço (3 favoritos, sem duplicar YouTube)",
                juntados.size() == 3);

        System.out.println("== Cópia completa protegida por senha ==");
        Map<String, Object> completa = new LinkedHashMap<>(copia);
        List<Object> downloads = new ArrayList<>();
        Map<String, Object> download = new LinkedHashMap<>();
        download.put("nome", "musica.mp3");
        download.put("url", "https://exemplo.com/musica.mp3");
        download.put("quando", 123456789.0);
        download.put("onde", "Pasta Downloads do aparelho");
        downloads.add(download);
        completa.put("downloads", downloads);
        Map<String, Object> cookies = new LinkedHashMap<>();
        cookies.put("exemplo.com", "sessao=abc123; tema=escuro");
        cookies.put("loja.exemplo.com", "carrinho=42");
        completa.put("cookies", cookies);
        List<Object> senhas = new ArrayList<>();
        Map<String, Object> senhaCofre = new LinkedHashMap<>();
        senhaCofre.put("site", "exemplo.com");
        senhaCofre.put("usuario", "lucas@exemplo.com");
        senhaCofre.put("senha", "minha-senha-secreta");
        senhas.add(senhaCofre);
        completa.put("senhas", senhas);
        completa.put("versao", CopiaSeguranca.VERSAO_FORMATO);

        String protegido = CriptografiaCopia.proteger(
                Json.gerar(completa), "senha-do-lucas".toCharArray());
        conferir("arquivo protegido não mostra senha nem cookie",
                !protegido.contains("minha-senha-secreta")
                        && !protegido.contains("sessao=abc123"));
        conferir("é reconhecido como protegido",
                CriptografiaCopia.ehProtegido(protegido));
        String aberto = CriptografiaCopia.abrir(protegido, "senha-do-lucas".toCharArray());
        Map<String, Object> restaurada = CopiaSeguranca.validar(aberto).dados;
        conferir("senha certa abre e valida", restaurada != null);
        conferir("cookies voltam iguais",
                Json.gerar(Json.objeto(restaurada.get("cookies")))
                        .equals(Json.gerar(cookies)));
        conferir("downloads voltam iguais",
                Json.gerar(Json.lista(restaurada.get("downloads")))
                        .equals(Json.gerar(downloads)));
        conferir("senha do cofre volta igual",
                Json.gerar(Json.lista(restaurada.get("senhas")))
                        .equals(Json.gerar(senhas)));
        boolean senhaErradaFalhou = false;
        try {
            CriptografiaCopia.abrir(protegido, "senha-errada".toCharArray());
        } catch (Exception e) {
            senhaErradaFalhou = true;
        }
        conferir("senha errada não abre", senhaErradaFalhou);
        boolean adulteradoFalhou = false;
        try {
            String mexido = protegido.replaceFirst("[A-Za-z0-9+/]{20}",
                    "AAAAAAAAAAAAAAAAAAAA");
            CriptografiaCopia.abrir(mexido, "senha-do-lucas".toCharArray());
        } catch (Exception e) {
            adulteradoFalhou = true;
        }
        conferir("arquivo adulterado não abre", adulteradoFalhou);
        conferir("resumo mostra cookies, downloads e senhas",
                CopiaSeguranca.resumir(restaurada).contains("Downloads registrados: 1")
                        && CopiaSeguranca.resumir(restaurada)
                                .contains("Sites com cookies guardados: 2")
                        && CopiaSeguranca.resumir(restaurada)
                                .contains("Senhas do cofre: 1"));

        System.out.println("== Temas e contraste ==");
        conferir("AMOLED é preto puro",
                Tema.porId("amoled").corBarra == 0xFF000000
                        && Tema.porId("amoled").corFundo == 0xFF000000);
        boolean todosLegiveis = true;
        for (Tema tema : Tema.TEMAS) {
            double contrasteBarra = Tema.contraste(
                    tema.corBarra, Tema.corTextoSobre(tema.corBarra));
            if (contrasteBarra < 4.5) {
                todosLegiveis = false;
                System.out.println("    contraste baixo: " + tema.nome
                        + " = " + contrasteBarra);
            }
        }
        conferir("texto legível em todos os temas (contraste >= 4.5)", todosLegiveis);
        conferir("cor personalizada escura ganha texto branco",
                Tema.corTextoSobre(0xFF123456) == 0xFFFFFFFF);
        conferir("cor personalizada clara ganha texto escuro",
                Tema.corTextoSobre(0xFFF5E6A8) == 0xFF17233B);
        conferir("tema personalizado deriva fundo legível",
                Tema.contraste(Tema.personalizado(0xFF7A1FA2).corFundo,
                        Tema.corTextoSobre(Tema.personalizado(0xFF7A1FA2).corBarra)) > 2);

        System.out.println();
        System.out.println("Resultado: " + passaram + " passaram, " + falharam + " falharam.");
        if (falharam > 0) System.exit(1);
    }

    private static Map<String, Object> item(String titulo, String url) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("titulo", titulo);
        item.put("url", url);
        return item;
    }
}
