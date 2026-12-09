/*
 * 移植自拾光课程表（ShiGuangSchedule）
 * https://github.com/ShiGuangSchedule/shiguangschedule
 * Copyright (C) 2025 XingHeYuZhuan
 * Licensed under the Apache License, Version 2.0
 *
 * 广西中医药大学 · 正方 jwglxt 课表导入适配
 *
 * 按拾光课程表（ShiGuangSchedule，Apache-2.0）的适配脚本协议编写：
 *   window.shiguangBridgePromise.saveImportedCourses(json)
 *   window.shiguangBridge.showToast(message)
 *   window.shiguangBridge.notifyTaskCompletion()
 *
 * 数据来源与拾光仓库里的正方适配一致：直接请求教务系统的课表 JSON 接口
 *   POST /jwglxt/kbcx/xskbcx_cxXsgrkb.html?gnmkdm=N2151
 *   body: xnm=<学年>&xqm=<学期码>&kzlx=ck&xsdm=
 * 返回 kbList，字段 kcmc/xqj/jc/zcd/cdmc/xqmc/xm。
 */
(function () {
    'use strict';

    var FALLBACK_TOTAL_WEEKS = 20;

    function clean(v) {
        return v == null ? '' : String(v).replace(/\u00a0/g, ' ').replace(/\s+/g, ' ').trim();
    }

    function toast(msg) {
        try { window.shiguangBridge.showToast(msg); } catch (e) { console.log(msg); }
    }

    /** 结束本次任务：清掉 Native 的读取状态；成功保存过课程时 Native 会退回课表 */
    function finishTask() {
        try { window.shiguangBridge.notifyTaskCompletion(); } catch (e) { console.log(e); }
    }

    function baseUrl() {
        var m = String(location.pathname || '').match(/^(.*?\/jwglxt)(?:\/|$)/);
        return location.origin + (m ? m[1] : '/jwglxt');
    }

    function onJwxt() {
        return String(location.hostname || '').indexOf('jwxt.') === 0 ||
            String(location.pathname || '').indexOf('/jwglxt/') >= 0;
    }

    function readSelect(id) {
        var el = document.getElementById(id);
        if (!el || !el.value) return '';
        return String(el.value).trim();
    }

    function currentAcademicYear() {
        var now = new Date();
        var y = now.getFullYear();
        return String(now.getMonth() >= 8 ? y : y - 1);
    }

    function currentSemesterCode() {
        var month = new Date().getMonth() + 1;
        return (month >= 8 || month <= 1) ? '3' : '12';
    }

    /** 从课表查询页 HTML 里补读学年/学期下拉框 */
    function readOptionsFromIndex() {
        var url = baseUrl() + '/kbcx/xskbcx_cxXskbcxIndex.html?gnmkdm=N2151&layout=default';
        return fetch(url, { method: 'GET', credentials: 'include' })
            .then(function (r) { return r.text(); })
            .then(function (html) {
                var doc = new DOMParser().parseFromString(html, 'text/html');
                return {
                    xnm: doc.getElementById('xnm') ? String(doc.getElementById('xnm').value || '').trim() : '',
                    xqm: doc.getElementById('xqm') ? String(doc.getElementById('xqm').value || '').trim() : ''
                };
            })
            .catch(function () { return { xnm: '', xqm: '' }; });
    }

    function parseSection(text) {
        var s = clean(text);
        var m = s.match(/(\d+)\s*[-~—至]\s*(\d+)/);
        if (m) return { start: parseInt(m[1], 10), end: parseInt(m[2], 10) };
        m = s.match(/(\d+)/);
        if (m) {
            var n = parseInt(m[1], 10);
            return { start: n, end: n };
        }
        return null;
    }

    function parseWeeks(text) {
        var s = clean(text).replace(/，/g, ',').replace(/[（）]/g, function (c) {
            return c === '（' ? '(' : ')';
        });
        var oddOnly = s.indexOf('(单)') >= 0;
        var evenOnly = s.indexOf('(双)') >= 0;
        s = s.replace(/\((单|双)\)/g, '');

        var out = [];
        s.split(',').forEach(function (part) {
            part = part.trim();
            if (!part) return;
            var m = part.match(/(\d+)\s*[-~—至]\s*(\d+)/);
            var a, b;
            if (m) {
                a = parseInt(m[1], 10);
                b = parseInt(m[2], 10);
            } else {
                var n = part.match(/(\d+)/);
                if (!n) return;
                a = b = parseInt(n[1], 10);
            }
            if (!(a >= 1) || b < a) return;
            if (oddOnly && a % 2 === 0) a += 1;
            if (evenOnly && a % 2 !== 0) a += 1;
            for (var w = a; w <= b && w <= 30; w++) {
                if (oddOnly && w % 2 === 0) continue;
                if (evenOnly && w % 2 !== 0) continue;
                out.push(w);
            }
        });
        return Array.from(new Set(out)).sort(function (x, y) { return x - y; });
    }

    function normalizeName(name) {
        var s = clean(name);
        var m = s.match(/^[（(]([^（）()]+)[）)]\s*/);
        if (!m) return s;
        var rest = s.slice(m[0].length);
        return rest ? rest + '(' + m[1] + ')' : s;
    }

    /** 同一天、同一周次、同一门课且节次紧邻的，合并成一块 */
    function mergeCourses(list) {
        if (list.length <= 1) return list;
        list.sort(function (a, b) {
            return String(a.name).localeCompare(String(b.name)) ||
                String(a.teacher).localeCompare(String(b.teacher)) ||
                String(a.position).localeCompare(String(b.position)) ||
                a.day - b.day ||
                a.weeks.join(',').localeCompare(b.weeks.join(',')) ||
                a.startSection - b.startSection;
        });

        var step1 = [];
        var cur = list[0];
        for (var i = 1; i < list.length; i++) {
            var next = list[i];
            var same = cur.name === next.name && cur.teacher === next.teacher &&
                cur.position === next.position && cur.day === next.day &&
                cur.weeks.join(',') === next.weeks.join(',');
            if (same && cur.endSection + 1 === next.startSection) {
                cur.endSection = next.endSection;
            } else if (same && cur.startSection === next.startSection && cur.endSection === next.endSection) {
                continue;
            } else {
                step1.push(cur);
                cur = next;
            }
        }
        step1.push(cur);

        step1.sort(function (a, b) {
            return String(a.name).localeCompare(String(b.name)) ||
                String(a.teacher).localeCompare(String(b.teacher)) ||
                String(a.position).localeCompare(String(b.position)) ||
                a.day - b.day || a.startSection - b.startSection || a.endSection - b.endSection;
        });

        var out = [];
        var head = step1[0];
        for (var j = 1; j < step1.length; j++) {
            var item = step1[j];
            var sameSlot = head.name === item.name && head.teacher === item.teacher &&
                head.position === item.position && head.day === item.day &&
                head.startSection === item.startSection && head.endSection === item.endSection;
            if (sameSlot) {
                head.weeks = Array.from(new Set(head.weeks.concat(item.weeks))).sort(function (x, y) { return x - y; });
            } else {
                out.push(head);
                head = item;
            }
        }
        out.push(head);
        return out;
    }

    function mapKbList(kbList) {
        var out = [];
        (kbList || []).forEach(function (raw) {
            if (!raw || typeof raw !== 'object') return;
            var name = normalizeName(raw.kcmc);
            if (!name) return;
            var day = parseInt(raw.xqj, 10);
            if (!(day >= 1 && day <= 7)) return;
            var section = parseSection(raw.jcs != null ? raw.jcs : raw.jc);
            if (!section || !section.start) return;
            var weeks = parseWeeks(raw.zcd);
            if (!weeks.length) return;

            var loc = clean(raw.cdmc);
            var campus = clean(raw.xqmc);
            if (campus && loc.indexOf(campus) < 0) loc = clean(campus + ' ' + loc);

            out.push({
                name: name,
                teacher: clean(raw.xm),
                position: loc,
                day: day,
                startSection: section.start,
                endSection: Math.max(section.start, section.end),
                weeks: weeks
            });
        });
        return mergeCourses(out);
    }

    function fetchCourses(xnm, xqm) {
        var url = baseUrl() + '/kbcx/xskbcx_cxXsgrkb.html?gnmkdm=N2151';
        var body = 'xnm=' + encodeURIComponent(xnm) + '&xqm=' + encodeURIComponent(xqm) +
            '&kzlx=ck&xsdm=';
        return fetch(url, {
            method: 'POST',
            credentials: 'include',
            headers: {
                'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8',
                'X-Requested-With': 'XMLHttpRequest'
            },
            body: body
        }).then(function (r) {
            if (!r.ok) throw new Error('HTTP ' + r.status);
            return r.text();
        });
    }

    async function run() {
        if (!onJwxt()) {
            toast('请先完成登录，进入教务系统后再点下载。');
            finishTask();
            return;
        }

        var xnm = readSelect('xnm');
        var xqm = readSelect('xqm');
        if (!xnm || !xqm) {
            var opts = await readOptionsFromIndex();
            xnm = xnm || opts.xnm;
            xqm = xqm || opts.xqm;
        }
        xnm = xnm || currentAcademicYear();
        xqm = xqm || currentSemesterCode();

        var text;
        try {
            text = await fetchCourses(xnm, xqm);
        } catch (e) {
            toast('课表请求失败：' + (e && e.message ? e.message : e) + '，请确认已登录。');
            finishTask();
            return;
        }

        var data;
        try {
            data = JSON.parse(text);
            if (typeof data === 'string') data = JSON.parse(data);
        } catch (e) {
            toast('教务系统返回的不是课表 JSON，可能登录已过期。');
            finishTask();
            return;
        }

        var courses = mapKbList(data && data.kbList);
        if (!courses.length) {
            toast('没有读到课程。请先在页面上选好学年/学期，确认课表已显示。');
            finishTask();
            return;
        }

        try {
            await window.shiguangBridgePromise.saveImportedCourses(JSON.stringify(courses));
        } catch (e) {
            toast('课程保存失败：' + (e && e.message ? e.message : e));
            finishTask();
            return;
        }

        var maxWeek = 0;
        courses.forEach(function (c) {
            c.weeks.forEach(function (w) { if (w > maxWeek) maxWeek = w; });
        });
        try {
            await window.shiguangBridgePromise.saveCourseConfig(JSON.stringify({
                semesterStartDate: null,
                semesterTotalWeeks: Math.max(maxWeek, FALLBACK_TOTAL_WEEKS) > 30 ? 30 : Math.max(maxWeek, FALLBACK_TOTAL_WEEKS),
                firstDayOfWeek: 1
            }));
        } catch (e) {
            // 配置保存失败不影响课程导入
        }

        window.shiguangBridge.notifyTaskCompletion();
    }

    run().catch(function (e) {
        toast('导入失败：' + (e && e.message ? e.message : e));
        finishTask();
    });
})();
