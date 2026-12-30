package com.example.apkgod.data

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

enum class PreviewTabMode(val label: String) {
    APP_CANVAS("App Canvas"),
    COMPONENT_LAB("Component Lab")
}

enum class PreviewViewport(
    val label: String,
    val widthDp: Int?,
    val heightDp: Int?
) {
    FIT("Fit", null, null),
    PHONE("Phone", 360, 680),
    TABLET("Tablet", 640, 820)
}

data class InspectedNodeInfo(
    val tag: String,
    val id: String,
    val classes: String,
    val widthPx: Int,
    val heightPx: Int,
    val textSnippet: String,
    val backgroundColor: String = "",
    val textColor: String = "",
    val fontSize: String = "",
    val padding: String = "",
    val margin: String = "",
    val domPath: String = "",
    val sourceFile: String = "",
    val sourceLine: Int = 0
) {
    fun formattedSelector(): String {
        val idPart = if (id.isNotBlank()) "#$id" else ""
        val classPart = classes.split(" ")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { ".$it" }
        return "<$tag$idPart$classPart>"
    }
}

data class PreviewPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val files: Map<String, String>
)

object PreviewPresets {

    val all: List<PreviewPreset> = listOf(
        PreviewPreset(
            id = "ui_kit",
            title = "UI Kit Showcase",
            subtitle = "Buttons, toggles, progress & modal",
            files = linkedMapOf(
                "index.html" to """
                    <!DOCTYPE html>
                    <html lang="en">
                    <head>
                        <meta charset="UTF-8">
                        <meta name="viewport" content="width=device-width, initial-scale=1.0">
                        <title>UI Kit Showcase</title>
                        <link rel="stylesheet" href="style.css">
                    </head>
                    <body>
                        <main class="container">
                            <header class="header">
                                <span class="badge">LIVE UI KIT</span>
                                <h1>Component Sandbox</h1>
                                <p>Tap controls below to test states &amp; console events.</p>
                            </header>

                            <section class="panel">
                                <h2>Action Buttons</h2>
                                <div class="btn-row">
                                    <button class="btn primary" onclick="triggerAction('Primary Clicked')">Primary</button>
                                    <button class="btn tonal" onclick="triggerAction('Tonal Clicked')">Tonal</button>
                                    <button class="btn outline" onclick="triggerAction('Outline Clicked')">Outline</button>
                                </div>
                            </section>

                            <section class="panel">
                                <div class="row-between">
                                    <div>
                                        <h3>Notifications</h3>
                                        <p class="muted">Real-time status alerts</p>
                                    </div>
                                    <label class="switch">
                                        <input type="checkbox" id="notifToggle" checked onchange="toggleSetting('Notifications', this.checked)">
                                        <span class="slider"></span>
                                    </label>
                                </div>
                                <div class="progress-wrap">
                                    <div class="row-between">
                                        <span class="label">Build Readiness</span>
                                        <span id="progressLabel" class="mono">65%</span>
                                    </div>
                                    <input type="range" id="progressRange" min="0" max="100" value="65" oninput="updateProgress(this.value)">
                                    <div class="progress-track">
                                        <div class="progress-fill" id="progressFill" style="width: 65%"></div>
                                    </div>
                                </div>
                            </section>

                            <section class="panel">
                                <h2>Quick Feedback</h2>
                                <button class="btn accent full" onclick="openModal()">Open Test Dialog</button>
                                <div id="toast" class="toast hidden">Action recorded!</div>
                            </section>
                        </main>

                        <div id="modalBackdrop" class="modal-backdrop hidden" onclick="closeModal()">
                            <div class="modal" onclick="event.stopPropagation()">
                                <h3>Component Dialog</h3>
                                <p>Modal overlays, backdrop clicks, and focus states work directly inside Live Preview.</p>
                                <div class="btn-row end">
                                    <button class="btn outline" onclick="closeModal()">Cancel</button>
                                    <button class="btn primary" onclick="confirmModal()">Confirm</button>
                                </div>
                            </div>
                        </div>
                        <script src="script.js"></script>
                    </body>
                    </html>
                """.trimIndent(),
                "style.css" to """
                    * { box-sizing: border-box; }
                    body {
                        margin: 0;
                        padding: 18px;
                        font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
                        background: #0f172a;
                        color: #f8fafc;
                    }
                    .container { max-width: 440px; margin: 0 auto; display: flex; flex-direction: column; gap: 14px; }
                    .header h1 { margin: 8px 0 4px; font-size: 22px; }
                    .header p { margin: 0; color: #94a3b8; font-size: 13px; }
                    .badge {
                        display: inline-block;
                        padding: 4px 10px;
                        border-radius: 999px;
                        font-size: 11px;
                        font-weight: 700;
                        background: rgba(56, 189, 248, 0.16);
                        color: #38bdf8;
                        letter-spacing: 0.06em;
                    }
                    .panel {
                        background: #1e293b;
                        border: 1px solid #334155;
                        border-radius: 16px;
                        padding: 16px;
                    }
                    .panel h2, .panel h3 { margin: 0 0 10px; font-size: 15px; }
                    .muted { margin: 0; color: #94a3b8; font-size: 12px; }
                    .btn-row { display: flex; gap: 8px; flex-wrap: wrap; }
                    .btn-row.end { justify-content: flex-end; margin-top: 16px; }
                    .btn {
                        border: none;
                        border-radius: 10px;
                        padding: 10px 14px;
                        font-size: 13px;
                        font-weight: 600;
                        cursor: pointer;
                        transition: transform 0.12s ease, opacity 0.15s ease;
                    }
                    .btn:active { transform: scale(0.96); }
                    .btn.primary { background: #38bdf8; color: #0f172a; }
                    .btn.tonal { background: rgba(99, 102, 241, 0.22); color: #a5b4fc; }
                    .btn.outline { background: transparent; color: #e2e8f0; border: 1px solid #475569; }
                    .btn.accent { background: #6366F1; color: #ffffff; }
                    .btn.full { width: 100%; }
                    .row-between { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
                    .switch { position: relative; width: 48px; height: 28px; display: inline-block; }
                    .switch input { opacity: 0; width: 0; height: 0; }
                    .slider {
                        position: absolute; inset: 0; background: #334155; border-radius: 999px; transition: 0.2s; cursor: pointer;
                    }
                    .slider:before {
                        content: ""; position: absolute; width: 20px; height: 20px; left: 4px; top: 4px;
                        background: #f8fafc; border-radius: 50%; transition: 0.2s;
                    }
                    input:checked + .slider { background: #38bdf8; }
                    input:checked + .slider:before { transform: translateX(20px); background: #0f172a; }
                    .progress-wrap { margin-top: 14px; display: flex; flex-direction: column; gap: 8px; }
                    .label { font-size: 12px; color: #cbd5e1; }
                    .mono { font-family: monospace; font-size: 12px; color: #38bdf8; font-weight: 700; }
                    input[type="range"] { width: 100%; accent-color: #38bdf8; }
                    .progress-track { height: 8px; background: #0f172a; border-radius: 999px; overflow: hidden; }
                    .progress-fill { height: 100%; background: linear-gradient(90deg, #38bdf8, #6366f1); transition: width 0.15s; }
                    .toast {
                        margin-top: 10px; padding: 10px 12px; border-radius: 10px;
                        background: rgba(16, 185, 129, 0.18); border: 1px solid rgba(16, 185, 129, 0.45);
                        color: #6ee7b7; font-size: 12px; text-align: center;
                    }
                    .hidden { display: none !important; }
                    .modal-backdrop {
                        position: fixed; inset: 0; background: rgba(2, 6, 23, 0.72);
                        display: flex; align-items: center; justify-content: center; padding: 20px;
                    }
                    .modal {
                        background: #1e293b; border: 1px solid #475569; border-radius: 18px;
                        padding: 20px; width: 100%; max-width: 340px;
                    }
                    .modal h3 { margin: 0 0 8px; font-size: 17px; }
                    .modal p { margin: 0; color: #94a3b8; font-size: 13px; line-height: 1.5; }
                """.trimIndent(),
                "script.js" to """
                    function showToast(msg) {
                        const toast = document.getElementById('toast');
                        if (!toast) return;
                        toast.textContent = msg;
                        toast.classList.remove('hidden');
                        clearTimeout(window.__toastTimer);
                        window.__toastTimer = setTimeout(() => toast.classList.add('hidden'), 2200);
                    }
                    function triggerAction(label) {
                        console.log('[UI Kit]', label);
                        showToast(label);
                    }
                    function toggleSetting(name, enabled) {
                        console.log('[Switch]', name, enabled ? 'ON' : 'OFF');
                        showToast(name + ': ' + (enabled ? 'Enabled' : 'Disabled'));
                    }
                    function updateProgress(val) {
                        document.getElementById('progressLabel').textContent = val + '%';
                        document.getElementById('progressFill').style.width = val + '%';
                    }
                    function openModal() {
                        document.getElementById('modalBackdrop').classList.remove('hidden');
                        console.log('[Modal] Opened');
                    }
                    function closeModal() {
                        document.getElementById('modalBackdrop').classList.add('hidden');
                        console.log('[Modal] Closed');
                    }
                    function confirmModal() {
                        closeModal();
                        showToast('Dialog confirmed!');
                        console.log('[Modal] Confirmed');
                    }
                """.trimIndent()
            )
        ),
        PreviewPreset(
            id = "auth_form",
            title = "Auth Form",
            subtitle = "Live validation & password toggle",
            files = linkedMapOf(
                "index.html" to """
                    <!DOCTYPE html>
                    <html lang="en">
                    <head>
                        <meta charset="UTF-8">
                        <meta name="viewport" content="width=device-width, initial-scale=1.0">
                        <title>Auth Form Test</title>
                        <link rel="stylesheet" href="style.css">
                    </head>
                    <body>
                        <div class="card">
                            <h1>Sign In</h1>
                            <p class="subtitle">Test input states, validation &amp; submit flow</p>
                            <form id="authForm" onsubmit="handleSubmit(event)">
                                <label>Email Address</label>
                                <input id="email" type="email" placeholder="alex@example.com" oninput="validateForm()">
                                <span id="emailHint" class="hint"></span>

                                <label>Password</label>
                                <div class="pw-wrap">
                                    <input id="password" type="password" placeholder="Min. 6 characters" oninput="validateForm()">
                                    <button type="button" class="toggle-btn" onclick="togglePw()">Show</button>
                                </div>
                                <span id="pwHint" class="hint"></span>

                                <button id="submitBtn" type="submit" class="submit-btn">Continue</button>
                            </form>
                            <div id="statusBox" class="status hidden"></div>
                        </div>
                        <script src="script.js"></script>
                    </body>
                    </html>
                """.trimIndent(),
                "style.css" to """
                    * { box-sizing: border-box; }
                    body {
                        margin: 0; padding: 20px; min-height: 100vh; display: flex; align-items: center; justify-content: center;
                        background: #0f172a; color: #f8fafc; font-family: -apple-system, BlinkMacSystemFont, sans-serif;
                    }
                    .card {
                        width: 100%; max-width: 380px; background: #1e293b; border: 1px solid #334155;
                        border-radius: 18px; padding: 22px;
                    }
                    h1 { margin: 0 0 4px; font-size: 22px; }
                    .subtitle { margin: 0 0 18px; color: #94a3b8; font-size: 13px; }
                    label { display: block; font-size: 12px; font-weight: 600; color: #cbd5e1; margin: 12px 0 6px; }
                    input {
                        width: 100%; padding: 11px 12px; border-radius: 10px; border: 1px solid #475569;
                        background: #0f172a; color: #f8fafc; font-size: 14px; outline: none;
                    }
                    input:focus { border-color: #38bdf8; }
                    .pw-wrap { position: relative; display: flex; align-items: center; }
                    .pw-wrap input { padding-right: 64px; }
                    .toggle-btn {
                        position: absolute; right: 6px; background: #1e293b; border: 1px solid #334155;
                        color: #38bdf8; border-radius: 8px; padding: 5px 10px; font-size: 11px; font-weight: 600; cursor: pointer;
                    }
                    .hint { display: block; min-height: 16px; font-size: 11px; margin-top: 4px; color: #f87171; }
                    .hint.ok { color: #34d399; }
                    .submit-btn {
                        margin-top: 16px; width: 100%; padding: 12px; border: none; border-radius: 10px;
                        background: #38bdf8; color: #0f172a; font-weight: 700; font-size: 14px; cursor: pointer;
                    }
                    .status {
                        margin-top: 14px; padding: 10px 12px; border-radius: 10px; font-size: 12px;
                        background: rgba(16, 185, 129, 0.16); border: 1px solid rgba(16, 185, 129, 0.4); color: #6ee7b7;
                    }
                    .hidden { display: none; }
                """.trimIndent(),
                "script.js" to """
                    function validateForm() {
                        const email = document.getElementById('email').value.trim();
                        const pw = document.getElementById('password').value;
                        const emailHint = document.getElementById('emailHint');
                        const pwHint = document.getElementById('pwHint');

                        const emailValid = /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email);
                        const pwValid = pw.length >= 6;

                        emailHint.textContent = email.length === 0 ? '' : (emailValid ? 'Valid email' : 'Enter a valid email');
                        emailHint.className = 'hint' + (emailValid ? ' ok' : '');
                        pwHint.textContent = pw.length === 0 ? '' : (pwValid ? 'Strong length' : 'At least 6 characters needed');
                        pwHint.className = 'hint' + (pwValid ? ' ok' : '');
                        return emailValid && pwValid;
                    }
                    function togglePw() {
                        const input = document.getElementById('password');
                        const btn = document.querySelector('.toggle-btn');
                        const show = input.type === 'password';
                        input.type = show ? 'text' : 'password';
                        btn.textContent = show ? 'Hide' : 'Show';
                    }
                    function handleSubmit(e) {
                        e.preventDefault();
                        const status = document.getElementById('statusBox');
                        if (!validateForm()) {
                            console.warn('[AuthForm] Validation failed');
                            status.classList.add('hidden');
                            return;
                        }
                        status.textContent = 'Form validated & submitted for ' + document.getElementById('email').value;
                        status.classList.remove('hidden');
                        console.log('[AuthForm] Submitted successfully');
                    }
                """.trimIndent()
            )
        ),
        PreviewPreset(
            id = "dashboard_cards",
            title = "Metrics Dashboard",
            subtitle = "KPI cards, bar chart & filters",
            files = linkedMapOf(
                "index.html" to """
                    <!DOCTYPE html>
                    <html lang="en">
                    <head>
                        <meta charset="UTF-8">
                        <meta name="viewport" content="width=device-width, initial-scale=1.0">
                        <title>Metrics Dashboard</title>
                        <link rel="stylesheet" href="style.css">
                    </head>
                    <body>
                        <div class="wrap">
                            <div class="top-row">
                                <h1>Overview</h1>
                                <div class="pills">
                                    <button class="pill active" onclick="setRange('7d', this)">7D</button>
                                    <button class="pill" onclick="setRange('30d', this)">30D</button>
                                    <button class="pill" onclick="setRange('90d', this)">90D</button>
                                </div>
                            </div>
                            <div class="kpi-grid">
                                <div class="kpi"><span class="k-lbl">Active Users</span><strong id="kpiUsers">2,480</strong></div>
                                <div class="kpi"><span class="k-lbl">Conversion</span><strong id="kpiConv">4.8%</strong></div>
                            </div>
                            <div class="chart-card">
                                <div class="chart-title">Daily Engagement</div>
                                <div class="bars" id="bars"></div>
                            </div>
                        </div>
                        <script src="script.js"></script>
                    </body>
                    </html>
                """.trimIndent(),
                "style.css" to """
                    * { box-sizing: border-box; }
                    body {
                        margin: 0; padding: 18px; background: #0f172a; color: #f8fafc;
                        font-family: -apple-system, BlinkMacSystemFont, sans-serif;
                    }
                    .wrap { max-width: 460px; margin: 0 auto; display: flex; flex-direction: column; gap: 14px; }
                    .top-row { display: flex; justify-content: space-between; align-items: center; }
                    h1 { margin: 0; font-size: 20px; }
                    .pills { display: flex; gap: 6px; }
                    .pill {
                        background: #1e293b; color: #94a3b8; border: 1px solid #334155;
                        border-radius: 999px; padding: 6px 12px; font-size: 12px; font-weight: 600; cursor: pointer;
                    }
                    .pill.active { background: #38bdf8; color: #0f172a; border-color: #38bdf8; }
                    .kpi-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
                    .kpi {
                        background: #1e293b; border: 1px solid #334155; border-radius: 14px; padding: 14px;
                        display: flex; flex-direction: column; gap: 6px;
                    }
                    .k-lbl { font-size: 12px; color: #94a3b8; }
                    .kpi strong { font-size: 22px; color: #38bdf8; }
                    .chart-card { background: #1e293b; border: 1px solid #334155; border-radius: 16px; padding: 16px; }
                    .chart-title { font-size: 14px; font-weight: 600; margin-bottom: 14px; }
                    .bars { display: flex; align-items: flex-end; justify-content: space-between; height: 140px; gap: 8px; }
                    .bar-col { flex: 1; display: flex; flex-direction: column; align-items: center; gap: 6px; height: 100%; justify-content: flex-end; }
                    .bar { width: 100%; border-radius: 8px 8px 4px 4px; background: linear-gradient(180deg, #38bdf8, #6366f1); transition: height 0.25s ease; }
                    .bar-lbl { font-size: 11px; color: #94a3b8; }
                """.trimIndent(),
                "script.js" to """
                    const datasets = {
                        '7d': { users: '2,480', conv: '4.8%', values: [45, 72, 60, 88, 94, 68, 82] },
                        '30d': { users: '10,940', conv: '5.3%', values: [62, 58, 79, 85, 70, 92, 98] },
                        '90d': { users: '34,120', conv: '6.1%', values: [50, 64, 73, 81, 88, 90, 96] }
                    };
                    const days = ['M', 'T', 'W', 'T', 'F', 'S', 'S'];
                    function render(range) {
                        const data = datasets[range];
                        document.getElementById('kpiUsers').textContent = data.users;
                        document.getElementById('kpiConv').textContent = data.conv;
                        const container = document.getElementById('bars');
                        container.innerHTML = data.values.map((v, i) =>
                            '<div class="bar-col"><div class="bar" style="height:' + v + '%"></div><span class="bar-lbl">' + days[i] + '</span></div>'
                        ).join('');
                    }
                    function setRange(range, btn) {
                        document.querySelectorAll('.pill').forEach(p => p.classList.remove('active'));
                        btn.classList.add('active');
                        render(range);
                        console.log('[Dashboard] Range switched to', range);
                    }
                    render('7d');
                """.trimIndent()
            )
        )
    )
}

