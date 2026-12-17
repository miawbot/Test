package com.miiuuu.miuse.slot

object AutoApproveJsEngine {

    private const val SHARED_DOM_HELPERS = """
        function isVis(el) {
            if (!el) return false;
            var r = el.getBoundingClientRect();
            if (r.width < 2 || r.height < 2) return false;
            var s = window.getComputedStyle(el);
            return s.display !== 'none' && s.visibility !== 'hidden' && parseFloat(s.opacity || '1') > 0.05;
        }
        function findComposer() {
            var list = document.querySelectorAll('textarea, [contenteditable="true"], [role="textbox"], input[type="text"]');
            var best = null;
            for (var i = list.length - 1; i >= 0; i--) {
                var el = list[i];
                var r = el.getBoundingClientRect();
                if (r.width < 60 || r.height < 16) continue;
                var ph = ((el.getAttribute('placeholder') || '') + ' ' + (el.getAttribute('aria-label') || '') + ' ' + (el.name || '')).toLowerCase();
                if (/email|phone|ponsel|password|cari|search/.test(ph)) continue;
                if (r.top > window.innerHeight * 0.45) return el;
                if (!best) best = el;
            }
            return best;
        }
        function findComposerContainer(composer) {
            if (!composer) return null;
            var form = composer.closest('form');
            if (form && form.getBoundingClientRect().height < 180) return form;
            var p = composer.parentElement;
            while (p && p !== document.body) {
                var r = p.getBoundingClientRect();
                if (r.height > 140) break;
                if (r.width > window.innerWidth * 0.65 && r.height >= 36) return p;
                p = p.parentElement;
            }
            return composer.parentElement || composer;
        }
        function findSendBtn(composer) {
            var btns = document.querySelectorAll('button, [role="button"]');
            for (var i = btns.length - 1; i >= 0; i--) {
                var b = btns[i];
                if (!isVis(b) || b.disabled || b.getAttribute('aria-disabled') === 'true') continue;
                var t = ((b.innerText || '') + ' ' + (b.getAttribute('aria-label') || '') + ' ' + (b.getAttribute('title') || '') + ' ' + (b.getAttribute('data-testid') || '')).toLowerCase();
                if (/(kirim|send|submit|post)/.test(t) && !/kirim pesan/.test(t)) return b;
            }
            if (composer) {
                var cr = composer.getBoundingClientRect();
                var parent = findComposerContainer(composer);
                if (parent) {
                    var pbtns = parent.querySelectorAll('button, [role="button"]');
                    var rightMost = null;
                    for (var j = 0; j < pbtns.length; j++) {
                        var pb = pbtns[j];
                        if (!isVis(pb) || pb.disabled) continue;
                        var pr = pb.getBoundingClientRect();
                        if (pr.left >= cr.left + cr.width * 0.5) {
                            if (!rightMost || pr.left > rightMost.getBoundingClientRect().left) rightMost = pb;
                        }
                    }
                    if (rightMost) return rightMost;
                }
            }
            return null;
        }
        function isNoise(txt) {
            if (!txt) return true;
            var s = txt.replace(/\s+/g, ' ').trim();
            if (s.length < 2) return true;
            var low = s.toLowerCase();
            if (low === 'muse' || low === 'miuse' || low === 'meta') return true;
            if (/kirim pesan|send a message|message muse/i.test(low) && s.length < 50) return true;
            if (/sedang bekerja|sedang pemanasan|warming up|masih mengirim|still sending|menghubungkan|connecting|is working|sedang berpikir|sedang mengetik|stop generating|berhenti membuat/i.test(low) && s.length < 80) return true;
            if (/^(\.\.\.|•••|···|—|-|\+|baru saja|just now|hari ini|today|kemarin|yesterday)$/i.test(low)) return true;
            if (/^\d{1,2}[:.]\d{2}(\s*(am|pm))?$/i.test(low)) return true;
            return false;
        }
        function getWorkingPhase() {
            try {
                var body = document.body ? (document.body.innerText || '') : '';
                if (/sedang pemanasan|warming up/i.test(body)) return 'sedang pemanasan...';
                if (/masih mengirim|still sending/i.test(body)) return 'masih mengirim...';
                if (/menghubungkan|connecting/i.test(body)) return 'menghubungkan...';
                if (/sedang bekerja|is working|sedang berpikir|sedang mengetik|stop generating/i.test(body)) return 'sedang bekerja...';
                var stopBtns = document.querySelectorAll('button, [role="button"]');
                for (var i = 0; i < stopBtns.length; i++) {
                    var b = stopBtns[i];
                    if (!isVis(b)) continue;
                    var lab = ((b.getAttribute('aria-label') || '') + ' ' + (b.getAttribute('title') || '')).toLowerCase();
                    if (/^(stop|berhenti|stop generating|cancel response|batalkan)$/i.test(lab.trim())) return 'sedang bekerja...';
                }
            } catch (e) {}
            return '';
        }
        function isMuseWorking() {
            return getWorkingPhase() !== '';
        }
        function normKey(s) {
            return String(s || '').replace(/\s+/g, ' ').trim().toLowerCase();
        }
        function findPromptDocBottom(snippet) {
            if (!snippet || snippet.length < 2) return -1;
            var lowSnip = snippet.toLowerCase();
            var W = window.innerWidth || 360;
            var bestBottom = -1;
            var all = document.querySelectorAll('div, p, span');
            for (var i = all.length - 1; i >= 0; i--) {
                var el = all[i];
                if (el.closest('textarea, input, [contenteditable="true"], form, nav, header')) continue;
                var r = el.getBoundingClientRect();
                if (r.width < 20 || r.height < 14 || r.height > 900) continue;
                // User bubble is usually on the right half
                if (r.left < W * 0.18) continue;
                var txt = (el.innerText || '').replace(/\s+/g, ' ').trim().toLowerCase();
                if (txt.length < lowSnip.length || txt.length > 2600) continue;
                if (txt.indexOf(lowSnip) >= 0) {
                    var docBot = r.bottom + (window.scrollY || 0);
                    if (docBot > bestBottom) bestBottom = docBot;
                }
            }
            return bestBottom;
        }
        function collectAssistantBubbles(composerBox) {
            var W = window.innerWidth || 360;
            var H = window.innerHeight || 780;
            var cTop = composerBox ? composerBox.getBoundingClientRect().top : (H - 120);
            var candidates = [];
            var all = document.querySelectorAll('div, article, section');
            for (var i = 0; i < all.length; i++) {
                var el = all[i];
                if (composerBox && composerBox.contains(el)) continue;
                if (el.closest('header, nav, footer, form, textarea, input, [contenteditable="true"], [role="navigation"], [role="banner"]')) continue;
                var r = el.getBoundingClientRect();
                if (r.width < 44 || r.width > W * 0.96 || r.height < 18 || r.height > H * 12) continue;
                if (r.bottom <= 42 || r.top >= cTop + 12) continue;
                if (r.left > W * 0.22) continue;
                var st = window.getComputedStyle(el);
                if (st.display === 'none' || st.visibility === 'hidden') continue;
                var bg = st.backgroundColor || '';
                var hasBg = bg && bg !== 'rgba(0, 0, 0, 0)' && bg !== 'transparent';
                if (!hasBg) continue;
                var txt = (el.innerText || '').replace(/\r/g, '').trim();
                if (!txt || isNoise(txt)) continue;
                var lines = txt.split('\n').map(function(x){ return x.trim(); }).filter(function(x){ return x && !isNoise(x); });
                var clean = lines.join('\n').trim();
                if (!clean || clean.length < 2) continue;
                candidates.push({ el: el, text: clean, top: r.top, bottom: r.bottom, docTop: r.top + (window.scrollY || 0) });
            }
            var leaf = [];
            for (var a = 0; a < candidates.length; a++) {
                var containsChild = false;
                for (var b = 0; b < candidates.length; b++) {
                    if (a !== b && candidates[a].el.contains(candidates[b].el)) {
                        containsChild = true;
                        break;
                    }
                }
                if (!containsChild) leaf.push(candidates[a]);
            }
            var out = [];
            for (var k = 0; k < leaf.length; k++) {
                if (out.length === 0 || out[out.length - 1].text !== leaf[k].text) {
                    out.push(leaf[k]);
                }
            }
            return out;
        }
    """

