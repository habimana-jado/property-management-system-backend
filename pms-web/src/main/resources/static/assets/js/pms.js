// Texts written by scripts, in the language of the page (<html lang>). English is the fallback.
window.PMS_T = (function () {
    var texts = {
        en: {
            forbidden: 'Not allowed (403). The server refused this action.',
            notFound: 'Not found (404).',
            failed: 'The action failed ({0}).',
            unreachable: 'The server could not be reached.',
            offline: 'You are offline. Changes cannot be saved until the connection returns.',
            installPrompt: 'Install PMS on this device for quicker access.',
            installIos: 'To install: tap Share, then "Add to Home Screen".',
            install: 'Install',
            notNow: 'Not now',
            gotIt: 'Got it'
        },
        rw: {
            forbidden: 'Ntibyemewe (403). Seriveri yanze iki gikorwa.',
            notFound: 'Ntibyabonetse (404).',
            failed: 'Igikorwa cyananiranye ({0}).',
            unreachable: 'Ntibishobotse kugera kuri seriveri.',
            offline: 'Nta murongo wa interineti. Impinduka ntizibikwa kugeza interineti igarutse.',
            installPrompt: 'Shyira PMS kuri iki gikoresho kugira ngo uyigereho vuba.',
            installIos: 'Kuyishyiraho: kanda Share, hanyuma \"Add to Home Screen\".',
            install: 'Shyiraho',
            notNow: 'Si ubu',
            gotIt: 'Nabyumvise'
        }
    };
    return function (key, arg) {
        var lang = (document.documentElement.lang || 'en').toLowerCase().slice(0, 2);
        var set = texts[lang] || texts.en;
        var text = set[key] || texts.en[key] || key;
        return arg === undefined ? text : text.replace('{0}', arg);
    };
})();

(function () {
    // CSRF token on every htmx request
    // document.addEventListener('htmx:configRequest', function (e) {
    //     var token = document.querySelector('meta[name="_csrf"]');
    //     var header = document.querySelector('meta[name="_csrf_header"]');
    //     if (token && header) { e.detail.headers[header.content] = token.content; }
    // });

    document.addEventListener('htmx:configRequest', function (evt) {
        var token = document.querySelector('meta[name="_csrf"]');
        var header = document.querySelector('meta[name="_csrf_header"]');
        if (token && header && token.content && header.content) {
            evt.detail.headers[header.content] = token.content;
        } else {
            console.warn('CSRF meta tags missing or empty: htmx POST requests will be rejected');
        }
    });

    // htmx drops 4xx/5xx responses without a word: show a toast so a failed action is never silent
    function failureToast(text) {
        var area = document.getElementById('toast-area');
        if (!area) { return; }
        var el = document.createElement('div');
        el.className = 'alert alert-danger alert-dismissible pms-toast';
        el.setAttribute('role', 'alert');
        el.innerHTML = '<button type="button" class="close" data-dismiss="alert" aria-label="Close">&times;</button>'
            + '<div class="alert-message"></div>';
        el.querySelector('.alert-message').textContent = text;
        area.appendChild(el);
        setTimeout(function () { el.remove(); }, 8000);
    }
    document.addEventListener('htmx:responseError', function (e) {
        var xhr = e.detail.xhr;
        var text = xhr.status === 403 ? PMS_T('forbidden')
            : xhr.status === 404 ? PMS_T('notFound')
                : PMS_T('failed', xhr.status);
        failureToast(text);
        console.error('htmx request failed', xhr.status, e.detail.pathInfo && e.detail.pathInfo.requestPath);
    });
    document.addEventListener('htmx:sendError', function () {
        failureToast(PMS_T('unreachable'));
    });

    // Widgets that need explicit init inside swapped content
    document.addEventListener('htmx:afterSwap', function (e) {
        if (window.jQuery) { jQuery(e.detail.target).find('[data-toggle="tooltip"]').tooltip(); }
        // toasts disappear by themselves
        document.querySelectorAll('.pms-toast:not([data-timer])').forEach(function (el) {
            el.setAttribute('data-timer', '1');
            setTimeout(function () { el.remove(); }, 6000);
        });
    });
})();