using System.Text.Json;
using Microsoft.AspNetCore.Identity;
using Microsoft.EntityFrameworkCore;
using Sol.Api.Models;

namespace Sol.Api.Data;

/// <summary>
/// Carga inicial: importa as excursões públicas de data/excursoes.json (o arquivo que o site
/// usava antes da API) e cria o login da Solange na primeira execução.
/// </summary>
public static class Seed
{
    // Dados internos de exemplo, só para demonstrar que a API pública os esconde.
    // A Solange troca pelos valores reais na área protegida.
    static readonly Dictionary<string, (decimal? custo, string fornecedor, string obs)> Internos = new()
    {
        ["fatima"] = (22m, "Autocarro fretado (exemplo)", "Confirmar motorista 1 semana antes."),
        ["berlengas"] = (null, "Barco Peniche (exemplo)", "Confirmar o barco quando fechar 30 pessoas."),
        ["warner"] = (255m, "Operador Espanha (exemplo)", "Mínimo de 35 pessoas para confirmar."),
        ["saara"] = (null, "Parceiro em Marrocos (exemplo)", "Voo à parte, cotar caso a caso."),
    };

    public static async Task ExecutarAsync(SolDbContext db, IConfiguration cfg, string raizSite, ILogger log)
    {
        if (!await db.Excursoes.AnyAsync())
        {
            var arquivo = Path.Combine(raizSite, "data", "excursoes.json");
            if (File.Exists(arquivo))
            {
                using var json = JsonDocument.Parse(await File.ReadAllTextAsync(arquivo));
                var ordem = 0;
                foreach (var x in json.RootElement.EnumerateArray())
                {
                    var id = x.GetProperty("id").GetString()!;
                    var exc = new Excursao
                    {
                        Id = id,
                        Tipo = x.GetProperty("tipo").GetString()!,
                        Titulo = x.GetProperty("titulo").GetString()!,
                        Subtitulo = Str(x, "subtitulo"),
                        Epoca = Str(x, "epoca"),
                        Duracao = Str(x, "duracao"),
                        Preco = x.TryGetProperty("preco", out var p) && p.ValueKind == JsonValueKind.Number ? p.GetDecimal() : null,
                        CriancaPct = Int(x, "criancaPct"),
                        CriancaLabel = Str(x, "criancaLabel"),
                        SinalPct = Int(x, "sinalPct"),
                        Selo = Str(x, "selo"),
                        Foto = Str(x, "foto"),
                        FotoAlt = Str(x, "fotoAlt"),
                        Nota = Str(x, "nota"),
                        Inclui = Lista(x, "inclui"),
                        Embarques = Lista(x, "embarques"),
                        Ordem = ordem++,
                    };
                    var i = 0;
                    foreach (var r in x.GetProperty("roteiro").EnumerateArray())
                        exc.Roteiro.Add(new EtapaRoteiro { ExcursaoId = id, Ordem = i++, Quando = r[0].GetString()!, Descricao = r[1].GetString()! });

                    if (Internos.TryGetValue(id, out var interno))
                    {
                        exc.CustoPorPessoa = interno.custo;
                        exc.Fornecedor = interno.fornecedor;
                        exc.ContatoFornecedor = "+351 900 000 000 (exemplo)";
                        exc.ObservacoesInternas = interno.obs;
                    }
                    db.Excursoes.Add(exc);
                }
                await db.SaveChangesAsync();
                log.LogInformation("Carga inicial: {Qtd} excursões importadas de {Arquivo}", ordem, arquivo);
            }
            else log.LogWarning("Banco vazio e {Arquivo} não encontrado: nenhuma excursão importada.", arquivo);
        }

        if (!await db.Usuarios.AnyAsync())
        {
            var login = cfg["Admin:Usuario"] ?? "solange";
            var senha = cfg["Admin:SenhaInicial"];
            if (string.IsNullOrWhiteSpace(senha) || senha.Length < 10)
            {
                log.LogWarning("Nenhum usuário administrador: defina Admin:SenhaInicial (mínimo 10 caracteres) e reinicie.");
                return;
            }
            var u = new Usuario { Login = login, SenhaHash = "" };
            u.SenhaHash = new PasswordHasher<Usuario>().HashPassword(u, senha);
            db.Usuarios.Add(u);
            await db.SaveChangesAsync();
            log.LogInformation("Usuário administrador '{Login}' criado. Já pode remover Admin:SenhaInicial dos segredos.", login);
        }
    }

    static string? Str(JsonElement x, string n) => x.TryGetProperty(n, out var v) && v.ValueKind == JsonValueKind.String ? v.GetString() : null;
    static int? Int(JsonElement x, string n) => x.TryGetProperty(n, out var v) && v.ValueKind == JsonValueKind.Number ? v.GetInt32() : null;
    static List<string> Lista(JsonElement x, string n) =>
        x.TryGetProperty(n, out var v) && v.ValueKind == JsonValueKind.Array ? v.EnumerateArray().Select(e => e.GetString()!).ToList() : [];
}
