import br.lucas.navegadordinamico.Atualizacao;
import br.lucas.navegadordinamico.CopiaSeguranca;

/** Testes da 2.0.2: mensagem de atualizado e novidades da correção. */
public class Teste202 {
    private static int passaram = 0, falharam = 0;
    private static void verificar(String nome, boolean condicao) {
        if (condicao) { passaram++; System.out.println("  OK   " + nome); }
        else { falharam++; System.out.println("  FALHOU " + nome); }
    }
    public static void main(String[] args) {
        verificar("quem atualizou da 2.0.1 vê a mensagem",
                Atualizacao.mostrarMensagemAtualizado("2.0.1", "2.0.2", true));
        verificar("quem veio da 1.2.2 sem registro vê a mensagem",
                Atualizacao.mostrarMensagemAtualizado("", "2.0.2", true));
        verificar("primeira instalação não vê mensagem de atualizado",
                !Atualizacao.mostrarMensagemAtualizado("", "2.0.2", false));
        verificar("já viu esta versão, não repete",
                !Atualizacao.mostrarMensagemAtualizado("2.0.2", "2.0.2", true));
        verificar("novidades da 2.0.2 explicam a correção da tela vazia",
                Atualizacao.novidadesDaVersao("2.0.2").contains("página inicial"));
        verificar("cópia exportada com versao_formato importa de volta",
                CopiaSeguranca.validar("{\"formato\":\"" + CopiaSeguranca.FORMATO
                        + "\",\"versao_formato\":" + CopiaSeguranca.VERSAO_FORMATO
                        + "}").erro == null);
        System.out.println("Teste202: " + passaram + " passaram, " + falharam + " falharam");
        if (falharam > 0) System.exit(1);
    }
}
