import br.lucas.navegadordinamico.ComandoAngel;

/**
 * Testes da 2.0.12: a Angel guia e envia ela mesma, depois da
 * confirmação do Lucas na tela ("Mas você tem que guiar você mesmo,
 * não eu tenho que enviar", 28/12/2026 22:29).
 * Aqui prova-se a análise do comando enviar: texto exato, destino só
 * "eu-mesmo", só WhatsApp, recusas claras e descrição honesta.
 */
public class Teste2012 {
    private static int passaram = 0, falharam = 0;
    private static void verificar(String nome, boolean condicao) {
        if (condicao) { passaram++; System.out.println("  OK   " + nome); }
        else { falharam++; System.out.println("  FALHOU " + nome); }
    }
    public static void main(String[] args) {
        ComandoAngel enviar = ComandoAngel.analisar(
                "navegadordinamico://angel/enviar?nome=WhatsApp&texto="
                + "Oi%2C%20Lucas!%20Testando%20o%20Navegador%20Din%C3%A2mico."
                + "&para=eu-mesmo");
        verificar("enviar válido com texto exato decodificado", enviar.valido
                && enviar.acao.equals("enviar")
                && enviar.nome.equals("WhatsApp")
                && enviar.para.equals("eu-mesmo")
                && enviar.texto.equals("Oi, Lucas! Testando o Navegador Dinâmico."));
        verificar("descrição mostra texto, destino e quem guia",
                enviar.descricao().contains("Oi, Lucas!")
                && enviar.descricao().contains("conversa com você mesmo")
                && enviar.descricao().contains("Angel guia e envia ela mesma")
                && enviar.descricao().contains("Sem o seu toque, nada é enviado"));

        ComandoAngel semPara = ComandoAngel.analisar(
                "navegadordinamico://angel/enviar?nome=WhatsApp&texto=Oi");
        verificar("sem destino assume eu-mesmo", semPara.valido
                && semPara.para.equals("eu-mesmo"));

        ComandoAngel porUrl = ComandoAngel.analisar(
                "navegadordinamico://angel/enviar?url=https%3A%2F%2Fweb.whatsapp.com&texto=Oi&para=eu-mesmo");
        verificar("enviar pelo endereço do WhatsApp Web válido", porUrl.valido
                && porUrl.nome.equals("WhatsApp"));

        verificar("outra pessoa recusada, nada enviado", !ComandoAngel.analisar(
                "navegadordinamico://angel/enviar?nome=WhatsApp&texto=Oi&para=maria").valido);
        verificar("outro mini aplicativo recusado sem fingir suporte",
                !ComandoAngel.analisar(
                "navegadordinamico://angel/enviar?nome=Telegram&texto=Oi&para=eu-mesmo").valido);
        verificar("enviar sem texto recusado", !ComandoAngel.analisar(
                "navegadordinamico://angel/enviar?nome=WhatsApp&para=eu-mesmo").valido);
        verificar("enviar só espaços recusado", !ComandoAngel.analisar(
                "navegadordinamico://angel/enviar?nome=WhatsApp&texto=%20%20&para=eu-mesmo").valido);
        verificar("endereço perigoso continua recusado", !ComandoAngel.analisar(
                "navegadordinamico://angel/enviar?url=javascript%3Aalert(1)&texto=Oi").valido);

        // Comandos antigos continuam valendo.
        verificar("colar continua válido", ComandoAngel.analisar(
                "navegadordinamico://angel/colar?nome=WhatsApp&texto=Oi").valido);
        verificar("abrir continua válido", ComandoAngel.analisar(
                "navegadordinamico://angel/abrir?url=https%3A%2F%2Fweb.whatsapp.com").valido);
        verificar("miniapp continua válido", ComandoAngel.analisar(
                "navegadordinamico://angel/miniapp?nome=WhatsApp").valido);

        System.out.println(passaram + "/" + (passaram + falharam));
        if (falharam > 0) System.exit(1);
    }
}
