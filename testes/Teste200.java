import br.lucas.navegadordinamico.Atualizacao;
import br.lucas.navegadordinamico.Dublagem;
import br.lucas.navegadordinamico.GerenciadorDownloads;
import br.lucas.navegadordinamico.VerificacaoIdade;
import br.lucas.navegadordinamico.ProtecaoGolpes;
import java.util.Calendar;

/** Testes da 2.0.0: gerenciador de downloads, dublagem e atualização. */
public class Teste200 {
    private static int passaram = 0, falharam = 0;
    private static void verificar(String nome, boolean condicao) {
        if (condicao) { passaram++; System.out.println("  OK   " + nome); }
        else { falharam++; System.out.println("  FALHOU " + nome); }
    }
    public static void main(String[] args) {
        // Gerenciador de downloads: três opções
        verificar("padrão baixa pelo navegador",
                GerenciadorDownloads.decidir("navegador", "https://x.com/a.zip", false)
                        == GerenciadorDownloads.NAVEGADOR);
        verificar("perguntar sempre abre escolha",
                GerenciadorDownloads.decidir("perguntar", "https://x.com/a.zip", false)
                        == GerenciadorDownloads.PERGUNTAR);
        verificar("aplicativo escolhido vai direto",
                GerenciadorDownloads.decidir("aplicativo", "https://x.com/a.zip", false)
                        == GerenciadorDownloads.APLICATIVO);
        verificar("blob fica no navegador",
                GerenciadorDownloads.decidir("aplicativo", "blob:https://x.com/1", false)
                        == GerenciadorDownloads.NAVEGADOR_OBRIGATORIO);
        verificar("data fica no navegador",
                GerenciadorDownloads.decidir("perguntar", "data:text/plain,oi", false)
                        == GerenciadorDownloads.NAVEGADOR_OBRIGATORIO);
        verificar("login avisa antes de outro app",
                GerenciadorDownloads.decidir("aplicativo", "https://x.com/a.zip", true)
                        == GerenciadorDownloads.AVISAR_LOGIN);
        verificar("modo inválido volta ao navegador",
                GerenciadorDownloads.decidir("qualquer", "https://x.com/a.zip", false)
                        == GerenciadorDownloads.NAVEGADOR);

        // Dublagem
        verificar("limpa marcação de legenda",
                Dublagem.limparFala("<i>Hello</i> [music]   world").equals("Hello world"));
        verificar("par de idiomas inglês",
                Dublagem.parIdiomas("en-US").equals("en|pt-BR"));
        verificar("par de idiomas espanhol",
                Dublagem.parIdiomas("es").equals("es|pt-BR"));
        verificar("português não traduz",
                Dublagem.jaPortugues("pt-BR", "Olá"));
        verificar("voz feminina reconhecida",
                Dublagem.nomeVozAmigavel("pt-br-x-afs#female_1-local").contains("feminina"));
        verificar("voz masculina reconhecida",
                Dublagem.nomeVozAmigavel("pt-br-x-pte#male_1-local").contains("masculina"));
        verificar("voz desconhecida sem inventar",
                Dublagem.nomeVozAmigavel("voz-x").contains("Voz em português"));

        verificar("vídeo em português pausa a dublagem",
                Dublagem.decidir("pt-BR", "Olá, tudo bem com você? Hoje vamos falar sobre isso.")
                        == Dublagem.PAUSAR_JA_PORTUGUES);
        verificar("legenda em português sem idioma informado pausa",
                Dublagem.decidir("en", "Então a gente vai para a casa dele agora, porque já está tarde.")
                        == Dublagem.PAUSAR_JA_PORTUGUES);
        verificar("vídeo em inglês dubla",
                Dublagem.decidir("en", "Hello everyone, today we are going to talk about this.")
                        == Dublagem.DUBLAR);
        verificar("vídeo misto acompanha fala a fala",
                Dublagem.decidir("en", "Welcome back to the channel, my friends.")
                        == Dublagem.DUBLAR
                        && Dublagem.decidir("en", "Agora eu vou falar em português com vocês, porque é muito importante.")
                        == Dublagem.PAUSAR_JA_PORTUGUES
                        && Dublagem.decidir("en", "And now we go back to English for the rest of the video.")
                        == Dublagem.DUBLAR);

        // Atualização
        verificar("versão igual não atualiza", !Atualizacao.temNovaVersao(7, 7));
        verificar("versão nova atualiza", Atualizacao.temNovaVersao(7, 8));
        verificar("versão velha não atualiza", !Atualizacao.temNovaVersao(7, 6));
        verificar("APK certo passa",
                Atualizacao.conferirApk("br.lucas.navegadordinamico",
                        "br.lucas.navegadordinamico", "abc", "abc") == null);
        verificar("APK de outro app recusado",
                Atualizacao.conferirApk("br.lucas.navegadordinamico",
                        "com.outro.app", "abc", "abc") != null);
        verificar("assinatura diferente recusada",
                Atualizacao.conferirApk("br.lucas.navegadordinamico",
                        "br.lucas.navegadordinamico", "abc", "xyz") != null);
        verificar("mensagem uma vez por versão",
                Atualizacao.mostrarMensagemAtualizado("1.2.2", "2.0.0")
                        && !Atualizacao.mostrarMensagemAtualizado("2.0.0", "2.0.0"));
        verificar("primeira instalação sem mensagem",
                !Atualizacao.mostrarMensagemAtualizado("", "2.0.0"));

        // Verificação de idade e busca segura
        Calendar hoje = Calendar.getInstance();
        hoje.set(2026, Calendar.DECEMBER, 28);
        verificar("maior de idade conferido no aparelho",
                VerificacaoIdade.maiorDeIdade(18, 1, 1997, hoje));
        verificar("menor de idade não libera",
                !VerificacaoIdade.maiorDeIdade(10, 5, 2015, hoje));
        verificar("data inválida não libera",
                !VerificacaoIdade.maiorDeIdade(31, 2, 1990, hoje));
        long agora = 1_000_000_000_000L;
        verificar("bloqueado por padrão",
                !VerificacaoIdade.podeAbrir("https://www.pornhub.com/", false, 0, 0, agora, true)
                        && VerificacaoIdade.buscaSeguraLigada(false, 0, 0, agora, true));
        verificar("libera só após verificar",
                VerificacaoIdade.podeAbrir("https://www.pornhub.com/", true, agora, 7, agora + 1000, false));
        verificar("expira e volta a bloquear",
                !VerificacaoIdade.podeAbrir("https://www.pornhub.com/", true, agora, 7,
                        agora + 8 * VerificacaoIdade.DIA_MS, true));
        verificar("ao fechar pede de novo (anônima não escapa)",
                !VerificacaoIdade.podeAbrir("https://xvideos.com/", true, agora, 0, agora + 1000, false)
                        && VerificacaoIdade.podeAbrir("https://xvideos.com/", true, agora, 0, agora + 1000, true));
        verificar("site comum abre sempre",
                VerificacaoIdade.podeAbrir("https://www.google.com/", false, 0, 0, agora, false));
        verificar("busca segura em todos os motores",
                VerificacaoIdade.parametroBuscaSegura("google").contains("safe")
                        && VerificacaoIdade.parametroBuscaSegura("startpage").contains("familyfilter")
                        && VerificacaoIdade.parametroBuscaSegura("duckduckgo").contains("kp"));

        // Proteção contra golpes
        verificar("g00gle é golpe", ProtecaoGolpes.analisar("https://g00gle.com/login").suspeito());
        verificar("faceb00k é golpe", ProtecaoGolpes.analisar("https://faceb00k.com/").suspeito());
        verificar("marca no endereço de outro é golpe",
                ProtecaoGolpes.analisar("https://nubank.com.br.premio.xyz/").suspeito());
        verificar("nubank-premio é golpe",
                ProtecaoGolpes.analisar("https://nubank-premio.com/resgate").suspeito());
        verificar("pix grátis é golpe",
                ProtecaoGolpes.analisar("https://sorteio.example.com/pix-gratis").suspeito());
        verificar("sem cadeado pedindo senha avisa",
                ProtecaoGolpes.analisar("http://login-seguro.example.com/senha").suspeito());
        verificar("endereço só números avisa",
                ProtecaoGolpes.analisar("http://185.220.10.5/login").suspeito());
        verificar("google verdadeiro sem aviso",
                !ProtecaoGolpes.analisar("https://www.google.com/search?q=tempo").suspeito());
        verificar("nubank verdadeiro sem aviso",
                !ProtecaoGolpes.analisar("https://nubank.com.br/").suspeito());
        verificar("gov.br verdadeiro sem aviso",
                !ProtecaoGolpes.analisar("https://www.gov.br/inss").suspeito());
        verificar("youtube verdadeiro sem aviso",
                !ProtecaoGolpes.analisar("https://www.youtube.com/watch?v=abc").suspeito());
        verificar("mercado livre verdadeiro sem aviso",
                !ProtecaoGolpes.analisar("https://www.mercadolivre.com.br/ofertas").suspeito());
        verificar("site comum sem aviso",
                !ProtecaoGolpes.analisar("https://pt.wikipedia.org/wiki/Canela").suspeito());
        verificar("apk fora da loja avisa",
                ProtecaoGolpes.avisoDownload("banco-seguro.apk") != null);
        verificar("nome enganoso avisa",
                ProtecaoGolpes.avisoDownload("foto.jpg.apk") != null
                        && ProtecaoGolpes.avisoDownload("foto.jpg.apk").contains("enganoso"));
        verificar("pdf normal sem aviso",
                ProtecaoGolpes.avisoDownload("boleto.pdf") == null);

        // Phishing e malware
        verificar("login falso de banco avisa",
                ProtecaoGolpes.analisar("https://nubank-seguro-login.xyz/entrar").suspeito()
                        || ProtecaoGolpes.analisar("https://nubank.com.br.verificar-conta.top/").suspeito());
        verificar("link enganoso avisa",
                ProtecaoGolpes.avisoLinkEnganoso("nubank.com.br", "https://nubank-premio.xyz/") != null);
        verificar("link honesto sem aviso",
                ProtecaoGolpes.avisoLinkEnganoso("nubank.com.br", "https://nubank.com.br/") == null);
        verificar("domínio principal destacado",
                ProtecaoGolpes.dominioPrincipal("https://login.nubank.com.br/entrar")
                        .equals("nubank.com.br"));
        verificar("keygen é cavalo de Troia",
                ProtecaoGolpes.riscoArquivo("ativador-keygen.exe", "https://x.com/a.exe")
                        .contains("cavalo de Troia"));
        verificar("apk falso explicado",
                ProtecaoGolpes.riscoArquivo("nubank.apk", "https://x.com/nubank.apk")
                        .contains("aplicativo falso"));
        verificar("download de site suspeito avisa",
                ProtecaoGolpes.riscoArquivo("documento.pdf", "https://nubank-premio.xyz/documento.pdf") != null);
        verificar("arquivo comum sem aviso de malware",
                ProtecaoGolpes.riscoArquivo("foto.jpg", "https://www.google.com/foto.jpg") == null);

        System.out.println("Teste200: " + passaram + " passaram, " + falharam + " falharam");
        if (falharam > 0) System.exit(1);
    }
}
