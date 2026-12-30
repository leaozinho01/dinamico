package br.lucas.navegadordinamico;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Comandos da Angel para o Navegador Dinâmico (2.0.9).
 *
 * A extensão oficial Muse é só de computador (selo 💻) e o botão
 * ✨ Muse é um atalho: nenhum dos dois dá controle do navegador.
 * O caminho de verdade é este link especial do próprio navegador:
 *
 *   navegadordinamico://angel/abrir?url=https://exemplo.com
 *   navegadordinamico://angel/miniapp?nome=WhatsApp
 *   navegadordinamico://angel/colar?url=https://web.whatsapp.com&texto=Oi
 *   navegadordinamico://angel/enviar?nome=WhatsApp&texto=Oi&para=eu-mesmo
 *   navegadordinamico://angel/digitar?texto=Oi
 *
 * 2.0.23: "digitar" é o teclado da Angel pela acessibilidade já
 * permitida (sem teclado novo para ativar): depois do "Permitir
 * agora" vendo o texto exato, ela escreve esse texto no campo que
 * ele tocar, no WhatsApp (só na conversa dele com ele mesmo) ou em
 * outro aplicativo. Nunca toca em enviar: quem envia é ele.
 *
 * Segurança: sem o modo automático (2.0.26, ativado uma vez
 * pelo Lucas no menu, pode desligar), o comando não executa sozinho. A tela mostra o que a
 * Angel pediu e só anda com o toque de confirmação do Lucas, e só se
 * ele tiver ativado "Angel pode usar este navegador" nas configurações
 * (ou ativar na hora, no próprio aviso). No comando "enviar", a tela
 * mostra o texto exato e para quem vai; o toque dele em "Permitir
 * agora" autoriza aquela mensagem exata, e aí o navegador guia e
 * envia sozinho dentro do WhatsApp Web já logado, só para a conversa
 * com ele mesmo. Publicar, comprar ou apagar continua sendo sempre o
 * toque dele. Nada de controle escondido e nada de ler outras
 * conversas nem guardar conteúdo de conversa.
 */
public final class ComandoAngel {
    public String acao = "";
    public String url = "";
    public String nome = "";
    public String texto = "";
    public String para = "";
    public boolean valido = false;
    public String motivo = "";

    private ComandoAngel() { }

    public static boolean ehComandoAngel(String uri) {
        return uri != null && uri.toLowerCase().startsWith("navegadordinamico://angel");
    }

