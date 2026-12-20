/* Expenses screens: the bill form (lines, totals, paid-on-delivery) and the shared reason dialog. Plain JS. */
(function () {
    'use strict';

    function num(v) {
        var n = parseFloat(v);
        return isNaN(n) ? 0 : n;
    }

    function money(n) {
        return n.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    }

    // ---- reason dialog (void a payment / cancel a bill): action and title come from the clicked button ----
    var reasonModal = document.getElementById('reasonModal');
    if (reasonModal && window.jQuery) {
        window.jQuery(reasonModal).on('show.bs.modal', function (event) {
            var trigger = event.relatedTarget;
            if (!trigger) return;
            reasonModal.querySelector('form').setAttribute('action', trigger.getAttribute('data-action'));
            var title = reasonModal.querySelector('#reason-title');
            if (title) title.textContent = trigger.getAttribute('data-title') || '';
            reasonModal.querySelector('input[name="reason"]').value = '';
        });
        window.jQuery(reasonModal).on('shown.bs.modal', function () {
            reasonModal.querySelector('input[name="reason"]').focus();
        });
    }

    // ---- bill form ----
    var form = document.getElementById('bill-form');
    if (!form) return;

    var body = document.getElementById('lines-body');
    var template = document.getElementById('line-template');
    var totalEl = document.getElementById('bill-total');
    var tax = form.querySelector('input[name="taxAmount"]');
    var payAmount = form.querySelector('input[name="payAmount"]');
    var payNow = form.querySelector('input[name="payNow"][type="checkbox"]');
    var payFields = document.getElementById('paynow-fields');
    var nextIndex = body.querySelectorAll('tr.bill-line').length;

    function recalc() {
        var subtotal = 0;
        body.querySelectorAll('tr.bill-line').forEach(function (row) {
            var qty = num(row.querySelector('.line-qty').value);
            var price = num(row.querySelector('.line-price').value);
            var line = Math.round(qty * price * 100) / 100;
            row.querySelector('.line-total').textContent = money(line);
            subtotal += line;
        });
        var total = subtotal + num(tax ? tax.value : 0);
        totalEl.textContent = money(total);
        if (payAmount) payAmount.placeholder = money(total);
    }

    function addRow() {
        var html = template.innerHTML.replace(/__i__/g, nextIndex++);
        body.insertAdjacentHTML('beforeend', html);
        recalc();
    }

    document.getElementById('line-add').addEventListener('click', addRow);

    body.addEventListener('click', function (e) {
        var btn = e.target.closest('.line-remove');
        if (!btn) return;
        var rows = body.querySelectorAll('tr.bill-line');
        if (rows.length <= 1) {            // keep one row so the form is never empty: just clear it
            rows[0].querySelectorAll('input').forEach(function (i) { i.value = i.classList.contains('line-qty') ? '1' : ''; });
            rows[0].querySelector('select').value = '';
        } else {
            btn.closest('tr').remove();
        }
        recalc();
    });

    form.addEventListener('input', recalc);

    // Enter inside a line field must not submit the whole bill by accident
    body.addEventListener('keydown', function (e) {
        if (e.key === 'Enter' && e.target.tagName === 'INPUT') e.preventDefault();
    });

    if (payNow && payFields) {
        var toggle = function () { payFields.style.display = payNow.checked ? '' : 'none'; };
        payNow.addEventListener('change', toggle);
        toggle();
    }

    recalc();
})();