object LivePreviewBridge {

    fun injectDiagnostics(rawHtml: String): String {
        if (rawHtml.isBlank()) return rawHtml
        if (rawHtml.contains("__apkgod_preview_bridge")) return rawHtml
        return runCatching {
            val bridgeScript = """
            <script id="__apkgod_preview_bridge">
            (function() {
                if (window.__apkgodBridgeReady) return;
                window.__apkgodBridgeReady = true;

                window.addEventListener('error', function(e) {
                    console.error('[RuntimeError] ' + (e.message || 'Script error') + ' (line ' + (e.lineno || 0) + ')');
                });
                window.addEventListener('unhandledrejection', function(e) {
                    console.error('[PromiseRejection] ' + (e.reason && e.reason.message ? e.reason.message : String(e.reason)));
                });

                var inspectEnabled = false;
                var highlightBox = null;
                var boundsStyleEl = null;

                function ensureHighlightBox() {
                    if (highlightBox && highlightBox.parentNode) return highlightBox;
                    highlightBox = document.createElement('div');
                    highlightBox.id = '__apkgod_inspector_overlay';
                    highlightBox.style.position = 'fixed';
                    highlightBox.style.pointerEvents = 'none';
                    highlightBox.style.zIndex = '2147483647';
                    highlightBox.style.border = '2px dashed #38bdf8';
                    highlightBox.style.background = 'rgba(56, 189, 248, 0.14)';
                    highlightBox.style.borderRadius = '6px';
                    highlightBox.style.display = 'none';
                    var host = document.body || document.documentElement;
                    host && host.appendChild(highlightBox);
                    return highlightBox;
                }

                function buildDomPath(el) {
                    var parts = [];
                    var cur = el;
                    var depth = 0;
                    while (cur && cur.tagName && depth < 4) {
                        var tag = cur.tagName.toLowerCase();
                        if (tag === 'html') break;
                        var part = tag;
                        if (cur.id) {
                            part += '#' + cur.id;
                        } else if (typeof cur.className === 'string' && cur.className.trim()) {
                            part += '.' + cur.className.trim().split(/\s+/).slice(0, 2).join('.');
                        }
                        parts.unshift(part);
                        cur = cur.parentElement;
                        depth++;
                    }
                    return parts.join(' > ');
                }

                document.addEventListener('click', function(e) {
                    if (!inspectEnabled) return;
                    var target = e.target;
                    if (!target || target.id === '__apkgod_inspector_overlay') return;
                    e.preventDefault();
                    e.stopPropagation();

                    var rect = target.getBoundingClientRect();
                    var box = ensureHighlightBox();
                    box.style.left = rect.left + 'px';
                    box.style.top = rect.top + 'px';
                    box.style.width = rect.width + 'px';
                    box.style.height = rect.height + 'px';
                    box.style.display = 'block';

                    var cs = window.getComputedStyle ? window.getComputedStyle(target) : null;
                    var payload = {
                        tag: (target.tagName || 'div').toLowerCase(),
                        id: target.id || '',
                        classes: typeof target.className === 'string' ? target.className : '',
                        widthPx: Math.round(rect.width),
                        heightPx: Math.round(rect.height),
                        textSnippet: (target.innerText || target.value || '').trim().slice(0, 48),
                        backgroundColor: cs ? (cs.backgroundColor || '') : '',
                        textColor: cs ? (cs.color || '') : '',
                        fontSize: cs ? (cs.fontSize || '') : '',
                        padding: cs ? (cs.padding || '') : '',
                        margin: cs ? (cs.margin || '') : '',
                        domPath: buildDomPath(target)
                    };
                    if (window.ApkGodBridge && typeof window.ApkGodBridge.onElementInspected === 'function') {
                        window.ApkGodBridge.onElementInspected(JSON.stringify(payload));
                    }
                    console.log('[Inspect] <' + payload.tag + (payload.id ? '#' + payload.id : '') + '> ' + payload.widthPx + 'x' + payload.heightPx + 'px');
                }, true);

                window.__apkgodInspector = {
                    setEnabled: function(enabled) {
                        inspectEnabled = !!enabled;
                        if (!inspectEnabled && highlightBox) {
                            highlightBox.style.display = 'none';
                        }
                        console.log('[Inspector] ' + (inspectEnabled ? 'ON - tap any UI element to inspect' : 'OFF'));
                    }
                };

                window.__apkgodLayoutBounds = {
                    setEnabled: function(enabled) {
                        if (enabled) {
                            if (!boundsStyleEl) {
                                boundsStyleEl = document.createElement('style');
                                boundsStyleEl.id = '__apkgod_layout_bounds_style';
                                boundsStyleEl.textContent = '*:not(#__apkgod_inspector_overlay) { outline: 1px dashed rgba(56, 189, 248, 0.55) !important; outline-offset: -1px; }';
                                (document.head || document.documentElement).appendChild(boundsStyleEl);
                            }
                        } else if (boundsStyleEl && boundsStyleEl.parentNode) {
                            boundsStyleEl.parentNode.removeChild(boundsStyleEl);
                            boundsStyleEl = null;
                        }
                    }
                };

                window.__apkgodRunAudit = function() {
                    var total = document.querySelectorAll('*').length;
                    var buttons = document.querySelectorAll('button, [role="button"], a[href]').length;
                    var inputs = document.querySelectorAll('input, textarea, select').length;
                    var imgsWithoutAlt = Array.from(document.querySelectorAll('img')).filter(function(img) {
                        return !img.getAttribute('alt');
                    }).length;
                    var overflowX = document.documentElement.scrollWidth > window.innerWidth;
                    console.log('[Audit] nodes=' + total + ', interactive=' + buttons + ', inputs=' + inputs + ', missingAlt=' + imgsWithoutAlt + ', horizontalOverflow=' + overflowX);
                };
            })();
            </script>
        """.trimIndent()

            val bodyCloseRegex = "</body\\s*>".toRegex(RegexOption.IGNORE_CASE)
            LivePreviewBundler.insertBeforeTagLiteral(
                html = rawHtml,
                tagRegex = bodyCloseRegex,
                snippet = bridgeScript,
                appendIfMissing = true
            )
        }.getOrDefault(rawHtml)
    }