    /**
     * INSTANT REALTIME TOKEN SNIFFER (v3.1.0):
     * Injected at onPageStarted! Intercepts every fetch() & XMLHttpRequest JSON response
     * from Muse AI (plus localStorage / __NEXT_DATA__) so weekly usage %, sisa token,
     * plan name, and reset date appear INSTANTLY the exact millisecond login finishes!
     */
    const val TOKEN_NETWORK_SNIFFER_JS = """
        (function() {
            if (window.__miuseTokenSnifferInstalled) return;
            window.__miuseTokenSnifferInstalled = true;

            var MONTHS_ID = ['Jan','Feb','Mar','Apr','Mei','Jun','Jul','Agu','Sep','Okt','Nov','Des'];
            var lastPushSig = '';

            function formatResetDate(raw) {
                if (raw === null || raw === undefined) return '';
                var s = String(raw).trim();
                if (!s) return '';
                var num = Number(s);
                var dt = null;
                if (!isNaN(num) && num > 1700000000) {
                    dt = new Date(num > 1e12 ? num : num * 1000);
                } else if (/^\d{4}-\d{2}-\d{2}/.test(s)) {
                    dt = new Date(s);
                }
                if (dt && !isNaN(dt.getTime())) {
                    return dt.getDate() + ' ' + MONTHS_ID[dt.getMonth()];
                }
                if (s.length >= 2 && s.length <= 32) return s;
                return '';
            }

            function emitTokenPayload(found) {
                if (!found) return;
                var hasAny = (found.leftPercent >= 0) || (found.usedPercent >= 0) || !!found.tokenLabel || !!found.planName || !!found.resetText || !!found.vmId || !!found.email;
                if (!hasAny) return;
                if (found.usedPercent >= 0 && found.leftPercent < 0) found.leftPercent = Math.max(0, Math.min(100, 100 - found.usedPercent));
                if (found.leftPercent >= 0 && found.usedPercent < 0) found.usedPercent = Math.max(0, Math.min(100, 100 - found.leftPercent));
                if (!found.tokenLabel && found.leftPercent >= 0) found.tokenLabel = found.leftPercent + '%';
                if (!found.tokenLimit && (found.leftPercent >= 0 || found.usedPercent >= 0)) found.tokenLimit = '100% Mingguan';

                var sig = [found.leftPercent, found.usedPercent, found.tokenLabel, found.tokenLimit, found.extraTokens, found.planName, found.resetText, found.vmId, found.email].join('|');
                if (sig === lastPushSig) return;
                lastPushSig = sig;
                try {
                    if (window.MiuseBridge && window.MiuseBridge.onTokenDataLive) {
                        window.MiuseBridge.onTokenDataLive(JSON.stringify(found));
                    }
                } catch (e) {}
            }

            function scanObject(obj, out, depth) {
                if (!obj || typeof obj !== 'object' || depth > 7) return;
                if (Array.isArray(obj)) {
                    for (var i = 0; i < Math.min(obj.length, 30); i++) scanObject(obj[i], out, depth + 1);
                    return;
                }
                var keys = Object.keys(obj);
                var usedVal = -1, limitVal = -1, remVal = -1;

                for (var k = 0; k < keys.length; k++) {
                    var key = keys[k];
                    var val = obj[key];
                    var low = key.toLowerCase();

                    if (typeof val === 'number' && isFinite(val)) {
                        if (/^(used_?percent|percent_?used|usage_?percent|weekly_?usage_?percent|weekly_?percent_?used|utilization_?percent|quota_?used_?percent)$/.test(low) ||
                            (low.indexOf('percent') >= 0 && (low.indexOf('used') >= 0 || low.indexOf('usage') >= 0))) {
                            var pct = (val > 0 && val <= 1) ? Math.round(val * 100) : Math.round(val);
                            if (pct >= 0 && pct <= 100) out.usedPercent = pct;
                        } else if (/^(remaining_?percent|left_?percent|percent_?left|percent_?remaining)$/.test(low) ||
                            (low.indexOf('percent') >= 0 && (low.indexOf('left') >= 0 || low.indexOf('remain') >= 0))) {
                            var lpct = (val > 0 && val <= 1) ? Math.round(val * 100) : Math.round(val);
                            if (lpct >= 0 && lpct <= 100) out.leftPercent = lpct;
                        } else if (/^(used|tokens_?used|weekly_?used|usage|consumed|credits_?used)$/.test(low) && val >= 0) {
                            usedVal = val;
                        } else if (/^(limit|max|quota|tokens_?limit|weekly_?limit|total_?tokens|allowance|credits_?limit)$/.test(low) && val > 0) {
                            limitVal = val;
                        } else if (/^(remaining|left|tokens_?left|tokens_?remaining|weekly_?remaining|credits_?left)$/.test(low) && val >= 0) {
                            remVal = val;
                        } else if (/extra_?tokens|additional_?tokens|bonus_?tokens/.test(low) && val > 0) {
                            out.extraTokens = String(val);
                        } else if (/reset_?at|resets_?at|reset_?time|period_?end|next_?reset/.test(low) && val > 1700000000) {
                            var rd = formatResetDate(val);
                            if (rd) out.resetText = rd;
                        }
                    } else if (typeof val === 'string' && val.trim()) {
                        var sv = val.trim();
                        if (/reset_?at|resets_?at|reset_?date|period_?end|next_?reset|renew/.test(low)) {
                            var rds = formatResetDate(sv);
                            if (rds) out.resetText = rds;
                        } else if (/^(vm_?id|vmid|sandbox_?id|instance_?id|container_?id|machine_?id)$/.test(low) && sv.length >= 4 && sv.length <= 64) {
                            out.vmId = sv;
                        } else if (/^email$/.test(low) && sv.indexOf('@') > 0 && sv.length <= 80) {
                            out.email = sv;
                        } else if (/^(plan|plan_?name|tier|subscription_?tier|subscription_?plan|package)$/.test(low) && sv.length <= 28) {
                            if (/free|gratis/i.test(sv)) out.planName = 'Paket gratis';
                            else out.planName = sv;
                        }
                    } else if (val && typeof val === 'object') {
                        if (/usage|quota|limit|token|credit|billing|plan|sub|account|user|me|viewer|data|result|weekly/i.test(low) || depth < 2) {
                            scanObject(val, out, depth + 1);
                        }
                    }
                }

                // Derive exact percentages if numerator/denominator pair found in same object
                if (limitVal > 0) {
                    if (usedVal >= 0 && usedVal <= limitVal * 1.5) {
                        var up = Math.min(100, Math.max(0, Math.round((usedVal / limitVal) * 100)));
                        if (out.usedPercent < 0) out.usedPercent = up;
                    } else if (remVal >= 0 && remVal <= limitVal * 1.5) {
                        var lp = Math.min(100, Math.max(0, Math.round((remVal / limitVal) * 100)));
                        if (out.leftPercent < 0) out.leftPercent = lp;
                    }
                }
            }

            function inspectTextPayload(rawText) {
                if (!rawText || rawText.length < 8 || rawText.length > 350000) return;
                if (!/(usage|quota|token|limit|percent|weekly|reset|plan|tier|credit|digunakan|batas)/i.test(rawText)) return;
                try {
                    var parsed = JSON.parse(rawText);
                    var found = { leftPercent: -1, usedPercent: -1, tokenLabel: '', tokenLimit: '', extraTokens: '', planName: '', resetText: '', vmId: '', email: '' };
                    scanObject(parsed, found, 0);
                    emitTokenPayload(found);
                } catch (e) {}
            }

            // Hook window.fetch
            try {
                var origFetch = window.fetch;
                if (origFetch) {
                    window.fetch = function() {
                        var p = origFetch.apply(this, arguments);
                        try {
                            p.then(function(resp) {
                                try {
                                    if (!resp || !resp.clone) return;
                                    var ct = (resp.headers && resp.headers.get) ? (resp.headers.get('content-type') || '') : '';
                                    if (ct.indexOf('json') >= 0 || ct.indexOf('text') >= 0 || !ct) {
                                        resp.clone().text().then(inspectTextPayload).catch(function(){});
                                    }
                                } catch (ie) {}
                            }).catch(function(){});
                        } catch (pe) {}
                        return p;
                    };
                }
            } catch (fe) {}

            // Hook XMLHttpRequest
            try {
                var origSend = XMLHttpRequest.prototype.send;
                XMLHttpRequest.prototype.send = function() {
                    this.addEventListener('load', function() {
                        try {
                            if (typeof this.responseText === 'string') inspectTextPayload(this.responseText);
                        } catch (xe) {}
                    });
                    return origSend.apply(this, arguments);
                };
            } catch (xe2) {}

            // Also inspect __NEXT_DATA__ & localStorage immediately on boot
            function scanCachedStorage() {
                try {
                    if (window.__NEXT_DATA__) inspectTextPayload(JSON.stringify(window.__NEXT_DATA__));
                } catch (e) {}
                try {
                    for (var i = 0; i < localStorage.length; i++) {
                        var k = localStorage.key(i) || '';
                        if (/usage|quota|token|user|plan|sub|limit|billing|muse/i.test(k)) {
                            inspectTextPayload(localStorage.getItem(k) || '');
                        }
                    }
                } catch (e) {}
            }
            setTimeout(scanCachedStorage, 800);
            setTimeout(scanCachedStorage, 3000);
        })();
    """

    /**
     * SILENT BACKGROUND USAGE ENDPOINT PROBER:
     * Runs right when login succeeds to fetch usage stats without navigating away from chat.
     */
    const val SILENT_USAGE_FETCH_JS = """
        (function() {
            var paths = ['/api/usage', '/api/billing/usage', '/api/account/usage', '/api/user/usage', '/api/me', '/api/subscription', '/api/quota'];
            for (var i = 0; i < paths.length; i++) {
                try {
                    fetch(paths[i], { credentials: 'include', headers: { 'Accept': 'application/json' } }).catch(function(){});
                } catch (e) {}
            }
        })();
    """

