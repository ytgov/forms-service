/*
 * WEBPLAN-194: "Confirmation" as the last step of multi-page forms.
 *
 * New forms only: existing forms are unchanged. Each side opts in with a root panel CSS class.
 *
 * Application forms (root panel CSS class yg-confirmation-step, "Tabs on left"):
 *   - A greyed "Confirmation" item under the step list. It's visual only, not a panel, so "Continue to next
 *     step" and show/hide rules can't reach it. It sits in its own <ul class="yg-next-step"> after the AEM
 *     menu: that menu is a tab list, and AEM rebuilds it when rules show or hide panels.
 *   - At submit (submitStart), the titles of the visible steps are saved in sessionStorage (yg-steps).
 *     Titles only, no answers. Any other form removes them at submit, so a confirmation form never
 *     shows an earlier form's steps.
 *
 * Confirmation forms (root panel CSS class yg-confirmation-form, "Tabs on left", one panel "Confirmation"):
 *   - The saved steps show above AEM's own "Confirmation" item, in <ul class="yg-done-steps">, in the
 *     visited style and not clickable. Saved steps older than 1 hour, missing or unreadable show nothing.
 *     They're kept after reading, so a refresh shows them again.
 *
 * Step names come from the form, so French forms save French names. Only the screen-reader text is
 * translated, from the page language. The mobile step menu (.tab-navigators-mobile) is unchanged.
 */
(function (window, document) {
    'use strict';

    var STORAGE_KEY = 'yg-steps';
    var MAX_AGE_MS = 60 * 60 * 1000;
    var CONFIRMATION = 'Confirmation'; // the same word in French
    var SR_TEXT = {
        en: { next: ' (after you submit)', done: ' (completed)' },
        fr: { next: ' (après la soumission)', done: ' (étape terminée)' } // translator to confirm
    };

    function srText() {
        var lang = (document.documentElement.lang || '').toLowerCase();
        return lang.indexOf('fr') === 0 ? SR_TEXT.fr : SR_TEXT.en;
    }

    function stepColumn() {
        return document.querySelector('.guide-tab-stamp-list');
    }

    function stepMenu(column) {
        return column && column.querySelector('ul.tab-navigators-vertical');
    }

    function isConfirmationForm() {
        return !!document.querySelector('.yg-confirmation-form');
    }

    function hasConfirmationStep() {
        return !!document.querySelector('.yg-confirmation-step');
    }

    function clearSteps() {
        try {
            window.sessionStorage.removeItem(STORAGE_KEY);
        } catch (e) {
            // Storage blocked: nothing was saved either.
        }
    }

    /** A non-interactive step item. Titles are inserted as text, never as HTML. */
    function stepItem(title, hiddenText) {
        var li = document.createElement('li');
        li.setAttribute('aria-disabled', 'true');
        li.appendChild(document.createTextNode(title));
        var sr = document.createElement('span');
        sr.className = 'sr-only';
        sr.textContent = hiddenText;
        li.appendChild(sr);
        return li;
    }

    /** Adds the greyed "Confirmation" item after the AEM menu, or puts it back there if it was moved or removed. */
    function addConfirmationStep() {
        var column = stepColumn();
        var menu = stepMenu(column);
        if (!menu) {
            return; // one-page form
        }
        var list = column.querySelector('ul.yg-next-step');
        if (!list) {
            list = document.createElement('ul');
            list.className = 'yg-next-step';
            list.appendChild(stepItem(CONFIRMATION, srText().next));
        }
        if (menu.nextSibling !== list) {
            menu.parentNode.insertBefore(list, menu.nextSibling);
        }
    }

    /** Saves the titles of the visible steps, in order. A form without a step list clears them. */
    function saveSteps() {
        var menu = stepMenu(stepColumn());
        try {
            if (!menu) {
                window.sessionStorage.removeItem(STORAGE_KEY);
                return;
            }
            var steps = Array.prototype.filter.call(menu.children, function (li) {
                return li.tagName === 'LI' && window.getComputedStyle(li).display !== 'none';
            }).map(function (li) {
                return (li.getAttribute('title') || li.textContent || '').trim();
            }).filter(Boolean);
            window.sessionStorage.setItem(STORAGE_KEY, JSON.stringify({ steps: steps, t: Date.now() }));
        } catch (e) {
            // Storage blocked or full: the confirmation form shows only "Confirmation".
        }
    }

    /** The saved step titles, or null if they're missing, unreadable or older than 1 hour. */
    function savedSteps() {
        try {
            var data = JSON.parse(window.sessionStorage.getItem(STORAGE_KEY));
            if (!data || !Array.isArray(data.steps) || typeof data.t !== 'number') {
                return null;
            }
            if (Date.now() - data.t > MAX_AGE_MS) {
                window.sessionStorage.removeItem(STORAGE_KEY);
                return null;
            }
            return data.steps.filter(function (s) {
                return typeof s === 'string' && s;
            });
        } catch (e) {
            return null;
        }
    }

    /** On the confirmation form, shows the saved steps above AEM's "Confirmation" item. */
    function addDoneSteps() {
        var column = stepColumn();
        var menu = stepMenu(column);
        var steps = savedSteps();
        if (!menu || !steps || !steps.length || column.querySelector('ul.yg-done-steps')) {
            return;
        }
        var done = srText().done;
        var list = document.createElement('ul');
        list.className = 'yg-done-steps';
        steps.forEach(function (title) {
            list.appendChild(stepItem(title, done));
        });
        menu.parentNode.insertBefore(list, menu);
    }

    function install(guideBridge) {
        if (!guideBridge || install.done) {
            return;
        }
        install.done = true;
        guideBridge.connect(function () {
            try {
                if (isConfirmationForm()) {
                    addDoneSteps();
                    return;
                }
                if (!hasConfirmationStep()) {
                    // An existing form: nothing changes on the page. Its submit only clears steps saved by an
                    // earlier form, so a confirmation form it shares with a new form never shows them.
                    guideBridge.on('submitStart', clearSteps);
                    return;
                }
                addConfirmationStep();
                // AEM redraws the step list when rules show or hide panels.
                guideBridge.on('elementVisibleChanged', function () {
                    window.setTimeout(addConfirmationStep, 0);
                });
                // Fires when guideBridge.submit (the "Submit form" rule) has validated the form.
                guideBridge.on('submitStart', saveSteps);
            } catch (e) {
                console.error('[confirmationStep] ', e);
            }
        });
    }

    window.addEventListener('bridgeInitializeStart', function (event) {
        install((event.detail && event.detail.guideBridge) || window.guideBridge);
    });
    if (window.guideBridge) {
        install(window.guideBridge);
    }
}(window, document));
