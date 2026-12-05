// Sol Volta ao Mundo · cliente de terminal
// Consulta o servidor (Sol.Api) pela rede, sempre por HTTPS, e mostra as respostas organizadas.
using System.Diagnostics;
using System.Net;
using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Net.Security;
using System.Security.Authentication;
using System.Text.Json;
using Spectre.Console;

Console.OutputEncoding = System.Text.Encoding.UTF8;

var servidor = args.SkipWhile(a => a != "--servidor").Skip(1).FirstOrDefault()
    ?? Environment.GetEnvironmentVariable("SOL_API")
    ?? "https://localhost:7124";

if (!servidor.StartsWith("https://", StringComparison.OrdinalIgnoreCase))
{
    AnsiConsole.MarkupLine("[red]O endereço do servidor precisa começar com https://. Este cliente não envia dados sem criptografia.[/]");
    return 1;
}

var api = new Api(servidor);

// Comandos diretos (sem menu), úteis para scripts e para a demonstração:
//   listar [tipo] · ver <código> · orcamento <código> <adultos> [crianças] [embarque]
var cmd = args.Where((a, i) => a != "--servidor" && (i == 0 || args[i - 1] != "--servidor")).ToArray();
if (cmd.Length > 0)
{
    try
    {
        switch (cmd[0])
        {
            case "listar": await Listar(cmd.ElementAtOrDefault(1), null); return 0;
            case "ver" when cmd.Length >= 2: await Detalhar(cmd[1]); return 0;
            case "orcamento" when cmd.Length >= 3 && int.TryParse(cmd[2], out var ad):
                await Orcar(cmd[1], ad, int.TryParse(cmd.ElementAtOrDefault(3), out var cr) ? cr : 0, cmd.ElementAtOrDefault(4)); return 0;
            default:
                AnsiConsole.MarkupLine("Uso: sol [[listar [[tipo]] | ver <código> | orcamento <código> <adultos> [[crianças]] [[embarque]]]] [[--servidor https://...]]");
                AnsiConsole.MarkupLine("[grey]Sem argumentos abre o menu interativo.[/]");
                return 1;
        }
    }
    catch (FalhaApi e) { e.Mostrar(); return 2; }
}

AnsiConsole.Write(new FigletText("Sol").Color(Color.Gold1));
AnsiConsole.Write(new Rule("[bold]Sol Volta ao Mundo[/] · consulta de excursões").LeftJustified().RuleStyle("grey"));
AnsiConsole.MarkupLine($"[grey]Servidor:[/] {Markup.Escape(servidor)}\n");

string? token = null;

while (true)
{
    var opcoes = new List<string> { "Listar excursões", "Ver roteiro de uma excursão", "Simular orçamento" };
    opcoes.Add(token is null ? "Área da Solange (login)" : "Área da Solange");
    opcoes.Add("Sair");

    var escolha = AnsiConsole.Prompt(new SelectionPrompt<string>().Title("[gold1]O que deseja consultar?[/]").AddChoices(opcoes));
    AnsiConsole.WriteLine();
    try
    {
        switch (escolha)
        {
            case "Listar excursões":
            {
                var tipo = AnsiConsole.Prompt(new SelectionPrompt<string>().Title("Filtrar por tipo")
                    .AddChoices("todas", "bate-e-volta", "fim-de-semana", "internacional"));
                var busca = AnsiConsole.Prompt(new TextPrompt<string>("Buscar por nome [grey](Enter para pular)[/]:").AllowEmpty());
                await Listar(tipo == "todas" ? null : tipo, busca);
                break;
            }
            case "Ver roteiro de uma excursão": await Detalhar((await EscolherExcursao()).Id); break;
            case "Simular orçamento":
            {
                var x = await EscolherExcursao(somenteComPreco: true);
                var adultos = AnsiConsole.Prompt(new TextPrompt<int>(x.CriancaPct is null ? "Pessoas:" : "Adultos:").DefaultValue(1));
                var criancas = x.CriancaPct is null ? 0 : AnsiConsole.Prompt(new TextPrompt<int>($"{E(x.CriancaLabel ?? "Crianças")}:").DefaultValue(0));
                var embarque = x.Embarques.Count > 0
                    ? AnsiConsole.Prompt(new SelectionPrompt<string>().Title("Local de embarque").UseConverter(Markup.Escape).AddChoices(x.Embarques))
                    : null;
                await Orcar(x.Id, adultos, criancas, embarque);
                break;
            }
            case "Sair": return 0;
            default: token = await AreaSolange(token); break;
        }
    }
    catch (FalhaApi e) { e.Mostrar(); }
    AnsiConsole.WriteLine();
}

