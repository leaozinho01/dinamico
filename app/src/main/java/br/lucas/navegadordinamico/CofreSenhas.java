package br.lucas.navegadordinamico;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Cofre de senhas do Dinâmico.
 * As senhas ficam criptografadas (AES-256-GCM) com uma chave guardada no
 * Android Keystore — a chave nunca sai do aparelho e o arquivo do cofre
 * não contém nenhuma senha legível. Nada é guardado sem a pessoa aceitar,
 * e aba anônima nunca captura nem preenche senha.
 */
public final class CofreSenhas {
    private static final String ALIAS_CHAVE = "navegador_dinamico_cofre";
    private final File arquivoCofre;
    private List<Map<String, Object>> entradas; // null = ainda não carregado
    private boolean leituraFalhou = false;

    public CofreSenhas(Context contexto) {
        arquivoCofre = new File(contexto.getFilesDir(), "cofre-senhas.json");
    }

    private SecretKey chaveDoAparelho() throws Exception {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        if (keyStore.containsAlias(ALIAS_CHAVE)) {
            return ((KeyStore.SecretKeyEntry) keyStore.getEntry(ALIAS_CHAVE, null))
                    .getSecretKey();
        }
        KeyGenerator gerador = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        gerador.init(new KeyGenParameterSpec.Builder(ALIAS_CHAVE,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return gerador.generateKey();
    }

    @SuppressWarnings("unchecked")
    public synchronized List<Map<String, Object>> listar() {
        if (entradas != null) return new ArrayList<>(entradas);
        entradas = new ArrayList<>();
        if (!arquivoCofre.exists()) return new ArrayList<>(entradas);
        try {
            Map<String, Object> envelope = Json.objeto(Json.analisar(new String(
                    GerenciadorExtensoes.lerArquivo(arquivoCofre), StandardCharsets.UTF_8)));
            byte[] iv = Base64.decode(Json.texto(envelope, "iv", ""), Base64.DEFAULT);
            byte[] cifrado = Base64.decode(Json.texto(envelope, "dados", ""),
                    Base64.DEFAULT);
            Cipher cifra = Cipher.getInstance("AES/GCM/NoPadding");
            cifra.init(Cipher.DECRYPT_MODE, chaveDoAparelho(),
                    new GCMParameterSpec(128, iv));
            String texto = new String(cifra.doFinal(cifrado), StandardCharsets.UTF_8);
            List<Object> lista = Json.lista(Json.analisar(texto));
            if (lista != null) {
                for (Object item : lista) {
                    Map<String, Object> entrada = Json.objeto(item);
                    if (entrada != null) entradas.add(entrada);
                }
            }
        } catch (Exception e) {
            // Chave invalidada (ex.: troca do bloqueio de tela) ou arquivo
            // danificado: o cofre abre vazio em vez de travar o navegador.
            entradas = new ArrayList<>();
            leituraFalhou = true;
        }
        return new ArrayList<>(entradas);
    }

    private synchronized void salvar() {
        listar();
        try {
            if (leituraFalhou && arquivoCofre.exists()) {
                // Não apaga o que não deu para ler: guarda uma reserva antes.
                File reserva = new File(arquivoCofre.getParentFile(),
                        "cofre-senhas-reserva.json");
                if (!reserva.exists()) {
                    GerenciadorExtensoes.escreverArquivo(reserva,
                            GerenciadorExtensoes.lerArquivo(arquivoCofre));
                }
                leituraFalhou = false;
            }
            Cipher cifra = Cipher.getInstance("AES/GCM/NoPadding");
            cifra.init(Cipher.ENCRYPT_MODE, chaveDoAparelho());
            byte[] iv = cifra.getIV();
            byte[] cifrado = cifra.doFinal(
                    Json.gerar(new ArrayList<Object>(entradas))
                            .getBytes(StandardCharsets.UTF_8));
            Map<String, Object> envelope = new LinkedHashMap<>();
            envelope.put("formato", "navegador-dinamico-cofre");
            envelope.put("iv", Base64.encodeToString(iv, Base64.NO_WRAP));
            envelope.put("dados", Base64.encodeToString(cifrado, Base64.NO_WRAP));
            GerenciadorExtensoes.escreverArquivo(arquivoCofre,
                    Json.gerar(envelope).getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) { }
    }

    /** Guarda ou atualiza a senha de um site+usuário. */
    public synchronized void guardar(String site, String usuario, String senha) {
        listar();
        for (Map<String, Object> entrada : entradas) {
            if (site.equals(Json.texto(entrada, "site"))
                    && usuario.equals(Json.texto(entrada, "usuario"))) {
                entrada.put("senha", senha);
                entrada.put("atualizadoEm", System.currentTimeMillis());
                salvar();
                return;
            }
        }
        Map<String, Object> nova = new LinkedHashMap<>();
        nova.put("site", site);
        nova.put("usuario", usuario);
        nova.put("senha", senha);
        nova.put("atualizadoEm", System.currentTimeMillis());
        entradas.add(nova);
        salvar();
    }

    public synchronized Map<String, Object> buscar(String site) {
        for (Map<String, Object> entrada : listar()) {
            if (site != null && site.equals(Json.texto(entrada, "site"))) {
                return entrada;
            }
        }
        return null;
    }

    public synchronized boolean temSenha(String site) {
        return buscar(site) != null;
    }

    public synchronized void apagar(String site, String usuario) {
        listar();
        List<Map<String, Object>> restantes = new ArrayList<>();
        for (Map<String, Object> entrada : entradas) {
            if (!(site.equals(Json.texto(entrada, "site"))
                    && usuario.equals(Json.texto(entrada, "usuario")))) {
                restantes.add(entrada);
            }
        }
        entradas = restantes;
        salvar();
    }

    /** Restaura senhas vindas do backup protegido (junta ou substitui). */
    public synchronized int importar(List<Object> importadas, boolean substituir) {
        listar();
        if (substituir) entradas = new ArrayList<>();
        int restauradas = 0;
        if (importadas != null) {
            for (Object item : importadas) {
                Map<String, Object> entrada = Json.objeto(item);
                if (entrada == null) continue;
                String site = Json.texto(entrada, "site");
                String usuario = Json.texto(entrada, "usuario");
                String senha = Json.texto(entrada, "senha");
                if (site == null || usuario == null || senha == null) continue;
                boolean existe = false;
                for (Map<String, Object> atual : entradas) {
                    if (site.equals(Json.texto(atual, "site"))
                            && usuario.equals(Json.texto(atual, "usuario"))) {
                        atual.put("senha", senha);
                        existe = true;
                        break;
                    }
                }
                if (!existe) {
                    Map<String, Object> nova = new LinkedHashMap<>();
                    nova.put("site", site);
                    nova.put("usuario", usuario);
                    nova.put("senha", senha);
                    nova.put("atualizadoEm", System.currentTimeMillis());
                    entradas.add(nova);
                }
                restauradas++;
            }
        }
        salvar();
        return restauradas;
    }

    /** Apaga todas as senhas do cofre e o arquivo criptografado. */
    public synchronized void apagarTodas() {
        entradas = new ArrayList<>();
        try { arquivoCofre.delete(); } catch (Exception ignored) { }
    }

    /** Apaga as senhas guardadas de um site. Devolve quantas saíram. */
    public synchronized int apagarDoSite(String site) {
        listar();
        List<Map<String, Object>> restantes = new ArrayList<>();
        int apagadas = 0;
        for (Map<String, Object> entrada : entradas) {
            if (site != null && site.equals(Json.texto(entrada, "site"))) {
                apagadas++;
            } else {
                restantes.add(entrada);
            }
        }
        entradas = restantes;
        if (apagadas > 0) salvar();
        return apagadas;
    }

    public synchronized int contar() {
        return listar().size();
    }

    /** Senhas para o backup protegido (nunca para o backup simples). */
    public synchronized List<Object> exportar() {
        return new ArrayList<Object>(listar());
    }
}
