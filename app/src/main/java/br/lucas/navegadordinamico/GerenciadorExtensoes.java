package br.lucas.navegadordinamico;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Guarda as extensões instaladas no aparelho: arquivos em
 * filesDir/extensoes/<id>/, registro em registro.json e dados de
 * chrome.storage.local em storage.json dentro da pasta da extensão.
 */
public final class GerenciadorExtensoes {
    private final File pastaBase;
    private final List<NucleoExtensoes.Extensao> extensoes = new ArrayList<>();
    private final Map<String, Map<String, String>> cacheConteudos = new LinkedHashMap<>();

    public GerenciadorExtensoes(Context contexto) {
        pastaBase = new File(contexto.getFilesDir(), "extensoes");
        if (!pastaBase.exists()) pastaBase.mkdirs();
        carregar();
    }

    public List<NucleoExtensoes.Extensao> listar() {
        return new ArrayList<>(extensoes);
    }

    public NucleoExtensoes.Extensao buscar(String id) {
        for (NucleoExtensoes.Extensao ext : extensoes) {
            if (ext.id.equals(id)) return ext;
        }
        return null;
    }

    private File pastaDaExtensao(String id) {
        return new File(pastaBase, id);
    }

    private void carregar() {
        extensoes.clear();
        File registro = new File(pastaBase, "registro.json");
        if (!registro.exists()) return;
        try {
            Object raiz = Json.analisar(new String(lerArquivo(registro),
                    StandardCharsets.UTF_8));
            List<Object> lista = Json.lista(raiz);
            if (lista == null) return;
            for (Object item : lista) {
                Map<String, Object> entrada = Json.objeto(item);
                if (entrada == null) continue;
                String id = Json.texto(entrada, "id");
                if (id == null) continue;
                File pasta = pastaDaExtensao(id);
                File manifestArquivo = new File(pasta, "manifest.json");
                if (!manifestArquivo.exists()) continue;
                Map<String, byte[]> arquivos = lerTodosArquivos(pasta);
                NucleoExtensoes.Extensao ext = NucleoExtensoes.interpretarManifest(
                        new String(arquivos.get("manifest.json"), StandardCharsets.UTF_8),
                        arquivos);
                if (ext == null) continue;
                ext.id = id;
                ext.ligada = !Boolean.FALSE.equals(entrada.get("ligada"));
                extensoes.add(ext);
            }
        } catch (Exception ignored) { }
    }

    private Map<String, byte[]> lerTodosArquivos(File pasta) {
        Map<String, byte[]> arquivos = new LinkedHashMap<>();
        coletarArquivos(pasta, pasta, arquivos);
        return arquivos;
    }

    private void coletarArquivos(File raiz, File atual, Map<String, byte[]> destino) {
        File[] filhos = atual.listFiles();
        if (filhos == null) return;
        for (File filho : filhos) {
            if (filho.isDirectory()) {
                coletarArquivos(raiz, filho, destino);
            } else if (!filho.getName().equals("storage.json")) {
                String caminho = raiz.toURI().relativize(filho.toURI()).getPath();
                try {
                    destino.put(caminho, lerArquivo(filho));
                } catch (Exception ignored) { }
            }
        }
    }

