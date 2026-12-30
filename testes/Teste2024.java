import br.lucas.navegadordinamico.ComandoAngel;
/** 2.0.24: link exato do teste do Lucas (29/12 14:37) abre confirmação. */
public class Teste2024 {
    static int falhas = 0;
    static void verificar(String nome, boolean ok) {
        System.out.println((ok ? "ok   " : "FALHA") + " " + nome);
        if (!ok) falhas++;
    }
    public static void main(String[] args) {
        String uri = "navegadordinamico://angel/enviar?nome=WhatsApp&para=eu-mesmo&texto=oi";
        verificar("eh comando da Angel", ComandoAngel.ehComandoAngel(uri));
        ComandoAngel c = ComandoAngel.analisar(uri);
        verificar("valido", c.valido);
        verificar("acao enviar", "enviar".equals(c.acao));
        verificar("nome WhatsApp", "WhatsApp".equals(c.nome));
        verificar("para eu-mesmo", "eu-mesmo".equals(c.para));
        verificar("texto exato oi", "oi".equals(c.texto));
        verificar("descricao mostra oi e Permitir agora",
                c.descricao().contains("\"oi\"") && c.descricao().contains("Permitir agora"));
        verificar("ordem dos parametros nao importa", ComandoAngel.analisar(
                "navegadordinamico://angel/enviar?texto=oi&para=eu-mesmo&nome=WhatsApp").valido);
        verificar("outra pessoa continua recusada", !ComandoAngel.analisar(
                "navegadordinamico://angel/enviar?nome=WhatsApp&para=maria&texto=oi").valido);
        verificar("digitar continua valido", ComandoAngel.analisar(
                "navegadordinamico://angel/digitar?texto=oi").valido);
        if (falhas > 0) { System.out.println(falhas + " falha(s)"); System.exit(1); }
        System.out.println("Teste2024: tudo ok");
    }
}
