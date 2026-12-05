package br.com.sol.cli;

import br.com.sol.cli.Modelos.Excursao;
import br.com.sol.cli.Modelos.Interna;
import br.com.sol.cli.Modelos.Login;
import br.com.sol.cli.Modelos.Orcamento;
import com.fasterxml.jackson.core.type.TypeReference;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Sol Volta ao Mundo · cliente de terminal.
 * Consulta o servidor pela rede, sempre por HTTPS, e mostra as respostas organizadas.
 *
 * <pre>
 * java -jar sol-cli.jar                          menu interativo
 * java -jar sol-cli.jar listar [tipo]
 * java -jar sol-cli.jar ver &lt;código&gt;
 * java -jar sol-cli.jar orcamento &lt;código&gt; &lt;adultos&gt; [crianças] [embarque]
 * opções: --servidor https://...  (ou variável SOL_API)   --sem-cor
 * </pre>
 */
public final class SolCli {

    private static final TypeReference<List<Excursao>> LISTA = new TypeReference<>() {};
    private static final TypeReference<Excursao> UMA = new TypeReference<>() {};
    private static final TypeReference<Orcamento> ORCAMENTO = new TypeReference<>() {};
    private static final TypeReference<Login> LOGIN = new TypeReference<>() {};
    private static final TypeReference<List<Interna>> INTERNAS = new TypeReference<>() {};
    private static final TypeReference<Interna> INTERNA = new TypeReference<>() {};
    private static final List<String> TIPOS = List.of("bate-e-volta", "fim-de-semana", "internacional");

    private final Tela tela;
    private final Api api;
    private final String servidor;

    private SolCli(Tela tela, Api api, String servidor) {
        this.tela = tela;
        this.api = api;
        this.servidor = servidor;
    }

    public static void main(String[] args) {
        System.exit(executar(args));
    }

    static int executar(String[] args) {
        List<String> resto = new ArrayList<>();
        String servidor = System.getenv("SOL_API");
        boolean semCor = false;
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--servidor") && i + 1 < args.length) servidor = args[++i];
            else if (args[i].equals("--sem-cor")) semCor = true;
            else resto.add(args[i]);
        }
        if (servidor == null || servidor.isBlank()) servidor = "https://localhost:7124";
        Tela tela = new Tela(semCor);

        URI base;
        try {
            base = URI.create(servidor.strip());
        } catch (IllegalArgumentException e) {
            tela.erro("Endereço do servidor inválido: " + servidor);
            return 1;
        }
        if (!"https".equalsIgnoreCase(base.getScheme()) || base.getHost() == null) {
            tela.erro("O endereço do servidor precisa começar com https://. Este cliente não envia dados sem criptografia.");
            return 1;
        }