// ---------------------------------------------------------------- consultas públicas

async Task Listar(string? tipo, string? busca)
{
    var qs = new List<string>();
    if (tipo is not null) qs.Add("tipo=" + Uri.EscapeDataString(tipo));
    if (!string.IsNullOrWhiteSpace(busca)) qs.Add("busca=" + Uri.EscapeDataString(busca));
    var lista = await api.Get<List<Excursao>>("/api/excursoes" + (qs.Count > 0 ? "?" + string.Join("&", qs) : ""));

    if (lista.Count == 0) { AnsiConsole.MarkupLine("[yellow]Nenhuma excursão encontrada.[/]"); return; }
    var t = new Table().Border(TableBorder.Rounded).BorderColor(Color.Grey)
        .AddColumn("Código").AddColumn("Excursão").AddColumn("Tipo").AddColumn("Duração").AddColumn("Época").AddColumn(new TableColumn("Preço").RightAligned());
    foreach (var x in lista)
        t.AddRow(x.Id, $"[bold]{E(x.Titulo)}[/]{Situacao(x)}\n[grey]{E(x.Subtitulo)}[/]", x.Tipo, E(x.Duracao), E(x.Epoca), Preco(x.Preco));
    AnsiConsole.Write(t);
}

async Task Detalhar(string id)
{
    var x = await api.Get<Excursao>($"/api/excursoes/{Uri.EscapeDataString(id)}");
    var roteiro = new Table().Border(TableBorder.None).HideHeaders().AddColumn("").AddColumn("");
    foreach (var r in x.Roteiro) roteiro.AddRow($"[gold1]{E(r[0])}[/]", E(r[1]));

    var corpo = new Rows(
        new Markup($"[grey]{E(x.Subtitulo)}[/]\n{E(x.Duracao)} · {E(x.Epoca)} · {Preco(x.Preco)}{Situacao(x)}\n"),
        roteiro,
        new Markup(x.Inclui.Count > 0 ? $"\n[bold]Inclui:[/] {E(string.Join(", ", x.Inclui))}" : ""),
        new Markup(x.Embarques.Count > 0 ? $"[bold]Embarque:[/] {E(string.Join(" · ", x.Embarques))}" : ""),
        new Markup(x.Nota is null ? "" : $"\n[italic]{E(x.Nota)}[/]"));
    AnsiConsole.Write(new Panel(corpo).Header($" {E(x.Titulo)} ").BorderColor(Color.Gold1).Padding(2, 1));
}

async Task Orcar(string id, int adultos, int criancas, string? embarque)
{
    var o = await api.Post<Orcamento>("/api/orcamento", new { excursaoId = id, adultos, criancas, embarque });

    var t = new Table().Border(TableBorder.Rounded).BorderColor(Color.Gold1).HideHeaders().AddColumn("").AddColumn(new TableColumn("").RightAligned());
    t.AddRow("Excursão", E(o.Titulo));
    t.AddRow($"{o.Adultos} × adulto", Euro(o.PrecoAdulto * o.Adultos));
    if (o.Criancas > 0 && o.PrecoCrianca is decimal pc) t.AddRow($"{o.Criancas} × criança", Euro(pc * o.Criancas));
    if (o.Embarque is not null) t.AddRow("Embarque", E(o.Embarque));
    t.AddRow("[bold]Total[/]", $"[bold gold1]{Euro(o.Total)}[/]");
    if (o.Sinal is decimal s) t.AddRow($"Sinal ({o.SinalPct}%) para reservar", Euro(s));
    AnsiConsole.Write(t);
    AnsiConsole.MarkupLine("[grey]Valores calculados pelo servidor. A reserva é confirmada com a Solange pelo WhatsApp.[/]");
}

