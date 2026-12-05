# Colocar o servidor Java e o HTTPS na VPS

Continuação do deploy da VPS. Hoje o Nginx entrega os arquivos do site direto, por HTTP. No fim deste guia fica assim:

```
visitante ──HTTPS──► Nginx (porta 443) ──► sol-api.jar em 127.0.0.1:5000 ──► PostgreSQL em 127.0.0.1:5432
                     só ele fala com a internet    invisível de fora           invisível de fora
```

O firewall continua igual (22, 80 e 443). O servidor Java e o banco escutam só dentro da própria máquina, então não precisam de porta nova.

Faça **um passo por vez** e só siga quando a conferência do passo der certo.

Toda vez que abrir uma sessão SSH na VPS, comece guardando o domínio numa variável:

```bash
DOMINIO=solvoltaaomundo.com.br
```

Os comandos da VPS usam `$DOMINIO`. O endereço com `www` também funciona e leva para o endereço sem `www`.

---

## Passo 0: o domínio apontando para a VPS

O Let's Encrypt só emite certificado para um nome, então o site precisa de um domínio. O da agência é `solvoltaaomundo.com.br`, registrado no Registro.br, que também cuida do DNS dele.

1. Entre em https://registro.br, abra o domínio `solvoltaaomundo.com.br` e clique em **Editar zona** (na seção DNS).
2. Crie dois registros, os dois apontando para o IP da VPS:

   | Tipo | Nome | Valor |
   |---|---|---|
   | A | (vazio) | IP da VPS |
   | A | www | IP da VPS |

3. Salve. Se a VPS também tiver IPv6, crie os mesmos dois registros com tipo **AAAA** e o IPv6 dela; se não tiver, não crie (um AAAA errado faz o certificado falhar).

**Conferir** (no PowerShell do seu PC):

```powershell
nslookup solvoltaaomundo.com.br 1.1.1.1
nslookup www.solvoltaaomundo.com.br 1.1.1.1
```

Os dois têm que mostrar o IP da VPS. No Registro.br costuma levar de 5 minutos a 2 horas; não siga para o Passo 1 antes disso, porque o Certbot precisa achar a VPS pelo nome.

---

## Passo 1: HTTPS no site que já está no ar

Primeiro o HTTPS, ainda com o site estático. Assim nada quebra no meio do caminho.

1. Diga ao Nginx qual é o nome do site:

   ```bash
   sudo sed -i "s/server_name _;/server_name $DOMINIO www.$DOMINIO;/" /etc/nginx/sites-available/sol
   sudo nginx -t && sudo systemctl reload nginx
   ```

2. Instale o Certbot e peça o certificado:

   ```bash
   sudo apt install certbot python3-certbot-nginx -y
   sudo certbot --nginx -d $DOMINIO -d www.$DOMINIO
   ```

   Ele pergunta um e-mail (para avisos de vencimento) e pede para aceitar os termos. Um certificado só vale para os dois nomes. No fim, ele mesmo ajusta o Nginx e liga o redirecionamento de HTTP para HTTPS.

3. Teste a renovação automática (o certificado vale 90 dias e renova sozinho):

   ```bash
   sudo certbot renew --dry-run
   ```

**Conferir:** abra `https://solvoltaaomundo.com.br` no navegador. Tem que aparecer o cadeado, sem aviso.

**Conceito:** o certificado prova que o servidor é mesmo o dono do domínio, e o TLS cifra tudo o que passa entre o navegador e a VPS. Sem ele, qualquer um no caminho (Wi-Fi público, provedor) lê e altera o tráfego.

---

## Passo 2: trazer o código novo

No GitHub, aprove o pull request do Projeto Integrador (ele leva o servidor Java, o painel e estes arquivos para a `main`). Depois, na VPS:

```bash
cd /var/www/sol && git status --short && git fetch && git reset --hard origin/main
```

Desta vez é `reset` e não `pull`: em 05/12/2026 o histórico da `main` foi reescrito (só as mensagens dos commits mudaram), e o `git pull` recusaria. O `git status --short` vem antes para mostrar se há algo alterado à mão na VPS; se não aparecer nada, pode seguir. Das próximas vezes, `git pull` volta a funcionar normalmente.

**Conferir:** `ls /var/www/sol` mostra as pastas `api`, `painel` e `deploy`.

---

## Passo 3: Java, usuário do serviço e arquivo de segredos

Instale só o necessário para **rodar** Java (o JRE, sem compilador e sem interface gráfica):

