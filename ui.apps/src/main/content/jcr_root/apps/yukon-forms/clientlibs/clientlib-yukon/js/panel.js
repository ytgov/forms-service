/*
 * In an accordion with "Enable layout optimization", AEM draws an item's fields only when the item gets focus.
 * AEM's own header click does that, but the handlers below replace it with a CSS toggle, so an entry that
 * existed when the form loaded (restored from a draft, or required by a minimum of 2+) opened as an empty shell.
 * Draws the item with setFocus before it's shown. setFocus also collapses the other items and moves focus into
 * the item, so their open/closed state is put back, and focus returns to what the user clicked.
 */
// Functionality for AEM Forms Foundation Panel component
function _drawAccordionItem(panel, activator) {
  var gb = window.guideBridge;
  var toggle = panel.querySelector('[data-guide-toggle="accordion-tab"]');
  var id = toggle && toggle.getAttribute('data-guide-id');
  if (!gb || !id) return;

  var node;
  gb.visit(function (n) { if (n.id === id) node = n; });
  var drawn = !node || (node.items || []).every(function (child) {
    // A plain "guideNode" child never gets an element.
    return child.className === 'guideNode' || document.getElementById(child.id);
  });
  if (drawn) return;

  var items = Array.prototype.slice.call(panel.parentElement.querySelectorAll(':scope > [data-guide-parent-id]'));
  var saved = items.map(function (item) {
    var btn = item.querySelector('[aria-expanded]');
    var content = item.querySelector('.afAccordionPanel');
    return {
      active: item.classList.contains('active'),
      expanded: btn && btn.getAttribute('aria-expanded'),
      pressed: btn && btn.getAttribute('aria-pressed'),
      display: content ? content.style.display : null
    };
  });
  var scrollX = window.scrollX, scrollY = window.scrollY;

  gb.setFocus(node.somExpression);

  items.forEach(function (item, i) {
    var btn = item.querySelector('[aria-expanded]');
    var content = item.querySelector('.afAccordionPanel');
    item.classList.toggle('active', saved[i].active);
    if (btn) {
      if (saved[i].expanded !== null) btn.setAttribute('aria-expanded', saved[i].expanded);
      if (saved[i].pressed !== null) btn.setAttribute('aria-pressed', saved[i].pressed);
    }
    if (content) content.style.display = saved[i].display;
  });

  // setFocus focuses a field a moment later (under 100 ms).
  // shortcut: a user who clicks into the drawn item within 300 ms gets focus moved back, upgrade if reported.
  if (activator) {
    setTimeout(function () {
      if (panel.contains(document.activeElement)) {
        activator.focus({ preventScroll: true });
        window.scrollTo(scrollX, scrollY);
      }
    }, 300);
  }
}

function setAccordion(accordionEl, expand, activator) {
  // Get all child panels
  var panels = accordionEl.querySelectorAll(':scope > [data-guide-parent-id]');

  panels.forEach(function(panel) {
    var btn = panel.querySelector('[aria-expanded]');
    var content = panel.querySelector('.afAccordionPanel');

    if (expand) {
      _drawAccordionItem(panel, activator);
      panel.classList.add('active');
      if (btn) {
        btn.setAttribute('aria-expanded', 'true');
        btn.setAttribute('aria-pressed', 'true');
      }
      if (content) content.style.display = '';
    } 
    else {
      panel.classList.remove('active');
      if (btn) {
        btn.setAttribute('aria-expanded', 'false');
        btn.setAttribute('aria-pressed', 'false');
      }
      if (content) content.style.display = 'none';
    }
  });
}

function _removeAccordionElement(e) {
  var tab = e.target.closest('.accordion-navigators > div');
  if (!tab) return;
  
  // Check for a control button, in which case, use that instead of the default remove button
  var removeControl = tab.querySelector('.removeAccordionControl button');
  if (!removeControl) {
    return;
  }
  e.stopPropagation();
  e.preventDefault();
  removeControl.click();
}

function _openCloseAccordionElement(e) {

  var toggle = e.target.closest('[data-guide-toggle="accordion-tab"]');
  if (!toggle) return;
  
  var panel = toggle.closest('[data-guide-parent-id]');
  if (!panel) return;

  var btn = panel.querySelector('[aria-expanded]');
  var content = panel.querySelector('.afAccordionPanel');
  var isExpanded = btn && btn.getAttribute('aria-expanded') === 'true';

  if (isExpanded) {
    panel.classList.remove('active');
    if (btn) {
      btn.setAttribute('aria-expanded', 'false');
      btn.setAttribute('aria-pressed', 'false');
    }
    if (content) content.style.display = 'none';
  } else {
    _drawAccordionItem(panel, toggle);
    panel.classList.add('active');
    if (btn) {
      btn.setAttribute('aria-expanded', 'true');
      btn.setAttribute('aria-pressed', 'true');
    }
    if (content) content.style.display = '';
  }

}

function _handleAccordionInteraction(e) {
  var toggle = e.target.closest('[data-guide-toggle="accordion-tab"]');
  if (!toggle) return;

  var tab = e.target.closest('.accordion-navigators > div');
  if (!tab) return;
  // Find the .accordion-navigators this toggle belongs to
  var accordionNav = tab.closest('.accordion-navigators');
  if (!accordionNav) return;

  // Walk up to the outermost guide-item wrapper that contains this accordion
  var accordionWrapper = accordionNav.closest('[data-guide-parent-id]');
  if (!accordionWrapper) return;

  // Check if a sibling expand/collapse button exists
  var hasManagedButton = accordionWrapper.parentElement ? accordionWrapper.parentElement.querySelector(
    '.expandAllPanelsButton, ' +
    '.collapseAllPanelsButton'
  ) : null;

  // If no expand/collapse button nearby, var AEM handle it normally
  if (!hasManagedButton) return;

  // Otherwise, stop AEM's listener from firing
  e.stopPropagation();
  e.preventDefault();
  
  _openCloseAccordionElement(e);
}

if (typeof document !== 'undefined') {
  document.addEventListener('click', function (e) {
    var expandBtn = e.target.closest('.expandAllPanelsButton');
    var collapseBtn = e.target.closest('.collapseAllPanelsButton');

    var clicked = expandBtn || collapseBtn;
    if (!clicked) return;

    var expand = !!expandBtn;

    // Walk up to the outermost guide-item wrapper
    var buttonWrapper = clicked.closest('[data-guide-parent-id]');
    if (!buttonWrapper) return;

    // The accordion is in a sibling div, find the next sibling that contains .accordion-navigators
    var sibling = buttonWrapper.nextElementSibling;
    while (sibling) {
      var accordion = sibling.querySelector('.accordion-navigators');
      if (accordion) {
        setAccordion(accordion, expand, e.target.closest('button') || clicked);
        return;
      }
      sibling = sibling.nextElementSibling;
    }
  });

  // Replace AEM's built-in panel header functionality to work with our expand/collapse all
  document.addEventListener('click', function (e) {

    // Allow the remove button to work normally
    if (e.target.closest('[data-guide-addremove="remove"]')) {
      _removeAccordionElement(e);
      return;
    }

    _handleAccordionInteraction(e);
  }, true);

  document.addEventListener('keydown', function (e) {
    if (e.key === "Enter") {
      // Allow the remove button to work normally
      if (e.target.closest('[data-guide-addremove="remove"]')) {
        _removeAccordionElement(e);
        return;
      }
    }
    if (e.code === "Space") {
      _handleAccordionInteraction(e);
    }
  }, true);
}