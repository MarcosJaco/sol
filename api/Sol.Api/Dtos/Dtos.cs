using Sol.Api.Models;

namespace Sol.Api.Dtos;

/// <summary>
/// O que a API pública devolve. Só tem campos liberados para o cliente:
/// custo, fornecedor, contatos, vagas e observações internas não existem aqui,
/// então não há como vazarem por engano.
/// </summary>
public record ExcursaoPublica(
    string Id, string Tipo, string Titulo, string? Subtitulo, string? Epoca, string? Duracao,
    decimal? Preco, int? CriancaPct, string? CriancaLabel, int? SinalPct, string? Selo,
    string? Foto, string? FotoAlt, string[][] Roteiro, List<string> Inclui, List<string> Embarques,
    string? Nota, string? Situacao)
{
    public static ExcursaoPublica De(Excursao x) => new(
        x.Id, x.Tipo, x.Titulo, x.Subtitulo, x.Epoca, x.Duracao,
        x.Preco, x.CriancaPct, x.CriancaLabel, x.SinalPct, x.Selo,
        x.Foto, x.FotoAlt,
        x.Roteiro.OrderBy(r => r.Ordem).Select(r => new[] { r.Quando, r.Descricao }).ToArray(),
        x.Inclui, x.Embarques, x.Nota, x.Situacao());
}

/// <summary>Visão completa, só para a área protegida da Solange.</summary>
public record ExcursaoAdmin(
    string Id, string Titulo, string Tipo, string? Duracao, string? Epoca, string? Foto, bool Ativa, decimal? Preco,
    decimal? CustoPorPessoa, decimal? MargemPorPessoa, string? Fornecedor, string? ContatoFornecedor,
    int? VagasTotais, int VagasReservadas, string? Situacao, string? ObservacoesInternas, DateTime AtualizadaEm)
{
    public static ExcursaoAdmin De(Excursao x) => new(
        x.Id, x.Titulo, x.Tipo, x.Duracao, x.Epoca, x.Foto, x.Ativa, x.Preco,
        x.CustoPorPessoa, x.Preco is decimal p && x.CustoPorPessoa is decimal c ? p - c : null,
        x.Fornecedor, x.ContatoFornecedor, x.VagasTotais, x.VagasReservadas, x.Situacao(),
        x.ObservacoesInternas, x.AtualizadaEm);
}

public record OrcamentoPedido(string? ExcursaoId, int Adultos, int Criancas, string? Embarque);

public record OrcamentoResposta(
    string ExcursaoId, string Titulo, int Adultos, int Criancas, string? Embarque,
    decimal PrecoAdulto, decimal? PrecoCrianca, decimal Total, int? SinalPct, decimal? Sinal);

public record LoginPedido(string? Usuario, string? Senha);

public record LoginResposta(string Token, DateTime ExpiraEm, string Usuario);

public record TrocaSenhaPedido(string? SenhaAtual, string? NovaSenha);
