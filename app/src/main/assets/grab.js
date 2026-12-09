/*
 * 只负责把页面 HTML 拿回来，不做任何解析。
 * 解析在 Kotlin 里用 jsoup 做（见 CourseHtmlParser），这样能拿真实页面写单元测试。
 */
(function () {
  function collect() {
    var parts = [];
    function walk(d, depth) {
      if (!d || depth > 3) return;
      var html = '';
      try { html = d.documentElement ? d.documentElement.outerHTML : ''; } catch (e) { html = ''; }
      if (html) parts.push(html);
      var frames = [];
      try { frames = d.querySelectorAll('iframe,frame'); } catch (e) { return; }
      for (var i = 0; i < frames.length; i++) {
        var fd = null;
        try { fd = frames[i].contentDocument; } catch (e) { fd = null; }
        if (fd) walk(fd, depth + 1);
      }
    }
    walk(document, 0);
    return parts.join('\n<!-- frame -->\n');
  }

  window.__grabHtml = collect;

  /*
   * 诊断信息：课表页到底是「没加载出来」还是「加载出来了但结构不一样」。
   * 只看主文档，iframe 单独标注，避免把 iframe 里的表格算进主文档计数。
   */
  window.__grabDiag = function () {
    function info(doc) {
      var o = { url: '', title: '', tables: 0, timetableCon: 0, monday: false, kbTable: false };
      try { o.url = doc.location ? doc.location.href : ''; } catch (e) { o.url = '(跨域)'; }
      try { o.title = doc.title || ''; } catch (e) { o.title = ''; }
      try {
        o.tables = doc.querySelectorAll('table').length;
        o.timetableCon = doc.querySelectorAll('div.timetable_con').length;
        o.kbTable = !!doc.querySelector('table[id^=kbgrid_table_]');
        var body = doc.body ? doc.body.innerText : '';
        o.monday = body.indexOf('星期一') >= 0;
      } catch (e) { o.err = String(e); }
      return o;
    }
    var frames = [];
    try {
      var list = document.querySelectorAll('iframe,frame');
      for (var i = 0; i < list.length; i++) {
        var fd = null;
        try { fd = list[i].contentDocument; } catch (e) { fd = null; }
        if (fd) frames.push(info(fd));
      }
    } catch (e) { /* ignore */ }
    return JSON.stringify({ main: info(document), frames: frames });
  };

  window.__pageInfo = function () {
    var body = '';
    try { body = document.body ? document.body.innerText : ''; } catch (e) { body = ''; }
    return JSON.stringify({
      url: location.href,
      title: document.title || '',
      tables: document.querySelectorAll('table').length,
      hasMonday: body.indexOf('星期一') >= 0
    });
  };
})()
