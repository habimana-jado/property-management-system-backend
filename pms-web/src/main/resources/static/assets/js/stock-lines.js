/* Line entry for stock documents. The entry inputs carry no name; "Add" copies them into a staged list of hidden
   inputs named lines[i].itemId / quantity / unitId, which is what the form posts. Enter never submits the form. */
(function () {
    var root = document.getElementById('stockLines');
    if (!root) return;

    var search = document.getElementById('lineSearch');
    var item = document.getElementById('lineItem');
    var qty = document.getElementById('lineQty');
    var unit = document.getElementById('lineUnit');
    var add = document.getElementById('lineAdd');
    var body = document.getElementById('lineRows');
    var empty = document.getElementById('lineEmpty');
    var signed = root.getAttribute('data-signed') === 'true';

    var all = Array.prototype.slice.call(item.options).filter(function (o) { return o.value; }).map(function (o) {
        return { v: o.value, t: o.text, u: o.getAttribute('data-units') || '' };
    });
    var placeholder = item.options[0] ? item.options[0].text : '';

    function fillItems() {
        var f = search.value.trim().toLowerCase();
        item.innerHTML = '';
        item.appendChild(new Option(placeholder, ''));
        all.forEach(function (o) {
            if (!f || o.t.toLowerCase().indexOf(f) >= 0) {
                var opt = new Option(o.t, o.v);
                opt.setAttribute('data-units', o.u);
                item.appendChild(opt);
            }
        });
        if (f && item.options.length === 2) item.selectedIndex = 1;   // a single match is picked for you
        fillUnits();
    }

    function selectedUnits() {
        var o = item.options[item.selectedIndex];
        var s = o ? o.getAttribute('data-units') : '';
        return s ? s.split('|').map(function (p) { var kv = p.split('~'); return { id: kv[0], code: kv[1] }; }) : [];
    }

    function fillUnits() {
        unit.innerHTML = '';
        selectedUnits().forEach(function (u) { unit.appendChild(new Option(u.code, u.id)); });
    }

    function reindex() {
        var rows = body.querySelectorAll('tr');
        Array.prototype.forEach.call(rows, function (tr, i) {
            Array.prototype.forEach.call(tr.querySelectorAll('input[data-f]'), function (inp) {
                inp.name = 'lines[' + i + '].' + inp.getAttribute('data-f');
            });
        });
        empty.style.display = rows.length ? 'none' : '';
    }

    function addLine() {
        var o = item.options[item.selectedIndex];
        var q = parseFloat(qty.value);
        if (!o || !o.value) { alert(root.getAttribute('data-msg-item')); item.focus(); return; }
        if (isNaN(q) || q === 0 || (!signed && q < 0)) {
            alert(root.getAttribute(signed ? 'data-msg-qty-signed' : 'data-msg-qty'));
            qty.focus();
            return;
        }
        var u = unit.options[unit.selectedIndex];
        var tr = document.createElement('tr');

        var td1 = document.createElement('td'); td1.textContent = o.text;
        var td2 = document.createElement('td'); td2.className = 'text-right'; td2.textContent = qty.value + ' ' + (u ? u.text : '');
        var td3 = document.createElement('td'); td3.className = 'text-right';
        var rm = document.createElement('button');
        rm.type = 'button'; rm.className = 'btn btn-sm btn-danger'; rm.setAttribute('data-remove', ''); rm.innerHTML = '<i class="zmdi zmdi-delete"></i>';
        td3.appendChild(rm);
        [['itemId', o.value], ['quantity', String(q)], ['unitId', u ? u.value : '']].forEach(function (p) {
            var h = document.createElement('input');
            h.type = 'hidden'; h.setAttribute('data-f', p[0]); h.value = p[1];
            td3.appendChild(h);
        });
        tr.appendChild(td1); tr.appendChild(td2); tr.appendChild(td3);
        body.appendChild(tr);
        reindex();

        qty.value = '';
        search.value = '';
        fillItems();
        search.focus();
    }

    item.addEventListener('change', fillUnits);
    search.addEventListener('input', fillItems);
    add.addEventListener('click', addLine);
    search.addEventListener('keydown', function (e) { if (e.key === 'Enter') { e.preventDefault(); if (item.value) qty.focus(); } });
    qty.addEventListener('keydown', function (e) { if (e.key === 'Enter') { e.preventDefault(); addLine(); } });
    body.addEventListener('click', function (e) {
        var b = e.target.closest('[data-remove]');
        if (b) { b.closest('tr').remove(); reindex(); }
    });

    fillUnits();
    reindex();
})();
