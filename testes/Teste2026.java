import br.lucas.navegadordinamico.ComandoAngel;
/** 2.0.26: destino outra pessoa nomeada + eu-mesmo continua. */
public class Teste2026 {
    static int falhas = 0;
    static void verificar(String nome, boolean ok) {
        System.out.println((ok ? "ok   " : "FALHA") + " " + nome);
        if (!ok) falhas++;
    }
    public static void main(String[] args) {
        ComandoAngel c = ComandoAngel.analisar(
            "navegadordinamico://angel/enviar?nome=WhatsApp&para=Tereza%20Leandro&texto=oi");
        verificar("outra pessoa valida", c.valido);
        verificar("para Tereza Leandro", "Tereza Leandro".equals(c.para));
        verificar("descricao mostra pessoa e texto",
            c.descricao().contains("Tereza Leandro") && c.descricao().contains("\"oi\""));
        ComandoAngel eu = ComandoAngel.analisar(
            "navegadordinamico://angel/enviar?nome=WhatsApp&para=eu-mesmo&texto=oi");
        verificar("eu-mesmo continua valido", eu.valido && "eu-mesmo".equals(eu.para));
        verificar("sem para vira eu-mesmo", "eu-mesmo".equals(ComandoAngel.analisar(
            "navegadordinamico://angel/enviar?nome=WhatsApp&texto=oi").para));
        verificar("nome estranho recusado", !ComandoAngel.analisar(
            "navegadordinamico://angel/enviar?nome=WhatsApp&para=%3Cscript%3E&texto=oi").valido);
        verificar("texto vazio recusado", !ComandoAngel.analisar(
            "navegadordinamico://angel/enviar?nome=WhatsApp&para=Maria&texto=").valido);
        if (falhas > 0) { System.out.println(falhas + " falha(s)"); System.exit(1); }
        System.out.println("Teste2026: tudo ok");
    }
}