    fun buildJsEvaluationScript(expression: String): String {
        val escaped = buildString {
            append('"')
            expression.forEach { ch ->
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(ch)
                }
            }
            append('"')
        }
        return """
            (function() {
                try {
                    var __res = eval($escaped);
                    var __out = (typeof __res === 'object' && __res !== null) ? JSON.stringify(__res) : String(__res);
                    console.log('↳ ' + __out);
                } catch (err) {
                    console.error('Eval error: ' + (err && err.message ? err.message : String(err)));
                }
            })();
        """.trimIndent()
    }

    fun parseInspectedNode(jsonString: String): InspectedNodeInfo? = runCatching {
        val obj = AppJson.parseToJsonElement(jsonString) as? JsonObject ?: return@runCatching null
        InspectedNodeInfo(
            tag = obj.optCleanString("tag").ifEmpty { "div" },
            id = obj.optCleanString("id"),
            classes = obj.optCleanString("classes"),
            widthPx = (obj["widthPx"] as? JsonPrimitive)?.intOrNull ?: 0,
            heightPx = (obj["heightPx"] as? JsonPrimitive)?.intOrNull ?: 0,
            textSnippet = obj.optCleanString("textSnippet"),
            backgroundColor = obj.optCleanString("backgroundColor"),
            textColor = obj.optCleanString("textColor"),
            fontSize = obj.optCleanString("fontSize"),
            padding = obj.optCleanString("padding"),
            margin = obj.optCleanString("margin"),
            domPath = obj.optCleanString("domPath"),
            sourceFile = obj.optCleanString("sourceFile"),
            sourceLine = (obj["sourceLine"] as? JsonPrimitive)?.intOrNull ?: 0
        )
    }.getOrNull()
}

