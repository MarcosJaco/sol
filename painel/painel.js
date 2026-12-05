/* Painel da Solange
 * Cliente da área protegida da API: login (POST /api/admin/login), lista com dados internos
 * (GET /api/admin/excursoes), edição (PATCH /api/admin/excursoes/{id}) e troca de senha (POST /api/admin/senha).
 * O token JWT fica só na memória desta página: fechar ou recarregar encerra a sessão.
 */
(() => {
  'use strict';

  const $ = (s, r = document) => r.querySelector(s);
  const $$ = (s, r = document) => [...r.querySelectorAll(s)];
  const API = '../api';
  const TIPOS = { 'bate-e-volta': 'Bate e volta', 'fim-de-semana': 'Fim de semana', internacional: 'Internacional' };

  let token = null;
  let usuario = '';
  let expiraTimer = 0;
  let dados = [];

  const esc = s => String(s == null ? '' : s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const eur = v => new Intl.NumberFormat('pt-PT', { style: 'currency', currency: 'EUR', maximumFractionDigits: Number.isInteger(+v) ? 0 : 2 }).format(v);
  const num = v => (v == null ? '' : String(v).replace('.', ','));
  const cap = s => s.charAt(0).toUpperCase() + s.slice(1);

  /* ------------------------------------------------------------ comunicação com a API */

  class ApiError extends Error {
    constructor(status, title, errors) { super(title); this.status = status; this.errors = errors || {}; }
  }

  async function api(method, rota, body) {
    const headers = { Accept: 'application/json' };
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    if (token) headers.Authorization = `Bearer ${token}`;
    let r;
    try {
      r = await fetch(API + rota, { method, headers, body: body === undefined ? undefined : JSON.stringify(body), cache: 'no-store', credentials: 'omit' });
    } catch {
      throw new ApiError(0, 'Sem conexão com o servidor. Confira a internet e tente de novo.');
    }
    if (r.status === 204) return null;
    let data = null;
    try { data = await r.json(); } catch { /* resposta sem JSON */ }
    if (!r.ok) {
      if (r.status === 401 && token) sair('Sua sessão terminou. Entre de novo.');
      if (r.status === 429) throw new ApiError(429, 'Muitas tentativas seguidas. Espere um minuto e tente de novo.');
      if ((r.status === 404 || r.status === 405) && !data) throw new ApiError(r.status, 'O painel só funciona com o servidor da agência no ar.');
      throw new ApiError(r.status, (data && data.title) || `Erro ${r.status}`, data && data.errors);
    }
    return data;
  }

  function busy(btn, on, label) {
    if (on) { btn.dataset.txt = btn.textContent; btn.textContent = label; btn.classList.add('is-busy'); btn.disabled = true; }
    else { btn.textContent = btn.dataset.txt || btn.textContent; btn.classList.remove('is-busy'); btn.disabled = false; }
  }

  let toastTimer = 0;
  function toast(msg, erro = false) {
    const t = $('#toast');
    t.textContent = msg;
    t.classList.toggle('is-error', erro);
    t.classList.add('is-on');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => t.classList.remove('is-on'), erro ? 4500 : 2600);
  }

  /* ------------------------------------------------------------ login e sessão */

  $('#loginForm').addEventListener('submit', async e => {
    e.preventDefault();
    const f = e.currentTarget, btn = $('button[type="submit"]', f), msg = $('#loginMsg');
    const u = f.usuario.value.trim(), s = f.senha.value;
    if (!u || !s) { msg.textContent = 'Preencha usuário e senha.'; (u ? f.senha : f.usuario).focus(); return; }
    msg.textContent = '';
    busy(btn, true, 'Entrando…');
    try {
      const r = await api('POST', '/admin/login', { usuario: u, senha: s });
      token = r.token;
      usuario = r.usuario || u;
      f.senha.value = '';
      agendarExpiracao(r.expiraEm);
      await entrar();
    } catch (err) {
      msg.textContent = err.message;
      f.senha.value = '';
      f.senha.focus();
      f.classList.remove('shake'); void f.offsetWidth; f.classList.add('shake');
    } finally {
      busy(btn, false);
    }
  });

  function agendarExpiracao(iso) {
    clearTimeout(expiraTimer);
    const ms = Date.parse(iso) - Date.now() - 5000;
    expiraTimer = setTimeout(() => sair('A sessão de 2 horas terminou. Entre de novo.'), Math.max(ms, 0));
  }

  async function entrar() {
    $('#login').hidden = true;
    $('#app').hidden = false;
    $('#ola').textContent = `Olá, ${cap(usuario)}!`;
    $('#hoje').textContent = new Date().toLocaleDateString('pt-PT', { weekday: 'long', day: 'numeric', month: 'long' });
    window.scrollTo(0, 0);
    await carregar();
  }

  function sair(motivo) {
    token = null;
    usuario = '';
    dados = [];
    clearTimeout(expiraTimer);
    $('#cards').innerHTML = '';
    $('#stats').innerHTML = '';
    if ($('#dlgSenha').open) $('#dlgSenha').close();
    $('#app').hidden = true;
    $('#login').hidden = false;
    $('#loginMsg').textContent = motivo || '';
    $('#loginForm').senha.focus();
  }

  $('#btnSair').addEventListener('click', () => {
    if (algumaEdicaoPendente() && !confirm('Há alterações não salvas. Sair mesmo assim?')) return;
    sair();
  });

  window.addEventListener('beforeunload', e => { if (token && algumaEdicaoPendente()) e.preventDefault(); });

  /* ------------------------------------------------------------ lista */

  async function carregar() {
    const ul = $('#cards');
    ul.innerHTML = '<li class="skeleton"></li><li class="skeleton"></li>';
    try {
      dados = await api('GET', '/admin/excursoes');
      ul.innerHTML = '';
      dados.forEach((x, i) => ul.appendChild(criarCartao(x, i)));
      pintarResumo();
    } catch (err) {
      if (!token) return;
      ul.innerHTML = '';
      toast(err.message, true);
    }
  }

  function pintarResumo() {
    const noSite = dados.filter(x => x.ativa).length;
    const ultimos = dados.filter(x => x.ativa && x.situacao === 'ultimos-lugares').length;
    const esgotadas = dados.filter(x => x.ativa && x.situacao === 'esgotada').length;
    const reservas = dados.filter(x => x.vagasTotais).reduce((s, x) => s + x.vagasReservadas, 0);
    const itens = [`<li><b>${noSite}</b>de ${dados.length} no site</li>`];
    if (ultimos) itens.push(`<li><b>${ultimos}</b>com últimos lugares</li>`);
    if (esgotadas) itens.push(`<li><b>${esgotadas}</b>esgotada${esgotadas > 1 ? 's' : ''}</li>`);
    if (reservas) itens.push(`<li><b>${reservas}</b>lugares reservados</li>`);
    $('#stats').innerHTML = itens.join('');
  }

  function criarCartao(x, i) {
    const li = document.createElement('li');
    li.className = 'card';
    li.style.setProperty('--i', i);
    const foto = /^assets\/[\w./-]+$/.test(x.foto || '') ? `../${x.foto}` : '';
    const fid = `f-${x.id}`;
    li.innerHTML = `
      <div class="card__head">
        <div class="card__photo">${foto ? `<img src="${esc(foto)}" alt="" loading="lazy" width="84" height="84">` : ''}</div>
        <div class="card__title">
          <h3>${esc(x.titulo)}</h3>
          <p class="card__meta">${esc(TIPOS[x.tipo] || x.tipo)}${x.duracao && x.duracao !== TIPOS[x.tipo] ? ` · ${esc(x.duracao)}` : ''}</p>
          <div class="pills" data-pills></div>
        </div>
      </div>
      <div class="card__nums" data-nums></div>
      <div class="quick">
        <div class="quick__info">
          <div class="quick__label"><span data-qlabel></span><span class="quick__saved" data-saved><svg class="i" aria-hidden="true"><use href="#i-check"/></svg>Salvo</span></div>
          <div class="bar" data-bar><i></i></div>
        </div>
        <div class="stepper" data-stepper role="group" aria-label="Lugares reservados em ${esc(x.titulo)}">
          <button type="button" data-d="-1" aria-label="Menos uma reserva"><svg class="i" aria-hidden="true"><use href="#i-minus"/></svg></button>
          <button type="button" data-d="1" aria-label="Mais uma reserva"><svg class="i" aria-hidden="true"><use href="#i-plus"/></svg></button>
        </div>
      </div>
      <button class="card__toggle" type="button" aria-expanded="false" aria-controls="${fid}">
        <svg class="i" aria-hidden="true"><use href="#i-edit"/></svg><span>Editar detalhes</span></button>
      <div class="edit" id="${fid}">
        <div>
          <form novalidate>
            <h4>No site</h4>
            <label class="switch"><span><b>Mostrar no site</b><small>Desligado, a excursão some para os clientes.</small></span>
              <input type="checkbox" name="ativa" role="switch"></label>
            <div class="field money" data-f="preco"><span>Preço por adulto</span>
              <input name="preco" inputmode="decimal" autocomplete="off" placeholder="Ex.: 330"></div>
            <label class="check"><input type="checkbox" name="sobConsulta"> Sob consulta (sem preço no site)</label>
            <div class="grid2">
              <div class="field" data-f="vagasTotais"><span>Vagas totais</span>
                <input name="vagasTotais" inputmode="numeric" autocomplete="off" placeholder="Sem controle"></div>
              <div class="field" data-f="vagasReservadas"><span>Já reservadas</span>
                <input name="vagasReservadas" inputmode="numeric" autocomplete="off"></div>
            </div>
            <p class="preview" data-preview></p>

            <h4 class="internal"><svg class="i" aria-hidden="true"><use href="#i-lock"/></svg>Só para você</h4>
            <div class="field money" data-f="custoPorPessoa"><span>Custo por pessoa</span>
              <input name="custoPorPessoa" inputmode="decimal" autocomplete="off" placeholder="Opcional"></div>
            <div class="field" data-f="fornecedor"><span>Fornecedor</span>
              <input name="fornecedor" maxlength="120" autocomplete="off"></div>
            <div class="field" data-f="contatoFornecedor"><span>Contato do fornecedor</span>
              <input name="contatoFornecedor" maxlength="80" autocomplete="off"></div>
            <div class="field" data-f="observacoesInternas"><span>Observações</span>
              <textarea name="observacoesInternas" maxlength="500" rows="3"></textarea></div>
            <p class="msg" data-msg role="alert"></p>
            <div class="edit__actions">
              <button class="btn btn--ghost" type="button" data-cancel>Cancelar</button>
              <button class="btn btn--gold" type="submit" data-save disabled>Salvar alterações</button>
            </div>
          </form>
        </div>
      </div>`;

    li._x = x;
    const form = $('form', li), edit = $('.edit', li), toggle = $('.card__toggle', li);
    edit.inert = true;

    const abrir = on => {
      li.classList.toggle('is-open', on);
      toggle.setAttribute('aria-expanded', String(on));
      $('span', toggle).textContent = on ? 'Fechar edição' : 'Editar detalhes';
      edit.inert = !on;
      if (on) setTimeout(() => form.preco.focus({ preventScroll: true }), 250);
    };
    li._abrir = abrir;
    toggle.addEventListener('click', () => {
      if (li.classList.contains('is-open') && pendente(li) && !confirm('Descartar as alterações desta excursão?')) return;
      if (li.classList.contains('is-open')) preencher(li, li._x);
      abrir(!li.classList.contains('is-open'));
    });

    form.addEventListener('input', () => atualizarForm(li));
    form.addEventListener('submit', e => { e.preventDefault(); salvar(li); });
    $('[data-cancel]', li).addEventListener('click', () => { preencher(li, li._x); abrir(false); });

    ligarReservaRapida(li);
    pintar(li, x);
    preencher(li, x);
    return li;
  }

  /** Atualiza selos, números e a barra de vagas do cartão. */
  function pintar(li, x) {
    li._x = x;
    li.classList.toggle('is-hidden-site', !x.ativa);
    const pills = [x.ativa ? '<span class="pill pill--on">No site</span>' : '<span class="pill pill--off">Escondida</span>'];
    if (x.situacao === 'ultimos-lugares') pills.push('<span class="pill pill--last">Últimos lugares</span>');
    if (x.situacao === 'esgotada') pills.push('<span class="pill pill--full">Esgotada</span>');
    $('[data-pills]', li).innerHTML = pills.join('');

    const margem = x.margemPorPessoa;
    $('[data-nums]', li).innerHTML = `
      <div class="num"><span>Preço</span>${x.preco != null ? `<b>${eur(x.preco)}</b>` : '<b class="muted">Sob consulta</b>'}</div>
      <div class="num"><span>Custo</span>${x.custoPorPessoa != null ? `<b>${eur(x.custoPorPessoa)}</b>` : '<b class="muted">—</b>'}</div>
      <div class="num"><span>Margem</span>${margem != null ? `<b class="${margem < 0 ? 'neg' : ''}">${eur(margem)}</b>` : '<b class="muted">—</b>'}</div>`;

    const total = x.vagasTotais, res = x.vagasReservadas;
    const bar = $('[data-bar]', li), stepper = $('[data-stepper]', li);
    if (total) {
      const livres = Math.max(total - res, 0);
      $('[data-qlabel]', li).innerHTML = `${res} de ${total} reservadas <em>· ${livres === 0 ? 'nenhum lugar livre' : `${livres} livre${livres > 1 ? 's' : ''}`}</em>`;
      bar.hidden = false;
      bar.style.setProperty('--p', `${Math.min(100, (res / total) * 100)}%`);
      bar.classList.toggle('is-last', x.situacao === 'ultimos-lugares');
      bar.classList.toggle('is-full', x.situacao === 'esgotada');
      stepper.hidden = false;
      $('[data-d="-1"]', stepper).disabled = res <= 0;
      $('[data-d="1"]', stepper).disabled = res >= total;
    } else {
      $('[data-qlabel]', li).innerHTML = '<em>Sem limite de vagas. Para controlar, coloque o total em “Editar detalhes”.</em>';
      bar.hidden = true;
      stepper.hidden = true;
    }
  }

  /* ------------------------------------------------------------ reserva rápida (+/−) */

  function ligarReservaRapida(li) {
    let timer = 0, alvo = null;
    $$('[data-stepper] button', li).forEach(b => b.addEventListener('click', () => {
      const x = li._x;
      if (!x.vagasTotais) return;
      if (li.classList.contains('is-open') && pendente(li)) { toast('Salve ou cancele a edição antes de usar o + e o −.', true); return; }
      alvo = Math.min(x.vagasTotais, Math.max(0, (alvo ?? x.vagasReservadas) + Number(b.dataset.d)));
      pintar(li, { ...x, vagasReservadas: alvo, situacao: situacao(x.vagasTotais, alvo) });
      li._x = x;   // o valor salvo só muda quando o servidor confirmar
      clearTimeout(timer);
      timer = setTimeout(async () => {
        const valor = alvo;
        try {
          const novo = await api('PATCH', `/admin/excursoes/${encodeURIComponent(x.id)}`, { vagasReservadas: valor });
          alvo = null;
          atualizarDados(novo);
          pintar(li, novo);
          preencher(li, novo);
          const s = $('[data-saved]', li);
          s.classList.add('is-on');
          setTimeout(() => s.classList.remove('is-on'), 1600);
        } catch (err) {
          alvo = null;
          if (!token) return;
          pintar(li, li._x);
          toast(err.message, true);
        }
      }, 600);
    }));
  }

  // Mesma regra do servidor, usada só para a prévia instantânea.
  function situacao(total, reservadas) {
    if (!total) return null;
    const restantes = total - reservadas;
    return restantes <= 0 ? 'esgotada' : restantes <= 5 ? 'ultimos-lugares' : null;
  }

  /* ------------------------------------------------------------ formulário de edição */

  function preencher(li, x) {
    const f = $('form', li);
    f.ativa.checked = x.ativa;
    f.sobConsulta.checked = x.preco == null;
    f.preco.value = num(x.preco);
    f.custoPorPessoa.value = num(x.custoPorPessoa);
    f.vagasTotais.value = x.vagasTotais ?? '';
    f.vagasReservadas.value = x.vagasReservadas;
    f.fornecedor.value = x.fornecedor ?? '';
    f.contatoFornecedor.value = x.contatoFornecedor ?? '';
    f.observacoesInternas.value = x.observacoesInternas ?? '';
    limparErros(li);
    atualizarForm(li);
  }

  const dinheiro = s => {
    const t = s.trim().replace(/\s|€/g, '').replace(',', '.');
    if (t === '') return null;
    return /^\d+(\.\d{1,2})?$/.test(t) ? Number(t) : NaN;
  };
  const inteiro = s => {
    const t = s.trim();
    if (t === '') return null;
    return /^\d+$/.test(t) ? Number(t) : NaN;
  };
  const texto = s => (s.trim() === '' ? null : s.trim());

  /** Lê o formulário e valida no navegador (o servidor valida de novo). */
  function ler(li) {
    const f = $('form', li), v = {}, erros = {};
    v.ativa = f.ativa.checked;
    if (f.sobConsulta.checked) v.preco = null;
    else {
      v.preco = dinheiro(f.preco.value);
      if (v.preco === null) erros.preco = 'Informe o preço ou marque “Sob consulta”.';
      else if (Number.isNaN(v.preco) || v.preco > 100000) erros.preco = 'Use só números, por exemplo 330 ou 330,50.';
    }
    v.custoPorPessoa = dinheiro(f.custoPorPessoa.value);
    if (Number.isNaN(v.custoPorPessoa) || v.custoPorPessoa > 100000) erros.custoPorPessoa = 'Use só números, por exemplo 255.';
    v.vagasTotais = inteiro(f.vagasTotais.value);
    if (v.vagasTotais === 0) v.vagasTotais = null;
    if (Number.isNaN(v.vagasTotais) || v.vagasTotais > 1000) erros.vagasTotais = 'Número inteiro até 1000, ou vazio.';
    v.vagasReservadas = inteiro(f.vagasReservadas.value) ?? 0;
    if (Number.isNaN(v.vagasReservadas)) erros.vagasReservadas = 'Número inteiro.';
    else if (v.vagasTotais && v.vagasReservadas > v.vagasTotais) erros.vagasReservadas = 'Passa do total de vagas.';
    v.fornecedor = texto(f.fornecedor.value);
    v.contatoFornecedor = texto(f.contatoFornecedor.value);
    v.observacoesInternas = texto(f.observacoesInternas.value);
    return { v, erros };
  }

  /** Só os campos que mudaram (o servidor recebe um "merge patch"). */
  function diferencas(x, v) {
    const p = {};
    for (const k of Object.keys(v)) if (v[k] !== (x[k] ?? null) && !Number.isNaN(v[k])) p[k] = v[k];
    return p;
  }

  const pendente = li => Object.keys(diferencas(li._x, ler(li).v)).length > 0;
  const algumaEdicaoPendente = () => $$('.card.is-open').some(pendente);

  function atualizarForm(li) {
    const f = $('form', li), { v } = ler(li);
    f.preco.disabled = f.sobConsulta.checked;
    $('[data-save]', li).disabled = !pendente(li);

    // Prévia do que o cliente vai ver no site
    const prev = $('[data-preview]', li);
    if (!v.ativa) { prev.innerHTML = '<span>No site:</span> <b>escondida</b>'; return; }
    const sit = Number.isNaN(v.vagasTotais) || Number.isNaN(v.vagasReservadas) ? null : situacao(v.vagasTotais, v.vagasReservadas);
    const preco = v.preco == null ? 'Sob consulta' : Number.isNaN(v.preco) ? '…' : `desde ${eur(v.preco)}`;
    prev.innerHTML = `<span>No site:</span> <b>${esc(preco)}</b>${sit === 'ultimos-lugares' ? ' <span class="tag">Últimos lugares</span>' : sit === 'esgotada' ? ' <span class="tag tag--full">Esgotada</span>' : ''}`;
  }

  function limparErros(li) {
    $$('.field.has-error', li).forEach(el => { el.classList.remove('has-error'); const m = $('.field__err', el); m && m.remove(); });
    $('[data-msg]', li).textContent = '';
  }

  function mostrarErros(li, erros) {
    limparErros(li);
    let primeiro = null, geral = [];
    for (const [campo, msg] of Object.entries(erros)) {
      const el = $(`[data-f="${campo}"]`, li);
      const t = Array.isArray(msg) ? msg.join(' ') : msg;
      if (!el) { geral.push(t); continue; }
      el.classList.add('has-error');
      const m = document.createElement('span');
      m.className = 'field__err';
      m.textContent = t;
      el.appendChild(m);
      primeiro = primeiro || $('input, textarea', el);
    }
    if (geral.length) $('[data-msg]', li).textContent = geral.join(' ');
    primeiro && primeiro.focus();
  }

  async function salvar(li) {
    const { v, erros } = ler(li);
    if (Object.keys(erros).length) { mostrarErros(li, erros); return; }
    const patch = diferencas(li._x, v);
    if (!Object.keys(patch).length) return;
    const btn = $('[data-save]', li);
    busy(btn, true, 'Salvando…');
    try {
      const novo = await api('PATCH', `/admin/excursoes/${encodeURIComponent(li._x.id)}`, patch);
      atualizarDados(novo);
      pintar(li, novo);
      preencher(li, novo);
      li._abrir(false);
      toast(`${novo.titulo}: alterações salvas`);
    } catch (err) {
      if (!token) return;
      if (err.status === 400 && Object.keys(err.errors).length) mostrarErros(li, err.errors);
      else $('[data-msg]', li).textContent = err.message;
    } finally {
      busy(btn, false);
      atualizarForm(li);
    }
  }

  function atualizarDados(novo) {
    const i = dados.findIndex(d => d.id === novo.id);
    if (i >= 0) dados[i] = novo;
    pintarResumo();
  }

  /* ------------------------------------------------------------ trocar senha */

  const dlg = $('#dlgSenha'), senhaForm = $('#senhaForm');
  $('#btnSenha').addEventListener('click', () => { senhaForm.reset(); $('#senhaMsg').textContent = ''; dlg.showModal(); });
  $('#senhaCancelar').addEventListener('click', () => dlg.close());

  senhaForm.addEventListener('submit', async e => {
    e.preventDefault();
    const f = senhaForm, msg = $('#senhaMsg'), btn = $('button[type="submit"]', f);
    if (!f.senhaAtual.value) { msg.textContent = 'Digite a senha atual.'; f.senhaAtual.focus(); return; }
    if (f.novaSenha.value.length < 10) { msg.textContent = 'A nova senha precisa ter pelo menos 10 caracteres.'; f.novaSenha.focus(); return; }
    if (f.novaSenha.value !== f.confirma.value) { msg.textContent = 'As duas novas senhas não são iguais.'; f.confirma.focus(); return; }
    msg.textContent = '';
    busy(btn, true, 'Salvando…');
    try {
      const r = await api('POST', '/admin/senha', { senhaAtual: f.senhaAtual.value, novaSenha: f.novaSenha.value });
      // Trocar a senha encerra as outras sessões; esta continua com o token novo.
      if (r && r.token) { token = r.token; agendarExpiracao(r.expiraEm); }
      f.reset();
      dlg.close();
      toast('Senha alterada. Outras sessões abertas foram encerradas.');
    } catch (err) {
      if (!token) return;
      msg.textContent = Object.values(err.errors).flat().join(' ') || err.message;
    } finally {
      busy(btn, false);
    }
  });
})();
