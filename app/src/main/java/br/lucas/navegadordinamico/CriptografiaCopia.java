package br.lucas.navegadordinamico;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Proteção da cópia de segurança completa com senha da pessoa.
 * AES-256-GCM com chave derivada da senha por PBKDF2-HMAC-SHA256
 * (implementado aqui para funcionar igual em todo Android e nos testes).
 * Sem a senha certa, o arquivo não abre — nem para nós.
 */
public final class CriptografiaCopia {
    private CriptografiaCopia() { }

    public static final String FORMATO_PROTEGIDO = "navegador-dinamico-copia-protegida";
    public static final int ITERACOES = 200000;

    /** Transforma o texto da cópia num envelope JSON protegido por senha. */
    public static String proteger(String textoCopia, char[] senha) throws Exception {
        SecureRandom aleatorio = new SecureRandom();
        byte[] sal = new byte[16];
        byte[] iv = new byte[12];
        aleatorio.nextBytes(sal);
        aleatorio.nextBytes(iv);
        byte[] chave = derivarChave(senha, sal, ITERACOES);
        Cipher cifra = Cipher.getInstance("AES/GCM/NoPadding");
        cifra.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(chave, "AES"),
                new GCMParameterSpec(128, iv));
        byte[] cifrado = cifra.doFinal(textoCopia.getBytes(StandardCharsets.UTF_8));
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("formato", FORMATO_PROTEGIDO);
        envelope.put("versao", 1);
        envelope.put("algoritmo", "AES-256-GCM + PBKDF2-HMAC-SHA256");
        envelope.put("iteracoes", ITERACOES);
        envelope.put("sal", Base64.getEncoder().encodeToString(sal));
        envelope.put("iv", Base64.getEncoder().encodeToString(iv));
        envelope.put("dados", Base64.getEncoder().encodeToString(cifrado));
        return Json.gerar(envelope);
    }

    public static boolean ehProtegido(String texto) {
        try {
            Map<String, Object> envelope = Json.objeto(Json.analisar(texto));
            return envelope != null
                    && FORMATO_PROTEGIDO.equals(Json.texto(envelope, "formato"));
        } catch (Exception e) {
            return false;
        }
    }

    /** Abre o envelope com a senha. Senha errada ou arquivo mexido: exceção. */
    public static String abrir(String textoEnvelope, char[] senha) throws Exception {
        Map<String, Object> envelope = Json.objeto(Json.analisar(textoEnvelope));
        if (envelope == null
                || !FORMATO_PROTEGIDO.equals(Json.texto(envelope, "formato"))) {
            throw new IllegalArgumentException("Arquivo protegido inválido.");
        }
        Object iteracoes = envelope.get("iteracoes");
        int numeroIteracoes = (iteracoes instanceof Number)
                ? ((Number) iteracoes).intValue() : ITERACOES;
        if (numeroIteracoes < 10000 || numeroIteracoes > 2000000) {
            throw new IllegalArgumentException("Arquivo protegido inválido.");
        }
        byte[] sal = Base64.getDecoder().decode(Json.texto(envelope, "sal", ""));
        byte[] iv = Base64.getDecoder().decode(Json.texto(envelope, "iv", ""));
        byte[] cifrado = Base64.getDecoder().decode(Json.texto(envelope, "dados", ""));
        byte[] chave = derivarChave(senha, sal, numeroIteracoes);
        Cipher cifra = Cipher.getInstance("AES/GCM/NoPadding");
        cifra.init(Cipher.DECRYPT_MODE, new SecretKeySpec(chave, "AES"),
                new GCMParameterSpec(128, iv));
        return new String(cifra.doFinal(cifrado), StandardCharsets.UTF_8);
    }

    /** PBKDF2-HMAC-SHA256 (RFC 8018), chave de 32 bytes. */
    static byte[] derivarChave(char[] senha, byte[] sal, int iteracoes) throws Exception {
        byte[] senhaBytes = new String(senha).getBytes(StandardCharsets.UTF_8);
        Mac hmac = Mac.getInstance("HmacSHA256");
        hmac.init(new SecretKeySpec(senhaBytes, "HmacSHA256"));
        byte[] bloco = new byte[sal.length + 4];
        System.arraycopy(sal, 0, bloco, 0, sal.length);
        bloco[sal.length + 3] = 1; // INT(1) big-endian
        byte[] u = hmac.doFinal(bloco);
        byte[] resultado = u.clone();
        for (int i = 1; i < iteracoes; i++) {
            u = hmac.doFinal(u);
            for (int j = 0; j < resultado.length; j++) {
                resultado[j] ^= u[j];
            }
        }
        return resultado;
    }
}