    /**
     * UPGRADED AUTO APPROVE ENGINE (v3.1.0):
     * - Walks main DOM + open Shadow Roots
     * - Broad Indonesian & English permission matching + Custom user keywords
     * - Flashes emerald highlight border right before clicking so user visibly sees it work!
     */
    fun buildAutoApproveScript(
        enabled: Boolean,
        fullBypass: Boolean,
        hardFence: Boolean,
        visualHud: Boolean = true,
        customKeywordsCsv: String = ""
    ): String {
        val enFlag = if (enabled) "true" else "false"
        val bypassFlag = if (fullBypass) "true" else "false"
        val fenceFlag = if (hardFence) "true" else "false"
        val hudFlag = if (visualHud) "true" else "false"
        val escCustom = jsEscape(customKeywordsCsv)
        return """
        (function() {
            window.__miuseAutoApproveEnabled = $enFlag;
            window.__miuseFullBypass = $bypassFlag;
            window.__miuseHardFence = $fenceFlag;
            window.__miuseAutoApproveHud = $hudFlag;
            window.__miuseCustomApproveKeys = "$escCustom"
                .split(',')
                .map(function(x) { return x.trim().toLowerCase(); })
                .filter(function(x) { return x.length >= 2; });

            if (window.__miuseAutoApproveInstalled) {
                if (window.__miuseRunApproveScan) window.__miuseRunApproveScan();
                return;
            }
            window.__miuseAutoApproveInstalled = true;

            var lastClickMap = {};
            var debounceTimer = null;

            function cleanText(el) {
                return ((el.innerText || el.textContent || el.getAttribute('aria-label') || el.getAttribute('title') || el.value || '') + '')
                    .replace(/\s+/g, ' ').trim();
            }

            function collectClickables(root, out) {
                if (!root) return;
                try {
                    var list = root.querySelectorAll('button, [role="button"], input[type="submit"], input[type="button"], a[role="button"]');
                    for (var i = 0; i < list.length; i++) out.push(list[i]);
                    var all = root.querySelectorAll('*');
                    for (var j = 0; j < all.length; j++) {
                        if (all[j].shadowRoot) collectClickables(all[j].shadowRoot, out);
                    }
                } catch (e) {}
            }

            function hasSensitiveContext(el) {
                if (!window.__miuseHardFence) return false;
                var box = el.closest ? el.closest('[role="dialog"], [role="alertdialog"], section, article, form') : null;
                var txt = box ? (box.innerText || '').toLowerCase() : '';
                return /(pembayaran|payment|bayar|hapus akun|delete account|password|kata sandi|otp|kode verifikasi)/i.test(txt);
            }

            function matchesApproveButton(el, text) {
                var low = text.toLowerCase();
                if (!low || low.length > 42) return false;
                if (/(tolak|reject|deny|batal|cancel|hapus|delete|logout|keluar|skip|lewati|kirim|send|menu|beranda|tutup|close|stop|berhenti)/i.test(low)) return false;

                // 1. User custom keywords (exact or contains)
                var customs = window.__miuseCustomApproveKeys || [];
                for (var c = 0; c < customs.length; c++) {
                    if (low === customs[c] || (customs[c].length >= 4 && low.indexOf(customs[c]) >= 0)) return true;
                }

                // 2. Standard Indonesian & English approve buttons
                var exactApprove = /^(setuju|setujui|setujui semua|izinkan|izinkan sekali|izinkan selalu|beri izin|approve|approve all|allow|allow once|allow always|allow all|accept|accept all|confirm|konfirmasi|ya,?\s*izinkan|ya,?\s*setuju|ya,?\s*lanjutkan|yes,?\s*allow|yes,?\s*approve|trust|grant)$/i.test(low);
                if (exactApprove) return true;

                // 3. Full Auto Bypass inside dialogs / permission cards / tool approval cards
                if (window.__miuseFullBypass) {
                    var parentCard = el.closest ? el.closest('[role="dialog"], [role="alertdialog"], [data-testid*="permission"], [data-testid*="approve"], [class*="permission"], [class*="approve"], [class*="consent"], [class*="modal"], [class*="confirm"]') : null;
                    if (parentCard && /^(terima|lanjut|lanjutkan|continue|run|jalankan|execute|proceed|ok|oke|ya|yes|izinkan|setuju|approve|allow|konfirmasi)$/i.test(low)) {
                        return true;
                    }
                    // Also check immediate card text context for permission prompt wording
                    var near = el.parentElement && el.parentElement.parentElement ? el.parentElement.parentElement : null;
                    var nearTxt = near ? (near.innerText || '').toLowerCase() : '';
                    if (nearTxt.length < 400 && /(minta izin|izin|permission|approve|allow muse|izinkan muse|konfirmasi tindakan|confirm action)/i.test(nearTxt)) {
                        if (/(setuju|izin|allow|approve|lanjut|continue|run|jalankan|terima|ok|ya|yes|konfirmasi)/i.test(low)) return true;
                    }
                }
                return false;
            }

            function triggerApprovedClick(el, label) {
                try {
                    if (window.__miuseAutoApproveHud) {
                        var prevOut = el.style.outline;
                        var prevSh = el.style.boxShadow;
                        el.style.outline = '3px solid #10B981';
                        el.style.boxShadow = '0 0 14px rgba(16,185,129,0.85)';
                        setTimeout(function() {
                            try { el.style.outline = prevOut; el.style.boxShadow = prevSh; } catch (re) {}
                        }, 380);
                    }
                    el.dispatchEvent(new PointerEvent('pointerdown', { bubbles: true, cancelable: true }));
                    el.dispatchEvent(new MouseEvent('mousedown', { bubbles: true, cancelable: true }));
                    el.dispatchEvent(new MouseEvent('mouseup', { bubbles: true, cancelable: true }));
                    el.click();
                    if (window.MiuseBridge && window.MiuseBridge.onAutoApproved) {
                        window.MiuseBridge.onAutoApproved(label);
                    }
                } catch (ce) {}
            }

            function scanAndApprove() {
                if (!window.__miuseAutoApproveEnabled) return;
                try {
                    var btns = [];
                    collectClickables(document, btns);
                    var now = Date.now();
                    for (var i = 0; i < btns.length; i++) {
                        var el = btns[i];
                        if (el.disabled || el.getAttribute('aria-disabled') === 'true') continue;
                        var label = cleanText(el);
                        if (!matchesApproveButton(el, label)) continue;
                        var r = el.getBoundingClientRect();
                        if (r.width < 22 || r.height < 18) continue;
                        var st = window.getComputedStyle(el);
                        if (st.display === 'none' || st.visibility === 'hidden' || parseFloat(st.opacity || '1') <= 0.05) continue;
                        if (hasSensitiveContext(el)) continue;

                        var key = label + '@' + Math.round(r.top / 10);
                        if (lastClickMap[key] && (now - lastClickMap[key]) < 2600) continue;
                        lastClickMap[key] = now;

                        triggerApprovedClick(el, label);
                    }
                } catch (e) {}
            }

            window.__miuseRunApproveScan = scanAndApprove;

            function scheduleScan() {
                if (debounceTimer) return;
                debounceTimer = setTimeout(function() {
                    debounceTimer = null;
                    scanAndApprove();
                }, 220);
            }

            try {
                new MutationObserver(scheduleScan).observe(document.body || document.documentElement, { childList: true, subtree: true });
            } catch (e) {}
            setInterval(scanAndApprove, 900);
            setTimeout(scanAndApprove, 300);
        })();
        """.trimIndent()
    }

    /**
     * Forces Muse WebView to support & open our native In-App Browser:
     * 1. Overrides window.open() to launch In-App Browser directly.
     * 2. Intercepts clicks on external <a href> links.
     * 3. Watches chat prompts like "buka pr.social" / "open https://..." and triggers In-App Browser immediately!
     * 4. Records user prompt submissions for Monitor statistics.
     */
    fun buildBrowserAndPromptBridgeScript(autoOpenBrowser: Boolean): String {
        val autoFlag = if (autoOpenBrowser) "true" else "false"
        return """
        (function() {
            window.__miuseAutoOpenBrowser = $autoFlag;
            if (window.__miuseBrowserBridgeInstalled) return;
            window.__miuseBrowserBridgeInstalled = true;

            window.MiuseInAppBrowser = {
                available: true,
                open: function(url) {
                    if (window.MiuseBridge && window.MiuseBridge.onOpenInAppBrowser) {
                        window.MiuseBridge.onOpenInAppBrowser(String(url || ''));
                    }
                }
            };

            function isExternalUrl(url) {
                if (!url) return false;
                var u = String(url).trim();
                if (!/^https?:\/\//i.test(u)) return false;
                try {
                    var host = (new URL(u)).hostname.toLowerCase();
                    if (host.indexOf('muse.ai') >= 0) return false;
                    if (host.indexOf('meta.com') >= 0 || host.indexOf('meta.ai') >= 0) return false;
                    if (host.indexOf('facebook.com') >= 0 || host.indexOf('fb.com') >= 0 || host.indexOf('instagram.com') >= 0) return false;
                    if (host.indexOf('accounts.google.com') >= 0 || host.indexOf('appleid.apple.com') >= 0) return false;
                    return true;
                } catch (e) {
                    return false;
                }
            }

            function extractCommandUrl(text) {
                if (!text) return null;
                var t = String(text).trim();
                // Direct explicit command: "buka pr.social", "open example.com", "browser https://..."
                var mCmd = t.match(/(?:^|\s)(?:buka|bukain|open|visit|kunjungi|browser|web)\s+(https?:\/\/[^\s"'<>]+|[a-z0-9][a-z0-9\-]*\.[a-z]{2,}(?:\/[^\s"'<>]*)?)/i);
                if (mCmd && mCmd[1]) {
                    var raw = mCmd[1].replace(/[.,!?;:)]+$/, '');
                    if (!/^https?:\/\//i.test(raw)) raw = 'https://' + raw;
                    if (isExternalUrl(raw)) return raw;
                }
                return null;
            }

            // 1. Override window.open
            try {
                var origOpen = window.open;
                window.open = function(url) {
                    if (url && isExternalUrl(url) && window.MiuseBridge && window.MiuseBridge.onOpenInAppBrowser) {
                        window.MiuseBridge.onOpenInAppBrowser(String(url));
                        return null;
                    }
                    return origOpen ? origOpen.apply(window, arguments) : null;
                };
            } catch (e) {}

            // 2. Intercept external link clicks inside Muse chat
            document.addEventListener('click', function(ev) {
                try {
                    var a = ev.target && ev.target.closest ? ev.target.closest('a[href]') : null;
                    if (a) {
                        var href = a.href || a.getAttribute('href') || '';
                        if (isExternalUrl(href) && window.__miuseAutoOpenBrowser) {
                            ev.preventDefault();
                            ev.stopPropagation();
                            if (window.MiuseBridge && window.MiuseBridge.onOpenInAppBrowser) {
                                window.MiuseBridge.onOpenInAppBrowser(href);
                            }
                            return;
                        }
                    }

                    // Detect clicking send button to log prompt activity + check "buka <domain>" command
                    var btn = ev.target && ev.target.closest ? ev.target.closest('button, [role="button"]') : null;
                    if (btn) {
                        var lbl = ((btn.innerText || '') + ' ' + (btn.getAttribute('aria-label') || '') + ' ' + (btn.getAttribute('title') || '')).toLowerCase();
                        if (/(kirim|send|submit)/.test(lbl) && !/kirim pesan/.test(lbl)) {
                            captureCurrentComposerSubmission();
                        }
                    }
                } catch (e) {}
            }, true);

            var lastPromptTs = 0;
            function captureCurrentComposerSubmission() {
                var now = Date.now();
                if (now - lastPromptTs < 900) return;
                var list = document.querySelectorAll('textarea, [contenteditable="true"], [role="textbox"]');
                for (var i = list.length - 1; i >= 0; i--) {
                    var el = list[i];
                    var val = (el.value !== undefined ? el.value : (el.innerText || '')).trim();
                    if (!val) continue;
                    lastPromptTs = now;
                    if (window.MiuseBridge && window.MiuseBridge.onUserPromptSubmitted) {
                        window.MiuseBridge.onUserPromptSubmitted(val.substring(0, 200));
                    }
                    if (window.__miuseAutoOpenBrowser) {
                        var cmdUrl = extractCommandUrl(val);
                        if (cmdUrl && window.MiuseBridge && window.MiuseBridge.onOpenInAppBrowser) {
                            window.MiuseBridge.onOpenInAppBrowser(cmdUrl);
                        }
                    }
                    break;
                }
            }

            // Detect pressing Enter in composer
            document.addEventListener('keydown', function(ev) {
                if (ev.key === 'Enter' && !ev.shiftKey) {
                    captureCurrentComposerSubmission();
                }
            }, true);
        })();
        """.trimIndent()
    }