async Task<Excursao> EscolherExcursao(bool somenteComPreco = false)
{
    var lista = await api.Get<List<Excursao>>("/api/excursoes");
    if (somenteComPreco) lista = lista.Where(x => x.Preco is not null && x.Situacao != "esgotada").ToList();
    if (lista.Count == 0) throw new FalhaApi("Nenhuma excursão disponível.");
    var nome = AnsiConsole.Prompt(new SelectionPrompt<string>().Title("Escolha a excursão").UseConverter(Markup.Escape).AddChoices(lista.Select(x => x.Titulo)));
    return lista.First(x => x.Titulo == nome);
}

// ---------------------------------------------------------------- área protegida

async Task<string?> AreaSolange(string? tk)
{
    if (tk is null)
    {
        var usuario = AnsiConsole.Prompt(new TextPrompt<string>("Usuário:").DefaultValue("solange"));
        var senha = AnsiConsole.Prompt(new TextPrompt<string>("Senha:").Secret());
        var login = await api.Post<Login>("/api/admin/login", new { usuario, senha });
        tk = login.Token;
        AnsiConsole.MarkupLine($"[green]Login feito.[/] [grey]Token válido até {login.ExpiraEm.ToLocalTime():HH:mm}; fica só na memória deste programa.[/]\n");
    }
    api.Token = tk;

    while (true)
    {
        var op = AnsiConsole.Prompt(new SelectionPrompt<string>().Title("[gold1]Área da Solange[/]")
            .AddChoices("Ver dados internos", "Atualizar vagas", "Alterar preço", "Mostrar ou esconder do site", "Sair da conta", "Voltar"));
        AnsiConsole.WriteLine();
        try
        {
            switch (op)
            {
                case "Ver dados internos": await VerInternos(); break;
                case "Atualizar vagas":
                {
                    var x = await EscolherInterna();
                    var total = AnsiConsole.Prompt(new TextPrompt<int>("Vagas totais [grey](0 = não controlar)[/]:").DefaultValue(x.VagasTotais ?? 0));
                    var reservadas = AnsiConsole.Prompt(new TextPrompt<int>("Vagas já reservadas:").DefaultValue(x.VagasReservadas));
                    await Editar(x.Id, new { vagasTotais = total > 0 ? total : (int?)null, vagasReservadas = reservadas });
                    break;
                }
                case "Alterar preço":
                {
                    var x = await EscolherInterna();
                    var preco = AnsiConsole.Prompt(new TextPrompt<decimal>("Novo preço por adulto (€):").DefaultValue(x.Preco ?? 0));
                    await Editar(x.Id, new { preco });
                    break;
                }
                case "Mostrar ou esconder do site":
                {
                    var x = await EscolherInterna();
                    await Editar(x.Id, new { ativa = !x.Ativa });
                    break;
                }
                case "Sair da conta": api.Token = null; AnsiConsole.MarkupLine("[grey]Token descartado.[/]"); return null;
                default: api.Token = null; return tk;
            }
        }
        catch (FalhaApi e) when (e.Status == HttpStatusCode.Unauthorized)
        {
            e.Mostrar();
            api.Token = null;
            return null;   // token expirou ou é inválido: pede login de novo
        }
        catch (FalhaApi e) { e.Mostrar(); }
        AnsiConsole.WriteLine();
    }
}

async Task VerInternos()
{
    var lista = await api.Get<List<Interna>>("/api/admin/excursoes");
    var t = new Table().Border(TableBorder.Rounded).BorderColor(Color.Red3)
        .Title("[red3]Dados internos · não aparecem no site[/]")
        .AddColumn("Código").AddColumn("No site").AddColumn(new TableColumn("Preço").RightAligned()).AddColumn(new TableColumn("Custo").RightAligned())
        .AddColumn(new TableColumn("Margem").RightAligned()).AddColumn("Vagas").AddColumn("Fornecedor").AddColumn("Observações");
    foreach (var x in lista)
        t.AddRow(x.Id, x.Ativa ? "[green]sim[/]" : "[grey]não[/]", Preco(x.Preco), Preco(x.CustoPorPessoa), Preco(x.MargemPorPessoa),
            x.VagasTotais is int v ? $"{x.VagasReservadas}/{v}" : "[grey]—[/]", E(x.Fornecedor), E(x.ObservacoesInternas));
    AnsiConsole.Write(t);
}