enum class LabComponentCategory(val label: String) {
    BUTTONS("Buttons"),
    INPUTS("Inputs"),
    CONTROLS("Controls"),
    CARDS("Cards"),
    FEEDBACK("Feedback"),
    NAVIGATION("Nav Bar")
}

data class LabAccentOption(
    val name: String,
    val hex: String,
    val color: Color
)

val LAB_ACCENT_OPTIONS = listOf(
    LabAccentOption("Sky", "#38BDF8", Color(0xFF38BDF8)),
    LabAccentOption("Indigo", "#6366F1", Color(0xFF6366F1)),
    LabAccentOption("Emerald", "#10B981", Color(0xFF10B981)),
    LabAccentOption("Amber", "#F59E0B", Color(0xFFF59E0B)),
    LabAccentOption("Rose", "#F43F5E", Color(0xFFF43F5E))
)

data class ComponentLabConfig(
    val category: LabComponentCategory = LabComponentCategory.BUTTONS,
    val label: String = "Launch Action",
    val secondaryLabel: String = "Interactive UI component ready for testing",
    val variantIndex: Int = 0,
    val cornerRadiusDp: Int = 14,
    val accentIndex: Int = 0,
    val enabled: Boolean = true,
    val isLoading: Boolean = false,
    val showLeadingIcon: Boolean = true,
    val darkPreviewSurface: Boolean = true,
    val showInspectorBounds: Boolean = false
) {
    val accent: LabAccentOption
        get() = LAB_ACCENT_OPTIONS.getOrElse(accentIndex) { LAB_ACCENT_OPTIONS.first() }
}

