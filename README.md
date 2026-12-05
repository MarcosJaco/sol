# Sol Volta ao Mundo

Site da agência de viagens da Solange, que atende clientes no Brasil e em Portugal. Tem as excursões em grupo que ela organiza, cotação de passagens, serviços de documentação e imigração, e todo contato termina no WhatsApp com a mensagem já escrita.

O mesmo repositório é o meu Projeto Integrador III-A (Análise e Desenvolvimento de Sistemas, PUC Goiás): um servidor em Java (Spring Boot) guarda as excursões e o site, um painel e um programa de terminal consultam esse servidor por HTTPS.

![A Solange e uma cliente em Paris](assets/paris.webp)

## Por que o servidor existe

Antes, cada excursão era um texto comprido no Instagram, repetido nos grupos de WhatsApp. Os clientes perguntavam sempre a mesma coisa (quanto custa, quanto paga criança, de onde sai o autocarro, quanto é o sinal) e a Solange fazia a conta à mão em cada conversa. Custos, fornecedores e vagas ficavam em anotações soltas.

Agora:

- o site mostra as excursões e calcula o orçamento pelo servidor;
- a Solange entra no painel pelo celular, muda preço, marca reservas e esconde uma excursão quando quiser;
- o que é interno (custo, margem, fornecedor, número de vagas, observações) fica no banco e nunca sai na rota pública.

```
 Site (navegador)    ─┐                      ┌────────────────────────────┐      ┌────────────┐
 Painel da Solange   ─┼── HTTPS (TLS) ─────► │ sol-api (Java, Spring Boot)│ ───► │ PostgreSQL │
 sol-cli (terminal)  ─┘   JSON               │ valida, filtra e calcula   │      │            │
                                             └────────────────────────────┘      └────────────┘
```

## Como rodar (Windows)

