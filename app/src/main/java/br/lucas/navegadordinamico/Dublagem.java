package br.lucas.navegadordinamico;

/**
 * Lógica pura da dublagem em português: limpeza da fala da legenda,
 * par de idiomas para tradução e nomes amigáveis das vozes.
 */
public final class Dublagem {
    private Dublagem() { }

    /** Limpa marcações de legenda e espaços repetidos. */
    public static String limparFala(String texto) {
        if (texto == null) return "";
        String t = texto.replaceAll("<[^>]+>", " ")
                .replaceAll("\\[[^\\]]*\\]", " ")
                .replaceAll("\\([^)]*\\)", " ")
                .replaceAll("\\s+", " ")
                .trim();
        return t;
    }

    public static boolean jaPortugues(String idioma, String texto) {
        if (idioma != null && idioma.toLowerCase().startsWith("pt")) return true;
        return textoParecePortugues(texto);
    }

    public static final int DUBLAR = 0;
    public static final int PAUSAR_JA_PORTUGUES = 1;

    /**
     * A dublagem só entra quando o vídeo está em outro idioma. Se já
     * estiver em português, pausa: não fala por cima, não abaixa o som
     * original e não mostra legenda traduzida. Vale fala a fala, então
     * vídeo misto pausa nas partes em português e volta nas outras.
     */
    public static int decidir(String idiomaLegenda, String texto) {
        return jaPortugues(idiomaLegenda, texto) ? PAUSAR_JA_PORTUGUES : DUBLAR;
    }