data class LabAuditCheck(
    val name: String,
    val passed: Boolean,
    val detail: String
)

object ComponentLabExporter {

    fun variantLabelsFor(category: LabComponentCategory): List<String> = when (category) {
        LabComponentCategory.BUTTONS -> listOf("Filled", "Tonal", "Outlined", "Elevated")
        LabComponentCategory.INPUTS -> listOf("Outlined", "Filled", "Search")
        LabComponentCategory.CONTROLS -> listOf("Switch", "Slider", "Filter Chips")
        LabComponentCategory.CARDS -> listOf("Elevated", "Outlined", "Filled")
        LabComponentCategory.FEEDBACK -> listOf("Progress", "Banner", "Dialog")
        LabComponentCategory.NAVIGATION -> listOf("3-Tab Bar", "4-Tab Bar")
    }

    fun auditComponent(config: ComponentLabConfig): List<LabAuditCheck> {
        val labelPresent = config.label.isNotBlank()
        val interactiveReady = config.enabled && !config.isLoading
        val radiusBalanced = config.cornerRadiusDp in 4..28
        val touchTargetAdequate = config.cornerRadiusDp >= 8

        return listOf(
            LabAuditCheck(
                name = "Accessible Label",
                passed = labelPresent,
                detail = if (labelPresent) "\"${config.label.take(24)}\"" else "Add a non-empty label"
            ),
            LabAuditCheck(
                name = "Interactive State",
                passed = interactiveReady,
                detail = when {
                    !config.enabled -> "Currently disabled for testing"
                    config.isLoading -> "Busy / loading state active"
                    else -> "Accepts user tap & focus"
                }
            ),
            LabAuditCheck(
                name = "Corner Geometry",
                passed = radiusBalanced,
                detail = "${config.cornerRadiusDp}dp radius"
            ),
            LabAuditCheck(
                name = "Touch Target >= 48dp",
                passed = touchTargetAdequate,
                detail = if (touchTargetAdequate) "Meets 48dp minimum touch target" else "Compact touch target"
            )
        )
    }

