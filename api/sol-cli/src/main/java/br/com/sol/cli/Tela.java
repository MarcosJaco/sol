package br.com.sol.cli;

import java.io.BufferedReader;
import java.io.Console;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Tudo o que aparece no terminal: cores, tabelas, quadros, valores em euros e perguntas.
 * Se o terminal não suporta cores ou caracteres especiais (€, molduras), usa a versão simples.
 */
final class Tela {

    private static final Pattern ANSI = Pattern.compile("\u001B\\[[0-9;]*m");
    private static final String FIM = "\u001B[0m";

    private final PrintStream out = System.out;
    private final Console console = System.console();
    private final BufferedReader entrada;
    private final boolean cor;
    private final boolean unicode;
    private final String euro;

    Tela(boolean semCor) {
        Charset cs = Charset.forName(System.getProperty("stdout.encoding", Charset.defaultCharset().name()), Charset.defaultCharset());
        CharsetEncoder enc = cs.newEncoder();
        this.unicode = enc.canEncode("╭╮╰╯─│┬┴┼├┤→←✖✔·×");
        this.euro = cs.newEncoder().canEncode('€') ? "€" : "EUR";
        this.cor = !semCor && console != null && System.getenv("NO_COLOR") == null && terminalComCor();
        this.entrada = new BufferedReader(new InputStreamReader(System.in, cs));
    }

    /** No Windows, só o Windows Terminal e o terminal do VS Code entendem cores ANSI com certeza. */
    private static boolean terminalComCor() {
        if ("dumb".equals(System.getenv("TERM"))) return false;
        if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows")) return true;
        return System.getenv("WT_SESSION") != null || System.getenv("TERM_PROGRAM") != null || System.getenv("ANSICON") != null;
    }

    // ---------------------------------------------------------------- estilos

    String ouro(String s) { return estilo("38;5;220", s); }
    String negrito(String s) { return estilo("1", s); }
    String apagado(String s) { return estilo("90", s); }
    String verde(String s) { return estilo("32", s); }
    String vermelho(String s) { return estilo("31", s); }

    private String estilo(String codigo, String s) {
        return cor && s != null && !s.isEmpty() ? "\u001B[" + codigo + "m" + s + FIM : (s == null ? "" : s);
    }

    String seta() { return unicode ? "→" : "->"; }
    String volta() { return unicode ? "←" : "<-"; }
    String ponto() { return unicode ? "·" : "-"; }
    String vezes() { return unicode ? "×" : "x"; }

    // ---------------------------------------------------------------- saída

    void linha(String s) { out.println(s); }
    void linha() { out.println(); }
    void cinza(String s) { out.println(apagado(s)); }
    void erro(String s) { out.println(vermelho((unicode ? "✖ " : "x ") + s)); }
    void ok(String s) { out.println(verde((unicode ? "✔ " : "ok ") + s)); }

    void titulo(String s) {
        String barra = (unicode ? "─" : "-").repeat(Math.max(4, 64 - visivel(s)));
        out.println(ouro(negrito(s) + " " + barra));
    }

    // ---------------------------------------------------------------- valores

    String euros(BigDecimal v) {
        if (v == null) return "sob consulta";
        NumberFormat f = NumberFormat.getNumberInstance(Locale.forLanguageTag("pt-PT"));
        boolean temCentavos = v.stripTrailingZeros().scale() > 0;
        f.setMinimumFractionDigits(temCentavos ? 2 : 0);
        f.setMaximumFractionDigits(2);
        String n = f.format(v);
        if (!unicode) n = n.replace(' ', ' ').replace(' ', ' ');
        return n + " " + euro;
    }

    String situacao(String s) {
        if ("ultimos-lugares".equals(s)) return "Últimos lugares";
        if ("esgotada".equals(s)) return "Esgotada";
        return null;
    }

    // ---------------------------------------------------------------- perguntas

    /** Lê uma linha. Devolve null se a entrada acabou (Ctrl+Z / Ctrl+D). */
    String ler(String pergunta) {
        try {
            if (console != null) return console.readLine("%s", pergunta);
            out.print(pergunta);
            out.flush();
            return entrada.readLine();
        } catch (IOException e) {
            return null;
        }
    }

