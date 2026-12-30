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
}
