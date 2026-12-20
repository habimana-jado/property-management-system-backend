/* Customer picker (credit/fragments :: customerPicker). The search box narrows the list as you type (htmx does that);
   this script only fills the list with the first customers when the picker first becomes visible, so it never starts
   empty, and keeps Enter in the search box from submitting the surrounding form. */
(function () {
    function load(box) {
        if (box.getAttribute('data-loaded') || typeof htmx === 'undefined') return;
        var search = box.querySelector('input[hx-get]');
        var sel = box.querySelector('select');
        if (!search || !sel) return;
        box.setAttribute('data-loaded', '1');
        htmx.ajax('GET', search.getAttribute('hx-get'), {target: '#' + sel.id, swap: 'innerHTML'});
    }

    function boxesIn(root) {
        return Array.prototype.slice.call(root.querySelectorAll('[data-customer-picker]'));
    }

    boxesIn(document).forEach(function (box) {
        var search = box.querySelector('input[hx-get]');
        if (search) {
            search.addEventListener('keydown', function (e) { if (e.key === 'Enter') e.preventDefault(); });
        }
        if (!box.closest('.modal')) load(box);            // a picker on the page itself loads at once
    });

    if (window.jQuery) {                                  // pickers inside a modal load when it opens
        window.jQuery(document).on('shown.bs.modal', function (e) { boxesIn(e.target).forEach(load); });
    }
})();