    char[] lerSenha(String pergunta) {
        if (console != null) return console.readPassword("%s", pergunta);
        String s = ler(pergunta + "(atenção: o texto aparece na tela) ");
        return s == null ? null : s.toCharArray();
    }

    String texto(String pergunta, String padrao) throws Saida {
        String r = ler(pergunta + (padrao == null || padrao.isEmpty() ? "" : apagado(" [" + padrao + "]")) + " ");
        if (r == null) throw new Saida();
        r = r.strip();
        return r.isEmpty() && padrao != null ? padrao : r;
    }

    int inteiro(String pergunta, int padrao, int minimo, int maximo) throws Saida {
        while (true) {
            String r = texto(pergunta, Integer.toString(padrao));
            try {
                int n = Integer.parseInt(r);
                if (n >= minimo && n <= maximo) return n;
            } catch (NumberFormatException e) {
                // pergunta de novo
            }
            erro("Digite um número de " + minimo + " a " + maximo + ".");
        }
    }

    /** Lista numerada; devolve o índice escolhido. */
    int escolher(String pergunta, List<String> opcoes) throws Saida {
        out.println(ouro(pergunta));
        for (int i = 0; i < opcoes.size(); i++) {
            out.printf("  %s %s%n", ouro(String.format("%2d", i + 1)), opcoes.get(i));
        }
        while (true) {
            String r = ler(apagado("  número: "));
            if (r == null) throw new Saida();
            try {
                int n = Integer.parseInt(r.strip());
                if (n >= 1 && n <= opcoes.size()) return n - 1;
            } catch (NumberFormatException e) {
                // pergunta de novo
            }
            erro("Escolha um número de 1 a " + opcoes.size() + ".");
        }
    }

    /** A pessoa fechou a entrada (Ctrl+Z / Ctrl+D): o programa termina. */
    static final class Saida extends Exception {
        Saida() {
            super(null, null, false, false);
        }
    }

    // ---------------------------------------------------------------- tabelas e quadros

    record Coluna(String nome, int larguraMaxima, boolean direita, Function<String, String> estiloPrimeira,
                  Function<String, String> estiloResto) {
        static Coluna de(String nome, int larguraMaxima) {
            return new Coluna(nome, larguraMaxima, false, s -> s, s -> s);
        }
    }

    Coluna direita(String nome) {
        return new Coluna(nome, 16, true, s -> s, s -> s);
    }

    Coluna destaque(String nome, int larguraMaxima) {
        return new Coluna(nome, larguraMaxima, false, this::negrito, this::apagado);
    }

    /** Desenha uma tabela com moldura. Células com "\n" viram várias linhas; texto longo quebra na largura máxima. */
    void tabela(List<Coluna> colunas, List<String[]> linhas) {
        int n = colunas.size();
        List<List<List<String>>> celulas = new ArrayList<>();
        int[] largura = new int[n];
        for (int c = 0; c < n; c++) largura[c] = visivel(colunas.get(c).nome());
        for (String[] l : linhas) {
            List<List<String>> linha = new ArrayList<>();
            for (int c = 0; c < n; c++) {
                List<String> partes = quebrar(l[c] == null ? "" : l[c], colunas.get(c).larguraMaxima());
                for (String p : partes) largura[c] = Math.max(largura[c], visivel(p));
                linha.add(partes);
            }
            celulas.add(linha);
        }
        String h = unicode ? "─" : "-", v = unicode ? "│" : "|";
        out.println(apagado(borda(largura, unicode ? "╭" : "+", unicode ? "┬" : "+", unicode ? "╮" : "+", h)));
        StringBuilder cab = new StringBuilder(apagado(v));
        for (int c = 0; c < n; c++) cab.append(' ').append(negrito(alinhar(colunas.get(c).nome(), largura[c], colunas.get(c).direita()))).append(' ').append(apagado(v));
        out.println(cab);
        out.println(apagado(borda(largura, unicode ? "├" : "+", unicode ? "┼" : "+", unicode ? "┤" : "+", h)));
        for (List<List<String>> linha : celulas) {
            int altura = linha.stream().mapToInt(List::size).max().orElse(1);
            for (int i = 0; i < altura; i++) {
                StringBuilder sb = new StringBuilder(apagado(v));
                for (int c = 0; c < n; c++) {
                    List<String> partes = linha.get(c);
                    String t = i < partes.size() ? partes.get(i) : "";
                    Coluna col = colunas.get(c);
                    String alinhado = alinhar(t, largura[c], col.direita());
                    sb.append(' ').append(t.isEmpty() ? alinhado : (i == 0 ? col.estiloPrimeira() : col.estiloResto()).apply(alinhado))
                      .append(' ').append(apagado(v));
                }
                out.println(sb);
            }
        }
        out.println(apagado(borda(largura, unicode ? "╰" : "+", unicode ? "┴" : "+", unicode ? "╯" : "+", h)));
    }

