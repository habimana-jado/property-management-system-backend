/* Restaurant screens: order staging, void dialog, printing. Plain JS, no dependencies beyond Bootstrap. */
(function () {
    'use strict';

    // ---- print a region (ticket or bill) ----
    document.addEventListener('click', function (e) {
        var btn = e.target.closest('.pms-print');
        if (!btn) return;
        var target = document.querySelector(btn.dataset.print);
        if (!target) return;
        target.classList.add('pms-printing');
        document.body.classList.add('pms-printing');
        window.print();
        document.body.classList.remove('pms-printing');
        target.classList.remove('pms-printing');
    });

    // ---- void dialog: the form action carries the item id ----
    var voidModal = document.getElementById('voidModal');
    if (voidModal && window.jQuery) {
        window.jQuery(voidModal).on('show.bs.modal', function (event) {
            var trigger = event.relatedTarget;
            if (!trigger) return;
            voidModal.querySelector('form').setAttribute('action', trigger.getAttribute('data-action'));
            voidModal.querySelector('#void-name').textContent = trigger.getAttribute('data-name') || '';
            voidModal.querySelector('#void-reason').value = '';
        });
    }

    // ---- order entry: pick an item from the dropdown, set qty/remarks, add; save everything in one request ----
    var form = document.getElementById('order-form');
    var menu = document.getElementById('menu-list');
    if (!form || !menu) return;

    var dd = document.getElementById('menu-dd');
    var toggle = document.getElementById('menu-dd-toggle');
    var panel = document.getElementById('menu-dd-panel');
    var label = document.getElementById('menu-dd-label');
    var search = document.getElementById('menu-search');
    var noMatch = document.getElementById('menu-nomatch');
    var qtyInput = document.getElementById('line-qty');
    var remarksInput = document.getElementById('line-remarks');
    var addBtn = document.getElementById('line-add');
    var list = document.getElementById('staged-list');
    var empty = document.getElementById('staged-empty');
    var totalEl = document.getElementById('staged-total');
    var submit = document.getElementById('order-submit');

    var selected = null;                              // { id, name, price }
    var lines = [];                                   // { id, name, price, qty, remarks }

    function money(n) {
        return n.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    }

    // ---- dropdown ----
    function openPanel() {
        panel.hidden = false;
        toggle.setAttribute('aria-expanded', 'true');
        search.value = '';
        filter();
        search.focus();
    }

    function closePanel() {
        panel.hidden = true;
        toggle.setAttribute('aria-expanded', 'false');
    }

    toggle.addEventListener('click', function () { panel.hidden ? openPanel() : closePanel(); });

    document.addEventListener('click', function (e) {
        if (!panel.hidden && !dd.contains(e.target)) closePanel();
    });

    document.addEventListener('keydown', function (e) {
        if (e.key === 'Escape' && !panel.hidden) { closePanel(); toggle.focus(); }
    });

    function visibleItems() {
        return Array.prototype.filter.call(menu.querySelectorAll('.pms-menu-item'), function (el) { return el.style.display !== 'none'; });
    }

    // the whole active menu is already on the page, so searching needs no round trip
    function filter() {
        var q = search.value.trim().toLowerCase();
        var category = null, anyInCategory = false, anyAtAll = false;
        Array.prototype.forEach.call(menu.children, function (el) {
            if (el.classList.contains('pms-menu-category')) {
                if (category) category.style.display = anyInCategory ? '' : 'none';
                category = el; anyInCategory = false;
            } else if (el.classList.contains('pms-menu-item')) {
                var hit = !q || el.dataset.name.toLowerCase().indexOf(q) !== -1;
                el.style.display = hit ? '' : 'none';
                if (hit) { anyInCategory = true; anyAtAll = true; }
            }
        });
        if (category) category.style.display = anyInCategory ? '' : 'none';
        if (noMatch) noMatch.hidden = anyAtAll || !menu.querySelector('.pms-menu-item');
    }

    search.addEventListener('input', filter);
    search.addEventListener('keydown', function (e) {
        if (e.key === 'Enter') {                      // Enter picks the first match; it must never submit the order
            e.preventDefault();
            var first = visibleItems()[0];
            if (first) choose(first);
        }
    });

    function choose(btn) {
        selected = { id: btn.dataset.menuId, name: btn.dataset.name, price: parseFloat(btn.dataset.price) || 0 };
        label.textContent = selected.name + '  -  ' + money(selected.price);
        addBtn.disabled = false;
        closePanel();
        qtyInput.focus();
        qtyInput.select();
    }

    menu.addEventListener('click', function (e) {
        var btn = e.target.closest('.pms-menu-item');
        if (btn) choose(btn);
    });

    // ---- the vertical line form ----
    function addLine() {
        if (!selected) return;
        var qty = parseInt(qtyInput.value, 10);
        if (isNaN(qty) || qty < 1) qty = 1;
        if (qty > 999) qty = 999;
        var remarks = remarksInput.value.trim();

        var same = lines.find(function (l) { return l.id === selected.id && l.remarks === remarks; });
        if (same) {
            same.qty = Math.min(999, same.qty + qty);
        } else {
            lines.push({ id: selected.id, name: selected.name, price: selected.price, qty: qty, remarks: remarks });
        }

        selected = null;                              // ready for the next item
        label.textContent = label.dataset.placeholder;
        addBtn.disabled = true;
        qtyInput.value = '1';
        remarksInput.value = '';
        render();
        toggle.focus();
    }

    addBtn.addEventListener('click', addLine);
    [qtyInput, remarksInput].forEach(function (input) {
        input.addEventListener('keydown', function (e) {
            if (e.key === 'Enter') { e.preventDefault(); addLine(); }   // Enter adds the line, never sends the order
        });
    });

    // ---- staged lines (display + the hidden inputs that are actually submitted) ----
    function render() {
        list.textContent = '';
        var total = 0;
        lines.forEach(function (line, i) {
            total += line.price * line.qty;
            var li = document.createElement('li');

            var main = document.createElement('div');
            main.className = 'pms-line-main';
            var title = document.createElement('strong');
            title.textContent = line.qty + ' \u00d7 ' + line.name;
            main.appendChild(title);
            if (line.remarks) {
                var note = document.createElement('span');
                note.className = 'pms-line-remarks';
                note.textContent = line.remarks;
                main.appendChild(note);
            }
            [['menuItemId', line.id], ['quantity', line.qty], ['remarks', line.remarks]].forEach(function (f) {
                var h = document.createElement('input');
                h.type = 'hidden';
                h.name = 'lines[' + i + '].' + f[0];
                h.value = f[1];
                main.appendChild(h);
            });

            var amount = document.createElement('span');
            amount.className = 'pms-line-total';
            amount.textContent = money(line.price * line.qty);

            var del = document.createElement('button');
            del.type = 'button';
            del.className = 'btn btn-sm btn-outline-danger';
            del.innerHTML = '<i class="zmdi zmdi-close"></i>';
            del.addEventListener('click', function () { lines.splice(i, 1); render(); });

            li.append(main, amount, del);
            list.appendChild(li);
        });
        empty.style.display = lines.length ? 'none' : '';
        submit.disabled = lines.length === 0;
        totalEl.textContent = money(total);
    }

    form.addEventListener('submit', function (e) {
        if (lines.length === 0) { e.preventDefault(); return; }
        submit.disabled = true;                       // one click, one order
    });

    render();
})();
