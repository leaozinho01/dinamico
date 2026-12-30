package br.lucas.navegadordinamico;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Parser e gerador JSON mínimo, em Java puro (sem Android), para o motor de
 * extensões poder ser testado fora do aparelho com o mesmo código do APK.
 * Valores: Map<String,Object>, List<Object>, String, Double, Boolean, null.
 */
public final class Json {
    private Json() { }

    public static Object analisar(String texto) {
        if (texto == null) return null;
        Analisador a = new Analisador(texto);
        a.pularEspacos();
        Object v = a.valor();
        a.pularEspacos();
        return v;
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> objeto(Object v) {
        return (v instanceof Map) ? (Map<String, Object>) v : null;
    }

    @SuppressWarnings("unchecked")
    public static List<Object> lista(Object v) {
        return (v instanceof List) ? (List<Object>) v : null;
    }

    public static String texto(Map<String, Object> mapa, String chave) {
        if (mapa == null) return null;
        Object v = mapa.get(chave);
        return (v instanceof String) ? (String) v : null;
    }

    public static String texto(Map<String, Object> mapa, String chave, String padrao) {
        String v = texto(mapa, chave);
        return v != null ? v : padrao;
    }

    public static String gerar(Object v) {
        StringBuilder sb = new StringBuilder();
        escrever(v, sb);
        return sb.toString();
    }

    private static void escrever(Object v, StringBuilder sb) {
        if (v == null) {
            sb.append("null");
        } else if (v instanceof String) {
            escreverTexto((String) v, sb);
        } else if (v instanceof Boolean) {
            sb.append(v.toString());
        } else if (v instanceof Number) {
            double d = ((Number) v).doubleValue();
            if (d == Math.floor(d) && !Double.isInfinite(d) && Math.abs(d) < 1e15) {
                sb.append(Long.toString((long) d));
            } else {
                sb.append(Double.toString(d));
            }
        } else if (v instanceof Map) {
            sb.append('{');
            boolean primeiro = true;
            for (Map.Entry<?, ?> e : ((Map<?, ?>) v).entrySet()) {
                if (!primeiro) sb.append(',');
                primeiro = false;
                escreverTexto(String.valueOf(e.getKey()), sb);
                sb.append(':');
                escrever(e.getValue(), sb);
            }
            sb.append('}');
        } else if (v instanceof List) {
            sb.append('[');
            boolean primeiro = true;
            for (Object item : (List<?>) v) {
                if (!primeiro) sb.append(',');
                primeiro = false;
                escrever(item, sb);
            }
            sb.append(']');
        } else {
            escreverTexto(String.valueOf(v), sb);
        }
    }

    private static void escreverTexto(String s, StringBuilder sb) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '<': sb.append("\\u003c"); break;
                case '>': sb.append("\\u003e"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        sb.append('"');
    }

    private static final class Analisador {
        private final String s;
        private int pos;

        Analisador(String s) { this.s = s; }

        void pularEspacos() {
            while (pos < s.length()) {
                char c = s.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r' || c == '\uFEFF') pos++;
                else break;
            }
        }

        Object valor() {
            if (pos >= s.length()) return null;
            char c = s.charAt(pos);
            if (c == '{') return objetoJson();
            if (c == '[') return listaJson();
            if (c == '"') return textoJson();
            if (c == 't') { esperar("true"); return Boolean.TRUE; }
            if (c == 'f') { esperar("false"); return Boolean.FALSE; }
            if (c == 'n') { esperar("null"); return null; }
            return numeroJson();
        }

        private void esperar(String palavra) {
            if (s.regionMatches(pos, palavra, 0, palavra.length())) {
                pos += palavra.length();
            } else {
                throw new IllegalArgumentException("JSON inválido na posição " + pos);
            }
        }

        private Map<String, Object> objetoJson() {
            Map<String, Object> mapa = new LinkedHashMap<>();
            pos++; // {
            pularEspacos();
            if (pos < s.length() && s.charAt(pos) == '}') { pos++; return mapa; }
            while (pos < s.length()) {
                pularEspacos();
                String chave = textoJson();
                pularEspacos();
                if (pos < s.length() && s.charAt(pos) == ':') pos++;
                pularEspacos();
                mapa.put(chave, valor());
                pularEspacos();
                if (pos < s.length() && s.charAt(pos) == ',') { pos++; continue; }
                if (pos < s.length() && s.charAt(pos) == '}') pos++;
                break;
            }
            return mapa;
        }

        private List<Object> listaJson() {
            List<Object> lista = new ArrayList<>();
            pos++; // [
            pularEspacos();
            if (pos < s.length() && s.charAt(pos) == ']') { pos++; return lista; }
            while (pos < s.length()) {
                pularEspacos();
                lista.add(valor());
                pularEspacos();
                if (pos < s.length() && s.charAt(pos) == ',') { pos++; continue; }
                if (pos < s.length() && s.charAt(pos) == ']') pos++;
                break;
            }
            return lista;
        }

        private String textoJson() {
            StringBuilder sb = new StringBuilder();
            if (pos < s.length() && s.charAt(pos) == '"') pos++;
            while (pos < s.length()) {
                char c = s.charAt(pos++);
                if (c == '"') break;
                if (c == '\\' && pos < s.length()) {
                    char e = s.charAt(pos++);
                    switch (e) {
                        case '"': sb.append('"'); break;
                        case '\\': sb.append('\\'); break;
                        case '/': sb.append('/'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'u':
                            if (pos + 4 <= s.length()) {
                                int codigo = Integer.parseInt(s.substring(pos, pos + 4), 16);
                                pos += 4;
                                // Par de substituição (emoji etc.)
                                if (Character.isHighSurrogate((char) codigo)
                                        && pos + 6 <= s.length()
                                        && s.charAt(pos) == '\\' && s.charAt(pos + 1) == 'u') {
                                    int baixo = Integer.parseInt(s.substring(pos + 2, pos + 6), 16);
                                    if (Character.isLowSurrogate((char) baixo)) {
                                        pos += 6;
                                        sb.appendCodePoint(Character.toCodePoint(
                                                (char) codigo, (char) baixo));
                                        break;
                                    }
                                }
                                sb.append((char) codigo);
                            }
                            break;
                        default: sb.append(e); break;
                    }
                } else {
                    sb.append(c);
                }
            }
            return sb.toString();
        }

        private Double numeroJson() {
            int inicio = pos;
            while (pos < s.length() && "-+0123456789.eE".indexOf(s.charAt(pos)) >= 0) pos++;
            if (inicio == pos) {
                throw new IllegalArgumentException("JSON inválido na posição " + pos);
            }
            return Double.valueOf(s.substring(inicio, pos));
        }
    }
}