        SolCli cli;
        try {
            cli = new SolCli(tela, new Api(base, tela), base.toString());
        } catch (Exception e) {
            tela.erro("Não foi possível preparar a conexão segura: " + e.getMessage());
            return 1;
        }
        return resto.isEmpty() ? cli.menu() : cli.comando(resto);
    }

    // ---------------------------------------------------------------- comandos diretos

    private int comando(List<String> cmd) {
        try {
            switch (cmd.get(0)) {
                case "listar" -> listar(cmd.size() > 1 ? cmd.get(1) : null, null);
                case "ver" -> {
                    if (cmd.size() < 2) return uso(1);
                    detalhar(cmd.get(1));
                }
                case "orcamento" -> {
                    if (cmd.size() < 3) return uso(1);
                    int adultos = Integer.parseInt(cmd.get(2));
                    int criancas = cmd.size() > 3 ? Integer.parseInt(cmd.get(3)) : 0;
                    String embarque = cmd.size() > 4 ? String.join(" ", cmd.subList(4, cmd.size())) : null;
                    orcar(cmd.get(1), adultos, criancas, embarque);
                }
                case "ajuda", "--help", "-h" -> {
                    return uso(0);
                }
                default -> {
                    return uso(1);
                }
            }
            return 0;
        } catch (NumberFormatException e) {
            tela.erro("Adultos e crianças precisam ser números.");
            return 1;
        } catch (FalhaApi e) {
            e.mostrar(tela);
            return 2;
        }
    }

    private int uso(int codigo) {
        tela.linha("Uso: java -jar sol-cli.jar [listar [tipo] | ver <código> | orcamento <código> <adultos> [crianças] [embarque]]");
        tela.linha("     opções: --servidor https://endereço (ou variável SOL_API)  --sem-cor");
        tela.cinza("Sem comando, abre o menu. Tipos: " + String.join(", ", TIPOS) + ".");
        return codigo;
    }

    // ---------------------------------------------------------------- menu

    private int menu() {
        tela.linha();
        tela.titulo("Sol Volta ao Mundo " + tela.ponto() + " consulta de excursões");
        tela.cinza("Servidor: " + servidor);
        tela.linha();
        try {
            while (true) {
                List<String> opcoes = Tela.lista("Listar excursões", "Ver roteiro de uma excursão", "Simular orçamento",
                        api.temToken() ? "Área da Solange" : "Área da Solange (login)", "Sair");
                int escolha = tela.escolher("O que deseja consultar?", opcoes);
                tela.linha();
                try {
                    switch (escolha) {
                        case 0 -> {
                            int t = tela.escolher("Filtrar por tipo", Tela.lista("todas", "bate-e-volta", "fim-de-semana", "internacional"));
                            String busca = tela.texto("Buscar por nome (Enter para pular):", "");
                            listar(t == 0 ? null : TIPOS.get(t - 1), busca);
                        }
                        case 1 -> detalhar(escolherExcursao(false).id());
                        case 2 -> simularOrcamento();
                        case 3 -> areaDaSolange();
                        default -> {
                            return 0;
                        }
                    }
                } catch (FalhaApi e) {
                    e.mostrar(tela);
                }
                tela.linha();
            }
        } catch (Tela.Saida e) {
            tela.linha();
            return 0;
        }
    }

    // ---------------------------------------------------------------- consultas públicas

    private void listar(String tipo, String busca) throws FalhaApi {
        List<String> qs = new ArrayList<>();
        if (tipo != null) qs.add("tipo=" + url(tipo));
        if (busca != null && !busca.isBlank()) qs.add("busca=" + url(busca.strip()));
        List<Excursao> lista = api.get("/api/excursoes" + (qs.isEmpty() ? "" : "?" + String.join("&", qs)), LISTA);
        if (lista.isEmpty()) {
            tela.linha(tela.ouro("Nenhuma excursão encontrada."));
            return;
        }
        List<String[]> linhas = new ArrayList<>();
        for (Excursao x : lista) {
            String sit = tela.situacao(x.situacao());
            linhas.add(new String[] {x.id(), x.titulo() + (sit == null ? "" : " [" + sit + "]") + "\n" + nn(x.subtitulo()),
                    x.tipo(), nn(x.duracao()) + "\n" + nn(x.epoca()), tela.euros(x.preco())});
        }
        tela.tabela(List.of(Tela.Coluna.de("Código", 12), tela.destaque("Excursão", 38), Tela.Coluna.de("Tipo", 14),
                new Tela.Coluna("Quando", 26, false, s -> s, tela::apagado), tela.direita("Preço")), linhas);
    }

    private void detalhar(String id) throws FalhaApi {
        Excursao x = api.get("/api/excursoes/" + url(id), UMA);
        List<String> linhas = new ArrayList<>();
        if (x.subtitulo() != null) linhas.add(tela.apagado(x.subtitulo()));
        String sit = tela.situacao(x.situacao());
        linhas.add(nn(x.duracao()) + " " + tela.ponto() + " " + nn(x.epoca()) + " " + tela.ponto() + " "
                + tela.euros(x.preco()) + (sit == null ? "" : " " + tela.ponto() + " " + tela.ouro(sit)));
        linhas.add("");
        for (List<String> etapa : x.etapas()) {
            String quando = etapa.isEmpty() ? "" : etapa.get(0);
            String oQue = etapa.size() > 1 ? etapa.get(1) : "";
            List<String> partes = Tela.quebrar(oQue, 60);   // o texto continua alinhado depois do horário
            for (int i = 0; i < partes.size(); i++) {
                linhas.add((i == 0 ? tela.ouro(String.format("%-11s", quando)) : " ".repeat(11)) + " " + partes.get(i));
            }
        }
        if (!x.itens().isEmpty()) {
            linhas.add("");
            linhas.add(tela.negrito("Inclui: ") + String.join(", ", x.itens()));
        }
        if (!x.locais().isEmpty()) linhas.add(tela.negrito("Embarque: ") + String.join(" " + tela.ponto() + " ", x.locais()));
        if (x.nota() != null) {
            linhas.add("");
            linhas.add(tela.apagado(x.nota()));
        }
        tela.quadro(x.titulo(), linhas);
    }

    private void simularOrcamento() throws FalhaApi, Tela.Saida {
        Excursao x = escolherExcursao(true);
        int adultos = tela.inteiro(x.criancaPct() == null ? "Pessoas:" : "Adultos:", 1, 1, 60);
        int criancas = x.criancaPct() == null ? 0
                : tela.inteiro((x.criancaLabel() == null ? "Crianças" : x.criancaLabel()) + ":", 0, 0, 60);
        String embarque = null;
        if (!x.locais().isEmpty()) embarque = x.locais().get(tela.escolher("Local de embarque", x.locais()));
        orcar(x.id(), adultos, criancas, embarque);
    }

    private void orcar(String id, int adultos, int criancas, String embarque) throws FalhaApi {
        Map<String, Object> pedido = new LinkedHashMap<>();
        pedido.put("excursaoId", id);
        pedido.put("adultos", adultos);
        pedido.put("criancas", criancas);
        pedido.put("embarque", embarque);
        Orcamento o = api.post("/api/orcamento", pedido, ORCAMENTO);

        List<String[]> linhas = new ArrayList<>();
        linhas.add(new String[] {"Excursão", o.titulo()});
        linhas.add(new String[] {o.adultos() + " " + tela.vezes() + " adulto", tela.euros(o.precoAdulto().multiply(BigDecimal.valueOf(o.adultos())))});
        if (o.criancas() > 0 && o.precoCrianca() != null) {
            linhas.add(new String[] {o.criancas() + " " + tela.vezes() + " criança", tela.euros(o.precoCrianca().multiply(BigDecimal.valueOf(o.criancas())))});
        }
        if (o.embarque() != null) linhas.add(new String[] {"Embarque", o.embarque()});
        linhas.add(new String[] {"Total", tela.euros(o.total())});
        if (o.sinal() != null) linhas.add(new String[] {"Sinal (" + o.sinalPct() + "%) para reservar", tela.euros(o.sinal())});
        tela.tabela(List.of(Tela.Coluna.de("Orçamento", 30), new Tela.Coluna("Valor", 44, true, s -> s, s -> s)), linhas);
        tela.cinza("Valores calculados pelo servidor. A reserva é confirmada com a Solange pelo WhatsApp.");
    }

    private Excursao escolherExcursao(boolean somenteComPreco) throws FalhaApi, Tela.Saida {
        List<Excursao> lista = api.get("/api/excursoes", LISTA);
        if (somenteComPreco) lista = lista.stream().filter(x -> x.preco() != null && !"esgotada".equals(x.situacao())).toList();
        if (lista.isEmpty()) throw new FalhaApi("Nenhuma excursão disponível.");
        return lista.get(tela.escolher("Escolha a excursão", lista.stream().map(Excursao::titulo).toList()));
    }

    // ---------------------------------------------------------------- área protegida

    private void areaDaSolange() throws FalhaApi, Tela.Saida {
        if (!api.temToken()) {
            String usuario = tela.texto("Usuário:", "solange");
            char[] senha = tela.lerSenha("Senha: ");
            if (senha == null) throw new Tela.Saida();
            try {
                Map<String, Object> pedido = new LinkedHashMap<>();
                pedido.put("usuario", usuario);
                pedido.put("senha", new String(senha));
                Login login = api.post("/api/admin/login", pedido, LOGIN);
                api.token(login.token());
                String hora = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()).format(login.expiraEm());
                tela.ok("Login feito.");
                tela.cinza("Token válido até " + hora + "; fica só na memória deste programa.");
                tela.linha();
            } finally {
                Arrays.fill(senha, '\0');   // apaga a senha da memória
            }
        }

        while (true) {
            int op = tela.escolher("Área da Solange", Tela.lista("Ver dados internos", "Atualizar vagas", "Alterar preço",
                    "Mostrar ou esconder do site", "Sair da conta", "Voltar"));
            tela.linha();
            try {
                switch (op) {
                    case 0 -> verInternos();
                    case 1 -> {
                        Interna x = escolherInterna();
                        int total = tela.inteiro("Vagas totais (0 = não controlar):", x.vagasTotais() == null ? 0 : x.vagasTotais(), 0, 1000);
                        int reservadas = tela.inteiro("Vagas já reservadas:", x.vagasReservadas(), 0, 1000);
                        Map<String, Object> campos = new LinkedHashMap<>();
                        campos.put("vagasTotais", total > 0 ? total : null);
                        campos.put("vagasReservadas", reservadas);
                        editar(x.id(), campos);
                    }
                    case 2 -> {
                        Interna x = escolherInterna();
                        String atual = x.preco() == null ? "sob consulta" : x.preco().toPlainString();
                        String r = tela.texto("Novo preço por adulto em euros (\"-\" = sob consulta):", atual);
                        Map<String, Object> campos = new LinkedHashMap<>();
                        if (r.equals("-") || r.equals("sob consulta")) campos.put("preco", null);
                        else {
                            try {
                                campos.put("preco", new BigDecimal(r.replace(',', '.')));
                            } catch (NumberFormatException e) {
                                tela.erro("Preço inválido.");
                                continue;
                            }
                        }
                        editar(x.id(), campos);
                    }
                    case 3 -> {
                        Interna x = escolherInterna();
                        editar(x.id(), Map.of("ativa", !x.ativa()));
                    }
                    case 4 -> {
                        api.token(null);
                        tela.cinza("Token descartado.");
                        return;
                    }
                    default -> {
                        return;
                    }
                }
            } catch (FalhaApi e) {
                e.mostrar(tela);
                if (e.status() == 401) {   // token expirou ou é inválido: pede login de novo
                    api.token(null);
                    return;
                }
            }
            tela.linha();
        }
    }

    private void verInternos() throws FalhaApi {
        List<Interna> lista = api.get("/api/admin/excursoes", INTERNAS);
        tela.linha(tela.vermelho("Dados internos " + tela.ponto() + " não aparecem no site"));
        List<String[]> linhas = new ArrayList<>();
        for (Interna x : lista) {
            linhas.add(new String[] {x.id(), x.ativa() ? "sim" : "não", tela.euros(x.preco()), tela.euros(x.custoPorPessoa()),
                    x.margemPorPessoa() == null ? "-" : tela.euros(x.margemPorPessoa()),
                    x.vagasTotais() == null ? "-" : x.vagasReservadas() + "/" + x.vagasTotais(),
                    nn(x.fornecedor()), nn(x.observacoesInternas())});
        }
        tela.tabela(List.of(Tela.Coluna.de("Código", 12), Tela.Coluna.de("No site", 7), tela.direita("Preço"), tela.direita("Custo"),
                tela.direita("Margem"), Tela.Coluna.de("Vagas", 7), Tela.Coluna.de("Fornecedor", 22), Tela.Coluna.de("Observações", 30)), linhas);
    }

    private Interna escolherInterna() throws FalhaApi, Tela.Saida {
        List<Interna> lista = api.get("/api/admin/excursoes", INTERNAS);
        return lista.get(tela.escolher("Qual excursão?", lista.stream().map(Interna::titulo).toList()));
    }

    private void editar(String id, Map<String, Object> campos) throws FalhaApi {
        Interna x = api.patch("/api/admin/excursoes/" + url(id), campos, INTERNA);
        String sit = tela.situacao(x.situacao());
        tela.ok("Salvo. " + x.titulo() + ": preço " + tela.euros(x.preco())
                + ", vagas " + (x.vagasTotais() == null ? "-" : x.vagasReservadas() + "/" + x.vagasTotais())
                + ", " + (x.ativa() ? "visível" : "escondida") + (sit == null ? "" : " " + tela.ponto() + " no site: " + sit));
    }

    // ---------------------------------------------------------------- utilidades

    private static String url(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String nn(String s) {
        return s == null ? "" : s;
    }
}