async Task<Interna> EscolherInterna()
{
    var lista = await api.Get<List<Interna>>("/api/admin/excursoes");
    var nome = AnsiConsole.Prompt(new SelectionPrompt<string>().Title("Qual excursão?").UseConverter(Markup.Escape).AddChoices(lista.Select(x => x.Titulo)));
    return lista.First(x => x.Titulo == nome);
}

async Task Editar(string id, object campos)
{
    var x = await api.Patch<Interna>($"/api/admin/excursoes/{Uri.EscapeDataString(id)}", campos);
    var sit = x.Situacao switch { "ultimos-lugares" => " · no site: [gold1]Últimos lugares[/]", "esgotada" => " · no site: [red]Esgotada[/]", _ => "" };
    AnsiConsole.MarkupLine($"[green]Salvo.[/] {E(x.Titulo)}: preço {Preco(x.Preco)}, vagas {(x.VagasTotais is int v ? $"{x.VagasReservadas}/{v}" : "—")}, {(x.Ativa ? "visível" : "escondida")}{sit}");
}

// ---------------------------------------------------------------- formatação

static string E(string? s) => Markup.Escape(s ?? "");
static string Euro(decimal v) => v.ToString(v % 1 == 0 ? "#,0 €" : "#,0.00 €", new System.Globalization.CultureInfo("pt-PT"));
static string Preco(decimal? v) => v is decimal d ? Euro(d) : "[grey]sob consulta[/]";
static string Situacao(Excursao x) => x.Situacao switch
{
    "ultimos-lugares" => " [black on gold1] Últimos lugares [/]",
    "esgotada" => " [white on red] Esgotada [/]",
    _ => "",
};

// ---------------------------------------------------------------- comunicação com o servidor

/// <summary>
/// Cliente HTTP do servidor. Valida o certificado TLS (nunca aceita certificado inválido)
/// e mostra, a cada requisição, o método, a rota, o status, o tempo e a versão do TLS negociada.
/// </summary>
class Api
{
    readonly HttpClient _http;
    string _tls = "";
    string _cert = "";
    bool _certMostrado;
    public string? Token { get; set; }

    public Api(string baseUrl)
    {
        var handler = new SocketsHttpHandler
        {
            SslOptions = new SslClientAuthenticationOptions
            {
                // Só aceita a conexão se o certificado for válido e confiável. Nada de "ignorar erros de certificado".
                RemoteCertificateValidationCallback = (_, cert, _, erros) =>
                {
                    if (cert is not null) _cert = $"{cert.Subject}, válido até {DateTime.Parse(cert.GetExpirationDateString()):dd/MM/yyyy}";
                    return erros == SslPolicyErrors.None;
                },
            },
            // Depois do handshake, guarda a versão do TLS e a cifra negociadas para exibir.
            PlaintextStreamFilter = (ctx, _) =>
            {
                if (ctx.PlaintextStream is SslStream ssl) _tls = $"{Nome(ssl.SslProtocol)} · {ssl.NegotiatedCipherSuite}";
                return ValueTask.FromResult(ctx.PlaintextStream);
            },
        };
        _http = new HttpClient(handler) { BaseAddress = new Uri(baseUrl), Timeout = TimeSpan.FromSeconds(15) };
        _http.DefaultRequestHeaders.Accept.Add(new MediaTypeWithQualityHeaderValue("application/json"));
        _http.DefaultRequestHeaders.UserAgent.ParseAdd("SolCli/1.0");
    }

    static string Nome(SslProtocols p) => p switch { SslProtocols.Tls13 => "TLS 1.3", SslProtocols.Tls12 => "TLS 1.2", _ => p.ToString() };