    private static final String[] PALAVRAS_PORTUGUES = {
            " de ", " que ", " do ", " da ", " em ", " um ", " para ", " com ",
            " não ", " uma ", " os ", " no ", " se ", " na ", " por ", " mais ",
            " as ", " dos ", " como ", " mas ", " foi ", " ao ", " ele ", " das ",
            " tem ", " seu ", " sua ", " ou ", " ser ", " quando ", " muito ",
            " já ", " está ", " eu ", " também ", " só ", " pelo ", " pela ",
            " até ", " isso ", " ela ", " entre ", " depois ", " sem ", " mesmo ",
            " quem ", " nas ", " esse ", " eles ", " você ", " essa ", " meu ",
            " minha ", " numa ", " pelos ", " elas ", " seja ", " qual ", " será ",
            " nós ", " tenho ", " este ", " dele ", " dela ", " esta ", " isto ",
            " estou ", " estão ", " estava ", " sou ", " são ", " era ", " eram ",
            " obrigado ", " obrigada ", " então ", " agora ", " aqui ", " onde ",
            " porque ", " assim ", " bem ", " bom ", " boa ", " hoje ", " amanhã ",
            " ontem ", " sempre ", " nunca ", " tudo ", " nada ", " outro ",
            " outra ", " qualquer ", " quanto "
    };
    private static final String[] PALAVRAS_INGLES = {
            " the ", " of ", " and ", " to ", " in ", " is ", " you ", " that ",
            " it ", " he ", " was ", " for ", " on ", " are ", " with ", " as ",
            " his ", " they ", " be ", " at ", " have ", " this ", " from ",
            " or ", " had ", " by ", " but ", " what ", " some ", " we ",
            " can ", " out ", " other ", " were ", " all ", " there ", " when ",
            " up ", " use ", " your ", " how ", " said ", " an ", " each ",
            " she ", " which ", " their ", " will ", " if ", " way ", " many ",
            " then ", " them ", " would ", " like ", " so ", " these ", " her ",
            " long ", " make ", " thing ", " see ", " him ", " more ", " day ",
            " could ", " go ", " come ", " did ", " no ", " most ", " people ",
            " my ", " over ", " know ", " than ", " call ", " first ", " who ",
            " may ", " down ", " been ", " now ", " find ", " any ", " new ",
            " work ", " part ", " take ", " get ", " place ", " made ", " live ",
            " where ", " after ", " back ", " little ", " only ", " man ",
            " year ", " came ", " show ", " every ", " good ", " me ", " give ",
            " our ", " under ", " name ", " very ", " through ", " just ",
            " form ", " great ", " think ", " say ", " help ", " line ",
            " turn ", " cause ", " much ", " mean ", " before ", " move ",
            " right ", " old ", " too ", " same ", " tell ", " does ", " set ",
            " want ", " well ", " also ", " play ", " small ", " end ", " put ",
            " home ", " read ", " hand ", " large ", " add ", " even ", " land ",
            " here ", " must ", " big ", " high ", " such ", " follow ", " act ",
            " why ", " ask ", " men ", " change ", " went ", " light ", " kind ",
            " off ", " need ", " house ", " try ", " us ", " again ", " point ",
            " mother ", " world ", " near ", " build ", " self ", " earth ",
            " father ", " head ", " stand ", " own ", " page ", " should ",
            " country ", " found ", " answer ", " school ", " grow ", " study ",
            " still ", " learn ", " cover ", " food ", " sun ", " between ",
            " state ", " keep ", " eye ", " never ", " last ", " let ",
            " thought ", " city ", " tree ", " cross ", " hard ", " start ",
            " might ", " story ", " saw ", " far ", " sea ", " draw ", " left ",
            " late ", " run ", " while ", " press ", " close ", " night ",
            " real ", " life ", " few ", " open ", " seem ", " together ",
            " next ", " white ", " children ", " begin ", " got ", " walk ",
            " example ", " paper ", " group ", " always ", " music ", " those ",
            " both ", " mark ", " often ", " letter ", " until ", " mile ",
            " river ", " car ", " feet ", " care ", " second ", " book ",
            " carry ", " took ", " eat ", " room ", " friend ", " began ",
            " idea ", " fish ", " stop ", " once ", " hear ", " horse ",
            " cut ", " sure ", " watch ", " color ", " face ", " wood ",
            " main ", " enough ", " girl ", " usual ", " young ", " ready ",
            " above ", " ever ", " red ", " list ", " though ", " feel ",
            " talk ", " bird ", " soon ", " body ", " dog ", " family ",
            " direct ", " leave ", " song ", " door ", " black ", " short ",
            " class ", " wind ", " question ", " happen ", " complete ",
            " ship ", " area ", " half ", " rock ", " order ", " fire ",
            " south ", " problem ", " piece ", " told ", " knew ", " pass ",
            " since ", " top ", " whole ", " king ", " space ", " heard ",
            " best ", " hour ", " better ", " true ", " during ", " five ",
            " remember ", " step ", " early ", " hold ", " west ", " ground ",
            " interest ", " reach ", " fast ", " sing ", " listen ", " six ",
            " table ", " travel ", " less ", " morning ", " ten ", " simple ",
            " several ", " toward ", " war ", " against ", " pattern ",
            " slow ", " center ", " love ", " person ", " money ", " serve ",
            " appear ", " road ", " map ", " rain ", " rule ", " pull ",
            " cold ", " notice ", " voice ", " power ", " town ", " fine ",
            " certain ", " fly ", " fall ", " lead ", " cry ", " dark ",
            " note ", " wait ", " plan ", " figure ", " star ", " box ",
            " noun ", " field ", " rest ", " correct ", " able ", " done ",
            " beauty ", " drive ", " stood ", " contain ", " front ", " teach ",
            " week ", " final ", " gave ", " green ", " quick ", " develop ",
            " ocean ", " warm ", " free ", " minute ", " strong ", " special ",
            " mind ", " behind ", " clear ", " produce ", " fact ", " street ",
            " inch ", " nothing ", " course ", " stay ", " wheel ", " full ",
            " force ", " blue ", " object ", " decide ", " surface ", " deep ",
            " moon ", " island ", " foot ", " system ", " busy ", " test ",
            " record ", " boat ", " common ", " gold ", " possible ", " plane ",
            " dry ", " wonder ", " laugh ", " thousand ", " ago ", " ran ",
            " check ", " game ", " shape ", " hot ", " miss ", " brought ",
            " heat ", " snow ", " bring ", " yes ", " distant ", " fill ",
            " east ", " paint ", " language ", " among ", " grand ", " ball ",
            " yet ", " wave ", " drop ", " heart ", " present ", " heavy ",
            " dance ", " engine ", " position ", " arm ", " wide ", " sail ",
            " material ", " size ", " settle ", " speak ", " weight ",
            " general ", " ice ", " matter ", " circle ", " pair ", " include ",
            " divide ", " felt ", " perhaps ", " pick ", " sudden ", " count ",
            " square ", " reason ", " length ", " art ", " subject ", " region ",
            " energy ", " hunt ", " bed ", " brother ", " egg ", " ride ",
            " believe ", " forest ", " sit ", " race ", " window ", " store ",
            " summer ", " train ", " sleep ", " prove ", " leg ", " exercise ",
            " wall ", " catch ", " mount ", " wish ", " sky ", " board ",
            " joy ", " winter ", " sat ", " written ", " wild ", " kept ",
            " glass ", " grass ", " cow ", " job ", " edge ", " sign ",
            " visit ", " past ", " soft ", " fun ", " bright ", " weather ",
            " month ", " bear ", " finish ", " happy ", " hope ", " flower ",
            " strange ", " gone ", " jump ", " baby ", " eight ", " village ",
            " meet ", " root ", " buy ", " raise ", " solve ", " metal ",
            " push ", " seven ", " third ", " shall ", " held ", " hair ",
            " describe ", " cook ", " floor ", " either ", " result ",
            " burn ", " hill ", " safe ", " cat ", " century ", " consider ",
            " type ", " law ", " bit ", " coast ", " copy ", " phrase ",
            " silent ", " tall ", " sand ", " soil ", " roll ", " finger ",
            " industry ", " value ", " fight ", " lie ", " beat ", " excite ",
            " natural ", " view ", " sense ", " ear ", " else ", " quite ",
            " broke ", " case ", " middle ", " kill ", " son ", " lake ",
            " moment ", " scale ", " loud ", " spring ", " observe ",
            " child ", " straight ", " nation ", " dictionary ", " milk ",
            " speed ", " method ", " organ ", " pay ", " age ", " section ",
            " dress ", " cloud ", " surprise ", " quiet ", " stone ",
            " tiny ", " climb ", " cool ", " design ", " poor ", " lot ",
            " experiment ", " bottom ", " key ", " iron ", " single ",
            " stick ", " flat ", " twenty ", " skin ", " smile ", " hole ",
            " trade ", " melody ", " trip ", " office ", " receive ", " row ",
            " mouth ", " exact ", " symbol ", " die ", " least ", " trouble ",
            " shout ", " except ", " wrote ", " seed ", " tone ", " join ",
            " suggest ", " clean ", " break ", " lady ", " yard ", " rise ",
            " bad ", " blow ", " oil ", " blood ", " touch ", " grew ",
            " cent ", " mix ", " team ", " wire ", " cost ", " lost ",
            " brown ", " wear ", " garden ", " equal ", " sent ", " choose ",
            " fell ", " fit ", " flow ", " fair ", " bank ", " collect ",
            " save ", " control "
    };