    /** Quadro com título e linhas de texto (quebradas em 72 colunas). */
    void quadro(String titulo, List<String> linhas) {
        int largura = 72;
        String h = unicode ? "─" : "-", v = unicode ? "│" : "|";
        String topo = (unicode ? "╭─ " : "+- ") + titulo + " ";
        out.println(ouro(topo + h.repeat(Math.max(0, largura + 4 - visivel(topo) - 1)) + (unicode ? "╮" : "+")));
        for (String l : linhas) {
            for (String parte : quebrarComEstilo(l, largura)) {
                out.println(ouro(v) + " " + parte + " ".repeat(Math.max(0, largura - visivel(parte))) + " " + ouro(v));
            }
        }
        out.println(ouro((unicode ? "╰" : "+") + h.repeat(largura + 2) + (unicode ? "╯" : "+")));
    }

    private static String borda(int[] largura, String esq, String meio, String dir, String h) {
        StringBuilder sb = new StringBuilder(esq);
        for (int c = 0; c < largura.length; c++) {
            sb.append(h.repeat(largura[c] + 2)).append(c < largura.length - 1 ? meio : dir);
        }
        return sb.toString();
    }

    private static String alinhar(String s, int largura, boolean direita) {
        String espacos = " ".repeat(Math.max(0, largura - visivel(s)));
        return direita ? espacos + s : s + espacos;
    }

    static int visivel(String s) {
        return ANSI.matcher(s).replaceAll("").codePointCount(0, ANSI.matcher(s).replaceAll("").length());
    }

    /** Quebra texto simples (sem cores) por palavras. */
    static List<String> quebrar(String texto, int largura) {
        List<String> partes = new ArrayList<>();
        for (String paragrafo : texto.split("\n", -1)) {
            StringBuilder atual = new StringBuilder();
            for (String palavra : paragrafo.split(" ")) {
                while (palavra.length() > largura) {   // palavra maior que a coluna: corta
                    if (!atual.isEmpty()) { partes.add(atual.toString()); atual.setLength(0); }
                    partes.add(palavra.substring(0, largura));
                    palavra = palavra.substring(largura);
                }
                if (!atual.isEmpty() && atual.length() + 1 + palavra.length() > largura) {
                    partes.add(atual.toString());
                    atual.setLength(0);
                }
                if (!atual.isEmpty()) atual.append(' ');
                atual.append(palavra);
            }
            partes.add(atual.toString());
        }
        return partes;
    }

    /** Quebra uma linha que pode ter cor no começo inteiro (o estilo é reaplicado em cada pedaço). */
    private List<String> quebrarComEstilo(String linha, int largura) {
        String limpo = ANSI.matcher(linha).replaceAll("");
        if (limpo.length() <= largura) return List.of(linha);
        String prefixo = linha.startsWith("\u001B[") ? linha.substring(0, linha.indexOf('m') + 1) : "";
        return quebrar(limpo, largura).stream().map(p -> prefixo.isEmpty() ? p : prefixo + p + FIM).toList();
    }

    static List<String> lista(String... itens) {
        return new ArrayList<>(Arrays.asList(itens));
    }
}
