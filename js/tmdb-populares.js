/*
 * <tmdb-populares> — web component con las películas populares de TMDB.
 *
 * Uso:   <tmdb-populares></tmdb-populares>
 * Atributos opcionales:
 *   language="es-MX"                 idioma de títulos y sinopsis
 *   heading="Películas populares"    título de la sección
 *
 * Tema (variables CSS): --tp-accent, --tp-bg, --tp-card, --tp-text
 * Los estilos viven en Shadow DOM: ni el CSS del sitio ni Bootstrap lo afectan.
 */
(function () {
  'use strict';
  if (!window.customElements || customElements.get('tmdb-populares')) return;

  var KEY = '192e0b9821564f26f52949758ea3c473'; // misma llave que usa pelis.js
  var API = 'https://api.themoviedb.org/3';
  var IMG = 'https://image.tmdb.org/t/p/w342';
  var MAX_PAGES = 500; // límite de TMDB
  var SKELETONS = 10;
  var PLACEHOLDER = 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(
    '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 200 300">' +
    '<rect width="200" height="300" fill="#22224a"/>' +
    '<text x="100" y="160" font-size="60" text-anchor="middle" fill="#8888c8">🎬</text></svg>'
  );

  var LUPA_SVG = '<svg viewBox="0 0 24 24" width="20" height="20" aria-hidden="true" focusable="false">' +
    '<circle cx="10.5" cy="10.5" r="6.5" fill="none" stroke="currentColor" stroke-width="2.5"/>' +
    '<line x1="15.5" y1="15.5" x2="21" y2="21" stroke="currentColor" stroke-width="2.5" stroke-linecap="round"/></svg>';

  var CSS = [
    ':host{display:block;--tp-accent:#ffc107;--tp-bg:#15152e;--tp-card:#22224a;--tp-text:#f1f1f6;--tp-muted:#b9b9d3;color:var(--tp-text);font-family:inherit;}',
    ':host([hidden]){display:none;}',
    '*,*::before,*::after{box-sizing:border-box;}',
    '.wrap{margin:1.5rem auto;max-width:1400px;padding:clamp(.9rem,3vw,1.75rem);border-radius:14px;border:1px solid #2c2c2c;background:linear-gradient(135deg,#191919,#080808);}',
    '.head{margin:0 0 1rem;}',
    '.title{margin:0;font-size:clamp(1.25rem,4.5vw,1.75rem);font-weight:700;line-height:1.2;color:#fff;}',
    '.sub{margin:.25rem 0 0;font-size:.875rem;color:var(--tp-muted);}',
    '.grid{list-style:none;margin:0;padding:0;display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px;}',
    '@media (min-width:640px){.grid{grid-template-columns:repeat(4,minmax(0,1fr));gap:16px;}}',
    '@media (min-width:1000px){.grid{grid-template-columns:repeat(5,minmax(0,1fr));gap:18px;}}',
    '.card{margin:0;min-width:0;}',
    '.poster{position:relative;aspect-ratio:2/3;overflow:hidden;border-radius:12px;background:var(--tp-card);cursor:pointer;box-shadow:0 4px 14px rgba(0,0,0,.45);}',
    '.poster img{display:block;width:100%;height:100%;object-fit:cover;transition:transform .3s ease;}',
    '@media (hover:hover){.poster:hover img{transform:scale(1.05);}}',
    '.poster::after{content:"";position:absolute;inset:auto 0 0 0;height:38%;background:linear-gradient(transparent,rgba(0,0,0,.8));pointer-events:none;}',
    '.rating{position:absolute;left:8px;bottom:8px;z-index:1;padding:2px 8px;border-radius:999px;background:rgba(0,0,0,.65);color:var(--tp-accent);font-size:.78rem;font-weight:700;}',
    '.lupa{position:absolute;top:8px;left:8px;z-index:2;display:flex;align-items:center;justify-content:center;width:40px;height:40px;padding:0;border:0;border-radius:50%;background:rgba(0,0,0,.72);color:#fff;cursor:pointer;transition:background .15s ease,color .15s ease,transform .15s ease;}',
    '@media (pointer:coarse){.lupa{width:44px;height:44px;}}',
    '.lupa:hover{background:var(--tp-accent);color:#000;transform:scale(1.08);}',
    'button:focus-visible{outline:3px solid var(--tp-accent);outline-offset:2px;}',
    '.name{display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden;margin:.45rem 0 0;font-size:.875rem;font-weight:600;line-height:1.25;color:#fff;}',
    '.year{margin:.1rem 0 0;font-size:.78rem;color:var(--tp-muted);}',
    // Carga (esqueletos)
    '.skel .poster{cursor:default;animation:tp-pulse 1.3s ease-in-out infinite;}',
    '.skel .poster::after{display:none;}',
    '.skel .line{height:.8rem;margin-top:.55rem;border-radius:4px;background:var(--tp-card);animation:tp-pulse 1.3s ease-in-out infinite;}',
    '.skel .line.short{width:55%;}',
    '@keyframes tp-pulse{50%{opacity:.45;}}',
    '@media (prefers-reduced-motion:reduce){.skel .poster,.skel .line{animation:none;}.poster img,.lupa{transition:none;}}',
    // Mensajes de error / vacío
    '.msg{margin:1rem 0;padding:1.5rem 1rem;border-radius:10px;background:rgba(160,0,30,.25);text-align:center;}',
    '.msg p{margin:0 0 .75rem;}',
    // Paginación
    '.pager{display:flex;align-items:center;justify-content:center;gap:12px;margin-top:1.25rem;}',
    '.pager .pos{min-width:9.5rem;text-align:center;font-size:.9rem;color:var(--tp-muted);}',
    '.btn{min-height:44px;padding:0 1.25rem;border:0;border-radius:999px;background:var(--tp-accent);color:#000;font:inherit;font-weight:700;cursor:pointer;transition:filter .15s ease,opacity .15s ease;}',
    '.btn:hover:not(:disabled){filter:brightness(1.1);}',
    '.btn:disabled{opacity:.35;cursor:not-allowed;}',
    '.btn.ghost{background:rgba(255,255,255,.12);color:#fff;}',
    '@media (max-width:560px){.pager{gap:8px;}.pager .btn{flex:1 1 0;padding:0 .5rem;}.pager .pos{flex:0 0 auto;min-width:0;font-size:.8rem;}}',
    // Ventana de sinopsis
    'dialog{position:fixed;inset:0;margin:auto;width:min(720px,94vw);max-height:90vh;height:fit-content;padding:0;border:0;border-radius:14px;background:var(--tp-bg);color:var(--tp-text);overflow:auto;box-shadow:0 20px 60px rgba(0,0,0,.6);}',
    'dialog::backdrop{background:rgba(0,0,0,.78);}',
    '.close{position:absolute;top:8px;right:8px;z-index:3;width:44px;height:44px;border:0;border-radius:50%;background:rgba(255,255,255,.14);color:#fff;font-size:26px;line-height:1;cursor:pointer;}',
    '.close:hover{background:rgba(255,255,255,.28);}',
    '.sheet{display:grid;grid-template-columns:200px minmax(0,1fr);grid-template-areas:"poster head" "poster text" "poster credit";grid-template-rows:auto 1fr auto;column-gap:22px;padding:24px;}',
    '.m-poster{grid-area:poster;width:200px;aspect-ratio:2/3;object-fit:cover;border-radius:10px;background:var(--tp-card);}',
    '.m-head{grid-area:head;padding-right:40px;}',
    '.m-title{margin:0 0 .25rem;font-size:1.5rem;line-height:1.2;font-weight:700;color:#fff;}',
    '.m-orig{margin:0 0 .35rem;font-size:.9rem;color:var(--tp-muted);}',
    '.m-meta{margin:0 0 .9rem;font-size:.9rem;color:var(--tp-accent);}',
    '.m-text{grid-area:text;margin:0 0 1rem;line-height:1.6;}',
    '.m-text.dim{color:var(--tp-muted);font-style:italic;}',
    '.m-credit{grid-area:credit;margin:0;font-size:.8rem;color:var(--tp-muted);}',
    '.m-credit a{color:#7fc8ff;}',
    // Móvil: la ventana sube desde abajo (hoja inferior) y el póster se reduce
    '@media (max-width:560px){',
    'dialog{inset:auto 0 0 0;width:100%;max-width:100%;max-height:88vh;margin:0;border-radius:18px 18px 0 0;}',
    '.sheet{grid-template-columns:92px minmax(0,1fr);grid-template-areas:"poster head" "text text" "credit credit";grid-template-rows:auto;column-gap:14px;padding:18px 16px 24px;}',
    '.m-poster{width:92px;}',
    '.m-head{padding-right:44px;}',
    '.m-title{font-size:1.15rem;}',
    '.m-text{margin-top:.9rem;font-size:.98rem;}',
    '}'
  ].join('\n');

  function el(tag, cls, text) {
    var n = document.createElement(tag);
    if (cls) n.className = cls;
    if (text != null) n.textContent = text;
    return n;
  }

  function tmdb(path, params) {
    var qs = 'api_key=' + KEY;
    Object.keys(params || {}).forEach(function (k) { qs += '&' + k + '=' + encodeURIComponent(params[k]); });
    return fetch(API + path + '?' + qs).then(function (r) {
      if (!r.ok) throw new Error('TMDB ' + r.status);
      return r.json();
    });
  }

  var genreCache = {}; // por idioma: { id: nombre }
  function loadGenres(lang) {
    if (!genreCache[lang]) {
      genreCache[lang] = tmdb('/genre/movie/list', { language: lang }).then(function (d) {
        var map = {};
        (d.genres || []).forEach(function (g) { map[g.id] = g.name; });
        return map;
      }).catch(function () { genreCache[lang] = null; return {}; });
    }
    return genreCache[lang];
  }

  class TmdbPopulares extends HTMLElement {
    constructor() {
      super();
      this.attachShadow({ mode: 'open' });
      this.page = 1;
      this.total = MAX_PAGES;
      this.movies = [];
      this.genres = {};
      this.cache = {};
      this.token = 0;
      this.modalToken = 0;
    }

    get lang() { return this.getAttribute('language') || 'es-MX'; }

    connectedCallback() {
      if (this._ready) return; // no se reconstruye si el elemento se mueve
      this._ready = true;
      this.build();
      this.load(1, false);
    }

    build() {
      var self = this;
      var root = this.shadowRoot;
      var style = document.createElement('style');
      style.textContent = CSS;

      var wrap = el('section', 'wrap');
      wrap.setAttribute('aria-label', this.getAttribute('heading') || 'Películas populares');

      var head = el('header', 'head');
      head.appendChild(el('h2', 'title', this.getAttribute('heading') || 'Películas populares'));
      head.appendChild(el('p', 'sub', 'Toca la lupa para leer la sinopsis'));

      this.grid = el('ul', 'grid');
      this.grid.setAttribute('aria-live', 'polite');

      this.msg = el('div', 'msg');
      this.msg.hidden = true;
      this.msgText = el('p');
      var retry = el('button', 'btn', 'Reintentar');
      retry.type = 'button';
      retry.addEventListener('click', function () { self.load(self.page, false); });
      this.msg.appendChild(this.msgText);
      this.msg.appendChild(retry);

      var pager = el('nav', 'pager');
      pager.setAttribute('aria-label', 'Paginación de películas');
      this.prev = el('button', 'btn ghost', '← Anterior');
      this.prev.type = 'button';
      this.pos = el('span', 'pos');
      this.pos.setAttribute('aria-live', 'polite');
      this.next = el('button', 'btn', 'Siguiente →');
      this.next.type = 'button';
      pager.appendChild(this.prev);
      pager.appendChild(this.pos);
      pager.appendChild(this.next);

      this.prev.addEventListener('click', function () { if (self.page > 1) self.load(self.page - 1, true); });
      this.next.addEventListener('click', function () { if (self.page < self.total) self.load(self.page + 1, true); });

      // Un solo oyente para toda la cuadrícula: lupa o clic en el póster abren la sinopsis
      this.grid.addEventListener('click', function (ev) {
        var card = ev.target.closest('.card');
        if (!card || card.classList.contains('skel')) return;
        var i = Number(card.getAttribute('data-i'));
        if (self.movies[i]) self.openDetail(self.movies[i]);
      });

      wrap.appendChild(head);
      wrap.appendChild(this.grid);
      wrap.appendChild(this.msg);
      wrap.appendChild(pager);

      this.buildDialog();
      root.appendChild(style);
      root.appendChild(wrap);
      root.appendChild(this.dlg);
    }

    buildDialog() {
      var dlg = el('dialog');
      dlg.setAttribute('aria-labelledby', 'tp-m-title');

      var close = el('button', 'close', '×');
      close.type = 'button';
      close.setAttribute('aria-label', 'Cerrar');

      var sheet = el('div', 'sheet');
      var poster = el('img', 'm-poster');
      poster.alt = '';
      poster.referrerPolicy = 'no-referrer';
      poster.onerror = function () { poster.onerror = null; poster.src = PLACEHOLDER; };

      var head = el('div', 'm-head');
      var title = el('h3', 'm-title');
      title.id = 'tp-m-title';
      var orig = el('p', 'm-orig');
      var meta = el('p', 'm-meta');
      head.appendChild(title);
      head.appendChild(orig);
      head.appendChild(meta);

      var text = el('p', 'm-text');
      var credit = el('p', 'm-credit');

      sheet.appendChild(poster);
      sheet.appendChild(head);
      sheet.appendChild(text);
      sheet.appendChild(credit);
      dlg.appendChild(close);
      dlg.appendChild(sheet);

      function shut() { if (typeof dlg.close === 'function') dlg.close(); else dlg.removeAttribute('open'); }
      close.addEventListener('click', shut);
      dlg.addEventListener('click', function (ev) { if (ev.target === dlg) shut(); }); // clic en el fondo

      this.dlg = dlg;
      this.m = { poster: poster, title: title, orig: orig, meta: meta, text: text, credit: credit };
    }

    // ---------- Datos ----------
    fetchPage(page) {
      var key = this.lang + ':' + page;
      if (this.cache[key]) return Promise.resolve(this.cache[key]);
      var self = this;
      return Promise.all([
        tmdb('/movie/popular', { language: this.lang, page: page }),
        loadGenres(this.lang)
      ]).then(function (res) {
        self.genres = res[1] || {};
        self.cache[key] = res[0];
        return res[0];
      });
    }

    load(page, scroll) {
      var self = this;
      var token = ++this.token;
      this.page = page;
      this.msg.hidden = true;
      this.showSkeleton();
      this.updatePager(true);

      this.fetchPage(page).then(function (data) {
        if (token !== self.token) return;
        self.movies = data.results || [];
        self.total = Math.max(1, Math.min(data.total_pages || 1, MAX_PAGES));
        self.renderCards();
        self.updatePager(false);
        if (scroll) self.scrollToTop();
      }).catch(function (err) {
        if (token !== self.token) return;
        console.warn('tmdb-populares: no se pudo cargar', err);
        self.grid.textContent = '';
        self.msgText.textContent = 'No se pudieron cargar las películas. Revisa tu conexión.';
        self.msg.hidden = false;
        self.updatePager(true);
      });
    }

    // ---------- Pintado ----------
    showSkeleton() {
      this.grid.textContent = '';
      this.grid.setAttribute('aria-busy', 'true');
      for (var i = 0; i < SKELETONS; i++) {
        var li = el('li', 'card skel');
        li.appendChild(el('div', 'poster'));
        li.appendChild(el('div', 'line'));
        li.appendChild(el('div', 'line short'));
        this.grid.appendChild(li);
      }
    }

    renderCards() {
      var self = this;
      this.grid.textContent = '';
      this.grid.removeAttribute('aria-busy');
      this.movies.forEach(function (m, i) { self.grid.appendChild(self.buildCard(m, i)); });
    }

    buildCard(m, i) {
      var li = el('li', 'card');
      li.setAttribute('data-i', i);

      var poster = el('div', 'poster');
      var img = el('img');
      img.alt = '';
      img.loading = 'lazy';
      img.decoding = 'async';
      img.width = 342;
      img.height = 513;
      img.referrerPolicy = 'no-referrer';
      img.onerror = function () { img.onerror = null; img.src = PLACEHOLDER; };
      img.src = m.poster_path ? IMG + m.poster_path : PLACEHOLDER;
      poster.appendChild(img);

      if (m.vote_count) poster.appendChild(el('span', 'rating', '★ ' + m.vote_average.toFixed(1)));

      var lupa = el('button', 'lupa');
      lupa.type = 'button';
      lupa.title = 'Ver sinopsis';
      lupa.setAttribute('aria-label', 'Ver sinopsis de ' + m.title);
      lupa.innerHTML = LUPA_SVG; // SVG fijo del componente, sin datos externos
      poster.appendChild(lupa);

      li.appendChild(poster);
      li.appendChild(el('p', 'name', m.title));
      var year = (m.release_date || '').slice(0, 4);
      if (year) li.appendChild(el('p', 'year', year));
      return li;
    }

    updatePager(busy) {
      this.prev.disabled = busy || this.page <= 1;
      this.next.disabled = busy || this.page >= this.total;
      this.pos.textContent = 'Página ' + this.page + ' de ' + this.total;
    }

    scrollToTop() {
      if (this.getBoundingClientRect().top < 0) {
        var calm = window.matchMedia && matchMedia('(prefers-reduced-motion: reduce)').matches;
        this.scrollIntoView({ behavior: calm ? 'auto' : 'smooth', block: 'start' });
      }
    }

    // ---------- Sinopsis ----------
    openDetail(movie) {
      var self = this;
      var m = this.m;
      var token = ++this.modalToken;
      var year = (movie.release_date || '').slice(0, 4);

      m.poster.src = movie.poster_path ? IMG + movie.poster_path : PLACEHOLDER;
      m.title.textContent = movie.title + (year ? ' (' + year + ')' : '');
      var sameName = (movie.original_title || '').toLowerCase() === (movie.title || '').toLowerCase();
      m.orig.textContent = movie.original_title && !sameName ? 'Título original: ' + movie.original_title : '';
      m.orig.hidden = !m.orig.textContent;

      var parts = [];
      if (movie.vote_count) parts.push('★ ' + movie.vote_average.toFixed(1));
      var names = (movie.genre_ids || []).map(function (id) { return self.genres[id]; }).filter(Boolean);
      if (names.length) parts.push(names.slice(0, 3).join(', '));
      m.meta.textContent = parts.join('  ·  ');
      m.meta.hidden = !parts.length;

      m.credit.textContent = '';
      var link = el('a', null, 'Ver en TMDB');
      link.href = 'https://www.themoviedb.org/movie/' + movie.id + '?language=' + this.lang;
      link.target = '_blank';
      link.rel = 'noopener noreferrer';
      m.credit.appendChild(document.createTextNode('Datos de TMDB · '));
      m.credit.appendChild(link);

      if (movie.overview) {
        m.text.className = 'm-text';
        m.text.textContent = movie.overview;
      } else {
        // Sin sinopsis en este idioma: se intenta en inglés
        m.text.className = 'm-text dim';
        m.text.textContent = 'Buscando sinopsis…';
        tmdb('/movie/' + movie.id, { language: 'en-US' }).then(function (d) {
          if (token !== self.modalToken) return;
          if (d.overview) {
            m.text.className = 'm-text';
            m.text.textContent = d.overview + ' (sinopsis disponible solo en inglés)';
          } else {
            m.text.textContent = 'Esta película aún no tiene sinopsis en TMDB.';
          }
        }).catch(function () {
          if (token !== self.modalToken) return;
          m.text.textContent = 'No se pudo consultar la sinopsis.';
        });
      }

      if (!this.dlg.open) {
        if (typeof this.dlg.showModal === 'function') this.dlg.showModal(); else this.dlg.setAttribute('open', '');
      }
    }
  }

  customElements.define('tmdb-populares', TmdbPopulares);
})();