    /**
     * Reconhece texto em português pelas palavras mais comuns, para
     * quando a legenda não informa o idioma (ex.: legenda do YouTube).
     * Só afirma com folga: português precisa vencer o inglês com
     * margem e ter pelo menos duas palavras típicas.
     */
    public static boolean textoParecePortugues(String texto) {
        if (texto == null) return false;
        String t = " " + texto.toLowerCase()
                .replaceAll("[^a-zà-ÿ ]", " ")
                .replaceAll("\\s+", " ") + " ";
        int pt = 0, en = 0;
        for (String palavra : PALAVRAS_PORTUGUES) if (t.contains(palavra)) pt++;
        for (String palavra : PALAVRAS_INGLES) if (t.contains(palavra)) en++;
        // Acentos típicos do português pesam a favor.
        if (t.matches(".*[ãõçáéíóúâêôà].*")) pt += 2;
        return pt >= 2 && pt > en + 1;
    }

    /** Par de idiomas para o serviço gratuito de tradução. */
    public static String parIdiomas(String idioma) {
        String origem = "en";
        if (idioma != null && !idioma.trim().isEmpty()) {
            origem = idioma.trim().toLowerCase();
            int traco = origem.indexOf('-');
            if (traco > 0) origem = origem.substring(0, traco);
            if (origem.equals("pt")) origem = "en";
        }
        return origem + "|pt-BR";
    }