```bash
sudo apt install openjdk-21-jre-headless -y
java -version
```

Tem que aparecer `openjdk version "21...`.

O servidor vai rodar com um usuário próprio, sem senha, sem pasta pessoal e sem poder abrir um terminal. Se alguém um dia explorar uma falha nele, fica preso a esse usuário.

```bash
sudo useradd --system --no-create-home --shell /usr/sbin/nologin solapi
sudo mkdir -p /etc/sol-api /opt/sol-api
```

Agora gere os segredos. Eles são sorteados pelo próprio servidor e ficam num arquivo que só o root lê:

```bash
SENHA_DB=$(openssl rand -hex 24)
JWT=$(openssl rand -hex 32)
SENHA_SOL=$(openssl rand -base64 12)

sudo tee /etc/sol-api/sol-api.env > /dev/null <<EOF
SPRING_PROFILES_ACTIVE=producao
SOL_SITE_RAIZ=/var/www/sol
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/sol_viagens
SPRING_DATASOURCE_USERNAME=sol_app
SPRING_DATASOURCE_PASSWORD=$SENHA_DB
SOL_JWT_CHAVE=$JWT
SOL_ADMIN_USUARIO=solange
SOL_ADMIN_SENHA_INICIAL=$SENHA_SOL
EOF

sudo chmod 600 /etc/sol-api/sol-api.env
echo "Senha inicial do painel: $SENHA_SOL"
```

**Anote a senha inicial do painel no seu gerenciador de senhas.** É ela que a Solange usa no primeiro login; depois ela troca pelo botão "Senha" do painel.

**Não feche o terminal ainda:** o Passo 4 usa a variável `SENHA_DB`.

**Conferir:**

```bash
sudo ls -l /etc/sol-api/sol-api.env
```

Tem que aparecer `-rw-------` e dono `root`.

**Conceito:** segredo nunca vai para o Git. O modelo sem valores está em `deploy/sol-api.env.exemplo`; o arquivo de verdade só existe na VPS. O `SPRING_PROFILES_ACTIVE=producao` liga as configurações da VPS (`application-producao.properties`): porta 5000 só em `127.0.0.1`, HTTPS por conta do Nginx e o cabeçalho HSTS.

---

## Passo 4: PostgreSQL

```bash
sudo apt install postgresql -y
sudo -u postgres psql -v usuario=sol_app -v senha="$SENHA_DB" -v banco=sol_viagens -f /var/www/sol/api/db/criar-banco.sql
```

O script cria o usuário `sol_app`, que só é dono do próprio banco e não é administrador do PostgreSQL (menor privilégio).

**Conferir:**

```bash
sudo ss -tlnp | grep 5432
```

Tem que aparecer só `127.0.0.1:5432` (e talvez `[::1]:5432`), nunca `0.0.0.0`. Ou seja, o banco não aceita conexão de fora.

> Se você fechou o terminal e perdeu a `SENHA_DB`, recupere do arquivo:
> `SENHA_DB=$(sudo grep -oP '^SPRING_DATASOURCE_PASSWORD=\K.*' /etc/sol-api/sol-api.env)`

---

## Passo 5: compilar o servidor (no seu PC) e mandar para a VPS

No PowerShell, na pasta `sol` do repositório:

```powershell
api\mvnw.cmd -f api\pom.xml clean package
scp api\sol-api\target\sol-api.jar ubuntu@IP_DA_VPS:~/sol-api.jar
```

O Maven compila, roda os testes e gera um arquivo só, `sol-api.jar`, com o servidor e as bibliotecas dentro. A VPS só precisa do Java instalado no Passo 3.

Na VPS, copie para o lugar definitivo:

```bash
sudo install -o root -g root -m 644 ~/sol-api.jar /opt/sol-api/sol-api.jar
rm ~/sol-api.jar
```

O arquivo fica do root: o `solapi` consegue ler e rodar, mas não consegue alterar.

**Conferir:** `ls -l /opt/sol-api/sol-api.jar` mostra `-rw-r--r-- root root`.

---

## Passo 6: ligar o serviço

```bash
sudo cp /var/www/sol/deploy/sol-api.service /etc/systemd/system/
sudo systemctl daemon-reload
sudo systemctl enable --now sol-api
sudo systemctl status sol-api --no-pager
```

Tem que aparecer `active (running)`. Para ver o que o servidor escreveu:

```bash
sudo journalctl -u sol-api -n 30 --no-pager
```

Na primeira vez ele cria as tabelas (com o Flyway), importa as excursões e cria o login da Solange. O Java leva uns 10 segundos para subir: se o `curl` abaixo falhar logo de cara, espere um pouco e repita.

