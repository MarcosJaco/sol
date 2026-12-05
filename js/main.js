/* Sol Volta ao Mundo: interações do site */
(() => {
  'use strict';
  const $ = (s, r = document) => r.querySelector(s);
  const $$ = (s, r = document) => [...r.querySelectorAll(s)];
  const clamp = (v, a = 0, b = 1) => Math.min(b, Math.max(a, v));
  const lerp = (a, b, t) => a + (b - a) * t;
  const reduce = matchMedia('(prefers-reduced-motion: reduce)').matches;
  const finePointer = matchMedia('(pointer: fine)').matches;

  /* ---------------- WhatsApp ---------------- */
  const PHONES = { br: '556294889374', pt: '351961425870' };
  const store = {
    get(k) { try { return localStorage.getItem(k); } catch (e) { return null; } },
    set(k, v) { try { localStorage.setItem(k, v); } catch (e) { /* private mode */ } }
  };
  const tz = (() => { try { return Intl.DateTimeFormat().resolvedOptions().timeZone || ''; } catch (e) { return ''; } })();
  let region = store.get('svm-region') || (tz.startsWith('Europe/') ? 'pt' : 'br');

  const wa = (reg, text) => `https://wa.me/${PHONES[reg] || PHONES.br}?text=${encodeURIComponent(text)}`;
  const MSG_GENERAL = 'Olá, Solange! Vi o seu site e queria falar sobre uma viagem.';
  const msgService = (s) => `Olá, Solange! Vi no site e queria saber mais sobre ${s}.`;

  function refreshLinks() {
    $$('[data-wa-region]').forEach(a => { a.href = wa(a.dataset.waRegion, MSG_GENERAL); });
    $$('[data-wa-service]').forEach(a => { a.href = wa(region, msgService(a.dataset.waService)); });
    $$('[data-wa-msg]').forEach(a => { a.href = wa(region, a.dataset.waMsg); });
    $$('[data-region]').forEach(b => b.setAttribute('aria-checked', String(b.dataset.region === region)));
    updatePass && updatePass();
    updateDocsLink && updateDocsLink();
  }
  function setRegion(r) { region = r; store.set('svm-region', r); refreshLinks(); }

  /* janela de contato */
  const dlg = $('#contact');
  $$('[data-open-contact]').forEach(b => b.addEventListener('click', () => {
    closeMenu();
    if (dlg.showModal) dlg.showModal(); else location.hash = '#embarque';
  }));
  dlg.addEventListener('click', (e) => {
    if (e.target === dlg) dlg.close();
    if (e.target.closest('.contact__opt')) setTimeout(() => dlg.close(), 150);
  });

  /* ---------------- letreiro de aeroporto ---------------- */
  const CHARS = 'ABCDEFGHIJKLMNOPQRSTUVWXYZÃÂÁÉÍÓÚÇ0123456789-';
  function makeFlap(el) {
    const len = +el.dataset.len || el.textContent.trim().length;
    const initial = el.textContent.trim().toUpperCase().padEnd(len).slice(0, len);
    el.textContent = '';
    el._cells = [];
    for (let i = 0; i < len; i++) {
      const c = document.createElement('span');
      c.className = 'flap__c';
      c.textContent = initial[i] === ' ' ? ' ' : initial[i];
      el.appendChild(c);
      el._cells.push(c);
    }
    return el;
  }
  function setFlap(el, text, instant) {
    if (!el._cells) makeFlap(el);
    const len = el._cells.length;
    const t = String(text).toUpperCase().padEnd(len).slice(0, len);
    if (!el.hasAttribute('aria-hidden')) el.setAttribute('aria-label', text);
    el._cells.forEach((c, i) => {
      const target = t[i] === ' ' ? ' ' : t[i];
      clearInterval(c._t);
      if (instant || reduce) { c.textContent = target; return; }
      if (c.textContent === target && Math.random() < .5) return;
      let steps = 2 + Math.floor(Math.random() * 5) + i;
      c._t = setInterval(() => {
        steps--;
        c.textContent = steps <= 0 ? target : CHARS[(Math.random() * CHARS.length) | 0];
        c.classList.remove('is-flip'); void c.offsetWidth; c.classList.add('is-flip');
        if (steps <= 0) clearInterval(c._t);
      }, 55);
    });
  }
  $$('.flap').forEach(makeFlap);

  /* ---------------- menu ---------------- */
  const nav = $('#nav'), burger = $('#burger'), menu = $('#menu');
  function openMenu() {
    menu.hidden = false;
    requestAnimationFrame(() => menu.classList.add('is-open'));
    nav.classList.add('menu-open');
    burger.setAttribute('aria-expanded', 'true');
    burger.setAttribute('aria-label', 'Fechar menu');
    document.body.style.overflow = 'hidden';
  }
  function closeMenu() {
    if (menu.hidden) return;
    menu.classList.remove('is-open');
    nav.classList.remove('menu-open');
    burger.setAttribute('aria-expanded', 'false');
    burger.setAttribute('aria-label', 'Abrir menu');
    document.body.style.overflow = '';
    setTimeout(() => { if (!menu.classList.contains('is-open')) menu.hidden = true; }, 550);
  }
  burger.addEventListener('click', () => (menu.hidden ? openMenu() : closeMenu()));
  $$('a', menu).forEach(a => a.addEventListener('click', closeMenu));
  addEventListener('keydown', e => { if (e.key === 'Escape') closeMenu(); });

  /* ---------------- abertura ---------------- */
  const hero = $('#topo');
  const heroFlap = $('#heroFlap');
  const HERO_DEST = ['FÁTIMA', 'BERLENGAS', 'MADRID', 'SAARA', 'SALAMANCA', 'PARIS', 'LISBOA', 'ROMA'];
  let heroIdx = 0;
  if (!reduce) setInterval(() => {
    if (scrollY > hero.offsetHeight) return;
    heroIdx = (heroIdx + 1) % HERO_DEST.length;
    setFlap(heroFlap, HERO_DEST[heroIdx]);
  }, 3200);

  const mouse = { x: 0, y: 0, sx: 0, sy: 0 };
  if (finePointer && !reduce) {
    hero.addEventListener('pointermove', e => {
      const r = hero.getBoundingClientRect();
      mouse.x = ((e.clientX - r.left) / r.width) * 2 - 1;
      mouse.y = ((e.clientY - r.top) / r.height) * 2 - 1;
    });
    hero.addEventListener('pointerleave', () => { mouse.x = 0; mouse.y = 0; });
  }

  /* ---------------- painel de partidas + globo ---------------- */
  const ORIGINS = {
    br: { name: 'Brasil', code: 'BR', coord: [-47.9, -15.8] },
    pt: { name: 'Portugal', code: 'PT', coord: [-9.14, 38.72] }
  };
  const DESTS = {
    br: [
      ['PARIS', 'FR', 'CDG', [2.35, 48.86], 'Paris'],
      ['LISBOA', 'PT', 'LIS', [-9.14, 38.72], 'Lisboa'],
      ['PORTO', 'PT', 'OPO', [-8.61, 41.15], 'Porto'],
      ['ROMA', 'IT', 'FCO', [12.5, 41.9], 'Roma'],
      ['ORLANDO', 'EUA', 'MCO', [-81.38, 28.54], 'Orlando'],
      ['NOVA YORK', 'EUA', 'JFK', [-74.0, 40.71], 'Nova York'],
      ['CANCÚN', 'MX', 'CUN', [-86.85, 21.16], 'Cancún'],
      ['DUBAI', 'EAU', 'DXB', [55.27, 25.2], 'Dubai']
    ],
    pt: [
      ['SÃO PAULO', 'BR', 'GRU', [-46.63, -23.55], 'São Paulo'],
      ['GOIÂNIA', 'BR', 'GYN', [-49.25, -16.68], 'Goiânia'],
      ['RIO', 'BR', 'GIG', [-43.17, -22.91], 'Rio de Janeiro'],
      ['FORTALEZA', 'BR', 'FOR', [-38.54, -3.73], 'Fortaleza'],
      ['PARIS', 'FR', 'CDG', [2.35, 48.86], 'Paris'],
      ['LONDRES', 'UK', 'LHR', [-0.13, 51.51], 'Londres'],
      ['ROMA', 'IT', 'FCO', [12.5, 41.9], 'Roma'],
      ['NOVA YORK', 'EUA', 'JFK', [-74.0, 40.71], 'Nova York']
    ]
  };
  let origin = region;
  let destIdx = 0;
  const board = $('#board');
  const rows = DESTS.br.map((d, i) => {
    const b = document.createElement('button');
    b.type = 'button';
    b.className = 'board__row';
    b.setAttribute('role', 'option');
    b.innerHTML = `<span class="flap" data-len="9" aria-hidden="true">${d[0]}</span><span class="board__cc"></span><span class="board__code"></span><span class="board__status">CONSULTE</span>`;
    b.addEventListener('click', () => selectDest(i));
    board.appendChild(b);
    makeFlap($('.flap', b));
    return b;
  });

  function renderBoard(instant) {
    DESTS[origin].forEach((d, i) => {
      const r = rows[i];
      const f = $('.flap', r);
      const go = () => setFlap(f, d[0], instant);
      instant ? go() : setTimeout(go, i * 70);
      $('.board__cc', r).textContent = d[1];
      $('.board__code', r).textContent = d[2];
      r.setAttribute('aria-label', `${d[4]}, ${d[1]}, código ${d[2]}`);
    });
    $$('[data-origin]').forEach(b => b.setAttribute('aria-checked', String(b.dataset.origin === origin)));
  }

  function selectDest(i, skipGlobe) {
    destIdx = i;
    rows.forEach((r, k) => {
      r.setAttribute('aria-selected', String(k === i));
      $('.board__status', r).textContent = k === i ? 'EMBARQUE' : 'CONSULTE';
    });
    const o = ORIGINS[origin], d = DESTS[origin][i];
    $('#rcFrom').textContent = o.code;
    $('#rcTo').textContent = d[2];
    $('#rcName').textContent = `${o.name} para ${d[4]}`;
    $('#rcWa').href = wa(origin, `Olá, Solange! Queria uma cotação de passagem: ${o.name} para ${d[4]} (${d[2]}).`);
    if (!skipGlobe && globe) globe.setRoute(o.coord, d[3]);
  }

  $$('[data-origin]').forEach(b => b.addEventListener('click', () => {
    if (origin === b.dataset.origin) return;
    origin = b.dataset.origin;
    setRegion(origin);
    renderBoard();
    selectDest(0);
  }));

  $('#rcPass').addEventListener('click', () => {
    const d = DESTS[origin][destIdx];
    if (origin === 'pt') fFrom.value = 'Lisboa';
    fTo.value = d[4];
    setRegion(origin);
    updatePass(true);
    $('#cotacao').scrollIntoView({ behavior: reduce ? 'auto' : 'smooth' });
    setTimeout(() => (fFrom.value ? fName : fFrom).focus({ preventScroll: true }), reduce ? 0 : 900);
  });

  /* Globo (projeção ortográfica do d3 num canvas) */
  let globe = null;
  function createGlobe(canvas) {
    const d3 = window.d3;
    const ctx = canvas.getContext('2d');
    const proj = d3.geoOrthographic().clipAngle(90).precision(0.4);
    const path = d3.geoPath(proj, ctx);
    const grat = d3.geoGraticule10();
    const planePath = new Path2D('M21.5 15.5v-2l-8-5V3.2c0-.9-.7-1.7-1.5-1.7s-1.5.8-1.5 1.7v5.3l-8 5v2l8-2.5v5.2l-2 1.5v1.8l3.5-1 3.5 1v-1.8l-2-1.5V13z');
    let W = 0, dpr = 1, rot = [50, -10, 0], dots = [];
    let route = null, anim = null, arcStart = 0, visible = false, raf = 0;
    let drag = null, lastInteract = 0;

    function resize() {
      const r = canvas.parentElement.getBoundingClientRect();
      dpr = Math.min(2, window.devicePixelRatio || 1);
      W = r.width;
      canvas.width = Math.round(W * dpr);
      canvas.height = Math.round(W * dpr);
      proj.scale(W * 0.43).translate([W / 2, W / 2]);
      draw(performance.now());
    }

    function buildDots(land) {
      const w = 720, h = 360;
      const off = document.createElement('canvas');
      off.width = w; off.height = h;
      const o = off.getContext('2d', { willReadFrequently: true });
      const eq = d3.geoEquirectangular().scale(w / (2 * Math.PI)).translate([w / 2, h / 2]);
      o.beginPath(); d3.geoPath(eq, o)(land); o.fillStyle = '#000'; o.fill();
      const data = o.getImageData(0, 0, w, h).data;
      const out = [];
      const step = 1.7;
      for (let lat = -82; lat <= 82; lat += step) {
        const ls = step / Math.max(0.2, Math.cos(lat * Math.PI / 180));
        for (let lon = -180; lon < 180; lon += ls) {
          const p = eq([lon, lat]);
          const idx = ((p[1] | 0) * w + (p[0] | 0)) * 4 + 3;
          if (data[idx] > 128) out.push([lon, lat]);
        }
      }
      dots = out;
      draw(performance.now());
    }

    function project(ll, c, center, lift) {
      const dist = d3.geoDistance(ll, center);
      const p = proj(ll);
      const k = 1 + lift;
      return { x: c + (p[0] - c) * k, y: c + (p[1] - c) * k, vis: dist < Math.PI / 2 + lift * 0.9 };
    }

    function draw(now) {
      if (!W) return;
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      ctx.clearRect(0, 0, W, W);
      proj.rotate(rot);
      const R = proj.scale(), c = W / 2;
      const center = [-rot[0], -rot[1]];

      const g = ctx.createRadialGradient(c - R * .35, c - R * .45, R * .05, c, c, R);
      g.addColorStop(0, '#2364b8'); g.addColorStop(.55, '#0f2c6b'); g.addColorStop(1, '#071a45');
      ctx.beginPath(); path({ type: 'Sphere' }); ctx.fillStyle = g; ctx.fill();
      ctx.beginPath(); path(grat); ctx.strokeStyle = 'rgba(255,255,255,.07)'; ctx.lineWidth = 1; ctx.stroke();

      // pontos dos continentes
      ctx.fillStyle = '#a9d0f5';
      for (let i = 0; i < dots.length; i++) {
        const d = dots[i];
        const dist = d3.geoDistance(d, center);
        if (dist > 1.53) continue;
        const p = proj(d);
        const k = Math.cos(dist);
        const s = 0.8 + k * 1.6;
        ctx.globalAlpha = 0.18 + k * 0.7;
        ctx.fillRect(p[0] - s / 2, p[1] - s / 2, s, s);
      }
      ctx.globalAlpha = 1;

      // brilho na borda
      const rim = ctx.createRadialGradient(c, c, R * .82, c, c, R);
      rim.addColorStop(0, 'rgba(106,174,224,0)'); rim.addColorStop(1, 'rgba(106,174,224,.35)');
      ctx.beginPath(); path({ type: 'Sphere' }); ctx.fillStyle = rim; ctx.fill();

      // destinos
      const list = DESTS[origin];
      list.forEach((d, i) => {
        const p = project(d[3], c, center, 0);
        if (!p.vis) return;
        const sel = i === destIdx;
        ctx.beginPath(); ctx.arc(p.x, p.y, sel ? 4.5 : 2.6, 0, Math.PI * 2);
        ctx.fillStyle = sel ? '#F6B81A' : 'rgba(255,255,255,.85)'; ctx.fill();
        if (sel && !reduce) {
          const pulse = (now % 1600) / 1600;
          ctx.beginPath(); ctx.arc(p.x, p.y, 4 + pulse * 16, 0, Math.PI * 2);
          ctx.strokeStyle = `rgba(246,184,26,${0.7 * (1 - pulse)})`; ctx.lineWidth = 1.5; ctx.stroke();
        }
        if (sel) label(d[4], p.x, p.y, '#fff');
      });
      // origem
      const op = project(ORIGINS[origin].coord, c, center, 0);
      if (op.vis) {
        ctx.beginPath(); ctx.arc(op.x, op.y, 5, 0, Math.PI * 2); ctx.fillStyle = '#fff'; ctx.fill();
        ctx.beginPath(); ctx.arc(op.x, op.y, 9, 0, Math.PI * 2); ctx.strokeStyle = 'rgba(255,255,255,.6)'; ctx.lineWidth = 1.5; ctx.stroke();
        label(ORIGINS[origin].name, op.x, op.y, '#FFE3A1', true);
      }

      // arco da rota
      if (route) {
        const t = reduce ? 1 : clamp((now - arcStart) / 1300);
        const n = 80, pts = [];
        for (let i = 0; i <= n; i++) {
          const s = (i / n) * t;
          pts.push(project(route.interp(s), c, center, route.h * Math.sin(Math.PI * s)));
        }
        ctx.beginPath();
        let pen = false;
        for (const p of pts) {
          if (!p.vis) { pen = false; continue; }
          pen ? ctx.lineTo(p.x, p.y) : ctx.moveTo(p.x, p.y);
          pen = true;
        }
        ctx.strokeStyle = '#F6B81A'; ctx.lineWidth = 2.4; ctx.lineCap = 'round'; ctx.stroke();

        // avião: desenha a linha e depois fica indo e voltando nela
        let ps = t;
        if (t >= 1 && !reduce) ps = ((now - arcStart - 1300) % 3600) / 3600;
        if (!reduce || t < 1) {
          const a = project(route.interp(clamp(ps)), c, center, route.h * Math.sin(Math.PI * ps));
          const b = project(route.interp(clamp(ps + 0.01)), c, center, route.h * Math.sin(Math.PI * (ps + 0.01)));
          if (a.vis) {
            ctx.save();
            ctx.translate(a.x, a.y);
            ctx.rotate(Math.atan2(b.y - a.y, b.x - a.x) + Math.PI / 2);
            ctx.scale(0.95, 0.95);
            ctx.translate(-12, -12);
            ctx.fillStyle = '#fff';
            ctx.shadowColor = 'rgba(0,0,0,.4)'; ctx.shadowBlur = 6; ctx.shadowOffsetY = 2;
            ctx.fill(planePath);
            ctx.restore();
          }
        }
      }
    }

    function label(text, x, y, color, below) {
      ctx.font = '700 12px "JetBrains Mono", monospace';
      const w = ctx.measureText(text.toUpperCase()).width + 14;
      const lx = Math.min(W - w - 4, Math.max(4, x + 10)), ly = below ? y + 8 : y - 26;
      ctx.fillStyle = 'rgba(6,22,55,.82)';
      ctx.beginPath();
      if (ctx.roundRect) ctx.roundRect(lx, ly, w, 20, 6); else ctx.rect(lx, ly, w, 20);
      ctx.fill();
      ctx.fillStyle = color;
      ctx.fillText(text.toUpperCase(), lx + 7, ly + 14);
    }

    function tick(now) {
      raf = 0;
      if (anim) {
        const e = clamp((now - anim.start) / anim.dur);
        const k = e < .5 ? 4 * e * e * e : 1 - Math.pow(-2 * e + 2, 3) / 2;
        rot = [lerp(anim.from[0], anim.to[0], k), lerp(anim.from[1], anim.to[1], k), 0];
        if (e >= 1) { anim = null; arcStart = now; }
      } else if (!drag && !route && !reduce && now - lastInteract > 2000) {
        rot[0] += 0.12;
      }
      draw(now);
      if (visible && !reduce) raf = requestAnimationFrame(tick);
    }
    function kick() { if (!raf) raf = requestAnimationFrame(tick); }

    function setRoute(o, d) {
      const interp = d3.geoInterpolate(o, d);
      const mid = interp(0.5);
      const dist = d3.geoDistance(o, d);
      route = { interp, h: Math.min(0.22, 0.04 + dist * 0.09) };
      const from = rot.slice();
      const dl = ((-mid[0] - from[0] + 540) % 360) - 180;
      const to = [from[0] + dl, clamp(-mid[1], -40, 40), 0];
      if (reduce) { rot = to; anim = null; arcStart = 0; draw(performance.now()); return; }
      anim = { from, to, start: performance.now(), dur: 1100 };
      kick();
    }

    // arrastar para girar
    canvas.addEventListener('pointerdown', e => {
      drag = { x: e.clientX, y: e.clientY, id: e.pointerId };
      anim = null;
      if (route && !arcStart) arcStart = performance.now();
      canvas.setPointerCapture(e.pointerId);
    });
    canvas.addEventListener('pointermove', e => {
      if (!drag || drag.id !== e.pointerId) return;
      const dx = e.clientX - drag.x, dy = e.clientY - drag.y;
      drag.x = e.clientX; drag.y = e.clientY;
      rot[0] += dx * 0.35;
      rot[1] = clamp(rot[1] - dy * 0.35, -60, 60);
      lastInteract = performance.now();
      if (reduce) draw(lastInteract); else kick();
    });
    const end = () => { drag = null; lastInteract = performance.now(); };
    canvas.addEventListener('pointerup', end);
    canvas.addEventListener('pointercancel', end);

    new IntersectionObserver(([en]) => { visible = en.isIntersecting; if (visible) kick(); }).observe(canvas);
    new ResizeObserver(resize).observe(canvas.parentElement);

    fetch('https://cdn.jsdelivr.net/npm/world-atlas@2.0.2/land-110m.json')
      .then(r => r.json())
      .then(topo => buildDots(window.topojson.feature(topo, topo.objects.land)))
      .catch(() => { /* globe still works without land dots */ });

    return { setRoute };
  }

  if (window.d3) {
    try { globe = createGlobe($('#globe')); } catch (e) { globe = null; }
  }
  if (!globe) $('#globeWrap').classList.add('is-fallback');

  /* ---------------- cartão de embarque (cotação) ---------------- */
  const pass = $('#pass');
  const fFrom = $('#fFrom'), fTo = $('#fTo'), fName = $('#fName'), fGo = $('#fGo'), fBack = $('#fBack'), fPax = $('#fPax');
  const CITIES = {
    'Goiânia': 'GYN', 'São Paulo': 'GRU', 'Rio de Janeiro': 'GIG', 'Brasília': 'BSB', 'Belo Horizonte': 'CNF', 'Salvador': 'SSA',
    'Recife': 'REC', 'Fortaleza': 'FOR', 'Curitiba': 'CWB', 'Porto Alegre': 'POA', 'Florianópolis': 'FLN', 'Natal': 'NAT',
    'Maceió': 'MCZ', 'Manaus': 'MAO', 'Belém': 'BEL', 'Lisboa': 'LIS', 'Porto': 'OPO', 'Faro': 'FAO', 'Funchal': 'FNC',
    'Ponta Delgada': 'PDL', 'Paris': 'CDG', 'Roma': 'FCO', 'Milão': 'MXP', 'Madri': 'MAD', 'Barcelona': 'BCN', 'Londres': 'LHR',
    'Amsterdã': 'AMS', 'Frankfurt': 'FRA', 'Zurique': 'ZRH', 'Dublin': 'DUB', 'Nova York': 'JFK', 'Orlando': 'MCO', 'Miami': 'MIA',
    'Cancún': 'CUN', 'Punta Cana': 'PUJ', 'Buenos Aires': 'EZE', 'Santiago': 'SCL', 'Dubai': 'DXB', 'Tóquio': 'HND',
    'Istambul': 'IST', 'Cidade do Cabo': 'CPT', 'Luanda': 'LAD', 'Toronto': 'YYZ', 'Las Vegas': 'LAS'
  };
  const norm = s => s.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase().trim();
  const IATA = Object.fromEntries(Object.entries(CITIES).map(([k, v]) => [norm(k), v]));
  Object.assign(IATA, { rio: 'GIG', 'new york': 'JFK', amsterdam: 'AMS', madrid: 'MAD', bsb: 'BSB', sp: 'GRU' });
  $('#cities').innerHTML = Object.keys(CITIES).map(c => `<option value="${c}">`).join('');
  const code = s => {
    const n = norm(s || '');
    if (!n) return '---';
    if (IATA[n]) return IATA[n];
    if (/^[a-z]{3}$/.test(n)) return n.toUpperCase();
    return n.replace(/[^a-z]/g, '').slice(0, 3).toUpperCase().padEnd(3, '-');
  };
  const hash = s => { let h = 2166136261; for (let i = 0; i < s.length; i++) { h ^= s.charCodeAt(i); h = Math.imul(h, 16777619); } return h >>> 0; };
  const fmtDate = v => { if (!v) return ''; const [y, m, d] = v.split('-'); return `${d}/${m}/${y}`; };

  const today = new Date(); today.setMinutes(today.getMinutes() - today.getTimezoneOffset());
  fGo.min = fBack.min = today.toISOString().slice(0, 10);

  let pax = 1;
  const choice = g => $(`[data-group="${g}"] [aria-checked="true"]`).textContent.trim();
  $$('.chips').forEach(group => group.addEventListener('click', e => {
    const b = e.target.closest('button'); if (!b) return;
    $$('button', group).forEach(x => x.setAttribute('aria-checked', String(x === b)));
    updatePass();
  }));
  $$('.stepper button').forEach(b => b.addEventListener('click', () => {
    pax = clamp(pax + +b.dataset.step, 1, 20);
    fPax.textContent = pax;
    updatePass();
  }));
  $$('[data-region]').forEach(b => b.addEventListener('click', () => setRegion(b.dataset.region)));

  const barcode = $('#barcode');
  function drawBarcode(seed) {
    let s = seed || 1, x = 0, html = '';
    const rnd = () => (s = (Math.imul(s, 1103515245) + 12345) >>> 0) / 4294967296;
    while (x < 200) {
      const w = 1 + Math.floor(rnd() * 3.2);
      html += `<rect x="${x}" y="0" width="${w}" height="48"/>`;
      x += w + 1 + Math.floor(rnd() * 2.5);
    }
    barcode.innerHTML = html;
  }

  let lastFrom = null, lastTo = null;
  var updatePass = function (forceFlap) {
    const from = fFrom.value.trim(), to = fTo.value.trim();
    const cf = code(from), ct = code(to);
    if (cf !== lastFrom || forceFlap) { setFlap($('#pFromCode'), cf); lastFrom = cf; }
    if (ct !== lastTo || forceFlap) { setFlap($('#pToCode'), ct); lastTo = ct; }
    const h = hash(cf + ct + fGo.value);
    $('#pFlight').textContent = `SVM ${1000 + (h % 9000)}`;
    drawBarcode(h);
    if (fGo.value) fBack.min = fGo.value;

    const lines = [
      'Olá, Solange! Queria uma cotação:',
      ''
    ];
    if (fName.value.trim()) lines.push(`• Passageiro: ${fName.value.trim()}`);
    lines.push(`• De: ${from ? `${from} (${cf})` : 'a combinar'}`);
    lines.push(`• Para: ${to ? `${to} (${ct})` : 'a definir'}`);
    lines.push(`• Ida: ${fmtDate(fGo.value) || 'datas flexíveis'}`);
    lines.push(`• Volta: ${fmtDate(fBack.value) || (fGo.value ? 'só ida ou a definir' : 'datas flexíveis')}`);
    lines.push(`• Passageiros: ${pax}`);
    lines.push(`• Classe: ${choice('classe')}`);
    lines.push(`• Procuro: ${choice('interesse')}`);
    lines.push('', 'Fico no aguardo.');
    $('#passSend').href = wa(region, lines.join('\n'));
  };
  [fFrom, fTo, fName, fGo, fBack].forEach(i => i.addEventListener('input', () => updatePass()));
  pass.addEventListener('submit', e => e.preventDefault());

  const hint = $('#passHint');
  let sentTimer;
  $('#passSend').addEventListener('click', e => {
    updatePass();
    if (!fTo.value.trim()) {
      e.preventDefault();
      pass.classList.remove('is-shake'); void pass.offsetWidth; pass.classList.add('is-shake');
      hint.textContent = 'Falta dizer para onde você quer ir.';
      fTo.focus();
      return;
    }
    hint.textContent = 'Abrimos o WhatsApp com a mensagem pronta. É só enviar.';
    pass.classList.add('is-sent');
    clearTimeout(sentTimer);
    sentTimer = setTimeout(() => { pass.classList.remove('is-sent'); hint.textContent = ''; }, 3600);
  });

  /* ---------------- passaporte de documentos ---------------- */
  const DOCS = {
    turismo: { label: 'Turismo', items: [
      ['Passaporte válido', 'Com pelo menos 6 meses de validade além da data de volta.'],
      ['Visto ou autorização eletrônica', 'Quando o destino exigir. A Solange confere para você.'],
      ['Passagem de ida e volta', 'Muitos países pedem o retorno comprovado na imigração.'],
      ['Reserva de hospedagem', 'Ou carta-convite de quem vai receber você.'],
      ['Seguro viagem', 'Exigido em vários destinos e recomendado em todos.'],
      ['Comprovante de meios financeiros', 'Extratos ou cartões para cobrir a estadia.'],
      ['Autorização de viagem para menores', 'Se viaja com crianças sem um dos pais.']
    ] },
    morar: { label: 'Morar em Portugal', items: [
      ['Passaporte válido', 'Com validade para todo o processo.'],
      ['Visto de residência adequado', 'Trabalho, rendimentos, estudo ou procura de trabalho, conforme o seu perfil.'],
      ['Certidão de antecedentes criminais', 'Emitida no país de origem, normalmente apostilada.'],
      ['NIF português', 'O número de contribuinte, pedido para quase tudo.'],
      ['Comprovante de meios de subsistência', 'Renda, contrato de trabalho ou poupança.'],
      ['Comprovante de alojamento', 'Contrato de arrendamento ou termo de responsabilidade.'],
      ['Seguro de saúde', 'Para o período inicial da estadia.']
    ] },
    estudar: { label: 'Estudar fora', items: [
      ['Carta de aceitação da instituição', 'Matrícula ou admissão confirmada.'],
      ['Visto de estudante', 'Quando o país e a duração do curso exigirem.'],
      ['Passaporte válido', 'Com validade para todo o curso, de preferência.'],
      ['Documentos escolares apostilados', 'Diplomas e históricos com Apostila de Haia.'],
      ['Comprovante de meios financeiros', 'Próprios ou de um responsável.'],
      ['Seguro saúde', 'Com cobertura no país de destino.'],
      ['Alojamento garantido', 'Residência estudantil, quarto ou contrato.']
    ] },
    trabalhar: { label: 'Trabalhar fora', items: [
      ['Passaporte válido', 'Com validade folgada.'],
      ['Contrato, promessa de trabalho ou visto adequado', 'Cada país tem o seu caminho legal.'],
      ['Antecedentes criminais apostilados', 'Emitidos no país de origem.'],
      ['Diplomas e certificados apostilados', 'E traduzidos, quando necessário.'],
      ['Currículo no formato do país', 'Faz diferença na hora da entrevista.'],
      ['Comprovante de meios para o início', 'Para os primeiros meses.'],
      ['Seguro saúde', 'Até ter acesso ao sistema local.']
    ] }
  };
  const STAMPS = [
    { t: 'LISBOA', s: 'ENTRADA', c: '#0F2C6B', x: 6, y: 4, r: -12 },
    { t: 'PARIS', s: 'APROVADO', c: '#1C78C4', x: 44, y: 0, r: 9, rect: true },
    { t: 'ROMA', s: 'OK', c: '#B8860B', x: 70, y: 30, r: -6 },
    { t: 'GYN', s: 'GOIÂNIA', c: '#173C8A', x: 22, y: 46, r: 14, rect: true },
    { t: 'NYC', s: 'ADMITTED', c: '#B8860B', x: 52, y: 50, r: -16 },
    { t: 'PORTO', s: 'CHEGADA', c: '#1C78C4', x: 0, y: 66, r: 6 },
    { t: 'SOL', s: 'VIP', c: '#0F2C6B', x: 72, y: 70, r: -20, rect: true }
  ];
  let purpose = 'turismo';
  const checked = { turismo: new Set(), morar: new Set(), estudar: new Set(), trabalhar: new Set() };
  const list = $('#checklist'), stampsEl = $('#stamps');

  function renderDocs() {
    const d = DOCS[purpose];
    list.innerHTML = d.items.map((it, i) => `
      <li style="--i:${i}">
        <label class="check">
          <input type="checkbox" data-i="${i}" ${checked[purpose].has(i) ? 'checked' : ''}>
          <span class="check__box" aria-hidden="true"><svg viewBox="0 0 16 16"><path d="M3 8.5 6.5 12 13 4.5"/></svg></span>
          <span class="check__txt">${it[0]}<small>${it[1]}</small></span>
        </label>
      </li>`).join('');
    stampsEl.innerHTML = '';
    checked[purpose].forEach(i => addStamp(i, true));
    updateProgress();
  }
  function addStamp(i, instant) {
    const s = STAMPS[i % STAMPS.length];
    const el = document.createElement('div');
    el.className = 'stamp' + (s.rect ? ' stamp--rect' : '');
    el.dataset.i = i;
    el.style.cssText = `--c:${s.c};--r:${s.r}deg;left:${s.x}%;top:${s.y}%;transform:rotate(${s.r}deg)`;
    if (instant) el.style.animation = 'none';
    el.innerHTML = `<span>${s.s}<b>${s.t}</b>${new Date().getFullYear()}</span>`;
    stampsEl.appendChild(el);
  }
  function updateProgress() {
    const n = checked[purpose].size, total = DOCS[purpose].items.length;
    $('#progBar').style.strokeDashoffset = 119.4 * (1 - n / total);
    $('#progText').textContent = `${n} de ${total}`;
    updateDocsLink();
  }
  var updateDocsLink = function () {
    const d = DOCS[purpose];
    const have = d.items.filter((_, i) => checked[purpose].has(i)).map(x => `• ${x[0]}`);
    const miss = d.items.filter((_, i) => !checked[purpose].has(i)).map(x => `• ${x[0]}`);
    const lines = [`Olá, Solange! Queria ajuda com a documentação. Motivo da viagem: ${d.label}.`, ''];
    if (have.length) lines.push('Já tenho:', ...have, '');
    if (miss.length) lines.push('Falta ou tenho dúvida:', ...miss, '');
    lines.push('Pode me orientar?');
    $('#docsWa').href = wa(region, lines.join('\n'));
  };
  list.addEventListener('change', e => {
    const i = +e.target.dataset.i;
    if (e.target.checked) { checked[purpose].add(i); addStamp(i); }
    else { checked[purpose].delete(i); const st = $(`.stamp[data-i="${i}"]`, stampsEl); st && st.remove(); }
    updateProgress();
  });
  $$('#purpose [data-purpose]').forEach(b => b.addEventListener('click', () => {
    purpose = b.dataset.purpose;
    $$('#purpose [data-purpose]').forEach(x => x.setAttribute('aria-selected', String(x === b)));
    renderDocs();
  }));

  /* ---------------- excursões ---------------- */
  // Cliente da API (servidor Java em api/). Os caminhos são relativos: quando o site é servido pela API,
  // "api/excursoes" vai para o servidor. Sem servidor (ex.: GitHub Pages), usa o arquivo estático.
  let apiOn = false;
  const loadExc = () => fetch('api/excursoes', { headers: { Accept: 'application/json' } })
    .then(r => { if (!r.ok) throw new Error(r.status); apiOn = true; return r.json(); })
    .catch(() => fetch('data/excursoes.json').then(r => { if (!r.ok) throw new Error(r.status); return r.json(); }));
  const excGrid = $('#excGrid');
  const eur = n => new Intl.NumberFormat('pt-PT', { style: 'currency', currency: 'EUR', maximumFractionDigits: Number.isInteger(+n) ? 0 : 2 }).format(n);
  const STATUS = { 'ultimos-lugares': 'Últimos lugares', esgotada: 'Esgotada' };
  const esc = s => String(s == null ? '' : s).replace(/[&<>"']/g, ch => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[ch]));

  function stepper(name, label, min, val) {
    return `<div class="exc__row"><span>${esc(label)}</span>
      <div class="stepper stepper--dark" role="group" aria-label="${esc(label)}">
        <button type="button" data-k="${name}" data-d="-1" aria-label="Menos">−</button>
        <output data-v="${name}" data-min="${min}">${val}</output>
        <button type="button" data-k="${name}" data-d="1" aria-label="Mais">+</button>
      </div></div>`;
  }

  function buildExc(x, i) {
    const li = document.createElement('li');
    li.className = 'exc';
    li.dataset.tipo = x.tipo;
    li.style.setProperty('--i', i);
    const price = x.preco
      ? `<span class="exc__price"><small>desde</small>${eur(x.preco)}</span>`
      : `<span class="exc__price exc__price--ask">Sob consulta</span>`;
    const people = x.criancaPct ? 'Adultos' : 'Pessoas';
    li.innerHTML = `
      <div class="exc__inner">
        <div class="exc__face exc__front">
          <img src="${esc(x.foto)}" alt="${esc(x.fotoAlt || x.titulo)}" width="900" height="1125" loading="lazy">
          <span class="exc__glare" aria-hidden="true"></span>
          <div class="exc__top"><span class="exc__chip">${esc(x.duracao)}</span>${price}</div>
          ${x.selo ? `<span class="exc__seal">${esc(x.selo)}</span>` : ''}
          <div class="exc__info">
            ${STATUS[x.situacao] ? `<span class="exc__status exc__status--${esc(x.situacao)}">${STATUS[x.situacao]}</span>` : ''}
            <span class="exc__when">${esc(x.epoca)}</span>
            <h3>${esc(x.titulo)}</h3>
            <p>${esc(x.subtitulo)}</p>
            <button class="exc__open" type="button">Ver roteiro e reservar
              <svg viewBox="0 0 24 24" aria-hidden="true"><use href="#i-flip"/></svg></button>
          </div>
        </div>
        <div class="exc__face exc__back">
          <div class="exc__bhead">
            <div><span class="exc__chip exc__chip--gold">${esc(x.duracao)}</span><h3>${esc(x.titulo)}</h3></div>
            <button class="exc__close" type="button" aria-label="Voltar para a foto">
              <svg viewBox="0 0 24 24" aria-hidden="true"><use href="#i-flip"/></svg></button>
          </div>
          <div class="exc__scroll">
            <ol class="exc__steps">${x.roteiro.map(r => `<li><b>${esc(r[0])}</b><span>${esc(r[1])}</span></li>`).join('')}</ol>
            ${x.inclui && x.inclui.length ? `<ul class="exc__inc">${x.inclui.map(t => `<li>${esc(t)}</li>`).join('')}</ul>` : ''}
            ${x.nota ? `<p class="exc__note">${esc(x.nota)}</p>` : ''}
          </div>
          <div class="exc__book">
            ${stepper('adultos', people, 1, 1)}
            ${x.criancaPct ? stepper('criancas', x.criancaLabel || 'Crianças', 0, 0) : ''}
            ${x.embarques && x.embarques.length ? `<label class="exc__row exc__pick"><svg class="i" viewBox="0 0 24 24" aria-hidden="true"><use href="#i-pin"/></svg>
              <select aria-label="Local de embarque">${x.embarques.map(e => `<option>${esc(e)}</option>`).join('')}</select></label>` : ''}
            ${x.preco ? `<p class="exc__total"><span>Total estimado<small data-sinal></small></span><b data-total>${eur(x.preco)}</b></p>` : ''}
            <a class="btn btn--gold exc__wa" href="#" target="_blank" rel="noopener">
              <svg class="i" viewBox="0 0 24 24" aria-hidden="true"><use href="#i-wa"/></svg>${x.situacao === 'esgotada' ? 'Entrar na lista de espera' : 'Reservar lugar'}</a>
          </div>
        </div>
      </div>`;

    const front = $('.exc__front', li), back = $('.exc__back', li);
    back.inert = true;
    const setFlip = on => {
      li.classList.toggle('is-flipped', on);
      front.inert = on; back.inert = !on;
      if (on) { $$('.exc.is-flipped', excGrid).forEach(o => { if (o !== li) o._flip(false); }); $('.exc__close', li).focus({ preventScroll: true }); }
      else $('.exc__open', li).focus({ preventScroll: true });
    };
    li._flip = on => { li.classList.toggle('is-flipped', on); front.inert = on; back.inert = !on; };
    front.addEventListener('click', () => setFlip(true));
    $('.exc__close', li).addEventListener('click', () => setFlip(false));

    // calculadora da reserva -> WhatsApp (as excursões saem de Portugal)
    const counts = { adultos: 1, criancas: 0 };
    const pick = $('select', li), waBtn = $('.exc__wa', li), totalEl = $('[data-total]', li), sinalEl = $('[data-sinal]', li);
    const full = x.situacao === 'esgotada';
    const render = (total, sinal) => {
      if (totalEl) totalEl.textContent = eur(total);
      if (sinalEl) sinalEl.textContent = sinal != null ? ` · sinal ${eur(sinal)}` : '';
      const lines = [full
        ? `Olá, Solange! Vi que a excursão ${x.titulo} esgotou. Pode me colocar na lista de espera?`
        : `Olá, Solange! Quero reservar a excursão ${x.titulo} (${x.duracao}).`, ''];
      lines.push(`• ${people}: ${counts.adultos}`);
      if (x.criancaPct) lines.push(`• ${x.criancaLabel || 'Crianças'}: ${counts.criancas}`);
      if (pick) lines.push(`• Embarque: ${pick.value}`);
      if (total != null) lines.push(`• Total estimado: ${eur(total)}`);
      if (sinal != null) lines.push(`• Sinal para reservar: ${eur(sinal)}`);
      lines.push('', 'Qual é a próxima data? Já te mando o nome de cada um.');
      waBtn.href = wa('pt', lines.join('\n'));
    };
    // Com o servidor no ar, o valor oficial vem de POST /api/orcamento (que também calcula o sinal).
    // Enquanto a resposta não chega, ou sem servidor, mostra a conta feita aqui no navegador.
    let quoteTimer, quoteSeq = 0;
    const update = () => {
      const local = x.preco ? counts.adultos * x.preco + counts.criancas * x.preco * (100 - (x.criancaPct || 0)) / 100 : null;
      render(local, null);
      if (!apiOn || !x.preco || full) return;
      clearTimeout(quoteTimer);
      quoteTimer = setTimeout(() => {
        const seq = ++quoteSeq;
        fetch('api/orcamento', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
          body: JSON.stringify({ excursaoId: x.id, adultos: counts.adultos, criancas: counts.criancas, embarque: pick ? pick.value : null }),
        })
          .then(r => (r.ok ? r.json() : null))
          .then(o => { if (o && seq === quoteSeq) render(o.total, o.sinal); })
          .catch(() => {});
      }, 150);
    };
    $$('[data-k]', li).forEach(b => b.addEventListener('click', () => {
      const k = b.dataset.k, out = $(`[data-v="${k}"]`, li);
      counts[k] = clamp(counts[k] + +b.dataset.d, +out.dataset.min, 60);
      out.textContent = counts[k];
      update();
    }));
    if (pick) pick.addEventListener('change', update);
    update();

    // inclinação 3D e reflexo seguindo o mouse (só no computador)
    if (finePointer && !reduce) {
      li.addEventListener('pointermove', e => {
        if (li.classList.contains('is-flipped')) return;
        const r = li.getBoundingClientRect();
        const px = (e.clientX - r.left) / r.width, py = (e.clientY - r.top) / r.height;
        li.style.setProperty('--ry', `${(px - .5) * 12}deg`);
        li.style.setProperty('--rx', `${(.5 - py) * 10}deg`);
        li.style.setProperty('--gx', `${px * 100}%`);
        li.style.setProperty('--gy', `${py * 100}%`);
      });
      li.addEventListener('pointerleave', () => { li.style.setProperty('--rx', '0deg'); li.style.setProperty('--ry', '0deg'); });
    }
    return li;
  }

  function filterExc(tipo) {
    $$('.exs__filters button').forEach(b => { const on = b.dataset.filter === tipo; b.classList.toggle('is-on', on); b.setAttribute('aria-pressed', String(on)); });
    let k = 0;
    $$('.exc', excGrid).forEach(li => {
      const show = tipo === 'todas' || li.dataset.tipo === tipo;
      li._flip && li._flip(false);
      li.hidden = !show;
      if (show) { li.style.setProperty('--i', k++); li.classList.remove('is-in'); void li.offsetWidth; li.classList.add('is-in'); }
    });
    excGrid.scrollTo && excGrid.scrollTo({ left: 0, behavior: reduce ? 'auto' : 'smooth' });
  }
  $$('.exs__filters button').forEach(b => b.addEventListener('click', () => filterExc(b.dataset.filter)));

  loadExc()
    .then(list => {
      list.forEach((x, i) => excGrid.appendChild(buildExc(x, i)));
      new IntersectionObserver(([en], obs) => {
        if (!en.isIntersecting) return;
        $$('.exc', excGrid).forEach(li => li.classList.add('is-in'));
        obs.disconnect();
      }, { threshold: 0.15 }).observe(excGrid);
    })
    .catch(() => { $('#excursoes').hidden = true; });

  /* ---------------- esteira de serviços (horizontal e fixa no computador) ---------------- */
  const bags = $('#servicos'), track = $('#bagsTrack');
  let beltOn = false, beltDist = 0, lastBeltX = 0, swing = 0;
  function measureBelt() {
    beltOn = innerWidth >= 900 && !reduce;
    if (!beltOn) {
      bags.style.height = '';
      track.style.transform = '';
      $('.bags__belt').style.setProperty('--belt-w', track.scrollWidth + 'px');
      return;
    }
    beltDist = Math.max(0, track.scrollWidth - innerWidth);
    bags.style.height = (innerHeight + beltDist + innerHeight * 0.2) + 'px';
  }

  /* ---------------- pilha de fotos (A Solange) ---------------- */
  const stack = $('#stack');
  const cards = $$('.stack__card', stack);
  let order = cards.map((_, i) => i);
  const layStack = () => order.forEach((ci, pos) => { cards[ci].dataset.pos = pos; cards[ci].tabIndex = pos === 0 ? 0 : -1; });
  layStack();
  let busy = false;
  cards.forEach(card => card.addEventListener('click', () => {
    if (busy || card.dataset.pos !== '0') return;
    busy = true;
    card.classList.add('is-leaving');
    setTimeout(() => {
      order.push(order.shift());
      card.classList.remove('is-leaving');
      layStack();
      cards[order[0]].focus({ preventScroll: true });
      busy = false;
    }, reduce ? 0 : 380);
  }));

  /* ---------------- vídeos de depoimento ---------------- */
  // Sem som enquanto aparece na tela; "Assistir com som" recomeça com áudio, um vídeo por vez.
  const vcards = $$('.vcard').map(card => {
    const v = $('video', card), play = $('.vcard__play', card), snd = $('.vcard__sound', card), bar = $('.vcard__bar span', card);
    const st = { card, v, live: false, visible: false };
    const setSoundIcon = () => {
      $('use', snd).setAttribute('href', v.muted ? '#i-mute' : '#i-sound');
      snd.setAttribute('aria-label', v.muted ? 'Ativar som' : 'Desativar som');
    };
    st.toPreview = () => {
      st.live = false;
      card.classList.remove('is-live');
      snd.hidden = true;
      v.muted = true; v.loop = true;
      if (st.visible && !reduce) v.play().catch(() => {}); else v.pause();
    };
    st.goLive = () => {
      vcards.forEach(o => { if (o !== st && o.live) o.toPreview(); });
      st.live = true;
      card.classList.add('is-live');
      snd.hidden = false;
      v.loop = false; v.muted = false; v.currentTime = 0;
      setSoundIcon();
      v.play().catch(() => {});
    };
    play.addEventListener('click', st.goLive);
    v.addEventListener('click', () => {
      if (!st.live) return st.goLive();
      if (v.paused) v.play().catch(() => {}); else v.pause();
    });
    snd.addEventListener('click', () => { v.muted = !v.muted; setSoundIcon(); });
    v.addEventListener('ended', () => { if (st.live) { v.currentTime = 0; st.toPreview(); } });
    v.addEventListener('timeupdate', () => { if (v.duration) bar.style.transform = `scaleX(${v.currentTime / v.duration})`; });
    new IntersectionObserver(([en]) => {
      st.visible = en.isIntersecting;
      if (!st.visible) { if (st.live) st.toPreview(); v.pause(); }
      else if (!st.live && !reduce) v.play().catch(() => {});
    }, { threshold: 0.3 }).observe(card);
    return st;
  });

  /* ---------------- aparecer ao rolar ---------------- */
  const io = new IntersectionObserver(es => es.forEach(en => {
    if (en.isIntersecting) { en.target.classList.add('is-in'); io.unobserve(en.target); }
  }), { threshold: 0.18, rootMargin: '0px 0px -8% 0px' });
  $$('[data-reveal]').forEach(el => io.observe(el));

  /* ---------------- laço de animação ---------------- */
  const waFloat = $('.wa-float');
  let ticking = false;
  function onScroll() { if (!ticking) { ticking = true; requestAnimationFrame(frame); } }
  function frame() {
    ticking = false;
    const y = scrollY, vh = innerHeight;

    nav.classList.toggle('is-solid', y > 40);
    waFloat.classList.toggle('is-on', y > vh * 0.5);

    // parallax da abertura
    const hh = hero.offsetHeight;
    if (y < hh + 50) {
      hero.style.setProperty('--hp', clamp(y / hh).toFixed(4));
    }

    // esteira
    if (beltOn) {
      const r = bags.getBoundingClientRect();
      const total = bags.offsetHeight - vh;
      const p = clamp(-r.top / total);
      const x = -p * beltDist;
      const v = x - lastBeltX;
      lastBeltX = x;
      swing = clamp(lerp(swing, v * 0.12, 0.25), -3, 3);
      track.style.transform = `translate3d(${x.toFixed(1)}px,0,0)`;
      track.style.setProperty('--swing', `${(-swing).toFixed(2)}deg`);
    }

  }
  function pointerLoop() {
    mouse.sx = lerp(mouse.sx, mouse.x, 0.08);
    mouse.sy = lerp(mouse.sy, mouse.y, 0.08);
    hero.style.setProperty('--mx', mouse.sx.toFixed(4));
    hero.style.setProperty('--my', mouse.sy.toFixed(4));
    requestAnimationFrame(pointerLoop);
  }
  if (finePointer && !reduce) requestAnimationFrame(pointerLoop);

  function measureAll() { measureBelt(); frame(); }
  addEventListener('scroll', onScroll, { passive: true });
  addEventListener('resize', () => { clearTimeout(measureAll._t); measureAll._t = setTimeout(measureAll, 120); });
  addEventListener('load', measureAll);

  /* ---------------- início ---------------- */
  $('#year').textContent = new Date().getFullYear();
  renderBoard(true);
  selectDest(0);
  renderDocs();
  refreshLinks();
  updatePass(true);
  measureAll();
  if (document.fonts && document.fonts.ready) document.fonts.ready.then(measureAll);
})();
