// A form with data-confirm asks first; Cancel stops the submit. Used for actions that are not htmx row actions.
document.addEventListener('submit', function (e) {
    var message = e.target.getAttribute && e.target.getAttribute('data-confirm');
    if (message && !window.confirm(message)) {
        e.preventDefault();
    }
});