**Conferir:**

```bash
curl -s -o /dev/null -w '%{http_code}\n' http://127.0.0.1:5000/api/excursoes
curl -s -H "X-Forwarded-Proto: https" http://127.0.0.1:5000/api/excursoes | head -c 300; echo
```

O primeiro tem que dar **400**: o servidor recusa a API sem HTTPS. O segundo finge que a conexão veio do Nginx por HTTPS e devolve o JSON das excursões.

Depois do primeiro login funcionar, apague a senha inicial do arquivo (ela só é usada quando ainda não existe nenhum login):

```bash
sudo sed -i '/^SOL_ADMIN_SENHA_INICIAL=/d' /etc/sol-api/sol-api.env
sudo systemctl restart sol-api
```

---

## Passo 7: Nginx repassando para o servidor Java

Guarde a configuração atual e troque pela nova:

```bash
sudo cp /etc/nginx/sites-available/sol ~/nginx-sol-antes.conf
sudo sed "s/SEU_DOMINIO/$DOMINIO/g" /var/www/sol/deploy/nginx-sol.conf | sudo tee /etc/nginx/sites-available/sol > /dev/null
sudo nginx -t && sudo systemctl reload nginx
```

Se o `nginx -t` reclamar, volte a anterior com `sudo cp ~/nginx-sol-antes.conf /etc/nginx/sites-available/sol` e me mande o erro.

**Conceito:** isso é um **proxy reverso**. O Nginx cuida do HTTPS e repassa cada pedido para o servidor Java, avisando por cabeçalho (`X-Forwarded-Proto`) que a conexão chegou cifrada e qual é o IP real do visitante. Agora quem decide o que pode ser entregue é o servidor Java: código-fonte, README e scripts deixam de ser acessíveis.

---

## Passo 8: conferir tudo (e tirar os prints para o relatório)

No PowerShell do seu PC:

```powershell
curl.exe -sI http://solvoltaaomundo.com.br/
curl.exe -sI https://www.solvoltaaomundo.com.br/
curl.exe -s https://solvoltaaomundo.com.br/api/excursoes
curl.exe -s -o NUL -w "%{http_code}`n" https://solvoltaaomundo.com.br/README.md
curl.exe -sI https://solvoltaaomundo.com.br/ | findstr /i "strict content-security x-frame server"
java -jar api\sol-cli\target\sol-cli.jar orcamento warner 2 1 --servidor https://solvoltaaomundo.com.br
```

| O que testar | Esperado |
|---|---|
| HTTP | `301` para `https://` |
| `https://www.` | `301` para o endereço sem `www` |
| `/api/excursoes` | JSON sem `custoPorPessoa`, `fornecedor` nem números de vagas |
| `/README.md` | `404` (antes dava 200) |
| Cabeçalhos | `Strict-Transport-Security`, `Content-Security-Policy`, `X-Frame-Options`; `Server: nginx` sem versão |
| Cliente de terminal | orçamento de 825 € e a linha com a versão do TLS |

Na VPS:

```bash
sudo ss -tlnp | grep -E ':5000|:5432'
sudo ufw status
```

5000 e 5432 só em `127.0.0.1`; o firewall continua com 22, 80 e 443.

Abra também `https://solvoltaaomundo.com.br/painel` e entre com o usuário `solange` e a senha inicial. Esses prints servem para as Figuras 2 a 4 do relatório e para o Apêndice B.

Opcional: teste o HTTPS em https://www.ssllabs.com/ssltest/ (a nota esperada é A).

---

## Depois: como atualizar

- **Mudou só o site** (HTML, CSS, JS, imagens): `cd /var/www/sol && git pull`. Não precisa reiniciar nada. Com a [publicação automática](PUBLICACAO-AUTOMATICA.md) configurada, nem isso: o GitHub faz sozinho a cada mudança na `main`.
- **Mudou o servidor Java** (pasta `api/`): repita o Passo 5 e rode `sudo systemctl restart sol-api`.
- **Preço, vagas e visibilidade:** a Solange muda pelo painel. O `data/excursoes.json` só é lido na primeira vez, para encher o banco vazio.

## Ainda falta (próximos passos)

- Cópia de segurança diária do banco (`pg_dump` agendado).
- Publicação automática pelo GitHub Actions: o workflow já está no repositório, falta seguir [PUBLICACAO-AUTOMATICA.md](PUBLICACAO-AUTOMATICA.md).