    private void salvarRegistro() {
        List<Object> lista = new ArrayList<>();
        for (NucleoExtensoes.Extensao ext : extensoes) {
            Map<String, Object> entrada = new LinkedHashMap<>();
            entrada.put("id", ext.id);
            entrada.put("ligada", ext.ligada);
            lista.add(entrada);
        }
        try {
            escreverArquivo(new File(pastaBase, "registro.json"),
                    Json.gerar(lista).getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) { }
    }

    /** Instala (ou atualiza) a extensão analisada. Mantém os dados guardados. */
    public NucleoExtensoes.Extensao instalar(NucleoExtensoes.Analise analise) throws Exception {
        NucleoExtensoes.Extensao nova = analise.extensao;
        File pasta = pastaDaExtensao(nova.id);
        Map<String, byte[]> internosAntigos = new LinkedHashMap<>();
        for (String interno : new String[]{"storage.json", "regras-dinamicas.json",
                "conjuntos-desligados.json"}) {
            File arquivoInterno = new File(pasta, interno);
            if (arquivoInterno.exists()) {
                internosAntigos.put(interno, lerArquivo(arquivoInterno));
            }
        }
        apagarRecursivo(pasta);
        pasta.mkdirs();
        String canonica = pasta.getCanonicalPath();
        for (Map.Entry<String, byte[]> e : analise.arquivos.entrySet()) {
            if (!NucleoExtensoes.caminhoSeguro(e.getKey())) continue;
            File destino = new File(pasta, e.getKey());
            if (!destino.getCanonicalPath().startsWith(canonica + File.separator)) continue;
            File pai = destino.getParentFile();
            if (pai != null && !pai.exists()) pai.mkdirs();
            escreverArquivo(destino, e.getValue());
        }
        for (Map.Entry<String, byte[]> interno : internosAntigos.entrySet()) {
            escreverArquivo(new File(pasta, interno.getKey()), interno.getValue());
        }

        NucleoExtensoes.Extensao existente = buscar(nova.id);
        if (existente != null) {
            nova.ligada = existente.ligada;
            extensoes.remove(existente);
        }
        extensoes.add(nova);
        cacheConteudos.remove(nova.id);
        salvarRegistro();
        return nova;
    }

    public void definirLigada(String id, boolean ligada) {
        NucleoExtensoes.Extensao ext = buscar(id);
        if (ext != null) {
            ext.ligada = ligada;
            salvarRegistro();
        }
    }

    public void remover(String id) {
        NucleoExtensoes.Extensao ext = buscar(id);
        if (ext != null) extensoes.remove(ext);
        cacheConteudos.remove(id);
        apagarRecursivo(pastaDaExtensao(id));
        salvarRegistro();
    }

    /** Conteúdo de um arquivo da extensão, ou null se não existir/for perigoso. */
    public byte[] lerArquivoDaExtensao(String id, String caminhoRelativo) {
        if (caminhoRelativo == null || !NucleoExtensoes.caminhoSeguro(caminhoRelativo)) {
            return null;
        }
        if (caminhoRelativo.equals("storage.json")
                || caminhoRelativo.equals("storage-session.json")
                || caminhoRelativo.equals("regras-dinamicas.json")
                || caminhoRelativo.equals("conjuntos-desligados.json")) return null;
        try {
            File pasta = pastaDaExtensao(id);
            File arquivo = new File(pasta, caminhoRelativo);
            if (!arquivo.getCanonicalPath().startsWith(
                    pasta.getCanonicalPath() + File.separator)) return null;
            if (!arquivo.exists() || arquivo.isDirectory()) return null;
            return lerArquivo(arquivo);
        } catch (Exception e) {
            return null;
        }
    }

    /** Textos dos content scripts (JS/CSS), com cache. */
    public Map<String, String> conteudosDosScripts(NucleoExtensoes.Extensao ext) {
        Map<String, String> cache = cacheConteudos.get(ext.id);
        if (cache != null) return cache;
        Map<String, String> conteudos = new LinkedHashMap<>();
        for (NucleoExtensoes.ScriptConteudo script : ext.scripts) {
            for (String caminho : script.js) {
                byte[] dados = lerArquivoDaExtensao(ext.id, caminho);
                if (dados != null) {
                    conteudos.put(caminho, new String(dados, StandardCharsets.UTF_8));
                }
            }
            for (String caminho : script.css) {
                byte[] dados = lerArquivoDaExtensao(ext.id, caminho);
                if (dados != null) {
                    conteudos.put(caminho, new String(dados, StandardCharsets.UTF_8));
                }
            }
        }
        cacheConteudos.put(ext.id, conteudos);
        return conteudos;
    }

    public Bitmap iconeDaExtensao(NucleoExtensoes.Extensao ext) {
        if (ext.icone == null) return null;
        byte[] dados = lerArquivoDaExtensao(ext.id, ext.icone);
        if (dados == null) return null;
        try {
            return BitmapFactory.decodeByteArray(dados, 0, dados.length);
        } catch (Exception e) {
            return null;
        }
    }

    /** Todos os arquivos da extensão (para a cópia de segurança). */
    public Map<String, byte[]> arquivosDaExtensao(String id) {
        return lerTodosArquivos(pastaDaExtensao(id));
    }

    /** Dados guardados pela extensão (chrome.storage.local). */
    public Map<String, Object> dadosStorage(String id) {
        return lerStorage(id, "local");
    }

    // ---------- chrome.storage (local/sync/session) ----------

    private File arquivoStorage(String id, String area) {
        String nome = "session".equals(area) ? "storage-session.json" : "storage.json";
        return new File(pastaDaExtensao(id), nome);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> lerStorage(String id, String area) {
        File arquivo = arquivoStorage(id, area);
        if (!arquivo.exists()) return new LinkedHashMap<>();
        try {
            Map<String, Object> mapa = Json.objeto(Json.analisar(
                    new String(lerArquivo(arquivo), StandardCharsets.UTF_8)));
            return mapa != null ? mapa : new LinkedHashMap<String, Object>();
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    private void salvarStorage(String id, String area, Map<String, Object> dados) {
        try {
            File pasta = pastaDaExtensao(id);
            if (!pasta.exists()) pasta.mkdirs();
            escreverArquivo(arquivoStorage(id, area),
                    Json.gerar(dados).getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) { }
    }

    /** Implementa chrome.storage.*.get (null, texto, lista ou objeto com padrões). */
    public synchronized String storageGet(String id, String area, String chavesJson) {
        Map<String, Object> dados = lerStorage(id, area);
        Object chaves = null;
        try {
            chaves = chavesJson != null ? Json.analisar(chavesJson) : null;
        } catch (Exception ignored) { }
        Map<String, Object> resultado = new LinkedHashMap<>();
        if (chaves == null) {
            resultado.putAll(dados);
        } else if (chaves instanceof String) {
            if (dados.containsKey(chaves)) resultado.put((String) chaves, dados.get(chaves));
        } else if (chaves instanceof List) {
            for (Object chave : (List<?>) chaves) {
                if (chave instanceof String && dados.containsKey(chave)) {
                    resultado.put((String) chave, dados.get(chave));
                }
            }
        } else if (chaves instanceof Map) {
            for (Map.Entry<?, ?> e : ((Map<?, ?>) chaves).entrySet()) {
                String chave = String.valueOf(e.getKey());
                resultado.put(chave, dados.containsKey(chave) ? dados.get(chave) : e.getValue());
            }
        }
        return Json.gerar(resultado);
    }

    public synchronized String storageGet(String id, String chavesJson) {
        return storageGet(id, "local", chavesJson);
    }

    /** Retorna as mudanças no formato chrome.storage.onChanged (JSON). */
    public synchronized String storageSet(String id, String area, String itensJson) {
        Map<String, Object> mudancas = new LinkedHashMap<>();
        try {
            Map<String, Object> itens = Json.objeto(Json.analisar(itensJson));
            if (itens == null) return "{}";
            Map<String, Object> dados = lerStorage(id, area);
            for (Map.Entry<String, Object> e : itens.entrySet()) {
                Map<String, Object> mudanca = new LinkedHashMap<>();
                if (dados.containsKey(e.getKey())) {
                    mudanca.put("oldValue", dados.get(e.getKey()));
                }
                mudanca.put("newValue", e.getValue());
                mudancas.put(e.getKey(), mudanca);
            }
            dados.putAll(itens);
            salvarStorage(id, area, dados);
        } catch (Exception ignored) { }
        return Json.gerar(mudancas);
    }

    public synchronized void storageSet(String id, String itensJson) {
        storageSet(id, "local", itensJson);
    }

    public synchronized String storageRemove(String id, String area, String chavesJson) {
        Map<String, Object> mudancas = new LinkedHashMap<>();
        try {
            Object chaves = Json.analisar(chavesJson);
            Map<String, Object> dados = lerStorage(id, area);
            List<String> lista = new ArrayList<>();
            if (chaves instanceof String) lista.add((String) chaves);
            else if (chaves instanceof List) {
                for (Object chave : (List<?>) chaves) {
                    if (chave instanceof String) lista.add((String) chave);
                }
            }
            for (String chave : lista) {
                if (dados.containsKey(chave)) {
                    Map<String, Object> mudanca = new LinkedHashMap<>();
                    mudanca.put("oldValue", dados.get(chave));
                    mudancas.put(chave, mudanca);
                    dados.remove(chave);
                }
            }
            salvarStorage(id, area, dados);
        } catch (Exception ignored) { }
        return Json.gerar(mudancas);
    }

    public synchronized void storageRemove(String id, String chavesJson) {
        storageRemove(id, "local", chavesJson);
    }

    public synchronized String storageClear(String id, String area) {
        Map<String, Object> mudancas = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : lerStorage(id, area).entrySet()) {
            Map<String, Object> mudanca = new LinkedHashMap<>();
            mudanca.put("oldValue", e.getValue());
            mudancas.put(e.getKey(), mudanca);
        }
        salvarStorage(id, area, new LinkedHashMap<String, Object>());
        return Json.gerar(mudancas);
    }

    public synchronized void storageClear(String id) {
        storageClear(id, "local");
    }

    public synchronized int storageBytes(String id, String area) {
        return Json.gerar(lerStorage(id, area)).length();
    }

    // ---------- regras dinâmicas e conjuntos (declarativeNetRequest) ----------

    public synchronized List<NucleoExtensoes.RegraBloqueio> regrasDinamicas(String id) {
        File arquivo = new File(pastaDaExtensao(id), "regras-dinamicas.json");
        if (!arquivo.exists()) return new ArrayList<>();
        try {
            return NucleoExtensoes.interpretarRegras(
                    new String(lerArquivo(arquivo), StandardCharsets.UTF_8));
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    public synchronized void salvarRegrasDinamicas(String id,
            List<NucleoExtensoes.RegraBloqueio> regras) {
        try {
            File pasta = pastaDaExtensao(id);
            if (!pasta.exists()) pasta.mkdirs();
            escreverArquivo(new File(pasta, "regras-dinamicas.json"),
                    Json.gerar(NucleoExtensoes.regrasParaJson(regras))
                            .getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) { }
    }

    public synchronized java.util.Set<String> conjuntosDesligados(String id) {
        java.util.Set<String> conjunto = new java.util.HashSet<>();
        File arquivo = new File(pastaDaExtensao(id), "conjuntos-desligados.json");
        if (!arquivo.exists()) return conjunto;
        try {
            List<Object> lista = Json.lista(Json.analisar(
                    new String(lerArquivo(arquivo), StandardCharsets.UTF_8)));
            if (lista != null) {
                for (Object item : lista) {
                    if (item instanceof String) conjunto.add((String) item);
                }
            }
        } catch (Exception ignored) { }
        return conjunto;
    }

    public synchronized void salvarConjuntosDesligados(String id,
            java.util.Set<String> desligados) {
        try {
            File pasta = pastaDaExtensao(id);
            if (!pasta.exists()) pasta.mkdirs();
            escreverArquivo(new File(pasta, "conjuntos-desligados.json"),
                    Json.gerar(new ArrayList<>(desligados))
                            .getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) { }
    }

    /** Texto de um arquivo da extensão (background, scripting...), ou null. */
    public String lerTextoDaExtensao(String id, String caminhoRelativo) {
        byte[] dados = lerArquivoDaExtensao(id, caminhoRelativo);
        return dados != null ? new String(dados, StandardCharsets.UTF_8) : null;
    }

    // ---------- utilidades de arquivo ----------

    static byte[] lerArquivo(File arquivo) throws Exception {
        FileInputStream entrada = new FileInputStream(arquivo);
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int lidos;
        while ((lidos = entrada.read(buffer)) > 0) saida.write(buffer, 0, lidos);
        entrada.close();
        return saida.toByteArray();
    }

    static void escreverArquivo(File arquivo, byte[] dados) throws Exception {
        FileOutputStream saida = new FileOutputStream(arquivo);
        saida.write(dados);
        saida.close();
    }

    private void apagarRecursivo(File arquivo) {
        if (arquivo == null || !arquivo.exists()) return;
        if (arquivo.isDirectory()) {
            File[] filhos = arquivo.listFiles();
            if (filhos != null) {
                for (File filho : filhos) apagarRecursivo(filho);
            }
        }
        arquivo.delete();
    }
}