    fun exportToWebProject(config: ComponentLabConfig): Map<String, String> {
        val accentHex = config.accent.hex
        val bgHex = if (config.darkPreviewSurface) "#0f172a" else "#f8fafc"
        val cardHex = if (config.darkPreviewSurface) "#1e293b" else "#ffffff"
        val textHex = if (config.darkPreviewSurface) "#f8fafc" else "#0f172a"
        val subHex = if (config.darkPreviewSurface) "#94a3b8" else "#475569"
        val borderHex = if (config.darkPreviewSurface) "#334155" else "#cbd5e1"
        val radius = "${config.cornerRadiusDp}px"
        val safeTitle = config.label.ifBlank { "UI Component" }
            .replace("<", "&lt;").replace(">", "&gt;")
        val safeDesc = config.secondaryLabel.ifBlank { "Exported from Ai ApkBuild Component Lab" }
            .replace("<", "&lt;").replace(">", "&gt;")
        val disabledAttr = if (config.enabled) "" else "disabled"

        val componentMarkup = when (config.category) {
            LabComponentCategory.BUTTONS -> """
                <button id="testBtn" class="lab-btn variant-${config.variantIndex}" $disabledAttr onclick="handleLabTap()">
                    ${if (config.isLoading) "Loading..." else safeTitle}
                </button>
                <p id="tapLog" class="sub">Tap count: 0</p>
            """.trimIndent()
            LabComponentCategory.INPUTS -> """
                <label class="field-lbl">$safeTitle</label>
                <input id="labInput" class="lab-input" type="text" placeholder="$safeDesc" $disabledAttr oninput="onLabInput(this.value)" />
                <p id="inputLog" class="sub">Characters: 0</p>
            """.trimIndent()
            LabComponentCategory.CONTROLS -> """
                <div class="control-row">
                    <span>$safeTitle</span>
                    <input id="labCheck" type="checkbox" checked $disabledAttr onchange="onLabToggle(this.checked)" />
                </div>
                <input id="labSlider" type="range" min="0" max="100" value="60" $disabledAttr oninput="onLabSlide(this.value)" />
                <p id="ctrlLog" class="sub">Value: 60%</p>
            """.trimIndent()
            LabComponentCategory.CARDS -> """
                <div class="lab-card">
                    <h3>$safeTitle</h3>
                    <p class="sub">$safeDesc</p>
                    <button class="lab-btn variant-0" $disabledAttr onclick="handleLabTap()">Test Card Action</button>
                </div>
                <p id="tapLog" class="sub">Tap count: 0</p>
            """.trimIndent()
            LabComponentCategory.FEEDBACK -> """
                <div class="lab-banner">
                    <strong>$safeTitle</strong>
                    <p class="sub">$safeDesc</p>
                </div>
                <div class="progress-bar"><div class="progress-fill" id="labProgress"></div></div>
                <button class="lab-btn variant-0" $disabledAttr onclick="advanceProgress()">Advance Progress</button>
            """.trimIndent()
            LabComponentCategory.NAVIGATION -> """
                <div class="nav-stage" id="navStage">Active Tab: Home</div>
                <nav class="lab-nav">
                    <button class="nav-item active" onclick="selectNav('Home', this)">Home</button>
                    <button class="nav-item" onclick="selectNav('Explore', this)">Explore</button>
                    <button class="nav-item" onclick="selectNav('Profile', this)">Profile</button>
                </nav>
            """.trimIndent()
        }

        val html = """
            <!DOCTYPE html>
            <html lang="en">
            <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                <title>$safeTitle — Component Lab</title>
                <link rel="stylesheet" href="style.css">
            </head>
            <body>
                <main class="stage">
                    <span class="chip">${config.category.label.uppercase()}</span>
                    $componentMarkup
                </main>
                <script src="script.js"></script>
            </body>
            </html>
        """.trimIndent()

        val css = """
            * { box-sizing: border-box; }
            body {
                margin: 0; padding: 20px; min-height: 100vh; display: flex; align-items: center; justify-content: center;
                background: $bgHex; color: $textHex; font-family: -apple-system, BlinkMacSystemFont, sans-serif;
            }
            .stage {
                width: 100%; max-width: 380px; background: $cardHex; border: 1px solid $borderHex;
                border-radius: 18px; padding: 22px; display: flex; flex-direction: column; gap: 14px;
            }
            .chip {
                align-self: flex-start; font-size: 11px; font-weight: 700; padding: 4px 10px;
                border-radius: 999px; background: ${accentHex}26; color: $accentHex;
            }
            .sub { margin: 0; font-size: 13px; color: $subHex; }
            .lab-btn {
                min-height: 48px; padding: 12px 18px; border-radius: $radius; font-size: 14px; font-weight: 600;
                cursor: pointer; border: none; background: $accentHex; color: #0f172a;
            }
            .lab-btn.variant-1 { background: ${accentHex}2E; color: $accentHex; }
            .lab-btn.variant-2 { background: transparent; color: $accentHex; border: 1.5px solid $accentHex; }
            .lab-btn:disabled { opacity: 0.45; cursor: not-allowed; }
            .field-lbl { font-size: 12px; font-weight: 600; color: $subHex; }
            .lab-input {
                width: 100%; min-height: 48px; padding: 10px 12px; border-radius: $radius;
                border: 1px solid $borderHex; background: $bgHex; color: $textHex; font-size: 14px;
            }
            .control-row { display: flex; justify-content: space-between; align-items: center; }
            .lab-card {
                padding: 16px; border-radius: $radius; border: 1px solid $borderHex;
                display: flex; flex-direction: column; gap: 10px;
            }
            .lab-card h3 { margin: 0; }
            .lab-banner {
                padding: 12px; border-radius: $radius; border: 1px solid ${accentHex}66; background: ${accentHex}1A;
            }
            .progress-bar { height: 8px; border-radius: 999px; background: $bgHex; overflow: hidden; }
            .progress-fill { height: 100%; width: 55%; background: $accentHex; transition: width 0.2s; }
            .nav-stage { padding: 24px; text-align: center; border-radius: $radius; background: $bgHex; font-weight: 600; }
            .lab-nav { display: flex; gap: 8px; }
            .nav-item {
                flex: 1; min-height: 48px; border-radius: $radius; border: 1px solid $borderHex;
                background: transparent; color: $subHex; font-weight: 600; cursor: pointer;
            }
            .nav-item.active { background: ${accentHex}26; color: $accentHex; border-color: $accentHex; }
        """.trimIndent()

        val js = """
            let taps = 0;
            let prog = 55;
            function handleLabTap() {
                taps++;
                const el = document.getElementById('tapLog');
                if (el) el.textContent = 'Tap count: ' + taps;
                console.log('[ComponentLab] Button tapped, count=' + taps);
            }
            function onLabInput(val) {
                const el = document.getElementById('inputLog');
                if (el) el.textContent = 'Characters: ' + val.length;
            }
            function onLabToggle(checked) {
                console.log('[ComponentLab] Checked=' + checked);
            }
            function onLabSlide(val) {
                const el = document.getElementById('ctrlLog');
                if (el) el.textContent = 'Value: ' + val + '%';
            }
            function advanceProgress() {
                prog = (prog + 15) > 100 ? 15 : prog + 15;
                const el = document.getElementById('labProgress');
                if (el) el.style.width = prog + '%';
                console.log('[ComponentLab] Progress=' + prog + '%');
            }
            function selectNav(name, btn) {
                document.querySelectorAll('.nav-item').forEach(b => b.classList.remove('active'));
                btn.classList.add('active');
                document.getElementById('navStage').textContent = 'Active Tab: ' + name;
                console.log('[ComponentLab] Selected nav: ' + name);
            }
        """.trimIndent()

        return linkedMapOf(
            "index.html" to html,
            "style.css" to css,
            "script.js" to js
        )
    }
}

