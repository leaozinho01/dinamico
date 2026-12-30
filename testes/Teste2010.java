import br.lucas.navegadordinamico.VerificacaoIdade;
import java.util.Calendar;

/**
 * Testes da 2.0.10: verificação de idade com dia, mês e ano
 * separados. O Lucas (18/01/1997, 29 anos em dezembro de 2026)
 * era recusado pela tela antiga, que dependia de barra no formato.
 */
public class Teste2010 {
    private static int passaram = 0, falharam = 0;
    private static void verificar(String nome, boolean condicao) {
        if (condicao) { passaram++; System.out.println("  OK   " + nome); }
        else { falharam++; System.out.println("  FALHOU " + nome); }
    }
    public static void main(String[] args) {
        Calendar hoje = Calendar.getInstance();
        hoje.clear();
        hoje.set(2026, Calendar.DECEMBER, 28, 21, 33, 0);

        verificar("18/01/1997 confirma maioridade (data do Lucas)",
                VerificacaoIdade.conferirData(18, 1, 1997, hoje)
                        == VerificacaoIdade.DATA_MAIOR);
        verificar("exatamente 18 anos hoje libera",
                VerificacaoIdade.conferirData(28, 12, 2008, hoje)
                        == VerificacaoIdade.DATA_MAIOR);
        verificar("17 anos (faz 18 amanhã) continua bloqueado",
                VerificacaoIdade.conferirData(29, 12, 2008, hoje)
                        == VerificacaoIdade.DATA_MENOR);
        verificar("criança continua bloqueada",
                VerificacaoIdade.conferirData(10, 5, 2015, hoje)
                        == VerificacaoIdade.DATA_MENOR);
        verificar("data futura recusada com motivo próprio",
                VerificacaoIdade.conferirData(1, 1, 2030, hoje)
                        == VerificacaoIdade.DATA_FUTURA);
        verificar("amanhã também é futuro",
                VerificacaoIdade.conferirData(29, 12, 2026, hoje)
                        == VerificacaoIdade.DATA_FUTURA);
        verificar("31 de fevereiro não existe",
                VerificacaoIdade.conferirData(31, 2, 1997, hoje)
                        == VerificacaoIdade.DATA_INVALIDA);
        verificar("mês 13 não existe",
                VerificacaoIdade.conferirData(18, 13, 1997, hoje)
                        == VerificacaoIdade.DATA_INVALIDA);
        verificar("ano com dois dígitos não passa calado",
                VerificacaoIdade.conferirData(18, 1, 97, hoje)
                        == VerificacaoIdade.DATA_INVALIDA);
        verificar("29/02 em ano bissexto maior de idade libera",
                VerificacaoIdade.conferirData(29, 2, 2000, hoje)
                        == VerificacaoIdade.DATA_MAIOR);

        long agora = hoje.getTimeInMillis();
        verificar("validade de 30 dias libera dentro do prazo",
                VerificacaoIdade.liberado(true, agora, 30,
                        agora + 29 * VerificacaoIdade.DIA_MS, false));
        verificar("validade de 30 dias expira depois do prazo",
                !VerificacaoIdade.liberado(true, agora, 30,
                        agora + 31 * VerificacaoIdade.DIA_MS, true));
        verificar("busca segura desliga com 30 dias válidos",
                !VerificacaoIdade.buscaSeguraLigada(true, agora, 30,
                        agora + 1000, false));

        verificar("permanente nao vence nem anos depois",
                VerificacaoIdade.liberado(true, agora, -1,
                        agora + 3650 * VerificacaoIdade.DIA_MS, false));
        verificar("permanente sem verificacao completa nao libera",
                !VerificacaoIdade.liberado(false, agora, -1, agora, true));
        verificar("revogado volta a bloquear mesmo permanente",
                VerificacaoIdade.buscaSeguraLigada(false, 0, -1, agora, true));

        System.out.println("Teste2010: " + passaram + " passaram, "
                + falharam + " falharam");
        if (falharam > 0) System.exit(1);
    }
}