    public Task<T> Get<T>(string rota) => Enviar<T>(new HttpRequestMessage(HttpMethod.Get, rota));
    public Task<T> Post<T>(string rota, object corpo) => Enviar<T>(new HttpRequestMessage(HttpMethod.Post, rota) { Content = JsonContent.Create(corpo) });
    public Task<T> Patch<T>(string rota, object corpo) => Enviar<T>(new HttpRequestMessage(HttpMethod.Patch, rota) { Content = JsonContent.Create(corpo) });

    async Task<T> Enviar<T>(HttpRequestMessage req)
    {
        if (Token is not null) req.Headers.Authorization = new AuthenticationHeaderValue("Bearer", Token);
        var relogio = Stopwatch.StartNew();
        HttpResponseMessage resp;
        try
        {
            resp = await AnsiConsole.Status().StartAsync("Consultando o servidor...", _ => _http.SendAsync(req));
        }
        catch (HttpRequestException e) when (e.InnerException is AuthenticationException)
        {
            throw new FalhaApi("Conexão recusada: o certificado do servidor não é confiável.",
                $"Certificado recebido: {_cert}\nEm ambiente local, confie no certificado de desenvolvimento com: dotnet dev-certs https --trust");
        }
        catch (HttpRequestException e)
        {
            throw new FalhaApi("Não foi possível falar com o servidor.", $"{e.Message}\nConfira se a API está rodando (dotnet run --project api/Sol.Api).");
        }
        catch (TaskCanceledException) { throw new FalhaApi("O servidor demorou demais para responder."); }

        var cor = resp.IsSuccessStatusCode ? "green" : "red";
        AnsiConsole.MarkupLine($"[grey]→ {req.Method} {Markup.Escape(req.RequestUri!.PathAndQuery)}  ← [{cor}]{(int)resp.StatusCode} {resp.ReasonPhrase}[/] · {relogio.ElapsedMilliseconds} ms · {Markup.Escape(_tls)}[/]");
        if (!_certMostrado && _cert != "") { AnsiConsole.MarkupLine($"[grey]  certificado verificado: {Markup.Escape(_cert)}[/]"); _certMostrado = true; }

        if (!resp.IsSuccessStatusCode)
        {
            Problema? problema = null;
            try { problema = await resp.Content.ReadFromJsonAsync<Problema>(); }
            catch (Exception e) when (e is JsonException or NotSupportedException) { }   // resposta de erro sem JSON
            var detalhes = problema?.Errors is null ? null : string.Join("\n", problema.Errors.SelectMany(kv => kv.Value));
            throw new FalhaApi(problema?.Title ?? resp.ReasonPhrase ?? "Erro", detalhes, resp.StatusCode);
        }
        return (await resp.Content.ReadFromJsonAsync<T>())!;
    }
}

class FalhaApi(string titulo, string? detalhes = null, HttpStatusCode? status = null) : Exception(titulo)
{
    public HttpStatusCode? Status { get; } = status;
    public void Mostrar()
    {
        AnsiConsole.MarkupLine($"[red]✖ {Markup.Escape(Message)}[/]");
        if (detalhes is not null) AnsiConsole.MarkupLine($"[grey]{Markup.Escape(detalhes)}[/]");
    }
}

// Modelos das respostas (JSON em camelCase, lido sem diferenciar maiúsculas)
record Excursao(string Id, string Tipo, string Titulo, string? Subtitulo, string? Epoca, string? Duracao, decimal? Preco,
    int? CriancaPct, string? CriancaLabel, int? SinalPct, List<string[]> Roteiro, List<string> Inclui, List<string> Embarques,
    string? Nota, string? Situacao);
record Orcamento(string ExcursaoId, string Titulo, int Adultos, int Criancas, string? Embarque, decimal PrecoAdulto,
    decimal? PrecoCrianca, decimal Total, int? SinalPct, decimal? Sinal);
record Login(string Token, DateTime ExpiraEm, string? Usuario);
record Interna(string Id, string Titulo, string Tipo, bool Ativa, decimal? Preco, decimal? CustoPorPessoa, decimal? MargemPorPessoa,
    string? Fornecedor, string? ContatoFornecedor, int? VagasTotais, int VagasReservadas, string? Situacao, string? ObservacoesInternas);
record Problema(string? Title, int? Status, Dictionary<string, string[]>? Errors);
