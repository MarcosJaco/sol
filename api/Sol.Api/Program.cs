using System.Threading.RateLimiting;
using Microsoft.AspNetCore.Authentication.JwtBearer;
using Microsoft.AspNetCore.HttpOverrides;
using Npgsql;
using Microsoft.EntityFrameworkCore;
using Microsoft.Extensions.FileProviders;
using Sol.Api.Data;
using Sol.Api.Endpoints;
using Sol.Api.Seguranca;

var builder = WebApplication.CreateBuilder(args);
var cfg = builder.Configuration;

// Nenhum pedido desta aplicação passa de alguns KB: corpo limitado a 64 KB (o padrão é 30 MB).
builder.WebHost.ConfigureKestrel(o => o.Limits.MaxRequestBodySize = 64 * 1024);

// Atrás do Nginx (no VPS), usa o IP real do visitante e o protocolo original.
// Só confia nesses cabeçalhos vindos da própria máquina (proxy local).
builder.Services.Configure<ForwardedHeadersOptions>(o =>
    o.ForwardedHeaders = ForwardedHeaders.XForwardedFor | ForwardedHeaders.XForwardedProto);

// ---------- Banco (PostgreSQL via EF Core) ----------
// A string de conexão vem dos segredos (dotnet user-secrets) ou de variável de ambiente,
// nunca do código nem do appsettings versionado.
var conexao = cfg.GetConnectionString("Sol");
if (string.IsNullOrWhiteSpace(conexao))
    throw new InvalidOperationException(
        "ConnectionStrings:Sol não configurada. Rode api/configurar.ps1 ou 'dotnet user-secrets set ConnectionStrings:Sol \"Host=...\"'.");

builder.Services.AddDbContext<SolDbContext>(o => o.UseNpgsql(conexao).UseSnakeCaseNamingConvention());

// ---------- Autenticação da área da Solange (JWT) ----------
builder.Services.AddSingleton<TokenService>();
builder.Services.AddAuthentication(JwtBearerDefaults.AuthenticationScheme)
    .AddJwtBearer(o =>
    {
        o.MapInboundClaims = false;
        o.TokenValidationParameters = JwtOpcoes.Validacao(cfg);
    });
builder.Services.AddAuthorization();

// ---------- Limite de requisições (contra abuso e tentativa de senha por força bruta) ----------
builder.Services.AddRateLimiter(o =>
{
    o.RejectionStatusCode = StatusCodes.Status429TooManyRequests;
    string Ip(HttpContext c) => c.Connection.RemoteIpAddress?.ToString() ?? "desconhecido";

    o.GlobalLimiter = PartitionedRateLimiter.Create<HttpContext, string>(c =>
        RateLimitPartition.GetFixedWindowLimiter(Ip(c), _ => new FixedWindowRateLimiterOptions
        { PermitLimit = 120, Window = TimeSpan.FromMinutes(1) }));

    o.AddPolicy("login", c => RateLimitPartition.GetFixedWindowLimiter(Ip(c), _ => new FixedWindowRateLimiterOptions
    { PermitLimit = 5, Window = TimeSpan.FromMinutes(1) }));
});

builder.Services.AddProblemDetails(o => o.CustomizeProblemDetails = c =>
{
    c.ProblemDetails.Title = c.ProblemDetails.Status switch
    {
        400 when c.ProblemDetails.Title == "One or more validation errors occurred." => "Dados inválidos.",
        401 when c.ProblemDetails.Title == "Unauthorized" => "Faça login na área da Solange.",
        413 => "Pedido grande demais.",
        429 => "Muitas requisições. Aguarde um minuto.",
        _ => c.ProblemDetails.Title,
    };
});
builder.Services.AddHsts(o => o.MaxAge = TimeSpan.FromDays(180));

var app = builder.Build();

// ---------- Banco: cria/atualiza as tabelas e faz a carga inicial ----------
var raizSite = Path.GetFullPath(cfg["Site:Raiz"] ?? Path.Combine(app.Environment.ContentRootPath, "..", ".."));
using (var scope = app.Services.CreateScope())
{
    var db = scope.ServiceProvider.GetRequiredService<SolDbContext>();
    try
    {
        await db.Database.MigrateAsync();
    }
    catch (Exception e) when (e is NpgsqlException || e.InnerException is NpgsqlException)
    {
        var cs = new NpgsqlConnectionStringBuilder(conexao);
        app.Logger.LogCritical("Não foi possível conectar ao PostgreSQL em {Host}:{Porta} (banco '{Banco}', usuário '{Usuario}'): {Erro}. " +
            "Confira se o serviço do PostgreSQL está rodando e se o api/configurar.ps1 foi executado.",
            cs.Host, cs.Port, cs.Database, cs.Username, e.InnerException?.Message ?? e.Message);
        return 1;
    }
    await Seed.ExecutarAsync(db, cfg, raizSite, app.Logger);
}

// ---------- Pipeline ----------
app.UseForwardedHeaders();
if (!app.Environment.IsDevelopment())
{
    app.UseExceptionHandler();   // erro vira ProblemDetails genérico, sem expor detalhes internos
    app.UseHsts();
}
app.UseStatusCodePages();
app.UseCabecalhosDeSeguranca();
app.UseSomenteHttpsNaApi();
app.UseHttpsRedirection();

// Site (cliente web): só as pastas públicas são servidas. O código da API, o .git
// e qualquer outro arquivo do repositório ficam inacessíveis.
var indexHtml = Path.Combine(raizSite, "index.html");
foreach (var pasta in new[] { "css", "js", "assets", "painel" })
{
    var caminho = Path.Combine(raizSite, pasta);
    if (!Directory.Exists(caminho)) continue;
    var arquivos = new PhysicalFileProvider(caminho);
    // Painel da Solange: /painel abre painel/index.html. A página é pública, mas sem login
    // não mostra nem altera nada, porque os dados vêm da parte protegida da API.
    if (pasta == "painel") app.UseDefaultFiles(new DefaultFilesOptions { FileProvider = arquivos, RequestPath = "/painel" });
    app.UseStaticFiles(new StaticFileOptions { FileProvider = arquivos, RequestPath = "/" + pasta });
}
app.MapGet("/", () => Results.File(indexHtml, "text/html; charset=utf-8")).ExcludeFromDescription();
app.MapGet("/index.html", () => Results.Redirect("/")).ExcludeFromDescription();

app.UseRateLimiter();
app.UseAuthentication();
app.UseAuthorization();

app.MapPublico();
app.MapAdmin();
app.MapFallback("/api/{**resto}", () => Results.Problem(statusCode: 404, title: "Rota da API não encontrada."));

app.Logger.LogInformation("Site servido a partir de {Raiz}", raizSite);
await app.RunAsync();
return 0;
