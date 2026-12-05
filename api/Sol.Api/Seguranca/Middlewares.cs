namespace Sol.Api.Seguranca;

public static class Middlewares
{
    // O site só carrega scripts de si mesmo e das duas CDNs do globo; fontes do Google Fonts.
    const string Csp =
        "default-src 'self'; " +
        "script-src 'self' https://cdnjs.cloudflare.com https://cdn.jsdelivr.net; " +
        "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; " +
        "font-src https://fonts.gstatic.com; " +
        "img-src 'self' data:; media-src 'self'; " +
        "connect-src 'self' https://cdn.jsdelivr.net; " +
        "object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'";

    /// <summary>Cabeçalhos de segurança em todas as respostas.</summary>
    public static IApplicationBuilder UseCabecalhosDeSeguranca(this IApplicationBuilder app) => app.Use(async (ctx, next) =>
    {
        var h = ctx.Response.Headers;
        h["X-Content-Type-Options"] = "nosniff";
        h["X-Frame-Options"] = "DENY";
        h["Referrer-Policy"] = "strict-origin-when-cross-origin";
        h["Permissions-Policy"] = "camera=(), microphone=(), geolocation=()";
        h["Content-Security-Policy"] = Csp;
        if (ctx.Request.Path.StartsWithSegments("/api")) h["Cache-Control"] = "no-store";
        await next();
    });

    /// <summary>
    /// A API não responde por HTTP sem criptografia: devolve 400 sem nenhum dado.
    /// (Redirecionar uma API para HTTPS não protege nada, porque o pedido já viajou aberto.)
    /// As páginas do site são redirecionadas para HTTPS.
    /// </summary>
    public static IApplicationBuilder UseSomenteHttpsNaApi(this IApplicationBuilder app) => app.Use(async (ctx, next) =>
    {
        if (!ctx.Request.IsHttps && ctx.Request.Path.StartsWithSegments("/api"))
        {
            ctx.Response.StatusCode = StatusCodes.Status400BadRequest;
            await ctx.Response.WriteAsJsonAsync(new { title = "Use HTTPS. A API não aceita conexões sem criptografia.", status = 400 });
            return;
        }
        await next();
    });
}