    /**
     * Nome amigável da voz do Android. As vozes do Google em português
     * trazem códigos no nome; mostramos masculino/feminino quando dá
     * para saber, sem inventar quando não dá.
     */
    public static String nomeVozAmigavel(String nomeTecnico) {
        if (nomeTecnico == null || nomeTecnico.isEmpty()) return "Voz em português";
        String n = nomeTecnico.toLowerCase();
        // Vozes conhecidas do Google TTS em pt-BR
        if (n.contains("pt-br-x-afs") || n.contains("pt-br-x-ptd")
                || n.contains("female") || n.contains("feminina")) {
            return "Voz feminina (" + nomeTecnico + ")";
        }
        if (n.contains("pt-br-x-afs#male") || n.contains("male")
                || n.contains("masculina") || n.contains("pt-br-x-pte")) {
            return "Voz masculina (" + nomeTecnico + ")";
        }
        if (n.contains("#female")) return "Voz feminina (" + nomeTecnico + ")";
        if (n.contains("#male")) return "Voz masculina (" + nomeTecnico + ")";
        return "Voz em português (" + nomeTecnico + ")";
    }

    // ---------- tom de voz (2.0.33) ----------
    /**
     * Estima o tom fundamental (Hz) de um trecho de voz PCM 16 bits
     * mono por autocorrelação. Devolve 0 quando não dá para saber
     * (silêncio, ruído, música). É aproximação do tom, não clone da voz.
     */
    public static double estimarTomHz(byte[] pcm, int bytes, int taxa) {
        int amostras = bytes / 2;
        if (amostras < taxa / 4) return 0; // menos de 0,25 s: pouco
        double[] x = new double[amostras];
        double energia = 0;
        for (int i = 0; i < amostras; i++) {
            int v = (pcm[2 * i] & 0xFF) | (pcm[2 * i + 1] << 8);
            x[i] = v / 32768.0;
            energia += x[i] * x[i];
        }
        double rms = Math.sqrt(energia / amostras);
        if (rms < 0.01) return 0;
        int minLag = taxa / 400;   // até 400 Hz
        int maxLag = taxa / 70;    // desde 70 Hz
        double melhor = 0; int melhorLag = 0;
        // Janela central de até 0,5 s para não pesar no aparelho.
        int inicio = Math.max(0, amostras / 2 - taxa / 4);
        int fim = Math.min(amostras - maxLag, inicio + taxa / 2);
        if (fim <= inicio) return 0;
        double[] correlacao = new double[maxLag + 1];
        for (int lag = minLag; lag <= maxLag; lag++) {
            double soma = 0;
            for (int i = inicio; i < fim; i++) soma += x[i] * x[i + lag];
            correlacao[lag] = soma / (fim - inicio);
            if (correlacao[lag] > melhor) melhor = correlacao[lag];
        }
        // Primeiro pico forte, nao o maior: senao 220 Hz vira 73 Hz
        // (erro de oitava, o multiplo do periodo correlaciona igual).
        for (int lag = minLag; lag <= maxLag; lag++) {
            boolean pico = correlacao[lag] >= 0.9 * melhor
                    && (lag == minLag || correlacao[lag] >= correlacao[lag - 1])
                    && (lag == maxLag || correlacao[lag] >= correlacao[lag + 1]);
            if (pico) { melhorLag = lag; break; }
        }
        if (melhorLag == 0 || melhor < 0.3 * rms * rms) return 0;
        return (double) taxa / melhorLag;
    }

