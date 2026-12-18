// Role form: the "All / none" link of a permission group ticks or clears every enabled checkbox of that group.
(function () {
    document.addEventListener('click', function (e) {
        var link = e.target.closest('[data-group-toggle]');
        if (!link) { return; }
        e.preventDefault();
        var group = link.closest('.card-body').querySelector('[data-group="' + link.getAttribute('data-group-toggle') + '"]');
        var boxes = group.querySelectorAll('input[type="checkbox"]:not(:disabled)');
        var allChecked = Array.prototype.every.call(boxes, function (b) { return b.checked; });
        boxes.forEach(function (b) { b.checked = !allChecked; });
    });
})();