    /**
     * Keeps Muse web app 100% active when the slot Activity is in the background:
     * 1. Forces document.hidden = false & document.visibilityState = 'visible'.
     * 2. Blocks visibilitychange / pagehide / blur events from pausing Muse sockets or UI.
     * 3. Wraps requestAnimationFrame with a background fallback so React 18 / streaming bubbles
     *    keep painting into the DOM even while the Activity Surface is detached!
     */
    const val ALWAYS_VISIBLE_JS = """
        (function() {
            if (window.__miuseAlwaysVisibleInstalled) return;
            window.__miuseAlwaysVisibleInstalled = true;

            try {
                Object.defineProperty(document, 'hidden', { configurable: true, get: function() { return false; } });
                Object.defineProperty(document, 'visibilityState', { configurable: true, get: function() { return 'visible'; } });
                Object.defineProperty(document, 'webkitHidden', { configurable: true, get: function() { return false; } });
                Object.defineProperty(document, 'webkitVisibilityState', { configurable: true, get: function() { return 'visible'; } });
                Document.prototype.hasFocus = function() { return true; };
            } catch (e) {}

            try {
                var origDocAdd = Document.prototype.addEventListener;
                Document.prototype.addEventListener = function(type, listener, opts) {
                    var low = String(type || '').toLowerCase();
                    if (low === 'visibilitychange' || low === 'webkitvisibilitychange') return;
                    return origDocAdd.call(this, type, listener, opts);
                };
                var origWinAdd = window.addEventListener;
                window.addEventListener = function(type, listener, opts) {
                    var low = String(type || '').toLowerCase();
                    if (low === 'visibilitychange' || low === 'webkitvisibilitychange' || low === 'pagehide' || low === 'blur') return;
                    return origWinAdd.call(this, type, listener, opts);
                };
            } catch (e) {}

            // Background-safe requestAnimationFrame fallback (if VSync pauses in background, fire via timer!)
            try {
                var nativeRAF = window.requestAnimationFrame ? window.requestAnimationFrame.bind(window) : null;
                var nativeCAF = window.cancelAnimationFrame ? window.cancelAnimationFrame.bind(window) : null;
                var rafMap = {};
                var nextRafId = 100000;

                window.requestAnimationFrame = function(cb) {
                    var id = ++nextRafId;
                    var fired = false;
                    var entry = { natId: 0, timerId: 0 };
                    rafMap[id] = entry;

                    function runOnce(ts) {
                        if (fired) return;
                        fired = true;
                        delete rafMap[id];
                        if (entry.timerId) { clearTimeout(entry.timerId); entry.timerId = 0; }
                        if (entry.natId && nativeCAF) { try { nativeCAF(entry.natId); } catch (e) {} entry.natId = 0; }
                        try { cb(ts || performance.now()); } catch (ce) {}
                    }

                    if (nativeRAF) {
                        try {
                            entry.natId = nativeRAF(function(ts) { runOnce(ts); });
                        } catch (re) {}
                    }
                    entry.timerId = setTimeout(function() { runOnce(performance.now()); }, 45);
                    return id;
                };

                window.cancelAnimationFrame = function(id) {
                    var entry = rafMap[id];
                    if (entry) {
                        delete rafMap[id];
                        if (entry.timerId) clearTimeout(entry.timerId);
                        if (entry.natId && nativeCAF) { try { nativeCAF(entry.natId); } catch (e) {} }
                    } else if (nativeCAF) {
                        try { nativeCAF(id); } catch (e) {}
                    }
                };
            } catch (e) {}

            window.__miuseBgPulse = function() {
                try {
                    // Gently poke layout / scroll height without disturbing user
                    void (document.body && document.body.offsetHeight);
                } catch (e) {}
            };
        })();
    """

    /**
     * Native-triggered fallback to click Send if JS setTimeout didn't fire yet.
     * Uses window.__miusePendingSend guard so it NEVER double-sends!
     */
    const val CLICK_SEND_IF_PENDING_JS = """
        (function() {
            try {
                if (!window.__miusePendingSend) return;
                $SHARED_DOM_HELPERS
                var composer = findComposer();
                if (!composer) return;
                var val = (composer.value !== undefined ? composer.value : (composer.innerText || '')).trim();
                if (!val) {
                    window.__miusePendingSend = false;
                    return;
                }
                window.__miusePendingSend = false;
                var btn = findSendBtn(composer);
                if (btn) {
                    btn.click();
                } else {
                    composer.dispatchEvent(new KeyboardEvent('keydown', {key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true}));
                    composer.dispatchEvent(new KeyboardEvent('keyup', {key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true}));
                }
            } catch (e) {}
        })();
    """

    const val BASE_ENHANCEMENTS_JS = """
        (function() {
            if (!window.__miuseMultiFile) {
                window.__miuseMultiFile = true;
                var fixFiles = function() {
                    var els = document.querySelectorAll('input[type=file]');
                    for (var i = 0; i < els.length; i++) els[i].multiple = true;
                };
                fixFiles();
                setInterval(fixFiles, 4000);
            }
        })();
    """

    /**
     * Extracts current In-App Browser page content (URL, Title, Visible Text, Links/Buttons)
     * so the user can feed it directly to Muse AI with 1 tap!
     */
    const val EXTRACT_BROWSER_PAGE_JS = """
        (function() {
            try {
                var title = document.title || '';
                var url = location.href || '';
                var body = document.body ? (document.body.innerText || '') : '';
                body = body.replace(/\r/g, '').replace(/\n{3,}/g, '\n\n').trim();
                if (body.length > 1600) body = body.substring(0, 1600) + '...';
                return JSON.stringify({ url: url, title: title, text: body });
            } catch (e) {
                return JSON.stringify({ url: location.href || '', title: '', text: '' });
            }
        })();
    """

    /**
     * Actively tries to open Muse's Settings -> Usage screen to pull live weekly token stats,
     * then notifies MiuseBridge.onStateProbe() once detected.
     */
    const val ACTIVE_SYNC_USAGE_JS = """
        (function() {
            if (window.__miuseUsageSyncing) return;
            window.__miuseUsageSyncing = true;
            var step = 0;
            function clickMatching(regex) {
                var els = document.querySelectorAll('button, a, [role="button"], [role="menuitem"], [role="tab"]');
                for (var i = 0; i < els.length; i++) {
                    var el = els[i];
                    var r = el.getBoundingClientRect();
                    if (r.width < 12 || r.height < 12) continue;
                    var txt = ((el.innerText || el.textContent || '') + ' ' + (el.getAttribute('aria-label') || '') + ' ' + (el.getAttribute('title') || '')).trim();
                    if (regex.test(txt)) {
                        el.click();
                        return true;
                    }
                }
                return false;
            }
            var timer = setInterval(function() {
                step++;
                var body = document.body ? (document.body.innerText || '') : '';
                var hasUsage = /\d{1,3}\s*%\s*(used|terpakai|digunakan|left|tersisa)|batas\s*mingguan|diatur\s*ulang|paket\s*gratis|tokens?\s*left|token\s*tersisa|additional tokens|extra tokens/i.test(body);
                if (hasUsage || step >= 10) {
                    clearInterval(timer);
                    window.__miuseUsageSyncing = false;
                    return;
                }
                if (step === 1) {
                    if (!clickMatching(/^(usage|pemakaian|penggunaan|langganan|paket)$/i)) {
                        if (!clickMatching(/settings|pengaturan|setelan/i)) {
                            clickMatching(/menu|sidebar|navigation|drawer|profile|akun|more|lainnya/i);
                        }
                    }
                } else if (step === 3) {
                    if (!clickMatching(/usage|pemakaian|penggunaan|paket|langganan/i)) {
                        clickMatching(/settings|pengaturan|setelan/i);
                    }
                } else if (step === 5 || step === 7) {
                    clickMatching(/usage|pemakaian|penggunaan|plan|paket|langganan|billing/i);
                }
            }, 900);
        })();
    """

