using System.Text.Json.Nodes;
using Microsoft.AspNetCore.Identity;
using Microsoft.EntityFrameworkCore;
using Sol.Api.Data;
using Sol.Api.Dtos;
using Sol.Api.Models;
using Sol.Api.Seguranca;

namespace Sol.Api.Endpoints;

/// <summary>Área da Solange: login com senha (hash) e token JWT para ver e ajustar dados internos.</summary>
public static class AdminEndpoints
{
    static readonly PasswordHasher<Usuario> Hasher = new();

    // Hash de uma senha qualquer, usado quando o usuário não existe: a verificação leva o mesmo tempo
    // nos dois casos, então o tempo de resposta não revela quais logins existem.
    static readonly string HashFicticio = Hasher.HashPassword(new Usuario { Login = "-", SenhaHash = "" }, Guid.NewGuid().ToString());

    /// <summary>Campos que a Solange pode editar. Qualquer outro campo enviado é recusado.</summary>
    static readonly string[] Editaveis =
        ["preco", "custoPorPessoa", "fornecedor", "contatoFornecedor", "vagasTotais", "vagasReservadas", "ativa", "observacoesInternas"];

    public static void MapAdmin(this WebApplication app)
    {
        var admin = app.MapGroup("/api/admin").WithTags("Área da Solange");

        // POST /api/admin/login  { usuario, senha }  ->  { token, expiraEm, usuario }
        admin.MapPost("/login", async (LoginPedido? p, SolDbContext db, TokenService tokens, HttpContext ctx, ILogger<TokenService> log) =>
        {
            var ip = ctx.Connection.RemoteIpAddress?.ToString();
            if (p is null || string.IsNullOrWhiteSpace(p.Usuario) || string.IsNullOrEmpty(p.Senha) || p.Usuario.Length > 40 || p.Senha.Length > 200)
                return Results.Problem(statusCode: 400, title: "Informe usuário e senha.");

            var u = await db.Usuarios.FirstOrDefaultAsync(x => x.Login == p.Usuario);
            var resultado = Hasher.VerifyHashedPassword(u ?? new Usuario { Login = "-", SenhaHash = "" }, u?.SenhaHash ?? HashFicticio, p.Senha);
            if (u is null || resultado == PasswordVerificationResult.Failed)
            {
                // Mesma resposta para usuário inexistente e senha errada: não revela quais logins existem.
                log.LogWarning("Login recusado para '{Usuario}' a partir de {Ip}", ParaLog(p.Usuario), ip);
                return Results.Problem(statusCode: 401, title: "Usuário ou senha inválidos.");
            }
            if (resultado == PasswordVerificationResult.SuccessRehashNeeded)
            {
                u.SenhaHash = Hasher.HashPassword(u, p.Senha);   // atualiza hashes antigos para o algoritmo atual
                await db.SaveChangesAsync();
            }
            log.LogInformation("Login de '{Usuario}' a partir de {Ip}", u.Login, ip);
            var (token, expira) = tokens.Gerar(u);
            return Results.Ok(new LoginResposta(token, expira, u.Login));
        }).RequireRateLimiting("login");

        var protegido = admin.MapGroup("").RequireAuthorization();

        // POST /api/admin/senha  { senhaAtual, novaSenha }
        protegido.MapPost("/senha", async (TrocaSenhaPedido? p, SolDbContext db, HttpContext ctx, ILogger<TokenService> log) =>
        {
            var login = ctx.User.Identity?.Name;
            var u = login is null ? null : await db.Usuarios.FirstOrDefaultAsync(x => x.Login == login);
            if (u is null) return Results.Problem(statusCode: 401, title: "Faça login novamente.");
            if (p is null || string.IsNullOrEmpty(p.SenhaAtual) || string.IsNullOrEmpty(p.NovaSenha))
                return Results.Problem(statusCode: 400, title: "Informe a senha atual e a nova senha.");
            if (p.SenhaAtual.Length > 200 || Hasher.VerifyHashedPassword(u, u.SenhaHash, p.SenhaAtual) == PasswordVerificationResult.Failed)
            {
                log.LogWarning("Troca de senha recusada para '{Usuario}': senha atual incorreta", u.Login);
                return Results.ValidationProblem(new Dictionary<string, string[]> { ["senhaAtual"] = ["Senha atual incorreta."] });
            }
            if (p.NovaSenha.Length is < 10 or > 200)
                return Results.ValidationProblem(new Dictionary<string, string[]> { ["novaSenha"] = ["A nova senha precisa ter de 10 a 200 caracteres."] });
            if (p.NovaSenha == p.SenhaAtual)
                return Results.ValidationProblem(new Dictionary<string, string[]> { ["novaSenha"] = ["A nova senha precisa ser diferente da atual."] });

            u.SenhaHash = Hasher.HashPassword(u, p.NovaSenha);
            await db.SaveChangesAsync();
            log.LogInformation("Senha de '{Usuario}' alterada", u.Login);
            return Results.NoContent();
        }).RequireRateLimiting("login");

        // GET /api/admin/excursoes  ->  visão completa, com dados internos
        protegido.MapGet("/excursoes", async (SolDbContext db) =>
            (await db.Excursoes.AsNoTracking().OrderBy(x => x.Ordem).ToListAsync()).Select(ExcursaoAdmin.De));

        // PATCH /api/admin/excursoes/warner
        // Corpo no estilo "JSON merge patch": campo ausente = não muda; campo com null = apaga.
        // Ex.: { "preco": null } deixa a excursão "sob consulta"; { "vagasTotais": null } desliga o controle de vagas.
        protegido.MapPatch("/excursoes/{id}", async (string id, JsonObject? corpo, SolDbContext db, HttpContext ctx, ILogger<TokenService> log) =>
        {
            if (!PublicoEndpoints.IdValido().IsMatch(id))
                return Results.ValidationProblem(new Dictionary<string, string[]> { ["id"] = ["Código de excursão inválido."] });
            if (corpo is null || corpo.Count == 0) return Results.Problem(statusCode: 400, title: "Envie os campos a alterar em JSON.");

            var x = await db.Excursoes.FirstOrDefaultAsync(v => v.Id == id);
            if (x is null) return Results.Problem(statusCode: 404, title: "Excursão não encontrada.");

            var erros = new Dictionary<string, string[]>();
            void Erro(string campo, string msg) => erros[campo] = [msg];

            // Lista fechada de campos: impede alterar id, título, foto etc. por este caminho ("mass assignment").
            foreach (var (campo, _) in corpo)
                if (!Editaveis.Contains(campo)) Erro(campo, "Campo não editável.");

            if (corpo.TryGetPropertyValue("preco", out var nPreco))
            {
                if (!LerDecimal(nPreco, out var v) || v is < 0 or > 100_000) Erro("preco", "Preço de 0 a 100 000 €, ou vazio para 'sob consulta'.");
                else x.Preco = v;
            }
            if (corpo.TryGetPropertyValue("custoPorPessoa", out var nCusto))
            {
                if (!LerDecimal(nCusto, out var v) || v is < 0 or > 100_000) Erro("custoPorPessoa", "Custo de 0 a 100 000 €, ou vazio.");
                else x.CustoPorPessoa = v;
            }
            if (corpo.TryGetPropertyValue("fornecedor", out var nForn))
            {
                if (!LerTexto(nForn, 120, out var v)) Erro("fornecedor", "Texto de até 120 caracteres.");
                else x.Fornecedor = v;
            }
            if (corpo.TryGetPropertyValue("contatoFornecedor", out var nCont))
            {
                if (!LerTexto(nCont, 80, out var v)) Erro("contatoFornecedor", "Texto de até 80 caracteres.");
                else x.ContatoFornecedor = v;
            }
            if (corpo.TryGetPropertyValue("observacoesInternas", out var nObs))
            {
                if (!LerTexto(nObs, 500, out var v)) Erro("observacoesInternas", "Texto de até 500 caracteres.");
                else x.ObservacoesInternas = v;
            }
            if (corpo.TryGetPropertyValue("vagasTotais", out var nTot))
            {
                if (!LerInteiro(nTot, out var v) || v is < 1 or > 1000) Erro("vagasTotais", "Vagas de 1 a 1000, ou vazio para não controlar.");
                else x.VagasTotais = v;
            }
            if (corpo.TryGetPropertyValue("vagasReservadas", out var nRes))
            {
                if (!LerInteiro(nRes, out var v) || v is null or < 0 or > 1000) Erro("vagasReservadas", "Reservadas de 0 a 1000.");
                else x.VagasReservadas = v.Value;
            }
            if (corpo.TryGetPropertyValue("ativa", out var nAtiva))
            {
                if (nAtiva is not JsonValue jv || !jv.TryGetValue<bool>(out var v)) Erro("ativa", "Use true ou false.");
                else x.Ativa = v;
            }
            if (!erros.ContainsKey("vagasReservadas") && x.VagasTotais is int t && x.VagasReservadas > t)
                Erro("vagasReservadas", $"Reservadas ({x.VagasReservadas}) não pode passar do total de vagas ({t}).");

            if (erros.Count > 0) return Results.ValidationProblem(erros);   // nada é salvo se houver erro

            x.AtualizadaEm = DateTime.UtcNow;
            await db.SaveChangesAsync();
            log.LogInformation("Excursão '{Id}' alterada por '{Usuario}': {Campos}", id, ctx.User.Identity?.Name, string.Join(", ", corpo.Select(c => c.Key)));
            return Results.Ok(ExcursaoAdmin.De(x));
        });
    }

    // ---- leitura segura dos campos do PATCH ----

    static bool LerDecimal(JsonNode? n, out decimal? valor)
    {
        valor = null;
        if (n is null) return true;
        if (n is JsonValue v && v.TryGetValue<decimal>(out var d)) { valor = Math.Round(d, 2); return true; }
        return false;
    }

    static bool LerInteiro(JsonNode? n, out int? valor)
    {
        valor = null;
        if (n is null) return true;
        if (n is JsonValue v && v.TryGetValue<int>(out var i)) { valor = i; return true; }
        return false;
    }

    static bool LerTexto(JsonNode? n, int max, out string? valor)
    {
        valor = null;
        if (n is null) return true;
        if (n is not JsonValue v || !v.TryGetValue<string>(out var s) || s.Length > max) return false;
        valor = string.IsNullOrWhiteSpace(s) ? null : s.Trim();
        return true;
    }

    /// <summary>Remove quebras de linha e caracteres de controle antes de gravar no log (evita linhas forjadas).</summary>
    static string ParaLog(string s) => new(s.Select(c => char.IsControl(c) ? '·' : c).ToArray());
}
