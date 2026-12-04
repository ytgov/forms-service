/**
 * The choices authored on another radio button, dropdown or checkbox field, for a "Set Options of" rule.
 * The first field with that name is used, so a field inside a repeatable panel works too.
 * @name getFieldOptions Get options of field
 * @param {*} fieldName Name of the field to copy the choices from
 */
function getFieldOptions(fieldName) {
  // Server-side validation has no guideBridge: undefined keeps the field's current options.
  if (typeof guideBridge === 'undefined') return undefined;
  var options;
  guideBridge.visit(function (node) {
    if (!options && node.name === fieldName && node.jsonModel) options = node.jsonModel.options;
  });
  return options;
}