Precisa do [JDK 21](https://adoptium.net/temurin/releases/?version=21) (`winget install EclipseAdoptium.Temurin.21.JDK`) e do [PostgreSQL](https://www.postgresql.org/download/). O Maven não precisa ser instalado: o `mvnw.cmd` da pasta `api` baixa a versão certa e confere o SHA-256 do download.

**1. Configurar (só uma vez).** O script cria um certificado HTTPS para `localhost` e marca como confiável no Windows, cria o banco e o usuário `sol_app` e guarda os segredos em `%USERPROFILE%\.sol-api\segredos.properties`, fora do repositório. Ele pede a senha do `postgres` e a senha que a Solange vai usar no painel.

```powershell
powershell -ExecutionPolicy Bypass -File api\configurar.ps1
```

**2. Compilar e subir o servidor.** O `clean package` apaga a compilação anterior, compila o servidor e o cliente e roda os testes. Na primeira vez o servidor cria as tabelas (Flyway) e importa `data/excursoes.json`.

```powershell
cd api
.\mvnw.cmd clean package
java -jar sol-api\target\sol-api.jar
```

- site: https://localhost:7124
- painel: https://localhost:7124/painel

**3. Cliente de terminal** (em outro terminal, na pasta `api`). Sem argumentos abre um menu; também aceita comandos diretos:

```powershell
java -jar sol-cli\target\sol-cli.jar
java -jar sol-cli\target\sol-cli.jar listar internacional
java -jar sol-cli\target\sol-cli.jar ver warner
java -jar sol-cli\target\sol-cli.jar orcamento warner 2 1
```

Cada requisição mostra a rota, o código de resposta, o tempo, a versão do HTTP e do TLS e a cifra usada. Se o certificado não for confiável, o cliente recusa a conexão e mostra qual certificado recebeu, em vez de seguir sem segurança. `--servidor https://...` (ou a variável `SOL_API`) aponta para outro servidor.

**Testes.** Os de unidade rodam sempre. Os de integração (API inteira com banco de verdade) rodam quando há um banco de teste vazio configurado:

```powershell
$env:SOL_TESTE_BANCO_URL = "jdbc:postgresql://localhost:5432/sol_teste"
$env:SOL_TESTE_BANCO_USUARIO = "sol_teste"
$env:SOL_TESTE_BANCO_SENHA = "..."
.\mvnw.cmd verify
```

No GitHub Actions eles rodam sempre, com um PostgreSQL descartável.

Sem servidor (no GitHub Pages, por exemplo) o site continua de pé: lê `data/excursoes.json` e faz a conta do orçamento no navegador. Só o painel depende do servidor.

## Rotas

| Rota | Acesso | O que faz |
|---|---|---|
| `GET /api/excursoes?tipo=&busca=` | público | excursões ativas, com filtro por tipo e busca por nome |
| `GET /api/excursoes/{id}` | público | detalhes de uma excursão |
| `POST /api/orcamento` | público | total, preço de criança e sinal |
| `POST /api/admin/login` | público, com limite | devolve um token JWT de 2 horas |
| `GET /api/admin/excursoes` | token | lista com os dados internos |
| `PATCH /api/admin/excursoes/{id}` | token | altera preço, custo, fornecedor, vagas, observações e visibilidade |
| `POST /api/admin/senha` | token, com limite | troca a senha, encerra as outras sessões e devolve um token novo |

O `PATCH` segue o JSON Merge Patch: campo que não vem não muda, campo com `null` é apagado. `{"preco": null}` deixa a excursão como "sob consulta". Qualquer campo fora da lista permitida (`titulo`, `id`...) faz a requisição inteira ser recusada.

## Segurança

- **HTTPS obrigatório.** Pedido à API por HTTP leva 400 sem nenhum dado; as páginas redirecionam para HTTPS. O servidor aceita só TLS 1.3 e 1.2. Em produção entra HSTS.
- **Dado interno não vaza.** A rota pública devolve um record sem os campos internos. Das vagas o cliente só vê "Últimos lugares" ou "Esgotada".
- **Senha.** Guardada com PBKDF2-HMAC-SHA256, 600 mil iterações e sal aleatório (recomendação atual da OWASP). Hash antigo é refeito no próximo login. Usuário que não existe e senha errada dão a mesma resposta no mesmo tempo, para não dar pista de quais logins existem.
- **Token.** JWT assinado com HMAC-SHA256 (Spring Security), com emissor, público e validade de 2 horas conferidos. Trocar a senha invalida na hora todos os tokens anteriores.
- **Força bruta.** 5 tentativas de login (e de troca de senha) por minuto por IP, 120 requisições por minuto no geral, com `Retry-After`. Corpo de no máximo 64 KB, inclusive quando chega em partes.
- **Entrada validada no servidor.** Tipo, tamanho e faixa de cada campo, com a mensagem de erro por campo. O JPA usa consultas parametrizadas e a busca trata `%` e `_` como texto. O banco também tem `CHECK` em tipo, preço e vagas.
- **Segredos fora do Git.** Senha do banco, chave do JWT e senha inicial ficam em `%USERPROFILE%\.sol-api` (legível só pelo usuário) ou em variáveis de ambiente no servidor.
- **Menor privilégio.** A API conecta como `sol_app`, que não é administrador do PostgreSQL. O servidor só entrega `index.html`, `css/`, `js/`, `assets/` e `painel/`. Na VPS roda com um usuário de sistema sem shell.
- **Navegador.** `Content-Security-Policy`, `X-Frame-Options`, `X-Content-Type-Options`, `Referrer-Policy` e `Permissions-Policy`.
- **Erros.** Respostas de erro em JSON sem stack trace e sem versão do servidor.
- **Log.** Login recusado, troca de senha e cada alteração (quem, qual excursão, quais campos) vão para o log, sem caracteres de controle.
- **LGPD/RGPD.** O servidor não guarda nome nem telefone de cliente. A reserva continua sendo feita no WhatsApp.

## Pastas

```
sol/
├── index.html, css/, js/   site (HTML, CSS e JavaScript, sem build)
├── data/excursoes.json     carga inicial do banco e reserva para quando não há servidor
├── painel/                 painel da Solange
├── assets/                 fotos, vídeos de depoimento, logo
├── deploy/                 Nginx, systemd e guias da VPS
└── api/                    projeto Maven (Java 21)
    ├── sol-api/            servidor Spring Boot: publico/, admin/, excursao/, seguranca/, erro/, site/, config/
    │   └── src/main/resources/db/migration/   tabelas (Flyway)
    ├── sol-cli/            cliente de terminal (java.net.http, sem framework)
    ├── db/criar-banco.sql  cria o usuário sol_app e o banco
    ├── configurar.ps1      configuração local (certificado, banco, segredos)
    └── mvnw.cmd            Maven wrapper
```

## Onde mexer

- **WhatsApp:** `PHONES` no começo de `js/main.js` (só dígitos, com código do país). Os números que aparecem na tela estão no `index.html`.
- **Mensagens prontas:** `MSG_GENERAL`, `msgService` e as funções da cotação e da documentação, em `js/main.js`.
- **Cores:** variáveis no topo de `css/style.css` (`--navy-800`, `--gold`, `--paper`).
- **Destinos do globo:** lista `DESTS` em `js/main.js`.
- **Excursões:** com o servidor no ar, preço, vagas e visibilidade se mudam pelo painel. Texto, roteiro e fotos ainda ficam em `data/excursoes.json`.

## Publicar na VPS

O site roda numa VPS (Ubuntu, Nginx). O guia [deploy/PASSO-A-PASSO.md](deploy/PASSO-A-PASSO.md) leva o servidor Java e o PostgreSQL para lá, com HTTPS do Let's Encrypt e o Nginx como proxy reverso. A pasta `deploy/` tem a configuração do Nginx, o serviço do systemd e o modelo do arquivo de segredos (sem valores).

Depois de configurada, a publicação é automática: a cada mudança na `main`, o GitHub Actions compila e testa o servidor e entra na VPS para rodar `git pull`, com uma chave que só consegue fazer isso. A configuração está em [deploy/PUBLICACAO-AUTOMATICA.md](deploy/PUBLICACAO-AUTOMATICA.md).

## Publicar o site no GitHub Pages

Settings → Pages → branch `main`, pasta `/ (root)`. Fica em https://marcosjaco.github.io/sol/ (sem o servidor, só a parte estática).

## Créditos

Fotos de Fátima, Berlengas e Saara: [Unsplash](https://unsplash.com/license). As outras são da Solange e de clientes, usadas com autorização.

Globo feito com [d3](https://d3js.org/), [topojson-client](https://github.com/topojson/topojson-client) e [world-atlas](https://github.com/topojson/world-atlas). Fontes: Bricolage Grotesque, Manrope, JetBrains Mono e Caveat (Google Fonts).

## Contato da agência

WhatsApp Brasil [+55 (62) 9488-9374](https://wa.me/556294889374) · WhatsApp Portugal [+351 961 425 870](https://wa.me/351961425870) · Instagram [@sol.voltaaomundo](https://www.instagram.com/sol.voltaaomundo/)
