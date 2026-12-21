/* POS screens: register dialogs, category chips, payment dialog, receipt printing. Plain JS, no dependencies beyond Bootstrap. */
(function () {
    'use strict';

    function cents(v) {
        var n = parseFloat(v);
        return isNaN(n) ? 0 : Math.round(n * 100);
    }

    function money(c) {
        return (c / 100).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    }

    // ---- print a region (receipt) ----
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

    // ---- register: open / close dialogs get their action and terminal name from the button ----
    ['openModal', 'closeModal'].forEach(function (id) {
        var modal = document.getElementById(id);
        if (!modal || !window.jQuery) return;
        window.jQuery(modal).on('show.bs.modal', function (event) {
            var trigger = event.relatedTarget;
            if (!trigger || !trigger.getAttribute('data-action')) return;
            modal.querySelector('form').setAttribute('action', trigger.getAttribute('data-action'));
            var name = modal.querySelector('.pos-modal-name');
            if (name) name.textContent = trigger.getAttribute('data-name') || '';
            var input = modal.querySelector('input[name="amount"]');
            if (id === 'closeModal') {
                modal.querySelectorAll('input[type="number"]').forEach(function (el) {
                    el.value = el.name === 'amount' ? '' : '0';
                });
            }
        });
        window.jQuery(modal).on('shown.bs.modal', function () {
            var input = modal.querySelector('input[name="amount"]');
            if (input) input.focus();
        });
    });

    // ---- selling screen ----
    var cats = document.getElementById('pos-cats');
    var catInput = document.getElementById('product-category');
    if (cats && catInput) {
        cats.addEventListener('click', function (e) {
            var chip = e.target.closest('.pos-cat');
            if (!chip) return;
            cats.querySelectorAll('.pos-cat').forEach(function (c) { c.classList.remove('active'); });
            chip.classList.add('active');
            catInput.value = chip.getAttribute('data-category') || '';
        });
    }

    // the scan box is cleared and focused again after every scan, so the next item can be scanned at once
    var scan = document.getElementById('scan-form');
    var scanInput = document.getElementById('scan-code');
    if (scan && scanInput) {
        scan.addEventListener('htmx:afterRequest', function () { scanInput.value = ''; scanInput.focus(); });
    }

    // ---- payment dialog ----
    var payModal = document.getElementById('payModal');
    if (payModal && window.jQuery) {
        var rows = Array.prototype.slice.call(payModal.querySelectorAll('.pos-tender'));
        var extra = rows.filter(function (r) { return r.classList.contains('pos-tender-extra'); });
        var amounts = rows.map(function (r) { return r.querySelector('.pos-tender-amount'); });
        var methods = rows.map(function (r) { return r.querySelector('.pos-tender-method'); });
        var addBtn = document.getElementById('tender-add');
        var submit = document.getElementById('pay-submit');
        var enteredEl = document.getElementById('pay-entered');
        var remainingEl = document.getElementById('pay-remaining');
        var changeEl = document.getElementById('pay-change');
        var totalEl = document.getElementById('pay-total');
        var cashIn = document.getElementById('cash-received');
        var total = 0;

        function currentTotal() {
            var cart = document.getElementById('cart');
            return cents(cart ? cart.getAttribute('data-total') : 0);
        }

        function recalc() {
            var entered = 0, cash = 0;
            amounts.forEach(function (a, i) {
                if (a.disabled) return;
                var c = cents(a.value);
                entered += c;
                if (methods[i].value === 'CASH') cash += c;
            });
            enteredEl.textContent = money(entered);
            remainingEl.textContent = money(total - entered);
            submit.disabled = !(total > 0 && entered === total);
            var received = cents(cashIn.value);
            changeEl.textContent = received > cash && cash > 0 ? money(received - cash) : money(0);
        }

        function reset() {
            total = currentTotal();
            totalEl.textContent = money(total);
            extra.forEach(function (r) {
                r.hidden = true;
                r.querySelectorAll('input,select').forEach(function (el) { el.disabled = true; el.value = el.tagName === 'SELECT' ? 'CASH' : ''; });
            });
            amounts[0].value = (total / 100).toFixed(2);
            methods[0].value = 'CASH';
            var ref = rows[0].querySelector('input[type="text"]');
            if (ref) ref.value = '';
            cashIn.value = '';
            addBtn.hidden = false;
            recalc();
        }

        window.jQuery(payModal).on('show.bs.modal', reset);
        window.jQuery(payModal).on('shown.bs.modal', function () { cashIn.focus(); });
        payModal.addEventListener('input', recalc);
        payModal.addEventListener('change', recalc);

        addBtn.addEventListener('click', function () {
            var next = extra.find(function (r) { return r.hidden; });
            if (!next) return;
            next.hidden = false;
            next.querySelectorAll('input,select').forEach(function (el) { el.disabled = false; });
            var entered = 0;
            amounts.forEach(function (a) { if (!a.disabled) entered += cents(a.value); });
            var left = total - entered;
            var amount = next.querySelector('.pos-tender-amount');
            if (left > 0) amount.value = (left / 100).toFixed(2);
            if (!extra.some(function (r) { return r.hidden; })) addBtn.hidden = true;
            recalc();
        });

        // ---- credit tab ----
        // One function decides everything from the current state, so it cannot get out of step with the screen:
        // customer chosen and allowed, something paid now but not everything, and what is left within the credit.
        var creditForm = document.getElementById('credit-form');
        if (creditForm) {
            var picker = document.getElementById('pos-credit-customer');
            var cAmounts = Array.prototype.slice.call(creditForm.querySelectorAll('.credit-amount'));
            var cSubmit = document.getElementById('credit-submit');
            var cReason = document.getElementById('credit-reason');
            var cAvail = document.getElementById('credit-available');
            var cTotal = document.getElementById('credit-total');
            var cPaid = document.getElementById('credit-paid');
            var cLeft = document.getElementById('credit-left');
            var cTotalCents = 0;
            var msg = function (k) { return creditForm.getAttribute('data-msg-' + k) || ''; };

            var creditRefresh = function () {
                var opt = picker && picker.selectedIndex > 0 ? picker.options[picker.selectedIndex] : null;
                var available = opt && opt.getAttribute('data-available') !== null ? cents(opt.getAttribute('data-available')) : null;
                var paid = 0;
                cAmounts.forEach(function (a) { paid += cents(a.value); });
                var left = cTotalCents - paid;

                cTotal.textContent = money(cTotalCents);
                cPaid.textContent = money(paid);
                cLeft.textContent = money(Math.max(left, 0));
                cAvail.textContent = opt && available !== null ? msg('available') + ' ' + money(available) : '';

                var reason = '';
                if (!opt || !opt.value) reason = msg('choose');
                else if (paid >= cTotalCents) reason = msg('paidAll');
                else if (available !== null && left > available) reason = msg('exceeds') + ' ' + money(left - available);
                else if (cTotalCents <= 0) reason = msg('empty');
                cReason.textContent = reason;
                cSubmit.disabled = reason !== '';
            };

            var setPaid = function (value) {
                cAmounts.forEach(function (a, i) { a.value = i === 0 && value > 0 ? (value / 100).toFixed(2) : ''; });
                creditRefresh();
            };

            document.getElementById('credit-half').addEventListener('click', function () { setPaid(Math.round(cTotalCents / 2)); });
            document.getElementById('credit-none').addEventListener('click', function () { setPaid(0); });
            creditForm.addEventListener('input', creditRefresh);
            creditForm.addEventListener('change', creditRefresh);
            // the picker list is replaced by htmx while the user types or when it first loads
            if (picker) picker.addEventListener('htmx:afterSwap', creditRefresh);
            window.jQuery(payModal).on('show.bs.modal', function () {
                cTotalCents = currentTotal();
                cAmounts.forEach(function (a) { a.value = ''; });
                creditRefresh();
            });
        }
    }
})();
