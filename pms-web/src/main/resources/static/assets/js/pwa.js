(function () {
    if ('serviceWorker' in navigator) {
        window.addEventListener('load', function () {
            navigator.serviceWorker.register('/service-worker.js')
                .catch(function (err) { console.error('Service worker failed', err); });
        });
    }

    // Offline banner
    var banner = document.createElement('div');
    banner.textContent = 'You are offline. Changes cannot be saved until the connection returns.';
    banner.style.cssText = 'display:none;position:fixed;top:0;left:0;right:0;z-index:99999;' +
        'background:#f39c12;color:#000;text-align:center;padding:4px 8px;font-size:13px';
    document.addEventListener('DOMContentLoaded', function () { document.body.appendChild(banner); });
    function sync() { banner.style.display = navigator.onLine ? 'none' : 'block'; }
    window.addEventListener('online', sync);
    window.addEventListener('offline', sync);
    sync();

    // Stop the restaurant floor's 15s polling from toasting an error while offline.
    // User-triggered htmx actions still go through and show your normal failure toast.
    document.addEventListener('htmx:beforeRequest', function (e) {
        var trigger = (e.detail.elt && e.detail.elt.getAttribute('hx-trigger')) || '';
        if (!navigator.onLine && trigger.indexOf('every') === 0) { e.preventDefault(); }
    });

    // ---- Install prompt ----
    var DISMISS_KEY = 'pms-install-dismissed-until';
    var DISMISS_DAYS = 14;
    var deferredPrompt = null;

    function isStandalone() {
        return window.matchMedia('(display-mode: standalone)').matches || window.navigator.standalone === true;
    }
    function recentlyDismissed() {
        try { return Number(localStorage.getItem(DISMISS_KEY) || 0) > Date.now(); } catch (e) { return false; }
    }
    function dismissFor(days) {
        try { localStorage.setItem(DISMISS_KEY, String(Date.now() + days * 86400000)); } catch (e) { /* ignore */ }
    }

    function showInstallBanner(message, withInstallButton) {
        if (document.getElementById('pms-install-banner')) { return; }
        var el = document.createElement('div');
        el.id = 'pms-install-banner';
        el.setAttribute('role', 'dialog');
        el.style.cssText = 'position:fixed;left:12px;right:12px;bottom:12px;max-width:420px;margin:0 auto;z-index:99998;' +
            'background:#fff;color:#222;border-radius:8px;box-shadow:0 4px 16px rgba(0,0,0,.35);padding:12px 14px;' +
            'font-size:14px;display:flex;align-items:center;gap:10px';
        el.innerHTML = '<img src="/assets/images/pwa/icon-192.png" alt="" style="width:36px;height:36px;border-radius:8px">' +
            '<div style="flex:1"></div>';
        el.querySelector('div').textContent = message;

        function btn(label, primary, onClick) {
            var b = document.createElement('button');
            b.type = 'button';
            b.textContent = label;
            b.style.cssText = 'border:0;border-radius:6px;padding:6px 12px;font-size:13px;cursor:pointer;' +
                (primary ? 'background:#0d6efd;color:#fff' : 'background:#e9ecef;color:#222');
            b.addEventListener('click', onClick);
            return b;
        }

        if (withInstallButton) {
            el.appendChild(btn('Install', true, function () {
                el.remove();
                if (!deferredPrompt) { return; }
                deferredPrompt.prompt();
                deferredPrompt.userChoice.then(function (choice) {
                    if (choice.outcome !== 'accepted') { dismissFor(DISMISS_DAYS); }
                    deferredPrompt = null;
                });
            }));
        }
        el.appendChild(btn(withInstallButton ? 'Not now' : 'Got it', false, function () {
            dismissFor(DISMISS_DAYS);
            el.remove();
        }));
        document.body.appendChild(el);
    }

    var onLoginPage = location.pathname.indexOf('/login') === 0;

    window.addEventListener('beforeinstallprompt', function (e) {
        e.preventDefault();                       // stop Chrome's own mini-infobar
        deferredPrompt = e;
        if (!isStandalone() && !recentlyDismissed() && !onLoginPage) {
            showInstallBanner('Install PMS on this device for quicker access.', true);
        }
    });

    window.addEventListener('appinstalled', function () {
        deferredPrompt = null;
        var el = document.getElementById('pms-install-banner');
        if (el) { el.remove(); }
    });

    // iOS Safari has no install event: show a one-time hint instead.
    var isIos = /iphone|ipad|ipod/i.test(navigator.userAgent);
    if (isIos && !isStandalone() && !recentlyDismissed() && !onLoginPage) {
        document.addEventListener('DOMContentLoaded', function () {
            showInstallBanner('To install: tap Share, then "Add to Home Screen".', false);
        });
    }
})();