    /** Tom estimado -> altura da voz do TTS (0,7 grave a 1,4 agudo). */
    public static float alturaTts(double tomHz) {
        if (tomHz <= 0) return 1.0f;
        // 110 Hz (grave) -> 0,75; 220 Hz (agudo) -> 1,3, em escala log.
        double a = 0.75 + 0.55 * (Math.log(tomHz / 110.0) / Math.log(2.0));
        return (float) Math.max(0.7, Math.min(1.4, a));
    }

    /** Voz provavelmente feminina pelo tom (acima de ~165 Hz). */
    public static boolean tomFeminino(double tomHz) {
        return tomHz >= 165;
    }

    // ---------- ritmo da dublagem (2.0.33) ----------
    /** Fecha o trecho reconhecido para não atrasar demais da cena. */
    public static boolean deveFecharTrecho(long msFalando, long msSilencio) {
        return msFalando >= 5000 || (msFalando >= 1200 && msSilencio >= 700);
    }

    /** Fala traduzida velha demais não entra: já passou da cena. */
    public static boolean falaAtrasada(long idadeMs, int falasNaFila) {
        return idadeMs > 12000 || falasNaFila >= 3;
    }

    // ---------- correções 2.0.34 ----------
    /** Nível do som capturado em porcentagem (0 silêncio, 100 alto). */
    public static int nivelPercentual(byte[] pcm, int bytes) {
        if (pcm == null || bytes < 2) return 0;
        double soma = 0; int n = bytes / 2;
        for (int i = 0; i < n; i++) {
            int v = (pcm[2 * i] & 0xFF) | (pcm[2 * i + 1] << 8);
            soma += (double) v * v;
        }
        double rms = Math.sqrt(soma / n) / 32768.0;
        // Fala normal fica perto de 0,1 de RMS; 0,25 já é bem alto.
        return (int) Math.max(0, Math.min(100, rms / 0.25 * 100));
    }

    /**
     * Amplifica trecho quieto antes do reconhecedor (2.0.34): vídeo
     * com som baixo, ou abaixado, chegava fraco demais e o Vosk não
     * entendia nada. Ganho limitado a 8x e sem estourar (clip).
     */
    public static byte[] amplificar(byte[] pcm, int bytes) {
        byte[] saida = new byte[bytes];
        System.arraycopy(pcm, 0, saida, 0, bytes);
        int pico = 0;
        for (int i = 0; i + 1 < bytes; i += 2) {
            int v = Math.abs((pcm[i] & 0xFF) | (pcm[i + 1] << 8));
            if (v > pico) pico = v;
        }
        if (pico < 200 || pico > 12000) return saida; // silêncio ou já alto
        double ganho = Math.min(8.0, 16000.0 / pico);
        for (int i = 0; i + 1 < bytes; i += 2) {
            int v = (pcm[i] & 0xFF) | (pcm[i + 1] << 8);
            int novo = (int) Math.max(-32767, Math.min(32767, v * ganho));
            saida[i] = (byte) (novo & 0xFF);
            saida[i + 1] = (byte) ((novo >> 8) & 0xFF);
        }
        return saida;
    }

    /** Resposta de tradução de verdade, não aviso de cota do serviço. */
    public static boolean traducaoValida(String texto) {
        if (texto == null) return false;
        String t = texto.trim();
        if (t.isEmpty()) return false;
        String maiusculas = t.toUpperCase();
        return !maiusculas.startsWith("MYMEMORY WARNING")
                && !maiusculas.contains("YOU USED ALL AVAILABLE FREE TRANSLATIONS")
                && !maiusculas.startsWith("QUERY LENGTH LIMIT EXCEEDED")
                && !maiusculas.startsWith("INVALID");
    }

