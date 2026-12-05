using System.Security.Claims;
using System.Text;
using Microsoft.IdentityModel.JsonWebTokens;
using Microsoft.IdentityModel.Tokens;
using Sol.Api.Models;

namespace Sol.Api.Seguranca;

public static class JwtOpcoes
{
    public const string Emissor = "sol-volta-ao-mundo-api";
    public const string Publico = "sol-volta-ao-mundo-admin";
    public static readonly TimeSpan Validade = TimeSpan.FromHours(2);

    /// <summary>Lê a chave de assinatura dos segredos. Exige pelo menos 32 bytes (256 bits) para HMAC-SHA256.</summary>
    public static SymmetricSecurityKey Chave(IConfiguration cfg)
    {
        var chave = cfg["Jwt:Chave"];
        if (string.IsNullOrWhiteSpace(chave) || Encoding.UTF8.GetByteCount(chave) < 32)
            throw new InvalidOperationException(
                "Jwt:Chave ausente ou curta (mínimo 32 caracteres). Rode api/configurar.ps1 ou defina com 'dotnet user-secrets set Jwt:Chave ...'.");
        return new SymmetricSecurityKey(Encoding.UTF8.GetBytes(chave));
    }

    public static TokenValidationParameters Validacao(IConfiguration cfg) => new()
    {
        ValidIssuer = Emissor,
        ValidAudience = Publico,
        IssuerSigningKey = Chave(cfg),
        ValidAlgorithms = [SecurityAlgorithms.HmacSha256],
        ClockSkew = TimeSpan.FromSeconds(30),
        NameClaimType = "name",
        RoleClaimType = "role",
    };
}

public class TokenService(IConfiguration cfg)
{
    readonly SymmetricSecurityKey _chave = JwtOpcoes.Chave(cfg);

    public (string token, DateTime expira) Gerar(Usuario u)
    {
        var expira = DateTime.UtcNow.Add(JwtOpcoes.Validade);
        var token = new JsonWebTokenHandler().CreateToken(new SecurityTokenDescriptor
        {
            Issuer = JwtOpcoes.Emissor,
            Audience = JwtOpcoes.Publico,
            Expires = expira,
            Subject = new ClaimsIdentity([new Claim("name", u.Login), new Claim("role", "admin")]),
            SigningCredentials = new SigningCredentials(_chave, SecurityAlgorithms.HmacSha256),
        });
        return (token, expira);
    }
}
