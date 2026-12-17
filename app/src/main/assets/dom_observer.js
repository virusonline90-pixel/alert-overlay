/*
 * Script injetado no widget oficial do LivePix (best-effort).
 *
 * 1) Deixa o documento transparente e ajusta o cartao do widget (o template
 *    oficial "notification/code" tem 600x130 CSS px) ao tamanho da janela:
 *    quando a janela e' menor que 600 CSS px, aplica zoom proporcional para o
 *    cartao aparecer inteiro em vez de cortado.
 * 2) Reserva uma faixa no topo para a barra de controles do app.
 * 3) Observa o DOM em busca de alertas (texto com "R$", bits, doacao etc.) e
 *    envia o texto detectado para o app pelo bridge Android.
 *
 * NAO usa nenhuma API oficial do LivePix. E uma observacao de DOM sujeita a
 * quebrar se o widget mudar de estrutura. Nao forja alertas.
 */
(function () {
  if (window.__livepixOverlayInstalled) return;
  window.__livepixOverlayInstalled = true;

  function notify(type, payload) {
    try {
      if (window.AlertOverlayBridge && typeof window.AlertOverlayBridge.onEvent === 'function') {
        window.AlertOverlayBridge.onEvent(type, JSON.stringify(payload || {}));
      }
    } catch (e) {}
  }

  // 1) Transparencia + faixa para a barra de controles
  try {
    var st = document.createElement('style');
    st.id = '__lp_overlay_style';
    st.textContent =
      'html,body,#app{background:transparent !important;background-color:transparent !important;}' +
      '*{scrollbar-width:none;}' +
      'html,body{margin:0 !important;padding:0 !important;overflow:hidden !important;}';
    (document.head || document.documentElement).appendChild(st);
  } catch (e) {}

  // 1b) Escala somente da MENSAGEM do cartao do widget (nao a janela).
  // Faixa configuravel: 10% a 200%. Reduzir a fonte tambem reduz line-height
  // e max-height para evitar que a mensagem seja cortada.
  var MSG_STYLE_ID = '__lp_message_style';
  function applyMessageScale(scaleRaw) {
    try {
      var z = Number(scaleRaw);
      if (!isFinite(z) || z <= 0) z = 1;
      z = Math.max(0.1, Math.min(2, z));
      var el = document.getElementById(MSG_STYLE_ID);
      if (!el) {
        el = document.createElement('style');
        el.id = MSG_STYLE_ID;
        (document.head || document.documentElement).appendChild(el);
      }
      el.textContent = z === 1 ? '' :
        '#app p{font-size:' + (25 * z).toFixed(2) + 'px !important;' +
        'line-height:' + (28 * z).toFixed(2) + 'px !important;' +
        'max-height:' + (60 * z).toFixed(2) + 'px !important;}';
      window.__lpMessageScale = z;
    } catch (e) {}
  }
  window.__lpSetMessageScale = applyMessageScale;

  // 2) Auto-ajuste do cartao ao espaco util da janela (largura E altura),
  //    respeitando a escala do alerta (10%..200%). O zoom no cartao usa o
  //    viewport virtual da WebView, entao nao fica limitado pela textura.
  var CARD_W = 600;
  var CARD_H = 130;
  var alertScale = 1;
  var isLivepixPage = (location.hostname || '').indexOf('livepix.gg') >= 0;
  var controlsPad = isLivepixPage ? 34 : 0;

  function findContainer() {
    var list = document.querySelectorAll('.livepix--widget--animation-container');
    return list && list.length ? list[list.length - 1] : null;
  }

  function fit() {
    try {
      var w = window.innerWidth || document.documentElement.clientWidth || 0;
      var h = window.innerHeight || document.documentElement.clientHeight || 0;
      // Quando a janela esta colapsada (1x1) nao mexe no zoom.
      if (w < 50 || h < 30) return;
      var usableH = Math.max(1, h - controlsPad);
      var z = Math.min(w / CARD_W, usableH / CARD_H) * alertScale;
      z = Math.max(0.05, Math.min(4, z));
      if (Math.abs(z - 1) < 0.001) z = 1;
      var el = findContainer();
      if (el) {
        var val = z === 1 ? '' : String(Math.round(z * 1000) / 1000);
        if (el.style.zoom !== val) el.style.zoom = val;
      }
    } catch (e) {}
  }

  // A faixa de 34 px no topo so existe quando a barra de controles aparece.
  function setControlsVisible(visible) {
    controlsPad = (isLivepixPage && visible) ? 34 : 0;
    var el = document.getElementById('__lp_controls_pad');
    if (!el) {
      el = document.createElement('style');
      el.id = '__lp_controls_pad';
      (document.head || document.documentElement).appendChild(el);
    }
    el.textContent = '#app{padding-top:' + controlsPad +
      'px !important;box-sizing:border-box !important;}';
    fit();
  }
  window.__lpSetControlsVisible = setControlsVisible;

  function setAlertScale(scale) {
    var n = Number(scale);
    alertScale = (isFinite(n) && n > 0) ? Math.max(0.1, Math.min(2, n)) : 1;
    fit();
  }
  window.__lpSetAlertScale = setAlertScale;

  // Padrao: controles visiveis. O app envia o estado real ao carregar a pagina.
  setControlsVisible(true);
  try {
    window.addEventListener('resize', fit);
    if (typeof ResizeObserver !== 'undefined') {
      var ro = new ResizeObserver(fit);
      ro.observe(document.documentElement);
    }
  } catch (e) {}

  // 3) Observacao de DOM
  var seen = (typeof WeakSet !== 'undefined') ? new WeakSet() : null;
  var timers = [];

  function textOf(el) {
    if (!el) return '';
    try {
      return String(el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim();
    } catch (e) { return ''; }
  }

  function classAndId(el) {
    try {
      return ((el.className && el.className.toString) ? el.className.toString() : '') + ' ' + (el.id || '');
    } catch (e) { return ''; }
  }

  function isAlertLike(el, txt) {
    if (!txt || txt.length < 4 || txt.length > 400) return false;
    var c = classAndId(el);
    if (/alert|notif|donat|tip|event/i.test(c)) return true;
    if (/(?:R\$|US\$|[$€£])\s?\d/.test(txt)) return true;
    if (/\b(bits|doa[cç][aã]o|donat\w*|tip)\b/i.test(txt)) return true;
    return false;
  }

  function extract(el, txt) {
    var amountMatch = txt.match(/(?:R\$|US\$|[$€£])\s?[\d.,]+/i);
    var amount = amountMatch ? amountMatch[0].replace(/\s+/g, ' ').toUpperCase() : '';
    var lines = [];
    try {
      var walker = document.createTreeWalker(el, NodeFilter.SHOW_TEXT, null, false);
      var n;
      while ((n = walker.nextNode())) {
        var s = String(n.nodeValue || '').replace(/\s+/g, ' ').trim();
        if (s) lines.push(s);
      }
    } catch (e) {}
    if (!lines.length) lines = [txt];
    var rest = [];
    for (var i = 0; i < lines.length; i++) {
      if (/^(?:R\$|US\$|[$€£])\s?[\d.,]+$/i.test(lines[i])) continue;
      rest.push(lines[i]);
    }
    var name = rest.length ? rest[0].slice(0, 60) : '';
    var message = rest.length > 1 ? rest.slice(1).join(' ').slice(0, 200) : '';
    return {
      name: name,
      amount: amount,
      message: message,
      raw: (txt + ' | ' + classAndId(el)).slice(0, 300)
    };
  }

  function scan(root) {
    if (!root || (root.nodeType !== 1 && root.nodeType !== 9)) return;
    var candidates = [];
    if (root.nodeType === 1 && isAlertLike(root, textOf(root))) candidates.push(root);
    if (root.querySelectorAll) {
      var sel = '[class*="alert" i],[class*="notif" i],[class*="donat" i],[class*="tip" i],[id*="alert" i]';
      var all;
      try { all = root.querySelectorAll(sel); } catch (e) { all = []; }
      for (var i = 0; i < all.length && candidates.length < 8; i++) candidates.push(all[i]);
      // Fallback: qualquer descendente cujo texto contenha valor em R$ (o
      // template oficial mostra o valor formatado pelo LivePix).
      if (!candidates.length) {
        var desc;
        try { desc = root.querySelectorAll('div,p,span'); } catch (e) { desc = []; }
        for (var k = 0; k < desc.length && candidates.length < 4; k++) {
          var d = desc[k];
          // prefere o menor elemento que ainda contem o valor
          if (d.children && d.children.length > 3) continue;
          var t = textOf(d);
          if (/(?:R\$|US\$|[$€£])\s?\d/.test(t) && t.length <= 300) candidates.push(d);
        }
      }
    }
    for (var j = 0; j < candidates.length; j++) {
      var el = candidates[j];
      if (el.nodeType !== 1) continue;
      if (seen) {
        if (seen.has(el)) continue;
        seen.add(el);
      }
      var txt = textOf(el);
      if (!isAlertLike(el, txt)) continue;
      var data = extract(el, txt);
      if (!data.name && !data.amount && !data.message) continue;
      notify('alert', data);
    }
  }

  function onMutations(muts) {
    var added = [];
    for (var i = 0; i < muts.length; i++) {
      var m = muts[i];
      if (m.type === 'childList') {
        for (var k = 0; k < m.addedNodes.length; k++) {
          var n = m.addedNodes[k];
          if (n.nodeType === 1) added.push(n);
          else if (n.nodeType === 3 && m.target && m.target.nodeType === 1) added.push(m.target);
        }
      } else if (m.type === 'characterData' && m.target && m.target.parentElement) {
        added.push(m.target.parentElement);
      }
    }
    fit();
    if (!added.length) return;
    var t = setTimeout(function () {
      fit();
      for (var i = 0; i < added.length; i++) scan(added[i]);
    }, 220);
    timers.push(t);
    if (timers.length > 40) {
      var old = timers.shift();
      try { clearTimeout(old); } catch (e) {}
    }
  }

  function start() {
    if (!document.body) { setTimeout(start, 250); return; }
    fit();
    scan(document.body);
    try {
      var mo = new MutationObserver(onMutations);
      mo.observe(document.body, { childList: true, subtree: true, characterData: true });
      window.__lpObserver = mo;
    } catch (e) {}
    notify('ready', { url: String(location.href || ''), title: document.title || '' });
  }

  // Reaplica o zoom quando o container do widget for criado tardiamente.
  var fitTimer = setInterval(fit, 500);
  setTimeout(function () { clearInterval(fitTimer); }, 20000);
  start();
})();