    private fun jsEscape(raw: String): String {
        return raw
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "")
    }


    fun buildBroadcastSendScript(rawMessage: String): String {
        val escaped = jsEscape(rawMessage)
        return """
        (function() {
            var msg = "$escaped";
            $SHARED_DOM_HELPERS
            var composer = findComposer();
            if (!composer) {
                if (window.MiuseBridge) window.MiuseBridge.onBroadcastResult(false, "Kolom chat tidak ditemukan (pastikan sudah login)");
                return;
            }
            composer.focus();
            if (composer.tagName === 'TEXTAREA' || composer.tagName === 'INPUT') {
                var proto = composer.tagName === 'TEXTAREA' ? window.HTMLTextAreaElement.prototype : window.HTMLInputElement.prototype;
                var setter = Object.getOwnPropertyDescriptor(proto, 'value');
                if (setter && setter.set) setter.set.call(composer, msg);
                else composer.value = msg;
                composer.dispatchEvent(new Event('input', { bubbles: true }));
                composer.dispatchEvent(new Event('change', { bubbles: true }));
            } else {
                try {
                    document.execCommand('selectAll', false, null);
                    document.execCommand('insertText', false, msg);
                } catch (e) {
                    composer.innerText = msg;
                }
                composer.dispatchEvent(new InputEvent('input', { bubbles: true, data: msg, inputType: 'insertText' }));
            }
            setTimeout(function() {
                var btn = findSendBtn(composer);
                if (btn) {
                    btn.click();
                    if (window.MiuseBridge) window.MiuseBridge.onBroadcastResult(true, "Terkirim");
                } else {
                    composer.dispatchEvent(new KeyboardEvent('keydown', {key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true}));
                    composer.dispatchEvent(new KeyboardEvent('keyup', {key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true}));
                    if (window.MiuseBridge) window.MiuseBridge.onBroadcastResult(true, "Terkirim (Enter)");
                }
            }, 400);
        })();
        """.trimIndent()
    }

    /**
     * Step 1 (Native-driven Talk Engine):
     * Marks all existing assistant bubbles with data-miuse-seen="1" + stores their text in __miuseOldTexts,
     * then types and sends the new message immediately. Returns JSON { ok, detail }.
     */
    fun buildSendTalkMessageScript(rawMessage: String): String {
        val escapedMsg = jsEscape(rawMessage)
        return """
        (function() {
            var msg = "$escapedMsg";
            $SHARED_DOM_HELPERS

            if (!window.__miuseOldTexts) window.__miuseOldTexts = {};
            var composer = findComposer();
            if (!composer) {
                return JSON.stringify({ ok: false, detail: "Kolom chat belum terbuka (sedang memuat / belum login)" });
            }

            // Stamp EVERY currently visible assistant bubble as SEEN so old chats can NEVER reappear!
            var composerBox = findComposerContainer(composer);
            var existing = collectAssistantBubbles(composerBox);
            for (var i = 0; i < existing.length; i++) {
                try { existing[i].el.setAttribute('data-miuse-seen', '1'); } catch (e) {}
                window.__miuseOldTexts[normKey(existing[i].text)] = 1;
            }
            window.__miuseLastSentNorm = normKey(msg);

            composer.focus();
            if (composer.tagName === 'TEXTAREA' || composer.tagName === 'INPUT') {
                var proto = composer.tagName === 'TEXTAREA' ? window.HTMLTextAreaElement.prototype : window.HTMLInputElement.prototype;
                var setter = Object.getOwnPropertyDescriptor(proto, 'value');
                if (setter && setter.set) setter.set.call(composer, msg);
                else composer.value = msg;
                composer.dispatchEvent(new Event('input', { bubbles: true }));
                composer.dispatchEvent(new Event('change', { bubbles: true }));
            } else {
                try {
                    document.execCommand('selectAll', false, null);
                    document.execCommand('insertText', false, msg);
                } catch (e) {
                    composer.innerText = msg;
                }
                composer.dispatchEvent(new InputEvent('input', { bubbles: true, data: msg, inputType: 'insertText' }));
            }

            window.__miusePendingSend = true;
            setTimeout(function() {
                if (!window.__miusePendingSend) return;
                var curVal = (composer.value !== undefined ? composer.value : (composer.innerText || '')).trim();
                if (!curVal) { window.__miusePendingSend = false; return; }
                window.__miusePendingSend = false;
                var btn = findSendBtn(composer);
                if (btn) {
                    btn.click();
                } else {
                    composer.dispatchEvent(new KeyboardEvent('keydown', {key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true}));
                    composer.dispatchEvent(new KeyboardEvent('keyup', {key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true}));
                }
            }, 240);

            return JSON.stringify({ ok: true, detail: "Terkirim" });
        })();
        """.trimIndent()
    }

    /**
     * Step 2 (Native-driven Talk Engine — invoked every 750ms by Android Handler!):
     * Cannot be throttled or frozen by Chromium background tab limits.
     * Auto-scrolls chat container to bottom, checks working/warming phase, and returns ONLY brand-new unseen Muse reply!
     */
    const val POLL_TALK_STATE_JS = """
        (function() {
            try {
                if (window.__miuseBgPulse) window.__miuseBgPulse();
                $SHARED_DOM_HELPERS

                // Auto-scroll active chat scroll container to bottom so latest Muse reply is always in view
                try {
                    var scs = document.querySelectorAll('div, main, section');
                    var bestSc = null;
                    var bestH = 0;
                    for (var s = 0; s < scs.length; s++) {
                        var sc = scs[s];
                        if (sc.scrollHeight > sc.clientHeight + 80 && sc.clientHeight > 220) {
                            var ov = window.getComputedStyle(sc).overflowY;
                            if (ov === 'auto' || ov === 'scroll') {
                                if (sc.clientHeight > bestH) { bestH = sc.clientHeight; bestSc = sc; }
                            }
                        }
                    }
                    if (bestSc) bestSc.scrollTop = bestSc.scrollHeight;
                } catch (se) {}

                var phase = getWorkingPhase();
                var composer = findComposer();
                var composerBox = findComposerContainer(composer);
                var bubbles = collectAssistantBubbles(composerBox);
                var oldSet = window.__miuseOldTexts || {};
                var sentNorm = window.__miuseLastSentNorm || '';

                var cand = '';
                for (var i = bubbles.length - 1; i >= 0; i--) {
                    var b = bubbles[i];
                    if (b.el.getAttribute('data-miuse-seen') === '1') continue;
                    var k = normKey(b.text);
                    if (!k || k === sentNorm || isNoise(b.text)) continue;
                    if (oldSet[k]) continue;
                    cand = b.text;
                    break;
                }

                return JSON.stringify({
                    phase: phase,
                    cand: cand.substring(0, 3500),
                    hasComposer: !!composer
                });
            } catch (e) {
                return JSON.stringify({ phase: '', cand: '', hasComposer: false });
            }
        })();
    """

    /**
     * Step 3 (Native-driven Talk Engine):
     * Stamps all current assistant bubbles as seen once finalized so they are never emitted again.
     */
    const val MARK_ALL_BUBBLES_SEEN_JS = """
        (function() {
            try {
                $SHARED_DOM_HELPERS
                if (!window.__miuseOldTexts) window.__miuseOldTexts = {};
                var composerBox = findComposerContainer(findComposer());
                var bubbles = collectAssistantBubbles(composerBox);
                for (var i = 0; i < bubbles.length; i++) {
                    try { bubbles[i].el.setAttribute('data-miuse-seen', '1'); } catch (e) {}
                    window.__miuseOldTexts[normKey(bubbles[i].text)] = 1;
                }
            } catch (e) {}
        })();
    """

    fun buildPullLastReplyScript(roomId: String): String {
        val escapedRoom = jsEscape(roomId)
        return """
        (function() {
            var roomId = "$escapedRoom";
            $SHARED_DOM_HELPERS
            var composerBox = findComposerContainer(findComposer());
            var bubbles = collectAssistantBubbles(composerBox);
            if (bubbles.length > 0) {
                var txt = bubbles[bubbles.length - 1].text;
                if (txt && window.MiuseBridge && window.MiuseBridge.onTalkReply) {
                    window.MiuseBridge.onTalkReply(roomId, "manual_" + Date.now(), txt.substring(0, 3500));
                }
            }
        })();
        """.trimIndent()
    }

    /**
     * Deep Muse AI Token, Plan, Weekly Limit, Extra Token, and Reset Time Probe.
     */
    const val PROBE_STATE_JS = """
        (function() {
            try {
                var path = (location.pathname || '').toLowerCase();
                var text = document.body ? (document.body.innerText || '') : '';
                var hasPwd = !!document.querySelector('input[type="password"]');
                var isLoginPage = /login|signin|sign-in|auth|checkpoint/.test(path) || hasPwd || /login atau buat akun|log in or create/i.test(text);
                var loggedIn = !isLoginPage && text.length > 40;

                var leftPct = -1;
                var usedPct = -1;
                var tokenLabel = '';
                var tokenLimit = '';
                var extraTokens = '';
                var planName = '';
                var resetText = '';
                var vmId = '';
                var emailFound = '';

                // 1. Parse % used / % left (supports ID & EN)
                var mUsed = text.match(/(\d{1,3})\s*%\s*(used|terpakai|digunakan)/i);
                var mLeft = text.match(/(\d{1,3})\s*%\s*(left|remaining|tersisa|sisa)/i);
                if (mUsed) {
                    usedPct = Math.min(100, Math.max(0, parseInt(mUsed[1], 10)));
                    leftPct = 100 - usedPct;
                } else if (mLeft) {
                    leftPct = Math.min(100, Math.max(0, parseInt(mLeft[1], 10)));
                    usedPct = 100 - leftPct;
                }

                // 2. Parse explicit token counts e.g. "(12.5k tokens left)" or "12,000 / 50,000 tokens"
                var mFrac = text.match(/([0-9.,]+[kKmM]?)\s*\/\s*([0-9.,]+[kKmM]?)\s*(?:tokens?|token)/i);
                if (mFrac) {
                    tokenLabel = mFrac[1];
                    tokenLimit = mFrac[2] + ' token';
                }
                var mTokLeft = text.match(/(?:sisa\s*token\s*(?:mingguan)?\s*[:\-]?\s*|\(\s*)([0-9.,]+[kKmM]?)\s*(?:tokens?\s*left|token\s*tersisa|tokens?)/i)
                    || text.match(/([0-9.,]+[kKmM]?)\s*(?:tokens?\s*left|token\s*tersisa)/i);
                if (mTokLeft && mTokLeft[1]) {
                    tokenLabel = mTokLeft[1] + ' token';
                }
                if (!tokenLabel && leftPct >= 0) {
                    tokenLabel = leftPct + '%';
                }

                // 3. Parse extra / additional tokens
                var mExtra = text.match(/(?:additional\s*tokens?|extra\s*tokens?\s*(?:left)?|token\s*ekstra\s*(?:tersisa)?)\s*[:\-]?\s*([0-9.,]+[kKmM]?)/i);
                if (mExtra && mExtra[1]) {
                    extraTokens = mExtra[1];
                }

                // 4. Parse plan name (supports "Paket gratis", "Paket Pro", "Free plan", etc.)
                var mPlan = text.match(/\b(Paket\s+(?:gratis|free|plus|pro|premium|max|ultra|team))\b|\b((?:Free|Plus|Pro|Premium|Max|Ultra|Team)\s+plan)\b|\b(?:plan|paket)\s*[:\-]\s*(Gratis|Free|Plus|Pro|Premium|Max|Ultra|Team)\b/i);
                if (mPlan) {
                    planName = (mPlan[1] || mPlan[2] || mPlan[3] || '').replace(/\s+/g, ' ').trim();
                }

                // 5. Parse reset time / schedule strictly (e.g. "Batas mingguan diatur ulang pada 18 Des", "Resets on Dec 18")
                var mReset = text.match(/(?:batas\s*mingguan\s*(?:diatur\s*ulang|diperbarui|reset)|weekly\s*limit\s*resets?|resets?\s*(?:on|in))\s*(?:pada|dalam|setiap|on|in|at)?\s*([0-9]{1,2}\s*[A-Za-z]{3,12}|[A-Za-z]{3,12}\s*[0-9]{1,2}|[0-9]{1,2}\s*(?:hari|jam|days?|hours?))/i);
                if (mReset && mReset[1]) {
                    var candReset = mReset[1].replace(/\s+/g, ' ').trim();
                    if (!/slot|dipakai|prompt|chat/i.test(candReset)) resetText = candReset;
                }

                // 6. If weekly limit wording found, normalize limit label
                if (!tokenLimit && (/batas\s*mingguan|weekly\s*limit/i.test(text) || usedPct >= 0 || leftPct >= 0)) {
                    tokenLimit = '100% Mingguan';
                }

                // 7. Parse VM ID from URL or visible text
                var mVmUrl = (location.href || '').match(/(?:vm[_\-]?id=|\/vms?\/|\/sandbox\/)([A-Za-z0-9_\-]{5,48})/i);
                if (mVmUrl && mVmUrl[1]) vmId = mVmUrl[1];
                if (!vmId) {
                    var mVmTxt = text.match(/\b(vm-[a-z0-9\-]{5,40})\b/i) || text.match(/(?:vm\s*id)\s*[:#]?\s*([a-z0-9_\-]{5,42})/i);
                    if (mVmTxt && mVmTxt[1]) vmId = mVmTxt[1];
                }
                var mEmail = text.match(/[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}/);
                if (mEmail && mEmail[0]) emailFound = mEmail[0];

                var tail = text.replace(/\s+/g, ' ').trim();
                tail = tail.substring(Math.max(0, tail.length - 180));

                if (window.MiuseBridge) {
                    window.MiuseBridge.onStateProbe(JSON.stringify({
                        loggedIn: loggedIn,
                        leftPercent: leftPct,
                        usedPercent: usedPct,
                        tokenLabel: tokenLabel,
                        tokenLimit: tokenLimit,
                        extraTokens: extraTokens,
                        planName: planName,
                        resetText: resetText,
                        vmId: vmId,
                        email: emailFound,
                        tailSig: tail
                    }));
                }
            } catch (e) {}
        })();
    """


    /**
     * Removes visual numbered element badges from Browser In-App.
     */
    const val CLEAR_BROWSER_BADGES_JS = """
        (function() {
            try {
                var old = document.querySelectorAll('.miuse-agent-badge');
                for (var i = 0; i < old.length; i++) old[i].remove();
            } catch (e) {}
        })();
    """

    /**
     * Scans visible interactive elements in Browser In-App, assigns deterministic data-miuse-id="1..N",
     * optionally renders non-blocking purple #N badges, and returns a structured snapshot JSON.
     */
    fun buildIndexBrowserDomScript(showBadges: Boolean): String {
        val badgeFlag = if (showBadges) "true" else "false"
        return """
        (function() {
            try {
                var showBadges = $badgeFlag;
                var old = document.querySelectorAll('.miuse-agent-badge');
                for (var i = 0; i < old.length; i++) old[i].remove();

                var W = window.innerWidth || 360;
                var H = window.innerHeight || 640;
                var selector = 'a[href], button, [role="button"], input:not([type="hidden"]), textarea, select, [contenteditable="true"], [onclick], [role="link"], [role="tab"]';
                var raw = document.querySelectorAll(selector);
                var elements = [];
                var idCounter = 1;

                function vis(el) {
                    if (!el) return false;
                    var r = el.getBoundingClientRect();
                    if (r.width < 12 || r.height < 12) return false;
                    if (r.bottom < -40 || r.top > H + 120 || r.right < 0 || r.left > W) return false;
                    var st = window.getComputedStyle(el);
                    return st.display !== 'none' && st.visibility !== 'hidden' && parseFloat(st.opacity || '1') > 0.05;
                }

                function getLabel(el) {
                    var txt = (el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim();
                    var ph = (el.getAttribute('placeholder') || '').trim();
                    var aria = (el.getAttribute('aria-label') || el.getAttribute('title') || '').trim();
                    var val = (el.tagName === 'INPUT' && (el.type === 'submit' || el.type === 'button')) ? (el.value || '') : '';
                    var best = txt || val || aria || ph || el.name || el.id || '';
                    return best.replace(/\s+/g, ' ').trim().substring(0, 60);
                }

                for (var j = 0; j < raw.length && idCounter <= 55; j++) {
                    var el = raw[j];
                    if (el.disabled || el.getAttribute('aria-disabled') === 'true') continue;
                    if (!vis(el)) continue;

                    var tag = (el.tagName || '').toLowerCase();
                    var type = (el.getAttribute('type') || '').toLowerCase();
                    var label = getLabel(el);
                    if (!label && tag !== 'input' && tag !== 'textarea' && tag !== 'select') continue;

                    var idStr = String(idCounter);
                    el.setAttribute('data-miuse-id', idStr);

                    var curVal = '';
                    if (tag === 'input' || tag === 'textarea' || tag === 'select') {
                        curVal = (type === 'password') ? (el.value ? '***' : '') : String(el.value || '').substring(0, 40);
                    }

                    elements.push({
                        id: idCounter,
                        tag: tag,
                        type: type,
                        label: label || (tag + (type ? ':' + type : '')),
                        value: curVal
                    });

                    if (showBadges) {
                        var r = el.getBoundingClientRect();
                        var b = document.createElement('div');
                        b.className = 'miuse-agent-badge';
                        b.textContent = '#' + idStr;
                        b.style.cssText = 'position:fixed;left:' + Math.max(2, Math.round(r.left)) + 'px;top:' + Math.max(2, Math.round(r.top)) + 'px;background:#6C4CE6;color:#fff;font:bold 10px/1 sans-serif;padding:2px 4px;border-radius:4px;z-index:2147483640;pointer-events:none;box-shadow:0 1px 3px rgba(0,0,0,0.35);';
                        document.documentElement.appendChild(b);
                    }
                    idCounter++;
                }

                var docH = Math.max(document.documentElement.scrollHeight || 0, document.body ? document.body.scrollHeight : 0, H);
                var scrollTop = window.scrollY || document.documentElement.scrollTop || 0;
                var scrollPct = docH <= H ? 100 : Math.min(100, Math.round(((scrollTop + H) / docH) * 100));

                var bodyText = document.body ? (document.body.innerText || '') : '';
                bodyText = bodyText.replace(/\r/g, '').replace(/\n{3,}/g, '\n\n').trim();
                if (bodyText.length > 1100) bodyText = bodyText.substring(0, 1100) + '...';

                return JSON.stringify({
                    url: location.href || '',
                    title: (document.title || '').substring(0, 90),
                    scrollPct: scrollPct,
                    elements: elements,
                    text: bodyText
                });
            } catch (e) {
                return JSON.stringify({ url: location.href || '', title: '', scrollPct: 0, elements: [], text: '' });
            }
        })();
        """.trimIndent()
    }

    /**
     * Executes a single Muse Agent action (CLICK, TYPE, TYPE_ENTER, SCROLL) inside Browser In-App.
     */
    fun buildExecuteBrowserActionScript(action: String, target: String, value: String): String {
        val escAct = jsEscape(action.uppercase())
        val escTarget = jsEscape(target.trim())
        val escVal = jsEscape(value)
        return """
        (function() {
            var act = "$escAct";
            var target = "$escTarget";
            var val = "$escVal";

            function flashEl(el) {
                try {
                    var prev = el.style.outline;
                    el.style.outline = '3px solid #10B981';
                    setTimeout(function() { el.style.outline = prev; }, 500);
                } catch (e) {}
            }

            function findTarget(t) {
                if (!t) return null;
                var numMatch = t.replace(/^#/, '').trim();
                if (/^\d+$/.test(numMatch)) {
                    var byId = document.querySelector('[data-miuse-id="' + numMatch + '"]');
                    if (byId) return byId;
                }
                var low = t.toLowerCase();
                var all = document.querySelectorAll('a[href], button, [role="button"], input, textarea, select, [contenteditable="true"]');
                for (var i = 0; i < all.length; i++) {
                    var el = all[i];
                    var r = el.getBoundingClientRect();
                    if (r.width < 10 || r.height < 10) continue;
                    var txt = ((el.innerText || el.textContent || '') + ' ' + (el.getAttribute('placeholder') || '') + ' ' + (el.getAttribute('aria-label') || '') + ' ' + (el.name || '')).toLowerCase();
                    if (txt.indexOf(low) >= 0) return el;
                }
                return null;
            }

            try {
                if (act === 'SCROLL') {
                    var dir = (target || val || 'down').toLowerCase();
                    var step = Math.round((window.innerHeight || 600) * 0.72);
                    if (dir === 'up') window.scrollBy(0, -step);
                    else if (dir === 'top') window.scrollTo(0, 0);
                    else if (dir === 'bottom') window.scrollTo(0, document.body ? document.body.scrollHeight : 99999);
                    else window.scrollBy(0, step);
                    return JSON.stringify({ ok: true, detail: 'Scroll ' + dir + ' berhasil' });
                }

                var el = findTarget(target);
                if (!el) {
                    return JSON.stringify({ ok: false, detail: 'Elemen ' + target + ' tidak ditemukan di layar' });
                }

                try { el.scrollIntoView({ behavior: 'auto', block: 'center' }); } catch (e) {}
                flashEl(el);

                if (act === 'CLICK') {
                    el.focus();
                    el.dispatchEvent(new MouseEvent('mousedown', { bubbles: true, cancelable: true }));
                    el.dispatchEvent(new MouseEvent('mouseup', { bubbles: true, cancelable: true }));
                    el.click();
                    var lbl = ((el.innerText || el.value || el.getAttribute('aria-label') || target) + '').replace(/\s+/g, ' ').trim().substring(0, 35);
                    return JSON.stringify({ ok: true, detail: 'Klik #' + target + ' (' + lbl + ') berhasil' });
                }

                if (act === 'TYPE' || act === 'TYPE_ENTER') {
                    el.focus();
                    var tag = (el.tagName || '').toUpperCase();
                    if (tag === 'SELECT') {
                        var opts = el.options || [];
                        var matched = false;
                        for (var k = 0; k < opts.length; k++) {
                            if (opts[k].value.toLowerCase() === val.toLowerCase() || opts[k].text.toLowerCase().indexOf(val.toLowerCase()) >= 0) {
                                el.selectedIndex = k;
                                matched = true;
                                break;
                            }
                        }
                        el.dispatchEvent(new Event('change', { bubbles: true }));
                        return JSON.stringify({ ok: matched, detail: matched ? ('Pilih opsi ' + val) : ('Opsi ' + val + ' tidak ditemukan') });
                    } else if (tag === 'INPUT' || tag === 'TEXTAREA') {
                        var proto = tag === 'TEXTAREA' ? window.HTMLTextAreaElement.prototype : window.HTMLInputElement.prototype;
                        var setter = Object.getOwnPropertyDescriptor(proto, 'value');
                        if (setter && setter.set) setter.set.call(el, val);
                        else el.value = val;
                        el.dispatchEvent(new Event('input', { bubbles: true }));
                        el.dispatchEvent(new Event('change', { bubbles: true }));
                    } else {
                        try {
                            document.execCommand('selectAll', false, null);
                            document.execCommand('insertText', false, val);
                        } catch (ce) {
                            el.innerText = val;
                        }
                        el.dispatchEvent(new InputEvent('input', { bubbles: true, data: val, inputType: 'insertText' }));
                    }

                    if (act === 'TYPE_ENTER') {
                        el.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true }));
                        el.dispatchEvent(new KeyboardEvent('keyup', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true }));
                        var form = el.closest ? el.closest('form') : null;
                        if (form) {
                            try { form.requestSubmit ? form.requestSubmit() : form.submit(); } catch (fe) {}
                        }
                    }
                    return JSON.stringify({ ok: true, detail: 'Ketik di #' + target + ' selesai' });
                }

                return JSON.stringify({ ok: false, detail: 'Aksi tidak dikenal: ' + act });
            } catch (e) {
                return JSON.stringify({ ok: false, detail: 'Error aksi: ' + (e.message || e) });
            }
        })();
        """.trimIndent()
    }

    /**
     * Sends Browser Agent snapshot prompt into Muse chat WebView and watches for Muse's next completed reply,
     * then invokes MiuseBridge.onAgentMuseReply(replyText) so the native controller executes the commands!
     */
    fun buildAgentSendAndWatchScript(rawPrompt: String, stepSeq: Int): String {
        val escaped = jsEscape(rawPrompt)
        return """
        (function() {
            var msg = "$escaped";
            var stepSeq = $stepSeq;
            $SHARED_DOM_HELPERS

            if (window.__miuseAgentTimer) {
                clearInterval(window.__miuseAgentTimer);
                window.__miuseAgentTimer = null;
            }

            var composer = findComposer();
            if (!composer) {
                if (window.MiuseBridge && window.MiuseBridge.onAgentMuseError) {
                    window.MiuseBridge.onAgentMuseError("Kolom chat Muse tidak ditemukan (pastikan sudah login)");
                }
                return;
            }

            var composerBox = findComposerContainer(composer);
            var beforeBubbles = collectAssistantBubbles(composerBox);
            var beforeCount = beforeBubbles.length;
            var beforeLastText = beforeCount > 0 ? beforeBubbles[beforeCount - 1].text : '';

            composer.focus();
            if (composer.tagName === 'TEXTAREA' || composer.tagName === 'INPUT') {
                var proto = composer.tagName === 'TEXTAREA' ? window.HTMLTextAreaElement.prototype : window.HTMLInputElement.prototype;
                var setter = Object.getOwnPropertyDescriptor(proto, 'value');
                if (setter && setter.set) setter.set.call(composer, msg);
                else composer.value = msg;
                composer.dispatchEvent(new Event('input', { bubbles: true }));
                composer.dispatchEvent(new Event('change', { bubbles: true }));
            } else {
                try {
                    document.execCommand('selectAll', false, null);
                    document.execCommand('insertText', false, msg);
                } catch (e) {
                    composer.innerText = msg;
                }
                composer.dispatchEvent(new InputEvent('input', { bubbles: true, data: msg, inputType: 'insertText' }));
            }

            setTimeout(function() {
                var btn = findSendBtn(composer);
                if (btn) {
                    btn.click();
                } else {
                    composer.dispatchEvent(new KeyboardEvent('keydown', {key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true}));
                    composer.dispatchEvent(new KeyboardEvent('keyup', {key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true}));
                }

                var ticks = 0;
                var sawWorking = false;
                var lastCand = '';
                var stableCount = 0;

                window.__miuseAgentTimer = setInterval(function() {
                    ticks++;
                    var working = isMuseWorking();
                    if (working) {
                        sawWorking = true;
                        stableCount = 0;
                        if (ticks < 120) return;
                    }
                    if (!sawWorking && ticks < 3) return;

                    var curBox = findComposerContainer(findComposer()) || composerBox;
                    var nowBubbles = collectAssistantBubbles(curBox);
                    var cand = '';
                    if (nowBubbles.length > 0) {
                        var newest = nowBubbles[nowBubbles.length - 1].text;
                        if (newest && newest !== beforeLastText && !isNoise(newest)) {
                            cand = newest;
                        } else if (nowBubbles.length > beforeCount) {
                            var joined = nowBubbles.slice(beforeCount).map(function(x){ return x.text; }).join('\n\n').trim();
                            if (joined && !isNoise(joined)) cand = joined;
                        }
                    }

                    if (cand) {
                        if (cand === lastCand) stableCount++;
                        else { lastCand = cand; stableCount = 0; }
                        if (stableCount >= 2 || ticks >= 120) {
                            clearInterval(window.__miuseAgentTimer);
                            window.__miuseAgentTimer = null;
                            if (window.MiuseBridge && window.MiuseBridge.onAgentMuseReply) {
                                window.MiuseBridge.onAgentMuseReply(stepSeq, cand.substring(0, 4000));
                            }
                        }
                    } else if (ticks >= 120) {
                        clearInterval(window.__miuseAgentTimer);
                        window.__miuseAgentTimer = null;
                        if (window.MiuseBridge && window.MiuseBridge.onAgentMuseError) {
                            window.MiuseBridge.onAgentMuseError("Timeout menunggu balasan Muse (120 detik)");
                        }
                    }
                }, 950);
            }, 450);
        })();
        """.trimIndent()
    }

    const val STOP_AGENT_WATCHER_JS = """
        (function() {
            if (window.__miuseAgentTimer) {
                clearInterval(window.__miuseAgentTimer);
                window.__miuseAgentTimer = null;
            }
        })();
    """


    // ==================== NATIVE ONBOARDING (EMAIL + OTP + PROFILE + AUTO-VM) ====================

    fun buildFillEmailAndSendOtpScript(email: String): String {
        val esc = jsEscape(email)
        return """
        (function() {
            var email = "$esc";
            function setNativeVal(el, v) {
                el.focus();
                var proto = el.tagName === 'TEXTAREA' ? window.HTMLTextAreaElement.prototype : window.HTMLInputElement.prototype;
                var d = Object.getOwnPropertyDescriptor(proto, 'value');
                if (d && d.set) d.set.call(el, v); else el.value = v;
                el.dispatchEvent(new Event('input', { bubbles: true }));
                el.dispatchEvent(new Event('change', { bubbles: true }));
            }
            // Click initial Login / Sign up / Continue with email if email input not yet visible
            var emailEl = document.querySelector('input[type="email"], input[name*="email" i], input[autocomplete="email"], input[placeholder*="email" i]');
            if (!emailEl) {
                var btns = document.querySelectorAll('button, a, [role="button"]');
                for (var i = 0; i < btns.length; i++) {
                    var t = (btns[i].innerText || btns[i].getAttribute('aria-label') || '').trim().toLowerCase();
                    if (/email|log in|login|sign in|sign up|masuk|daftar|get started|mulai/i.test(t) && t.length < 40) {
                        btns[i].click();
                        break;
                    }
                }
                return JSON.stringify({ ok: false, stage: 'CLICKED_ENTRY', detail: 'Membuka form email...' });
            }
            setNativeVal(emailEl, email);
            setTimeout(function() {
                var btns = document.querySelectorAll('button, [role="button"], input[type="submit"]');
                for (var j = 0; j < btns.length; j++) {
                    var b = btns[j];
                    if (b.disabled) continue;
                    var t = (b.innerText || b.value || b.getAttribute('aria-label') || '').trim().toLowerCase();
                    if (/continue|lanjut|next|send|kirim|code|otp|submit|masuk|daftar|sign in|log in/i.test(t) && !/google|apple|facebook|meta/i.test(t)) {
                        b.click();
                        return;
                    }
                }
                emailEl.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', keyCode: 13, which: 13, bubbles: true }));
            }, 350);
            return JSON.stringify({ ok: true, stage: 'EMAIL_SENT', detail: 'Email dimasukkan & mengirim kode OTP...' });
        })();
        """.trimIndent()
    }

    fun buildSubmitOtpScript(otpCode: String): String {
        val esc = jsEscape(otpCode.replace(Regex("[^0-9A-Za-z]"), ""))
        return """
        (function() {
            var code = "$esc";
            function setNativeVal(el, v) {
                el.focus();
                var d = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value');
                if (d && d.set) d.set.call(el, v); else el.value = v;
                el.dispatchEvent(new Event('input', { bubbles: true }));
                el.dispatchEvent(new Event('change', { bubbles: true }));
            }
            var inputs = Array.prototype.slice.call(document.querySelectorAll('input')).filter(function(el) {
                var t = (el.type || '').toLowerCase();
                if (t === 'hidden' || t === 'checkbox' || t === 'radio' || t === 'submit') return false;
                var r = el.getBoundingClientRect();
                return r.width > 12 && r.height > 12;
            });
            var otpSingle = inputs.filter(function(el) {
                var maxl = parseInt(el.getAttribute('maxlength') || '0', 10);
                return maxl === 1;
            });
            if (otpSingle.length >= 4) {
                for (var i = 0; i < Math.min(otpSingle.length, code.length); i++) {
                    setNativeVal(otpSingle[i], code.charAt(i));
                }
            } else {
                var target = document.querySelector('input[autocomplete="one-time-code"], input[name*="code" i], input[name*="otp" i], input[placeholder*="code" i], input[placeholder*="kode" i], input[inputmode="numeric"]') || inputs[0];
                if (!target) return JSON.stringify({ ok: false, detail: 'Kolom OTP belum muncul di halaman.' });
                setNativeVal(target, code);
            }
            setTimeout(function() {
                var btns = document.querySelectorAll('button, [role="button"], input[type="submit"]');
                for (var j = 0; j < btns.length; j++) {
                    var b = btns[j];
                    if (b.disabled) continue;
                    var t = (b.innerText || b.value || '').trim().toLowerCase();
                    if (/verify|verifikasi|continue|lanjut|confirm|konfirmasi|submit|next|masuk/i.test(t) && !/resend|kirim ulang/i.test(t)) {
                        b.click();
                        return;
                    }
                }
            }, 350);
            return JSON.stringify({ ok: true, detail: 'Kode OTP dikirim untuk verifikasi...' });
        })();
        """.trimIndent()
    }

    fun buildFillProfileScript(firstName: String, lastName: String, dob: String): String {
        val fEsc = jsEscape(firstName)
        val lEsc = jsEscape(lastName)
        val dEsc = jsEscape(dob)
        return """
        (function() {
            var fn = "$fEsc", ln = "$lEsc", dob = "$dEsc";
            function setNativeVal(el, v) {
                if (!el || !v) return;
                el.focus();
                var d = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value');
                if (d && d.set) d.set.call(el, v); else el.value = v;
                el.dispatchEvent(new Event('input', { bubbles: true }));
                el.dispatchEvent(new Event('change', { bubbles: true }));
            }
            var firstEl = document.querySelector('input[name*="first" i], input[placeholder*="first" i], input[placeholder*="depan" i], input[autocomplete="given-name"]');
            var lastEl = document.querySelector('input[name*="last" i], input[placeholder*="last" i], input[placeholder*="belakang" i], input[autocomplete="family-name"]');
            var fullEl = document.querySelector('input[name="name" i], input[placeholder*="full name" i], input[placeholder*="nama" i]');
            var dobEl = document.querySelector('input[type="date"], input[name*="birth" i], input[name*="dob" i], input[placeholder*="birth" i], input[placeholder*="lahir" i], input[placeholder*="yyyy" i]');
            if (firstEl) setNativeVal(firstEl, fn);
            if (lastEl) setNativeVal(lastEl, ln);
            if (!firstEl && !lastEl && fullEl) setNativeVal(fullEl, (fn + ' ' + ln).trim());
            if (dobEl) {
                var valDob = dob;
                if (dobEl.type === 'date' && /^\d{2}-\d{2}-\d{4}$/.test(dob)) {
                    var p = dob.split('-');
                    valDob = p[2] + '-' + p[1] + '-' + p[0];
                }
                setNativeVal(dobEl, valDob);
            }
            setTimeout(function() {
                var btns = document.querySelectorAll('button, [role="button"], input[type="submit"]');
                for (var j = 0; j < btns.length; j++) {
                    var b = btns[j];
                    if (b.disabled) continue;
                    var t = (b.innerText || b.value || '').trim().toLowerCase();
                    if (/continue|lanjut|save|simpan|finish|selesai|create|submit|next|mulai/i.test(t)) {
                        b.click();
                        return;
                    }
                }
            }, 400);
            return JSON.stringify({ ok: true });
        })();
        """.trimIndent()
    }

    const val ONBOARDING_STAGE_PROBE_JS = """
        (function() {
            try {
                var body = document.body ? (document.body.innerText || '') : '';
                var low = body.toLowerCase();
                var url = location.href || '';
                var hasComposer = !!document.querySelector('textarea, [contenteditable="true"][role="textbox"]');
                var vmId = '';
                var mVm = url.match(/(?:vm[_\-]?id=|\/vms?\/|\/sandbox\/)([A-Za-z0-9_\-]{5,48})/i) || body.match(/\b(vm-[a-z0-9\-]{5,40})\b/i);
                if (mVm && mVm[1]) vmId = mVm[1];

                // Auto-click Continue / Get Started / Accept on onboarding interstitials (Preparing VM -> Continue)
                var clickedContinue = false;
                if (!hasComposer && /preparing|setting up|almost ready|welcome|selamat datang|ready|siap|continue|lanjutkan/i.test(low)) {
                    var btns = document.querySelectorAll('button, [role="button"]');
                    for (var i = 0; i < btns.length; i++) {
                        var b = btns[i];
                        if (b.disabled) continue;
                        var bt = (b.innerText || '').trim().toLowerCase();
                        if (/^(continue|lanjut|lanjutkan|get started|mulai|start chatting|accept|setuju|ok)$/i.test(bt)) {
                            b.click();
                            clickedContinue = true;
                            break;
                        }
                    }
                }

                var stage = 'LOADING';
                if (hasComposer && !/log in|sign in|masuk atau daftar/i.test(low.substring(0, 220))) {
                    stage = 'READY';
                } else if (/preparing|creating vm|setting up|menyiapkan|provisioning|warming/i.test(low)) {
                    stage = 'PREPARING_VM';
                } else if (document.querySelector('input[name*="first" i], input[placeholder*="first" i], input[placeholder*="depan" i], input[name*="birth" i], input[placeholder*="birth" i]')) {
                    stage = 'PROFILE';
                } else if (document.querySelector('input[autocomplete="one-time-code"], input[name*="otp" i], input[name*="code" i], input[maxlength="1"]') || /verification code|kode verifikasi|enter.*code|masukkan kode/i.test(low)) {
                    stage = 'OTP';
                } else if (document.querySelector('input[type="email"], input[name*="email" i], input[placeholder*="email" i]')) {
                    stage = 'EMAIL';
                }

                return JSON.stringify({
                    stage: stage,
                    vmId: vmId,
                    clickedContinue: clickedContinue,
                    url: url
                });
            } catch (e) {
                return JSON.stringify({ stage: 'LOADING', vmId: '', clickedContinue: false, url: '' });
            }
        })();
    """

}
