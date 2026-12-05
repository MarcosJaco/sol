using Microsoft.EntityFrameworkCore;
using Sol.Api.Models;

namespace Sol.Api.Data;

public class SolDbContext(DbContextOptions<SolDbContext> options) : DbContext(options)
{
    public DbSet<Excursao> Excursoes => Set<Excursao>();
    public DbSet<EtapaRoteiro> Etapas => Set<EtapaRoteiro>();
    public DbSet<Usuario> Usuarios => Set<Usuario>();

    protected override void OnModelCreating(ModelBuilder b)
    {
        b.Entity<Excursao>(e =>
        {
            e.ToTable("excursoes");
            e.HasKey(x => x.Id);
            e.Property(x => x.Id).HasMaxLength(40);
            e.Property(x => x.Tipo).HasMaxLength(20);
            e.Property(x => x.Titulo).HasMaxLength(120);
            e.Property(x => x.Preco).HasPrecision(10, 2);
            e.Property(x => x.CustoPorPessoa).HasPrecision(10, 2);
            e.HasMany(x => x.Roteiro).WithOne().HasForeignKey(x => x.ExcursaoId).OnDelete(DeleteBehavior.Cascade);
            e.HasIndex(x => new { x.Ativa, x.Ordem });
        });

        b.Entity<EtapaRoteiro>(e =>
        {
            e.ToTable("etapas_roteiro");
            e.Property(x => x.Quando).HasMaxLength(40);
            e.Property(x => x.Descricao).HasMaxLength(300);
        });

        b.Entity<Usuario>(e =>
        {
            e.ToTable("usuarios");
            e.HasIndex(x => x.Login).IsUnique();
            e.Property(x => x.Login).HasMaxLength(40);
        });
    }
}
