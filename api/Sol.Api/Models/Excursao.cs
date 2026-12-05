namespace Sol.Api.Models;

/// <summary>
/// Excursão como fica guardada no banco. Tem campos públicos (o que o cliente vê)
/// e campos internos da agência, que nunca saem da API pública.
/// </summary>
public class Excursao
{
    // ---- públicos ----
    public required string Id { get; set; }              // slug: "fatima", "warner"...
    public required string Tipo { get; set; }            // bate-e-volta | fim-de-semana | internacional
    public required string Titulo { get; set; }
    public string? Subtitulo { get; set; }
    public string? Epoca { get; set; }
    public string? Duracao { get; set; }
    public decimal? Preco { get; set; }                  // por adulto, em euros; null = sob consulta
    public int? CriancaPct { get; set; }                 // desconto da criança, em %
    public string? CriancaLabel { get; set; }
    public int? SinalPct { get; set; }                   // sinal pedido na reserva, em %
    public string? Selo { get; set; }
    public string? Foto { get; set; }
    public string? FotoAlt { get; set; }
    public List<string> Inclui { get; set; } = [];
    public List<string> Embarques { get; set; } = [];
    public string? Nota { get; set; }
    public int Ordem { get; set; }
    public bool Ativa { get; set; } = true;              // inativa = some do site
    public List<EtapaRoteiro> Roteiro { get; set; } = [];

    // ---- internos (só a Solange vê, pela área protegida) ----
    public decimal? CustoPorPessoa { get; set; }
    public string? Fornecedor { get; set; }
    public string? ContatoFornecedor { get; set; }
    public int? VagasTotais { get; set; }
    public int VagasReservadas { get; set; }
    public string? ObservacoesInternas { get; set; }

    public DateTime AtualizadaEm { get; set; } = DateTime.UtcNow;

    /// <summary>Situação pública calculada a partir das vagas, sem revelar os números.</summary>
    public string? Situacao()
    {
        if (VagasTotais is not int total || total <= 0) return null;
        var restantes = total - VagasReservadas;
        if (restantes <= 0) return "esgotada";
        if (restantes <= 5) return "ultimos-lugares";
        return null;
    }
}

public class EtapaRoteiro
{
    public int Id { get; set; }
    public required string ExcursaoId { get; set; }
    public int Ordem { get; set; }
    public required string Quando { get; set; }      // "Dia 1", "Sáb 05h30"...
    public required string Descricao { get; set; }
}

public class Usuario
{
    public int Id { get; set; }
    public required string Login { get; set; }
    public required string SenhaHash { get; set; }   // hash PBKDF2 (PasswordHasher), nunca a senha
    public DateTime CriadoEm { get; set; } = DateTime.UtcNow;
}