    /**
     * Não ficar pedindo o "Permitir" da captura toda hora (2.0.34):
     * pedido automático só de novo depois de 90 s; quando a pessoa
     * liga a dublagem na mão, pede na hora.
     */
    public static boolean devePedirCaptura(long ultimaTentativaMs,
            long agoraMs, boolean pedidoDaPessoa) {
        if (pedidoDaPessoa) return true;
        return ultimaTentativaMs == 0 || agoraMs - ultimaTentativaMs >= 90000;
    }

    /** Modelos gratuitos do reconhecedor (Vosk pequeno, no aparelho). */
    public static final String[][] MODELOS_RECONHECIMENTO = {
            {"en", "Inglês", "vosk-model-small-en-us-0.15", "cerca de 40 MB"},
            {"es", "Espanhol", "vosk-model-small-es-0.42", "cerca de 39 MB"},
            {"fr", "Francês", "vosk-model-small-fr-0.22", "cerca de 41 MB"},
            {"de", "Alemão", "vosk-model-small-de-0.15", "cerca de 45 MB"},
            {"it", "Italiano", "vosk-model-small-it-0.22", "cerca de 48 MB"},
            {"ru", "Russo", "vosk-model-small-ru-0.22", "cerca de 45 MB"},
            {"ja", "Japonês", "vosk-model-small-ja-0.22", "cerca de 48 MB"},
            {"ko", "Coreano", "vosk-model-small-ko-0.22", "cerca de 82 MB"},
            {"cn", "Chinês", "vosk-model-small-cn-0.22", "cerca de 42 MB"},
            {"hi", "Hindi", "vosk-model-small-hi-0.22", "cerca de 42 MB"},
            {"pt", "Português", "vosk-model-small-pt-0.3", "cerca de 32 MB"},
    };

    public static String[] modeloDoIdioma(String idioma) {
        for (String[] m : MODELOS_RECONHECIMENTO)
            if (m[0].equals(idioma)) return m;
        return MODELOS_RECONHECIMENTO[0];
    }

    // ---------- modo automático (2.0.39) ----------
    /** Idiomas que o modo automático baixa sozinho (os mais comuns
     *  nos vídeos do Lucas); qualquer outro já baixado também entra. */
    public static final String[] IDIOMAS_AUTOMATICOS = {"en", "es", "pt"};

    public static String nomeIdioma(String codigo) {
        if (codigo == null) return "automático";
        for (String[] m : MODELOS_RECONHECIMENTO)
            if (m[0].equals(codigo)) return m[1].toLowerCase();
        return codigo;
    }

    /**
     * Pontuação de um reconhecimento para escolher o idioma no modo
     * automático: confiança média das palavras, pesando falas com
     * mais palavras (fala de uma palavra só engana fácil).
     */
    public static double pontuarReconhecimento(String texto,
            double confiancaMedia) {
        if (texto == null || texto.trim().isEmpty()) return 0;
        int palavras = texto.trim().split("\\s+").length;
        double peso = Math.min(1.0, 0.4 + 0.2 * palavras);
        return Math.max(0, Math.min(1, confiancaMedia)) * peso;
    }

    // ---------- download do reconhecedor (2.0.40) ----------
    /** Espera antes de repetir o download: cresce e tem teto. */
    public static long esperaNovaTentativaMs(int tentativa) {
        long[] esperas = {2000, 5000, 10000, 20000, 30000};
        if (tentativa < 1) return esperas[0];
        return esperas[Math.min(tentativa - 1, esperas.length - 1)];
    }

    /** Percentual real do download (bytes do zip, não descompactado). */
    public static int percentualDownload(long baixado, long total) {
        if (total <= 0) return 0;
        long p = baixado * 100 / total;
        return (int) Math.max(0, Math.min(100, p));
    }
}
