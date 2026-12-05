using System.Text.RegularExpressions;
using Microsoft.EntityFrameworkCore;
using Sol.Api.Data;
using Sol.Api.Dtos;

namespace Sol.Api.Endpoints;

/// <summary>Consultas abertas ao público: listar, ver detalhes e simular orçamento.</summary>
public static partial class PublicoEndpoints
{
    public static readonly string[] Tipos = ["bate-e-volta", "fim-de-semana", "internacional"];

    [GeneratedRegex("^[a-z0-9-]{1,40}$")]
    public static partial Regex IdValido();

    public static void MapPublico(this WebApplication app)
    {
        var api = app.MapGroup("/api").WithTags("Consulta pública");

        // GET /api/excursoes?tipo=internacional&busca=madrid
        api.MapGet("/excursoes", async (string? tipo, string? busca, SolDbContext db) =>
        {
            var erros = new Dictionary<string, string[]>();
            if (tipo is not null && !Tipos.Contains(tipo))
                erros["tipo"] = [$"Use um destes valores: {string.Join(", ", Tipos)}."];
            if (busca is { Length: > 60 })
                erros["busca"] = ["A busca aceita no máximo 60 caracteres."];
            if (erros.Count > 0) return Results.ValidationProblem(erros);

            var q = db.Excursoes.AsNoTracking().Include(x => x.Roteiro).Where(x => x.Ativa);
            if (tipo is not null) q = q.Where(x => x.Tipo == tipo);
            if (!string.IsNullOrWhiteSpace(busca))
            {
                // EF Core gera SQL parametrizado: o texto digitado nunca vira comando SQL.
                // Os curingas do LIKE (% e _) digitados pela pessoa são tratados como texto comum.
                var termo = "%" + busca.Trim().Replace(@"\", @"\\").Replace("%", @"\%").Replace("_", @"\_") + "%";
                q = q.Where(x => EF.Functions.ILike(x.Titulo, termo, @"\") || EF.Functions.ILike(x.Subtitulo ?? "", termo, @"\"));
            }
            var lista = await q.OrderBy(x => x.Ordem).ToListAsync();
            return Results.Ok(lista.Select(ExcursaoPublica.De));
        });

        // GET /api/excursoes/warner
        api.MapGet("/excursoes/{id}", async (string id, SolDbContext db) =>
        {
            if (!IdValido().IsMatch(id))
                return Results.ValidationProblem(new Dictionary<string, string[]> { ["id"] = ["Código de excursão inválido."] });

            var x = await db.Excursoes.AsNoTracking().Include(e => e.Roteiro).FirstOrDefaultAsync(e => e.Id == id && e.Ativa);
            return x is null
                ? Results.Problem(statusCode: 404, title: "Excursão não encontrada.")
                : Results.Ok(ExcursaoPublica.De(x));
        });

        // POST /api/orcamento  { excursaoId, adultos, criancas, embarque }
        api.MapPost("/orcamento", async (OrcamentoPedido? p, SolDbContext db) =>
        {
            if (p is null) return Results.Problem(statusCode: 400, title: "Envie o pedido de orçamento em JSON.");

            var erros = new Dictionary<string, string[]>();
            if (p.ExcursaoId is null || !IdValido().IsMatch(p.ExcursaoId)) erros["excursaoId"] = ["Código de excursão inválido."];
            if (p.Adultos is < 1 or > 60) erros["adultos"] = ["Informe de 1 a 60 adultos."];
            if (p.Criancas is < 0 or > 60) erros["criancas"] = ["Informe de 0 a 60 crianças."];
            if (erros.Count > 0) return Results.ValidationProblem(erros);

            var x = await db.Excursoes.AsNoTracking().FirstOrDefaultAsync(e => e.Id == p.ExcursaoId && e.Ativa);
            if (x is null) return Results.Problem(statusCode: 404, title: "Excursão não encontrada.");
            if (x.Preco is not decimal preco)
                return Results.Problem(statusCode: 422, title: "Excursão sob consulta: fale com a Solange para saber o valor.");
            if (p.Criancas > 0 && x.CriancaPct is null)
                return Results.ValidationProblem(new Dictionary<string, string[]> { ["criancas"] = ["Esta excursão não tem preço de criança."] });
            if (p.Embarque is not null && !x.Embarques.Contains(p.Embarque))
                return Results.ValidationProblem(new Dictionary<string, string[]> { ["embarque"] = [$"Locais de embarque: {string.Join(", ", x.Embarques)}."] });
            if (x.Situacao() == "esgotada")
                return Results.Problem(statusCode: 409, title: "Excursão esgotada.");

            decimal? precoCrianca = x.CriancaPct is int pct ? Math.Round(preco * (100 - pct) / 100, 2) : null;
            var total = p.Adultos * preco + p.Criancas * (precoCrianca ?? 0);
            decimal? sinal = x.SinalPct is int s ? Math.Round(total * s / 100, 2) : null;

            return Results.Ok(new OrcamentoResposta(x.Id, x.Titulo, p.Adultos, p.Criancas,
                p.Embarque ?? x.Embarques.FirstOrDefault(), preco, precoCrianca, total, x.SinalPct, sinal));
        });
    }
}