    public static ComandoAngel analisar(String uri) {
        ComandoAngel c = new ComandoAngel();
        if (!ehComandoAngel(uri)) {
            c.motivo = "Não é um comando da Angel.";
            return c;
        }
        String resto = uri.substring("navegadordinamico://angel".length());
        String caminho = resto;
        String consulta = "";
        int interrogacao = resto.indexOf('?');
        if (interrogacao >= 0) {
            caminho = resto.substring(0, interrogacao);
            consulta = resto.substring(interrogacao + 1);
        }
        Map<String, String> parametros = new LinkedHashMap<>();
        for (String parte : consulta.split("&")) {
            if (parte.isEmpty()) continue;
            int igual = parte.indexOf('=');
            String chave = igual >= 0 ? parte.substring(0, igual) : parte;
            String valor = igual >= 0 ? parte.substring(igual + 1) : "";
            parametros.put(decodificar(chave).toLowerCase(), decodificar(valor));
        }
        c.acao = caminho.replace("/", "").trim().toLowerCase();
        if (c.acao.isEmpty()) c.acao = valor(parametros, "acao").toLowerCase();
        c.url = valor(parametros, "url").trim();
        c.nome = valor(parametros, "nome").trim();
        c.texto = valor(parametros, "texto");
        c.para = valor(parametros, "para").trim();
        if (c.para.equalsIgnoreCase("eu-mesmo")) c.para = "eu-mesmo";
        if (c.texto.length() > 4000) c.texto = c.texto.substring(0, 4000);

        if (!c.acao.equals("abrir") && !c.acao.equals("miniapp")
                && !c.acao.equals("colar") && !c.acao.equals("enviar")
                && !c.acao.equals("digitar")) {
            c.motivo = "A Angel só pode pedir: abrir um endereço, abrir um "
                    + "mini aplicativo, deixar um texto pronto para colar "
                    + "digitar um texto mostrado na tela no campo que "
                    + "você tocar, ou enviar uma mensagem mostrada na "
                    + "tela para você "
                    + "confirmar.";
            return c;
        }
        if (!c.url.isEmpty() && !enderecoSeguro(c.url)) {
            c.motivo = "O endereço pedido não é um site comum (http/https), "
                    + "então não foi aberto.";
            return c;
        }
        if (c.acao.equals("abrir") && c.url.isEmpty()) {
            c.motivo = "O pedido não trouxe endereço para abrir.";
            return c;
        }
        if (c.acao.equals("miniapp") && c.nome.isEmpty() && c.url.isEmpty()) {
            c.motivo = "O pedido não disse qual mini aplicativo abrir.";
            return c;
        }
        if (c.acao.equals("colar") && c.texto.isEmpty()) {
            c.motivo = "O pedido não trouxe texto para deixar pronto.";
            return c;
        }
        if (c.acao.equals("digitar") && c.texto.trim().isEmpty()) {
            c.motivo = "O pedido não trouxe texto para digitar.";
            return c;
        }
        if (c.acao.equals("enviar")) {
            if (c.texto.trim().isEmpty()) {
                c.motivo = "O pedido não trouxe texto para enviar.";
                return c;
            }
            if (c.para.isEmpty()) c.para = "eu-mesmo";
            // 2.0.26 (pedido do Lucas 29/12 15:01): destino pode
            // ser outra pessoa nomeada (para=<nome>). A conversa
            // certa é conferida no cabeçalho antes de escrever;
            // conversa errada nunca recebe nada.
            if (c.para.length() > 80 || c.para.contains("<")
                    || c.para.contains(">")) {
                c.motivo = "O nome da pessoa está estranho, então "
                        + "não foi enviado nada.";
                return c;
            }
            boolean whatsapp = c.nome.equalsIgnoreCase("WhatsApp")
                    || c.url.toLowerCase().contains("web.whatsapp.com");
            if (!whatsapp) {
                c.motivo = "O envio guiado da Angel funciona por enquanto "
                        + "só no WhatsApp. Não foi enviado nada.";
                return c;
            }
            c.nome = "WhatsApp";
        }
        c.valido = true;
        return c;
    }

    /** Só site comum: nada de arquivo, código ou link de outro aplicativo. */
    public static boolean enderecoSeguro(String url) {
        if (url == null) return false;
        String u = url.trim().toLowerCase();
        return u.startsWith("https://") || u.startsWith("http://");
    }

    /** Descrição simples do pedido, para a tela de confirmação. */
    public String descricao() {
        if (acao.equals("abrir")) {
            return "Abrir este endereço numa aba:\n" + url;
        }
        if (acao.equals("miniapp")) {
            return "Abrir o mini aplicativo "
                    + (nome.isEmpty() ? url : nome) + " no painel lateral.";
        }
        if (acao.equals("colar")) {
            String onde = !nome.isEmpty() ? " no mini aplicativo " + nome
                    : (!url.isEmpty() ? " em " + url : "");
            return "Abrir" + onde + " e deixar este texto pronto copiado "
                    + "para você colar no campo:\n\n\"" + texto + "\"\n\n"
                    + "Quem envia é você, com o seu toque.";
        }
        if (acao.equals("digitar")) {
            return "Digitar este texto no campo que você tocar, "
                    + "no WhatsApp (só na conversa com você mesmo) "
                    + "ou em outro aplicativo:\n\n\"" + texto
                    + "\"\n\nDepois do seu toque em \"Permitir "
                    + "agora\", abra o aplicativo e toque no campo: "
                    + "a Angel escreve o texto e para aí. Ela nunca "
                    + "toca em enviar; quem envia é você.";
        }
        if (acao.equals("enviar")) {
            return "Enviar esta mensagem no WhatsApp, para "
                    + (para.equals("eu-mesmo")
                        ? "a conversa com você mesmo" : para)
                    + ":\n\n\"" + texto + "\"\n\n"
                    + "Depois do seu toque em \"Permitir agora\", a "
                    + "Angel guia e envia ela mesma dentro do WhatsApp "
                    + "já logado. Você não precisa colar nem enviar. "
                    + "Sem o seu toque, nada é enviado.";
        }
        return "Pedido desconhecido.";
    }

    private static String valor(Map<String, String> parametros, String chave) {
        String v = parametros.get(chave);
        return v == null ? "" : v;
    }

    private static String decodificar(String s) {
        try {
            return URLDecoder.decode(s, "UTF-8");
        } catch (UnsupportedEncodingException | IllegalArgumentException e) {
            return s;
        }
    }
}
