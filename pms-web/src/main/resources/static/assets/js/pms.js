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
        var text = xhr.status === 403 ? 'Not allowed (403). The server refused this action.'
            : xhr.status === 404 ? 'Not found (404).'
                : 'The action failed (' + xhr.status + ').';
        failureToast(text);
        console.error('htmx request failed', xhr.status, e.detail.pathInfo && e.detail.pathInfo.requestPath);
    });
    document.addEventListener('htmx:sendError', function () {
        failureToast('The server could not be reached.');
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