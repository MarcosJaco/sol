using System;
using System.Collections.Generic;
using Microsoft.EntityFrameworkCore.Migrations;
using Npgsql.EntityFrameworkCore.PostgreSQL.Metadata;

#nullable disable

namespace Sol.Api.Data.Migrations
{
    /// <inheritdoc />
    public partial class Inicial : Migration
    {
        /// <inheritdoc />
        protected override void Up(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.CreateTable(
                name: "excursoes",
                columns: table => new
                {
                    id = table.Column<string>(type: "character varying(40)", maxLength: 40, nullable: false),
                    tipo = table.Column<string>(type: "character varying(20)", maxLength: 20, nullable: false),
                    titulo = table.Column<string>(type: "character varying(120)", maxLength: 120, nullable: false),
                    subtitulo = table.Column<string>(type: "text", nullable: true),
                    epoca = table.Column<string>(type: "text", nullable: true),
                    duracao = table.Column<string>(type: "text", nullable: true),
                    preco = table.Column<decimal>(type: "numeric(10,2)", precision: 10, scale: 2, nullable: true),
                    crianca_pct = table.Column<int>(type: "integer", nullable: true),
                    crianca_label = table.Column<string>(type: "text", nullable: true),
                    sinal_pct = table.Column<int>(type: "integer", nullable: true),
                    selo = table.Column<string>(type: "text", nullable: true),
                    foto = table.Column<string>(type: "text", nullable: true),
                    foto_alt = table.Column<string>(type: "text", nullable: true),
                    inclui = table.Column<List<string>>(type: "text[]", nullable: false),
                    embarques = table.Column<List<string>>(type: "text[]", nullable: false),
                    nota = table.Column<string>(type: "text", nullable: true),
                    ordem = table.Column<int>(type: "integer", nullable: false),
                    ativa = table.Column<bool>(type: "boolean", nullable: false),
                    custo_por_pessoa = table.Column<decimal>(type: "numeric(10,2)", precision: 10, scale: 2, nullable: true),
                    fornecedor = table.Column<string>(type: "text", nullable: true),
                    contato_fornecedor = table.Column<string>(type: "text", nullable: true),
                    vagas_totais = table.Column<int>(type: "integer", nullable: true),
                    vagas_reservadas = table.Column<int>(type: "integer", nullable: false),
                    observacoes_internas = table.Column<string>(type: "text", nullable: true),
                    atualizada_em = table.Column<DateTime>(type: "timestamp with time zone", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("pk_excursoes", x => x.id);
                });

            migrationBuilder.CreateTable(
                name: "usuarios",
                columns: table => new
                {
                    id = table.Column<int>(type: "integer", nullable: false)
                        .Annotation("Npgsql:ValueGenerationStrategy", NpgsqlValueGenerationStrategy.IdentityByDefaultColumn),
                    login = table.Column<string>(type: "character varying(40)", maxLength: 40, nullable: false),
                    senha_hash = table.Column<string>(type: "text", nullable: false),
                    criado_em = table.Column<DateTime>(type: "timestamp with time zone", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("pk_usuarios", x => x.id);
                });

            migrationBuilder.CreateTable(
                name: "etapas_roteiro",
                columns: table => new
                {
                    id = table.Column<int>(type: "integer", nullable: false)
                        .Annotation("Npgsql:ValueGenerationStrategy", NpgsqlValueGenerationStrategy.IdentityByDefaultColumn),
                    excursao_id = table.Column<string>(type: "character varying(40)", nullable: false),
                    ordem = table.Column<int>(type: "integer", nullable: false),
                    quando = table.Column<string>(type: "character varying(40)", maxLength: 40, nullable: false),
                    descricao = table.Column<string>(type: "character varying(300)", maxLength: 300, nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("pk_etapas_roteiro", x => x.id);
                    table.ForeignKey(
                        name: "fk_etapas_roteiro_excursoes_excursao_id",
                        column: x => x.excursao_id,
                        principalTable: "excursoes",
                        principalColumn: "id",
                        onDelete: ReferentialAction.Cascade);
                });

            migrationBuilder.CreateIndex(
                name: "ix_etapas_roteiro_excursao_id",
                table: "etapas_roteiro",
                column: "excursao_id");

            migrationBuilder.CreateIndex(
                name: "ix_excursoes_ativa_ordem",
                table: "excursoes",
                columns: new[] { "ativa", "ordem" });

            migrationBuilder.CreateIndex(
                name: "ix_usuarios_login",
                table: "usuarios",
                column: "login",
                unique: true);
        }

        /// <inheritdoc />
        protected override void Down(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.DropTable(
                name: "etapas_roteiro");

            migrationBuilder.DropTable(
                name: "usuarios");

            migrationBuilder.DropTable(
                name: "excursoes");
        }
    }
}
