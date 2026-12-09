package com.diing.helper.feature.auth

/**
 * 只做“写入登录控件”，不读取网页里的账号密码，不读取 Cookie，不提交表单。
 * 自动填充必须由用户显式操作或用户开启记住密码后触发。
 *
 * 学校有两套登录页：统一认证（CAS）和正方教务 V9，账号框的 id/name 不一样，
 * 而且正方登录表单可能是页面脚本后渲染出来的，所以这里：
 * - 先按常见 id/name 找账号框，找不到就在同一个表单（或附近容器）里找最近的可见文本框；
 * - 主文档找不到就去同源 iframe 里找；
 * - 一次没找到时挂一个 MutationObserver，表单渲染出来后自动补填（最多 10 秒）。
 */
object CredentialAutofill {
    fun buildScript(account: String, password: String): String = """
        (function(){
          try {
            var ACC = ${jsString(account)};
            var PWD = ${jsString(password)};
            function visible(el) {
              if (!el || el.disabled) return false;
              var st = window.getComputedStyle(el);
              if (st.display === 'none' || st.visibility === 'hidden' || st.opacity === '0') return false;
              var r = el.getBoundingClientRect();
              return r.width > 0 && r.height > 0;
            }
            function setVal(el, v) {
              var proto = el.tagName === 'TEXTAREA'
                ? window.HTMLTextAreaElement.prototype
                : window.HTMLInputElement.prototype;
              var desc = Object.getOwnPropertyDescriptor(proto, 'value');
              if (desc && desc.set) desc.set.call(el, v); else el.value = v;
              el.dispatchEvent(new Event('input', { bubbles: true }));
              el.dispatchEvent(new Event('change', { bubbles: true }));
            }
            function docs() {
              var list = [document];
              var fs = document.querySelectorAll('iframe');
              for (var i = 0; i < fs.length; i++) {
                try { var d = fs[i].contentDocument; if (d) list.push(d); } catch (e) {}
              }
              return list;
            }
            function findPwd(doc) {
              var ps = doc.querySelectorAll('input[type="password"]');
              for (var i = 0; i < ps.length; i++) { if (visible(ps[i])) return ps[i]; }
              return null;
            }
            function findUser(doc, pwd) {
              var sels = [
                '#username', 'input[name="username"]', 'input[name="userName"]',
                'input[name="account"]', 'input[name="yhm"]', '#yhm',
                'input[id="username"]', 'input[id="account"]',
                'input[autocomplete="username"]'
              ];
              var root = (pwd && pwd.closest('form')) || doc;
              for (var s = 0; s < sels.length; s++) {
                var el = root.querySelector(sels[s]);
                if (el && visible(el)) return el;
              }
              if (pwd) {
                var all = root.querySelectorAll('input[type="text"], input[type="email"], input[type="tel"]');
                for (var i = 0; i < all.length; i++) {
                  if (visible(all[i]) && all[i] !== pwd) return all[i];
                }
                var box = pwd.parentElement;
                for (var k = 0; k < 4 && box; k++) {
                  var cands = box.querySelectorAll('input[type="text"], input[type="email"]');
                  for (var j = 0; j < cands.length; j++) {
                    if (visible(cands[j])) return cands[j];
                  }
                  box = box.parentElement;
                }
              }
              return null;
            }
            function fillOnce() {
              var ds = docs();
              var sawPwd = false;
              for (var i = 0; i < ds.length; i++) {
                var doc = ds[i];
                var pwd = findPwd(doc);
                if (!pwd) continue;
                sawPwd = true;
                var user = findUser(doc, pwd);
                if (!user) return 'no-username';
                setVal(user, ACC);
                setVal(pwd, PWD);
                if (pwd.value !== PWD) return 'write-failed';
                return 'filled';
              }
              return sawPwd ? 'no-username' : 'no-password';
            }
            var first = fillOnce();
            if (first === 'filled') return 'filled';
            // 表单可能是脚本后渲染的：盯一段时间，出现就填，填上就停。
            if (!window.__dkAutoFillWatching) {
              window.__dkAutoFillWatching = true;
              var tries = 0;
              var timer = setInterval(function() {
                tries++;
                if (fillOnce() === 'filled' || tries > 20) {
                  clearInterval(timer);
                  window.__dkAutoFillWatching = false;
                }
              }, 500);
              try {
                var mo = new MutationObserver(function() {
                  if (fillOnce() === 'filled') {
                    mo.disconnect();
                    clearInterval(timer);
                    window.__dkAutoFillWatching = false;
                  }
                });
                mo.observe(document.documentElement, { childList: true, subtree: true });
              } catch (e) {}
            }
            return first;
          } catch (e) {
            return 'error';
          }
        })()
    """.trimIndent()

    private fun jsString(value: String): String = buildString {
        append('"')
        value.forEach { ch ->
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '<' -> append("\\u003c")
                '>' -> append("\\u003e")
                '&' -> append("\\u0026")
                else -> {
                    if (ch.code < 0x20) {
                        append("\\u")
                        append(ch.code.toString(16).padStart(4, '0'))
                    } else {
                        append(ch)
                    }
                }
            }
        }
        append('"')
    }
}
