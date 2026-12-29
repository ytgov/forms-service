/** Extracts the display value of a date field
 *
@name getDateDisplayValue
@param {string} SOM expression of the date field to extract display value from
@return {string} The display value of the date field
 */
function getDateDisplayValue(dateFieldSOM) {
	var dateField = window.guideBridge.resolveNode(dateFieldSOM);
	if (!dateField) {
		console.debug("Date field not found. Returning empty string as display value.");
		return "";
	}
	return dateField.formattedValue;
}

/** Adds the suffix T12:00:00Z to a date.
 *
@name toNoonUTC Add T12:00:00Z to a date
@param {date} dateValue Date as YYYY-MM-DD
@return {string} Date as YYYY-MM-DDT12:00:00Z, or an empty string if the date is invalid
 */
function toNoonUTC(dateValue) {
    var value = dateValue ? String(dateValue).trim() : "";
    var match = value.match(/^\d{4}-\d{2}-\d{2}/);
    return match ? match[0] + "T12:00:00Z" : "";
}

