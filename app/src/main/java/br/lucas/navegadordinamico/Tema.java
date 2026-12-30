package br.lucas.navegadordinamico;

/**
 * Temas de cor do Dinâmico. Java puro para testar contraste
 * fora do aparelho com o mesmo código do APK.
 */
public final class Tema {
    public final String id;
    public final String nome;
    public final int corBarra;
    public final int corFundo;
    public final int corChipInativo;
    public final boolean escuro;

    private Tema(String id, String nome, int corBarra, int corFundo,
                 int corChipInativo, boolean escuro) {
        this.id = id;
        this.nome = nome;
        this.corBarra = corBarra;
        this.corFundo = corFundo;
        this.corChipInativo = corChipInativo;
        this.escuro = escuro;
    }

    public static final Tema[] TEMAS = {
            new Tema("azul", "Azul Dinâmico", 0xFF1B4FBC, 0xFFF2F4F8, 0xFF2E63D6, false),
            new Tema("claro", "Claro", 0xFFF7F8FA, 0xFFFFFFFF, 0xFFE2E6EF, false),
            new Tema("areia", "Areia", 0xFFF3E5CF, 0xFFFBF4E6, 0xFFE8D5B5, false),
            new Tema("rosa_claro", "Rosa claro", 0xFFF8DCE8, 0xFFFFF2F7, 0xFFF2C4D8, false),
            new Tema("verde_claro", "Verde claro", 0xFFD8F0DC, 0xFFF0FAF1, 0xFFBCE3C4, false),
            new Tema("ceu_claro", "Céu claro", 0xFFD6EBFB, 0xFFEFF7FE, 0xFFB8D9F5, false),
            new Tema("escuro", "Escuro", 0xFF1E2430, 0xFF12161F, 0xFF2C3547, true),
            new Tema("amoled", "Preto AMOLED", 0xFF000000, 0xFF000000, 0xFF1A1A1A, true),
            new Tema("azul_noite", "Azul-noite", 0xFF0D1B3E, 0xFF081126, 0xFF1B2E5E, true),
            new Tema("roxo_escuro", "Roxo escuro", 0xFF2A1454, 0xFF180A33, 0xFF3E2273, true),
            new Tema("verde_escuro", "Verde escuro", 0xFF0C3325, 0xFF062117, 0xFF155239, true),
            new Tema("vinho", "Vinho", 0xFF4A1020, 0xFF2B0812, 0xFF66182C, true),
            new Tema("grafite", "Grafite", 0xFF2B2B2E, 0xFF17171A, 0xFF3D3D42, true),
            new Tema("marrom_escuro", "Marrom escuro", 0xFF3A2415, 0xFF221408, 0xFF52341E, true),
    };

    public static Tema porId(String id) {
        if (id != null) {
            for (Tema tema : TEMAS) {
                if (tema.id.equals(id)) return tema;
            }
        }
        return TEMAS[0];
    }

    /** Tema montado a partir da cor escolhida pela pessoa. */
    public static Tema personalizado(int cor) {
        boolean escuro = luminancia(cor) < 0.45;
        int fundo = escuro ? escurecer(cor, 0.45f) : clarear(cor, 0.88f);
        int chip = escuro ? clarear(cor, 0.18f) : escurecer(cor, 0.10f);
        return new Tema("personalizada", "Minha cor", cor, fundo, chip, escuro);
    }

    /** Cor do texto com contraste automático sobre um fundo. */
    public static int corTextoSobre(int fundo) {
        return luminancia(fundo) > 0.55 ? 0xFF17233B : 0xFFFFFFFF;
    }

    /** Luminância relativa aproximada (0 = preto, 1 = branco). */
    public static double luminancia(int cor) {
        double r = canalLinear((cor >> 16) & 0xFF);
        double g = canalLinear((cor >> 8) & 0xFF);
        double b = canalLinear(cor & 0xFF);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double canalLinear(int valor) {
        double v = valor / 255.0;
        return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    /** Razão de contraste WCAG entre duas cores (1 a 21). */
    public static double contraste(int corA, int corB) {
        double la = luminancia(corA);
        double lb = luminancia(corB);
        double maior = Math.max(la, lb);
        double menor = Math.min(la, lb);
        return (maior + 0.05) / (menor + 0.05);
    }

    public static int escurecer(int cor, float fator) {
        int r = (int) (((cor >> 16) & 0xFF) * (1 - fator));
        int g = (int) (((cor >> 8) & 0xFF) * (1 - fator));
        int b = (int) ((cor & 0xFF) * (1 - fator));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    public static int clarear(int cor, float fator) {
        int r = (int) (((cor >> 16) & 0xFF) + (255 - ((cor >> 16) & 0xFF)) * fator);
        int g = (int) (((cor >> 8) & 0xFF) + (255 - ((cor >> 8) & 0xFF)) * fator);
        int b = (int) ((cor & 0xFF) + (255 - (cor & 0xFF)) * fator);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    public static String corParaCss(int cor) {
        return String.format("#%06X", cor & 0xFFFFFF);
    }
}
