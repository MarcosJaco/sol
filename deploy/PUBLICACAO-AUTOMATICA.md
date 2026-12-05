# Publicação automática (GitHub Actions)

Com isto configurado, cada mudança que entra na `main` vai sozinha para a VPS, sem ninguém precisar entrar no servidor. O arquivo que faz isso é [.github/workflows/publicar.yml](../.github/workflows/publicar.yml). Ele tem duas etapas:

1. **compilar:** roda em todo push e pull request. Compila o servidor e o cliente de terminal e confere se o `data/excursoes.json` é válido. Se falhar, nada é publicado.
2. **publicar:** só quando a `main` muda. Entra na VPS por SSH e roda `git pull`.

```
push na main ──► GitHub compila ──► SSH com a chave do robô ──► VPS roda só: cd /var/www/sol && git pull --ff-only
```

O robô usa uma chave só dele, com três travas:

- **Presa a um comando.** No `authorized_keys`, a chave vem com `command="..."`. Seja qual for o comando que alguém peça com ela, a VPS roda o `git pull` e desconecta. Sem terminal, sem túnel, sem cópia de arquivo (`restrict`). Se a chave vazar do GitHub, ela só serve para atualizar o site com o que já está na `main`.
- **Identidade da VPS conferida.** O GitHub guarda a chave pública do servidor (`known_hosts`). Se um dia responder outra máquina no lugar da VPS, a conexão para em vez de seguir.
- **Só a `main` usa a chave.** Os segredos ficam num ambiente (`producao`) que só aceita a branch `main`. Um workflow alterado em outra branch não consegue ler a chave.

Faça um passo por vez, como no outro guia.

---

## Passo 1: gerar a chave do robô (no seu PC)

```powershell
ssh-keygen -t ed25519 -C "github-actions-sol" -f $HOME\.ssh\sol_deploy
```

Quando pedir a passphrase, **aperte Enter duas vezes** (sem passphrase). Aqui é de propósito: o robô não tem como digitar senha. A proteção dessa chave é a trava do Passo 2.

Isso cria dois arquivos: `sol_deploy` (privada, vai para o GitHub) e `sol_deploy.pub` (pública, vai para a VPS). A sua chave pessoal (`id_ed25519`) não muda.

Mostre a pública e copie a linha inteira:

```powershell
Get-Content $HOME\.ssh\sol_deploy.pub
```

---

## Passo 2: autorizar a chave na VPS, presa ao `git pull`

Entre na VPS normalmente e cole a linha copiada entre as aspas simples:

```bash
CHAVE='ssh-ed25519 AAAA... github-actions-sol'
echo "restrict,command=\"cd /var/www/sol && git pull --ff-only\" $CHAVE" >> ~/.ssh/authorized_keys
tail -1 ~/.ssh/authorized_keys
```

A última linha tem que começar com `restrict,command="cd /var/www/sol && git pull --ff-only" ssh-ed25519`.

Ainda na VPS, pegue a identidade do servidor (troque `IP_DA_VPS` pelo IP) e guarde a linha que aparecer para o Passo 4:

```bash
echo "IP_DA_VPS $(cut -d' ' -f1,2 /etc/ssh/ssh_host_ed25519_key.pub)"
```

---

## Passo 3: testar a trava (no seu PC)

```powershell
ssh -i $HOME\.ssh\sol_deploy -o IdentitiesOnly=yes ubuntu@IP_DA_VPS
```

Tem que aparecer `Already up to date.` (ou `Já está atualizado.`) e a conexão fecha sozinha, sem abrir terminal.

Se aparecer `fatal: Not possible to fast-forward`, a VPS ainda está com o histórico antigo da `main`: rode antes o comando do Passo 2 do [PASSO-A-PASSO.md](PASSO-A-PASSO.md) (`git reset --hard origin/main`).

Agora tente mandar outro comando:

```powershell
ssh -i $HOME\.ssh\sol_deploy -o IdentitiesOnly=yes ubuntu@IP_DA_VPS "ls /etc"
```

Tem que aparecer **a mesma coisa**: o `ls` é ignorado e a VPS roda só o `git pull`. **Tire print desse teste**, ele entra no Apêndice B do relatório.

---

## Passo 4: guardar os segredos no GitHub

No repositório: **Settings → Environments → New environment**, nome `producao`.

1. Em **Deployment branches and tags**, escolha **Selected branches and tags** e adicione a regra `main`.
2. Em **Environment secrets**, clique em **Add environment secret** para cada um:

| Nome | Valor |
|---|---|
| `VPS_HOST` | o IP da VPS |
| `VPS_USUARIO` | `ubuntu` |
| `VPS_KNOWN_HOSTS` | a linha do Passo 2 (`IP ssh-ed25519 AAAA...`) |
| `VPS_CHAVE` | o conteúdo da chave privada (comando abaixo) |

Para copiar a chave privada sem abrir o arquivo:

```powershell
Get-Content $HOME\.ssh\sol_deploy -Raw | Set-Clipboard
```

Cole no campo do `VPS_CHAVE` (tem que ir desde `-----BEGIN OPENSSH PRIVATE KEY-----` até `-----END OPENSSH PRIVATE KEY-----`). Depois limpe a área de transferência:

```powershell
Set-Clipboard -Value " "
```

Se o histórico da área de transferência estiver ligado (Win+V), apague o item de lá também.

---

## Passo 5: apagar a chave privada do PC

Ela agora só precisa existir no GitHub. Se um dia for preciso, gera-se outra.

```powershell
Remove-Item $HOME\.ssh\sol_deploy, $HOME\.ssh\sol_deploy.pub
```

---

## Passo 6: ver funcionando

Na próxima vez que algo entrar na `main` (o merge do pull request do Projeto Integrador, por exemplo), abra a aba **Actions** do repositório. A execução **Compilar e publicar** tem que ficar verde nas duas etapas. Dá para rodar na mão também: **Actions → Compilar e publicar → Run workflow**, escolhendo a `main`.

Na VPS, confira que o site está no último commit:

```bash
cd /var/www/sol && git log -1 --oneline
```

Se a etapa **publicar** mostrar o aviso "Secrets da VPS ainda não configurados", falta algum dos quatro segredos.

---

## O que o robô não faz

- **Não publica o servidor Java.** Ele só atualiza os arquivos. Quando o código em `api/` muda, a execução mostra um aviso amarelo, e aí é preciso repetir o Passo 5 do [PASSO-A-PASSO.md](PASSO-A-PASSO.md) e reiniciar o serviço. Automatizar isso exigiria dar ao robô permissão de root, o que desfaz a trava.
- **Não mexe no banco.** Preço, vagas e visibilidade continuam pelo painel.

## Se a chave vazar ou não for mais usada

Na VPS, apague a linha da chave:

```bash
sed -i '/github-actions-sol/d' ~/.ssh/authorized_keys
```

E no GitHub apague o segredo `VPS_CHAVE` (Settings → Environments → producao).