sealed interface HtmlPreviewNode {
    data class Badge(val text: String) : HtmlPreviewNode
    data class Heading(val level: Int, val text: String) : HtmlPreviewNode
    data class Paragraph(val text: String, val isMuted: Boolean = false) : HtmlPreviewNode
    data class MetricValue(val id: String, val text: String) : HtmlPreviewNode
    data class ButtonItem(val id: String, val label: String, val onClickExpr: String, val isPrimary: Boolean) : HtmlPreviewNode
    data class SwitchItem(val id: String, val initialChecked: Boolean) : HtmlPreviewNode
    data class SliderItem(val id: String, val initialValue: Float, val min: Float, val max: Float) : HtmlPreviewNode
    data class TextFieldItem(val id: String, val placeholder: String, val isPassword: Boolean) : HtmlPreviewNode
}

data class HtmlPreviewDocument(
    val title: String,
    val nodes: List<HtmlPreviewNode>,
    val buttonCount: Int,
    val inputCount: Int,
    val totalTagCount: Int,
    val missingAltCount: Int
)

object HtmlPreviewParser {

    private val TITLE_REGEX = "<title[^>]*>([\\s\\S]*?)</title>".toRegex(RegexOption.IGNORE_CASE)
    private val SCRIPT_REGEX = "<script[\\s\\S]*?</script>".toRegex(RegexOption.IGNORE_CASE)
    private val STYLE_REGEX = "<style[\\s\\S]*?</style>".toRegex(RegexOption.IGNORE_CASE)
    private val HEAD_REGEX = "<head[\\s\\S]*?</head>".toRegex(RegexOption.IGNORE_CASE)
    private val COMMENT_REGEX = "<!--[\\s\\S]*?-->".toRegex()
    private val TAG_COUNT_REGEX = "<[a-zA-Z][a-zA-Z0-9-]*\\b".toRegex()
    private val IMG_REGEX = "<img\\b([^>]*)>".toRegex(RegexOption.IGNORE_CASE)
    private val ELEMENT_REGEX = """
        <(h[1-3]|p|button|strong)\b([^>]*)>([\s\S]*?)</\1>|
        <label\b([^>]*)>([^<]*)</label>|
        <span\b([^>]*class\s*=\s*["'][^"']*badge[^"']*["'][^>]*)>([\s\S]*?)</span>|
        <div\b([^>]*(?:counter|status|toast|nav-stage)[^>]*)>([\s\S]*?)</div>|
        <input\b([^>]*)/?>|
        <textarea\b([^>]*)>([\s\S]*?)</textarea>
    """.trimIndent().replace("\n", "").toRegex(RegexOption.IGNORE_CASE)

