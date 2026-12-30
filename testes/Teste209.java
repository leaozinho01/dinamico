import br.lucas.navegadordinamico.ComandoAngel;

/**
 * Testes da 2.0.9: comandos da Angel com permissão do Lucas.
 * A extensão oficial Muse é só de computador; o caminho de verdade é
 * o link navegadordinamico://angel/... que só anda com permissão
 * ativada e toque de confirmação. Aqui prova-se a análise do comando:
 * só abrir/miniapp/colar, só endereço http/https, texto limitado.
 */
public class Teste209 {
    private static int passaram = 0, falharam = 0;
    private static void verificar(String nome, boolean condicao) {
        if (condicao) { passaram++; System.out.println("  OK   " + nome); }
        else { falharam++; System.out.println("  FALHOU " + nome); }
    }
    public static void main(String[] args) {
        ComandoAngel abrir = ComandoAngel.analisar(
                "navegadordinamico://angel/abrir?url=https%3A%2F%2Fweb.whatsapp.com");
        verificar("abrir WhatsApp Web válido", abrir.valido
                && abrir.acao.equals("abrir")
                && abrir.url.equals("https://web.whatsapp.com"));

        ComandoAngel mini = ComandoAngel.analisar(
                "navegadordinamico://angel/miniapp?nome=WhatsApp");
        verificar("miniapp por nome válido", mini.valido
                && mini.acao.equals("miniapp") && mini.nome.equals("WhatsApp"));

        ComandoAngel colar = ComandoAngel.analisar(
                "navegadordinamico://angel/colar?nome=WhatsApp&texto="
                + "Oi%2C%20Lucas!%20Testando%20o%20Navegador%20Din%C3%A2mico.");
        verificar("colar com texto válido e decodificado", colar.valido
                && colar.texto.equals("Oi, Lucas! Testando o Navegador Dinâmico."));
        verificar("descrição do colar diz que quem envia é ele",
                colar.descricao().contains("Quem envia é você"));

        verificar("ação desconhecida recusada", !ComandoAngel.analisar(
                "navegadordinamico://angel/apagar?url=https://exemplo.com").valido);
        verificar("endereço file:// recusado", !ComandoAngel.analisar(
                "navegadordinamico://angel/abrir?url=file%3A%2F%2F%2Fetc%2Fpasswd").valido);
        verificar("endereço javascript: recusado", !ComandoAngel.analisar(
                "navegadordinamico://angel/abrir?url=javascript%3Aalert(1)").valido);
        verificar("link de outro aplicativo recusado", !ComandoAngel.analisar(
                "navegadordinamico://angel/abrir?url=whatsapp%3A%2F%2Fsend").valido);
        verificar("abrir sem endereço recusado", !ComandoAngel.analisar(
                "navegadordinamico://angel/abrir").valido);
        verificar("colar sem texto recusado", !ComandoAngel.analisar(
                "navegadordinamico://angel/colar?nome=WhatsApp").valido);
        verificar("não é comando da Angel", !ComandoAngel.ehComandoAngel(
                "https://web.whatsapp.com"));

        StringBuilder grande = new StringBuilder();
        for (int i = 0; i < 5000; i++) grande.append('a');
        ComandoAngel longo = ComandoAngel.analisar(
                "navegadordinamico://angel/colar?texto=" + grande);
        verificar("texto limitado a 4000 caracteres",
                longo.valido && longo.texto.length() == 4000);

        System.out.println(passaram + "/" + (passaram + falharam));
        if (falharam > 0) System.exit(1);
    }
}
