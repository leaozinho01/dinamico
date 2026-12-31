package br.lucas.navegadordinamico;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Tela simples quando o navegador tropeça: explica em português,
 * garante que os dados continuam guardados e oferece tentar de novo.
 * Nunca fecha calado.
 */
public class ErroActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        int margem = (int) (24 * getResources().getDisplayMetrics().density);
        LinearLayout caixa = new LinearLayout(this);
        caixa.setOrientation(LinearLayout.VERTICAL);
        caixa.setPadding(margem, margem, margem, margem);

        TextView titulo = new TextView(this);
        titulo.setText("Ops, o navegador tropeçou 😕");
        titulo.setTextSize(22);
        caixa.addView(titulo);

        TextView texto = new TextView(this);
        texto.setText("\nAlguma coisa deu errado e o navegador precisou fechar, "
                + "mas suas coisas continuam guardadas neste aparelho: "
                + "favoritos, histórico, configurações e senhas não foram "
                + "apagados.\n\nToque em \"Tentar de novo\" para abrir o "
                + "navegador outra vez. Se acontecer de novo no mesmo lugar, "
                + "toque em \"Copiar o registro do erro\" e mande para a Angel, "
                + "que ela corrige a causa de verdade.");
        texto.setTextSize(16);
        caixa.addView(texto);

        Button tentar = new Button(this);
        tentar.setText("Tentar de novo");
        tentar.setOnClickListener(v -> {
            RegistroErro.apagar(this);
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
            finish();
        });
        caixa.addView(tentar);

        final String resumo = RegistroErro.resumo(this);
        if (resumo != null && !resumo.isEmpty()) {
            Button copiar = new Button(this);
            copiar.setText("Copiar o registro do erro");
            copiar.setOnClickListener(v -> {
                ClipboardManager cm =
                        (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                if (cm != null) {
                    String completo = RegistroErro.completo(this);
                    cm.setPrimaryClip(ClipData.newPlainText("erro",
                            completo != null ? completo : resumo));
                    Toast.makeText(this, "Registro copiado. Cole na conversa com a Angel.",
                            Toast.LENGTH_LONG).show();
                }
            });
            caixa.addView(copiar);

            TextView detalhe = new TextView(this);
            detalhe.setText("\nRegistro técnico (só neste aparelho):\n" + resumo);
            detalhe.setTextSize(12);
            caixa.addView(detalhe);
        }

        ScrollView rolagem = new ScrollView(this);
        rolagem.addView(caixa);
        setContentView(rolagem);
    }
}
