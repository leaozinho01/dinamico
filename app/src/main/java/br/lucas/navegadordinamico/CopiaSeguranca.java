package br.lucas.navegadordinamico;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Formato aberto e versionado da cópia de segurança do Dinâmico.
 * Java puro para poder ser testado fora do aparelho com o mesmo código do APK.
 *
 * A cópia completa (com cookies e senhas) só existe dentro do envelope
 * protegido por senha (CriptografiaCopia). A cópia simples não leva
 * cookies nem senhas. Dados de aba anônima nunca entram.
 */
public final class CopiaSeguranca {
    private CopiaSeguranca() { }

    public static final String FORMATO = "navegador-dinamico-configuracoes";
    public static final int VERSAO_FORMATO = 2;
    public static final String NOME_ARQUIVO = "navegador-dinamico-configuracoes.json";

    /** Ajustes que podem ser exportados (lista fechada, por segurança). */
    public static final String[] AJUSTES_PERMITIDOS = {
            "motor_busca", "motor_busca_anonimo",
            "ext_bloqueio_anuncios", "ext_bloquear_popups", "ext_modo_desktop",
            "ext_tema_escuro", "ext_economia_dados", "boas_vindas_vistas",
            "tema_id", "cor_personalizada", "fundo_escurecer", "fundo_imagem",
            "aceitar_cookies", "aceitar_cookies_terceiros",
            "lembrar_logins_sites", "reproducao_segundo_plano",
            "assistente_ia",
            "gerenciador_downloads_modo", "gerenciador_downloads_pacote",
            "gerenciador_downloads_nome", "dublagem_voz", "dublagem_velocidade",
            "dublagem_volume_original", "dublagem_legenda_tela",
            "atualizacao_automatica",
            "mini_apps", "barra_lateral_esquerda"
    };

    public static final class Resultado {
        public Map<String, Object> dados;
        public String erro;
    }

    /** Valida o texto de um arquivo de cópia. Não altera nada. */
    public static Resultado validar(String texto) {
        Resultado resultado = new Resultado();
        if (texto == null || texto.trim().isEmpty()) {
            resultado.erro = "O arquivo está vazio.";
            return resultado;
        }
        Object raiz;
        try {
            raiz = Json.analisar(texto);
        } catch (Exception e) {
            resultado.erro = "Este arquivo não é uma cópia de segurança válida "
                    + "(não consegui ler o conteúdo). Nada foi alterado.";
            return resultado;
        }
        Map<String, Object> dados = Json.objeto(raiz);
        if (dados == null || !FORMATO.equals(Json.texto(dados, "formato"))) {
            resultado.erro = "Este arquivo não é uma cópia de segurança do "
                    + "Dinâmico. Nada foi alterado.";
            return resultado;
        }
        Object versao = dados.get("versao");
        if (versao == null) versao = dados.get("versao_formato");
        int numeroVersao = (versao instanceof Number) ? ((Number) versao).intValue() : 0;
        if (numeroVersao < 1 || numeroVersao > VERSAO_FORMATO) {
            resultado.erro = "Esta cópia foi feita por uma versão mais nova do "
                    + "navegador. Atualize o aplicativo e tente de novo. "
                    + "Nada foi alterado.";
            return resultado;
        }
        resultado.dados = dados;
        return resultado;
    }

    /** Só deixa passar os ajustes da lista permitida, com tipos simples. */
    public static Map<String, Object> filtrarAjustes(Map<String, Object> ajustes) {
        Map<String, Object> filtrados = new LinkedHashMap<>();
        if (ajustes == null) return filtrados;
        for (String chave : AJUSTES_PERMITIDOS) {
            Object valor = ajustes.get(chave);
            if (valor instanceof String || valor instanceof Boolean
                    || valor instanceof Number) {
                filtrados.put(chave, valor);
            }
        }
        return filtrados;
    }

    /** Junta duas listas de itens com "url", sem repetir endereço. */
    public static List<Object> mesclarPorUrl(List<Object> atual, List<Object> importada,
                                             int limite) {
        List<Object> resultado = new ArrayList<>();
        java.util.Set<String> urls = new java.util.HashSet<>();
        adicionarSemRepetir(resultado, urls, atual, limite);
        adicionarSemRepetir(resultado, urls, importada, limite);
        return resultado;
    }

    private static void adicionarSemRepetir(List<Object> destino,
                                            java.util.Set<String> urls,
                                            List<Object> itens, int limite) {
        if (itens == null) return;
        for (Object item : itens) {
            if (destino.size() >= limite) return;
            Map<String, Object> mapa = Json.objeto(item);
            if (mapa == null) continue;
            String url = Json.texto(mapa, "url", "");
            if (url.isEmpty() || urls.contains(url)) continue;
            urls.add(url);
            destino.add(item);
        }
    }

    /** Resumo em português do que a cópia contém, para mostrar antes de importar. */
    public static String resumir(Map<String, Object> dados) {
        StringBuilder sb = new StringBuilder();
        String quando = Json.texto(dados, "exportadoEm");
        if (quando != null && !quando.isEmpty()) {
            sb.append("Cópia feita em: ").append(quando).append("\n\n");
        }
        Map<String, Object> ajustes = Json.objeto(dados.get("ajustes"));
        sb.append("• Ajustes do navegador: ")
                .append(ajustes != null ? filtrarAjustes(ajustes).size() : 0).append("\n");
        if (ajustes != null) {
            String motor = Json.texto(ajustes, "motor_busca");
            String motorAnonimo = Json.texto(ajustes, "motor_busca_anonimo");
            if (motor != null) sb.append("• Buscador normal: ").append(motor).append("\n");
            if (motorAnonimo != null) {
                sb.append("• Buscador anônimo: ").append(motorAnonimo).append("\n");
            }
        }
        if (ajustes != null) {
            String assistente = Json.texto(ajustes, "assistente_ia");
            if (assistente != null) {
                sb.append("• Assistente de IA: ")
                        .append(Privacidade.assistente(assistente)[1]).append("\n");
            }
        }
        sb.append("• Favoritos: ").append(tamanhoLista(dados, "favoritos")).append("\n");
        sb.append("• Histórico: ").append(tamanhoLista(dados, "historico"))
                .append(" páginas\n");
        sb.append("• Atalhos da página inicial: ")
                .append(tamanhoLista(dados, "atalhos")).append("\n");
        sb.append("• Extensões: ").append(tamanhoLista(dados, "extensoes"))
                .append(" (com os dados guardados por elas)\n");
        sb.append("• Downloads registrados: ")
                .append(tamanhoLista(dados, "downloads")).append("\n");
        Map<String, Object> cookies = Json.objeto(dados.get("cookies"));
        sb.append("• Sites com cookies guardados: ")
                .append(cookies != null ? cookies.size() : 0).append("\n");
        sb.append("• Senhas do cofre: ").append(tamanhoLista(dados, "senhas"))
                .append("\n");
        sb.append("\nDados de aba anônima nunca entram na cópia. Cookies de login "
                + "protegidos pelo site podem não voltar: talvez você precise entrar "
                + "de novo em alguns sites.");
        return sb.toString();
    }

    private static int tamanhoLista(Map<String, Object> dados, String chave) {
        List<Object> lista = Json.lista(dados.get(chave));
        return lista != null ? lista.size() : 0;
    }
}