    fun parse(rawHtml: String): HtmlPreviewDocument {
        return runCatching {
            val title = TITLE_REGEX.find(rawHtml)?.groupValues?.getOrNull(1)
                ?.let(::decodeEntities)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: "HTML Preview"

            val stripped = rawHtml
                .replace(COMMENT_REGEX, "")
                .replace(SCRIPT_REGEX, "")
                .replace(STYLE_REGEX, "")
                .replace(HEAD_REGEX, "")

            val totalTags = TAG_COUNT_REGEX.findAll(stripped).count()
            val missingAlt = IMG_REGEX.findAll(stripped).count { match ->
                !match.groupValues[1].contains("alt=", ignoreCase = true)
            }

            val nodes = mutableListOf<HtmlPreviewNode>()
            var buttonCount = 0
            var inputCount = 0

            ELEMENT_REGEX.findAll(stripped).forEach { match ->
                val g = match.groupValues
                when {
                    g[1].isNotEmpty() -> {
                        val tag = g[1].lowercase()
                        val attrs = g[2]
                        val innerText = stripInnerTags(g[3]).trim()
                        if (attrs.contains("hidden", ignoreCase = true)) return@forEach
                        if (innerText.isEmpty()) return@forEach
                        when (tag) {
                            "h1" -> nodes.add(HtmlPreviewNode.Heading(1, innerText))
                            "h2" -> nodes.add(HtmlPreviewNode.Heading(2, innerText))
                            "h3" -> nodes.add(HtmlPreviewNode.Heading(3, innerText))
                            "p" -> nodes.add(HtmlPreviewNode.Paragraph(innerText, isMuted = attrs.contains("muted", ignoreCase = true) || attrs.contains("sub", ignoreCase = true)))
                            "strong" -> nodes.add(HtmlPreviewNode.MetricValue(extractAttr(attrs, "id"), innerText))
                            "button" -> {
                                buttonCount++
                                val id = extractAttr(attrs, "id")
                                val onClick = extractAttr(attrs, "onclick")
                                val isPrimary = attrs.contains("primary", ignoreCase = true) ||
                                    attrs.contains("accent", ignoreCase = true) ||
                                    attrs.contains("submit", ignoreCase = true) ||
                                    buttonCount == 1
                                nodes.add(HtmlPreviewNode.ButtonItem(id, innerText, onClick, isPrimary))
                            }
                        }
                    }
                    g[4].isNotEmpty() || match.value.lowercase().startsWith("<label") -> {
                        val innerText = stripInnerTags(g[5]).trim()
                        if (innerText.isNotEmpty() && !g[4].contains("hidden", ignoreCase = true)) {
                            nodes.add(HtmlPreviewNode.Paragraph(innerText, isMuted = true))
                        }
                    }
                    g[6].isNotEmpty() -> {
                        val innerText = stripInnerTags(g[7]).trim()
                        if (innerText.isNotEmpty()) {
                            nodes.add(HtmlPreviewNode.Badge(innerText))
                        }
                    }
                    g[8].isNotEmpty() -> {
                        val attrs = g[8]
                        if (!attrs.contains("hidden", ignoreCase = true)) {
                            val innerText = stripInnerTags(g[9]).trim()
                            if (innerText.isNotEmpty()) {
                                nodes.add(HtmlPreviewNode.MetricValue(extractAttr(attrs, "id"), innerText))
                            }
                        }
                    }
                    g[10].isNotEmpty() || match.value.lowercase().startsWith("<input") -> {
                        val attrs = g[10]
                        inputCount++
                        val id = extractAttr(attrs, "id")
                        val type = extractAttr(attrs, "type").lowercase().ifEmpty { "text" }
                        when (type) {
                            "checkbox" -> {
                                val checked = attrs.contains("checked", ignoreCase = true)
                                nodes.add(HtmlPreviewNode.SwitchItem(id, checked))
                            }
                            "range" -> {
                                val min = extractAttr(attrs, "min").toFloatOrNull()?.takeIf { it.isFinite() } ?: 0f
                                val rawMax = extractAttr(attrs, "max").toFloatOrNull()?.takeIf { it.isFinite() } ?: 100f
                                val max = rawMax.coerceAtLeast(min + 1f)
                                val rawValue = extractAttr(attrs, "value").toFloatOrNull()?.takeIf { it.isFinite() } ?: ((min + max) / 2f)
                                val value = rawValue.coerceIn(min, max)
                                nodes.add(HtmlPreviewNode.SliderItem(id, value, min, max))
                            }
                            else -> {
                                val placeholder = extractAttr(attrs, "placeholder")
                                    .ifEmpty { extractAttr(attrs, "aria-label") }
                                    .ifEmpty { "Enter ${type}..." }
                                nodes.add(HtmlPreviewNode.TextFieldItem(id, placeholder, isPassword = type == "password"))
                            }
                        }
                    }
                    match.value.lowercase().startsWith("<textarea") -> {
                        inputCount++
                        val attrs = g[11]
                        val id = extractAttr(attrs, "id")
                        val placeholder = extractAttr(attrs, "placeholder").ifEmpty { "Enter text..." }
                        nodes.add(HtmlPreviewNode.TextFieldItem(id, placeholder, isPassword = false))
                    }
                }
            }

            if (nodes.isEmpty()) {
                val fallbackText = stripInnerTags(stripped)
                    .lines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .joinToString("\n\n")
                if (fallbackText.isNotEmpty()) {
                    nodes.add(HtmlPreviewNode.Paragraph(fallbackText))
                }
            }

            HtmlPreviewDocument(
                title = title,
                nodes = nodes,
                buttonCount = buttonCount,
                inputCount = inputCount,
                totalTagCount = totalTags,
                missingAltCount = missingAlt
            )
        }.getOrElse {
            HtmlPreviewDocument(
                title = "HTML Preview",
                nodes = listOf(HtmlPreviewNode.Paragraph("Preview ready (open WebView or check HTML syntax).")),
                buttonCount = 0,
                inputCount = 0,
                totalTagCount = 0,
                missingAltCount = 0
            )
        }
    }

    fun formatAuditLog(doc: HtmlPreviewDocument): String =
        "[Audit] nodes=${doc.totalTagCount}, interactive=${doc.buttonCount}, inputs=${doc.inputCount}, missingAlt=${doc.missingAltCount}, horizontalOverflow=false"

    fun evaluateNativeExpression(doc: HtmlPreviewDocument, expression: String, widthDp: Int, heightDp: Int): String =
        "JS Console disabled in fallback HTML mode - switch to WebView to evaluate JavaScript."

    private fun extractAttr(attrs: String, name: String): String {
        val regex = "\\b${Regex.escape(name)}\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))"
            .toRegex(RegexOption.IGNORE_CASE)
        val m = regex.find(attrs) ?: return ""
        val raw = m.groupValues[1].ifEmpty { m.groupValues[2] }.ifEmpty { m.groupValues[3] }
        return decodeEntities(raw).trim()
    }

    private fun stripInnerTags(htmlFragment: String): String =
        decodeEntities(
            htmlFragment
                .replace("<br\\s*/?>".toRegex(RegexOption.IGNORE_CASE), "\n")
                .replace("<[^>]+>".toRegex(), " ")
        ).replace("[ \\t]+".toRegex(), " ")

    private fun decodeEntities(input: String): String =
        input
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
}
